---
module: [kind=guide] instruments
---

# Weather instruments

Five instruments read the air around them. Each is a block with a dial and a
peripheral; on a ship, the [avionics controller](ship_bridge.html) bridges them
like any other peripheral.

| Block | Type | Reads | Unit |
|---|---|---|---|
| Thermometer | `thermometer` | air temperature | `C` |
| Hygrometer | `hygrometer` | relative humidity, 0..1 | `rh` |
| Barometer | `barometer` | static pressure | `hPa` |
| Rain gauge | `rain_gauge` | precipitation rate, plus the total collected | `mm/h` |
| Almanac | `almanac` | progress through the year, or the moon's cycle | `year` or `moon` |

Every instrument has `getValue`, `getUnit` and `read`; see
[instrument](../peripheral/instrument.html). The rain gauge and almanac add methods of
their own.

Readings are taken once a second and cached on the block, so polling is cheap. An
instrument measures at its position in the world: on an airship, it reads the air
the airship is flying through, not the air of the plot the ship's blocks are kept
in.

## Where the readings come from

Instruments don't talk to climate mods directly. The `source` field of `read`
says where a value came from.

- **Temperature and humidity** come from [Thermoo]'s environment when it is
  installed. Any mod that plugs into Thermoo as a temperature provider is picked up
  this way. Without Thermoo they are estimated from the biome, height, time of day
  and weather.
- **Pressure** comes from Sable's dimension physics: the same pressure that airship
  buoyancy uses, so it falls with altitude exactly as lift does. If another mod
  already changes that pressure (FlyHigher's rain and thunder, or a climate
  simulation), the barometer shows Sable's value as is, so it reads what the ship
  flies in and never counts the weather twice. Otherwise rain lowers it by 8 hPa and
  thunder by 22, wherever the barometer stands: under a roof and in a desert too,
  since pressure belongs to the air, not to what falls on the block. With
  [Ecliptic Seasons]' regional weather, that is the weather of the region the
  barometer is in.
- **Precipitation** is what is falling on the gauge right now; snow counts as its
  water equivalent. A gauge under a roof catches nothing, and a roof is anything solid
  or liquid straight above it in the world: terrain, another ship overhead, or the
  gauge's own ship, whatever its attitude (a cabin roof, the envelope, or the deck when
  the ship flies upside down).
- **The year** comes from [Serene Seasons] in the Overworld, or from
  [Ecliptic Seasons] wherever its seasons are on. Ecliptic also gives the year's 24
  solar terms (`getSolarTerm`, e.g. `"grain_rain"`), and, where its weather is
  regional, the rain and snow on the gauge and the humidity come from it too. Without
  either, or in other dimensions, the almanac's dial shows the moon instead: the unit
  is `moon`, the season methods return nil, and `getMoonPhase` still works.

[Thermoo]: https://modrinth.com/mod/thermoo
[Serene Seasons]: https://modrinth.com/mod/serene-seasons
[Ecliptic Seasons]: https://modrinth.com/mod/ecliptic-seasons
