package dev.anvilcraft.rg.sdp.mixin;

import dev.anvilcraft.rg.sd.entity.FakePlayer;
import dev.anvilcraft.rg.sdp.DollManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 附身时留在原地的本体雕像（假人）不应该被驯服的宠物当成攻击目标。
 * 否则玩家在假人身体里打一下狗，狗会把本体雕像也一起咬。
 */
@Mixin(Mob.class)
public abstract class MobTargetMixin {
    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void sdp$setTarget(LivingEntity target, CallbackInfo ci) {
        Object self = (Object) this;
        if (!(self instanceof TamableAnimal pet) || !pet.isTame()) return;
        if (target instanceof FakePlayer fake && DollManager.isPossessed(fake.getUUID())) {
            ci.cancel();
        }
    }
}
