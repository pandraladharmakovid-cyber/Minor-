/**
 * MINOR backend — NVIDIA NIM client with automatic key failover.
 * KEYS COME FROM ENVIRONMENT ONLY (Vercel project settings):
 *   NVAPI_KEY_PRIMARY   <- paste friend's key here
 *   NVAPI_KEY_BACKUP    <- paste your key here (auto-used if primary fails)
 *   NVAI_MODEL_VISION   (optional, default meta/llama-3.2-90b-vision-instruct)
 *   NVAI_MODEL_TEXT     (optional, default meta/llama-3.3-70b-instruct)
 * Scalability: stateless functions; add Vercel KV rate-limiting when user count grows.
 */
const NIM_BASE = "https://integrate.api.nvidia.com/v1";

function keys() {
  return [process.env.NVAPI_KEY_PRIMARY, process.env.NVAPI_KEY_BACKUP].filter(Boolean);
}

function keyStatus() {
  return { primary: !!process.env.NVAPI_KEY_PRIMARY, backup: !!process.env.NVAPI_KEY_BACKUP };
}

async function chatOnce(key, model, messages, maxTokens) {
  const res = await fetch(`${NIM_BASE}/chat/completions`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${key}`,
    },
    body: JSON.stringify({ model, messages, max_tokens: maxTokens, temperature: 0.2 }),
  });
  if (res.status === 429 || res.status >= 500) {
    const err = new Error(`upstream ${res.status}`);
    err.retryable = true;
    throw err;
  }
  if (!res.ok) {
    const err = new Error(`upstream ${res.status}: ${(await res.text()).slice(0, 200)}`);
    throw err;
  }
  const json = await res.json();
  return json?.choices?.[0]?.message?.content ?? "";
}

/** Tries PRIMARY then BACKUP. Vision models receive multimodal content arrays. */
async function chat({ messages, vision = false, maxTokens = 512 }) {
  const model = vision
    ? (process.env.NVAI_MODEL_VISION || "meta/llama-3.2-90b-vision-instruct")
    : (process.env.NVAI_MODEL_TEXT || "meta/llama-3.3-70b-instruct");
  const list = keys();
  if (list.length === 0) {
    const err = new Error("No NVIDIA keys configured in environment");
    err.status = 503;
    throw err;
  }
  let lastErr;
  for (const key of list) {
    try {
      const content = await chatOnce(key, model, messages, maxTokens);
      return content;
    } catch (e) {
      lastErr = e;
      if (!e.retryable) break; // non-retryable → don't burn the backup key
    }
  }
  throw lastErr || new Error("NIM call failed");
}

module.exports = { chat, keyStatus };
