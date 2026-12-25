package com.jayptucker.heroesevolved.client.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ore.MagnetItem;
import com.jayptucker.heroesevolved.ore.DayglassArrow;
import com.jayptucker.heroesevolved.ore.HiddenCacheBlock;
import com.jayptucker.heroesevolved.ore.LaunchPadBlock;
import com.jayptucker.heroesevolved.ore.OreGear;
import com.jayptucker.heroesevolved.ore.OreItems;
import com.jayptucker.heroesevolved.ore.Weight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The four ores on the client: Nightglass's hiding, the magnet's lit poles, and the weight of the player at this keyboard. */
public final class OreClient {
    private static final ResourceLocation ARROW = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/entity/projectiles/dayglass_arrow.png");

    private OreClient() {}

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Loading {
        private Loading() {}

        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> ItemProperties.register(OreItems.POLARITE_MAGNET.get(), ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "on"),
                    (stack, level, entity, seed) -> MagnetItem.on(stack) ? 1 : 0));
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(OreGear.FLASK_ENTITY.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
            event.registerEntityRenderer(OreGear.DAYGLASS_ARROW_ENTITY.get(), context -> new ArrowRenderer<>(context) {
                @Override public ResourceLocation getTextureLocation(DayglassArrow arrow) { return ARROW; }
                @Override protected int getBlockLightLevel(DayglassArrow arrow, BlockPos at) { return 15; }
            });
        }

        /** The grass or leaves a hidden chest seems to be are the colour they are there. */
        @SubscribeEvent
        public static void colours(RegisterColorHandlersEvent.Block event) {
            event.register((state, level, pos, tint) -> level != null && pos != null && level.getBlockEntity(pos) instanceof HiddenCacheBlock.Entity cache
                    ? event.getBlockColors().getColor(cache.mimic(), level, pos, tint) : -1, OreGear.HIDDEN_CACHE.get());
        }

        @SubscribeEvent
        public static void models(ModelEvent.ModifyBakingResult event) {
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(OreItems.NIGHTGLASS_ORE.get().defaultBlockState()), (id, model) -> new NightglassModel(model));
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(OreGear.HIDDEN_CACHE.get().defaultBlockState()), (id, model) -> new HiddenCacheModel(model));
        }
    }

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
    static final class Playing {
        private Playing() {}

        /** Players are moved by their own client, so heavy boots pull down here (as Aerolite's lift carries up here). */
        @SubscribeEvent
        public static void tick(PlayerTickEvent.Pre event) { 
            if (!(event.getEntity() instanceof LocalPlayer player)) return;
            LaunchPadBlock.glide(player);
            Weight.sink(player);
        }
    }
}
