package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Line;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Who;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Peter and Claire in Sylar's death, on the server (docs/the-living-seal.md; the lines, places and beats are
 * {@link ReckoningGeometry}'s): whichever of them came to the End with the party faces him between the last cut and his
 * last words, then the hole takes them before it takes any player. While it plays each is a story actor and the
 * companion's own body is gone from the world; once the hole has them they are gone from the old world with everyone
 * else ({@code PeterData.crossed}, {@code ClaireData.crossed}). If the scene is cut off before that (the fight called
 * off, the server stopped), they are back at home a few seconds later, as after a death.
 *
 * <p>{@link LastCut} drives it from his last hit until the hole opens; {@link BlackHole} from then on, because the
 * fight's own clock is over before the hole is done with them.</p>
 */
public final class Reckoning {
    public static final String TAG = "heroesevolved_reckoning";
    private static @Nullable Reckoning current;

    final ServerLevel level;
    final SylarEntity sylar;
    final Cast cast;
    /** Where he kneels, the way to the one he cracked on, and the side of him they stand on (flat). */
    final Vec3 ground, facing, to;
    /** Where the hole catches them, and its heart. */
    final Vec3 hold, core;
    /** Where his wave throws each of them down, on their backs. */
    private final Map<Who, Vec3> lands = new EnumMap<>(Who.class);
    private final Map<Who, StoryActorEntity> actors = new EnumMap<>(Who.class);
    private final Set<Who> gone = EnumSet.noneOf(Who.class);
    /** Where his head is turned, in degrees. */
    private float head;
    /** Only stand-ins, for the console's showing (DeathRehearsal): the real two are wherever they are, and nothing happens to them. */
    private boolean show;

    private Reckoning(ServerLevel level, SylarEntity sylar, Cast cast, Vec3 ground, Vec3 facing, Vec3 to, Vec3 hold, Vec3 core) {
        this.level = level;
        this.sylar = sylar;
        this.cast = cast;
        this.ground = ground;
        this.facing = facing;
        this.to = to;
        this.hold = hold;
        this.core = core;
        this.head = LastCutGeometry.yaw(facing);
        for (Who who : new Who[]{Who.PETER, Who.CLAIRE}) if (has(who)) lands.put(who, lands(level, cast, who, ground, facing, to));
    }

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    /** The scene playing now, or null: with neither of them in the End there is none. */
    static @Nullable Reckoning current() { return current; }

    /** Whether {@code role} is in his death's scene now, as an actor (their own body is out of the world meanwhile). */
    public static boolean holds(CompanionEntity.Role role) {
        Who who = role == CompanionEntity.Role.PETER ? Who.PETER : Who.CLAIRE;
        return current != null && !current.show && current.has(who) && !current.gone.contains(who);
    }

    /** Whether the scene now is only the console's showing of it. */
    static boolean shown() { return current != null && current.show; }

    /** Where it caught whoever of them is here, or null with neither. */
    public static @Nullable Vec3 holding() { return current == null ? null : current.hold; }

    /** Which of them the hole has with it now. */
    static Cast casting() { return current == null ? Cast.NONE : current.cast; }

    /** How long the hole deals with the two of them before it turns on the players: 0 with neither there. */
    public static int pairing() { return current == null ? 0 : ReckoningGeometry.pair(current.cast); }

    private boolean has(Who who) { return who == Who.PETER ? cast.peter() : who == Who.CLAIRE && cast.claire(); }

    /** What the film needs to know of them. */
    LastCutPayload.Company company() { return new LastCutPayload.Company(cast, id(Who.PETER), id(Who.CLAIRE), to, hold,
            lands.getOrDefault(Who.PETER, ground), lands.getOrDefault(Who.CLAIRE, ground)); }

    private int id(Who who) { return actors.get(who) == null ? -1 : actors.get(who).getId(); }

    /** For tests and the console: the stand-in for {@code who}, or null. */
    @Nullable StoryActorEntity actor(Who who) { return actors.get(who); }

    // ------------------------------------------------------------------
    // Beginning it, and cutting it off
    // ------------------------------------------------------------------

