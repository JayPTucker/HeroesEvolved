package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.intro.IntroBlast;
import com.jayptucker.heroesevolved.time.intro.VisionGeometry;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Sylar's second fight, in the frozen city of the way back ({@code docs/time-travel-plan.md}, "The fight as designed for
 * step 5"): every place and number the fight ({@link FrozenCityFight}), his moves ({@link FrozenCityMoves}) and the drawing
 * ({@code SylarArt}) share. The city is the Last Day's ({@code time/intro/city}): the avenue runs north and south at x 0 to 7,
 * the City Market stands east of it with Peter's breach in front of it, and Primatech Paper closes it at the south end.
 * North of the breach is Ted's blast, held still, whose dust burns anyone who walks in ({@code WayBackDust}), so the fight
 * runs the other way: from the breach down the avenue and over its roofs to Primatech's forecourt.
 */
public final class FrozenCityGeometry {
    private FrozenCityGeometry() {}

    // ------------------------------------------------------------------
    // His health and the rules of the fight (the bosses skill's defaults; SylarEntity's caps)
    // ------------------------------------------------------------------

    /** His health alone with one fighter at {@link #BASELINE_LEVEL}; {@code BossScaling.healthScale} sizes it to the party. */
    public static final double BASE_HEALTH = 600;
    /** The Power Level he is tuned for (a fighter's weight is 1 there). */
    public static final int BASELINE_LEVEL = 20;
    /** Plain weapons (a sword, an arrow, a bullet) do this share: the fight is built round powers. */
    public static final float PLAIN = 0.6F;
    /** Phase changes, as his Collection's: at two thirds and one third. */
    public static final float PHASE_TWO = SylarEntity.PHASE_TWO, PHASE_THREE = SylarEntity.PHASE_THREE;
    /** One hit left: his health stops falling here (the pin, step 6). A share of his maximum: one capped hit. */
    public static final float PIN = SylarEntity.HIT_CAP;
    /** One hit left: he stays down on one knee this long before the butterfly effect begins (time/wayback/WayBackButterfly). */
    public static final int BEATEN_TICKS = 40;
    /** Ticks of each window: a stagger (+25%), spent after a big move (+50%), a crash into a wall or under wreckage (+25%). */
    public static final int STAGGER_TICKS = 45, SPENT_TICKS = 40, CRASH_TICKS = 55;
    /** The share of his health a crash takes through the caps (the room's answer pays big). */
    public static final float CRASH_SHARE = 0.10F;
    /** A phase change: everyone thrown back, the smoke, the next place. Invulnerable this long. */
    public static final int TRANSITION_TICKS = 50;
    /** An Ability Dampener round switches his gifts off this long (his own telekinesis and the sword stay). */
    public static final int DAMPENED_TICKS = 100;
    /** Healing when nobody has hurt him for {@link SylarEntity#IDLE_TICKS} and no fighter is this near. */
    public static final double IDLE_FAR = 48;
    /** How hard he must be moving into a wall (blocks a tick, sideways) for it to be a crash. */
    public static final double CRASH_SPEED = 0.5;

    // ------------------------------------------------------------------
    // Locks: how much answering each one takes, as a share of his maximum health in weighted hits
    // ------------------------------------------------------------------

    /** The debris shell: he takes this share while it stands, it lasts this long, and breaking it takes this much. */
    public static final float SHELL_TAKES = 0.25F, SHELL_SHARE = 0.07F;
    public static final int SHELL_TICKS = 200, SHELL_PIECES = 6;
    public static final double SHELL_RADIUS = 1.9;
    /** The line to the holder: cutting it takes this much; it fails past this many blocks or with a wall between. */
    public static final float LINE_SHARE = 0.06F;
    public static final double LINE_REACH = 40;
    /** The rooftops: bringing him down takes this much; he stays up at most this long. */
    public static final float PERCH_SHARE = 0.07F;
    public static final int PERCH_TICKS = 160, PERCH_EVERY = 500;
    /** How high over the street the roofs he leaps to stand. */
    public static final int PERCH_LOW = 8, PERCH_HIGH = 40;
    /** The hanging wreckage: bringing a slab down on him takes this much, and he must be this near under it. */
    public static final float WRECK_SHARE = 0.05F;
    public static final double WRECK_UNDER = 3.5;

    // ------------------------------------------------------------------
    // Down on one knee, and lifting a friend
    // ------------------------------------------------------------------

