package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * What is in Mekanism's QIO drives, for {@link Stores}: the one place here that asks Mekanism anything. A drive saves each
 * kind of item as three numbers, an id only Mekanism can read (two of them) and how many, so what mustn't come is taken out
 * while the build is copied, on the server's thread ({@link #sweep}); what burns later needs only the numbers ({@link #lose}).
 * Mekanism is optional and reached by name. If it changes, this logs once, and drives come down empty.
 */
final class QioDrives {
    private QioDrives() {}

    private static final String CONTENTS = "mekanism:drive_contents", TOTALS = "mekanism:drive_metadata";
    private static boolean broken;
    private static Object lookup;
    private static Method type, stack;

    /** The numbers in the drive whose components {@code parts} are, three for each kind of item; none if it isn't one. */
    static long[] held(CompoundTag parts) { return parts.get(CONTENTS) instanceof LongArrayTag held && held.size() % 3 == 0 ? held.getAsLongArray() : new long[0]; }

    /** Takes everything out of the drives anywhere in {@code in} that {@code comes} says no to. */
    static void sweep(Tag in, Predicate<ItemStack> comes) {
        if (in instanceof ListTag list) { for (Tag e : list) sweep(e, comes); return; }
        if (!(in instanceof CompoundTag t)) return;
        long[] held = held(t);
        for (int i = 0; i < held.length; i += 3) if (!comes(new UUID(held[i], held[i + 1]), comes)) lose(t, held[i], held[i + 1]);
        for (String key : t.getAllKeys()) sweep(t.get(key), comes);
    }

    /** Empties the drives anywhere in {@code in}: only the world they were filled in knows what their numbers mean. */
    static void empty(Tag in) {
        if (in instanceof ListTag list) { for (Tag e : list) empty(e); return; }
        if (!(in instanceof CompoundTag t)) return;
        if (t.contains(CONTENTS)) { t.remove(CONTENTS); t.remove(TOTALS); }
        for (String key : t.getAllKeys()) empty(t.get(key));
    }

    private static boolean comes(UUID id, Predicate<ItemStack> comes) {
        if (broken) return false;
        try {
            if (lookup == null) {
                Class<?> all = Class.forName("mekanism.common.content.qio.QIOGlobalItemLookup");
                type = all.getMethod("getTypeByUUID", UUID.class);
                stack = Class.forName("mekanism.api.inventory.IHashedItem").getMethod("getInternalStack");
                lookup = all.getField("INSTANCE").get(null);
            }
            Object item = type.invoke(lookup, id);
            // (Null: its mod is gone. Mekanism passes over those itself.)
            return item == null || comes.test((ItemStack) stack.invoke(item));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError changed) {
            broken = true;
            HeroesEvolved.LOGGER.error("Couldn't ask Mekanism what is in a QIO drive; they will come down empty", changed);
            return false;
        }
    }

    /** One kind of item, all there is of it, is gone from the drive whose components {@code parts} are. */
    static void lose(CompoundTag parts, long most, long least) {
        long[] held = held(parts), left = new long[Math.max(0, held.length - 3)];
        long gone = -1;
        for (int i = 0, n = 0; i < held.length; i += 3) {
            if (gone < 0 && held[i] == most && held[i + 1] == least) gone = held[i + 2];
            else if (n < left.length) { System.arraycopy(held, i, left, n, 3); n += 3; }
        }
        if (gone < 0) return;
        CompoundTag totals = parts.getCompound(TOTALS);
        if (left.length == 0) { parts.remove(CONTENTS); parts.remove(TOTALS); return; }
        parts.putLongArray(CONTENTS, left);
        totals.putLong("count", Math.max(0, totals.getLong("count") - gone));
        totals.putInt("types", left.length / 3);
        parts.put(TOTALS, totals);
    }
}
