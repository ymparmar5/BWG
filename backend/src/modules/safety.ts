import { Router } from "express";
import { z } from "zod";
import { prisma } from "../db";
import { asyncRoute, HttpError, pathParam, requireUser } from "./common";
import { bearerAuth } from "./security";

export const safetyRouter = Router();
safetyRouter.use(bearerAuth);

safetyRouter.post("/block", asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const { username } = z.object({ username: z.string().regex(/^@?[a-z]+_[a-z]+_\d{4}$/i) }).parse(req.body);
  const target = await prisma.user.findUnique({
    where: { username: username.replace(/^@/, "").toLowerCase() },
    select: { id: true }
  });
  if (!target || target.id === userId) throw new HttpError(404, "User not found");
  await prisma.userBlock.upsert({
    where: { blockerId_blockedId: { blockerId: userId, blockedId: target.id } },
    create: { blockerId: userId, blockedId: target.id },
    update: {}
  });
  res.status(204).end();
}));

safetyRouter.delete("/block/:username", asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const target = await prisma.user.findUnique({
    where: { username: pathParam(req.params.username, "username").replace(/^@/, "").toLowerCase() },
    select: { id: true }
  });
  if (target) {
    await prisma.userBlock.deleteMany({ where: { blockerId: userId, blockedId: target.id } });
  }
  res.status(204).end();
}));

safetyRouter.get("/blocks", asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const blocks = await prisma.userBlock.findMany({
    where: { blockerId: userId },
    select: { blocked: { select: { username: true } }, createdAt: true }
  });
  res.json({ blocks: blocks.map((block) => ({ username: block.blocked.username ? `@${block.blocked.username}` : "", createdAt: block.createdAt.getTime() })) });
}));

safetyRouter.post("/report", asyncRoute(async (req, res) => {
  const reporterId = requireUser(req);
  const input = z.object({
    targetType: z.enum(["user", "gratitude_win", "chat_message"]),
    username: z.string().optional(),
    targetId: z.string().uuid().optional(),
    reason: z.enum(["bullying", "unsafe_content", "spam", "other"]),
    details: z.string().trim().max(1000).optional()
  }).parse(req.body);
  let targetId: string | null = null;
  let targetMessageId: string | null = null;
  let targetUser: string | null = null;
  if (input.targetType === "user") {
    if (!input.username) throw new HttpError(400, "username is required");
    const target = await prisma.user.findUnique({
      where: { username: input.username.replace(/^@/, "").toLowerCase() },
      select: { id: true, username: true }
    });
    if (!target || target.id === reporterId) throw new HttpError(404, "User not found");
    targetUser = target.username;
  } else if (input.targetType === "gratitude_win") {
    if (!input.targetId) throw new HttpError(400, "targetId is required");
    const win = await prisma.gratitudeWin.findUnique({ where: { id: input.targetId }, select: { id: true } });
    if (!win) throw new HttpError(404, "Gratitude Win not found");
    targetId = win.id;
  } else {
    if (!input.targetId) throw new HttpError(400, "targetId is required");
    const message = await prisma.chatMessage.findUnique({
      where: { id: input.targetId },
      select: { sender: { select: { username: true } } }
    });
    if (!message) throw new HttpError(404, "Chat message not found");
    targetMessageId = input.targetId;
    targetUser = message.sender.username;
  }
  const report = await prisma.safetyReport.create({
    data: {
      reporterId,
      targetType: input.targetType,
      targetId,
      targetMessageId,
      targetUser,
      reason: input.reason,
      details: input.details ?? null
    },
    select: { id: true, status: true, createdAt: true }
  });
  res.status(201).json({ id: report.id, status: report.status, createdAt: report.createdAt.getTime() });
}));
