import { config } from "../config";
import { z } from "zod";

export type PlanId = "monthly" | "yearly" | "lifetime";
export interface SubscriptionPlan {
  id: PlanId;
  name: string;
  priceLabel: string;
  subtitle: string;
  durationDays: number;
}

const defaultPlans: SubscriptionPlan[] = [
  { id: "monthly", name: "Monthly", priceLabel: "₹149 / month", subtitle: "30 days access · Demo price", durationDays: 30 },
  { id: "yearly", name: "Yearly", priceLabel: "₹999 / year", subtitle: "365 days access · Best value", durationDays: 365 },
  { id: "lifetime", name: "Lifetime", priceLabel: "₹2,499 once", subtitle: "One-time unlock · Never expires", durationDays: 0 }
];

export function getPlans(): SubscriptionPlan[] {
  if (!config.BILLING_PLANS_JSON) return defaultPlans;
  const parsed: unknown = JSON.parse(config.BILLING_PLANS_JSON);
  const plans = z.array(z.object({
    id: z.enum(["monthly", "yearly", "lifetime"]),
    name: z.string().min(1).max(80),
    priceLabel: z.string().min(1).max(80),
    subtitle: z.string().max(200).default(""),
    durationDays: z.number().int().nonnegative().max(36500)
  })).min(1).parse(parsed);
  if (new Set(plans.map((plan) => plan.id)).size !== plans.length) {
    throw new Error("BILLING_PLANS_JSON plan IDs must be unique");
  }
  return plans;
}

export function getPlan(planId: string): SubscriptionPlan | undefined {
  return getPlans().find((plan) => plan.id === planId);
}

export interface VerifiedPurchase {
  verified: boolean;
  purchasedAtMs?: number;
}

export interface BillingVerifier {
  verify(purchaseToken: string, planId: PlanId): Promise<VerifiedPurchase>;
}

export class PlayBillingVerifier implements BillingVerifier {
  async verify(_purchaseToken: string, _planId: PlanId): Promise<VerifiedPurchase> {
    throw new Error("Google Play Developer API credentials and product mapping are not configured");
  }
}

export class MockDevVerifier implements BillingVerifier {
  async verify(purchaseToken: string, _planId: PlanId): Promise<VerifiedPurchase> {
    if (config.NODE_ENV === "production") throw new Error("Mock billing is disabled in production");
    if (!purchaseToken.startsWith("dev_")) return { verified: false };
    return { verified: true, purchasedAtMs: Date.now() };
  }
}

export function createVerifier(provider: string): BillingVerifier {
  if (provider === "play_billing") return new PlayBillingVerifier();
  if (provider === "mock_dev" && config.NODE_ENV !== "production") return new MockDevVerifier();
  throw new Error("Unsupported or disabled billing provider");
}

export function subscriptionState(user: {
  username: string | null;
  subscriptionPlanId: string | null;
  subscriptionPlanName?: string | null;
  subscriptionPurchasedAt: bigint | null;
  subscriptionExpiresAt: bigint | null;
  subscriptionSource: string | null;
}) {
  const expiresAtMs = Number(user.subscriptionExpiresAt ?? 0n);
  const paid = Boolean(user.subscriptionPlanId && user.subscriptionPlanName && user.subscriptionPurchasedAt && (expiresAtMs === 0 || Date.now() < expiresAtMs));
  return {
    paid,
    planId: paid ? user.subscriptionPlanId : "",
    planName: paid ? user.subscriptionPlanName : "Free",
    username: user.username ?? "",
    purchasedAtMs: paid ? Number(user.subscriptionPurchasedAt) : 0,
    expiresAtMs: paid ? expiresAtMs : 0,
    source: user.subscriptionSource ?? "play_billing"
  };
}
