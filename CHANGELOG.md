# Changelog

All notable changes to Aeronautics: Fly by Instruments are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this
project follows [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.6.0-beta.9] - 2027-01-01

### Added

- Added **flows** to the I/O Manager: a node editor where you drag the blocks on the cable onto a canvas and wire what they read to what other blocks do, such as a lever to several burners or a tank level to a Nixie Tube. Nothing changes in the world until you apply, and values show live on the nodes while it runs.
- Added triggers to flows: at intervals, when a reading changes or crosses a limit, on a Linked Typewriter key, on redstone at the Manager, and ready-made ones for each sensor, alert and control.
- Added logic, math, timing and variables to flows, with subflows, undo, a history of versions, examples to start from, and copying a flow as text to share it.
- Added table switches, buttons, dials, lamps, buzzers and the FMS, and the Avionics Computer's alerts and flight phase, to flows, with no I/O Port needed.
- Added direct commands to I/O Ports for blocks redstone cannot set, such as the exact angle of a Steering Wheel or the text on a Nixie Tube.
- Added `getFlows`, `setFlowEnabled`, `getVariables`, `getVariable` and `setVariable` to the `io_manager` peripheral, with the `io_flow_switched` and `io_variable_changed` events.
- Added a Ponder scene about flows to the I/O Manager.
- Added the server settings `flowMaxNodes` and `flowMaxStepsPerTick`.
- Added two readings to the I/O Port: whether a Throttle Lever is inverted, and whether an Elevator Pulley is moving.

### Changed

- Changed the required R-UI Lib to 0.18.0 or newer.

### Fixed

- Fixed schematics printed in survival losing the settings of the mod's blocks: an I/O Port keeps its name, labels and output, a System Probe its name and limits, and the Radar Altimeter, Terrain Scanners and Attitude Reference Unit their configuration. Avionics Wire is still not copied.
- Fixed panels on a Table Holder jumping, freezing or moving backwards while they tilt on a server that lags, and made a panel that gets a new tilt halfway turn on without a jerk.
- Fixed the spinning part of the Attitude Reference Unit and the opening of the FMS compass jumping on a server that lags.
- Fixed an I/O Port on a Velocity Sensor showing the full scale as a negative number, which left its gauge without a scale.

## [0.6.0-beta.8] - 2026-12-31

### Added

- Added the craftable, Experimental **I/O Port**, a small piece you place on a block to read what that block has to say (a Steering Wheel's angle, a lever's position, a Stressometer's load, a Table Holder's tilt, and many more Create, Create Aeronautics and vanilla blocks), label each reading, and drive the block with redstone from 0 to 15 from its screen or CC:Tweaked. It tells you which block it reads when you place it and sinks into blocks that are not a full cube. Labelled readings feed Gauge Modules, the EICAS, Display Links and CC:Tweaked.
- Added the craftable, Experimental **I/O Manager**, which lists every I/O Port on the cable with its labelled readings and output, searchable.
- Added an **AGL** reference to the Altimeter Module (1x1 and 2x2): the height above the ground, straight from a Radar Altimeter on the cable, with no Attitude Reference Unit needed. Also in CC:Tweaked, as `agl` in `setAltitudeReference`.
- Added weights to every block of the mod, so they count properly on an aircraft: sensors and the Avionics Computer weigh as much as a regular block, smaller devices half, and tables, ports, probes and wire pieces a quarter.

### Changed

- Changed the mod's blocks to relay the avionics network: Wire Connectors on different faces of the same sensor, computer, table or Table Holder are now one network, so a cable can reach one face and carry on from another. Blocks from Minecraft and other mods do not relay. In existing worlds, separate cable runs that meet on one of the mod's blocks become one network.
- Changed Wire Connectors and Wire Supports to take up to eight wires each. Up to three run side by side on a support; more are drawn as one thick cable.
- Changed breaking a Wire Support to keep its wires: they reconnect straight between the points on either side and the spare wire drops. They still drop whole if the new span would be too long, or when you break a Wire Connector.
- Changed the Table Holder to face you, sideways as on a wall, when you sneak while placing it, even on the floor.

