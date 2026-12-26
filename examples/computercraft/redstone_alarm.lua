local args = { ... }
local side = args[1] or "back"
local danger = tonumber(args[2]) or 40

local field = peripheral.find("bulwark_field")
if not field then
  error("No field found. Put this computer, or a wired modem, on a block of the field.", 0)
end
local speaker = peripheral.find("speaker")

local on = false
local function alarm(reason)
  if (reason ~= nil) ~= on then
    on = reason ~= nil
    redstone.setOutput(side, on)
    print(on and "ALARM: " .. reason or "All clear")
  end
  if on and speaker then
    speaker.playNote("bell", 3, 12)
  end
end

local function check()
  local s = field.getStatus()
  if not s.connected then return "the field is not connected" end
  if s.state == "lockout" then return "the field has fallen" end
  if s.online and s.integrityPercent < danger then return ("integrity %d%%"):format(s.integrityPercent) end
  if s.secondsToFall and s.secondsToFall < 30 then return ("falls in %d s"):format(s.secondsToFall) end
  if s.online and s.energyPaid < 0.99 then return "not enough energy" end
  if s.heatBand == "overheat" or s.heatBand == "meltdown" then return "the coils are too hot" end
end

print("Watching. Redstone comes out of the " .. side .. " side.")
while true do
  alarm(check())
  sleep(1)
end
