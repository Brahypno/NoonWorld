package org.brahypno.noonworld.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import org.brahypno.noonworld.bounds.Bounds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
abstract class WhiteFieldSun {
    @Inject(method = "isSunBurnTick", at = @At("HEAD"), cancellable = true)
    private void noonworld$overcast(CallbackInfoReturnable<Boolean> result) {
        Mob mob = (Mob) (Object) this;
        if (mob.getMobType() == MobType.UNDEAD && Bounds.whiteField(mob.level(), mob.blockPosition())) {
            result.setReturnValue(false);
        }
    }
}
