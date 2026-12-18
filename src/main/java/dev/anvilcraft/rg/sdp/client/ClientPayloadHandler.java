package dev.anvilcraft.rg.sdp.client;

import dev.anvilcraft.rg.sdp.SiliconeDollsPlus;
import dev.anvilcraft.rg.sdp.network.AppearancePayload;
import dev.anvilcraft.rg.sdp.network.BodyDeathPayload;
import dev.anvilcraft.rg.sdp.network.BodyStatePayload;
import dev.anvilcraft.rg.sdp.network.DollSkinPayload;
import dev.anvilcraft.rg.sdp.network.SnapPayload;
import dev.anvilcraft.rg.sdp.network.ToyStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ClientPayloadHandler {
    private ClientPayloadHandler() {
    }

    public static void handleAppearance(AppearancePayload payload) {
        ClientAppearance.apply(payload.entries());
    }

    public static void handleState(BodyStatePayload payload) {
        ClientBodyState.set(payload.bodyName(), payload.possessing(),
                payload.health(), payload.maxHealth(), payload.food(),
                payload.gameMode(), payload.dimension(),
                payload.x(), payload.y(), payload.z());
    }

    public static void handleBodyDeath(BodyDeathPayload payload) {
        ClientBodyState.setBodyDown(payload.dead());
    }

    public static void handleSkin(DollSkinPayload payload) {
        ClientAppearance.setCustomSkin(payload.doll(), payload.png(), payload.slim());
    }

    public static void handleSnap(SnapPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        Entity entity = minecraft.level.getEntity(payload.entityId());
        if (entity == null) return;
        entity.setPos(payload.x(), payload.y(), payload.z());
        entity.setYRot(payload.yaw());
        entity.setXRot(payload.pitch());
        if (entity instanceof LivingEntity living) {
            living.setYHeadRot(payload.yaw());
        }
        entity.setOldPosAndRot();
        entity.setDeltaMovement(Vec3.ZERO);
    }

    public static void handleToyState(ToyStatePayload payload) {
        ClientToyState.set(payload.dolls(), payload.names());
        SiliconeDollsPlus.LOGGER.info("[SDP] toy state received: {} ids, {} names",
                payload.dolls() == null ? 0 : payload.dolls().size(),
                payload.names() == null ? 0 : payload.names().size());
    }
}
