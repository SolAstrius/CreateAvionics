---
module: [kind=guide] writing_scripts
---

# Writing scripts for a ship

You have a ship and a computer, and you know some Lua. By the end of this page the ship holds its
height, steers, and gets over losing a propeller.

You need an avionics controller, an altitude sensor, and at least one propeller bearing pushing up,
driven through a rotation speed controller. A throttle lever and a steering wheel are nice to have.
The scripts do without them.

<a id="connect"></a>

## 1. Get the computer to see the ship

Put the controller anywhere on the hull and the computer right against it. If the computer has to be
somewhere else, run a cable.

![Four ways to join a computer to an avionics controller. Right against it, with a bare cable and a modem on the computer, and with a full-block modem all work. A small modem stuck on the controller doesn't.](../images/controller-wiring.webp)

Then assemble the ship. On the ground the controller shares nothing.

<a id="discover"></a>

## 2. See what's on board

```lua
for _, name in ipairs(peripheral.getNames()) do
  print(name)
end
```

You get something like this:

```
back
ship_altitude_sensor_0
ship_avionics_controller
ship_propeller_bearing_fore_port_0
ship_rotation_speed_controller_0
ship_throttle_lever_0
```

`back` is the controller itself, on the back of the computer. Everything else is on the ship. A
block keeps its name until you break it, even through a restart. What `fore_port` and the rest mean
is on [its own page](directions.html).

<a id="read"></a>

## 3. Read something

```lua
local alt = peripheral.find("altitude_sensor")

while true do
  term.clear()
  term.setCursorPos(1, 1)
  print(("Height %.1f m, climbing %.1f m/s"):format(alt.getHeight(), alt.getVerticalSpeed()))
  sleep(0.2)
end
```

`peripheral.find` is enough when there's only one of something. With several, use the full name and
`peripheral.wrap`.

Some methods return lists and some return tables with names. `gimbal.getAngles()` is a list, so
pitch is `[1]` and roll is `[2]`. A part from `controller.parts()` has names, so it's
`part.offset.fore`.

<a id="write"></a>

## 4. Change something

A propeller bearing has no speed setting. It turns as fast as its shaft does, so you set the
rotation speed controller in front of it.

This script finds the speed your ship hovers at. It speeds up a little every second and stops when
the ship lifts off:

```lua
local alt = peripheral.find("altitude_sensor")
local rsc = peripheral.wrap("ship_rotation_speed_controller_0")

local rpm = 16
while alt.getVerticalSpeed() < 0.2 and rpm < 256 do
  rpm = rpm + 4
  rsc.setTargetSpeed(rpm)
  sleep(1)
end
print("Hover speed is about " .. rpm)
```

Write that number down, the next scripts need it. If it gets to 256 and you're still on the ground,
the ship is too heavy, or the propeller is turning the wrong way. In that case try negative speeds.

**Don't change speeds more than about twice a second.** Every change stops the shaft for a moment
and starts it again. Do that too often and Create breaks the blocks, which ends the flight. That
goes for speed controllers, motors, analog transmissions, gearshifts and clutches. Reading is free,
so read as often as you like.

<a id="loop"></a>

## 5. Hold a height

```lua
local HOVER = 120  -- yours, from the last step

local alt = peripheral.find("altitude_sensor")
local lever = peripheral.find("throttle_lever")
local rsc = peripheral.wrap("ship_rotation_speed_controller_0")

local base = alt.getHeight() - (lever and lever.getState() or 0)
local now

while true do
  local target = base + (lever and lever.getState() or 0)
  local err, climb = target - alt.getHeight(), alt.getVerticalSpeed()

  local power = 1 + 0.02 * err - 0.08 * climb
  local rpm = math.floor(math.max(16, math.min(256, HOVER * power)) + 0.5)
  if rpm ~= now then
    rsc.setTargetSpeed(rpm)
    now = rpm
  end

  term.clear()
  term.setCursorPos(1, 1)
  print(("%.1f of %.1f m, %d RPM"):format(alt.getHeight(), target, rpm))
  sleep(0.5)
end
```

It holds the height it started at, plus up to 15 blocks from the lever.

`power` does the flying. At 1 the ship hovers. Every block it's too low adds 2%, and every m/s it's
already climbing takes off 8%, so it slows down before it gets there. If it bobs up and down, raise
the 0.08. If it's sluggish, raise the 0.02.

<a id="several-parts"></a>

## 6. Several propellers

With four propellers you could write down which speed controller drives which one. Or ask the
controller:

```lua
local controller = peripheral.find("avionics_controller")

for _, part in ipairs(controller.parts{ type = "propeller_bearing", push = "up" }) do
  print(part.name, "driven by", part.driver, "starboard", part.offset.starboard)
end
```

`push = "up"` finds every propeller that can push the ship up. `driver` is the speed controller in
front of it, even with shafts and cogs in between.

Two things to know:

- `driver` is empty while the shaft stands still. Create forgets what drives a block when it stops.
  So never set a speed to 0, and turn each speed controller up a little by hand once.
- `push = "up"` also finds propellers that push down right now, because they push both ways
  depending on how they turn. Which way it is shows in `getThrust()`.

Set them all at once with `parallel.waitForAll`. One after another, every setter waits a tick, and
the ship tilts while it waits. There's more on that in [the page on yielding](mainthread.html).

<a id="survive"></a>

## 7. Things go wrong

- **A propeller falls off.** Calling a method on a block that's gone is an error, and an error ends
  your script. So wrap the flying in `pcall`, and look for parts again when something disappears.
- **The ship lands.** Take it apart and everything is gone at once. Wait until it's back.
- **The chunk reloads.** The computer restarts, maybe in mid-air. Call the script `startup.lua` and
  it starts by itself, then holds the height it finds itself at.

Here's all of it together. Put in your own hover speed:

```lua
local HOVER = 120  -- your ship's hover speed, from step 4
local CRUISE = 96  -- the speed of the propellers that push it forward

local alt, lever, wheel, lift, drive, base
local rescan = true

local function clamp(x, lo, hi) return math.max(lo, math.min(hi, x)) end

-- Every propeller that can push the ship this way, with the speed controller that drives it
local function propellers(controller, side)
  local found = {}
  for _, part in ipairs(controller.parts{ type = "propeller_bearing", push = side }) do
    local prop = peripheral.wrap(part.name)
    local rsc = part.driver and peripheral.wrap(part.driver)
    if prop and rsc and rsc.setTargetSpeed then
      -- does a positive speed push it that way, or the opposite one?
      local thrust = prop.getThrust() * rsc.getTargetSpeed()
      if part.thrust[1].push ~= side then thrust = -thrust end
      local starboard = part.offset.starboard
      found[#found + 1] = {
        rsc = rsc,
        way = thrust < 0 and -1 or 1,
        side = starboard > 0.5 and -1 or starboard < -0.5 and 1 or 0,
      }
    end
  end
  return found
end

local function setup()
  local controller = peripheral.find("avionics_controller")
  alt = peripheral.find("altitude_sensor")
  if not controller or not alt then return false end
  lever = peripheral.find("throttle_lever")
  wheel = peripheral.find("steering_wheel")
  lift, drive = propellers(controller, "up"), propellers(controller, "fore")
  base = base or alt.getHeight() - (lever and lever.getState() or 0)
  return #lift > 0
end

-- Queues a new speed, unless it's nearly what the propeller already has
local function set(jobs, p, rpm)
  rpm = p.way * math.floor(clamp(rpm, 16, 256) + 0.5)
  if p.now and math.abs(rpm - p.now) < 2 then return end
  p.now = rpm
  jobs[#jobs + 1] = function() p.rsc.setTargetSpeed(rpm) end
end

local function fly()
  local target = base + (lever and lever.getState() or 0)
  local err, climb = target - alt.getHeight(), alt.getVerticalSpeed()
  local power = clamp(1 + 0.02 * err - 0.08 * climb, 0.5, 1.5)
  local turn = wheel and wheel.getNormalizedAngle() or 0

  local jobs = {}
  for _, p in ipairs(lift) do set(jobs, p, HOVER * power) end
  for _, p in ipairs(drive) do set(jobs, p, CRUISE * (1 + 0.6 * turn * p.side)) end
  if #jobs > 0 then parallel.waitForAll(table.unpack(jobs)) end
end

local function pilot()
  while true do
    if rescan then
      local ok, ready = pcall(setup)
      rescan = not (ok and ready)
      if rescan then base = nil end
    end
    if not rescan and not pcall(fly) then rescan = true end
    sleep(0.5)
  end
end

local function watch()
  while true do
    local event = os.pullEvent()
    if event == "peripheral" or event == "peripheral_detach" then rescan = true end
  end
end

parallel.waitForAny(pilot, watch)
```

The ship flies with whatever is left. If it loses one propeller out of four, it sinks a bit and then
holds, as long as the others have speed to spare.

If the wheel steers the wrong way, swap the `-1` and the `1` in the line with `starboard`.

<a id="next"></a>

## Where to go from here

- [`navigation_table`](../peripheral/navigation_table.html) knows where you're heading and how far
  it is. That's most of an autopilot.
- [`gimbal_sensor`](../peripheral/gimbal_sensor.html) tells you how far the ship leans.
- [`gyroscopic_propeller_bearing`](../peripheral/gyroscopic_propeller_bearing.html) can tilt its
  propeller, so one propeller can lift and steer.
- [`gas_provider`](../peripheral/gas_provider.html) is for airships.
