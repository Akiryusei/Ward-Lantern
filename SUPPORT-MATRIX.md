# Ward Lantern 1.0.0 · support matrix

**Private candidate acceptance, 23 December 2026.** The project owner reported testing the versions without notable issues after the Forge 1.20.1 camera correction. This is a human playtest acceptance of the six candidates, not an exhaustive compatibility certification or public release. The first public version remains reserved as **1.0.0**.

| Minecraft Java | Loader | Fabric API | Java | Candidate JAR | Review scope |
|---|---|---|---|---|---|
| 1.20.1 | Fabric 0.16.14 | 0.92.2+1.20.1 | 17 | `ward-lantern-1.0.0+fabric.1.20.1.jar` | Corrected frame UVs and links |
| 1.20.1 | Forge 47.4.32 | — | 17 | `ward-lantern-1.0.0+forge.1.20.1.jar` | Corrected frame, Creative sync, SRG build and world-anchored renderer (RC2) |
| 1.21.1 | Fabric 0.16.14 | 0.116.12+1.21.1 | 21 | `ward-lantern-1.0.0+fabric.1.21.1.jar` | Joined frame and panes, hand lighting |
| 1.21.1 | NeoForge 21.1.268 | — | 21 | `ward-lantern-1.0.0+neoforge.1.21.1.jar` | Restored frame, hand lighting and Creative sync |
| 26.4.1 | Fabric 0.20.1 | 0.170.1+26.4.1 | 25 | `ward-lantern-1.0.0+fabric.26.4.1.jar` | Fitted panes on the accepted composite design |
| 26.4.1 | NeoForge 26.4.1.4-beta | — | 25 | `ward-lantern-1.0.0+neoforge.26.4.1.jar` | Experimental loader, fitted composite frame |

Use **one** matching JAR per game instance. Use the same exact build on both sides. Fabric API is required only for Fabric. The Forge developer artifact with the `-unobfuscated` suffix must stay out of player installations.

## Identifying the correct build

Use the [current MIT packaging SHA-256 fingerprints](qa/licensed-1.0.0.json). Those archives retain every reviewed class, resource, embedded dependency and loader field except the licence metadata and the addition of the two licence files. The [six human-reviewed fingerprints](qa/reviewed-1.0.0.json) are kept separately because the metadata update changes each archive hash; see [packaging verification](qa/LICENSE-PACKAGING-1.0.0.md). The [original frozen manifest](qa/official-1.0.0.json) is archival; only Forge 1.20.1 was superseded by [RC2](qa/FORGE-1.20.1-RC2.md). Older private 1.0.0 files, including the Fabric 26.4.1 file with the same name, can have a different wire format. Keep the archived builds separate. The private 1.0.1 experiments predate this freeze and do not define a public upgrade sequence. Back up saves before testing. Keep worlds on the Minecraft version that created them.

## What was checked

The exact production JARs were loaded in six isolated offline Prism Launcher copies with fresh local Playground worlds. Checks cover first and third person, either hand, 2D and 3D, activation and placed lamps. Each matching standalone server also started on loopback and created a ward block while retaining explicit Dome, Manual and custom repair settings. Forge RC2 additionally passed camera yaw/pitch tests with Outline and Adaptive modes and a real placed-ward hostile repulsion test. See [visual review and limitations](qa/REVIEW-1.0.0.md) and [player guide](PLAYER-GUIDE.md).

These checks cover the standalone versions listed. Full multiplayer scenarios, every hostile or explosion, old-world migration, optional belts, hand renderers, dynamic lights, resource packs, shader packs and physical GPU/audio combinations were not requalified. Existing server rules still own protection. The [broader test plan](qa/PORT-GATES.md) remains available for acceptance. Adjacent Minecraft and loader versions have no implied support.
