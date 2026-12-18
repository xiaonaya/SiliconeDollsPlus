package dev.anvilcraft.rg.sdp.network;

import dev.anvilcraft.rg.sd.entity.FakePlayer;
import dev.anvilcraft.rg.sdp.DollData;
import dev.anvilcraft.rg.sdp.DollManager;
import dev.anvilcraft.rg.sdp.client.ClientPayloadHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class DollNetwork {
    private DollNetwork() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(DollNetwork::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("4");
        registrar.playToServer(SwitchBodyPayload.TYPE, SwitchBodyPayload.CODEC, DollNetwork::handleSwitch);
        registrar.playToServer(RespawnAtDollPayload.TYPE, RespawnAtDollPayload.CODEC, DollNetwork::handleRespawnAtDoll);
        registrar.playToServer(BodyRespawnPayload.TYPE, BodyRespawnPayload.CODEC, DollNetwork::handleBodyChoice);
        registrar.playToClient(AppearancePayload.TYPE, AppearancePayload.CODEC, DollNetwork::handleAppearance);
        registrar.playToClient(BodyStatePayload.TYPE, BodyStatePayload.CODEC, DollNetwork::handleState);
        registrar.playToClient(BodyDeathPayload.TYPE, BodyDeathPayload.CODEC, DollNetwork::handleBodyDeath);
        registrar.playToClient(SnapPayload.TYPE, SnapPayload.CODEC, DollNetwork::handleSnap);
        registrar.playToClient(DollSkinPayload.TYPE, DollSkinPayload.CODEC, DollNetwork::handleSkin);
        registrar.playToClient(ToyStatePayload.TYPE, ToyStatePayload.CODEC, DollNetwork::handleToyState);
    }

    private static void handleRespawnAtDoll(RespawnAtDollPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                DollManager.requestRespawnAtDoll(player);
            }
        });
    }

    private static void handleBodyChoice(BodyRespawnPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                DollManager.handleBodyChoice(player, payload.mode());
            }
        });
    }

    private static void handleSwitch(SwitchBodyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                DollManager.requestSwitch(player, payload.entityId());
            }
        });
    }

    private static void handleAppearance(AppearancePayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist.isClient()) {
            context.enqueueWork(() -> ClientPayloadHandler.handleAppearance(payload));
        }
    }

    private static void handleState(BodyStatePayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist.isClient()) {
            ClientPayloadHandler.handleState(payload);
        }
    }

    private static void handleBodyDeath(BodyDeathPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist.isClient()) {
            ClientPayloadHandler.handleBodyDeath(payload);
        }
    }

    private static void handleSnap(SnapPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist.isClient()) {
            context.enqueueWork(() -> ClientPayloadHandler.handleSnap(payload));
        }
    }

    private static void handleSkin(DollSkinPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist.isClient()) {
            context.enqueueWork(() -> ClientPayloadHandler.handleSkin(payload));
        }
    }

    private static void handleToyState(ToyStatePayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist.isClient()) {
            context.enqueueWork(() -> ClientPayloadHandler.handleToyState(payload));
        }
    }

    public static void broadcastAppearance(List<AppearancePayload.Entry> entries) {
        if (entries.isEmpty()) return;
        PacketDistributor.sendToAllPlayers(new AppearancePayload(entries));
    }

    public static void sendAppearance(ServerPlayer player, List<AppearancePayload.Entry> entries) {
        if (entries.isEmpty()) return;
        PacketDistributor.sendToPlayer(player, new AppearancePayload(entries));
    }

    public static void sendState(ServerPlayer player, String bodyName, boolean possessing) {
        FakePlayer body = possessing ? DollManager.bodyStatue(player) : null;
        float health = body == null ? 0.0F : body.getHealth();
        float maxHealth = body == null ? 0.0F : body.getMaxHealth();
        int food = body == null ? 0 : body.getFoodData().getFoodLevel();
        String gameMode = body == null ? "" : body.gameMode.getGameModeForPlayer().getName();
        String dimension = body == null ? "" : body.level().dimension().location().toString();
        double x = body == null ? 0.0 : body.getX();
        double y = body == null ? 0.0 : body.getY();
        double z = body == null ? 0.0 : body.getZ();
        PacketDistributor.sendToPlayer(player, new BodyStatePayload(
                bodyName == null ? "" : bodyName, possessing,
                health, maxHealth, food, gameMode, dimension, x, y, z));
    }

    public static void sendBodyDown(ServerPlayer player, boolean down) {
        PacketDistributor.sendToPlayer(player, new BodyDeathPayload(down));
    }

    public static void broadcastSkin(java.util.UUID doll, boolean slim, byte[] png) {
        if (png == null || png.length == 0) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        DollSkinPayload payload = new DollSkinPayload(doll, slim, png);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player instanceof FakePlayer) continue;
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    public static void broadcastToyState() {
        broadcastToyState(ServerLifecycleHooks.getCurrentServer());
    }

    public static void broadcastToyState(MinecraftServer server) {
        if (server == null) return;
        ToyStatePayload payload = toyState(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player instanceof FakePlayer) continue;
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    public static void sendToyState(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, toyState(player.getServer()));
    }

    private static ToyStatePayload toyState(MinecraftServer server) {
        List<UUID> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (DollData data : DollManager.DOLLS.values()) {
            if (!data.toy) continue;
            ids.add(data.uuid);
            if (data.displayName != null) names.add(data.displayName);
            if (data.internalName != null) names.add(data.internalName);
        }
        // 正在操控玩偶假人的玩家本体也要用同样的比例，否则 F5 看自己还是原模型。
        for (DollManager.Possession state : DollManager.POSSESSIONS.values()) {
            DollData data = DollManager.DOLLS.get(state.doll);
            if (data == null || !data.toy) continue;
            ids.add(state.player);
            ServerPlayer body = server == null ? null : server.getPlayerList().getPlayer(state.player);
            if (body != null) names.add(body.getGameProfile().getName());
        }
        return new ToyStatePayload(ids, names);
    }

    public static void sendSkin(ServerPlayer player, java.util.UUID doll, boolean slim, byte[] png) {
        if (png == null || png.length == 0) return;
        PacketDistributor.sendToPlayer(player, new DollSkinPayload(doll, slim, png));
    }
}
