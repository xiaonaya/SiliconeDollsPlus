package dev.anvilcraft.rg.sdp;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import dev.anvilcraft.rg.sd.entity.FakeClientConnection;
import dev.anvilcraft.rg.sd.entity.FakePlayer;
import dev.anvilcraft.rg.sd.mixin.PlayerAccessor;
import dev.anvilcraft.rg.sd.util.IServerPlayerInjector;
import dev.anvilcraft.rg.sdp.network.AppearancePayload;
import dev.anvilcraft.rg.sdp.network.DollNetwork;
import dev.anvilcraft.rg.sdp.network.SnapPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundRotateHeadPacket;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class DollManager {
    /** 所有已知假人。key = 假人实体 UUID。 */
    public static final Map<UUID, DollData> DOLLS = new LinkedHashMap<>();
    /** 正在附身的玩家 -> 状态。 */
    public static final Map<UUID, Possession> POSSESSIONS = new HashMap<>();
    /** 服务端需要覆盖的显示名（头顶名字/聊天）。 */
    public static final Map<UUID, String> SERVER_NAMES = new HashMap<>();
    /** 玩家最近一次操控/操控过的假人内部名，给 /gamemode 等指令反馈用。 */
    public static final Map<UUID, String> LAST_COMMAND_BODY = new HashMap<>();
    private static final Map<UUID, Path> ADVANCEMENT_BACKUPS = new HashMap<>();
    private static final Set<UUID> REMOVING = new HashSet<>();
    /** 跟随卡住计时：假人贴着墙走不动超过一段时间就直接传送到目标身后。 */
    private static final Map<UUID, Integer> FOLLOW_STUCK = new HashMap<>();
    /** 上一次 tick 的位置，用位置差判断是否真的卡住，避免依赖 FakePlayer 的速度字段。 */
    private static final Map<UUID, Vec3> FOLLOW_LAST_POS = new HashMap<>();
    /** 在死亡界面点了“复活在假人身上”的玩家。 */
    public static final Set<UUID> RESPAWN_AT_DOLL = new HashSet<>();
    /** 本体（留在原地的身体雕像）已经死亡、正在出生点等待玩家选择。 */
    private static final Set<UUID> BODY_DOWN = new HashSet<>();
    /** 退出/重启时暂存、等下次登录恢复的附身状态。 */
    private static final Map<UUID, DollPossessionData> PENDING_POSSESSIONS = new HashMap<>();
    private static boolean SHUTTING_DOWN = false;

    private DollManager() {
    }

    // ------------------------------------------------------------------
    // 数据
    // ------------------------------------------------------------------

    public static DollData data(FakePlayer doll) {
        DollData data = DOLLS.get(doll.getUUID());
        if (data == null) {
            data = adopt(doll);
            DOLLS.put(doll.getUUID(), data);
            MinecraftServer server = doll.getServer();
            if (server != null) {
                DollSaveData save = DollSaveData.get(server);
                save.dolls.put(data.uuid, data);
                save.setDirty();
            }
        }
        return data;
    }

    private static DollData adopt(FakePlayer doll) {
        DollData data = new DollData();
        data.uuid = doll.getUUID();
        data.internalName = doll.getGameProfile().getName();
        data.displayName = data.internalName;
        data.profile = doll.getGameProfile();
        data.owner = null;
        data.persistent = true;
        ServerLevel level = doll.serverLevel();
        data.spawnDim = level.dimension();
        data.spawnX = doll.getX();
        data.spawnY = doll.getY();
        data.spawnZ = doll.getZ();
        data.spawnYaw = doll.getYRot();
        data.spawnPitch = doll.getXRot();
        return data;
    }

    public static String serverName(UUID uuid) {
        return SERVER_NAMES.get(uuid);
    }

    /** 指令反馈里显示的假人内部名；只有附身在假人身体里时才返回。 */
    public static String commandBodyName(ServerPlayer player) {
        if (!isPossessing(player)) return null;
        return LAST_COMMAND_BODY.get(player.getUUID());
    }

    public static boolean isPossessing(ServerPlayer player) {
        return POSSESSIONS.containsKey(player.getUUID());
    }

    public static boolean isPossessed(UUID dollId) {
        for (Possession possession : POSSESSIONS.values()) {
            if (possession.doll.equals(dollId)) return true;
        }
        return false;
    }

    /** 这个假人实体是不是某位玩家留在原地的“本体雕像”。 */
    public static boolean isBodyDoll(FakePlayer doll) {
        return possessionForDoll(doll.getUUID()) != null;
    }

    private static Possession possessionForDoll(UUID dollId) {
        for (Possession possession : POSSESSIONS.values()) {
            if (possession.doll.equals(dollId)) return possession;
        }
        return null;
    }

    /** 给 /kill 反馈用的本体名字。 */
    public static String bodyName(FakePlayer doll) {
        Possession state = possessionForDoll(doll.getUUID());
        if (state == null) return null;
        ServerPlayer player = findPlayer(state.player);
        return player == null ? null : player.getName().getString();
    }

    public static DollData dataForPlayer(ServerPlayer player) {
        Possession possession = POSSESSIONS.get(player.getUUID());
        if (possession == null) return null;
        return DOLLS.get(possession.doll);
    }

    /** 附身时留在原地的“本体雕像”；不在附身状态返回 null。 */
    public static FakePlayer bodyStatue(ServerPlayer player) {
        Possession possession = POSSESSIONS.get(player.getUUID());
        if (possession == null || player.getServer() == null) return null;
        return findFakePlayer(player.getServer(), possession.doll);
    }

    // ------------------------------------------------------------------
    // 附身 / 返回
    // ------------------------------------------------------------------

    public static void requestSwitch(ServerPlayer player, int entityId) {
        Entity entity = player.serverLevel().getEntity(entityId);
        Possession current = POSSESSIONS.get(player.getUUID());
        if (current != null) {
            if (entity != null && entity.getUUID().equals(current.doll)) {
                exit(player);
                return;
            }
            // 已经在假人身体里时，直接对着另一个假人按 V 就切换过去，不需要先回本体。
            if (!(entity instanceof FakePlayer next) || isPossessed(next.getUUID())) return;
            if (player.distanceToSqr(next) > 64.0) return;
            DollData data = data(next);
            if (!canPossess(player, data)) {
                player.sendSystemMessage(Component.translatable("sdp.msg.possess.no_perm"));
                return;
            }
            exit(player);
            enter(player, next, data);
            return;
        }
        if (!(entity instanceof FakePlayer doll)) return;
        if (isPossessed(doll.getUUID())) return;
        if (player.distanceToSqr(doll) > 64.0) return;
        DollData data = data(doll);
        if (!canPossess(player, data)) {
            player.sendSystemMessage(Component.translatable("sdp.msg.possess.no_perm"));
            return;
        }
        enter(player, doll, data);
    }

    /** 指令版切换：允许在假人身体里直接换到另一个假人，也允许从本体直接附身。 */
    public static boolean switchBody(ServerPlayer player, FakePlayer doll) {
        DollData data = data(doll);
        Possession current = POSSESSIONS.get(player.getUUID());
        if (!doll.isAlive()) {
            player.sendSystemMessage(Component.translatable("sdp.msg.possess.dead"));
            return false;
        }
        if (current != null && current.doll.equals(doll.getUUID())) {
            player.sendSystemMessage(Component.translatable("sdp.msg.possess.already_in", data.displayName));
            return false;
        }
        if (isPossessed(doll.getUUID())) {
            player.sendSystemMessage(Component.translatable("sdp.msg.possess.taken"));
            return false;
        }
        if (!canPossess(player, data)) {
            player.sendSystemMessage(Component.translatable("sdp.msg.possess.no_perm"));
            return false;
        }
        if (current != null) {
            exit(player);
        }
        enter(player, doll, data);
        return true;
    }

    /** 当前操控这个假人的玩家名；没人操控返回 null。 */
    public static String controllerName(UUID dollId) {
        Possession state = possessionForDoll(dollId);
        if (state == null) return null;
        ServerPlayer player = findPlayer(state.player);
        return player == null ? state.player.toString() : player.getName().getString();
    }

    /** 当前操控这个假人的玩家 UUID；没人操控返回 null。 */
    public static UUID controllerUUID(UUID dollId) {
        Possession state = possessionForDoll(dollId);
        return state == null ? null : state.player;
    }

    /** 改假人的显示名；内部名/档案名保持不变，避免破坏 /player 指令和存档键。 */
    public static void renameDoll(DollData data, String newName) {
        data.displayName = newName;
        DollSaveData save = null;
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            save = DollSaveData.get(server);
            save.setDirty();
        }
        Possession state = possessionForDoll(data.uuid);
        if (state != null) {
            ServerPlayer owner = findPlayer(state.player);
            if (owner != null) {
                SERVER_NAMES.put(owner.getUUID(), newName);
                owner.refreshDisplayName();
                refreshTabName(owner);
                DollNetwork.broadcastAppearance(List.of(
                        new AppearancePayload.Entry(owner.getUUID(), newName, data.uuid, true),
                        new AppearancePayload.Entry(data.uuid, owner.getName().getString(), owner.getUUID(), false)
                ));
            }
            return;
        }
        SERVER_NAMES.put(data.uuid, newName);
        FakePlayer doll = server == null ? null : findFakePlayer(server, data.uuid);
        if (doll != null) {
            doll.refreshDisplayName();
            refreshTabName(doll);
        }
        DollNetwork.broadcastAppearance(List.of(
                new AppearancePayload.Entry(data.uuid, newName, data.uuid, false)));
    }

    public static boolean canPossess(ServerPlayer player, DollData data) {
        if (player.hasPermissions(2)) return true;
        if ("all".equals(PlusRules.dollPossessPermission)) return true;
        if ("op".equals(PlusRules.dollPossessPermission)) return player.hasPermissions(2);
        if (data.owner == null) return true;
        return player.getUUID().equals(data.owner) || data.authorized.contains(player.getUUID());
    }

    private static void enter(ServerPlayer player, FakePlayer doll, DollData data) {
        Possession state = new Possession();
        state.player = player.getUUID();
        state.doll = doll.getUUID();
        state.bodyDim = player.level().dimension();
        state.bodyX = player.getX();
        state.bodyY = player.getY();
        state.bodyZ = player.getZ();
        state.bodyYaw = player.getYRot();
        state.bodyPitch = player.getXRot();
        state.bodyPose = player.getPose();
        state.bodyShift = player.isShiftKeyDown();
        state.bodySprint = player.isSprinting();

        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();
        float pyaw = player.getYRot();
        float ppitch = player.getXRot();
        ServerLevel playerLevel = player.serverLevel();

        double dx = doll.getX();
        double dy = doll.getY();
        double dz = doll.getZ();
        float dyaw = doll.getYRot();
        float dpitch = doll.getXRot();
        ServerLevel dollLevel = doll.serverLevel();

        Pose dollPose = doll.getPose();
        boolean dollShift = doll.isShiftKeyDown();
        boolean dollSprint = doll.isSprinting();

        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
        clearCarried(player);
        clearCarried(doll);
        swapInventories(player, doll);
        swapStats(player, doll);
        swapGameModes(player, doll);
        ((IServerPlayerInjector) doll).getActionPack().stopAll();

        POSSESSIONS.put(player.getUUID(), state);
        LAST_COMMAND_BODY.put(player.getUUID(), data.internalName);
        SERVER_NAMES.put(player.getUUID(), data.displayName);
        SERVER_NAMES.put(doll.getUUID(), player.getName().getString());
        player.refreshDisplayName();
        doll.refreshDisplayName();
        refreshTabName(player);
        refreshTabName(doll);
        // 不要让狗改认“雕像”的 UUID：狗的主人始终是玩家本人，
        // 这样它会跟着当前身体走，主人名也会显示当前身体的名字。
        // transferPetsToStatue(player, doll, state);

        // 附身时只带着假人自己的进度，避免玩家的旧进度在换位后弹 toast。
        swapAdvancementsOnEnter(player, doll);

        // 先把假人挪到玩家本体位置，再把玩家挪到假人身体位置。
        doll.teleportTo(playerLevel, px, py, pz, pyaw, ppitch);
        player.teleportTo(dollLevel, dx, dy, dz, dyaw, dpitch);
        player.setDeltaMovement(Vec3.ZERO);
        doll.setDeltaMovement(Vec3.ZERO);

        player.setPose(dollPose);
        player.setShiftKeyDown(dollShift);
        player.setSprinting(dollSprint);
        doll.setPose(state.bodyPose);
        doll.setShiftKeyDown(state.bodyShift);
        doll.setSprinting(state.bodySprint);

        // 本体雕像要允许玩家自己手动打死（会进入本体死亡选择），
        // 所以不能一直锁无敌；普通生物想打它也一样会触发本体死亡流程。
        doll.setInvulnerable(false);
        doll.setSilent(true);
        doll.setNoGravity(true);

        syncInventory(player);
        broadcastTeleport(doll);
        snapFor(doll);
        snapFor(player);
        DollNetwork.broadcastAppearance(List.of(
                new AppearancePayload.Entry(player.getUUID(), data.displayName, doll.getUUID(), true),
                new AppearancePayload.Entry(doll.getUUID(), player.getName().getString(), player.getUUID(), false)
        ));
        DollNetwork.sendState(player, data.displayName, true);
        DollNetwork.broadcastToyState();
    }

    public static void exit(ServerPlayer player) {
        Possession state = POSSESSIONS.remove(player.getUUID());
        if (state == null) {
            clearSavedPossession(player.getServer(), player.getUUID());
            return;
        }
        clearSavedPossession(player.getServer(), player.getUUID());
        BODY_DOWN.remove(player.getUUID());
        DollNetwork.sendBodyDown(player, false);
        restorePets(player, state);

        {
            FakePlayer doll = findFakePlayer(player.getServer(), state.doll);
            if (doll == null) {
                SERVER_NAMES.remove(player.getUUID());
                player.refreshDisplayName();
                refreshTabName(player);
                ServerLevel level = player.getServer() == null ? null : player.getServer().getLevel(state.bodyDim);
                if (level != null) {
                    player.teleportTo(level, state.bodyX, state.bodyY, state.bodyZ, state.bodyYaw, state.bodyPitch);
                    snapFor(player);
                }
                DollNetwork.sendState(player, player.getName().getString(), false);
                DollNetwork.broadcastToyState();
                return;
            }

            double px = player.getX();
            double py = player.getY();
            double pz = player.getZ();
            float pyaw = player.getYRot();
            float ppitch = player.getXRot();
            ServerLevel playerLevel = player.serverLevel();

            double dx = doll.getX();
            double dy = doll.getY();
            double dz = doll.getZ();
            float dyaw = doll.getYRot();
            float dpitch = doll.getXRot();
            ServerLevel dollLevel = doll.serverLevel();

            Pose dollBodyPose = player.getPose();
            boolean dollBodyShift = player.isShiftKeyDown();
            boolean dollBodySprint = player.isSprinting();

            if (player.containerMenu != player.inventoryMenu) {
                player.closeContainer();
            }
            clearCarried(player);
            clearCarried(doll);
            swapInventories(player, doll);
            swapStats(player, doll);
            swapGameModes(player, doll);

            SERVER_NAMES.remove(player.getUUID());
            DollData data = data(doll);
            SERVER_NAMES.put(doll.getUUID(), data.displayName);
            player.refreshDisplayName();
            doll.refreshDisplayName();
            refreshTabName(player);
            refreshTabName(doll);

            doll.teleportTo(playerLevel, px, py, pz, pyaw, ppitch);
            player.teleportTo(dollLevel, dx, dy, dz, dyaw, dpitch);
            player.setDeltaMovement(Vec3.ZERO);
            doll.setDeltaMovement(Vec3.ZERO);

            // 先回到本体位置，再恢复自己的进度，避免在假人位置触发位置类进度。
            swapAdvancementsOnExit(player, doll);

            player.setPose(state.bodyPose);
            player.setShiftKeyDown(state.bodyShift);
            player.setSprinting(state.bodySprint);
            doll.setPose(dollBodyPose);
            doll.setShiftKeyDown(dollBodyShift);
            doll.setSprinting(dollBodySprint);

            doll.setInvulnerable(false);
            doll.setSilent(false);
            doll.setNoGravity(false);

            syncInventory(player);
            broadcastTeleport(doll);
            snapFor(doll);
            snapFor(player);
            DollNetwork.broadcastAppearance(List.of(
                    new AppearancePayload.Entry(player.getUUID(), "", player.getUUID(), true),
                    new AppearancePayload.Entry(doll.getUUID(), data.displayName, doll.getUUID(), false)
            ));
            DollNetwork.sendState(player, player.getName().getString(), false);
            DollNetwork.broadcastToyState();
        }
    }

    public static void tickNames(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (DOLLS.containsKey(player.getUUID())) continue;
            if (POSSESSIONS.containsKey(player.getUUID())) continue;
            if (SERVER_NAMES.remove(player.getUUID()) == null) continue;
            player.refreshDisplayName();
            refreshTabName(player);
        }
    }

    /**
     * 原模组 /player 命令生成的假人不会经过 /doll，所以不会自动进存档。
     * 这里把服务器里出现、但还没登记的 FakePlayer 收编成持久假人，
     * 让它们和 /doll 生成的假人一样跨重启保留。
     */
    public static void tickNewFakePlayers(MinecraftServer server) {
        for (ServerPlayer player : new ArrayList<>(server.getPlayerList().getPlayers())) {
            if (!(player instanceof FakePlayer fake)) continue;
            if (fake.isShadow() || REMOVING.contains(fake.getUUID())) continue;
            DollData existing = DOLLS.get(fake.getUUID());
            if (existing != null) {
                if (existing.persistent) {
                    DollSaveData save = DollSaveData.get(server);
                    if (save.dolls.putIfAbsent(existing.uuid, existing) == null) {
                        save.setDirty();
                    }
                }
                continue;
            }
            DollData data = adopt(fake);
            if (data == null) continue;
            data.persistent = true;
            DOLLS.put(data.uuid, data);
            SERVER_NAMES.put(data.uuid, data.displayName);
            DollSaveData save = DollSaveData.get(server);
            save.dolls.put(data.uuid, data);
            save.setDirty();
            fake.refreshDisplayName();
            refreshTabName(fake);
            DollNetwork.broadcastAppearance(List.of(
                    new AppearancePayload.Entry(data.uuid, data.displayName, data.uuid, false)));
            loadMojangSkin(data);
        }
    }

    public static void tickPossessions(MinecraftServer server) {
        if (POSSESSIONS.isEmpty()) return;
        for (Possession state : POSSESSIONS.values()) {
            FakePlayer doll = findFakePlayer(server, state.doll);
            if (doll == null) continue;
            DollData info = data(doll);
            // 本体 HUD 需要持续刷新：血量/饥饿/模式可能被其它玩家、伤害或命令改变。
            if (server.getTickCount() % 20 == 0) {
                ServerPlayer owner = findPlayer(state.player);
                if (owner != null && info != null) {
                    DollNetwork.sendState(owner, info.displayName, true);
                }
            }
            // 让本体雕像跟随时，不能再把它钉在原位：交给 tickFollowing 驱动，
            // 这里只把新位置同步回 state.body*，退出时回到它脚下。
            // followTarget 可能写成玩家名（玩家 UUID）、也可能写成“我正在操控的这具假人名”，
            // 两种都算“本体跟着操控者走”。
            if (info != null && info.follow
                    && (info.followTarget == null
                    || info.followTarget.equals(state.player)
                    || info.followTarget.equals(state.doll))) {
                state.bodyDim = doll.level().dimension();
                state.bodyX = doll.getX();
                state.bodyY = doll.getY();
                state.bodyZ = doll.getZ();
                state.bodyYaw = doll.getYRot();
                state.bodyPitch = doll.getXRot();
                state.bodyPose = doll.getPose();
                state.bodyShift = doll.isShiftKeyDown();
                state.bodySprint = doll.isSprinting();
                // 之前冻结时关过重力，开始跟随要还回去，否则会飘着走。
                doll.setNoGravity(false);
                continue;
            }
            if (BODY_DOWN.contains(state.player)) {
                // 本体已经回出生点，不能再被“保持本体原位”的逻辑拉回死亡位置。
                double downDx = doll.getX() - state.bodyX;
                double downDy = doll.getY() - state.bodyY;
                double downDz = doll.getZ() - state.bodyZ;
                if (downDx * downDx + downDy * downDy + downDz * downDz > 0.01) {
                    state.bodyDim = doll.level().dimension();
                    state.bodyX = doll.getX();
                    state.bodyY = doll.getY();
                    state.bodyZ = doll.getZ();
                    state.bodyYaw = doll.getYRot();
                    state.bodyPitch = doll.getXRot();
                    state.bodyPose = doll.getPose();
                    state.bodyShift = doll.isShiftKeyDown();
                    state.bodySprint = doll.isSprinting();
                }
                doll.setDeltaMovement(Vec3.ZERO);
                doll.setNoGravity(true);
                if (doll.getHealth() <= 0.0F) {
                    doll.setHealth(doll.getMaxHealth());
                }
                continue;
            }
            double bodyDx = doll.getX() - state.bodyX;
            double bodyDy = doll.getY() - state.bodyY;
            double bodyDz = doll.getZ() - state.bodyZ;
            if (bodyDx * bodyDx + bodyDy * bodyDy + bodyDz * bodyDz > 0.01) {
                // Carry 之类的模组把本体雕像抱起来挪走后，不能每 tick 又按旧坐标拽回去。
                // 检测到明显位移就更新“本体位置”，让新的放置点生效。
                state.bodyDim = doll.level().dimension();
                state.bodyX = doll.getX();
                state.bodyY = doll.getY();
                state.bodyZ = doll.getZ();
                state.bodyYaw = doll.getYRot();
                state.bodyPitch = doll.getXRot();
                state.bodyPose = doll.getPose();
                state.bodyShift = doll.isShiftKeyDown();
                state.bodySprint = doll.isSprinting();
            } else {
                ServerLevel level = server.getLevel(state.bodyDim);
                if (level != null) {
                    doll.setPos(state.bodyX, state.bodyY, state.bodyZ);
                    doll.setYRot(state.bodyYaw);
                    doll.setXRot(state.bodyPitch);
                }
            }
            doll.setDeltaMovement(Vec3.ZERO);
            doll.setNoGravity(true);
            doll.setPose(state.bodyPose);
            doll.setShiftKeyDown(state.bodyShift);
            doll.setSprinting(state.bodySprint);
        }
    }

    /**
     * 最简单的跟随 AI：不接管寻路，只用基础模组的 PlayerActionPack 向前走并看向主人。
     * 距离太远或跨维度时隔 20 tick 直接传送到主人身后；被附身/主人不在线时停止。
     */
    public static void tickFollowing(MinecraftServer server) {
        if (DOLLS.isEmpty()) return;
        for (DollData data : DOLLS.values()) {
            if (!data.follow) {
                FOLLOW_STUCK.remove(data.uuid);
                FOLLOW_LAST_POS.remove(data.uuid);
                continue;
            }
            UUID targetId = data.followTarget != null ? data.followTarget : data.owner;
            if (targetId == null) continue;
            FakePlayer doll = findFakePlayer(server, data.uuid);
            if (doll == null || !doll.isAlive()) continue;
            // 目标可能写成玩家 UUID，也可能写成“我正在操控的假人”的 UUID：
            // 后者要翻译成真正在跑的那具身体（操控它的玩家），否则永远追不到人。
            Entity target = resolveFollowTarget(server, targetId);
            if (target == null || target == doll || target.isRemoved() || !target.isAlive()
                    || (target instanceof ServerPlayer sp && sp.isSpectator())) {
                stopFollowing(doll);
                continue;
            }
            Vec3 previousPos = FOLLOW_LAST_POS.put(data.uuid, doll.position());
            // 只看水平位移：顶着墙原地跳的时候 Y 一直在变，用完整距离判断会永远不算“卡住”。
            boolean stuck = previousPos != null
                    && square(previousPos.x - doll.getX()) + square(previousPos.z - doll.getZ()) < 1.0E-4D;
            Possession possessing = possessionForDoll(doll.getUUID());
            if (possessing != null && !target.getUUID().equals(possessing.player)) {
                // 被附身时这具假人就是玩家留下来的本体雕像，只有“本体跟随操控者”这一种情况允许动。
                stopFollowing(doll);
                continue;
            }
            Entity owner = target;
            if (!doll.level().dimension().equals(owner.level().dimension())) {
                stopFollowing(doll);
                if (server.getTickCount() % 20 == 0) teleportNearOwner(doll, owner);
                continue;
            }
            double distanceSq = doll.distanceToSqr(owner);
            if (distanceSq > 900.0) {
                stopFollowing(doll);
                if (server.getTickCount() % 20 == 0) teleportNearOwner(doll, owner);
                continue;
            }
            if (distanceSq <= 4.0) {
                stopFollowing(doll);
                if (doll instanceof IServerPlayerInjector injector) {
                    injector.getActionPack().lookAt(owner.position().add(0.0, owner.getEyeHeight() * 0.5, 0.0));
                }
                continue;
            }
            if (doll instanceof IServerPlayerInjector injector) {
                var pack = injector.getActionPack();
                pack.lookAt(owner.position().add(0.0, owner.getEyeHeight() * 0.5, 0.0));
                pack.setForward(1.0F);
                pack.setStrafing(0.0F);
                pack.setSprinting(distanceSq > 36.0);
                if (doll.horizontalCollision && doll.onGround()) {
                    doll.jumpFromGround();
                }
                // 直线走撞墙时 setForward 会一直顶着墙；超过 2 秒没有水平位移就传送到目标身后。
                int stuckTicks = stuck ? FOLLOW_STUCK.getOrDefault(data.uuid, 0) + 1 : 0;
                if (stuckTicks >= 40) {
                    FOLLOW_STUCK.remove(data.uuid);
                    teleportNearOwner(doll, owner);
                } else if (stuckTicks == 0) {
                    FOLLOW_STUCK.remove(data.uuid);
                } else {
                    FOLLOW_STUCK.put(data.uuid, stuckTicks);
                }
            }
        }
    }

    private static double square(double value) {
        return value * value;
    }

    private static void stopFollowing(FakePlayer doll) {
        if (doll instanceof IServerPlayerInjector injector) {
            injector.getActionPack().setForward(0.0F).setStrafing(0.0F).setSprinting(false);
        }
    }

    /**
     * 把假人放到目标身后。优先正后方，其次斜后方、左右侧、最后目标脚下；
     * 每个候选点上下扫几格，要求不卡墙、脚下有实体方块、不在液体里。
     * 实在找不到就退回目标位置，宁可重叠也不要塞进石头里。
     */
    private static void teleportNearOwner(FakePlayer doll, Entity owner) {
        ServerLevel level = owner.level() instanceof ServerLevel owned ? owned : doll.serverLevel();
        Vec3 spot = findSafeSpot(doll, owner, level);
        double x = spot.x;
        double y = spot.y;
        double z = spot.z;
        doll.teleportTo(level, x, y, z, owner.getYRot(), owner.getXRot());
        doll.setDeltaMovement(Vec3.ZERO);
        FOLLOW_LAST_POS.put(doll.getUUID(), doll.position());
        broadcastTeleport(doll);
        snapFor(doll);
    }

    /**
     * 把“跟随目标 UUID”翻译成真正会移动的实体：
     * 玩家 UUID 直接用玩家；假人 UUID 若正被操控，就用操控它的玩家（那才是会走的那具身体）；
     * 没人操控的假人就追那个假人实体本身。
     */
    private static Entity resolveFollowTarget(MinecraftServer server, UUID targetId) {
        ServerPlayer player = server.getPlayerList().getPlayer(targetId);
        if (player != null) return player;
        Possession state = null;
        for (Possession candidate : POSSESSIONS.values()) {
            if (candidate.doll.equals(targetId)) {
                state = candidate;
                break;
            }
        }
        if (state != null) {
            ServerPlayer controller = server.getPlayerList().getPlayer(state.player);
            if (controller != null) return controller;
        }
        return findFakePlayer(server, targetId);
    }

    private static Vec3 findSafeSpot(FakePlayer doll, Entity owner, ServerLevel level) {
        double radians = Math.toRadians(owner.getYRot());
        double sin = Math.sin(radians);
        double cos = Math.cos(radians);
        // {横向偏移, 前后偏移}；前后为负表示目标身后。
        double[][] offsets = {
                {0.0, -2.0}, {1.2, -2.0}, {-1.2, -2.0},
                {0.0, -3.0}, {2.0, -1.5}, {-2.0, -1.5},
                {2.0, 0.0}, {-2.0, 0.0}, {0.0, 0.0}
        };
        for (double[] offset : offsets) {
            double x = owner.getX() + sin * offset[1] + cos * offset[0];
            double z = owner.getZ() - cos * offset[1] + sin * offset[0];
            for (int dy = 2; dy >= -2; dy--) {
                double y = owner.getY() + dy;
                if (canStandAt(doll, level, x, y, z)) {
                    return new Vec3(x, y, z);
                }
            }
        }
        return owner.position();
    }

    private static boolean canStandAt(FakePlayer doll, ServerLevel level, double x, double y, double z) {
        var box = doll.getDimensions(doll.getPose()).makeBoundingBox(x, y, z);
        if (!level.noCollision(doll, box)) return false;
        BlockPos feet = BlockPos.containing(x, y, z);
        BlockPos below = feet.below();
        if (!level.getBlockState(below).blocksMotion()) return false;
        return level.getBlockState(feet).getFluidState().isEmpty()
                && level.getBlockState(feet.above()).getFluidState().isEmpty();
    }

    public static void forceExitForDoll(UUID dollId) {        for (Map.Entry<UUID, Possession> entry : new ArrayList<>(POSSESSIONS.entrySet())) {
            if (entry.getValue().doll.equals(dollId)) {
                ServerPlayer player = findPlayer(entry.getKey());
                if (player != null) {
                    exit(player);
                } else {
                    POSSESSIONS.remove(entry.getKey());
                }
                return;
            }
        }
    }

    // ------------------------------------------------------------------
    // 背包 / 状态交换
    // ------------------------------------------------------------------

    private static void clearCarried(Player player) {
        ItemStack carried = player.containerMenu.getCarried();
        if (!carried.isEmpty()) {
            player.getInventory().placeItemBackInInventory(carried);
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
    }

    private static void swapInventories(Player a, Player b) {
        Inventory ia = a.getInventory();
        Inventory ib = b.getInventory();
        List<ItemStack> aItems = copy(ia.items);
        List<ItemStack> aArmor = copy(ia.armor);
        List<ItemStack> aOffhand = copy(ia.offhand);
        int aSelected = ia.selected;

        apply(ia.items, copy(ib.items));
        apply(ia.armor, copy(ib.armor));
        apply(ia.offhand, copy(ib.offhand));
        ia.selected = ib.selected;

        apply(ib.items, aItems);
        apply(ib.armor, aArmor);
        apply(ib.offhand, aOffhand);
        ib.selected = aSelected;
    }

    private static List<ItemStack> copy(NonNullList<ItemStack> list) {
        List<ItemStack> result = new ArrayList<>(list.size());
        for (ItemStack stack : list) {
            result.add(stack.copy());
        }
        return result;
    }

    private static void apply(NonNullList<ItemStack> list, List<ItemStack> source) {
        for (int i = 0; i < list.size(); i++) {
            list.set(i, i < source.size() ? source.get(i) : ItemStack.EMPTY);
        }
    }

    private static void swapStats(Player a, Player b) {
        float aHealth = a.getHealth();
        int aFood = a.getFoodData().getFoodLevel();
        float aSaturation = a.getFoodData().getSaturationLevel();
        float aExhaustion = a.getFoodData().getExhaustionLevel();
        float aAbsorption = a.getAbsorptionAmount();

        a.setHealth(b.getHealth());
        setFood(a.getFoodData(), b.getFoodData());
        a.setAbsorptionAmount(b.getAbsorptionAmount());

        b.setHealth(aHealth);
        b.getFoodData().setFoodLevel(aFood);
        b.getFoodData().setSaturation(aSaturation);
        b.getFoodData().setExhaustion(aExhaustion);
        b.setAbsorptionAmount(aAbsorption);
    }

    private static void setFood(FoodData target, FoodData source) {
        target.setFoodLevel(source.getFoodLevel());
        target.setSaturation(source.getSaturationLevel());
        target.setExhaustion(source.getExhaustionLevel());
    }

    private static void swapGameModes(ServerPlayer player, FakePlayer doll) {
        GameType playerType = player.gameMode.getGameModeForPlayer();
        GameType dollType = doll.gameMode.getGameModeForPlayer();
        player.setGameMode(dollType);
        doll.setGameMode(playerType);
    }

    /**
     * 附身时把玩家的宠物暂时登记到“本体雕像”的 UUID 上。
     * 这样狗不会把不同 ID 的假人身体当成主人，也不会去攻击留在原地的本体雕像。
     * 退出时再改回玩家 UUID。
     */
    private static void transferPetsToStatue(ServerPlayer player, FakePlayer doll, Possession state) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof TamableAnimal pet && pet.isTame()
                        && player.getUUID().equals(pet.getOwnerUUID())) {
                    pet.setOwnerUUID(doll.getUUID());
                    pet.setTarget(null);
                    state.transferredPets.add(pet.getUUID());
                }
            }
        }
    }

    private static void restorePets(ServerPlayer player, Possession state) {
        if (state.transferredPets.isEmpty()) return;
        MinecraftServer server = player.getServer();
        if (server == null) {
            state.transferredPets.clear();
            return;
        }
        for (UUID petId : new ArrayList<>(state.transferredPets)) {
            TamableAnimal pet = findTamable(server, petId);
            if (pet != null && state.doll.equals(pet.getOwnerUUID())) {
                pet.setOwnerUUID(player.getUUID());
            }
        }
        state.transferredPets.clear();
    }

    private static TamableAnimal findTamable(MinecraftServer server, UUID uuid) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity.getUUID().equals(uuid) && entity instanceof TamableAnimal pet) {
                    return pet;
                }
            }
        }
        return null;
    }

    /** 让客户端重新读取 Tab 列表显示名（内部会走 TabListNameFormat）。 */
    public static void refreshTabName(ServerPlayer player) {
        try {
            Field field = ServerPlayer.class.getDeclaredField("hasTabListName");
            field.setAccessible(true);
            field.setBoolean(player, false);
        } catch (Exception ignored) {
        }
        MinecraftServer server = player.getServer();
        if (server != null) {
            server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
                    ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME, player));
        }
    }

    /** 把实体当前位置硬同步给同维度其他真实玩家，消除附身换位的走动插值。 */
    public static void snapFor(ServerPlayer entity) {
        MinecraftServer server = entity.getServer();
        if (server == null) return;
        SnapPayload payload = new SnapPayload(entity.getId(), entity.getX(), entity.getY(), entity.getZ(),
                entity.getYRot(), entity.getXRot());
        for (ServerPlayer observer : server.getPlayerList().getPlayers()) {
            if (observer == entity || observer instanceof FakePlayer) continue;
            if (observer.serverLevel() != entity.serverLevel()) continue;
            PacketDistributor.sendToPlayer(observer, payload);
        }
    }

    private static void swapAdvancementsOnEnter(ServerPlayer player, FakePlayer doll) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        try {
            Path dir = server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR);
            Files.createDirectories(dir);
            Path playerFile = dir.resolve(player.getUUID() + ".json");
            Path dollFile = dir.resolve(doll.getUUID() + ".json");
            Path backup = dir.resolve(player.getUUID() + ".sdp_backup");

            player.getAdvancements().save();
            Files.copy(playerFile, backup, StandardCopyOption.REPLACE_EXISTING);
            if (Files.exists(dollFile)) {
                Files.copy(dollFile, playerFile, StandardCopyOption.REPLACE_EXISTING);
            } else {
                Files.writeString(playerFile, "{}", StandardCharsets.UTF_8);
            }
            player.getAdvancements().reload(server.getAdvancements());
            ADVANCEMENT_BACKUPS.put(player.getUUID(), backup);
        } catch (Exception e) {
            SiliconeDollsPlus.LOGGER.warn("无法切换假人进度（进入）", e);
        }
    }

    private static void swapAdvancementsOnExit(ServerPlayer player, FakePlayer doll) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        Path backup = ADVANCEMENT_BACKUPS.remove(player.getUUID());
        if (backup == null) return;
        try {
            Path dir = server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR);
            Path playerFile = dir.resolve(player.getUUID() + ".json");
            Path dollFile = dir.resolve(doll.getUUID() + ".json");

            player.getAdvancements().save();
            Files.copy(playerFile, dollFile, StandardCopyOption.REPLACE_EXISTING);
            Files.copy(backup, playerFile, StandardCopyOption.REPLACE_EXISTING);
            Files.deleteIfExists(backup);
            doll.getAdvancements().reload(server.getAdvancements());
            player.getAdvancements().reload(server.getAdvancements());
        } catch (Exception e) {
            SiliconeDollsPlus.LOGGER.warn("无法切换假人进度（退出）", e);
        }
    }

    private static void resetDollAdvancements(MinecraftServer server, FakePlayer doll) {
        try {
            Path dir = server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR);
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(doll.getUUID() + ".json"), "{}", StandardCharsets.UTF_8);
            doll.getAdvancements().reload(server.getAdvancements());
        } catch (Exception e) {
            SiliconeDollsPlus.LOGGER.warn("无法清空新假人的进度", e);
        }
    }

    public static void syncInventory(ServerPlayer player) {
        player.inventoryMenu.broadcastChanges();
        player.connection.send(new ClientboundSetCarriedItemPacket(player.getInventory().selected));
    }

    // ------------------------------------------------------------------
    // 死亡
    // ------------------------------------------------------------------

    /** 假人实体本身死亡（未被附身时）。返回 true 表示已接管，取消原版 die。 */
    public static boolean handleDollDeath(FakePlayer doll, net.minecraft.world.damagesource.DamageSource source) {
        if (SHUTTING_DOWN) return false;
        if (REMOVING.contains(doll.getUUID())) return false;
        // 先判断本体雕像，再判断 shadow；本体雕像即使是 shadow 也必须走本体死亡。
        if (isBodyDoll(doll)) {
            killBody(doll);
            return true;
        }
        if (doll.isShadow()) return false;
        if (PlusRules.fakePlayerDieKick) return false;
        forceExitForDoll(doll.getUUID());
        DollData data = data(doll);
        boolean selfKill = source != null
                && source.getEntity() instanceof ServerPlayer attacker
                && data.owner != null
                && data.owner.equals(attacker.getUUID());
        // 假人也不该“死了却没人知道”：取消原版 die 后手动补一条死亡广播。
        broadcastDollDeath(doll);
        respawnDoll(doll, data, doll.level().dimension(), doll.position(), !selfKill);
        return true;
    }

    /**
     * 假人被 /kill、kill 命令或直接调用 kill() 时接管：不广播死亡、不退出游戏，回生成点。
     * 返回 true 表示取消原版 kill。
     */
    public static boolean handleDollKill(FakePlayer doll, Component reason) {
        if (SHUTTING_DOWN) return false;
        if (REMOVING.contains(doll.getUUID())) return false;
        if (isBodyDoll(doll)) {
            killBody(doll);
            return true;
        }
        if (doll.isShadow()) return false;
        if (PlusRules.fakePlayerDieKick) return false;
        forceExitForDoll(doll.getUUID());
        DollData data = data(doll);
        broadcastDollDeath(doll);
        respawnDoll(doll, data, doll.level().dimension(), doll.position(), false);
        return true;
    }

    /**
     * /kill 或攻击命中“本体雕像”时调用。
     * 本体不会真的把玩家打死：它自动回到出生点，玩家继续留在假人身体里，
     * 客户端只弹一个小提示，玩家可以稍后选择回到本体或继续留在假人身上。
     */
    public static String killBody(FakePlayer doll) {
        Possession state = possessionForDoll(doll.getUUID());
        if (state == null) return null;
        ServerPlayer player = findPlayer(state.player);
        if (player == null) return null;
        String name = player.getName().getString();
        bodyDown(player, doll);
        return name;
    }

    /** 本体被打死：把本体雕像送回出生点，假人/玩家保持原样，并发非强制提示。 */
    private static void bodyDown(ServerPlayer player, FakePlayer doll) {
        if (!BODY_DOWN.add(player.getUUID())) return;
        SiliconeDollsPlus.LOGGER.info("Body down for {}", player.getName().getString());

        // 本体回到玩家自己的重生点；没有重生点就用世界出生点。
        MinecraftServer server = player.getServer();
        if (server != null) {
            ResourceKey<Level> dimension = player.getRespawnDimension();
            ServerLevel target = dimension == null ? null : server.getLevel(dimension);
            if (target == null) target = server.overworld();
            BlockPos respawn = player.getRespawnPosition();
            float yaw;
            if (respawn != null) {
                yaw = player.getRespawnAngle();
            } else {
                respawn = target.getSharedSpawnPos();
                yaw = target.getSharedSpawnAngle();
            }
            doll.teleportTo(target, respawn.getX() + 0.5, respawn.getY(),
                    respawn.getZ() + 0.5, yaw, 0.0F);
            doll.setDeltaMovement(Vec3.ZERO);
            // tickPossessions 用 state.body* 把本体固定在原位；本体搬家后要同步更新，
            // 否则玩家选“继续留在假人身上”后，下一 tick 又会被拉回死亡位置。
            Possession state = POSSESSIONS.get(player.getUUID());
            if (state != null) {
                state.bodyDim = target.dimension();
                state.bodyX = respawn.getX() + 0.5;
                state.bodyY = respawn.getY();
                state.bodyZ = respawn.getZ() + 0.5;
                state.bodyYaw = yaw;
                state.bodyPitch = 0.0F;
                state.bodyPose = Pose.STANDING;
                state.bodyShift = false;
                state.bodySprint = false;
            }
            broadcastTeleport(doll);
            snapFor(doll);
        }

        // 只重置本体雕像，不交换玩家背包/属性；玩家还在假人身体里继续玩。
        doll.setHealth(doll.getMaxHealth());
        doll.getFoodData().setFoodLevel(20);
        doll.getFoodData().setSaturation(5.0F);
        doll.getFoodData().setExhaustion(0.0F);
        doll.clearFire();
        doll.setRemainingFireTicks(0);
        doll.removeAllEffects();
        doll.setAirSupply(doll.getMaxAirSupply());
        doll.setPose(Pose.STANDING);
        doll.setShiftKeyDown(false);
        doll.setSprinting(false);
        doll.setInvulnerable(false);

        DollNetwork.sendBodyDown(player, true);
        player.sendSystemMessage(Component.translatable("sdp.msg.body.dead_notice"));
    }

    /** 客户端点了“回到本体”或“继续留在假人身上”。 */
    public static void handleBodyChoice(ServerPlayer player, int choice) {
        if (!BODY_DOWN.contains(player.getUUID())) return;
        BODY_DOWN.remove(player.getUUID());
        DollNetwork.sendBodyDown(player, false);
        if (choice == 0) {
            // 回到已经复活在出生点的本体。
            exit(player);
            player.stopRiding();
            player.removeAllEffects();
            player.clearFire();
            player.setRemainingFireTicks(0);
            player.setHealth(player.getMaxHealth());
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(5.0F);
            player.getFoodData().setExhaustion(0.0F);
            player.setAirSupply(player.getMaxAirSupply());
            player.setPose(Pose.STANDING);
            player.setShiftKeyDown(false);
            player.setSprinting(false);
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0.0F;
            player.sendSystemMessage(Component.translatable("sdp.msg.body.returned"));
        } else {
            player.sendSystemMessage(Component.translatable("sdp.msg.body.stayed"));
        }
    }

    private static void broadcastDollDeath(FakePlayer doll) {
        MinecraftServer server = doll.getServer();
        if (server == null) return;
        Component message = doll.getCombatTracker().getDeathMessage();
        if (message == null || message.getString().isEmpty()) {
            message = Component.translatable("sdp.msg.doll.died", doll.getDisplayName().getString());
        }
        server.getPlayerList().broadcastSystemMessage(message, true);
    }

    /** 玩家在假人身体里死亡并点击重生后调用。 */
    public static void onRespawn(ServerPlayer player) {
        Possession state = POSSESSIONS.get(player.getUUID());
        if (state == null) {
            RESPAWN_AT_DOLL.remove(player.getUUID());
            BODY_DOWN.remove(player.getUUID());
            DollNetwork.sendBodyDown(player, false);
            return;
        }

        FakePlayer doll = findFakePlayer(player.getServer(), state.doll);
        DollData data = doll == null ? null : data(doll);
        if (RESPAWN_AT_DOLL.remove(player.getUUID()) && doll != null && data != null) {
            respawnAtDoll(player, state, doll, data);
            return;
        }

        exit(player);
        if (doll != null && doll.isAlive() && data != null) {
            if (PlusRules.fakePlayerDieKick) {
                doll.kill(Component.literal("Killed"));
            } else {
                // 附身死亡后假人固定回自己的出生点，而不是玩家床/重生点。
                respawnDoll(doll, data, doll.level().dimension(), doll.position(), false);
            }
        }
        player.sendSystemMessage(Component.translatable("sdp.msg.body.returned_self"));
    }

    /**
     * 死亡界面选择“复活在假人身上”：不退出附身，玩家直接以假人的身份回到
     * 假人保存的重生点（没设过就回生成点）。假人雕像仍留在本体位置。
     */
    private static void respawnAtDoll(ServerPlayer player, Possession state,
                                      FakePlayer doll, DollData data) {
        MinecraftServer server = player.getServer();
        if (server == null) return;

        boolean useRespawn = data.respawnDim != null;
        ResourceKey<Level> targetDim = useRespawn ? data.respawnDim : data.spawnDim;
        ServerLevel target = server.getLevel(targetDim);
        if (target == null) target = server.overworld();

        double x = useRespawn ? data.respawnX : data.spawnX;
        double y = useRespawn ? data.respawnY : data.spawnY;
        double z = useRespawn ? data.respawnZ : data.spawnZ;
        float yaw = useRespawn ? data.respawnYaw : data.spawnYaw;

        player.stopRiding();
        player.removeAllEffects();
        player.clearFire();
        player.setRemainingFireTicks(0);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(5.0F);
        player.getFoodData().setExhaustion(0.0F);
        player.setAirSupply(player.getMaxAirSupply());
        player.setPose(Pose.STANDING);
        player.setShiftKeyDown(false);
        player.setSprinting(false);
        player.teleportTo(target, x, y, z, yaw, 0.0F);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;

        SERVER_NAMES.put(player.getUUID(), data.displayName);
        LAST_COMMAND_BODY.put(player.getUUID(), data.internalName);
        player.refreshDisplayName();
        refreshTabName(player);
        DollNetwork.sendState(player, data.displayName, true);
        DollNetwork.broadcastAppearance(List.of(
                new AppearancePayload.Entry(player.getUUID(), data.displayName, doll.getUUID(), true),
                new AppearancePayload.Entry(doll.getUUID(), player.getName().getString(), player.getUUID(), false)
        ));
        snapFor(player);
        player.sendSystemMessage(Component.translatable("sdp.msg.respawn.at_doll", data.displayName));
    }

    /** 玩家在假人身体里受到致命伤。 */
    public static void onPossessedDeath(ServerPlayer player) {
        Possession state = POSSESSIONS.get(player.getUUID());
        if (state == null) return;
        FakePlayer doll = findFakePlayer(player.getServer(), state.doll);
        ResourceKey<Level> dim = player.level().dimension();
        Vec3 pos = player.position();
        exit(player);
        if (doll != null && doll.isAlive()) {
            if (PlusRules.fakePlayerDieKick) {
                doll.kill(Component.literal("Killed"));
            } else {
                respawnDoll(doll, data(doll), dim, pos, true);
            }
        }
        player.sendSystemMessage(Component.translatable("sdp.msg.body.returned_self"));
    }

    public static void respawnDoll(FakePlayer doll, DollData data,
                                   ResourceKey<Level> deathDim, Vec3 deathPos) {
        respawnDoll(doll, data, deathDim, deathPos, true);
    }

    public static void respawnDoll(FakePlayer doll, DollData data,
                                   ResourceKey<Level> deathDim, Vec3 deathPos,
                                   boolean useRespawn) {
        ServerLevel level = doll.serverLevel();
        if (!level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            Containers.dropContents(level, BlockPos.containing(deathPos), doll.getInventory());
            doll.getInventory().clearContent();
        }
        doll.stopRiding();
        doll.removeAllEffects();
        doll.setHealth(doll.getMaxHealth());
        doll.getFoodData().setFoodLevel(20);
        doll.getFoodData().setSaturation(5.0F);
        doll.getFoodData().setExhaustion(0.0F);
        doll.setRemainingFireTicks(0);
        doll.clearFire();
        doll.setDeltaMovement(Vec3.ZERO);
        doll.fallDistance = 0.0F;
        doll.setAirSupply(doll.getMaxAirSupply());
        doll.setPose(Pose.STANDING);
        doll.setShiftKeyDown(false);
        doll.setSprinting(false);

        boolean respawnPoint = useRespawn && data.respawnDim != null;
        ResourceKey<Level> targetDim = respawnPoint ? data.respawnDim : data.spawnDim;
        MinecraftServer server = doll.getServer();
        ServerLevel target = server == null ? null : server.getLevel(targetDim);
        if (target == null && server != null) target = server.overworld();
        if (target != null) {
            double x = respawnPoint ? data.respawnX : data.spawnX;
            double y = respawnPoint ? data.respawnY : data.spawnY;
            double z = respawnPoint ? data.respawnZ : data.spawnZ;
            float yaw = respawnPoint ? data.respawnYaw : data.spawnYaw;
            doll.teleportTo(target, x, y, z, yaw, 0.0F);
        }
        doll.setInvulnerable(false);
        doll.setNoGravity(false);
        broadcastTeleport(doll);
        snapFor(doll);
    }

    /** 假人实体被移除（/player kill、删除等），清理记录。 */
    public static void onDollRemoved(FakePlayer doll) {
        if (SHUTTING_DOWN) return;
        UUID id = doll.getUUID();
        if (!REMOVING.add(id)) return;
        forceExitForDoll(id);
        clearPendingForDoll(doll.getServer(), id);
        DOLLS.remove(id);
        SERVER_NAMES.remove(id);
        FOLLOW_STUCK.remove(id);
        FOLLOW_LAST_POS.remove(id);
        DollNetwork.broadcastAppearance(List.of(new AppearancePayload.Entry(id, "", id, false)));
        DollNetwork.broadcastToyState();
        MinecraftServer server = doll.getServer();
        if (server != null) {
            DollSaveData data = DollSaveData.get(server);
            data.dolls.remove(id);
            data.setDirty();
        }
    }

    public static boolean removeDoll(FakePlayer doll, Component reason) {
        UUID id = doll.getUUID();
        if (!REMOVING.add(id)) return false;
        forceExitForDoll(id);
        clearPendingForDoll(doll.getServer(), id);
        DOLLS.remove(id);
        SERVER_NAMES.remove(id);
        FOLLOW_STUCK.remove(id);
        FOLLOW_LAST_POS.remove(id);
        DollNetwork.broadcastAppearance(List.of(new AppearancePayload.Entry(id, "", id, false)));
        DollNetwork.broadcastToyState();
        MinecraftServer server = doll.getServer();
        if (server != null) {
            DollSaveData data = DollSaveData.get(server);
            data.dolls.remove(id);
            data.setDirty();
        }
        doll.kill(reason == null ? Component.literal("Removed") : reason);
        return true;
    }

    // ------------------------------------------------------------------
    // 生成 / 加载 / 保存
    // ------------------------------------------------------------------

    public static FakePlayer spawnNewDoll(ServerPlayer source, ServerLevel level,
                                          GameProfile sourceProfile, String displayName,
                                          Vec3 pos, float yaw, float pitch) {
        MinecraftServer server = source.getServer();
        if (server == null) throw new IllegalStateException("Server is null");
        String internalName = uniqueName(server, sourceProfile.getName());
        GameProfile profile = new GameProfile(createDollUuid(server, internalName), internalName);
        copyProperties(sourceProfile, profile);

        GameType gameType = GameType.SURVIVAL;
        FakePlayer doll = createDoll(server, level, profile, pos, yaw, pitch, gameType, displayName, true);
        DollData data = new DollData(doll.getUUID(), internalName, displayName, profile,
                source.getUUID(), level.dimension(), pos.x, pos.y, pos.z, yaw, pitch);
        DOLLS.put(doll.getUUID(), data);
        DollSaveData save = DollSaveData.get(server);
        save.dolls.put(doll.getUUID(), data);
        save.setDirty();
        DollNetwork.broadcastAppearance(List.of(new AppearancePayload.Entry(doll.getUUID(), displayName, doll.getUUID(), false)));
        loadMojangSkin(data);
        return doll;
    }

    public static FakePlayer createDoll(MinecraftServer server, ServerLevel level,
                                                 GameProfile profile, Vec3 pos,
                                                 float yaw, float pitch, GameType gameType) {
        return createDoll(server, level, profile, pos, yaw, pitch, gameType, profile.getName(), false);
    }

    public static FakePlayer createDoll(MinecraftServer server, ServerLevel level,
                                                 GameProfile profile, Vec3 pos,
                                                 float yaw, float pitch, GameType gameType,
                                                 String displayName, boolean resetAdvancements) {
        FakePlayer doll = FakePlayer.create(server, level, profile, ClientInformation.createDefault(), false);
        SERVER_NAMES.put(doll.getUUID(), displayName);
        doll.refreshDisplayName();
        PlayerList playerList = server.getPlayerList();
        playerList.placeNewPlayer(new FakeClientConnection(PacketFlow.SERVERBOUND), doll,
                new CommonListenerCookie(profile, 0, doll.clientInformation(), false));
        doll.teleportTo(level, pos.x, pos.y, pos.z, yaw, pitch);
        doll.setHealth(20.0F);        AttributeInstance step = doll.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) step.setBaseValue(0.6F);
        doll.gameMode.changeGameModeForPlayer(gameType);
        doll.getEntityData().set(PlayerAccessor.getCustomisationData(), (byte) 127);
        if (resetAdvancements) resetDollAdvancements(server, doll);
        refreshTabName(doll);
        broadcastTeleport(doll);
        snapFor(doll);
        return doll;
    }

    public static void onServerStarted(MinecraftServer server) {
        DOLLS.clear();
        POSSESSIONS.clear();
        PENDING_POSSESSIONS.clear();
        SERVER_NAMES.clear();
        LAST_COMMAND_BODY.clear();
        ADVANCEMENT_BACKUPS.clear();
        REMOVING.clear();
        RESPAWN_AT_DOLL.clear();
        BODY_DOWN.clear();
        SHUTTING_DOWN = false;

        DollSaveData save = DollSaveData.get(server);
        for (DollPossessionData possession : save.possessions.values()) {
            if (possession.player != null && possession.doll != null) {
                PENDING_POSSESSIONS.put(possession.player, possession);
            }
        }
        for (DollData data : new ArrayList<>(save.dolls.values())) {
            if (data.profile == null) continue;
            // 旧版本可能把本地/外置登录的棕色皮肤写进了假人档案。
            // 没有自定义 PNG 时先清掉旧 textures，等 Mojang 下载成功后再用正版皮肤；
            // 下载失败至少不会继续顶着玩家的本地皮。
            if (data.skinPng == null || data.skinPng.length == 0) {
                data.profile.getProperties().removeAll("textures");
            }
            if (findFakePlayer(server, data.uuid) != null) {
                DOLLS.put(data.uuid, data);
                SERVER_NAMES.put(data.uuid, data.displayName);
                // 基础模组可能已经按自己的存档把假人放回出生点了，这里再按我们记的位置挪一次，
                // 否则被 Carry 之类抱到别处的假人重进就白搬了。
                applySavedPosition(server, data);
                continue;
            }
            ServerLevel spawnLevel = server.getLevel(data.spawnDim);
            if (spawnLevel == null) spawnLevel = server.overworld();
            // 重进存档时优先回到上次所在的位置（被 Carry 之类搬走过），没有记录才退回出生点。
            ServerLevel level = spawnLevel;
            double x = data.spawnX;
            double y = data.spawnY;
            double z = data.spawnZ;
            float yaw = data.spawnYaw;
            float pitch = data.spawnPitch;
            if (data.hasLastPos) {
                ServerLevel last = data.lastDim == null ? null : server.getLevel(data.lastDim);
                if (last != null) {
                    level = last;
                    x = data.lastX;
                    y = data.lastY;
                    z = data.lastZ;
                    yaw = data.lastYaw;
                    pitch = data.lastPitch;
                }
            }
            try {
                FakePlayer doll = createDoll(server, level, data.profile,
                        new Vec3(x, y, z), yaw, pitch,
                        GameType.SURVIVAL, data.displayName, false);
                if (!data.playerTag.isEmpty()) {
                    doll.load(data.playerTag.copy());
                }
                doll.teleportTo(level, x, y, z, yaw, pitch);
                if (doll.getHealth() <= 0.0F) doll.setHealth(doll.getMaxHealth());
                doll.setInvulnerable(false);
                DOLLS.put(data.uuid, data);
                SERVER_NAMES.put(data.uuid, data.displayName);
                doll.refreshDisplayName();
                refreshTabName(doll);
                broadcastTeleport(doll);
                snapFor(doll);
                DollNetwork.broadcastAppearance(List.of(
                        new AppearancePayload.Entry(data.uuid, data.displayName, data.uuid, false)));
                broadcastSkin(data);
                loadMojangSkin(data);
            } catch (Exception e) {
                SiliconeDollsPlus.LOGGER.error("Failed to restore doll {}", data.internalName, e);
            }
        }
        restoreStalePets(server);
    }

    /** 把已经存在的假人挪到上次记录的位置（被搬走过的情况）。 */
    private static void applySavedPosition(MinecraftServer server, DollData data) {
        if (!data.hasLastPos || data.lastDim == null) return;
        FakePlayer doll = findFakePlayer(server, data.uuid);
        if (doll == null) return;
        ServerLevel level = server.getLevel(data.lastDim);
        if (level == null) return;
        boolean sameLevel = doll.level() == level;
        double dx = doll.getX() - data.lastX;
        double dy = doll.getY() - data.lastY;
        double dz = doll.getZ() - data.lastZ;
        if (sameLevel && dx * dx + dy * dy + dz * dz < 0.01) return;
        doll.teleportTo(level, data.lastX, data.lastY, data.lastZ, data.lastYaw, data.lastPitch);
        broadcastTeleport(doll);
        snapFor(doll);
    }

    /** 服务器异常关闭时宠物可能还挂在假人 UUID 上，启动时改回主人。 */
    private static void restoreStalePets(MinecraftServer server) {
        for (DollData data : DOLLS.values()) {
            if (data.owner == null) continue;
            for (ServerLevel level : server.getAllLevels()) {
                for (Entity entity : level.getAllEntities()) {
                    if (entity instanceof TamableAnimal pet && data.uuid.equals(pet.getOwnerUUID())) {
                        pet.setOwnerUUID(data.owner);
                    }
                }
            }
        }
    }

    public static void onServerStopping(MinecraftServer server) {
        SHUTTING_DOWN = true;
        // 服务器关闭/退出世界时不再强制 exit：保存附身状态，下次登录恢复到假人身体里。
        for (Possession state : POSSESSIONS.values()) {
            ServerPlayer player = findPlayer(state.player);
            if (player != null) {
                PENDING_POSSESSIONS.put(state.player,
                        DollPossessionData.capture(player, state, BODY_DOWN.contains(state.player)));
            }
        }
        DollSaveData save = DollSaveData.get(server);
        save.possessions.clear();
        save.possessions.putAll(PENDING_POSSESSIONS);
        save.dolls.clear();
        rememberPositions(server);
        for (DollData data : DOLLS.values()) {
            if (!data.persistent) continue;
            FakePlayer doll = findFakePlayer(server, data.uuid);
            if (doll != null) {
                CompoundTag tag = new CompoundTag();
                doll.saveWithoutId(tag);
                data.playerTag = tag;
            }
            save.dolls.put(data.uuid, data);
        }
        save.setDirty();
        server.overworld().getDataStorage().save();
    }

    /**
     * 记录每个假人当前站的位置，下次进存档按这个位置重建。
     * 不记的话，被 Carry 之类抱到别处的假人重进会退回出生点。
     */
    public static void rememberPositions(MinecraftServer server) {
        for (DollData data : DOLLS.values()) {
            FakePlayer doll = findFakePlayer(server, data.uuid);
            if (doll == null) continue;
            data.hasLastPos = true;
            data.lastDim = doll.level().dimension();
            data.lastX = doll.getX();
            data.lastY = doll.getY();
            data.lastZ = doll.getZ();
            data.lastYaw = doll.getYRot();
            data.lastPitch = doll.getXRot();
        }
    }

    public static void onLogin(ServerPlayer player) {
        DollPossessionData saved = PENDING_POSSESSIONS.remove(player.getUUID());
        boolean restored = false;
        if (saved != null) {
            restored = restorePossession(player, saved);
            if (!restored) {
                SiliconeDollsPlus.LOGGER.warn("Failed to restore possession for {} -> {}", player.getName().getString(), saved.doll);
                clearSavedPossession(player.getServer(), player.getUUID());
                if (player.getServer() != null) {
                    ServerLevel level = player.getServer().getLevel(saved.bodyDim);
                    if (level != null) {
                        player.teleportTo(level, saved.bodyX, saved.bodyY, saved.bodyZ,
                                saved.bodyYaw, saved.bodyPitch);
                    }
                }
                player.sendSystemMessage(Component.translatable("sdp.msg.possess.doll_missing"));
            }
        }

        List<AppearancePayload.Entry> entries = new ArrayList<>();
        for (DollData data : DOLLS.values()) {
            entries.add(new AppearancePayload.Entry(data.uuid, data.displayName, data.uuid, false));
        }
        for (Possession state : POSSESSIONS.values()) {
            DollData data = DOLLS.get(state.doll);
            ServerPlayer body = findPlayer(state.player);
            if (data != null && body != null) {
                entries.add(new AppearancePayload.Entry(state.player, data.displayName, state.doll, true));
                entries.add(new AppearancePayload.Entry(state.doll, body.getName().getString(), state.player, false));
            }
        }
        DollNetwork.sendAppearance(player, entries);
        sendSkins(player);
        DollNetwork.sendToyState(player);

        if (restored) {
            Possession state = POSSESSIONS.get(player.getUUID());
            DollData data = state == null ? null : DOLLS.get(state.doll);
            if (data != null) {
                DollNetwork.sendState(player, data.displayName, true);
                DollNetwork.broadcastAppearance(List.of(
                        new AppearancePayload.Entry(player.getUUID(), data.displayName, state.doll, true),
                        new AppearancePayload.Entry(state.doll, player.getName().getString(), player.getUUID(), false)
                ));
                DollNetwork.sendBodyDown(player, BODY_DOWN.contains(player.getUUID()));
                return;
            }
        }

        // 没有可恢复的附身：确保不会残留上一具身体的显示名/提示。
        SERVER_NAMES.remove(player.getUUID());
        LAST_COMMAND_BODY.remove(player.getUUID());
        BODY_DOWN.remove(player.getUUID());
        RESPAWN_AT_DOLL.remove(player.getUUID());
        player.refreshDisplayName();
        refreshTabName(player);
        DollNetwork.sendBodyDown(player, false);
        DollNetwork.sendState(player, player.getName().getString(), false);
    }

    /**
     * 服务器重启/玩家重进后恢复附身。
     *
     * <p>关键点：不能再调用 enter() 换背包/属性。退出时玩家实体已经保存在假人身体位置，
     * 假人雕像的原始背包也已经写进 DollData.playerTag，直接建立映射即可。
     */
    private static boolean restorePossession(ServerPlayer player, DollPossessionData saved) {
        MinecraftServer server = player.getServer();
        if (server == null) return false;
        FakePlayer doll = findFakePlayer(server, saved.doll);
        DollData data = DOLLS.get(saved.doll);
        if (doll == null || data == null) return false;

        Possession state = new Possession();
        state.player = player.getUUID();
        state.doll = saved.doll;
        state.bodyDim = saved.bodyDim;
        state.bodyX = saved.bodyX;
        state.bodyY = saved.bodyY;
        state.bodyZ = saved.bodyZ;
        state.bodyYaw = saved.bodyYaw;
        state.bodyPitch = saved.bodyPitch;
        state.bodyPose = saved.bodyPose == null ? Pose.STANDING : saved.bodyPose;
        state.bodyShift = saved.bodyShift;
        state.bodySprint = saved.bodySprint;

        ServerLevel playerLevel = server.getLevel(saved.playerDim);
        if (playerLevel != null) {
            player.teleportTo(playerLevel, saved.playerX, saved.playerY, saved.playerZ,
                    saved.playerYaw, saved.playerPitch);
        }
        ServerLevel bodyLevel = server.getLevel(saved.bodyDim);
        if (bodyLevel != null) {
            doll.teleportTo(bodyLevel, saved.bodyX, saved.bodyY, saved.bodyZ,
                    saved.bodyYaw, saved.bodyPitch);
        }
        doll.setDeltaMovement(Vec3.ZERO);
        doll.setNoGravity(true);
        doll.setSilent(true);
        doll.setInvulnerable(false);
        if (doll.getHealth() <= 0.0F) doll.setHealth(doll.getMaxHealth());
        doll.setPose(state.bodyPose);
        doll.setShiftKeyDown(state.bodyShift);
        doll.setSprinting(state.bodySprint);

        POSSESSIONS.put(player.getUUID(), state);
        if (saved.bodyDown) {
            BODY_DOWN.add(player.getUUID());
        } else {
            BODY_DOWN.remove(player.getUUID());
        }
        LAST_COMMAND_BODY.put(player.getUUID(), data.internalName);
        SERVER_NAMES.put(player.getUUID(), data.displayName);
        SERVER_NAMES.put(doll.getUUID(), player.getName().getString());
        player.refreshDisplayName();
        doll.refreshDisplayName();
        refreshTabName(player);
        refreshTabName(doll);

        syncInventory(player);
        broadcastTeleport(doll);
        snapFor(doll);
        snapFor(player);
        SiliconeDollsPlus.LOGGER.info("Restored possession {} -> {} at {}", player.getName().getString(), data.displayName, player.blockPosition());
        return true;
    }

    private static void clearSavedPossession(MinecraftServer server, UUID player) {
        PENDING_POSSESSIONS.remove(player);
        if (server != null) {
            DollSaveData save = DollSaveData.get(server);
            save.possessions.remove(player);
            save.setDirty();
        }
    }

    private static void clearPendingForDoll(MinecraftServer server, UUID doll) {
        PENDING_POSSESSIONS.entrySet().removeIf(entry -> entry.getValue().doll.equals(doll));
        if (server != null) {
            DollSaveData save = DollSaveData.get(server);
            save.possessions.entrySet().removeIf(entry -> entry.getValue().doll.equals(doll));
            save.setDirty();
        }
    }

    /** 把某个假人的自定义皮肤推给所有在线客户端。 */
    public static void broadcastSkin(DollData data) {
        if (data == null || data.skinPng == null || data.skinPng.length == 0) return;
        DollNetwork.broadcastSkin(data.uuid, data.skinSlim, data.skinPng);
    }

    /**
     * 没有本地皮肤时，后台从 Mojang 档案下载一份 PNG 再广播。
     * 这样不用依赖客户端自己去 textures.minecraft.net 拉纹理。
     */
    public static void loadMojangSkin(DollData data) {
        if (data == null || (data.skinPng != null && data.skinPng.length > 0)) return;
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        String name = data.displayName == null ? data.internalName : data.displayName;
        MojangSkinFetcher.fetchSkin(name).thenAccept(skin -> {
            if (skin == null || skin.png() == null || skin.png().length == 0) return;
            server.execute(() -> {
                if (data.skinPng == null || data.skinPng.length == 0) {
                    data.skinPng = skin.png();
                    data.skinSlim = skin.slim();
                    DollSaveData.get(server).setDirty();
                    broadcastSkin(data);
                }
            });
        });
    }

    /** 新玩家进来时补齐所有假人的自定义皮肤。 */
    public static void sendSkins(ServerPlayer player) {
        for (DollData data : DOLLS.values()) {
            if (data.skinPng == null || data.skinPng.length == 0) continue;
            DollNetwork.sendSkin(player, data.uuid, data.skinSlim, data.skinPng);
        }
    }

    /** 死亡界面点了“复活在假人身上”。 */
    public static void requestRespawnAtDoll(ServerPlayer player) {
        if (isPossessing(player)) {
            RESPAWN_AT_DOLL.add(player.getUUID());
        }
    }

    public static void onLogout(ServerPlayer player) {
        Possession state = POSSESSIONS.remove(player.getUUID());
        if (state != null) {
            MinecraftServer server = player.getServer();
            DollPossessionData saved = DollPossessionData.capture(
                    player, state, BODY_DOWN.contains(player.getUUID()));
            PENDING_POSSESSIONS.put(player.getUUID(), saved);
            if (server != null) {
                DollSaveData save = DollSaveData.get(server);
                save.possessions.put(player.getUUID(), saved);
                save.setDirty();
            }
        }
        LAST_COMMAND_BODY.remove(player.getUUID());
        BODY_DOWN.remove(player.getUUID());
        RESPAWN_AT_DOLL.remove(player.getUUID());
    }

    // ------------------------------------------------------------------
    // 工具
    // ------------------------------------------------------------------

    public static FakePlayer findFakePlayer(MinecraftServer server, UUID uuid) {
        if (server == null) return null;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.getUUID().equals(uuid) && player instanceof FakePlayer fake) {
                return fake;
            }
        }
        return null;
    }

    private static ServerPlayer findPlayer(UUID uuid) {
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return null;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.getUUID().equals(uuid)) return player;
        }
        return null;
    }

    private static void broadcastTeleport(FakePlayer doll) {
        MinecraftServer server = doll.getServer();
        if (server == null) return;
        byte head = (byte) ((int) (doll.yHeadRot * 256.0F / 360.0F));
        server.getPlayerList().broadcastAll(new ClientboundRotateHeadPacket(doll, head));
        server.getPlayerList().broadcastAll(new ClientboundTeleportEntityPacket(doll));
    }

    private static String uniqueName(MinecraftServer server, String base) {
        String prefix = base.length() > 11 ? base.substring(0, 11) : base;
        String candidate = prefix + "_doll";
        int n = 1;
        while (isNameTaken(server, candidate)) {
            String suffix = "_d" + n++;
            int max = 16 - suffix.length();
            String head = prefix.length() > max ? prefix.substring(0, max) : prefix;
            candidate = head + suffix;
        }
        return candidate;
    }

    private static boolean isNameTaken(MinecraftServer server, String name) {
        if (server.getPlayerList().getPlayerByName(name) != null) return true;
        for (DollData data : DOLLS.values()) {
            if (data.internalName.equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    private static UUID createDollUuid(MinecraftServer server, String name) {
        UUID uuid = UUID.nameUUIDFromBytes(("silicone_dolls_plus:" + name).getBytes(StandardCharsets.UTF_8));
        if (playerByUuid(server, uuid) != null) {
            uuid = UUID.nameUUIDFromBytes(("silicone_dolls_plus:" + name + ":" + System.nanoTime()).getBytes(StandardCharsets.UTF_8));
        }
        return uuid;
    }

    private static ServerPlayer playerByUuid(MinecraftServer server, UUID uuid) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.getUUID().equals(uuid)) return player;
        }
        return null;
    }

    public static void copyProperties(GameProfile source, GameProfile target) {
        for (String key : source.getProperties().keySet()) {
            for (Property property : source.getProperties().get(key)) {
                target.getProperties().put(key, property);
            }
        }
    }

    public static CompoundTag savedTag(DollData data) {
        return data.playerTag.copy();
    }

    public static final class Possession {
        public UUID player;
        public UUID doll;
        public ResourceKey<Level> bodyDim;
        public double bodyX;
        public double bodyY;
        public double bodyZ;
        public float bodyYaw;
        public float bodyPitch;
        public Pose bodyPose;
        public boolean bodyShift;
        public boolean bodySprint;
        public final List<UUID> transferredPets = new ArrayList<>();
    }
}
