# Ward Lantern 1.0.0 · support matrix

**Version 1.0.0.** All six listed loader/version combinations have passed human playtesting and targeted verification. This is not exhaustive compatibility certification.

| Minecraft Java | Loader | Fabric API | Java | Release JAR | Review scope |
|---|---|---|---|---|---|
| 1.20.1 | Fabric 0.16.14 | 0.92.2+1.20.1 | 17 | `ward-lantern-1.0.0+fabric.1.20.1.jar` | Corrected frame UVs and links |
| 1.20.1 | Forge 47.4.32 | — | 17 | `ward-lantern-1.0.0+forge.1.20.1.jar` | Corrected frame, Creative sync, SRG build and world-anchored renderer |
| 1.21.1 | Fabric 0.16.14 | 0.116.12+1.21.1 | 21 | `ward-lantern-1.0.0+fabric.1.21.1.jar` | Joined frame and panes, hand lighting |
| 1.21.1 | NeoForge 21.1.268 | — | 21 | `ward-lantern-1.0.0+neoforge.1.21.1.jar` | Restored frame, hand lighting and Creative sync |
| 26.4.1 | Fabric 0.20.1 | 0.170.1+26.4.1 | 25 | `ward-lantern-1.0.0+fabric.26.4.1.jar` | Fitted panes on the accepted composite design |
| 26.4.1 | NeoForge 26.4.1.4-beta | — | 25 | `ward-lantern-1.0.0+neoforge.26.4.1.jar` | Experimental loader, fitted composite frame |

Use **one** matching JAR per game instance. Use the same exact build on both sides. Fabric API is required only for Fabric. The Forge developer artifact with the `-unobfuscated` suffix must stay out of player installations.

## Identifying the correct build

Use the [six distribution SHA-256 fingerprints](qa/licensed-1.0.0.json) or [release checksums](https://github.com/Akiryusei/Ward-Lantern/releases/download/v1.0.0/SHA256SUMS.txt). In addition to MIT metadata, the distribution includes the licence and attribution notices. Back up saves before testing. Keep worlds on the Minecraft version that created them.

## What was checked

The reviewed game payload was loaded in six isolated Prism Launcher copies with fresh local Playground worlds. Checks cover first and third person, either hand, 2D and 3D, activation and placed lamps. Each matching standalone server also started on loopback and created a ward block while retaining explicit Dome, Manual and custom repair settings. Forge 1.20.1 additionally passed camera yaw/pitch tests with Outline and Adaptive modes and a real placed-ward hostile repulsion test. The licensed packages retain the reviewed bytecode and assets; startup was rechecked under Fabric 26.4.1, Forge 1.20.1 and NeoForge 1.21.1. See the [player guide](PLAYER-GUIDE.md).

These checks cover the standalone versions listed. Full multiplayer scenarios, every hostile or explosion, old-world migration, optional belts, hand renderers, dynamic lights, resource packs, shader packs and physical GPU/audio combinations were not requalified. Existing server rules still own protection. The [broader test plan](qa/PORT-GATES.md) remains available for acceptance. Adjacent Minecraft and loader versions have no implied support.
