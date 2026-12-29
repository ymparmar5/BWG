import "dotenv/config";
import { z } from "zod";

const schema = z.object({
  NODE_ENV: z.enum(["development", "test", "production"]).default("development"),
  PORT: z.coerce.number().int().positive().default(3000),
  DATABASE_URL: z.string().min(1).default("postgresql://focus:focus_dev_password@localhost:5432/focus"),
  JWT_ACCESS_SECRET: z.string().min(32).default("local-development-secret-change-before-deploy-32"),
  JWT_ACCESS_TTL: z.string().regex(/^\d+[smhd]$/).default("15m"),
  REFRESH_TOKEN_DAYS: z.coerce.number().int().positive().max(365).default(30),
  CORS_ORIGINS: z.string().default(""),
  ADMIN_API_KEY: z.string().min(16).default("local-development-admin-key-change-before-deploy"),
  BACKUP_ENCRYPTION_KEY: z.string().min(32).default("local-development-backup-encryption-key-change"),
  FIREBASE_SERVICE_ACCOUNT_JSON: z.string().optional().default(""),
  BILLING_PLANS_JSON: z.string().optional().default("")
});

const parsed = schema.parse(process.env);
if (parsed.NODE_ENV === "production") {
  const productionSecrets = {
    JWT_ACCESS_SECRET: parsed.JWT_ACCESS_SECRET,
    ADMIN_API_KEY: parsed.ADMIN_API_KEY,
    BACKUP_ENCRYPTION_KEY: parsed.BACKUP_ENCRYPTION_KEY
  };
  for (const [name, value] of Object.entries(productionSecrets)) {
    if (value.includes("local-development") || value.length < 32) {
      throw new Error(`${name} must be a unique secret of at least 32 characters in production`);
    }
  }
}

export const config = {
  ...parsed,
  corsOrigins: parsed.CORS_ORIGINS.split(",").map((origin) => origin.trim()).filter(Boolean)
};
