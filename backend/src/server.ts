import { createServer } from "node:http";
import { Server } from "socket.io";
import { createApp } from "./app";
import { config } from "./config";
import { prisma } from "./db";

const httpServer = createServer();
const io = new Server(httpServer, {
  cors: {
    origin: config.corsOrigins.length ? config.corsOrigins : false,
    methods: ["GET", "POST"]
  },
  maxHttpBufferSize: 1e6
});
const app = createApp(io);
httpServer.on("request", app);

httpServer.listen(config.PORT, () => {
  console.info(JSON.stringify({ level: "info", event: "server_started", port: config.PORT, environment: config.NODE_ENV }));
});

async function shutdown(signal: string) {
  console.info(JSON.stringify({ level: "info", event: "server_shutdown", signal }));
  io.close(async () => {
    await prisma.$disconnect();
    process.exit(0);
  });
}

process.on("SIGINT", () => void shutdown("SIGINT"));
process.on("SIGTERM", () => void shutdown("SIGTERM"));
