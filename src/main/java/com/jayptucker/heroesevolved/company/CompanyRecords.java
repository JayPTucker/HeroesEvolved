package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/**
 * What the Company writes down about the world, saved with the overworld: the doors its agents knocked on and what
 * each player said ({@link Canvass}), the names players gave it, and everyone it ever took ({@link Taken#add}). A
 * canvassing agent carries it as his log ({@link #log}), a written book that falls when he is killed: who gave whom
 * away is written there and nowhere else. Kept short (the newest {@link #KEEP} of each), and meant to be read by more
 * than this one day (the user, December 2026: "we can use this more in the future").
 */
public final class CompanyRecords extends SavedData {
    static final String NAME = "heroesevolved_company_records";
    /** How many of each kind of entry are kept. */
    public static final int KEEP = 32;
    /** A book's page holds about this many short lines. */
    private static final int PAGE_LINES = 11;
    /** Marks a book as Company paper, so a search takes it back ({@link Canvass#contraband}). */
    public static final String PAPER = "heroesevolved_company_paper";

    /** One door knocked on: the day, whose door, and what they said. */
    public record Door(long day, String name, String answer) {}
    /** One name given at a door: the day, who gave it, whom they named. */
    public record Tip(long day, String by, String named) {}
    /** One person the Company took: the day, their name, where from. */
    public record Detained(long day, String name, String village) {}

    private final List<Door> doors = new ArrayList<>();
    private final List<Tip> tips = new ArrayList<>();
    private final List<Detained> detained = new ArrayList<>();

