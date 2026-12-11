/** Disabled by design: never read, forward, or log incoming personal data. */
module.exports = async (_req, res) => {
  res.status(503).setHeader("Content-Type", "application/json");
  res.end(JSON.stringify({ error: "Remote AI disabled pending consent and security review" }));
};
