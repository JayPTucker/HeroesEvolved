package com.jayptucker.heroesevolved.time.intro;

import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The people on Odessa's streets ({@link CivilianEntity}: people, never villagers) in the vision's last half-minute and
 * on the Last Day. Some stand in twos and threes talking, and what they say is picked at random: mostly an ordinary
 * evening (dinner, the bus, the game), now and then a hint of the day (the heat from downtown, dogs barking at nothing,
 * the paper company's guards, a painter's burning street). Nobody knows the glowing man's name. Some walk round the
 * block; some look in shop windows. When the light starts they
 * stop and stare north; when the sirens start they run south down their street, shouting, and their
 * screams come from where they run. Speech hangs over a speaker's head for a few seconds; only the
 * people near a visitor talk, and never more than a couple of conversations at once.
 */
public final class VisionCrowd {
    enum Role { TALK, WALK, BROWSE }

    /**
     * When the crowd notices the light, when it runs, and when the dust takes it (scene ticks), how far south it runs,
     * and how far north the curious may walk toward the light.
     */
    public record Timing(int glow, int siren, int detonation, int runToZ, int stareFloorZ) {}

    /**
     * The Time vision's second act, at Ted's side: the light is already up when the visitors arrive, so everyone stares
     * from the start; they run (north, away from it) when Peter goes and the sirens start, and nothing takes them (the
     * stop comes first). {@link #run} and {@link #stop} move the times on as the beats happen.
     */
    static Timing vision() {
        return new Timing(0, NEVER, NEVER, TimeIntroService.CROWD_RUN_Z, TimeIntroService.CROWD_STARE_Z);
    }

    /** A beat that hasn't come yet. */
    static final int NEVER = Integer.MAX_VALUE;

    /** The sirens: everyone runs from {@code tick} on (the crowd's clock). */
    void run(int tick) { timing = new Timing(timing.glow(), tick, timing.detonation(), timing.runToZ(), timing.stareFloorZ()); }

    static final class Person {
        final CivilianEntity body;
        final Role role;
        final Vec3 spot;
        final int group;
        int leg;
        /** Knocked flat by the Last Day's wave until this tick of the crowd's clock (-1 standing). */
        int downUntil = -1;
        /** Gone down the stair: handed to whoever takes them below ({@link #shelter(Vec3, Vec3, java.util.function.Consumer)}). */
        boolean below;
        /** The block a walker goes round (block x, block z), or null for the plan's own loops. */
        int[] loop;
        /** Running: where they were when last seen making progress, and when (the crowd's clock), to tell they're stuck. */
        Vec3 progressAt;
        int progressTick = -1;
        /** Where they stood when the crowd was made (the vision runs everyone back to it). */
        final Vec3 start;
        Person(CivilianEntity body, Role role, Vec3 spot, int group) {
            this.body = body; this.role = role; this.spot = spot; this.group = group; this.start = body.position();
        }
    }

    private record Bubble(Display.TextDisplay display, CivilianEntity speaker, int until) {}
    private static final class Talk {
        final List<Person> people;
        final String[] lines;
        int index, nextAt;
        Talk(List<Person> people, String[] lines, int startAt) { this.people = people; this.lines = lines; this.nextAt = startAt; }
    }

