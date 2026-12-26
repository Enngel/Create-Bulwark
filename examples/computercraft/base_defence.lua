local field = peripheral.find("bulwark_field")
if not field then
  error("No field found. Put this computer, or a wired modem, on a block of the field.", 0)
end
local calm = tonumber((...)) or 30

local function say(text)
  print(("[%s] %s"):format(textutils.formatTime(os.time(), true), text))
end

while not field.canControl() do
  say("Asking the owner for permission: " .. field.requestControl())
  sleep(10)
end
local type = field.getShieldType()
say("Ready. Shield type: " .. (type == "" and "the generator's own" or type))

local lastHit, side, wake = -math.huge, nil, false

local function listen()
  while true do
    local event, _, a, b, c, d = os.pullEvent()
    if event == "bulwark_hit" then
      lastHit, side, wake = os.clock(), d or side, true
    elseif event == "bulwark_hostile" and a then
      lastHit, wake = os.clock(), true
      say("Hostile on the radar")
    elseif event == "bulwark_collapse" then
      say("The field fell (" .. tostring(b) .. "), number " .. a)
    elseif event == "bulwark_rescued" then
      say("An Emergency Cell saved the field")
    end
  end
end

local mode
local function set(protocol, why)
  if mode ~= protocol then
    mode = protocol
    field.setProtocol(protocol)
    say(protocol .. ": " .. why)
  end
end

local function guard()
  while true do
    local quiet = os.clock() - lastHit
    if quiet < calm then
      set("fortify", "under attack")
      if side and field.boostSide(side) then
        say("Strengthened the " .. side .. " side")
      end
      side = nil
    elseif field.getIntegrityPercent() < 95 then
      set("recovery", "quiet for " .. calm .. " s")
    else
      set("conservation", "nothing to do")
    end
    wake = false
    for _ = 1, 10 do
      if wake then break end
      sleep(0.1)
    end
  end
end

parallel.waitForAny(listen, guard)
