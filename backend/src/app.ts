import crypto from "node:crypto";
import cors from "cors";
import express from "express";
import { rateLimit } from "express-rate-limit";
import helmet from "helmet";
import swaggerUi from "swagger-ui-express";
import { Server } from "socket.io";
import { config } from "./config";
import { authRouter, meRouter } from "./modules/auth";
import { backupRouter } from "./modules/backup";
import { adminBlocklistRouter, blocklistRouter } from "./modules/blocklist";
import { createChatRouter, registerChatSockets } from "./modules/chat";
import { errorHandler } from "./modules/common";
import { HttpError } from "./modules/common";
import { billingRouter } from "./modules/billing";
import { gratitudeRouter, usersRouter } from "./modules/gratitude";
import { leaderboardRouter, pointsRouter } from "./modules/points";
import { safetyRouter } from "./modules/safety";

const response = { "200": { description: "Successful response" }, "400": { description: "Invalid request" }, "401": { description: "Authentication required" } };
const openApi = {
  openapi: "3.1.0",
  info: {
    title: "Focus API",
    version: "1.0.0",
    description: "Privacy-first REST and text-only real-time chat API for Focus."
  },
  servers: [{ url: "/" }],
  components: {
  securitySchemes: {
    bearerAuth: { type: "http", scheme: "bearer", bearerFormat: "JWT" },
    adminKey: { type: "apiKey", in: "header", name: "X-Admin-Key" }
  }
  },
  paths: {
    "/health": { get: { responses: response } },
    "/api/auth/register": { post: { responses: { ...response, "201": { description: "Account created" } } } },
    "/api/auth/login": { post: { responses: response } },
    "/api/auth/refresh": { post: { responses: response } },
    "/api/auth/logout": { post: { responses: { "204": { description: "Session revoked" }, "400": { description: "Invalid request" } } } },
    "/api/me": { get: { security: [{ bearerAuth: [] }], responses: response }, delete: { security: [{ bearerAuth: [] }], responses: { "204": { description: "Account deleted" }, "401": { description: "Authentication required" } } } },
    "/api/me/privacy": { patch: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/me/goals": { put: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/me/fcm-token": { post: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/billing/plans": { get: { responses: response } },
    "/api/billing/verify": { post: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/billing/status": { get: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/billing/webhook": { post: { security: [{ adminKey: [] }], responses: response } },
    "/api/points/sync": { post: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/leaderboard": { get: { responses: response } },
    "/api/users/lookup": { get: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/users/{username}/profile": { get: { responses: response } },
    "/api/gratitude": { post: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/gratitude/feed": { get: { responses: response } },
    "/api/gratitude/{id}": { patch: { security: [{ bearerAuth: [] }], responses: response }, delete: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/gratitude/{id}/react": { post: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/chat/conversations": { get: { security: [{ bearerAuth: [] }], responses: response }, post: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/chat/conversations/{id}/accept": { post: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/chat/conversations/{id}/decline": { post: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/chat/conversations/{id}/permission": { delete: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/chat/conversations/{id}/messages": { get: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/chat/conversations/{id}/read": { post: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/safety/block": { post: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/safety/block/{username}": { delete: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/safety/blocks": { get: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/safety/report": { post: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/backup/latest": { get: { security: [{ bearerAuth: [] }], responses: response }, put: { security: [{ bearerAuth: [] }], responses: response } },
    "/api/blocklist/latest": { get: { responses: response } },
    "/api/admin/blocklist": { post: { security: [{ adminKey: [] }], responses: response } }
  }
};

export function createApp(io: Server) {
  const app = express();
  app.disable("x-powered-by");
  app.use(helmet());
  app.use(cors({
    origin(origin, callback) {
      if (!origin || config.corsOrigins.includes(origin)) {
        callback(null, true);
      } else {
        callback(new HttpError(403, "Origin is not allowed by CORS"));
      }
    }
  }));
  app.use((req, res, next) => {
    req.requestId = crypto.randomUUID();
    res.setHeader("x-request-id", req.requestId);
    const started = Date.now();
    res.on("finish", () => {
      console.info(JSON.stringify({
        level: "info",
        requestId: req.requestId,
        method: req.method,
        path: req.path,
        status: res.statusCode,
        durationMs: Date.now() - started
      }));
    });
    next();
  });
  app.use("/api/backup", express.json({ limit: "5mb", strict: true }));
  app.use(express.json({ limit: "256kb", strict: true }));

  const apiLimiter = rateLimit({
    windowMs: 15 * 60 * 1000,
    limit: 300,
    standardHeaders: "draft-8",
    legacyHeaders: false
  });
  const authLimiter = rateLimit({
    windowMs: 15 * 60 * 1000,
    limit: 10,
    standardHeaders: "draft-8",
    legacyHeaders: false,
    message: { error: "Too many authentication attempts; try again later" }
  });

  const lookupLimiter = rateLimit({
    windowMs: 15 * 60 * 1000,
    limit: 20,
    standardHeaders: "draft-8",
    legacyHeaders: false,
    message: { error: "Too many user lookup attempts; try again later" }
  });
  app.get("/health", async (_req, res) => {
    try {
      await import("./db").then(({ prisma }) => prisma.$queryRaw`SELECT 1`);
      res.json({ status: "ok", database: "connected", uptimeSeconds: Math.floor(process.uptime()) });
    } catch (error) {
      console.error(JSON.stringify({
        level: "error",
        event: "health_database_failed",
        error: error instanceof Error ? error.name : "UnknownError"
      }));
      res.status(503).json({ status: "degraded", database: "unavailable", uptimeSeconds: Math.floor(process.uptime()) });
    }
  });
  app.use("/docs", swaggerUi.serve, swaggerUi.setup(openApi));
  app.use("/api", apiLimiter);
  app.use("/api/auth/register", authLimiter);
  app.use("/api/auth/login", authLimiter);
  app.use("/api/auth", authRouter);
  app.use("/api/me", meRouter);
  app.use("/api/billing", billingRouter);
  app.use("/api/points", pointsRouter);
  app.use("/api/leaderboard", leaderboardRouter);
  app.use("/api/users/lookup", lookupLimiter);
  app.use("/api/users", usersRouter);
  app.use("/api/gratitude", gratitudeRouter);
  app.use("/api/chat", createChatRouter(io));
  app.use("/api/safety", safetyRouter);
  app.use("/api/backup", backupRouter);
  app.use("/api/blocklist", blocklistRouter);
  app.use("/api/admin/blocklist", adminBlocklistRouter);
  app.use((_req, res) => res.status(404).json({ error: "Not found" }));
  app.use(errorHandler);
  registerChatSockets(io);
  return app;
}
