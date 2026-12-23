> Historical initial freeze: this report predates Forge RC2 and the owner's final human playtest. For the accepted set refer to [the reviewed fingerprints](reviewed-1.0.0.json) and the [support matrix](../SUPPORT-MATRIX.md).

# Ward Lantern 1.0.0 · private visual review

23 December 2026 · [Exact production builds](official-1.0.0.json) · [Support matrix](../SUPPORT-MATRIX.md)

The six packages reserve the first public version. Human approval is pending. The earlier Fabric 26.4.1 archive remains the visual reference. Its SHA-256 is `ce97d7a1e70ca150128b4cc1e3630ce9beb61400654e28776d1b6c59a1ef5a45`. A filename alone cannot identify the tested build.

## Reproduction and correction

In a fresh flat Playground, hold an inactive base lantern in 3D, look slightly down and inspect the near corner, cap and top rim. Press G, switch hands with F and cycle to the front camera with F5. Check both sprites with V. Place a lantern on the ground, use it, then repeat under a solid block. Compare the bright and idle panes, outline, grip and links at noon and midnight.

- Fabric 1.20.1 mapped the metal faces to the same 3 × 7 area of the animated soul lantern. This included transparent corners and bright cyan flame pixels. The gaps and stripes appeared in both states. A 2D sprite correction could not affect these UVs.
- On Forge 1.20.1 and the 26.4.1 composite, a full lantern behind panes at 4.97 and 11.03 left a narrow strip visible along the edge. The accepted reference also has this fine seam. NeoForge 1.21.1 had a different defect. The held overlay lacked its supporting frame.
- Each frame now leaves four 4 × 5 openings. Panes at 5 and 11 meet the rim with no underlying flame face. Opaque strips form open links. Metal samples were checked for full opacity and identical colour across animation frames in the three game versions. The five tiers keep their own overlays. Modern items retain their composite renderer. Run `python3 tools/lantern-frame.py` from the repository root to check all 60 held and 120 placed combinations.
- On both 1.21.1 ports, model selection reads the matching live hand during rendering. A cached stack could otherwise show the idle model for one frame after a slot update. This was observed twice in 60 samples on NeoForge. Forge 1.20.1 and NeoForge 1.21.1 also suppress passive Creative inventory echoes. Real inventory edits still go through. Forge production builds check the SRG field names after remapping.

## Observations

The six exact JARs were each built twice with matching hashes. The client runs used isolated copies of the six dedicated Prism profiles, offline, with new Playground saves, a virtual 1280 × 720 display and software OpenGL. The earlier 1.20.1 builds were reproduced in Prism. The archived reference and the initial NeoForge 1.21.1 comparison used separate direct launches. The sample player skin and ambient light can differ.

| Fixed first-person sample, active right hand | Before | 1.0.0 |
|---|---:|---:|
| Fabric 1.20.1, cyan pixels in the lamp crop | 4,542 | 0 |
| Forge 1.20.1, same criterion | 281 | 0 |
| Accepted Fabric 26.4.1, dark cyan pixels in a separate crop | 27 | 0 |

Left-hand and idle crops also cleared. These are colour counts in fixed screenshots, not whole-scene scores. At 20 Hz the lit pane stayed stable over 60 samples on each 1.20.1 port and 120 samples on each 1.21.1 and 26.4.1 port. On Forge 1.20.1 and all four newer ports, reopening Creative inventory preserved the original activation time as charge decreased. Dropping the lamp left an empty inventory.

All six clients showed the held model in both hands and both camera perspectives, the flat sprite and the floor and suspended lamps. The earlier private patch and the accepted Fabric reference had 71 identical visual resources on Fabric 26.4.1. Changes to those visuals are confined to the frame, its blockstate references and pane geometry. Texture images, 2D resources, display transforms, server gameplay classes and preference storage were checked against the previous private patch on every port.

Each matching dedicated server started separately on loopback, created an inactive ward block and retained explicit Manual recharge, Dome shape and 222/40 regeneration settings. This is a startup and block check. The client runs used integrated servers. Full multiplayer acceptance, physical GPU and shader checks, optional integrations, long gameplay sessions and save migration remain open. See [acceptance plan](PORT-GATES.md). At night older renderers can show dimmer held glass. Terrain lighting from a held item still depends on optional lighting support.
