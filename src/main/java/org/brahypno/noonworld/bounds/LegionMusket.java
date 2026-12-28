package org.brahypno.noonworld.bounds;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

final class LegionMusket extends Item {
    private static final String LOAD = "LegionLoad";

    LegionMusket() {
        super(new Properties().durability(384));
    }

    private static ItemStack shot(Player player, InteractionHand hand) {
        var other = hand == InteractionHand.MAIN_HAND ? player.getOffhandItem() : player.getMainHandItem();
        if (Legion.Round.find(other) != null) return other;
        for (var item : player.getInventory().items) if (Legion.Round.find(item) != null) return item;
        return player.getAbilities().instabuild ? new ItemStack(Legion.Round.IRON.item.get()) : ItemStack.EMPTY;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var gun = player.getItemInHand(hand);
        if (!(gun.hasTag() && gun.getTag().contains(LOAD)) && shot(player, hand).isEmpty())
            return InteractionResultHolder.fail(gun);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(gun);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack gun, int remaining) {
        int elapsed = getUseDuration(gun) - remaining;
        if (!level.isClientSide && (elapsed == 0 || elapsed == 40))
            level.playSound(null, user.blockPosition(), elapsed == 0 ? SoundEvents.CROSSBOW_LOADING_START
                    : SoundEvents.CROSSBOW_LOADING_END, SoundSource.PLAYERS, .8F, .75F);
    }

    @Override
    public void releaseUsing(ItemStack gun, Level level, LivingEntity entity, int remaining) {
        if (!(entity instanceof Player player) || !(level instanceof ServerLevel server)) return;
        var hand = player.getUsedItemHand();
        // Honor a shot already paid for by an older save.
        boolean loaded = gun.hasTag() && gun.getTag().contains(LOAD);
        if (!loaded && getUseDuration(gun) - remaining < 40) return;
        var ammo = loaded ? ItemStack.EMPTY : shot(player, hand);
        Legion.Round round = Legion.Round.find(ammo);
        if (loaded) {
            for (var candidate : Legion.Round.values())
                if (candidate.id.equals(gun.getTag().getString(LOAD))) round = candidate;
            gun.removeTagKey(LOAD);
        }
        if (round == null) return;
        boolean right = (player.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
        fire(server, player, null, round, ammo, right ? .42 : -.42);
        if (!loaded && !player.getAbilities().instabuild) ammo.shrink(1);
        gun.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        player.getCooldowns().addCooldown(this, 10);
    }

    static boolean fire(ServerLevel level, LivingEntity shooter, @Nullable LivingEntity target,
                        Legion.Round round, ItemStack ammo, double offset) {
        var from = shooter.getEyePosition();
        var direction = target == null ? shooter.getLookAngle() : target.getBoundingBox().getCenter().subtract(from).normalize();
        int range = round.range;
        var block = level.clip(new ClipContext(from, from.add(direction.scale(range)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, shooter));
        var end = block.getLocation();
        var hit = ProjectileUtil.getEntityHitResult(level, shooter, from, end,
                shooter.getBoundingBox().expandTowards(end.subtract(from)).inflate(1),
                e -> e.isAlive() && e.isPickable() && !e.isSpectator(), .08F);
        // Soldiers hold fire if a bystander crosses the line of fire.
        if (target != null && (hit == null || hit.getEntity() != target)) return false;
        var muzzle = from.add(direction.scale(1.6)).add(direction.cross(new Vec3(0, 1, 0)).normalize()
                .scale(offset)).add(0, -.23, 0);
        level.sendParticles(Legion.FLASH.get(), muzzle.x, muzzle.y, muzzle.z, 8, .06, .07, .07, .035);
        level.sendParticles(Legion.SMOKE.get(), muzzle.x, muzzle.y, muzzle.z, 7, .08, .06, .08, .022);
        level.playSound(null, shooter.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, .8F, 1.9F);
        var impact = hit == null ? end : hit.getLocation();
        if (hit != null || from.distanceToSqr(end) < range * range - .01)
            level.sendParticles(ParticleTypes.CRIT, impact.x, impact.y, impact.z, 9, .1, .1, .1, .14);
        if (hit != null)
            hit.getEntity().hurt(level.damageSources().mobProjectile(shooter, shooter), round.damage);
        if (round == Legion.Round.FLINT && (hit != null || block.getType() != net.minecraft.world.phys.HitResult.Type.MISS)) {
            var contact = hit == null ? block : hit;
            new PotionShotRecipe.Splash(shooter, ammo, contact).burst(contact);
        }
        return true;
    }
}
