package org.brahypno.noonworld.bounds;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Noonworld;

@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class PackAnimals {
    private static final String HOME = "noonworld:pen_center";
    private static final String ROTATED = "noonworld:pen_rotated";
    private static final String AWAY = "noonworld:away";
    static final String LOADED = "noonworld:packed";
    private static final int RANGE = 64;

    private PackAnimals() {}

    public static boolean guarded(AbstractHorse horse) {
        return Caravan.packAnimal(horse);
    }

    static void loadCargo(ServerLevel level, AbstractHorse horse) {
        var data = horse.getPersistentData();
        if (data.getBoolean(LOADED)) return;
        data.putBoolean(LOADED, true);
        if (!(horse instanceof AbstractChestedHorse pack) || !pack.hasChest()) return;
        // Existing worlds may already have player cargo. Never overwrite any of it.
        for (int i = 0; i < 15; i++) if (!horse.getSlot(500 + i).get().isEmpty()) return;
        String cargo = horse instanceof Llama llama
                ? llama.getSwag() == net.minecraft.world.item.DyeColor.ORANGE ? "materials" : "provisions" : "valuables";
        var table = level.getServer().getLootData().getLootTable(BoundsData.id("chests/pack_" + cargo));
        var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, horse.position())
                .create(LootContextParamSets.CHEST);
        var stacks = table.getRandomItems(params);
        // The structure spawn pass can roll strength one. Fit the staple and
        // two pairs of specialties into the three slots of a small pannier.
        if (horse instanceof Llama llama && llama.getStrength() == 1 && stacks.size() == 6) {
            for (int i = 0; i < 3; i++) horse.getSlot(500 + i).set(stacks.get(i * 2).copyWithCount(2));
            return;
        }
        int slot = 500;
        for (var stack : stacks) {
            if (!horse.getSlot(slot++).set(stack)) break;
        }
    }

    static boolean outside(ServerLevel level, AbstractHorse horse, BlockPos home) {
        return level.dimension() != Bounds.LEVEL || !home.closerToCenterThan(horse.position(), RANGE);
    }

    static BlockPos home(AbstractHorse horse, ServerLevel level) {
        var data = horse.getPersistentData();
        if (!data.contains(HOME)) {
            if (!data.contains(MarketRoster.POST)) return null;
            var post = BlockPos.of(data.getLong(MarketRoster.POST));
            if (!Bounds.loaded(level, post, 0)) return null;
            var structure = level.structureManager().getStructureWithPieceAt(post, Caravan.CAMP);
            if (!structure.isValid()) return null;
            data.putBoolean(ROTATED, structure.getBoundingBox().getXSpan() < structure.getBoundingBox().getZSpan());
            data.putLong(HOME, structure.getBoundingBox().getCenter().atY(post.getY()).asLong());
        }
        return BlockPos.of(data.getLong(HOME));
    }

    @SubscribeEvent
    public static void watch(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof AbstractHorse horse) || !(horse.level() instanceof ServerLevel current)
                || !guarded(horse) || !horse.isAlive() || (horse.tickCount > 1 && horse.tickCount % 10 != 0)) return;
        var level = current.getServer().getLevel(Bounds.LEVEL);
        if (level == null) return;
        var home = home(horse, level);
        if (home == null) return;
        var data = horse.getPersistentData();
        if (data.getBoolean(AWAY)) {
            var roster = MarketRoster.get(level);
            if (!roster.missing(horse.getUUID())) {
                release(horse);
                return;
            }
            if (!outside(current, horse, home)) {
                roster.returned(horse.getUUID());
                cancelDeparture(horse);
            }
        }
        if (outside(current, horse, home)) {
            if (!data.getBoolean(AWAY)) {
                MarketRoster.get(level).missing(horse, home, level.getGameTime());
                data.putBoolean(AWAY, true);
            }
            return;
        }
        var handler = horse.getLeashHolder() instanceof ServerPlayer holder ? holder : horse.getFirstPassenger();
        if (!(handler instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) return;
        var offset = horse.blockPosition().subtract(home);
        boolean eastWest = data.getBoolean(ROTATED);
        if (Math.abs(offset.getX()) > (eastWest ? 23 : 27) || Math.abs(offset.getZ()) > (eastWest ? 27 : 23)) {
            theft(horse, player);
        } else if (horse.tickCount % 40 == 0) {
            for (var guard : guards(level, home)) guard.inspect(player);
        }
    }

    private static java.util.List<MarketGuard> guards(ServerLevel level, BlockPos home) {
        return level.getEntitiesOfClass(MarketGuard.class, new AABB(home).inflate(RANGE),
                guard -> guard.getTags().contains(Caravan.MEMBER)
                        && home.closerThan(guard.getRestrictCenter(), 26));
    }

    public static void theft(AbstractHorse horse, ServerPlayer player) {
        if (!guarded(horse) || player.isCreative() || player.isSpectator()
                || player.level().dimension() != Bounds.LEVEL) return;
        var home = home(horse, player.serverLevel());
        if (home == null || !home.closerToCenterThan(player.position(), RANGE)) return;
        for (var guard : guards(player.serverLevel(), home)) guard.pursue(player, home);
    }

    static void release(AbstractHorse horse) {
        horse.removeTag(Caravan.MEMBER);
        var data = horse.getPersistentData();
        data.remove(MarketRoster.POST);
        data.remove(HOME);
        data.remove(ROTATED);
        data.remove(AWAY);
    }

    static void cancelDeparture(AbstractHorse horse) {
        horse.getPersistentData().remove(AWAY);
    }

    static boolean missing(AbstractHorse horse) {
        return horse.getPersistentData().getBoolean(AWAY);
    }
}
