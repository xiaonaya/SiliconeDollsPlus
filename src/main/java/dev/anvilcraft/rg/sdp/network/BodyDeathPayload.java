package dev.anvilcraft.rg.sdp.network;

import dev.anvilcraft.rg.sdp.SiliconeDollsPlus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 本体（留在原地的身体）处于死亡状态，客户端死亡界面据此显示两个本体复活按钮。 */
public record BodyDeathPayload(boolean dead) implements CustomPacketPayload {
    public static final Type<BodyDeathPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiliconeDollsPlus.MODID, "body_death"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BodyDeathPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, BodyDeathPayload::dead,
            BodyDeathPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
