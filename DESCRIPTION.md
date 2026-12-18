# SiliconeDolls Plus

把 SiliconeDolls 的玩偶变成你的第二具身体。

## 需要

- **Minecraft** 1.21.1
- **NeoForge** 21.1+
- **SiliconeDolls**（作者 Gugle）及其依赖 **rolling_gate**

## 功能

### 附身：按 V 进入玩偶身体

对准一具玩偶按 `V`（或 `/doll switch <名字>`）就能把意识转到它身上：本体留在原地变成一尊雕像，你操控的玩偶拥有独立的背包、血量、饥饿值、经验和游戏模式。在玩偶身体里可以直接对另一具玩偶按 `V` 切过去，不用先回本体。右下角常驻本体状态 HUD，蹲下抬头还能看到当前身体的名字。

### 死亡与复活：两条命分开算

- 玩偶死了：正常弹死亡界面，重生回到玩偶自己的出生点，本体不受影响；界面上有 **“复活在玩偶身上”** 按钮，可以继续用玩偶复活。
- 本体死了：不弹强制窗口，只弹一个非强制提示条——`B` 回到本体、`N` 继续留在玩偶身上，想做完手上的事再选也行；本体会在出生点复活。
- 本体和玩偶互不影响，死哪条、回哪儿由你决定。

### 跟随

```
/doll <玩偶名> follow <玩家名 | 你正在操控的玩偶名>
/doll <玩偶名> follow off
```

距离 30 格内会自己走过来，超过就传送到你身后；卡在墙后只会原地跳超过 2 秒也会直接传送到你身后的安全位置。目标写成“你正在操控的玩偶名”会自动翻译成操控它的玩家，方便附身时让本体跟着自己走。

### 玩偶比例

```
/doll <玩偶名> toy [on|off]
```

头大身子小的玩偶化比例（整体 0.68、头 2.2 倍、躯干收窄、四肢变细），附身时视高一起降下来。只认玩偶 UUID，不会串到别的玩家身上。

### 皮肤

```
/player <玩偶名> skin <本地 PNG 路径> [classic|slim]
```

直接读本地 64×64 皮肤文件，不依赖 Mojang 皮肤服务器；换完同步给所有在线客户端，联机也能看见。

### 其他

- **持久化**：退出存档重进玩偶还在原地，被 Carry 之类抱走挪了位置也停在新位置，不会弹回出生点。
- **权限**：`/doll permit` / `/doll unpermit` 控制谁能附身哪具玩偶。
- **睡觉**：玩偶不再被算进“需要睡觉的人数”，一个人睡就能跳过夜晚。
- **帮助**：`/player help` 和 `/doll help` 可以看全部指令。

## 指令

| 指令 | 作用 |
| --- | --- |
| `/doll spawn <玩家名> [at <x y z>]` | 生成玩偶 |
| `/doll list` | 列出玩偶（可点击附身） |
| `/doll switch <名字>` | 附身到指定玩偶 |
| `/doll rename <旧> <新>` | 改显示名 |
| `/doll status [名字]` | 查看状态 |
| `/doll <玩偶名> follow <目标>` | 跟随玩家或正在操控的玩偶 |
| `/doll <玩偶名> follow off` | 停止跟随 |
| `/doll <玩偶名> toy [on\|off]` | 切换玩偶比例 |
| `/doll remove <名字>` | 删除玩偶 |
| `/doll permit` / `/doll unpermit <玩家>` | 授权 / 取消授权 |
| `/doll return` | 回到本体 |
| `/player <玩偶名> skin <PNG> [classic\|slim]` | 换本地皮肤 |
| `/kick <玩偶名>` | 踢掉玩偶 |
| `/player help` / `/doll help` | 帮助 |

## 语言

内置简体中文、繁體中文、English、日本語。

---

# English

Turns a SiliconeDolls fake player into your second body.

## Requirements

- **Minecraft** 1.21.1
- **NeoForge** 21.1+
- **SiliconeDolls** by Gugle, plus its dependency **rolling_gate**

## Features

### Possession — press V to enter a doll

Look at a doll and press `V` (or use `/doll switch <name>`) to transfer your consciousness into it. Your real body stays behind as a statue, while the doll you control has its own inventory, health, hunger, experience and gamemode. You can press `V` on another doll to switch straight to it without returning first. A body-status HUD sits in the bottom-right corner, and sneaking + looking up shows the current body's name.

### Death & respawn — two lives, tracked separately

- **The doll dies:** the normal death screen appears and you respawn at the doll's own spawn point; your real body is untouched. An extra **"Respawn in doll"** button lets you keep playing as the doll.
- **Your real body dies:** no forced screen — just a non-blocking prompt. Press `B` to return to your body or `N` to stay in the doll and finish what you were doing; your body respawns at the world spawn.
- Neither body affects the other: which life you die as and where you come back is up to you.

### Follow

```
/doll <doll> follow <player | the doll you are controlling>
/doll <doll> follow off
```

Within 30 blocks the doll walks to you; beyond that it teleports behind you. If it gets stuck on a wall (only jumping in place for over 2 seconds), it teleports to a safe spot behind you. The target can be a player name or the doll you are currently controlling — the latter resolves to its controller, so your real body can follow your possessed doll.

### Toy proportions

```
/doll <doll> toy [on|off]
```

Chibi proportions: big head, small body (0.68 overall scale, head ×2.2, narrower torso, thinner limbs), and your eye height drops while possessing a toy doll. Matching is by doll UUID only, so it never leaks onto other players.

### Skins

```
/player <doll> skin <local PNG path> [classic|slim]
```

Loads a 64×64 skin straight from a local PNG — no Mojang skin server needed — and syncs it to every connected client, so other players see it too.

### More

- **Persistence:** dolls stay where they are across save reloads, including after being moved by a Carry-like mod.
- **Permissions:** `/doll permit` and `/doll unpermit` control who may possess which doll.
- **Sleeping:** dolls no longer count toward the number of sleeping players, so one player can skip the night.
- **Help:** `/player help` and `/doll help` list every command.

## Commands

| Command | Description |
| --- | --- |
| `/doll spawn <player> [at <x y z>]` | Spawn a doll |
| `/doll list` | List dolls (clickable to possess) |
| `/doll switch <name>` | Possess the named doll |
| `/doll rename <old> <new>` | Change display name |
| `/doll status [name]` | Show status |
| `/doll <doll> follow <target>` | Follow a player or a controlled doll |
| `/doll <doll> follow off` | Stop following |
| `/doll <doll> toy [on\|off]` | Toggle toy proportions |
| `/doll remove <name>` | Delete a doll |
| `/doll permit` / `/doll unpermit <player>` | Grant / revoke permission |
| `/doll return` | Return to your body |
| `/player <doll> skin <PNG> [classic\|slim]` | Set a local skin |
| `/kick <doll>` | Kick a doll |
| `/player help` / `/doll help` | Help |

## Languages

English, 简体中文, 繁體中文, 日本語.

---

**Author:** Shizuna
**AI collaboration:** DeepSeek V4.1 Flash 1214
**License:** LGPL-3.0-only