    public static CompanyRecords get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(CompanyRecords::new, CompanyRecords::load), NAME);
    }

    public static List<Door> doors(ServerLevel level) { return List.copyOf(get(level).doors); }
    public static List<Tip> tips(ServerLevel level) { return List.copyOf(get(level).tips); }
    public static List<Detained> detained(ServerLevel level) { return List.copyOf(get(level).detained); }

    /** An agent knocked on {@code name}'s door today, and this is what came of it. */
    public static void door(ServerLevel level, String name, String answer) {
        CompanyRecords r = get(level);
        add(r.doors, new Door(Days.today(level), name, answer));
        r.setDirty();
    }

    /** {@code by} gave the Company {@code named} today. */
    public static void tip(ServerLevel level, String by, String named) {
        CompanyRecords r = get(level);
        add(r.tips, new Tip(Days.today(level), by, named));
        r.setDirty();
    }

    /** The Company took {@code name} of {@code village} today (from {@link Taken#add}). */
    public static void detained(ServerLevel level, String name, String village) {
        CompanyRecords r = get(level);
        add(r.detained, new Detained(Days.today(level), name, village));
        r.setDirty();
    }

    /** Forgets every entry naming {@code name} (tests remove only their own). */
    public static void forget(ServerLevel level, String name) {
        CompanyRecords r = get(level);
        r.doors.removeIf(d -> d.name.equals(name));
        r.tips.removeIf(t -> t.by.equals(name) || t.named.equals(name));
        r.detained.removeIf(d -> d.name.equals(name));
        r.setDirty();
    }

    private static <T> void add(List<T> list, T entry) {
        list.add(entry);
        while (list.size() > KEEP) list.removeFirst();
    }

    // ------------------------------------------------------------------
    // The log
    // ------------------------------------------------------------------

    /**
     * A canvassing agent's log, signed by {@code agent}: whom the Company is holding and has held, who is still wanted
     * (Claire Bennet and Sylar have been on the list since Odessa), the doors he and his kind knocked on, and the names
     * people gave them. Marked as Company paper.
     */
    public static ItemStack log(ServerLevel level, String agent) {
        List<String> pages = new ArrayList<>();
        pages.add("PRIMATECH PAPER\nField canvass log.\nInternal. Not for distribution.\n\nKept by " + agent
                + ".\nDay " + Days.today(level) + ".\n\nAsk at the door. Note who talks, who doesn't, and who they name.");

        List<String> held = new ArrayList<>();
        for (Taken.Person p : Taken.all(level))
            held.add(p.name() + (p.village() != null ? ", " + p.village() : "") + " (held)");
        List<Detained> past = get(level).detained;
        for (int i = past.size() - 1; i >= 0; i--) {
            Detained d = past.get(i);
            String line = "Day " + d.day + ": " + d.name + (d.village != null ? ", " + d.village : "");
            if (held.stream().noneMatch(h -> h.startsWith(d.name))) held.add(line);
        }
        if (held.isEmpty()) held.add("(nobody this quarter)");
        paged(pages, "DETAINED", held);

        pages.add("STILL AT LARGE\n\nBENNET, Claire.\nOn the list since Odessa. Does not age, does not stay down. Do not attempt"
                + " alone.\n\nGRAY, Gabriel (\"SYLAR\").\nEscaped Level 5. Do not engage. Report and withdraw.");

        List<String> doors = new ArrayList<>();
        List<Door> knocked = get(level).doors;
        for (int i = knocked.size() - 1; i >= 0; i--) {
            Door d = knocked.get(i);
            doors.add("Day " + d.day + ": " + d.name + ". " + d.answer);
        }
        if (doors.isEmpty()) doors.add("(none yet)");
        paged(pages, "DOORS", doors);

        List<String> names = new ArrayList<>();
        List<Tip> given = get(level).tips;
        for (int i = given.size() - 1; i >= 0; i--) {
            Tip t = given.get(i);
            names.add("Day " + t.day + ": " + t.by + " gave us " + t.named + ".");
        }
        if (names.isEmpty()) names.add("(nobody has talked yet)");
        paged(pages, "NAMES GIVEN", names);

        List<Filterable<Component>> content = new ArrayList<>();
        for (String page : pages) content.add(Filterable.passThrough(Component.literal(page)));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Canvass Log"), agent, 0, content, true));
        CompoundTag mark = new CompoundTag();
        mark.putBoolean(PAPER, true);
        book.set(DataComponents.CUSTOM_DATA, CustomData.of(mark));
        return book;
    }

    /** Adds {@code lines} under {@code title}, a page at a time. */
    private static void paged(List<String> pages, String title, List<String> lines) {
        for (int from = 0; from < lines.size(); from += PAGE_LINES) {
            StringBuilder b = new StringBuilder(from == 0 ? title : title + " (cont.)");
            b.append('\n');
            for (int i = from; i < Math.min(lines.size(), from + PAGE_LINES); i++) b.append('\n').append(lines.get(i));
            pages.add(b.toString());
        }
    }

    // ------------------------------------------------------------------
    // Saving
    // ------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag d = new ListTag(), t = new ListTag(), h = new ListTag();
        for (Door e : doors) {
            CompoundTag c = new CompoundTag();
            c.putLong("day", e.day);
            c.putString("name", e.name);
            c.putString("answer", e.answer);
            d.add(c);
        }
        for (Tip e : tips) {
            CompoundTag c = new CompoundTag();
            c.putLong("day", e.day);
            c.putString("by", e.by);
            c.putString("named", e.named);
            t.add(c);
        }
        for (Detained e : detained) {
            CompoundTag c = new CompoundTag();
            c.putLong("day", e.day);
            c.putString("name", e.name);
            if (e.village != null) c.putString("village", e.village);
            h.add(c);
        }
        tag.put("doors", d);
        tag.put("tips", t);
        tag.put("detained", h);
        return tag;
    }

    static CompanyRecords load(CompoundTag tag, HolderLookup.Provider registries) {
        CompanyRecords r = new CompanyRecords();
        for (Tag e : tag.getList("doors", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            r.doors.add(new Door(c.getLong("day"), c.getString("name"), c.getString("answer")));
        }
        for (Tag e : tag.getList("tips", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            r.tips.add(new Tip(c.getLong("day"), c.getString("by"), c.getString("named")));
        }
        for (Tag e : tag.getList("detained", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            r.detained.add(new Detained(c.getLong("day"), c.getString("name"), c.contains("village") ? c.getString("village") : null));
        }
        return r;
    }
}
