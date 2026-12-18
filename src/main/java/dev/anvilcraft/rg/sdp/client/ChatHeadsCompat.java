package dev.anvilcraft.rg.sdp.client;

import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;

import java.lang.reflect.Field;

/**
 * 不直接依赖 Chat Heads 的桥接：读取当前正在渲染的 HeadData，并取出它的皮肤快照。
 */
public final class ChatHeadsCompat {
    private static Field renderHeadDataField;
    private static boolean initialized;

    private ChatHeadsCompat() {
    }

    public static PlayerSkin snapshotFor(PlayerInfo info) {
        if (info == null) return null;
        if (!initialized) {
            initialized = true;
            try {
                Class<?> cls = Class.forName("dzwdz.chat_heads.ChatHeads");
                renderHeadDataField = cls.getField("renderHeadData");
            } catch (Throwable ignored) {
                renderHeadDataField = null;
            }
        }
        if (renderHeadDataField == null) return null;
        try {
            Object data = renderHeadDataField.get(null);
            if (data instanceof SdpHeadSkin skin && skin.sdp$playerInfo() == info) {
                return skin.sdp$skin();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
