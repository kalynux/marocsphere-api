import { createHash, timingSafeEqual } from "node:crypto";
import { createServer, type IncomingMessage, type Server, type ServerResponse } from "node:http";
import type { Boussole } from "./boussole.ts";
import { Meter } from "./brain/meter.ts";
import { AssistantRequest } from "./contract.ts";

/** 20 messages of history, each up to 20 000 characters, fit well inside. */
const MAX_BODY_BYTES = 2_000_000;

export interface ServerOptions {
  webhookSecret: string;
  answerTimeoutMs: number;
  /** Answers written at the same time; one more is refused at once, before any call to the model. */
  maxActive: number;
}

class HttpError extends Error {
  readonly status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

/** The webhooks of `docs/n8n/N8N-CONTRACT.md`. Any answer that is not 2xx reads as "unavailable" in the API. */
export function createEngineServer(boussole: Boussole, options: ServerOptions): Server {
  let active = 0;
  return createServer(async (req, res) => {
    const started = Date.now();
    const meter = new Meter();
    const path = new URL(req.url ?? "/", "http://engine").pathname;
    const requestId = String(req.headers["x-request-id"] ?? "-").replace(/[^\w-]/g, "").slice(0, 64);
    try {
      if (req.method === "GET" && path === "/healthz") return send(res, 200, { status: "ok" });
      if (req.method !== "POST" || !path.startsWith("/webhook/")) throw new HttpError(404, "Not found");
      if (!sameSecret(req.headers["x-webhook-secret"], options.webhookSecret)) throw new HttpError(401, "Wrong secret");
      if (path === "/webhook/pricing") throw new HttpError(501, "Price predictions are not built yet");
      if (path !== "/webhook/assistant") throw new HttpError(404, "Not found");
      const request = AssistantRequest.safeParse(await readJson(req));
      if (!request.success) throw new HttpError(400, "The body does not follow the contract");
      if (active >= options.maxActive) {
        console.warn(`assistant ${requestId} refused: ${active} answers in progress`);
        throw new HttpError(503, "Too many answers in progress");
      }
      active++;
      const answer = await withDeadline(options.answerTimeoutMs, (signal) => boussole.answer(request.data, signal, meter))
        .finally(() => { active--; });
      send(res, 200, answer);
      // Ids and figures only: never what the traveller wrote.
      console.info(`assistant ${requestId} intent=${answer.intent} days=${answer.itinerary?.days.length ?? 0} ${Date.now() - started}ms ${meter}`);
    } catch (error) {
      const status = error instanceof HttpError ? error.status : 502;
      if (status === 502) {
        console.error(`assistant ${requestId} failed after ${Date.now() - started}ms ${meter}:`, reason(error));
      }
      send(res, status, { error: error instanceof HttpError ? error.message : "The engine could not answer" });
    }
  });
}

/** The SDK's and the schemas' errors quote the model's text, which can repeat the traveller's: their class is enough. */
function reason(error: unknown): string {
  if (!(error instanceof Error)) return "unknown";
  return error.constructor === Error ? error.message : `${error.constructor.name} ${"status" in error ? String(error.status) : ""}`;
}

async function withDeadline<T>(ms: number, work: (signal: AbortSignal) => Promise<T>): Promise<T> {
  const deadline = new AbortController();
  let timer: NodeJS.Timeout | undefined;
  const late = new Promise<never>((_, reject) => {
    timer = setTimeout(() => reject(new Error(`No answer within ${ms} ms`)), ms);
  });
  try {
    return await Promise.race([work(deadline.signal), late]);
  } finally {
    clearTimeout(timer);
    // After a failure too: a call to the model still running would cost for nothing.
    deadline.abort();
  }
}

function sameSecret(given: string | string[] | undefined, expected: string): boolean {
  const hash = (s: string) => createHash("sha256").update(s).digest();
  return typeof given === "string" && timingSafeEqual(hash(given), hash(expected));
}

async function readJson(req: IncomingMessage): Promise<unknown> {
  const chunks: Buffer[] = [];
  let size = 0;
  for await (const chunk of req as AsyncIterable<Buffer>) {
    size += chunk.length;
    if (size > MAX_BODY_BYTES) throw new HttpError(413, "Body too large");
    chunks.push(chunk);
  }
  try {
    return JSON.parse(Buffer.concat(chunks).toString("utf8"));
  } catch {
    throw new HttpError(400, "The body is not JSON");
  }
}

function send(res: ServerResponse, status: number, body: unknown): void {
  const bytes = Buffer.from(JSON.stringify(body));
  res.writeHead(status, { "content-type": "application/json", "content-length": bytes.length });
  res.end(bytes);
}