    /** Ticks of holding use on a kneeling friend to lift them; they stand with this share of their health. */
    public static final int LIFT_TICKS = 60;
    public static final float LIFTED = 0.25F;
    /** How near a friend must stand to lift, and how long a gap in their holding use still counts as held. */
    public static final double LIFT_REACH = 2.5;
    public static final int LIFT_GAP = 6;
    /**
     * How long everyone who fights must stay down before the moment lets everyone go: time for a kneeling holder to get up
     * and lift someone (a holder lifting a friend counts as up).
     */
    public static final int ALL_DOWN_TICKS = 60;

    // ------------------------------------------------------------------
    // His moves (ticks and blocks); the windups are their marks' lengths
    // ------------------------------------------------------------------

    public static final int BLADE_WINDUP = 14, SMOKE_WINDUP = Piece.SYLAR_SMOKE.ticks,
            SMOKE_BLADE = 10, SHELL_WINDUP = 30, HURL_WINDUP = Piece.SYLAR_HURL_MARK.ticks, REEL_WINDUP = Piece.SYLAR_REEL_MARK.ticks,
            LATTICE_WINDUP = Piece.SYLAR_LATTICE_MARK.ticks, ICE_WINDUP = Piece.SYLAR_ICE_MARK.ticks,
            FAULT_WINDUP = Piece.SYLAR_FAULT_MARK.ticks, RING_WINDUP = Piece.SYLAR_RING_MARK.ticks,
            REACH_WINDUP = Piece.SYLAR_REACH_MARK.ticks, ROOF_WINDUP = 20, HAND_WINDUP = Piece.SYLAR_HAND_MARK.ticks,
            BLUR_WINDUP = Piece.SYLAR_BLUR_MARK.ticks, THROW_WINDUP = Piece.SYLAR_THROW_MARK.ticks,
            LIGHT_WINDUP = Piece.SYLAR_LIGHT_MARK.ticks;
    /** The Blade's wedge: how far out, and how wide (radians either side of his facing). */
    public static final double BLADE_REACH = 4.5, BLADE_HALF = Math.toRadians(50);
    /** How near counts as close, the edge of mid, and far (for which kind of move he picks). */
    public static final double CLOSE = 4.5, MID = 14, FAR = 22, HIGH = 3.5;
    /** Hurl's slab: where it lands and how wide. */
    public static final double HURL_RADIUS = 3;
    /** Arc Lattice's line through each fighter, and how wide it strikes. */
    public static final double LATTICE_LENGTH = 26, LATTICE_REACH = SylarGeometry.LATTICE_REACH;
    /** Icefall's ring at each fighter. */
    public static final double ICE_RADIUS = 2.5;
    /** Fault Line: its length toward a fighter, and how wide it heaves. */
    public static final double FAULT_LENGTH = 16, FAULT_REACH = SylarGeometry.FAULT_REACH;
    /** Resonance rolls out at the hall's speed to this far; jump it. */
    public static final double RING_MAX = 12;
    /** The Second Hand: the hall's sheet of fire, but half a turn round him, from {@link SylarGeometry#HAND_INNER} to here. */
    public static final double HAND_OUTER = 12, HAND_SWEEP = Math.PI;
    /** Blur: three dashes through fighters, each this long at most. */
    public static final double BLUR_LENGTH = 14;
    /**
     * Through the Wall (FrozenCityThrow): how far the one caught is thrown and how fast (blocks a tick; each wall takes some
     * of it), how slow is stopped, the longest it can take, how far he looks for a building to throw them into, how far
     * apart two walls are for the second to hurt, and how high over the hole the front of the building comes down.
     */
    public static final double THROW_LENGTH = 19, THROW_SPEED = 1.5, THROW_SLOWEST = 0.6, THROW_FINDS = 14, THROW_WALL_APART = 3.5;
    public static final int THROW_TICKS = 32, THROW_FRONT = 14;
    /** The gash it leaves in the building, from the road: half its width, and how far in (it is THROW_FRONT high). */
    public static final double THROW_GASH = 4.6, THROW_DEEP = 5.4;
    /** How near the lane's line (from where they stood when it was laid) someone is still caught. */
    public static final double THROW_WIDTH = 1.3;
    /** The Light at 6:14: how high he rises for it, and how far its rays reach. */
    public static final double LIGHT_RISE = 3.2, LIGHT_REACH = SylarGeometry.FLOOR_R;
    /** Black Smoke: how far behind someone he steps out. */
    public static final double SMOKE_BEHIND = 2.2;

