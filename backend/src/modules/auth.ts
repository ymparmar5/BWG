import { randomUUID } from "node:crypto";
import bcrypt from "bcryptjs";
import { Router } from "express";
import { z } from "zod";
import { config } from "../config";
import { prisma } from "../db";
import { asyncRoute, HttpError, requireUser, validate } from "./common";
import { bearerAuth, createAccessToken, hashToken, newRefreshToken } from "./security";
import { LEVELS, levelForPoints } from "./points-service";

const router = Router();
const credentials = z.object({
  email: z.string().email().max(254).transform((email) => email.toLowerCase()),
  password: z.string().min(10).max(128)
});
const refreshInput = z.object({ refreshToken: z.string().min(32).max(256) });

async function issueSession(userId: string) {
  const refreshToken = newRefreshToken();
  await prisma.refreshToken.create({
    data: {
      userId,
      familyId: randomUUID(),
      tokenHash: hashToken(refreshToken),
      expiresAt: new Date(Date.now() + config.REFRESH_TOKEN_DAYS * 86400000)
    }
  });
  return { accessToken: createAccessToken(userId), refreshToken };
}

router.post("/register", asyncRoute(async (req, res) => {
  const input = z.object({
    email: z.string().email().max(254).transform((email) => email.toLowerCase()),
    password: z.string().min(10).max(128),
    googleIdToken: z.string().min(20).optional()
  }).parse(req.body);
  if (input.googleIdToken) throw new HttpError(501, "Google sign-in adapter is not configured");
  const passwordHash = await bcrypt.hash(input.password, 12);
  const user = await prisma.user.create({ data: { email: input.email, passwordHash } });
  res.status(201).json({ ...await issueSession(user.id), user: { id: user.id, username: user.username } });
}));

router.post("/login", asyncRoute(async (req, res) => {
  const input = validate(credentials, req.body);
  const user = await prisma.user.findUnique({ where: { email: input.email } });
  if (!user?.passwordHash || !(await bcrypt.compare(input.password, user.passwordHash))) {
    throw new HttpError(401, "Email or password is incorrect");
  }
  res.json({ ...await issueSession(user.id), user: { id: user.id, username: user.username } });
}));

router.post("/refresh", asyncRoute(async (req, res) => {
  const { refreshToken } = validate(refreshInput, req.body);
  const tokenHash = hashToken(refreshToken);
  const saved = await prisma.refreshToken.findUnique({ where: { tokenHash } });
  if (!saved) throw new HttpError(401, "Invalid refresh token");
  if (saved.revokedAt || saved.expiresAt <= new Date()) {
    if (saved.revokedAt) {
      await prisma.refreshToken.updateMany({
        where: { familyId: saved.familyId, revokedAt: null },
        data: { revokedAt: new Date() }
      });
    }
    throw new HttpError(401, "Refresh token expired or revoked");
  }
  const replacement = newRefreshToken();
  const nextHash = hashToken(replacement);
  const rotated = await prisma.$transaction(async (tx) => {
    const updated = await tx.refreshToken.updateMany({
      where: { id: saved.id, revokedAt: null },
      data: { revokedAt: new Date(), replacedBy: nextHash }
    });
    if (updated.count !== 1) {
      await tx.refreshToken.updateMany({
        where: { familyId: saved.familyId, revokedAt: null },
        data: { revokedAt: new Date() }
      });
      return false;
    }
    await tx.refreshToken.create({
      data: {
        userId: saved.userId,
        familyId: saved.familyId,
        tokenHash: nextHash,
        expiresAt: new Date(Date.now() + config.REFRESH_TOKEN_DAYS * 86400000)
      }
    });
    return true;
  });
  if (!rotated) throw new HttpError(401, "Refresh token has already been used");
  res.json({ accessToken: createAccessToken(saved.userId), refreshToken: replacement });
}));

router.post("/logout", asyncRoute(async (req, res) => {
  const { refreshToken } = validate(refreshInput, req.body);
  await prisma.refreshToken.updateMany({
    where: { tokenHash: hashToken(refreshToken), revokedAt: null },
    data: { revokedAt: new Date() }
  });
  res.status(204).end();
}));

