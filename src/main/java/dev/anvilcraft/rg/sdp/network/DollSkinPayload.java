package dev.anvilcraft.rg.sdp.network;

import dev.anvilcraft.rg.sdp.SiliconeDollsPlus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * 把一张本地皮肤直接发给所有客户端。
 * 不依赖 Mojang / 外置皮肤站，因此联机时只要客户端装了本附属也能看到。
 */
public record DollSkinPayload(UUID doll, boolean slim, byte[] png) implements CustomPacketPayload {
    public static final Type<DollSkinPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiliconeDollsPlus.MODID, "doll_skin"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DollSkinPayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeUUID(payload.doll());
                buf.writeBoolean(payload.slim());
                buf.writeByteArray(payload.png());
            },
            buf -> new DollSkinPayload(buf.readUUID(), buf.readBoolean(), buf.readByteArray())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