    /**
     * Before the light, picked at random: mostly an ordinary evening, now and then a hint of what this day is. Nobody here
     * knows the glowing man's name. Original lines.
     */
    private static final String[][] TALK = {
            // An ordinary evening.
            {"Dinner at seven?", "If the bus ever comes."},
            {"You coming to the game Friday?", "Wouldn't miss it. Our kicker finally learned to kick."},
            {"I told him, one more late shift and I'm done.", "You said that last month.", "I meant it last month too."},
            {"Is the diner on Fifth still doing the two-for-one?", "Tuesdays only. Today's Tuesday, isn't it?"},
            {"My sister's flying in Sunday.", "The one who hates the heat?", "That's the one."},
            {"They finally fixed the light on Elm.", "Took them long enough."},
            {"Smell that? Somebody's grilling.", "Now I'm hungry. Thanks."},
            {"How's the new job?", "Same as the old job, but the coffee's worse."},
            {"Did you see the score last night?", "Don't. I'm still not over it."},
            {"I need a vacation.", "You need a nap.", "Both. I need both."},
            {"Are you still seeing that guy from the bank?", "Ugh. Don't ask.", "So that's a yes."},
            {"Ice cream after?", "If they're still open."},
            {"Mom wants us over for Thanksgiving.", "Again?", "Every year, and every year you say again."},
            {"I lost my keys twice today.", "Were they in your hand both times?", "...Maybe."},
            {"Nice evening.", "It really is."},
            {"Did you pay the electric?", "I thought you paid the electric."},
            {"We should take the long way home.", "We always take the long way home."},
            {"The kid wants a dog.", "Every kid wants a dog.", "This one's naming it already."},
            {"Movie tonight?", "Only if it's not another one about robots."},
            {"I swear this town gets smaller every year.", "Or you just know everybody now."},
            // A hint of the day.
            {"Warm for this late in the day.", "Feels like it's coming from downtown."},
            {"Dogs have been barking at nothing all afternoon.", "Not a bird anywhere, either. You notice that?"},
            {"Guards on every door at the paper company.", "For a paper company?"},
            {"They tested the sirens twice this week.", "And nobody's said why."},
            {"That painter on Fourth did the whole street on fire.", "He paints a lot of strange things.", "Not like this one."},
            {"My radio's been nothing but static since noon.", "Mine too. Thought it was just me."},
            {"A man asked me what time it was.", "And?", "He said, \"Not yet.\""},
            {"The watchmaker fixed my watch for free.", "That quiet one? He stares at people."},
            {"Bennet's girl walked out of that fire.", "Without a scratch, they say."},
            {"I had the strangest dream last night.", "The city on fire?", "...How did you know?"},
            {"Men in suits were asking questions at the diner.", "About what?", "Wouldn't say. Don't get involved."},
            {"The lights in our building keep flickering.", "Ours too. The super says it's the heat."},
            {"Did you feel that? Like a hum under the street.", "Probably the subway.", "We don't have a subway."},
            {"My watch stopped at a quarter past six.", "Mine's fine.", "For now."},
            {"There were police cars by the plaza.", "Probably nothing."}};
    /** When the light starts. Nobody knows who he is. */
    private static final String[] STARE = {"What is that, up the avenue?", "Is that a fire?", "There's a man in the street... glowing.",
            "Someone call 911!", "Why is it so bright?", "It's getting hot.", "Don't look straight at it.", "Is he okay? Somebody help him!",
            "Who is that?", "Get back, get back!", "My eyes... it's so bright."};
    /** When the sirens start. */
    private static final String[] SHOUT = {"RUN!", "Go south! Go!", "Get off the street!", "Where's my daughter?!",
            "The paper company has a basement!", "Don't look back!", "Keep running!", "Help us!"};

    final List<Person> people = new ArrayList<>();
    private final List<List<Person>> groups = new ArrayList<>();
    private final List<Bubble> bubbles = new ArrayList<>();
    private final List<Talk> talks = new ArrayList<>();
    private final Map<UUID, Integer> nextTalk = new HashMap<>();
    private final Set<Integer> spoken = new HashSet<>();
    private final Set<List<Person>> used = new HashSet<>();
    private int nextShout, script, now;
    /** Ticks between one conversation and the next near a visitor, the pause between lines, and between stares. */
    private int talkGap = 70, firstTalk = 80, linePause = 4, stareGap = 44;

    /** An ordinary evening's pace (the Last Day): conversations further apart, with a breath between lines. */
    public void calm() { talkGap = 260; firstTalk = 200; linePause = 30; stareGap = 100; }

    /** Where the crowd takes shelter when it runs (the Last Day: Primatech's doors, then the stair down), or null. */
    private Vec3 shelterDoor, shelterStair;

