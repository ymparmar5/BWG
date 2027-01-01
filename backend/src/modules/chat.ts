import { Server, Socket } from "socket.io";
import { Router } from "express";
import { Prisma } from "@prisma/client";
import { z } from "zod";
import { prisma } from "../db";
import { areBlocked, asyncRoute, assertNotBlocked, HttpError, pageLimit, pathParam, requireUser } from "./common";
import { bearerAuth, verifyAccessToken } from "./security";
import { assertSafeText } from "./moderation";
import { notifyUser } from "./notifications";

type AuthenticatedSocket = Socket & { userId: string };
const messageSchema = z.object({
  conversationId: z.string().uuid(),
  text: z.string().trim().min(1).max(1000)
});

export type ChatStatus = "pending" | "accepted" | "declined";

export function canTransitionChatStatus(
  current: string,
  actorId: string,
  requestedById: string | null,
  action: "accept" | "decline" | "revoke"
): boolean {
  if (action === "revoke") {
    return current === "accepted" || current === "pending";
  }
  if (current !== "pending") return false;
  if (requestedById && requestedById === actorId) return false;
  return action === "accept" || action === "decline";
}

async function getOtherMember(conversationId: string, userId: string) {
  const members = await prisma.conversationMember.findMany({
    where: { conversationId },
    select: {
      userId: true,
      conversation: { select: { status: true, requestedById: true, introNote: true } },
      user: { select: { username: true, allowDms: true } }
    }
  });
  if (members.length !== 2 || !members.some((member) => member.userId === userId)) {
    throw new HttpError(403, "Conversation unavailable");
  }
  return members.find((member) => member.userId !== userId)!;
}

async function assertAcceptedConversation(conversationId: string, userId: string) {
  const peer = await getOtherMember(conversationId, userId);
  if (peer.conversation.status !== "accepted") {
    throw new HttpError(403, "Chat permission has not been accepted yet");
  }
  return peer;
}

