package com.jayptucker.heroesevolved.landfalls;

import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.story.bunker.BunkerLogs;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The book on the stand in the Navigator's chart room (docs/relics-and-dungeons.md, "The chart room"): where every one of you came down,
 * with the coordinates, and what she has written about the rest of it. It is a page a person, so it grows as they land. What it hints at is
 * Chapter Two's; it never names what is coming to the sun, nor says who is still falling (docs/agents/reborn.md).
 */
public final class LandfallBook {
    public static final String TITLE = "Landfalls", AUTHOR = "the Navigator";

    private LandfallBook() {}

    static final String FIRST = "LANDFALLS\n\nHalcyon Drift, at the wheel.\n\nThe others wait for you with their hands. I wait with a chart. I said I would have every one of you by name and by place, and I have never once been late.";
    static final String PETER = "The oldest mark on the sheet isn't one of yours. Forty-one years ago, alone, into standing wheat. The newspaper called it a star.\n\nThere was nothing left in him worth taking. We let him keep his shop.";
    /** What she saw on the way here, years ago; and then whether it has come. (Whose it was she doesn't say, because she doesn't know.) */
    static final String SEEN = "SEEN FROM THE RAIL\n\nBefore we fell: a light as wide as a world, going into this sun.\n\nWe came down years ahead of it. I put it on the sheet our first night here. ",
            COMES = "I have told them when.", CAME = "I was right to the hour.";
    static final String FALLING = "There is one more.\n\nI have worked the sum four times and it comes out the same. Still falling. I don't have a name, or a day.\n\nI have left a place on the wall.";
    static final String LILY = "The girl with the lamp came to us by herself and asked what we were. Nobody has ever asked.\n\nShe has seen one of you run. She won't say which. We asked her nicely.";
    static final String APART = "KEEP THESE TWO APART\n\n%s\n%s\n\nI felt it from here, the first time those two touched hands. So did the First. Nothing has ever frightened it. That did.";
    static final String GLASS = "Twelve behind my glass. They think a ship is where you're taken.\n\nThis ship was only ever the way. The rest are at home, and home is folded. You could walk across it and never know.";
    static final String NOON = "I'm told not to write the day down. It's kept at the bottom of the place with the mirrors, behind a lock.\n\nWhen it comes there won't be any need of a chart.";
    /** Whoever carries what is left of Hiro's sword; and once the town's doctor has had a piece of it. */
    private static final String STEEL = "The steel is in this one. My needle feels every piece.",
            TAKEN = "The steel is in this one, all but one piece. That's under the white dome. Somebody takes it out at night to look at it.";
    private static final String NOTHING = "Nothing yet. It's in there. We keep looking.";
    /** What she has seen each of them do. */
    private static final Map<String, String> DOES = Map.of(
            "aurora", "Iron leans toward this one. Don't let them stand near the coils.",
            "sunborn", "Frost won't lie where this one has slept. Don't let them near the glass.",
            "redshift", "The first two photographs came out empty. They'd already gone by. This is the third.",
            "worldwalking", "Goes in at one place and comes out at another, the way we do. Nobody taught them.",
            "heavyweight", "Leaves footprints in stone.",
            "shade", "Two shadows in the picture, and one person. We burned that one and took another.",
            "overgrowth", "Wherever this one sleeps, it's grown over by morning.",
            "entropy", "The tree they leaned on was green when we took this. It fell down in the night.",
            "mirage", "We have had our hands on this one four times. It was never them.",
            "duplication", "Counted twice, and got two answers. One of them waved.");

    static boolean knows(ResourceLocation power) { return DOES.containsKey(power.getPath()); }
    /** Every line a page about somebody can end in. */
    static List<String> everything() {
        List<String> out = new ArrayList<>(DOES.values());
        out.addAll(List.of(STEEL, TAKEN, NOTHING));
        return out;
    }

    public static ItemStack book(MinecraftServer server) { return BunkerLogs.book(TITLE, AUTHOR, pages(server).toArray(String[]::new)); }

    static List<String> pages(MinecraftServer server) {
        List<Landfalls.Lander> landed = Landfalls.landed(server);
        List<String> out = new ArrayList<>();
        boolean story = Reborn.on(server);
        out.add(FIRST);
        if (Landfalls.field(server) != null) out.add(PETER);
        out.add(SEEN + (FlareWatch.struck(server) ? CAME : COMES));
        ServerLevel world = NewWorld.world(server);
        BlockPos town = Landfalls.town(server);
        String aurora = "", sunborn = "";
        for (int i = 0; i < landed.size(); i++) {
            Landfalls.Lander l = landed.get(i);
            boolean bearer = l.id().equals(NewWorldData.get(server).bearer());
            ResourceLocation power = Landfalls.power(server, l.id());
            out.add(page(i + 1, l.name(), l.at(), town, world == null ? Chart.Land.PLAIN : LandSurvey.at(world, l.at().getX(), l.at().getZ()),
                    bearer ? story ? TAKEN : STEEL : power == null ? NOTHING : DOES.getOrDefault(power.getPath(), NOTHING)));
            if (!bearer && power != null && power.getPath().equals("aurora")) aurora = (i + 1) + ". " + l.name();
            if (!bearer && power != null && power.getPath().equals("sunborn")) sunborn = (i + 1) + ". " + l.name();
        }
        if (story && !aurora.isEmpty() && !sunborn.isEmpty()) out.add(APART.formatted(aurora, sunborn));
        out.add(FALLING);
        if (story) { out.add(LILY); out.add(GLASS); out.add(NOON); }
        // (A written book holds no more than this many.)
        return out.size() > 100 ? out.subList(0, 100) : out;
    }

    static String page(int number, String name, BlockPos at, @Nullable BlockPos town, Chart.Land land, String does) {
        return number + ". " + name + "\nX " + at.getX() + "  Y " + at.getY() + "  Z " + at.getZ() + "\n" + where(at, town, land) + "\n\n" + does;
    }
    /** "In trees, 640 north-east of the dome." */
    private static String where(BlockPos at, @Nullable BlockPos town, Chart.Land land) {
        String on = switch (land) {
            case DEEP, SEA -> "Into water";
            case SHORE -> "On the shore";
            case WOOD -> "Into trees";
            case DRY -> "On dry ground";
            case SNOW -> "Into snow";
            case HIGH -> "High up, on rock";
            case MARSH -> "Into a marsh";
            default -> "On grass";
        };
        if (town == null) return on + ".";
        double dx = at.getX() - town.getX(), dz = at.getZ() - town.getZ();
        String[] ways = {"east", "south-east", "south", "south-west", "west", "north-west", "north", "north-east"};
        return on + ", " + (int) Math.round(Math.hypot(dx, dz) / 10) * 10 + " " + ways[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)] + " of the dome.";
    }
}