    /**
     * When the sirens start, people run for shelter instead of just away: down their street to the road along
     * {@code runToZ}, along it to {@code door}, in, and down the stair at {@code stair}, where they are gone from the street.
     */
    public void shelter(Vec3 door, Vec3 stair) { shelter(door, stair, null); }

    /** Who takes the runners at the head of the stair and leads them down ({@code null}: they are gone from the street). */
    private java.util.function.Consumer<CivilianEntity> below;

    /**
     * As {@link #shelter(Vec3, Vec3)}, but at the head of the stair each runner is handed to {@code below} (the Last Day's
     * shelter, which leads them down to the safe house) and the crowd lets go of them.
     */
    public void shelter(Vec3 door, Vec3 stair, java.util.function.Consumer<CivilianEntity> below) {
        shelterDoor = door; shelterStair = stair; this.below = below;
    }

    /** When the light really came (the Last Day's comes early once everyone has shopped): stare and run from then. */
    public void timing(Timing timing) { this.timing = timing; }

    /**
     * The Last Day's wave has reached everyone within {@code front} of ground zero: knocked off their feet and thrown down,
     * they lie there until {@code until} on the crowd's clock, then get up (and run, if the sirens have started).
     */
    public void knockDown(float front, int until) {
        for (Person p : people) {
            if (p.downUntil != -1 || !p.body.isAlive() || IntroBlast.distance(p.body.getX(), p.body.getZ()) > front) continue;
            p.downUntil = until;
            Vec3 away = p.body.position().subtract(IntroBlast.CENTER).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : away.normalize();
            p.body.stopWalking();
            p.body.setDeltaMovement(away.scale(0.7).add(0, 0.25, 0));
            p.body.setNoAi(true);
            p.body.setPose(net.minecraft.world.entity.Pose.SLEEPING);
            float yaw = (float) Math.toDegrees(Math.atan2(-away.x, away.z));
            p.body.setYRot(yaw); p.body.setYBodyRot(yaw);
        }
    }
    private Timing timing;
    private int shift;

    // ------------------------------------------------------------------
    // Who is where
    // ------------------------------------------------------------------

    /** Where groups stand: sidewalks around the arrival and the streets nearby (x, z). */
    private static final double[][] GROUPS = {
            {9.5, 76.5}, {-1.5, 82.5}, {9.5, 58.5}, {-1.5, 46.5}, {9.5, 36.5}, {20.5, 73.5},
            {-18.5, 73.5}, {-1.5, 20.5}, {9.5, 12.5}, {30.5, 41.5}, {-30.5, 62.5}, {40.5, 73.5}};
    /** Blocks whose sidewalks people walk round (block x, block z). */
    private static final int[][] LOOPS = {{4, 6}, {3, 6}, {4, 5}, {3, 5}, {5, 6}, {2, 6}, {4, 4}, {3, 4}};
    /** Shop windows people stop at (x, z, the way they face). */
    private static final double[][] WINDOWS = {{12.5, 87.5, 90}, {-5.5, 66.5, 270}, {12.5, 52.5, 90}, {-5.5, 40.5, 270}};

    /**
     * The vision's second act: the plan's own crowd moved {@link TimeIntroService#CROWD_SHIFT} blocks north, round where
     * the visitors arrive north of Ted, less anyone it would put within {@link #CLEAR_OF_TED} blocks of him or off the
     * city's north edge. {@code size} are made; a few more are asked for to make up those left out.
     */
    static VisionCrowd spawn(ServerLevel city, String tag, int size) {
        VisionCrowd crowd = spawn(city, tag, size + 12, vision(), TimeIntroService.CROWD_SHIFT);
        crowd.people.removeIf(p -> {
            boolean out = IntroBlast.distance(p.start.x, p.start.z) < CLEAR_OF_TED || p.start.z < CityGrid.MIN + 3
                    || p.start.x < CityGrid.MIN + 3 || p.start.x > CityGrid.MIN + CityGrid.WIDTH - 3;
            if (out) p.body.discard();
            return out;
        });
        while (crowd.people.size() > size) crowd.people.removeLast().body.discard();
        return crowd;
    }

