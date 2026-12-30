---
module: [kind=guide] ship_bridge
---

# The avionics controller and the ship bridge

An avionics controller connects every peripheral on the ship to its wired network. Put a controller
anywhere on the hull and place a computer against it. The computer sees the ship's sensors,
propellers and engines as if each had its own wired modem.

```lua
local alt = peripheral.wrap("ship_altitude_sensor_0")
local fwd = peripheral.wrap("ship_velocity_sensor_forward_0")
print(alt.getHeight(), fwd.getVelocity())
```

On the ground a controller bridges nothing.

<a id="connecting-a-computer"></a>

## Connecting a computer

Treat the controller like an always-on full-block wired modem:

- A computer placed against the controller sees the ship right away through `peripheral.getNames()`.
  On that side, the controller is also the computer's modem. Its types are `"modem"` first and
  `"avionics_controller"` second, so it has both its own methods and the usual wired modem ones
  (`open`, `transmit`, `getNamesRemote` and `callRemote`). `rednet.open(side)` takes it, and
  `peripheral.find("avionics_controller")` finds it. To test a side, use
  `peripheral.hasType(side, "avionics_controller")` because `getType` returns `"modem"` first.
- A computer further away connects with a bare cable touching the controller and a switched-on wired
  modem on the computer. A full-block wired modem next to the controller works too.

Don't stick a small wired modem onto the controller. It shares nothing, and the computer won't see
the controller or the ship. Put the computer against the controller or run a bare cable to it.

<a id="what-is-bridged"></a>

## What is bridged

The bridge shares almost everything a wired modem would. That includes Avionics, Simulated and
Aeronautics blocks, along with generic peripherals like chests, tanks, clutches and gearshifts. A
few things are left out:

- Computers, turtles, modems and other peripheral hubs. Hubs tagged `create_avionics:bridged_hubs`
  are still bridged, including Gadgets & Gizmos' Advanced Contraption Controller
  (`ship_advanced_contraption_controller_0`). Its graph, variable and Named Event methods work from
  any computer on the ship. Its `acc_…/…` names only work on computers placed right against it, so
  use the linked block's `ship_…` name elsewhere.
