-- Add explicit per-conversation chat request & permission state
ALTER TABLE "Conversation"
ADD COLUMN "status" TEXT NOT NULL DEFAULT 'accepted',
ADD COLUMN "requestedById" UUID,
ADD COLUMN "introNote" TEXT;

CREATE INDEX "Conversation_status_updatedAt_idx" ON "Conversation"("status", "updatedAt");
