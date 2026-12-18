package dev.anvilcraft.rg.sdp.network;

import dev.anvilcraft.rg.sdp.SiliconeDollsPlus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SwitchBodyPayload(int entityId) implements CustomPacketPayload {
    public static final Type<SwitchBodyPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiliconeDollsPlus.MODID, "switch_body"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SwitchBodyPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SwitchBodyPayload::entityId,
            SwitchBodyPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
