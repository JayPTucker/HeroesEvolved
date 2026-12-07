package com.jayptucker.heroesevolved.story.bunker;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.guidance.EvolutionBookItem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * Where copies of <i>Activating Evolution</i>, the player's guide (guidance/EvolutionBookItem), are found in the
 * bunker: several in the Records supply chest, one for each sleeper and never fewer than {@link #SEVERAL}, topped up as
 * more players wake (the radios' rule, {@link BunkerRadios}); and Claire's own copy, left once beside Pod 14 with her
 * note. A player who woke before the book existed is handed a copy once when they next log in ({@link #veteran}).
 * What the player sees: {@code docs/player-guidance.md} and {@code docs/the-past.md}.
 */
public final class EvolutionBooks {
    private EvolutionBooks() {}

    /** The fewest copies the supply chest ever holds: "several", even for one sleeper. */
    public static final int SEVERAL = 3;
    /** Set on a player once their book question is settled: a veteran handed a copy, or a newcomer left to find one. */
    public static final String SETTLED = "heroesevolved_evolution_book";

    /** How many copies the bunker owes {@code players} sleepers. */
    public static int owed(int players) { return Math.max(SEVERAL, players); }

    /** Puts the copies still owed in the Records supply chest, if it is loaded. Returns how many it added. */
    public static int stock(ServerLevel level, BunkerData data) {
        int owe = owed(BunkerRadios.players(data)) - data.books;
        if (owe <= 0 || !data.built) return 0;
        BlockPos chest = BunkerRadios.chest(data);
        if (chest == null || !level.isLoaded(chest)) return 0;
        BunkerRadios.put(level, chest, EvolutionBookItem.copies(owe));
        data.books += owe;
        data.setDirty();
        HeroesEvolved.LOGGER.info("Bunker supply chest: {} cop(ies) of Activating Evolution for {} player(s)", data.books, BunkerRadios.players(data));
        return owe;
    }

    /**
     * Claire's copy, once per bunker: in the chest with her note beside Pod 14 (the rebuilt bunker), or on the floor by
     * her lectern (an older one). True if it was left just now.
     */
    public static boolean claire(ServerLevel level, BunkerData data) {
        if (data.claireBook || !data.built) return false;
        BlockPos at = BunkerBuilder.claireLectern(data);
        if (!level.isLoaded(at)) return false;
        ItemStack book = EvolutionBookItem.claires();
        if (level.getBlockEntity(at) instanceof ChestBlockEntity box) {
            int slot = box.getItem(15).isEmpty() ? 15 : -1;
            for (int i = 0; slot < 0 && i < box.getContainerSize(); i++) if (box.getItem(i).isEmpty()) slot = i;
            if (slot < 0) return false;
            box.setItem(slot, book);
            box.setChanged();
        } else {
            ItemEntity item = new ItemEntity(level, at.getX() + .5, at.getY() + 1.1, at.getZ() + .5, book);
            item.setDeltaMovement(0, 0, 0);
            item.setUnlimitedLifetime();
            level.addFreshEntity(item);
        }
        data.claireBook = true;
        data.setDirty();
        return true;
    }

    /**
     * At login, once per player: someone who had already woken in the bunker (or has a gift awake) before the book
     * replaced the Guide tab is handed a copy, and so is everyone on a server with the bunker switched off, where there is
     * no supply chest to find it in. A new player is only marked settled: theirs waits in the bunker. True if a copy was given.
     */
    public static boolean veteran(ServerPlayer player) {
        if (com.jayptucker.heroesevolved.data.LifelongFlags.has(player, SETTLED)) return false;
        com.jayptucker.heroesevolved.data.LifelongFlags.set(player, SETTLED);
        boolean owed = player.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.BUNKER_AWOKEN)
                || !com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.bunkerEnabled.get()
                || PlayerAbilityService.getData(player).assignedPower().map(entry -> entry.getValue().isUnlocked()).orElse(false);
        if (!owed) return false;
        ItemStack book = EvolutionBookItem.copies(1);
        if (!player.getInventory().add(book)) player.drop(book, false);
        return true;
    }
}
