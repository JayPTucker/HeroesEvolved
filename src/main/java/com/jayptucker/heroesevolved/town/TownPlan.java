package com.jayptucker.heroesevolved.town;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What stands where in one of the new world's towns (docs/the-new-world.md, "Towns"), worked out before a block is placed:
 * the streets and how they climb, the lots along them, and the building on each.
 * <p>
 * Everything is planned in the town's own frame and turned at the end ({@link #at}): {@code u} runs along main street,
 * {@code v} across it, and the town hall and its green stand on the negative side. A street follows the land in half-block
 * steps, at most a block in eight, and ends where the land drops away or the water starts, so no two towns have the same
 * outline. A lot is level: its ground is set by the street outside its door.
 */
public final class TownPlan {
    /** Streets are planned every this many blocks. */
    static final int NODE = 8;
    /** The furthest a street runs from the middle: every piece must stay within eight chunks of where the town starts. */
    static final int MAIN_FURTHEST = 88, SIDE_FURTHEST = 72;
    /** Half the width of main street's road and of a side street's, and the width of a sidewalk. */
    public static final int MAIN = 3, SIDE = 2, WALK = 2;
    /** How far in front of the signs at the ends of main street the ground is kept clear, to read them. */
    static final int SIGN_READ = 4;
    /** How far, in blocks, a street may be cut into the land or stand above it before it ends instead, and how uneven its middle may be. */
    static final int CUT = 5, UNEVEN = 14;
    /** Vacant lots for the town to build on ({@code village/Growth}). */
    static final int LOT_WIDE = 15, LOT_DEEP = 17;
    /**
     * Where a long side street leaves room for a lane to open off its outer side one day, along it (a shorter one leaves it
     * at its end), how short a side street can have one, how far a lane runs, and the shortest worth laying.
     */
    static final int LANE_AT = 48, LANE_ARM = 32, LANE_FURTHEST = 80, LANE_SHORTEST = 28;
    /** Lots that don't stand in one row keep this far apart, and further the more one stands above the other, for a bank between them. */
    private static final int APART = 2;
    private static int apart(int ground, int other) { return ground == other ? APART : APART + 1 + Math.abs(ground - other); }

    /** The land, as the plan needs it: the height a player stands at in a column, or {@link #WATER}. */
    public interface Land {
        int WATER = Integer.MIN_VALUE;
        int at(int x, int z);
        /** Whether nothing anyone built stands in the columns of {@code box}: always, while the world is being made. */
        default boolean open(BoundingBox box) { return true; }
    }

    /** A building that can stand in a town: its template under {@code structure/town/}, and its footprint as drawn (facing north). */
    public record Design(String id, int wide, int deep) {}

    static final Design HALL = new Design("civic/town_hall", 23, 19), GREEN = new Design("civic/green", 23, 15),
            CHURCH = new Design("civic/church", 13, 23), GARDEN = new Design("civic/garden", 13, 13), POLICE = new Design("civic/police_station", 15, 14),
            HOTEL = new Design("shops/hotel", 17, 17), DINER = new Design("shops/diner", 17, 11), GARAGE = new Design("shops/garage", 19, 17);
    static final Design GROCER = new Design("shops/grocer", 11, 14), BOOKS = new Design("shops/books", 9, 14), POST = new Design("shops/post_office", 13, 14);
    static final List<Design> SHOPS = List.of(GROCER, BOOKS, new Design("shops/hardware", 11, 14), new Design("shops/pharmacy", 9, 14),
            new Design("shops/butcher", 9, 14), new Design("shops/tailor", 9, 14), new Design("shops/bakery", 11, 14), POST);
    /** What a town has some of, out past the crossings, and never all: no two towns have the same ones. */
    static final List<Design> CIVIC = List.of(new Design("civic/fire_station", 19, 16), new Design("civic/library", 17, 17), new Design("civic/school", 21, 21),
            new Design("civic/clinic", 15, 14), new Design("civic/park", 17, 17));
    private static final int CIVIC_EACH = 3;
    static final List<Design> LANDMARKS = List.of(new Design("landmarks/observatory", 21, 21), new Design("landmarks/radio_telescope", 19, 19),
            new Design("landmarks/water_tower", 15, 15), new Design("landmarks/windmill", 17, 17), new Design("landmarks/depot", 21, 21));
    static final List<Design> ROWS = List.of(new Design("houses/rowhouse_brown", 7, 14), new Design("houses/rowhouse_red", 7, 14),
            new Design("houses/rowhouse_grey", 7, 14));
    static final List<Design> FLATS = List.of(new Design("houses/walkup_red", 15, 14), new Design("houses/walkup_tan", 15, 14),
            new Design("houses/stacks", 17, 16));
    static final List<Design> HOUSES = List.of(new Design("houses/porch_house_white", 11, 16), new Design("houses/porch_house_cream", 11, 16),
            new Design("houses/porch_house_blue", 11, 16), new Design("houses/bungalow_brick", 13, 14), new Design("houses/bungalow_clay", 13, 14),
            new Design("houses/bungalow_pine", 13, 14), new Design("houses/foursquare_brick", 13, 16), new Design("houses/foursquare_tan", 13, 16),
            new Design("houses/turret_house_rose", 13, 16), new Design("houses/turret_house_sage", 13, 16), new Design("houses/cottage_thatch", 13, 14));
    /**
     * What only the first town has ({@link FirstTown}): Guynorman's lab, which is an observatory with the rooms he and Lily
     * live in behind it, and the general store that is Peter's if he is in this world.
     */
    public static final Design LAB = new Design("landmarks/lab", 21, 33), STORE = new Design("shops/general_store", 15, 16);
    /** The lot past the general store's door that is kept for the story: the picture house going up there. Nobody else builds on it. */
    public static final String SITE = "picture_house";
    static final int SITE_WIDE = 17, SITE_DEEP = 17;
    /** How many steps of open ground there are between the general store and that lot. */
    static final int STEPS = 2;
    /** Everything the story needs, that the first town always has (besides {@link #SITE} and somewhere to build). */
    static final List<Design> STORY = List.of(HALL, GREEN, LAB, STORE, HOTEL, POLICE, DINER, GROCER, BOOKS, POST);

