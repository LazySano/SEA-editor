// Run from the SEA root with an Aegisub source checkout. No external script is bundled.
import { readFileSync, readdirSync } from 'node:fs'
import { join } from 'node:path'
import vm from 'node:vm'
import assert from 'node:assert/strict'
const root=process.argv[2]
const asset=name=>readFileSync('app/src/main/assets/'+name,'utf8')
const ctx=vm.createContext({})
vm.runInContext(asset('fengari.js')+'\n'+asset('sea-api-2.js'),ctx)
ctx.adapter=asset('automation.lua')
const builtins=Object.fromEntries(readdirSync('app/src/main/assets/automation').map(n=>[n.slice(0,-4),asset('automation/'+n)]))
const style={class:'style',name:'Default',fontname:'Arial',fontsize:48,align:2,scale_x:100,scale_y:100,spacing:0,outline:2,shadow:1,margin_l:10,margin_r:10,margin_t:10,margin_b:10}
const cue={class:'dialogue',style:'Default',text:'{\\k50}A{\\k50}B',actor:'',effect:'',layer:0,comment:false,start_time:1000,end_time:2000,margin_l:0,margin_r:0,margin_t:0,margin_b:0}
function run(name,rows=[style,cue]){
  const source=readFileSync(join(root,'automation/autoload',name+'.lua'),'utf8').replace(/^\uFEFF/,'')
  ctx.data={source,builtins}
  function call(){
    const result=JSON.parse(vm.runInContext('JSON.stringify(automation(JSON.parse(JSON.stringify(data)),adapter))',ctx,{timeout:5000}))
    assert(!result.error,name+' '+result.error)
    return result
  }
  assert(call().names.length>0)
  Object.assign(ctx.data,{rows,selection:rows.map((r,i)=>r.class==='dialogue'&&!r.comment?i+1:0).filter(Boolean),macro:1,
    project:{width:1920,height:1080},info:[{class:'info',key:'PlayResX',value:'1920'}],metrics:{}})
  let result=call()
  if(result.measure){
    for(const {key,values} of result.measure) ctx.data.metrics[key]=[values[7].length*20,48,10,0]
    result=call()
  }
  assert(result.rows,name+' returned no rows')
  console.log(name,result.rows.slice(1).map(r=>r.text))
  return result.rows
}
assert.equal(run('strip-tags')[1].text,'AB')
assert(run('macro-1-edgeblur')[1].text.includes('\\be1'))
assert(run('macro-2-mkfullwitdh')[1].text.includes('Ａ'))
assert(run('cleantags-autoload')[1].text.includes('A'))
const pair=run('karaoke-auto-leadin',[style,cue,{...cue,start_time:2200,end_time:3200}])
assert(pair[2].start_time<2200)
const karaoke=run('kara-templater',[style,{...cue,comment:true,effect:'template syl',text:'{\\pos($scenter,$smiddle)\\bord!1+2!}'},cue])
assert(karaoke.some(r=>r.class==='dialogue'&&!r.comment&&r.text.includes('\\bord3')))
