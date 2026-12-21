import assert from 'node:assert/strict'
import {readFileSync} from 'node:fs'
import vm from 'node:vm'
const asset = name => readFileSync('app/src/main/assets/'+name,'utf8')
const ctx=vm.createContext({})
vm.runInContext(asset('fengari.js')+'\n'+asset('sea-api-2.js')+'\nthis.sdk=studio',ctx)
const source='aegisub.register_macro("QA","",function(s,sel) local i=sel[1] local l=s[i] l.text=l.text.."!" s[i]=l s.append(l) end)'
const run=data=>JSON.parse(JSON.stringify(ctx.automation({source,...data},asset('automation.lua'))))
assert.deepEqual(run({}).names,['QA'])
assert.deepEqual(run({rows:[{text:'عربي'}],selection:[1],macro:1}).rows,[{text:'عربي!'},{text:'عربي!'}])
assert.match(run({source:'require("ffi")'}).error,/ffi/)
assert.deepEqual(run({source:'require("lib")',modules:{lib:source}}).names,['QA'])
const form={source:'aegisub.register_macro("D","",function(s) local b,v=aegisub.dialog.display({{class="edit",name="a",text="A"}}) local l=s[1] l.text=v.a s[1]=l end)',rows:[{text:'x'}],selection:[1],macro:1}
assert.equal(run(form).prompt.fields[0].text,'A')
assert.equal(run({...form,answer:{button:'OK',values:{a:'تم'}}}).rows[0].text,'تم')
assert.equal(ctx.sdk.infer({layers:[{weights:[[1,2]],bias:[-1],activation:'relu'}]},[1,2])[0],4)
const frame=x=>({width:11,height:11,rgb:Array.from({length:121},(_,i)=>i===55+x?0xffffff:0)})
assert.equal(ctx.sdk.track(frame(5),frame(7),5,5).x,7)
console.log('API 2 bridge, model and motion checks passed')
