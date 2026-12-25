-- SEA Automation 4 compatibility profile. No host IO or native modules.
local input = SEA_INPUT
SEA_INPUT = nil
local macros, prompt, problem = {}, nil, nil
local function missing(name)
  problem = "Unsupported: "..tostring(name)
  error(problem,0)
end
local function copy(a)
  if type(a) ~= "table" then return a end
  local b = {}
  for k,v in pairs(a) do b[k] = copy(v) end
  return b
end
table.copy, table.deepcopy, unpack = copy, copy, table.unpack
local function parse_karaoke(line)
  local list={[0]={duration=0,start_time=0,end_time=0,tag="",text="",text_stripped=""}}
  local tag,ms,t,raw,plain="\\k",0,0,"",""
  local function finish()
    list[#list+1]={duration=ms,start_time=t,end_time=t+ms,tag=tag,text=raw,text_stripped=plain}
    t,raw,plain=t+ms,"",""
  end
  local pos=1
  while true do
    local a,b,block=line.text:find("{([^{}]*)}",pos)
    local str=line.text:sub(pos,a and a-1 or -1)
    raw,plain=raw..str,plain..str
    if not a then break end
    local rest=block:gsub("(\\[kK][fo]?)(%d+)",function(k,d)
      if ms>0 or plain~="" then finish() end
      tag,ms=k=="\\K" and "\\kf" or k,tonumber(d)*10
      return ""
    end)
    if rest~="" then raw=raw.."{"..rest.."}" end
    pos=b+1
  end
  finish()
  return list
end
local measures,seen={},{}
local function extents(style,text)
  local values={style.fontname,style.fontsize,style.bold and 1 or 0,style.italic and 1 or 0,
    style.scale_x or 100,style.scale_y or 100,style.spacing or 0,text}
  local key=table.concat(values,"\31")
  local match=(input.metrics or {})[key]
  if match then return table.unpack(match) end
  if not seen[key] then
    assert(#measures<512,"Too many font measurements")
    measures[#measures+1]={key=key,values=values}
    seen[key]=true
  end
  return (utf8.len(text) or #text)*style.fontsize/2,style.fontsize,0,0
end
local function noop() end
local console=""
local function trace(fmt,...)
  if type(fmt)=="number" then return trace(...) end
  if #console>=4096 or fmt==nil then return end
  local line=tostring(fmt)
  if select("#",...)>0 and not line:find("%%[-+ #0]*%d%d%d") then
    local ok,s=pcall(string.format,line,...)
    if ok then line=s end
  end
  if #console+#line<4096 then console=console..line.."\n" end
end
local filters={}
local function register_filter(name,desc,priority,run,config)
  if not config then filters[#filters+1]={name=name,run=function(s) run(s,{}) end} end
end
local function video_size()
  if input.project then return input.project.width,input.project.height end
end
local function unicodeLib()
  return {len=utf8.len,codepoint=utf8.codepoint,char=utf8.char,
    charwidth=function(s,i)
      local b=s:byte(i or 1)
      return not b and 0 or b<128 and 1 or b<224 and 2 or b<240 and 3 or 4
    end,
    chars=function(s)
      local nextchar=s:gmatch(utf8.charpattern)
      local n=0
      return function() local c=nextchar() n=n+1 return c,n end
    end}
end
-- Text-only Lua 5.1 environment compatibility used by karaoke templates.
local compile=load
local environments={}
function loadstring(code,name)
  local env=_G
  local chunk,err=compile(code,name,"t",env)
  if not chunk then return nil,err end
  local function invoke(...) return chunk(...) end
  environments[invoke]=function(nextenv)
    env=nextenv
    chunk=assert(compile(code,name,"t",env))
  end
  return invoke
end
function setfenv(fn,env)
  assert(environments[fn],"setfenv supports loadstring chunks only")(env)
  return fn
end
math.mod=math.fmod
math.atan2=math.atan
table.getn=function(t) return #t end
string.gfind=string.gmatch

local function display(fields, buttons)
  local ans = table.remove(input.answers or {},1) or input.answer
  if not ans then
    prompt = { fields=fields, buttons=buttons or {"OK","Cancel"} }
    error("dialog",0)
  end
  input.answer = nil
  local values = {}
  for _,f in ipairs(fields) do
    if f.name then
      local v = ans.values[f.name]
      if f.class == "checkbox" then v = v == "true"
      elseif f.class == "intedit" or f.class == "floatedit" then v = assert(tonumber(v)) end
      values[f.name] = v
    end
  end
  return buttons and ans.button or ans.button=="OK", values
end
aegisub = {
 parse_karaoke_data=parse_karaoke, text_extents=extents, register_filter=register_filter,
 register_macro=function(name,desc,run,check)
   assert(type(run)=="function" and #macros<32)
   table.insert(macros,{name=name,run=run,check=check})
 end,
 set_undo_point=noop, log=trace, debug={out=trace},
 progress={set=noop,title=noop,task=noop,is_cancelled=function() return false end},
 dialog={display=display}, gettext=function(s) return s end,
 cancel=function() error("Cancelled",0) end,
 video_size=video_size,
 project_properties=function() return {} end
}
local loaded={}
local function module(name)
  local key=name:gsub("%.lua$",""):gsub("/",".")
  if loaded[key] then return loaded[key] end
  local src=(input.modules or {})[key] or (input.builtins or {})[key]
  if src then
    local chunk=assert(compile(src,"@"..key..".lua","t"))
    loaded[key]=true
    loaded[key]=chunk(key) or (key=="utils" and loaded["aegisub.util"]) or true
  elseif key=="aegisub.re" then
    local function pattern(p)
      if #p>256 or p:find("[|{}%%]") or p:find("(?",1,true) then return missing("re pattern") end
      return (p:gsub("\\(.)",function(c)
        if c:match("[dDsSwW]") or not c:match("%w") then return "%"..c end
        return missing("re escape")
      end))
    end
    loaded[key]={
      match=function(s,p,...)
        if select("#",...)>0 or p:find("[()]") then return missing("re.match options") end
        local a,b=s:find(pattern(p))
        if a then return {{str=s:sub(a,b),first=a,last=b}} end
      end,
      sub=function(s,p,r,...)
        if select("#",...)>0 or type(r)~="string" or r:find("[%%$\\]") then return missing("re.sub options") end
        return (s:gsub(pattern(p),r))
      end
    }
  elseif key=="utils" then
    loaded[key]={copy=copy,deepcopy=copy}
  elseif key=="unicode" or key=="aegisub.unicode" then
    loaded[key]=unicodeLib()
    unicode=loaded[key]
  else return missing(name) end
  return loaded[key]
end
include,require=module,module
io,os,debug,package,dofile,loadfile,load,print=nil,nil,nil,nil,nil,nil,nil
local function execute()
  local chunk,err=compile(input.source,"@macro.lua","t")
  if not chunk then error(err,0) end
  chunk()
  if #macros==0 then macros=filters end
  if #macros==0 then missing("register_macro") end
  if not input.rows then
    local names={}
    for i,m in ipairs(macros) do names[i]=m.name end
    return {names=names}
  end
  local rows=input.rows
  local info=input.info or {}
  for i=#info,1,-1 do table.insert(rows,1,copy(info[i])) end
  for i,v in ipairs(input.selection) do input.selection[i]=v+#info end
  local function decorate(v)
    if not v then return nil end
    local r=copy(v)
    if r.class=="style" then
      r.section="[V4+ Styles]"
      r.margin_v=r.margin_t
      r.relative_to=2
    elseif r.class=="dialogue" then
      r.section="[Events]"
      local function stamp(ms) return string.format("%d:%02d:%02d.%02d",ms//3600000,ms//60000%60,ms//1000%60,ms//10%100) end
      r.raw=(r.comment and "Comment: " or "Dialogue: ")..table.concat({r.layer,stamp(r.start_time),stamp(r.end_time),r.style,r.actor,r.margin_l,r.margin_r,r.margin_t,r.effect,r.text},",")
    end
    return r
  end
  local function clean(v)
    if type(v)~="table" then error("Expected subtitle row") end
    local fields=v.class=="style" and "class name fontname fontsize color1 color2 color3 color4 bold italic underline strikeout scale_x scale_y spacing angle borderstyle outline shadow align margin_l margin_r margin_t margin_b encoding"
      or v.class=="dialogue" and "class comment layer start_time end_time style actor effect margin_l margin_r margin_t margin_b text"
    if not fields then return copy(v) end
    local out={}
    for k in fields:gmatch("%S+") do out[k]=v[k] end
    if out.class=="dialogue" then
      out.start_time=math.floor(out.start_time)
      out.end_time=math.floor(out.end_time)
    end
    return out
  end
  local function append(...)
    for _,v in ipairs({...}) do table.insert(rows,clean(v)) end
  end
  local methods={script_resolution=video_size,append=append,insert=function(i,...)
    for _,v in ipairs({...}) do table.insert(rows,i,clean(v)) i=i+1 end
  end, delete=function(...)
    local indices={...}
    if type(indices[1])=="table" then indices=indices[1] end
    table.sort(indices,function(a,b) return a>b end)
    for _,i in ipairs(indices) do table.remove(rows,i) end
  end, deleterange=function(a,b) for i=b,a,-1 do table.remove(rows,i) end end}
  local subs=setmetatable({},{
    __len=function() return #rows end,
    __index=function(_,i) return methods[i] or decorate(rows[i]) end,
    __newindex=function(_,i,v)
      if i==0 then append(v)
      elseif i<0 then methods.insert(-i,v)
      elseif v==nil then table.remove(rows,i)
      else assert(rows[i]) rows[i]=clean(v) end
    end})
  local m=assert(macros[input.macro])
  local sel=input.selection
  local active=(input.active or sel[1]-#info)+#info
  if m.check and not m.check(subs,sel,active) then error("Selection rejected",0) end
  m.run(subs,sel,active)
  for i=1,#info do
    local v=table.remove(rows,1)
    assert(v and v.class=="info" and v.key==info[i].key and v.value==info[i].value,"Read-only script info")
  end
  return {rows=rows,console=console}
end
local ok,out=pcall(execute)
if problem then return {error=problem} end
if prompt then return {prompt=prompt} end
if #measures>0 then return {measure=measures} end
if not ok then return {error=tostring(out)} end
return out
