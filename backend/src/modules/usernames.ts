import { randomInt } from "node:crypto";
import { PrismaClient } from "@prisma/client";

const adjectives = ["calm", "steady", "quiet", "clear", "sharp", "still", "bright", "deep", "pure", "swift", "bold", "wise", "kind", "true", "fresh", "zen", "noble", "lucid"];
const nouns = ["falcon", "pine", "river", "oak", "summit", "compass", "cedar", "lotus", "horizon", "breeze", "owl", "stream", "beacon", "maple", "stone", "wave", "anchor", "peak"];

export function generateUsernameCandidate(random: (max: number) => number = randomInt): string {
  return `${adjectives[random(adjectives.length)]}_${nouns[random(nouns.length)]}_${String(random(9000) + 1000)}`;
}

export async function assignUniqueUsername(db: PrismaClient, userId: string): Promise<string> {
  const existing = await db.user.findUnique({ where: { id: userId }, select: { username: true } });
  if (!existing) throw new Error("Cannot assign username to missing user");
  if (existing.username) return existing.username;

  for (let attempt = 0; attempt < 30; attempt += 1) {
    const candidate = generateUsernameCandidate();
    try {
      const updated = await db.user.updateMany({
        where: { id: userId, username: null },
        data: { username: candidate }
      });
      if (updated.count === 1) return candidate;
      const user = await db.user.findUniqueOrThrow({ where: { id: userId }, select: { username: true } });
      if (user.username) return user.username;
    } catch (error) {
      if ((error as { code?: string }).code !== "P2002") throw error;
    }
  }
  throw new Error("Could not generate a unique username after 30 attempts");
}
