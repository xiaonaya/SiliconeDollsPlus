# SiliconeDolls Plus 交接文档

- 更新时间：2026-12-14 18:00（UTC+8）
- 交接状态：**已停止继续加功能；构建脚本已修好并重新打包安装，但最新一版还没有进游戏实测**
- 当前源码根：`C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\SiliconeDollsPlus`
- 当前构建目录：`C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\build`
- 当前已安装 jar：`D:\Program Files\HMCL\.minecraft\versions\1.21.1-NeoForge\mods\SiliconeDollsPlus-neoforge-1.21.1-1.0.0.jar`

> 先说结论：这是一版“能编译、能安装”的状态，不是“已经验收”的状态。最后一次游戏日志停在 2026-12-13 21:32，之后重新打包的 jar 没有被游戏加载过；所有与玩偶比例、follow 新语法、外观线程修复相关的行为都还需要按第 11 节重新实测。

---

## 1. 项目定位

`SiliconeDolls Plus` 是基础模组 `[硅胶玩偶] SiliconeDolls` 的附属模组，用来把基础模组的“假人（FakePlayer）”扩展成一套可长期使用的第二身体系统：

- 假人生成、持久化、改名、删除、授权
- 玩家附身假人、在假人/本体之间切换
- 玩家与假人各自独立的背包、血量、饥饿、游戏模式、进度
- 本体雕像、死亡、重生、死亡广播
- 假人跟随、玩偶比例、皮肤同步
- 本体状态 HUD、潜行抬头名牌、帮助列表

它不是服务端插件，而是 NeoForge 模组；客户端和服务端都要安装同一版 jar。

---

## 2. 固定环境与路径

