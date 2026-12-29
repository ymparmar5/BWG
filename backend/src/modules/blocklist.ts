import { createHash } from "node:crypto";
import { Router } from "express";
import { z } from "zod";
import { prisma } from "../db";
import { asyncRoute, HttpError } from "./common";
import { requireAdminKey } from "./security";

const protectedAdultDomains = [
  "pornhub.com",
  "xvideos.com",
  "xnxx.com",
  "xhamster.com",
  "redtube.com",
  "youporn.com",
  "sex.com",
  "brazzers.com"
];

export const blocklistRouter = Router();
export const adminBlocklistRouter = Router();

blocklistRouter.get("/latest", asyncRoute(async (_req, res) => {
  const pack = await prisma.blocklistPack.findUnique({ where: { id: 1 } });
  const domains = [...new Set([...protectedAdultDomains, ...(pack?.domains ?? [])])].sort();
  const updatedAt = pack?.updatedAt ?? new Date(0);
  const sha256 = createHash("sha256").update(domains.join("\n")).digest("hex");
  res.json({ version: pack?.version ?? 1, updatedAt: updatedAt.getTime(), domains, sha256 });
}));

adminBlocklistRouter.post("/", requireAdminKey, asyncRoute(async (req, res) => {
  const input = z.object({
    version: z.number().int().positive(),
    domains: z.array(z.string().trim().toLowerCase().regex(/^(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$/)).max(10000)
  }).parse(req.body);
  const pack = await prisma.$transaction(async (tx) => {
    await tx.$queryRaw`SELECT pg_advisory_xact_lock(hashtext('focus-blocklist'))`;
    const current = await tx.blocklistPack.findUnique({ where: { id: 1 } });
    if (current && input.version <= current.version) throw new HttpError(409, "Blocklist version must increase");
    const domains = [...new Set([...(current?.domains ?? []), ...input.domains])].sort();
    return tx.blocklistPack.upsert({
      where: { id: 1 },
      create: { id: 1, version: input.version, domains },
      update: { version: input.version, domains }
    });
  });
  res.status(201).json({ version: pack.version, domainCount: pack.domains.length, updatedAt: pack.updatedAt.getTime() });
}));
