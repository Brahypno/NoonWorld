package org.brahypno.noonworld;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.bounds.UndeadSpawns;

@Mod.EventBusSubscriber(modid=Noonworld.MODID)
final class DeadTrail {
    private DeadTrail() {}

    static boolean clear(ServerLevel l,BlockPos p) {
        return WoodInsect.loaded(l,p) && l.getWorldBorder().isWithinBounds(p)
                && l.getBlockState(p.below()).isFaceSturdy(l,p.below(),Direction.UP)
                && l.getFluidState(p).isEmpty() && l.getBlockState(p).getCollisionShape(l,p).isEmpty()
                && l.getBlockState(p.above()).getCollisionShape(l,p.above()).isEmpty();
    }

    static List<BlockPos> trace(ServerLevel l,BlockPos origin,Direction forward) {
        var path=new ArrayList<BlockPos>();
        path.add(origin.immutable());
        extend(l,path,forward.getOpposite());
        Collections.reverse(path);
        extend(l,path,forward);
        return path;
    }

    // Follow connected ground. A step down must still have support directly underneath.
    private static void extend(ServerLevel l,List<BlockPos> path,Direction forward) {
        outer:for (int i=0;i<8;i++) {
            var last=path.get(path.size()-1);
            for (var dir:List.of(forward,forward.getClockWise(),forward.getCounterClockWise())) {
                for (int dy:new int[]{0,1,-1}) {
                    var p=last.relative(dir).above(dy);
                    if (path.contains(p) || !clear(l,p)) continue;
                    if (dy>0 && !l.isEmptyBlock(last.above(2)) || dy<0 && !l.isEmptyBlock(p.above(2))) continue;
                    path.add(p);
                    continue outer;
                }
            }
            break;
        }
    }

    // NaturalSpawner checks the selected entry again for each pack member by identity.
    private static final class Entry {
        static final MobSpawnSettings.SpawnerData LOST=new MobSpawnSettings.SpawnerData(LostDead.TYPE.get(),95,1,4);
    }

    @SubscribeEvent
    public static void candidates(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory()!=MobCategory.MONSTER || !(event.getLevel() instanceof ServerLevel level)
                || !level.dimension().location().equals(WoodData.id("wood"))) return;
        var biome=level.getBiome(event.getPos());
        if (biome.is(InterwovenWood.FOREST) || biome.is(InterwovenWood.ROOTS) || biome.is(InterwovenWood.RIDGE))
            event.addSpawnerData(Entry.LOST);
    }

    static void placements(SpawnPlacementRegisterEvent event) {
        event.register(LostDead.TYPE.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type,level,reason,pos,random)-> {
                    if (level.getDifficulty()==Difficulty.PEACEFUL || !Mob.checkMobSpawnRules(type,level,reason,pos,random))
                        return false;
                    if (reason!=MobSpawnType.NATURAL) return true;
                    if (level instanceof ServerLevel server && UndeadSpawns.ignoresLight(server,type,pos)) return true;
                    // The Wood dimension fixes its monster light threshold at zero. Use the
                    // Overworld's 0..7 darkness roll here so moonlit paths remain eligible.
                    return level.getBrightness(LightLayer.BLOCK,pos)==0
                            && level.getBrightness(LightLayer.SKY,pos)<=random.nextInt(32)
                            && level.getMaxLocalRawBrightness(pos)<=random.nextInt(8);
                }, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }
}
