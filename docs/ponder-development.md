# Ponder development

The optional integration targets the supplied PonderJS 1.21.1-2.4.0 and KubeJS 2101.7.2-build.377 on NeoForge 1.21.1 / Java 21. Place the JARs in libs, plus Rhino 2101.2.7-build.81 for the client, or override ponderjs_jar, kubejs_jar and rhino_jar with Gradle properties. None is bundled. Create supplies the Ponder API on the compile classpath.

KubeJS discovers the client-only plugin from kubejs.plugins.txt only with ponderjs present. The beforeScriptsLoaded hook adds fbi_client_scripts directly from the mod resource path with directory creation disabled. tutorials.js registers the 18 typed storyboards and four categories through PonderJS (47 item/scene associations of Fly by Instruments items; the validation harness checks both counts). The wire installation scene is also attached to Create's Speedometer and Stressometer, which the harness does not count. It reloads with client scripts; it never installs files in a user script directory.

Normal build: gradlew.bat build. For the ordinary gradlew.bat runClient, copy PonderJS, KubeJS and Rhino into run/mods. Keep the libs copies for compilation and the isolated validation client. Do not add -PponderTutorials to the normal client when these JARs are already in run/mods.

The opt-in src/ponderValidation harness is excluded from normal builds. To use it, copy a disposable development world to run-ponder/saves/Ponder Validation, then run gradlew.bat runPonderValidationClient -PponderTutorials -PponderValidation. It executes every registered scene twice, checks completion, captures previews in run-ponder/screenshots, and exits. Inspect the FBI_PONDER_ALL_PASSED or FBI_PONDER_FAILED marker in the log. It never accepts a dedicated server EULA.

The system_probe and gauge scenes have no running network either: the scene writes the table's Systems alert severities and the Gauge Module's synced display (GaugeDisplays) itself, and fills and drains the Create Fluid Tank. Keep them in step with docs/aircraft-systems.md.

The display_link scene writes the sign and Nixie Tube text itself (the Ponder level runs no Display Source), so keep those samples in step with the formats in docs/display-link.md.

The reusable tutorial_base.nbt is a nine-by-nine andesite base. Storyboards create demonstration blocks through scheduled world instructions. All scene state is in the Ponder level; the real ship simulation and server networks are not involved. Captions use ponder.aeronautics_fly_by_instruments.* keys in en_us and pt_br.

The three attitude scenes (attitude_unit, attitude_indicator, attitude_sources) cover the Attitude Reference Unit and the Attitude Indicator. The Attitude Indicator in them is a real table module in the Ponder level; its picture comes from AttitudeDisplayClient.demo, which the scene calls with status, pitch, roll, height and tape. The demo feeds live in a map apart from the server feeds, are chosen by the table's level being a PonderLevel, and are offered again on every frame, so they never go stale or reach a real table at the same position. The scene's instructions set the values; the display eases toward them like a live feed. When the display or the unit change, check these scenes with the harness before release. Test replay, language/resource reload, and absent/partial optional dependency combinations before release.

Dedicated isolation gate: gradlew.bat runPonderValidationServer -PponderServerValidation runs a disposable GameTest without KubeJS/PonderJS. Client absence gates use runPonderValidationClient -PponderValidation, with -PponderKubeOnly to test KubeJS without PonderJS. The client harness also checks the actual item tooltip for the Ponder prompt.
