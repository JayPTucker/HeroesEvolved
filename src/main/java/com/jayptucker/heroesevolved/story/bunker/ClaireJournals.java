package com.jayptucker.heroesevolved.story.bunker;

import com.jayptucker.heroesevolved.progression.StoryDiscoveries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Claire Bennet's days up top. She woke in Pod 14 sixty-one years after the Last Day (her note, {@link BunkerLogs#claireNote}),
 * went up, and kept a log the way her father taught her: lose the date, count the days. She left the pages in the ruins
 * for whoever woke next, and stopped counting at Day 3892, about forty-two years before the players wake.
 *
 * <p>The days are found in order, each player their own: {@link ClaireLoot} puts the first day a player has not found
 * into a ruin's chest when they open it (three at once in her refuge). Each is a story note ({@link StoryDiscoveries}).
 * Her note to her father in the Bennet house ("Dad", in its loot table) is her third day. What she does not say: the
 * ticking she hears some nights (Day 590) is Gray, who reached her pod on Night Three; she kept her gift, and he kept a
 * copy of it (docs/sylar.md). Original lines.
 */
public final class ClaireJournals {
    private ClaireJournals() {}

    public static final String AUTHOR = "Claire";

    public record Day(int day, String... pages) {
        public String title() { return "Day " + day; }
    }

    /** Her days, in the order they are found. */
    public static final List<Day> DAYS = List.of(
            new Day(1,
                    "Dad says if you lose the date, count the days. So: Day 1. The counter on my pod said sixty-one years. "
                            + "I'm still sixteen. My hands look the same. Nothing else does.",
                    "The vault door was shut. I pushed until something in it gave, and it won't close again. On the other side, "
                            + "on the stairs, were the people who didn't get in before it shut. I stepped around them. I'm sorry.",
                    "Primatech is a shell with a tree growing in the lobby. Odessa is a forest with streets under it. I cut my "
                            + "hand on the way out. It closed before I got to the top. Of course it did.",
                    "It's so quiet. No cars. No planes. Birds, though. So many birds."),
            new Day(2,
                    "The receiver in Records was still picking up a signal, so I followed it to a relay station out past where the "
                            + "highway was. Two people in an annex under it, in pods like mine. Mara and Ivo. Awake. Barely.",
                    "They've been sending that signal for sixty years. Waking up, sending, going back under. Ivo explained the power "
                            + "lines to me twice. I think he needed to explain something to somebody.",
                    "I couldn't get them out. Everything's wired into the coolant and I'm not an engineer. I sat with them until "
                            + "they went under again. I told them I'd find help. I'm going up top to find some."),
            new Day(12,
                    "There are people. A whole village down in the valley: fields, a bell, a blacksmith. They've never heard of "
                            + "Odessa or the Company. They trade in green stones.",
                    "On Day 10 the sun went black at noon. Everybody just went inside and shut their shutters, like it was weather. "
                            + "An old woman told me it happens every ten days. Since before her grandmother.",
                    "She said that when the sun goes dark, sometimes someone in the village gets a gift. She said it the way you'd "
                            + "say someone caught a cold. I didn't tell her about me."),
            new Day(40,
                    "Men in dark suits came through the village today. Clean suits. Polished shoes. A hundred years later and "
                            + "somebody is still ironing those suits.",
                    "They asked the blacksmith if anyone had been feeling strange. They had a list. I watched from the hayloft and "
                            + "counted the names they read out. Four. None of them was me.",
                    "So the Company's still out there. Somebody kept it going without Dad. I want to know who."),
            new Day(117,
                    "There was a boy at the river. Teo. Seven. A wolf came out of the trees and I got between them. It got its "
                            + "teeth in my arm, all the way. Then it ran.",
                    "Teo watched my arm close up. He didn't scream. He looked at me like I was magic. His mother looked at me "
                            + "like I was something else.",
                    "I left that night, and left the knife I'd borrowed on their step. Note to self: when you heal, heal where "
                            + "nobody's looking."),
            new Day(365,
                    "One year. I went back down to the pods. I sit with them sometimes. Fourteen nameplates. I know all the names "
                            + "now, the ones still asleep and the ones who aren't anymore.",
                    "The ward pod is still sealed. I put my hand on the glass. Whoever you are in there: I'm sorry he chose you. "
                            + "I'd have said no too.",
                    "Nobody's woken. The panel still says opening a pod early could kill you, so I wait. I'm good at waiting now. "
                            + "I've got time. Apparently I've got all of it."),
            new Day(590,
                    "Every night I still see Uncle Peter, the second before the breach closes. That hasn't changed. Something "
                            + "else has.",
                    "Some nights, after Peter, there's a watch ticking. Close. Right by my head, like somebody's leaning over me "
                            + "with their wrist by my ear. I wake up and there's nobody there.",
                    "I think it's a memory, from the pod. I don't remember anything from the pod. I'd like to keep it that way."),
            new Day(904,
                    "The night before the sun goes dark, the stars fall. I'd only ever seen it from far off. Last night one came "
                            + "down a mile from where I was sleeping, and I went to look.",
                    "A crater, still smoking, and a lump of crystal at the bottom, the same blue-green as the samples in the lab "
                            + "under Primatech. Helixite. The sky is throwing the Formula at us.",
                    "Two Company men got there before dawn with a cart. They dug it out and drove off and nobody stopped them. "
                            + "Next time I'm getting there first."),
            new Day(1389,
                    "A little girl in the market asked how old I was. I said sixteen. She said I was sixteen when her big sister "
                            + "was little, too. Her sister told her about me. The girl who doesn't get older.",
                    "So I'm a story now. Three and a half years up here and I'm already a story. I should have seen that coming. "
                            + "Dad would have.",
                    "Sixty-one years in the pod, nearly four up here, and I'm the same girl in the mirror. I keep doing the math "
                            + "like it'll come out different. It won't. I'm going to have to keep moving."),
            new Day(2210,
                    "The Company took a woman from the valley village. Her gift woke two dark suns ago: she could make wheat come "
                            + "up overnight. Everybody loved her for it. Somebody told.",
                    "I followed their cart for three days. Their camp had floodlights and a fence and a man with a clipboard who "
                            + "never slept. I got her out on the third night. I took a bullet doing it. It came back out.",
                    "She asked who I was. I said nobody. She said nobody walks through a fence like that. I said I'm very "
                            + "persistent. She laughed. First time anybody's laughed at one of my jokes in years."),
            new Day(2902,
                    "A Company man shot me today with something that wasn't a bullet. A little dart of light. Every time I started "
                            + "to heal he shot me again, and all that time I was just a girl in a ditch, bleeding like anybody.",
                    "I have never been that scared. Not on the avenue, not in the pod. Then the gun ran dry, or he did, and he "
                            + "walked off. The cut closed. I sat in the ditch and shook until it got dark.",
                    "I knew the gun. Dad kept one down below, in case one of the sleepers woke up wrong, the way Ted did. It's "
                            + "still down there. I left it. Somebody who wakes up wrong might need it to be there."),
            new Day(3892,
                    "Teo's mother died this winter. Teo is seventeen now and taller than me. He found me at the market and didn't "
                            + "say anything. He just held up his arm, where the wolf got mine, and smiled.",
                    "Everyone I meet, I'm going to watch get old. I knew that. I didn't know it. There's a difference, and it's "
                            + "about ten years wide.",
                    "I'm going to stop counting. The numbers were for Dad, so he'd know how long I waited. He isn't coming. If "
                            + "he were coming, he'd have come by now.",
                    "I'll keep leaving these where people don't burn paper for warmth. If you slept down there and you're reading "
                            + "this: you aren't alone up here. I'm around. I always am. Find me.\n\nClaire"));

