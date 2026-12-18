package dev.anvilcraft.rg.sdp.client;

import dev.anvilcraft.rg.sdp.SiliconeDollsPlus;
import dev.anvilcraft.rg.sdp.network.BodyRespawnPayload;
import dev.anvilcraft.rg.sdp.network.RespawnAtDollPayload;
import dev.anvilcraft.rg.sdp.network.SwitchBodyPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Optional;
import java.util.UUID;

@EventBusSubscriber(modid = SiliconeDollsPlus.MODID, value = Dist.CLIENT)
public final class ClientEvents {
    /** 死亡界面点“复活在假人身上”后，等两三个 tick 让服务端先收到标记再重生。 */
    private static int respawnAtDollDelay = -1;

    private ClientEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (respawnAtDollDelay > 0) {
            respawnAtDollDelay--;
            if (respawnAtDollDelay == 0) {
                if (minecraft.player != null) {
                    minecraft.player.respawn();
                }
            }
        }
        if (minecraft.player == null || minecraft.level == null) return;
        if (minecraft.screen != null) return;
        if (ClientBodyState.isBodyDown() && ClientBodyState.isPossessing()) {
            while (ClientSetup.BODY_RETURN.consumeClick()) {
                ClientBodyState.setBodyDown(false);
                PacketDistributor.sendToServer(new BodyRespawnPayload(0));
            }
            while (ClientSetup.BODY_STAY.consumeClick()) {
                ClientBodyState.setBodyDown(false);
                PacketDistributor.sendToServer(new BodyRespawnPayload(1));
            }
        }
        while (ClientSetup.SWITCH_BODY.consumeClick()) {
            Entity target = findTarget(minecraft.player, 6.0);
            if (target != null) {
                PacketDistributor.sendToServer(new SwitchBodyPayload(target.getId()));
            }
        }
    }

    private static Entity findTarget(Player player, double reach) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return null;
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(reach));
        Entity best = null;
        double bestDistance = reach * reach;
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity == player || !entity.isAlive() || !(entity instanceof Player)) continue;
            AABB box = entity.getBoundingBox().inflate(0.35);
            Optional<Vec3> hit = box.clip(eye, end);
            if (hit.isPresent()) {
                double distance = eye.distanceToSqr(hit.get());
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = entity;
                }
            }
        }
        return best;
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        ClientSetup.renderHud(event.getGuiGraphics());
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof DeathScreen screen)) return;

        boolean possessing = ClientBodyState.isPossessing();
        if (!possessing && Minecraft.getInstance().player != null) {
            UUID id = Minecraft.getInstance().player.getUUID();
            UUID source = ClientAppearance.skinSource(id);
            possessing = source != null && !source.equals(id);
        }
        if (!possessing) return;

        // 只有假人身体真的死亡时才显示这个按钮；本体死亡是另一套非强制 HUD 提示，
        // 不会打开原版死亡界面。
        Button button = Button.builder(Component.translatable("sdp.death.respawn_at_doll"), b -> {
            if (Minecraft.getInstance().player == null) return;
            PacketDistributor.sendToServer(new RespawnAtDollPayload());
            respawnAtDollDelay = 3;
            b.active = false;
        }).bounds(screen.width / 2 - 100, screen.height / 4 + 120, 200, 20).build();
        event.addListener(button);
    }

    @SubscribeEvent
    public static void onNameFormat(PlayerEvent.NameFormat event) {
        String name = ClientAppearance.displayName(event.getEntity().getUUID());
        if (name != null) {
            event.setDisplayname(Component.literal(name));
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientToyState.clear();
    }
}
