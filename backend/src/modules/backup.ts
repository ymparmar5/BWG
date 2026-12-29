import { Router } from "express";
import { z } from "zod";
import { prisma } from "../db";
import { asyncRoute, HttpError, requireUser } from "./common";
import { bearerAuth } from "./security";
import { decryptBackup, encryptBackup, sanitizeBackup } from "./backup-crypto";
import { subscriptionState } from "./billing-service";

export const backupRouter = Router();
backupRouter.use(bearerAuth);

const backupSchema = z.record(z.string(), z.unknown()).superRefine((value, context) => {
  if (value.schemaVersion !== 1) {
    context.addIssue({ code: "custom", path: ["schemaVersion"], message: "schemaVersion must be 1" });
  }
  if (value.app !== undefined && value.app !== "Focus") {
    context.addIssue({ code: "custom", path: ["app"], message: "app must be Focus" });
  }
  for (const key of ["journalNotes", "todos", "blockProfiles", "gratitudeWins", "customBlockedDomains", "whitelistedApps", "blockedApps", "hiddenApps", "favorites"]) {
    if (value[key] !== undefined && !Array.isArray(value[key])) {
      context.addIssue({ code: "custom", path: [key], message: `${key} must be an array` });
    }
  }
  for (const key of ["activeExperimentJson", "subscriptionStateJson"]) {
    if (value[key] !== undefined && typeof value[key] !== "string") {
      context.addIssue({ code: "custom", path: [key], message: `${key} must be a string` });
    }
  }
  if (Array.isArray(value.customBlockedDomains)) {
    if (value.customBlockedDomains.length > 50000 || value.customBlockedDomains.some((domain) =>
      typeof domain !== "string" || !/^(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$/i.test(domain.trim())
    )) {
      context.addIssue({ code: "custom", path: ["customBlockedDomains"], message: "customBlockedDomains must contain valid domain names" });
    }
  }
  if (value.homeSettings !== undefined && (!value.homeSettings || typeof value.homeSettings !== "object" || Array.isArray(value.homeSettings))) {
    context.addIssue({ code: "custom", path: ["homeSettings"], message: "homeSettings must be an object" });
  }
});

backupRouter.get("/latest", asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const snapshot = await prisma.backupSnapshot.findFirst({
    where: { userId },
    orderBy: { createdAt: "desc" },
    select: { ciphertext: true, iv: true, authTag: true }
  });
  if (!snapshot) {
    res.status(204).end();
    return;
  }
  const parsed = sanitizeBackup(JSON.parse(decryptBackup(snapshot))) as Record<string, unknown>;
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
  parsed.subscriptionStateJson = JSON.stringify(subscriptionState(user));
  res.json(parsed);
}));

backupRouter.put("/latest", asyncRoute(async (req, res) => {
  const userId = requireUser(req);
  const input = backupSchema.parse(req.body);
  const sanitized = sanitizeBackup(input) as Record<string, unknown>;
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
  sanitized.subscriptionStateJson = JSON.stringify(subscriptionState(user));
  if (Array.isArray(sanitized.customBlockedDomains)) {
    if (!sanitized.customBlockedDomains.every((item): item is string => typeof item === "string")) {
      throw new HttpError(400, "customBlockedDomains must contain strings");
    }
  }
  await prisma.$transaction(async (tx) => {
    await tx.$queryRaw`SELECT pg_advisory_xact_lock(hashtext(${userId + ":backup"}))`;
    const existing = await tx.backupSnapshot.findFirst({
      where: { userId },
      orderBy: [{ createdAt: "desc" }, { id: "desc" }],
      select: { ciphertext: true, iv: true, authTag: true }
    });
    if (Array.isArray(sanitized.customBlockedDomains)) {
      sanitized.customBlockedDomains = [...new Set(sanitized.customBlockedDomains.map((item) => item.trim().toLowerCase()))];
    }
    if (Array.isArray(sanitized.customBlockedDomains) && existing) {
      const previous = JSON.parse(decryptBackup(existing)) as Record<string, unknown>;
      const domains = new Set([
        ...(Array.isArray(previous.customBlockedDomains) ? previous.customBlockedDomains.filter((item): item is string => typeof item === "string") : []),
        ...sanitized.customBlockedDomains
      ]);
      sanitized.customBlockedDomains = [...domains];
    }
    const plaintext = JSON.stringify(sanitized);
    if (Buffer.byteLength(plaintext, "utf8") > 5 * 1024 * 1024) throw new HttpError(413, "Backup exceeds the 5 MB limit");
    const encrypted = encryptBackup(plaintext);
    await tx.backupSnapshot.create({ data: { userId, ...encrypted } });
    const oldSnapshots = await tx.backupSnapshot.findMany({
      where: { userId },
      orderBy: [{ createdAt: "desc" }, { id: "desc" }],
      skip: 2,
      select: { id: true }
    });
    if (oldSnapshots.length > 0) {
      await tx.backupSnapshot.deleteMany({ where: { id: { in: oldSnapshots.map((snapshot) => snapshot.id) } } });
    }
  });
  res.status(204).end();
}));
