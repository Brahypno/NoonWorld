package org.brahypno.noonworld.bounds;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Noonworld;

/** Track deaths, sales and confirmed departures. Chunk unload alone never vacates a post. */
@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class MarketRoster extends SavedData {
    static final String POST = "noonworld:stall";
    private final List<CompoundTag> vacancies = new ArrayList<>();

    private static boolean vendor(Mob mob) {
        return mob instanceof Villager && (mob.getTags().contains("noonworld.guide")
                || mob.getTags().contains("noonworld.trader"));
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Bounds.LEVEL
                || !(event.getEntity() instanceof Mob mob)) return;
        if ((vendor(mob) || Caravan.packAnimal(mob)) && !mob.getPersistentData().contains(POST))
            mob.getPersistentData().putLong(POST, mob.blockPosition().asLong());
        if (mob instanceof AbstractHorse horse && Caravan.packAnimal(horse)) PackAnimals.loadCargo(level, horse);
        if (mob instanceof Villager trader && mob.getTags().contains(Caravan.MEMBER))
            Caravan.init(trader, level, BlockPos.of(mob.getPersistentData().getLong(POST)));
        if (mob instanceof MarketGuard guard && !guard.hasRestriction())
            guard.restrictTo(guard.blockPosition(), MarketGuard.POST_RADIUS);
        if (mob instanceof SabreLeopard cat && !cat.hasRestriction())
            cat.restrictTo(cat.blockPosition(), SabreLeopard.RADIUS);
        if ((mob instanceof SabreLeopard || mob instanceof MarketGuard guard && guard.isLegion())
                && mob.getTeam() == null) {
            var board = level.getScoreboard();
            var team = board.getPlayerTeam("nw_gate_legion");
            if (team == null) {
                team = board.addPlayerTeam("nw_gate_legion");
                team.setAllowFriendlyFire(false);
            }
            // Vanilla's PUSH_OWN_TEAM filters out collisions between allies.
            if (team.getCollisionRule() != net.minecraft.world.scores.Team.CollisionRule.PUSH_OWN_TEAM)
                team.setCollisionRule(net.minecraft.world.scores.Team.CollisionRule.PUSH_OWN_TEAM);
            board.addPlayerToTeam(mob.getScoreboardName(), team);
        }
    }

    // Keep stallholders close enough to find again, without interrupting a trade,
    // a raid, a flight from danger or their nightly rest.
    @SubscribeEvent
    public static void returnToStall(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Villager villager) || !(villager.level() instanceof ServerLevel level)
                || level.dimension() != Bounds.LEVEL || (villager.tickCount + villager.getId()) % 60 != 0
                || villager.isTrading() || villager.isSleeping() || villager.isPassenger()
                || !vendor(villager) || !villager.getPersistentData().contains(POST)) return;
        boolean camp = villager.getTags().contains(Caravan.MEMBER);
        if (camp) Caravan.restock(villager, level.getGameTime());
        Brain<Villager> brain = villager.getBrain();
        if (!brain.isActive(Activity.IDLE) && !brain.isActive(Activity.WORK) && !brain.isActive(Activity.MEET)) return;
        BlockPos post = BlockPos.of(villager.getPersistentData().getLong(POST));
        if (!post.closerToCenterThan(villager.position(), camp ? 3 : 8) && Bounds.loaded(level, post, 0))
            brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(post, .6F, camp ? 1 : 2));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        if (mob instanceof AbstractHorse horse && Caravan.packAnimal(horse)) {
            var bounds = level.getServer().getLevel(Bounds.LEVEL);
            if (bounds == null || !horse.getPersistentData().contains(POST)) return;
            var roster = get(bounds);
            if (PackAnimals.missing(horse)) {
                if (!roster.missing(horse.getUUID())) return;
                roster.returned(horse.getUUID());
            }
            roster.packJob(horse, bounds.getGameTime());
            return;
        }
        if (level.dimension() != Bounds.LEVEL) return;
        var vacancy = new CompoundTag();
        BlockPos post;
        if (mob instanceof MarketGuard guard) {
            post = guard.getRestrictCenter();
            vacancy.putBoolean("Escort", guard.getTags().contains(MarketGuard.ESCORT));
            guard.saveDuty(vacancy);
        } else if (mob instanceof SabreLeopard cat && cat.hasRestriction()) {
            post = cat.getRestrictCenter();
            if (!level.structureManager().getStructureWithPieceAt(post, Legion.FORT).isValid()) return;
            vacancy.putBoolean("Leopard", true);
            cat.savePost(vacancy);
        } else if (vendor(mob) && mob.getPersistentData().contains(POST)) {
            post = BlockPos.of(mob.getPersistentData().getLong(POST));
            // Carry only the stall's stock and profession. No inventory, equipment or UUID.
            var data = mob.saveWithoutId(new CompoundTag());
            for (String key : List.of("VillagerData", "Xp", "Offers", "CustomName"))
                if (data.contains(key)) vacancy.put(key, data.get(key));
            vacancy.putBoolean("Guide", mob.getTags().contains("noonworld.guide"));
        } else return;
        if (mob.getTags().contains(Caravan.MEMBER)) {
            if (!level.structureManager().getStructureWithPieceAt(post, Caravan.CAMP).isValid()) return;
            Caravan.saveRole(mob, vacancy);
        } else if (mob instanceof MarketGuard && level.structureManager().getStructureWithPieceAt(post, Legion.FORT).isValid()) {
            vacancy.putBoolean("Legion", true);
            vacancy.remove("Escort");
        } else if (!(mob instanceof SabreLeopard) && !level.structureManager().getStructureWithPieceAt(post, BoundsRoad.MARKETS).isValid()) return;
        vacancy.putLong("Post", post.asLong());
        vacancy.putLong("Due", level.getGameTime() + 24000);
        var roster = get(level);
        roster.vacancies.add(vacancy);
        roster.setDirty();
    }

    static MarketRoster get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(MarketRoster::load, MarketRoster::new, "noonworld_market_jobs");
    }

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || level.dimension() != Bounds.LEVEL || level.getGameTime() % 100 != 0
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        get(level).fill(level, level.getGameTime());
    }

    private static boolean needsReserve(CompoundTag job) {
        return job.getBoolean("Leopard") && job.getByte("GateWing") != 0
                && !job.getBoolean("OuterPost") && !job.getBoolean("OldTower");
    }

    // Move the existing vacancy to the reserve position without changing its due date.
    // Match by the assigned post, never by proximity or by the absence of an unloaded mob.
    boolean coverGate(SabreLeopard reserve, BlockPos gatePost) {
        for (var job : vacancies) {
            if (!needsReserve(job) || job.getLong("Post") != gatePost.asLong()) continue;
            reserve.savePost(job);
            job.putLong("Post", reserve.getRestrictCenter().asLong());
            setDirty();
            return true;
        }
        return false;
    }

    boolean missing(UUID animal) {
        return vacancies.stream().anyMatch(job -> job.hasUUID("Away") && animal.equals(job.getUUID("Away")));
    }

    void returned(UUID animal) {
        if (vacancies.removeIf(job -> job.hasUUID("Away") && animal.equals(job.getUUID("Away")))) setDirty();
    }

    private CompoundTag packJob(AbstractHorse animal, long now) {
        var job = new CompoundTag();
        Caravan.saveRole(animal, job);
        job.putLong("Post", animal.getPersistentData().getLong(POST));
        job.putLong("Due", now + 24000);
        vacancies.add(job);
        setDirty();
        return job;
    }

    void sold(AbstractHorse animal, long now) {
        packJob(animal, now);
    }

    void missing(AbstractHorse animal, BlockPos home, long now) {
        var job = packJob(animal, now);
        job.putUUID("Away", animal.getUUID());
        job.putLong("Home", home.asLong());
    }

    // An unloaded departure retains its deadline. The old animal also checks the
    // UUID on its next tick, so it cannot claim a filled post or cause a second death job.
    private boolean confirmLoss(ServerLevel level, CompoundTag job) {
        if (!job.hasUUID("Away")) return true;
        for (var world : level.getServer().getAllLevels()) {
            if (world.getEntity(job.getUUID("Away")) instanceof AbstractHorse horse) {
                if (!PackAnimals.outside(world, horse, BlockPos.of(job.getLong("Home")))) {
                    PackAnimals.cancelDeparture(horse);
                    return false;
                }
                PackAnimals.release(horse);
                break;
            }
        }
        job.remove("Away");
        setDirty();
        return true;
    }

    void fill(ServerLevel level, long time) {
        if (vacancies.removeIf(job -> !needsReserve(job) && time >= job.getLong("Due")
                && (!confirmLoss(level, job) || replace(level, job)))) setDirty();
    }

    private static boolean replace(ServerLevel level, CompoundTag job) {
        var post = BlockPos.of(job.getLong("Post"));
        if (!Bounds.loaded(level, post, 4) || !level.isPositionEntityTicking(post)) return false;
        Mob mob;
        if (job.getBoolean("Leopard")) {
            var cat = SabreLeopard.TYPE.get().create(level);
            if (cat == null) return false;
            cat.restrictTo(post, SabreLeopard.RADIUS);
            return cat.emerge(level, job);
        } else if (job.contains("Pack")) {
            if (!level.structureManager().getStructureWithPieceAt(post, Caravan.CAMP).isValid()) return false;
            mob = Caravan.replacement(level, job);
            if (mob == null) return false;
            mob.getPersistentData().putLong(POST, post.asLong());
        } else if (job.contains("Guide")) {
            var villager = EntityType.VILLAGER.create(level);
            if (villager == null) return false;
            var data = villager.saveWithoutId(new CompoundTag()).merge(job);
            for (var trade : data.getCompound("Offers").getList("Recipes", Tag.TAG_COMPOUND))
                ((CompoundTag) trade).putInt("uses", 0);
            villager.load(data);
            villager.addTag(job.getBoolean("Guide") ? "noonworld.guide" : "noonworld.trader");
            if (job.getBoolean("Camp")) Caravan.restoreRole(villager, job);
            villager.getPersistentData().putLong(POST, post.asLong());
            villager.setPersistenceRequired();
            mob = villager;
        } else {
            var guard = MarketGuard.TYPE.get().create(level);
            if (guard == null) return false;
            guard.restrictTo(post, MarketGuard.POST_RADIUS);
            if (job.getBoolean("Escort")) guard.addTag(MarketGuard.ESCORT);
            guard.resumeDuty(job);
            mob = guard;
        }
        for (var feet : BlockPos.withinManhattan(post, 3, 0, 3)) {
            if (!level.getWorldBorder().isWithinBounds(feet) || !level.isEmptyBlock(feet)
                    || !level.isEmptyBlock(feet.above()) || !level.getBlockState(feet.below())
                    .isFaceSturdy(level, feet.below(), Direction.UP)) continue;
            mob.moveTo(feet.getX() + .5, feet.getY(), feet.getZ() + .5, 0, 0);
            if (level.noCollision(mob) && level.isUnobstructed(mob)) return level.addFreshEntity(mob);
        }
        return false;
    }

    static MarketRoster load(CompoundTag tag) {
        var roster = new MarketRoster();
        for (var entry : tag.getList("Vacancies", Tag.TAG_COMPOUND)) roster.vacancies.add((CompoundTag) entry);
        return roster;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        var list = new ListTag();
        list.addAll(vacancies);
        tag.put("Vacancies", list);
        return tag;
    }
}