export function createChatRouter(io: Server): Router {
  const router = Router();
  router.use(bearerAuth);

  router.get("/conversations", asyncRoute(async (req, res) => {
    const userId = requireUser(req);
    const memberships = await prisma.conversationMember.findMany({
      where: { userId },
      include: {
        conversation: {
          include: {
            members: { where: { userId: { not: userId } }, include: { user: { select: { username: true } } } },
            messages: { orderBy: { createdAt: "desc" }, take: 1 }
          }
        }
      },
      orderBy: { conversation: { updatedAt: "desc" } }
    });
    const conversations = await Promise.all(memberships.map(async (membership) => {
      const peer = membership.conversation.members[0];
      const lastMessage = membership.conversation.messages[0];
      const unreadCount = await prisma.chatMessage.count({
        where: {
          conversationId: membership.conversationId,
          senderId: { not: userId },
          ...(membership.lastReadAt ? { createdAt: { gt: membership.lastReadAt } } : {})
        }
      });
      if (!peer || !peer.user.username) return null;
      const peerMemberId = peer.userId;
      if (await areBlocked(userId, peerMemberId)) return null;
      return {
        id: membership.conversationId,
        username: peer?.user.username ? `@${peer.user.username}` : "",
        status: membership.conversation.status,
        requestedByMe: membership.conversation.requestedById === userId,
        introNote: membership.conversation.introNote ?? null,
        lastMessage: lastMessage ? { text: lastMessage.text, createdAt: lastMessage.createdAt.getTime() } : null,
        unreadCount
      };
    }));
    res.json({ conversations: conversations.filter((item): item is NonNullable<typeof item> => item !== null) });
  }));

  router.post("/conversations", asyncRoute(async (req, res) => {
    const userId = requireUser(req);
    const { username, introNote } = z.object({
      username: z.string().regex(/^@?[a-z]+_[a-z]+_\d{4}$/i),
      introNote: z.string().trim().max(200).optional()
    }).parse(req.body);
    if (introNote) assertSafeText(introNote);
    const peer = await prisma.user.findUnique({
      where: { username: username.replace(/^@/, "").toLowerCase() },
      select: { id: true, allowDms: true, username: true }
    });
    if (!peer || peer.id === userId) throw new HttpError(404, "User not found");
    if (!peer.allowDms) throw new HttpError(403, "This user is not accepting direct message requests");
    await assertNotBlocked(userId, peer.id);
    const lockKey = [userId, peer.id].sort().join(":");
    const result = await prisma.$transaction(async (tx) => {
      await tx.$queryRaw`SELECT pg_advisory_xact_lock(hashtext(${lockKey}))`;
      const existing = await tx.conversation.findFirst({
        where: {
          AND: [
            { members: { some: { userId } } },
            { members: { some: { userId: peer.id } } }
          ]
        },
        select: { id: true, status: true, requestedById: true, members: { select: { userId: true } } }
      });
      if (existing?.members.length === 2) {
        if (existing.status === "declined") {
          throw new HttpError(403, "Chat request was declined");
        }
        return { conversation: existing, created: false };
      }
      const created = await tx.conversation.create({
        data: {
          status: "pending",
          requestedById: userId,
          introNote: introNote ?? null,
          members: { create: [{ userId }, { userId: peer.id }] }
        },
        select: { id: true, status: true, requestedById: true }
      });
      return { conversation: created, created: true };
    });
    io.in(`user:${userId}`).socketsJoin(`conversation:${result.conversation.id}`);
    io.in(`user:${peer.id}`).socketsJoin(`conversation:${result.conversation.id}`);
    if (result.created) {
      io.to(`user:${peer.id}`).emit("chat:request", { conversationId: result.conversation.id, introNote: introNote ?? null });
    }
    res.status(result.created ? 201 : 200).json({ id: result.conversation.id, status: result.conversation.status });
  }));

  router.post("/conversations/:id/accept", asyncRoute(async (req, res) => {
    const userId = requireUser(req);
    const conversationId = pathParam(req.params.id, "conversation id");
    const peer = await getOtherMember(conversationId, userId);
    if (!canTransitionChatStatus(peer.conversation.status, userId, peer.conversation.requestedById, "accept")) {
      throw new HttpError(403, "Only the recipient can accept a pending chat request");
    }
    await assertNotBlocked(userId, peer.userId);
    await prisma.conversation.update({
      where: { id: conversationId },
      data: { status: "accepted", updatedAt: new Date() }
    });
    io.to(`conversation:${conversationId}`).emit("chat:accepted", { conversationId });
    res.json({ id: conversationId, status: "accepted" });
  }));

  router.post("/conversations/:id/decline", asyncRoute(async (req, res) => {
    const userId = requireUser(req);
    const conversationId = pathParam(req.params.id, "conversation id");
    const peer = await getOtherMember(conversationId, userId);
    if (!canTransitionChatStatus(peer.conversation.status, userId, peer.conversation.requestedById, "decline")) {
      throw new HttpError(403, "Only the recipient can decline a pending chat request");
    }
    await prisma.conversation.update({
      where: { id: conversationId },
      data: { status: "declined", updatedAt: new Date() }
    });
    io.to(`conversation:${conversationId}`).emit("chat:declined", { conversationId });
    res.json({ id: conversationId, status: "declined" });
  }));

  router.delete("/conversations/:id/permission", asyncRoute(async (req, res) => {
    const userId = requireUser(req);
    const conversationId = pathParam(req.params.id, "conversation id");
    const peer = await getOtherMember(conversationId, userId);
    if (!canTransitionChatStatus(peer.conversation.status, userId, peer.conversation.requestedById, "revoke")) {
      throw new HttpError(400, "Chat permission is already closed");
    }
    await prisma.conversation.update({
      where: { id: conversationId },
      data: { status: "declined", updatedAt: new Date() }
    });
    io.to(`conversation:${conversationId}`).emit("chat:declined", { conversationId });
    res.status(204).end();
  }));

  router.get("/conversations/:id/messages", asyncRoute(async (req, res) => {
    const userId = requireUser(req);
    const conversationId = pathParam(req.params.id, "conversation id");
    const peer = await assertAcceptedConversation(conversationId, userId);
    await assertNotBlocked(userId, peer.userId);
    const limit = pageLimit(req.query.limit, 50, 100);
    const cursorId = typeof req.query.cursor === "string" ? req.query.cursor : undefined;
    if (req.query.cursor !== undefined && !cursorId) throw new HttpError(400, "Invalid message cursor");
    let before: Date | undefined;
    if (cursorId) {
      const cursor = await prisma.chatMessage.findUnique({
        where: { id: cursorId },
        select: { createdAt: true, conversationId: true }
      });
      if (!cursor || cursor.conversationId !== conversationId) throw new HttpError(400, "Invalid message cursor");
      before = cursor.createdAt;
    }
    const where: Prisma.ChatMessageWhereInput = { conversationId };
    if (before && cursorId) {
      where.OR = [
        { createdAt: { lt: before } },
        { createdAt: before, id: { lt: cursorId } }
      ];
    }
    const messages = await prisma.chatMessage.findMany({
      where,
      orderBy: [{ createdAt: "desc" }, { id: "desc" }],
      take: limit + 1,
      include: { sender: { select: { username: true } } }
    });
    const hasMore = messages.length > limit;
    const items = messages.slice(0, limit).reverse();
    res.json({
      messages: items.map((message) => ({
        id: message.id,
        sender: message.sender.username ? `@${message.sender.username}` : "",
        text: message.text,
        createdAt: message.createdAt.getTime()
      })),
      nextCursor: hasMore ? messages[limit - 1]?.id ?? null : null
    });
  }));

  router.post("/conversations/:id/read", asyncRoute(async (req, res) => {
    const userId = requireUser(req);
    const conversationId = pathParam(req.params.id, "conversation id");
    await getOtherMember(conversationId, userId);
    await prisma.conversationMember.update({
      where: { conversationId_userId: { conversationId, userId } },
      data: { lastReadAt: new Date() }
    });
    const user = await prisma.user.findUniqueOrThrow({ where: { id: userId }, select: { username: true } });
    io.to(`conversation:${conversationId}`).emit("chat:read", { conversationId, username: user.username ? `@${user.username}` : "" });
    res.status(204).end();
  }));
  return router;
}