    /** His blows, before armour (+15% a phase, then {@code BossScaling.blowScale}). 30% of each pierces armour. */
    public static final float BLADE = 10, HURL = 9, REEL = 4, LATTICE = 7, ICE = 7, FAULT = 8, RING = 6, HAND = 7,
            BLUR = 6, THROW = 5, THROWN_INTO_WALL = 7, THROWN_THROUGH = 3, LIGHT = 16, LIGHT_SHARE = 0.05F;
    /** The share of each blow that pierces armour. */
    public static final float PIERCE = 0.3F;

    /** The rest between moves, by phase: never the same length twice running, so nobody can count him. */
    public static int rest(int phase, net.minecraft.util.RandomSource random) {
        return phase == 1 ? 18 + random.nextInt(17) : phase == 2 ? 12 + random.nextInt(15) : 6 + random.nextInt(13);
    }

    // ------------------------------------------------------------------
    // The sword and his feet (FrozenCityBlade, FrozenCityFootwork)
    // ------------------------------------------------------------------

    /** Ticks he is open after a string, after one that ends on a heavy cut, and when he cuts it short with something else. */
    public static final int RECOVER = 22, RECOVER_HEAVY = 30, CHAINED = 9;
    /** Stolen Second: when its first waiting cut lands, how far apart the rest do, each one's length and half width, its blow. */
    public static final int SECOND_LANDS = 26, SECOND_APART = 5;
    public static final double SECOND_LENGTH = 12, SECOND_WIDTH = 0.9;
    public static final float SECOND_CUT = 11;
    /** How far he hops back, how far he leaps, how far off he starts to run, and how far off he likes to circle. */
    public static final double BACKSTEP_LENGTH = 5.5, LEAP_FAR = 15, RUNS = 11, KEEPS = 6.4;
    /** How often he may come at someone for eating or drinking near him. */
    public static final int GREED_EVERY = 120;

    // ------------------------------------------------------------------
    // His guard (FrozenCityStance)
    // ------------------------------------------------------------------

    /** Damage past the caps that breaks it, as a share of his maximum health; how much more each break, and at most. */
    public static final float STANCE_SHARE = 0.14F;
    public static final double STANCE_LEARNS = 1.15, STANCE_MOST = 1.6;
    /** It holds this long after the last blow, then comes back by this much of the whole a tick. */
    public static final int STANCE_KEEPS = 70;
    public static final float STANCE_BACK = 0.008F;
    /** How long he is down when it breaks, and how much harder everything lands. */
    public static final int BROKEN_TICKS = 70;
    public static final float BROKEN_BONUS = 1.5F;
    /** A shield raised no more than this many ticks before a cut lands turns it (a shield takes 5 to come up). */
    public static final int GUARD_WINDOW = com.jayptucker.heroesevolved.combat.duel.Duel.GUARD_WINDOW;
    /** What turning a cut, dodging through a blow, and breaking a gift off wear off his guard. */
    public static final float GUARD_WEARS = com.jayptucker.heroesevolved.combat.duel.Duel.GUARD_WEARS, DODGE_WEARS = com.jayptucker.heroesevolved.combat.duel.Duel.DODGE_WEARS, FLINCH_WEARS = 0.3F;
    /** A charged hit mid-gift: he flinches this long, and is braced against the next one for this long after. */
    public static final int FLINCH_TICKS = 26, STEADY_TICKS = 160;

    /** How much harder his blows land in {@code phase}. */
    public static float power(int phase) { return phase == 1 ? 1 : phase == 2 ? 1.15F : 1.3F; }

    // ------------------------------------------------------------------
    // The places
    // ------------------------------------------------------------------

    /** Where he stands at the stab: the film's place for him, on the road. */
    public static Vec3 stab() {
        Vec3 s = VisionGeometry.sylar();
        return new Vec3(s.x, CityGrid.STREET_Y, s.z);
    }

    /** The breach's street side, on the road. */
    public static Vec3 breach() {
        Vec3 e = VisionGeometry.finale().entry();
        return new Vec3(e.x, CityGrid.STREET_Y, e.z);
    }

    /**
     * The middle of each phase's ground: the crossroads south of the breach; the avenue between the walk-ups and the
     * pre-war blocks, under their roofs; the T in front of Primatech Paper, where the evening began.
     */
    public static Vec3 anchor(int phase) {
        return switch (phase) {
            case 1 -> new Vec3(4, CityGrid.STREET_Y, 68);
            case 2 -> new Vec3(4, CityGrid.STREET_Y, 84);
            default -> new Vec3(4, CityGrid.STREET_Y, 100);
        };
    }

