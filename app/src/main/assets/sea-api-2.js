function automation(input, source) {
  const {lua:l,lauxlib:a,lualib:b,to_luastring:str,to_jsstring:js}=Fengari
  const L=a.luaL_newstate()
  b.luaL_openlibs(L)
  l.lua_checkstack(L,128)
  function push(v) {
    if (v==null) l.lua_pushnil(L)
    else if(typeof v==='number') Number.isInteger(v)?l.lua_pushinteger(L,v):l.lua_pushnumber(L,v)
    else if(typeof v==='boolean') l.lua_pushboolean(L,v)
    else if(typeof v==='string') l.lua_pushstring(L,str(v))
    else {
      l.lua_newtable(L)
      for(const k of Object.keys(v)){
        push(Array.isArray(v)?Number(k)+1:k)
        push(v[k])
        l.lua_settable(L,-3)
      }
    }
  }
  function read(depth=0) {
    if(depth>10) throw Error('Nested Lua result')
    switch(l.lua_type(L,-1)){
      case l.LUA_TSTRING:return js(l.lua_tostring(L,-1))
      case l.LUA_TNUMBER:return l.lua_tonumber(L,-1)
      case l.LUA_TBOOLEAN:return l.lua_toboolean(L,-1)
      case l.LUA_TTABLE:{
        const out=l.lua_rawlen(L,-1)?[]:Object.create(null)
        l.lua_pushnil(L)
        while(l.lua_next(L,-2)){
          const key=Array.isArray(out)?l.lua_tointeger(L,-2)-1:js(l.lua_tostring(L,-2))
          out[key]=read(depth+1)
          l.lua_pop(L,1)
        }
        return out
      }
      default:throw Error('Unsupported Lua value')
    }
  }
  push(input)
  l.lua_setglobal(L,str('SEA_INPUT'))
  if(a.luaL_dostring(L,str(source))) throw Error(js(l.lua_tostring(L,-1)))
  return read()
}

const studio=Object.freeze({
  pixel(frame,x,y){
    if(!Number.isInteger(x)||!Number.isInteger(y)||x<0||y<0||x>=frame.width||y>=frame.height) throw RangeError()
    const c=frame.rgb[y*frame.width+x]
    return [c>>16&255,c>>8&255,c&255]
  },
  track(a,b,x,y,radius=8){
    if(!Number.isInteger(radius)||radius<0||radius>32) throw RangeError()
    let best=Infinity,point=null
    for(let dy=-radius;dy<=radius;dy++)for(let dx=-radius;dx<=radius;dx++){
      if(x+dx<2||y+dy<2||x+dx>=b.width-2||y+dy>=b.height-2)continue
      let loss=0
      for(let j=-2;j<=2;j++)for(let i=-2;i<=2;i++){
        const p=studio.pixel(a,x+i,y+j),q=studio.pixel(b,x+dx+i,y+dy+j)
        for(let k=0;k<3;k++)loss+=Math.abs(p[k]-q[k])
      }
      loss+=0.001*(dx*dx+dy*dy)
      if(loss<best){best=loss;point={x:x+dx,y:y+dy,error:loss/75}}
    }
    return point
  },
  infer(model,features){
    return model.layers.reduce((v,{weights,bias,activation})=>{
      if(!['relu','linear','tanh','sigmoid'].includes(activation))throw Error('activation')
      return weights.map((w,i)=>{
        if(w.length!==v.length)throw RangeError()
        const z=w.reduce((s,k,j)=>s+k*v[j],bias[i])
        if(!Number.isFinite(z))throw RangeError()
        return activation==='relu'?Math.max(0,z):activation==='tanh'?Math.tanh(z):activation==='sigmoid'?1/(1+Math.exp(-z)):z
      })
    },features)
  }
})
