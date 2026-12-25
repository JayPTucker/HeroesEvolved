package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.story.bunker.BunkerLogs;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * Guynorman's notebook, which Peter gives whoever tells him about Lily ({@link OldPeter}): a list of what is in the rooms under his
 * lab ({@code town/Downstairs}), so that they know there are any. <b>What can be done about the sun isn't in it,</b> only that it is
 * down there, and neither is the way in: both are Chapter Two's (the user, December 23, 2026: "we should find in the book descriptions
 * about his lab in the basement rather than be told the whole plan for the masts. The rest should be in Guy's lab which we go to in
 * Chapter 2"). It must go on saying what {@code tools/generate-town-buildings.py}'s {@code lab_below} builds.
 */
public final class Notebook {
    public static final String TITLE = "Not a Cellar", AUTHOR = "Guynorman";
    static final String[] PAGES = {
            "If you're me, you've forgotten where you put something, and it's in here.\n\nIf you're not me: it's a cellar. It's for potatoes. Put this back.",
            "WHAT'S DOWN THERE, so that I stop buying it twice.\n\nOne ladder. Two rooms, and a door between. It smells of wet stone and lamp oil, and so do I now, and Lily has started asking.",
            "FIRST ROOM. One long wall of barrels and books. A desk, a lantern, three candles. No clock. I took the clock down. I only ever looked at it to find out it was three in the morning.",
            "On the wall by the ladder: everything I know about that cut on the sun, and what I'd do about it if anybody ever asked me. It's taken me every night since it was hit.\n\nI haven't copied it in here. It isn't a thing to leave lying about upstairs.",
            "Along the far end, the drawings. People who can do things. One who burns. One who throws lightning. One who flies. One who bleeds, and then doesn't.\n\nI'd never met any. I'd only what people swore they saw.",
            "SECOND ROOM. A shelf of jars, labelled.\n\nA chair. It has straps on it. It isn't what it looks like. It's for me, so that I don't fall out of it.",
            "And a dish, on the little table.\n\nLILY IS NOT TO TOUCH THE DISH.\n\nLily is not to know there is a dish.",
            "HOW TO GET DOWN: no.\n\nI'm not writing that down, not even in here. She reads everything.",
            "They fell out of the sky last week. The ones on my wall. They sat at my table and ate my toast.\n\nIf they ask, there's no downstairs. I don't like saying it to them. They say thank you for the toast."};

    private Notebook() {}

    public static ItemStack book() { return BunkerLogs.book(TITLE, AUTHOR, PAGES); }
    static boolean is(ItemStack stack) {
        WrittenBookContent book = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return book != null && TITLE.equals(book.title().raw()) && AUTHOR.equals(book.author());
    }
    static boolean has(ServerPlayer p) { return p.getInventory().contains(Notebook::is); }
    /** One for {@code p}, unless they carry it already. */
    static void give(ServerPlayer p) {
        if (has(p)) return;
        ItemStack book = book();
        if (!p.getInventory().add(book)) p.drop(book, false);
    }
}
