package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static org.brahypno.noonworld.WoodBlocks.*;

@Mod.EventBusSubscriber(modid=Noonworld.MODID)
final class HuskHabitat {
    private HuskHabitat() {}

    static HuskKind site(ServerLevel level,BlockPos floor) {
        var biome=level.getBiome(floor);
        var s=level.getBlockState(floor);
        var feet=floor.above();
        if (biome.is(InterwovenWood.MARSH) && (s.is(SILT.get()) || s.is(PEAT.get()))
                && level.isWaterAt(feet) && !level.isWaterAt(feet.above(2))) return HuskKind.MIRE;
        if (level.isWaterAt(feet)) return null;
        if (biome.is(InterwovenWood.ROOTS) && s.is(ROOT_SOIL.get())) return HuskKind.BUTTRESS;
        if (biome.is(InterwovenWood.RIDGE) && s.is(SHALE_SOIL.get())) return HuskKind.SPLINTER;
        if (biome.is(InterwovenWood.FOREST) && (s.is(LEAF_MOULD.get()) || s.is(HUMUS.get()))) return HuskKind.VINE;
        return null;
    }

    @SubscribeEvent
    public static void populate(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel l)
                || !l.dimension().location().equals(WoodData.id("wood")) || l.getGameTime()%5!=2
                || l.getDifficulty()==Difficulty.PEACEFUL || !l.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        // Spread players across the 160-tick cycle, with a separate tick for each habitat.
        var players=l.players();
        for (int index=(int)(l.getGameTime()/5%32);index<players.size();index+=32) {
            var player=players.get(index);
            if (player.isSpectator()) continue;
            var r=l.random;
            var nearby=l.getEntitiesOfClass(SproutingHusk.class,player.getBoundingBox().inflate(48));
            if (nearby.size()>=5) continue;
            var center=player.blockPosition().offset(r.nextInt(51)-25,0,r.nextInt(51)-25);
            var sites=InsectLights.nearby(l,center,8,WoodBlocks::soil);
            int count=nearby.size()<4 && r.nextInt(8)==0?2:1;
            for (int n=0;n<56 && !sites.isEmpty();n++) {
                var floor=sites.get(r.nextInt(sites.size()));
                var pos=floor.above();
                if (!l.getBlockState(pos).getCollisionShape(l,pos).isEmpty()
                        || l.getNearestPlayer(pos.getX()+.5,pos.getY(),pos.getZ()+.5,24,false)!=null) continue;
                var kind=site(l,floor);
                if (kind==null) continue;
                var mob=kind.type.get().create(l);
                if (mob==null) continue;
                mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,r.nextFloat()*360,0);
                if (!l.noCollision(mob) || !l.getEntitiesOfClass(SproutingHusk.class,mob.getBoundingBox().inflate(3)).isEmpty()) continue;
                if (l.addFreshEntity(mob) && --count==0) break;
            }
        }
    }
}
