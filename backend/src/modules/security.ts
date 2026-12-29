import { createHash, randomBytes, timingSafeEqual } from "node:crypto";
import { NextFunction, Request, Response } from "express";
import jwt from "jsonwebtoken";
import { config } from "../config";
import { HttpError } from "./common";

export interface AccessClaims extends jwt.JwtPayload {
  sub: string;
}

export function createAccessToken(userId: string): string {
  const expiresIn = config.JWT_ACCESS_TTL as NonNullable<jwt.SignOptions["expiresIn"]>;
  return jwt.sign({ sub: userId }, config.JWT_ACCESS_SECRET, { expiresIn });
}

export function verifyAccessToken(token: string): AccessClaims {
  const claims = jwt.verify(token, config.JWT_ACCESS_SECRET);
  if (typeof claims === "string" || typeof claims.sub !== "string") {
    throw new HttpError(401, "Invalid access token");
  }
  return claims as AccessClaims;
}

export function hashToken(token: string): string {
  return createHash("sha256").update(token).digest("hex");
}

export function newRefreshToken(): string {
  return randomBytes(48).toString("base64url");
}

export function bearerAuth(req: Request, _res: Response, next: NextFunction): void {
  const header = req.header("authorization");
  if (!header?.startsWith("Bearer ")) {
    next(new HttpError(401, "Authentication required"));
    return;
  }
  try {
    req.userId = verifyAccessToken(header.slice(7)).sub;
    next();
  } catch {
    next(new HttpError(401, "Invalid or expired access token"));
  }
}

export function requireAdminKey(req: Request, _res: Response, next: NextFunction): void {
  const supplied = Buffer.from(req.header("x-admin-key") ?? "");
  const expected = Buffer.from(config.ADMIN_API_KEY);
  if (supplied.length !== expected.length || !timingSafeEqual(supplied, expected)) {
    next(new HttpError(403, "Forbidden"));
    return;
  }
  next();
}
