import { Prisma } from "@prisma/client";
import { Router } from "express";
import { z } from "zod";
import { prisma } from "../db";
import { asyncRoute, HttpError, pageLimit, requireUser } from "./common";
import { bearerAuth } from "./security";
import { isValidDayKey, isoWeekStart, levelForPoints, LEVELS, POINT_ACTIONS, recordPointEvent } from "./points-service";

export const pointsRouter = Router();
pointsRouter.use(bearerAuth);

async function getPointSummary(userId: string, dayKey: string) {
  const weekStart = isoWeekStart(dayKey);
  const [user, daily, weekly] = await Promise.all([
    prisma.user.findUniqueOrThrow({ where: { id: userId }, select: { points: true, streak: true } }),
    prisma.pointsEvent.aggregate({ where: { userId, dayKey }, _sum: { points: true } }),
    prisma.pointsEvent.aggregate({ where: { userId, dayKey: { gte: weekStart } }, _sum: { points: true } })
  ]);
  return {
    totalPoints: user.points,
    dailyPoints: daily._sum.points ?? 0,
    weeklyPoints: weekly._sum.points ?? 0,
    level: LEVELS.filter((item) => user.points >= item.points).length,
    title: levelForPoints(user.points),
    streak: user.streak
  };
}

pointsRouter.post("/sync", asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const input = z.object({
    clientEventId: z.string().uuid(),
    actionKey: z.enum(Object.keys(POINT_ACTIONS) as [keyof typeof POINT_ACTIONS, ...(keyof typeof POINT_ACTIONS)[]]),
    dayKey: z.string(),
    pointsRequested: z.number().int().nonnegative().optional(),
    sharpMindState: z.enum(["fresh", "warming"]).optional()
  }).parse(req.body);
  const duplicate = await prisma.pointsEvent.findUnique({
    where: { userId_clientEventId: { userId, clientEventId: input.clientEventId } }
  });
  if (duplicate) {
    res.json({
      accepted: true,
      duplicate: true,
      pointsAwarded: duplicate.points,
      ...await getPointSummary(userId, new Date().toISOString().slice(0, 10))
    });
    return;
  }
  if (!isValidDayKey(input.dayKey)) throw new HttpError(400, "dayKey must use YYYY-MM-DD format");
  const todayMs = Date.parse(`${new Date().toISOString().slice(0, 10)}T00:00:00Z`);
  const inputMs = Date.parse(`${input.dayKey}T00:00:00Z`);
  const dayOffset = Math.abs((inputMs - todayMs) / 86400000);
  if (dayOffset > 1) {
    throw new HttpError(400, "dayKey must be within 1 day of today's UTC date");
  }
  if (input.sharpMindState && input.actionKey !== "sharp_mind") {
    throw new HttpError(400, "sharpMindState is only valid for sharp_mind events");
  }
  const result = await recordPointEvent(prisma, {
    userId,
    clientEventId: input.clientEventId,
    actionKey: input.actionKey,
    dayKey: input.dayKey,
    ...(input.sharpMindState ? { sharpMindState: input.sharpMindState } : {})
  });
  if (!result.accepted) throw new HttpError(409, "Daily action limit reached");
  res.json({
    ...result,
    ...await getPointSummary(userId, input.dayKey)
  });
}));

export const leaderboardRouter = Router();
leaderboardRouter.get("/", asyncRoute(async (req, res) => {
  const period = z.enum(["daily", "weekly", "all_time"]).default("weekly").parse(req.query.period);
  const limit = pageLimit(req.query.limit, 50, 100);
  const cursorSchema = z.object({ score: z.number().int(), username: z.string(), offset: z.number().int().nonnegative() });
  let cursor: z.infer<typeof cursorSchema> | undefined;
  if (typeof req.query.cursor === "string") {
    try {
      cursor = cursorSchema.parse(JSON.parse(Buffer.from(req.query.cursor, "base64url").toString("utf8")));
    } catch {
      throw new HttpError(400, "Invalid leaderboard cursor");
    }
  }
  const today = new Date().toISOString().slice(0, 10);
  const start = period === "daily" ? today : period === "weekly" ? isoWeekStart(today) : null;
  const scoreColumn = period === "all_time"
    ? Prisma.sql`u."points"`
    : Prisma.sql`COALESCE(SUM(pe."points"), 0)::int`;
  const eventJoin = start
    ? Prisma.sql`LEFT JOIN "PointsEvent" pe ON pe."userId" = u."id" AND pe."dayKey" >= ${start}`
    : Prisma.empty;
  const cursorFilter = cursor
    ? Prisma.sql`AND (score < ${cursor.score} OR (score = ${cursor.score} AND username > ${cursor.username}))`
    : Prisma.empty;
  const rows = await prisma.$queryRaw<Array<{ username: string; score: number; streak: number }>>`
    SELECT username, score, streak FROM (
      SELECT u."username" AS username, ${scoreColumn} AS score, u."streak" AS streak
      FROM "User" u
      ${eventJoin}
      WHERE u."showOnLeaderboard" = true AND u."username" IS NOT NULL
      ${period === "all_time" ? Prisma.empty : Prisma.sql`GROUP BY u."id"`}
    ) ranked
    WHERE true ${cursorFilter}
    ORDER BY score DESC, username ASC
    LIMIT ${limit + 1}
  `;
  const hasMore = rows.length > limit;
  const selected = rows.slice(0, limit);
  const result = selected.map((row, index) => ({
    rank: (cursor?.offset ?? 0) + index + 1,
    username: row.username,
    level: LEVELS.filter((item) => row.score >= item.points).length,
    title: levelForPoints(row.score),
    points: row.score,
    streak: row.streak
  }));
  const last = selected.at(-1);
  const nextCursor = hasMore && last
    ? Buffer.from(JSON.stringify({ score: last.score, username: last.username, offset: (cursor?.offset ?? 0) + selected.length })).toString("base64url")
    : null;
  const highestScorer = !cursor && result.length > 0 ? result[0] : null;
  res.json({ highestScorer, results: result, nextCursor });
}));