    /**
     * His last hit has landed: whichever of the two is in the End with the party steps into the scene. Null (and
     * nothing changes) with neither.
     */
    static @Nullable Reckoning begin(ServerLevel level, SylarEntity sylar, Vec3 ground, Vec3 facing, double floor, boolean show) {
        abort();
        MinecraftServer server = level.getServer();
        CompanionEntity peter = show ? null : here(level, PeterHome.find(server)), claire = show ? null : here(level, ClaireHome.find(server));
        Cast cast = show ? Cast.BOTH : Cast.of(peter != null, claire != null);
        if (cast == Cast.NONE) return null;
        Vec3 to = side(level, cast, ground, facing), core = HoleGeometry.spot(ground, floor);
        Reckoning r = new Reckoning(level, sylar, cast, ground, facing, to, hold(level, cast, ground, facing, to, core), core);
        r.show = show;
        current = r;
        if (show) {
            r.enter(Who.PETER, StoryActorEntity.Role.PETER_MENDING);
            r.enter(Who.CLAIRE, StoryActorEntity.Role.CLAIRE_REFUGE);
        }
        // Their own bodies go while the actors play them (never both at once: one Peter, one Claire), in what each has on.
        if (peter != null) { r.enter(Who.PETER, peter.changed() ? StoryActorEntity.Role.PETER_MENDING : StoryActorEntity.Role.PETER_BANDAGED); PeterHome.inScene(peter); }
        if (claire != null) { r.enter(Who.CLAIRE, claire.changed() ? StoryActorEntity.Role.CLAIRE_REFUGE : StoryActorEntity.Role.CLAIRE); ClaireHome.inScene(claire); }
        HeroesEvolved.LOGGER.info("Sylar's death: {} came to the End; {} ticks to face him, {} before the hole takes the players",
                cast, ReckoningGeometry.talk(cast), ReckoningGeometry.pair(cast));
        return r;
    }

    /** In the End with the party: near the arena, or following someone there from anywhere in it. */
    private static @Nullable CompanionEntity here(ServerLevel level, @Nullable CompanionEntity c) {
        return c != null && c.level() == level && c.isAlive() && (c.order() == CompanionEntity.Order.FOLLOW
                || com.jayptucker.heroesevolved.story.companion.EndArrival.atFight(level, c)) ? c : null;
    }

    private void enter(Who who, StoryActorEntity.Role role) {
        Vec3 at = rest(level, ReckoningGeometry.watch(cast, who, ground, facing, to));
        StoryActorEntity actor = StoryActorEntity.spawn(level, role, at, LastCutGeometry.yaw(LastCutGeometry.facing(at, ground, facing)), TAG);
        if (actor != null) actors.put(who, actor);
    }

    /** Cut off before the hole had them (called off, reset, a new fight): the actors go, and the two are back at home shortly. */
    public static void abort() {
        Reckoning r = current;
        if (r == null) return;
        for (StoryActorEntity actor : r.actors.values()) actor.discard();
        current = null;
        if (r.show) return;
        MinecraftServer server = r.level.getServer();
        if (r.cast.peter() && !r.gone.contains(Who.PETER)) PeterHome.lost(server);
        if (r.cast.claire() && !r.gone.contains(Who.CLAIRE)) ClaireHome.lost(server);
    }

    /** The server is another's now: nothing of the last one's scene is left (their data already sends them home). */
    public static void forget() { current = null; }

    // ------------------------------------------------------------------
    // Where they stand
    // ------------------------------------------------------------------

    /**
     * The side of him they stand on: his left as he faces the stabber or his right, turned a little either way, whichever
     * is most nearly level with him. (A mark a block down, over an edge the lens can't see, drew Peter buried to the waist.)
     */
    private static Vec3 side(ServerLevel level, Cast cast, Vec3 ground, Vec3 facing) {
        Vec3 left = new Vec3(0, 1, 0).cross(facing).normalize(), best = left;
        double least = Double.MAX_VALUE;
        for (int turn : new int[]{0, 15, -15, 30, -30, 45, -45}) for (Vec3 way : new Vec3[]{left, left.reverse()}) {
            Vec3 to = way.yRot((float) Math.toRadians(turn));
            double off = Math.abs(turn) * .004;
            for (Who who : new Who[]{Who.CLAIRE, Who.PETER}) {
                if (who == Who.CLAIRE ? !cast.claire() : !cast.peter()) continue;
                off += uneven(level, ReckoningGeometry.mark(cast, who, ground, facing, to)) + .15 * uneven(level, ReckoningGeometry.watch(cast, who, ground, facing, to));
            }
            if (off < least - 1e-6) { least = off; best = to; }
        }
        return best;
    }

    /** How far the ground at {@code at} is from level with it; far worse with no room to stand there. */
    private static double uneven(ServerLevel level, Vec3 at) {
        Double top = LastCut.top(level, at, at.y + 1.5, at.y - 2);
        return top != null && stands(level, at) ? Math.abs(top - at.y) : 10;
    }

