package org.brahypno.noonworld;

import net.minecraft.data.PackOutput;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraftforge.client.model.generators.BlockModelBuilder;
import net.minecraftforge.client.model.generators.BlockStateProvider;
import net.minecraftforge.common.data.ExistingFileHelper;
import static org.brahypno.noonworld.WoodData.block;

final class WoodModels extends BlockStateProvider {
    WoodModels(PackOutput out, ExistingFileHelper files) {
        super(out, Noonworld.MODID, files);
    }

    @Override
    protected void registerStatesAndModels() {
        DeskModels.generate(this);
        itemModels().withExistingParent("dream_letter", mcLoc("item/generated"))
                .texture("layer0", mcLoc("item/paper"));
        simpleBlock(org.brahypno.noonworld.bounds.Legion.DEN_VEIL.get(),
                models().cubeAll("legion_den_veil", mcLoc("block/nether_portal")));
        for (var round : org.brahypno.noonworld.bounds.Legion.Round.values()) {
            var model = itemModels().withExistingParent(round.id + "_shot", mcLoc("item/generated"))
                    .texture("layer0", modLoc("item/" + round.id + "_shot"));
            if (round == org.brahypno.noonworld.bounds.Legion.Round.FLINT)
                model.texture("layer1", modLoc("item/flint_potion_glint"));
        }
        itemModels().withExistingParent("legion_musket", mcLoc("item/handheld"))
                .texture("layer0", modLoc("item/legion_musket"))
                .transforms().transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
                .rotation(0, 90, -45).translation(0, 0, -4).scale(1.55F).end()
                .transform(net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                .rotation(0, 90, -45).translation(0, 0, -4).scale(1.55F).end()
                .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                .rotation(0, 92, -29).translation(-2, 3, -6).scale(1.15F).end()
                .transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND)
                .rotation(0, 92, -29).translation(-2, 3, -6).scale(1.15F).end();
        for (var name : WoodData.SPECIES) {
            String p = name + "_";
            var planks = block(p + "planks");
            var texture = blockTexture(planks);
            simpleBlockWithItem(planks, cubeAll(planks));
            for (var base : java.util.List.of(p, "stripped_" + p)) {
                var wood = (RotatedPillarBlock) block(base + "wood");
                var bark = blockTexture(block(base + "log"));
                axisBlock(wood, bark, bark);
                parent(base + "wood", "");
            }
            stairsBlock((StairBlock) block(p + "stairs"), texture);
            slabBlock((SlabBlock) block(p + "slab"), texture, texture);
            fenceBlock((FenceBlock) block(p + "fence"), texture);
            fenceGateBlock((FenceGateBlock) block(p + "fence_gate"), texture);
            doorBlockWithRenderType((DoorBlock) block(p + "door"), modLoc("block/" + p + "door_bottom"),
                    modLoc("block/" + p + "door_top"), "cutout");
            trapdoorBlockWithRenderType((TrapDoorBlock) block(p + "trapdoor"), modLoc("block/" + p + "trapdoor"), true, "cutout");
            buttonBlock((ButtonBlock) block(p + "button"), texture);
            pressurePlateBlock((PressurePlateBlock) block(p + "pressure_plate"), texture);
            for (var part : java.util.List.of("stairs", "slab", "fence_gate", "pressure_plate")) parent(p + part, "");
            parent(p + "trapdoor", "_bottom");
            itemModels().buttonInventory(p + "button", texture);
            itemModels().fenceInventory(p + "fence", texture);
            itemModels().basicItem(block(p + "door").asItem());
        }
        for (var key : WoodData.LAYERS) ground(key, (WoodBlocks.GroundCover) block(key));
        axisBlock((RotatedPillarBlock) block("inscribed_bark"),modLoc("block/inscribed_bark"),modLoc("block/scarwood_end"));
        parent("inscribed_bark", "");
        itemModels().withExistingParent("lost_dead_spawn_egg", mcLoc("item/template_spawn_egg"));
        for (var root : java.util.List.of("echo_root","marrow_root","scraped_root"))
            simpleBlockWithItem(block(root),cubeAll(block(root)));
        itemModels().basicItem(WoodBlocks.ROOT_MARROW.get());
        itemModels().basicItem(WoodBlocks.RUBBING.get());
        var loose=getVariantBuilder(WoodBlocks.LOOSE_BARK.get());
        for (int stage=0;stage<=LooseBark.SPENT;stage++) {
            for (var dir:Direction.Plane.HORIZONTAL) {
                var model=models().orientable("loose_bark_"+stage,modLoc("block/scarwood_log"),
                        modLoc("block/loose_bark_"+Math.min(stage,LooseBark.OPEN)),modLoc("block/scarwood_end"));
                loose.partialState().with(LooseBark.STAGE,stage).with(LooseBark.FACING,dir)
                        .modelForState().modelFile(model).rotationY(((int)dir.toYRot()+180)%360).addModel();
            }
        }
        knot();
        darkFruit();
        for (var husk : HuskKind.values())
            itemModels().withExistingParent(husk.id() + "_spawn_egg", mcLoc("item/template_spawn_egg"));
        for (var beast : BeastKind.values())
            itemModels().withExistingParent(beast.id() + "_spawn_egg", mcLoc("item/template_spawn_egg"));
        for (var species : WoodSpecies.values()) {
            itemModels().withExistingParent(species.id() + "_spawn_egg", mcLoc("item/template_spawn_egg"));
            if (species.worm()) itemModels().withExistingParent(species.id(),mcLoc("item/generated"))
                    .texture("layer0",modLoc("item/"+species.id()));
        }
        for (var entry : WaxCoating.COVERS.entrySet()) {
            var coated = entry.getValue().get();
            var texture = blockTexture(coated);
            if (coated instanceof LanternBlock) {
                var name = texture.getPath().substring("block/".length());
                for (boolean hanging : new boolean[]{false,true}) {
                    var model = models().withExistingParent(name + (hanging ? "_hanging" : ""),
                                    mcLoc(hanging ? "block/template_hanging_lantern" : "block/template_lantern"))
                            .texture("lantern",texture).texture("particle",texture).renderType("cutout");
                    getVariantBuilder(coated).partialState().with(LanternBlock.HANGING,hanging)
                            .modelForState().modelFile(model).addModel();
                }
            } else simpleBlock(coated);
        }
    }

