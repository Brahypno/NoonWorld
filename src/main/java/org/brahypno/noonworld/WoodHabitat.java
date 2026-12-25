package org.brahypno.noonworld;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static org.brahypno.noonworld.WoodBlocks.*;
import static org.brahypno.noonworld.WoodSpecies.*;

@Mod.EventBusSubscriber(modid = Noonworld.MODID)
final class WoodHabitat {
    static boolean substrate(WoodSpecies kind, BlockState floor) {
        return switch(kind) {
            case LITTER -> floor.is(LEAF_MOULD.get()) || floor.is(HUMUS.get()) || floor.is(ROOT_SOIL.get());
            case MUD -> floor.is(SILT.get());
            case PITH -> floor.is(ARCHROOT.stem().get()) || floor.is(ROOTLING.stem().get())
                    || floor.is(CLIFFWOOD.stem().get()) || floor.is(WINDPINE.stem().get());
            case SAW -> floor.is(ROOT_SOIL.get()) || floor.is(SHALE_SOIL.get());
            default -> false;
        };
    }

    private static boolean matches(WoodSpecies kind, BlockState s) {
        if (kind.worm()) return substrate(kind,s);
        if (kind.bee()) return kind.accepts(s.getBlock()) && !s.is(DARK_FRUIT.get());
        return switch(kind) {
            case SPOTTED -> s.getBlock() instanceof LeavesBlock;
            case SILK -> s.is(BELL_BLOOM.get()) || s.is(SILK_VINE.get());
            case RIPPLE -> s.is(CRESCENT_PAD.get()) || s.is(WATER_CUP.get());
            case PIERCER -> s.is(SCARWOOD.stem().get()) || s.is(VEILWOOD.stem().get());
            default -> false;
        };
    }

    private static boolean allowed(WoodSpecies kind, ServerLevel level, BlockPos pos) {
        var biome=level.getBiome(pos);
        if (biome.is(InterwovenWood.FOREST)) return kind==SPOTTED || kind==SILK || kind==PIERCER || kind==BELL || kind==LITTER;
        if (biome.is(InterwovenWood.MARSH)) return kind==SPOTTED || kind==RIPPLE || kind==PIERCER || kind==MOSS || kind==MUD;
        if (biome.is(InterwovenWood.ROOTS) || biome.is(InterwovenWood.RIDGE))
            return kind==SPOTTED || kind==MARROW || kind==PITH || kind==SAW || kind==LITTER && biome.is(InterwovenWood.ROOTS);
        return false;
    }

    @SubscribeEvent
    public static void populate(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || !level.dimension().location().equals(WoodData.id("wood")) || level.getGameTime()%5!=0
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        // Spread players across the 100-tick cycle, with a separate tick for each habitat.
        var players=level.players();
        for (int index=(int)(level.getGameTime()/5%20);index<players.size();index+=20) {
            var player=players.get(index);
            if (player.isSpectator()) continue;
            var r=level.random;
            var pos=player.blockPosition().offset(r.nextInt(49)-24,0,r.nextInt(49)-24);
            if (!WoodInsect.loaded(level,pos)) continue;
            var local=level.getEntitiesOfClass(WoodInsect.class,player.getBoundingBox().inflate(36));
            if (local.size()>=48) continue;
            List<WoodSpecies> options=new ArrayList<>();
            int total=0;
            for (var kind:WoodSpecies.values()) {
                if (!allowed(kind,level,pos) || kind.hostile() && level.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL)
                    continue;
                options.add(kind);
                total+=kind.weight;
            }
            if (total==0) continue;
            int roll=r.nextInt(total);
            for (var kind:options) {
                if ((roll-=kind.weight)<0) {
                    // A full population skips its roll. Redistributing it would make rare
                    // insects inevitable as soon as the common species reach their caps.
                    int remaining = kind.max - (int) local.stream().filter(i -> i.kind==kind).count();
                    if (remaining>0) populate(level,pos,kind,Math.min(remaining,48-local.size()));
                    break;
                }
            }
        }
    }

