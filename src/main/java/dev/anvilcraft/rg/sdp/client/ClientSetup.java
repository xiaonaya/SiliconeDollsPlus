package dev.anvilcraft.rg.sdp.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.anvilcraft.rg.sdp.SiliconeDollsPlus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

public final class ClientSetup {
    private static final String CATEGORY = "key.categories.silicone_dolls_plus";
    private static final int DOWN_PROMPT_W = 252;
    private static final int DOWN_PROMPT_H = 58;

    public static final KeyMapping SWITCH_BODY = new KeyMapping(
            "key.silicone_dolls_plus.switch_body",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            CATEGORY
    );
    /** 本体死亡提示条上的两个选项。 */
    public static final KeyMapping BODY_RETURN = new KeyMapping(
            "key.silicone_dolls_plus.body_return",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            CATEGORY
    );
    public static final KeyMapping BODY_STAY = new KeyMapping(
            "key.silicone_dolls_plus.body_stay",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_N,
            CATEGORY
    );

    private ClientSetup() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(ClientSetup::registerKeys);
    }

    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(SWITCH_BODY);
        event.register(BODY_RETURN);
        event.register(BODY_STAY);
    }

    /** 直接由 RenderGuiEvent.Post 调用，避免 LayeredDraw 层被其它 HUD 模组盖掉。 */
    public static void renderHud(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.player == null) return;

        String body = ClientBodyState.get();
        if (body == null || body.isEmpty()) {
            body = ClientAppearance.displayName(minecraft.player.getUUID());
        }
        if (body == null || body.isEmpty()) {
            body = minecraft.player.getGameProfile().getName();
        }
        if (body == null || body.isEmpty()) return;

        // 右下角常驻“当前身体”。
        if (ClientBodyState.isPossessing()) {
            // 本体状态：血量、饱食度、游戏模式；本体死亡提示出现时让位给提示条。
            if (!ClientBodyState.isBodyDown() && ClientBodyState.maxHealth() > 0.0F) {
                Component mode = modeLabel(ClientBodyState.gameMode());
                Component status = Component.translatable("sdp.hud.body_status",
                        String.format("%.1f/%.1f", ClientBodyState.health(), ClientBodyState.maxHealth()),
                        ClientBodyState.food(), mode);
                int statusWidth = minecraft.font.width(status);
                int statusX = graphics.guiWidth() - statusWidth - 6;
                int statusY = graphics.guiHeight() - 26;
                graphics.drawString(minecraft.font, status, statusX, statusY, 0xFFB0B0B0, true);
            }
            Component text = Component.translatable("silicone_dolls_plus.hud.current_body", body);
            int width = minecraft.font.width(text);
            int x = graphics.guiWidth() - width - 6;
            int y = graphics.guiHeight() - 14;
            graphics.drawString(minecraft.font, text, x, y, 0xFFB0B0B0, true);
        }

        // 本体死亡：非强制的小提示，不暂停游戏、不打开死亡界面。
        if (ClientBodyState.isBodyDown() && ClientBodyState.isPossessing()) {
            drawBodyDownPrompt(graphics, minecraft);
        }

        // 潜行并抬头：屏幕上方显示当前身体名字，本体和假人都能看。
        // 阈值放宽到 -25°，并且只要按住潜行键就显示，避免必须抬到 -55° 才触发。
        if ((minecraft.player.isShiftKeyDown() || minecraft.player.isCrouching())
                && minecraft.player.getXRot() < -25.0F) {
            Component name = Component.literal(body);
            int nameWidth = minecraft.font.width(name);
            int x = (graphics.guiWidth() - nameWidth) / 2;
            int y = 24;
            graphics.fill(x - 6, y - 4, x + nameWidth + 6, y + 12, 0xA0000000);
            graphics.drawString(minecraft.font, name, x, y, 0xFFFFFFFF, true);
        }
    }

    private static Component modeLabel(String mode) {
        return switch (mode == null ? "" : mode) {
            case "creative" -> Component.translatable("sdp.mode.creative");
            case "survival" -> Component.translatable("sdp.mode.survival");
            case "adventure" -> Component.translatable("sdp.mode.adventure");
            case "spectator" -> Component.translatable("sdp.mode.spectator");
            default -> mode == null || mode.isEmpty()
                    ? Component.translatable("sdp.mode.unknown") : Component.literal(mode);
        };
    }

    private static void drawBodyDownPrompt(GuiGraphics graphics, Minecraft minecraft) {
        int x = graphics.guiWidth() - DOWN_PROMPT_W - 6;
        int y = graphics.guiHeight() - DOWN_PROMPT_H - 22;
        graphics.fill(x, y, x + DOWN_PROMPT_W, y + DOWN_PROMPT_H, 0xE0101010);
        graphics.fill(x, y, x + DOWN_PROMPT_W, y + 1, 0xFFFF7070);
        graphics.drawString(minecraft.font, Component.translatable("sdp.hud.body_dead"),
                x + 8, y + 7, 0xFFFF8080, true);

        String returnKey = BODY_RETURN.getTranslatedKeyMessage().getString();
        String stayKey = BODY_STAY.getTranslatedKeyMessage().getString();
        graphics.drawString(minecraft.font,
                Component.translatable("sdp.hud.body_choices", returnKey, stayKey),
                x + 8, y + 26, 0xFFE0E0E0, true);
        graphics.drawString(minecraft.font, Component.translatable("sdp.hud.body_hint"),
                x + 8, y + 42, 0xFF909090, true);
    }
}
