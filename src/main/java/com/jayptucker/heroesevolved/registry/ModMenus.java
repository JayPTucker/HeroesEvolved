package com.jayptucker.heroesevolved.registry;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.PlayerItemsMenu;
import com.jayptucker.heroesevolved.formula.CentrifugeMenu;
import com.jayptucker.heroesevolved.formula.SynthesisStationMenu;
import com.jayptucker.heroesevolved.helix.GuardMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The machines' menus (the Suit Fabricator's is with its items, hazard/SuitItems) and the admin menu's. */
public final class ModMenus {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, HeroesEvolved.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<CentrifugeMenu>> CENTRIFUGE =
            MENUS.register("centrifuge", () -> new MenuType<>(CentrifugeMenu::new, FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<SynthesisStationMenu>> SYNTHESIS_STATION =
            MENUS.register("synthesis_station", () -> new MenuType<>(SynthesisStationMenu::new, FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<GuardMenu>> ABILITY_DAMPENER = MENUS.register("ability_dampener",
            () -> new MenuType<>((id, inventory) -> new GuardMenu(ModMenus.ABILITY_DAMPENER, id, inventory), FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<GuardMenu>> FALLFINDER = MENUS.register("fallfinder",
            () -> new MenuType<>((id, inventory) -> new GuardMenu(ModMenus.FALLFINDER, id, inventory), FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<GuardMenu>> SKY_SHIELD = MENUS.register("sky_shield",
            () -> new MenuType<>((id, inventory) -> new GuardMenu(ModMenus.SKY_SHIELD, id, inventory), FeatureFlags.VANILLA_SET));

    /** Another player's belongings, open in front of an admin. */
    public static final DeferredHolder<MenuType<?>, MenuType<PlayerItemsMenu>> PLAYER_ITEMS =
            MENUS.register("player_items", () -> IMenuTypeExtension.create(PlayerItemsMenu::new));

    private ModMenus() {}

    static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