### Fixed

- Fixed table modules not finding an Attitude Reference Unit wired to a different connector of the Avionics Computer than the table.

## [0.6.0-beta.6] - 2026-12-26

### Added

- Added a **low altitude mode** to the Avionics Computer for flying close to the ground on purpose: it keeps PULL UP, TERRAIN and SINK RATE and quiets DON'T SINK, TOO LOW, BANK ANGLE and the altitude callouts. Turn it on from the computer screen, with a Toggle Switch or with `setLowAltitude` in CC:Tweaked; a lamp can show that it is on.

### Changed

- Changed GPWS voice callouts to speak once per alert instead of every few seconds. An alert is spoken again only if it gets worse or comes back after 10 seconds; PULL UP still repeats, and altitude callouts are not repeated within 30 seconds.
- Changed **Silence** on a panel to hold while alerts come and go: sound returns after 10 seconds without alerts, for a more serious GPWS alert or for a new Systems alert.

### Fixed

- Fixed DON'T SINK going off after any climb in flight; it now only watches the departure from the ground.
- Fixed hills and trees passing under an aircraft reading as a dive and calling PULL UP or SINK RATE; the GPWS now uses the aircraft's own vertical speed.
- Fixed instrument screens on aircraft going blank with Sodium installed and no Iris, whenever other blocks such as skulls, signs or beacons were in view.

## [0.6.0-beta.5] - 2026-12-17

### Added

- Added the craftable **EICAS Screen Tile (Experimental)**, a table module whose tiles fuse into one systems screen of up to 6×6 cells: an editor lays out bars, arcs, readouts and the alert list over up to 6 pages, alerts blink until acknowledged and can bring their page up, pages switch from the screen, a Pushbutton, a Dial or CC:Tweaked, and text grows with each widget.
- Added a **terrain map (TAWS)** to the Navigation Display's ARC page: with a Terrain Scanner on the aircraft, the loaded terrain around you shows green, amber and red by how far it is below or above the panel (finer with the Advanced scanner), drawn by your own client without costing the server. A TERRAIN or PULL UP alert brings it up on its own at the new 125-block range with a flashing red bezel. Turn it on from the display screen, a Pushbutton (new ND terrain action) or CC:Tweaked (`setNavTerrain`). The new 125 range moves the Dial Knob's ND range positions up by one, so a knob already set to a range now picks the next smaller one.
- Added a **terrain look-ahead** to the Avionics Computer: with a front Terrain Scanner, GPWS also follows the flight path through the loaded terrain for up to 24 seconds (256 blocks by default), so a ridge or a thin tower beyond or between the scanner's rays still calls TERRAIN and PULL UP in time.

- Added an **Items mode** to the System Probe: it reads any inventory (chests, Create Vaults through any of their blocks) as one fill level, optionally counting only the item types picked in a filter of nine slots, and raises its own `low_items` Systems alert like fuel and batteries do.

### Changed

- Changed both Terrain Scanners to turn their rays a little on every scan and remember what they saw for a second, which halves the gaps between rays over four scans for the same cost. In CC:Tweaked, a contact's `rayIndex` no longer points the same way every scan (use its direction), contacts gain `ageTicks`, and `terrain_scanner_scan_changed` fires when the nearest contact moves rather than on every scan.

## [0.6.0-beta.4] - 2026-12-17

### Added

- Added the craftable **Turn Coordinator** in 1×1 and 2×2, a table instrument that reads the nearest Attitude Reference Unit: a miniature aircraft banks with the turn rate and meets its L / R mark at a standard rate you set (3°/s by default), a ball shows the slip, and the 2×2 adds a digital rate readout, with Day / Night / Auto and CC:Tweaked access. The Attitude Reference Unit now smooths its turn rate and slip, so Display Links, CC:Tweaked and the wire channels read them steadier (and a little later), and Display Links can show the turn rate and the slip.

