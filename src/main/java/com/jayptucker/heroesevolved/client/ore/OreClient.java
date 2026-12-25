package com.jayptucker.heroesevolved.client.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ore.MagnetItem;
import com.jayptucker.heroesevolved.ore.OreItems;
import com.jayptucker.heroesevolved.ore.Weight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The four ores on the client: Nightglass's hiding, the magnet's lit poles, and the weight of the player at this keyboard. */
public final class OreClient {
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
        public static void models(ModelEvent.ModifyBakingResult event) {
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(OreItems.NIGHTGLASS_ORE.get().defaultBlockState()), (id, model) -> new NightglassModel(model));
        }
    }

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
    static final class Playing {
        private Playing() {}

        /** Players are moved by their own client, so heavy boots pull down here (as Aerolite's lift carries up here). */
        @SubscribeEvent
        public static void tick(PlayerTickEvent.Pre event) { if (event.getEntity() instanceof LocalPlayer player) Weight.sink(player); }
    }
}
