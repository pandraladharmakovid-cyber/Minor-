/** Input guards so a stray request can't blow up the function. */
function json(res, code, obj) {
  res.status(code).setHeader("Content-Type", "application/json").end(JSON.stringify(obj));
}
function cors(res) {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, GET, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type");
}
async function readBody(req, maxLen = 200000) {
  let data = "";
  for await (const chunk of req) {
    data += chunk;
    if (data.length > maxLen) throw new Error("payload too large");
  }
  return data ? JSON.parse(data) : {};
}
module.exports = { json, cors, readBody };