    /** Every design a town can hold (game tests check each against its template). */
    public static List<Design> designs() {
        List<Design> all = new ArrayList<>(List.of(HALL, GREEN, CHURCH, GARDEN, POLICE, HOTEL, DINER, GARAGE));
        all.addAll(SHOPS); all.addAll(CIVIC); all.addAll(LANDMARKS); all.addAll(ROWS); all.addAll(FLATS); all.addAll(HOUSES);
        all.add(LAB); all.add(STORE);
        return all;
    }

    /** A rectangle of the town's own frame, both ends included. */
    public record Rect(int u0, int v0, int u1, int v1) {
        boolean meets(Rect o) { return u0 <= o.u1 && u1 >= o.u0 && v0 <= o.v1 && v1 >= o.v0; }
        int midU() { return (u0 + u1) >> 1; }
        int midV() { return (v0 + v1) >> 1; }
        Rect grown(int by) { return new Rect(u0 - by, v0 - by, u1 + by, v1 + by); }
        boolean holds(int u, int v) { return u >= u0 && u <= u1 && v >= v0 && v <= v1; }
        /** How far {@code u, v} is outside it (0 inside). */
        int away(int u, int v) { return Math.max(0, Math.max(Math.max(u0 - u, u - u1), Math.max(v0 - v, v - v1))); }
    }

    /** What a lot is for. A vacant one is level grass the town builds on later, unless it is {@code held} for something in the story. */
    public record Lot(Rect rect, int ground, @Nullable Design design, Rotation turn, @Nullable String held) {
        public Lot(Rect rect, int ground, @Nullable Design design, Rotation turn) { this(rect, ground, design, turn, null); }
    }

    /**
     * A street: main street and the lanes run its way ({@code east}, along u), side streets across it (along v). Its middle
     * line is at {@code line}, and {@code heights} is where people walk on the road at each block from {@code from} on, in
     * half blocks. All but main street open off another and run outward from it.
     */
    public static final class Street {
        final boolean main, east;
        final int line, from;
        final int[] heights;
        Street(boolean main, boolean east, int line, int from, int[] heights) { this.main = main; this.east = east; this.line = line; this.from = from; this.heights = heights; }
        public boolean main() { return main; }
        /** Whether it runs along u, as main street does. */
        public boolean east() { return east; }
        /** How far along it, and how far across from its middle line, the town's column {@code u, v} is. */
        int along(int u, int v) { return east ? u : v; }
        int across(int u, int v) { return (east ? v : u) - line; }
        /** Which way it runs from the street it opens off. */
        int way() { return from >= 0 ? 1 : -1; }
        /** Whether it opens off {@code s}. */
        boolean opensOff(Street s) {
            int edge = s.line + way() * (s.half() + WALK + 1);
            return !main && east != s.east && (way() > 0 ? from : to()) == edge && line >= s.from && line <= s.to();
        }
        public int line() { return line; }
        public int from() { return from; }
        public int to() { return from + heights.length - 1; }
        int half() { return main ? MAIN : SIDE; }
        /** The road's height at {@code s} along it, in half blocks (its nearest end's, past an end). */
        public int height(int s) { return heights[Mth.clamp(s - from, 0, heights.length - 1)]; }
        Rect rect() {
            int w = half() + WALK;
            return stretch(from, to(), w);
        }
        /** It from {@code a} to {@code b} along it, {@code w} either side of its middle line. */
        Rect stretch(int a, int b, int w) { return east ? new Rect(a, line - w, b, line + w) : new Rect(line - w, a, line + w, b); }
    }

    final BlockPos centre;
    final Rotation turn;
    /** The land it is planned on, and {@link #CUT} and {@link #UNEVEN} on it; unset once it is only read back. */
    private @Nullable Land land;
    private int cut, uneven;
    final List<Street> streets = new ArrayList<>();
    final List<Lot> lots = new ArrayList<>();
    /** Kept clear while the first lots are laid: where the lanes of a bigger town will open. */
    private final List<Rect> kept = new ArrayList<>();

    private TownPlan(BlockPos centre, Rotation turn) { this.centre = centre; this.turn = turn; }

    /** A plan of one building with its first block at {@code origin}, as drawn: for looking at a building by itself. */
    static TownPlan alone(Design d, BlockPos origin) {
        TownPlan p = new TownPlan(new BlockPos(origin.getX(), 0, origin.getZ()), Rotation.NONE);
        p.lots.add(new Lot(new Rect(0, 0, d.wide - 1, d.deep - 1), origin.getY(), d, Rotation.NONE));
        return p;
    }

