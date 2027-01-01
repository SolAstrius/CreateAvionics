# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- **Advanced Weather on the instruments.** The thermometer, hygrometer and rain gauge read its weather, from drizzle (0.5 mm/h) to a thunderstorm (16 mm/h), and its highs and lows move the barometer. `advancedweather` in `disabledSources` turns it off.
- **`velocity_sensor.getAirspeed()`:** the speed through the air, with the wind from Advanced Weather or ProtoManly's Weather. `getVelocity()` is still the speed over the ground, and the difference between the two is the wind along the sensor's axis.

### Documentation

- **Rewritten docs:** every peripheral page and guide says what you get, in which unit and sign, and leaves the rest out.
- **New guide, Writing scripts for a ship:** from an empty file to a ship that holds its height, steers and copes with losing a propeller.
- **New guide, Fore, aft, port, starboard:** where a part sits, where it points and which way it pushes, how that relates to the sensors' axes, with diagrams.
- **Speed changes:** the speed controller, creative motor and analog transmission pages now warn that changing speeds more than about twice a second makes Create break the blocks. The example in the guide on yielding calls did just that.

## [0.8.3] - 2026-12-22

### Changed

- **Consistent per-tick sensor readings:** Measurements such as speeds, angles, thrust, ship attitude, and balloons are now snapshotted once at the start of each tick before computers execute, preventing duplicate reads or double-tick jumps under server load. Reads remain non-blocking, and setting reads still reflect changes immediately.
- **Tick-aligned peripheral calls:** `sequenced_gearshift.getInstructions` and `name_plate.setName` now wait for the next tick.
- **Inverted `throttle_lever.setSignal` fix:** `setSignal` now matches `getState` on inverted levers instead of inverting the value. Scripts with manual workarounds should be updated.
- **More accurate target distance:** `navigation_table.getDistanceToTarget` updates every tick (previously every 11th) and returns `-1` when no target is set.
- **Script name length limits:** Script-assigned names are now limited to 64 characters for name plates, and to Create's own 4 / 90 characters for elevator contact short and long names.

### Fixed

- **Non-mutating elevator queries:** Calling `getMovementSpeed`, `getOffset`, or `getCurrentY` on an elevator pulley no longer advances cabin acceleration or swallows arrival events.
- **Multi-plate `name_plate.setName`:** Fixed a Java exception when updating a row of name plates that left the display at a single plate's width.
- **`navigation_table.getClosureRate` spikes:** Stopped bogus multi-thousand-block/s jumps when inserting items and stale values after removal.
- **Slow dials and comparators:** Fixed visual freezing on slowly moving dials and adjacent comparators (most notably the almanac).
- **Radar chunk safety:** Radar beams outside loaded areas no longer load or generate chunks.
- **Chunk persistence for scripted controls:** Analog transmission overrides—as well as scripted instructions, steering, brakes, and tilt—now mark chunks dirty for saving even without other ground changes.
- **Idempotent propeller assembly:** Calling `propeller_bearing.assemble` on an already assembled bearing is now a no-op.
- **Gadgets & Gizmos controller stability:** Fixed twice-per-second detach/reattach thrashing and intermittent call failures on linked Simulated blocks.
- **Broken blocks stay broken:** Script updates no longer resurrect a Simurail coupler, clutch, or gearshift that was just broken.
- **`wheel_mount.clearControls`:** Now reliably clears steering and brakes regardless of how they were applied.
- **Deduplicated roller counts:** `physics_roller.getMaterialCount` no longer double-counts inventories shared across multiple rollers.
- **Goggle query bounds:** Restricted goggle block-name lookups to blocks near the player.
- **Docs clarifications:** Noted that stress impact/contribution are per RPM and mechanical bearing angular speed is in degrees per tick.
- **Torn/failing reads:** Fixed race conditions and failures in `linked_typewriter.getPressedKeyCodes`, `rope_winch.getLength`, and balloon readings during active updates.

## [0.8.2] - 2026-12-22

### Added

- **Scripts can set clutches and gearshifts.** `clutch.setEngaged(bool)`,
  `gearshift.setReversed(bool)` and `directional_gearshift.setMode("forward" |
  "reverse" | "stop")`. The block then ignores redstone until `releaseSignal()`,
  as the analog transmission does, also after a reload; `isExternallyControlled()`
  tells. Create's own clutch and gearshift only: other mods' variants keep
  following redstone. With a torsion spring and a bearing after it, a
  directional gearshift moves a flap or a rudder.
- **`swivel_bearing.turnTo(angle)`** stops the bearing at an angle. The cog on its
  rim still turns it, at the cog's speed and whichever way the cog turns, so a
  shaft that always runs can move a flap both ways and hold it anywhere in
  between. `release()` lets it follow the cog again, `getTurnTarget()` gives the
  angle asked for, and `getAngle()` where the carried part really is.
- **Wings in `parts`.** `parts{type = "wing"}` lists the ship's sails, those that
  touch and face the same way as one wing: where it is, the side it lifts
  towards, its `area`, its `lift` and `drag` per m/s of air, and for a flap or
  rudder the `bearing` that turns it. Wings can't be wrapped, so `parts()`
  leaves them out unless asked.
- **`drivetrain()` works at rest.** Each block has `links`, the ids of the blocks it
  is joined to, turning or not, also through a disengaged clutch, so a program
  can find the engine behind a propeller before anything runs. `sourceId` is
  still only there while it turns.

### Changed

- **`drivetrain()` is lighter on the server.** Computers that ask in the same tick
  share one reading, and long shaft lines are no longer followed from every block.

## [0.8.1] - 2026-12-22

### Added

- **Ecliptic Seasons on the instruments.** The almanac follows its seasons and
  has `getSolarTerm()` for the year's 24 solar terms (`"grain_rain"`); where its
  weather is regional, the rain gauge, hygrometer and barometer read the region
  they stand in.
- **Item tooltips** in Create's style: hold Shift on an instrument, the radar or
  the avionics controller for what it does.
- **Simplified Chinese translation**, and tooltips in English, Chinese and
  Russian.

### Changed

Some values that were wrong are now right, so check scripts that made up for them:

- `parts{}`: `thrust[].push` is reversed for propellers and Gadgets & Gizmos'
  thrusters.
