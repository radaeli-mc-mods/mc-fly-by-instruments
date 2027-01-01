<p align="center" style="text-align: center;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/media-kit/hero.png" alt="Aeronautics: Fly by Instruments" width="1600"></p>

<p align="center" style="text-align: center;">An addon for <b>Create Aeronautics</b></p>

---

<p align="center" style="background-color: #f7f1e8; text-align: center; padding-top: 6px;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/section-titles/what_it_is.png" alt="WHAT IT IS?" width="240"></p>

Flying a **Create Aeronautics** airship by eye works until the fog rolls in, the sun goes down or a ridge shows up where you didn't expect one. **Aeronautics: Fly by Instruments** gives your ship a real cockpit: **5 sensors** on the hull, an **Avionics Computer** that warns you about terrain and failing systems, and **Modular Tables** you fill with flight instruments, warning lamps, voice callouts and switches.

Everything is wired with physical **Avionics Wire**, works on moving ships and reads out to Create **Display Links**, redstone, **Redstone Links** and, if you play with it, **CC:Tweaked**. Every block and module is crafted on a standard **Crafting Table** and has Create-style **Hold [Shift]** tooltips.

---

<p align="center" style="background-color: #f7f1e8; text-align: center; padding-top: 6px;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/section-titles/what_can_it_do.png" alt="WHAT CAN IT DO?" width="240"></p>

<p align="center" style="text-align: center;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/media-kit/sensors.png" alt="Sensors: Radar Altimeter, Terrain Scanner, Advanced Terrain Scanner, Attitude Reference Unit, System Probe" width="1600"></p>

- **What it does:** **Radar Altimeter** measures height above the ground (up to `128` blocks) · **Terrain Scanner** watches a `90°` cone ahead (up to `128` blocks) · **Advanced Terrain Scanner** splits front, left and right with an aperture of `30–180°` · **Attitude Reference Unit** reads pitch, bank, heading, turn rate, slip, vertical speed and altitude · **System Probe** watches the fluid, FE or items of any tank, battery or inventory (chests, Create Vaults) it sits on.
- **Hooks up to:** a redstone signal that rises with altitude or as obstacles get closer (invertible), a **Redstone Link** frequency, **Display Links**, **CC:Tweaked** and the avionics network.
- **Good to know:** scanners turn their rays a little on every scan and remember contacts for a second, so they miss less over time. The **Attitude Reference Unit** can be calibrated level and shows its status on **Engineer's Goggles**. The **System Probe** warns at levels you set under a name you choose (**Fuel**, **Battery** or your own), with an **Items** mode that can count only the items in a `9`-slot filter.

<p align="center" style="text-align: center;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/media-kit/instruments.png" alt="Flight instruments on Modular Tables, each with its item: Attitude Indicator, Altimeter, Vertical Speed Indicator, Turn Coordinator, Navigation Display, FMS" width="1600"></p>

- **What it does:** **Attitude Indicator** (`2×2` or `3×3`) with speed and altitude tapes · **Altimeter** and **Vertical Speed Indicator** (`1×1` or `2×2`) with a selected altitude and its own alert · **Turn Coordinator** (`1×1` or `2×2`) with a standard-rate mark you set (`3°/s` by default) and a slip ball · **Navigation Display** (`2×2` or `3×3`) as a compass rose or a moving map at `125`–`2000` blocks · **FMS** (`2×3`) with waypoints, distance, bearing and ETA.
- **Hooks up to:** the nearest **Attitude Reference Unit** on the network; the Navigation Display also reads the **FMS** on the same panel, and its map adds a **terrain view (TAWS)** in green, amber and red when a Terrain Scanner is on board. A **Dial Knob** can set the selected altitude or the map scale.
- **Good to know:** every screen has a **Day / Night / Auto** setting and stays readable under shader packs. A **TERRAIN** or **PULL UP** alert brings the terrain map up on its own. Link an **FMS Compass** from the FMS screen and put it in an Aeronautics **Navigation Table** to steer it to your active waypoint.

<p align="center" style="text-align: center;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/media-kit/warnings.png" alt="Warnings: Lamp Module, Buzzer, Aural Warning Module, Gauge Module, EICAS Screen Tile" width="1600"></p>

- **What it does:** **Lamp Modules** (`1×1` and `2×1`) light red or amber for a GPWS warning, caution, INOP, a single function, a Systems alert, a Redstone Link or a Lua script · **Buzzer** sounds until silenced · **Aural Warning Module** speaks PULL UP, TERRAIN, SINK RATE, BANK ANGLE, altitude marks and minimums, in order of priority · **Gauge Module** (`2×1`) shows a probe, Stressometer or Speedometer as a lit bar or, in the **Needle Dial** shape, a needle · **EICAS Screen Tile (Experimental)** fuses into one systems screen of up to `6×6` cells with bars, arcs, readouts and the alert list over up to `6` pages.
- **Hooks up to:** the Avionics Computer's GPWS and Systems alerts, Redstone Link frequencies and CC:Tweaked. Lit lamps also give off block light.
- **Good to know:** click a lit lamp or a sounding buzzer to silence the panel; **Sneak + click** opens a buzzer's settings. Silencing never mutes a spoken **PULL UP** unless the server allows it. EICAS alerts blink until acknowledged and can bring their page up.

