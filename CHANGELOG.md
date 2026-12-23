# 1.0.0 · human-reviewed private candidate

- Six native Minecraft/loader targets, with the original 1.0.0 review builds archived.
- Corrected lantern frame and glass alignment, Creative inventory sync (legacy targets) and held/placed model rendering.
- Forge 1.20.1 RC2 fixes the world-space view transform, keeping held and placed wards anchored when the camera rotates.
- Owner playtest: no notable remaining issue reported after that correction.

See the [reviewed six hashes](qa/reviewed-1.0.0.json), [review scope](SUPPORT-MATRIX.md), and [Forge RC2](qa/FORGE-1.20.1-RC2.md). The following private patch entries are historical development notes, not publicly released versions.

# 1.0.0 · first public version reserved, private review pending

Restores the complete held lantern on older renderers and removes the narrow cyan seam on 26.4.1. Metal UVs stay on metal, the four panes meet the rim, and the links have open centres. The 1.21.1 ports resolve the active hand across slot updates. Forge 1.20.1 and NeoForge 1.21.1 now guard against passive Creative inventory echoes. The 2D resources, poses, fuel, repair, shape preferences and protection rules are retained. See [supported builds](SUPPORT-MATRIX.md).

## Archived private history

# 1.0.1 · private patch

The older game versions now use a single unlayered side surface on their 2D item instead of overlapping sprite edges. Legacy hand rendering also uses the actual arm context to keep lighting stable during server updates. New worlds start with the Cube shape; existing Dome settings remain valid. AUTO integrity feedback appears temporarily for hits, recovery and amethyst refills. Keep both sides on the same patch. See [runtime coverage](qa/PATCH-1.0.1.md) and [tested hashes](qa/tested-artifacts-1.0.1.json).

# 1.0.0 · local release
Fabric 26.4.1 promotes the playtested 0.4.9 gameplay without changing balance, item IDs, rendering or save data. No loader substitution: jars for other Minecraft/loader pairs must pass their own compatibility and gameplay checks. Do not copy the Fabric 26.4.1 jar into Forge, NeoForge or an older instance.
 
Includes hand-held and placed wards; four Survival tiers and a Creative-only model; shield geometry, terrain outlines, integrity, timed repair, amethyst fuel and optional visual styles. Significant inherited limitations: unknown modded attacks, external shader packs and coloured cast lighting are not guaranteed. No claim of global multiplayer or modpack certification. No public release or upload was made.

Private porting work: real 1.20.1 projects for Fabric and Forge; 1.21.1 projects for Fabric and NeoForge; experimental 26.4.1 NeoForge loader. Older game versions required native inventory/data storage, handling, registration and renderer adapters rather than metadata changes. See the matrix for the exact JAR gate and differences. The earlier prototypes remain untouched.
