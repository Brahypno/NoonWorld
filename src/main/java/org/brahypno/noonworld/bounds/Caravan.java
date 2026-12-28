package org.brahypno.noonworld.bounds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.brahypno.noonworld.Noonworld;

@Mod.EventBusSubscriber(modid = Noonworld.MODID)
public final class Caravan {
    static final ResourceKey<Structure> CAMP = ResourceKey.create(Registries.STRUCTURE, BoundsData.id("caravan_camp"));
    private static final TagKey<Structure> LANDMARKS = TagKey.create(Registries.STRUCTURE, BoundsData.id("bounds_landmarks"));
    static final String MEMBER = "noonworld.camp";
    private static final String RESTOCK = "noonworld:caravan_restock";
    private static final String READY = "noonworld.stocked";

    private Caravan() {}

    static boolean packAnimal(Entity entity) {
        return entity instanceof AbstractHorse && entity.getTags().contains(MEMBER);
    }

    static void bringLlamas(ServerLevel level, WanderingTrader visitor, int stay) {
        int count = 0;
        var center = visitor.blockPosition();
        for (var feet : BlockPos.withinManhattan(center, 3, 0, 3)) {
            if (feet.distManhattan(center) < 2 || !level.getWorldBorder().isWithinBounds(feet)
                    || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) continue;
            var llama = EntityType.TRADER_LLAMA.create(level);
            if (llama == null) return;
            llama.moveTo(feet.getX() + .5, feet.getY(), feet.getZ() + .5, 0, 0);
            if (!level.noCollision(llama) || !level.isUnobstructed(llama)) continue;
            llama.setDespawnDelay(stay);
            if (level.addFreshEntity(llama)) {
                llama.setLeashedTo(visitor, true);
                if (++count == 2) return;
            }
        }
    }

    private record Goods(Item item, int count, int price) {
        MerchantOffer offer() {
            return new MerchantOffer(new ItemStack(Items.EMERALD, price), new ItemStack(item, count), 12, 3, .05F);
        }
    }

    private enum Stall {
        LEADER("leader", new Goods(Items.COMPASS, 1, 3), new Goods(Items.SPYGLASS, 1, 5),
                new Goods(Items.SADDLE, 1, 7), new Goods(Items.NAME_TAG, 1, 12),
                new Goods(Items.NAUTILUS_SHELL, 1, 5), new Goods(Items.ENDER_PEARL, 1, 6)),
        PROVISIONS("provisions", new Goods(Items.BREAD, 6, 1), new Goods(Items.COOKED_BEEF, 3, 2),
                new Goods(Items.DRIED_KELP, 16, 1), new Goods(Items.PUMPKIN_PIE, 4, 1),
                new Goods(Items.GOLDEN_CARROT, 3, 3), new Goods(Items.HONEY_BOTTLE, 2, 2)),
        MATERIALS("materials", new Goods(Items.LEATHER, 3, 1), new Goods(Items.STRING, 8, 1),
                new Goods(Items.LEAD, 2, 3), new Goods(Items.COPPER_INGOT, 4, 2),
                new Goods(Items.WHITE_WOOL, 6, 1), new Goods(Items.GUNPOWDER, 3, 2)),
        IMPORTS("imports", new Goods(Items.BAMBOO, 6, 2), new Goods(Items.BLUE_ICE, 1, 6),
                new Goods(Items.COCOA_BEANS, 3, 1), new Goods(Items.SEA_PICKLE, 2, 2),
                new Goods(Items.CHERRY_SAPLING, 1, 5), new Goods(Items.GLOW_BERRIES, 4, 2));

        final String tag;
        final Goods[] stock;

        Stall(String role, Goods... stock) {
            tag = MEMBER + "." + role;
            this.stock = stock;
        }
    }

    static void init(Villager trader, ServerLevel level, BlockPos post) {
        if (trader.getTags().contains(READY)) return;
        for (var stall : Stall.values()) {
            if (!trader.getTags().contains(stall.tag)) continue;
            var random = RandomSource.create(level.getSeed() ^ post.asLong());
            var offers = new MerchantOffers();
            var stock = stall.stock.clone();
            // One staple and three distinct rotating specialities, chosen once per stall.
            offers.add(stock[0].offer());
            for (int i = 1; i <= 3; i++) {
                int pick = i + random.nextInt(stock.length - i);
                offers.add(stock[pick].offer());
                stock[pick] = stock[i];
            }
            trader.setOffers(offers);
            trader.addTag(READY);
            break;
        }
    }

    static void restock(Villager trader, long now) {
        var data = trader.getPersistentData();
        if (now < data.getLong(RESTOCK)) return;
        for (var offer : trader.getOffers()) offer.resetUses();
        data.putLong(RESTOCK, now + 24000);
    }