### Changed

- Split the creative tab into Sensors, Table & Wiring, Flight Instruments, Warnings and Controls, each under an animated banner.
- Redrew the inventory icons of the Altimeter, Vertical Speed Indicator, Attitude Indicator 3×3 and Navigation Display so each reads at a glance: one altimeter hand over a centred counter, centred climb and descent arrows, a sky-and-ground horizon, and Navigation Displays that match the other instruments.

### Fixed

- Fixed the brass and andesite finishes of the 2×2 Altimeter and Vertical Speed Indicator showing the standard look on the table.

## [0.6.0-beta.3] - 2026-12-16

### Added

- Added the craftable **Altimeter Module** and **Vertical Speed Indicator** in 1×1 and 2×2, table instruments that read the nearest Attitude Reference Unit, with a selectable altitude reference, a selected altitude (on screen or from a Dial Knob) with an alert that lamps can show, blocks per second or per minute, Day / Night / Auto, and CC:Tweaked access.
- Added an altitude tape source to the **Attitude Indicator**: height above ground, barometric altitude or automatic.
- Added altitude and vertical speed from the **Attitude Reference Unit** to Display Links and CC:Tweaked.

### Changed

- Changed the instrument screens on the table to stay readable under shader packs (specially Complementary ones).

### Fixed

- Fixed a GPWS inhibit Toggle Switch arming alerts that had been silenced on the Avionics Computer: a manual silence now stays until it is reverted on the computer (or through CC:Tweaked).

## [0.6.0-beta.2] - 2026-12-14

### Added

- Added the craftable **Navigation Display** modules in 2×2 and 3×3, a compass rose (HSI) or map for the panel that shows the heading from the nearest Attitude Reference Unit and, from an FMS, the course pointer and deviation bar, bearing, distance, ground speed and ETA to the selected waypoint, with four ranges, North Up, Day / Night / Auto, Dial Knob range and Pushbutton page actions, and CC:Tweaked access.
- Added a **ball joint** to the Table Holder: click it with an empty hand to tilt the whole panel in 5° steps with a live 3D preview, every holder of the panel following with telescopic rods, up to a server limit (default 45°), with its own Ponder scene and CC:Tweaked access.

### Fixed

- Fixed Modular Tables dropping a copy of every module when assembled into a moving contraption.

## [0.6.0-beta.1] - 2026-12-12

### Added

- Added the craftable **Aural Warning Module**, a 1×1 table speaker that calls out GPWS alerts (PULL UP, TERRAIN, SINK RATE, BANK ANGLE and more), altitude marks, approaching minimums and minimums, the Master Caution chime and GPWS TEST OK in order of priority, one voice per avionics network; volume, range, altitude marks, minimums (typed or from a Dial Knob in the new Minimums mode) and callout groups are set on the module, panel silence never mutes PULL UP unless the server allows it, and CC:Tweaked can read the settings, set minimums, play callouts and listen to them.

### Changed

- Changed every module and device screen to R-UI Lib panels and controls: a single thin brass outline replaces the coloured stripe, bevel and rivets, text boxes have a cursor, selection and copy/paste, and Tab moves through the controls. **R-UI Lib 0.14.1 or newer is now required.**
- Changed how Redstone Link frequencies are set on the altimeter, terrain scanners, lamps and input modules: the two slots are filled right on the screen, with your inventory and hotbar on a panel beside it (drag an item over, or click it and then the slot; right click clears), instead of on a separate picker screen.
- Changed the GPWS **Terrain** and **Pull up** alerts to work from the time to reach the terrain instead of a fixed distance: the closing speed is measured, so a fast aircraft is warned earlier (Terrain at 20 s, Pull up at 10 s, tighter on approach) and one that is hovering or flying away is not.

