package org.brahypno.noonworld;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.model.generators.BlockModelBuilder;

final class DeskModels {
    private DeskModels() {}

    static void generate(WoodModels out) {
        var model = out.models().getBuilder("writing_desk");
        for (var name : new String[]{"dark_oak_planks","stripped_spruce_log","gold_block","birch_planks",
                "red_wool","black_concrete","sandstone_top","shroomlight"})
            model.texture(name, ResourceLocation.withDefaultNamespace("block/"+name));
        model.texture("particle", "#dark_oak_planks");
        for (int x : new int[]{1, 12}) for (int z : new int[]{1, 12}) {
            part(model,"dark_oak_planks",x,0,z,x+3,1,z+3);
            part(model,"stripped_spruce_log",x-.25f,1,z-.25f,x+3.25f,2,z+3.25f);
            part(model,"dark_oak_planks",x,2,z,x+3,9,z+3);
        }
        part(model,"stripped_spruce_log",1,9,1,15,12,15);
        part(model,"gold_block",7,10,.6f,9,11,1);
        part(model,"dark_oak_planks",0,12,0,16,14,16);
        part(model,"red_wool",2,14,0,14,14.1f,16);
        part(model,"black_concrete",3,14.1f,2,13,14.5f,9);
        for (int x : new int[]{3,8}) part(model,"birch_planks",x+.1f,14.5f,2,x+4.9f,15,9);
        part(model,"red_wool",7.7f,15,2,8.3f,15.1f,8);
        part(model,"red_wool",7.7f,14.1f,1.9f,8.3f,15.1f,2);
        part(model,"red_wool",7.7f,14.1f,1,8.3f,14.2f,1.9f);
        part(model,"black_concrete",11,14.1f,11,14,16,14);
        part(model,"gold_block",11.5f,16,11.5f,13.5f,16.6f,13.5f);
        for(int i=0;i<4;i++) part(model,"sandstone_top",12+i*.5f,16.6f+i,12,13.25f+i*.5f,17.6f+i,12.5f);
        part(model,"gold_block",2,14.1f,11,5,14.6f,14);
        part(model,"sandstone_top",2.75f,14.6f,11.75f,4.25f,18,13.25f);
        part(model,"shroomlight",3,18,12,4,19.5f,13);
        out.horizontalBlock(WoodBlocks.DESK.get(),model);
        out.simpleBlockItem(WoodBlocks.DESK.get(),model);
        for(var item : new String[]{"forms_of_silence","memory_folio"})
            out.itemModels().withExistingParent(item,ResourceLocation.withDefaultNamespace("item/generated"))
                    .texture("layer0",ResourceLocation.fromNamespaceAndPath(Noonworld.MODID,"item/"+item));
    }

    private static void part(BlockModelBuilder model,String texture,float x,float y,float z,float a,float b,float c) {
        model.element().from(x,y,z).to(a,b,c).allFaces((side,face) ->
                face.texture("#"+texture).uvs(0,0,side.getAxis()==net.minecraft.core.Direction.Axis.X?c-z:a-x,
                        side.getAxis().isVertical()?c-z:b-y)).end();
    }
}
