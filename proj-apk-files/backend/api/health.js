/** Non-sensitive health result; no API-key configuration is exposed. */
module.exports = async (_req, res) => {
  res.status(200).setHeader("Content-Type", "application/json");
  res.end(JSON.stringify({ ok: true, service: "MINOR backend", remoteAi: "disabled" }));
};
