// Golden API 1 contract. Only the repository's SDK is loaded; no contributed code runs.
import assert from 'node:assert/strict';
import { readFileSync, mkdtempSync, writeFileSync, rmSync } from 'node:fs';
import { runInNewContext } from 'node:vm';
import { spawnSync } from 'node:child_process';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
const read = file => readFileSync(new URL('../'+file, import.meta.url),'utf8');
const api = runInNewContext(read('app/src/main/assets/sea-api-1.js')+'\n;sea',{}, {timeout:1500});
assert.equal(api.lerp(-10,10,0.25),-5);
assert.equal(api.smooth(0.5),0.5);
assert.equal(api.bezier(1,2,3,4,0.5),2.5);
assert.equal(api.rgb(255,0,1),'#ff0001');
assert.equal(api.clamp(-10,0,1),0);
assert.equal(String(api.rotate(12,0,90)),'0,12');
const spans = api.slices({index:7,startMs:101,endMs:400},3);
assert.equal(spans[0].source,7);
assert.equal(spans[0].startMs,101);
assert.equal(spans[1].endMs,spans[2].startMs);
assert.equal(spans[2].endMs,400);
assert.equal(spans[2].next,1);
assert.throws(()=>api.slices({startMs:0,endMs:10},2));
const schema = JSON.parse(read('docs/extensions/api-1.schema.json'));
assert.equal(schema.properties.api.const,1);
const dir = mkdtempSync(join(tmpdir(),'sea-contract-'));
try {
  const src = join(dir,'body.js');
  writeFileSync(src,'throw Error("packer must not run this code")');
  for (const [engine,permission] of Object.entries({
    javascript:'text.write',timing:'timing.write','ass-layers':'ass.generate'
  })) {
    for (const network of [false,true]) {
      const manifest = {api:1,id:'test.contract',version:1,name:'QA',author:'QA',description:'QA',
        engine, permissions:[permission], controls:[{key:'n',label:'N',min:0,max:10,initial:1}]};
      if (network) { manifest.permissions.push('network.post'); manifest.endpoint='https://example.org/test'; }
      const file = join(dir,'data.json');
      const out = join(dir,engine+network+'.sea.json');
      writeFileSync(file,JSON.stringify(manifest));
      const run = spawnSync(process.execPath,['tools/sea-pack.mjs',file,src,out,...network?[src]:[]],{encoding:'utf8'});
      assert.equal(run.status,0,run.stderr);
      const packed=JSON.parse(readFileSync(out,'utf8'));
      assert.deepEqual(packed.permissions,manifest.permissions);
      assert.equal(packed.engine,engine);
      assert.equal(packed.api,1);
    }
  }
} finally { rmSync(dir,{recursive:true,force:true}); }
console.log('API 1 packaging and helper contract passed');
