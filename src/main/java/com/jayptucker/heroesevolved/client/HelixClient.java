package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.HelixItems;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * A spent Corona Cell draws its dark core ({@code models/item/corona_cell.json}'s override on {@code spent}), and a Force Field
 * Generator wears as many coils in the hand as it has levels ({@code field_level}, tenths).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class HelixClient {
    private HelixClient() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemProperties.register(HelixItems.CORONA_CELL.get(), ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "spent"),
                    (stack, level, entity, seed) -> CoronaCellItem.charge(stack) <= 0 ? 1 : 0);
            ItemProperties.register(ModItems.FORCE_FIELD_GENERATOR.get(), ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "field_level"),
                    (stack, level, entity, seed) -> stack.getOrDefault(ModItems.FIELD_LEVEL.get(), 1) / 10F);
        });
    }
}
