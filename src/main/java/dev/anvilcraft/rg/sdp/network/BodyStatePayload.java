package dev.anvilcraft.rg.sdp.network;

import dev.anvilcraft.rg.sdp.SiliconeDollsPlus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 当前身体 + 本体雕像的状态快照。health/maxHealth/food/gameMode/坐标都是本体雕像的；
 * 未附身时全为 0/空字符串，客户端会清空 HUD。
 */
public record BodyStatePayload(String bodyName, boolean possessing,
                               float health, float maxHealth, int food,
                               String gameMode, String dimension,
                               double x, double y, double z) implements CustomPacketPayload {
    public static final Type<BodyStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiliconeDollsPlus.MODID, "body_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BodyStatePayload> CODEC =
            StreamCodec.of(BodyStatePayload::encode, BodyStatePayload::decode);

    private static void encode(RegistryFriendlyByteBuf buf, BodyStatePayload payload) {
        buf.writeUtf(payload.bodyName());
        buf.writeBoolean(payload.possessing());
        buf.writeFloat(payload.health());
        buf.writeFloat(payload.maxHealth());
        buf.writeVarInt(payload.food());
        buf.writeUtf(payload.gameMode());
        buf.writeUtf(payload.dimension());
        buf.writeDouble(payload.x());
        buf.writeDouble(payload.y());
        buf.writeDouble(payload.z());
    }

    private static BodyStatePayload decode(RegistryFriendlyByteBuf buf) {
        return new BodyStatePayload(
                buf.readUtf(), buf.readBoolean(),
                buf.readFloat(), buf.readFloat(), buf.readVarInt(),
                buf.readUtf(), buf.readUtf(),
                buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