    public List<Street> streets() { return List.copyOf(streets); }
    public List<Lot> lots() { return List.copyOf(lots); }
    public Rotation turn() { return turn; }

    /** An empty lot as the world has it: the box of its columns, and how a building drawn facing north turns to face its street. */
    public record Site(BoundingBox box, Rotation turn) {
        /** Where a building of {@code size} (as turned) starts: in the middle of its street side, a block back; null if the lot is too small. */
        public @Nullable BlockPos corner(Vec3i size) {
            boolean across = turn.rotate(Direction.NORTH).getAxis() == Direction.Axis.X;
            if (size.getX() + (across ? 1 : 0) > box.getXSpan() || size.getZ() + (across ? 0 : 1) > box.getZSpan()) return null;
            int x = box.minX() + (box.getXSpan() - size.getX()) / 2, z = box.minZ() + (box.getZSpan() - size.getZ()) / 2;
            return switch (turn.rotate(Direction.NORTH)) {
                case NORTH -> new BlockPos(x, box.minY(), box.minZ() + 1);
                case SOUTH -> new BlockPos(x, box.minY(), box.maxZ() - size.getZ());
                case WEST -> new BlockPos(box.minX() + 1, box.minY(), z);
                default -> new BlockPos(box.maxX() - size.getX(), box.minY(), z);
            };
        }
    }

    /** The lots laid out for the town to build on later, nearest its bell first (whether or not it has built there since). */
    public List<Site> vacant() {
        return lots.stream().filter(l -> l.design == null && l.held == null)
                .sorted(java.util.Comparator.comparingInt(l -> Math.abs(l.rect.midU()) + Math.abs(l.rect.midV() + 13)))
                .map(l -> new Site(box(l.rect, l.ground, l.ground), turn.getRotated(l.turn))).toList();
    }

    /** The lot kept for {@code held} ({@link #SITE}), or null in a town without one. */
    public @Nullable Site held(String held) {
        for (Lot l : lots) if (held.equals(l.held)) return new Site(box(l.rect, l.ground, l.ground), turn.getRotated(l.turn));
        return null;
    }

    /** The lot {@code d} stands on, or null if the town hasn't one. */
    @Nullable Lot lot(Design d) {
        for (Lot l : lots) if (l.design == d) return l;
        return null;
    }

    /**
     * Whether {@code along} on {@code s} is in front of the general store or the lot held past its door: nothing stands on the
     * sidewalk there and no car at the curb, for the story's people to stand in the street, and the bench to see the sky.
     */
    boolean stage(Street s, int along) {
        if (!s.main) return false;
        for (Lot l : lots) if ((l.held != null || l.design == STORE) && along >= l.rect.u0 - STEPS && along <= l.rect.u1 + STEPS) return true;
        return false;
    }
    /** Which side of main street that is, +1 or -1 (0 in a town without one). The way out of town runs the same way along it. */
    int stageSide() {
        for (Lot l : lots) if (l.held != null) return l.rect.midV() > 0 ? 1 : -1;
        return 0;
    }
    /**
     * Whether {@code along} on {@code s} is on the way out of town: main street from the held lot to its end, straight, which
     * everyone runs down together later. The whole width of its road is kept clear there.
     */
    boolean wayOut(Street s, int along) {
        int way = stageSide();
        if (way == 0 || !s.main) return false;
        for (Lot l : lots) if (l.held != null) return way > 0 ? along >= l.rect.u0 - STEPS : along <= l.rect.u1 + STEPS;
        return false;
    }

    /** Where the way out of town leaves it: the middle of the road at the last lamp, and which way is out. */
    public record Edge(BlockPos at, Direction out) {}
    public @Nullable Edge edge() {
        int way = stageSide();
        if (way == 0) return null;
        Street main = streets.getFirst();
        int along = way > 0 ? main.to() : main.from();
        return new Edge(at(along, 0).atY(Math.ceilDiv(main.height(along), 2)), turn.rotate(way > 0 ? Direction.EAST : Direction.WEST));
    }

    /** The posts of the two signs at the ends of main street, and the way each is read from. */
    public List<Welcome> welcomes() {
        Street main = streets.getFirst();
        List<Welcome> out = new ArrayList<>();
        for (int side : new int[] {1, -1}) {
            int along = side > 0 ? main.to() + 1 : main.from() - 1;   // past the last lot, where the road ends
            out.add(new Welcome(at(along, side * (MAIN + WALK)).atY(Math.ceilDiv(main.height(along), 2)),
                    turn.rotate(side > 0 ? Direction.EAST : Direction.WEST)));
        }
        return out;
    }

    /** A town sign, a board three wide between two posts: the ground cell under its middle, and the way it is read from. */
    public record Welcome(BlockPos foot, Direction facing) {
        /** Its three signs as they are read, left (0) to right (2). */
        public BlockPos sign(int i) { return foot.above(2).relative(facing).relative(facing.getClockWise(), 1 - i); }
    }

