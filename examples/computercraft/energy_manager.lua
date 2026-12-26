local args = { ... }
local lowest, highest = tonumber(args[1]) or 0.5, tonumber(args[2]) or 1.5

local field = peripheral.find("bulwark_field")
if not field then
  error("No field found. Put this computer, or a wired modem, on a block of the field.", 0)
end

while not field.canControl() do
  print("Asking the owner for permission: " .. field.requestControl())
  sleep(10)
end

local STEP = 0.25

while true do
  local s = field.getStatus()
  if s.connected and s.energyCapacity > 0 then
    local store = s.energy / s.energyCapacity
    local power = s.power
    if store < 0.3 and s.energyInput < s.energyUse then
      power = power - STEP
    elseif store > 0.8 and s.energyInput > s.energyUse * 1.1 then
      power = power + STEP
    end
    power = math.max(lowest, math.min(highest, power))
    if math.abs(power - s.power) > 0.01 then
      field.setPower(power)
      print(("Store %d%%, supply %d, use %d FE/t: strength x%.2f"):format(store * 100, s.energyInput, s.energyUse, power))
    end
  end
  sleep(5)
end