    /** How close to Ted nobody is standing when the visitors come (anyone nearer has long since backed away). */
    static final double CLEAR_OF_TED = 15;

    /** Time stops: everyone holds where they are (the client draws them run back; the server only keeps them still). */
    public void freeze() {
        for (Person p : people) {
            if (!p.body.isAlive()) continue;
            p.body.stopWalking();
            p.body.stopLooking();
            p.body.setDeltaMovement(Vec3.ZERO);
            p.body.setNoAi(true);
        }
        bubbles.forEach(b -> b.display.discard());
        bubbles.clear();
        talks.clear();
    }

    /** It has all run back: everyone where they stood when the visitors came, still held. */
    public void rewound() {
        for (Person p : people) {
            if (!p.body.isAlive()) continue;
            p.body.setPose(net.minecraft.world.entity.Pose.STANDING);
            p.body.teleportTo(p.start.x, p.start.y, p.start.z);
            p.body.setDeltaMovement(Vec3.ZERO);
        }
    }

    /** Time comes back: everyone goes on with their evening. */
    public void thaw() {
        for (Person p : people) if (p.body.isAlive() && p.downUntil < 0) p.body.setNoAi(false);
    }

    /**
     * Puts {@code size} people on the streets, every place {@code shift} blocks further south than the plan's own (a
     * whole number of city blocks, so sidewalks stay sidewalks), living by {@code timing}.
     */
    public static VisionCrowd spawn(ServerLevel city, String tag, int size, Timing timing, int shift) {
        VisionCrowd crowd = new VisionCrowd();
        crowd.timing = timing;
        crowd.shift = shift;
        int made = 0;
        for (int g = 0; g < GROUPS.length && made < size; g++) {
            List<Person> group = new ArrayList<>();
            int members = 2 + g % 2;
            for (int i = 0; i < members && made < size; i++, made++) {
                double a = i * Math.PI * 2 / members + g;
                Vec3 at = new Vec3(GROUPS[g][0] + Math.cos(a) * 0.9, CityGrid.STREET_Y + 1, GROUPS[g][1] + shift + Math.sin(a) * 0.9);
                Person person = crowd.add(city, tag, made, at, Role.TALK, crowd.groups.size());
                if (person != null) group.add(person);
            }
            if (group.size() > 1) crowd.groups.add(group);
        }
        for (int w = 0; w < WINDOWS.length && made < size; w++, made++)
            crowd.add(city, tag, made, new Vec3(WINDOWS[w][0], CityGrid.STREET_Y + 1, WINDOWS[w][1] + shift), Role.BROWSE, -1);
        for (int k = 0; made < size; k++, made++) {
            int[] loop = LOOPS[k % LOOPS.length];
            Vec3 start = crowd.corner(loop, k);
            Person person = crowd.add(city, tag, made, start, Role.WALK, -1);
            if (person != null) person.leg = k % 4;
        }
        return crowd;
    }

