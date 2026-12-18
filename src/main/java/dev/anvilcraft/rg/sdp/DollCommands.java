package dev.anvilcraft.rg.sdp;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import dev.anvilcraft.rg.sd.entity.FakePlayer;
import dev.anvilcraft.rg.sd.util.IServerPlayerInjector;
import dev.anvilcraft.rg.sdp.network.DollNetwork;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class DollCommands {
    private static final String[] HELP_KEYS = {
            "sdp.help.01", "sdp.help.02", "sdp.help.03", "sdp.help.04", "sdp.help.05",
            "sdp.help.06", "sdp.help.07", "sdp.help.08", "sdp.help.09", "sdp.help.10",
            "sdp.help.11", "sdp.help.12", "sdp.help.13", "sdp.help.14", "sdp.help.15",
            "sdp.help.16", "sdp.help.17", "sdp.help.18", "sdp.help.19", "sdp.help.20",
            "sdp.help.21", "sdp.help.22", "sdp.help.23", "sdp.help.24", "sdp.help.25",
            "sdp.help.26", "sdp.help.27", "sdp.help.28", "sdp.help.29"
    };

    private DollCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("doll")
                .then(Commands.literal("help")
                        .executes(DollCommands::help))
                .then(Commands.literal("spawn")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        context.getSource().getOnlinePlayerNames(), builder))
                                .executes(context -> spawn(context, null))
                                .then(Commands.literal("at")
                                        .then(Commands.argument("pos", Vec3Argument.vec3())
                                                .executes(context -> spawn(context, Vec3Argument.getVec3(context, "pos")))))))
                .then(Commands.literal("list")
                        .requires(source -> source.hasPermission(2))
                        .executes(DollCommands::list))
                .then(Commands.literal("switch")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests(DollCommands::suggestDolls)
                                .executes(DollCommands::switchDoll)))
                .then(Commands.literal("rename")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests(DollCommands::suggestDolls)
                                .then(Commands.argument("new_name", StringArgumentType.greedyString())
                                        .executes(DollCommands::renameDoll))))
                .then(Commands.literal("status")
                        .executes(DollCommands::statusSelf)
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests(DollCommands::suggestDolls)
                                .executes(DollCommands::statusNamed)))
                // 新语法：/doll <玩偶名> follow <玩家名或该玩家正在操控的玩偶名>
                .then(Commands.argument("doll", StringArgumentType.word())
                        .suggests(DollCommands::suggestDolls)
                        .then(Commands.literal("follow")
                                .then(Commands.argument("target", StringArgumentType.word())
                                        .suggests(DollCommands::suggestFollowTargets)
                                        .executes(DollCommands::followTarget))
                                .then(Commands.literal("off")
                                        .executes(DollCommands::followOff)))
                        .then(Commands.literal("toy")
                                .executes(context -> toy(context, null))
                                .then(Commands.literal("on")
                                        .executes(context -> toy(context, true)))
                                .then(Commands.literal("off")
                                        .executes(context -> toy(context, false)))))
                .then(Commands.literal("remove")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((context, builder) -> {
                                    List<String> names = new ArrayList<>();
                                    for (DollData data : DollManager.DOLLS.values()) {
                                        names.add(data.internalName);
                                        names.add(data.displayName);
                                    }
                                    return SharedSuggestionProvider.suggest(names, builder);
                                })
                                .executes(DollCommands::remove)))
                .then(Commands.literal("permit")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(context -> permit(context, true))))
                .then(Commands.literal("unpermit")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(context -> permit(context, false))))
                .then(Commands.literal("return")
                        .executes(DollCommands::returnBody))
        );

        // 原模组已经注册了 /player <name> ...，不能重复注册根节点；
        // 在它的 name 参数节点下面挂一个 skin 子命令。
        attachSkinCommand(dispatcher);
        attachPlayerHelp(dispatcher);
    }

    /** 在基础模组的 /player 根节点下挂 help；RegisterCommandsEvent 和 ServerStartedEvent 都调用一次。 */
    public static void attachPlayerHelp(CommandDispatcher<CommandSourceStack> dispatcher) {
        CommandNode<CommandSourceStack> playerRoot = dispatcher.getRoot().getChild("player");
        if (playerRoot == null) return;
        if (playerRoot.getChild("help") != null) return;
        playerRoot.addChild(Commands.literal("help")
                .executes(DollCommands::help)
                .build());
    }

    /** 可在 RegisterCommandsEvent 和 ServerStartedEvent 各调用一次，重复调用不会重复挂。 */
    public static void attachSkinCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        CommandNode<CommandSourceStack> playerRoot = dispatcher.getRoot().getChild("player");
        CommandNode<CommandSourceStack> playerName = playerRoot == null ? null : playerRoot.getChild("name");
        if (playerName == null) {
            SiliconeDollsPlus.LOGGER.warn("Cannot attach /player <name> skin: player command node not found");
            return;
        }
        if (playerName.getChild("skin") != null) return;
        playerName.addChild(Commands.literal("skin")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("path", StringArgumentType.greedyString())
                        .executes(DollCommands::setSkin))
                .build());
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        for (String key : HELP_KEYS) {
            source.sendSuccess(() -> Component.translatable(key), false);
        }
        return 1;
    }

    private static int spawn(CommandContext<CommandSourceStack> context, Vec3 explicitPos) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        String requested = StringArgumentType.getString(context, "player");
        MinecraftServer server = source.getServer();

        GameProfile base = resolveProfile(server, requested);
        String displayName = base.getName() == null || base.getName().isEmpty() ? requested : base.getName();
        Vec3 pos = explicitPos;
        if (pos == null) {
            Vec2 rotation = source.getRotation();
            Vec3 look = Vec3.directionFromRotation(rotation.x, rotation.y);
            pos = source.getPosition().add(look.scale(2.5));
        }
        float yaw = source.getRotation().y + 180.0F;
        Vec3 finalPos = pos;

        source.sendSuccess(() -> Component.translatable("sdp.msg.skin.querying", requested), false);
        MojangSkinFetcher.fetch(requested).thenCompose(mojang -> {
            GameProfile merged = mergeProfile(base, mojang);
            // 不再回退到服务器本地档案的 textures：离线/外置登录服务器里的
            // “本地皮肤”很可能就是玩家自己的棕色皮，会把 Mojang 皮肤压回去。
            return java.util.concurrent.CompletableFuture.completedFuture(merged);
        }).whenCompleteAsync((profile, throwable) -> {
            if (player.isRemoved()) return;
            GameProfile merged = profile == null ? base : profile;
            spawnNow(player, merged, displayName, finalPos, yaw);
            if (!hasTextures(merged)) {
                player.sendSystemMessage(Component.translatable("sdp.msg.skin.default"));
            }
        }, server);
        return 1;
    }

    private static void spawnNow(ServerPlayer player, GameProfile profile, String displayName, Vec3 pos, float yaw) {
        try {
            FakePlayer doll = DollManager.spawnNewDoll(player, player.serverLevel(), profile, displayName, pos, yaw, 0.0F);
            player.sendSystemMessage(Component.translatable("sdp.msg.spawn.done",
                    displayName, doll.getGameProfile().getName(), displayName));
        } catch (Exception e) {
            SiliconeDollsPlus.LOGGER.error("Failed to spawn doll for {}", displayName, e);
            player.sendSystemMessage(Component.translatable("sdp.msg.spawn.failed", String.valueOf(e.getMessage())));
        }
    }

    private static GameProfile resolveProfile(MinecraftServer server, String name) {
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) {
            return online.getGameProfile();
        }
        GameProfileCache cache = server.getProfileCache();
        if (cache != null) {
            Optional<GameProfile> cached = cache.get(name);
            if (cached.isPresent()) {
                return cached.get();
            }
        }
        return new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name);
    }

    private static boolean hasTextures(GameProfile profile) {
        return profile != null && !profile.getProperties().get("textures").isEmpty();
    }

    private static GameProfile mergeProfile(GameProfile base, GameProfile fetched) {
        GameProfile result = new GameProfile(base.getId(), base.getName());
        DollManager.copyProperties(base, result);
        // 基档案可能来自本地/外置登录服务器（例如棕色皮肤），不能让它压过 Mojang。
        // 先清掉基档案的 textures；只有真正查到 Mojang 纹理才写回去。
        result.getProperties().removeAll("textures");
        if (fetched != null && !fetched.getProperties().get("textures").isEmpty()) {
            DollManager.copyProperties(fetched, result);
        }
        return result;
    }

    private static int setSkin(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String name = StringArgumentType.getString(context, "name");
        String raw = StringArgumentType.getString(context, "path").trim();
        if (raw.length() >= 2 && raw.startsWith("\"") && raw.endsWith("\"")) {
            raw = raw.substring(1, raw.length() - 1);
        }

        boolean slim = true;
        if (raw.endsWith(" classic")) {
            slim = false;
            raw = raw.substring(0, raw.length() - " classic".length()).trim();
        } else if (raw.endsWith(" slim")) {
            raw = raw.substring(0, raw.length() - " slim".length()).trim();
        }

        DollData data = findDollByName(source.getServer(), name);
        if (data == null) {
            source.sendFailure(Component.translatable("sdp.msg.doll.not_found", name));
            return 0;
        }

        try {
            Path path = Path.of(raw);
            if (!Files.isRegularFile(path)) {
                source.sendFailure(Component.translatable("sdp.msg.skin.not_file", String.valueOf(path)));
                return 0;
            }
            long size = Files.size(path);
            if (size <= 0 || size > 2 * 1024 * 1024) {
                source.sendFailure(Component.translatable("sdp.msg.skin.too_big"));
                return 0;
            }
            BufferedImage image = ImageIO.read(path.toFile());
            if (image == null || image.getWidth() != 64 || (image.getHeight() != 64 && image.getHeight() != 32)) {
                source.sendFailure(Component.translatable("sdp.msg.skin.bad_size"));
                return 0;
            }
            byte[] png = Files.readAllBytes(path);
            data.skinPng = png;
            data.skinSlim = slim;
            DollSaveData.get(source.getServer()).setDirty();
            DollManager.broadcastSkin(data);
            String model = slim ? "slim" : "classic";
            source.sendSuccess(() -> Component.translatable("sdp.msg.skin.set",
                    data.displayName, model), false);
            return 1;
        } catch (Exception e) {
            SiliconeDollsPlus.LOGGER.error("Failed to set doll skin from {}", raw, e);
            source.sendFailure(Component.translatable("sdp.msg.skin.read_failed", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    private static DollData findDollByName(MinecraftServer server, String name) {
        for (DollData data : DollManager.DOLLS.values()) {
            if (data.internalName.equalsIgnoreCase(name) || data.displayName.equalsIgnoreCase(name)) {
                return data;
            }
        }
        // 也允许直接输入去掉 _doll 后缀的显示名。
        for (DollData data : DollManager.DOLLS.values()) {
            if (data.internalName.equalsIgnoreCase(name + "_doll")
                    || data.displayName.equalsIgnoreCase(name + "_doll")) {
                return data;
            }
        }
        // /player 原生命令生成的假人可能还没进入 DOLLS，按在线 FakePlayer 兜底。
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player instanceof FakePlayer fake
                    && (fake.getGameProfile().getName().equalsIgnoreCase(name)
                    || fake.getGameProfile().getName().equalsIgnoreCase(name + "_doll"))) {
                return DollManager.data(fake);
            }
        }
        return null;
    }

    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestDolls(
            CommandContext<CommandSourceStack> context,
            com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        List<String> names = new ArrayList<>();
        for (DollData data : DollManager.DOLLS.values()) {
            names.add(data.internalName);
            if (!data.displayName.equals(data.internalName)) names.add(data.displayName);
        }
        return SharedSuggestionProvider.suggest(names, builder);
    }

    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestFollowTargets(
            CommandContext<CommandSourceStack> context,
            com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        List<String> names = new ArrayList<>();
        for (String name : context.getSource().getOnlinePlayerNames()) {
            ServerPlayer player = context.getSource().getServer().getPlayerList().getPlayerByName(name);
            if (player != null && !(player instanceof FakePlayer)) {
                names.add(name);
            }
        }
        // 玩偶只在“有人操控”时才能作为跟随目标；用它的显示名/内部名指代操控者。
        for (DollData data : DollManager.DOLLS.values()) {
            if (DollManager.controllerUUID(data.uuid) == null) continue;
            names.add(data.internalName);
            if (!data.displayName.equals(data.internalName)) names.add(data.displayName);
        }
        names.add("off");
        return SharedSuggestionProvider.suggest(names, builder);
    }

    private static int switchDoll(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        String name = StringArgumentType.getString(context, "name");
        DollData data = findDollByName(source.getServer(), name);
        if (data == null) {
            source.sendFailure(Component.translatable("sdp.msg.doll.not_found", name));
            return 0;
        }
        FakePlayer doll = DollManager.findFakePlayer(source.getServer(), data.uuid);
        if (doll == null) {
            source.sendFailure(Component.translatable("sdp.msg.doll.offline", data.displayName));
            return 0;
        }
        if (!DollManager.switchBody(player, doll)) {
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("sdp.msg.switched", data.displayName), false);
        return 1;
    }

    private static int renameDoll(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        String name = StringArgumentType.getString(context, "name");
        String newName = StringArgumentType.getString(context, "new_name").trim();
        if (newName.length() < 1 || newName.length() > 32) {
            source.sendFailure(Component.translatable("sdp.msg.rename.bad_len"));
            return 0;
        }
        DollData data = findDollByName(source.getServer(), name);
        if (data == null) {
            source.sendFailure(Component.translatable("sdp.msg.doll.not_found", name));
            return 0;
        }
        if (!player.hasPermissions(2)
                && !player.getUUID().equals(data.owner)
                && !data.authorized.contains(player.getUUID())) {
            source.sendFailure(Component.translatable("sdp.msg.rename.no_perm"));
            return 0;
        }
        for (DollData other : DollManager.DOLLS.values()) {
            if (!other.uuid.equals(data.uuid) && other.displayName.equalsIgnoreCase(newName)) {
                source.sendFailure(Component.translatable("sdp.msg.rename.taken", newName));
                return 0;
            }
        }
        String oldName = data.displayName;
        DollManager.renameDoll(data, newName);
        source.sendSuccess(() -> Component.translatable("sdp.msg.rename.done", oldName, newName), false);
        return 1;
    }

    private static int followTarget(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        String dollName = StringArgumentType.getString(context, "doll");
        String targetName = StringArgumentType.getString(context, "target");
        DollData data = findDollByName(source.getServer(), dollName);
        if (data == null) {
            source.sendFailure(Component.translatable("sdp.msg.doll.not_found", dollName));
            return 0;
        }
        if (!canControl(player, data)) {
            source.sendFailure(Component.translatable("sdp.msg.follow.no_perm"));
            return 0;
        }
        if (targetName.equalsIgnoreCase("off")) {
            stopFollow(source, data);
            return 1;
        }

        ServerPlayer online = source.getServer().getPlayerList().getPlayerByName(targetName);
        UUID targetId;
        Component displayTarget;
        if (online != null && !(online instanceof FakePlayer)) {
            targetId = online.getUUID();
            displayTarget = online.getName();
        } else {
            DollData targetDoll = findDollByName(source.getServer(), targetName);
            if (targetDoll == null) {
                source.sendFailure(Component.translatable("sdp.msg.follow.target_missing", targetName));
                return 0;
            }
            targetId = DollManager.controllerUUID(targetDoll.uuid);
            ServerPlayer controller = targetId == null ? null : source.getServer().getPlayerList().getPlayer(targetId);
            if (controller == null) {
                source.sendFailure(Component.translatable("sdp.msg.follow.not_controlled", targetDoll.displayName));
                return 0;
            }
            displayTarget = Component.translatable("sdp.follow.target_format",
                    controller.getName(), targetDoll.displayName);
        }

        data.follow = true;
        data.followTarget = targetId;
        DollSaveData.get(source.getServer()).setDirty();
        FakePlayer doll = DollManager.findFakePlayer(source.getServer(), data.uuid);
        if (doll instanceof IServerPlayerInjector injector) {
            injector.getActionPack().setForward(0.0F).setStrafing(0.0F).setSprinting(false);
        }
        Component finalTarget = displayTarget;
        source.sendSuccess(() -> Component.translatable("sdp.msg.follow.started", data.displayName, finalTarget), false);
        return 1;
    }

    private static int followOff(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        String dollName = StringArgumentType.getString(context, "doll");
        DollData data = findDollByName(source.getServer(), dollName);
        if (data == null) {
            source.sendFailure(Component.translatable("sdp.msg.doll.not_found", dollName));
            return 0;
        }
        if (!canControl(player, data)) {
            source.sendFailure(Component.translatable("sdp.msg.follow.off_no_perm"));
            return 0;
        }
        stopFollow(source, data);
        return 1;
    }

    private static int toy(CommandContext<CommandSourceStack> context, Boolean explicit) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        String dollName = StringArgumentType.getString(context, "doll");
        DollData data = findDollByName(source.getServer(), dollName);
        if (data == null) {
            source.sendFailure(Component.translatable("sdp.msg.doll.not_found", dollName));
            return 0;
        }
        if (!canControl(player, data)) {
            source.sendFailure(Component.translatable("sdp.msg.toy.no_perm"));
            return 0;
        }
        boolean target = explicit != null ? explicit : !data.toy;
        data.toy = target;
        DollSaveData.get(source.getServer()).setDirty();
        DollNetwork.broadcastToyState(source.getServer());
        source.sendSuccess(() -> Component.translatable(
                target ? "sdp.msg.toy.on" : "sdp.msg.toy.off", data.displayName), false);
        return 1;
    }

    private static void stopFollow(CommandSourceStack source, DollData data) {
        data.follow = false;
        data.followTarget = null;
        DollSaveData.get(source.getServer()).setDirty();
        FakePlayer doll = DollManager.findFakePlayer(source.getServer(), data.uuid);
        if (doll instanceof IServerPlayerInjector injector) {
            injector.getActionPack().setForward(0.0F).setStrafing(0.0F).setSprinting(false);
        }
        source.sendSuccess(() -> Component.translatable("sdp.msg.follow.stopped", data.displayName), false);
    }

    private static boolean canControl(ServerPlayer player, DollData data) {
        return player.hasPermissions(2)
                || (data.owner != null && player.getUUID().equals(data.owner))
                || data.authorized.contains(player.getUUID());
    }

    private static int statusSelf(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        DollData data = DollManager.dataForPlayer(player);
        if (data == null) {
            source.sendFailure(Component.translatable("sdp.msg.status.not_possessing"));
            return 0;
        }
        return showStatus(source, data);
    }

    private static int statusNamed(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        String name = StringArgumentType.getString(context, "name");
        DollData data = findDollByName(source.getServer(), name);
        if (data == null) {
            source.sendFailure(Component.translatable("sdp.msg.doll.not_found", name));
            return 0;
        }
        return showStatus(source, data);
    }

    private static int showStatus(CommandSourceStack source, DollData data) {
        FakePlayer doll = DollManager.findFakePlayer(source.getServer(), data.uuid);
        MutableComponent msg = Component.translatable("sdp.status.title", data.displayName, data.internalName);

        Component owner;
        if (data.owner == null) {
            owner = Component.translatable("sdp.status.public");
        } else {
            ServerPlayer ownerPlayer = source.getServer().getPlayerList().getPlayer(data.owner);
            owner = Component.literal(ownerPlayer == null ? data.owner.toString() : ownerPlayer.getName().getString());
        }
        msg.append("\n").append(Component.translatable("sdp.status.owner", owner))
                .append(Component.translatable("sdp.status.authorized", data.authorized.size()));

        Component followState = Component.translatable(data.follow ? "sdp.common.on" : "sdp.common.off");
        msg.append("\n").append(Component.translatable("sdp.status.follow", followState));
        if (data.follow) {
            UUID targetId = data.followTarget != null ? data.followTarget : data.owner;
            ServerPlayer target = targetId == null ? null : source.getServer().getPlayerList().getPlayer(targetId);
            msg.append(" -> ").append(target != null ? target.getName().getString() : String.valueOf(targetId));
        }
        msg.append("\n").append(Component.translatable("sdp.status.toy",
                Component.translatable(data.toy ? "sdp.common.on" : "sdp.common.off")));
        msg.append("\n").append(Component.translatable("sdp.status.spawn",
                data.spawnDim.location().toString(),
                String.format("%.1f %.1f %.1f", data.spawnX, data.spawnY, data.spawnZ)));
        if (data.respawnDim != null) {
            msg.append("\n").append(Component.translatable("sdp.status.respawn",
                    data.respawnDim.location().toString(),
                    String.format("%.1f %.1f %.1f", data.respawnX, data.respawnY, data.respawnZ)));
        }
        if (doll == null) {
            msg.append("\n").append(Component.translatable("sdp.status.offline"));
        } else {
            msg.append("\n").append(Component.translatable("sdp.status.state",
                    Component.translatable(doll.isAlive() ? "sdp.status.alive" : "sdp.status.dead"),
                    String.format("%.1f/%.1f", doll.getHealth(), doll.getMaxHealth()),
                    doll.level().dimension().location().toString(),
                    String.format("%.1f %.1f %.1f", doll.getX(), doll.getY(), doll.getZ())));
        }
        String current = DollManager.controllerName(data.uuid);
        msg.append("\n").append(Component.translatable("sdp.status.controller",
                current == null ? Component.translatable("sdp.status.none") : Component.literal(current)));

        source.sendSuccess(() -> msg, false);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (DollManager.DOLLS.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("sdp.msg.list.empty"), false);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("sdp.msg.list.header", DollManager.DOLLS.size()), false);
        for (DollData data : DollManager.DOLLS.values()) {
            String line = data.displayName + " [" + data.internalName + "] @ "
                    + String.format("%.1f %.1f %.1f", data.spawnX, data.spawnY, data.spawnZ);
            if (data.owner != null) {
                line += " owner=" + data.owner;
            }
            String finalLine = line;
            Component clickable = Component.literal(finalLine).withStyle(style -> style
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/doll switch " + data.internalName))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                            Component.translatable("sdp.msg.list.hover"))));
            source.sendSuccess(() -> clickable, false);
        }
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String name = StringArgumentType.getString(context, "name");
        DollData found = null;
        for (DollData data : DollManager.DOLLS.values()) {
            if (data.internalName.equalsIgnoreCase(name) || data.displayName.equalsIgnoreCase(name)) {
                found = data;
                break;
            }
        }
        if (found == null) {
            source.sendFailure(Component.translatable("sdp.msg.doll.not_found", name));
            return 0;
        }
        FakePlayer doll = DollManager.findFakePlayer(source.getServer(), found.uuid);
        if (doll == null) {
            DollManager.DOLLS.remove(found.uuid);
            DollManager.SERVER_NAMES.remove(found.uuid);
            DollSaveData.get(source.getServer()).dolls.remove(found.uuid);
            DollSaveData.get(source.getServer()).setDirty();
            String recordName = found.displayName;
            source.sendSuccess(() -> Component.translatable("sdp.msg.remove.record_cleaned", recordName), false);
            return 1;
        }
        String display = found.displayName;
        DollManager.removeDoll(doll, Component.literal("Removed by command"));
        source.sendSuccess(() -> Component.translatable("sdp.msg.remove.done", display), false);
        return 1;
    }

    private static int permit(CommandContext<CommandSourceStack> context, boolean add) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
        int count = 0;
        for (DollData data : DollManager.DOLLS.values()) {
            if (!player.hasPermissions(2) && !player.getUUID().equals(data.owner)) continue;
            for (ServerPlayer target : targets) {
                if (add) {
                    data.authorized.add(target.getUUID());
                } else {
                    data.authorized.remove(target.getUUID());
                }
            }
            count++;
        }
        DollSaveData.get(source.getServer()).setDirty();
        int finalCount = count;
        source.sendSuccess(() -> Component.translatable(
                add ? "sdp.msg.permit.added" : "sdp.msg.permit.removed",
                targets.size(), finalCount), false);
        return 1;
    }

    private static int returnBody(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!DollManager.isPossessing(player)) {
            context.getSource().sendFailure(Component.translatable("sdp.msg.return.not_possessing"));
            return 0;
        }
        DollManager.exit(player);
        context.getSource().sendSuccess(() -> Component.translatable("sdp.msg.return.done"), false);
        return 1;
    }
}