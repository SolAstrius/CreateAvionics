---
module: [kind=guide] ship_bridge
---

# The avionics controller and the ship bridge

An **avionics controller** on a ship connects every peripheral on that ship to the
wired network it sits on. It is the ship's own full-block wired modem: put a
controller anywhere on the hull, place a computer right against it, and the
computer sees the ship's sensors, propellers and engines as if each one had its own
modem.

```lua
local alt = peripheral.wrap("ship_altitude_sensor_0")
local fwd = peripheral.wrap("ship_velocity_sensor_forward_0")
print(alt.getHeight(), fwd.getVelocity())
```

On the ground a controller bridges nothing.

## Connecting a computer

Treat the controller like a full-block wired modem that is always on:

- **A computer against the controller** sees the ship at once, through
  `peripheral.getNames()`. The controller is also on the side it touches, as the
  computer's modem: its type is `modem` first and `avionics_controller` second, so it
  has the usual wired modem methods (`getNamesRemote`, `callRemote`, `open`,
  `transmit` and so on) as well as its own, and `rednet.open(side)` takes it.
  `peripheral.find("avionics_controller")` still finds it; to test a side, use
  `peripheral.hasType(side, "avionics_controller")`, since `getType` gives `modem`
  first.
- **A computer further away** joins with a cable that touches the controller, and a
  wired modem on the computer's end, switched on as usual. A full-block wired modem
  next to the controller works too.

Don't stick a small wired modem onto the controller: it shares nothing. CC doesn't
share a modem through a modem, and the controller is one, so the computer sees
neither the controller nor the ship. Put the computer against the controller, or
run a bare cable to it.

## What is bridged

Everything a wired modem could share is bridged: Avionics' own blocks, every
Simulated and Aeronautics peripheral, and CC's generic peripherals such as chests,
tanks, clutches and gearshifts. These are left out:

- **Computers, turtles, modems and other peripheral hubs.** They network
  themselves; bridging them would loop the network or show a computer to itself.
  Hubs tagged `create_avionics:bridged_hubs` are bridged anyway: they reach only
  blocks linked to them, not a network. Gadgets & Gizmos' Advanced Contraption
  Controller is one, so it appears as `ship_advanced_contraption_controller_0` and
  its graph, variable and Named Event methods work from any computer on the ship.
  The `acc_…/…` names from its own lookup belong to computers placed against it;
  elsewhere, use the linked block's `ship_…` name.
