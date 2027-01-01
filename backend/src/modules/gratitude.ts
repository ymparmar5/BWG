import { Router } from "express";
import { z } from "zod";
import { prisma } from "../db";
import { asyncRoute, assertNotBlocked, HttpError, pageLimit, pathParam, requireUser } from "./common";
import { bearerAuth } from "./security";
import { assertSafeText } from "./moderation";
import { recordPointEventInTransaction } from "./points-service";

export const gratitudeRouter = Router();

gratitudeRouter.get("/feed", asyncRoute(async (req, res) => {
  const category = req.query.category
    ? z.enum(["ACADEMIC", "HABIT", "HEALTH", "GRATITUDE", "PERSONAL"]).parse(req.query.category)
    : undefined;
  const limit = pageLimit(req.query.limit, 20, 50);
  const cursor = typeof req.query.cursor === "string" ? req.query.cursor : undefined;
  let cursorItem: { id: string; createdAt: Date } | undefined;
  if (cursor) {
    cursorItem = await prisma.gratitudeWin.findUnique({ where: { id: cursor }, select: { id: true, createdAt: true } }) ?? undefined;
    if (!cursorItem) throw new HttpError(400, "Invalid feed cursor");
  }
  const wins = await prisma.gratitudeWin.findMany({
    where: {
      isPublic: true,
      ...(category ? { category } : {}),
      ...(cursorItem ? {
        OR: [
          { createdAt: { lt: cursorItem.createdAt } },
          { createdAt: cursorItem.createdAt, id: { lt: cursorItem.id } }
        ]
      } : {})
    },
    orderBy: [{ createdAt: "desc" }, { id: "desc" }],
    take: limit + 1,
    select: {
      id: true,
      message: true,
      category: true,
      isPublic: true,
      reactionsCount: true,
      createdAt: true,
      user: { select: { username: true } }
    }
  });
  const hasMore = wins.length > limit;
  const items = wins.slice(0, limit);
  res.json({
    items: items.map((win) => ({
      id: win.id,
      username: win.user.username ? `@${win.user.username}` : "",
      message: win.message,
      category: win.category,
      isPublic: win.isPublic,
      reactionsCount: win.reactionsCount,
      createdAt: win.createdAt.getTime()
    })),
    nextCursor: hasMore ? items.at(-1)?.id ?? null : null
  });
}));

gratitudeRouter.post("/", bearerAuth, asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const input = z.object({
    message: z.string().trim().min(1).max(500),
    category: z.enum(["ACADEMIC", "HABIT", "HEALTH", "GRATITUDE", "PERSONAL"]),
    isPublic: z.boolean().optional()
  }).parse(req.body);
  assertSafeText(input.message);
  const user = await prisma.user.findUniqueOrThrow({ where: { id: userId }, select: { publicGratitudeByDefault: true } });
  const result = await prisma.$transaction(async (tx) => {
    const win = await tx.gratitudeWin.create({
      data: {
        userId,
        message: input.message,
        category: input.category,
        isPublic: input.isPublic ?? user.publicGratitudeByDefault
      },
      select: { id: true, message: true, category: true, isPublic: true, reactionsCount: true, createdAt: true }
    });
    const points = await recordPointEventInTransaction(tx, {
      userId,
      clientEventId: win.id,
      actionKey: "gratitude",
      dayKey: new Date().toISOString().slice(0, 10)
    });
    return { win, points };
  });
  const { win, points: pointResult } = result;
  res.status(201).json({
    id: win.id,
    message: win.message,
    category: win.category,
    isPublic: win.isPublic,
    reactionsCount: win.reactionsCount,
    createdAt: win.createdAt.getTime(),
    pointsAwarded: pointResult.accepted ? pointResult.pointsAwarded : 0
  });
}));

gratitudeRouter.patch("/:id", bearerAuth, asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const input = z.object({
    message: z.string().trim().min(1).max(500).optional(),
    isPublic: z.boolean().optional()
  }).strict().refine((value) => Object.keys(value).length > 0).parse(req.body);
  if (input.message) assertSafeText(input.message);
  const winId = pathParam(req.params.id, "Gratitude Win id");
  const data: { message?: string; isPublic?: boolean } = {};
  if (input.message !== undefined) data.message = input.message;
  if (input.isPublic !== undefined) data.isPublic = input.isPublic;
  const result = await prisma.gratitudeWin.updateMany({ where: { id: winId, userId }, data });
  if (!result.count) throw new HttpError(404, "Gratitude Win not found");
  const win = await prisma.gratitudeWin.findUniqueOrThrow({ where: { id: winId } });
  res.json({
    id: win.id,
    message: win.message,
    category: win.category,
    isPublic: win.isPublic,
    reactionsCount: win.reactionsCount,
    createdAt: win.createdAt.getTime()
  });
}));

gratitudeRouter.delete("/:id", bearerAuth, asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const result = await prisma.gratitudeWin.deleteMany({ where: { id: pathParam(req.params.id, "Gratitude Win id"), userId } });
  if (!result.count) throw new HttpError(404, "Gratitude Win not found");
  res.status(204).end();
}));