    static int populate(ServerLevel level, BlockPos center, WoodSpecies kind, int cap) {
        var sites=InsectLights.nearby(level,center,16,s -> matches(kind,s));
        if (sites.isEmpty()) return 0;
        var r=level.random;
        for (int trial=0;trial<Math.min(20,sites.size());trial++) {
            var base=sites.get(r.nextInt(sites.size()));
            if (!allowed(kind,level,base) || level.getNearestPlayer(base.getX(),base.getY(),base.getZ(),8,false)!=null) continue;
            if (kind==SAW && !substrate(kind,level.getBlockState(base.below()))) continue;
            if (kind==MUD && (!level.isWaterAt(base.above()) || level.isWaterAt(base.above(3)))) continue;
            BlockPos nest=null;
            if (kind.bee()) {
                var existing=InsectLights.nearby(level,base,10,s->s.is(Blocks.BEE_NEST));
                if (!existing.isEmpty()) {
                    nest=existing.get(0);
                    if (!flowers(sites,base,nest)) continue;
                }
                else {
                    if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) continue;
                    var anchors=InsectLights.nearby(level,base,8,s -> kind==MOSS ? s.is(PEAT.get()) || s.is(VELVET_MOSS.get()) :
                            kind==BELL ? s.is(TIERWOOD.stem().get()) || s.is(SCARWOOD.stem().get()) :
                            substrate(PITH,s));
                    for (var anchor:anchors) {
                        var p=kind==MOSS ? anchor.above() : anchor.below();
                        if (level.isEmptyBlock(p) && level.isEmptyBlock(p.south()) && flowers(sites,base,p)) {
                            nest=p;
                            break;
                        }
                    }
                    if (nest==null) continue;
                }
            }
            int group=Math.min(cap,kind.min+r.nextInt(kind.max-kind.min+1)), count=0;
            for (int i=0;i<group*5 && count<group;i++) {
                var pos=kind.worm()?base.above():base.offset(r.nextInt(5)-2,kind==SPOTTED?-1:kind==RIPPLE?1:r.nextInt(3)-1,r.nextInt(5)-2);
                if (kind.worm() && i>0) pos=pos.offset(r.nextInt(5)-2,0,r.nextInt(5)-2);
                if (kind.worm() && !substrate(kind,level.getBlockState(pos.below()))) continue;
                if (pos.equals(nest) || !WoodInsect.loaded(level,pos)) continue;
                if (kind==MUD ? !level.isWaterAt(pos) : !level.getBlockState(pos).getCollisionShape(level,pos).isEmpty()) continue;
                var mob=kind.type.get().create(level);
                if (mob==null) break;
                mob.home=nest;
                mob.moveTo(pos.getX()+.5,pos.getY()+.03,pos.getZ()+.5,r.nextFloat()*360,0);
                if (level.noCollision(mob) && level.getEntitiesOfClass(WoodInsect.class,mob.getBoundingBox()).isEmpty()
                        && level.addFreshEntity(mob)) count++;
            }
            if (count>0) {
                if (nest!=null && level.isEmptyBlock(nest))
                    level.setBlockAndUpdate(nest,Blocks.BEE_NEST.defaultBlockState().setValue(BeehiveBlock.FACING,Direction.SOUTH));
                return count;
            }
        }
        return 0;
    }

    private static boolean flowers(List<BlockPos> sites, BlockPos first, BlockPos nest) {
        return sites.stream().anyMatch(p -> p.distSqr(first)>=4 && p.distSqr(first)<=144 && p.distSqr(nest)<=256);
    }

    @SubscribeEvent
    public static void harvest(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !event.getItemStack().is(Items.GLASS_BOTTLE)
                && !event.getItemStack().is(Items.SHEARS)) return;
        var pos=event.getPos();
        var state=level.getBlockState(pos);
        if (!state.is(Blocks.BEE_NEST) || state.getValue(BeehiveBlock.HONEY_LEVEL)<5) return;
        boolean smoke=CampfireBlock.isSmokeyPos(level,pos);
        for (var bee:level.getEntitiesOfClass(WoodInsect.class,new AABB(pos).inflate(smoke?3:6))) {
            if (pos.equals(bee.home) && (!smoke || bee.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos))>1))
                bee.retaliate(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void disturb(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var pos=event.getPos();
        for (var mob:level.getEntitiesOfClass(WoodInsect.class,new AABB(pos).inflate(8))) {
            if (pos.equals(mob.home) || mob.kind.worm() && pos.distSqr(mob.blockPosition())<=4
                    && substrate(mob.kind,event.getState())
                    || mob.kind==RIPPLE && event.getState().is(CRESCENT_PAD.get())) mob.retaliate(event.getPlayer());
        }
    }

    private WoodHabitat() {}
}
