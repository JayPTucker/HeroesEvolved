package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.NeedlePayload;
import com.jayptucker.heroesevolved.dungeon.SealedPayload;
import com.jayptucker.heroesevolved.dungeon.TrainPayload;
import com.jayptucker.heroesevolved.entity.client.EndbornModel;
import com.jayptucker.heroesevolved.item.LighthouseLensItem;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CompassItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The dungeons' client side: what the needles point at (docs/relics-and-dungeons.md, "Finding her"), and forgetting it all on the way out. */
public final class DungeonClient {
    private DungeonClient() {}
    private static final ResourceLocation ANGLE = ResourceLocation.withDefaultNamespace("angle");

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        @SubscribeEvent static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                ItemProperties.register(Items.COMPASS, ANGLE, new CompassItemPropertyFunction((level, stack, entity) -> compass(level, stack)));
                // (Whose teammates are where is only known for this client's own player; on anybody else it wanders.)
                ItemProperties.register(ModItems.SHIPS_COMPASS.get(), ANGLE, new CompassItemPropertyFunction((level, stack, entity) -> entity instanceof net.minecraft.world.entity.player.Player p && !p.isLocalPlayer() ? null : NeedlePayload.points().orElse(null)));
                ItemProperties.register(ModItems.RED_SIGNAL_LAMP.get(), ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "held"),
                        (stack, level, entity, seed) -> com.jayptucker.heroesevolved.item.RedSignalLampItem.holds(stack, level == null ? net.minecraft.client.Minecraft.getInstance().level : level) > 0 ? 1 : 0);
                ItemProperties.register(ModItems.LIGHTHOUSE_LENS.get(), ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "light"), (stack, level, entity, seed) -> LighthouseLensItem.light(stack));
                ItemProperties.register(ModItems.LILYS_TRACKER.get(), ANGLE, new CompassItemPropertyFunction((level, stack, entity) -> {
                    var to = stack.get(DataComponents.LODESTONE_TRACKER);
                    return to == null ? null : to.target().orElse(null);
                }));
            });
        }
        @SubscribeEvent static void bodies(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(EndbornModel.STRIDER, EndbornModel::strider);
            event.registerLayerDefinition(EndbornModel.HAULER, EndbornModel::hauler);
            event.registerLayerDefinition(EndbornModel.NAVIGATOR, EndbornModel::navigator);
        }
    }
    /** An ordinary compass: tuned to a lodestone it stays true; otherwise, in the freighter's world, her magnets drag it round to her. */
    public static GlobalPos compass(ClientLevel level, ItemStack stack) {
        var lodestone = stack.get(DataComponents.LODESTONE_TRACKER);
        if (lodestone != null) return lodestone.target().orElse(null);
        return SealedPayload.pulled().filter(p -> p.dimension() == level.dimension()).orElseGet(() -> CompassItem.getSpawnPosition(level));
    }

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
    static final class Leaving {
        @SubscribeEvent static void out(ClientPlayerNetworkEvent.LoggingOut event) { SealedPayload.forget(); NeedlePayload.forget(); TrainPayload.forget(); com.jayptucker.heroesevolved.signal.PassingPayload.forget(); com.jayptucker.heroesevolved.signal.HungPayload.show(com.jayptucker.heroesevolved.signal.HungPayload.NOTHING); }
    }
}