    /**
     * Her days as a world where the way back took Peter remembers them (PeterData.taken): she saw him vanish in a violet
     * flash with strangers round him, not the dust take him, and she looks for him. Days not here read the same.
     */
    static final Map<Integer, String[]> TAKEN = Map.of(
            590, new String[] {
                    "Every night I still see Uncle Peter, the second before the breach closes. The sword goes in. Then a flash "
                            + "of violet, people round him who weren't there a heartbeat before, and nobody at all.",
                    "He was gone before the dust reached him. Strangers took him. I've been looking ever since. That hasn't "
                            + "changed. Something else has.",
                    "Some nights, after Peter, there's a watch ticking. Close. Right by my head, like somebody's leaning over me "
                            + "with their wrist by my ear. I wake up and there's nobody there.",
                    "I think it's a memory, from the pod. I don't remember anything from the pod. I'd like to keep it that way."},
            3892, new String[] {
                    "Teo's mother died this winter. Teo is seventeen now and taller than me. He found me at the market and didn't "
                            + "say anything. He just held up his arm, where the wolf got mine, and smiled.",
                    "Everyone I meet, I'm going to watch get old. I knew that. I didn't know it. There's a difference, and it's "
                            + "about ten years wide.",
                    "I'm going to stop counting. The numbers were for Dad, so he'd know how long I waited. He isn't coming. If "
                            + "he were coming, he'd have come by now.",
                    "Uncle Peter, if whoever took you brought you here, to after, and you're the one reading this: I looked for "
                            + "you. I never stopped.",
                    "I'll keep leaving these where people don't burn paper for warmth. If you slept down there and you're reading "
                            + "this: you aren't alone up here. I'm around. I always am. Find me.\n\nClaire"});

    /** The pages of {@code day}, as a world that took Peter home ({@code peterTaken}) or didn't remembers them. */
    public static String[] pages(Day day, boolean peterTaken) {
        String[] taken = peterTaken ? TAKEN.get(day.day()) : null;
        return taken != null ? taken : day.pages();
    }

    /** The Bennet house's note to her father is her third day; it is in that house's loot table, not here. */
    public static final String HOME = "Dad";

    public static ItemStack book(Day day) { return book(day, false); }

    /** {@code day} as a book, as a world that took Peter home ({@code peterTaken}) or didn't remembers it. */
    public static ItemStack book(Day day, boolean peterTaken) {
        ItemStack stack = BunkerLogs.book(day.title(), AUTHOR, pages(day, peterTaken));
        stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Claire's log, in her own hand")
                .withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC))));
        return stack;
    }

    /**
     * The next {@code count} of Claire's days for this player, in order: the first ones they have neither found
     * nor are carrying. With no player (a hopper, a test), simply the first ones. Empty once they have found them all.
     */
    public static List<Day> next(@Nullable ServerPlayer player, int count) {
        List<Day> next = new ArrayList<>();
        for (Day day : DAYS) {
            if (next.size() >= count) break;
            if (player != null && (StoryDiscoveries.has(player, day.title()) || carries(player, day))) continue;
            next.add(day);
        }
        return next;
    }

    private static boolean carries(ServerPlayer player, Day day) {
        for (ItemStack stack : player.getInventory().items) {
            var content = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
            if (content != null && day.title().equals(content.title().raw()) && AUTHOR.equals(content.author())) return true;
        }
        return false;
    }
}
