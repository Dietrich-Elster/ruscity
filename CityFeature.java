package ru.ruscity;

import com.mojang.serialization.Codec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FourWayBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.item.DyeColor;
import net.minecraft.state.Property;
import net.minecraft.tileentity.ChestTileEntity;
import net.minecraft.tileentity.SignTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.ISeedReader;
import net.minecraft.world.World;
import net.minecraft.world.gen.ChunkGenerator;
import net.minecraft.world.gen.Heightmap;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.NoFeatureConfig;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.registries.ForgeRegistries;
import ru.ruscity.entity.CityNpc;
import ru.ruscity.entity.ResidentEntity;
import ru.ruscity.gen.CityGen;
import ru.ruscity.gen.House;
import ru.ruscity.gen.Out;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

public class CityFeature extends Feature<NoFeatureConfig> {
    private static final Map<String, BlockState> STATES = new ConcurrentHashMap<>();
    private static List<House> houses;
    private static CityGen cached;
    private static ChunkGenerator cachedFor;

    public CityFeature(Codec<NoFeatureConfig> codec) { super(codec); }

    public static synchronized CityGen gen(ServerWorld world) {
        ChunkGenerator generator = world.getChunkSource().getGenerator();
        if (generator != cachedFor) {
            if (houses == null) houses = House.loadAll();
            cached = new CityGen(world.getSeed(), (x, z) -> generator.getBaseHeight(x, z, Heightmap.Type.WORLD_SURFACE_WG),
                    houses, Config.ABANDONED.get());
            cachedFor = generator;
        }
        return cached;
    }

    @Override
    public boolean place(ISeedReader world, ChunkGenerator generator, Random random, BlockPos origin, NoFeatureConfig config) {
        ServerWorld level = world.getLevel();
        if (level.dimension() != World.OVERWORLD) return false;
        gen(level).generate(origin.getX() >> 4, origin.getZ() >> 4, new WorldOut(world, random));
        return true;
    }

    private static BlockState parse(String text) {
        return STATES.computeIfAbsent(text, t -> {
            int open = t.indexOf('[');
            Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(open < 0 ? t : t.substring(0, open)));
            BlockState state = (block == null ? Blocks.AIR : block).defaultBlockState();
            if (open >= 0)
                for (String pair : t.substring(open + 1, t.length() - 1).split(",")) {
                    String[] kv = pair.split("=");
                    Property<?> property = state.getBlock().getStateDefinition().getProperty(kv[0]);
                    if (property != null) state = with(state, property, kv[1]);
                }
            return state;
        });
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
        Optional<T> parsed = property.getValue(value);
        return parsed.isPresent() ? state.setValue(property, parsed.get()) : state;
    }

    private static final class WorldOut implements Out {
        private final ISeedReader world;
        private final Random random;
        private final BlockPos.Mutable pos = new BlockPos.Mutable();

        WorldOut(ISeedReader world, Random random) { this.world = world; this.random = random; }

        @Override
        public void set(int x, int y, int z, String text) {
            BlockState state = parse(text);
            pos.set(x, y, z);
            if (state.isAir() && world.getBlockState(pos).isAir()) return;
            world.setBlock(pos, state, 2);
            Block block = state.getBlock();
            if (block instanceof FourWayBlock || block instanceof WallBlock)
                world.getChunk(pos).markPosForPostprocessing(pos);
            if (block == Blocks.CHEST) {
                TileEntity te = world.getBlockEntity(pos);
                if (te instanceof ChestTileEntity) Loot.fill((ChestTileEntity) te, random);
            }
        }

        @Override
        public void sign(int x, int y, int z, String facing, boolean wall, String color, String... lines) {
            int rotation = "south".equals(facing) ? 0 : "west".equals(facing) ? 4 : "north".equals(facing) ? 8 : 12;
            set(x, y, z, wall ? "minecraft:birch_wall_sign[facing=" + facing + "]" : "minecraft:birch_sign[rotation=" + rotation + "]");
            TileEntity te = world.getBlockEntity(new BlockPos(x, y, z));
            if (!(te instanceof SignTileEntity)) return;
            SignTileEntity sign = (SignTileEntity) te;
            for (int i = 0; i < 4 && i < lines.length; i++) sign.setMessage(i, new StringTextComponent(lines[i]));
            sign.setColor(DyeColor.byName(color, DyeColor.BLACK));
        }

        @Override
        public void spawn(String type, int x, int y, int z, int variant, long city) {
            EntityType<? extends CityNpc> entityType = "trader".equals(type) ? RusCity.TRADER.get()
                    : "buyer".equals(type) ? RusCity.BUYER.get() : RusCity.RESIDENT.get();
            CityNpc npc = entityType.create(world.getLevel());
            if (npc == null) return;
            npc.asMob().moveTo(x + 0.5, y, z + 0.5, 180F, 0F);
            npc.settle(new BlockPos(x, y, z), city);
            if (npc instanceof ResidentEntity) ((ResidentEntity) npc).setVariant(variant);
            world.addFreshEntity(npc.asMob());
        }
    }
}
