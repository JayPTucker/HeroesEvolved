package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.gifted.GiftedMob;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.MobBolt;
import com.jayptucker.heroesevolved.gifted.MobMoves;
import com.jayptucker.heroesevolved.gifted.MobVibe;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * How Peter moves in a fight (December 20, 2026; the user: "he should have pretty good AI"): out of any marked hit first
 * ({@code combat/Telegraphs}), then to a hurt friend he means to mend, then round his foe at the range the power he
 * holds reaches from, on the far side from his leader so they come at it from two sides, a new spot every
 * {@link #LEG} so he never stands trading blows, and the other way round when he is stuck. Winding up, he stands, as a
 * player casting does. Also the two things others see of his copying: the faint thread to whoever's power he holds
 * ({@link #link}), and the players' own gesture for each blow ({@link #cast}).
 */
public final class PeterMoves {
    /** How far he looks for ground no marked hit covers. */
    static final double DODGE = 7;
    /** He picks his next spot round his foe this often (1.5 s). */
    static final int LEG = 30;
    /** He picks a new path at most this often. */
    static final int REPATH = 8;
    /** Moved less than this in {@link #STUCK} ticks while walking: he tries the other way round. */
    static final double STUCK_MOVE = .6;
    static final int STUCK = 40;
    /** His speeds: walking round a foe, getting into reach, getting out of a marked hit. */
    static final double CIRCLE = 1.0, CLOSE = 1.25, RUN = 1.5;
    /** He stands off his leader's line by this much round the foe (radians, about 100 degrees), stepping this much each leg. */
    static final double FLANK = 1.75, STEP = .45;
    /** The thread to whoever's power he holds is drawn again this often, while he fights or for {@link #LINK_AFTER} after taking it. */
    static final int LINK_EVERY = 10, LINK_AFTER = 200;
    /** A gesture lasts its windup and this release beat. */
    static final int RELEASE = 8;

    private final CompanionEntity peter;
    private @Nullable Vec3 spot, dodge, lastPos;
    /** The marked hit he got out of: he stays out (holds where he is) until it lands. */
    private Telegraphs.@Nullable Warning fled;
    private int legUntil, pathAt = -1000, lastPosAt = -1000, side = 1, legs;

    PeterMoves(CompanionEntity peter) { this.peter = peter; }

    /** One tick of his fight with {@code t}. */
    void fight(LivingEntity t) {
        GiftedMob g = GiftedMobs.of(peter);
        var nav = peter.getNavigation();
        int now = peter.tickCount;
        if (MobBolt.riding(peter)) return;
        if (dodging(t.position())) return;
        if (g != null && g.casting()) { nav.stop(); return; }
        if (tending()) return;
        unstick(now, nav.isInProgress());
        double[] band = band(g);
        double d = Math.sqrt(peter.distanceToSqr(t));
        boolean sight = peter.hasLineOfSight(t);
        boolean far = d > band[1] + 1.5 || !sight, near = d < band[0];
        if (far && travels(g) && (d > band[1] + TRAVELS || t.getY() - peter.getY() > 2.5 || !sight)
                && travel(g, flank(t, (band[0] + band[1]) / 2), MobBolt.beside(peter, t, Math.max(3, band[0] + .5)))) { spot = null; return; }
        if (spot == null || now >= legUntil || nav.isDone() || far && now - pathAt >= REPATH * 2) {
            legs++;
            double radius = near ? band[1] - .5 : (band[0] + band[1]) / 2;
            spot = flank(t, radius);
            legUntil = now + LEG;
            pathAt = now;
            if (spot == null || !nav.moveTo(spot.x, spot.y, spot.z, far || near ? CLOSE : CIRCLE)) {
                // Nowhere round it to stand (a wall, a ledge): straight at it, and the other way round next time.
                side = -side;
                nav.moveTo(t, CLOSE);
            }
        }
    }

    /**
     * Out of a marked hit, first, in a fight or out of one: to the nearest ground it doesn't cover (near {@code toward},
     * his foe, if he has one), at a run, letting a windup go for it; then he stays out until it lands, so following his
     * leader never walks him back in. True while he is getting out or waiting (he still casts from where he waits).
     */
    boolean dodging(@Nullable Vec3 toward) {
        if (MobBolt.riding(peter)) return true;
        var nav = peter.getNavigation();
        int now = peter.tickCount;
        Telegraphs.Warning over = Telegraphs.over(peter);
        if (over != null) fled = over;
        else if (fled != null && fled.lands() < peter.level().getGameTime()) fled = null;
        if (over == null) {
            dodge = null;
            return fled != null;
        }
        GiftedMob g = GiftedMobs.of(peter);
        if (g != null && g.casting()) g.breakOff();
        if (dodge == null || !Telegraphs.clear(peter.level(), dodge) || nav.isDone()) dodge = Telegraphs.refuge(peter, DODGE, toward);
        // Farther than he can run in time: as lightning, or through a door.
        if (dodge != null && dodge.distanceToSqr(peter.position()) > 9 && travels(g) && travel(g, over.lands() - peter.level().getGameTime() > MobBolt.APART + 4 ? dodge : null, null)) return true;
        if (dodge != null && (now - pathAt >= 4 || nav.isDone())) { pathAt = now; nav.moveTo(dodge.x, dodge.y, dodge.z, RUN); }
        spot = null;
        return true;
    }

    /** How far past the range he wants a foe has to be before he goes to it as his power goes, and how long before he does it again. */
    static final double TRAVELS = 5;
    static final int TRAVEL = 120;
    private int travelAt;

    /** Whether he could go anywhere that way now. */
    private boolean travels(@Nullable GiftedMob g) {
        return g != null && peter.tickCount >= travelAt && !g.casting() && !g.staggered() && !com.jayptucker.heroesevolved.dampener.Dampening.dampened(peter)
                && (ModAbilities.ELECTROKINESIS_ID.equals(g.power()) || ModAbilities.VIBE_ID.equals(g.power()));
    }

    /**
     * To the first of {@code spots} he can get to the way a player with the power he holds would: with Electrokinesis he turns into
     * lightning ({@link MobBolt}), with Vibe he goes in at one door and out at another ({@link MobVibe#step}). False if there is
     * no way to any of them.
     */
    private boolean travel(GiftedMob g, @Nullable Vec3... spots) {
        boolean bolt = ModAbilities.ELECTROKINESIS_ID.equals(g.power());
        for (Vec3 to : spots) {
            if (to == null || !Telegraphs.clear(peter.level(), to) || !(bolt ? MobBolt.go(g, to, BOLTED) : MobVibe.step(g, to))) continue;
            travelAt = peter.tickCount + TRAVEL;
            if (!bolt) gesture(peter, ArmPose.VIBE_STRIDE, 12);
            return true;
        }
        return false;
    }
    /** What going through a foe as lightning does to it. */
    static final float BOLTED = 4;

    /** Left behind: he catches his leader up the same way. */
    boolean keepsUp(LivingEntity lead) {
        GiftedMob g = GiftedMobs.of(peter);
        return MobBolt.riding(peter) || travels(g) && travel(g, MobBolt.beside(peter, lead, 2.5));
    }

    /**
     * A friend he means to mend ({@link PeterPick#mendee}) farther than his Blood Mend reaches: he goes to them, in a
     * fight or following his leader. True while he is on his way.
     */
    boolean tending() {
        LivingEntity hurt = PeterPick.mendee(peter);
        if (hurt == null || hurt == peter || hurt.distanceToSqr(peter) <= sq(PeterPick.MEND_REACH - 1)) return false;
        var nav = peter.getNavigation();
        if (peter.tickCount - pathAt >= REPATH || nav.isDone()) { pathAt = peter.tickCount; nav.moveTo(hurt, CLOSE); }
        spot = null;
        return true;
    }

    /** The range he wants from his foe for the power he holds: every blow he knows reaches from inside it. */
    static double[] band(@Nullable GiftedMob g) {
        double high = 10, low = 2;
        if (g != null)
            for (MobMoves.Move move : MobMoves.known(g.power(), g.gift().rarity(), g.unbound())) {
                if (PeterPick.SUPPORT.contains(move.id())) continue;
                high = Math.min(high, move.maxRange() - 1.5);
                low = Math.max(low, move.minRange() + .5);
            }
        high = Math.clamp(high, 3.5, 10);
        low = Math.clamp(low, 1.5, high - 1.5);
        return new double[]{low, high};
    }

    /**
     * A spot {@code radius} from {@code t} where he can stand and no marked hit lands: off his leader's line (so they
     * come at it from two sides), a step further round each leg; the other side, then where he is, if that won't do.
     */
    private @Nullable Vec3 flank(LivingEntity t, double radius) {
        Vec3 c = t.position();
        ServerPlayer lead = peter.leaderPlayer();
        double mine = Math.atan2(peter.getZ() - c.z, peter.getX() - c.x);
        double base = lead != null && lead.distanceToSqr(t) < 24 * 24
                ? Math.atan2(lead.getZ() - c.z, lead.getX() - c.x) + side * FLANK : mine + side * STEP * 2;
        double wobble = (legs % 2 == 0 ? 1 : -1) * STEP;
        for (double angle : new double[]{base + wobble, base - wobble, base - side * 2 * FLANK, mine + side * STEP}) {
            Vec3 at = Telegraphs.footing(peter, c.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius));
            if (at != null && Telegraphs.clear(peter.level(), at)) return at;
        }
        return null;
    }

    /** Stuck (walking but not getting anywhere): he tries the other way round. */
    private void unstick(int now, boolean walking) {
        if (now - lastPosAt < STUCK) return;
        if (walking && lastPos != null && peter.position().distanceToSqr(lastPos) < STUCK_MOVE * STUCK_MOVE) { side = -side; legUntil = 0; }
        lastPos = peter.position();
        lastPosAt = now;
    }

    /**
     * The faint thread from whoever's power he holds to him, a ring of the power's colour round their chest (Mimicry's
     * attunement at its lightest), while he fights or for {@link #LINK_AFTER} after taking it. Never to someone he
     * can't see as they are.
     */
    void link() {
        if (peter.tickCount % LINK_EVERY != 0 || !(peter.level() instanceof ServerLevel level)) return;
        if (!(peter.copiedFrom instanceof Player p) || !p.isAlive() || p.level() != level || p.distanceToSqr(peter) > PeterPick.NEAR * PeterPick.NEAR
                || PeterPick.unseen(p) || peter.isSleeping() || com.jayptucker.heroesevolved.gifted.GuardianDown.down(peter)) return;
        if (peter.getTarget() == null && peter.tickCount - peter.pickedAt > LINK_AFTER) return;
        GiftedMob g = GiftedMobs.of(peter);
        if (g == null) return;
        SetPiecePayload.send(level, Piece.MIMIC_ATTUNE, chest(p), chest(peter), MimicColors.index(g.power().getPath()), peter);
    }

    private static Vec3 chest(LivingEntity e) { return e.position().add(0, e.getBbHeight() * .62, 0); }

    /** He starts {@code move}: the players' own gesture for it, for its windup and a release beat. */
    public static void cast(CompanionEntity c, MobMoves.Move move, int windup) {
        c.lastMove = move.id();
        ArmPose pose = GESTURES.get(move.id());
        if (pose != null && c.level() instanceof ServerLevel)
            PacketDistributor.sendToPlayersTrackingEntity(c, new ArmPosePayload(c.getId(), pose, windup + RELEASE));
    }

    /** One more gesture in the middle of a move (the palm that closes the line, a body coming apart); nothing for anyone but Peter. */
    public static void gesture(net.minecraft.world.entity.Mob mob, ArmPose pose, int ticks) {
        if (mob instanceof CompanionEntity c && c.level() instanceof ServerLevel)
            PacketDistributor.sendToPlayersTrackingEntity(c, new ArmPosePayload(c.getId(), pose, ticks));
    }

    /** The gesture a player of that power makes for the nearest of their own moves, for each gifted move. */
    static final Map<String, ArmPose> GESTURES = Map.ofEntries(
            Map.entry("tk_throw", ArmPose.KINETIC_FLING), Map.entry("tk_pin", ArmPose.KINETIC_PIN), Map.entry("tk_storm", ArmPose.KINETIC_STORM),
            Map.entry("chain_lightning", ArmPose.ELECTRO_CAST), Map.entry("thunderstrike", ArmPose.ELECTRO_CALL), Map.entry("storm_surge", ArmPose.ELECTRO_COIL),
            Map.entry("ice_lance", ArmPose.CRYO_LANCE), Map.entry("cold_snap", ArmPose.CRYO_GROUND), Map.entry("blizzard", ArmPose.CRYO_WHITEOUT),
            Map.entry("fire_stream", ArmPose.FIRE_RELEASE), Map.entry("fire_bolt", ArmPose.FIRE_PALM), Map.entry("firestorm", ArmPose.FIRE_SUN),
            Map.entry("radiant_heat", ArmPose.RAD_PALMS), Map.entry("gamma_lance", ArmPose.RAD_POINT), Map.entry("meltdown_pulse", ArmPose.RAD_FLARE),
            Map.entry("ground_pound", ArmPose.QUAKE_PUNCH_DOWN), Map.entry("shockwave", ArmPose.QUAKE_PALM), Map.entry("fault_line", ArmPose.QUAKE_UPHEAVAL),
            Map.entry("blitz", ArmPose.SPEED_FLURRY), Map.entry("lightning_throw", ArmPose.SPEED_THROW), Map.entry("whirlwind", ArmPose.SPEED_FLURRY),
            Map.entry("time_fold", ArmPose.TIME_SNAP), Map.entry("slow_time", ArmPose.TIME_HALT), Map.entry("still_moment", ArmPose.TIME_STILL),
            Map.entry("scream", ArmPose.SONIC_SCREAM), Map.entry("sonic_burst", ArmPose.SONIC_CRY), Map.entry("crescendo", ArmPose.SONIC_HOWL),
            Map.entry("dive", ArmPose.FLIGHT_CAST), Map.entry("gale", ArmPose.FLIGHT_CLAP), Map.entry("skyburst", ArmPose.FLIGHT_COIL),
            Map.entry("dominate", ArmPose.TELE_COMMAND), Map.entry("mind_spike", ArmPose.TELE_NIGHTMARE), Map.entry("mind_crush", ArmPose.TELE_HIVE),
            Map.entry("vanish", ArmPose.OPTICAL_VEIL), Map.entry("force_push", ArmPose.FORCE_PUSH), Map.entry("force_bubble", ArmPose.FORCE_BUBBLE),
            Map.entry("rock_throw", ArmPose.EARTH_STRIKE), Map.entry("embed", ArmPose.EARTH_STOMP), Map.entry("pillar_ambush", ArmPose.EARTH_RAISE),
            Map.entry("assembled_crossfire", ArmPose.MATTER_CALL), Map.entry("matter_shield", ArmPose.MATTER_FORM), Map.entry("shard_storm", ArmPose.MATTER_RAISE),
            Map.entry("reckless_lunge", ArmPose.REGEN_TACKLE), Map.entry("blood_mend", ArmPose.REGEN_MEND), Map.entry("sever", ArmPose.REGEN_DRAW),
            Map.entry("water_whip", ArmPose.WATER_WHIP), Map.entry("drench", ArmPose.WATER_RAISE), Map.entry("geyser", ArmPose.WATER_HEAVE),
            Map.entry("red_bolt", ArmPose.AMP_ZAP), Map.entry("supercharge_side", ArmPose.AMP_PALM), Map.entry("red_storm", ArmPose.AMP_RAISE),
            Map.entry("vibe_blast", ArmPose.VIBE_BLAST), Map.entry("breach_step", ArmPose.VIBE_STRIDE), Map.entry("frequency_lock", ArmPose.VIBE_RIFT),
            Map.entry("beast_lunge", ArmPose.SHIFT_LUNGE), Map.entry("terrify", ArmPose.SHIFT_NIGHTMARE), Map.entry("apex_form", ArmPose.SHIFT_SLAM));

    private static double sq(double v) { return v * v; }
}
