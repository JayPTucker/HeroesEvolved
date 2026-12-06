package com.jayptucker.heroesevolved.story.bunker;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dampener.Nullifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.LecternBlockEntity;

import java.util.List;
import java.util.function.Supplier;

/**
 * Noah Bennet's Nullifier: the Company gun he signed out and never signed back in, kept in case a sleeper woke up the way
 * Ted Sprague did, with his note (<i>If One Wakes Wrong</i>). It lies in the floor safe under a hatch by his cot in the
 * maintenance room below the airlock (the {@code gun:nullifier} marker drawn by {@code tools/generate-bunker.py}); a
 * bunker built before the safe gets it in his strongbox down there, and one with no maintenance room in the airlock's
 * security locker. Put down once per bunker, by the bunker's upkeep, so worlds built before it get it too. Claire knew it
 * was there and left it for whoever needed it (her Day 2902).
 *
 * <p>Also brings the bunker's books up to date where their wording changed after the bunker was built
 * ({@link #rewordLogs}).
 */
public final class BunkerNullifier {
    private BunkerNullifier() {}

    /** What is left in its battery after a hundred and three years in a safe: one magazine. */
    public static final int ROUNDS = 6;
    /** Where it goes, first that exists: the floor safe, Noah's strongbox in maintenance, the security locker. */
    public static final List<String> PLACES = List.of("gun:nullifier", "log:bennet4r", "loot:security");
    /** The version of the bunker's books' wording; {@link BunkerData#logs} below it is reworded once. */
    public static final int LOGS = 1;

    /**
     * Puts the gun and Noah's note down, once per bunker, when the room is loaded. True if it did just now. Waits (false)
     * while a place to check is unloaded or TaCZ gives no gun; marks the bunker done if it has nowhere to put it.
     */
    public static boolean stock(ServerLevel level, BunkerData data) {
        if (data.nullifier || !data.built) return false;
        for (String marker : PLACES)
            for (BlockPos cell : data.layout().marker(marker)) {
                BlockPos pos = data.origin.offset(cell);
                // A room too deep for this world was left out (BunkerBuilder): its cells lie below the floor.
                if (level.isOutsideBuildHeight(pos)) continue;
                if (!level.isLoaded(pos)) return false;
                if (!(level.getBlockEntity(pos) instanceof Container box)) continue;
                ItemStack gun = Nullifier.charged(ROUNDS);
                if (gun.isEmpty()) return false;
                int a = free(box, -1), b = free(box, a);
                if (a < 0 || b < 0) continue;
                box.setItem(a, gun);
                box.setItem(b, BunkerLogs.nullifierNote());
                box.setChanged();
                done(data);
                HeroesEvolved.LOGGER.info("Bunker: Noah's Nullifier put down at {} ({})", pos, marker);
                return true;
            }
        done(data);
        return false;
    }

    private static void done(BunkerData data) {
        data.nullifier = true;
        data.setDirty();
    }

    /** The first empty slot other than {@code not}, the middle of the chest first; -1 if it is full. */
    private static int free(Container box, int not) {
        for (int i : new int[] {12, 14, 11, 15})
            if (i < box.getContainerSize() && i != not && box.getItem(i).isEmpty()) return i;
        for (int i = 0; i < box.getContainerSize(); i++) if (i != not && box.getItem(i).isEmpty()) return i;
        return -1;
    }

    /**
     * Rewords the bunker's books whose text changed since it was built (the way up and Lockdown Order 7's last page, both
     * worded for every bunker now, hatch or vault), wherever they still lie with their title and author. Once per bunker,
     * when the rooms holding them are loaded.
     */
    public static void rewordLogs(ServerLevel level, BunkerData data) {
        if (data.logs >= LOGS || !data.built) return;
        List<Supplier<ItemStack>> books = List.of(BunkerLogs::orientation, BunkerLogs::lockdown);
        List<String> markers = List.of("log:orientation", "log:lockdown");
        for (int i = 0; i < books.size(); i++)
            for (BlockPos cell : data.layout().marker(markers.get(i))) {
                BlockPos pos = data.origin.offset(cell);
                if (level.isOutsideBuildHeight(pos)) continue;
                if (!level.isLoaded(pos)) return;
                reword(level, pos, books.get(i).get());
            }
        data.logs = LOGS;
        data.setDirty();
    }

    private static void reword(ServerLevel level, BlockPos pos, ItemStack book) {
        var content = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) {
            if (same(lectern.getBook(), content)) lectern.setBook(book);
        } else if (level.getBlockEntity(pos) instanceof Container box) {
            for (int slot = 0; slot < box.getContainerSize(); slot++)
                if (same(box.getItem(slot), content)) {
                    box.setItem(slot, book.copy());
                    box.setChanged();
                }
        }
    }

    private static boolean same(ItemStack stack, net.minecraft.world.item.component.WrittenBookContent fresh) {
        var content = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return content != null && fresh != null && content.title().raw().equals(fresh.title().raw())
                && content.author().equals(fresh.author());
    }
}
