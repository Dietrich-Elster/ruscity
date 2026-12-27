package ru.ruscity;

import net.minecraft.command.Commands;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.NearestAttackableTargetGoal;
import net.minecraft.entity.monster.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.registry.WorldGenRegistries;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.gen.GenerationStage;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.IFeatureConfig;
import net.minecraft.world.gen.feature.NoFeatureConfig;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.world.BiomeLoadingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import ru.ruscity.entity.BuyerEntity;
import ru.ruscity.entity.CityNpc;
import ru.ruscity.entity.ResidentEntity;
import ru.ruscity.entity.TraderEntity;
import ru.ruscity.gen.City;
import ru.ruscity.gen.CityGen;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod(RusCity.ID)
public class RusCity {
    public static final String ID = "ruscity";

    public static final ItemGroup TAB = new ItemGroup(ID) {
        @Override
        public ItemStack makeIcon() { return new ItemStack(ModItems.RUB100.get()); }
    };

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITIES, ID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, ID);

    public static final RegistryObject<EntityType<ResidentEntity>> RESIDENT = ENTITIES.register("resident",
            () -> EntityType.Builder.of(ResidentEntity::new, EntityClassification.MISC).sized(0.6F, 1.8F).build("ruscity:resident"));
    public static final RegistryObject<EntityType<TraderEntity>> TRADER = ENTITIES.register("trader",
            () -> EntityType.Builder.of(TraderEntity::new, EntityClassification.MISC).sized(0.6F, 1.8F).build("ruscity:trader"));
    public static final RegistryObject<EntityType<BuyerEntity>> BUYER = ENTITIES.register("buyer",
            () -> EntityType.Builder.of(BuyerEntity::new, EntityClassification.MISC).sized(0.6F, 1.8F).build("ruscity:buyer"));
    public static final RegistryObject<Feature<NoFeatureConfig>> CITY = FEATURES.register("city",
            () -> new CityFeature(NoFeatureConfig.CODEC));

    private static ConfiguredFeature<?, ?> configuredCity;
    private final Map<UUID, Long> inCity = new HashMap<>();

    public RusCity() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModItems.ITEMS.register(bus);
        ENTITIES.register(bus);
        FEATURES.register(bus);
        bus.addListener(this::setup);
        bus.addListener(this::attributes);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        MinecraftForge.EVENT_BUS.addListener(this::biomes);
        MinecraftForge.EVENT_BUS.addListener(this::hurt);
        MinecraftForge.EVENT_BUS.addListener(this::join);
        MinecraftForge.EVENT_BUS.addListener(this::playerTick);
        MinecraftForge.EVENT_BUS.addListener(this::commands);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            configuredCity = CITY.get().configured(IFeatureConfig.NONE);
            Registry.register(WorldGenRegistries.CONFIGURED_FEATURE, new ResourceLocation(ID, "city"), configuredCity);
        });
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(RESIDENT.get(), CityNpc.attributes().build());
        event.put(TRADER.get(), CityNpc.attributes().build());
        event.put(BUYER.get(), CityNpc.attributes().build());
    }

    private void biomes(BiomeLoadingEvent event) {
        event.getGeneration().addFeature(GenerationStage.Decoration.TOP_LAYER_MODIFICATION, configuredCity);
    }

    /** Ударил жителя — все вокруг идут на тебя, а торговцы этого города тебя запоминают. */
    private void hurt(LivingHurtEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (!(event.getEntityLiving() instanceof CityNpc) || !(attacker instanceof PlayerEntity)) return;
        PlayerEntity player = (PlayerEntity) attacker;
        if (player.level.isClientSide || player.isCreative()) return;
        CityNpc npc = (CityNpc) event.getEntityLiving();
        CityData.get((ServerWorld) player.level).ban(player.getUUID(), npc.cityKey(), player.level.getGameTime());
        AxisAlignedBB area = event.getEntityLiving().getBoundingBox().inflate(40, 20, 40);
        for (ResidentEntity r : player.level.getEntitiesOfClass(ResidentEntity.class, area)) r.setTarget(player);
    }

    private void join(EntityJoinWorldEvent event) {
        if (event.getEntity() instanceof ZombieEntity && !event.getWorld().isClientSide) {
            ZombieEntity z = (ZombieEntity) event.getEntity();
            z.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(z, ResidentEntity.class, true));
        }
    }

    private void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level.isClientSide || event.player.tickCount % 40 != 0) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.player;
        ServerWorld world = player.getLevel();
        if (world.dimension() != ServerWorld.OVERWORLD) return;
        BlockPos pos = player.blockPosition();
        City city = CityFeature.gen(world).cityAt(pos.getX(), pos.getZ());
        Long previous = city == null ? inCity.remove(player.getUUID()) : inCity.put(player.getUUID(), city.key);
        if (city != null && (previous == null || previous != city.key))
            player.displayClientMessage(new StringTextComponent("г. " + city.name + (city.abandoned ? " (заброшен)" : "")), true);
    }

    /** /ruscity — где ближайший город, /ruscity abandoned — ближайший заброшенный. */
    private void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ruscity")
                .requires(s -> s.hasPermission(2))
                .executes(c -> locate(c.getSource().getLevel(), new BlockPos(c.getSource().getPosition()), false,
                        t -> c.getSource().sendSuccess(new StringTextComponent(t), false)))
                .then(Commands.literal("abandoned").executes(c -> locate(c.getSource().getLevel(), new BlockPos(c.getSource().getPosition()), true,
                        t -> c.getSource().sendSuccess(new StringTextComponent(t), false)))));
    }

    private static int locate(ServerWorld world, BlockPos from, boolean abandoned, java.util.function.Consumer<String> say) {
        CityGen gen = CityFeature.gen(world.getServer().overworld());
        int rx = Math.floorDiv(from.getX(), CityGen.REGION), rz = Math.floorDiv(from.getZ(), CityGen.REGION);
        City best = null;
        double bestDist = Double.MAX_VALUE;
        for (int i = -4; i <= 4; i++)
            for (int j = -4; j <= 4; j++) {
                City c = gen.city(rx + i, rz + j);
                if (abandoned && !c.abandoned) continue;
                double d = Math.hypot(c.x0 + 160 - from.getX(), c.z0 + 160 - from.getZ());
                if (d < bestDist) { bestDist = d; best = c; }
            }
        if (best == null) { say.accept("Поблизости таких городов нет"); return 0; }
        say.accept("г. " + best.name + (best.abandoned ? " (заброшен)" : "") + ": /tp @s " + (best.x0 + 160) + " " + (best.g + 2) + " " + (best.z0 + 160));
        return 1;
    }
}
