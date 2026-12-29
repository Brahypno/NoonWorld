package org.brahypno.noonworld.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.LevelAccessor;
import org.brahypno.noonworld.bounds.UndeadSpawns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PathfinderMob.class)
abstract class ForecourtPosition {
    // PathfinderMob also rejects negative walk scores during placement. Only
    // discount Monster's light cost here, leaving actual pathfinding untouched.
    @Inject(method = "checkSpawnRules", at = @At("RETURN"), cancellable = true)
    private void noonworld$lightCost(LevelAccessor world, MobSpawnType reason, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() || reason != MobSpawnType.NATURAL
                || !(world instanceof ServerLevel level) || !((Object) this instanceof Monster monster)) return;
        var pos = monster.blockPosition();
        if (UndeadSpawns.ignoresLight(level, monster.getType(), pos)
                && monster.getWalkTargetValue(pos, level) == -level.getPathfindingCostFromLightLevels(pos)) {
            result.setReturnValue(true);
        }
    }
}
