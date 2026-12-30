---
module: [kind=guide] directions
---

# Fore, aft, port, starboard

Ships have their own words for directions, and the controller uses them for everything: names,
`zone`, `faces`, `push` and `offset`. Sensors don't. They measure along +X, +Y and +Z. This page
covers both, and where they meet.

<a id="the-bow"></a>

## The bow

The bow is the front of the ship. The first controller you place decides it: whichever way that
controller faces is forward. The arrow on top of every controller shows it.

- **fore** is towards the bow, **aft** is towards the back
- **starboard** is right when you look towards the bow, **port** is left
- **up** and **down** are up and down

Hit the side of a controller with a wrench to turn the bow by a quarter. All the names change at
once, so a script written for the old bow finds nothing, instead of steering the wrong way.

<a id="sits-points-pushes"></a>

## Sits, points, pushes

These are three different things, and mixing them up is the easiest way to fly backwards.

![A propeller at the stern sits aft, points aft and pushes the ship fore.](../images/sits-points-pushes.webp)

The name of a propeller only tells you where it **sits**. Ask `parts()` for the other two.

<a id="where-it-sits"></a>

## Where it sits

![The hull seen from above, split into thirds along its length and into port and starboard, with the zone name on each part.](../images/hull-zones.webp)

`zone` is one of those words. When you filter by it, every word has to match, so `zone = "aft"`
finds `aft`, `aft_port` and `aft_starboard`.

`offset` is more exact: blocks from the centre of mass, as a table with `fore`, `starboard` and
`up`. Aft, port and down are negative. If you move weight around, the offsets move too.

Names stay when the ship grows. A propeller that was `fore` keeps that name even if you build ten
more blocks in front of it. New blocks go by the new size, and turning the bow renames everything.

<a id="which-way-it-points"></a>

## Which way it points

`faces` depends on the block:

| Block | `faces` is |
|---|---|
| Optical sensor, laser pointer, radar | where the beam goes |
| Docking connector | where it connects |
| Propeller, propeller bearing | where the blades are, and where the air goes while `getThrust()` is positive |
| Create Propulsion thruster | the side of the ship it's mounted on |
| Wing | the side it lifts towards |

<a id="which-way-it-pushes"></a>

## Which way it pushes

`thrust` is a list, because some thrusters have several nozzles. Each entry has a `push`, and that's
where **the ship** goes, not the air.

- **Propellers** push away from the side they face. They also work in reverse, so filtering by
  `push = "fore"` or `push = "aft"` finds the same propellers. `push` in the result is the direction
  while `getThrust()` is positive.
- **Create Propulsion thrusters** push towards the side they face. **Gadgets & Gizmos thrusters**
  push away from it.
- **Four-nozzle RCS thrusters** push sideways, once per nozzle. `nozzle` is what the thruster's own
  methods want: a number for Create Propulsion, `"north"`, `"east"`, `"south"` or `"west"` for
  Gadgets & Gizmos.

<a id="names"></a>

## What's in a name

| Block | Its name says | Example |
|---|---|---|
| Propellers, engines, thrusters, burners, steering bearings | where it sits | `ship_propeller_bearing_aft_port_0` |
| Optical sensor, laser pointer, radar, docking connector, train coupler | where it points | `ship_radar_fore_0` |
| Velocity sensor | the axis it measures | `ship_velocity_sensor_forward_0` |
| Everything else | nothing, only a number | `ship_gimbal_sensor_0` |

The numbers start at 0 and count within the same name. A block in the centre has no zone in its
name: `ship_propeller_bearing_0`.

<a id="axes"></a>

## Sensors use +X, +Y, +Z

Velocity sensor, gimbal sensor, navigation table and the vectors from propeller bearings use the
ship's own axes. Before the ship first moves, +X is east, +Y is up and +Z is south. After that they
turn with the ship. They don't care where the bow is.

![Two identical ships flying forward. With the bow on the +Z side the forward velocity sensor reads positive, with the bow on the -Z side it reads negative.](../images/bow-and-axes.webp)

So `ship_velocity_sensor_forward_0` measures along the line from bow to stern, but the sign follows
+X or +Z. **If your bow points to -Z or -X, flying forward reads as a negative speed.**
`getHeading()` has the same catch: it tells you where the +Z side points.

There's no method that says which axis the bow is on. If your script needs to know, compare a
propeller bearing's `faces` with its vector:

```lua
local controller = peripheral.find("avionics_controller")
local part = controller.parts{ type = "propeller_bearing" }[1]
local v = peripheral.wrap(part.name).getFacingVector()
print(part.faces, "is", v[1], v[2], v[3])
```

If that prints `aft is 0 0 1`, then aft is +Z and your bow is on the -Z side.

<a id="trains"></a>

## Trains

![Two coupled cars. The second is coupled backwards, so its fore end points to the back of the train.](../images/reversed-car.webp)

Every car has its own controller and its own bow. If a car is coupled backwards, its `fore` end is
at the back. `cars()` tells you which ones are, with `reversed`.

<a id="arms"></a>

## Arms and turrets

Things on a hinge or a bearing get the joint's name as a prefix, such as `train_wagon_1_hinge_1`.
They use the same bow as the car they're on, as it was when the joint was straight. Their `offset`
is measured from the arm's own centre of mass, not the car's.
