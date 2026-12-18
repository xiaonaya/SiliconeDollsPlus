package dev.anvilcraft.rg.sdp.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 让客户端把实体直接“瞬移”到目标位置，不走 {@code lerpTo} 的 3 tick 插值。
 * 附身换位时两个模型不会再有互相走过去的动画。
 */
public record SnapPayload(int entityId, double x, double y, double z, float yaw, float pitch)
        implements CustomPacketPayload {
    public static final Type<SnapPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("silicone_dolls_plus", "snap"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SnapPayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.entityId());
                buf.writeDouble(payload.x());
                buf.writeDouble(payload.y());
                buf.writeDouble(payload.z());
                buf.writeFloat(payload.yaw());
                buf.writeFloat(payload.pitch());
            },
            buf -> new SnapPayload(
                    buf.readVarInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat(),
                    buf.readFloat()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