- **The controllers themselves,** except once: the ship's controller appears as
  `ship_avionics_controller` (on a train, once per car: `train_loco_avionics_controller`),
  without a number, whichever controller publishes. It is the
  [transponder](#transponder) switch, and that is ship-wide.
- **Blocks tagged `create_avionics:not_bridged`.** Shafts, cogwheels, gearboxes,
  encased shafts, chain drives, belts and chain conveyors, and the same from Create
  Connected and Copycats+: blocks that only pass rotation along, with hundreds of
  them on a large ship. They are still part of the [drivetrain](#the-drivetrain),
  just not listed. A block that changes what its branch does, such as a clutch or
  a gearshift, stays bridged, and so does a variant of one (Create Connected's
  inverted clutch); a variant follows the block it copies. Hand cranks are left
  out too: they say nothing in flight. Packs can add to the tag.

The bridge rescans the ship every two seconds, and at once when a cable or modem
next to a controller changes. Calls go straight
to the block's own peripheral, so methods, units and `mainThread` behaviour are
exactly what the peripheral's own page documents.

## The drivetrain

Transmission isn't listed, but it is all there. `drivetrain()` on the controller
returns every kinetic block on the ship, shafts and gearboxes included, read live;
`drivetrain{ id = ... }` reads blocks by the ids the kinetic methods give
(`getSelfId`, `getSourceId`, `getSubnetworkAnchorId`), one id or a list. An entry
carries the block's `name` when the bridge lists it, so the graph leads back to the
peripherals you fly with:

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

Create forgets what drives a block when it stops, so `sourceId` is only there while it
turns. `links` lists the ids of the blocks it is joined to, turning or not: search
outwards from a propeller along `links` to find its engine before anything runs. Its
engine has `kind == "generator"` and a `stressContribution` above 0; bearings are
generators to Create as well, but give no power.

To watch one spot of the drivetrain, put a speedometer or stressometer there (both
are bridged), or stick a wired modem on that block and cable it in.

## Names

Every bridged peripheral is named `ship_<type>_<n>`; on a train, the prefix is the
car's instead of `ship` (see [Trains](#trains)). The type is spelt the same way for
every mod: lower snake case, without a namespace or the `Mod_` prefix some mods put
before a camel-case type, so a clutch is `ship_clutch_0` (CC calls its type
`create:clutch`), a sequenced gearshift `ship_sequenced_gearshift_0`
(`Create_SequencedGearshift`) and a Simurail bogey `ship_physics_bogey_0`
(`Simurail_PhysicsBogey`). `peripheral.getType` still gives the type as its mod spells
it. The prefix keeps the names apart from the ones CC gives modem-shared
peripherals, so a `thermometer_0` on a modem and a `ship_thermometer_0` on the bridge
can coexist.

A block keeps its number for as long as it stays on the ship. Removing
`ship_thermometer_0` does not renumber `ship_thermometer_1`; the next thermometer
placed takes the lowest free number. Names are saved with the controllers and
survive restarts.

### Names relative to the ship

Peripherals that measure in a direction are named by that direction in ship terms
(see [The bow](#the-bow)):

| Peripheral | Name | Example |
|---|---|---|
| Velocity sensor | by the axis it measures: `forward`, `vertical` or `lateral` | `ship_velocity_sensor_forward_0` |
| Optical sensor, laser pointer | where the beam points: `fore`, `aft`, `port`, `starboard`, `up`, `down` | `ship_optical_sensor_down_0` |
| Docking connector | the side it faces | `ship_docking_connector_up_0` |
| Radar | the side it faces | `ship_radar_fore_0` |

### Names by position

Parts you have several of and steer with side against side are named by where
they sit on the hull: propeller bearings, gyroscopic propeller bearings, small
propellers, adjustable burners, steam vents, portable engines, Create Propulsion's
thrusters and RCS thrusters, Gadgets & Gizmos' thrusters, RCS thrusters and
thruster, vector and aileron bearings, and the Crafts & Additions servo motor (the
`create_avionics:named_by_position` tag). The zone is `_fore` or `_aft` outside
the middle third of the ship's length, then `_port` or `_starboard` off the
centreline. A bearing on the centreline mid-ship has no suffix. Which way a part
pushes is not in its name; ask the controller (see [Finding parts](#finding-parts)).
A single and a four-nozzle RCS thruster share the type `rcs_thruster`, and so one
numbering.

```
ship_propeller_bearing_aft_port_0
ship_propeller_bearing_aft_starboard_0
ship_propeller_bearing_0
```

A block keeps its position name when the hull grows around it, even if it would
now fall in another zone; blocks placed later are zoned against the hull as it is
then. When the bow changes, position names are worked out again, because fore,
aft, port and starboard now mean other places.

## Finding parts

Names are the handles you use with `peripheral.wrap`. The controller answers the
questions names can't, and every part it returns carries its name. Parts and cars
come from the controllers' last scans (at most two seconds old) and cost no tick;
only live drivetrain readings and switching the transponder wait for one.

| Method | Gives | Tick |
|---|---|---|
| `parts{...}` | the parts matching every key given, each a table with its `name` | none |
| `cars()` | the cars front to back: one for a ship, every car of a train | none |
| `drivetrain{...}` | kinetic blocks, shafts included, live | one |
| `transponder()`, `transponder(on)` | read the transponder; switch it | none; one |

`parts` keys, all optional:

- `name`, `id`: one part, by name or drivetrain id: `c.parts{ name = "ship_radar_fore_0" }[1]`.
- `car`: on a train, a car's prefix (`"train_wagon_1"`) or nameplate name (`"Dining Car"`).
- `type`: as the mod spells it (`"create:clutch"`) or as names do (`"clutch"`).
- `zone`: words that must all be in the part's zone. `"aft"` picks `aft_port` and
  `aft_starboard` too, `"port"` the whole port side, `"centre"` the middle only.
- `faces`: the side the part points to: sensors, radars and connectors by the way
  they face, thrusters by the face they stand on.
- `push`: a side one of the part's nozzles pushes the ship to. A propeller pushes
  either way along its axis with its spin, so it matches both ends.
- `driver`: what drives the part, as its `driver` field gives it.
- `near`: a part's name or drivetrain id. Picks the other parts on the same car or arm
  as that part, nearest first, each with `near` (blocks from that part: `fore`,
  `starboard`, `up`) and `distance`: `c.parts{ near = "ship_gimbal_sensor_0", type = "propeller_bearing" }`.
  An error if no part has that name or id.

A part's table has `name`, `car` (its car's prefix), `type`, `block`, `id` (its
drivetrain id), `zone`, and `offset`, blocks from its car's centre of mass along that
car (`fore`, `starboard`, `up`, negative for aft, port and down). Parts that point
somewhere have `faces`; parts that push have `thrust`, a list of `{nozzle, push}`,
with `reversible` for a propeller (it pushes the other way when spun backwards) and
`vectored` for a part that tilts in flight; parts driven by something have `driver`,
the name of the first listed part up the drivetrain, or the drivetrain id of the
source at its end if that isn't listed.

`parts{ type = "wing" }` lists what the air acts on: Create's sails, which lift,
and Simulated's symmetric sails, which only resist. Sails that touch and face the
same way are one wing. A wing can't be wrapped, so it has no `name`, and `parts()`
without that filter leaves wings out. Besides `car`, `id`, `block`, `zone` and
`offset` (its middle), it has `area` in blocks; `faces`, the side it lifts towards;
`lift`, in pN per m/s of air along it at sea level; `drag`, the same for its motion
through its own face; and `bearing`, the name of the bearing that turns it, on a flap
or rudder. A flap's place and facing are those at the bearing's starting angle.

A flap on a swivel bearing can be stopped at any angle. Keep the cog on the bearing's
rim turning, either way; it is what moves the flap, and `turnTo` says where to:

```lua
local flap = peripheral.wrap("ship_swivel_bearing_0")
flap.turnTo(12)
print(flap.getAngle())      -- where it really is: wind can hold it off a little
flap.release()              -- follow the cog again
```

Ships flown by hand usually turn a flap by a directional gearshift with a torsion
spring behind it, which a script can set too:

```lua
local rudder = peripheral.wrap("ship_directional_gearshift_0")
rudder.setMode("forward")   -- over to one side, as far as the spring lets it
sleep(1)
rudder.setMode("stop")      -- the spring brings it back
rudder.releaseSignal()      -- back to redstone
```

`drivetrain` keys, all optional: `id` (one or a list), `car`, and `block`, a block id
such as `"create:shaft"`.

Sides are `fore`, `aft`, `port`, `starboard`, `up` and `down`, relative to
[the bow](#the-bow).

Thrust is known for Aeronautics' propellers and propeller bearings, Create
Propulsion's thrusters, vector thrusters and RCS thrusters, and Gadgets & Gizmos'
thrusters and RCS thrusters. Propulsion's thrusters push the ship towards the
side they face. Propellers and Gadgets & Gizmos' thrusters push it away from the
side they face, where they blow; a propeller does while its `getThrust` is positive,
and pushes the other way while it is negative. All of these have one nozzle, `0`. Of a multi-block Propulsion thruster only its controller block pushes;
every block of a Gadgets & Gizmos cluster pushes. A four-nozzle RCS pushes along
the face it stands on, one way per nozzle, and its nozzles are keyed the way its
own peripheral takes them: Propulsion's by the numbers `setNozzlePower` takes,
Gadgets & Gizmos' by the names `setThrottle` takes (`"north"`, `"east"`,
`"south"`, `"west"`). Gadgets & Gizmos' thruster, vector and aileron bearings give
`faces` but no thrust: what they carry is a sub-level of its own that turns with
them.

With Propulsion's RCS thrusters:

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

## Trains

A train built with Create Simurail or Create: Loconautics is several ships, one per
car, held together by couplers. Put a controller on every car: controllers on coupled
cars join one network, so a computer anywhere on the train sees every car's parts, and
they drop off again within two seconds when the cars uncouple.

Cars count as coupled by Simurail's automatic couplers and Loconautics' knuckles, and,
with Loconautics installed, by anything else it couples cars with: screw links, steel
cables, ropes. A train may mix them, and both mods may be installed together. A ship
docked or stuck to a car is not part of the train, even where Loconautics counts it
as coupled.

Each car's names start with the car's own prefix, which always begins with `train_`,
as a ship's begins with `ship_`:

- **A car with a nameplate** goes by its name: a car named "Dining Car" is
  `train_dining_car_…`, "Loco 1" is `train_loco_1_…`.
- **A car without one** goes by `train_wagon_1_…`, `train_wagon_2_…`: the lowest number
  free on the train when it first gets one, kept from then on, so coupling cars in
  another order renumbers nothing. "Unnamed Train", the name Create gives every train
  without one, counts as no name, and a nameplate "Wagon 3" asks for number 3: the car
  takes it if no car with a lower id has it, and else the lowest free number.
- **Anything without a coupler** stays `ship_…`, unless Loconautics runs it as a train
  car. A vehicle that has had a coupler, or that Loconautics has run as a car, is a rail
  car for good, so uncoupling it renames nothing.

Where Loconautics names a train it assembles, it names every car ("Express", "Express
Carriage 2", …), so they go by `train_express_…`, `train_express_carriage_2_…`.

```
                                                                    direction of travel ──►
 ┌───────────────┐   ┌────────────┐   ┌───────────────┐   ┌──────────────┐
 │ train_wagon_2 │═══│ Dining Car │═══│ train_wagon_1 │═══│ Loco     cab │
 └─○○─────────○○─┘   └─○○──────○○─┘   └─○○─────────○○─┘   └─○○────────○○─┘

train_loco_physics_bogey_fore_0       train_loco_radar_fore_0
train_wagon_1_physics_bogey_aft_0     train_wagon_1_thermometer_0
train_dining_car_fluid_tank_0         train_wagon_2_chest_0
```

Renaming a car with its nameplate renames its parts once. When two cars of a train
would go by the same prefix, the one with the higher id gets a number, `train_loco_2_…`,
and keeps it while its name stays, however the train is split and coupled again. Zones and
directions in a car's names are its own, from its own bow, so a car coupled
backwards has its `fore` bogey at the rear of the train.

`cars()` lists the cars front to back from the asking car's bow, each with its
prefix, nameplate name, id and whether it faces backwards. `parts{ car = "train_loco" }`
picks one car's parts, each part has its `car`, `drivetrain` covers every car, and the transponder switches the whole train. A car without a controller breaks
the network at that car: what is coupled beyond it isn't reached.

Computers on different cars talk over the train's network with rednet: a computer
placed against its car's controller opens it like any modem, and its messages reach
every computer on every coupled car. On the network a controller is
`<car>_avionics_controller`, without modem methods, so
`peripheral.find("modem", rednet.open)` opens only the computer's own modem.

```lua
rednet.open("back")                      -- the controller behind the computer
rednet.host("train", "train_wagon_1")            -- each car's computer, under its car's name
local loco = rednet.lookup("train", "train_loco")
rednet.send(loco, { brake = 0.8 }, "train")
```

### Couplers and rollers

Avionics gives Simurail's automatic couplers and physics rollers a peripheral each, so
they show up on the train like any other part. Couplers are named by the end of the
car they face (`train_loco_automatic_coupler_fore_0`), rollers by position.

| Coupler method | Gives |
|---|---|
| `isCoupled()` | whether it holds another car |
| `isHeld()` | whether the knuckle is open: by redstone, by a sneak-click, or by `setHeld`. An open knuckle at either end uncouples the cars and keeps them apart |
| `setHeld(open)` | open or close the knuckle as a sneak-click does; it stays open with no redstone. Closing undoes only such a latch, not a redstone signal |
| `getPartner()` | what it holds: `car` (that car's prefix), `coupler` (the other coupler's name), `side` (`fore` or `aft` of that car), `id` |
| `getStretch()` | how far the coupling's spring is stretched, in blocks: positive when the cars pull apart, negative when they press together |
| `hasGangway()`, `getBogey()`, `getCouplerType()`, `getLength()` | the gangway, the linked bogey's name, the coupler type and its reach |

| Roller method | Gives |
|---|---|
| `isPaving()` | powered, on a track and moving: paving right now |
| `getMode()`, `setMode(mode)` | `"tunnel_pave"`, `"straight_fill"` or `"wide_fill"` |
| `getMaterial()`, `setMaterial(item)` | the filter item it paves with; nil clears it |
| `getMaterialCount()` | how much of it the inventories around the roller hold |
| `getBogey()` | the bogey it follows |

A closed knuckle couples again as soon as the ends touch, so a train is cut by opening
the knuckle, moving the cars apart, and closing it again:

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

Loconautics' knuckle couplers get a peripheral too, `knuckle`, named by the end of
the car like Simurail's couplers (`train_express_knuckle_aft_0`).

| Knuckle method | Gives |
|---|---|
| `isCoupled()` | whether it holds another car |
| `uncouple()` | uncouple as a wrench does: both knuckles let go. In Loconautics 0.1.4 they couple again after 3 seconds if they still meet |
| `isHeld()` | whether a redstone signal keeps it open, from the block behind it or a locomotive panel. An open knuckle doesn't couple, and a coupling lets go while either knuckle is open |
| `isReleasing()` | whether a redstone signal opened it and it still remembers the car; when the signal goes and the cars stand together, it takes that car again |
| `getPartner()` | what it holds: `car`, `knuckle` (the other knuckle's name), `side`, `id` |
| `getStretch()` | how far the coupling is stretched hinge to hinge, in blocks: positive when the cars pull apart. Loconautics lets go with the hinges 8 apart, a stretch of about 6 |

To cut a train, uncouple and drive the front part away within 3 seconds, or hold the
knuckle open with a redstone signal into the block behind it for as long as the cars
should stay apart; when the signal goes and the cars still stand together, the same
knuckles take each other again.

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

## The bow

A ship has one bow, shared by all its controllers. The first controller placed on a
ship sets it to the way the controller faces; the arrow on top of every controller
shows where the bow is.

To move the bow, hit a controller's side with a wrench. It turns a quarter and its
new facing becomes the ship's bow. Names relative to the ship and position names
follow straight away, so a script written for the old bow fails to find its
peripherals instead of quietly steering the wrong way.

## Several controllers

A ship can carry any number of controllers, for example one per computer room.
They share one set of names: whichever computer you ask, `ship_thermometer_0` is
the same block. One controller (the one at the lowest position) publishes; the
others stand by. If it is destroyed, the next takes over with the same names.

## Transponder

The controller is also the ship's transponder. While it is on, a
[radar](../peripheral/radar.html) that hits the ship reports its name; while it is
off, the ship shows up as an unidentified contact. The name is the ship's own
name, or a six-letter code from its id when it has none.

Hit the controller's top (the antenna) with a wrench to switch the transponder, or
use `ship_avionics_controller` from any computer on the ship. On a train it switches
every car:

```lua
local controller = peripheral.find("avionics_controller")
controller.transponder(false) -- radio silence
print(controller.transponder())  -- false
```

The switch is ship-wide: every controller on the ship shows the same state.

## Radar Mk.1

The radar casts one narrow beam straight out of its face, twice a second, up to
256 blocks. It reports the first thing the beam meets: another ship, terrain, or
`obstructed` when the radar's own ship is in the way. Contacts carry the distance
and the closing speed (positive when approaching), and the name of a ship whose
transponder is on. A comparator reads 15 right in front of the radar, falling to 1
at full range, and 0 for nothing or an obstructed beam.

There is no sweep: point the radar where you want to look, or put it on a bearing.
