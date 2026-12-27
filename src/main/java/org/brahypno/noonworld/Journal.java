package org.brahypno.noonworld;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Noonworld.MODID)
final class Journal {
    enum Memory {
        SILENCE("silence", Aspect.WINTER, 2), DREAD("dread", Aspect.WINTER, 1),
        DREAM("dream", Aspect.ROSE, 1), NIGHTMARE("nightmare", Aspect.MOON, 2),
        MEAL("meal", Aspect.GRAIL, 1);

        final String id;
        final Aspect aspect;
        final int power;

        Memory(String id, Aspect aspect, int power) {
            this.id = id;
            this.aspect = aspect;
            this.power = power;
        }

        static Memory in(ItemStack book) {
            if (book.is(WoodBlocks.SILENCE.get())) return SILENCE;
            if (book.is(WoodBlocks.MEMOIR.get()) && book.hasTag())
                for (var m : values()) if (m.id.equals(book.getTag().getString("memory"))) return m;
            return null;
        }
    }

    private final Player player;
    final CompoundTag data;

    @SubscribeEvent
    public static void craft(PlayerEvent.ItemCraftedEvent event) {
        var book = event.getCrafting();
        if (book.is(WoodBlocks.SILENCE.get()) && !event.getEntity().level().isClientSide)
            book.getOrCreateTag().putInt("paper",event.getEntity().getRandom().nextInt(3));
    }

    Journal(Player player) {
        this.player = player;
        data = Aspects.base(player).getCompound("study");
    }

    long now() {
        return player instanceof ServerPlayer p ? p.server.overworld().getGameTime() : player.level().getGameTime();
    }

    void save(ServerPlayer p) {
        var base = Aspects.base(p);
        base.put("study",data);
        Aspects.store(p,base);
        Noonworld.sync(p);
    }

    int capacity() {
        return Math.min(9, 3 + Soul.WIST.state(player).owned());
    }

    long remaining(Memory m) {
        return data.getCompound(m.id).getLong("until") - now();
    }

    boolean held(Memory m) {
        return m != null && remaining(m) > 0;
    }

    boolean pinned(Memory m) {
        return data.getString("pin").equals(m.id);
    }

    List<Memory> memories() {
        return Arrays.stream(Memory.values()).filter(this::held)
                .sorted(Comparator.comparingLong(m -> data.getCompound(m.id).getLong("start"))).toList();
    }

    void forget(Memory m) {
        if (pinned(m)) data.remove("pin");
        data.remove(m.id);
    }

    boolean remember(Memory m,int minutes) {
        if (held(m)) return false;
        for (var old : Memory.values()) if (!held(old)) forget(old);
        var existing = memories();
        int capacity = capacity();
        if (existing.size() > capacity) return false;
        if (existing.size() == capacity)
            forget(existing.stream().filter(old -> !pinned(old)).findFirst().orElseThrow());
        var entry = new CompoundTag();
        entry.putLong("start",now());
        entry.putLong("until",now()+minutes*1200L);
        data.put(m.id,entry);
        return true;
    }

    boolean canRecall(Memory memory) {
        return !held(memory) && data.getLong("recall_"+memory.id) <= now() && memories().size()<=capacity();
    }

    static void awake(ServerPlayer p,boolean shock) {
        var journal = new Journal(p);
        if (journal.remember(shock ? Memory.NIGHTMARE : Memory.DREAM,60)) journal.save(p);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer p)) return;
        var journal = new Journal(p);
        var tag = journal.data;
        int deaths = Math.min(3,tag.getInt("deaths")+1);
        tag.putInt("deaths",deaths);
        if (deaths == 3) tag.putBoolean("insight",true);
        journal.remember(Memory.DREAD,60);
        journal.save(p);
    }

    @SubscribeEvent
    public static void meal(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !event.getItem().isEdible()
                || p.getFoodData().getFoodLevel() != 20 || p.getRandom().nextInt(4) != 0) return;
        var journal = new Journal(p);
        if (journal.data.getLong("mealReady") <= journal.now() && journal.remember(Memory.MEAL,30)) {
            journal.data.putLong("mealReady",journal.now()+6000);
            journal.save(p);
        }
    }
}
