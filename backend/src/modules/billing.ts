import { Router } from "express";
import { z } from "zod";
import { config } from "../config";
import { Prisma } from "@prisma/client";
import { prisma } from "../db";
import { asyncRoute, HttpError, requireUser } from "./common";
import { createVerifier, getPlan, getPlans, subscriptionState } from "./billing-service";
import { bearerAuth, hashToken, requireAdminKey } from "./security";
import { assignUniqueUsername } from "./usernames";

export const billingRouter = Router();

billingRouter.get("/plans", asyncRoute(async (_req, res) => {
  const plans = await prisma.subscriptionPlan.findMany({
    where: { enabled: true },
    orderBy: { sortOrder: "asc" },
    select: { id: true, name: true, priceLabel: true, subtitle: true, durationDays: true }
  });
  res.json({ plans: plans.length ? plans : getPlans() });
}));

billingRouter.post("/webhook", requireAdminKey, asyncRoute(async (req, res) => {
  const input = z.object({
    eventId: z.string().min(1).max(200),
    type: z.enum(["renewal", "cancellation", "refund"]),
    payload: z.record(z.string(), z.json())
  }).parse(req.body);
  const purchaseToken = input.payload.purchaseToken;
  const safePayload = { ...input.payload };
  if (typeof purchaseToken === "string") {
    delete safePayload.purchaseToken;
    safePayload.purchaseTokenHash = hashToken(purchaseToken);
  }
  const provider = input.payload.provider === "mock_dev" ? "mock_dev" : "play_billing";
  const processed = await prisma.$transaction(async (tx) => {
    const inserted = await tx.billingEvent.createMany({
      data: [{ eventId: input.eventId, type: input.type, payload: safePayload as Prisma.InputJsonValue }],
      skipDuplicates: true
    });
    if (inserted.count === 0) return false;
    const purchase = typeof purchaseToken === "string"
      ? await tx.purchase.findUnique({
        where: { provider_purchaseTokenHash: { provider, purchaseTokenHash: hashToken(purchaseToken) } }
      })
      : null;
    if (purchase && input.type === "renewal") {
      const expiry = input.payload.expiresAtMs;
      if (typeof expiry === "number" && Number.isSafeInteger(expiry) && expiry > Number(purchase.expiresAtMs)) {
        await tx.purchase.update({ where: { id: purchase.id }, data: { expiresAtMs: BigInt(expiry) } });
        await tx.user.updateMany({
          where: {
            id: purchase.userId,
            subscriptionPlanId: purchase.planId,
            OR: [
              { subscriptionExpiresAt: null },
              { subscriptionExpiresAt: { lt: BigInt(expiry) } }
            ]
          },
          data: { subscriptionExpiresAt: BigInt(expiry) }
        });
      }
    }
    if (purchase && input.type === "refund") {
      await tx.user.updateMany({
        where: {
          id: purchase.userId,
          subscriptionPlanId: purchase.planId,
          subscriptionExpiresAt: purchase.expiresAtMs
        },
        data: {
          subscriptionPlanId: null,
          subscriptionPlanName: null,
          subscriptionPurchasedAt: null,
          subscriptionExpiresAt: null,
          subscriptionSource: null
        }
      });
    }
    return true;
  });
  res.status(processed ? 202 : 200).json({ accepted: processed, duplicate: !processed });
}));

billingRouter.use(bearerAuth);

billingRouter.post("/verify", asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const plans = await prisma.subscriptionPlan.findMany({ where: { enabled: true }, select: { id: true } });
  const input = z.object({
    provider: z.enum(["play_billing", "mock_dev"]),
    planId: z.enum(["monthly", "yearly", "lifetime"]),
    purchaseToken: z.string().min(8).max(4096)
  }).parse(req.body);
  const plan = plans.length
    ? await prisma.subscriptionPlan.findUnique({ where: { id: input.planId } })
    : getPlan(input.planId);
  if (!plan || ("enabled" in plan && !plan.enabled)) {
    throw new HttpError(400, "Unknown or disabled subscription plan");
  }
  if (input.provider === "mock_dev" && config.NODE_ENV === "production") {
    throw new HttpError(403, "Mock billing is disabled in production");
  }
  const verifier = createVerifier(input.provider);
  let verified;
  try {
    verified = await verifier.verify(input.purchaseToken, input.planId);
  } catch (error) {
    if (input.provider === "play_billing") {
      console.error(JSON.stringify({
        level: "error",
        event: "billing_verification_unavailable",
        error: error instanceof Error ? error.name : "UnknownError"
      }));
      throw new HttpError(503, "Purchase verification is temporarily unavailable");
    }
    throw error;
  }
  if (!verified.verified) throw new HttpError(402, "Purchase could not be verified");
  const now = verified.purchasedAtMs ?? Date.now();
  if (!Number.isSafeInteger(now) || now <= 0) throw new HttpError(502, "Billing provider returned an invalid purchase time");
  const expiresAt = plan.durationDays === 0 ? 0 : now + plan.durationDays * 86400000;
  const purchaseTokenHash = hashToken(input.purchaseToken);
  await prisma.$transaction(async (tx) => {
    await tx.$queryRaw`SELECT pg_advisory_xact_lock(hashtext(${input.provider + ":" + purchaseTokenHash}))`;
    const existing = await tx.purchase.findUnique({
      where: { provider_purchaseTokenHash: { provider: input.provider, purchaseTokenHash: hashToken(input.purchaseToken) } },
    });
    if (existing) {
      if (existing.userId !== userId) throw new HttpError(409, "Purchase token has already been claimed");
      if (existing.planId !== plan.id) throw new HttpError(409, "Purchase token is already associated with another plan");
      return;
    }
    await tx.purchase.create({
      data: {
        userId,
        provider: input.provider,
        purchaseTokenHash,
        planId: plan.id,
        purchasedAtMs: BigInt(now),
        expiresAtMs: BigInt(expiresAt)
      }
    });
    await tx.user.update({
      where: { id: userId },
      data: {
        subscriptionPlanId: plan.id,
        subscriptionPlanName: plan.name,
        subscriptionPurchasedAt: BigInt(now),
        subscriptionExpiresAt: BigInt(expiresAt),
        subscriptionSource: input.provider
      }
    });
  });
  const username = await assignUniqueUsername(prisma, userId);
  const user = await prisma.user.findUniqueOrThrow({
    where: { id: userId },
    select: {
      username: true,
      subscriptionPlanId: true,
      subscriptionPlanName: true,
      subscriptionPurchasedAt: true,
      subscriptionExpiresAt: true,
      subscriptionSource: true
    }
  });
  res.json(subscriptionState({ ...user, username }));
}));

billingRouter.get("/status", asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const user = await prisma.user.findUniqueOrThrow({
    where: { id: userId },
    select: {
      username: true,
      subscriptionPlanId: true,
      subscriptionPlanName: true,
      subscriptionPurchasedAt: true,
      subscriptionExpiresAt: true,
      subscriptionSource: true
    }
  });
  res.json(subscriptionState(user));
}));

