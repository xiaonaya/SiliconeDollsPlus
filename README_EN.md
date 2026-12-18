# SiliconeDolls Plus (Silicone Dolls: Possession)

An add-on for the `SiliconeDolls` mod. Requires all of:

- SiliconeDolls 1.0.0+build.65 or newer
- RollingGate 1.1.0+build.66 or newer
- NeoForge 21.1.268 / Minecraft 1.21.1

Server and clients must install the **same** jar: the network protocol is version-locked.

## Features

### Spawning and management

- `/doll spawn <player name>`: spawns a fake player that copies an existing player's name and skin 2.5 blocks in front of you.
  - Even on an offline/authlib-injector server the Mojang profile is queried again; the official texture wins when found, otherwise it falls back to the default skin (it no longer reuses your own local skin).
  - Works with Mojang accounts, authlib-injector and offline players. If the profile lookup fails, the mod retries against `api.mojang.com` / `sessionserver`.
  - Internally the fake player gets a unique `name_doll` profile, so it never collides with the real player. The tab list and join messages show the plain name; `_doll` only appears in command suggestions and internal names.
- `/player <doll> skin <local PNG> [classic|slim]`: replaces a doll's skin with a local 64x64 or 64x32 PNG, including dolls created by the base mod's `/player ... spawn`.
  - Example: `/player BestLtier skin I:\Download\skin.png`
  - Defaults to the slim (3px arm) model; append `classic` for the 4px arm model.
  - The PNG is stored in the doll profile and broadcast to every online client, so other players with this add-on see it too. No Mojang or skin service needed.
  - Skins follow the *current body*: while possessing, the doll body uses the doll skin and the statue left behind uses your own skin.
- `/doll list`, `/doll remove <name>`, `/doll rename <old> <new>`, `/doll status [name]`, `/doll permit <player>`, `/doll unpermit <player>`, `/doll return`.
- `/kick <doll>` also removes a doll, and works in singleplayer (no LAN needed).
- `/doll list` rows are clickable and switch bodies directly.
- Dolls (both `/doll spawn` and adopted `/player ... spawn` ones) persist across restarts: position, inventory, health, respawn point, permission list and toy/skin state.

### Possession

- Press `V` (rebindable in Controls) while looking at a doll to possess it.
- Your original body stays where it was as a statue: it can be attacked and pushed, and killing it only sends the body back to its spawn — it never teleports the doll.
- If a mod such as Carry moves the statue, the new position is remembered instead of being snapped back every tick.
- Look at your own body and press `V` to return.
- Press `V` on another doll while already possessing one to switch directly, without going back to your body first.
- Inventory, armor, offhand, health, hunger, game mode and advancements are fully separate between you and the doll.
- While possessing:
  - the bottom-right HUD shows `当前身体: <doll>`
  - a second HUD line shows your body's health / food / game mode, refreshed every 20 ticks
  - sneaking and looking up shows the current body's name plate at the top of the screen, on both the doll and your body
  - the name tag, tab list entry and command feedback all use the current body's name
  - the player is creative and the doll is survival by default; on exit the two game modes are swapped back, and a `/gamemode` change made while possessing stays with the doll
- Possession survives quitting/restarting: the state is written to `DollPossessionData` + `DollSaveData.possessions` and restored on login, including the pending "body is down" prompt.
- Body swaps snap instantly instead of interpolating the two models towards each other.

### Death and respawn

- Doll death does not kick you from the game by default: the doll respawns at its own spawn/respawn point and a death message is broadcast, including when the doll is killed by its own owner or by `/kill`. Item keep/drop follows `keepInventory`.
- If you die while inside a doll, the vanilla death screen appears and offers a **Respawn at doll** button. Taking the vanilla respawn returns you to your own body.
- The statue of your body can be killed by mobs, other players, or `/kill`:
  - no vanilla death screen opens and the doll is not treated as dead
  - the body is teleported to your respawn point
  - you stay inside the doll and keep playing
  - a non-blocking hint appears in the bottom-right corner: `B` returns to the body, `N` dismisses the hint and keeps you in the doll
- `/kill` on the body statue reports your own name instead of `xxx_doll`.
- Sleeping in a bed or setting a respawn anchor while possessing records that position as the doll's respawn point.
- `/rg fakePlayerDieKick true` restores the base mod's "die on death" behaviour.

### Following

```text
/doll <doll> follow <player>
/doll <doll> follow <doll currently controlled by someone>
/doll <doll> follow off
```

- The follow target is stored as a real player UUID; naming a controlled doll resolves to its controller.
- Only online, alive, non-spectator targets are followed.
- Beyond 30 blocks, or in another dimension, the doll teleports behind the target roughly every 20 ticks.
- Within 2 blocks it stops and looks at the target.
- If the doll has not moved for 40 ticks (for example it is walking into a wall) it is teleported behind the target.
- This is **not** pathfinding: straight-line movement, jumping on collision, and teleporting when stuck. Doors, fences, two-block walls and cliffs can still trap it or drop it somewhere unsafe.

