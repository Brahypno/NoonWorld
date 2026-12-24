package org.brahypno.noonworld;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

import static org.brahypno.noonworld.InterwovenWood.floor;
import static org.brahypno.noonworld.WoodBlocks.*;

/** One instance per decoration pass. All random choices come from the placed feature. */
final class WoodTrees {
    private final WorldGenLevel world;
    private final RandomSource random;
    private final BlockPos center;

    WoodTrees(WorldGenLevel world, RandomSource random, BlockPos center) {
        this.world = world;
        this.random = random;
        this.center = center;
    }

    private net.minecraft.world.level.levelgen.structure.BoundingBox hallClip;

    // Plan the same pair on every pass. Only the current chunk owns the final writes.
    void hallTrees(BlockPos[] bases,net.minecraft.world.level.levelgen.structure.BoundingBox clip) {
        hallClip=clip;
        plan=new LinkedHashMap<>();
        for (var base:bases) giant(base);
        finishCanopy();
        plan.forEach((pos,state)->{
            if (clip.isInside(pos) && world.isEmptyBlock(pos)) world.setBlock(pos,state,2);
        });
        decorations.forEach(Runnable::run);
    }

    private boolean ink;
    private Map<BlockPos, BlockState> plan;
    private final Set<BlockPos> canopy = new HashSet<>();
    private final Set<BlockPos> branches = new HashSet<>();
    private final List<Runnable> decorations = new ArrayList<>();
    private boolean obstructed;

    // Check the entire branch network before consuming the sapling.
    void grow(Timber tree) {
        plan = new LinkedHashMap<>();
        if (tree == SCARWOOD || tree == TIERWOOD) forest(center, tree == TIERWOOD);
        else if (tree == ARCHROOT) giant(center);
        else if (tree == ROOTLING) {
            chooseShade(center);
            rootling(center, angle());
        } else if (tree == VEILWOOD || tree == STILTWOOD) {
            marsh(center, tree == STILTWOOD ? 1 : 0);
            if (tree == STILTWOOD) limb(tree, center, center.above(3), 0);
        } else ridge(center, Direction.Plane.HORIZONTAL.getRandomDirection(random), tree == CLIFFWOOD);
        if (obstructed || !branches.contains(center)) return;
        finishCanopy();
        if (plan.values().stream().noneMatch(state -> state.is(tree.foliage().get()))) return;
        plan.forEach((pos, state) -> world.setBlock(pos, state, 2));
        decorations.forEach(Runnable::run);
    }

