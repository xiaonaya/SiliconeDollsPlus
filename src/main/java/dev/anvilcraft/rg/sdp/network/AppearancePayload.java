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
 * 服务端 -> 客户端：把某个玩家 UUID 的外观（头顶名字 / 皮肤来源）替换掉。
 * displayName 为空字符串表示清除替换。
 */
public record AppearancePayload(List<Entry> entries) implements CustomPacketPayload {
    public static final Type<AppearancePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiliconeDollsPlus.MODID, "appearance"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AppearancePayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.entries().size());
                for (Entry entry : payload.entries()) {
                    buf.writeUUID(entry.player());
                    buf.writeUtf(entry.displayName());
                    buf.writeUUID(entry.skinSource());
                    buf.writeBoolean(entry.chatSkin());
                }
            },
            buf -> {
                int size = buf.readVarInt();
                List<Entry> entries = new ArrayList<>(size);
                for (int i = 0; i < size; i++) {
                    entries.add(new Entry(buf.readUUID(), buf.readUtf(), buf.readUUID(), buf.readBoolean()));
                }
                return new AppearancePayload(entries);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record Entry(UUID player, String displayName, UUID skinSource, boolean chatSkin) {
    }
}
