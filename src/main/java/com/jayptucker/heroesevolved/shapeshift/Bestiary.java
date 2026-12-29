package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Every creature a shapeshifter has met, for the parts it gave them: one of each kind of creature, in the coat of the last one they saw,
 * and what they've put on each key. Whole shapes are the library's ({@link ShapeshiftService#forms}), which holds only so many; nobody
 * forgets a goat's legs. The first four come with the power, so every key works from the first day.
 */
public final class Bestiary {
    static final String MET = "heroesevolved_shapeshift_met", CHOSEN = "heroesevolved_shapeshift_parts", BEATEN = "heroesevolved_shapeshift_beaten";
    /** A wolf, a rabbit, a turtle and a goat. */
    public static final List<EntityType<?>> FIRST = List.of(EntityType.WOLF, EntityType.RABBIT, EntityType.TURTLE, EntityType.GOAT);
    private static final int MOST = 160;

    private static final class Book {
        final ServerPlayer player;
        final LinkedHashMap<EntityType<?>, ShapeshiftForm> met = new LinkedHashMap<>();
        final EnumMap<Slot, EntityType<?>> chosen = new EnumMap<>(Slot.class);
        /** Bosses they've beaten: only Trophy Room gives them a part. */
        final Set<EntityType<?>> beaten = new LinkedHashSet<>();
        Book(ServerPlayer player) { this.player = player; }
    }
    private static final Map<UUID, Book> BOOKS = new HashMap<>();

    private Bestiary() {}

    private static CompoundTag kept(ServerPlayer p) { return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG); }
    private static Book book(ServerPlayer p) {
        Book b = BOOKS.get(p.getUUID());
        if (b != null && b.player == p) return b;
        b = new Book(p);
        for (EntityType<?> type : FIRST) b.met.put(type, ShapeshiftForm.of(type));
        for (ShapeshiftForm f : ShapeshiftService.forms(p)) if (f.creature()) b.met.put(f.type(), f);
        CompoundTag kept = kept(p);
        ListTag met = kept.getList(MET, Tag.TAG_COMPOUND);
        for (int i = 0; i < met.size(); i++) { ShapeshiftForm f = ShapeshiftForm.load(met.getCompound(i)); if (f != null && f.creature()) b.met.put(f.type(), f); }
        ListTag beaten = kept.getList(BEATEN, Tag.TAG_STRING);
        for (int i = 0; i < beaten.size(); i++) { EntityType<?> type = ShapeshiftForms.type(beaten.getString(i)); if (type != null) { b.beaten.add(type); b.met.putIfAbsent(type, ShapeshiftForm.of(type)); } }
        CompoundTag chosen = kept.getCompound(CHOSEN);
        for (Slot slot : Slot.ALL) { EntityType<?> type = ShapeshiftForms.type(chosen.getString(slot.key())); if (type != null && b.met.containsKey(type)) b.chosen.put(slot, type); }
        BOOKS.put(p.getUUID(), b);
        return b;
    }
    private static void save(ServerPlayer p, Book b) {
        CompoundTag kept = kept(p);
        ListTag met = new ListTag();
        for (ShapeshiftForm f : b.met.values()) if (!FIRST.contains(f.type()) || f.look().isPresent()) met.add(f.save());
        kept.put(MET, met);
        CompoundTag chosen = new CompoundTag();
        b.chosen.forEach((slot, type) -> chosen.putString(slot.key(), ShapeshiftForms.id(type).toString()));
        kept.put(CHOSEN, chosen);
        ListTag beaten = new ListTag();
        for (EntityType<?> type : b.beaten) beaten.add(StringTag.valueOf(ShapeshiftForms.id(type).toString()));
        kept.put(BEATEN, beaten);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }

    /** They've met one of these. True if it's the first; either way it's this one's coat they remember. */
    static boolean meet(ServerPlayer p, ShapeshiftForm form) {
        if (!form.creature()) return false;
        Book b = book(p);
        boolean fresh = !b.met.containsKey(form.type());
        if (!fresh && form.equals(b.met.get(form.type()))) return false;
        if (fresh && b.met.size() >= MOST) return false;
        b.met.put(form.type(), form);
        save(p, b);
        return fresh;
    }
    public static boolean knows(ServerPlayer p, EntityType<?> type) { return book(p).met.containsKey(type); }
    /** Everyone they've met, in the order they met them. */
    public static List<ShapeshiftForm> met(ServerPlayer p) { return List.copyOf(book(p).met.values()); }
    /** They've beaten a boss. It's no use to them without Trophy Room. */
    static void beat(ServerPlayer p, EntityType<?> type) {
        Book b = book(p);
        if (!b.beaten.add(type)) return;
        b.met.putIfAbsent(type, ShapeshiftForm.of(type));
        save(p, b);
    }
    static boolean trophy(ServerPlayer p, EntityType<?> type) { return book(p).beaten.contains(type); }

    /** What this one gives for a place, to this player: nothing they'd be too young to wear (but the first four are always theirs), and a boss's only as a trophy. */
    static @Nullable PartKind part(ServerPlayer p, ShapeshiftForm form, Slot slot) {
        if (!form.creature()) return null;
        LivingEntity e = ShapeshiftForms.example(p.serverLevel(), form.type());
        if (e == null) return null;
        int needs = ShapeshiftForms.requiredLevel(e);
        if (needs >= ShapeshiftForms.BOSS) { if (!trophy(p, form.type()) || !ShapeshiftSkills.has(p, ShapeshiftSkills.TROPHY_ROOM)) return null; }
        else if (!FIRST.contains(form.type()) && com.jayptucker.heroesevolved.mimicry.MimicryService.unlockLevel(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.SHAPESHIFTING_ID) < needs) return null;
        return PartKind.of(e, slot);
    }
    /** Everyone they've met who has something to put there. */
    public static List<ShapeshiftForm> having(ServerPlayer p, Slot slot) {
        List<ShapeshiftForm> out = new ArrayList<>();
        for (ShapeshiftForm f : met(p)) if (part(p, f, slot) != null) out.add(f);
        return out;
    }
    /** Who's on this key: whoever they picked, or the first they knew who has one. */
    public static ShapeshiftForm chosen(ServerPlayer p, Slot slot) {
        Book b = book(p);
        ShapeshiftForm f = b.chosen.containsKey(slot) ? b.met.get(b.chosen.get(slot)) : null;
        if (f != null && part(p, f, slot) != null) return f;
        return ShapeshiftForm.of(switch (slot) { case ARM -> EntityType.WOLF; case LEGS -> EntityType.RABBIT; case HIDE -> EntityType.TURTLE; case HEAD -> EntityType.GOAT; });
    }
    /** Puts somebody they've met on a key. */
    static boolean choose(ServerPlayer p, Slot slot, String key) {
        for (ShapeshiftForm f : having(p, slot)) if (f.key().equals(key)) {
            Book b = book(p);
            b.chosen.put(slot, f.type());
            save(p, b);
            return true;
        }
        return false;
    }
    /** The best they know of this kind, or the first of any kind there: the one they've chosen if it'll do. */
    static ShapeshiftForm of(ServerPlayer p, PartKind kind) {
        ShapeshiftForm mine = chosen(p, kind.slot);
        if (part(p, mine, kind.slot) == kind) return mine;
        for (ShapeshiftForm f : met(p)) if (part(p, f, kind.slot) == kind) return f;
        return null;
    }

    static void forget(ServerPlayer p) { BOOKS.remove(p.getUUID()); }
    static void clear() { BOOKS.clear(); }
}
