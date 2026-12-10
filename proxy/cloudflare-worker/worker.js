const ANTHROPIC_URL = "https://api.anthropic.com/v1/messages";
const ANTHROPIC_VERSION = "2023-06-01";
const ALLOWED_TOOL = "sugerir_prato";
const MAX_BODY_BYTES = 16_384;
const MAX_PROMPT_CHARS = 4_000;
const MAX_SYSTEM_CHARS = 600;
const DEFAULT_MODEL = "claude-haiku-4-5-20251001";

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "content-type": "application/json; charset=utf-8" },
  });
}

async function readBoundedText(request, limitBytes) {
  if (!request.body) return "";
  const reader = request.body.getReader();
  const chunks = [];
  let total = 0;
  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      total += value.byteLength;
      if (total > limitBytes) {
        await reader.cancel();
        return null;
      }
      chunks.push(value);
    }
  } finally {
    reader.releaseLock();
  }
  const merged = new Uint8Array(total);
  let offset = 0;
  for (const chunk of chunks) {
    merged.set(chunk, offset);
    offset += chunk.byteLength;
  }
  return new TextDecoder().decode(merged);
}

function isValidSuggestionRequest(body) {
  if (!body || typeof body !== "object" || Array.isArray(body)) return false;
  if (body.tool_choice?.type !== "tool" || body.tool_choice?.name !== ALLOWED_TOOL) return false;
  if (!Array.isArray(body.tools) || body.tools.length !== 1 || body.tools[0]?.name !== ALLOWED_TOOL) return false;
  if (!Array.isArray(body.messages) || body.messages.length !== 1) return false;
  const msg = body.messages[0];
  if (msg?.role !== "user" || typeof msg?.content !== "string") return false;
  if (msg.content.length < 1 || msg.content.length > MAX_PROMPT_CHARS) return false;
  if (typeof body.system !== "string" || body.system.length > MAX_SYSTEM_CHARS) return false;
  return true;
}

export default {
  async fetch(request, env) {
    const start = Date.now();
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/health") {
      return json({ ok: true });
    }

    if (request.method !== "POST" || url.pathname !== "/") {
      return json({ error: "method_not_allowed" }, 405);
    }

    if (!env.CLAUDE_API_KEY) {
      console.error(JSON.stringify({ event: "missing_api_key" }));
      return json({ error: "proxy_not_configured" }, 503);
    }

    if (env.RATE_LIMITER) {
      const ip = request.headers.get("CF-Connecting-IP") || "anon";
      const { success } = await env.RATE_LIMITER.limit({ key: ip });
      if (!success) {
        console.log(JSON.stringify({ event: "rate_limited", ms: Date.now() - start }));
        return json({ error: "rate_limited" }, 429);
      }
    }

    const raw = await readBoundedText(request, MAX_BODY_BYTES);
    if (raw === null) {
      return json({ error: "payload_too_large" }, 413);
    }

    let body;
    try {
      body = JSON.parse(raw);
    } catch {
      return json({ error: "invalid_json" }, 400);
    }

    if (!isValidSuggestionRequest(body)) {
      return json({ error: "invalid_request" }, 400);
    }

    const maxTokensNum = Number(body.max_tokens);
    const maxTokens = Number.isFinite(maxTokensNum)
      ? Math.min(1024, Math.max(200, Math.trunc(maxTokensNum)))
      : 1024;
    const tempNum = Number(body.temperature);
    const temperature = Number.isFinite(tempNum) ? Math.min(1, Math.max(0, tempNum)) : 0.4;

    const upstreamPayload = {
      model: env.CLAUDE_MODEL || DEFAULT_MODEL,
      max_tokens: maxTokens,
      temperature,
      system: body.system,
      tools: body.tools,
      tool_choice: body.tool_choice,
      messages: body.messages,
    };

    try {
      const upstream = await fetch(ANTHROPIC_URL, {
        method: "POST",
        headers: {
          "content-type": "application/json",
          "x-api-key": env.CLAUDE_API_KEY,
          "anthropic-version": ANTHROPIC_VERSION,
        },
        body: JSON.stringify(upstreamPayload),
      });

      console.log(JSON.stringify({
        event: "upstream_response",
        status: upstream.status,
        ms: Date.now() - start,
      }));

      return new Response(upstream.body, {
        status: upstream.status,
        headers: { "content-type": "application/json; charset=utf-8" },
      });
    } catch (err) {
      console.error(JSON.stringify({
        event: "upstream_error",
        error: err instanceof Error ? err.message : String(err),
        ms: Date.now() - start,
      }));
      return json({ error: "upstream_unavailable" }, 502);
    }
  },
};
