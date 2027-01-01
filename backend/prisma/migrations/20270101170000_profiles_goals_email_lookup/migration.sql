-- Add exact-match email lookup privacy setting and shareable PublicGoal table
ALTER TABLE "User"
ADD COLUMN "allowEmailLookup" BOOLEAN NOT NULL DEFAULT true;

CREATE TABLE "PublicGoal" (
    "id" UUID NOT NULL,
    "userId" UUID NOT NULL,
    "clientGoalId" TEXT NOT NULL,
    "title" TEXT NOT NULL,
    "scheduleLabel" TEXT NOT NULL,
    "targetDays" INTEGER NOT NULL DEFAULT 0,
    "completedCount" INTEGER NOT NULL DEFAULT 0,
    "streak" INTEGER NOT NULL DEFAULT 0,
    "isPublic" BOOLEAN NOT NULL DEFAULT true,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,

    CONSTRAINT "PublicGoal_pkey" PRIMARY KEY ("id")
);

CREATE UNIQUE INDEX "PublicGoal_userId_clientGoalId_key" ON "PublicGoal"("userId", "clientGoalId");
CREATE INDEX "PublicGoal_userId_isPublic_idx" ON "PublicGoal"("userId", "isPublic");

ALTER TABLE "PublicGoal"
ADD CONSTRAINT "PublicGoal_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
