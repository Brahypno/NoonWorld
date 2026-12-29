package org.brahypno.noonworld.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import org.brahypno.noonworld.bounds.Bounds;
import org.brahypno.noonworld.bounds.UndeadSpawns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NaturalSpawner.class)
abstract class UndeadSpawning {
    // Use a fresh random origin and the same density, local and global budgets
    // as the first round. The final position may be across a biome or structure edge.
    @Inject(method = "spawnForChunk", at = @At("RETURN"))
    private static void noonworld$secondRound(ServerLevel level, LevelChunk chunk, NaturalSpawner.SpawnState state,
            boolean friendly, boolean hostile, boolean persistent, CallbackInfo ci) {
        if (level.dimension() != Bounds.LEVEL) return;
        var budget = (SpawnBudget) (Object) state;
        for (var category : UndeadSpawns.categories()) {
            if (!(category.isFriendly() ? friendly : hostile) || category.isPersistent() && !persistent
                    || !budget.noonworld$available(category, chunk.getPos())) continue;
            NaturalSpawner.spawnCategoryForChunk(category, level, chunk,
                    (type, pos, source) -> UndeadSpawns.extra(level, type, pos)
                            && budget.noonworld$allows(type, pos, source), budget::noonworld$count);
        }
    }
}