    /**
     * The ground each of those signs stands on and is read across, which no lot is ever laid over: a house on a side street
     * near a short main street's end once had one built through it.
     */
    private boolean signs(Rect r) {
        Street main = streets.getFirst();
        for (int side : new int[] {1, -1}) {
            int post = side > 0 ? main.to() + 1 : main.from() - 1, read = post + side * SIGN_READ, v = side * (MAIN + WALK);
            if (new Rect(Math.min(post, read), v - 2, Math.max(post, read), v + 2).meets(r)) return true;
        }
        return false;
    }

    /** The world column of {@code u, v}. */
    public BlockPos at(int u, int v) { return new BlockPos(u, 0, v).rotate(turn).offset(centre.getX(), 0, centre.getZ()); }

    /** The town's own column ({@code u} in x, {@code v} in z) for a world one. */
    public BlockPos in(int x, int z) {
        return new BlockPos(x - centre.getX(), 0, z - centre.getZ()).rotate(back(turn));
    }

    /** The world box over {@code r}, from {@code y0} to {@code y1}. */
    public BoundingBox box(Rect r, int y0, int y1) {
        BlockPos a = at(r.u0, r.v0), b = at(r.u1, r.v1);
        return BoundingBox.fromCorners(a.atY(y0), b.atY(y1));
    }

    /** How a building is turned from how it is drawn. */
    Rotation turn(Lot lot) { return turn.getRotated(lot.turn); }

    /** Where the first block of {@code lot}'s building, as drawn, stands: its template's origin. */
    BlockPos origin(Lot lot) {
        BlockPos far = new BlockPos(lot.design.wide - 1, 0, lot.design.deep - 1).rotate(turn(lot));
        BoundingBox b = box(lot.rect, lot.ground, lot.ground);
        return new BlockPos(b.minX() - Math.min(0, far.getX()), lot.ground, b.minZ() - Math.min(0, far.getZ()));
    }

    /** Where the world block {@code at} is on the drawing of {@code lot}'s building. */
    BlockPos drawn(Lot lot, BlockPos at) { return at.subtract(origin(lot)).rotate(back(turn(lot))); }

    static Rotation back(Rotation r) {
        return r == Rotation.CLOCKWISE_90 ? Rotation.COUNTERCLOCKWISE_90 : r == Rotation.COUNTERCLOCKWISE_90 ? Rotation.CLOCKWISE_90 : r;
    }

    /** The town bell's column, in the middle of the green. */
    public BlockPos bell() { return at(0, -(MAIN + WALK + 1) - 7); }

    // ------------------------------------------------------------------
    // Planning
    // ------------------------------------------------------------------

    /** A town in the middle of {@code land} round {@code x, z}, or null where the land doesn't suit one. */
    public static @Nullable TownPlan draw(int x, int z, Land land, RandomSource random) { return draw(x, z, land, 0, random); }

    /** As above, on land only known to within about {@code doubt} blocks: that much gentler than a town needs. */
    static @Nullable TownPlan draw(int x, int z, Land land, int doubt, RandomSource random) { return draw(x, z, land, doubt, random, false); }

    /** As above; a {@code story} town has everything in {@link #STORY}, or isn't one. */
    static @Nullable TownPlan draw(int x, int z, Land land, int doubt, RandomSource random, boolean story) {
        TownPlan p = new TownPlan(new BlockPos(x, 0, z), Rotation.getRandom(random));
        p.land = land;
        p.cut = CUT - doubt;
        p.uneven = UNEVEN - 2 * doubt;
        return p.lay(land, random, story) ? p : null;
    }

    /** Whether everything the story needs stands in it, with a lot left over to build on. */
    boolean complete() {
        for (Design d : STORY) if (lot(d) == null) return false;
        return held(SITE) != null && !vacant().isEmpty();
    }

    private int land(Land land, int u, int v) { BlockPos at = at(u, v); return land.at(at.getX(), at.getZ()); }