### Fixed

- Fixed the Buzzer screen repeating the **Systems** and **GPWS and systems** headings above each option.
- Fixed the GPWS **Too low** alert firing on every takeoff: it now stays quiet while the aircraft is climbing out, and applies again once it levels off or descends low.

## [0.5.0] - 2026-12-09

The 0.5.0 release, "Interactive Cockpit & Systems", brings together every 0.5 beta below. Compared with 0.4.3:

### Added

- Added the craftable **Toggle Switch**, **Pushbutton** and **Dial Knob** modules for Modular Tables, which send Redstone Link signals, inhibit or tune the GPWS, silence the panel, step or clear the FMS destination, or act as Lua inputs, with their own Ponder scene.
- Added **Redstone Link** and **Lua** indications to table lamps, so a lamp can follow any Redstone Link frequency or be lit, coloured and blinked from CC:Tweaked.
- Added CC:Tweaked access to the table controls and lamps, and to GPWS state changes and inhibitions on the **Avionics Computer**, with an example cockpit script.
- Added native Create **Display Link** support for the Radar Altimeter, both Terrain Scanners, the Attitude Reference Unit, the Avionics Computer, the FMS and the System Probe, with a compact format for Nixie Tubes and its own Ponder scene.
- Added the craftable **System Probe**, which watches the fluid or energy of any tank or battery it is mounted on, warns at levels you set, outputs redstone, works with CC:Tweaked and has a Ponder scene.
- Added **Systems** alerts to the Avionics Computer, apart from the GPWS: Overstress from Create Stressometers and one alert per probe name, shown by lamps and buzzers, on Display Links and in CC:Tweaked; Create Speedometers and Stressometers join the avionics network through a Wire Connector.
- Added the craftable **Gauge Module**, a lit 2×1 bar that shows a probe, Stressometer or Speedometer coloured by alert level, with its own Ponder scene.
- Added the craftable **Attitude Indicator 3×3**, a larger artificial horizon with a finer pitch ladder, and a **Day / Night / Auto** display setting for every Attitude Indicator.
- Added **module models**: every table module has new finishes and most also a new shape, picked from a **Model** button with a 3D preview and kept by the item when the module is removed.
- Added the craftable **Copycat Modular Table**, whose rim and top can each be dressed in a block of your choice, with its own Ponder scene.
- Added the craftable **Table Holder**, a support that holds whole panels, even over empty space, and connects them to the avionics network with a single wire, with its own Ponder scene.
- Added an **FMS** option to show the waypoint bearing as a turn left or right from the airship's nose.

### Changed

- Restyled every mod screen and module label with a brass and industrial-iron theme, and redrew the Attitude Indicator display and the FMS compass.
- Table modules can be turned before mounting by scrolling while aiming at a table, and the placement highlight shows a green or red preview of the module.
- Installed table modules respond to a click with any item in the main hand without using that item; the Wrench still removes them.
- Configuration screens have more room and shrink or scroll when taller than the window.

### Fixed

- Fixed a server freeze when connecting a **Network Bridge** to a CC:Tweaked computer over a Wired Modem, and the bridge missing joined tables and signal details.
- Fixed joined **Modular Tables** not sharing their data with the avionics network unless each table was wired.

## [0.5.0-beta.6] - 2026-12-08

### Added

- Added **module models**: every table module has new finishes and most also a new shape, picked from the **Model** button on its screen with a 3D preview.
- Added the craftable **Copycat Modular Table**, a Modular Table whose rim and top can each be dressed in a block of your choice, with its own Ponder scene.
- Added the craftable **Table Holder**, a support for floors, walls and ceilings that holds whole panels, even over empty space, and connects them to the avionics network, with its own Ponder scene.

## [0.5.0-beta.5] - 2026-12-08

### Added