    /**
     * Where the hole catches them: across from under it on the side they stood, turned as little as gives ground there
     * and for his run at it, with nothing overhead; else where they stood.
     */
    private static Vec3 hold(ServerLevel level, Cast cast, Vec3 ground, Vec3 facing, Vec3 to, Vec3 core) {
        Vec3 under = new Vec3(core.x, ground.y, core.z);
        for (double across : ReckoningGeometry.ACROSS) for (int turn = 0; turn < 12; turn++) {
            Vec3 out = to.yRot((float) ((turn + 1) / 2 * (Math.PI / 6) * (turn % 2 == 0 ? 1 : -1)));
            Double top = LastCut.top(level, under.add(out.scale(across)), ground.y + 5, ground.y - 6);
            if (top == null) continue;
            Vec3 at = new Vec3(under.x + out.x * across, top, under.z + out.z * across);
            // Level under him as it drags him (their hands stay clasped), and somewhere to run at it from.
            Double near = LastCut.top(level, at.subtract(out.scale(1.5)), top + 2, top - 2.5), run = LastCut.top(level, at.subtract(out.scale(5.5)), top + 2, top - 2.5);
            AABB room = new AABB(at.x - .9, top + .1, at.z - .9, at.x + .9, top + 4, at.z + .9);
            if (near != null && Math.abs(near - top) < .01 && run != null && level.noCollision(room)) return at;
        }
        return rest(level, ReckoningGeometry.mark(cast, cast.claire() ? Who.CLAIRE : Who.PETER, ground, facing, to));
    }

    /**
     * Where his wave throws {@code who} down: as far straight away from him as there is ground they can lie on, within a step
     * of level with where they stood, and nothing in the way to it. Nowhere to go, and it has them down where they stand.
     */
    private static Vec3 lands(ServerLevel level, Cast cast, Who who, Vec3 ground, Vec3 facing, Vec3 to) {
        Vec3 from = rest(level, ReckoningGeometry.mark(cast, who, ground, facing, to));
        for (double k : GripGeometry.FAR) {
            Vec3 at = GripGeometry.lands(cast, who, ground, facing, to, k);
            Double top = LastCut.top(level, at, from.y + 2, from.y - 3);
            if (top == null || Math.abs(top - from.y) > 1.1) continue;
            at = new Vec3(at.x, top, at.z);
            if (!LastCut.rests(level, at)) continue;
            // Their head comes down a body's length on from their feet: that needs the ground to be there too.
            Vec3 head = at.add(LastCutGeometry.facing(ground, at, to).scale(1.4));
            Double under = LastCut.top(level, head, top + 1, top - 2);
            if (under == null || Math.abs(under - top) > .3) continue;
            boolean clear = true;
            for (int x = 2; x <= GripGeometry.SLID && clear; x += 2) {
                Vec3 on = GripGeometry.blown(from, at, x);
                double floor = x >= GripGeometry.AIR ? .3 : .45;
                clear = level.noCollision(new AABB(on.x - .3, on.y + floor, on.z - .3, on.x + .3, on.y + 1.1, on.z + .3));
            }
            if (clear) return at;
        }
        return from;
    }

    private static boolean stands(ServerLevel level, Vec3 at) {
        Double top = LastCut.top(level, at, at.y + 1.5, at.y - 2);
        if (top == null) return false;
        return level.noCollision(new AABB(at.x - .3, top + .05, at.z - .3, at.x + .3, top + 1.8, at.z + .3));
    }

    /** {@code at}, set down on the ground there (a step or two up or down), or as it is with none. The film asks it too. */
    public static Vec3 rest(net.minecraft.world.level.Level level, Vec3 at) {
        if (!level.hasChunkAt(BlockPos.containing(at))) return at;
        Double top = LastCut.top(level, at, at.y + 3, at.y - 4);
        return top == null ? at : new Vec3(at.x, top, at.z);
    }

    // ------------------------------------------------------------------
    // His death: watching the last cut, walking up to him, facing him
    // ------------------------------------------------------------------

    /** One tick of the last cut, {@code t} ticks in on its own clock, with the two of them looking at {@code look}. */
    void cut(int t, Vec3 look) {
        for (Who who : actors.keySet()) stand(who, t, t >= LastCutGeometry.BLAST && t < LastCutGeometry.STOPPED ? StoryActorEntity.Pose.STARTLE
                : who == Who.PETER && t >= GripGeometry.SEIZE - GripGeometry.WINDUP - 2 ? StoryActorEntity.Pose.SEIZE : StoryActorEntity.Pose.IDLE, look);
        if (cast.peter()) caught(t);
    }