- `gyroscopic_propeller_bearing.setManualTarget` takes a world direction, not
  one in the ship's axes.
- `Create_ElevatorPulley.getCurrentY` is the cabin's contact, not the end of the
  cable.

### Fixed

- **Ship peripheral names survive taking the ship apart.** Sable puts every
  assembly into a fresh plot, and controllers kept names by block position, so
  disassembling and reassembling a ship numbered its parts afresh in block
  order: two parts of a type could trade names, and a part added in between
  shifted the rest. Controllers now save names, joint numbers and the bow
  relative to themselves, measured from their facing, so names come back
  whether the ship lands in a new plot or is put down turned. A controller on
  the ground keeps its names until the ship is assembled again. Saves from
  earlier versions load as before and switch over on the next save.
- **`parts` had propellers and Gadgets & Gizmos' thruster pushing the wrong
  way.** `thrust[].push` gave the side they blow towards; it is now the side
  they push the ship to, for a propeller while its `getThrust` is positive.
  Scripts that swapped the sides themselves need to stop.
  `parts{push = …}` finds the same propellers as before, since they push both
  ways, but Gadgets & Gizmos' thrusters now match the opposite side.
- **Smart propellers have `thrust` in `parts`.** They were left out, having no
  facing.
- **The barometer and bad weather.** Rain and thunder lower it under a roof and
  in dry biomes too, and no longer twice when another mod (FlyHigher, a climate
  simulation) already changes the air pressure.
- **A ship's own roof shelters its rain gauge**, whatever way up the ship is.
- **`gyroscopic_propeller_bearing.setManualTarget` takes a world direction**, as
  documented. It was used in the ship's own axes, so the target turned with the
  ship.
- **`wheel_mount.getAngularVelocity` works.** It was always 0, as only the client
  worked out how fast a wheel turns.
- **`wheel_mount.getBrake` reads the redstone brake** when no script has
  overridden it, as documented; it gave the last override instead.
- **`Create_ElevatorPulley.stop()` halts the cabin where it is.** It sent a
  parked cabin up a block, and one whose contact isn't in its top block further
  off, as `getCurrentY` gave the end of the cable. `getCurrentY` now gives the
  height of the cabin's contact: parked at a floor, that floor's `y`.
- **The server forgets who used goggles when they log out.** It kept a small
  record of every such player until it restarted.

### Documentation

- `gimbal_sensor.getAngularRates`: the roll rate has the opposite sign to the
  change of `getAngles`' roll, not the same one; damp roll with `-wz`.
- `navigation_table.getHeading`: 90 is east, the reverse of player yaw.
- `propeller_bearing.getThrustVector` is the way the air goes, not the ship.
- `Create_MechanicalPiston`: which rotation extends it depends on the way it
  faces; motion vectors are in the ship's own axes.

## [0.8.0] - 2026-12-20

### Added

- **The instruments read more weather and climate mods.** Each reading's
  `source` names the mod it came from.
  - Cold Sweat: the thermometer, with the warmth of nearby blocks.
  - ProtoManly's Weather: temperature, humidity, precipitation and its
    calendar on the almanac; its pressure systems move the barometer.
  - Project Atmosphere: temperature, humidity and rain from its regional
    forecast; its pressure systems move the barometer.
  - Petrichor and Hoarfrost: how hard it rains or snows, from drizzle to
    thunderstorm and from light snow to heavy blizzard, on the rain gauge.

  The barometer still follows Sable's altitude curve, the pressure airships
  float on; a weather mod only shifts it by its highs and lows. A rain gauge
  under a roof reads nothing, whichever mod decides the weather.
- **`physics_assembler.getCenterOfMassOffset()`.** The vector from the
  assembler to the centre of mass in the ship's own axes, in blocks: it holds
  still while the ship moves and changes only when blocks are added or removed.
  The inertia tensor is taken about this point.
- **`create_avionics:named_by_facing`.** Blocks in this tag are named by the
  side they face (`ship_docking_connector_up_0`), as docking connectors and rail
  car couplers are; packs can add their own.
- **Weather sources can be turned off.** The server config
  (`create_avionics-server.toml`) has `instruments.disabledSources`: the ids of
  climate and season mods the instruments shouldn't ask (`thermoo`,
  `sereneseasons`, `cold_sweat`, `pmweather`, `projectatmosphere`,
  `petrichor`, `hoarfrost`; case and underscores don't matter). Without a
  source for a quantity they estimate it from vanilla, as without the mod.
- **`avionics_controller`: `car(key)`, and cars by number or id.** `car(key)`
  finds a car by its place from the head of the train (`car(1)` is the front
  car), its prefix, nameplate name or id, or a sub-level a joint carries by its
  prefix or id. `parts{car = …}` and `drivetrain{car = …}` take the same keys,
  and `cars()` gives each car its `number`.