<p align="center" style="text-align: center;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/media-kit/controls.png" alt="Panel controls: Toggle Switch, Pushbutton, Dial Knob" width="1600"></p>

- **What it does:** **Toggle Switch** sends a Redstone Link signal (optionally inverted), inhibits a GPWS function or turns on low altitude mode · **Pushbutton** silences the panel, runs the GPWS self-test, steps or clears the FMS destination, flips Navigation Display and EICAS pages or sends a Redstone Link pulse · **Dial Knob** sends an analog Redstone Link signal or sets the GPWS sensitivity, minimums, selected altitude or map scale.
- **Hooks up to:** Redstone Links, the panel's own instruments and CC:Tweaked.
- **Good to know:** scroll while aiming at a Dial Knob to turn it either way.

<p align="center" style="text-align: center;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/media-kit/network.png" alt="Avionics network: Avionics Computer, Modular Table, Table Holder, Wire Connector, Wire Support" width="1600"></p>

- **What it does:** the **Avionics Computer** runs the **GPWS** (Terrain ahead, Pull up, Sink rate, Altitude loss, Too low, Bank angle) and the **Systems** alerts (Overstress from Create Stressometers, plus one alert per probe name). **Terrain** and **Pull up** go off by time to impact (`20 s` and `10 s`), so faster ships are warned earlier, and with a front scanner the computer also follows your flight path through the loaded terrain for up to `24 s`.
- **Hooks up to:** **Modular Tables** (a `3×3` grid of cells; tables side by side form one panel), **Copycat Modular Tables** dressed in any block, **Table Holders** that hold whole panels over empty space and tilt them in `5°` steps (up to `45°`), and **Avionics Wire** hung between **Wire Connectors** and **Wire Supports** (`8` blocks of wire per item, spans up to `24` blocks). Create **Speedometers** and **Stressometers** join through a Wire Connector.
- **Good to know:** a table placed on an Avionics Computer joins its network without any wire. Press **`V`** for the **Wiring View**, which shows every wire through blocks, and cut a single wire with a **Wrench** there. Sensitivity, per-function inhibit and a self-test live on the computer's screen.

### Make it yours

**Every table module has several finishes and most have more than one shape.**

<p align="center" style="text-align: center;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/change-model-gui.png" alt="Module model screen of a Toggle Switch: the models on the left, a turning 3D preview on the right" width="640"></p>

- **Models:** pick a finish and a shape from the **Model** button on the module's screen, with a 3D preview. The item keeps it when you remove the module.
- **Placement:** scroll while aiming at a table to turn a module before mounting it; the highlight turns green when it fits and red when it doesn't.

### Create integration

**Your instruments talk to the rest of your Create build.**

- **Display Links:** the sensors, the Attitude Reference Unit, the Avionics Computer (GPWS and Systems), the FMS and the System Probe write their readings to signs, **Display Boards** and **Nixie Tubes** (with a compact Nixie format).
- **Moving ships:** sensors, tables and wires keep working on assembled **Create Aeronautics** ships and contraptions.
- **Ponder:** `20` tutorial scenes in English and Brazilian Portuguese, with **PonderJS** installed.

---

<p align="center" style="background-color: #f7f1e8; text-align: center; padding-top: 6px;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/section-titles/how-do-i-use-it.png" alt="HOW DO I USE IT?" width="440"></p>

1. **Mount the sensors:** put a **Radar Altimeter** under the hull, a **Terrain Scanner** at the nose and an **Attitude Reference Unit** anywhere on the ship. Open each one to set its range, its **Looks at** side or its frame.
2. **Place the brain:** put an **Avionics Computer** on board and a **Modular Table** in the cockpit (or right on top of the computer).
3. **Wire it up:** mount a **Wire Connector** on each device, then use **Avionics Wire** on the first connector, on any **Wire Supports** along the way and on the last connector. Press **`V`** to check the network.
4. **Build the panel:** right-click the table with modules (instruments, lamps, buzzers, controls). Right-click an installed module to set it up; use a **Wrench** to take it off.
5. **Fly:** the computer warns you through the lamps, buzzers and callouts on your panel. Click a lit lamp to silence it.

> **Heads up:** instruments read the **nearest Attitude Reference Unit** and alerts come from the **Avionics Computer** on the same network. If a screen shows a flag or a lamp says **INOP**, check the wire with the **Wiring View** first.

---

<p align="center" style="background-color: #f7f1e8; text-align: center; padding-top: 6px;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/section-titles/cc.png" alt="WHAT ABOUT COMPUTERS?" width="440"></p>

With **CC:Tweaked** installed, every device is a peripheral, and the mod pushes events so your scripts don't have to poll:

