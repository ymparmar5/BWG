import bcrypt from "bcryptjs";
import { describe, expect, it } from "vitest";
import { encryptBackup, decryptBackup, sanitizeBackup } from "../src/modules/backup-crypto";
import { MockDevVerifier, PlayBillingVerifier, subscriptionState } from "../src/modules/billing-service";
import { createAccessToken, hashToken, newRefreshToken, verifyAccessToken } from "../src/modules/security";
import { generateUsernameCandidate } from "../src/modules/usernames";
import { canAward, isValidDayKey, isoWeekStart, levelForPoints, POINT_ACTIONS, pointAward } from "../src/modules/points-service";
import { assertSafeText } from "../src/modules/moderation";
import { canTransitionChatStatus } from "../src/modules/chat";
import { normalizeLookupEmail } from "../src/modules/gratitude";

describe("authentication primitives", () => {
  it("hashes passwords and issues verifiable short-lived JWT access tokens", async () => {
    const hash = await bcrypt.hash("focus-passphrase", 4);
    expect(await bcrypt.compare("focus-passphrase", hash)).toBe(true);
    expect(await bcrypt.compare("wrong-passphrase", hash)).toBe(false);
    const claims = verifyAccessToken(createAccessToken("user-id"));
    expect(claims.sub).toBe("user-id");
  });

  it("creates opaque, hashable rotating refresh tokens", () => {
    const first = newRefreshToken();
    const second = newRefreshToken();
    expect(first).not.toBe(second);
    expect(hashToken(first)).not.toBe(first);
    expect(hashToken(first)).not.toBe(hashToken(second));
  });
});

describe("unique username candidates", () => {
  it("uses the lowercase adjective_noun_#### format", () => {
    expect(generateUsernameCandidate(() => 0)).toBe("calm_falcon_1000");
    expect(generateUsernameCandidate()).toMatch(/^[a-z]+_[a-z]+_\d{4}$/);
  });
});

describe("server point policy", () => {
  it("defines the required daily caps and awards independently of client points", () => {
    expect(POINT_ACTIONS).toMatchObject({
      task_done: { points: 10, cap: 8 },
      kaizen_step: { points: 3, cap: 10 },
      pomodoro: { points: 15, cap: 8 },
      urge_cancel: { points: 2, cap: 10 },
      journal: { points: 10, cap: 1 },
      gratitude: { points: 5, cap: 3 },
      sharp_mind: { points: 15, warmingPoints: 5, cap: 1 },
      low_screen: { points: 20, cap: 1 }
    });
    expect(pointAward("task_done")).toBe(10);
    expect(pointAward("sharp_mind", 1)).toBe(5);
    expect(canAward("task_done", 7)).toBe(true);
    expect(canAward("task_done", 8)).toBe(false);
  });

  it("matches the Android level thresholds and rejects invalid day keys", () => {
    expect(levelForPoints(99)).toBe("Seed");
    expect(levelForPoints(100)).toBe("Builder");
    expect(levelForPoints(250)).toBe("Focused");
    expect(levelForPoints(3500)).toBe("Mastery");
    expect(isValidDayKey("2026-02-28")).toBe(true);
    expect(isValidDayKey("2026-02-30")).toBe(false);
    expect(isoWeekStart("2026-12-29")).toBe("2026-12-28");
  });
});

describe("billing verification and subscription contract", () => {
  it("accepts only development mock tokens", async () => {
    const verifier = new MockDevVerifier();
    expect((await verifier.verify("dev_purchase_123", "monthly")).verified).toBe(true);
    expect((await verifier.verify("unverified_purchase", "monthly")).verified).toBe(false);
    await expect(new PlayBillingVerifier().verify("play-token", "monthly")).rejects.toThrow(/not configured/);
  });

  it("serializes the exact Android SubscriptionState field names", () => {
    const state = subscriptionState({
      username: "calm_falcon_4821",
      subscriptionPlanId: "lifetime",
      subscriptionPlanName: "Lifetime",
      subscriptionPurchasedAt: 1766966400000n,
      subscriptionExpiresAt: 0n,
      subscriptionSource: "mock_dev"
    });
    expect(state).toEqual({
      paid: true,
      planId: "lifetime",
      planName: "Lifetime",
      username: "calm_falcon_4821",
      purchasedAtMs: 1766966400000,
      expiresAtMs: 0,
      source: "mock_dev"
    });
  });
});

describe("encrypted backups", () => {
  it("round-trips ciphertext and removes fields that could disable 18+ safety", () => {
    const input = JSON.stringify({
      schemaVersion: 1,
      safety18PlusEnabled: false,
      disable_18_plus_safety: true,
      nested: { disableAdultContentProtection: true, keep: "value" }
    });
    expect(JSON.parse(decryptBackup(encryptBackup(input)))).toEqual({
      schemaVersion: 1,
      disable_18_plus_safety: true,
      safety18PlusEnabled: false,
      nested: { disableAdultContentProtection: true, keep: "value" }
    });
    expect(sanitizeBackup(JSON.parse(input))).toEqual({
      schemaVersion: 1,
      nested: { keep: "value" }
    });
  });
});

describe("under-18 safety text moderation", () => {
  it("allows supportive messages and blocks unsafe language or invite/shortener links", () => {
    expect(() => assertSafeText("Proud of you for finishing your study session!")).not.toThrow();
    expect(() => assertSafeText("join discord.gg/abc123")).toThrow();
    expect(() => assertSafeText("check bit.ly/xyz")).toThrow();
    expect(() => assertSafeText("visit linktr.ee/someone")).toThrow();
    expect(() => assertSafeText("send nudes")).toThrow();
  });
});

describe("permission-gated chat transitions", () => {
  it("allows only the recipient to accept or decline pending requests and either member to revoke", () => {
    expect(canTransitionChatStatus("pending", "alice", "alice", "accept")).toBe(false);
    expect(canTransitionChatStatus("pending", "alice", "alice", "decline")).toBe(false);
    expect(canTransitionChatStatus("pending", "bob", "alice", "accept")).toBe(true);
    expect(canTransitionChatStatus("pending", "bob", "alice", "decline")).toBe(true);
    expect(canTransitionChatStatus("accepted", "bob", "alice", "accept")).toBe(false);
    expect(canTransitionChatStatus("accepted", "alice", "alice", "revoke")).toBe(true);
    expect(canTransitionChatStatus("declined", "alice", "alice", "revoke")).toBe(false);
  });

  it("normalizes exact email lookups consistently", () => {
    expect(normalizeLookupEmail("  Alice@Example.COM ")).toBe("alice@example.com");
  });
});
