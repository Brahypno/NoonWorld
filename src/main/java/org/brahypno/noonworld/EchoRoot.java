package org.brahypno.noonworld;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static org.brahypno.noonworld.WoodBlocks.*;

@Mod.EventBusSubscriber(modid=Noonworld.MODID)
public final class EchoRoot extends Block {
    static final ResourceLocation SCRAPING=WoodData.id("gameplay/root_marrow");
    private record Pulse(BlockPos pos,UUID source,boolean heavy,int distance) {}
    private static final class Waves {
        final Map<BlockPos,Long> quietUntil=new HashMap<>();
        List<Pulse> pending=new ArrayList<>();
    }
    private static final Map<ServerLevel,Waves> ACTIVE=new WeakHashMap<>();

    EchoRoot() { super(Properties.copy(Blocks.OAK_PLANKS)); }

    @Override public void stepOn(Level level,BlockPos pos,BlockState state,Entity entity) {
        super.stepOn(level,pos,state,entity);
        if (level instanceof ServerLevel server && entity instanceof LivingEntity && !entity.isSteppingCarefully()
                && entity.walkDist>entity.walkDistO && !entity.isSpectator())
            sound(server,pos,entity,false);
    }

    static void strikeBelow(ServerLevel level,BlockPos feet,Entity source) {
        if (level.getBlockState(feet.below()).is(ECHO_ROOT.get())) sound(level,feet.below(),source,true);
    }

    @SubscribeEvent
    public static void knock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction()==PlayerInteractEvent.LeftClickBlock.Action.START
                && event.getLevel() instanceof ServerLevel l && !event.getEntity().isSpectator()
                && l.getBlockState(event.getPos()).is(ECHO_ROOT.get())) sound(l,event.getPos(),event.getEntity(),true);
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        var level=event.getLevel();
        var pos=event.getPos();
        var player=event.getEntity();
        var state=level.getBlockState(pos);
        if (player.isSpectator()) return;
        if (state.is(ECHO_ROOT.get()) && event.getItemStack().isEmpty() && event.getHand()==InteractionHand.MAIN_HAND) {
            if (level instanceof ServerLevel l) sound(l,pos,player,true);
        } else if (state.is(MARROW_ROOT.get()) && event.getItemStack().canPerformAction(ToolActions.AXE_STRIP)
                && player.mayBuild() && level.mayInteract(player,pos)) {
            if (level instanceof ServerLevel l) scrape(l,pos,player,event.getHand());
        } else return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    static void scrape(ServerLevel l,BlockPos pos,Player player,InteractionHand hand) {
        var state=l.getBlockState(pos);
        var tool=player.getItemInHand(hand);
        if (!state.is(MARROW_ROOT.get()) || !tool.canPerformAction(ToolActions.AXE_STRIP)) return;
        var params=new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN,Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.BLOCK_STATE,state).withParameter(LootContextParams.TOOL,tool)
                .withParameter(LootContextParams.THIS_ENTITY,player).create(LootContextParamSets.BLOCK);
        var drops=l.getServer().getLootData().getLootTable(SCRAPING).getRandomItems(params);
        if (!l.setBlockAndUpdate(pos,SCRAPED_ROOT.get().defaultBlockState())) return;
        for (var stack:drops) player.getInventory().placeItemBackInInventory(stack);
        tool.hurtAndBreak(1,player,p->p.broadcastBreakEvent(hand));
        l.playSound(null,pos,SoundEvents.AXE_STRIP,SoundSource.BLOCKS,1,.73f);
    }

    static boolean ringing(ServerLevel level,BlockPos pos) {
        var waves=ACTIVE.get(level);
        return waves!=null && waves.quietUntil.getOrDefault(pos,0L)>level.getGameTime();
    }

    static void sound(ServerLevel l,BlockPos pos,Entity source,boolean heavy) {
        var waves=ACTIVE.computeIfAbsent(l,key->new Waves());
        if (ringing(l,pos)) return;
        waves.quietUntil.put(pos.immutable(),l.getGameTime()+14);
        waves.pending.add(new Pulse(pos.immutable(),source.getUUID(),heavy,0));
    }

    @SubscribeEvent
    public static void propagate(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel l)) return;
        var waves=ACTIVE.get(l);
        if (waves==null) return;
        long now=l.getGameTime();
        waves.quietUntil.values().removeIf(until->until<=now);
        if (waves.pending.isEmpty() && waves.quietUntil.isEmpty()) { ACTIVE.remove(l); return; }
        if (now%2!=0 || waves.pending.isEmpty()) return;
        var batch=waves.pending;
        waves.pending=new ArrayList<>();
        for (var pulse:batch) advance(l,waves,pulse);
    }

    // Traverse only intact roots in loaded chunks. Each hop takes two ticks.
    private static void advance(ServerLevel l,Waves waves,Pulse pulse) {
        var pos=pulse.pos();
        if (!WoodInsect.loaded(l,pos) || !l.getBlockState(pos).is(ECHO_ROOT.get())) return;
        int links=0;
        for (var dir:Direction.values()) {
            var next=pos.relative(dir);
            if (!WoodInsect.loaded(l,next) || !l.getBlockState(next).is(ECHO_ROOT.get())) continue;
            links++;
            if (pulse.distance()>=48 || waves.quietUntil.containsKey(next)) continue;
            waves.quietUntil.put(next,l.getGameTime()+14);
            waves.pending.add(new Pulse(next,pulse.source(),pulse.heavy(),pulse.distance()+1));
        }
        l.sendParticles(ParticleTypes.MYCELIUM,pos.getX()+.5,pos.getY()+1.04,pos.getZ()+.5,5,.23,.05,.23,0);
        boolean end=links<=1 || links>=3;
        if (end || pulse.distance()==0) {
            float volume=pulse.distance()==0?1f:(pulse.heavy()?2.75f:1.8f);
            l.playSound(null,pos,SoundEvents.BAMBOO_WOOD_HIT,SoundSource.BLOCKS,volume,pulse.distance()==0?.78f:.52f);
            if (pulse.distance()>0) l.playSound(null,pos,SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(),
                    SoundSource.BLOCKS,volume,l.getBlockState(pos.north()).is(ECHO_ROOT.get())?.62f:.86f);
        }
        if (l.getEntity(pulse.source()) instanceof Player player && !player.isSpectator()) {
            int range=end?8:3;
            for (var husk:l.getEntitiesOfClass(SproutingHusk.class,new AABB(pos).inflate(range)))
                husk.hearRoot(l,player);
        }
    }
}
