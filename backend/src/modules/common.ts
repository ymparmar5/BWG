import { NextFunction, Request, RequestHandler, Response } from "express";
import { ZodError, ZodType } from "zod";
import { prisma } from "../db";

declare global {
  namespace Express {
    interface Request {
      userId?: string;
      requestId?: string;
    }
  }
}

export class HttpError extends Error {
  constructor(public readonly status: number, message: string) {
    super(message);
  }
}

export function asyncRoute(handler: (req: Request, res: Response) => Promise<unknown>): RequestHandler {
  return (req, res, next) => {
    void handler(req, res).catch(next);
  };
}

export function validate<T>(schema: ZodType<T>, value: unknown): T {
  return schema.parse(value);
}

export function requireUser(req: Request): string {
  if (!req.userId) throw new HttpError(401, "Authentication required");
  return req.userId;
}

export function errorHandler(error: unknown, req: Request, res: Response, _next: NextFunction): void {
  if (error instanceof ZodError) {
    res.status(400).json({ error: "Invalid request", details: error.issues.map((issue) => ({
      path: issue.path.join("."),
      message: issue.message
    })) });
    return;
  }
  if (error instanceof HttpError) {
    res.status(error.status).json({ error: error.message });
    return;
  }
  const requestError = error as { status?: number; type?: string };
  if (requestError.status === 413) {
    res.status(413).json({ error: "Request body exceeds the allowed size" });
    return;
  }
  if (requestError.status === 400 && requestError.type === "entity.parse.failed") {
    res.status(400).json({ error: "Invalid JSON request" });
    return;
  }
  const known = error as { code?: string; message?: string };
  if (known.code === "P2002") {
    res.status(409).json({ error: "A record with that value already exists" });
    return;
  }
  if (known.code === "P2025") {
    res.status(404).json({ error: "Record not found" });
    return;
  }
  console.error(JSON.stringify({
    level: "error",
    requestId: req.requestId,
    method: req.method,
    path: req.path,
    errorCode: known.code ?? "UNEXPECTED"
  }));
  res.status(500).json({ error: "Internal server error" });
}

export function pathParam(value: string | string[] | undefined, name: string): string {
  if (typeof value !== "string") throw new HttpError(400, `Invalid ${name}`);
  return value;
}

export async function areBlocked(userA: string, userB: string): Promise<boolean> {
  return Boolean(await prisma.userBlock.findFirst({
    where: {
      OR: [
        { blockerId: userA, blockedId: userB },
        { blockerId: userB, blockedId: userA }
      ]
    },
    select: { blockerId: true }
  }));
}

export async function assertNotBlocked(userA: string, userB: string): Promise<void> {
  if (await areBlocked(userA, userB)) throw new HttpError(403, "This interaction is unavailable");
}

export function pageLimit(value: unknown, fallback: number, maximum: number): number {
  const number = Number(value ?? fallback);
  return Number.isInteger(number) ? Math.min(Math.max(number, 1), maximum) : fallback;
}