export function registerChatSockets(io: Server): void {
  const recentSends = new Map<string, number[]>();
  io.use((socket, next) => {
    const token = socket.handshake.auth.token;
    if (typeof token !== "string") {
      next(new Error("Authentication required"));
      return;
    }
    try {
      (socket as AuthenticatedSocket).userId = verifyAccessToken(token).sub;
      next();
    } catch {
      next(new Error("Invalid or expired access token"));
    }
  });

  io.on("connection", (rawSocket) => {
    const socket = rawSocket as AuthenticatedSocket;
    void (async () => {
      socket.join(`user:${socket.userId}`);
      const memberships = await prisma.conversationMember.findMany({
        where: { userId: socket.userId },
        select: { conversationId: true }
      });
      for (const membership of memberships) socket.join(`conversation:${membership.conversationId}`);
    })().catch((error: unknown) => {
      const known = error as { code?: string };
      console.error(JSON.stringify({
        level: "error",
        event: "socket_join_failed",
        userId: socket.userId,
        errorCode: known.code ?? "UNEXPECTED"
      }));
      socket.disconnect(true);
    });

    socket.on("chat:send", (payload: unknown) => {
      void (async () => {
        const now = Date.now();
        const timestamps = (recentSends.get(socket.userId) ?? []).filter((time) => now - time <= 10000);
        if (timestamps.length >= 8) throw new HttpError(429, "Please wait before sending another message");
        recentSends.set(socket.userId, [...timestamps, now]);
        const input = messageSchema.parse(payload);
        assertSafeText(input.text);
        const peer = await assertAcceptedConversation(input.conversationId, socket.userId);
        if (!peer.user.allowDms) throw new HttpError(403, "This user is not accepting direct messages");
        const peerMember = await prisma.conversationMember.findFirst({
          where: { conversationId: input.conversationId, userId: { not: socket.userId } },
          select: { userId: true }
        });
        if (!peerMember) throw new HttpError(403, "Conversation unavailable");
        await assertNotBlocked(socket.userId, peerMember.userId);
        const message = await prisma.$transaction(async (tx) => {
          const created = await tx.chatMessage.create({
            data: { conversationId: input.conversationId, senderId: socket.userId, text: input.text },
            include: { sender: { select: { username: true } } }
          });
          await tx.conversation.update({ where: { id: input.conversationId }, data: { updatedAt: created.createdAt } });
          return created;
        });
        const publicMessage = {
          id: message.id,
          conversationId: input.conversationId,
          sender: message.sender.username ? `@${message.sender.username}` : "",
          text: message.text,
          createdAt: message.createdAt.getTime()
        };
        io.to(`conversation:${input.conversationId}`).emit("chat:message", publicMessage);
        const activePeerSockets = await io.in(`user:${peerMember.userId}`).fetchSockets();
        if (activePeerSockets.length === 0) {
          try {
            await notifyUser(peerMember.userId, "Focus", "You have a new message");
          } catch (error) {
            const known = error as { code?: string };
            console.error(JSON.stringify({
              level: "error",
              event: "push_delivery_failed",
              userId: peerMember.userId,
              errorCode: known.code ?? "UNEXPECTED"
            }));
          }
        }
      })().catch((error: unknown) => {
        if (!(error instanceof HttpError) && !(error instanceof z.ZodError)) {
          const known = error as { code?: string };
          console.error(JSON.stringify({ level: "error", event: "chat_send_failed", userId: socket.userId, errorCode: known.code ?? "UNEXPECTED" }));
        }
        const message = error instanceof HttpError ? error.message : "Message could not be sent";
        socket.emit("chat:error", { error: message });
      });
    });

    socket.on("chat:typing", (payload: unknown) => {
      void (async () => {
        const input = z.object({ conversationId: z.string().uuid(), typing: z.boolean() }).parse(payload);
        const peer = await assertAcceptedConversation(input.conversationId, socket.userId);
        if (!peer.user.allowDms) return;
        const peerMember = await prisma.conversationMember.findFirst({
          where: { conversationId: input.conversationId, userId: { not: socket.userId } },
          select: { userId: true }
        });
        if (!peerMember) return;
        await assertNotBlocked(socket.userId, peerMember.userId);
        socket.to(`conversation:${input.conversationId}`).emit("chat:typing", { conversationId: input.conversationId, typing: input.typing });
      })().catch(() => socket.emit("chat:error", { error: "Conversation unavailable" }));
    });

    socket.on("chat:read", (payload: unknown) => {
      void (async () => {
        const { conversationId } = z.object({ conversationId: z.string().uuid() }).parse(payload);
        await getOtherMember(conversationId, socket.userId);
        await prisma.conversationMember.update({
          where: { conversationId_userId: { conversationId, userId: socket.userId } },
          data: { lastReadAt: new Date() }
        });
        const reader = await prisma.user.findUnique({
          where: { id: socket.userId },
          select: { username: true }
        });
        socket.to(`conversation:${conversationId}`).emit("chat:read", {
          conversationId,
          username: reader?.username ? `@${reader.username}` : ""
        });
      })().catch(() => socket.emit("chat:error", { error: "Conversation unavailable" }));
    });

    socket.on("disconnect", () => {
      void io.in(`user:${socket.userId}`).fetchSockets().then((sockets) => {
        if (sockets.length === 0) recentSends.delete(socket.userId);
      });
    });
  });
}
