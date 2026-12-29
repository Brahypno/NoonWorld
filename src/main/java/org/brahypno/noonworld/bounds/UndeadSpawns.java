package org.brahypno.noonworld.bounds;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.brahypno.noonworld.Noonworld;

@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class UndeadSpawns {
    private static final ResourceKey<Structure> COURT = ResourceKey.create(Registries.STRUCTURE,
            BoundsData.id("funerary_court"));
    private static final ResourceKey<Structure> FORECOURT = ResourceKey.create(Registries.STRUCTURE,
            BoundsData.id("white_forecourt"));
    private static final TagKey<EntityType<?>> BOSSES = tag("c:bosses");
    private static final List<TagKey<EntityType<?>>> UNDEAD = List.of(
            tag("minecraft:undead"), tag("forge:undead"), tag("c:undead"));
    private static final Map<MobCategory, List<SpawnerData>> POOL = new EnumMap<>(MobCategory.class);
    private static final Set<EntityType<?>> TYPES = new HashSet<>();

    private UndeadSpawns() {}

    private static TagKey<EntityType<?>> tag(String name) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(name));
    }

    private static boolean boss(EntityType<?> type) {
        return type == EntityType.WITHER || type == EntityType.ENDER_DRAGON
                || type.is(Tags.EntityTypes.BOSSES) || type.is(BOSSES);
    }

    // Some mods give their bosses a health bar without supplying a boss tag.
    private static boolean hasBossBar(Class<?> kind) {
        for (Class<?> c = kind; c != null && c != Mob.class; c = c.getSuperclass())
            for (var field : c.getDeclaredFields())
                if (BossEvent.class.isAssignableFrom(field.getType())) return true;
        return false;
    }

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        POOL.clear();
        TYPES.clear();
        var level = event.getServer().getLevel(Bounds.LEVEL);
        if (level == null) return;
        // MobType is instance data in 1.20.1. Probe once, never insert the probe
        // into a world, and reuse the same SpawnerData for vanilla identity checks.
        for (var type : ForgeRegistries.ENTITY_TYPES.getValues()) {
            var category = type.getCategory();
            if (category == MobCategory.MISC || !type.canSummon() || !type.canSerialize() || boss(type)) continue;
            try {
                if (!(type.create(level) instanceof Mob mob)
                        || mob.getMobType() != MobType.UNDEAD && UNDEAD.stream().noneMatch(type::is)
                        || hasBossBar(mob.getClass())) continue;
                TYPES.add(type);
                int weight = category == MobCategory.MONSTER ? 2 : 1;
                POOL.computeIfAbsent(category, key -> new ArrayList<>()).add(new SpawnerData(type, weight, 1, 1));
            } catch (RuntimeException | LinkageError error) {
                LogUtils.getLogger().warn("Cannot classify {} for the White Field", type, error);
            }
        }
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        POOL.clear();
        TYPES.clear();
    }

    public static Set<MobCategory> categories() {
        return POOL.keySet();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void candidates(LevelEvent.PotentialSpawns event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Bounds.LEVEL) return;
        var entries = POOL.get(event.getMobCategory());
        if (entries == null || !Bounds.whiteField(level, event.getPos())) return;
        var present = new HashSet<EntityType<?>>();
        for (var entry : List.copyOf(event.getSpawnerDataList())) {
            if (boss(entry.type)) event.removeSpawnerData(entry);
            else present.add(entry.type);
        }
        for (var entry : entries) {
            if (!present.contains(entry.type) && !boss(entry.type)) event.addSpawnerData(entry);
        }
    }

    public static boolean ignoresLight(ServerLevel level, EntityType<?> type, BlockPos pos) {
        return level.dimension() == Bounds.LEVEL && TYPES.contains(type) && !boss(type)
                && level.structureManager().getStructureWithPieceAt(pos, FORECOURT).isValid();
    }

    // A mob normally summoned by another entity may have no registered
    // placement. Don't let it materialize in mid-air or in fluid.
    @SubscribeEvent
    public static void placement(MobSpawnEvent.PositionCheck event) {
        var mob = event.getEntity();
        if (event.getSpawnType() != MobSpawnType.NATURAL || !(mob.level() instanceof ServerLevel level)
                || !TYPES.contains(mob.getType()) || !Bounds.whiteField(level, mob.blockPosition())
                || SpawnPlacements.getPlacementType(mob.getType()) != SpawnPlacements.Type.NO_RESTRICTIONS) return;
        var pos = mob.blockPosition();
        if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                || !level.getFluidState(pos).isEmpty()
                || mob.getType().getCategory() == MobCategory.MONSTER
                        && !ignoresLight(level, mob.getType(), pos)
                        && !Monster.isDarkEnoughToSpawn(level, pos, level.random))
            event.setResult(Event.Result.DENY);
    }

    public static boolean extra(ServerLevel level, EntityType<?> type, BlockPos pos) {
        if (!TYPES.contains(type) || boss(type)) return false;
        return Bounds.whiteField(level, pos)
                || level.structureManager().getStructureWithPieceAt(pos, COURT).isValid();
    }
}
