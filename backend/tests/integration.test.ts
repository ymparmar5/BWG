import { describe, expect, it } from "vitest";
import { PrismaClient } from "@prisma/client";
import { assignUniqueUsername } from "../src/modules/usernames";
import { recordPointEvent } from "../src/modules/points-service";

const runIntegration = process.env.RUN_INTEGRATION_TESTS === "1";

describe.skipIf(!runIntegration)("PostgreSQL integration tests", () => {
  it("assigns a unique username and enforces server-side point caps", async () => {
    const prisma = new PrismaClient();
    const email = `it_${Date.now()}@focus.test`;
    try {
      const user = await prisma.user.create({
        data: { email, passwordHash: "integration-test-hash" }
      });
      const handle = await assignUniqueUsername(prisma, user.id);
      expect(handle).toMatch(/^[a-z]+_[a-z]+_\d{4}$/);

      const dayKey = new Date().toISOString().slice(0, 10);
      const first = await recordPointEvent(prisma, {
        userId: user.id,
        clientEventId: `00000000-0000-4000-8000-${String(Date.now()).slice(-12)}`,
        actionKey: "journal",
        dayKey
      });
      const second = await recordPointEvent(prisma, {
        userId: user.id,
        clientEventId: `11111111-1111-4111-8111-${String(Date.now()).slice(-12)}`,
        actionKey: "journal",
        dayKey
      });
      expect(first.accepted).toBe(true);
      expect(first.pointsAwarded).toBe(10);
      expect(second.accepted).toBe(false);
    } finally {
      await prisma.user.deleteMany({ where: { email } });
      await prisma.$disconnect();
    }
  });
});
