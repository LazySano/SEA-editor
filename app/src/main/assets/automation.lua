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
local noop = function() end
local function display(fields, buttons)
  local ans = input.answer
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
 register_macro=function(name,desc,run,check)
   assert(type(run)=="function" and #macros<32)
   table.insert(macros,{name=name,run=run,check=check})
 end,
 set_undo_point=noop, log=noop, debug={out=noop},
 progress={set=noop,title=noop,task=noop,is_cancelled=function() return false end},
 dialog={display=display}, gettext=function(s) return s end,
 cancel=function() error("Cancelled",0) end,
 video_size=function() return input.project.width,input.project.height end,
 project_properties=function() return {} end
}
local compile,loaded=load,{}
local function module(name)
  local key=name:gsub("%.lua$",""):gsub("/",".")
  if loaded[key] then return loaded[key] end
  local src=(input.modules or {})[key]
  if src then
    local chunk=assert(compile(src,"@"..key..".lua","t"))
    loaded[key]=true
    loaded[key]=chunk(key) or true
  elseif key=="utils" then
    loaded[key]={copy=copy,deepcopy=copy}
  elseif key=="unicode" or key=="aegisub.unicode" then
    loaded[key]={len=utf8.len,codepoint=utf8.codepoint,char=utf8.char,
      chars=function(s) return s:gmatch(utf8.charpattern) end}
  else return missing(name) end
  return loaded[key]
end
include,require=module,module
io,os,debug,package,dofile,loadfile,load,print=nil,nil,nil,nil,nil,nil,nil
local function execute()
  local chunk,err=compile(input.source,"@macro.lua","t")
  if not chunk then error(err,0) end
  chunk()
  if #macros==0 then missing("register_macro") end
  if not input.rows then
    local names={}
    for i,m in ipairs(macros) do names[i]=m.name end
    return {names=names}
  end
  local rows=input.rows
  local function append(...)
    for _,v in ipairs({...}) do table.insert(rows,copy(v)) end
  end
  local methods={append=append,insert=function(i,...)
    for _,v in ipairs({...}) do table.insert(rows,i,copy(v)) i=i+1 end
  end, delete=function(...)
    local indices={...}
    if type(indices[1])=="table" then indices=indices[1] end
    table.sort(indices,function(a,b) return a>b end)
    for _,i in ipairs(indices) do table.remove(rows,i) end
  end, deleterange=function(a,b) for i=b,a,-1 do table.remove(rows,i) end end}
  local subs=setmetatable({},{
    __len=function() return #rows end,
    __index=function(_,i) return methods[i] or copy(rows[i]) end,
    __newindex=function(_,i,v)
      if i==0 then append(v)
      elseif i<0 then methods.insert(-i,v)
      elseif v==nil then table.remove(rows,i)
      else assert(rows[i]) rows[i]=copy(v) end
    end})
  local m=assert(macros[input.macro])
  local sel=input.selection
  if m.check and not m.check(subs,sel,sel[1]) then error("Selection rejected",0) end
  m.run(subs,sel,sel[1])
  return {rows=rows}
end
local ok,out=pcall(execute)
if problem then return {error=problem} end
if prompt then return {prompt=prompt} end
if not ok then return {error=tostring(out)} end
return out
