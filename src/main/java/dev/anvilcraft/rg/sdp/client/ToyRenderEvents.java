package dev.anvilcraft.rg.sdp.client;

import dev.anvilcraft.rg.sdp.SiliconeDollsPlus;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * 玩偶比例：整体缩小，头单独放大，躯干四肢收窄，做出“头大身子小”的玩偶感。
 *
 * <p>关键：原版所有玩家共用同一个 {@code PlayerRenderer} 和同一份 {@code PlayerModel}
 * （{@code EntityRenderDispatcher} 按实体类型缓存渲染器实例）。所以每次渲染前都先把
 * 所有部位重置成 1.0，再按需要套用。之前靠“渲染后还原”，只要某一次 Post 没触发，
 * 放大后的模型就会漏给下一个玩家——表现就是没开 toy 的假人也变成玩偶。
 */
@EventBusSubscriber(modid = SiliconeDollsPlus.MODID, value = Dist.CLIENT)
public final class ToyRenderEvents {
    /** 整体缩放。 */
    private static final float WHOLE = 0.68F;
    /** 头的额外放大。 */
    private static final float HEAD = 2.20F;
    /** 躯干。 */
    private static final float BODY = 0.88F;
    /** 四肢。 */
    private static final float LIMB = 0.82F;

    private ToyRenderEvents() {
    }

    @SubscribeEvent
    public static void onRenderPre(RenderPlayerEvent.Pre event) {
        PlayerModel<?> model = event.getRenderer().getModel();
        reset(model);
        Player player = event.getEntity();
        if (!ClientToyState.isToy(player.getUUID(), player.getGameProfile().getName())) return;

        scale(model.head, HEAD);
        scale(model.hat, HEAD);
        scale(model.body, BODY);
        scale(model.jacket, BODY);
        thin(model.rightArm);
        thin(model.leftArm);
        thin(model.rightSleeve);
        thin(model.leftSleeve);
        thin(model.rightLeg);
        thin(model.leftLeg);
        thin(model.rightPants);
        thin(model.leftPants);
        event.getPoseStack().scale(WHOLE, WHOLE, WHOLE);
        SiliconeDollsPlus.LOGGER.debug("[SDP] toy apply {}", player.getGameProfile().getName());
    }

    @SubscribeEvent
    public static void onRenderPost(RenderPlayerEvent.Post event) {
        // 渲染完立刻归位，别把比例留给下一个共用模型的玩家。
        reset(event.getRenderer().getModel());
    }

    private static void reset(PlayerModel<?> model) {
        for (ModelPart part : new ModelPart[]{
                model.head, model.hat, model.body, model.jacket,
                model.rightArm, model.leftArm, model.rightSleeve, model.leftSleeve,
                model.rightLeg, model.leftLeg, model.rightPants, model.leftPants}) {
            part.xScale = 1.0F;
            part.yScale = 1.0F;
            part.zScale = 1.0F;
        }
    }

    private static void scale(ModelPart part, float scale) {
        part.xScale = scale;
        part.yScale = scale;
        part.zScale = scale;
    }

    private static void thin(ModelPart part) {
        part.xScale = LIMB;
        part.zScale = LIMB;
        part.yScale = 0.92F;
    }
}