package com.jayptucker.heroesevolved.story.bunker;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

import java.util.Arrays;
import java.util.List;

/** Operational records and written books placed in the stasis bunker. */
public final class BunkerLogs {
    private BunkerLogs() {}

    public static ItemStack orientation() {
        return book("Stasis Wing: Orientation", "Dr. M. Suresh",
                "PRIMATECH RESEARCH\nOdessa Site, Sublevel 4\n\nWhen your pod opens, wait for the main lights. Leave the stasis hall by its north door, into the commons.",
                "Records is through the commons' east door. Use the signal receiver on the north desk: it reports the coordinates of the surface relay.",
                "The supply chest in Records holds copies of my father's book, Activating Evolution. Take one. Whatever is waking in you, he saw it coming, and he wrote down how to live with it.",
                "The way up is north of the commons, through the airlock. For recovery, the infirmary is through the west door.");
    }

    public static ItemStack lockdown() {
        return book("Lockdown Order 7", "N. Bennet",
                "6:09 PM. Sprague is critical at Kirby Plaza. Petrelli is with him. We are out of time.",
                "Bring in everyone on the Odessa list we can reach. They carry the marker, whether they know it or not. Whoever won't come, dart them and carry them down.",
                "Seal them in the stasis wing. The generator will keep the pods for as long as it has to. They won't understand. They'll hate me for it.",
                "Claire goes in Pod 14. Whatever she says.",
                "Leave the receiver on the emergency frequency, so whoever answers from the surface can find their way down to us.");
    }

    /** Left in Pod 14 by the one sleeper who woke early (Claire healed through the cold). */
    public static ItemStack claireNote() { return claireNote(false); }

    /**
     * Her note as the world remembers the Last Day: in a world where the way back took Peter home ({@code peterTaken},
     * PeterData.taken) she saw strangers take him in a violet flash, not the dust.
     */
    public static ItemStack claireNote(boolean peterTaken) {
        return book("For Whoever Wakes Next", "Claire",
                "I woke up. The counter on my pod said sixty-one years. I guess I healed through the cold. Of course I did.",
                peterTaken
                        ? "I saw Sylar put a sword through Peter, through the breach, the second before it closed. Then a flash, "
                                + "strangers round him, and he was gone before the dust got there. I've seen it every night since."
                        : "I saw Peter die. Through the breach, the second before it closed. Sylar, with a sword. I've seen it every night since.",
                "I wasn't the first one up. Guynorman's pod was already open. The man from the market, the one you carried in. He's been "
                        + "in the Helix Ward with Weir's notes. He took one of you in there.",
                "He thinks one of you can undo it. Go back and save his wife. " + (peterTaken ? "Find Peter." : "Save Peter.")
                        + " Stop the light. He says the Formula makes "
                        + "people like us, and one of us could be the one.",
                "I don't know if he's right. I don't know if I want him to be. Everyone else is still asleep, and the panel says opening "
                        + "a pod early could kill you, so I didn't. I'm sorry.",
                "I'm leaving you my copy of Dr. Suresh's book, Activating Evolution. It's the only thing down here "
                        + "that explained what I am. It's in the chest with this.",
                "I'm going up to find out what's left. If you're reading this, you're awake. Find me.\n\nClaire");
    }

    /**
     * Tucked into the frame of Guynorman's open pod: a photograph of him and Theresa, worn soft, and a few lines on the
     * back in his hand. Original lines.
     */
    public static ItemStack guynormanPhoto() {
        return book(PHOTOGRAPH, GUYNORMAN,
                "[A photograph, soft at the corners from being carried. Guynorman and a woman with dark curly hair in a mustard "
                        + "cardigan, laughing at something past the camera, a flower stall behind them.]",
                "On the back, in pencil:\n\nTheresa. Twelve years next month.",
                "If you're reading this, you were in the hall with me that day. I'm sorry for what I've done since, and what I'm "
                        + "going to do. I'm in the ward. I need one of you more than you know.\n\nG.");
    }

    private static final String PHOTOGRAPH = "A Photograph", GUYNORMAN = "Guynorman";