- The controllers themselves, except for a single `ship_avionics_controller` entry (or
  `train_loco_avionics_controller` on a train car) with no number. That entry is the ship-wide
  [transponder](#transponder) switch.
- Blocks tagged `create_avionics:not_bridged`. This covers hand cranks and blocks that only pass
  rotation along: shafts, cogwheels, gearboxes, encased shafts, chain drives, belts and chain
  conveyors (including Create Connected and Copycats+ variants). They still appear in the
  [drivetrain](#the-drivetrain). Blocks that control rotation stay bridged, including clutches,
  gearshifts and variants like Create Connected's inverted clutch.

The bridge rescans the ship every two seconds, and right away when a cable or modem next to a
controller changes.

<a id="the-drivetrain"></a>

## The drivetrain

`drivetrain()` on the controller returns every kinetic block on the ship live, including shafts and
gearboxes. `drivetrain{ id = ... }` looks up one id or a list of ids from kinetic methods like
`getSelfId`, `getSourceId` and `getSubnetworkAnchorId`. Bridged blocks include their peripheral
`name`, linking the graph back to the peripherals you control:

```lua
local controller = peripheral.find("avionics_controller")
local prop = peripheral.wrap("ship_propeller_bearing_aft_port_0")
local id = prop.getSourceId()
while id do
  local block = controller.drivetrain{ id = id }[1]
  if not block then break end
  print(block.block, block.speed, block.name or "")
  id = block.sourceId
end
```

Create forgets what drives a stopped block, so `sourceId` is only set while it turns. `links` lists
the connected block ids whether they are turning or not, so you can follow `links` from a propeller
to find its engine before starting anything. An engine has `kind == "generator"` and
`stressContribution` above 0. Create also marks bearings as `"generator"`, but their
`stressContribution` is 0.

To watch a single shaft or cog without scanning the drivetrain, attach a bridged speedometer or
stressometer, or put a wired modem directly on the block.

<a id="names"></a>

## Names

Bridged peripherals are named `ship_<type>_<n>`. On a train, `ship` is replaced by the car's prefix
(see [Trains](#trains)).

`<type>` is always lower snake case with the mod namespace or `Mod_` prefix stripped:

- `create:clutch` becomes `ship_clutch_0`
- `Create_SequencedGearshift` becomes `ship_sequenced_gearshift_0`
- `Simurail_PhysicsBogey` becomes `ship_physics_bogey_0`

`peripheral.getType` still returns the mod's original type string.

A block keeps its number until it is broken, and names survive restarts. Removing
`ship_thermometer_0` leaves `ship_thermometer_1` as is, and the next thermometer placed takes the
lowest free number.

<a id="names-relative-to-the-ship"></a>

### Names relative to the ship

Sensors, connectors and couplers say which way they point, such as `ship_radar_fore_0`.
[Fore, aft, port, starboard](directions.html#names) has the whole list.

<a id="names-by-position"></a>

### Names by position

Propellers, engines, thrusters, burners and steering bearings say where they sit, such as
`ship_propeller_bearing_aft_port_0`.
[This is how the hull is divided](directions.html#where-it-sits). It covers every block tagged
`create_avionics:named_by_position`. The name doesn't say which way a part pushes.

Single and four-nozzle RCS thrusters share the type `rcs_thruster` and are numbered together.

<a id="finding-parts"></a>

## Finding parts

`parts`, `cars` and `transponder()` cost no tick (`parts` and `cars` read from the last scan, at
most two seconds old); `drivetrain` and `transponder(on)` wait one tick.

| Method | Gives |
|---|---|
| `parts{...}` | parts matching every filter key, each a table with its `name` |
| `cars()` | coupled cars front to back (one entry on a ship, every car on a train) |
| `drivetrain{...}` | kinetic blocks, shafts included, read live |
| `transponder()` | `true` while the transponder is on |
| `transponder(on)` | switch the transponder on or off |

Sides are `"fore"`, `"aft"`, `"port"`, `"starboard"`, `"up"` and `"down"`, relative to
[the bow](#the-bow).

`parts` filter keys, all optional:

- `name`, `id`: one part by peripheral name or drivetrain id, such as
  `c.parts{ name = "ship_radar_fore_0" }[1]`.
- `car`: on a train, a car's prefix (`"train_wagon_1"`) or nameplate (`"Dining Car"`).
- `type`: as the mod spells it (`"create:clutch"`) or as names do (`"clutch"`).
- `zone`: words that must all appear in the part's zone. `"aft"` matches `aft`, `aft_port` and
  `aft_starboard`. `"port"` matches the whole port side, and `"centre"` matches only the middle.
- `faces`: the side a sensor, radar or connector faces, or the face a thruster stands on.
- `push`: a side one of the part's nozzles pushes the ship towards. A propeller pushes both ways
  along its axis with its spin, so it matches both ends.
- `driver`: what drives the part, matching its `driver` field.
- `near`: a part's name or drivetrain id. Returns the other parts on the same car or arm, nearest
  first, adding `near` to each: `fore`, `starboard`, `up` and `distance`, in blocks from that part:
  `c.parts{ near = "ship_gimbal_sensor_0", type = "propeller_bearing" }`. Throws if no part has that
  name or id.

Each part table has:

- `name`: peripheral name for `peripheral.wrap`.
- `car`: its car's prefix.
- `type`, `block`: peripheral type and block id.
- `id`: drivetrain id, if kinetic.
- `zone`: hull zone string.
- `offset`: a table with `fore`, `starboard` and `up`, in blocks from its car's centre of mass
  (negative for aft, port and down).
- `faces`: side the part points to, if directional.
- `thrust`: for parts that push, a list of tables with `nozzle` and `push`, plus `reversible = true`
  on propellers (spinning backwards reverses thrust) and `vectored = true` on parts that tilt in
  flight.
- `driver`: for driven parts, the `name` of the first bridged part up the drivetrain, or the
  drivetrain `id` of the source at its end if none is bridged.

`parts{ type = "wing" }` lists what the air acts on: Create's sails (lift and drag) and Simulated's
symmetric sails (drag only). Sails that touch and face the same way count as one wing. A wing isn't
a peripheral, so it has no `name` and `parts()` without `type = "wing"` leaves wings out. Besides
`car`, `id`, `block`, `zone` and `offset` (its middle), a wing table has:

- `area`: sail count in blocks.
- `faces`: side it lifts towards.
- `lift`: pN per m/s of airflow along the wing at sea level.
- `drag`: pN per m/s of motion through `faces` at sea level.
- `bearing`: peripheral name of the bearing that turns it on a flap or rudder, if any. A flap's
  `offset` and `faces` are taken at the bearing's starting angle.

A flap on a swivel bearing can be stopped at any angle. Keep the cog on the bearing's rim turning
either way to move the flap, and use `turnTo` to set its angle:

```lua
local flap = peripheral.wrap("ship_swivel_bearing_0")
flap.turnTo(12)
print(flap.getAngle())      -- where it really is: wind can hold it off a little
flap.release()              -- follow the cog again
```

Hand-flown ships usually turn a flap with a directional gearshift and a torsion spring behind it:

```lua
local rudder = peripheral.wrap("ship_directional_gearshift_0")
rudder.setMode("forward")   -- over to one side, as far as the spring lets it
sleep(1)
rudder.setMode("stop")      -- the spring brings it back
rudder.releaseSignal()      -- back to redstone
```

`drivetrain` filter keys, all optional: `id` (one id or a list), `car`, and `block` (a block id like
`"create:shaft"`).

Thrust is known for Aeronautics propellers and propeller bearings, and for the thrusters of Create
Propulsion and Gadgets & Gizmos. [Which way it pushes](directions.html#which-way-it-pushes) explains
`faces` and `push` for each of them. Some details:

- Propellers and thrusters with one nozzle call it `0`.
- On a multi-block Create Propulsion thruster only the controller block pushes. In a Gadgets &
  Gizmos cluster every block does.
- Gadgets & Gizmos thruster, vector and aileron bearings have `faces` but no `thrust`, because what
  they carry is a separate sub-level that turns with them.

With Create Propulsion's RCS thrusters:

```lua
local c = peripheral.find("avionics_controller")

-- every nozzle at the given end of the ship that pushes towards side
local function nozzles(zone, side)
  local out = {}
  for _, part in ipairs(c.parts{ zone = zone, push = side }) do
    for _, n in ipairs(part.thrust) do
      if n.push == side then out[#out + 1] = { part.name, n.nozzle } end
    end
  end
  return out
end

-- yaw to starboard: bow to starboard, stern to port
local yaw = {}
for _, n in ipairs(nozzles("fore", "starboard")) do yaw[#yaw + 1] = n end
for _, n in ipairs(nozzles("aft", "port")) do yaw[#yaw + 1] = n end
for _, n in ipairs(yaw) do
  peripheral.call(n[1], "setNozzlePowerNormalized", n[2], 0.5)
end
```

<a id="trains"></a>

## Trains

A train in Create Simurail or Create: Loconautics is one ship per car, held together by couplers.
Put a controller on every car to link coupled cars into one network. A computer anywhere on the
train sees every car's parts, and uncoupled cars drop off within two seconds. A car without a
controller breaks the network there, cutting off anything coupled beyond it.

Simurail automatic couplers and Loconautics knuckles join cars into a train. With Loconautics
installed, its screw links, steel cables and ropes work too. You can mix any of them on one train. A
ship docked or stuck to a car isn't part of the train, even if Loconautics counts it as coupled.

Each car's peripheral names start with its own `train_` prefix instead of `ship_`:

- A car with a nameplate uses that name: `"Dining Car"` becomes `train_dining_car_…` and `"Loco 1"`
  becomes `train_loco_1_…`. When Loconautics names a train it assembles, it names every car
  (`"Express"`, `"Express Carriage 2"`), giving `train_express_…`, `train_express_carriage_2_…`.
- An unnamed car (or one with Create's default `"Unnamed Train"`) gets `train_wagon_1_…`,
  `train_wagon_2_…` from the lowest free number on the train. It keeps that number from then on, so
  coupling cars in another order renumbers nothing. A nameplate `"Wagon 3"` takes number 3 if no car
  with a lower id has it, or the lowest free number otherwise.
- When two cars on a train would get the same prefix, the one with the higher id gets a number
  (`train_loco_2_…`) and keeps it until renamed.
- Anything without a coupler stays `ship_…`, unless Loconautics runs it as a train car. Once a
  vehicle has had a coupler or run as a Loconautics car, it stays a rail car even after uncoupling.

```lua
                                                                    direction of travel ──►
 ┌───────────────┐   ┌────────────┐   ┌───────────────┐   ┌──────────────┐
 │ train_wagon_2 │═══│ Dining Car │═══│ train_wagon_1 │═══│ Loco     cab │
 └─○○─────────○○─┘   └─○○──────○○─┘   └─○○─────────○○─┘   └─○○────────○○─┘

train_loco_physics_bogey_fore_0       train_loco_radar_fore_0
train_wagon_1_physics_bogey_aft_0     train_wagon_1_thermometer_0
train_dining_car_fluid_tank_0         train_wagon_2_chest_0
```

Zones and directions in a car's names come from that car's own bow, so a car coupled backwards has
its `fore` bogey toward the rear of the train.

`cars()` lists the cars front to back from the calling car's bow. Each entry has the car's prefix,
nameplate name, id and whether it faces backwards. `parts{ car = "train_loco" }` picks one car's
parts. `drivetrain` covers the whole train and `transponder` switches every car at once.

Computers on different cars can talk over rednet through their controllers. On the network a remote
controller appears as `<car>_avionics_controller` without modem methods, so
`peripheral.find("modem", rednet.open)` opens only the computer's own modem:

```lua
rednet.open("back")                      -- the controller behind the computer
rednet.host("train", "train_wagon_1")            -- each car's computer, under its car's name
local loco = rednet.lookup("train", "train_loco")
rednet.send(loco, { brake = 0.8 }, "train")
```

<a id="couplers-and-rollers"></a>

### Couplers and rollers

Simurail's automatic couplers and physics rollers each get a peripheral on the bridge. Couplers are
named by the end of the car they face (`train_loco_automatic_coupler_fore_0`) and rollers by
position.

| Coupler method | Gives |
|---|---|
| `isCoupled()` | `true` while holding another car |
| `isHeld()` | `true` while the knuckle is held open by redstone, sneak-clicking or `setHeld`. An open knuckle at either end uncouples the cars and keeps them apart |
| `setHeld(open)` | latch the knuckle open or closed like a sneak-click. Closing only clears this latch, not a redstone signal |
| `getPartner()` | what it holds: `car` (that car's prefix), `coupler` (the other coupler's name), `side` (`"fore"` or `"aft"` on that car) and `id` |
| `getStretch()` | spring stretch in blocks, positive when pulling apart and negative when pressing together |
| `hasGangway()`, `getBogey()`, `getCouplerType()`, `getLength()` | gangway presence, linked bogey name, coupler type and reach |

| Roller method | Gives |
|---|---|
| `isPaving()` | `true` while powered, on a track and moving |
| `getMode()`, `setMode(mode)` | `"tunnel_pave"`, `"straight_fill"` or `"wide_fill"` |
| `getMaterial()`, `setMaterial(item)` | filter item to pave with, or `nil` to clear it |
| `getMaterialCount()` | how much of the filter item the inventories around the roller hold |
| `getBogey()` | name of the bogey it follows |

A closed Simurail knuckle couples again as soon as the ends touch. Cut a train by latching the
knuckle open, driving the cars apart and closing it again:

```lua
local cut = "train_wagon_1_automatic_coupler_aft_0"
peripheral.call(cut, "setHeld", true)    -- open: the cars behind are uncoupled
-- ... drive the front part away ...
peripheral.call(cut, "setHeld", false)   -- close it once they are apart
```

```lua
-- watch the couplings while the train starts
for _, c in ipairs(peripheral.find("avionics_controller").parts{ type = "automatic_coupler" }) do
  local stretch = peripheral.call(c.name, "getStretch")
  if stretch then print(c.name, ("%.2f"):format(stretch)) end
end
```

Loconautics' knuckle couplers also get a peripheral, `knuckle`, named by the end of the car
(`train_express_knuckle_aft_0`).

| Knuckle method | Gives |
|---|---|
| `isCoupled()` | `true` while holding another car |
| `uncouple()` | uncouple both knuckles like a wrench. In Loconautics 0.1.4 they couple again after 3 seconds if they still touch |
| `isHeld()` | `true` while held open by redstone from the block behind it or a locomotive panel. An open knuckle won't couple and lets go if already coupled |
| `isReleasing()` | `true` while redstone is holding it open and it still remembers the other car. When the signal stops and the cars still stand together, it takes that car again |
| `getPartner()` | what it holds: `car`, `knuckle` (the other knuckle's name), `side` and `id` |
| `getStretch()` | distance stretched hinge to hinge in blocks, positive when pulling apart. Loconautics lets go when the hinges are 8 blocks apart, a stretch of about 6 |

To cut a Loconautics train, call `uncouple` and drive away within 3 seconds, or hold the knuckle
open with redstone into the block behind it:

```lua
local cut = "train_express_carriage_2_knuckle_fore_0"
peripheral.call(cut, "uncouple")
-- ... drive the front part away within 3 seconds ...
```

```lua
local c = peripheral.find("avionics_controller")
-- every bogey on the train, front car first
for _, bogey in ipairs(c.parts{ type = "physics_bogey" }) do
  peripheral.call(bogey.name, "setBrakeStrengthOverride", 0.8)
end
```

<a id="the-bow"></a>

## The bow

The first controller you place sets the bow to the way it faces, and the arrow on top of every
controller shows it. Hit a controller's side with a wrench to turn it.
[What follows from the bow](directions.html#the-bow) has its own page.

<a id="several-controllers"></a>

## Several controllers

A ship can carry any number of controllers, such as one in each computer room. They share one set of
names, so `ship_thermometer_0` is the same block from every computer. One controller publishes while
the others stand by, and if it is broken the next takes over with the same names.

<a id="transponder"></a>

## Transponder

While the ship's transponder is on, a [radar](../peripheral/radar.html) that hits the ship reports
its name (or a six-letter code from its id when unnamed). While it is off, the ship shows up as an
unidentified contact.

Wrench the antenna on top of a controller to toggle the transponder, or call `transponder` on
`avionics_controller`. The setting applies to the whole ship or train:

```lua
local controller = peripheral.find("avionics_controller")
controller.transponder(false) -- radio silence
print(controller.transponder())  -- false
```

<a id="radar-mk-1"></a>

## Radar Mk.1

The [radar](../peripheral/radar.html) casts a single narrow beam straight out of its face twice a
second, out to 256 blocks. It reports the first thing the beam hits: another ship, terrain or
`"obstructed"` when your own ship is in the way. Contacts include the distance, the closing speed
(positive when approaching) and the ship's name if its transponder is on.

A comparator reads 15 right in front of the radar, falling to 1 at full range and 0 for clear air or
an obstructed beam.

The beam doesn't sweep on its own. Point the radar where you want to look, or mount it on a bearing.