| Peripheral | What you get |
| :--- | :--- |
| `radar_altimeter`, `terrain_scanner`, `terrain_scanner_advanced` | Readings, contacts, settings and scan events |
| `attitude_reference_unit` | Pitch, bank, heading, turn rate, slip, vertical speed, altitude |
| `avionics_computer` | GPWS and Systems state, inhibits, self-test, callouts, `gpws_alert_changed` and `system_alert_changed` events |
| `modular_table` | Every module on the panel: lamps you light from Lua, switch/button/dial events, instrument settings, FMS, Navigation Display, EICAS pages |
| `system_probe` | Fill level, thresholds and alerts |

```lua
while true do
  local _, _, fn, _, severity = os.pullEvent("gpws_alert_changed")
  print(fn .. " is now " .. severity)
end
```

A full example lives in [`docs/examples/interactive-cockpit.lua`](https://github.com/radaeli-mc-mods/mc-fly-by-instruments/blob/main/docs/examples/interactive-cockpit.lua).

---

<p align="center" style="background-color: #f7f1e8; text-align: center; padding-top: 6px;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/section-titles/can_i_config.png" alt="CAN I CONFIGURE IT?" width="440"></p>

Server options live in `config/aeronautics_fly_by_instruments-server.toml` (a copy in a world's `serverconfig/` folder overrides it for that world). Everything else (ranges, frequencies, alerts, callouts, waypoints) is set on each device.

| Option | Side | Default | What it does |
| :--- | :--- | :--- | :--- |
| `radarAltimeterMaxRange` / `terrainScannerMaxRange` | Server | `128` / `128` | How far the sensors can see, in blocks |
| `sensorScanIntervalTicks` | Server | `5` | Ticks between sensor scans |
| `terrainScannerMemoryTicks` | Server | `20` | How long scanners remember a contact (`0` = latest scan only) |
| `terrainLookaheadMaxDistance` | Server | `256` | How far the computer follows your flight path through terrain (`0` disables) |
| `wireMaxSpan` / `wireMaxPoints` / `wireBlocksPerItem` | Server | `24` / `32` / `8` | Longest wire span, most nodes per wire, blocks of wire per item |
| `lampLightLevel` | Server | `5` | Block light from a fully lit panel (`0` disables) |
| `calloutSilenceMutesPullUp` | Server | `false` | Let a panel silence also mute the spoken PULL UP |
| `tableTiltMaxDegrees` | Server | `45` | Steepest Table Holder tilt (`0` disables the ball joint) |
| `maxAvionicsNetworkBlocks` | Server | `4096` | Most blocks visited when looking up one avionics network |

---

<p align="center" style="background-color: #f7f1e8; text-align: center; padding-top: 6px;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/section-titles/whats_next.png" alt="WHAT'S NEXT?" width="240"></p>

- **Autoflight:** an autopilot that flies your ship by working the controls you already built and mapped (throttle, pitch, yaw), instead of moving the ship by itself. It is still being designed.
- **EICAS Screen Tile**, **I/O Port**, **I/O Manager** and the creative-only **Avionics Network Bridge** are **Experimental**: they work, but may change between versions.

---

<p align="center" style="background-color: #f7f1e8; text-align: center; padding-top: 6px;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/section-titles/requirements.png" alt="REQUIREMENTS" width="340"></p>

- **Minecraft:** `1.21.1`
- **Mod Loader:** NeoForge (`21.1.236+`)
- **Required:** **Create** (`6.0.10+`), **Create Aeronautics** (`1.3+`), **Sable** (`2.0.5+`, `<2.1.0`) and **R-UI Lib** (`0.18.0+`)
- **Optional:** **CC:Tweaked** (`1.120.0+`) for peripherals and scripts; **PonderJS** (`1.21.1-2.4.0+`) for the Ponder tutorials
- **Environment:** Required on both **client and server**.

---

<p align="center" style="background-color: #f7f1e8; text-align: center; padding-top: 6px;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/section-titles/found_a_bug.png" alt="FOUND A BUG?" width="240"></p>

Open an issue on [GitHub Issues](https://github.com/radaeli-mc-mods/mc-fly-by-instruments/issues) and include:

- Your **Minecraft**, **NeoForge**, **Create**, **Create Aeronautics** and **Sable** versions (plus whether **CC:Tweaked** is installed)
- Which block or module you were using and what you expected it to show or do
- Your `latest.log` if the game crashed

---

<p align="center" style="background-color: #f7f1e8; text-align: center; padding-top: 6px;"><img src="https://raw.githubusercontent.com/radaeli-mc-mods/mc-fly-by-instruments/main/docs/gallery/section-titles/can_i_use.png" alt="CAN I USE THIS IN A MODPACK?" width="440"></p>

Yes. **Aeronautics: Fly by Instruments** is licensed under **MIT**, so feel free to include it in any modpack, public or private.

---

*See the [CHANGELOG](https://github.com/radaeli-mc-mods/mc-fly-by-instruments/blob/main/CHANGELOG.md) for what changed in each version.*