- Added the craftable **Attitude Indicator 3×3**, a table module that fills a whole Modular Table with a wider display, a finer pitch ladder with numbered lines, and its own desk and wall models; it is crafted from the 2×2 module and covered in the Attitude Indicator Ponder scenes.
- Added a **Day / Night / Auto** display setting to Attitude Indicators, chosen on the module screen or from CC:Tweaked; existing modules keep following the day cycle.

### Changed

- Restyled every mod screen and module label with a brass and industrial-iron theme: framed panels, title plates with a status light, and brass section titles.
- Redrew the Attitude Indicator display with a bezel and clearer speed and altitude tapes, and the FMS compass as a compass card with a brass heading bug and an aircraft symbol.

## [0.5.0-beta.4] - 2026-12-06

### Added

- Added the craftable **System Probe**: mounted on any face of a tank or battery (Create and addons), it watches fluid or FE, warns at levels you set under a name you choose (**Fuel** or **Battery** by default), outputs redstone, works with CC:Tweaked, takes Avionics Wires directly on its cap and has a Ponder scene.
- Added **Systems** alerts to the **Avionics Computer**, apart from the GPWS: **Overstress** from Create Stressometers and one alert per probe name, each with its own inhibition, screen section and CC:Tweaked events; Create **Speedometers** and **Stressometers** now join the avionics network through a Wire Connector.
- Added Systems indications to table lamps and buzzers, per alert group, per probe name, or together with the GPWS.
- Added the craftable **Gauge Module**, a lit 2×1 bar for Modular Tables that shows a probe, Stressometer or Speedometer coloured by alert level, on every table face and rotation, with its own Ponder scene.
- Added **Display Link** sources for the System Probe and the Avionics Computer's Systems status.

## [0.5.0-beta.3] - 2026-12-05

### Added

- Added native Create **Display Link** support: the **Radar Altimeter**, both **Terrain Scanners**, the **Attitude Reference Unit**, the **Avionics Computer** and the **FMS** of a Modular Table can write their readings to signs, **Display Boards** and **Nixie Tubes**, with a compact format for Nixie Tubes, `---` or `INOP` when there is no reading, and a Ponder scene. Holding a Display Link over a table module places the link instead of operating the module.

## [0.5.0-beta.2] - 2026-12-05

### Added

- Added native **Lua** indication mode (`lua`) for 1×1 and 2×1 Lamp Modules on Modular Tables, selectable in the lamp screen and Wrench scroll cycle.
- Added CC:Tweaked `modular_table` lamp controls (`setLampState`, `clearLampState`, `getLampState`) supporting `amber`/`red` colors, `solid`/`slow`/`fast` blink modes and brightness `0..15`.
- Added CC:Tweaked `modular_table` input module APIs (`getInputs`, `getInputState`) and single-transition events (`modular_table_switch_toggled`, `modular_table_button_pressed`, `modular_table_dial_changed`).
- Added GPWS transition events (`gpws_state_changed`, `gpws_alert_changed`) and inhibition inspection/batch control (`getInhibited`, `setInhibited("all", ...)`) on the `avionics_computer` peripheral.
- Added an interactive Lua cockpit example script at `docs/examples/interactive-cockpit.lua`.

### Fixed

- Fixed a server simulation deadlock when connecting a **Network Bridge** to a CC:Tweaked computer over a Wired Modem (`attach()` no longer queries world chunks off the server thread).
- Fixed **Network Bridge** `getConnectedDevices()` missing joined Modular Tables, `getSignals()` dropping channel metadata, and peripheral unregistration on block removal/chunk unload.

## [0.5.0-beta.1] - 2026-12-04

### Added