- **Goggles show what a computer calls a block.** Looking at a block with
  goggles (Create's, or Aeronautics' aviator's goggles) adds a Peripheral
  section on top of the overlay, in Create's style: every name a computer can
  use for the block, each with where it comes from (its ship bridge name, with
  the car or arm, zone and facing; the name each wired modem next to it shares
  it under, `minecraft:chest_3`, so two modems give two names; the side of each
  computer it is against, `right` of computer #7), its peripheral types, and the
  computers that reach it, on its networks or against it. A block with nothing
  else to show gets an overlay with just this section. The client asks the
  server, where CC keeps these names, at most twice a second while you look.
- **Joints: a hinge's arm or a bearing's head is part of the ship.** Sub-levels
  carried by blocks tagged `create_avionics:joints` (Simulated's swivel bearing,
  Absolute Kinematics' hinge and ball joint, Gadgets & Gizmos' thruster, vector
  and aileron bearings) are scanned and published by the ship's controller, no
  controller needed on them. Their parts go by the car's prefix, the joint and a
  number kept per joint: `ship_hinge_1_propeller_bearing_fore_0`, and on a train
  `train_express_carriage_2_hinge_1_…`; a joint on an arm is numbered with the others
  (`ship_hinge_2_…`). Position names are measured from the carried sub-level's
  own extent and the car's bow at rest. `cars()` gives each car's `joints` (prefix,
  joint, the prefix it is carried by), `parts{car = …}` picks one sub-level and
  parts give theirs, and `drivetrain()` covers the arms.
- **`drivetrain()`: exact angles from Gadgets & Gizmos.** With its library
  installed, a block that holds an exact angle (published by a Smart Gearbox,
  sequenced gearshift, valve handle or servo) has `angle` in degrees.
- **`avionics_controller`: `parts`, `cars` and `drivetrain`.** `parts{...}`
  lists the parts of the ship or train that match a filter (name, id, car,
  type, zone, the side they face or push to, what drives them), each a table
  with its name, zone, offset from its car's centre of mass, facing, nozzles
  and driver; it reads the controllers' last scans and costs no tick.
  `cars()` lists the cars of a train front to back. `parts{near = name}` picks
  the parts on the same car or arm as the named part, nearest first, each with
  its offset from that part and its distance. `drivetrain{...}` reads
  every kinetic block live, shafts and gearboxes included, or blocks by the ids
  the kinetic methods give, so a program can follow `getSourceId` from a
  propeller to its engine though the bridge keeps transmission out of
  `peripheral.getNames()`.
- **Which way each part pushes the ship.** A part's table gives each nozzle's
  push in ship terms and `parts{push = ...}` picks by it, for Aeronautics'
  propellers and propeller bearings (reversible with their spin) and Create
  Propulsion's thrusters, vector thrusters and RCS thrusters. RCS nozzles are
  numbered as the thruster's own `setNozzlePower` numbers them; of a multi-block
  thruster only the controller block pushes. Read from the blocks, so Propulsion
  isn't needed to build.
- **Gadgets & Gizmos' thrusters, RCS thrusters and bearings by position.** Its
  thrusters (the celebration thruster too), RCS thrusters, thruster bearings,
  vector bearings and aileron bearings are named by where they sit on the hull,
  and `parts` knows which way its thrusters and RCS nozzles push. Every block of
  a thruster cluster pushes along its facing; an RCS nozzle is keyed by the name
  its own peripheral takes (`"north"`, `"east"`, `"south"`, `"west"`). The
  bearings push nothing themselves: what they carry sits on a sub-level of its
  own and turns with them, so its thrust is not listed. Read from block ids and
  block states, so Gadgets & Gizmos isn't needed to build.
- **Trains: one network for every car.** With a controller on each car of a
  Create Simurail train, controllers on coupled cars join one network, so a
  computer anywhere on the train sees every car's parts; uncoupled cars drop off
  within two seconds and come back with the same names. A rail car's names start
  with `train_` and its nameplate name (`train_dining_car_…`) or `train_wagon_<n>_…`, kept once given;
  cars without a number are numbered front to back from the lowest free one, so a
  new train comes out `train_wagon_1` at the front, and a car coupled on later
  takes the next free number wherever it goes; where two cars want one number
  or name, the one nearer the front keeps it; a
  car that shares its name with another car of the train gets a suffix
  (`train_boxcar_2_…`) and keeps it while its name stays, however the train is
  rearranged, and "Unnamed Train", the name Create gives every train without one,
  counts as no name, while a nameplate "Wagon 3" asks for number 3;
  `cars()` lists the cars front to back with their facing, `parts{car = …}`
  picks one car, parts and drivetrain entries give their `car`, and the
  transponder switches the whole train. Simurail's bogeys are
  named by position (`train_loco_physics_bogey_fore_0`). Computers placed against
  their cars' controllers talk to each other with rednet across the train.
- **Trains of Create: Loconautics.** Its cars join the train's network like
  Simurail's: coupled by knuckles, read like Simurail's couplers, or by screw
  links, steel cables and ropes, which Loconautics reports and which are placed
  in line by where the other car lies. Trains may mix both mods' couplers. A car
  Loconautics runs is a rail car even before it has a coupler, and goes by the
  name Loconautics gives it. A ship docked or stuck to a car stays out of the
  train. Loconautics' bearing axles, boiler bogeys and transmissions are named
  by position. Read by reflection, so Loconautics isn't needed to build.
- **Create Simurail couplers and physics rollers get peripherals.** A coupler
  (`automatic_coupler`) says whether it is coupled and to which car and coupler,
  whether its knuckle is open, how far its spring is stretched (positive when
  the cars pull apart), and its gangway and linked bogey, and opens or closes
  the knuckle as a sneak-click does (`setHeld`), so a computer can cut a train. A physics roller
  (`physics_roller`) says whether it is paving, and reads and sets its mode and
  material and counts the material around it. Couplers are named by the end of
  the car they face, rollers by position.
- **Create: Loconautics knuckles get a peripheral.** A knuckle (`knuckle`)
  says whether it is coupled and to which car and knuckle, whether redstone
  holds it open or it is letting go, and how far the coupling is stretched, and
  uncouples as a wrench does (`uncouple`). Named by the end of the car it
  faces.

### Changed

- **Other mods are checked at startup.** Avionics reads several mods by
  reflection, such as Simurail, Loconautics, Propulsion and Gadgets & Gizmos,
  so they aren't needed to build. At startup it checks every class and member
  it needs from each installed one and logs once what a version lacks, instead
  of that feature failing silently later.
- **Other mods' methods join Avionics' peripherals.** Methods other mods add to
  a block as CC generic sources now appear on every peripheral Avionics gives a
  block of another mod (Simulated, Aeronautics, Offroad, Simurail, Loconautics),
  after Avionics' own; before, CC dropped them once a block had a peripheral.
  CC's inventory methods come with them, so a wheel mount and a mounted potato
  cannon also have `list` and `pushItems`.
- **Gadgets & Gizmos' peripherals on shared blocks are composed in.** Gadgets &
  Gizmos registers its own peripheral on thirteen Simulated, Aeronautics and
  Offroad blocks that Avionics serves; only the first registered is used, which
  was Avionics', so its methods were lost with both mods installed. They are now
  added to Avionics' peripheral, with its type names: the claw through a rope
  winch (`rope_winch_cable`), the wheel controls (`setLeft`, `setRight`,
  `setControls`), `getStatus` and `getName` on the machines. Avionics' method
  answers where both have one.
- **Gadgets & Gizmos' Advanced Contraption Controller is bridged.** It calls
  itself a `peripheral_hub`, which the bridge leaves out like modems; hubs
  tagged `create_avionics:bridged_hubs` are bridged anyway, and the ACC is in
  the tag, so its graph, variable and Named Event methods work from any computer
  on the ship or train.
- **`avionics_controller`: `transponder([on])` replaces `isTransponderOn` and
  `setTransponder`.** With no argument it reads the transponder, costing no
  tick; with one it switches it and returns the new state. The old two still
  work in this release and are removed in the next.
- **Needs Create: Simulated 1.3.1 or newer, Sable 2.0.4 or newer and NeoForge
  21.1.247 or newer**, the versions the Create: Aeronautics bundle 1.3 runs on.
  Built and tested against them; 0.7.0 already ran on them, and on the bundle
  1.3.3 with Sable 2.0.6, CC: Tweaked 1.122.0 and NeoForge 21.1.268.
- **The avionics controller is a full-block wired modem.** A computer placed
  right against it now sees the whole ship, with no cable or modem in between,
  and gets the wired modem methods on the controller itself. Before, an adjacent
  computer saw only the transponder switch. Bridged names and cabled setups are
  unchanged. A small modem stuck onto the controller now shares nothing, where
  it used to share just the transponder and looked like a working setup; the
  guide says to use a bare cable or put the computer against it instead. Peripherals
  that are themselves a `peripheral_hub` are no longer bridged, like modems.
- **The controller is a computer's modem.** Its type is `modem` first, then
  `avionics_controller` and `peripheral_hub`, so `rednet.open` takes the
  controller a computer is placed against. `peripheral.find("avionics_controller")`
  still finds it; scripts comparing `peripheral.getType(side)` with
  `"avionics_controller"` need `peripheral.hasType`. On the network the controller
  is published without its modem methods, as a plain `avionics_controller`.
- **More blocks in the ship bridge tags.** Create Connected's gearboxes, chain
  cogwheel and crank wheels and Copycats+ shafts and cogwheels are left out of
  the bridge like Create's own; Create Propulsion's thrusters and RCS thrusters
  and the Crafts & Additions servo motor are named by position, and so are
  Aeronautics' small propellers. Based on #41 by
  KonradowyPL, with two ids corrected and the tilt adapters dropped (they no
  longer have a peripheral). The inverted clutch and gearshift stay bridged, like
  the clutch and gearshift they copy.
- **Handles spell every type the same way.** Generic peripherals lose their
  namespace, and types in the `Mod_CamelCase` style their `Mod_` prefix and
  camel case (`Simurail_PhysicsBogey` is a `physics_bogey`):
  `ship_create:clutch_0` is now `ship_clutch_0`, `ship_minecraft:chest_0` is
  `ship_chest_0`, and `ship_Create_SequencedGearshift_0` is
  `ship_sequenced_gearshift_0`. Ships saved with the old names are renamed once
  on their first scan, and remember the old names: a script asking for one
  (`peripheral.wrap`, `call`, `isPresent`, `getType`) still gets the block, and
  the server log says which name it now has. `peripheral.getNames()` lists only
  the new names. The old names stop working in the next release.

### Fixed

- **Create Propulsion's redstone transmission answers to redstone on a ship.**
  Propulsion stops reading redstone while any computer is attached, and the
  ship bridge attaches every computer on the ship, so a bridged transmission
  never followed redstone again. It now follows redstone until a script calls
  `setShiftLevel`, and `releaseSignal()` hands it back, as on the analog
  transmission; `isExternallyControlled()` tells which. A computer placed
  against it works the same way. It also gets the kinetic methods other
  kinetic blocks have (`getSpeed`, `getSelfId` and the rest).
- **`physics_assembler.getCenterOfMass()` is in world coordinates.** It
  returned the position in the plot where Sable stores the ship's blocks,
  millions of blocks from anywhere the ship actually is.
- **Gimbal sensor and navigation table readings never mix two ticks.** Their
  getters run on CC's thread, and read values the server thread was rewriting
  in place: the gimbal's vectors as they were being turned into the ship's
  frame, the nav table's orientation, heading and vertical offset straight off
  the ship's live pose. A read at the wrong moment could get half of one tick
  and half of the next. Both now read a snapshot of the ship taken once per
  tick and shared by every block on that ship, so the calls stay free.
- **The gimbal sensor measures acceleration where it is.**
  `getLinearAcceleration` gave the centre of mass's acceleration wherever the
  sensor sat. It now adds what the ship's rotation does at the sensor's
  distance from the centre of mass, as a real accelerometer feels it, and
  `getGravity` samples gravity at the sensor's own position. On the ground,
  `getLinearAcceleration` now reads gravity's reaction, as when the sensor sits
  still on a ship, instead of zero.
- **`gantry_shaft.getRailStart()` on a ship.** The docs said world position; on
  a ship it is the shaft's position in the ship's own block grid. The docs now
  say so.
- **Avionics controller: the antenna and the bow arrow are lit.** They stand on
  top of the block, but were lit from inside it, so the antenna rendered nearly
  black and the arrow's sides faded to black. They now take the light of the
  block above.
- **Linked typewriter: no more stuck keys.** When a player left the typewriter
  with keys held, or it was broken, computers got no `key_up` for those keys,
  so an event-driven program thought them held forever. Each still-held key now
  sends its `key_up`.
- **Bridged peripherals keep their extra methods.** The ship bridge handed
  computers a block's bare peripheral, without the methods Avionics adds on top:
  the inventory methods on the portable engine and the kinetic methods on the
  sequenced gearshift were missing from their `ship_…` names, though a modem on
  the block had them. The bridge now serves the same peripheral a modem does.

## [0.7.0] - 2026-10-28

### Added

- **`navigation_table`: `getMaxRange`.** The range at which the held item's
  signal cuts off, which reads exactly like being parked on the target — so a
  program steering on bearing alone could chase a dead needle. Upstream spells
  "no limit" as zero, which is not comparable against a distance; this reports
  `math.huge` for that case. Both the compass and the map are unlimited while
  everything else takes the 200-block default, so neither constant was safe to
  hardcode.
- **`navigation_table`: `getBearingRate` / `getBearingRateRad`.** How fast the
  needle is swinging, in degrees (or radians) per second. This is the intercept
  signal — with the target ahead and closing, a bearing rate near zero means
  the current course arrives at it, and a steady non-zero rate means it misses
  by a margin that only grows as range falls. Upstream never computes it, so
  programs differenced `getBearing()` in Lua and had to handle the ±180 seam
  themselves, where a needle sweeping past dead astern reads as a full turn the
  other way. Sampled once per server tick — the cadence at which the table
  recomputes the angle, not the 11-tick distance cycle — and suppressed for one
  tick after a waypoint swap, since re-aiming the needle is not motion of the
  vehicle.
- **`navigation_table`: `getTargetName` and `getTargetDisplayName`.** Every
  nav item that carries a per-item destination was anonymous to a program: a
  lodestone-bound compass reported only a tracker UUID, a marked map only a
  numeric id, and the Explorer's/Nature's Compass targets nothing at all. A
  display could say *where* it was heading but never *what* the waypoint was
  called. `getTargetName` returns the anvil-given name of the held item — the
  label a player actually chose — and is nil for an unnamed item;
  `getTargetDisplayName` falls back to the item's own name so a readout always
  has something to print ([#28]).

- **Weather instruments: thermometer, hygrometer, barometer, rain gauge and
  almanac.** Avionics' first blocks of its own. Each reads one quantity in
  fixed units (`C`, `rh`, `hPa`, `mm/h`, and `year` or `moon`), sampled once
  a second and cached, so polling is cheap. Readings are taken at the block's
  position in the world, projected out of any Sable sub-level, so an
  instrument on an airship reads the air it is flying through rather than the
  air of the plot its blocks are stored in. Temperature and humidity come from
  Thermoo's environment when it is installed, which picks up every climate mod
  that plugs into Thermoo; pressure comes from Sable's dimension physics, the
  same curve airship buoyancy uses, lowered by rain and thunder; the almanac
  follows Serene Seasons in the Overworld and the moon everywhere else. All of
  them fall back to estimates from vanilla biome data, and `read` reports
  which source each value came from. The rain gauge also keeps a running total
  that `empty` resets.
- **Avionics controller: one wired connection for a whole ship.** Placed on a
  Sable ship and wired to a computer, it publishes every peripheral on the
  ship onto that network, as if each had its own modem. Names carry a `ship_`
  prefix so they never collide with modem-shared ones, keep their number while
  the block stays on the ship, and survive restarts. Peripherals that measure
  in a direction are named in ship terms (`ship_velocity_sensor_forward_0`,
  `ship_optical_sensor_down_0`, `ship_docking_connector_up_0`), and
  propellers, burners and engines by where they sit on the hull
  (`ship_propeller_bearing_aft_port_0`), relative to a bow the first
  controller sets and a wrench moves. Several controllers on one ship share a
  single set of names, and when the publishing one is destroyed the next takes
  over without a rename. Computers, modems and pure transmission (the
  `create_avionics:not_bridged` tag) are left out; the controllers appear once,
  as `ship_avionics_controller`.
- **Transponder.** The controller is also the ship's transponder: a wrench on
  its antenna, or `setTransponder` from Lua, switches it ship-wide. While it is
  on, a radar that hits the ship reports its name; while it is off, the ship
  is an unidentified contact.
- **Radar Mk.1.** One narrow beam straight out of its face, cast twice a
  second to 256 blocks. `getContact` reports what it meets (`ship`, `terrain`,
  or `obstructed` by the radar's own ship), the distance, the closing speed and
  a transponder name; a comparator reads the range from 15 up close to 1 at
  full range.
- Recipes for all seven blocks. The instruments are shapeless on andesite
  casing, like Create's own gauges; the controller is a brass-tier part with a
  precision mechanism, an electron tube and a wired modem.
- Guides to [the ship bridge] and [the instruments] on the docs site.

- **A note in chat when a new version arrives.** The first time you join a
  world after installing or updating to a new minor version, your client says
  once what it brings, with links to the release notes, the guides and the
  community ([Discord], or [Telegram] for Russian). Patch releases stay quiet;
  `announceUpdates = false` in `create_avionics-client.toml` turns it off.

### Changed

- **Avionics now has to be installed on clients as well as the server.** It
  adds blocks, models and textures, so a client without it cannot join a
  server with it ([#1]).

### Fixed

- ComputerCraft no longer logs "Lua Method … should be final" for the
  altitude sensor, navigation table, gimbal sensor, velocity sensor, torsion
  spring, portable engine, physics assembler, steering wheel and analog
  transmission peripherals. CC warns about every overridable `@LuaFunction`
  the first time a computer uses the peripheral; all 62 are now `final`. No
  behaviour change.

### Docs

- `propeller_bearing.getRotationSpeed` and `getAngularSpeed` said only "the
  rotation speed" and "the angular speed" ([#29]). Both are degrees per tick,
  and both report the propeller's actual speed, not the shaft's: it eases
  towards the input by `0.4 / sqrt(sailPower)` of the difference each tick, so
  bigger propellers spin up and down more slowly. The docs now give the unit,
  the conversion to RPM, the 76.8 that a fully spun-up propeller reads at
  Create's default maximum, and what happens unassembled and mid-disassembly.
  From a computer the two functions always return the same value; the
  difference upstream is confined to the bearing's own tick and to rendering.
- `getSpeed` on kinetic peripherals now states its unit (RPM, signed) and that
  it is the network's speed, which inertial blocks may lag.
- `gimbal_sensor.getAngles` now warns that its two angles break down near
  vertical, and points to the readings that don't: `getGravity` for tilt and
  `navigation_table.getOrientation` for the full orientation as a quaternion
  ([#30]).

## [0.6.0] - 2026-09-01

### Added

- **`Create_GantryShaft` can now see a carriage while it is moving.** A gantry
  carriage stops being a block the instant it assembles — Create anchors the
  contraption at the carriage's own position and removes its blocks from the
  world — so every position readback went nil for the entire duration of a
  move, which is exactly when a control program needs one. The peripheral now
  looks for the contraption entity first and falls back to a block scan, using
  Create's own rail-membership test, so positions stay live end to end and are
  fractional rather than whole while travelling.
- `Create_GantryShaft`: `getCarriage`, returning position, state and the
  applicable one of id/error/remaining in a single read. Preferred over the
  individual getters in a control loop — every field comes from one
  observation, so they cannot disagree the way separate polls straddling a
  tick boundary can.
- `Create_GantryShaft`: `getState`, distinguishing `empty`, `parked`,
  `moving`, `stalled` and `failed`. Previously every one of those answered nil
  and there was no way to tell "no carriage" from "blocked" from "assembly
  failed".
- `Create_GantryShaft`: `isAssembled`, `isStalled`, `getRemainingMovement`,
  `getLastAssemblyError`, `getRailStart`, and `disassemble`. This brings the
  gantry to parity with the other contraption controllers — piston, rope
  pulley, bearing and elevator pulley all had assembly state and an error
  readback already. `getRailStart` exposes the origin rail indices are
  measured from, so waypoints can be anchored in world space instead of
  silently shifting when a player extends the rail at the start end.
- `Create_GantryShaft` now queues `gantry_departed`, `gantry_arrived`,
  `gantry_stalled` and `gantry_assembly_failed`, so a controller can wait on
  an event instead of polling. Nothing upstream fires on any of these; the
  rail is polled for edges every five ticks, and only on shafts that actually
  have a computer attached.

### Fixed

- **`Create_GantryShaft`: `hasCarriage` and `getCarriagePosition` were looking
  for the wrong block.** The carriage-detection test was inverted — it
  required `GantryCarriageBlock.FACING` to point back at the shaft, when in
  Create it points *away* from it. The predicate therefore never matched a
  carriage on the queried rail at all; what it did match was a carriage one
  block away belonging to a *different* rail two blocks away. Since direction
  iteration starts at `DOWN`, the practical effect was "reports the carriage
  below the rail, never its own" — most visible on a stacked gantry, where
  rail, carriage and second rail are exactly that geometry. Reported in #24.
- **`Create_GantryShaft`: rail length and index ran past the end of the rail.**
  The rail walk accepted any neighbouring shaft on the same *axis*; Create
  joins shafts into one rail only on exact facing equality. Two abutting
  shafts facing opposite ways are two rails, and sneak-placing against an
  existing shaft deliberately gives you the opposite facing — so this was one
  keystroke away, not a corner case. Affected `getRailLength`, `getRailIndex`
  and the origin `getCarriagePosition` measures from.
- **`Create_GantryShaft` could load, and generate, chunks from a Lua call.**
  The rail walk called `getBlockState` up to 256 times per direction with no
  load check, and `Level.getBlockState` resolves its chunk with
  `requireChunk = true`. A rail pointing into ungenerated terrain would
  therefore generate it, synchronously, on the server thread. The walk now
  stops at unloaded chunks, as Create's own does.
- **`Create_GantryShaft` documented a redstone behaviour that does not
  exist.** `isPowered` claimed powering a shaft inverts the carriage's
  direction of travel and `getMovementSpeed` claimed to factor that inversion
  in. Create's `getPinionMovementSpeed` reads no redstone state whatsoever. A
  powered gantry shaft stops translating its carriage and transmits rotation
  into the carriage's output shaft instead — the docs had it backwards from a
  real mechanic. Also now documented: the ±0.49 blocks/tick clamp, and that
  `canAssembleOn` answers per-shaft, with `single` shafts never able to
  assemble and the two ends requiring opposite signs.

### Docs

- `altitude_sensor.getVerticalSpeed` documented a distinction no Lua caller
  can observe. The note said "server-side only — returns 0 on the client
  side", which describes the block entity: the finite difference is
  accumulated in a tick handler that returns early on a client level. But
  CC:Tweaked runs Lua on the server, so a peripheral call never sees the
  client copy. Reworded to what is actually observable — one tick of lag, and
  0 until the sensor has ticked twice after being placed or loaded. Same
  wording leak removed from four `gas_provider` balloon getters ("or 0 if no
  server-side balloon" → "or 0 if no balloon is attached"); in a peripheral
  call an attached balloon is always the server one.

## [0.5.2] - 2026-07-25

### Added

- **Releases now publish to CurseForge.** The CurseForge listing had been
  stuck on 0.4.0 since 2026-05-11 while Modrinth carried through 0.5.1, so
  anyone browsing from a launcher's CurseForge index saw a build three
  releases old. Note that Create Aeronautics — which supplies the required
  `simulated` dependency — is published only on Modrinth, and still has to
  be installed from there.

### Fixed

- **Runs on Create: Simulated 1.3.0.** `mods.toml` has always declared
  `simulated [1.2.1,)`, but 1.3.0 renamed `getLaserRange` to
  `getRaycastLength` and retyped the recovery-compass placer component from
  `String` to `UUID`, so the jar would not in fact have run against it. Both
  are bridged: one jar now covers Simulated 1.2.1 through 1.3.0, and Sable
  1.1.x through 2.0.x, with no change to any Lua-visible value.
- `mounted_potato_cannon`: `getAimingVector` and `getBarrelPos` returned
  body/local-frame values instead of the world-frame values their docs
  promise — the aim came back as a fixed body axis (e.g. `{1, 0, 0}`) and
  the muzzle position carried raw sub-level local coordinates. Both now
  project out of the host sub-level (aim rotated into world frame, muzzle
  position projected to world frame), and pass through unchanged when the
  cannon isn't on a sub-level ([#18], [#22]).
- `linked_typewriter`: the `key` event fired before the keypress had been
  applied and carried an "alive" flag read from the pre-update state. It now
  fires once the key has registered, with `true` as the third argument.

### Changed

- Startup logs when Create: Simulated's own ComputerCraft registration is
  suppressed, alongside Avionics' own registration lines. Avionics replaces
  that registration wholesale, and previously nothing in the log said so —
  which made reports about missing or misbehaving Simulated peripherals hard
  to read.
- Internal: the Create-side peripheral table moved out of
  `ComputerBehaviourMixin` into `CreatePeripheralRegistry`; the kinetic SCADA
  pack now routes entirely through `KineticReadback` so its two declarations
  cannot drift; the three CC integration classes share one `add()` helper.
  No behavioural change.
- CI compiles and tests against the ends of the declared upstream ranges
  (Simulated 1.2.1/1.3.0 × Sable 1.1.1/2.0.3), so an upstream rename fails a
  build instead of a user's launch. Adds the first tests in the repo.

## [0.5.1] - 2026-06-09

### Fixed

- **0.5.0 crashed on launch** for everyone: `PeripheralComposition`
  resolved Simulated's portable-engine block-entity holder during mod
  construction, before block-entity registries are bound, throwing
  "Trying to access unbound value". Suppliers are now parked and resolved
  on first lookup. 0.5.0 has been withdrawn from Modrinth and GitHub
  releases — upgrade directly from 0.4.0 to 0.5.1.
- Composed peripherals now report their generic type names: portable
  engines answer `peripheral.hasType(name, "inventory")` and are returned
  by `peripheral.find("inventory")`. 0.5.0 composed only the methods, not
  the types, so scripts that locate inventories by type still missed them
  (follow-up to [#15]).

## [0.5.0] - 2026-06-09 [YANKED]

### Added

- `swivel_bearing`: locking-mode control and assembly diagnostics —
  `isLocked`, `getLockingMode`, `setLockingMode` (one of `locked_always`,
  `locked_default`, `unlocked_default`, `unlocked_always`), and
  `getLastAssemblyException` (the message from the most recent failed
  assembly attempt, or nil). Public API
  `ink.astrius.create_avionics.api.simulated.SwivelBearingExt` —
  mixin-supplied interface for downstream addons.
- Kinetic SCADA pack on bare kinetic blocks: a new `KineticSource` generic
  source applies the full pack to every `KineticBlockEntity` that has no
  explicit peripheral (encased shafts, gearboxes, mixers, …). Thanks
  @TechTastic ([#6]).
- Generic-source methods now compose onto capability-supplied peripherals:
  blocks whose peripheral Avionics supplies via the NeoForge capability
  (e.g. `portable_engine`) also expose matching generic packs instead of
  shadowing them.

### Changed

- **Breaking**: the per-block `getStressCapacity` of the kinetic SCADA pack
  is renamed to `getStressContribution` (on `KineticPeripheral`,
  `SimKineticPeripheral`, and `KineticSource`). The old name collided with
  `Create_Stressometer.getStressCapacity`, which reports the network-wide
  total and keeps its name.
- `gas_provider.getGasType()`: third-party `LiftingGasType` implementations
  now return their class's simple name instead of `"unknown"`. Stock types
  still return `"steam"` / `"default"`.
- Simulated-side peripherals deduplicated against the originals Simulated
  ships: `altitude_sensor`, `gimbal_sensor`, and `linked_typewriter` now
  extend their upstream counterparts; standalone duplicates of the
  nameplate, modulating-link, directional-link, docking-connector,
  nav-table, optical-sensor, and velocity-sensor peripherals were removed
  in favor of upstream's, with method parity preserved. Thanks @TechTastic
  ([#6]).

### Fixed

- Portable engines are inventory peripherals again: the capability-supplied
  peripheral no longer drops CC: Tweaked's generic inventory methods
  ([#15]).

### Docs

- The kinetic SCADA pack is declared once on the `KineticScadaSurface`
  interface; the cct-javadoc fork gained interface scanning
  (1.10.0-mainthread.4) so `@LuaFunction` default methods on interfaces
  document correctly.
- `StressGauge`: use `@code` instead of `@link` for non-peripheral types so
  references render instead of breaking.

## [0.4.0] - 2026-05-11

### Added

- Optional integration with [Create: Offroad](https://maven.ryanhcode.dev/).
  Adds the `wheel_mount` peripheral.
- `wheel_mount`: kinetic SCADA surface plus two independent script overrides.
  `setSteering(-1..1)` / `clearSteering` bypasses the side-redstone read,
  `setBrake(0..1)` / `clearBrake` bypasses the top-of-block redstone read.
  Both are persisted across save/load and synced to the client so the
  wheel visuals match server-side physics. Reads expose tire presence and
  radius, suspension extension, angular velocity, contact-block friction,
  and a `isLiftedUp` flag.
- Public API `ink.astrius.create_avionics.api.offroad.WheelMountExt` —
  mixin-supplied interface for downstream addons driving the overrides
  from Java.

## [0.3.1] - 2026-05-11

### Added

- `gyroscopic_propeller_bearing`: persistent manual-target override that
  replaces the bearing's automatic gravity tracking. `setManualTarget`,
  `clearManualTarget`, `getManualTarget`. State is synced to the client
  and persisted across save/load. The bearing's 12° cone clamp, redstone
  power gate, and stabilization-strength gate still apply on top.
  `setManualTarget` rejects non-finite components and zero-length vectors
  to avoid propagating NaN through Sable physics.
- `gyroscopic_propeller_bearing`: diagnostic reads — `getBlockNormal`,
  `getTiltAngle` (degrees off normal), `getStabilizationStrength` (the
  `[0, 1]` gain combining "contraption assembled / spinning ≥ 1 RPM /
  not in disassembly slowdown").
- Public API
  `ink.astrius.create_avionics.api.aero.GyroscopicPropellerBearingExt`
  — mixin-supplied interface for downstream addons driving the override
  from Java.

### Removed

- `gyroscopic_propeller_bearing.setTilt` and
  `gyroscopic_propeller_bearing.setStrictTilt`. These never appeared on
  the live peripheral in 0.3.0 — CC silently dropped them because
  `List<Double>` is not a supported `@LuaFunction` parameter type. Even
  with marshalling corrected they would not have delivered on their
  documented contract: they are single-tick step primitives that the
  bearing's own physics tick overwrites on the next tick. Use
  `setManualTarget` instead.

## [0.3.0] - 2026-05-10

### Added

- Kinetic SCADA pack: a uniform peripheral surface for every kinetic block —
  `getSelfId`, `getSourceId`, `getSubnetworkAnchorId`, `getNetworkId`,
  `getKind`, `getSpeed`, `hasSource`, `isOverstressed`, `getStressImpact`,
  `getStressCapacity`. Implemented as a new `SimKineticPeripheral` base on
  the simulated side and `KineticPeripheral` on the Create side.
- Create-side peripherals (drop-in replacements for Create's own):
  `Create_CreativeMotor`, `Create_RotationSpeedController`,
  `Create_Speedometer`, `Create_Stressometer`, `Create_MechanicalBearing`,
  `Create_MechanicalPiston`, `Create_RopePulley`, `Create_ElevatorPulley`,
  `Create_ElevatorContact`, `Create_GantryShaft`,
  `Create_SequencedGearshift`.
- `nav_table` per-target metadata: compass, recovery compass, and map targets
  now expose lodestone position, recovery death-pos, and map id/bounds.
- Public API package `ink.astrius.create_avionics.api.create.*` exposing six
  mixin-supplied accessor interfaces (`LinearActuatorExt`,
  `MechanicalBearingExt`, `ElevatorContactExt`, `ElevatorPulleyExt`,
  `GantryShaftExt`, `SequencedGearshiftExt`) for downstream addons.

### Changed

- Several `@LuaFunction`s promoted to `mainThread = true` (notably on
  `physics_assembler` and `swivel_bearing` mutators). Calls still work but
  now yield and run on the server tick.

### Removed

- `propeller.getKineticSpeed()` — use `getSpeed()`.
- `propeller_bearing.getKineticSpeed()` — use `getSpeed()`.
- `propeller_bearing.getStressApplied()` — use `getStressImpact()`.
- `mounted_potato_cannon.getKineticSpeed()` — use `getSpeed()`.
- `analog_transmission.getInputSpeed()` — use `getSpeed()`.
- `analog_transmission.getStressApplied()` — use `getStressImpact()`.
- `analog_transmission.getOutputStressApplied()` — use `getOutputStressImpact()`.

### Fixed

- `gimbal_sensor.getLinearAcceleration` now subtracts gravity. A stationary
  sensor previously reported ~9.8 m/s² on its vertical axis; it now reports
  zero. Scripts that compensated manually must remove that compensation.
- `Create_Stressometer.getSubnetworkAnchorId` is now `mainThread = true`,
  matching the rest of the SCADA pack. The gauge's redeclaration was
  missing the dispatch flag and would race with the server thread when
  walking the kinetic graph.

### Docs

- Site-wide: every kinetic peripheral page now shows the full SCADA pack
  inherited from the abstract bases (~10 extra methods per page that were
  silently invisible before). Root cause was a generic-erasure bug in
  cct-javadoc; fixed in a fork
  ([`SolAstrius/cct-javadoc@131bfa1`](https://github.com/SolAstrius/cct-javadoc/commit/131bfa1)).
- `mainThread = true` methods now render with a styled "Yields" admonition
  auto-emitted from the annotation; the hand-written
  `<p>Yields until the next server tick.</p>` boilerplate has been
  stripped from sources to avoid the resulting duplication.
- Backfilled missing Javadoc on Create-side passthrough methods
  (`CreativeMotor.{set,get}GeneratedSpeed`, `RotationSpeedController.{set,get}TargetSpeed`,
  `SequencedGearshift.{rotate,move,isRunning}`) and the eight SCADA
  redeclarations on `Create_Stressometer`.

## [0.2.1] - 2026-05-08

### Added

- Docs site at <https://solastrius.github.io/CreateAvionics> with cct-javadoc
  + illuaminate, `@cc.module` annotations on all peripherals, units on
  thrust/airflow/sail_power/gas_output, and a parallel/mainthread guide.
- New sensor methods and unit documentation across altitude, gimbal, optical,
  laser, velocity, gas-provider, throttle-lever, nameplate.

### Changed

- Widen float returns to double across the Lua API for consistency.
- Mark state-mutating setters as `mainThread = true` (yields, runs on server
  tick).

### Fixed

- Off-thread state mutation on `setName`, `setTargetAmount`, `setLimit`.

## [0.2.0] - 2026-05-08

### Added

- Peripherals: `throttle_lever`, `laser_pointer`, `laser_sensor`,
  `rope_winch`, `propeller`, `propeller_bearing`, `gyroscopic`,
  `mounted_potato_cannon`, `directional_gearshift`.
- Mod metadata: icon, displayURL, NeoForge update checker.
- CI: build, release, and dependabot workflows; javadoc jar.

### Fixed

- `laser_pointer` published method name (`getLaserRange`).
- NeoForge version range and CI YAML quoting issues.

[#1]: https://github.com/SolAstrius/CreateAvionics/issues/1
[#6]: https://github.com/SolAstrius/CreateAvionics/pull/6
[#15]: https://github.com/SolAstrius/CreateAvionics/issues/15
[#18]: https://github.com/SolAstrius/CreateAvionics/issues/18
[#22]: https://github.com/SolAstrius/CreateAvionics/issues/22
[#28]: https://github.com/SolAstrius/CreateAvionics/issues/28
[#29]: https://github.com/SolAstrius/CreateAvionics/issues/29
[#30]: https://github.com/SolAstrius/CreateAvionics/issues/30

[Discord]: https://discord.gg/yZxktK59ux
[Telegram]: https://t.me/+c3qBAZD2bUw2YjQy
[the ship bridge]: https://solastrius.github.io/CreateAvionics/guide/ship_bridge.html
[the instruments]: https://solastrius.github.io/CreateAvionics/guide/instruments.html

[Unreleased]: https://github.com/SolAstrius/CreateAvionics/compare/v0.8.3...HEAD
[0.8.3]: https://github.com/SolAstrius/CreateAvionics/compare/v0.8.2...v0.8.3
[0.8.2]: https://github.com/SolAstrius/CreateAvionics/compare/v0.8.1...v0.8.2
[0.8.1]: https://github.com/SolAstrius/CreateAvionics/compare/v0.8.0...v0.8.1
[0.8.0]: https://github.com/SolAstrius/CreateAvionics/compare/v0.7.0...v0.8.0
[0.7.0]: https://github.com/SolAstrius/CreateAvionics/compare/v0.6.0...v0.7.0
[0.6.0]: https://github.com/SolAstrius/CreateAvionics/compare/v0.5.2...v0.6.0
[0.5.2]: https://github.com/SolAstrius/CreateAvionics/compare/v0.5.1...v0.5.2
[0.5.1]: https://github.com/SolAstrius/CreateAvionics/compare/v0.5.0...v0.5.1
[0.5.0]: https://github.com/SolAstrius/CreateAvionics/compare/v0.4.0...v0.5.0
[0.4.0]: https://github.com/SolAstrius/CreateAvionics/compare/v0.3.1...v0.4.0
[0.3.1]: https://github.com/SolAstrius/CreateAvionics/compare/v0.3.0...v0.3.1
[0.3.0]: https://github.com/SolAstrius/CreateAvionics/compare/v0.2.1...v0.3.0
[0.2.1]: https://github.com/SolAstrius/CreateAvionics/compare/v0.2.0...v0.2.1
[0.2.0]: https://github.com/SolAstrius/CreateAvionics/releases/tag/v0.2.0
