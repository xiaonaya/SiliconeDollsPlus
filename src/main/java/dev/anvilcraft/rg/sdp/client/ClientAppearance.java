package dev.anvilcraft.rg.sdp.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import dev.anvilcraft.rg.sdp.SiliconeDollsPlus;
import dev.anvilcraft.rg.sdp.network.AppearancePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ClientAppearance {
    private static final Map<UUID, Appearance> APPEARANCES = new HashMap<>();
    private static final Map<UUID, PlayerSkin> CUSTOM_SKINS = new HashMap<>();
    private static final ThreadLocal<Integer> RAW_DEPTH = ThreadLocal.withInitial(() -> 0);

    private ClientAppearance() {
    }

    /** rawSkin 解析期间必须绕开 SkinMixin，否则 localSkin 里的 player.getSkin() 会递归。 */
    public static boolean resolvingRaw() {
        return RAW_DEPTH.get() > 0;
    }

    /** 收到服务端发来的本地皮肤 PNG 后，注册成动态纹理。 */
    public static void setCustomSkin(UUID id, byte[] png, boolean slim) {
        if (id == null || png == null || png.length == 0) return;
        try {
            NativeImage image = NativeImage.read(new ByteArrayInputStream(png));
            int width = image.getWidth();
            int height = image.getHeight();
            if (width != 64 || (height != 64 && height != 32)) {
                image.close();
                SiliconeDollsPlus.LOGGER.warn("Ignore doll skin for {}: size {}x{}", id, width, height);
                return;
            }
            Minecraft minecraft = Minecraft.getInstance();
            ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(
                    SiliconeDollsPlus.MODID, "skins/" + id.toString().replace("-", ""));
            DynamicTexture dynamic = new DynamicTexture(image);
            minecraft.getTextureManager().register(texture, dynamic);
            dynamic.upload();
            PlayerSkin skin = new PlayerSkin(texture, "", null, null,
                    slim ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE, false);
            CUSTOM_SKINS.put(id, skin);
            SiliconeDollsPlus.LOGGER.info("Registered doll skin for {} ({}x{}, slim={})", id, width, height, slim);
        } catch (Exception e) {
            SiliconeDollsPlus.LOGGER.warn("Failed to load doll skin for {}", id, e);
        }
    }

    public static PlayerSkin customSkin(UUID id) {
        return id == null ? null : CUSTOM_SKINS.get(id);
    }

    /**
     * 这个 UUID 当前“应该显示成谁”的皮肤：
     * 附身时玩家 UUID -> 假人 UUID，假人雕像 UUID -> 玩家 UUID。
     * 注意这里只取来源 UUID 自己的原始皮肤，绝不再顺着来源的 appearance 递归，
     * 否则雕像和身体会互相套皮。
     */
    public static PlayerSkin appearanceSkin(UUID id) {
        if (id == null) return null;
        Appearance appearance = APPEARANCES.get(id);
        if (appearance == null) {
            // 没有附身/换位映射时不要接管普通玩家，留给原版或其他皮肤模组。
            return CUSTOM_SKINS.get(id);
        }
        UUID source = appearance.skinSource() == null ? id : appearance.skinSource();
        PlayerSkin skin = rawSkin(source);
        if (skin == null && !source.equals(id)) {
            skin = rawSkin(id);
        }
        return skin;
    }

    /** 不经过 appearance 的原始皮肤：自定义 PNG > 档案纹理 > 本地皮肤 > 默认皮。 */
    public static PlayerSkin rawSkin(UUID id) {
        if (id == null) return null;
        PlayerSkin custom = CUSTOM_SKINS.get(id);
        if (custom != null) return custom;
        RAW_DEPTH.set(RAW_DEPTH.get() + 1);
        try {
            Minecraft minecraft = Minecraft.getInstance();
            net.minecraft.client.multiplayer.ClientPacketListener connection = minecraft.getConnection();
            PlayerInfo info = connection == null ? null : connection.getPlayerInfo(id);
            if (info == null) return DefaultPlayerSkin.get(id);
            return skinFor(info);
        } finally {
            RAW_DEPTH.set(RAW_DEPTH.get() - 1);
        }
    }

    public static void apply(List<AppearancePayload.Entry> entries) {
        for (AppearancePayload.Entry entry : entries) {
            if (entry.displayName().isEmpty()) {
                APPEARANCES.remove(entry.player());
            } else {
                APPEARANCES.put(entry.player(), new Appearance(entry.displayName(), entry.skinSource(), entry.chatSkin()));
            }
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null) {
            for (AppearancePayload.Entry entry : entries) {
                Player player = minecraft.level.getPlayerByUUID(entry.player());
                if (player != null) {
                    player.refreshDisplayName();
                }
            }
        }
    }

    public static String displayName(UUID uuid) {
        Appearance appearance = APPEARANCES.get(uuid);
        return appearance == null ? null : appearance.displayName();
    }

    public static UUID skinSource(UUID uuid) {
        Appearance appearance = APPEARANCES.get(uuid);
        return appearance == null ? null : appearance.skinSource();
    }

    /**
     * 聊天头像是否应该跟随皮肤来源。只对“附身中的玩家”为 true；
     * 假人雕像本身仍保留自己的皮肤给聊天/列表使用。
     */
    public static boolean chatSkin(UUID uuid) {
        Appearance appearance = APPEARANCES.get(uuid);
        return appearance != null && appearance.chatSkin();
    }

    /**
     * 解析某个 PlayerInfo 最终应该用的皮肤。
     * 优先用档案里的正版纹理；离线/外置登录没有纹理时，自己的假人退回本地皮肤，
     * 避免聊天头像和实体变成默认皮。
     */
    public static PlayerSkin skinFor(PlayerInfo info) {
        if (info == null) return null;
        GameProfile profile = info.getProfile();
        if (profile == null) return null;
        PlayerSkin custom = CUSTOM_SKINS.get(profile.getId());
        if (custom != null) return custom;
        if (!profile.getProperties().get("textures").isEmpty()) {
            try {
                PlayerSkin skin = Minecraft.getInstance().getSkinManager().getInsecureSkin(profile);
                if (skin != null) {
                    PlayerSkin fallback = DefaultPlayerSkin.get(profile);
                    if (!skin.texture().equals(fallback.texture())) {
                        return skin;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        PlayerSkin local = localSkin(profile);
        return local != null ? local : DefaultPlayerSkin.get(profile);
    }

    private static PlayerSkin localSkin(GameProfile profile) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || profile == null) return null;
        String localName = minecraft.player.getGameProfile().getName();
        String name = profile.getName();
        if (localName == null || name == null) return null;
        // 离线/外置登录时服务端档案没有纹理，用自己的本地皮肤兜底。
        // 注意不能把 xxx_doll 也套用成本地皮肤，否则假人会永远穿玩家的棕色皮。
        if (name.equals(localName)) {
            return minecraft.player.getSkin();
        }
        return null;
    }

    public record Appearance(String displayName, UUID skinSource, boolean chatSkin) {
    }
}