    private boolean lay(Land land, RandomSource random, boolean story) {
        // The middle: the hall, the green and the crossing in front of them need dry land without a cliff through it.
        List<Integer> middle = new ArrayList<>();
        for (int u = -24; u <= 24; u += 12)
            for (int v = -36; v <= 12; v += 12) {
                int h = land(land, u, v);
                if (h == Land.WATER) return false;
                middle.add(h);
            }
        middle.sort(null);
        // A cave's mouth or a lone crag is no cliff: the two highest and the two lowest places don't count.
        if (middle.get(middle.size() - 3) - middle.get(2) > uneven) return false;
        int start = middle.get(middle.size() / 2) * 2;

        Street main = main(land, start);
        if (main.to() < 48 || main.from() > -48) return false;
        streets.add(main);
        int west = -(33 + random.nextInt(9)), east = 33 + random.nextInt(9);
        for (int line : new int[] {west, east}) {
            // One arm in five is missing, so a town may be a T, an H or a row of combs; never both arms of one street.
            boolean north = random.nextInt(5) > 0, south = !north || random.nextInt(5) > 0;
            if (north) side(land, main, line, -1);
            if (south) side(land, main, line, 1);
        }
        if (streets.size() < 3) return false;
        for (Street arm : streets) if (!arm.main) { Rect mouth = laneMouth(arm); if (mouth != null) kept.add(mouth); }

        // The green and the hall, facing main street over it.
        int ground = ground(main.height(0));
        Rect green = front(0, GREEN), hall = new Rect(-HALL.wide / 2, green.v0 - HALL.deep, HALL.wide / 2, green.v0 - 1);
        lots.add(new Lot(green, ground, GREEN, Rotation.CLOCKWISE_180));
        lots.add(new Lot(hall, ground, HALL, Rotation.CLOCKWISE_180));
        List<Street> arms = new ArrayList<>(streets.subList(1, streets.size()));
        // The story's own places have the first choice of the ground.
        if (story && (!landmark(arms, LAB, random) || !storefront(main, west, east))) return false;

        List<Design> shops = shuffled(SHOPS, random), homes = new ArrayList<>();
        if (story) shops.sort(java.util.Comparator.comparing(d -> !STORY.contains(d)));
        // Main street between the crossings: shops wall to wall, the hotel and the police station facing the green.
        shops.add(random.nextInt(3), HOTEL);
        shops.add(random.nextInt(4), POLICE);
        row(main, 1, west + SIDE + WALK + 1, east - SIDE - WALK - 1, 0, new Deck(shops, null));
        // Beside the green, the trades left over; once every trade has its shop, flats and terraces.
        List<Design> rest = new ArrayList<>(ROWS);
        rest.add(FLATS.get(random.nextInt(FLATS.size())));
        row(main, -1, green.u1 + 2, east - SIDE - WALK - 1, 0, new Deck(shops, rest));
        row(main, -1, green.u0 - 2, west + SIDE + WALK + 1, 0, new Deck(shops, rest));
        // Past the crossings: any trade that found no room, the places people drive to, some of what a town is proud of, then
        // flats and rows of houses.
        List<Design> out = new ArrayList<>(List.of(DINER, GARAGE, CHURCH, GARDEN));
        out.addAll(shuffled(CIVIC, random).subList(0, CIVIC_EACH));
        out.addAll(shuffled(FLATS, random).subList(0, 2));
        out = shuffled(out, random);
        out.addAll(0, shops);
        if (story) out.sort(java.util.Comparator.comparing(d -> !STORY.contains(d)));
        for (int side : new int[] {1, -1}) {
            row(main, side, east + SIDE + WALK + 1, main.to(), 2, new Deck(out, outskirts(random)));
            row(main, side, west - SIDE - WALK - 1, main.from(), 2, new Deck(out, outskirts(random)));
        }
        // Side streets: a landmark closes one of them, the first lots inside the crossings stand empty for the town to
        // build on, and houses with yards line the rest.
        if (!story) landmark(arms, LANDMARKS.get(random.nextInt(LANDMARKS.size())), random);
        for (Street arm : arms) {
            int way = arm.way(), near = way > 0 ? arm.from() : arm.to(), far = way > 0 ? arm.to() : arm.from();
            int inner = arm.line() > 0 ? -1 : 1;
            homes.clear();
            homes.add(null);
            homes.addAll(shuffled(HOUSES, random).subList(0, 2));
            homes.add(null);
            row(arm, inner, near, far, 3, new Deck(homes, shuffled(HOUSES, random)));
            row(arm, -inner, near, far, 3, new Deck(shuffled(HOUSES, random), random.nextBoolean() ? shuffled(ROWS, random) : null));
        }
        return lots.stream().filter(l -> l.design != null).count() >= 14 && (!story || complete());
    }

    /**
     * The general store and, a few steps past its door, the lot held for the picture house, side by side on main street: out
     * past a crossing if the street is long enough, or else across from the green. As drawn the store's door is at its east
     * end, so the lot is always on that side of it.
     */
    private boolean storefront(Street main, int west, int east) {
        int out = SIDE + WALK + 1, wide = STORE.wide + STEPS + SITE_WIDE;
        int[][] runs = {{1, east + out, main.to()}, {-1, main.from(), west - out}, {1, west + out, east - out}};
        for (int step = 0; step <= 1; step++) for (int[] run : runs) {
            int side = run[0];
            if (!leads(main, side)) continue;
            for (int i = 0; run[1] + i + wide - 1 <= run[2]; i++) {
                // Nearest the middle first, whichever way that is.
                int u = side > 0 ? run[1] + i : run[2] - i;
                Lot store = lot(main, side, u, side, STORE), site = lot(main, side, u + side * (STORE.wide + STEPS), side, null);
                if (store == null || site == null || Math.abs(store.ground - site.ground) > step) continue;
                Rect r = site.rect;
                r = new Rect(side > 0 ? r.u0 : r.u1 - SITE_WIDE + 1, side > 0 ? r.v0 : r.v1 - SITE_DEEP + 1, side > 0 ? r.u0 + SITE_WIDE - 1 : r.u1, side > 0 ? r.v0 + SITE_DEEP - 1 : r.v1);
                if (!free(r) || !sits(r, site.ground)) continue;
                lots.add(store);
                lots.add(new Lot(r, site.ground, null, site.turn, SITE));
                int end = side > 0 ? main.to() : main.from();
                kept.add(new Rect(Math.min(end + side, end + side * LEADS), -MAIN - 1, Math.max(end + side, end + side * LEADS), MAIN + 1));
                return true;
            }
        }
        return false;
    }

