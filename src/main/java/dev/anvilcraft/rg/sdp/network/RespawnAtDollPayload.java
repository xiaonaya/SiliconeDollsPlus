package dev.anvilcraft.rg.sdp.network;

import dev.anvilcraft.rg.sdp.SiliconeDollsPlus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 死亡界面点击“复活在假人身上”时发给服务端。 */
public record RespawnAtDollPayload() implements CustomPacketPayload {
    public static final Type<RespawnAtDollPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiliconeDollsPlus.MODID, "respawn_at_doll"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RespawnAtDollPayload> CODEC = StreamCodec.unit(
            new RespawnAtDollPayload()
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