gratitudeRouter.post("/:id/react", bearerAuth, asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const winId = pathParam(req.params.id, "Gratitude Win id");
  const result = await prisma.$transaction(async (tx) => {
    await tx.$queryRaw`SELECT pg_advisory_xact_lock(hashtext(${winId + userId}))`;
    const win = await tx.gratitudeWin.findUnique({ where: { id: winId }, select: { userId: true, isPublic: true } });
    if (!win?.isPublic) throw new HttpError(404, "Gratitude Win not found");
    if (win.userId === userId) throw new HttpError(400, "You cannot react to your own Gratitude Win");
    if (win.userId !== userId) await assertNotBlocked(userId, win.userId);
    const existing = await tx.gratitudeReaction.findUnique({ where: { userId_winId: { userId, winId } } });
    if (existing) {
      await tx.gratitudeReaction.delete({ where: { id: existing.id } });
      await tx.gratitudeWin.update({ where: { id: winId }, data: { reactionsCount: { decrement: 1 } } });
      return false;
    }
    await tx.gratitudeReaction.create({ data: { userId, winId } });
    await tx.gratitudeWin.update({ where: { id: winId }, data: { reactionsCount: { increment: 1 } } });
    return true;
  });
  res.json({ reacted: result });
}));

export function normalizeLookupEmail(raw: string): string {
  return raw.trim().toLowerCase();
}

async function buildPublicProfilePayload(user: {
  id: string;
  username: string | null;
  points: number;
  streak: number;
  allowDms: boolean;
  publicGoals: Array<{
    clientGoalId: string;
    title: string;
    scheduleLabel: string;
    targetDays: number;
    completedCount: number;
    streak: number;
  }>;
  gratitudeWins: Array<{
    id: string;
    message: string;
    category: string;
    reactionsCount: number;
    createdAt: Date;
  }>;
}) {
  const { LEVELS, levelForPoints } = await import("./points-service");
  const level = LEVELS.filter((item) => user.points >= item.points).length;
  const higherCount = await prisma.user.count({
    where: { showOnLeaderboard: true, points: { gt: user.points } }
  });
  const badges = [
    ...(user.points >= 100 ? ["First 100 points"] : []),
    ...(user.streak >= 7 ? ["7-day streak"] : []),
    ...(user.points >= 1000 ? ["Focused learner"] : [])
  ];
  return {
    username: user.username ? `@${user.username}` : "Focus Member",
    level,
    title: levelForPoints(user.points),
    points: user.points,
    streak: user.streak,
    rank: higherCount + 1,
    allowDms: user.allowDms,
    badges,
    goals: user.publicGoals.map((g) => ({
      id: g.clientGoalId,
      title: g.title,
      scheduleLabel: g.scheduleLabel,
      targetDays: g.targetDays,
      completedCount: g.completedCount,
      streak: g.streak
    })),
    gratitudeWins: user.gratitudeWins.map((win) => ({
      id: win.id,
      message: win.message,
      category: win.category,
      isPublic: true,
      reactionsCount: win.reactionsCount,
      createdAt: win.createdAt.getTime()
    }))
  };
}

const publicProfileSelect = {
  id: true,
  username: true,
  points: true,
  streak: true,
  allowDms: true,
  allowEmailLookup: true,
  publicGoals: {
    where: { isPublic: true },
    orderBy: { createdAt: "desc" as const },
    take: 30,
    select: { clientGoalId: true, title: true, scheduleLabel: true, targetDays: true, completedCount: true, streak: true }
  },
  gratitudeWins: {
    where: { isPublic: true },
    orderBy: { createdAt: "desc" as const },
    take: 30,
    select: { id: true, message: true, category: true, isPublic: true, reactionsCount: true, createdAt: true }
  }
};

export const usersRouter = Router();

// Exact-match email lookup (requires sign-in, respects allowEmailLookup, never returns raw email)
usersRouter.get("/lookup", bearerAuth, asyncRoute(async (req, res) => {
  const viewerId = requireUser(req);
  const rawEmail = z.string().email().max(254).parse(req.query.email);
  const user = await prisma.user.findUnique({
    where: { email: normalizeLookupEmail(rawEmail) },
    select: publicProfileSelect
  });
  if (!user || (!user.allowEmailLookup && user.id !== viewerId)) {
    throw new HttpError(404, "No visible profile found for that email");
  }
  if (user.id !== viewerId) {
    await assertNotBlocked(viewerId, user.id);
  }
  res.json(await buildPublicProfilePayload(user));
}));

usersRouter.get("/:username/profile", asyncRoute(async (req, res) => {
  const username = pathParam(req.params.username, "username").replace(/^@/, "").toLowerCase();
  const user = await prisma.user.findUnique({
    where: { username },
    select: publicProfileSelect
  });
  if (!user) throw new HttpError(404, "Profile not found");
  res.json(await buildPublicProfilePayload(user));
}));
