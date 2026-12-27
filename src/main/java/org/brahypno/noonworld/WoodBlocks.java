package org.brahypno.noonworld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.WaterlilyBlock;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

final class WoodBlocks {
    private static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, Noonworld.MODID);
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Noonworld.MODID);

    static final RegistryObject<Block> DESK = withItem("writing_desk", WritingDesk::new);
    static final RegistryObject<Item> SILENCE = ITEMS.register("forms_of_silence",
            () -> new Item(new Item.Properties().stacksTo(1)));
    static final RegistryObject<Item> MEMOIR = ITEMS.register("memory_folio",
            () -> new Item(new Item.Properties().stacksTo(1)));
    static final RegistryObject<Block> HUMUS = soil("humus");
    static final RegistryObject<Block> ROOT_SOIL = soil("root_soil");
    static final RegistryObject<Block> PEAT = soil("peat");
    static final RegistryObject<Block> SHALE_SOIL = soil("shale_soil");
    static final RegistryObject<Block> SILT = soil("silt");
    static final RegistryObject<Block> PAIRED_GRASS = plant("paired_grass");
    static final RegistryObject<Block> COIL_FERN = plant("coil_fern");
    static final RegistryObject<Block> BELL_BLOOM = plant("bell_bloom");
    static final RegistryObject<Block> SILK_VINE = plant("silk_vine");
    static final RegistryObject<Block> RIDGE_GRASS = plant("ridge_grass");
    static final RegistryObject<Block> FAN_FERN = plant("fan_fern");
    static final RegistryObject<Block> MARROW_CUP = plant("marrow_cup");
    static final RegistryObject<Block> ROOT_FUNGUS = plant("root_fungus");
    static final RegistryObject<Block> SEDGE = plant("sedge");
    static final RegistryObject<Block> WATER_VINE = plant("water_vine");
    static final RegistryObject<Block> WATER_CUP = BLOCKS.register("water_cup", () -> new Understory("water_cup"));
    static final RegistryObject<Block> POOL_CAP = plant("pool_cap");
    static final RegistryObject<Block> NEEDLE_GRASS = plant("needle_grass");
    static final RegistryObject<Block> IRON_FERN = plant("iron_fern");
    static final RegistryObject<Block> STAR_BLOOM = plant("star_bloom");
    static final RegistryObject<Block> GRAVEL_CAP = plant("gravel_cap");

    static final RegistryObject<Block> HOOK_BUSH = plant("hook_bush");
    static final RegistryObject<Block> PAPER_EAR = plant("paper_ear");
    static final RegistryObject<Block> BOUGH_MOSS = plant("bough_moss");
    static final RegistryObject<Block> JOINT_BUSH = plant("joint_bush");
    static final RegistryObject<Block> BINDING_VINE = plant("binding_vine");
    static final RegistryObject<Block> BEARD_FUNGUS = plant("beard_fungus");
    static final RegistryObject<Block> DEW_BUSH = plant("dew_bush");
    static final RegistryObject<Block> CRESCENT_PAD = BLOCKS.register("crescent_pad",
            () -> new WaterlilyBlock(Block.Properties.copy(Blocks.LILY_PAD)) {
                @Override
                public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
                    // Forge identifies the vanilla lily pad by block identity when checking plant support.
                    return Blocks.LILY_PAD.defaultBlockState().canSurvive(level, pos);
                }
            });
    static final RegistryObject<Block> VELVET_MOSS = plant("velvet_moss");
    static final RegistryObject<Block> WELL_MOSS = plant("well_moss");
    static final RegistryObject<Block> THORN_BUSH = plant("thorn_bush");
    static final RegistryObject<Block> CLIFF_VINE = plant("cliff_vine");
    static final RegistryObject<Block> BLACK_LICHEN = plant("black_lichen");
    static final RegistryObject<Block> DARK_FRUIT = withItem("dark_fruit", DarkFruit::new);
    static final RegistryObject<Block> LEAF_MOULD = soil("leaf_mould");
    static final RegistryObject<Block> ROTTING_LITTER = plant("rotting_litter");

    static final BooleanProperty INK = BooleanProperty.create("ink");

    private static final class ForestLeaves extends LeavesBlock {
        ForestLeaves() {
            super(Properties.copy(Blocks.OAK_LEAVES));
            registerDefaultState(defaultBlockState().setValue(INK, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(INK);
        }
    }

    static final class Timber {
        private final RegistryObject<Block> stem, stripped, foliage, sapling;
        private final RegistryObject<Block> strippedWood;

        Timber(String name) {
            stem = withItem(name + "_log", () -> new ForestLog(this, false));
            stripped = withItem("stripped_" + name + "_log",
                    () -> new RotatedPillarBlock(Block.Properties.copy(Blocks.STRIPPED_OAK_LOG)));
            withItem(name + "_wood", () -> new ForestLog(this, true));
            strippedWood = withItem("stripped_" + name + "_wood",
                    () -> new RotatedPillarBlock(Block.Properties.copy(Blocks.STRIPPED_OAK_WOOD)));
            var planks = withItem(name + "_planks", () -> new Block(Block.Properties.copy(Blocks.OAK_PLANKS)));
            withItem(name + "_stairs", () -> new StairBlock(() -> planks.get().defaultBlockState(),
                    Block.Properties.copy(Blocks.OAK_STAIRS)));
            withItem(name + "_slab", () -> new SlabBlock(Block.Properties.copy(Blocks.OAK_SLAB)));
            withItem(name + "_fence", () -> new FenceBlock(Block.Properties.copy(Blocks.OAK_FENCE)));
            withItem(name + "_fence_gate", () -> new FenceGateBlock(Block.Properties.copy(Blocks.OAK_FENCE_GATE), WoodType.OAK));
            withItem(name + "_door", () -> new DoorBlock(Block.Properties.copy(Blocks.OAK_DOOR), BlockSetType.OAK));
            withItem(name + "_trapdoor", () -> new TrapDoorBlock(Block.Properties.copy(Blocks.OAK_TRAPDOOR), BlockSetType.OAK));
            withItem(name + "_button", () -> new ButtonBlock(Block.Properties.copy(Blocks.OAK_BUTTON),
                    BlockSetType.OAK, 30, true));
            withItem(name + "_pressure_plate", () -> new PressurePlateBlock(PressurePlateBlock.Sensitivity.EVERYTHING,
                    Block.Properties.copy(Blocks.OAK_PRESSURE_PLATE), BlockSetType.OAK));
            foliage = withItem(name + "_leaves", ForestLeaves::new);
            sapling = withItem(name + "_sapling", () -> new WoodSapling(this));
        }

        RegistryObject<Block> stem() { return stem; }
        RegistryObject<Block> stripped() { return stripped; }
        RegistryObject<Block> foliage() { return foliage; }
        RegistryObject<Block> sapling() { return sapling; }

        BlockState log() {
            return stem.get().defaultBlockState().setValue(ForestLog.BARK, true);
        }

        BlockState leaves() {
            return foliage.get().defaultBlockState();
        }
    }

    static final Timber SCARWOOD = tree("scarwood");
    static final RegistryObject<Block> INSCRIBED_BARK = withItem("inscribed_bark", () -> new ForestLog(SCARWOOD, false));
    static final RegistryObject<Block> LOOSE_BARK = BLOCKS.register("loose_bark", LooseBark::new);
    static final RegistryObject<Block> ECHO_ROOT = withItem("echo_root", EchoRoot::new);
    static final RegistryObject<Block> MARROW_ROOT = withItem("marrow_root", () -> new Block(Block.Properties.copy(Blocks.OAK_PLANKS)));
    static final RegistryObject<Block> SCRAPED_ROOT = withItem("scraped_root", () -> new Block(Block.Properties.copy(Blocks.OAK_PLANKS)));
    static final RegistryObject<Item> ROOT_MARROW = ITEMS.register("root_marrow", () -> new Item(new Item.Properties()));
    static final RegistryObject<Item> RUBBING = ITEMS.register("bark_rubbing", () -> new Item(new Item.Properties()));
    static final Timber TIERWOOD = tree("tierwood");
    static final Timber ARCHROOT = tree("archroot");
    static final Timber ROOTLING = tree("rootling");
    static final Timber VEILWOOD = tree("veilwood");
    static final Timber STILTWOOD = tree("stiltwood");
    static final Timber WINDPINE = tree("windpine");
    static final Timber CLIFFWOOD = tree("cliffwood");

    private static Timber tree(String name) {
        return new Timber(name);
    }

    static void register(IEventBus bus) {
        WoodSpecies.register(bus, ITEMS);
        BeastKind.register(bus, ITEMS);
        HuskKind.register(bus, ITEMS);
        LostDead.register(bus, ITEMS);
        WaxCoating.register(BLOCKS);
        ITEMS.register("water_cup", () -> new PlaceOnWaterBlockItem(WATER_CUP.get(), new Item.Properties()));
        ITEMS.register("crescent_pad", () -> new PlaceOnWaterBlockItem(CRESCENT_PAD.get(), new Item.Properties()));
        ITEMS.register("branch_knot", () -> new BlockItem(BranchKnot.BLOCK.get(), new Item.Properties()));
        BLOCKS.register(bus);
        ITEMS.register(bus);

        var tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Noonworld.MODID);
        tabs.register("noonworld", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.noonworld"))
                .icon(() -> SCARWOOD.sapling().get().asItem().getDefaultInstance())
                .displayItems((parameters, output) -> ITEMS.getEntries().forEach(item -> output.accept(item.get())))
                .build());
        tabs.register(bus);
    }

    private static RegistryObject<Block> soil(String name) {
        return withItem(name, () -> new Block(Block.Properties.copy(Blocks.DIRT)));
    }

    private static RegistryObject<Block> plant(String name) {
        return withItem(name, () -> switch (name) {
            case "black_lichen", "bough_moss" -> new GroundCover(1, 2, 3);
            case "rotting_litter" -> new GroundCover(2, 3, 5);
            case "well_moss" -> new GroundCover(4, 6, 8);
            case "velvet_moss" -> new GroundCover(2, 5, 8);
            default -> new Understory(name);
        });
    }

    private static RegistryObject<Block> withItem(String name, java.util.function.Supplier<Block> factory) {
        var block = BLOCKS.register(name, factory);
        ITEMS.register(name, () -> {
            var properties = new Item.Properties();
            if (block == DARK_FRUIT) properties.food(new net.minecraft.world.food.FoodProperties.Builder()
                    .nutrition(3).saturationMod(.3f).build());
            return new BlockItem(block.get(), properties);
        });
        return block;
    }

    static boolean soil(BlockState state) {
        return state.is(LEAF_MOULD.get()) || state.is(HUMUS.get()) || state.is(ROOT_SOIL.get()) || state.is(PEAT.get())
                || state.is(SILT.get()) || state.is(SHALE_SOIL.get());
    }

    // Generated limbs have continuous bark. Logs placed from the inventory show cut ends.
    private static final class ForestLog extends RotatedPillarBlock {
        static final BooleanProperty BARK = BooleanProperty.create("bark");

        private final RegistryObject<Block> stripped;

        ForestLog(Timber timber, boolean allBark) {
            super(Properties.copy(Blocks.OAK_LOG));
            stripped = allBark ? timber.strippedWood : timber.stripped();
            registerDefaultState(defaultBlockState().setValue(BARK, allBark));
        }

        @Override
        public BlockState getToolModifiedState(BlockState state, UseOnContext context, ToolAction action, boolean simulate) {
            if (action == ToolActions.AXE_STRIP && context.getItemInHand().canPerformAction(action)) {
                return stripped.get().defaultBlockState().setValue(AXIS, state.getValue(AXIS));
            }
            return super.getToolModifiedState(state, context, action, simulate);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(BARK);
        }
    }

    static final class GroundCover extends CarpetBlock {
        static final IntegerProperty DEPTH = IntegerProperty.create("depth", 1, 3);
        private final VoxelShape[] shapes;

        GroundCover(int low, int mid, int high) {
            super(Properties.copy(Blocks.MOSS_CARPET).offsetType(OffsetType.NONE).noOcclusion());
            shapes = new VoxelShape[]{box(0, 0, 0, 16, low, 16), box(0, 0, 0, 16, mid, 16),
                    box(0, 0, 0, 16, high, 16)};
            registerDefaultState(defaultBlockState().setValue(DEPTH, 1));
        }

        int height(int depth) {
            return (int) (shapes[depth - 1].max(Direction.Axis.Y) * 16);
        }

        @Override
        @SuppressWarnings("deprecation") // BlockState delegates replacement checks here in 1.20.1.
        public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
            return context.getItemInHand().is(asItem()) && state.getValue(DEPTH) < 3
                    && (!context.replacingClickedOnBlock() || context.getClickedFace() == Direction.UP);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            var old = context.getLevel().getBlockState(context.getClickedPos());
            return old.is(this) ? old.setValue(DEPTH, Math.min(3, old.getValue(DEPTH) + 1)) : defaultBlockState();
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(DEPTH);
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return shapes[state.getValue(DEPTH) - 1];
        }
    }

    private static final class Understory extends BushBlock {
        private final boolean hanging;
        private final boolean floating;

        Understory(String name) {
            super(Properties.copy(Blocks.POPPY).noCollission().noOcclusion());
            hanging = name.endsWith("_vine") || name.equals("bell_bloom") || name.equals("paper_ear")
                    || name.equals("beard_fungus");
            floating = name.equals("water_cup");
        }

        @Override
        public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            if (hanging) {
                var above = level.getBlockState(pos.above());
                return above.is(this) || above.getBlock() instanceof LeavesBlock
                        || above.isFaceSturdy(level, pos.above(), Direction.DOWN);
            }
            var below = level.getBlockState(pos.below());
            if (floating) return below.is(Blocks.WATER) && below.getFluidState().isSource();
            return super.canSurvive(state, level, pos);
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return soil(state) || state.getBlock() instanceof RotatedPillarBlock || state.getBlock() instanceof LeavesBlock
                    || state.is(Blocks.TUFF) || state.is(Blocks.DEEPSLATE) || super.mayPlaceOn(state, level, pos);
        }
    }

    private WoodBlocks() {}
}