| 项目 | 值 |
| --- | --- |
| Minecraft | 1.21.1 |
| NeoForge | 21.1.268 |
| FML | 4.0.45 |
| JDK | 21 |
| 基础模组 | `[硅胶玩偶] SiliconeDolls-neoforge-1.21.1-1.0.0+build.65.jar` |
| 基础模组路径 | `D:\Program Files\HMCL\.minecraft\versions\1.21.1-NeoForge\mods\` |
| 附属源码 | `C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\SiliconeDollsPlus` |
| Java 包根 | `...\SiliconeDollsPlus\src\main\java\dev\anvilcraft\rg\sdp` |
| 编译工作目录 | `C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\build` |
| 编译依赖 | `...\new-chat\mc_compile.jar` + `...\new-chat\libs\`（约 111 个 jar） |
| JDK 工具 | `C:\Program Files\Java\jdk21\bin\javac.exe`、`jar.exe` |
| 游戏日志 | `D:\Program Files\HMCL\.minecraft\versions\1.21.1-NeoForge\logs\latest.log` |
| 当前测试存档 | `D:\Program Files\HMCL\.minecraft\versions\1.21.1-NeoForge\saves\新的世界` |

注意：源码根是 `new-chat\SiliconeDollsPlus`，不要再拿 `new-chat-*` 会话目录当源码根。

---

## 3. 当前交付物状态

| 交付物 | 状态 |
| --- | --- |
| `build\SiliconeDollsPlus-neoforge-1.21.1-1.0.0.jar` | 116,354 字节，2026-12-14 18:40；由修好的 `build.ps1` 重新构建，包含最新 follow target、toy、外观线程修复 |
| `mods\SiliconeDollsPlus-neoforge-1.21.1-1.0.0.jar` | 已覆盖为同一份 116,354 字节文件 |
| `build\SiliconeDollsPlus-source.zip` | 已重新生成，包含源码、`README.md`、`README_EN.md`、`HANDOVER.md`、`HANDOVER_EN.md`、`CHANGELOG.md` |
| `build\classes` | 最近一次 `javac` 成功输出；可作为临时排查用 |
| 游戏内加载 | **未验证**。最后一次日志 2026-12-13 21:32，当前 jar 2026-12-14 18:40 才安装，需完全退出游戏再启动 |
| 网络协议 | 已从 `2` 升到 `3`；服务端和所有客户端必须同版本 |

### 3.1 当前存档的实际情况

用 NBT 解析 `新的世界\data\silicone_dolls_plus.dat`（21:32 保存）得到：

- 存档里有 4 个假人（内部名带 `_doll` 后缀或自定义名）
- 当前这份存档里 **没有 `BestLtier` 这个假人**
- 这 4 个假人都有 `skin_png`（约 1.7–2.6 KB），但旧存档里没有 `follow` / `follow_target` / `toy` 字段，读取时会默认成 `false` / `null`

所以：如果 `BestLtier` 的皮肤问题是在另一个世界或另一份存档里出现的，必须去那个存档复现；在当前 `新的世界` 里找不到这个假人，无法凭当前存档直接验证。

---

## 4. 最简验收流程

1. **完全退出游戏**（不是返回标题界面），确认 HMCL 进程结束。
2. 确认 `mods` 里是 22:16 的 jar，基础模组 `SiliconeDolls` 也在。
3. 启动游戏，进入 `新的世界`。
4. 先执行：
   ```text
   /doll help
   ```
   确认能看到 `/doll <假人名> follow ...` 和 `/doll <假人名> toy ...`。
5. 再执行：
   ```text
   /doll list
   ```
   确认列表正常，点击项能直接切换。
6. 新建/选一个假人做完整附身测试（见第 11 节）。

如果一进游戏就报协议不兼容，先检查是不是只更新了服务端或只更新了客户端；这一版不是协议 2 兼容版本。

---

## 5. 已实现功能

### 5.1 生成、持久化、管理

- `/doll spawn <名字>`：在玩家面前生成假人，优先查 Mojang 正版档案；查不到时回退。
- `/player <名字> spawn ...` 生成的基础模组假人会被 `tickNewFakePlayers` 自动收编，跨重启保存。
- `/doll list`：列出假人，每行可点击直接 `/doll switch`。
- `/doll rename <旧名> <新名>`：只改 `displayName`，内部名、UUID、存档键不变。
- `/doll status [名字]`：归属、授权人数、生成点、重生点、实体血量/位置、当前操控者、跟随状态、玩偶比例。
- `/doll remove <名字>` / `/kick <名字>`：删除假人；支持单人模式。
- `/doll permit` / `/doll unpermit`：授权/取消授权。
- `/doll return`：强制回到本体。
- `/player help` / `/doll help`：帮助列表；`/player help` 会尝试挂到基础模组的 `/player` 根节点下，注册事件和 `ServerStartedEvent` 各尝试一次。

### 5.2 附身与切换

- 按 `V` 对着假人附身；再对着本体按 `V` 返回。
- 已经在假人身体里时，对着另一个假人按 `V` 可直接切换，不必先回本体。
- `/doll switch <名字>` 同样支持从本体或另一个假人直接切换。
- 附身时：
  - 真玩家传送到假人位置，假人传送到玩家原位置成为“本体雕像”
  - 背包、盔甲、副手、血量、饥饿、游戏模式、进度互换
  - 本体雕像无重力、静音、可被攻击/推动
  - 右下角 HUD 显示“当前身体：xxx”
  - 本体状态 HUD 显示本体血量/饱食/模式
  - 潜行抬头显示当前身体名牌（本体和假人上都能看）
  - 头顶名、Tab 名、指令反馈名按当前身体显示
- 退出/重启保存附身状态；`DollPossessionData` + `DollSaveData.possessions` + `PENDING_POSSESSIONS` + `restorePossession` 负责恢复。
- 用 Carry 模组搬动本体雕像后，`tickPossessions` 检测位移并更新 `state.body*`，不会每 tick 拉回旧位置。

### 5.3 死亡与重生

- 假人死亡：默认不退出游戏，补发死亡广播，回自己的生成点/重生点；保留/掉落物品跟随 `keepInventory`。
- 在假人身体里真正死亡：显示原版死亡界面，客户端有“复活在假人身上”按钮；点原版重生则回本体。
- 点“复活在假人身上”：`RESPAWN_AT_DOLL` → `respawnAtDoll`，玩家继续留在假人身体里，假人回假人的重生点。
- 本体雕像被攻击/`/kill`：
  - 不打开原版死亡界面
  - 本体回玩家重生点
  - 假人和玩家继续留在原处
  - 右下角非强制提示：`B` 回本体、`N` 继续留在假人身上
  - `BODY_DOWN` 状态会随附身存档一起保存/恢复
- `/kill` 目标是本体雕像时，反馈使用玩家名字，不显示 `xxx_doll`。
- 假人死亡广播不会因为 `RULE_SHOWDEATHMESSAGES=false` 而丢失；`DollEvents.onLivingDeath` 会补发。

### 5.4 跟随

当前语法：

```text
/doll <假人名> follow <玩家名>
/doll <假人名> follow <某个正在被操控的假人名>
/doll <假人名> follow off
```

行为：

- `followTarget` 保存真实玩家 UUID；如果目标是“正在被操控的假人名”，解析成它的操控者 UUID。
- 只跟随在线、存活、非旁观玩家。
- 距离 > 30 格（900 平方）或跨维度时，每隔 20 tick 传送到目标身后约 2 格。
- 距离 <= 2 格停止前进并看向目标。
- 目标在别的维度时先停动作，再定期传送。
- 2026-12-13 追加：位置差检测卡住，连续 40 tick 没有水平位移就传送一次；`FOLLOW_LAST_POS` / `FOLLOW_STUCK` 在停止跟随、删除假人时清理。
- 2026-12-14 追加：所有传送改走 `findSafeSpot`，先找能站人的落点再传（见下）。
- **不是寻路 AI**：直线走、碰撞跳、卡住传送；复杂地形、门、栅栏、两格高墙仍可能卡住，只是不会再把假人塞进墙里。

安全落点（`findSafeSpot` / `canStandAt`）：

- 候选顺序：正后方 2 格 → 左右斜后方 → 后方 3 格 → 左右两侧 → 目标脚下
- 每个候选点从 `y+2` 向下扫到 `y-2`
- 判定：`level.noCollision(doll, box)` 为真、脚下方块 `blocksMotion()`、脚部和头部方块不是液体
- 全部失败时退回目标坐标；宁可和玩家重叠，也不塞进石头/岩浆

卡住判定（2026-12-14 修正）：

- 只看**水平**位移：`(dx²+dz²) < 1e-4` 才算没动。之前用三维距离，顶着墙原地跳时 Y 一直在变，40 tick 永远攒不满，表现就是“一直跳、不传送”。
- 连续 40 tick 没有水平位移 -> 传送到目标身后安全落点。

本体跟随（2026-12-14 新增）：

- 被附身的假人实体就是玩家留在原地的本体雕像，默认被 `tickPossessions` 每 tick 钉回原位、清零速度、关重力。
- 现在如果这个假人 `follow` 且跟随目标就是占据它的玩家，`tickPossessions` 会跳过冻结、把实时位置写回 `state.body*`，由 `tickFollowing` 驱动它走过来。
- 命令就是 `/doll <本体对应的假人名> follow <你的游戏名>`；关掉跟随会恢复原来的冻结行为。

### 5.5 玩偶比例（toy）

命令：

```text
/doll <假人名> toy
/doll <假人名> toy on
/doll <假人名> toy off
```

当前实现是**纯客户端模型缩放**，不改碰撞箱、不改变实体尺寸：

- `ToyRenderEvents` 采用**锁存**：只在开/关状态变化时改一次 `PlayerModel` 部位缩放，关掉时按保存的原始值还原。
  - 不再依赖 `RenderPlayerEvent.Post` 每帧还原。
  - 只改缩放、不改部位坐标：`PlayerModel.setupAnim` 每帧会 `copyFrom` 把帽/外套/袖子按源部位重写成一样的值，改坐标会被覆盖。
- 当前参数：
  - 头/帽：`1.5x`
  - 躯干宽度：`0.72x`，厚度 `0.72x`
  - 躯干高度：`0.85x`
  - 手臂/腿横向：`0.78x`，高度不变
- `ToyStatePayload` 同时下发 UUID 列表和名字列表：
  - 假人雕像会变成玩偶比例
  - 附身时按 F5 看自己，也会是玩偶比例
  - 客户端 UUID 对不上时按 `game_profile` 名 / 显示名兜底
  - 其他装了同版本附属的客户端也能看到
- 状态保存在 `DollData.toy`，跨重启保留。
- 诊断日志：收到状态打 `[SDP] toy state received: N ids, M names`，真正套用时打 `[SDP] toy proportions on <名字>`。如果只看到前者、没有后者，说明 UUID/名字都没匹配上。

> 这一块第一版实测“完全没生效”，已改成锁存实现并加名字兜底与日志；仍需按第 11 节复测。

### 5.6 皮肤与聊天头像

- `/player <假人名> skin <本地 PNG 路径> [classic|slim]`：
  - 支持 64x64 / 64x32 PNG
  - 默认 slim
  - 保存到 `DollData.skinPng` / `skinSlim`
  - 通过 `DollSkinPayload` 广播，联机客户端可看到
- `/doll spawn` 会优先查 Mojang 皮肤；`MojangSkinFetcher` 异步拉取并广播。
- `ClientAppearance` 维护“当前身体 / 本体雕像”的皮肤来源：
  - 附身中的玩家 UUID → 假人 UUID 的皮肤
  - 本体雕像 UUID → 玩家 UUID 的皮肤
- `SkinMixin` 改 `AbstractClientPlayer.getSkin`；`PlayerInfoSkinMixin` 改 `PlayerInfo.getSkin`，让聊天/列表也能按当前身体取皮。
- 2026-12-13 最后修改：`DollNetwork.handleAppearance` 从网络线程直接调用改为 `context.enqueueWork(...)`，避免 `ClientAppearance` 的 `HashMap` 在渲染线程和网络线程并发读写，导致外观/皮肤映射偶发不生效。
- **聊天头像按用户要求暂停处理**：
  - `HeadDataMixin`
  - `ChatHeadsRenderMixin`
  - `ChatHeadsCompat`
  - `SdpHeadSkin`

  这些文件不要在没有新需求时继续改。README 里关于 Chat Heads 的描述是历史说明，不代表这一项已经被验收。

---

## 6. 指令速查

### `/player` 部分

| 指令 | 说明 |
| --- | --- |
| `/player <名字> spawn [at x y z] [facing ...] [in ...] [gamemode ...]` | 生成基础模组假人，稍后会被收编 |
| `/player <名字> kill` | 杀死假人（不会杀本体） |
| `/player <名字> action <jump/use/attack/swapHands/drop> ...` | 让假人做动作 |
| `/player <名字> sneak/unsneak/sprint/unsprint ...` | 潜行/疾跑 |
| `/player <名字> mount/dismount` | 骑乘/离开载具 |
| `/player <名字> look at x y z` | 看向坐标 |
| `/player <名字> look direction ...` | 看向方向 |
| `/player <名字> turn ...` | 转动 |
| `/player <名字> dropStack [all]` | 丢物品 |
| `/player <名字> move ...` | 移动 |
| `/player <名字> hotbar <0-8>` | 切快捷栏 |
| `/player <名字> shadow` | 生成影子复制体 |
| `/player <名字> stop` | 停止当前动作 |
| `/player <名字> skin <PNG路径> [classic/slim]` | 本地皮肤，联机同步 |
| `/player help` | 帮助 |

### `/doll` 部分

| 指令 | 说明 |
| --- | --- |
| `/doll help` | 帮助 |
| `/doll spawn <名字> [at x y z]` | 生成持久假人 |
| `/doll list` | 列表 + 点击切换 |
| `/doll switch <名字>` | 直接切换身体 |
| `/doll rename <旧名> <新名>` | 改显示名 |
| `/doll status [名字]` | 状态 |
| `/doll <假人名> follow <玩家名/被操控假人名>` | 跟随 |
| `/doll <假人名> follow off` | 停止跟随 |
| `/doll <假人名> toy [on/off]` | 玩偶比例 |
| `/doll remove <名字>` | 删除 |
| `/doll permit <玩家>` / `/doll unpermit <玩家>` | 授权 |
| `/doll return` | 强制回本体 |
| `/kick <名字>` | 删除假人，单人可用 |

权限：`canControl` = OP（权限等级 2）或假人 owner 或 `authorized` 玩家；公共假人没有 owner 时只有 OP 能操作。

---

## 7. 代码结构

### 7.1 服务端核心

| 文件 | 职责 |
| --- | --- |
| `SiliconeDollsPlus.java` | `@Mod` 入口；注册网络；客户端初始化 |
| `DollEvents.java` | 注册命令、服务器启动/停止、ServerTick、登录/登出、重生、死亡、设置重生点、交互、名字事件 |
| `DollManager.java` | 全部核心状态：`DOLLS`、`POSSESSIONS`、`SERVER_NAMES`、`LAST_COMMAND_BODY`、`BODY_DOWN`、附身/退出/恢复、跟随、死亡、皮肤广播、HUD 状态 |
| `DollData.java` | 单个假人的 NBT 数据：UUID、内部名、显示名、档案、owner、authorized、生成点、重生点、背包、皮肤、`follow`、`followTarget`、`toy` |
| `DollSaveData.java` | 世界存档 `data/silicone_dolls_plus.dat` 的 SavedData |
| `DollPossessionData.java` | 跨退出/重启保存的附身快照（玩家位置、本体位置、`bodyDown`） |
| `DollCommands.java` | `/doll` 命令树、`/player` 下的 `skin` 和 `help` 附加命令、帮助文本 |
| `PlusRules.java` | `/rg fakePlayerDieKick`、`/rg dollPossessPermission` |
| `MojangSkinFetcher.java` | Mojang 档案/皮肤异步查询 |

### 7.2 网络

| 文件 | 方向/用途 |
| --- | --- |
| `network/DollNetwork.java` | 注册 payload；协议版本 `3`；分发 handler；广播/发送 |
| `network/AppearancePayload.java` | 显示名 + 皮肤来源 + chatSkin 标记 |
| `network/BodyStatePayload.java` | 本体 HUD 数据（名字、是否附身、血量、最大血量、饱食、模式、维度、坐标） |
| `network/BodyDeathPayload.java` | 本体死亡非强制提示 |
| `network/BodyRespawnPayload.java` | 客户端 `B/N` 选择 |
| `network/RespawnAtDollPayload.java` | 死亡界面“复活在假人身上” |
| `network/SwitchBodyPayload.java` | 客户端切换身体请求 |
| `network/SnapPayload.java` | 位置/朝向同步，避免切换时插值走动 |
| `network/DollSkinPayload.java` | 假人本地皮肤 PNG + slim 标记 |
| `network/ToyStatePayload.java` | 玩偶比例 UUID 列表（当前也包含操控者 UUID） |

### 7.3 客户端

| 文件 | 职责 |
| --- | --- |
| `client/ClientSetup.java` | 键位、HUD 渲染、潜行抬头名牌 |
| `client/ClientBodyState.java` | 本体 HUD 状态、`bodyDown` |
| `client/ClientAppearance.java` | 显示名、皮肤来源、动态皮肤纹理、`PlayerInfo` 皮肤解析 |
| `client/ClientEvents.java` | 名字事件、客户端 tick、HUD、登出清理 toy 状态 |
| `client/ClientPayloadHandler.java` | 各 payload 的客户端处理入口 |
| `client/ClientToyState.java` | 玩偶 UUID 集合；`volatile Set`，网络线程整体替换、渲染线程只读 |
| `client/ToyRenderEvents.java` | `RenderPlayerEvent.Pre/Post` 改/还原 `PlayerModel` 部位 |
| `client/ChatHeadsCompat.java` / `SdpHeadSkin.java` | 聊天头像兼容；按用户要求暂停 |
| `mixin/SkinMixin.java` | `AbstractClientPlayer.getSkin` 按 appearance 解析 |
| `mixin/PlayerInfoSkinMixin.java` | `PlayerInfo.getSkin` 按 appearance 解析 |

### 7.4 其他 mixin

- `FakePlayerMixin`：拦截假人死亡/`kill`，转给 `DollManager`。
- `KillCommandMixin`：本体雕像 `/kill` 时使用玩家名字反馈。
- `KickCommandMixin`：`/kick` 假人时走删除逻辑。
- `CommandSourceStackMixin`：指令反馈名按当前身体显示。
- `GameModeCommandMixin`：`/gamemode` 反馈名/模式处理。
- `MobTargetMixin`：避免生物把本体雕像/假人误认成目标（历史修复）。
- `HeadDataMixin` / `ChatHeadsRenderMixin`：聊天头像，暂停。

---

## 8. 数据、协议与持久化

### 8.1 `DollData` 字段

```text
uuid
internalName
displayName
profile
owner
authorized
spawnDim / spawnX / spawnY / spawnZ / spawnYaw / spawnPitch
respawnDim / respawnX / respawnY / respawnZ / respawnYaw
playerTag
skinPng / skinSlim
persistent
follow
followTarget
toy
```

- 旧存档只有 `follow` 布尔值，没有 `follow_target`：加载时如果 `follow=true` 且没有目标，自动迁移为 `followTarget = owner`。
- 旧存档没有 `toy`：默认 `false`。
- 当前 `新的世界` 存档的 4 个假人就是旧格式，读取后 follow/toy 都是默认值。

### 8.2 存档位置

```text
<world>\data\silicone_dolls_plus.dat
```

当前测试存档：

```text
D:\Program Files\HMCL\.minecraft\versions\1.21.1-NeoForge\saves\新的世界\data\silicone_dolls_plus.dat
```

### 8.3 网络协议

- `DollNetwork.registerPayloads`：`event.registrar("3")`
- 协议 4 新增 `silicone_dolls_plus:toy_state`
- 服务端和所有客户端必须同版本 jar
- 旧协议 2 客户端加入会被拒绝/不兼容；联机前先让朋友换 jar

---

## 9. 构建、打包、安装

### 9.1 当前实际验证过的命令

工作目录：

```powershell
C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat
```

生成源码列表（绝对路径 + 正斜杠 + UTF-8 无 BOM）：

```powershell
$proj='C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\SiliconeDollsPlus'
$build='C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\build'
$files=Get-ChildItem "$proj\src\main\java" -Recurse -Filter *.java |
    ForEach-Object { $_.FullName.Replace('\','/') }
Set-Content -Path "$build\sources.txt" -Value $files -Encoding utf8NoBOM
```

编译：

```powershell
Remove-Item "$build\classes\*" -Recurse -Force -ErrorAction SilentlyContinue

& 'C:\Program Files\Java\jdk21\bin\javac.exe' `
  --release 21 -proc:none -encoding UTF-8 `
  -cp 'C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\mc_compile.jar;C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\libs\*' `
  -d "$build\classes" `
  "@$build\sources.txt"
```

正常结果：退出码 0，最多有 `DollManager.java` 的 deprecated API 提示，不是错误。

复制资源并打包：

```powershell
Copy-Item "$proj\src\main\resources\*" "$build\classes" -Recurse -Force

& 'C:\Program Files\Java\jdk21\bin\jar.exe' `
  --create `
  --file "$build\SiliconeDollsPlus-neoforge-1.21.1-1.0.0.jar" `
  -C "$build\classes" .
```

安装：

```powershell
Copy-Item -LiteralPath "$build\SiliconeDollsPlus-neoforge-1.21.1-1.0.0.jar" `
  -Destination 'D:\Program Files\HMCL\.minecraft\versions\1.21.1-NeoForge\mods\SiliconeDollsPlus-neoforge-1.21.1-1.0.0.jar' `
  -Force
```

源码包：

```powershell
Compress-Archive -Path "$proj\*" `
  -DestinationPath "$build\SiliconeDollsPlus-source.zip" `
  -CompressionLevel Optimal -Force
```

### 9.2 `build.ps1`（2026-12-14 已修好）

原脚本有两个坑，现在都改掉了：

1. classpath 只有 `..\libs\*`，缺 `..\mc_compile.jar`，`net.minecraft.*` 全找不到，报几百个 “package does not exist”。
2. `param()` 块里有中文注释，而 Windows PowerShell 5.1 会把无 BOM 的 UTF-8 当 ANSI 读，导致参数默认值整个失效，classpath 第一项变成项目根目录。

当前脚本已经是纯 ASCII，classpath 为 `..\mc_compile.jar;..\libs\*`，默认输出到 `..\build`：

```powershell
cd C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\SiliconeDollsPlus
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
```

注意：

- `build.ps1` 会先删掉整个输出目录，`..\build` 里不要放别的东西（源码包会被一起删）。
- 脚本只负责产出 jar，复制进 `mods` 仍是单独一步。

---

## 10. 最近改动时间线

| 时间 | 改动 |
| --- | --- |
| 2026-12-13 21:55 前 | 本体 HUD、help、旧“跟随主人”逻辑、皮肤、死亡/切换等基础功能 |
| 21:55 | 打包过一版 106,121 字节 jar，安装到 mods |
| 22:00–22:03 | 新增 `ToyStatePayload`、`ClientToyState`、`toy` 命令、`ToyRenderEvents`；协议升 2（后续又升 3） |
| 22:04–22:05 | 新 `/doll <假人> follow <目标>` 语法；toy 控制器同步；编译打包 113,012 字节 |
| 22:07 | 跟随卡住传送；`FOLLOW_LAST_POS` / `FOLLOW_STUCK` |
| 22:10–22:11 | `ClientToyState` 改 volatile 集；`handleAppearance` 改 `enqueueWork`；删除假人时广播 toy 状态 |
| 22:16 | 玩偶比例改成“头大 + 躯干缩短 + 手臂下移”；打包 113,621 字节并安装 |
| 22:17 | README 文字更新（未重新打 jar，文档不影响 jar） |
| 2026-12-14 17:59 | 修好 `build.ps1`（classpath + 编码），构建 113,630 字节并覆盖安装 |
| 2026-12-14 18:00 | 补 `HANDOVER.md`、`HANDOVER_EN.md`、`README_EN.md`、`CHANGELOG.md`、`.gitignore` |
| 2026-12-14 18:40 | 跟随传送改安全落点（`findSafeSpot` / `canStandAt`）；补 `LICENSE`（LGPL-3.0） |
| 2026-12-14 18:40 后 | toy 实测无效 -> 改锁存 + 名字兜底 + 诊断日志（协议 4）；卡住判定改水平距离；附身时允许本体跟随 |

---

## 11. 验收/测试清单

### 11.1 单人

- [ ] 完全重启后 `/doll help` 能看到 follow/toy
- [ ] `/doll spawn TestDoll` 生成，`/doll list` 显示
- [ ] `V` 附身：本体雕像出现，背包/血量/模式独立
- [ ] F5 第三人称：本体雕像和当前身体的比例正常
- [ ] `/doll TestDoll toy`：
  - [ ] 假人雕像头变大、躯干变短、脚不悬空
  - [ ] 附身时 F5 看自己也是 toy
  - [ ] `toy off` 能恢复
- [ ] `/doll TestDoll follow <你的名字>`：
  - [ ] 假人跟在后面，距离近时停下
  - [ ] 撞墙 2 秒后会传送到身后
  - [ ] 跨维度/超过 30 格能传送
- [ ] `/doll TestDoll follow off` 停止
- [ ] `/doll switch` 在假人之间直接切换
- [ ] `/kick TestDoll` 删除，单人可用
- [ ] 本体雕像 `/kill`：本体回出生点，玩家仍在假人身上，右下角提示
- [ ] 本体提示时 `B` 回本体、`N` 留下
- [ ] 在假人身体里死亡：死亡界面出现，“复活在假人身上”按钮可用
- [ ] 假人死亡：有广播，回生成点，不退出游戏
- [ ] 退出重进：附身状态、本体位置、toy 状态恢复

### 11.2 皮肤/外观

- [ ] `/player TestDoll skin <本地 PNG>` 后，假人身体变皮
- [ ] 附身时看本体雕像：应显示玩家自己的皮肤，不是假人皮肤
- [ ] 切回本体：自己皮肤正常
- [ ] 联机另一客户端能看到假人皮肤
- [ ] 若仍不对，记录：假人 UUID、当前身体、皮肤来源、`latest.log` 中 `Registered doll skin` / `Failed to load doll skin`

### 11.3 联机

- [ ] 服务端和客户端 jar 都是 2026-12-14 18:40 版（协议 4）
- [ ] 朋友能看到 toy 比例
- [ ] 朋友能看到假人皮肤
- [ ] 假人 follow 朋友/朋友的假人
- [ ] 假人切换时不会把视角拉回旧位置

### 11.4 当前未验证项（必须明确）

- [ ] 最新 jar 是否能在游戏里正常加载（最后日志 2026-12-13 21:32，jar 2026-12-14 18:40 才安装）
- [ ] `ToyRenderEvents` 的实际观感、是否穿模、脚是否悬空
- [ ] follow 新语法 + 卡住传送的实际效果
- [ ] `handleAppearance` 改线程后，本体雕像皮肤是否真的修好
- [ ] `/player help` 是否真的挂载成功（历史日志 21:24 曾出现 `Cannot attach /player <name> skin: player command node not found`，之后有皮肤注册成功记录，说明 `ServerStartedEvent` 重试可能生效，但未在当前版本复测）

---

## 12. 已知问题与风险

| 优先级 | 问题 | 说明/建议 |
| --- | --- | --- |
| P0 | 最新 jar 未实测 | 先重启游戏；不要直接认为已验收 |
| P0 | 协议 4 不兼容旧客户端 | 服务端/所有客户端统一换 2026-12-14 18:40 版 |
| P1 | 玩偶比例第一版实测无效 | 已改锁存实现 + 名字兜底 + 日志；参数在 `ToyRenderEvents`：`HEAD_SCALE=1.5`、`BODY_WIDTH=0.72`、`BODY_HEIGHT=0.85`、`LIMB_WIDTH=0.78` |
| P1 | 本体雕像皮肤仍可能显示假人皮肤 | 已做 `handleAppearance` 主线程修复，但仍需实测；重点查 `ClientAppearance.appearanceSkin`、`SkinMixin`、`PlayerInfoSkinMixin` |
| P1 | `BestLtier` 不在当前存档 | 当前 `新的世界` 没有这个假人；皮肤问题需确认世界/存档 |
| P1 | 聊天头像仍是历史遗留 | 按用户要求暂停；不要改 `HeadDataMixin` / `ChatHeadsRenderMixin` / `ChatHeadsCompat` / `SdpHeadSkin` |
| P1 | follow 不是寻路 | 只做直线 + 碰撞跳 + 卡住传送；可能卡门/卡栅栏/传送到危险位置 |
| P2 | ~~`FOLLOW_STUCK` 传送可能把假人放进墙里~~ | 2026-12-14 已加 `findSafeSpot`：不卡墙、脚下有实体方块、不在液体里 |
| P2 | `toy` 只影响渲染 | 碰撞箱/视线/攻击判定仍是正常玩家尺寸；这是有意设计，若要做真实小体型需改 `Attributes.SCALE`/hitbox |
| P2 | ~~`build.ps1` classpath 不完整~~ | 2026-12-14 已修好，见 9.2 |
| P2 | `tickNewFakePlayers` 收编所有非 shadow FakePlayer | 若其他模组生成 FakePlayer，可能被误收编；后续可加白名单/来源标记 |
| P3 | ~~`ToyRenderEvents` 依赖 `Post` 恢复~~ | 2026-12-14 改成锁存，不再依赖 `Post` |
| P3 | ~~`DollNetwork.toyState` 把操控者 UUID 塞进 dolls 列表~~ | 仍复用同一列表，但额外带名字列表；语义可再拆 |

---

## 13. 下一步建议（按优先级）

1. **先做一次完整重启验收**，把第 11 节结果记录下来；不要在没有实测的情况下继续叠功能。
2. 根据截图调 `ToyRenderEvents` 的 4 个参数：头大小、躯干宽/高、下移量。
3. 复现并修“本体雕像皮肤”问题；如果 `BestLtier` 在另一个存档，先确认存档路径，再抓 `ClientAppearance` 的 source 映射日志。
4. 如果还要做跟随 AI，下一版建议：
   - 用 `level.clip` / `noCollision` 检查传送落点
   - 加两格高墙的跳跃/绕行
   - 加 `guard`（攻击附近怪物）前先做目标筛选和友军保护
5. 聊天头像按用户要求暂缓；等明确要求再接手。
6. `LICENSE` 已补 LGPL-3.0 正文；正式发布前再附 GPL-3.0 文本（LGPL 通过引用并入）。是否把版本号从 `1.0.0` 提到 `1.0.1` 也一起定。
7. 联机发布前把协议版本、jar 文件名、双方安装步骤写进发布说明。

---

## 14. 交接注意事项

- 源码根固定：`C:\Users\xna94\DoubaoWork\chats\2026-12-13\new-chat\SiliconeDollsPlus`
- 不要用 `new-chat-*` 目录当源码根。
- 不要把 `build\classes` 直接当成品发布；必须重新打包 jar。
- 安装 jar 后必须**完全退出游戏**再启动，HMCL 的“返回标题界面”不会重新加载 mod。
- 改动 `BodyStatePayload`、`ToyStatePayload`、`AppearancePayload` 等网络包时，记得升协议版本，并让所有联机客户端同步。
- 改 `DollData` 字段时同时补 `load` / `save`，并考虑旧存档默认值/迁移。
- 改 `DollManager` 附身流程时，重点回归：`enter` / `exit` / `onLogin` / `onLogout` / `restorePossession` / `onRespawn` / `bodyDown` / `handleBodyChoice`。
- 本体死亡是**非强制提示**，不要改回强制死亡窗口；用户明确拒绝过强制窗口。
- 皮肤/聊天头像涉及 Chat Heads 兼容，用户已明确“先不用修聊天头像”，不要主动改那几个 mixin。
- 当前 `README.md` / `README_EN.md` 是功能说明，不等于验收报告；以本文第 11、12 节为准。

---

## 15. 一句话交接

代码已经停在“可编译、已安装、等重启实测”的状态：follow 新语法、toy 玩偶比例、本体 HUD、死亡/切换/持久化都在源码里，`build.ps1` 也已修好；最需要接手的不是继续加功能，而是先把 2026-12-14 18:40 的 jar 进游戏跑完第 11 节，再决定 toy 比例和皮肤映射要不要继续调。
