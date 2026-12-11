// Node 18+: no network, API keys, or dependencies required.
const assert = require('node:assert/strict');
const { Readable } = require('node:stream');
async function call(file) {
  const handler = require('../backend/api/' + file);
  // A stream that throws if consumed proves disabled endpoints never read a body.
  const req = new Readable({ read() { throw new Error('request body must not be read'); } });
  req.method = 'POST';
  let code, body; const headers = {};
  const res = {
    status(x) { code=x; return this; },
    setHeader(k,v) { headers[k]=v; return this; },
    end(x) { body=x; return this; }
  };
  await handler(req,res);
  return {code, body: JSON.parse(body), headers};
}
(async () => {
  for (const name of ['classify-advanced','check-text','weekly-report']) {
    const result = await call(name);
    assert.equal(result.code, 503); assert.match(result.body.error, /disabled/);
  }
  const health = await call('health');
  assert.equal(health.code, 200); assert.equal(health.body.remoteAi, 'disabled');
  assert.equal(Object.hasOwn(health.body, 'keys'), false);
  console.log('PASS: remote endpoints are disabled without consuming request bodies; health contains no key status');
})().catch(e => { console.error(e); process.exitCode=1; });
