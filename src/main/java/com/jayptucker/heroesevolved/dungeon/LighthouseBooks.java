package com.jayptucker.heroesevolved.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * What the keeper of the lighthouse with no sea has written down, on its two lecterns: the log he went on keeping once the sea had gone, and a
 * list of whoever he was asked to look after. He is a man at his work in both of them, and nobody else in the house says that about him.
 */
final class LighthouseBooks {
    private LighthouseBooks() {}

    private static final List<String> LOG = List.of(
            "Lamp lit at dusk. Wind west. Sea out.\n\nIt has been out since the night the sky came down, and I expect it back.",
            "Lamp lit at dusk. Sea out.\n\nWalked down to where the jetty stops. Grass. Walked back up again.",
            "Lamp lit at dusk. Sea out.\n\nThere was a light in the lamp room tonight that wasn't the lamp. I went up and looked straight at it, as anybody would.\n\nI shouldn't have done that.",
            "Lamp lit at dusk, by feel.\n\nCan't see to write this. But it's a queer thing. When the light goes over the wall, I can see the wall.",
            "Lamp lit at dusk.\n\nIt goes round, and I see what it sees. A chair. Dark. A chair. You'd be surprised how well you can do with a slice at a time.",
            "Lamp lit at dusk. Vessels in: two.\n\nThey come over the grass. They're very tall, and they don't say good evening, but they find the door. It's good to be of use again.",
            "Lamp lit at dusk. Vessels in: five.\n\nThey have asked me to mind some people for them. I've laid the table, but nobody comes up.",
            "Lamp lit at dusk.\n\nNow they want one more. One that shines all by itself. I said there's no call for that, I've got a lamp.\n\nThey said that's why.",
            "Lamp lit at dusk. Sea out.\n\nIf anybody is asking, what I'd like is to see a morning.");
    private static final List<String> LIST = List.of(
            "BELOW STAIRS\n\nI can't see them, so I've put down what I've been told. If you're somebody who can see, it's under the oil store, and mind your head.",
            "1. Mr. Dell.\nAsked me what day it was. I said Tuesday. It seemed kind.\n\n2. Marguerite.\nCounts. We have that in common.",
            "3. Odell.\nHears me laying the table.\n\n4. Pru.\nSays I'm only an old man with a stick. She isn't wrong.",
            "5. Barney.\nWants the lamp left where it is, so the light comes down to him. I've told him. It has to go round. That's what it's for.",
            "6. Cass.\nKnocks.\n\n7. Dorrie.\nThere's a drawing of her on a board in the town. She wanted to know was it a good likeness. I said I was sure it was.",
            "8. Hugh.\nHad a red lamp with him, and won't say where it's gone. From one keeper to another, I'd have looked after it.",
            "9. Mae.\nShe's only small. I put a blanket over the glass. They took it off again.",
            "10.\nThat one is empty. I don't like it. It hums.");

    /** Puts the one called {@code id} on the lectern at {@code at}, if one stands there with nothing on it. */
    static void lay(Run run, BlockPos at, String id) {
        BlockState lectern = run.level.getBlockState(at);
        if (!(lectern.getBlock() instanceof LecternBlock) || lectern.getValue(LecternBlock.HAS_BOOK)) return;
        LecternBlock.tryPlaceBook(null, run.level, at, lectern, id.equals("list") ? book("Below Stairs", LIST) : book("Log of the Light", LOG));
    }
    private static ItemStack book(String title, List<String> pages) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), "the keeper", 0, pages.stream().map(p -> Filterable.passThrough((Component) Component.literal(p))).toList(), true));
        return book;
    }
}
