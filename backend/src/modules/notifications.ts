import { cert, getApps, initializeApp } from "firebase-admin/app";
import { getMessaging } from "firebase-admin/messaging";
import { config } from "../config";
import { prisma } from "../db";

let firebaseReady = false;
if (config.FIREBASE_SERVICE_ACCOUNT_JSON) {
  try {
    const serviceAccount = JSON.parse(config.FIREBASE_SERVICE_ACCOUNT_JSON) as Record<string, unknown>;
    if (getApps().length === 0) initializeApp({ credential: cert(serviceAccount as Parameters<typeof cert>[0]) });
    firebaseReady = true;
  } catch (error) {
    console.error(JSON.stringify({ level: "error", message: "Invalid Firebase configuration", error: error instanceof Error ? error.name : "UnknownError" }));
  }
}

export async function notifyUser(userId: string, title: string, body: string): Promise<void> {
  if (!firebaseReady) return;
  const devices = await prisma.fcmToken.findMany({ where: { userId }, select: { token: true } });
  if (devices.length === 0) return;
  for (let offset = 0; offset < devices.length; offset += 500) {
    const batch = devices.slice(offset, offset + 500);
    const response = await getMessaging().sendEachForMulticast({
      tokens: batch.map((device) => device.token),
      notification: { title, body },
      data: { type: "chat_message" }
    });
    const invalidTokens = response.responses.flatMap((result, index) =>
      !result.success && result.error?.code === "messaging/registration-token-not-registered" ? [batch[index]!.token] : []
    );
    if (invalidTokens.length > 0) await prisma.fcmToken.deleteMany({ where: { token: { in: invalidTokens } } });
  }
}
