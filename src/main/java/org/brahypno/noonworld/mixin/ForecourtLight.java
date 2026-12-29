package org.brahypno.noonworld.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;
import org.brahypno.noonworld.bounds.UndeadSpawns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Monster.class)
abstract class ForecourtLight {
    @Inject(method = "checkMonsterSpawnRules", at = @At("HEAD"), cancellable = true)
    private static void noonworld$forecourt(EntityType<? extends Monster> type, ServerLevelAccessor world,
            MobSpawnType reason, BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> result) {
        if (reason == MobSpawnType.NATURAL && world instanceof ServerLevel level
                && UndeadSpawns.ignoresLight(level, type, pos)) {
            result.setReturnValue(Monster.checkAnyLightMonsterSpawnRules(type, world, reason, pos, random));
        }
    }
}