    /**
     * The Last Day's whole city: the plan's own groups, window-shoppers and walkers near the avenue, then {@code extra}
     * more spread over every block the day can reach (blocks {@code bx0..bx1} by {@code bz0..bz1}), so the side streets
     * are lived in too: a pair talking halfway along each block's sidewalk, someone at a corner, someone walking round it.
     */
    public static VisionCrowd spawnCity(ServerLevel city, String tag, int size, int extra, Timing timing, int bx0, int bx1, int bz0, int bz1) {
        VisionCrowd crowd = spawn(city, tag, size, timing, 0);
        int made = crowd.people.size(), n = 0;
        List<int[]> blocks = new ArrayList<>();
        for (int bx = bx0; bx <= bx1; bx++) for (int bz = bz0; bz <= bz1; bz++) blocks.add(new int[] {bx, bz});
        // Spread out first: one thing per block, round and round, until there are enough.
        for (int round = 0; n < extra && round < 4; round++)
            for (int b = 0; b < blocks.size() && n < extra; b++) {
                int[] block = blocks.get(Math.floorMod(b * 7 + round * 3, blocks.size()));
                int ox = CityGrid.originX(block[0]), oz = CityGrid.originZ(block[1]);
                int kind = Math.floorMod(round + block[0] * 3 + block[1], 3);
                // Halfway along one of the block's four sidewalks, or at one of its corners.
                int side = Math.floorMod(round + block[0] + block[1] * 2, 4);
                double along = 20.5 + (CityGrid.hash(block[0], block[1], round) % 7 - 3);
                Vec3 at = switch (side) {
                    case 0 -> new Vec3(ox + 9.5, CityGrid.STREET_Y + 1, oz + along);
                    case 1 -> new Vec3(ox + 30.5, CityGrid.STREET_Y + 1, oz + along);
                    case 2 -> new Vec3(ox + along, CityGrid.STREET_Y + 1, oz + 9.5);
                    default -> new Vec3(ox + along, CityGrid.STREET_Y + 1, oz + 30.5);
                };
                if (kind == 0 && n + 2 <= extra) {
                    List<Person> group = new ArrayList<>();
                    for (int k = 0; k < 2; k++) {
                        Vec3 spot = standable(city, at.add(side < 2 ? 0 : k * 1.4 - .7, 0, side < 2 ? k * 1.4 - .7 : 0));
                        Person p = crowd.add(city, tag, made++, spot, Role.TALK, crowd.groups.size());
                        if (p != null) group.add(p);
                        n++;
                    }
                    if (group.size() > 1) crowd.groups.add(group);
                } else if (kind == 1) {
                    Person p = crowd.add(city, tag, made++, standable(city, at), Role.WALK, -1);
                    if (p != null) { p.loop = block; p.leg = side; }
                    n++;
                } else {
                    // Waiting at the corner for someone, for the lights, for nothing in particular.
                    Vec3 corner = new Vec3(ox + (side % 2 == 0 ? 9.5 : 30.5), CityGrid.STREET_Y + 1, oz + (side < 2 ? 9.5 : 30.5));
                    crowd.add(city, tag, made++, standable(city, corner), Role.BROWSE, -1);
                    n++;
                }
            }
        return crowd;
    }

