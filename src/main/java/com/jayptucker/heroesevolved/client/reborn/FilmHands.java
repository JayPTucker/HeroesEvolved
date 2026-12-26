package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * What is in somebody's hands while one of the chapter's films has them: what the story puts there, and never the sword or the
 * lantern they happened to be holding as it began. It is only how they are drawn ({@code mixin/FilmHandsMixin}); nothing leaves
 * anybody's inventory.
 */
public final class FilmHands {
    /** (Not in a film's own class: those are loaded for their events before there is any item to make one of.) */
    static final ItemStack SCARF = new ItemStack(ModItems.LILY_SCARF.get());

    private FilmHands() {}

    public static ItemStack in(LivingEntity who, ItemStack held, boolean main) {
        if (!(who instanceof Player)) return held;
        ItemStack film = first(DoorFilm.holds(who, main), first(GirdersFilm.holds(who), first(BeamFilm.holds(who), first(ReunionFilm.holds(who, main), first(SupperFilm.holds(who), first(NightFilm.holds(who), MendFilm.holds(who)))))));
        return film == null ? held : film;
    }
    private static @Nullable ItemStack first(@Nullable ItemStack a, @Nullable ItemStack b) { return a != null ? a : b; }
}
