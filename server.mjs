import http from "node:http";

const PORT = Number(process.env.PORT || 8080);
const API_KEY = process.env.OPENAI_API_KEY;
const MODEL = process.env.OPENAI_MODEL || "gpt-6.3-astra";

const server = http.createServer(async (req, res) => {
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  if (req.method === "GET" && req.url === "/health") {
    res.writeHead(200); res.end(JSON.stringify({ ok: true, service: "JARVIS AI" })); return;
  }
  if (req.method !== "POST" || req.url !== "/chat") {
    res.writeHead(404); res.end(JSON.stringify({ error: "Not found" })); return;
  }
  if (!API_KEY) {
    res.writeHead(503); res.end(JSON.stringify({ error: "Server API key is not configured" })); return;
  }
  try {
    let raw = "";
    for await (const chunk of req) {
      raw += chunk;
      if (raw.length > 12000) throw new Error("Request too large");
    }
    const { message } = JSON.parse(raw || "{}");
    if (typeof message !== "string" || !message.trim() || message.length > 4000) {
      res.writeHead(400); res.end(JSON.stringify({ error: "message must be 1-4000 characters" })); return;
    }
    const upstream = await fetch("https://api.openai.com/v1/responses", {
      method: "POST",
      headers: { "Authorization": `Bearer ${API_KEY}`, "Content-Type": "application/json" },
      body: JSON.stringify({
        model: MODEL,
        instructions: "You are JARVIS, a friendly personal assistant. Reply naturally in the language used by the user, especially Hindi or English. Be concise, helpful, and honest. Do not claim to control the phone or perform actions unless the app actually did so. Ask for confirmation before consequential actions.",
        input: message,
        max_output_tokens: 700
      })
    });
    const data = await upstream.json();
    if (!upstream.ok) {
      console.error("OpenAI API error", upstream.status, data?.error?.message || "unknown");
      res.writeHead(502); res.end(JSON.stringify({ error: "AI provider request failed" })); return;
    }
    const reply = (data.output || [])
      .filter(item => item.type === "message")
      .flatMap(item => item.content || [])
      .filter(item => item.type === "output_text")
      .map(item => item.text || "")
      .join("\n").trim();
    res.writeHead(200); res.end(JSON.stringify({ reply: reply || "I could not create a reply. Please try again." }));
  } catch (error) {
    console.error("Request failed", error.message);
    res.writeHead(400); res.end(JSON.stringify({ error: "Invalid request" }));
  }
});

server.listen(PORT, "0.0.0.0", () => console.log(`JARVIS backend listening on ${PORT}`));
