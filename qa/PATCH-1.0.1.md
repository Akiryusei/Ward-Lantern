# Ward Lantern 1.0.1 — private playtest

Install exactly one JAR in the matching Minecraft version and loader. Use the same patch on client and server. Do not mix with 1.0.0 (the status message changed). No new mod dependency is expected; Fabric still needs the matching Fabric API, and the 26.4.1 NeoForge loader remains a beta. Keep your backups. The 1.0.0 releases remain separately available.

Fresh servers and single-player configurations start with Cube. An existing explicit Dome is preserved, including a Dome from an older default. The server still owns the gameplay shape: a client-only preference may not change collision or protection for other players.

The integrity meter is distinct from amethyst fuel. A relevant attack, restoration of integrity, or refill should show the meter temporarily without leaving text on the HUD at idle. Point directly at a placed ward for its full readout. A distant player's lantern should not create a HUD bar in your view.

**Fast checks in a disposable Playground:**
1. In first person set Cube / Adaptive, ground outline on, 2D item, then walk with an active lantern. Compare right and left hands, 2D and 3D while fuel ticks or a shard refills. The lit state should not pulse when charge changes. Opening and closing inventory should not switch it off.
2. Place a ward and let a skeleton arrow strike from outside. Does the meter appear, fade after the last event and return for recovery/refill without staying pinned? Step outside range and try a second player's lantern.
3. If an artifact remains, a two-second clip or before/after screenshots with loader, shape, display mode, 2D/3D and held/placed are more diagnostic than a still of the settings menu.
## Direct observations

- Fabric and Forge 1.20.1: matching before/after gameplay captured a striped edge on the extruded held 2D item. Its overlay and base both drew faces in the same plane. Replaced with a single set of side faces; lit state now follows the rendered hand independently of a stack object being replaced during synchronization. The bright A/B Fabric capture had 18 alternating transitions before and none after. Forge coverage sampled 300 frames. Inventory sprites do not need a new texture.
- Fabric and NeoForge 1.21.1: the corresponding legacy sprite geometry is corrected. Both clients joined a disposable server. Fabric replayed inactive refills, healing, hits and hiding the HUD; on NeoForge the HUD was exercised before swapping the model resources and the exact final model was checked again in game.
- Fabric and NeoForge 26.4.1: kept the existing item geometry. On the observed daylight angles an alternate mesh did not improve the neutral side shading. The Fabric client showed the bar at 8/12 after a hit, hid it at rest and showed it again at 10/12 on repair.
- Fresh Cube is a server/single-player default, not a way for clients to change other people's protection. No claim that every shader, third-party hand renderer or GPU/frame-rate combination was tested. The user's original attachment pixels weren't accessible; the comparison is from our own reproductions. This focused patch is not a full new certification of every previously reported optional compatibility or attack type.
