import { Prisma, PrismaClient } from "@prisma/client";

export const POINT_ACTIONS = {
  task_done: { points: 10, cap: 8 },
  kaizen_step: { points: 3, cap: 10 },
  pomodoro: { points: 15, cap: 8 },
  urge_cancel: { points: 2, cap: 10 },
  journal: { points: 10, cap: 1 },
  gratitude: { points: 5, cap: 3 },
  sharp_mind: { points: 15, warmingPoints: 5, cap: 1 },
  low_screen: { points: 20, cap: 1 }
} as const;

export type PointAction = keyof typeof POINT_ACTIONS;
export const LEVELS = [
  { title: "Seed", points: 0 },
  { title: "Builder", points: 100 },
  { title: "Focused", points: 250 },
  { title: "Disciplined", points: 500 },
  { title: "Steady Mind", points: 1000 },
  { title: "Deep Thinker", points: 2000 },
  { title: "Mastery", points: 3500 }
] as const;

export function levelForPoints(points: number): (typeof LEVELS)[number]["title"] {
  return [...LEVELS].reverse().find((level) => points >= level.points)!.title;
}

export function pointAward(action: PointAction, priorSharpMindCount = 0): number {
  if (action === "sharp_mind") return priorSharpMindCount > 0 ? POINT_ACTIONS.sharp_mind.warmingPoints : POINT_ACTIONS.sharp_mind.points;
  return POINT_ACTIONS[action].points;
}

export function canAward(action: PointAction, count: number): boolean {
  return count < POINT_ACTIONS[action].cap;
}

export function isValidDayKey(dayKey: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(dayKey)) return false;
  const date = new Date(`${dayKey}T00:00:00.000Z`);
  return !Number.isNaN(date.valueOf()) && date.toISOString().slice(0, 10) === dayKey;
}

function isoWeekKey(dayKey: string): string {
  const date = new Date(`${dayKey}T00:00:00.000Z`);
  date.setUTCDate(date.getUTCDate() + 4 - (date.getUTCDay() || 7));
  const yearStart = new Date(Date.UTC(date.getUTCFullYear(), 0, 1));
  const week = Math.ceil((((date.valueOf() - yearStart.valueOf()) / 86400000) + 1) / 7);
  return `${date.getUTCFullYear()}-${String(week).padStart(2, "0")}`;
}

export function isoWeekStart(dayKey: string): string {
  const date = new Date(`${dayKey}T00:00:00.000Z`);
  const daysSinceMonday = (date.getUTCDay() + 6) % 7;
  date.setUTCDate(date.getUTCDate() - daysSinceMonday);
  return date.toISOString().slice(0, 10);
}

function dayDifference(previous: string, current: string): number {
  return (Date.parse(`${current}T00:00:00Z`) - Date.parse(`${previous}T00:00:00Z`)) / 86400000;
}

export async function recordPointEvent(
  db: PrismaClient,
  input: { userId: string; clientEventId: string; actionKey: PointAction; dayKey: string; sharpMindState?: "fresh" | "warming" }
) {
  return db.$transaction((tx) => recordPointEventInTransaction(tx, input));
}

export async function recordPointEventInTransaction(
  tx: Prisma.TransactionClient,
  input: { userId: string; clientEventId: string; actionKey: PointAction; dayKey: string; sharpMindState?: "fresh" | "warming" }
) {
  await tx.$queryRaw`SELECT pg_advisory_xact_lock(hashtext(${input.userId}))`;
  const duplicate = await tx.pointsEvent.findUnique({
    where: { userId_clientEventId: { userId: input.userId, clientEventId: input.clientEventId } }
  });
  if (duplicate) return { accepted: true, duplicate: true, pointsAwarded: duplicate.points };

  const count = await tx.pointsEvent.count({
    where: { userId: input.userId, dayKey: input.dayKey, actionKey: input.actionKey }
  });
  if (!canAward(input.actionKey, count)) return { accepted: false, duplicate: false, pointsAwarded: 0 };

  const points = pointAward(input.actionKey, input.sharpMindState === "warming" ? 1 : count);
  await tx.pointsEvent.create({
    data: { userId: input.userId, clientEventId: input.clientEventId, actionKey: input.actionKey, dayKey: input.dayKey, points }
  });
  const user = await tx.user.findUniqueOrThrow({
    where: { id: input.userId },
    select: { points: true, streak: true, lastActiveDay: true, graceWeekKey: true }
  });
  let streak = user.streak;
  let graceWeekKey = user.graceWeekKey;
  if (user.lastActiveDay !== input.dayKey) {
    if (user.lastActiveDay === null) streak = 1;
    else {
      const difference = dayDifference(user.lastActiveDay, input.dayKey);
      if (difference === 1) streak += 1;
      else if (difference === 2 && user.streak > 0 && user.graceWeekKey !== isoWeekKey(input.dayKey)) {
        streak += 1;
        graceWeekKey = isoWeekKey(input.dayKey);
      } else if (difference > 0) streak = 1;
    }
    if (user.lastActiveDay === null || dayDifference(user.lastActiveDay, input.dayKey) > 0) {
      await tx.user.update({
        where: { id: input.userId },
        data: { points: { increment: points }, streak, lastActiveDay: input.dayKey, graceWeekKey }
      });
    } else {
      await tx.user.update({ where: { id: input.userId }, data: { points: { increment: points } } });
    }
  } else {
    await tx.user.update({ where: { id: input.userId }, data: { points: { increment: points } } });
  }
  return { accepted: true, duplicate: false, pointsAwarded: points };
}