    /**
     * Each phase's ground (x0, x1, z0, z1): he keeps to it, stepping back through smoke when dragged too far. All south of
     * the held blast's dust at its nearest (the grip's whole creep, and a margin), save the leash's few blocks past the
     * first one's north edge, where he stands at the stab; he steps out of the dust if he is ever in it.
     */
    public static double[] ground(int phase) {
        return switch (phase) {
            case 1 -> new double[] {-18, 40, 58, 84};
            case 2 -> new double[] {-24, 32, 72, 100};
            default -> new double[] {-36, 44, 92, 107};
        };
    }

    /** How far outside a ground he may be dragged before he steps back. */
    public static final double LEASH = 6;

    /** Whether {@code at} lies within {@code phase}'s ground, give or take {@code margin}. */
    public static boolean within(int phase, Vec3 at, double margin) {
        double[] g = ground(phase);
        return at.x >= g[0] - margin && at.x <= g[1] + margin && at.z >= g[2] - margin && at.z <= g[3] + margin;
    }

    /** The point of {@code phase}'s ground (two blocks in from its edge) nearest {@code toward}: where he presses toward someone off it. */
    public static Vec3 edgeToward(int phase, Vec3 toward) {
        double[] g = ground(phase);
        return new Vec3(Math.clamp(toward.x, g[0] + 2, g[1] - 2), CityGrid.STREET_Y, Math.clamp(toward.z, g[2] + 2, g[3] - 2));
    }

    /**
     * Where the hanging wreckage is in phases 1 and 3: slabs of the city hanging still over the street. None over where his
     * waking leaves him (time/wayback/WakeGeometry.stands), or the first good hit of the fight would bring it down on him.
     */
    public static Vec3[] wrecks(int phase) {
        int y = CityGrid.STREET_Y;
        return switch (phase) {
            case 1 -> new Vec3[] {new Vec3(3.5, y + 6.5, 77), new Vec3(16, y + 7, 67.5), new Vec3(-9, y + 6.5, 68)};
            case 3 -> new Vec3[] {new Vec3(4, y + 7, 99.5), new Vec3(-14, y + 6.5, 100), new Vec3(22, y + 7, 99)};
            default -> new Vec3[0];
        };
    }

    /** Ted's fireball, frozen over ground zero (the Fireball's Breath comes from here). */
    public static Vec3 fireball() { return IntroBlast.CENTER.add(0, 30, 0); }

    /**
     * Where everyone steps out of the smoke at a phase change: round the new place's middle, along its open ground (the
     * crossroads all round, the avenue up and down, the T across).
     */
    public static Vec3 ring(int phase, int index, int count) {
        double angle = Math.PI * 2 * index / Math.max(1, count) + 0.4;
        double across = phase == 2 ? 3 : 7, along = phase == 3 ? 3 : phase == 2 ? 9 : 7;
        return anchor(phase).add(Math.cos(angle) * across, 0, Math.sin(angle) * along);
    }

    /** How far {@code at} is from the line from {@code a} to {@code b}, across the ground. */
    public static double flatDistance(Vec3 at, Vec3 a, Vec3 b) {
        double abx = b.x - a.x, abz = b.z - a.z, len = abx * abx + abz * abz;
        double k = len < 1e-6 ? 0 : Math.clamp(((at.x - a.x) * abx + (at.z - a.z) * abz) / len, 0, 1);
        return Math.hypot(at.x - (a.x + abx * k), at.z - (a.z + abz * k));
    }

    /** The top of whatever stands under (x, z) near {@code y}: the first place a body can stand, looking down from above. */
    public static double stand(Level level, double x, double y, double z) {
        BlockPos base = BlockPos.containing(x, y, z);
        for (int dy = 3; dy >= -8; dy--) {
            BlockPos pos = base.above(dy);
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty() || shape.max(Direction.Axis.Y) > 1) continue;
            BlockPos up = pos.above(), up2 = pos.above(2);
            if (level.getBlockState(up).getCollisionShape(level, up).isEmpty() && level.getBlockState(up2).getCollisionShape(level, up2).isEmpty())
                return pos.getY() + shape.max(Direction.Axis.Y);
        }
        return y;
    }
}
