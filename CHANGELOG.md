# 更新记录

## 未发布（2026-12-14，第二轮）

### 修复：toy 完全不生效

- `ToyRenderEvents` 改成“锁存”实现：只在开关状态变化时改一次模型，关掉时按键存的原始值还原，不再依赖 `RenderPlayerEvent.Post` 每帧还原
- 只改缩放，不改部位坐标——`PlayerModel.setupAnim` 每帧会把帽/外套/袖子按源部位 `copyFrom` 重写，改坐标会被覆盖
- 参数：头/帽 1.5，躯干宽 0.72、高 0.85，四肢横向 0.78
- `ToyStatePayload` 增加名字列表，客户端 UUID 对不上时按 `game_profile` 名和显示名兜底
- 协议 `3` -> `4`
- 加了日志：收到状态打 `[SDP] toy state received: N ids, M names`，真正套用时打 `[SDP] toy proportions on <名字>`

### 修复：卡墙一直跳、不传送

- 卡住判定从“三维距离”改成“水平距离”。原来原地跳时 Y 一直在变，`distanceToSqr` 永远大于阈值，40 tick 永远攒不满
- `findSafeSpot` 的落点搜索保留

### 新增：附身时让本体跟随

- `tickFollowing` 不再无条件拒绝“被附身的假人”：只要跟随目标就是占据它的那名玩家，就允许驱动
- `tickPossessions` 同步放行：本体处于跟随状态时不再每 tick 钉回原位、清零速度、关重力，位置实时写回 `state.body*`
- 关掉跟随后自动回到原来的冻结逻辑

### 工程

### 跟随

- 卡住/跨维度传送改为先找安全落点：
  - 候选顺序：正后方 2 格、左右斜后方、后方 3 格、两侧、目标脚下
  - 每个候选点上下扫 ±2 格
  - 要求 `noCollision`、脚下方块 `blocksMotion`、脚部和头部不在液体里
  - 全部失败时退回目标位置，宁可重叠也不塞进石头
- 落点搜索集中到 `findSafeSpot` / `canStandAt`，`FOLLOW_LAST_POS` 在传送后统一刷新

### 工程

- 补齐 `LICENSE`（LGPL-3.0 正文）
- 修复 `build.ps1`：
  - classpath 补上 `..\mc_compile.jar`，之前只有 `..\libs\*`，`net.minecraft.*` 全部找不到
  - `param()` 里的中文注释会让 Windows PowerShell 5.1 按 ANSI 读文件、丢掉参数默认值，改为纯 ASCII
  - 默认输出改到 `..\build`，和手工构建目录统一
  - 已在本地跑通，产出 `SiliconeDollsPlus-neoforge-1.21.1-1.0.0.jar`
- 新增 `HANDOVER.md` / `HANDOVER_EN.md`：功能清单、代码结构、构建命令、测试清单、已知问题
- 新增 `README_EN.md`、`CHANGELOG.md`、`.gitignore`

## 2026-12-13

### 玩偶比例

- 新增 `/doll <假人名> toy [on|off]`，状态存 `DollData.toy`
- 新增 `ToyStatePayload`、`ClientToyState`、`ToyRenderEvents`
- 头/帽放大、躯干缩短变窄、手臂下移，腿保持原高避免脚悬空
- 网络协议从 `2` 升到 `3`

### 跟随

- 跟随语法改为 `/doll <假人名> follow <玩家名或正在被操控的假人名>`，`follow off` 停止
- 旧 `/doll follow <名字> [on|off]` 移除
- `DollData.followTarget` 保存真实玩家 UUID；旧存档 `follow=true` 且无目标时迁移为 `owner`
- 新增卡住检测：连续 40 tick 没有位移就传送到目标身后

### 外观与皮肤

- `DollNetwork.handleAppearance` 改为 `context.enqueueWork(...)`，避免 `ClientAppearance` 在网络线程和渲染线程并发读写
- `ClientToyState` 改为 `volatile Set`，网络线程整体替换、渲染线程只读
- 删除假人时同步广播 toy 状态

### 更早

- 本体状态 HUD：血量 / 饱食 / 游戏模式，每 20 tick 刷新
- `/player help`、`/doll help` 共用帮助列表
- `/doll switch` 支持假人之间直接切换
- `/doll rename`、`/doll status`
- `/kick` 删除假人，支持单人模式
- 假人死亡广播、假人回生成点
- 本体死亡改为非强制提示：`B` 回本体、`N` 留在假人
- 本地皮肤 `/player <假人> skin <PNG> [classic|slim]`，联机同步
- 附身/退出/重启持久化，Carry 搬动本体雕像后位置跟随
- 玩家与假人独立背包、血量、饥饿、游戏模式、进度

## 待办

- 玩偶比例参数需实测微调
- 本体雕像皮肤映射需实测确认
- 正式发布前补 GPL-3.0 文本（LGPL-3.0 引用并入）
- 聊天头像功能暂停中