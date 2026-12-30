---
module: [kind=guide] mainthread
---

# Yielding peripheral calls and the parallel idiom

Methods that change blocks in the world wait until the next server tick before returning.

<a id="why-setters-yield"></a>

## Why setters yield

CC: Tweaked runs Lua on its own thread. Changing a block has to happen on the server thread, so a
setter schedules its work for the next tick (50 ms, 20 Hz) and pauses your script until then.
Read-only getters like `getSignal` and `getAngle` return right away.

<a id="what-sequential-setter-loops-cost-you"></a>

## What sequential setter loops cost you

```lua
local fl = peripheral.wrap("create_avionics:analog_transmission_0")
local fr = peripheral.wrap("create_avionics:analog_transmission_1")
local bl = peripheral.wrap("create_avionics:analog_transmission_2")
local br = peripheral.wrap("create_avionics:analog_transmission_3")

while true do
  local roll, pitch, yaw, lift = autopilot()
  fl.setSignal(mix(lift, +pitch, +roll, +yaw))    -- yield 1 tick
  fr.setSignal(mix(lift, +pitch, -roll, -yaw))    -- yield 1 tick
  bl.setSignal(mix(lift, -pitch, +roll, -yaw))    -- yield 1 tick
  br.setSignal(mix(lift, -pitch, -roll, +yaw))    -- yield 1 tick
end
```

Calling four setters one after another takes four ticks per loop, or 5 Hz.

<a id="the-fix-parallel-waitforall"></a>

## The fix: `parallel.waitForAll`

```lua
while true do
  local roll, pitch, yaw, lift = autopilot()
  parallel.waitForAll(
    function() fl.setSignal(mix(lift, +pitch, +roll, +yaw)) end,
    function() fr.setSignal(mix(lift, +pitch, -roll, -yaw)) end,
    function() bl.setSignal(mix(lift, -pitch, +roll, -yaw)) end,
    function() br.setSignal(mix(lift, -pitch, -roll, +yaw)) end
  )
end
```

`parallel.waitForAll` runs each function until it yields, so all four calls are queued before the
next tick and run together. The loop is back at 20 Hz.

Your script can keep that up, but the drivetrain can't. Every new setting on an analog transmission,
speed controller, motor, gearshift or clutch stops everything behind it for a moment, and more than
about twice a second for long breaks the blocks. So read at full speed, but only send a setting when
it has really changed, and not more than twice a second.
[Writing scripts for a ship](writing_scripts.html#loop) does it that way.

<a id="when-parallel-doesn-t-help"></a>

## When `parallel` *doesn't* help

- A single setter call still costs one tick.
- Most getters return immediately, though reads over a wired network can yield and benefit from
  batching.
- Setting the same block from two branches in one batch lands on the same tick in an undefined
  order.

<a id="other-useful-patterns"></a>

## Other useful patterns

- Pass functions (`function() setSignal(5) end`). Writing `parallel.waitForAll(setSignal(5), ...)`
  runs `setSignal(5)` before `parallel.waitForAll` even starts.
- Give each yielding call its own function. Calls inside the same function still run one after
  another.
- Pair `parallel.waitForAny` with `os.startTimer` to put a timeout on a slow call.

<a id="methods-that-yield"></a>

## Methods that yield

| Peripheral | Method |
|---|---|
| `analog_transmission` | `setSignal`, `releaseSignal` |
| `gas_provider` | `setTargetAmount` |
| `gyroscopic_propeller_bearing` | `setManualTarget`, `clearManualTarget` |
| `laser_pointer` | `setColor`, `setRainbow` |
| `name_plate` | `setName` |
| `propeller_bearing` | `setThrustHandedness`, `assemble`, `disassemble` |
| `throttle_lever` | `setSignal` |
| `torsion_spring` | `setLimit` |
