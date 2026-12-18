package dev.anvilcraft.rg.sdp.mixin;

import dev.anvilcraft.rg.sdp.client.ClientToyState;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 玩偶模式下把玩家/假人的碰撞箱和视高一起按比例缩小，
 * 否则视角还是 1.62 米高，看着像穿在一具大身体里。
 * 只在客户端改，服务端判定保持原样，不会影响能不能钻进一格高的洞。
 */
@Mixin(Player.class)
public abstract class ToyDimensionsMixin {
    private static final float TOY_HEIGHT = 0.68F;

    @Inject(method = "getDefaultDimensions", at = @At("RETURN"), cancellable = true)
    private void sdp$toyDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        Player self = (Player) (Object) this;
        if (!ClientToyState.isToy(self)) return;
        EntityDimensions base = cir.getReturnValue();
        if (base == null) return;
        cir.setReturnValue(base.scale(TOY_HEIGHT));
    }
}