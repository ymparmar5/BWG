import { PrismaClient } from "@prisma/client";
import { getPlans } from "../src/modules/billing-service";

const prisma = new PrismaClient();
const initialDomains = [
  "pornhub.com",
  "xvideos.com",
  "xnxx.com",
  "xhamster.com",
  "redtube.com",
  "youporn.com",
  "sex.com",
  "brazzers.com"
];

async function main() {
  const plans = getPlans();
  await prisma.subscriptionPlan.updateMany({
    where: { id: { notIn: plans.map((plan) => plan.id) } },
    data: { enabled: false }
  });
  for (const [index, plan] of plans.entries()) {
    await prisma.subscriptionPlan.upsert({
      where: { id: plan.id },
      create: { ...plan, sortOrder: index },
      update: { name: plan.name, priceLabel: plan.priceLabel, subtitle: plan.subtitle, durationDays: plan.durationDays, enabled: true, sortOrder: index }
    });
  }
  await prisma.blocklistPack.upsert({
    where: { id: 1 },
    create: { id: 1, version: 1, domains: initialDomains },
    update: {}
  });
}

main()
  .catch((error: unknown) => {
    console.error(JSON.stringify({
      level: "error",
      event: "seed_failed",
      error: error instanceof Error ? error.name : "UnknownError"
    }));
    process.exitCode = 1;
  })
  .finally(async () => prisma.$disconnect());
