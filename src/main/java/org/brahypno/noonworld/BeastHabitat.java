package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static org.brahypno.noonworld.BeastKind.*;
import static org.brahypno.noonworld.WoodBlocks.*;

@Mod.EventBusSubscriber(modid=Noonworld.MODID)
final class BeastHabitat {
    private BeastHabitat() {}

    @SubscribeEvent
    public static void populate(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel l)
                || !l.dimension().location().equals(WoodData.id("wood")) || l.getGameTime()%5!=1
                || !l.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        // Spread players across the 120-tick cycle, with a separate tick for each habitat.
        var players=l.players();
        for (int index=(int)(l.getGameTime()/5%24);index<players.size();index+=24) {
            var player=players.get(index);
            if (player.isSpectator()) continue;
            var r=l.random;
            var center=player.blockPosition().offset(r.nextInt(49)-24,0,r.nextInt(49)-24);
            if (!WoodInsect.loaded(l,center)) continue;
            var biome=l.getBiome(center);
            int roll=r.nextInt(12);
            var kind=roll<2?BLACK_CAT:roll<5?FRUIT_BEAST:roll<(biome.is(InterwovenWood.ROOTS)?9:7)?
                    ROOT_HUNTER:biome.is(InterwovenWood.MARSH)?STAR_NOSED_MOLE:ROOT_MOLE;
            if (kind==ROOT_HUNTER && l.getDifficulty()==Difficulty.PEACEFUL) continue;
            var local=l.getEntitiesOfClass(WoodBeast.class,player.getBoundingBox().inflate(44));
            if (local.size()>=12 || local.stream().filter(b->b.kind==kind).count()>=(kind.mole()?4:kind==FRUIT_BEAST?5:1)) continue;
            if (kind==BLACK_CAT && r.nextBoolean()) {
                var hides=InsectLights.nearby(l,center,16,s->s.is(LOOSE_BARK.get()));
                if (!hides.isEmpty() && spawnInHollow(l,hides.get(r.nextInt(hides.size())))) continue;
            }
            var sites=InsectLights.nearby(l,center,13,s->switch(kind) {
                case ROOT_MOLE -> s.is(ROOT_SOIL.get()) || s.is(SHALE_SOIL.get());
                case STAR_NOSED_MOLE -> s.is(PEAT.get());
                case ROOT_HUNTER -> s.is(BlockTags.LOGS);
                case FRUIT_BEAST -> s.is(DARK_FRUIT.get());
                case BLACK_CAT -> soil(s);
            });
            for (int n=0;n<36 && !sites.isEmpty();n++) {
                var p=sites.get(r.nextInt(sites.size()));
                if (kind==FRUIT_BEAST || kind==ROOT_HUNTER) {
                    p=p.offset(r.nextInt(5)-2,0,r.nextInt(5)-2);
                    if (!WoodInsect.loaded(l,p)) continue;
                    for (int i=0;i<5 && !soil(l.getBlockState(p));i++) p=p.below();
                }
                if (!soil(l.getBlockState(p)) || !l.getBlockState(p.above()).getCollisionShape(l,p.above()).isEmpty()) continue;
                var at=l.getBiome(p);
                if (kind==BLACK_CAT && at.is(InterwovenWood.MARSH)
                        || kind==STAR_NOSED_MOLE && !at.is(InterwovenWood.MARSH)
                        || kind==ROOT_MOLE && !at.is(InterwovenWood.ROOTS) && !at.is(InterwovenWood.RIDGE)) continue;
                var pos=p.above();
                if (l.getNearestPlayer(pos.getX(),pos.getY(),pos.getZ(),10,false)!=null) continue;
                var burrow=kind.mole()?MoleBurrow.plan(l,pos,kind==STAR_NOSED_MOLE):null;
                if (kind.mole() && burrow==null) continue;
                int count=kind==FRUIT_BEAST?2+r.nextInt(2):kind==ROOT_MOLE?1+r.nextInt(3):kind==STAR_NOSED_MOLE?1+r.nextInt(2):1;
                for (int i=0;i<Math.min(count,12-local.size());i++) {
                    var spot=i==0?pos:pos.offset(i==1?-1:1,0,0);
                    if (!WoodInsect.loaded(l,spot) || !soil(l.getBlockState(spot.below()))) continue;
                    var b=kind.type.get().create(l);
                    if (b==null) break;
                    b.moveTo(spot.getX()+.5,spot.getY(),spot.getZ()+.5,r.nextFloat()*360,0);
                    b.den=burrow;
                    if (!l.noCollision(b) || !l.getEntitiesOfClass(WoodBeast.class,b.getBoundingBox()).isEmpty()) continue;
                    if (i>0 && burrow!=null) {
                        b.den=new MoleBurrow(burrow.start,burrow.facing,kind==STAR_NOSED_MOLE);
                        b.roam=210;
                    }
                    l.addFreshEntity(b);
                }
                break;
            }
        }
    }

    private static boolean spawnInHollow(ServerLevel l,BlockPos mark) {
        var hollow=InscribedHollow.fromMark(mark,l.getBlockState(mark));
        var pos=hollow.center();
        if (!DeadTrail.clear(l,pos) || l.getNearestPlayer(pos.getX()+.5,pos.getY(),pos.getZ()+.5,10,false)!=null)
            return false;
        var cat=BLACK_CAT.type.get().create(l);
        if (cat==null) return false;
        cat.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,hollow.front().toYRot(),0);
        return l.noCollision(cat) && l.getEntitiesOfClass(WoodBeast.class,cat.getBoundingBox()).isEmpty()
                && l.addFreshEntity(cat);
    }

    @SubscribeEvent
    public static void disturb(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel l)) return;
        var p=event.getPos();
        for (var b:l.getEntitiesOfClass(WoodBeast.class,new AABB(p).inflate(9)))
            if (b.den!=null && b.den.nest.distSqr(p)<=1) b.defend(event.getPlayer());
    }

    @SubscribeEvent
    public static void seal(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel l) || !(event.getEntity() instanceof net.minecraft.world.entity.player.Player player)) return;
        var p=event.getPos();
        for (var b:l.getEntitiesOfClass(WoodBeast.class,new AABB(p).inflate(9)))
            if (b.den!=null && (b.den.path.contains(p) || b.den.exit.above().equals(p))) b.defend(player);
    }
}
