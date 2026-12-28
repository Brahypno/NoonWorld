package org.brahypno.noonworld.bounds;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.brahypno.noonworld.Noonworld;

/** Civilian watchmen and legion soldiers share patrol and alarm behaviour. */
@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class MarketGuard extends PathfinderMob implements RangedAttackMob {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Noonworld.MODID, "market_guard");
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(
            ForgeRegistries.ENTITY_TYPES, Noonworld.MODID);
    public static final RegistryObject<EntityType<MarketGuard>> TYPE = ENTITIES.register(ID.getPath(),
            () -> EntityType.Builder.of(MarketGuard::new, MobCategory.CREATURE)
                    .sized(.62F, 1.98F).clientTrackingRange(10).build(ID.toString()));
    static final RegistryObject<EntityType<SabreLeopard>> LEOPARD = SabreLeopard.TYPE;
    static final String ESCORT = "noonworld.escort";
    static final int POST_RADIUS = 24;
    private static final int STAY = 48000;
    private int nextVisit;
    private UUID guest;
    private int alarm;
    private BlockPos pursuit;
    private Player handler;
    private int inspectUntil;

    @Override
    public boolean isWithinRestriction(BlockPos pos) {
        return pursuit == null ? super.isWithinRestriction(pos) : pursuit.closerThan(pos, 64);
    }

    void inspect(Player player) {
        if (getTarget() != null || distanceToSqr(player) > 32 * 32) return;
        handler = player;
        inspectUntil = tickCount + 45;
    }

    void pursue(Player player, BlockPos home) {
        if (!canAttack(player) || isAlliedTo(player)) return;
        if (pursuit == null) playSound(SoundEvents.VILLAGER_NO, 1, .8F);
        handler = null;
        pursuit = home;
        setTarget(player);
        alarm = 400;
    }
    private boolean legion;
    private boolean sentry;
    private long reloadUntil;

    @Mod.EventBusSubscriber(modid = Noonworld.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void attributes(EntityAttributeCreationEvent event) {
            event.put(LEOPARD.get(), SabreLeopard.attributes());
            event.put(TYPE.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 32)
                    .add(Attributes.MOVEMENT_SPEED, .30).add(Attributes.FOLLOW_RANGE, 20)
                    .add(Attributes.ARMOR, 6).add(Attributes.ATTACK_DAMAGE, 2).build());
        }
    }

    private MarketGuard(EntityType<? extends MarketGuard> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new RangedAttackGoal(this, 1.1, 18, 18, 17) {
            @Override
            public boolean canUse() {
                return ranged() && super.canUse();
            }
        });
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.12, true) {
            @Override
            public boolean canUse() {
                return !ranged() && super.canUse();
            }
        });
        goalSelector.addGoal(1, new InspectHandler());
        goalSelector.addGoal(2, new ReturnOrEscort());
        goalSelector.addGoal(3, new Patrol());
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 7));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    boolean isLegion() {
        return legion;
    }

    boolean ranged() {
        return musketeer() || getMainHandItem().is(Items.CROSSBOW);
    }

    boolean musketeer() {
        return getMainHandItem().is(Legion.MUSKET.get());
    }

    @Override
    public void performRangedAttack(LivingEntity enemy, float distanceFactor) {
        if (!ranged() || !(level() instanceof ServerLevel server) || !inRange(enemy)
                || server.getGameTime() < reloadUntil) return;
        if (getMainHandItem().is(Items.CROSSBOW)) {
            var from = getEyePosition();
            var to = enemy.getBoundingBox().getCenter();
            var blocker = ProjectileUtil.getEntityHitResult(server, this, from, to,
                    getBoundingBox().expandTowards(to.subtract(from)).inflate(1),
                    e -> e.isAlive() && e.isPickable() && !e.isSpectator(), .2F);
            if (blocker == null || blocker.getEntity() != enemy || !hasLineOfSight(enemy)) return;
            var bolt = new Arrow(server, this);
            bolt.setShotFromCrossbow(true);
            var aim = to.subtract(bolt.position());
            bolt.shoot(aim.x, aim.y + aim.horizontalDistance() * .06, aim.z, 3.15F, .5F);
            server.addFreshEntity(bolt);
            playSound(SoundEvents.CROSSBOW_SHOOT, 1, 1);
            reloadUntil = server.getGameTime() + 36;
            return;
        }
        if (LegionMusket.fire(server, this, enemy, Legion.Round.IRON, ItemStack.EMPTY, .12)) reloadUntil = server.getGameTime() + 50;
    }

    private boolean danger(LivingEntity other) {
        if (other instanceof Creeper || !(other instanceof Enemy) || !isWithinRestriction(other.blockPosition()))
            return false;
        if (other instanceof Zombie || other instanceof AbstractSkeleton || other instanceof Raider || other instanceof Vex)
            return true;
        if (!(other instanceof Mob mob)) return false;
        var victim = mob.getTarget();
        return Caravan.packAnimal(victim) || victim instanceof SabreLeopard || victim instanceof AbstractVillager || victim instanceof MarketGuard || victim instanceof Player;
    }

    private boolean inRange(LivingEntity other) {
        if (other instanceof Player player && (player.isCreative() || player.isSpectator())) return false;
        return other.isAlive() && other.level() == level() && isWithinRestriction(other.blockPosition())
                && (getTags().contains(Caravan.MEMBER) || distanceToSqr(other) <= POST_RADIUS * POST_RADIUS)
                && canAttack(other) && !isAlliedTo(other);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void defend(LivingDamageEvent event) {
        var victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || event.getAmount() <= 0
                || !(victim instanceof MarketGuard || victim instanceof SabreLeopard || victim instanceof AbstractVillager
                || Caravan.packAnimal(victim))) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)
                || attacker instanceof MarketGuard || attacker instanceof IronGolem || attacker instanceof AbstractVillager
                || attacker instanceof Creeper || !(attacker instanceof Enemy || attacker instanceof Player)) return;
        rally(level, victim, attacker);
    }

    static void rally(ServerLevel level, LivingEntity victim, LivingEntity attacker) {
        boolean camp = victim.getTags().contains(Caravan.MEMBER);
        var nearby = victim.getBoundingBox().inflate(camp ? 40 : 20);
        if (victim instanceof SabreLeopard || victim instanceof MarketGuard soldier && soldier.legion) {
            for (var cat : level.getEntitiesOfClass(SabreLeopard.class, nearby))
                if (cat.isAlliedTo(victim)) cat.assist(attacker);
        }
        for (var guard : level.getEntitiesOfClass(MarketGuard.class, nearby)) {
            // Caravan members can call their own patrol through tents and wagon walls.
            boolean called = camp && guard.getTags().contains(Caravan.MEMBER);
            if (guard.inRange(attacker) && (called || (!camp || guard.distanceToSqr(victim) <= 400) && guard.hasLineOfSight(attacker))) {
                guard.setTarget(attacker);
                guard.alarm = 400;
            }
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!hasRestriction()) restrictTo(blockPosition(), POST_RADIUS);
        if (handler != null && (tickCount >= inspectUntil || handler.isRemoved())) handler = null;
        if (alarm > 0) alarm--;
        var target = getTarget();
        if (target != null && (!inRange(target) || !isWithinRestriction() || (alarm == 0 && !danger(target)))) {
            setTarget(null);
            alarm = 0;
        }
        if (pursuit != null && !(getTarget() instanceof Player)) {
            pursuit = null;
            getNavigation().stop();
        }
        if (getTarget() == null && isWithinRestriction() && (tickCount + getId()) % 10 == 0) {
            var rule = TargetingConditions.forCombat().range(18).selector(this::danger);
            var threat = level().getNearestEntity(Mob.class, rule, this, getX(), getY(), getZ(),
                    getBoundingBox().inflate(18, 6, 18));
            if (threat != null) {
                setTarget(threat);
                if (legion) rally((ServerLevel) level(), this, threat);
            }
        }
        if (getTags().contains(ESCORT) && level().dimension() == Bounds.LEVEL) {
            if (nextVisit > 0) nextVisit--;
            if (nextVisit == 0 && tickCount % 40 == 0 && getTarget() == null) invite((ServerLevel) level());
        }
    }

    private WanderingTrader visitor() {
        if (guest != null && level() instanceof ServerLevel server
                && server.getEntity(guest) instanceof WanderingTrader trader && trader.isAlive()) return trader;
        return null;
    }

    // Exactly one escort post per market keeps its own loaded-time schedule.
    // No global scan or world-wide spawning rule is needed.
    private void invite(ServerLevel level) {
        var post = getRestrictCenter();
        if (!level.getGameRules().getBoolean(GameRules.RULE_DO_TRADER_SPAWNING)
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                || !level.hasNearbyAlivePlayer(post.getX(), post.getY(), post.getZ(), 36)
                || visitor() != null || !Bounds.loaded(level, post, 3)) return;
        var trader = EntityType.WANDERING_TRADER.create(level);
        if (trader == null) return;
        for (var feet : BlockPos.withinManhattan(post, 3, 0, 3)) {
            if (!level.getWorldBorder().isWithinBounds(feet) || !level.isEmptyBlock(feet)
                    || !level.isEmptyBlock(feet.above()) || !level.getBlockState(feet.below()).isFaceSturdy(
                            level, feet.below(), Direction.UP)) continue;
            trader.moveTo(feet.getX() + .5, feet.getY(), feet.getZ() + .5, getYRot(), 0);
            if (!level.noCollision(trader) || !level.isUnobstructed(trader)) continue;
            trader.setDespawnDelay(STAY);
            trader.setWanderTarget(post);
            trader.restrictTo(post, 12);
            trader.addTag("noonworld.caravan");
            if (level.addFreshEntity(trader)) {
                if (getTags().contains(Caravan.MEMBER)) Caravan.bringLlamas(level, trader, STAY);
                guest = trader.getUUID();
                nextVisit = STAY + 24000;
            }
            return;
        }
    }

    // Walk alternating streets around the assigned post. Failed paths skip a waypoint.
    private final class Patrol extends Goal {
        private int next;
        private int side;
        private Direction perimeter;

        Patrol() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !sentry && hasRestriction() && getTarget() == null
                    && (getTags().contains(Caravan.MEMBER) || visitor() == null) && tickCount >= next;
        }

        @Override
        public void start() {
            next = tickCount + 60;
            var post = getRestrictCenter();
            var direction = Direction.from2DDataValue(side++ & 3);
            if (getTags().contains(Caravan.MEMBER) && level() instanceof ServerLevel server) {
                if (perimeter == null) {
                    var camp = server.structureManager().getStructureWithPieceAt(post, Caravan.CAMP);
                    if (!camp.isValid()) return;
                    var center = camp.getBoundingBox().getCenter();
                    perimeter = post.getX() == center.getX() ? Direction.EAST : Direction.SOUTH;
                }
                var point = post.relative(perimeter, side % 2 == 0 ? -15 : 15);
                getNavigation().moveTo(point.getX() + .5, point.getY(), point.getZ() + .5, .85);
                return;
            }
            for (int distance = 8; distance >= 4; distance -= 2) {
                var point = post.relative(direction, distance);
                if (level().isEmptyBlock(point) && level().isEmptyBlock(point.above())
                        && level().getBlockState(point.below()).isFaceSturdy(level(), point.below(), Direction.UP)
                        && getNavigation().moveTo(point.getX() + .5, point.getY(), point.getZ() + .5, .75)) break;
            }
        }

        @Override
        public boolean canContinueToUse() {
            return getTarget() == null && (getTags().contains(Caravan.MEMBER) || visitor() == null)
                    && !getNavigation().isDone() && tickCount < next + 80;
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    private final class InspectHandler extends Goal {
        InspectHandler() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return handler != null && getTarget() == null && handler.isAlive() && handler.level() == level()
                    && !handler.isSpectator() && distanceToSqr(handler) < 32 * 32;
        }

        @Override
        public void tick() {
            if (handler == null) return;
            getLookControl().setLookAt(handler);
            if (distanceToSqr(handler) <= 9) getNavigation().stop();
            else if (tickCount % 10 == 0 || getNavigation().isDone()) getNavigation().moveTo(handler, 1.0);
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    private final class ReturnOrEscort extends Goal {
        private BlockPos destination;

        ReturnOrEscort() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!hasRestriction() || getTarget() != null) return false;
            var trader = visitor();
            boolean escort = trader != null && !getTags().contains(Caravan.MEMBER) && isWithinRestriction(trader.blockPosition());
            destination = escort ? trader.blockPosition() : getRestrictCenter();
            return !destination.closerToCenterThan(position(), escort ? 4 : sentry ? 1.5 : 9);
        }

        @Override
        public boolean canContinueToUse() {
            if (getTarget() != null || getNavigation().isDone() || destination.closerToCenterThan(position(), sentry ? 1.2 : 2.5))
                return false;
            var trader = visitor();
            return trader == null || !isWithinRestriction(trader.blockPosition())
                    || destination.closerToCenterThan(trader.position(), 3);
        }

        @Override
        public void start() {
            getNavigation().moveTo(destination.getX() + .5, destination.getY(), destination.getZ() + .5, 1);
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    void saveDuty(CompoundTag tag) {
        if (legion) {
            tag.putBoolean("Legion", true);
            tag.putBoolean("Musket", musketeer());
            if (sentry) tag.putBoolean("GateSentry", true);
        }
        if (getTags().contains(Caravan.MEMBER)) {
            tag.putBoolean("Camp", true);
            tag.putBoolean("CaravanBow", getMainHandItem().is(Items.CROSSBOW));
        }
        if (guest != null) tag.putUUID("MarketGuest", guest);
        tag.putInt("NextVisit", nextVisit);
    }

    private void armor(EquipmentSlot slot, Item iron, Item diamond) {
        if (getItemBySlot(slot).isEmpty()) {
            ItemStack piece = new ItemStack(musketeer() ? diamond : iron);
            piece.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 2);
            setItemSlot(slot, piece);
        }
        setDropChance(slot, 0);
    }

    void resumeDuty(CompoundTag tag) {
        legion = tag.getBoolean("Legion");
        sentry = legion && tag.getBoolean("GateSentry");
        if (tag.getBoolean("Camp") || getTags().contains(Caravan.MEMBER)) {
            addTag(Caravan.MEMBER);
            setCustomName(net.minecraft.network.chat.Component.translatable("entity.noonworld.caravan_guard"));
            boolean bow = tag.getBoolean("CaravanBow");
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(bow ? Items.CROSSBOW : Items.IRON_SWORD));
            getAttribute(Attributes.ARMOR).setBaseValue(0);
            setItemSlot(EquipmentSlot.CHEST, new ItemStack(bow ? Items.LEATHER_CHESTPLATE : Items.CHAINMAIL_CHESTPLATE));
            setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.CHAINMAIL_LEGGINGS));
            setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
            for (var slot : EquipmentSlot.values()) setDropChance(slot, 0);
        } else if (legion) {
            setItemSlot(EquipmentSlot.MAINHAND, tag.getBoolean("Musket")
                    ? new ItemStack(Legion.MUSKET.get()) : Legion.steelSword());
            setDropChance(EquipmentSlot.MAINHAND, 0);
            getAttribute(Attributes.ARMOR).setBaseValue(0);
            armor(EquipmentSlot.HEAD, Items.IRON_HELMET, Items.DIAMOND_HELMET);
            armor(EquipmentSlot.CHEST, Items.IRON_CHESTPLATE, Items.DIAMOND_CHESTPLATE);
            armor(EquipmentSlot.LEGS, Items.IRON_LEGGINGS, Items.DIAMOND_LEGGINGS);
            armor(EquipmentSlot.FEET, Items.IRON_BOOTS, Items.DIAMOND_BOOTS);
        }
        guest = tag.hasUUID("MarketGuest") ? tag.getUUID("MarketGuest") : null;
        nextVisit = Math.max(0, tag.getInt("NextVisit"));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (hasRestriction()) tag.putLong("MarketPost", getRestrictCenter().asLong());
        saveDuty(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("MarketPost")) restrictTo(BlockPos.of(tag.getLong("MarketPost")), POST_RADIUS);
        resumeDuty(tag);
    }
}