    /** How far past the end of main street the land is looked at, for people to run out over. */
    private static final int LEADS = 40;
    /** Whether the land past the end of main street, {@code way} along it, can be crossed at a run: dry, and never steep. */
    private boolean leads(Street main, int way) {
        int end = way > 0 ? main.to() : main.from(), before = main.height(end) / 2;
        for (int i = NODE; i <= LEADS; i += NODE) {
            int h = land(land, end + way * i, 0);
            if (h == Land.WATER || Math.abs(h - before) > NODE / 2) return false;
            before = h;
        }
        return true;
    }

    /** What stands past the drive-in places: terraces, mostly. */
    private static List<Design> outskirts(RandomSource random) {
        List<Design> l = shuffled(ROWS, random);
        l.addAll(shuffled(HOUSES, random).subList(0, 2));
        return l;
    }

    private static <T> List<T> shuffled(List<T> from, RandomSource random) {
        List<T> l = new ArrayList<>(from);
        net.minecraft.Util.shuffle(l, random);
        return l;
    }

    /** What a row draws from: a first list each design of which is used once, then a second it goes round and round. */
    private static final class Deck {
        private final List<Design> once, again;
        private int next;
        Deck(List<Design> once, @Nullable List<Design> again) { this.once = once; this.again = again == null ? List.of() : again; }
        boolean empty() { return once.isEmpty() && again.isEmpty(); }
        int choices() { return once.size() + again.size(); }
        Design peek(int i) { return i < once.size() ? once.get(i) : again.get((next + i - once.size()) % again.size()); }
        void take(int i) { if (i < once.size()) once.remove(i); else next = (next + i - once.size() + 1) % again.size(); }
    }

    // ------------------------------------------------------------------
    // Streets
    // ------------------------------------------------------------------

    private Street main(Land land, int start) {
        List<Integer> right = run(land, true, 0, 0, start, 1, MAIN_FURTHEST), left = run(land, true, 0, 0, start, -1, MAIN_FURTHEST);
        return street(true, true, 0, 0, left, start, right);
    }

    /** One arm of a side street, from main street's sidewalk out. */
    private void side(Land land, Street main, int line, int way) {
        Street arm = off(land, main, line, way, SIDE_FURTHEST);
        if (arm != null && arm.heights.length >= 3 * NODE - MAIN - WALK) streets.add(arm);
    }

    /** A street opening off {@code s} at {@code line} along it, {@code way} across it, as far as the land and {@code furthest} let it, or null. */
    private @Nullable Street off(Land land, Street s, int line, int way, int furthest) {
        int start = s.height(line);
        List<Integer> nodes = run(land, !s.east, line, s.line, start, way, furthest);
        if (nodes.isEmpty()) return null;
        Street whole = way > 0 ? street(false, !s.east, line, s.line, List.of(), start, nodes) : street(false, !s.east, line, s.line, nodes, start, List.of());
        // Its first few blocks are the crossing itself.
        int skip = s.half() + WALK + 1, length = whole.heights.length - skip;
        int[] heights = new int[length];
        System.arraycopy(whole.heights, way > 0 ? skip : 0, heights, 0, length);
        return new Street(false, !s.east, line, way > 0 ? whole.from + skip : whole.from, heights);
    }

    /** Heights (in half blocks) every {@link #NODE} blocks out from {@code start} at {@code origin}, until the land won't have a street. */
    private List<Integer> run(Land land, boolean east, int line, int origin, int start, int way, int furthest) {
        List<Integer> out = new ArrayList<>();
        int h = start;
        for (int s = NODE; s <= furthest; s += NODE) {
            int a = origin + way * s, b = origin + way * (s + NODE);
            int here = east ? land(land, a, line) : land(land, line, a);
            int ahead = east ? land(land, b, line) : land(land, line, b);
            if (here == Land.WATER || ahead == Land.WATER) break;
            // Over one hole (a cave's mouth), a street runs on to the land past it.
            int on = Math.abs(here * 2 - h) > cut * 2 + 2 ? ahead : here;
            h = Mth.clamp(on + ahead, h - 2, h + 2);   // twice their mean: half blocks
            if (Math.abs(on * 2 - h) > cut * 2) break;
            out.add(h);
        }
        return out;
    }

    private static Street street(boolean main, boolean east, int line, int origin, List<Integer> left, int middle, List<Integer> right) {
        int from = -left.size() * NODE, to = right.size() * NODE;
        int[] heights = new int[to - from + 1];
        for (int s = from; s <= to; s++) {
            int k = Math.floorDiv(s, NODE), a = node(left, middle, right, k), b = node(left, middle, right, k + 1);
            heights[s - from] = Math.round(Mth.lerp((s - k * NODE) / (float) NODE, a, b));
        }
        return new Street(main, east, line, origin + from, heights);
    }

    private static int node(List<Integer> left, int middle, List<Integer> right, int k) {
        if (k == 0) return middle;
        List<Integer> side = k > 0 ? right : left;
        return side.isEmpty() ? middle : side.get(Math.min(Math.abs(k), side.size()) - 1);
    }

    // ------------------------------------------------------------------
    // Growing
    // ------------------------------------------------------------------

    /** Where along {@code arm} a lane may open off it, or 0 if it is too short for one. */
    private static int laneAt(Street arm) {
        int end = Math.max(Math.abs(arm.from), Math.abs(arm.to()));
        return arm.east || end < LANE_ARM ? 0 : arm.way() * Math.min(LANE_AT, end - SIDE - WALK - 1);
    }

