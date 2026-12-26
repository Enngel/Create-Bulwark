local field = peripheral.find("bulwark_field")
if not field then
  error("No field found. Put this computer, or a wired modem, on a block of the field.", 0)
end
local every = tonumber((...)) or 1
local out = peripheral.find("monitor") or term.current()
if out.setTextScale then out.setTextScale(0.5) end
local colour = out.isColour()

local lastHit = "none yet"

local function line(y, text, fg)
  out.setCursorPos(1, y)
  out.setBackgroundColour(colours.black)
  out.setTextColour(colour and fg or colours.white)
  out.clearLine()
  out.write(text)
end

local function bar(y, name, share, text, fg)
  local width = out.getSize()
  line(y, ("%-9s"):format(name), colours.lightGrey)
  local room = math.max(4, width - 9 - #text - 1)
  local full = math.floor(room * math.min(1, math.max(0, share)) + 0.5)
  if colour then
    out.setBackgroundColour(fg)
    out.write((" "):rep(full))
    out.setBackgroundColour(colours.grey)
    out.write((" "):rep(room - full))
    out.setBackgroundColour(colours.black)
  else
    out.write(("#"):rep(full) .. ("-"):rep(room - full))
  end
  out.setTextColour(colours.white)
  out.write(" " .. text)
end

local stateColour = { online = colours.lime, strained = colours.yellow, critical = colours.red, lockout = colours.red }

local function time(seconds)
  return ("%d:%02d"):format(math.floor(seconds / 60), math.floor(seconds % 60))
end

local function draw()
  local s = field.getStatus()
  line(1, "BULWARK FIELD   " .. s.state:upper(), stateColour[s.state] or colours.lightGrey)
  if not s.connected then
    for y = 2, 10 do line(y, "", colours.white) end
    return
  end
  bar(3, "Shield", s.integrityPercent / 100, ("%d%%"):format(s.integrityPercent), colours.lightBlue)
  bar(4, "Energy", s.energyCapacity > 0 and s.energy / s.energyCapacity or 0,
    s.energyReserve and time(s.energyReserve) .. " left" or "steady", colours.orange)
  bar(5, "Pulse", s.pulseCapacity > 0 and s.pulse / s.pulseCapacity or 0, ("%d"):format(s.pulse), colours.cyan)
  line(6, ("Coils     %d C  %s"):format(s.temperature, s.heatBand), s.heatBand == "normal" and colours.white or colours.orange)
  line(7, ("Protocol  %s%s"):format(s.protocol, s.activeProtocol ~= s.protocol and " (now " .. s.activeProtocol .. ")" or ""), colours.white)
  line(8, "Last hit  " .. lastHit, colours.white)
  local warning = s.lockout > 0 and "Field down, back in " .. math.ceil(s.lockout) .. " s"
    or s.secondsToFall and "FALLS IN " .. math.ceil(s.secondsToFall) .. " s"
    or #s.openSides > 0 and "Open: " .. table.concat(s.openSides, ", ")
    or s.hostile and "Hostile nearby"
    or "All clear"
  line(10, warning, warning == "All clear" and colours.lime or colours.red)
end

local function listen()
  while true do
    local _, _, kind, damage, count, side = os.pullEvent("bulwark_hit")
    kind = kind:gsub("^.-:", "")
    lastHit = ("%s, %d damage%s%s"):format(kind, damage, count > 1 and " (" .. count .. " hits)" or "", side and ", " .. side or "")
  end
end

local function show()
  out.setBackgroundColour(colours.black)
  out.clear()
  while true do
    draw()
    sleep(every)
  end
end

parallel.waitForAny(listen, show)
