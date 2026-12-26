local field = peripheral.find("bulwark_field")
if not field then
  error("No field found. Put this computer, or a wired modem, on a block of the field.", 0)
end
local monitor = peripheral.find("monitor")
local out = monitor or term.current()
if monitor then monitor.setTextScale(0.5) end
if not out.isColour() then
  error("Needs an advanced computer or an advanced monitor.", 0)
end

local PROTOCOLS = { "balanced", "conservation", "fortify", "recovery", "automatic" }
local status, message = field.getStatus(), ""
local standby, open = false, {}
local todo = {}

local buttons = {
  { x = 1, y = 7, text = "Standby", on = function() return standby end, act = function()
    standby = not standby
    field.setStandby(standby)
  end },
  { x = 12, y = 7, text = "Protocol", act = function()
    local next = 1
    for i, p in ipairs(PROTOCOLS) do
      if p == status.protocol then next = i % #PROTOCOLS + 1 end
    end
    field.setProtocol(PROTOCOLS[next])
  end },
}
for i, side in ipairs({ "fore", "aft", "port", "starboard", "top", "bottom" }) do
  buttons[#buttons + 1] = { x = (i - 1) % 3 * 11 + 1, y = 10 + math.floor((i - 1) / 3) * 2, text = side,
    on = function() return open[side] end, act = function()
      open[side] = not open[side]
      field.setSideOpen(side, open[side])
    end }
end

local function draw()
  out.setBackgroundColour(colours.black)
  out.clear()
  out.setTextColour(colours.white)
  out.setCursorPos(1, 1)
  out.write("SHIP FIELD  " .. status.state)
  if status.connected then
    out.setCursorPos(1, 2)
    out.write(("Shield %d%%   Energy %d%%"):format(status.integrityPercent, status.energyCapacity > 0 and status.energy / status.energyCapacity * 100 or 0))
    out.setCursorPos(1, 3)
    out.write("Protocol " .. status.protocol .. (status.hostile and "   HOSTILE" or ""))
  end
  out.setCursorPos(1, 4)
  out.setTextColour(colours.orange)
  out.write(message)
  out.setTextColour(colours.lightGrey)
  out.setCursorPos(1, 9)
  out.write("Open a side")
  for _, b in ipairs(buttons) do
    out.setCursorPos(b.x, b.y)
    out.setBackgroundColour(b.on and b.on() and colours.green or colours.grey)
    out.setTextColour(colours.white)
    out.write((" %-9s"):format(b.text))
  end
  out.setBackgroundColour(colours.black)
end

local function listen()
  while true do
    local event, _, x, y = os.pullEvent()
    if event == "mouse_click" or event == "monitor_touch" then
      for _, b in ipairs(buttons) do
        if y == b.y and x >= b.x and x < b.x + 10 then todo[#todo + 1] = b end
      end
    end
  end
end

local function run()
  while true do
    if #todo > 0 then
      local ok, err = pcall(table.remove(todo, 1).act)
      message = ok and "" or tostring(err)
    elseif not status.canControl then
      message = "Permission: " .. field.requestControl()
    else
      message = message:find("^Permission") and "" or message
    end
    status = field.getStatus()
    draw()
    sleep(0.2)
  end
end

parallel.waitForAny(listen, run)
