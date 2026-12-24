package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static org.brahypno.noonworld.BeastKind.*;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class BeastGameTests {
    @GameTest(template="empty")
    public static void forestMammals(GameTestHelper h) {
        var l=h.getLevel();
        for (var k:BeastKind.values()) {
            var m=k.type.get().create(l);
            h.assertTrue(m!=null && m.getMaxHealth()==k.health && m.getAttributeBaseValue(
                    net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)==k.damage,k+" attributes");
            var aspects=Aspects.species(k.type.get());
            for (var key:k.aspects) {
                var parts=key.split("/");
                h.assertTrue(aspects.getOrDefault(Aspect.valueOf(parts[0].toUpperCase(java.util.Locale.ROOT)),0)
                        ==(parts.length==1?1:Integer.parseInt(parts[1])),k+" "+key);
            }
            if (k==BLACK_CAT) {
                m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(160);
                h.assertTrue(Aspects.innate(m,Aspect.HEART)==3 && Aspects.innate(m,Aspect.GRAIL)==3,"black cat growth");
                h.assertTrue(m.prey(ROOT_MOLE.type.get().create(l)),"cat hunts root moles");
            }
            if (k.mole()) {
                m.den=new MoleBurrow(new BlockPos(100,70,44),Direction.NORTH,k==STAR_NOSED_MOLE);
                m.den.dug=4;
                CompoundTag t=new CompoundTag();
                m.addAdditionalSaveData(t);
                var copy=k.type.get().create(l);
                copy.readAdditionalSaveData(t);
                h.assertTrue(copy.den!=null && copy.den.dug==4 && copy.den.path.equals(m.den.path)
                        && copy.den.nest.equals(m.den.nest),"burrow persistence");
                if (k==STAR_NOSED_MOLE) h.assertTrue(copy.den.nest.getY()>copy.den.exit.getY(),"dry nest");
            }
            for (var insect:WoodSpecies.values()) {
                var prey=insect.type.get().create(l);
                boolean eats=switch(k) {
                    case BLACK_CAT -> !insect.worm() && !insect.bee();
                    case ROOT_MOLE -> insect==WoodSpecies.LITTER || insect==WoodSpecies.PITH;
                    case STAR_NOSED_MOLE -> insect==WoodSpecies.MUD;
                    default -> false;
                };
                h.assertTrue(m.prey(prey)==eats,k+" diet "+insect);
            }
        }
        h.succeed();
    }

    private BeastGameTests() {}

    @GameTest(template="empty")
    public static void fruitBreeding(GameTestHelper h) {
        var l=h.getLevel();
        var fruit=new net.minecraft.world.item.ItemStack(WoodBlocks.DARK_FRUIT.get(),32);
        var p=h.makeMockSurvivalPlayer();
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        p.setItemInHand(hand,fruit);
        for (var kind:values()) {
            var a=kind.type.get().create(l);
            var b=kind.type.get().create(l);
            int count=fruit.getCount();
            a.mobInteract(p,hand);
            if (kind==ROOT_HUNTER) {
                h.assertTrue(!a.isInLove() && fruit.getCount()==count,"Hunter must reject breeding fruit");
                continue;
            }
            b.mobInteract(p,hand);
            h.assertTrue(a.canMate(b) && fruit.getCount()==count-2,"Pair failed "+kind);
            var baby=(WoodBeast)a.getBreedOffspring(l,b);
            h.assertTrue(baby!=null && baby.kind==kind,"Offspring "+kind);
            baby.setBaby(true);
            int age=baby.getAge();
            baby.mobInteract(p,hand);
            h.assertTrue(baby.getAge()>age && baby.isBaby(),"Accelerated growth "+kind);
            for (var animal:java.util.List.of(a,b,baby)) {
                var tag=new CompoundTag();
                animal.addAdditionalSaveData(tag);
                h.assertTrue(animal.getOwnerUUID()==null && !tag.hasUUID("Friend") && tag.getInt("Trust")==0,
                        "Fruit changed ownership or trust");
            }
        }
        for (var k:WoodSpecies.values()) {
            var a=k.type.get().create(l);
            var b=k.type.get().create(l);
            var before=fruit.getCount();
            a.mobInteract(p,hand);
            if (k.hostile()) {
                h.assertTrue(!a.isInLove() && before==fruit.getCount(),"Hostile insect "+k);
            } else if (k.worm()) {
                var tag=new CompoundTag();
                a.addAdditionalSaveData(tag);
                h.assertTrue(!a.isInLove() && tag.getInt("Development")>0,"Larval development "+k);
            } else {
                b.mobInteract(p,hand);
                var baby=(WoodInsect)a.getBreedOffspring(l,b);
                h.assertTrue(a.canMate(b) && baby!=null && (k.bee()?baby.kind==k:baby.kind.adult()==k),"Insect offspring "+k);
                baby.setBaby(true);
                h.assertTrue(baby.isBaby()==k.bee(),"Larva has its own clock");
            }
        }
        var cat=BLACK_CAT.type.get().create(l);
        var mole=ROOT_MOLE.type.get().create(l);
        cat.setInLoveTime(100);
        mole.setInLoveTime(100);
        h.assertTrue(!cat.canMate(mole) && cat.getBreedOffspring(l,mole)==null,"Species must remain separate");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void petCommands(GameTestHelper h) {
        var l=h.getLevel();
        var owner=h.makeMockSurvivalPlayer();
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        var tag=new CompoundTag();
        tag.putUUID("Owner",owner.getUUID());
        var cat=BLACK_CAT.type.get().create(l);
        cat.readAdditionalSaveData(tag);
        cat.mobInteract(owner,hand);
        cat.addAdditionalSaveData(tag);
        h.assertTrue(tag.getBoolean("OrderedSit"),"Owner can order sit");
        var restored=BLACK_CAT.type.get().create(l);
        restored.readAdditionalSaveData(tag);
        h.assertTrue(owner.getUUID().equals(restored.getOwnerUUID()) && restored.isAlliedTo(owner),"Saved owner");
        var outsider=h.makeMockSurvivalPlayer();
        outsider.setUUID(java.util.UUID.randomUUID());
        restored.mobInteract(outsider,hand);
        restored.addAdditionalSaveData(tag);
        h.assertTrue(tag.getBoolean("OrderedSit"),"Stranger cannot release a sitting cat");
        restored.mobInteract(owner,hand);
        restored.addAdditionalSaveData(tag);
        h.assertTrue(!tag.getBoolean("OrderedSit"),"Owner can order follow");
        var moth=WoodSpecies.SPOTTED.type.get().create(l);
        cat.setLarge(false);
        moth.setLarge(false);
        h.assertTrue(cat.smallEnough(moth) && cat.prey(moth) && !cat.smallEnough(owner),"Paw size check");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void woodlandSizes(GameTestHelper h) {
        var l=h.getLevel();
        var types=new java.util.ArrayList<net.minecraft.world.entity.EntityType<? extends WoodlandMob>>();
        for (var k:BeastKind.values()) types.add(k.type.get());
        for (var k:WoodSpecies.values()) types.add(k.type.get());
        for (var type:types) {
            var mob=type.create(l);
            mob.setLarge(false);
            float width=mob.getBbWidth();
            int normal=Aspects.innate(mob,mob.largeAspect());
            var attack=net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE;
            double base=mob.getAttributeValue(attack);
            mob.setLarge(true);
            var t=new CompoundTag();
            mob.addAdditionalSaveData(t);
            var copy=type.create(l);
            copy.readAdditionalSaveData(t);
            h.assertTrue(copy.getAttributeValue(attack)==(base==0?1:base*1.5),"large damage "+type);
            h.assertTrue(Aspects.innate(copy,mob.largeAspect())==normal+1,"large aspect "+type);
            mob.setLarge(false);
            h.assertTrue(mob.getAttributeValue(attack)==base,"normal damage "+type);
            h.assertTrue(Math.abs(copy.getBbWidth()-width*1.4f)<.001 && copy.getScale()>1,"large "+type);
            if (copy instanceof WoodBeast b && b.kind.mole())
                h.assertTrue(b.getBbWidth()<1 && b.getBbHeight()<1,"burrow clearance");
        }
        h.succeed();
    }
}
