package org.brahypno.noonworld;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Noonworld.MODID)
@PrefixGameTestTemplate(false)
public final class HuskGameTests {
    private HuskGameTests() {}

    @GameTest(template="empty")
    public static void undeadProfiles(GameTestHelper h) {
        for (var k:HuskKind.values()) {
            var mob=k.type.get().create(h.getLevel());
            var a=Aspects.species(k.type.get());
            h.assertTrue(mob.getMobType()==MobType.UNDEAD && mob.getMaxHealth()==k.health &&
                    mob.getAttributeValue(Attributes.ATTACK_DAMAGE)==k.damage,k+" attributes");
            int winter=k.health>=40?3:2;
            h.assertTrue(a.getOrDefault(Aspect.WINTER,0)==winter && !a.containsKey(Aspect.HEART)
                    && Aspects.innate(mob,Aspect.WINTER)==winter,k+" undead health "+a);
            for (var key:k.aspects) {
                var parts=key.split("/");
                var aspect=Aspect.valueOf(parts[0].toUpperCase(java.util.Locale.ROOT));
                h.assertTrue(a.getOrDefault(aspect,0)==Integer.parseInt(parts[1]),k+" "+key);
            }
            h.assertTrue(a.getOrDefault(Aspect.EDGE,0)==switch(k) {
                case BUTTRESS -> 2;
                case SPLINTER -> 4;
                default -> 1;
            },k+" edge");
        }
        h.succeed();
    }

    @GameTest(template="empty")
    public static void finalRooting(GameTestHelper h) {
        var l=h.getLevel();
        var mob=HuskKind.VINE.type.get().create(l);
        h.assertTrue(mob.phase()==SproutingHusk.Phase.BURIED,"Spawn dormant");
        var t=new CompoundTag();
        mob.addAdditionalSaveData(t);
        h.assertTrue(t.getInt("RootLife")>=1800 && t.getInt("RootLife")<=3000,"Active lifetime");
        var floor=new net.minecraft.core.BlockPos(1,1,1);
        h.setBlock(floor,WoodBlocks.HUMUS.get());
        mob.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(floor.above())));
        t.putBoolean("Uprooted",true);
        t.putInt("RootLife",2);
        mob.readAdditionalSaveData(t);
        l.addFreshEntity(mob);
        h.runAfterDelay(46,()->{
            h.assertTrue(mob.phase()==SproutingHusk.Phase.SPENT && mob.getTarget()==null,"Permanently rooted "+mob.phase());
            var saved=new CompoundTag();
            mob.addAdditionalSaveData(saved);
            var restored=HuskKind.VINE.type.get().create(l);
            restored.readAdditionalSaveData(saved);
            h.assertTrue(restored.phase()==SproutingHusk.Phase.SPENT,"Spent remains after reload");
            mob.discard();
            h.succeed();
        });
    }
}
