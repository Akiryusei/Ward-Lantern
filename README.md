# Ward Lantern

**Carry your own safe zone.**

A lantern that does more than light the way. Ward Lantern adds amethyst-powered defensive fields to Minecraft Java Edition. Bring one on a cave expedition, shelter your friends during a retreat, or place one beside your base. A field keeps hostile mobs at bay — until its integrity runs out.

**Minecraft Java · 1.0.0 · Fabric / Forge / NeoForge · [MIT](LICENSE)**

**[Download Ward Lantern 1.0.0](https://github.com/Akiryusei/Ward-Lantern/releases/tag/v1.0.0)**

> NeoForge 26.4.1 uses a beta loader. Choose the exact game and loader matching your instance.

![A player holding a Netherite Ward Lantern protects a snowy coastal camp at sunset while a zombie and husk approach the violet field.](docs/media/ward-in-action.png)

## Features

- **Portable shelter:** hold a lantern in either hand or place it on a surface or hang it from a support. Activate it with a single input.
- **Protection that can fail:** repel configured hostile mobs, suppress their normal spawning inside the field, and intercept supported external attacks. Taking hits damages the barrier; cracks and break effects communicate its remaining integrity.
- **Survival progression:** refill with amethyst and upgrade through gold, diamond and netherite. Fuel and integrity are separate resources.
- **Adjustable visuals:** Cube or Dome shape, five field display modes, an independent ground outline, 2D and 3D held models, and optional stylized impact effects.
- **Designed around server rules:** clients can customize presentation, while the server owns field shape, recharge policy and protection. A separate Creative-only lantern offers infinite fuel and integrity where authorised.

### Default shape: Cube

![A placed Ward Lantern makes a cube-shaped defensive field around a snowy coastal campsite.](docs/media/placed-ward-cube.png)

### Alternative shape: Dome

![A placed Ward Lantern creates a dome around the same campsite.](docs/media/placed-ward.png)

## Getting started

### Craft a Ward Lantern

Place one normal lantern in the centre of a crafting grid and four amethyst shards around it:

![Minecraft crafting grid: a vanilla Lantern in the middle slot, surrounded by four Amethyst Shards directly above, below, left and right, produces one Ward Lantern.](docs/media/craft-base.png)

Hold the lantern and press **G**. Keep it equipped to maintain the field, or place it and use the normal interaction to toggle it.

Each amethyst shard restores up to 40 of the lantern's 120 fuel capacity. You can also refill in a crafting grid with one shard. In Auto mode, a held lantern can consume shards from your inventory as needed. For manual feeding, use an amethyst shard with the lantern in your other hand; placed lanterns accept right-click feeding.

### Progression

![Five lantern variants on stone blocks, from the left: Base, Gold, Diamond, Netherite, and Creative.](docs/media/lantern-tiers.png)

| Lantern | Upgrade from previous tier | Radius | Integrity | Passive time on full fuel* |
|:--|:--|--:|--:|--:|
| Ward | Lantern + 4 amethyst shards | 3 blocks | 12 | 8 min |
| Gold | Gold ingot | 3 blocks | 16 | 10 min |
| Diamond | Diamond | 4 blocks | 24 | 12 min |
| Netherite | Netherite ingot | 5 blocks | 36 | 14 min |

*At 20 ticks per second without refills or interruptions from a breach. Upgrade in the crafting grid with the previous lantern. Remaining fuel is preserved. These numbers describe the default Survival tiers; they do not mean a higher tier can survive all attacks.

#### Upgrade recipes

The upgrades are shapeless. Put your current lantern and the material anywhere in the crafting grid.

**Gold Ward Lantern** · Ward Lantern + 1 Gold Ingot

![Minecraft crafting grid showing a Ward Lantern and Gold Ingot producing a Gold Ward Lantern.](docs/media/craft-gold.png)

**Diamond Ward Lantern** · Gold Ward Lantern + 1 Diamond

![Minecraft crafting grid showing a Gold Ward Lantern and Diamond producing a Diamond Ward Lantern.](docs/media/craft-diamond.png)

**Netherite Ward Lantern** · Diamond Ward Lantern + 1 Netherite Ingot

![Minecraft crafting grid showing a Diamond Ward Lantern and Netherite Ingot producing a Netherite Ward Lantern.](docs/media/craft-netherite.png)

A separate Creative Ward Lantern is available through the Creative inventory, not as a Survival upgrade. It has a radius of 5 blocks; infinite protection is subject to server-side Creative permission.

### Controls

| Default | Action |
|:--|:--|
| G | Toggle a held ward |
| H | Cycle the field's display mode |
| K | Open Ward Lantern settings |
| V | Switch held item between sprite (2D) and model (3D) |
| Right-click placed lantern | Toggle it, even with another item in hand; feed when holding amethyst |
| Sneak + right-click | Bypass the ward interaction to use the normal held-item action |

The keyboard bindings are configurable in Minecraft's Controls menu. Opening inventory does not intentionally disable protection; removing the ward from the equipped slot does.

## Protection and integrity

![A real six-second sequence of a hostile encounter against the carried ward, with the shield's contact feedback and integrity meter.](docs/media/barrier-in-action.gif)

*Gameplay captured in Minecraft Java 26.4.1.*

The shield can intercept many vanilla hostile attacks originating outside it: pursuing mobs, hostile arrows, several other projectiles, Warden sonic booms, certain harmful splash/cloud effects and external explosions. Attacks consume integrity; stronger enemies and effects can break the field quickly. Carried and placed wards use the same boundary rules.

Protection is **not invincibility**. A blast originating inside your camp can still hurt you. Fall damage, lava, hunger, existing poison, friendly projectiles and unknown modded attacks are not universally cancelled. The mod is not a land-claim or anti-PvP system.

Turn off the lantern when safe. Integrity gradually recovers when the field is no longer under attack, twice as fast while inactive with the default policy (first repair after 8 seconds active or 4 seconds inactive, then one point every 2 or 1 seconds). A breach still imposes a ten-second recovery lockout. Inspect a placed lantern directly for its status. The AUTO integrity bar appears temporarily on hits, repairs and refills; fuel has its own item bar and tooltip.

## Make the ward yours

Open the configuration screen with **K**. Hover over the settings for descriptions.

- **Ward Display:** Adaptive, Full, Outline, Dots, Off. The choice changes presentation, not protection.
- **Ground Outline:** independently shows the terrain-following boundary.
- **Held item:** Sprite or Model, with an optional 3D grip.
- **Integrity HUD:** Auto, Always, Off.
- **Fun Effects:** optional fullscreen impact frames (Off, Hits and Breach, Breach Only), heavy impacts and stylized breaks. These are client-side visual effects, disabled by default.
- **Rules:** Cube is the default for new worlds; existing explicit Dome choices are kept. Recharge can be Auto or Manual. In multiplayer these settings are controlled by the server.

Placed active lanterns provide light. For light cast by a held lantern, a compatible optional dynamic lighting mod is required. The model's violet glow is not a guarantee of violet-coloured light on terrain.

## Installation & supported versions

Install **one** Ward Lantern JAR matching both Minecraft and the loader. On multiplayer, use the same reviewed artifact on client and server. Install Fabric API only if using Fabric. A Forge JAR marked `-unobfuscated` is a development artifact, not for players.

Download the release for your Minecraft and loader combination:

| Minecraft Java | Loader | Fabric API | Java | Download |
|:--|:--|:--|--:|:--|
| 1.20.1 | Fabric 0.16.14 | 0.92.2+1.20.1 | 17 | [JAR](https://github.com/Akiryusei/Ward-Lantern/releases/download/v1.0.0/ward-lantern-1.0.0%2Bfabric.1.20.1.jar) |
| 1.20.1 | Forge 47.4.32 | — | 17 | [JAR](https://github.com/Akiryusei/Ward-Lantern/releases/download/v1.0.0/ward-lantern-1.0.0%2Bforge.1.20.1.jar) |
| 1.21.1 | Fabric 0.16.14 | 0.116.12+1.21.1 | 21 | [JAR](https://github.com/Akiryusei/Ward-Lantern/releases/download/v1.0.0/ward-lantern-1.0.0%2Bfabric.1.21.1.jar) |
| 1.21.1 | NeoForge 21.1.268 | — | 21 | [JAR](https://github.com/Akiryusei/Ward-Lantern/releases/download/v1.0.0/ward-lantern-1.0.0%2Bneoforge.1.21.1.jar) |
| 26.4.1 | Fabric 0.20.1 | 0.170.1+26.4.1 | 25 | [JAR](https://github.com/Akiryusei/Ward-Lantern/releases/download/v1.0.0/ward-lantern-1.0.0%2Bfabric.26.4.1.jar) |
| 26.4.1 | NeoForge 26.4.1.4-beta | — | 25 | [JAR](https://github.com/Akiryusei/Ward-Lantern/releases/download/v1.0.0/ward-lantern-1.0.0%2Bneoforge.26.4.1.jar) |

See [all release files](https://github.com/Akiryusei/Ward-Lantern/releases/tag/v1.0.0), [SHA-256 checksums](https://github.com/Akiryusei/Ward-Lantern/releases/download/v1.0.0/SHA256SUMS.txt) and the [support matrix](SUPPORT-MATRIX.md). Other Minecraft releases and loaders are not implied. Mod Menu integration is optional on Fabric. Held dynamic light depends on version-specific integrations; most cross-mod combinations are not part of this acceptance.

Back up your world before changing mod versions. Never downgrade a world to an earlier Minecraft version to try a Ward Lantern port.

## Server configuration

Server-side settings are in `config/wardlantern-server.properties`:

```properties
shape=CUBE
recharge=AUTO
regenDelayTicks=160
regenIntervalTicks=40
```

These repair values are expressed in active-mode credits (20 per second active, 40 inactive). The client has a separate `wardlantern-client.properties` for render preferences. See [the player guide](PLAYER-GUIDE.md). Dedicated server administrators can also customise monster categories with the `wardlantern:repel`, `exempt`, `light`, `heavy` and `crushing` entity-type tags in a datapack; this does not add universal compatibility with modded attacks.

## FAQ

**Why did my lantern stop protecting me?** Check that it is held or placed and active, that amethyst fuel remains, and that the field has not breached. Recharging fuel is not the same as repairing integrity.

**Can I hide the field but still keep protection?** Yes. Set Ward Display to Off; the independently configurable ground outline can remain visible.

**Can I use a belt, custom first-person renderer, coloured lights or a shader pack?** Some integrations were tested during development, but not every loader and release. The real Traveler’s Lantern equipment slot integration is specific to Fabric 26.4.1 (Traveler’s Lantern 0.4.34); it is not a general Curios or cosmetic belt integration. Disable the optional grip if a third-party hand renderer conflicts, and compare the default renderer when reporting a visual issue.

**May I reuse or redistribute the code?** The original project material that Akiryusei has the rights to license is available under MIT. Keep the copyright and permission notice. Minecraft material and third-party dependencies retain their own terms; see the [rights notice](LICENSE-NOTICE.md) and [provenance](PROVENANCE.md).

## Development

Each supported loader/version has its own native project under [ports/](ports/). Build the matching project with the required Java toolchains and Gradle; see [BUILDING.md](BUILDING.md). The [architecture notes](ARCHITECTURE.md) describe shared rules and loader-specific code.

For a reproducible bug report, include Minecraft version, loader and version, Ward JAR fingerprint, relevant mods and renderer settings, what you expected, and a short screenshot/clip or relevant sanitized error log. Don't include access tokens, account credentials or private world data.

See the [changelog](CHANGELOG.md) for what is included in this release. Tests establish the stated scope; they do not guarantee every possible mod combination, shader, server or hardware setup.

---

**Copyright (c) 2026 Akiryusei.** Original software released under the [MIT License](LICENSE), subject to the [third-party rights notice](LICENSE-NOTICE.md). Ward Lantern is an unofficial Minecraft mod, not affiliated with Mojang or Microsoft. See [provenance and credits](PROVENANCE.md).
