# Ward Lantern · player guide
Choose a JAR **only** if both its Minecraft version AND loader match your instance. Install the same build and that loader's required dependencies on the client and the server. On Fabric 26.4.1 use Java 25, Fabric Loader 0.20.1 and Fabric API 0.170.1+26.4.1 (tested versions). Mod Menu and LambDynamicLights are optional. Start with a copied world and back up your save before changing versions. Never downgrade a world across Minecraft versions to try a port.
 
New worlds use Cube. Existing explicit Dome settings and recharge preferences are retained. The AUTO integrity bar appears temporarily on hits, repairs and refills.

## First night
1. At a crafting table, put a **normal lantern** in the centre and one amethyst shard above, below, left and right.
2. Hold it in either hand. Press **G** (rebindable) to activate. A charged ward pushes hostile mobs outward; it is not an unlimited invulnerability effect.
3. Put it on the ground or hang it from a support. **Right-click** to toggle, even while holding another item. Sneak-right-click to use your held item's normal interaction instead. Amethyst has its own feeding interaction.
4. Save resources by switching off when safe. Fuel is spent while active. Integrity is lost under pressure. These are separate: carrying plenty of shards does not prevent the barrier from breaking. Inactive wards repair faster (first point after 4 s at normal tick rate); a breach still locks the ward for 10 s.
 
**Recharge:** one shard restores up to 40 charge. AUTO can draw from your inventory. MANUAL is available in settings; try a shard in your main hand and a ward in your off hand. Refilling never overfills the tank.
 
**Upgrade in a crafting grid:** Base + gold ingot → Gold; Gold + diamond → Diamond; Diamond + netherite ingot → Netherite. Radii: 3/3/4/5 blocks. Integrity: 12/16/24/36. The separate Creative model is not craftable; Infinite protection is reserved for authorised Creative users. It is not a Survival upgrade.
 
**Display:** K opens settings; hover or use keyboard focus for hints. Ground outline has its own switch. Full-screen ink effects are opt-in: Off / Hits and Breach / Breach Only. Visibility settings never change the area actually protected by the server. Press V to switch between the 2D and 3D item. Active glass brightens. Placed wards light the surroundings. Held light on terrain depends on compatible optional lighting support. Older renderers can show darker glass at night.
 
**What gets through?** A blast originating inside your camp can still hurt you. The ward absorbs incoming hostile projectiles, external Warden booms and external explosions; an external blast costs a field once, not once per block. It does not erase poison you already have, stop your own arrows going out, or protect against falling, hunger and lava. No promise covers every modded threat or shader pack.

## If you use an older version or another loader
See [the exact compatibility matrix](SUPPORT-MATRIX.md) and [reviewed JAR hashes](qa/reviewed-1.0.0.json). Java 17 is the tested runtime for 1.20.1; Java 21 for 1.21.1; Java 25 for 26.4.1. Install Fabric API **only on the Fabric targets**. Forge and NeoForge do not take Fabric API. Place the one matching Ward Lantern JAR in the instance's `mods` directory and, for multiplayer, install that same JAR on the server. In Prism, edit a **separate** test instance rather than editing the one containing your main world. Do not combine 0.4.x and 1.0 in the same mods folder. Your old JAR and save should stay backed up until you accept a target.

Three useful playtest questions: with a sword equipped, does a right-click on the placed ward act like you expect? Can you see exactly where a cave or stair encounter hits the field without losing sight of the scene? With protection on and inventory open, can you see the shield lose durability without the player taking the hit? If a pack-specific glitch appears, note Minecraft version, loader, Ward JAR name and any other rendering/equipment mods.
