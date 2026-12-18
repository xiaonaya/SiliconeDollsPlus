package dev.anvilcraft.rg.sdp.mixin;

import dev.anvilcraft.rg.sd.entity.FakePlayer;
import dev.anvilcraft.rg.sdp.DollManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.KillCommand;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;

/**
 * /kill 的目标如果是“本体雕像”，反馈里不要再出现 xxx_doll。
 * 原版逻辑会调用 FakePlayer.kill()，这里提前换成玩家自己的名字，并触发本体死亡。
 */
@Mixin(KillCommand.class)
public abstract class KillCommandMixin {
    @Inject(method = "kill", at = @At("HEAD"), cancellable = true)
    private static void sdp$kill(CommandSourceStack source, Collection<? extends Entity> targets,
                                 CallbackInfoReturnable<Integer> cir) {
        boolean hasBody = false;
        for (Entity target : targets) {
            if (target instanceof FakePlayer fake && DollManager.isBodyDoll(fake)) {
                hasBody = true;
                break;
            }
        }
        if (!hasBody) return;

        int count = 0;
        for (Entity target : targets) {
            if (target instanceof FakePlayer fake && DollManager.isBodyDoll(fake)) {
                String name = DollManager.killBody(fake);
                if (name == null) name = DollManager.bodyName(fake);
                if (name == null) name = fake.getName().getString();
                String shown = name;
                source.sendSuccess(() -> Component.translatable(
                        "commands.kill.success.single", Component.literal(shown)), true);
                count++;
            } else {
                target.kill();
                count++;
            }
        }
        cir.setReturnValue(count);
    }
}