    /** One tick of the parting, {@code p} into it ({@link PartingGeometry}), with the two of them looking at {@code look}: one of them asks whoever came back what they have done. */
    void parting(int p, Vec3 look) {
        Who asks = PartingGeometry.asks(cast);
        for (Who who : actors.keySet()) stand(who, LastCutGeometry.TEND_AT,
                who == asks && p >= PartingGeometry.ASKS - 3 && p < PartingGeometry.LAUGHS ? StoryActorEntity.Pose.AGHAST : StoryActorEntity.Pose.IDLE, look);
        if (asks != null && p == PartingGeometry.ASKS) say(asks, "endgame.heroesevolved.undone.butterfly", false);
    }

    /** The two of them in the ending that is undone ({@link UndoneGeometry}), held over where they would have watched from: Peter, then Claire. */
    java.util.List<Undone.Body> bodies() {
        java.util.List<Undone.Body> out = new java.util.ArrayList<>();
        for (Map.Entry<Who, StoryActorEntity> e : actors.entrySet())
            out.add(new Undone.Body(e.getValue().getId(), rest(level, ReckoningGeometry.watch(cast, e.getKey(), ground, facing, to))));
        return out;
    }

    /** Peter catches him, {@code t} ticks in on the cut's own clock: what is heard of it, and how Sylar holds himself. */
    private void caught(int t) {
        if (t == GripGeometry.SEIZE) {
            // MUSIC HOOK (the user's own cue): Peter has him.
            sound(Who.PETER, SoundEvents.BREEZE_SHOOT, 1.6F, .5F);
            sound(Who.PETER, SoundEvents.ILLUSIONER_CAST_SPELL, 1.2F, .6F);
            HeroesEvolved.LOGGER.info("Peter catches Sylar and lifts him off his feet");
        }
        if (t == GripGeometry.CLOSED) {
            sylar.inheritancePose(sylar.phase(), SylarEntity.Pose.SEIZED, false, false);
            level.playSound(null, ground.x, ground.y + 1, ground.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.NEUTRAL, 1.8F, .5F);
            level.playSound(null, ground.x, ground.y + 1, ground.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1.4F, .6F);
            CameraShakePayload.sendAround(level, ground, 40, .22F, 7);
        }
        if (t == GripGeometry.HOIST) level.playSound(null, ground.x, ground.y + 1, ground.z, SoundEvents.BREEZE_INHALE, SoundSource.NEUTRAL, 2, .6F);
    }

