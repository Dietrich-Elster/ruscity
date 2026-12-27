package ru.ruscity.client;

import net.minecraft.client.renderer.entity.BipedRenderer;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.model.PlayerModel;
import net.minecraft.entity.MobEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import ru.ruscity.RusCity;
import ru.ruscity.entity.ResidentEntity;

import java.util.function.Function;

@Mod.EventBusSubscriber(modid = RusCity.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        RenderingRegistry.registerEntityRenderingHandler(RusCity.RESIDENT.get(),
                m -> new NpcRenderer<ResidentEntity>(m, e -> "resident" + (e.getVariant() & 3)));
        RenderingRegistry.registerEntityRenderingHandler(RusCity.TRADER.get(), m -> new NpcRenderer<>(m, e -> "trader"));
        RenderingRegistry.registerEntityRenderingHandler(RusCity.BUYER.get(), m -> new NpcRenderer<>(m, e -> "buyer"));
    }

    private static final class NpcRenderer<T extends MobEntity> extends BipedRenderer<T, PlayerModel<T>> {
        private final Function<T, String> skin;

        NpcRenderer(EntityRendererManager manager, Function<T, String> skin) {
            super(manager, new PlayerModel<>(0F, false), 0.5F);
            this.skin = skin;
        }

        @Override
        public ResourceLocation getTextureLocation(T entity) {
            return new ResourceLocation(RusCity.ID, "textures/entity/" + skin.apply(entity) + ".png");
        }
    }
}