export const authRouter = router;

export const meRouter = Router();
meRouter.use(bearerAuth);

meRouter.get("/", asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const user = await prisma.user.findUnique({
    where: { id: userId },
    select: {
      id: true,
      username: true,
      points: true,
      streak: true,
      allowDms: true,
      allowEmailLookup: true,
      showOnLeaderboard: true,
      publicGratitudeByDefault: true,
      subscriptionPlanId: true,
      subscriptionPlanName: true,
      subscriptionPurchasedAt: true,
      subscriptionExpiresAt: true,
      subscriptionSource: true
    }
  });
  if (!user) throw new HttpError(404, "Account not found");
  const { subscriptionState } = await import("./billing-service");
  res.json({
    id: user.id,
    username: user.username ? `@${user.username}` : "",
    level: LEVELS.filter((item) => user.points >= item.points).length,
    title: levelForPoints(user.points),
    points: user.points,
    streak: user.streak,
    subscriptionState: subscriptionState(user),
    privacy: {
      allowDms: user.allowDms,
      allowEmailLookup: user.allowEmailLookup,
      showOnLeaderboard: user.showOnLeaderboard,
      publicGratitudeByDefault: user.publicGratitudeByDefault
    }
  });
}));

meRouter.patch("/privacy", asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const input = z.object({
    allowDms: z.boolean().optional(),
    allowEmailLookup: z.boolean().optional(),
    showOnLeaderboard: z.boolean().optional(),
    publicGratitudeByDefault: z.boolean().optional()
  }).strict().refine((value) => Object.keys(value).length > 0).parse(req.body);
  const data: {
    allowDms?: boolean;
    allowEmailLookup?: boolean;
    showOnLeaderboard?: boolean;
    publicGratitudeByDefault?: boolean;
  } = {};
  if (input.allowDms !== undefined) data.allowDms = input.allowDms;
  if (input.allowEmailLookup !== undefined) data.allowEmailLookup = input.allowEmailLookup;
  if (input.showOnLeaderboard !== undefined) data.showOnLeaderboard = input.showOnLeaderboard;
  if (input.publicGratitudeByDefault !== undefined) data.publicGratitudeByDefault = input.publicGratitudeByDefault;
  const updated = await prisma.user.update({
    where: { id: userId },
    data,
    select: { allowDms: true, allowEmailLookup: true, showOnLeaderboard: true, publicGratitudeByDefault: true }
  });
  res.json(updated);
}));

meRouter.put("/goals", asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const goalSchema = z.object({
    clientGoalId: z.string().trim().min(1).max(80),
    title: z.string().trim().min(1).max(120),
    scheduleLabel: z.string().trim().min(1).max(60),
    targetDays: z.number().int().min(0).max(3650).default(0),
    completedCount: z.number().int().min(0).max(10000).default(0),
    streak: z.number().int().min(0).max(3650).default(0),
    isPublic: z.boolean().default(true)
  });
  const { goals } = z.object({ goals: z.array(goalSchema).max(50) }).parse(req.body);
  for (const g of goals) {
    const { assertSafeText } = await import("./moderation");
    assertSafeText(g.title);
  }
  await prisma.$transaction(async (tx) => {
    await tx.publicGoal.deleteMany({ where: { userId } });
    if (goals.length > 0) {
      await tx.publicGoal.createMany({
        data: goals.map((g) => ({
          userId,
          clientGoalId: g.clientGoalId,
          title: g.title,
          scheduleLabel: g.scheduleLabel,
          targetDays: g.targetDays,
          completedCount: g.completedCount,
          streak: g.streak,
          isPublic: g.isPublic
        }))
      });
    }
  });
  res.json({ synced: goals.length });
}));

meRouter.post("/fcm-token", asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const { token } = z.object({ token: z.string().min(32).max(4096) }).parse(req.body);
  await prisma.fcmToken.upsert({
    where: { token },
    create: { userId, token },
    update: { userId }
  });
  res.status(204).end();
}));

meRouter.delete("/", asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  await prisma.user.delete({ where: { id: userId } });
  res.status(204).end();
}));