    private void darkFruit() {
        // Visible texels are x=1..10, y=0..11. Centre the item in all views,
        // but keep the stem flush with the underside of its support in-world.
        var texture = blockTexture(WoodBlocks.DARK_FRUIT.get());
        itemModels().withExistingParent("dark_fruit", mcLoc("item/generated"))
                .texture("layer0", texture).rootTransforms().translation(2f / 16, -2f / 16, 0);
        var variants = getVariantBuilder(WoodBlocks.DARK_FRUIT.get());
        for (int age = 0; age <= DarkFruit.RIPE; age++) {
            String name = age == DarkFruit.RIPE ? "dark_fruit" : "dark_fruit_" + age;
            variants.partialState().with(DarkFruit.AGE, age).modelForState().modelFile(fruitModel(name)).addModel();
        }
    }

    private BlockModelBuilder fruitModel(String name) {
        var texture = modLoc("block/" + name);
        var model = models().getBuilder(name).renderType("cutout")
                .texture("fruit", texture).texture("particle", texture);
        for (int angle : new int[]{-45, 45}) {
            var plane = model.element().from(3, 4, 8).to(13, 16, 8);
            plane.rotation().origin(8, 8, 8).axis(Direction.Axis.Y).angle(angle);
            plane.face(Direction.SOUTH).uvs(1, 0, 11, 12).texture("#fruit");
            plane.face(Direction.NORTH).uvs(11, 0, 1, 12).texture("#fruit");
            plane.end();
        }
        return model;
    }

    private void parent(String name, String suffix) {
        itemModels().withExistingParent(name, modLoc("block/" + name + suffix));
    }

    private static void box(BlockModelBuilder model, String texture, int x, int y, int z, int w, int h, int d) {
        model.element().from(x, y, z).to(x + w, y + h, z + d)
                .allFaces((direction, face) -> face.texture("#" + texture)).end();
    }

    private void ground(String name, WoodBlocks.GroundCover cover) {
        var builder = getVariantBuilder(cover);
        var top = name.equals("velvet_moss") ? modLoc("block/ink_moss") : blockTexture(cover);
        var side = name.equals("velvet_moss") ? modLoc("block/ink_moss_side") : top;
        for (int i = 1; i <= 3; i++) {
            int height = cover.height(i);
            var model = models().getBuilder(name + "_" + i).texture("particle", top).texture("top", top)
                    .texture("side", side).renderType("cutout");
            int base = i == 1 ? height : height - 1;
            model.element().from(0, 0, 0).to(16, base, 16)
                    .allFaces((dir, face) -> face.texture(dir.getAxis().isVertical() ? "#top" : "#side")).end();
            if (i > 1) {
                box(model, "top", 1, base, 2, 9, 1, 8);
                box(model, "top", 7, base, 10, 8, 1, 5);
                if (i == 3) box(model, "top", 10, base, 1, 5, 1, 9);
            }
            builder.partialState().with(WoodBlocks.GroundCover.DEPTH, i).modelForState().modelFile(model).addModel();
        }
    }

    private void knot() {
        var model = models().withExistingParent("branch_knot",mcLoc("block/block"))
                .texture("particle", modLoc("block/scarwood_log"))
                .texture("bark", modLoc("block/scarwood_log")).texture("thread", modLoc("block/knot_silk"))
                .texture("wood", modLoc("block/stripped_scarwood_log"));
        // Raise the hanging strands above the lower edge of the first-person view.
        var transforms = model.transforms();
        transforms.transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                .rotation(0, 18, 0).translation(-1, 4, 0).scale(.4f).end();
        transforms.transform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND)
                .rotation(0, 198, 0).translation(-1, 4, 0).scale(.4f).end();
        transforms.end();
        // Hooked branches loop through the binding beneath the low limb.
        box(model, "bark", 0, 11, 5, 6, 5, 6);
        box(model, "bark", 10, 11, 5, 6, 5, 6);
        box(model, "wood", 2, 10, 6, 3, 1, 4);
        box(model, "wood", 10, 10, 6, 4, 1, 4);
        box(model, "bark", 3, 6, 5, 10, 4, 6);
        box(model, "thread", 5, 5, 4, 2, 6, 8);
        box(model, "thread", 8, 5, 4, 2, 6, 8);
        box(model, "thread", 6, 6, 3, 3, 3, 2);
        box(model, "thread", 6, 1, 5, 1, 4, 1);
        box(model, "thread", 9, 3, 6, 1, 2, 1);
        simpleBlockWithItem(BranchKnot.BLOCK.get(), model);
    }
}