- Added the craftable **Toggle Switch** module for Modular Tables, which can send a Redstone Link signal, optionally inverted, or inhibit GPWS functions.
- Added the craftable **Pushbutton** module for Modular Tables, which can silence the panel, run the GPWS self-test, select the next FMS waypoint, clear the FMS destination or send a Redstone Link pulse of adjustable length.
- Added the craftable **Dial Knob** module for Modular Tables, a stepped control that can send an analog Redstone Link signal or set the GPWS sensitivity.
- Added a Redstone Link indication for table lamps, with its own frequency, minimum signal strength and red or amber lens.
- Added an **FMS** option to show the waypoint bearing as a left or right turn from the airship's nose instead of from north. The nose, also used by the FMS compass, comes from a connected **Attitude Reference Unit**, or from the way the FMS is mounted.

### Changed

- Every table module can now be turned before it is mounted by scrolling while holding it and aiming at a table, so the **FMS** can also lie sideways.
- The placement highlight now includes a translucent preview of the module, tinted green when it fits and red when it does not.
- Installed table modules now respond with any item in the main hand, without using the held item. The Wrench still removes modules.
- Configuration screens have more room around their sections, and screens taller than the window now shrink or scroll to fit.

### Fixed

- Fixed joined **Modular Tables** not sharing their data with the avionics network unless each table was wired.

## [0.4.3] - 2026-11-15

### Changed

- Added the option to invert Sensors Redstone signal.

### Fixed

- Fixed Advanced Terrain Scanner outputting Redstone thorough front face instead of back.

## [0.4.2] - 2026-11-14

### Added

- Added independent sensor availability readings for CC:Tweaked programs.
- Added Attitude Reference Unit status and settings to Engineer's Goggles tooltips.

### Changed

- Updated the Attitude Reference Unit model, animation and status lights.

### Fixed

- Fixed cockpit buzzers becoming inaudible when moving the Contraption Camera away from the contraption.
- Fixed GPWS reporting healthy sensors as INOP when readings are unavailable or the Radar Altimeter goes out of range.
- Fixed false Terrain ahead and Pull up alerts from ground below the flight path during level flight.
- Fixed false GPWS availability warnings with Terrain Scanner apertures below 45°.

## [0.4.1] - 2026-11-11

### Changed

- Made CC: Tweaked optional so sensors, cockpit instruments and GPWS can be used without it.

## [0.4.0] - 2026-11-08

### Added

- Added the Attitude Reference Unit, which measures pitch, roll, heading, turn rate, vertical speed and slip, with level calibration and optional damping.
- Added the Attitude Indicator for Modular Tables, showing readings from a connected Attitude Reference Unit with optional altitude and speed tapes.
- Added access to Attitude Reference Unit settings and readings through CC:Tweaked and the avionics network.
- Added Velocity Sensor readings to the avionics network and the Attitude Indicator's optional speed tape.
- Added crafting recipes for the Attitude Reference Unit and Attitude Indicator.
- Added three Ponder tutorials in English and Brazilian Portuguese for the new instruments.

### Changed

- Updated the Avionics Computer's bank warning to use a connected Attitude Reference Unit when available.
- Updated the Attitude Indicator display with day and night colors, simpler pitch and bank markings, a larger altitude readout, and a painted iron housing with polished brass trim.
- Updated the Attitude Reference Unit recipe to use iron bars, an electron tube, precision mechanisms, a gyroscopic mechanism and glass.
- Removed the Experimental label from the Attitude Reference Unit and Attitude Indicator.

### Fixed

- Fixed the Attitude Indicator's selection box extending too far from wall and ceiling tables.

## [0.3.0] - 2026-11-01

### Added

- Added eleven Ponder tutorials in English and Brazilian Portuguese for sensors, wiring, cockpit panels and FMS navigation.

### Changed

- Removed the Experimental label from the avionics blocks and modules; the Network Bridge remains Experimental and creative-only.

### Fixed