    /** Where a lane would open off {@code arm}'s outer side and pass the lots along it, or null if the arm is too short for one. */
    private static @Nullable Rect laneMouth(Street arm) {
        int v = laneAt(arm);
        if (v == 0) return null;
        int out = arm.line > 0 ? 1 : -1, near = arm.line + out * (SIDE + WALK + 1), far = near + out * (LOT_DEEP + APART), w = SIDE + WALK + 1;
        return new Rect(Math.min(near, far), v - w, Math.max(near, far), v + w);
    }

    /**
     * This town with one more street: a lane off the outer side of one of its side streets, with empty lots along both its
     * sides, on {@code land} as it is now. Null where there is no side street left for one, or no open land.
     */
    @Nullable TownPlan grown(Land land) {
        for (Street arm : streets) {
            int line = laneAt(arm), out = arm.line > 0 ? 1 : -1;
            if (line == 0) continue;
            TownPlan p = load(save());
            p.land = land;
            p.cut = CUT;
            Street lane = p.off(land, arm, line, out, LANE_FURTHEST);
            if (lane == null) continue;
            // As far as the land is open: a player's house in the way ends it there.
            int skip = SIDE + WALK, clear = 0;
            while (clear < lane.heights.length) {
                int a = out > 0 ? lane.from + clear : lane.to() - clear, b = out > 0 ? Math.min(lane.to(), a + NODE - 1) : Math.max(lane.from, a - NODE + 1);
                Rect piece = lane.stretch(Math.min(a, b), Math.max(a, b), skip);
                if (!p.free(piece) || !land.open(box(piece, 0, 0))) break;
                clear += Math.abs(b - a) + 1;
            }
            if (clear < LANE_SHORTEST) continue;
            int[] heights = new int[clear];
            System.arraycopy(lane.heights, out > 0 ? 0 : lane.heights.length - clear, heights, 0, clear);
            lane = new Street(false, true, line, out > 0 ? lane.from : lane.to() - clear + 1, heights);
            p.streets.add(lane);
            int before = p.lots.size(), near = out > 0 ? lane.from : lane.to(), far = out > 0 ? lane.to() : lane.from;
            for (int side : new int[] {-1, 1}) p.row(lane, side, near, far, 3, new Deck(new ArrayList<>(java.util.Collections.nCopies(6, null)), null));
            if (p.lots.size() >= before + 2) return p;
        }
        return null;
    }

    /** How far the town's column {@code u, v} is from the nearest of its streets and lots. */
    int away(int u, int v) {
        int near = Integer.MAX_VALUE;
        for (Street s : streets) near = Math.min(near, s.rect().away(u, v));
        for (Lot l : lots) near = Math.min(near, l.rect.away(u, v));
        return near;
    }

    /** Whether the town's column {@code u, v} is on one of its streets, sidewalks included. */
    boolean paved(int u, int v) {
        for (Street s : streets) if (s.rect().holds(u, v)) return true;
        return false;
    }
    /** Whether the world column {@code x, z} is on one of its streets, sidewalks included. */
    public boolean onStreet(int x, int z) { BlockPos in = in(x, z); return paved(in.getX(), in.getZ()); }

    /** The ground block's height for a lot whose street is at {@code road} (half blocks): level with the sidewalk, or half a step up. */
    static int ground(int road) { return Math.ceilDiv(road + 1, 2) - 1; }

    // ------------------------------------------------------------------
    // Lots
    // ------------------------------------------------------------------

    /** The lot of {@code d} on main street's hall side, its middle at {@code u}. */
    private static Rect front(int u, Design d) {
        int v1 = -(MAIN + WALK + 1);
        return new Rect(u - d.wide / 2, v1 - d.deep + 1, u - d.wide / 2 + d.wide - 1, v1);
    }

    /**
     * Fills one side of {@code street} (+1 or -1 across it) with lots from {@code from} toward {@code to}, {@code gap} apart,
     * each the first of {@code deck}'s designs that fits what is left; a null design is a vacant lot.
     */
    private void row(Street street, int side, int from, int to, int gap, Deck deck) {
        int way = to >= from ? 1 : -1, s = from;
        while (!deck.empty() && (to - s) * way >= 6) {
            Lot lot = null;
            for (int i = 0; i < deck.choices() && lot == null; i++) {
                Design d = deck.peek(i);
                lot = lot(street, side, s, way, d);
                if (lot != null && (to - s) * way + 1 < (d == null ? LOT_WIDE : d.wide)) lot = null;
                if (lot != null) deck.take(i);
            }
            if (lot == null) { s += 2 * way; continue; }
            lots.add(lot);
            int wide = lot.design == null ? LOT_WIDE : lot.design.wide;
            // Terraced houses stand wall to wall.
            boolean terrace = lot.design != null && lot.design.id.contains("rowhouse");
            s += (wide + (terrace ? 0 : gap)) * way;
        }
    }

