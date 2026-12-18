# SiliconeDolls Plus — Handover (English)

- Updated: 2026-12-14 18:00 (UTC+8)
- State: **feature work stopped; code compiles and the jar is installed, but the latest build has not been loaded in-game yet**
- Source root: `C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\SiliconeDollsPlus`
- Build output: `C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\build`
- Installed jar: `D:\Program Files\HMCL\.minecraft\versions\1.21.1-NeoForge\mods\SiliconeDollsPlus-neoforge-1.21.1-1.0.0.jar`
- Chinese original: `HANDOVER.md` (this file is a condensed English version, not a full translation)

> Bottom line: this is "compiles and installs", not "verified". The last game log stops at 2026-12-13 21:32, while the current jar was rebuilt on 2026-12-14 18:40. Everything about toy proportions, the new follow syntax and the appearance threading fix still needs to be re-tested with section 11 of `HANDOVER.md`.

## 1. What this project is

An add-on for `[硅胶玩偶] SiliconeDolls` that turns base-mod fake players into a persistent second-body system:

- spawn / persist / rename / remove / permit dolls
- possess a doll, switch between bodies
- separate inventory, health, hunger, game mode and advancements
- body statue, death, respawn, death broadcast
- follow, toy proportions, skin sync
- body-state HUD, sneak-name plate, command help

It is a NeoForge mod, not a server plugin. Server and every client need the same jar.

## 2. Environment

