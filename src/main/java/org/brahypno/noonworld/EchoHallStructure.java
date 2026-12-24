package org.brahypno.noonworld;

import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

final class EchoHallStructure extends Structure {
    static final ResourceKey<Structure> KEY=ResourceKey.create(Registries.STRUCTURE,WoodData.id("echo_hall"));
    private static final Codec<EchoHallStructure> CODEC=simpleCodec(EchoHallStructure::new);
    private static final DeferredRegister<StructureType<?>> TYPES=
            DeferredRegister.create(Registries.STRUCTURE_TYPE,Noonworld.MODID);
    private static final DeferredRegister<StructurePieceType> PIECES=
            DeferredRegister.create(Registries.STRUCTURE_PIECE,Noonworld.MODID);
    private static final RegistryObject<StructureType<EchoHallStructure>> TYPE=
            TYPES.register("echo_hall",()->()->CODEC);
    private static final RegistryObject<StructurePieceType> PIECE=
            PIECES.register("echo_hall",()->(context,tag)->new HallPiece(tag));

    static void register(IEventBus bus) {
        TYPES.register(bus);
        PIECES.register(bus);
    }

    EchoHallStructure(StructureSettings settings) { super(settings); }

    @Override public StructureType<?> type() { return TYPE.get(); }

    private static int height(GenerationContext context,int x,int z) {
        return context.chunkGenerator().getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,
                context.heightAccessor(),context.randomState());
    }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x=context.chunkPos().getMiddleBlockX(),z=context.chunkPos().getMiddleBlockZ();
        int sea=context.chunkGenerator().getSeaLevel();
        var sampler=context.randomState().sampler();
        for (int dx=-12;dx<=12;dx+=6) for (int dz=-18;dz<=18;dz+=6) {
            var biome=context.biomeSource().getNoiseBiome(QuartPos.fromBlock(x+dx),QuartPos.fromBlock(sea),
                    QuartPos.fromBlock(z+dz),sampler);
            if (!context.validBiome().test(biome)) return Optional.empty();
        }
        int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE;
        for (int dx=-12;dx<=12;dx+=6) for (int dz=-18;dz<=18;dz+=6) {
            int y=height(context,x+dx,z+dz);
            low=Math.min(low,y);
            high=Math.max(high,y);
            if (low<sea || high-low>12) return Optional.empty();
        }
        var center=new BlockPos(x,(high+low)/2-10,z);
        int north=height(context,x,z-EchoHall.REACH)-center.getY();
        int south=height(context,x,z+EchoHall.REACH)-center.getY();
        if (Math.abs(north-10)>4 || Math.abs(south-10)>4 || center.getY()+Math.min(north,south)<sea)
            return Optional.empty();
        return Optional.of(new GenerationStub(center,builder->builder.addPiece(new HallPiece(center,north,south))));
    }

    // Store slope heights chosen before decoration. Adjacent chunks can finish in any order.
    private static final class HallPiece extends StructurePiece {
        private final int north,south;

        HallPiece(BlockPos c,int north,int south) {
            super(PIECE.get(),0,BoundingBox.fromCorners(c.offset(-22,-2,-22),c.offset(22,80,22)));
            this.north=north;
            this.south=south;
        }

        HallPiece(CompoundTag tag) {
            super(PIECE.get(),tag);
            north=tag.getInt("NorthRise");
            south=tag.getInt("SouthRise");
        }

        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context,CompoundTag tag) {
            tag.putInt("NorthRise",north);
            tag.putInt("SouthRise",south);
        }

        @Override public void postProcess(WorldGenLevel world,StructureManager manager,ChunkGenerator generator,
                                          RandomSource random,BoundingBox clip,ChunkPos chunk,BlockPos origin) {
            var c=new BlockPos(boundingBox.minX()+22,boundingBox.minY()+2,boundingBox.minZ()+22);
            var rng=RandomSource.create(world.getSeed()^c.asLong());
            new EchoHall(world,c,rng,clip,north,south).generate();
        }
    }
}