    // World generation does not run normal neighbour updates. Seed the same six
    // face-connected distance layers that vanilla leaves maintain after felling.
    void finishCanopy() {
        var queue = new ArrayDeque<>(branches);
        for (int distance = 1; distance <= 6 && !queue.isEmpty(); distance++) {
            for (int count = queue.size(); count > 0; count--) {
                var from = queue.remove();
                for (var direction : Direction.values()) {
                    var pos = from.relative(direction);
                    if (!canopy.remove(pos)) continue;
                    var state = plan == null ? world.getBlockState(pos) : plan.get(pos);
                    if (!(state.getBlock() instanceof LeavesBlock)) continue;
                    var leaf = state.setValue(LeavesBlock.DISTANCE, distance);
                    if (plan == null) world.setBlock(pos, leaf, 2);
                    else plan.put(pos, leaf);
                    queue.add(pos);
                }
            }
        }
        // Trim unsupported tips before the first random tick to avoid free drops.
        for (var pos : canopy) {
            if (plan != null) plan.remove(pos);
            else if (world.getBlockState(pos).getBlock() instanceof LeavesBlock)
                world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private void chooseShade(BlockPos base) {
        ink = plan != null ? random.nextInt(4) == 0
                : (world.getBlockState(base.below()).getSeed(base) & 3) == 0;
    }

    private BlockPos support(BlockPos end) {
        if (hallClip!=null) return new BlockPos(end.getX(),center.getY()+10,end.getZ());
        if (plan == null) return floor(world, end.getX(), end.getZ());
        var foot = new BlockPos(end.getX(), center.getY(), end.getZ());
        for (int i = 0; i < 4 && world.isEmptyBlock(foot.below()); i++) foot = foot.below();
        return foot;
    }

    private void put(BlockPos p, BlockState state) {
        if (state.getBlock() instanceof LeavesBlock) {
            if (branches.contains(p)) return;
            canopy.add(p);
        } else {
            branches.add(p);
            canopy.remove(p);
        }
        if (plan == null) world.setBlock(p, state, 2);
        else if (world.isOutsideBuildHeight(p)) obstructed = true;
        else if (state.getBlock() instanceof LeavesBlock) plan.putIfAbsent(p, state);
        else plan.put(p, state);
    }

    private double angle() {
        return random.nextDouble() * Math.PI * 2;
    }

    private BlockPos radial(BlockPos p, double angle, double radius, int dy) {
        return p.offset((int) Math.round(Math.cos(angle) * radius), dy,
                (int) Math.round(Math.sin(angle) * radius));
    }

    // Only the feature's own chunk and its eight neighbours are writable.
    private boolean within(BlockPos p) {
        return Math.abs(p.getX() - center.getX()) <= 22 && Math.abs(p.getZ() - center.getZ()) <= 22;
    }

    private void wood(BlockPos p, BlockState state) {
        if (!within(p)) return;
        if (hallClip!=null) {
            put(p,state);
            return;
        }
        var old = world.getBlockState(p);
        if (old.isAir() || old.is(Blocks.WATER) || old.getBlock() instanceof LeavesBlock
                && (plan == null || !old.getValue(LeavesBlock.PERSISTENT))
                || old.getBlock() instanceof net.minecraft.world.level.block.BushBlock
                && (plan == null || p.equals(center) || old.canBeReplaced())) {
            put(p, state);
        } else if (plan != null && p.getY() >= center.getY()) {
            obstructed = true;
        }
    }

    // Follow a connected voxel path, including elbows where two coordinates change.
    private void limb(Timber tree, BlockPos from, BlockPos to, int radius) {
        int dx = to.getX() - from.getX(), dy = to.getY() - from.getY(), dz = to.getZ() - from.getZ();
        var axis = Math.abs(dy) >= Math.max(Math.abs(dx), Math.abs(dz))
                ? Direction.Axis.Y : Math.abs(dx) > Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z;
        var bark = tree.log().setValue(RotatedPillarBlock.AXIS, axis);
        int steps = Math.max(1, Math.max(Math.abs(dy), Math.max(Math.abs(dx), Math.abs(dz))));
        BlockPos previous = from;
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / steps;
            var p = from.offset(Math.round(t * dx), Math.round(t * dy), Math.round(t * dz));
            if (radius == 0 && previous.distManhattan(p) > 1) {
                wood(new BlockPos(p.getX(), previous.getY(), previous.getZ()), bark);
                wood(new BlockPos(p.getX(), p.getY(), previous.getZ()), bark);
            }
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x*x + z*z <= radius*radius + radius/2) wood(p.offset(x, 0, z), bark);
                }
            }
            previous = p;
        }
    }

    private void foliage(Timber tree, BlockPos p, int rx, int ry, int rz) {
        var leaves = tree.leaves().setValue(INK, ink);
        for (int x = -rx; x <= rx; x++) for (int z = -rz; z <= rz; z++) {
            double r = (double) (x*x)/(rx*rx) + (double) (z*z)/(rz*rz);
            if (r > 1.15) continue;
            for (int y = -ry; y <= ry; y++) {
                double distance = r + (double) (y*y)/(ry*ry);
                if (distance > 0.65 && distance > 0.72 + random.nextDouble() * 0.48) continue;
                BlockPos leaf = p.offset(x, y, z);
                if (within(leaf) && (hallClip!=null || world.isEmptyBlock(leaf))) put(leaf, leaves);
            }
        }
    }

    private void pendant(BlockPos p, Block plant, int length) {
        if (!within(p)) return;
        if (hallClip!=null && !hallClip.isInside(p)) return;
        if (plan == null) WoodLandscape.hang(world, p, plant, length);
        else decorations.add(() -> WoodLandscape.hang(world, p, plant, length));
    }

    private BlockPos leaning(Timber tree, BlockPos p, int height, int radius, double a) {
        BlockPos knee = radial(p, a, 1 + random.nextInt(2), height / 3);
        BlockPos fork = radial(knee, a + 1.4, 1, height / 3);
        BlockPos top = radial(fork, a - 0.8, 1 + random.nextInt(2), height - height/3*2);
        limb(tree, p, knee, radius);
        limb(tree, knee, fork, radius);
        limb(tree, fork, top, Math.max(0, radius - 1));
        return top;
    }

    private void buttresses(Timber tree, BlockPos base, int count, int length) {
        double a = angle();
        for (int i = 0; i < count; i++, a += 2.4) {
            var foot = radial(base, a, length + random.nextInt(3), 0);
            foot = support(foot);
            var bend = radial(base, a + 0.35, length/2.0, 1);
            limb(tree, base.above(2 + random.nextInt(4)), bend, 0);
            limb(tree, bend, foot, 0);
        }
    }

    void forest(BlockPos p, boolean tiered) {
        chooseShade(p);
        Timber tree = tiered ? TIERWOOD : SCARWOOD;
        int height = (tiered ? 16 : 24) + random.nextInt(tiered ? 8 : 11);
        double a = angle();
        var top = leaning(tree, p, height, tiered ? 0 : 1, a);
        buttresses(tree, p, tiered ? 3 : 5, tiered ? 2 : 4);
        int count = tiered ? 7 : 9;
        for (int i = 0; i < count; i++) {
            a += 2.4 + random.nextDouble() * 0.55;
            int y = tiered ? height - 3 - (i%3)*4 : 6 + random.nextInt(height - 7);
            var origin = new BlockPos(p.getX() + Math.round((top.getX()-p.getX())*(float)y/height),
                    p.getY()+y, p.getZ()+Math.round((top.getZ()-p.getZ())*(float)y/height));
            // Anchor the offshoot to the trunk instead of a free-floating leaf cluster.
            var joint = trunkAt(origin, tree);
            var elbow = radial(joint, a, 2, random.nextInt(3));
            var tip = radial(elbow, a + random.nextDouble() - 0.5, 2 + random.nextInt(4), tiered ? 0 : 2);
            limb(tree, joint, elbow, 0);
            limb(tree, elbow, tip, 0);
            foliage(tree, tip, 3 + random.nextInt(2), tiered ? 1 : 2, 3);
            if (!tiered) foliage(tree, radial(tip, a + 1.5, 2, 1), 2, 2, 3);
            if (i%3 == 0) pendant(elbow.below(), PAPER_EAR.get(), 1);
            else if (i%3 == 1) pendant(elbow.below(), DARK_FRUIT.get(), 1);
            pendant(elbow.above(), BOUGH_MOSS.get(), 1);
            if (!within(tip)) continue;
            var lowest = tip.below();
            for (int j = 0; j < 4 && (!world.isEmptyBlock(lowest)
                    || plan != null && plan.containsKey(lowest)); j++) lowest = lowest.below();
            if (random.nextBoolean()) pendant(lowest, SILK_VINE.get(), 2 + random.nextInt(6));
            else pendant(lowest, BELL_BLOOM.get(), 1);
        }
        foliage(tree, top, 4, tiered ? 1 : 3, 4);
        // Only mark naturally generated trees. Do not consume any of the canopy RNG.
        if (!tiered && plan==null && (tree.log().getSeed(p)&3)==0) {
            var mark=p.above(2);
            for (var dir:Direction.Plane.HORIZONTAL) {
                var face=mark.relative(dir);
                if (world.getBlockState(face).is(tree.stem().get()) && world.isEmptyBlock(face.relative(dir))) {
                    world.setBlock(face, INSCRIBED_BARK.get().defaultBlockState(), 2);
                    break;
                }
            }
        }
    }

    private BlockPos trunkAt(BlockPos point, Timber tree) {
        for (var candidate : BlockPos.spiralAround(point, 4, Direction.EAST, Direction.SOUTH)) {
            if ((plan == null ? world.getBlockState(candidate) : plan.getOrDefault(candidate, Blocks.AIR.defaultBlockState())).is(tree.stem().get())) return candidate.immutable();
        }
        return point;
    }

    private void rootling(BlockPos base, double angle) {
        var branch = leaning(ROOTLING, base, 6 + random.nextInt(7), 0, angle);
        foliage(ROOTLING, branch, 3, 2, 3);
        foliage(ROOTLING, branch.offset(1, 1, -1), 2, 2, 3);
        pendant(branch.below(3), DARK_FRUIT.get(), 1);
    }

    void giant(BlockPos p) {
        chooseShade(p);
        int height = 36 + random.nextInt(17);
        double a = angle();
        var top = leaning(ARCHROOT, p, height, 2, a);
        for (int i = 0; i < 10; i++, a += 2.4) {
            var start = trunkAt(top.below(5 + random.nextInt(14)), ARCHROOT);
            var elbow = radial(start, a, 4, 1 + random.nextInt(4));
            var end = radial(elbow, a + 0.45, 3 + random.nextInt(4), 3);
            limb(ARCHROOT, start, elbow, 1);
            limb(ARCHROOT, elbow, end, 0);
            foliage(ARCHROOT, end, 5, 3 + random.nextInt(3), 5);
            foliage(ARCHROOT, end.above(3), 3, 3, 4);
        }
        foliage(ARCHROOT, top, 6, 4, 6);
        for (int i = 0; i < 5 + height%3; i++, a += 2.4) {
            int radius = 10 + random.nextInt(6);
            var tip = radial(p, a, radius, 0);
            var foot = support(tip);
            var arch = radial(p, a + 0.23, radius*0.56, 5 + random.nextInt(5));
            var elbow = radial(p, a, radius*0.85, 3);
            limb(ARCHROOT, p.above(3 + random.nextInt(5)), arch, 1);
            limb(ARCHROOT, arch, elbow, 1);
            limb(ARCHROOT, elbow, foot, 1);
            if (i == 0 || i == 3) {
                rootling(arch.above(), a);
            }
            pendant(arch.below(), i%2 == 0 ? BINDING_VINE.get() : BEARD_FUNGUS.get(), i%2 == 0 ? 4 : 1);
            pendant(arch.above(), RIDGE_GRASS.get(), 1);
            pendant(foot.east(2), ROOT_FUNGUS.get(), 1);
        }
    }

    void marsh(BlockPos p, int depth) {
        chooseShade(p);
        boolean stilt = depth > 0;
        Timber tree = stilt ? STILTWOOD : VEILWOOD;
        double a = angle();
        var base = p.above(stilt ? depth + 2 : 0);
        int height = stilt ? 7 + random.nextInt(5) : 14 + random.nextInt(9);
        BlockPos top = leaning(tree, base, height, 0, a);
        buttresses(tree, base, 4 + random.nextInt(3), stilt ? 2 : 3);
        foliage(tree, top, 4, 2, 4);
        for (int i = 0; i < (stilt ? 4 : 7); i++, a += 2.4) {
            var joint = trunkAt(top.below(2 + random.nextInt(4)), tree);
            var elbow = radial(joint, a, 2, 2);
            var tip = radial(elbow, a + 0.27, stilt ? 1 : 3 + random.nextInt(3), stilt ? 1 : -1);
            limb(tree, joint, elbow, 0);
            limb(tree, elbow, tip, 0);
            foliage(tree, tip, 3, stilt ? 1 : 2, 3);
            if (stilt) continue;
            for (int j = 0; j < 5; j++) {
                var end = radial(tip, a + random.nextDouble()*3 - 1.5, 2, 0);
                int drop = 2 + random.nextInt(7);
                if (!within(end)) continue;
                for (int k = 1; k <= drop; k++) {
                    if (world.isEmptyBlock(end.below(k))) put(end.below(k), tree.leaves().setValue(INK, ink));
                }
                pendant(end.below(drop + 1), WATER_VINE.get(), 1 + random.nextInt(4));
            }
        }
    }

    void ridge(BlockPos p, Direction wind, boolean cliff) {
        chooseShade(p);
        if (cliff) {
            var elbow = p.relative(wind, 3 + random.nextInt(4));
            limb(CLIFFWOOD, p, elbow, 0);
            var top = leaning(CLIFFWOOD, elbow, 7 + random.nextInt(7), 0, angle());
            foliage(CLIFFWOOD, top, 3, 2, 3);
            foliage(CLIFFWOOD, top.relative(wind, 2).below(2), 2, 2, 3);
            pendant(elbow.below(), CLIFF_VINE.get(), 2 + random.nextInt(4));
            return;
        }
        int height = 18 + random.nextInt(13);
        var bend = p.above(height/3).relative(wind, 1);
        var top = bend.above(height-height/3).relative(wind, 1 + random.nextInt(3));
        limb(WINDPINE, p, bend, 0);
        limb(WINDPINE, bend, top, 0);
        buttresses(WINDPINE, p, 3, 2);
        for (int dy = 2; dy < height - 5; dy += 2 + random.nextInt(4)) {
            var start = trunkAt(top.below(dy), WINDPINE);
            int reach = 2 + random.nextInt(3) + dy/7;
            var tip = start.relative(wind, reach).relative(wind.getClockWise(), random.nextInt(5)-2).above(1);
            limb(WINDPINE, start, tip, 0);
            foliage(WINDPINE, tip, 3, 1, 3);
            foliage(WINDPINE, tip.relative(wind.getOpposite(), 2).above(), 2, 1, 2);
        }
        foliage(WINDPINE, top, 2, 2, 2);
    }
}