    private @Nullable Lot lot(Street street, int side, int s, int way, @Nullable Design d) {
        int wide = d == null ? LOT_WIDE : d.wide, deep = d == null ? LOT_DEEP : d.deep;
        int a = way > 0 ? s : s - wide + 1, b = a + wide - 1;
        int near = street.line + side * (street.half() + WALK + 1), far = near + side * (deep - 1);
        Rect r = street.east ? new Rect(a, Math.min(near, far), b, Math.max(near, far)) : new Rect(Math.min(near, far), a, Math.max(near, far), b);
        int ground = ground(street.height((a + b) >> 1));
        // As drawn a building's street is north of it.
        Rotation face = street.east ? side > 0 ? Rotation.NONE : Rotation.CLOCKWISE_180 : side > 0 ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90;
        Lot lot = new Lot(r, ground, d, face);
        return free(lot, street, side) && sits(r, ground) ? lot : null;
    }

    /** Whether nothing is laid out over {@code r}. */
    private boolean free(Rect r) {
        if (signs(r)) return false;
        for (Street s : streets) if (s.rect().meets(r)) return false;
        for (Rect k : kept) if (k.meets(r)) return false;
        for (Lot l : lots) if (l.rect.meets(r)) return false;
        return true;
    }
    /** Whether {@code lot} has room: those of its own row, on {@code side} of {@code street} (none if null), may stand wall to wall with it. */
    private boolean free(Lot lot, @Nullable Street street, int side) {
        for (Lot l : lots) {
            boolean row = street != null && l.turn == lot.turn && near(l.rect, street, side) == near(lot.rect, street, side);
            if (!row && l.rect.meets(lot.rect.grown(apart(lot.ground, l.ground)))) return false;
        }
        return free(lot.rect);
    }
    /** The edge of {@code r} that faces {@code street} from its {@code side}. */
    private static int near(Rect r, Street street, int side) { return street.east ? side > 0 ? r.v0 : r.v1 : side > 0 ? r.u0 : r.u1; }

    /** Whether the land under a lot is near enough to {@code ground} to be levelled without leaving a cliff, and dry. */
    private boolean sits(Rect r, int ground) {
        // A long lot (the lab's) is looked at more often along it.
        int deep = r.v1 - r.v0 + 1, rows = deep > 25 ? 5 : 3;
        for (int u : new int[] {r.u0, r.midU(), r.u1})
            for (int i = 0; i < rows; i++) {
                int v = rows == 3 ? new int[] {r.v0, r.midV(), r.v1}[i] : r.v0 + (deep - 1) * i / (rows - 1);
                int h = land(land, u, v);
                if (h == Land.WATER || Math.abs(h - 1 - ground) > cut) return false;
            }
        return land.open(box(r, 0, 0));
    }

    /** {@code d} at the far end of one of {@code arms}, looking back up it; false if there is room at none of them. */
    private boolean landmark(List<Street> arms, Design d, RandomSource random) {
        for (Street arm : shuffled(arms, random)) {
            int way = arm.way(), end = (way > 0 ? arm.to() : arm.from()) + way, u0 = arm.line - d.wide / 2;
            Rect r = way > 0 ? new Rect(u0, end, u0 + d.wide - 1, end + d.deep - 1) : new Rect(u0, end - d.deep + 1, u0 + d.wide - 1, end);
            int ground = ground(arm.height(end));
            Lot lot = new Lot(r, ground, d, way > 0 ? Rotation.NONE : Rotation.CLOCKWISE_180);
            if (!free(lot, null, 0) || !sits(r, ground)) continue;
            lots.add(lot);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Saved with the structure, until every chunk of it has been generated
    // ------------------------------------------------------------------

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("at", new int[] {centre.getX(), centre.getZ(), turn.ordinal()});
        ListTag ways = new ListTag(), plots = new ListTag();
        for (Street s : streets) {
            CompoundTag w = new CompoundTag();
            w.putIntArray("at", new int[] {s.main ? 1 : 0, s.line, s.from, s.east ? 1 : 0});
            w.putIntArray("heights", s.heights);
            ways.add(w);
        }
        for (Lot l : lots) {
            CompoundTag w = new CompoundTag();
            w.putIntArray("at", new int[] {l.rect.u0, l.rect.v0, l.rect.u1, l.rect.v1, l.ground, l.turn.ordinal()});
            if (l.design != null) w.putString("design", l.design.id);
            if (l.held != null) w.putString("held", l.held);
            plots.add(w);
        }
        t.put("streets", ways);
        t.put("lots", plots);
        return t;
    }

    static TownPlan load(CompoundTag t) {
        int[] at = t.getIntArray("at");
        TownPlan p = new TownPlan(new BlockPos(at[0], 0, at[1]), Rotation.values()[at[2]]);
        for (Tag raw : t.getList("streets", Tag.TAG_COMPOUND)) {
            CompoundTag w = (CompoundTag) raw;
            int[] a = w.getIntArray("at");
            p.streets.add(new Street(a[0] == 1, a.length > 3 ? a[3] == 1 : a[0] == 1, a[1], a[2], w.getIntArray("heights")));
        }
        for (Tag raw : t.getList("lots", Tag.TAG_COMPOUND)) {
            CompoundTag w = (CompoundTag) raw;
            int[] a = w.getIntArray("at");
            String id = w.getString("design");
            p.lots.add(new Lot(new Rect(a[0], a[1], a[2], a[3]), a[4],
                    designs().stream().filter(d -> d.id.equals(id)).findFirst().orElse(null), Rotation.values()[a[5]], w.contains("held") ? w.getString("held") : null));
        }
        return p;
    }
}
