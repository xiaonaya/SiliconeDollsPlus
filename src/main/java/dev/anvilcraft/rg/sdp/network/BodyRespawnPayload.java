package dev.anvilcraft.rg.sdp.network;

import dev.anvilcraft.rg.sdp.SiliconeDollsPlus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 本体死亡界面选择的复活方式：0 = 回本体复活点，1 = 复活后传送到本体。 */
public record BodyRespawnPayload(int mode) implements CustomPacketPayload {
    public static final Type<BodyRespawnPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiliconeDollsPlus.MODID, "body_respawn"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BodyRespawnPayload> CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeVarInt(payload.mode()),
            buf -> new BodyRespawnPayload(buf.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
