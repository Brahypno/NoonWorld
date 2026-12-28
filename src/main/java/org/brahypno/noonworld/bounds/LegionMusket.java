package org.brahypno.noonworld.bounds;

import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

final class LegionMusket extends Item {
    private static final String LOAD = "LegionLoad";

    LegionMusket() {
        super(new Properties().durability(384));
    }

    private static String metal(ItemStack stack) {
        if (stack.is(Legion.IRON.get())) return "iron";
        if (stack.is(Legion.COPPER.get())) return "copper";
        return stack.is(Legion.GOLD.get()) ? "gold" : "";
    }

    private static ItemStack shot(Player player, InteractionHand hand) {
        var other = hand == InteractionHand.MAIN_HAND ? player.getOffhandItem() : player.getMainHandItem();
        if (!metal(other).isEmpty()) return other;
        for (var item : player.getInventory().items) if (!metal(item).isEmpty()) return item;
        return ItemStack.EMPTY;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 40;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var gun = player.getItemInHand(hand);
        if (gun.hasTag() && gun.getTag().contains(LOAD)) {
            if (level instanceof ServerLevel server) {
                boolean right = (player.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
                fire(server, player, null, gun.getTag().getString(LOAD), right ? .32 : -.32);
                gun.removeTagKey(LOAD);
                gun.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
                player.getCooldowns().addCooldown(this, 10);
            }
            return InteractionResultHolder.sidedSuccess(gun, level.isClientSide);
        }
        if (shot(player, hand).isEmpty()) return InteractionResultHolder.fail(gun);
        player.startUsingItem(hand);
        if (!level.isClientSide)
            level.playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_LOADING_START, SoundSource.PLAYERS, .8F, .6F);
        return InteractionResultHolder.consume(gun);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack gun, Level level, LivingEntity entity) {
        if (level.isClientSide || !(entity instanceof Player player)) return gun;
        var round = shot(player, player.getUsedItemHand());
        if (round.isEmpty()) return gun;
        gun.getOrCreateTag().putString(LOAD, metal(round));
        if (!player.getAbilities().instabuild) round.shrink(1);
        player.getCooldowns().addCooldown(this, 6);
        level.playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_LOADING_END, SoundSource.PLAYERS, 1, .7F);
        return gun;
    }

    @Override
    public void appendHoverText(ItemStack gun, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        if (gun.hasTag() && gun.getTag().contains(LOAD))
            lines.add(Component.translatable("item.noonworld." + gun.getTag().getString(LOAD) + "_shot"));
    }

    static boolean fire(ServerLevel level, LivingEntity shooter, @Nullable LivingEntity target, String metal, double offset) {
        var from = shooter.getEyePosition();
        var direction = target == null ? shooter.getLookAngle() : target.getBoundingBox().getCenter().subtract(from).normalize();
        int range = switch (metal) {
            case "gold" -> 24;
            case "copper" -> 56;
            default -> 40;
        };
        var end = level.clip(new ClipContext(from, from.add(direction.scale(range)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, shooter)).getLocation();
        var hit = ProjectileUtil.getEntityHitResult(level, shooter, from, end,
                shooter.getBoundingBox().expandTowards(end.subtract(from)).inflate(1),
                e -> e.isAlive() && e.isPickable() && !e.isSpectator(), .08F);
        // Soldiers hold fire if a bystander crosses the line of fire.
        if (target != null && (hit == null || hit.getEntity() != target)) return false;
        var muzzle = from.add(direction.scale(1.6)).add(direction.cross(new Vec3(0, 1, 0)).normalize()
                .scale(offset)).add(0, -.16, 0);
        level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 8, .06, .07, .07, .035);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 15, .12, .1, .12, .04);
        level.playSound(null, shooter.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, .8F, 1.9F);
        var impact = hit == null ? end : hit.getLocation();
        if (hit != null || from.distanceToSqr(end) < range * range - .01)
            level.sendParticles(ParticleTypes.CRIT, impact.x, impact.y, impact.z, 9, .1, .1, .1, .14);
        if (hit != null) {
            float damage = switch (metal) {
                case "gold" -> 14;
                case "copper" -> 8;
                default -> 10;
            };
            hit.getEntity().hurt(level.damageSources().mobProjectile(shooter, shooter), damage);
        }
        return true;
    }
}
