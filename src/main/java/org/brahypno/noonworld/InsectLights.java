package org.brahypno.noonworld;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraftforge.event.ForgeEventFactory;

final class InsectLights {
    private static final Map<ServerLevel, Map<BlockPos, Progress>> DAMAGE = new WeakHashMap<>();
    private static final class Progress {
        BlockState state;
        long last;
        int ticks, workers;
    }

    // Skip empty sections and palettes without candidates. Never load a neighbouring chunk for AI.
    static List<BlockPos> nearby(ServerLevel level, BlockPos center, int radius, Predicate<BlockState> match) {
        var result = new ArrayList<BlockPos>();
        int x0 = center.getX()-radius, x1 = center.getX()+radius;
        int z0 = center.getZ()-radius, z1 = center.getZ()+radius;
        int y0 = Math.max(level.getMinBuildHeight(), center.getY()-radius);
        int y1 = Math.min(level.getMaxBuildHeight()-1, center.getY()+radius);
        var cursor = new BlockPos.MutableBlockPos();
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
            var chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) continue;
            for (int cy = y0 >> 4; cy <= y1 >> 4; cy++) {
                var section = chunk.getSection(level.getSectionIndexFromSectionY(cy));
                if (section.hasOnlyAir() || !section.maybeHas(match)) continue;
                for (int y = Math.max(cy*16,y0); y <= Math.min(cy*16+15,y1); y++)
                    for (int x = Math.max(cx*16,x0); x <= Math.min(cx*16+15,x1); x++) {
                        int dx = x - center.getX(), dy = y - center.getY();
                        int remaining = radius * radius - dx * dx - dy * dy;
                        if (remaining < 0) continue;
                        int reach = (int) Math.sqrt(remaining);
                        int end = Math.min(cz * 16 + 15, center.getZ() + reach);
                        for (int z = Math.max(cz * 16, center.getZ() - reach); z <= end; z++) {
                            if (match.test(section.getBlockState(x&15,y&15,z&15))) result.add(cursor.set(x,y,z).immutable());
                        }
                    }
            }
        }
        return result;
    }

    static int duration(BlockState s) {
        if (s.is(Blocks.TORCH) || s.is(Blocks.WALL_TORCH) || s.is(Blocks.SOUL_TORCH)
                || s.is(Blocks.SOUL_WALL_TORCH)) return 240;
        if (s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT)) return 800;
        return WaxCoating.cover(s) == null ? 0 : 640;
    }

    private static int resistance(BlockState state) {
        if (state.hasBlockEntity() || state.is(Blocks.TINTED_GLASS)) return 0;
        if (state.is(BlockTags.LEAVES)) return 36;
        if (state.is(Blocks.GLASS_PANE) || state.getBlock() instanceof StainedGlassPaneBlock) return 60;
        if (state.is(Blocks.GLASS) || state.getBlock() instanceof StainedGlassBlock) return 100;
        if (state.is(BlockTags.WOOL)) return 120;
        if (state.is(BlockTags.PLANKS) || state.is(BlockTags.WOODEN_DOORS)
                || state.is(BlockTags.WOODEN_TRAPDOORS)) return 240;
        return 0;
    }

    static boolean clear(WoodInsect insect, BlockPos target, boolean sensing) {
        var level = insect.level();
        var hit = level.clip(new ClipContext(insect.getEyePosition(), Vec3.atCenterOf(target),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, insect) {
            private boolean throughWall;
            @Override
            public net.minecraft.world.phys.shapes.VoxelShape getBlockShape(BlockState state,
                    net.minecraft.world.level.BlockGetter world, BlockPos pos) {
                if (sensing) {
                    int cost = resistance(state);
                    if (cost > 0 && cost <= 100) return Shapes.empty();
                    if (cost > 100 && !throughWall && (cost < 240 || insect.heavyBite())) {
                        throughWall = true;
                        return Shapes.empty();
                    }
                }
                return super.getBlockShape(state, world, pos);
            }
        });
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(target);
    }

    static BlockPos find(WoodInsect insect, ServerLevel level) {
        int range = insect.kind.bee() ? 24 : 32;
        BlockPos best = null;
        double score = -1;
        for (var pos : nearby(level, insect.blockPosition(), range, s -> duration(s) > 0)) {
            double distance = insect.distanceToSqr(Vec3.atCenterOf(pos));
            double value = 1024 * level.getBlockState(pos).getLightEmission(level,pos) - distance;
            if (distance <= range*range && value > score && clear(insect, pos, true)) {
                best = pos;
                score = value;
            }
        }
        return best;
    }

    static Vec3 breach(ServerLevel level, WoodInsect insect, BlockPos lamp) {
        var eye = insect.getEyePosition();
        var hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(lamp),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, insect));
        var pos = hit.getBlockPos();
        if (hit.getType() == HitResult.Type.MISS || pos.equals(lamp)) return null;
        var state = level.getBlockState(pos);
        int cost = resistance(state);
        if (cost == 0 || (cost == 240 && !insect.heavyBite()) || state.getDestroySpeed(level,pos)<0
                || !state.canEntityDestroy(level,pos,insect) || !ForgeEventFactory.getMobGriefingEvent(level,insect)
                || !clear(insect,lamp,true)) return null;
        if (eye.distanceToSqr(hit.getLocation()) <= .81)
            work(level,insect,pos,state,cost,true);
        return hit.getLocation().add(0,-insect.getEyeHeight(),0);
    }

    static void touch(ServerLevel level, WoodInsect insect, BlockPos pos) {
        var state = level.getBlockState(pos);
        int duration = duration(state);
        if (duration == 0 || insect.distanceToSqr(Vec3.atCenterOf(pos)) > 1.44
                || !clear(insect,pos,false) || !ForgeEventFactory.getMobGriefingEvent(level,insect)) return;
        work(level,insect,pos,state,duration,false);
    }

    private static void work(ServerLevel level, WoodInsect insect, BlockPos pos, BlockState state,
                             int duration, boolean barrier) {
        var progress = DAMAGE.computeIfAbsent(level, l -> new HashMap<>());
        long now = level.getGameTime();
        progress.values().removeIf(p -> now - p.last >= 100);
        var p = progress.computeIfAbsent(pos, k -> new Progress());
        if (p.state != state) {
            p.state = state;
            p.ticks = 0;
        }
        if (now != p.last) p.workers = 0;
        p.last = now;
        if (++p.workers > 4) return;
        int previous = p.ticks;
        p.ticks += barrier && insect.heavyBite() ? 3 : 1;
        if (barrier && previous / 15 != p.ticks / 15) {
            var sound = state.getSoundType(level,pos,insect);
            level.playSound(null,pos,sound.getHitSound(),SoundSource.HOSTILE,.8f,.75f);
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,state),
                    pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,12,.35,.35,.35,.07);
        } else if (!barrier && p.ticks % (p.ticks > duration * .75 ? 5 : 25) == 0)
            level.sendParticles(ParticleTypes.WAX_ON,pos.getX()+.5,pos.getY()+.7,pos.getZ()+.5,3,.15,.15,.15,.02);
        if (p.ticks < duration) return;
        progress.remove(pos);
        if (!ForgeEventFactory.onEntityDestroyBlock(insect,pos,state)) return;
        if (barrier) level.destroyBlock(pos,true,insect);
        else if (state.getBlock() instanceof CampfireBlock) {
            CampfireBlock.dowse(insect,level,pos,state);
            level.setBlockAndUpdate(pos,state.setValue(CampfireBlock.LIT,false));
        } else if (duration == 240) level.destroyBlock(pos,true,insect);
        else level.setBlockAndUpdate(pos,WaxCoating.cover(state).withPropertiesOf(state));
    }

    private InsectLights() {}
}
