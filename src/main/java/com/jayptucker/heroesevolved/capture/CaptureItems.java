package com.jayptucker.heroesevolved.capture;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What capture is done with: the Dampener Cuffs ({@link Cuffs}). */
public final class CaptureItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HeroesEvolved.MOD_ID);

    /** Steel cuffs round a Helix Coil: hands bound, power off, until unlocked or struggled out of. */
    public static final DeferredItem<DampenerCuffsItem> DAMPENER_CUFFS = ITEMS.register("dampener_cuffs",
            () -> new DampenerCuffsItem(new Item.Properties().stacksTo(4).rarity(Rarity.UNCOMMON)));

    private CaptureItems() {}

    public static void register(IEventBus modEventBus) { ITEMS.register(modEventBus); }

    public static void tab(CreativeModeTab.Output output) { output.accept(DAMPENER_CUFFS.get()); }
}
