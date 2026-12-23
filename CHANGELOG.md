# 1.0.1 · private patch

The older game versions now use a single unlayered side surface on their 2D item instead of overlapping sprite edges. Legacy hand rendering also uses the actual arm context to keep lighting stable during server updates. New worlds start with the Cube shape; existing Dome settings remain valid. AUTO integrity feedback appears temporarily for hits, recovery and amethyst refills. Keep both sides on the same patch. See [runtime coverage](qa/PATCH-1.0.1.md) and [tested hashes](qa/tested-artifacts-1.0.1.json).

# 1.0.0 · local release
Fabric 26.4.1 promotes the playtested 0.4.9 gameplay without changing balance, item IDs, rendering or save data. No loader substitution: jars for other Minecraft/loader pairs must pass their own compatibility and gameplay checks. Do not copy the Fabric 26.4.1 jar into Forge, NeoForge or an older instance.
 
Includes hand-held and placed wards; four Survival tiers and a Creative-only model; shield geometry, terrain outlines, integrity, timed repair, amethyst fuel and optional visual styles. Significant inherited limitations: unknown modded attacks, external shader packs and coloured cast lighting are not guaranteed. No claim of global multiplayer or modpack certification. No public release or upload was made.

Private porting work: real 1.20.1 projects for Fabric and Forge; 1.21.1 projects for Fabric and NeoForge; experimental 26.4.1 NeoForge loader. Older game versions required native inventory/data storage, handling, registration and renderer adapters rather than metadata changes. See the matrix for the exact JAR gate and differences. The earlier prototypes remain untouched.
