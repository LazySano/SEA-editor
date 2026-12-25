-- SEA implementation of the Automation colour, table and string helpers.
local M={deep_copy=table.deepcopy}
function M.copy(t)
  local out={}
  for k,v in pairs(t) do out[k]=v end
  return out
end
function M.clamp(v,a,b) return math.min(b,math.max(a,v)) end
function M.interpolate(t,a,b) return a+(b-a)*M.clamp(t,0,1) end
local function byte(x) return M.clamp(math.floor(x+0.5),0,255) end
function M.ass_alpha(a) return string.format("&H%02X&",byte(a)) end
function M.ass_color(r,g,b) return string.format("&H%02X%02X%02X&",byte(b),byte(g),byte(r)) end
function M.ass_style_color(r,g,b,a)
  return string.format("&H%02X%02X%02X%02X",byte(a or 0),byte(b),byte(g),byte(r))
end
function M.extract_color(s)
  local hex=s:match("^&[Hh](%x+)&?$") or s:match("^#(%x+)$")
  if not hex then return end
  local values={}
  for pair in hex:gmatch("%x%x") do values[#values+1]=tonumber(pair,16) end
  if s:sub(1,1)=="#" then return values[1],values[2] or 0,values[3] or 0,values[4] or 0 end
  if #values==1 then return 0,0,0,values[1] end
  local n=#values
  return values[n],values[n-1],values[n-2],values[n-3] or 0
end
function M.color_from_style(s) return M.ass_color(M.extract_color(s)) end
function M.alpha_from_style(s) return M.ass_alpha(select(4,M.extract_color(s))) end
function M.interpolate_color(t,a,b)
  local r,g,v=M.extract_color(a)
  local x,y,z=M.extract_color(b)
  return M.ass_color(M.interpolate(t,r,x),M.interpolate(t,g,y),M.interpolate(t,v,z))
end
function M.interpolate_alpha(t,a,b)
  return M.ass_alpha(M.interpolate(t,select(4,M.extract_color(a)),select(4,M.extract_color(b))))
end
local function rgb(h,c,m)
  h=h%360/60
  local x=c*(1-math.abs(h%2-1))
  local triplet=({{c,x,0},{x,c,0},{0,c,x},{0,x,c},{x,0,c},{c,0,x}})[math.floor(h)+1]
  for i=1,3 do triplet[i]=byte((triplet[i]+m)*255) end
  return table.unpack(triplet)
end
function M.HSV_to_RGB(h,s,v) return rgb(h,s*v,v-s*v) end
function M.HSL_to_RGB(h,s,l)
  local c=(1-math.abs(2*l-1))*s
  return rgb(h,c,l-c/2)
end
function M.trim(s) return (s:gsub("^%s*(.-)%s*$","%1")) end
function M.headtail(s)
  local a,b=s:match("^(.-)%s+(.*)$")
  return a or s,b or ""
end
function M.words(s) return s:gmatch("%S+") end
return M
