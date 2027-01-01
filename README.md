# Create: Avionics

ComputerCraft peripherals for [Create: Simulated][simulated] and
[Create: Aeronautics][aeronautics]. Drop-in: requires unmodified Simulated
1.3.1+, no fork or patch needed.

**[📖 Docs][docs]** · **[Modrinth][modrinth]** · **[Releases][releases]** · **[Discord][discord]** · **[Telegram (RU)][telegram]** · **[MC百科 (中文)][mcmod]**

## What's in the box

A full set of CC: Tweaked peripherals for every instrumentable Simulated
and Aeronautics block — flight sensors, scriptable controls, propulsion,
links, comms. The [docs site][docs] has the full API reference with units
and body-frame conventions; before writing tight control loops, read the
[guide on `mainThread` setters and the `parallel.waitForAll` idiom][mainthread-guide].

Avionics also adds blocks of its own:

- **Weather instruments**: thermometer, hygrometer, barometer, rain gauge and
  almanac, reading the air wherever they are, including from a flying ship.
- **Avionics controller**: connects every peripheral on a ship to the computer
  it is wired to or placed against, under stable names relative to the ship's
  bow, and acts as the ship's transponder. On a Create Simurail or Create:
  Loconautics train, the controllers of coupled cars join one network.
- **Radar Mk.1**: a single forward beam that reports ships, terrain and their
  closing speed.

Looking at a block with goggles shows every name a computer can use for it.

See the guides to the [ship bridge][bridge-guide] and the [instruments][instruments-guide].

## Override mechanism

A single Mixin cancels upstream's `ComputerCraftPeripherals#init()` and the
addon's `SimulatedCCIntegration` re-registers the entire peripheral set via
the published `SimPeripheralService` SPI. Additional Mixins add the missing
fields and getters to upstream BlockEntities so the readouts above resolve
against stock Simulated/Aeronautics jars.

## Requirements

- Minecraft 1.21.1
- NeoForge 21.1.247+
- Create 6.0.10+
- Create: Simulated 1.3.1+
- Sable 2.0.4+
- CC: Tweaked 1.115+
- Create: Aeronautics 1.3.1+ *(optional, required for hot_air_burner and
  steam_vent)*
- Weather and climate mods *(optional, read by the instruments)*: Thermoo,
  Serene Seasons, Ecliptic Seasons, Cold Sweat, ProtoManly's Weather, Project Atmosphere,
  Advanced Weather, Petrichor, Hoarfrost

Avionics has blocks, so it is needed on clients as well as the server.

Create Simurail, Create: Loconautics, Create Propulsion and Gadgets & Gizmos
are read by reflection when installed; none of them is needed to build or run.

## Pairs well with

- [`ccc`](https://modrinth.com/resourcepack/ccc) — Create-styled CC textures
- [`create-computercraft`](https://modrinth.com/resourcepack/create-computercraft)

## License

MIT, see LICENSE.md and NOTICE.md.

By Sol Astrius Phoenix (SolAstrius; 君星阳 on [MC百科][mcmod-author]).

[simulated]: https://github.com/Creators-of-Aeronautics/Simulated-Project
[aeronautics]: https://modrinth.com/mod/create-aeronautics
[docs]: https://solastrius.github.io/CreateAvionics/
[modrinth]: https://modrinth.com/mod/create-avionics
[releases]: https://github.com/SolAstrius/CreateAvionics/releases
[mainthread-guide]: https://solastrius.github.io/CreateAvionics/guide/mainthread.html
[discord]: https://discord.gg/yZxktK59ux
[telegram]: https://t.me/+c3qBAZD2bUw2YjQy
[mcmod]: https://www.mcmod.cn/class/28810.html
[mcmod-author]: https://center.mcmod.cn/1588283/
[bridge-guide]: https://solastrius.github.io/CreateAvionics/guide/ship_bridge.html
[instruments-guide]: https://solastrius.github.io/CreateAvionics/guide/instruments.html