    /** One tick of what they say to him, {@code u} ticks after the last cut. */
    void talk(int u) {
        Line[] lines = ReckoningGeometry.lines(cast);
        int now = ReckoningGeometry.current(cast, u);
        boolean begun = u >= lines[0].at();
        sylar.setPos(GripGeometry.hung(cast, ground, u));
        for (Who who : actors.keySet()) {
            boolean thrown = begun && lines[now].who() == who && ReckoningGeometry.thrown(cast, now), there = LastCutGeometry.CUT_TICKS + u >= ReckoningGeometry.ARRIVED;
            // Peter's hand is out holding him all through it: it shuts on him harder where hers is thrown out at him.
            stand(who, LastCutGeometry.CUT_TICKS + u, who == Who.PETER ? !there ? StoryActorEntity.Pose.SEIZE : thrown ? StoryActorEntity.Pose.CLENCH : StoryActorEntity.Pose.GRASP
                    : !there ? StoryActorEntity.Pose.IDLE : thrown ? StoryActorEntity.Pose.ACCUSE : StoryActorEntity.Pose.DEFY);
            if (who == Who.PETER && thrown && u == lines[now].at() + GripGeometry.CLENCHED) {
                level.playSound(null, sylar.getX(), sylar.getY() + 1, sylar.getZ(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.NEUTRAL, 1.1F, .65F);
                level.playSound(null, sylar.getX(), sylar.getY() + 1, sylar.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, .8F, .7F);
            }
        }
        if (begun) for (Line line : lines) if (line.at() == u) say(line.who(), line.text(), false);
        // On his knee, or up in Peter's grip, he turns his face to whoever is talking to him.
        StoryActorEntity heard = begun ? actors.get(ReckoningGeometry.heard(cast, now)) : null;
        turn(heard == null ? facing : heard.position().subtract(ground));
    }

    /** Through his last words ({@code w} ticks into them) they stand before him still; he looks past them, at the one he cracked on. */
    void words(int w) {
        sylar.setPos(GripGeometry.hung(cast, ground, ReckoningGeometry.talk(cast) + w));
        faceDown();
    }

    /** The two of them before him with nothing more to say, Peter's hand still out holding him. */
    private void faceDown() {
        for (Who who : actors.keySet()) stand(who, ReckoningGeometry.ARRIVED, who == Who.PETER ? StoryActorEntity.Pose.GRASP : StoryActorEntity.Pose.DEFY);
        turn(facing);
    }

    /** {@code who} on the ground where {@code t} has them, turned to him. */
    private void stand(Who who, float t, StoryActorEntity.Pose pose) { stand(who, t, pose, sylar.position()); }

    private void stand(Who who, float t, StoryActorEntity.Pose pose, Vec3 look) {
        StoryActorEntity actor = actors.get(who);
        actor.glide(rest(level, ReckoningGeometry.coming(cast, who, ground, facing, to, t)), look);
        actor.pose(pose);
    }

    private void turn(Vec3 look) {
        float front = LastCutGeometry.yaw(facing);
        head = Mth.approachDegrees(head, LastCutGeometry.yaw(look), 9);
        // His shoulders come a third of the way round with it.
        float yaw = Mth.approachDegrees(sylar.getYRot(), front + Mth.wrapDegrees(head - front) / 3, 3);
        sylar.setYRot(yaw);
        sylar.yBodyRot = yaw;
        sylar.setYHeadRot(head);
    }

    private void say(Who who, String key, boolean shout) { say(who, key, Component.translatable(key), shout); }

    private void say(Who who, String key, Component line, boolean shout) {
        StoryActorEntity actor = actors.get(who);
        for (ServerPlayer p : LastCut.scene()) {
            if (who == Who.SYLAR) SylarVoice.tell(p, sylar, key);
            else if (actor != null) Speech.say(p, actor, actor.speakerName(), actor.voice(), line, shout, EndGeometry.ARENA_RADIUS * 2);
        }
    }

    /** Shouted over whatever the box still shows of the two of them or him: nobody waits their turn here. */
    private void cry(Who who, String key) {
        hush();
        say(who, "endgame.heroesevolved.reckoning." + key, true);
    }

    /** What the two of them were saying is cut off (the console's skips; a cry over it). */
    void hush() {
        for (ServerPlayer p : LastCut.scene()) {
            Dialogue.Talk talk = Dialogue.of(p);
            if (talk != null && talk.passing() && (talk.speaker == sylar || actors.containsValue(talk.speaker))) Dialogue.end(talk);
        }
    }

    // ------------------------------------------------------------------
    // The hole
    // ------------------------------------------------------------------

    /** One tick once his last words are over, {@code a} ticks on the victory's clock ({@link GripGeometry}), until the hole has them. */
    void after(int a) {
        if (a < GripGeometry.THROWN) {
            faceDown();
            // All he has draws in, and Peter's hold on him begins to give: both hands on it; she leans into the pull of it.
            if (a >= GripGeometry.STRAINS) for (Map.Entry<Who, StoryActorEntity> e : actors.entrySet())
                e.getValue().pose(e.getKey() == Who.PETER ? StoryActorEntity.Pose.STRAIN : StoryActorEntity.Pose.BRACE);
            if (a == GripGeometry.STRAINS) sound(Who.PETER, SoundEvents.BREEZE_INHALE, 1.8F, .5F);
            return;
        }
        if (a >= GripGeometry.CAUGHT) { hole(a - EndGeometry.HOLE_OPEN - HoleGeometry.INRUSH_FROM); return; }
        // He looks to Peter, for what he has left to say (or to her, with only her here).
        StoryActorEntity to = actors.get(cast.peter() ? Who.PETER : Who.CLAIRE);
        if (a >= EndGeometry.HAUNTS - 12 && a < GripGeometry.RISE_FROM && to != null) turn(to.position().subtract(ground));
        if (a < GripGeometry.RISE_FROM) { blown(a - GripGeometry.THROWN); return; }
        // Up off their knees into it, and every wave of it shoves them further off.
        for (Map.Entry<Who, StoryActorEntity> e : actors.entrySet()) {
            Vec3 at = rest(level, GripGeometry.buffeted(cast, e.getKey(), lands.get(e.getKey()), hold, core, a));
            // (Their eyes up at him as the film has them: sent as level, their heads went down and up again whenever the server's word came late.)
            e.getValue().hang(at, LastCutGeometry.yaw(LastCutGeometry.facing(at, ground, facing)), -Math.min(steep(at, GripGeometry.rising(cast, ground, core, a).add(0, 1.4, 0)), 64));
            e.getValue().pose(StoryActorEntity.Pose.BUFFETED);
            for (int i = 1; i < EndGeometry.WAVES.length; i++) {
                int x = a - EndGeometry.WAVES[i] - GripGeometry.REACHED;
                if (x == 0) sound(e.getKey(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, .7F);
                if (x >= 0 && x < GripGeometry.SHOVES && x % 3 == 0) sound(e.getKey(), SoundEvents.GRAVEL_STEP, 1, .6F);
            }
        }
    }

    /** The first wave has them, {@code x} ticks ago: off their feet, onto their backs, and up on one knee, their faces to him all the while. */
    private void blown(int x) {
        for (Map.Entry<Who, StoryActorEntity> e : actors.entrySet()) {
            Vec3 from = rest(level, ReckoningGeometry.mark(cast, e.getKey(), ground, facing, to)), at = GripGeometry.blown(from, lands.get(e.getKey()), x);
            e.getValue().hang(at, LastCutGeometry.yaw(LastCutGeometry.facing(at, ground, facing)), 0);
            e.getValue().pose(StoryActorEntity.Pose.BLOWN);
            if (x == 0) sound(e.getKey(), SoundEvents.PLAYER_HURT, 1.2F, e.getKey() == Who.PETER ? .8F : 1.1F);
            if (x == GripGeometry.AIR) sound(e.getKey(), SoundEvents.PLAYER_BIG_FALL, 1.6F, .75F);
            if (x > GripGeometry.AIR && x < GripGeometry.SLID - 2 && x % 3 == 0) sound(e.getKey(), SoundEvents.GRAVEL_STEP, .9F, .6F);
        }
        if (x == 0) HeroesEvolved.LOGGER.info("The wave out of Sylar throws {} down", actors.keySet());
    }

    /** From BlackHole's own tick, {@code since} ticks after it opened: it has them first. */
    public static void pull(ServerLevel end, int since) {
        if (current == null || current.level != end || since < 0) return;
        current.after(EndGeometry.HOLE_OPEN + since);
    }

    private Vec3 place(Who who, float h) {
        return who == Who.PETER ? ReckoningGeometry.peter(cast, hold, core, h) : ReckoningGeometry.claire(cast, hold, core, h);
    }

    /** One tick of its hold on them, {@code h} ticks after it turns on everyone (below 0 until then: they are up, and looking at it). */
    private void hole(int h) {
        if (h >= ReckoningGeometry.pair(cast)) { end(); return; }
        if (cast.claire() && h == ReckoningGeometry.GASPS) sound(Who.CLAIRE, SoundEvents.PLAYER_BREATH, 1.6F, 1.5F);
        if (cast.claire() && h == ReckoningGeometry.HOLY) cry(Who.CLAIRE, "holy");
        for (Who who : actors.keySet()) if (!gone.contains(who)) {
            if (h >= ReckoningGeometry.gone(cast, who)) { taken(who); continue; }
            if (h == ReckoningGeometry.tearFrom(cast, who)) tear(who, ReckoningGeometry.tearFor(cast, who));
            pulled(who, h);
        }
        if (cast == Cast.BOTH) both(h);
        else alone(h);
    }

    /** Where the hole has {@code who} at {@code h}, the way they are turned, and what their body does. */
    private void pulled(Who who, int h) {
        StoryActorEntity actor = actors.get(who);
        Vec3 at = place(who, h), across = ReckoningGeometry.across(hold, core);
        boolean flying = h >= ReckoningGeometry.flies(cast, who), held = who == Who.CLAIRE && cast == Cast.BOTH && h > ReckoningGeometry.LIFT;
        if (!flying && !held) at = rest(level, at);
        // In the air: he goes head first into it; she goes feet first, her face and her hand still turned back.
        Vec3 in = flying ? core.subtract(0, ReckoningGeometry.MIDDLE, 0).subtract(at) : held ? ReckoningGeometry.stream(hold, core) : across;
        if (in.lengthSqr() < 1e-4) in = across;
        // Turned from the way she streamed to the way she goes over the first of her flight, not in one tick.
        if (flying && cast == Cast.BOTH && who == Who.CLAIRE)
            in = ReckoningGeometry.stream(hold, core).lerp(in.normalize(), Mth.clamp((ReckoningGeometry.moved(cast, h) - ReckoningGeometry.moved(cast, ReckoningGeometry.SLIP)) / 10, 0, 1));
        Vec3 look = who == Who.CLAIRE ? in.reverse() : in;
        float pitch = !flying && !held ? 0 : (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
        // What he has turned into: her hands go to her mouth, and she never gets the word out.
        boolean gasps = who == Who.CLAIRE && h >= ReckoningGeometry.GASPS && h < ReckoningGeometry.LIFT;
        // (Up at it until it has her off her feet; and round to him as it does, in a few ticks and not in one.)
        if (who == Who.CLAIRE && h < ReckoningGeometry.LIFT) look = in;
        // Round to whoever can stop time, to shout it at them.
        boolean shouting = !flying && ReckoningGeometry.shouting(cast, who, h);
        float yaw = LastCutGeometry.yaw(look);
        // (Round over a few ticks, not in one.)
        if (who == Who.CLAIRE && h >= ReckoningGeometry.LIFT && h < ReckoningGeometry.LIFT + TURNED) yaw = LastCutGeometry.yaw(in) + 180F * (h + 1 - ReckoningGeometry.LIFT) / TURNED;
        if (shouting) yaw = Mth.rotLerp(Mth.clamp((h + 1 - ReckoningGeometry.shouts(cast)) / 6F, 0, 1), yaw, LastCutGeometry.yaw(LastCutGeometry.facing(at, called(), look)));
        // Until it has hold of them they look up at it, where the film had their faces on him; and she comes back down from it behind her hands.
        if (!flying && !held && h < ReckoningGeometry.LIFT) {
            float steep = steep(at, core);
            pitch = gasps ? -Math.min(steep, OVER_HER_HANDS) : -Math.min(steep, UP_AT_IT) * Mth.clamp((ReckoningGeometry.LIFT - h) / 8F, 0, 1);
        }
        actor.hang(at, yaw, shouting ? 0 : pitch);
        actor.pose(gasps ? StoryActorEntity.Pose.GASPS : cast == Cast.BOTH
                ? who == Who.CLAIRE ? h >= ReckoningGeometry.LIFT ? StoryActorEntity.Pose.HELD : StoryActorEntity.Pose.BRACE
                : h < ReckoningGeometry.LIFT ? StoryActorEntity.Pose.BRACE : h < ReckoningGeometry.LOSES ? StoryActorEntity.Pose.HOLD_ON : h < ReckoningGeometry.SLIP ? StoryActorEntity.Pose.LOSING
                : shouting ? StoryActorEntity.Pose.CALL
                : h < ReckoningGeometry.CHASE ? StoryActorEntity.Pose.CRY_OUT
                : h < ReckoningGeometry.LEAP ? StoryActorEntity.Pose.RUN : StoryActorEntity.Pose.LEAP
                : flying ? who == Who.CLAIRE ? StoryActorEntity.Pose.HELD : StoryActorEntity.Pose.TUMBLE
                : shouting ? StoryActorEntity.Pose.CALL
                : who == Who.CLAIRE ? StoryActorEntity.Pose.BRACE : StoryActorEntity.Pose.HOLD_BACK);
    }

    /** How far up (degrees) {@code to} is for somebody standing at {@code at}. */
    private static float steep(Vec3 at, Vec3 to) {
        Vec3 up = to.subtract(at.add(0, 1.52, 0));
        return (float) Math.toDegrees(Math.atan2(up.y, up.horizontalDistance()));
    }

    /** How far up at the hole they look before it has them (degrees), and how far of that with her hands over her mouth, which are where a level head has it. */
    private static final float UP_AT_IT = 42, OVER_HER_HANDS = 12;
    /** How long it takes to have her round, feet to it and face to him. */
    private static final int TURNED = 6;

    /** Who they shout to: whoever can stop time, or the middle of everyone here with nobody who can. */
    private Vec3 called() {
        ServerPlayer holder = LastCut.holder();
        if (holder != null) return holder.position();
        java.util.List<ServerPlayer> here = LastCut.scene();
        Vec3 sum = Vec3.ZERO;
        for (ServerPlayer p : here) sum = sum.add(p.position());
        return here.isEmpty() ? ground : sum.scale(1.0 / here.size());
    }

    /** "Stop time!", by name, to whoever can; to everyone with nobody here who can. */
    private void callOut(Who who) {
        ServerPlayer holder = LastCut.holder();
        hush();
        String line = "endgame.heroesevolved.reckoning." + (holder != null ? "stop_time" : cast == Cast.BOTH ? "help_her" : "help_me");
        say(who, line, holder == null ? Component.translatable(line) : Component.translatable(line, holder.getName()), true);
        HeroesEvolved.LOGGER.info("{} shouts to {}", who, holder == null ? "everyone: nobody here can stop time" : holder.getGameProfile().getName() + " to stop time");
    }

    /** He has hold of her; it tears her power out of her, then his out of him, and his strength with it; he loses her; he goes after her. */
    private void both(int h) {
        // MUSIC HOOK (the user's own cue): h 0, he has her by the arm; HERS, her power goes; HIS, his; SLOW_FROM, the slow
        // motion; SLIP, she is torn away; CRY, "NO!".
        if (h == ReckoningGeometry.LIFT) sound(Who.CLAIRE, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.4F, .6F);
        // It is all she gets to say.
        if (h == ReckoningGeometry.LIFT + 10) hush();
        // (Nothing over the first sight of them.)
        if (h == 12) cry(Who.PETER, "got_you");
        if (h == 38) cry(Who.CLAIRE, "dont_let_go");
        if (h == 60) cry(Who.PETER, "wont");
        if (h == ReckoningGeometry.HIS + 12) cry(Who.PETER, "my_powers");
        // Nothing said over the players' faces.
        if (h == ReckoningGeometry.PLAYERS) hush();
        if (h == ReckoningGeometry.SLOW_FROM + 4) cry(Who.CLAIRE, "peter");
        if (h > 0 && h < ReckoningGeometry.SLOW_FROM && h % 22 == 11) sound(Who.PETER, SoundEvents.BREEZE_INHALE, 1.6F, .5F);
        if (h == ReckoningGeometry.SLIP) {
            sound(Who.PETER, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 2, .45F);
            CameraShakePayload.sendAround(level, hold, 48, .35F, 14);
            HeroesEvolved.LOGGER.info("The black hole tears Claire out of Peter's hands");
        }
        if (h == ReckoningGeometry.STOP) callOut(Who.PETER);
        // Nothing said over the one who tries.
        if (h == ReckoningGeometry.TRY + 6) hush();
        if (h == ReckoningGeometry.CRY) cry(Who.PETER, "no");
        // Said and gone: nothing over him as he runs for it.
        if (h == ReckoningGeometry.CHASE) hush();
        if (h == ReckoningGeometry.LEAP) sound(Who.PETER, SoundEvents.BREEZE_JUMP, 1.6F, .7F);
    }

    /** Only one of them came: a warning to the players, then it tears their power out of them, and it has them. */
    private void alone(int h) {
        Who who = cast.claire() ? Who.CLAIRE : Who.PETER;
        if (h == 3) cry(who, cast.claire() ? "hold_on" : "run");
        if (h == ReckoningGeometry.ONE_TORN + 10 && who == Who.PETER) cry(who, "my_powers");
        if (h == ReckoningGeometry.ONE_PLAYERS) hush();
        if (h == ReckoningGeometry.ONE_STOP) callOut(who);
        if (h == ReckoningGeometry.ONE_TRY + 6) hush();
        if (h == ReckoningGeometry.TORN) {
            hush();
            sound(who, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 2, .45F);
            CameraShakePayload.sendAround(level, hold, 48, .3F, 12);
        }
    }

    private void sound(Who who, SoundEvent sound, float volume, float pitch) {
        StoryActorEntity actor = actors.get(who);
        if (actor != null) level.playSound(null, actor.getX(), actor.getY() + 1, actor.getZ(), sound, SoundSource.NEUTRAL, volume, pitch);
    }

    /**
     * Their gift is torn out of them too (as the players' are: BlackHole.tearPower): hers in its own colour, and his, who
     * carries a piece of everyone he has stood beside, in every gift's (TornPowerArt.EVERY).
     */
    private void tear(Who who, int ticks) {
        StoryActorEntity actor = actors.get(who);
        if (actor == null) return;
        int color = MimicColors.color(who == Who.CLAIRE ? "regeneration" : "empathic_mimicry") & 0xFFFFFF;
        SetPiecePayload.sendSeeded(level, Piece.END_HOLE_POWER, core, actor.position(), ticks / 10F, actor, 0,
                who == Who.CLAIRE ? color : color | Piece.EVERY_GIFT);
        sound(who, SoundEvents.BEACON_DEACTIVATE, 1.8F, .55F);
        sound(who, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6F, .5F);
        HeroesEvolved.LOGGER.info("The black hole tears {}'s power out", who);
    }

    /** {@code who} is gone into its heart, and from the old world. */
    private void taken(Who who) {
        if (!gone.add(who)) return;
        StoryActorEntity actor = actors.get(who);
        if (actor != null && !actor.isRemoved()) {
            BlackHole.swallow(level, actor, core);
            actor.discard();
        }
        if (show) return;
        if (who == Who.PETER) PeterHome.crossed(level.getServer());
        else ClaireHome.crossed(level.getServer());
        HeroesEvolved.LOGGER.info("The black hole takes {}", who);
    }

    /** It is done with them; now the players. */
    private void end() {
        if (cast.claire()) taken(Who.CLAIRE);
        if (cast.peter()) taken(Who.PETER);
        current = null;
    }
}