### Toy proportions

```text
/doll <doll> toy
/doll <doll> toy on
/doll <doll> toy off
```

- Client-side rendering only: the hitbox, eye height and reach stay vanilla.
- `ToyRenderEvents` scales `PlayerModel` parts in `RenderPlayerEvent.Pre` and restores them in `Post`.
- Current values: head/hat `1.45x`, torso width `0.68x`, torso height `0.8x`, upper body shifted down `2.4` model units, arm/leg width `0.72x`, legs keep full height so the feet stay on the ground.
- The state is sent to every client, so the statue, your own third-person view while possessing, and other players all see the same proportions.
- Stored in `DollData.toy` and kept across restarts.

### Death messages, names and skins

- Fake players that die are always announced, even with `showDeathMessages` disabled.
- `NameFormat` / `TabListNameFormat` / command feedback use the current body's name.
- `/player` and `/doll` both accept `help` and print the full command list.
- Skins resolve through `ClientAppearance`: possessing player -> doll skin, body statue -> player skin, via `SkinMixin` and `PlayerInfoSkinMixin`.
- Chat-head mods that read `PlayerInfo#getSkin` are partly covered by the same mapping; the dedicated Chat Heads mixins (`HeadDataMixin`, `ChatHeadsRenderMixin`) are currently **paused** and should not be extended without a new request.

## Rules (`/rg`)

| Rule (as typed in the command) | Default | Meaning |
| --- | --- | --- |
| `fakePlayerDieKick` | `false` | Whether a doll death removes it from the game |
| `dollPossessPermission` | `owner` | `owner` / `all` / `op` |

> Config and language files use snake_case (`fake_player_die_kick`, `doll_possess_permission`); `/rg` completion shows the camelCase names above.

## Commands

### `/player ...`

| Command | Meaning |
| --- | --- |
| `/player <name> spawn [at x y z] [facing ...] [in ...] [gamemode ...]` | Spawn a base-mod doll (adopted by this add-on) |
| `/player <name> kill` | Kill the doll (never your body) |
| `/player <name> action <jump/use/attack/swapHands/drop> ...` | Make the doll act |
| `/player <name> sneak/unsneak/sprint/unsprint ...` | Sneak / sprint |
| `/player <name> mount/dismount` | Ride or leave a vehicle |
| `/player <name> look at x y z` / `look direction ...` | Look at a position/direction |
| `/player <name> turn ...` | Rotate |
| `/player <name> dropStack [all]` | Drop items |
| `/player <name> move ...` | Move |
| `/player <name> hotbar <0-8>` | Select a hotbar slot |
| `/player <name> shadow` | Spawn a shadow copy |
| `/player <name> stop` | Stop the current action |
| `/player <name> skin <PNG> [classic/slim]` | Local skin, synced to clients |
| `/player help` | Command list |

### `/doll ...`

| Command | Meaning |
| --- | --- |
| `/doll help` | Command list |
| `/doll spawn <name> [at x y z]` | Spawn a persistent doll |
| `/doll list` | List dolls, click to switch |
| `/doll switch <name>` | Switch body directly |
| `/doll rename <old> <new>` | Change the display name |
| `/doll status [name]` | Owner, permissions, spawn, health, follower, toy state |
| `/doll <doll> follow <player/doll>` / `follow off` | Follow target |
| `/doll <doll> toy [on/off]` | Toy proportions |
| `/doll remove <name>` / `/kick <name>` | Remove a doll |
| `/doll permit <player>` / `/doll unpermit <player>` | Grant / revoke possession |
| `/doll return` | Force back to your body |

Permission rule (`canControl`): operator (permission level 2), the doll owner, or a granted player. A doll with no owner can only be controlled by operators.

## Build

Requirements: JDK 21, `libs/` with the NeoForge/vanilla dependencies next to this folder, and the Minecraft compile jar `mc_compile.jar` in the parent folder.

```powershell
.\build.ps1
```

The script compiles everything under `src\main\java`, copies `src\main\resources`, and writes:

```text
..\build\SiliconeDollsPlus-neoforge-1.21.1-1.0.0.jar
```

Notes:

- `build.ps1` must stay ASCII-only. Windows PowerShell 5.1 reads UTF-8 without BOM as ANSI and can break the `param()` block.
- `mc_compile.jar` is required on the classpath; `libs\*` alone does not contain `net.minecraft.*`.
- The full manual command is in `HANDOVER.md` section 9.

## Licence

`META-INF/neoforge.mods.toml` declares **GNU LGPL 3.0**, and `LICENSE` contains the LGPL-3.0 text. LGPL-3.0 incorporates GPL-3.0 by reference, so bundle the GPL-3.0 text as well before a public release.