// Node.js 18+. Compile for syntax only. Never execute an imported script here.
import { readFileSync, writeFileSync } from 'node:fs';
import { compileFunction } from 'node:vm';
import assert from 'node:assert/strict';
const [manifest, script, out, request] = process.argv.slice(2);
assert(manifest && script && out?.endsWith('.sea.json'),
  'node tools/sea-pack.mjs manifest.json main.js output.sea.json [request.js]');
const data = JSON.parse(readFileSync(manifest,'utf8').replace(/^\uFEFF/, ''));
const schema = JSON.parse(readFileSync(new URL('../docs/extensions/api-1.schema.json',import.meta.url),'utf8'));
for (const k of schema.required.filter(k=>k!=="script")) assert(Object.hasOwn(data,k),'Missing '+k);
for (const k of Object.keys(data)) {
  assert(Object.hasOwn(schema.properties,k) && k !== 'script' && k !== 'request','Unexpected '+k);
  const def = schema.properties[k].$ref?.split('/').pop();
  if (def) {
    const rule = schema.$defs[def];
    assert(typeof data[k] === 'string' && data[k].length <= rule.maxLength &&
      data[k].trim() && new RegExp(rule.pattern).test(data[k]),'Invalid '+k);
  }
}
if(data.api===2){
  assert.equal(data.engine,'studio');
  assert(!request && !('endpoint' in data));
  assert(Array.isArray(data.permissions) && data.permissions[0]==='ass.write');
  assert.equal(new Set(data.permissions).size,data.permissions.length);
  assert(data.permissions.slice(1).every(p=>['frames.read','ocr.read','audio.read','file.read','model.read'].includes(p)));
} else {
assert.equal(data.api,1);
const variant = schema.oneOf.find(v=>v.properties.engine.const === data.engine && !!v.required === !!request);
assert(variant,'Invalid engine');
assert.deepEqual(data.permissions,variant.properties.permissions.const);
}
const params = data.api===2 ? ['input'] : ['cues','project','options','response'];
if (request) {
  assert(typeof data.endpoint === 'string' && data.endpoint.length <= 256 &&
    new RegExp(schema.properties.endpoint.pattern).test(data.endpoint) && new URL(data.endpoint).hostname,
    'Invalid HTTPS endpoint');
  data.request = readFileSync(request,'utf8').trim();
  assert(data.request,'Empty request');
  compileFunction("'use strict';\n"+data.request,params);
} else assert(!Object.hasOwn(data,'endpoint'),'Missing request.js');
const controls = data.controls === undefined ? [] : data.controls;
assert(Array.isArray(controls) && controls.length <= 8);
const keys = new Set();
for (const c of controls) {
  const fields = schema.properties.controls.items.properties;
  for (const k of Object.keys(c)) assert(Object.hasOwn(fields,k),'Unexpected control property '+k);
  assert(typeof c.key==='string' && new RegExp(fields.key.pattern).test(c.key) && !keys.has(c.key));
  keys.add(c.key);
  for (const name of ['label','labelAr']) {
    if (name==='labelAr' && !(name in c)) continue;
    assert(typeof c[name]==='string' && c[name].trim() && c[name].length<=48 &&
      new RegExp(schema.$defs.controlLabel.pattern).test(c[name]));
  }
  assert([c.min,c.max,c.initial].every(Number.isInteger) &&
      c.min>=-16384 && c.max<=16384 && c.min<c.max && c.min<=c.initial && c.initial<=c.max);
}
assert(typeof data.id === 'string' && new RegExp(schema.properties.id.pattern).test(data.id) &&
  data.id.length <= 64, 'Invalid ID');
assert(Number.isInteger(data.version) && data.version > 0 && data.version <= 2147483647,'Invalid version');
data.script = readFileSync(script, 'utf8').trim();
assert(data.script,'Empty script');
const json = JSON.stringify(data,null,2)+'\n';
assert(Buffer.byteLength(json) <= 131072,'Package exceeds 128 KiB');
compileFunction("'use strict';\n"+data.script,params);
writeFileSync(out,json,{flag:'wx'});
console.log(data.id+' v'+data.version+' → '+out);