    // A map lookup may load structure starts. Never perform it during structure generation.
    @SubscribeEvent
    public static void open(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Villager leader) || !leader.getTags().contains(Stall.LEADER.tag)
                || !(leader.level() instanceof ServerLevel level) || level.dimension() != Bounds.LEVEL
                || leader.isTrading() || !leader.isAlive() || event.getEntity().isSpectator()) return;
        var offers = leader.getOffers();
        sales(offers);
        if (offers.stream().anyMatch(o -> o.getResult().is(Items.FILLED_MAP))) return;
        var pool = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getTag(LANDMARKS);
        if (pool.isEmpty()) return;
        var targets = pool.get().stream().filter(h -> !h.is(CAMP)).toList();
        if (targets.isEmpty()) return;
        var nearest = level.getChunkSource().getGenerator().findNearestMapStructure(
                level, HolderSet.direct(targets), leader.blockPosition(), 32, false);
        if (nearest == null) return;
        var offer = RoadMap.offer(level, nearest.getFirst());
        offer.getResult().setHoverName(Component.translatable("filled_map.noonworld.caravan"));
        offers.add(0, offer);
    }

    static void saveRole(Entity entity, CompoundTag job) {
        job.putBoolean("Camp", true);
        for (var stall : Stall.values()) {
            if (entity.getTags().contains(stall.tag)) job.putString("Stall", stall.tag);
        }
        if (entity instanceof AbstractHorse horse) {
            job.putString("Pack", horse.getType() == EntityType.CAMEL ? "camel" : horse instanceof Llama ? "llama" : "mule");
            if (horse instanceof Llama llama) {
                job.putInt("Variant", llama.getVariant().getId());
                job.putBoolean("Orange", llama.getSwag() == net.minecraft.world.item.DyeColor.ORANGE);
            }
        }
    }

    static void restoreRole(Villager trader, CompoundTag job) {
        trader.addTag(MEMBER);
        trader.addTag(job.getString("Stall"));
        trader.addTag(READY);
    }

    // Reissue only the standard harness. Never clone a dead animal's cargo, owner or UUID.
    static AbstractHorse replacement(ServerLevel level, CompoundTag job) {
        AbstractHorse animal = switch (job.getString("Pack")) {
            case "camel" -> EntityType.CAMEL.create(level);
            case "llama" -> EntityType.LLAMA.create(level);
            case "mule" -> EntityType.MULE.create(level);
            default -> null;
        };
        if (animal == null) return null;
        var data = animal.saveWithoutId(new CompoundTag());
        data.putBoolean("Tame", true);
        if (animal.getType() == EntityType.CAMEL) {
            data.put("SaddleItem", new ItemStack(Items.SADDLE).save(new CompoundTag()));
        } else {
            data.putBoolean("ChestedHorse", true);
            if (animal instanceof Llama) {
                int variant = job.getInt("Variant");
                data.putInt("Strength", 3);
                data.putInt("Variant", variant);
                boolean orange = job.contains("Orange") ? job.getBoolean("Orange") : variant < 2;
                var carpet = orange ? Items.ORANGE_CARPET : Items.YELLOW_CARPET;
                data.put("DecorItem", new ItemStack(carpet).save(new CompoundTag()));
            }
        }
        animal.load(data);
        animal.setPersistenceRequired();
        animal.getPersistentData().putBoolean(PackAnimals.LOADED, true);
        animal.addTag(MEMBER);
        return animal;
    }

    private static final String DEED = "noonworld:deed";

    private static void sales(MerchantOffers offers) {
        sell(offers, "llama", 12);
        sell(offers, "mule", 20);
        sell(offers, "camel", 24);
    }

    private static void sell(MerchantOffers offers, String kind, int price) {
        for (var o : offers) {
            var tag = o.getResult().getTag();
            if (tag != null && kind.equals(tag.getString(DEED))) return;
        }
        var deed = new ItemStack(Items.PAPER);
        deed.getOrCreateTag().putString(DEED, kind);
        deed.setHoverName(Component.translatable("item.noonworld.deed_" + kind));
        offers.add(new MerchantOffer(new ItemStack(Items.EMERALD, price), deed, 2, 3, .05F));
    }

    @SubscribeEvent
    public static void claim(PlayerInteractEvent.EntityInteract event) {
        var stack = event.getItemStack();
        if (!(event.getTarget() instanceof AbstractHorse horse) || !stack.is(Items.PAPER)
                || stack.getTag() == null || !stack.getTag().contains(DEED)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(horse.level().isClientSide));
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()
                || !packAnimal(horse) || !horse.isAlive() || PackAnimals.missing(horse)
                || !(horse.level() instanceof ServerLevel level) || level.dimension() != Bounds.LEVEL) return;
        String kind = horse instanceof Llama ? "llama" : horse.getType() == EntityType.CAMEL ? "camel" : "mule";
        if (!kind.equals(stack.getTag().getString(DEED)) || PackAnimals.home(horse, level) == null) return;
        MarketRoster.get(level).sold(horse, level.getGameTime());
        PackAnimals.release(horse);
        horse.setOwnerUUID(player.getUUID());
        stack.shrink(1);
        level.broadcastEntityEvent(horse, (byte) 7);
        horse.playSound(SoundEvents.VILLAGER_YES, 1, 1);
    }
}