| Item | Value |
| --- | --- |
| Minecraft | 1.21.1 |
| NeoForge | 21.1.268 |
| FML | 4.0.45 |
| JDK | 21 |
| Base mod | `[硅胶玩偶] SiliconeDolls-neoforge-1.21.1-1.0.0+build.65.jar` |
| Add-on source | `C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\SiliconeDollsPlus` |
| Java package root | `...\SiliconeDollsPlus\src\main\java\dev\anvilcraft\rg\sdp` |
| Build deps | `...\new-chat\mc_compile.jar` + `...\new-chat\libs\` (~111 jars) |
| JDK tools | `C:\Program Files\Java\jdk21\bin\javac.exe`, `jar.exe` |
| Game log | `D:\Program Files\HMCL\.minecraft\versions\1.21.1-NeoForge\logs\latest.log` |
| Test world | `D:\Program Files\HMCL\.minecraft\versions\1.21.1-NeoForge\saves\新的世界` |

## 3. Current artefacts

| Artefact | State |
| --- | --- |
| `build\SiliconeDollsPlus-neoforge-1.21.1-1.0.0.jar` | 116,354 bytes, 2026-12-14 18:40, built by the fixed `build.ps1` |
| `mods\SiliconeDollsPlus-neoforge-1.21.1-1.0.0.jar` | overwritten with the same 116,354-byte file |
| `build\SiliconeDollsPlus-source.zip` | contains the final sources, `README.md`, `README_EN.md`, `HANDOVER.md`, `HANDOVER_EN.md`, `CHANGELOG.md` |
| In-game load | **not verified**; the jar must be loaded by a full game restart |
| Network protocol | `3`; old protocol-2 clients are incompatible |

### 3.1 The test save

Parsing `新的世界\data\silicone_dolls_plus.dat` (saved 2026-12-13 21:32):

- 4 dolls, internal names include a `_doll` suffix or custom names
- **no `BestLtier` doll exists in this save**
- all 4 have `skin_png` (1.7–2.6 KB), but the save predates `follow` / `follow_target` / `toy`, so those load as `false` / `null`

If the skin problem was seen in another world, it has to be reproduced there.

### 3.2 Latest code change (2026-12-14)

Follow teleports now look for a safe landing before moving the doll: `findSafeSpot` walks a candidate list (2 blocks behind, diagonals, sides, the target's own position), scans each from `y+2` down to `y-2`, and accepts a spot only when `level.noCollision` holds, the block below `blocksMotion()`, and the feet/head blocks are not fluid. If nothing qualifies it falls back to the target's position instead of dropping the doll inside stone. `LICENSE` (LGPL-3.0) was added at the same time.

## 4. Build

The build script was broken in two ways and is now fixed:

1. it used `..\libs\*` only, missing `..\mc_compile.jar` where `net.minecraft.*` lives
2. the Chinese comment inside `param()` made Windows PowerShell 5.1 (which reads UTF-8 without BOM as ANSI) drop the parameter defaults, so the classpath silently became the project root

Current usage:

```powershell
cd C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\SiliconeDollsPlus
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
```

Output: `C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\build\SiliconeDollsPlus-neoforge-1.21.1-1.0.0.jar`

Rules for future edits:

- keep `build.ps1` ASCII-only
- `mc_compile.jar` must stay on the classpath
- `build.ps1` deletes the whole output directory first, so never store anything else in `..\build`
- the script writes the jar; copying it into `mods` is a separate step

Manual compile command (same thing, explicit):

```powershell
$proj='C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\SiliconeDollsPlus'
$build='C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\build'
$files=Get-ChildItem "$proj\src\main\java" -Recurse -Filter *.java | ForEach-Object { $_.FullName.Replace('\','/') }
Set-Content -Path "$build\sources.txt" -Value $files -Encoding utf8NoBOM
& 'C:\Program Files\Java\jdk21\bin\javac.exe' --release 21 -proc:none -encoding UTF-8 `
  -cp 'C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\mc_compile.jar;C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\libs\*' `
  -d "$build\classes" "@$build\sources.txt"
```

## 5. Code map

### Server

| File | Responsibility |
| --- | --- |
| `SiliconeDollsPlus.java` | `@Mod` entry, network registration, client init |
| `DollEvents.java` | command registration, server start/stop, server tick, login/logout, respawn, death, spawn point, interaction, name events |
| `DollManager.java` | all core state: `DOLLS`, `POSSESSIONS`, `SERVER_NAMES`, `LAST_COMMAND_BODY`, `BODY_DOWN`, `RESPAWN_AT_DOLL`, `FOLLOW_STUCK`, `FOLLOW_LAST_POS`; enter/exit/restore, follow, death, skin broadcast, HUD state |
| `DollData.java` | per-doll NBT: uuid, names, profile, owner, authorized, spawn, respawn, playerTag, skin, `follow`, `followTarget`, `toy` |
| `DollSaveData.java` | `data/silicone_dolls_plus.dat` SavedData |
| `DollPossessionData.java` | possession snapshot for quit/restart, including `bodyDown` |
| `DollCommands.java` | `/doll` tree, `skin` and `help` attached under `/player`, help text |
| `PlusRules.java` | `/rg fakePlayerDieKick`, `/rg dollPossessPermission` |
| `MojangSkinFetcher.java` | async Mojang profile/skin lookup |

### Network

| File | Purpose |
| --- | --- |
| `network/DollNetwork.java` | payload registration, protocol `3`, handlers, broadcast helpers |
| `AppearancePayload` | display name + skin source + chat-skin flag |
| `BodyStatePayload` | body HUD (name, possessing, health, max health, food, game mode, dimension, x/y/z) |
| `BodyDeathPayload` | non-blocking body-down hint |
| `BodyRespawnPayload` | client `B` / `N` choice |
| `RespawnAtDollPayload` | death-screen "respawn at doll" |
| `SwitchBodyPayload` | client body-switch request |
| `SnapPayload` | hard position/rotation snap to kill interpolation |
| `DollSkinPayload` | doll PNG + slim flag |
| `ToyStatePayload` | set of UUIDs rendered as toys (also contains the controller UUID) |

### Client

| File | Responsibility |
| --- | --- |
| `ClientSetup.java` | keybinds, HUD rendering, sneak name plate |
| `ClientBodyState.java` | body HUD state and `bodyDown` |
| `ClientAppearance.java` | display names, skin sources, dynamic textures, `PlayerInfo` skin resolution |
| `ClientEvents.java` | name events, client tick, HUD, clears toy state on logout |
| `ClientPayloadHandler.java` | client-side payload entry points |
| `ClientToyState.java` | toy UUID set; `volatile Set`, replaced wholesale on the network thread |
| `ToyRenderEvents.java` | scale/restore `PlayerModel` parts around `RenderPlayerEvent` |
| `ChatHeadsCompat.java`, `SdpHeadSkin.java` | chat-head support, currently paused |

### Mixins

- `FakePlayerMixin`: intercepts doll death and `kill`
- `KillCommandMixin`: body-statue `/kill` reports the player name
- `KickCommandMixin`: `/kick` routes to doll removal
- `CommandSourceStackMixin`: command feedback uses the current body name
- `GameModeCommandMixin`: `/gamemode` name/feedback
- `MobTargetMixin`: stops mobs mis-targeting the statue
- `SkinMixin`, `PlayerInfoSkinMixin`: skin mapping
- `HeadDataMixin`, `ChatHeadsRenderMixin`: chat heads, paused

## 6. Persistence and protocol

`DollData` fields:

```text
uuid, internalName, displayName, profile, owner, authorized,
spawnDim/spawnX/spawnY/spawnZ/spawnYaw/spawnPitch,
respawnDim/respawnX/respawnY/respawnZ/respawnYaw,
playerTag, skinPng, skinSlim, persistent, follow, followTarget, toy
```

Migration rules:

- old save with `follow=true` and no `follow_target`: `followTarget = owner`
- old save without `toy`: `false`

Save file: `<world>\data\silicone_dolls_plus.dat`.

Protocol: `DollNetwork.registerPayloads` uses `event.registrar("3")`; `silicone_dolls_plus:toy_state` was added in version 3.

## 7. Test checklist

Single player:

- [ ] `/doll help` lists follow and toy after a full restart
- [ ] `/doll spawn TestDoll`, `/doll list` shows it
- [ ] `V` possession: statue appears, inventory/health/mode are separate
- [ ] `/doll TestDoll toy`: statue has a big head and short torso, feet on the ground; third-person view of yourself also toy; `toy off` restores
- [ ] `/doll TestDoll follow <you>`: follows, stops within 2 blocks, teleports after 2 s stuck, teleports across dimensions
- [ ] `follow off` stops
- [ ] `/doll switch` works doll-to-doll
- [ ] `/kick TestDoll` works in singleplayer
- [ ] body statue `/kill`: body returns to spawn, you stay in the doll, hint appears
- [ ] `B` / `N` behave as described
- [ ] death inside a doll shows the death screen and "respawn at doll"
- [ ] doll death broadcasts and respawns at its own point
- [ ] quit and re-enter: possession, body position, toy state restored

Skins:

- [ ] `/player TestDoll skin <PNG>` changes the doll body
- [ ] the statue shows your skin, not the doll skin
- [ ] back in your body, your own skin is correct
- [ ] another client sees the doll skin

Multiplayer:

- [ ] both sides on protocol 4
- [ ] toys, skins and follow work across clients
- [ ] no camera snap-back when switching

Not yet verified:

- [ ] the current jar even loads (log predates the build)
- [ ] toy proportions look right and do not clip
- [ ] follow + stuck teleport behave in real terrain
- [ ] the `enqueueWork` fix actually resolves the statue skin
- [ ] `/player help` attaches successfully

## 8. Known issues

| Priority | Issue | Notes |
| --- | --- | --- |
| P0 | latest jar untested | restart the game before claiming anything works |
| P0 | protocol 4 | every client must update |
| P1 | toy proportions may clip | tune `HEAD_SCALE=1.45`, `BODY_WIDTH=0.68`, `BODY_HEIGHT=0.8`, `BODY_DROP=2.4` in `ToyRenderEvents` |
| P1 | statue skin may still be wrong | threading fixed, needs visual confirmation |
| P1 | `BestLtier` absent from the test save | reproduce in the world where it exists |
| P1 | chat heads unfinished | do not touch the four paused files |
| P1 | follow is not pathfinding | can still get stuck behind doors/fences; landings are now collision-checked |
| P2 | ~~stuck teleport has no safety check~~ | fixed 2026-12-14 via `findSafeSpot` / `canStandAt` |
| P2 | toy is render-only | hitbox stays vanilla by design |
| P2 | `tickNewFakePlayers` adopts every non-shadow fake player | other mods' fake players may be captured |
| P3 | toy state mixes doll and controller UUIDs | works, but the payload semantics are muddy |

## 9. Next steps

1. Restart the game and run the checklist; record results before adding anything.
2. Tune the four toy constants against screenshots.
3. Reproduce and fix the statue skin issue, starting from `ClientAppearance.appearanceSkin`.
4. If follow AI continues: add collision-safe teleport landing, two-block wall handling, then optional guard behaviour with friendly-fire protection.
5. Leave chat heads alone until there is a new request.
6. Add the full LGPL-3.0 text as `LICENSE` and decide whether to bump `mods.toml` to `1.0.1`.
7. Write release notes covering protocol 4 and the jar install steps for both sides.

## 10. Rules of thumb

- source root is `new-chat\SiliconeDollsPlus`, not any `new-chat-*` folder
- never ship `build\classes`; always repack the jar
- a jar swap needs a full game restart; "back to title screen" does not reload mods
- changing any payload requires a protocol bump and matching clients
- body death is deliberately a non-blocking hint; the user explicitly rejected a forced window
- keep `build.ps1` ASCII-only and keep `mc_compile.jar` on the classpath