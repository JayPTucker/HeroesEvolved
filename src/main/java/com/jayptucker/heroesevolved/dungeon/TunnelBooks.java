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
 * The train register in Hugh's hut: when each one was due, and when it came. He went on with it, because a train that hasn't come is still a line in the
 * book. He never says in it who was on the 9:14, and it is plain all the same.
 */
final class TunnelBooks {
    private TunnelBooks() {}

    private static final List<String> REGISTER = List.of(
            "TRAIN REGISTER\n\nUp line and down line.\n\nEnter each train as it passes. Enter nothing you did not see.",
            "7:02   due 7:02\n7:40   due 7:40\n8:15   due 8:13. Cow.\n8:51   due 8:51\n\n9:14   due 9:14.\nN. on it, coming home from her gran's. By herself for once, and very proud.",
            "9:12. Roof down in the tunnel, forty yards in.\n\nTook the red lamp and went to meet it.",
            "9:14\n\n\n\nI can't put a time in that column. I've tried.",
            "Lamp trimmed. 9:14 not passed.\n\nWhatever fell into the lamp, it's red all the way down, and nothing moves in it. I looked in at the window. I waved back.",
            "Lamp trimmed. 9:14 not passed.\n\nIt moves. I've put a chalk line by the wheel. A hair in an hour if the lamp's low. Not at all if I keep it up.\n\nSo I'll keep it up.",
            "Dug round the end of it by the north wall. That's a proper way in now. Took a chair down.",
            "Lamp trimmed. 9:14 not passed.\n\nShe'll be fourteen today. She's seven.",
            "Lamp trimmed. 9:14 not passed.\n\nThere are tall things out in the fields at night, and a light going round where there never was a light. I walk faster than I did.",
            "Lamp trimmed. 9:14 not passed.\n\nWent home by the field, for a change.");

    /** Puts it on the lectern at {@code at}, if one stands there with nothing on it. */
    static void lay(Run run, BlockPos at) {
        BlockState lectern = run.level.getBlockState(at);
        if (!(lectern.getBlock() instanceof LecternBlock) || lectern.getValue(LecternBlock.HAS_BOOK)) return;
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Train Register"), "H., signals", 0, REGISTER.stream().map(p -> Filterable.passThrough((Component) Component.literal(p))).toList(), true));
        LecternBlock.tryPlaceBook(null, run.level, at, lectern, book);
    }
}
