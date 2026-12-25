package com.jayptucker.heroesevolved.landfalls;

import com.jayptucker.heroesevolved.client.landfalls.ChartScreen;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** Six made-up people who fell, for the photographs of the Navigator's chart room ({@code dungeon/FreighterPreview}, scene "landfalls"). */
public final class LandfallStage {
    private static final String[] NAMES = {"Marlowe", "Juniper_Fox", "OttoVonSand", "Wren", "Tobias_K", "Saffron77"};
    private static final ResourceLocation[] POWERS = {NewPowers.WORLDWALKING, NewPowers.AURORA, NewPowers.REDSHIFT, NewPowers.SUNBORN, NewPowers.SHADE, null};
    private static final int[][] AT = {{620, -240}, {-820, 410}, {260, 1180}, {-420, -960}, {1240, 860}, {-1500, -380}};
    private LandfallStage() {}

    /** The six land round {@code run}'s ship; whoever was on the list before is off it. The ship is furnished again. */
    public static void fall(MinecraftServer server, Run run, int people) {
        NewWorldData data = NewWorldData.get(server);
        data.crossed().clear();
        Random random = new Random(11);
        Set<String> looks = new HashSet<>();
        BlockPos town = Landfalls.town(server), middle = town != null ? town : run.corner.offset(-900, 0, 700);
        for (int i = 0; i < people; i++) {
            UUID id;
            do id = new UUID(random.nextLong(), random.nextLong()); while (looks.size() < 9 && !looks.add(DefaultPlayerSkin.get(id).texture().getPath().replaceAll(".*/", "")));
            BlockPos at = new BlockPos(middle.getX() + AT[i % 6][0], 71 + i, middle.getZ() + AT[i % 6][1]);
            data.crossed().put(id, new NewWorldData.Crossed(NAMES[i % 6], i, i, "sylar", null, 0, new ListTag(), at, true, new ListTag(), false));
            LandfallData.get(server).saw(id, "", POWERS[i % 6]);
            if (i == 0) data.bearer(id, NAMES[0]);
        }
        com.jayptucker.heroesevolved.story.companion.PeterStage.crossed(server);
        Landfalls.furnish(run);
        while (!Landfalls.survey(server)) {}
        Landfalls.furnish(run);
    }
    public static void look(Run run) { if (Minecraft.getInstance().level.getBlockEntity(run.marked(Landfalls.WALL).getFirst()) instanceof ChartBlockEntity board) ChartScreen.open(board); }
    public static void read(MinecraftServer server, int page) {
        ItemStack book = LandfallBook.book(server);
        BookViewScreen screen = new BookViewScreen(BookViewScreen.BookAccess.fromItem(book));
        Minecraft.getInstance().setScreen(screen);
        screen.setPage(page);
    }
}
