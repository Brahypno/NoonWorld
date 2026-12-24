package org.brahypno.noonworld;

import java.util.Map;
import java.util.Set;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.data.tags.BiomeTagsProvider;
import net.minecraftforge.common.data.DatapackBuiltinEntriesProvider;
import net.minecraftforge.data.event.GatherDataEvent;

final class EchoHallData {
    private static final TagKey<Biome> BIOMES=TagKey.create(Registries.BIOME,WoodData.id("has_structure/echo_hall"));

    private EchoHallData() {}

    static void gather(GatherDataEvent event) {
        var gen=event.getGenerator();
        var out=gen.getPackOutput();
        gen.addProvider(event.includeServer(),new BiomeTagsProvider(out,event.getLookupProvider(),
                Noonworld.MODID,event.getExistingFileHelper()) {
            @Override protected void addTags(net.minecraft.core.HolderLookup.Provider lookup) {
                tag(BIOMES).add(InterwovenWood.ROOTS);
            }
        });
        var builder=new RegistrySetBuilder()
                .add(Registries.STRUCTURE,ctx->{
                    var settings=new Structure.StructureSettings(ctx.lookup(Registries.BIOME).getOrThrow(BIOMES),
                            Map.of(),GenerationStep.Decoration.UNDERGROUND_STRUCTURES,TerrainAdjustment.NONE);
                    ctx.register(EchoHallStructure.KEY,new EchoHallStructure(settings));
                })
                .add(Registries.STRUCTURE_SET,ctx->{
                    var hall=ctx.lookup(Registries.STRUCTURE).getOrThrow(EchoHallStructure.KEY);
                    var placement=new RandomSpreadStructurePlacement(new net.minecraft.core.Vec3i(8,0,8),
                            net.minecraft.world.level.levelgen.structure.placement.StructurePlacement.FrequencyReductionMethod.DEFAULT,
                            1f,1205594676,java.util.Optional.empty(),5,2,RandomSpreadType.LINEAR);
                    ctx.register(ResourceKey.create(Registries.STRUCTURE_SET,EchoHallStructure.KEY.location()),
                            new StructureSet(hall,placement));
                });
        gen.addProvider(event.includeServer(),new DatapackBuiltinEntriesProvider(out,event.getLookupProvider(),
                builder,Set.of(Noonworld.MODID)));
    }
}
