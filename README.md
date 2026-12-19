# Cycle 1.3.0

A Minecraft Java 1.21.11 Overworld seasons mod based on the rules in [Off The Scale's Short](https://www.youtube.com/shorts/375YfC_kcas). The simulation uses vanilla blocks and particles. Use Java 21 with Fabric Loader 0.18.4 or NeoForge 21.11.48. No Fabric API required.

## Downloads

| Loader | Dedicated server | Singleplayer or optional multiplayer visuals |
| --- | --- | --- |
| Fabric | [Server JAR](https://github.com/Stoppedwumm/cycles/raw/refs/heads/main/dist/Cycle-1.3.0-mc1.21.11-fabric-server.jar) | [Universal JAR](https://github.com/Stoppedwumm/cycles/raw/refs/heads/main/dist/Cycle-1.3.0-mc1.21.11-fabric.jar) |
| NeoForge | [Server JAR](https://github.com/Stoppedwumm/cycles/raw/refs/heads/main/dist/Cycle-1.3.0-mc1.21.11-neoforge-server.jar) | [Universal JAR](https://github.com/Stoppedwumm/cycles/raw/refs/heads/main/dist/Cycle-1.3.0-mc1.21.11-neoforge.jar) |

## Dedicated servers

1. Stop the server and back up the world. Flooding, roof collapse and fire can permanently change terrain.
2. Put **one** matching server JAR in the server's `mods/` directory. Remove older Cycle JARs. The universal build also runs on servers. Never install both together. The server itself must run Fabric or NeoForge.
3. Restart the server. In the server console run `season enable`, then `season status`. In chat use `/season enable` as an operator. New worlds start disabled.
4. Players can use `/season` to see the shared state. Try `season set winter` from the console, then `season set auto` to resume the calendar.

Cycle uses vanilla blocks, particles, commands and scoreboard updates. There is no required client handshake or custom network channel. Players can leave Cycle off their clients if the rest of the server supports them. Vanilla players can accept seasonal colors from the server. Optional universal client builds add finer changes with elevation and time. Other mods may impose their own join requirements.

The Overworld calendar and configuration are shared and saved per world. Players see current conditions when joining the Overworld with the HUD enabled. Snow particles go to each player individually. Spectators do not drive terrain changes. Keep the `cycle_weather` team free for tint synchronization.

## Vanilla seasonal colors

Install the updated server JAR and enable Cycle. On a dedicated server, Cycle automatically offers the current season's optional pack to connected players and new arrivals. Leave the existing resource pack settings in `server.properties` alone. Set **Server Resource Packs** to **Enabled** in the client server entry, or accept the prompt. No client mod or separate web server is required.

* Run `/season set fall`, wait for the resource reload, then try `/season set spring` in a plains biome with oak trees. Return to `/season set auto` afterward.
* Run `/season resourcepack false` to remove Cycle's pack and stop offers. Use `/season resourcepack true` to resume. The master `/season config colors false` switch disables both the pack and client tints.
* The four [pack ZIPs](packs/) use original RGB lookup tables for grass, foliage and dry foliage. Fall uses amber and rust, winter uses frosted gray-green, spring uses fresh green, and summer uses golden grass with deeper green leaves.
* Minecraft downloads the current ZIP from a pinned GitHub revision and checks its SHA-1. Clients need access to `raw.githubusercontent.com`. Each ZIP is under 10 KiB. Players can decline and still play. If previously declined, enable server packs and reconnect.
* A single pack ID replaces the previous season without removing other server packs. Expect a client resource reload when the season changes. Within-season steps do not trigger downloads. Packs apply across dimensions. Fixed colors such as spruce and birch, biome overrides and competing texture packs may differ. Vanilla colormaps cannot reproduce the mod's gradual altitude effect.
* Developers can regenerate the tables with `python3 generate_packs.py`. If changing assets, publish the ZIPs first, then update the revision and hashes in `SeasonPacks.java`.

## Quick start

Run `/season enable` to start the automatic calendar in a new world. Run `/season set winter` to jump straight to winter. Press Tab for completions. Settings persist per save in `cycle:settings` and apply within five game ticks. Existing 1.0 settings carry over.

| Command | Effect |
| --- | --- |
| `/season`, `/season status`, `/season help` | Anyone can view the current state and help. |
| `/season enable`, `/season disable` | Resume or pause without clearing settings. |
| `/season set auto\|fall\|autumn\|winter\|spring\|summer` | Enable and follow the calendar or lock a season. |
| `/season days 7` | Set the length of each season in Minecraft days. |
| `/season wind auto\|east\|south\|west\|north` | Rotate daily or choose the direction the wind blows toward. |
| `/season blizzard on\|off\|auto` | Force or suppress winter blizzards, or follow thunder. |
| `/season resourcepack true` | Toggle optional seasonal packs on dedicated servers. |
| `/season hud false`, `/season damage false` | Shortcuts for the corresponding config keys. |
| `/season config` | List effective options. |
| `/season config rooflayers` | Read a value and its allowed range. |
| `/season config rooflayers 6` | Change a value. |
| `/season config rooflayers reset` | Restore one default. |
| `/season reset confirm` | Reset settings and disable Cycle. Terrain and runoff remain. |

All controls beyond status and help require game master permissions (normally level 2). The calendar uses world day time, including sleep and time commands. Day zero is fall. A forced season uses a fixed late-season color. Automatic mode returns to the world calendar. The action bar updates every ten seconds.

## Configuration reference

Use `/season config <key> <true|false>` for switches. All switches default to true except `enabled` and `blizzard`.

| Keys | Effects |
| --- | --- |
| enabled, hud, colors, resourcepack, particles | Simulation, action bar, biome tints, server pack offers and seasonal particles |
| damage | Master switch for custom roof collapse and wildfire ignition only. Other world edits and cold damage still apply. |
| litter, drifts | Falling litter and wind transport behind walls for litter and snow |
| growthlock, snow, avalanche | Winter growth suppression, custom snow simulation and sliding |
| roofs, shedding | Flat roof collapse and stair snow shedding |
| freezing, thinice | Ice formation and sprint breaking |
| thunderstorms, blizzard | Trigger blizzards during thunder or force them all winter. The blizzard command sets both switches. |
| thaw, flooding | Spring melt and runoff sources. Ice still turns into water with flooding off. |
| evaporation, wildfires, regrowth | Summer pond drying, lightning-driven fires and accelerated saplings |

| Numeric keys | Range | Default | Meaning |
| --- | --- | --- | --- |
| days | 1–365 | 7 | Days per season |
| radius | 1–64 | 24 | Sampling radius in blocks |
| samples | 1–192 | 48 | Columns per player every five ticks, capped at 192 total |
| cushion | 1–4 | 3 | Litter segments to prevent fall damage |
| rooflayers | 2–8 | 8 | Snow layers to collapse a qualifying roof |
| slidegap | 1–16 | 2 | Minimum snow height difference in layers |
| heatlight | 1–16 | 10 | Minimum block light for custom melting. 16 disables the heat check. |
| cold | 0–20 | 1 | Freeze damage points per two seconds of exposure |
| hunger | 0–10 | 2 | Blizzard exhaustion multiplier |
| pondsize | 1–128 | 24 | Maximum shallow pond cells, subject to the local scan limit |
| snowchance, leafchance | 0–100 | 20 | Percent per eligible sample. Rain or blizzards force snowfall unless zero. |
| sunchance, shadechance | 0–100 | 33, 4 | Spring melt percentages in sun and shade |
| drychance | 0–100 | 5 | Pond evaporation percentage per eligible sample |

## What to try

* **Fall** — Compare oak trees at different elevations. Higher foliage changes first. Litter collects below canopies and downwind of walls. Three or four segments of vanilla leaf litter cushion player falls.
* **Winter** — Compare a plank or glass roof with two air blocks below it to a stair roof. The eighth snow layer breaks a qualifying flat roof. Stairs shed snow downhill. Light level 10 or higher from blocks clears nearby layers. A snow surface two layers above a neighbor can slide downhill. Logs and canopies obstruct the slide. Wind redistributes snow behind obstacles. Ice advances from banks. Sprinting on frosted ice breaks it. Solid ice supports boats. Thunder or the blizzard setting doubles player exhaustion and deals one point of freeze damage every two seconds outdoors. Stand under cover. Common plant random ticks and vanilla bone meal are suppressed.
* **Spring** — Compare an open snow bank to one under leaves. Sunlit snow melts faster. Each sampled snow layer adds a unit to a saved chunk catchment. Eight units produce a water source at a nearby low point when space is available. Vanilla water then spreads and may form additional sources.
* **Summer** — Grass turns yellow. Exposed single-depth ponds with up to 24 water cells within the scan limit can evaporate. Try summoning lightning on grass with a water channel downwind. Wind advances the fire over contiguous fuel. Scorched grass becomes coarse dirt. Saplings there receive accelerated growth.

## Scope and testing

The Short is a rendered animation. This implementation approximates its physics with bounded local updates. By default it samples a 49 by 49 area around players, up to 192 columns every five ticks in total. Vanilla rain may still render alongside winter particles. Foliage and grass use standard biome tint hooks, so fixed-color leaves, shader packs or renderer mods may look different. Leaf fall uses particles and vanilla litter while the canopy stays intact. The roof test uses geometry and material, so it can affect bridges or elevated floors. Growth from other mods and scripted events can bypass winter. Coarse dirt also accelerates saplings where it occurs naturally. Water and vanilla fire can travel beyond the sampled area. Ordinary ice and snow are also affected by thawing. Turning off the mod stops new simulation updates without undoing previous changes.

Build from source with Python 3.10+, curl, Java 21 and internet access. Run `python3 build.py` from the extracted directory. The script downloads checksum-pinned game files and build tools into .build, compiles with ECJ, checks rules and verifies method targets and bytecode references. Output is in dist. Game assets, binaries and mappings are not redistributed. The source uses Mojang names. Fabric is remapped through official obfuscated names to intermediary. Keep the Fabric tick selector order in build.py aligned with ServerHooks.java.

The build checks both dedicated JARs against the Minecraft server classes and tests the dedicated command dispatcher with guest and operator permissions. Pack tests read the ZIPs with Minecraft’s pack reader, check hashes and lookup tables, and exercise packet changes and removal. Loader startup checks stop at the EULA prompt. Live client joins, multiplayer synchronization, gameplay and compatibility with other mods remain untested.
