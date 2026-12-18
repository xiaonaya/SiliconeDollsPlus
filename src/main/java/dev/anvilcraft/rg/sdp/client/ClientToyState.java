package dev.anvilcraft.rg.sdp.client;

import net.minecraft.world.entity.player.Player;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** 客户端记录的“玩偶比例”假人 UUID / 名字列表。 */
public final class ClientToyState {
    /** 网络线程整体替换引用，渲染线程只读，避免并发读写。 */
    private static volatile Set<UUID> TOYS = Set.of();
    private static volatile Set<String> NAMES = Set.of();

    private ClientToyState() {
    }

    public static void set(List<UUID> ids, List<String> names) {
        TOYS = ids == null || ids.isEmpty() ? Set.of() : Set.copyOf(new HashSet<>(ids));
        if (names == null || names.isEmpty()) {
            NAMES = Set.of();
        } else {
            Set<String> lowered = new HashSet<>();
            for (String name : names) {
                if (name != null && !name.isBlank()) lowered.add(name.toLowerCase(Locale.ROOT));
            }
            NAMES = Set.copyOf(lowered);
        }
    }

    public static boolean isToy(UUID id) {
        return TOYS.contains(id);
    }

    /**
     * UUID 优先，其次按名字兜底：假人实体 UUID 和存档对不上、或者本体雕像用了玩家自己的档，
     * 也能靠名字认出来。
     */
    public static boolean isToy(Player player) {
        if (player == null) return false;
        return isToy(player.getUUID(), player.getGameProfile().getName());
    }

    public static boolean isToy(UUID id, String profileName) {
        // 只认 UUID：名字兜底会让“跟某个假人同名的玩家”也变成玩偶，实测会串。
        return id != null && TOYS.contains(id);
    }

    public static int size() {
        return TOYS.size() + NAMES.size();
    }

    public static void clear() {
        TOYS = Set.of();
        NAMES = Set.of();
    }
}