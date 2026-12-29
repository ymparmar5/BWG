import { HttpError } from "./common";

const unsafePatterns = [
  /\b(?:f+u+c+k+|sh[i1]t|b[i1]tch|a[s$]{2}hole|bastard|damn|d[i1]ck|p[u0]ssy|c[u\*]nt)\b/i,
  /\b(?:porn|nudes?|sext(?:ing)?|onlyfans|rape|sexual|horny|hentai|sexcam|blowjob|handjob|masturbat(?:e|ion))\b/i,
  /\b(?:kill yourself|go die|self[- ]?harm)\b/i
];
const urlPattern = /(?:https?:\/\/|www\.)\S+|\b(?:[a-z0-9-]+\.)+(?:com|net|org|io|co|me|app|xyz|info|dev|gg|ly|ee|be|gl|ru|tk|in|tv|uk|cc|to|sh|is)(?:\/\S*)?/i;

export function assertSafeText(text: string): void {
  if (unsafePatterns.some((pattern) => pattern.test(text)) || urlPattern.test(text)) {
    throw new HttpError(422, "This message could not be shared. Remove unsafe language or links and try again.");
  }
}
