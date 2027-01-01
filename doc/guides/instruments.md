---
module: [kind=guide] instruments
---

# Weather instruments

Five blocks with dials that also work as peripherals. On a ship, the
[avionics controller](ship_bridge.html) bridges them like any other peripheral.

| Block | Type | Reads | Unit |
|---|---|---|---|
| Thermometer | `thermometer` | air temperature | `C` |
| Hygrometer | `hygrometer` | relative humidity, 0..1 | `rh` |
| Barometer | `barometer` | static pressure | `hPa` |
| Rain gauge | `rain_gauge` | precipitation rate, plus the total collected | `mm/h` |
| Almanac | `almanac` | progress through the year, or the moon's cycle | `year` or `moon` |

Every instrument has `getValue`, `getUnit` and `read` (see
[instrument](../peripheral/instrument.html)). The rain gauge and almanac add methods of their own.

Readings update once a second at the block's position in the world, including on a moving ship.

<a id="where-the-readings-come-from"></a>

## Where the readings come from

The `source` field of `read` tells you where a reading came from:

- Temperature and humidity come from [Thermoo](https://modrinth.com/mod/thermoo) when installed,
  including any mod that plugs into it. Otherwise they are estimated from biome and altitude, plus
  time of day and weather.
- Pressure comes from Sable's air physics, so it falls with altitude the same way buoyancy does.
  Rain drops it by 8 hPa and thunder by 22 hPa, even under a roof or in a desert. If another mod
  already changes Sable's pressure for weather, the barometer uses that value directly.
- Precipitation measures what falls on the rain gauge, with snow counted as its melted water.
  Anything solid or liquid straight above it in the world blocks the gauge. That includes terrain,
  another ship or part of its own tilted ship.
- With [Advanced Weather](https://modrinth.com/mod/advanced-weather) installed, temperature, humidity
  and precipitation come from it, and its highs and lows move the barometer instead of the fixed
  drops for rain and thunder. Its rain and snow fall in every biome, deserts included.
- The year comes from [Serene Seasons](https://modrinth.com/mod/serene-seasons) in the Overworld, or
  from [Ecliptic Seasons](https://modrinth.com/mod/ecliptic-seasons) where its seasons are on.
  Ecliptic also provides the 24 solar terms (`getSolarTerm`) and regional weather for pressure,
  humidity and precipitation. Without seasons, the almanac follows the moon instead (`"moon"`), and
  the season methods return `nil` while `getMoonPhase` still works.

<a id="wind"></a>

## Wind

There is no wind instrument. With Advanced Weather or
[ProtoManly's Weather](https://modrinth.com/mod/protomanlys-weather), a
[velocity sensor](../peripheral/velocity_sensor.html) measures the wind along its axis, on a ship or
on the ground:

```lua
local sensor = peripheral.find("velocity_sensor")
local wind = sensor.getVelocity() - sensor.getAirspeed()
```

It is positive when the air moves towards the sensor's +X, +Y or +Z. Three sensors at right angles
give the whole wind.

The wind pushes ships, but wings and propellers work by speed over the ground. A headwind gives no
extra lift.
