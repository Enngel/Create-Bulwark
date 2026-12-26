local FOLDER = "/rom/programs/bulwark"
local args = { ... }
local name = table.remove(args, 1)

if not name or not fs.exists(fs.combine(FOLDER, name .. ".lua")) then
  print("Usage: bulwark <program>")
  for _, file in ipairs(fs.list(FOLDER)) do
    print("  " .. file:gsub("%.lua$", ""))
  end
  print("See: help bulwark")
  return
end
shell.run(FOLDER .. "/" .. name .. ".lua", table.unpack(args))
