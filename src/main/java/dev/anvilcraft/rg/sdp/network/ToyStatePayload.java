package dev.anvilcraft.rg.sdp.network;

import dev.anvilcraft.rg.sdp.SiliconeDollsPlus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 服务端 -> 客户端：哪些假人需要渲染成“头大身子小”的玩偶比例。
 *
 * <p>除了 UUID 还带名字：假人改名、或者客户端实体 UUID 对不上时，可以退回按名字匹配，
 * 避免因为一处映射错误就完全看不到效果。
 */
public record ToyStatePayload(List<UUID> dolls, List<String> names) implements CustomPacketPayload {
    public static final Type<ToyStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiliconeDollsPlus.MODID, "toy_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ToyStatePayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                List<UUID> ids = payload.dolls() == null ? List.of() : payload.dolls();
                buf.writeVarInt(ids.size());
                for (UUID id : ids) buf.writeUUID(id);
                List<String> names = payload.names() == null ? List.of() : payload.names();
                buf.writeVarInt(names.size());
                for (String name : names) buf.writeUtf(name, 64);
            },
            buf -> {
                int size = buf.readVarInt();
                List<UUID> ids = new ArrayList<>(size);
                for (int i = 0; i < size; i++) ids.add(buf.readUUID());
                int nameCount = buf.readVarInt();
                List<String> names = new ArrayList<>(nameCount);
                for (int i = 0; i < nameCount; i++) names.add(buf.readUtf(64));
                return new ToyStatePayload(ids, names);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}