    /**
     * Whether {@code stack} is that photograph. The Guynorman of the new world knows it when he sees it (turning/Neighbour),
     * so nothing on the way there may take it: not the black hole, not the fall ({@code endgame/hole/Inrush.tearable}).
     */
    public static boolean isPhoto(ItemStack stack) {
        WrittenBookContent book = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return book != null && book.author().equals(GUYNORMAN) && book.title().raw().equals(PHOTOGRAPH);
    }

    public static ItemStack helixite() {
        return book("Assay: Helixite", "Pinehearst liaison",
                "The donated sample in this lab is labeled with the donor's consent. Spin it in the centrifuge to isolate the catalyst. The lab's machines were left charged; when a Corona Cell runs dry, it needs Helixite that has drunk an eclipse.",
                "The synthesis station runs on its Corona Cell and RF too. Start with water bottles, then add bone meal, a Helixite shard, and the catalyst, one ingredient at a time.",
                "Draw the finished Formula up into an empty syringe (one in each hand) and inject it. A dose may be rejected. A successful dose awakens a dormant or unclaimed power.");
    }

    /**
     * Guynorman's journal, on the lectern in the attending's office in the sealed Helix Ward (where Dr. Weir's was): he woke
     * first, found the Company's notes, and took one of the sleepers into the ward, hoping they'd be the one to save Theresa
     * and undo the Last Day. Original lines.
     */
    public static ItemStack weir() {
        return book("Helix Ward: What I Did", "Guynorman",
                "My pod opened on its own. The counter said fifty-two years. Everyone else still under the frost. Theresa is still "
                        + "up there. I keep telling myself that. Up there, under the stone, and I never got her out.",
                "There's a doctor's office down here. Weir. The Company was going to keep one of us apart, give them something, "
                        + "a Formula, to make them like the man who held the light back. They never got the chance.",
                "I read everything he left. Twice. The man who stopped time for us that day, the one who died for it, was made. "
                        + "Not born. Made, or woken. If it can be done once it can be done again.",
                "I took one of you out of the hall. I'm sorry. You were asleep and you'd have said no, and I can't take no. I carried "
                        + "you to the ward pod and I gave you the dose, and I sealed you back in to let it take.",
                "If it took, you can do what he did. More. Go back. Get to the avenue before 6:14. Get her out from under the stone. "
                        + "Undo all of it. I know how it sounds.",
                "If you came out of that pod: climb to the mezzanine. The vent comes out over the others. Claire's awake somewhere. "
                        + "Find her. She knows more than I do.\n\nG.");
    }

    /** Noah Bennet's own notes on 4-R, kept off the record in maintenance under the airlock. */
    public static ItemStack bennetOnTheWard() {
        return book("Not for the Files", "N. Bennet",
                "The Company wants one sleeper kept apart from the rest. Sublevel 4-R, the Helix Ward, behind the blast door off the east corridor. Weir's ward. One pod.",
                "Orders from above: pick one from the list by lot, give them the compound, seal them in the ward. A spare, they call it. Someone with a gift when they wake, whatever is up there.",
                "I have done worse things for this company. I don't have to like this one. Odessa is out of time, and so am I.",
                "If that blast door ever jams, the ward's vent comes out on the east catwalk of the stasis hall. Somebody should know.");
    }

    /**
     * Left with the Nullifier Noah kept off the books, in the floor safe by his cot in maintenance (or, in a bunker built
     * before the safe, in the nearest locker: {@link BunkerNullifier}). Claire knew it was there and left it (Day 2902).
     */
    public static ItemStack nullifierNote() {
        return book("If One Wakes Wrong", "N. Bennet",
                "Company issue. They call it a Nullifier. One round switches a gift off for as long as it lasts. I signed this "
                        + "one out years ago and never signed it back in.",
                "Everyone in those pods carries the marker. Most of them will wake with something. One of them could wake up "
                        + "the way Ted did tonight, burning, and not know how to stop.",
                "If that happens, don't let anyone kill them. Use this, then talk to them until they can hear you. That's the "
                        + "whole job. It always was.",
                "The battery won't hold forever. Any Company dampener will charge it, and so will most things that hold a "
                        + "current.\n\nN. Bennet");
    }

    public static ItemStack book(String title, String author, String... pages) {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> content = Arrays.stream(pages).map(page -> Filterable.passThrough((Component) Component.literal(page))).toList();
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), author, 0, content, true));
        return stack;
    }
}
