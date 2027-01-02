package com.jayptucker.heroesevolved.story;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

import java.util.Arrays;
import java.util.List;

/** Written books the stories hand out or look for. */
public final class Books {
    private Books() {}

    /**
     * Volume One's, from the frame of Guynorman's open pod: a photograph of him and Theresa, worn soft, and a few lines on the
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

    public static ItemStack book(String title, String author, String... pages) {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> content = Arrays.stream(pages).map(page -> Filterable.passThrough((Component) Component.literal(page))).toList();
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), author, 0, content, true));
        return stack;
    }
}
