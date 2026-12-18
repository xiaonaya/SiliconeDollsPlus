package dev.anvilcraft.rg.sdp;

import dev.anvilcraft.rg.sd.entity.FakePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

@EventBusSubscriber(modid = SiliconeDollsPlus.MODID)
public final class DollEvents {
    private DollEvents() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        DollCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        DollCommands.attachSkinCommand(event.getServer().getCommands().getDispatcher());
        DollCommands.attachPlayerHelp(event.getServer().getCommands().getDispatcher());
        DollManager.onServerStarted(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        DollManager.onServerStopping(event.getServer());
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        DollManager.tickPossessions(event.getServer());
        DollManager.tickFollowing(event.getServer());
        DollManager.tickNewFakePlayers(event.getServer());
        DollManager.tickNames(event.getServer());
        // 定期记一下假人位置，崩溃/强退也不会退回出生点。
        if (event.getServer().getTickCount() % 600 == 0) {
            DollManager.rememberPositions(event.getServer());
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DollManager.onLogin(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DollManager.onLogout(player);
        }
    }

    /**
     * 附身时死亡不再拦截致命伤：让原版死亡界面正常出现。
     * 客户端会提供本体复活/回到本体/留在假人身上的选择。
     */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DollManager.onRespawn(player);
        }
    }

    /** 世界关了死亡消息时，附身死亡的广播也要补上。 */
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!DollManager.isPossessing(player) || player.getServer() == null) return;
        if (player.serverLevel().getGameRules().getBoolean(GameRules.RULE_SHOWDEATHMESSAGES)) return;
        player.getServer().getPlayerList().broadcastSystemMessage(
                player.getCombatTracker().getDeathMessage(), true);
    }

    @SubscribeEvent
    public static void onSetSpawn(PlayerSetSpawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && DollManager.isPossessing(player)) {
            DollData data = DollManager.dataForPlayer(player);
            if (data != null) {
                data.respawnDim = event.getSpawnLevel();
                data.respawnX = event.getNewSpawn().getX() + 0.5;
                data.respawnY = event.getNewSpawn().getY();
                data.respawnZ = event.getNewSpawn().getZ() + 0.5;
                data.respawnYaw = player.getYRot();
                DollSaveData.get(player.getServer()).setDirty();
            }
        }
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget() instanceof FakePlayer fake && DollManager.isPossessed(fake.getUUID())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
        }
    }

    @SubscribeEvent
    public static void onNameFormat(PlayerEvent.NameFormat event) {
        if (event.getEntity().level().isClientSide) return;
        String name = DollManager.serverName(event.getEntity().getUUID());
        event.setDisplayname(name == null ? event.getEntity().getName() : Component.literal(name));
    }

    @SubscribeEvent
    public static void onTabListNameFormat(PlayerEvent.TabListNameFormat event) {
        if (event.getEntity().level().isClientSide) return;
        String name = DollManager.serverName(event.getEntity().getUUID());
        event.setDisplayName(name == null ? event.getEntity().getName() : Component.literal(name));
    }
}