    /** The nearest spot to {@code at} with a floor and room to stand, so nobody spawns inside a lamp post or a bench. */
    static Vec3 standable(ServerLevel city, Vec3 at) {
        for (int r = 0; r <= 2; r++)
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    BlockPos feet = BlockPos.containing(at.x + dx, at.y, at.z + dz);
                    if (city.getBlockState(feet).getCollisionShape(city, feet).isEmpty()
                            && city.getBlockState(feet.above()).getCollisionShape(city, feet.above()).isEmpty()
                            && !city.getBlockState(feet.below()).getCollisionShape(city, feet.below()).isEmpty())
                        return new Vec3(feet.getX() + .5, feet.getY(), feet.getZ() + .5);
                }
        return at;
    }

    /** The four corners of a block's sidewalk loop, one step in from the curb. */
    private Vec3 corner(int[] loop, int leg) {
        int ox = CityGrid.originX(loop[0]), oz = CityGrid.originZ(loop[1]) + shift;
        return switch (Math.floorMod(leg, 4)) {
            case 0 -> new Vec3(ox + 9.5, CityGrid.STREET_Y + 1, oz + 9.5);
            case 1 -> new Vec3(ox + 30.5, CityGrid.STREET_Y + 1, oz + 9.5);
            case 2 -> new Vec3(ox + 30.5, CityGrid.STREET_Y + 1, oz + 30.5);
            default -> new Vec3(ox + 9.5, CityGrid.STREET_Y + 1, oz + 30.5);
        };
    }

    private Person add(ServerLevel city, String tag, int i, Vec3 at, Role role, int group) {
        // Every look at random, so the same street never shows the same faces twice; now and then a kid.
        CivilianEntity civilian = CivilianEntity.create(city, city.random.nextInt(CivilianEntity.CROWD));
        if (civilian == null) return null;
        civilian.moveTo(at.x, at.y, at.z, city.random.nextFloat() * 360, 0);
        if (i % 11 == 6) civilian.child(true);
        civilian.addTag(tag);
        if (!city.addFreshEntity(civilian)) return null;
        Person person = new Person(civilian, role, at, group);
        people.add(person);
        return person;
    }

    // ------------------------------------------------------------------
    // The half-minute
    // ------------------------------------------------------------------

    public void tick(ServerLevel city, int ticks, List<ServerPlayer> visitors, String tag) {
        now = ticks;
        bubbles.removeIf(b -> {
            if (ticks < b.until && b.speaker.isAlive() && !b.display.isRemoved()) return false;
            b.display.discard();
            return true;
        });
        if (ticks >= timing.detonation()) { talks.clear(); return; }
        boolean stare = ticks >= timing.glow(), run = ticks >= timing.siren();
        for (Person p : people)
            if (p.downUntil >= 0 && ticks >= p.downUntil && p.body.isAlive()) {
                p.downUntil = -2;
                p.body.setNoAi(false);
                p.body.setPose(net.minecraft.world.entity.Pose.STANDING);
            }
        if (ticks % 5 == 0) {
            for (int i = 0; i < people.size(); i++) if (people.get(i).downUntil < 0) steer(people.get(i), i, ticks, stare, run);
            people.removeIf(p -> p.below);
        }
        if (!stare) converse(city, ticks, visitors, tag);
        else {
            talks.clear();
            if (ticks >= nextShout) {
                // Someone near a visitor says what everyone is thinking.
                Person who = near(visitors, 22);
                if (who != null) say(city, who.body, run ? SHOUT[city.random.nextInt(SHOUT.length)]
                        : STARE[city.random.nextInt(STARE.length)], run, 50, tag);
                nextShout = ticks + (run ? 26 : stareGap);
            }
        }
    }

    /**
     * One runner's way to shelter, a leg at a time (a villager can only plan about forty blocks ahead): down (or up) their
     * street to the road before the shelter, along it toward the door, through the door, and to the head of the stair,
     * where they go below: handed on to whoever leads them down, or gone from the street.
     */
    private void runForShelter(Person person, int i) {
        CivilianEntity body = person.body;
        body.stopLooking();
        double x = body.getX(), z = body.getZ();
        if (body.position().distanceToSqr(shelterStair) < 4) {
            if (below == null) body.discard();
            else { person.below = true; below.accept(body); }
            return;
        }
        BlockPos target;
        boolean atRoad = Math.abs(z - timing.runToZ()) <= 3;
        // At the door and on the way to the stair they queue, slowly: never taken for stuck there.
        boolean door = z > shelterDoor.z - 1.5 && Math.abs(x - shelterDoor.x) < 10 || atRoad && Math.abs(x - shelterDoor.x) < 3;
        if (z > shelterDoor.z - 1.5 && Math.abs(x - shelterDoor.x) < 10) target = BlockPos.containing(shelterStair);
        else if (atRoad && Math.abs(x - shelterDoor.x) < 3) target = BlockPos.containing(shelterDoor.x, CityGrid.STREET_Y + 1, shelterDoor.z + 1);
        else if (atRoad) {
            double step = Math.clamp(shelterDoor.x - x, -36, 36);
            target = BlockPos.containing(x + step, CityGrid.STREET_Y, timing.runToZ() + Math.sin(i * 1.3));
        } else {
            // Down the middle of the nearest road, not along the sidewalk: a sidewalk is lined with planters and steps,
            // and a target beside one (or inside a building's front) left runners pressed into a nook behind a planter.
            double toward = Math.clamp(timing.runToZ() - z, -40, 40);
            double lane = lane(x, i);
            if (Math.abs(x - lane) > 3) toward = Math.clamp(toward, -6, 6);
            target = BlockPos.containing(lane, CityGrid.STREET_Y, z + toward);
        }
        if (door) person.progressAt = null;
        else if (unstick(person, i)) return;
        body.walk(target, 0.95F, 1);
    }

    /** The middle of the north-south road nearest {@code x}, spread a little by {@code i} so runners don't queue. */
    static double lane(double x, int i) {
        int bx = CityGrid.bx((int) Math.floor(x));
        double west = CityGrid.originX(bx) + CityGrid.ROAD / 2.0, east = CityGrid.originX(bx + 1) + CityGrid.ROAD / 2.0;
        return (Math.abs(x - west) <= Math.abs(x - east) ? west : east) + Math.sin(i * 1.7) * 2;
    }

    /** Ticks a runner may go without moving a block and a half before they're stuck, and the way out after that. */
    static final int STUCK = 40, STUCK_HOP = 100;

    /**
     * Whether a runner who has stopped getting anywhere is being freed (true: leave them be this step). Pressed into a
     * nook (thrown there by the wave, or walked into one), they go sideways to the nearest road's middle first; still
     * there after {@link #STUCK_HOP} ticks, they're put on the road beside them, nobody's run ends behind a planter.
     */
    private boolean unstick(Person person, int i) {
        CivilianEntity body = person.body;
        if (person.progressAt == null || body.position().distanceToSqr(person.progressAt) > 1.5 * 1.5) {
            person.progressAt = body.position();
            person.progressTick = now;
            return false;
        }
        int stuck = now - person.progressTick;
        if (stuck < STUCK) return false;
        double lane = lane(body.getX(), i);
        if (stuck >= STUCK_HOP) {
            ServerLevel level = (ServerLevel) body.level();
            BlockPos road = BlockPos.containing(lane, CityGrid.STREET_Y, body.getZ());
            if (level.hasChunkAt(road) && level.getBlockState(road).isAir() && level.getBlockState(road.above()).isAir()) {
                body.stopWalking();
                body.teleportTo(lane, road.getY(), body.getZ());
            }
            person.progressAt = null;
            return false;
        }
        body.walk(BlockPos.containing(lane, CityGrid.STREET_Y, body.getZ()), 0.95F, 1);
        return true;
    }

    private void steer(Person person, int i, int ticks, boolean stare, boolean run) {
        CivilianEntity body = person.body;
        if (!body.isAlive()) return;
        if (run && shelterDoor != null) {
            runForShelter(person, i);
            return;
        }
        boolean north = timing.runToZ() < IntroBlast.CENTER.z;
        if (run) {
            // Away from the light, down the middle of whichever street they are on.
            double x = lane(body.getX(), i), z = north ? Math.max(timing.runToZ(), body.getZ() - 45) : Math.min(timing.runToZ(), body.getZ() + 45);
            if (unstick(person, i)) { body.stopLooking(); return; }
            body.walk(BlockPos.containing(x, CityGrid.STREET_Y, z), 0.95F, 2);
            body.stopLooking();
            return;
        }
        if (stare) {
            // Everyone stops to look; a few walk a little way toward it.
            BlockPos light = BlockPos.containing(IntroBlast.CENTER.x, IntroBlast.CENTER.y + 18, IntroBlast.CENTER.z);
            body.look(Vec3.atCenterOf(light));
            double toward = north ? Math.min(timing.stareFloorZ(), body.getZ() + 10) : Math.max(timing.stareFloorZ(), body.getZ() - 10);
            if (i % 4 == 0) body.walk(BlockPos.containing(body.getX(), CityGrid.STREET_Y, toward), 0.4F, 2);
            else body.stopWalking();
            return;
        }
        switch (person.role) {
            case TALK -> {
                if (body.position().distanceToSqr(person.spot) > 2.5) body.walk(person.spot, 0.45F, 0);
                else body.stopWalking();
                // Face the others in the group.
                Person other = partner(person);
                if (other != null) body.look(other.body);
            }
            case BROWSE -> {
                if (body.position().distanceToSqr(person.spot) > 2.5) body.walk(person.spot, 0.4F, 0);
                else {
                    body.stopWalking();
                    double yaw = Math.toRadians(WINDOWS[i % WINDOWS.length][2]);
                    body.look(new Vec3(body.getX() - Math.sin(yaw) * 3, body.getEyeY(), body.getZ() + Math.cos(yaw) * 3));
                }
            }
            case WALK -> {
                int[] loop = person.loop != null ? person.loop : LOOPS[i % LOOPS.length];
                Vec3 target = corner(loop, person.leg);
                if (body.position().distanceToSqr(target) < 3) { person.leg = (person.leg + 1) % 4; target = corner(loop, person.leg); }
                body.walk(target, 0.5F, 1);
            }
        }
    }

    private Person partner(Person person) {
        if (person.group < 0 || person.group >= groups.size()) return null;
        for (Person other : groups.get(person.group)) if (other != person && other.body.isAlive()) return other;
        return null;
    }

    /** Starts conversations near visitors, and plays the ones running. */
    private void converse(ServerLevel city, int ticks, List<ServerPlayer> visitors, String tag) {
        for (ServerPlayer visitor : visitors) {
            int next = nextTalk.getOrDefault(visitor.getUUID(), firstTalk);
            if (ticks < next || talks.size() >= 2) continue;
            List<Person> group = null;
            double best = 24 * 24;
            for (List<Person> g : groups) {
                if (used.contains(g) || g.isEmpty() || !g.getFirst().body.isAlive()) continue;
                double d = g.getFirst().body.distanceToSqr(visitor);
                if (d < best) { best = d; group = g; }
            }
            if (group == null) { nextTalk.put(visitor.getUUID(), ticks + 40); continue; }
            // A conversation nobody near has heard yet, at random.
            if (spoken.size() >= TALK.length) spoken.clear();
            int pick = city.random.nextInt(TALK.length);
            while (spoken.contains(pick)) pick = (pick + 1) % TALK.length;
            spoken.add(pick);
            script = pick + 1;
            used.add(group);
            talks.add(new Talk(group, TALK[pick], ticks));
            nextTalk.put(visitor.getUUID(), ticks + talkGap);
        }
        talks.removeIf(talk -> {
            if (ticks < talk.nextAt) return false;
            if (talk.index >= talk.lines.length) return true;
            Person speaker = talk.people.get(talk.index % talk.people.size());
            String line = talk.lines[talk.index++];
            int hold = 46 + line.length();
            if (speaker.body.isAlive()) say(city, speaker.body, line, false, hold, tag);
            talk.nextAt = ticks + hold + linePause;
            return false;
        });
    }

    /** Someone alive within {@code reach} of any visitor, at random. */
    private Person near(List<ServerPlayer> visitors, double reach) {
        List<Person> close = new ArrayList<>();
        for (Person p : people) {
            if (!p.body.isAlive()) continue;
            for (ServerPlayer v : visitors) if (p.body.distanceToSqr(v) < reach * reach) { close.add(p); break; }
        }
        return close.isEmpty() ? null : close.get(CityGrid.hash(close.size(), nextShout, script) % close.size());
    }

    // ------------------------------------------------------------------
    // Speech
    // ------------------------------------------------------------------

    /** Words over someone's head for a few seconds, riding with them as they move. */
    private void say(ServerLevel city, CivilianEntity speaker, String text, boolean shout, int ticks, String tag) {
        for (Bubble b : bubbles) if (b.speaker == speaker) { b.display.discard(); }
        bubbles.removeIf(b -> b.speaker == speaker);
        Display.TextDisplay display = com.jayptucker.heroesevolved.effects.SpeechBubble.show(city, speaker, text, shout, tag);
        if (display == null) return;
        bubbles.add(new Bubble(display, speaker, now + ticks));
    }

    /** People the dust has reached are gone, and so are their words. */
    public void engulf(float front) {
        people.removeIf(p -> {
            if (p.body.isAlive() && IntroBlast.distance(p.body.getX(), p.body.getZ()) > front) return false;
            p.body.ejectPassengers();
            p.body.discard();
            return true;
        });
        bubbles.removeIf(b -> {
            if (b.speaker.isAlive()) return false;
            b.display.discard();
            return true;
        });
    }

    public void discard() {
        bubbles.forEach(b -> b.display.discard());
        bubbles.clear();
        people.forEach(p -> { p.body.ejectPassengers(); p.body.discard(); });
        people.clear();
    }
}