- Fixed wires remaining connected or visible after a connector or support was removed.
- Fixed duplicate wire refunds when removing wire nodes.
- Fixed the Advanced Terrain Scanner sending redstone signals through the wrong faces.
- Fixed buzzers on the same panel channel sounding out of sync.
- Fixed lit panel lamps being covered by sky and clouds with shaders.
- Fixed the buzzer tooltip to explain silencing and sneak-click configuration.

## [0.2.0] - 2026-10-28

An experimental avionics suite: a ground proximity warning computer, a cockpit panel and physical wires.

### Added

- Added the Avionics Computer, an experimental ground proximity warning system that reads your sensors and warns about terrain ahead, pull up, sink rate, altitude loss, flying too low and steep banks.
- Added a status screen to the Avionics Computer with sensor roles, a sensitivity setting, per-function inhibit and a self-test button.
- Added the experimental Avionics Wire, with brass Wire Connectors and iron Wire Supports, that hangs between devices to link them.
- Added the Wiring View, toggled with V, which shows every wire through blocks coloured by network state.
- Added cutting a single wire with a Create Wrench in the Wiring View.
- Added a "Looks at" setting to Terrain Scanners to tell the Avionics Computer which side of the ship they watch.
- Added joined Modular Tables: tables side by side form one panel, and modules can span several tables.
- Added docking: a Modular Table mounted on an Avionics Computer joins its network without any wire.
- Added lamp indications (GPWS warning, caution, INOP or a single function) and amber lamps.
- Added silencing the alarm by clicking a lit lamp or a sounding buzzer; sneak-click on a buzzer opens its settings.
- Added a heading compass to the FMS screen that marks the selected waypoint.
- Added one-click linking of an FMS Compass from the FMS screen.
- Added block light from lit table lamps.
- Added crafting recipes for the experimental avionics suite: Avionics Computer, Modular Table, lamps, buzzer, FMS, FMS Compass, Avionics Wire, Wire Connector and Wire Support. The Network Bridge stays creative-only.
- Added Create-style "Hold [Shift] for Summary" tooltips to every block and module.

### Changed

- Changed the sensor screen to a new layout where changes apply immediately, with a new Redstone Link frequency picker.
- Changed the look of the experimental Modular Table, lamps, buzzer, FMS and avionics blocks to match the Create style.
- Changed the FMS screen into one clear panel: the destination with distance and bearing on top, and waypoints you click to fly direct to (right click to edit).
- Changed new FMS waypoints to start at your position with the name ready to type, and deleting a waypoint now asks for a second click.
- Renamed the Flight Management System Module item to FMS.
- Changed the Modular Table Base to 4 pixels thick, so modules sit 1 pixel higher.
- Changed the required R-UI Lib version to 0.8.0 or newer.

### Removed

- Removed the GPWS Computer, which now loads as the Avionics Computer and keeps only its sensitivity.
- Removed GPWS profiles, modes and custom alert rules.
- Removed the `gpws` CC:Tweaked peripheral; programs must use `avionics_computer`.
- Removed `cableCount` from the Network Bridge and Avionics Computer status in CC:Tweaked.
- Removed the experimental Avionics Cable block; link devices with the Avionics Wire instead. Cables already placed in a world disappear when it loads.

## [0.1.0] - 2026-10-25

First release, focused on flight sensors for Create Aeronautics.

### Added

- Added the Radar Altimeter, which measures how high your ship is above the ground below it.
- Added the Terrain Scanner, which detects obstacles in front of your ship.
- Added the Advanced Terrain Scanner, which watches front, left and right separately with an adjustable field of view.
- Added a redstone signal to each sensor that rises with altitude, or as obstacles get closer.
- Added a sensor screen to choose the signal range and send it wirelessly through Redstone Link.
- Added CC:Tweaked support so computers can read what each sensor sees.
- Added crafting recipes for the three sensors using Create parts.
- Added support for sensors mounted on moving Aeronautics ships.
- Added server settings for how far sensors can see and how often they update.
- Added work-in-progress instruments, marked Experimental, to the creative tab without crafting recipes.
