package com.jayptucker.heroesevolved.keeper;

import com.jayptucker.heroesevolved.combat.BossAnswers;
import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.BossRematch;
import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.Fought;
import com.jayptucker.heroesevolved.dungeon.Lighthouse;
import com.jayptucker.heroesevolved.dungeon.LighthouseGeometry;
import com.jayptucker.heroesevolved.dungeon.MirrorEntity;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.mirage.Lie;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.reborn.Deed;
import com.jayptucker.heroesevolved.reborn.Morning;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.sunborn.Daylight;
import com.jayptucker.heroesevolved.time.TimeFlow;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.keeper.KeeperGeometry.*;

/**
 * The keeper's fight, in the lamp room of the lighthouse with no sea (docs/relics-and-dungeons.md). <b>One rule:</b> he sees what his light
 * touches, he can reach whatever it touches, and he knows nothing else. So all of it is about where the light is.
 * <ul>
 *   <li><b>One: the lamp turns</b> and he hunts by it. A post, a friend or anything else that stands between you and it hides you.</li>
 *   <li><b>Two: he takes the lens out</b> and carries it, and the light goes where he goes.</li>
 *   <li><b>Three: he puts it out.</b> The only light left in the room is whoever has Sunborn.</li>
 * </ul>
 * What opens him is his own light, sent back at him: then he sees his face. Everything he strikes at he strikes at where the light has it,
 * so a light that is late, or lied to, or stopped halfway has him with his arm in it up to the shoulder.
 */
public final class KeeperFight extends Fought {
    /** Somebody, or what looks like somebody, that the light may be on. */
    private record Sight(Vec3 at, @Nullable Entity body, ServerPlayer of, int id) {}
    private record Burning(Vec3 at, int until) {}

    final KeeperEntity him;
    /** The middle of the floor. */
    private final Vec3 foot;
    private final MirrorEntity[] mirrors = new MirrorEntity[3];
    private final int[] turnedAt = new int[3];
    private @Nullable MirrorEntity lens;
    private final BossGear.Read gear = new BossGear.Read();
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("dungeon.heroesevolved.lighthouse.keeper.bar"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
    private final ArrayDeque<float[]> recent = new ArrayDeque<>();
    private final Map<UUID, Float> strengths = new HashMap<>();
    private final Map<UUID, ArrayDeque<Vec3>> trails = new HashMap<>();
    /** How long the light has been on each of them, by {@link Sight#id}. */
    private final Map<Integer, Integer> lit = new HashMap<>();
    private final Map<UUID, Integer> heldIn = new HashMap<>(), struckOut = new HashMap<>();
    private final Set<UUID> hit = new HashSet<>();
    private final Set<String> told = new HashSet<>();
    private final List<Burning> burning = new ArrayList<>();
    private final Map<ResourceLocation, Integer> again = new HashMap<>();
    private float average = 1, weight = 1;
    private int tier, lastHurt, clock, began, windup, rest = 90, part = 1;
    private KeeperAct act = KeeperAct.WALK;
    private @Nullable Vec3 aim;
    private @Nullable ServerPlayer target;
    /** Which way the lamp goes round, and since when it has been covered or stuck. */
    private int round = 1, coveredUntil, stuckUntil, roundAt = 420, homeAt = 230, burnAt = 260, turnsAt = 150, swingAt, faceAt, blocked, dark, drank, pass = -1, seenLast;
    private boolean learned, over, staged;
    /** Who was in on it as he went. */
    private List<ServerPlayer> beat = List.of();
    private Vec3 point = Vec3.ZERO, lastSeen;
    private @Nullable MirrorEntity glass;

    private KeeperFight(Run run, KeeperEntity him) {
        super(run, LighthouseGeometry.TOP);
        this.him = him;
        foot = run.world(LighthouseGeometry.MX, LighthouseGeometry.LAMP + 1., LighthouseGeometry.MZ);
        lastSeen = foot;
    }

    /** He is at the top of the stair, in the dark, with his back to them. */
    public static @Nullable KeeperFight begin(Run run) {
        KeeperEntity him = ModEntities.LIGHTHOUSE_KEEPER.get().create(run.level);
        if (him == null) return null;
        KeeperFight f = new KeeperFight(run, him);
        him.fight = f;
        Vec3 at = Vec3.atBottomCenterOf(run.marked("spawn:keeper").getFirst());
        him.moveTo(at.x, at.y, at.z, 0, 0);
        him.face(KeeperGeometry.yaw(KeeperGeometry.angle(f.foot, at)));
        him.foot(BlockPos.containing(f.foot));
        f.size();
        him.setHealth(him.getMaxHealth());
        run.level.addFreshEntity(him);
        him.lamp(new KeeperLamp(Math.toRadians(200), 0, 0, HALF, HALF, 0, 0, EASES, run.level.getGameTime()));
        for (int i = 0; i < 3; i++) {
            Vec3 stands = Vec3.atBottomCenterOf(run.marked("lampmirror:" + i).getFirst());
            f.mirrors[i] = MirrorEntity.stand(run, MirrorEntity.Kind.LAMP, i, stands, (float) LighthouseGeometry.angle(f.foot.x - stands.x, f.foot.z - stands.z) - 90, (glass, p, to) -> f.act != KeeperAct.DOWN && !glass.spent());
        }
        f.lens = MirrorEntity.stand(run, MirrorEntity.Kind.LENS, 0, f.foot, 0, f::handled);
        f.lights(10);
        return f;
    }

    boolean owns(KeeperEntity e) { return e == him && run.fight() == this || clock == 0; }
    public KeeperEntity him() { return him; }
    public KeeperAct act() { return act; }
    public int part() { return part; }
    public int age() { return clock - began; }
    public @Nullable MirrorEntity lens() { return lens; }
    public MirrorEntity lampMirror(int i) { return mirrors[i]; }
    public Vec3 middle() { return foot; }
    List<ServerPlayer> fighters() { return run.fighters(room); }

    // ------------------------------------------------------------------
    // The party
    // ------------------------------------------------------------------

    float blows() { return BossScaling.blowScale(average) * BossRematch.blows(tier) * (1 + .1F * (part - 1)); }
    /** How many ticks a blow that takes {@code ticks} has here: a weaker party sees it for longer. */
    private int paced(int ticks) { return Math.round(ticks * BossScaling.windupScale(average)); }

    private void size() {
        List<ServerPlayer> in = fighters();
        for (ServerPlayer p : in) strengths.merge(p.getUUID(), BossScaling.strength(p, BASELINE), Math::max);
        BossScaling.companions(in, strengths);
        weight = 0;
        for (float s : strengths.values()) weight += s;
        weight = Math.max(.5F, weight);
        float sum = 0;
        for (ServerPlayer p : in) sum += BossScaling.strength(p, BASELINE);
        if (!in.isEmpty()) { average = sum / in.size(); tier = Math.max(tier, BossRematch.tier(in, BossRematch.Boss.KEEPER)); }
        double health = HEALTH * BossScaling.healthScale(weight) * BossRematch.health(tier);
        var attribute = him.getAttribute(Attributes.MAX_HEALTH);
        if (attribute == null || health <= attribute.getValue() && clock > 0) return;
        float share = him.getHealth() / Math.max(1, him.getMaxHealth());
        attribute.setBaseValue(health);
        him.setHealth((float) health * share);
    }

    // ------------------------------------------------------------------
    // Each tick
    // ------------------------------------------------------------------

    /** He goes only by his own ending: gone any other way, nobody has beaten him, and nothing that follows from it would ever happen. */
    @Override public boolean lost() { return !over && him.isRemoved() || super.lost(); }

    @Override public boolean tick() {
        if (over) return true;
        // Bent time holds him: his fight waits, and so does the lamp.
        if (TimeFlow.skips(run.level, BlockPos.containing(him.position()))) { him.waits(); return false; }
        clock++;
        ticks++;
        List<ServerPlayer> in = fighters();
        if (clock % 10 == 0) bars(in);
        if (act == KeeperAct.DOWN) return over = ends();
        if (clock % 20 == 0) size();
        gear.tick(clock);
        // Left alone he mends, no further than his part began.
        float full = him.getMaxHealth() * (part == 1 ? 1 : part == 2 ? PART_TWO : PART_THREE);
        if (clock - lastHurt > IDLE && clock % 20 == 0 && him.getHealth() < full) him.setHealth(Math.min(full, him.getHealth() + him.getMaxHealth() * IDLE_HEAL));
        if (in.isEmpty()) return false;
        begins();
        for (ServerPlayer p : in) {
            ArrayDeque<Vec3> t = trails.computeIfAbsent(p.getUUID(), id -> new ArrayDeque<>());
            t.addLast(p.position());
            while (t.size() > LATE + 1) t.removeFirst();
        }
        if (coveredUntil == clock) { him.cover(0); lampGoes(); }
        if (stuckUntil == clock) { him.cover(0); lampGoes(); }
        Sight best = looks(in);
        burns(in);
        does(in, best);
        return false;
    }

    /** It is dark up here when they come in, and something goes tap. Then the lamp comes round to them. */
    private void begins() {
        if (clock == 14 || clock == 34) sound(him.position(), SoundEvents.COPPER_HIT, 1.4F, .5F);
        if (clock == 52) {
            lampGoes();
            sound(foot, SoundEvents.BEACON_ACTIVATE, 2, .6F);
            sound(foot, SoundEvents.FIRECHARGE_USE, 1, .5F);
        }
        if (clock == 66) for (ServerPlayer p : fighters())
            Speech.voice(p, Component.translatable("entity.heroesevolved.lighthouse_keeper").withStyle(c -> c.withColor(0xFFCB74)), 58, Component.literal("One of you is nothing. Two of you is a door shutting in our faces. So: one of you."), false);
    }

    private void lampTo(double angle, double speed, double half, double power, int eases) { him.lamp(him.lamp().to(run.level.getGameTime(), angle, speed, half, power, eases)); }
    private double bright() { return clock < coveredUntil ? .16 : 1; }
    /** It goes on round from where it is (or, in his arm, looks where he does), as wide as it is meant to be. */
    private void lampGoes() {
        double now = him.lamp().angle(run.level.getGameTime());
        lampTo(now, part > 1 || clock < stuckUntil ? 0 : round * Math.PI * 2 / TURN, part == 1 ? HALF : HALF_HELD, part == 3 ? 0 : bright(), 14);
    }

    // ------------------------------------------------------------------
    // What he sees
    // ------------------------------------------------------------------

    /** Everywhere somebody seems to stand. */
    private List<Sight> sights(List<ServerPlayer> in) {
        List<Sight> out = new ArrayList<>();
        for (ServerPlayer p : in) {
            out.add(new Sight(p.position(), p, p, p.getId()));
            for (LivingEntity body : BossAnswers.bodies(p)) if (here(body.position())) out.add(new Sight(body.position(), body, p, body.getId()));
            for (Lie l : BossAnswers.lies(p)) if (here(l.at)) out.add(new Sight(l.at, null, p, -1 - l.id));
        }
        return out;
    }
    private boolean here(Vec3 at) { return flat(at, foot) < WALL + .5 && Math.abs(at.y - foot.y) < 5; }
    private static List<Vec3> others(List<Sight> all, Sight but) { List<Vec3> out = new ArrayList<>(); for (Sight s : all) if (s != but) out.add(s.at); return out; }
    /** Shade is never lit at all, unless they have just struck. */
    private boolean unlit(Sight s) { return s.body == s.of && BossLocks.has(s.of, NewPowers.SHADE) && clock - struckOut.getOrDefault(s.of.getUUID(), -1000) > 40; }

    /** Who the light is on now: whoever it has been on the longest, once that is long enough. */
    private @Nullable Sight looks(List<ServerPlayer> in) {
        List<Sight> all = sights(in);
        ServerPlayer sun = sun(in);
        double shines = part == 3 ? shines(sun) : 0;
        Light light = him.light(0);
        Sight best = null;
        int most = 0;
        for (Sight s : all) {
            boolean on = !unlit(s) && (part == 3 ? sees(all, s, sun, shines) : lit(run.level, light, s.at, others(all, s)));
            int now = on ? lit.merge(s.id, 1, Integer::sum) : 0;
            if (!on) lit.remove(s.id);
            if (now >= SEES && now > most) { most = now; best = s; }
        }
        lit.keySet().removeIf(id -> all.stream().noneMatch(s -> s.id == id));
        him.found(best == null ? null : best.body);
        if (best != null) { lastSeen = best.at; seenLast = clock; }
        dark = best == null ? dark + 1 : 0;
        if (part == 3) him.shines(sun, sun == null ? HEARS : shines);
        return best;
    }
    private static @Nullable ServerPlayer sun(List<ServerPlayer> in) { for (ServerPlayer p : in) if (BossLocks.has(p, NewPowers.SUNBORN)) return p; return null; }
    /** How far whoever has Sunborn shines: as far as what they have left in them, and not at all while they hold it in. */
    private double shines(@Nullable ServerPlayer sun) {
        if (sun == null || act == KeeperAct.SNUFF && age() < SNUFFS) return 0;
        double share = Mth.clamp(Daylight.DAYLIGHT.of(sun) / Math.max(1, Daylight.DAYLIGHT.capacity(sun)), 0, 1);
        int held = heldIn.getOrDefault(sun.getUUID(), 0);
        if (sun.isShiftKeyDown()) {
            heldIn.put(sun.getUUID(), held + 1);
            if (held + 1 == HOLDS_IN && share >= ALL) tell("sun_held", sun);
            return 0;
        }
        heldIn.remove(sun.getUUID());
        // Held in, and then all of it at once.
        if (held >= HOLDS_IN && share >= ALL && act != KeeperAct.BLIND && flat(sun.position(), him.position()) <= BLINDS && clear(run.level, sun.position().with(Direction.Axis.Y, foot.y), him.position(), List.of())) blinds(sun);
        return DIM + BRIGHT * share;
    }
    private boolean sees(List<Sight> all, Sight s, @Nullable ServerPlayer sun, double shines) {
        // Nobody shines: he goes by his ears.
        if (sun == null) return s.body != null && !s.body.isShiftKeyDown() && s.body.getKnownMovement().horizontalDistanceSqr() > .003 && flat(s.at, him.position()) < HEARS;
        if (shines <= 0) return false;
        if (s.body == sun) return true;
        List<Vec3> others = new ArrayList<>();
        for (Sight o : all) if (o != s && o.body != sun) others.add(o.at);
        return flat(s.at, sun.position()) <= shines && clear(run.level, sun.position().with(Direction.Axis.Y, foot.y), s.at, others);
    }
    private void blinds(ServerPlayer sun) {
        Daylight.DAYLIGHT.spend(sun, Daylight.DAYLIGHT.capacity(sun) * 2);
        Daylight.DAYLIGHT.sync(sun, true);
        to(KeeperAct.BLIND, 0, sun.position());
        sound(sun.position(), SoundEvents.BEACON_POWER_SELECT, 2.5F, .8F);
        sound(him.position(), SoundEvents.ENDERMAN_SCREAM, 2, .5F);
        CameraShakePayload.sendAround(run.level, foot, 24, .5F, 14);
        tell("blind", null);
    }

    // ------------------------------------------------------------------
    // What he does
    // ------------------------------------------------------------------

    private void to(KeeperAct next, int windup, @Nullable Vec3 aim) {
        act = next;
        began = clock;
        this.windup = windup;
        this.aim = aim;
        blocked = 0;
        hit.clear();
        pass = -1;
        him.act(next, windup, aim);
    }
    /** What he was at is over, and the light goes on. */
    private void rests(int ticks) {
        rest = Math.round(ticks * (part == 1 ? 1 : part == 2 ? .8F : .6F));
        target = null;
        glass = null;
        to(KeeperAct.WALK, 0, null);
        lampGoes();
    }

    private void does(List<ServerPlayer> in, @Nullable Sight best) {
        int age = age();
        switch (act) {
            case WALK, FEEL -> idles(in, best);
            case REACH -> reaches(in, age);
            case CAUGHT -> { if (age >= act.length) rests(30); }
            case MISSED, GROPE -> { if (age >= act.length) rests(24); }
            case ROUND -> rounds(in, age);
            case HOME -> homes(age);
            case PULL -> pulls(in, age);
            case STAMP -> stamps(in, age);
            case FACE -> faces(age);
            case TAKES -> takes(age);
            case BURN -> points(in, age);
            case TURNS -> { him.face(him.getYRot() + 180F / 26 * round); if (age >= act.length || best != null && age > 6) rests(best == null ? 12 : 0); }
            case SWING -> swings(in, age);
            case SNUFF -> snuffs(age);
            case STRIKE -> strikes(in, age);
            case BLIND -> { if (age >= act.length) rests(20); }
            case DOWN -> { }
        }
    }

    private void idles(List<ServerPlayer> in, @Nullable Sight best) {
        if (staged) return;
        if (sentBack(in)) return;
        // Struck out of the dark, he takes the pole right round himself.
        if (clock >= swingAt && struckOut.values().stream().filter(t -> clock - t < 30).count() > 0 && (best == null || part == 3) && in.stream().anyMatch(p -> flat(p.position(), him.position()) < SWING && clock - struckOut.getOrDefault(p.getUUID(), -1000) < 30)) {
            swingAt = clock + 130;
            to(KeeperAct.SWING, paced(SWING_LANDS), him.position());
            Telegraphs.circle(run.level, him.position(), SWING, windup);
            sound(him.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), 1, .6F);
            return;
        }
        if (part == 3) { hunts(in, best); return; }
        if (rest > 0) rest--;
        if (part == 1) goesRound(); else carries(best);
        if (rest > 0 || clock < 90) return;
        if (part == 1 && clock >= stuckUntil && clock >= coveredUntil) {
            if (clock >= homeAt && standing() + 2 <= MOST) { home(in); return; }
            if (clock >= roundAt) { roundAt = clock + 560; to(KeeperAct.ROUND, 0, null); lampTo(him.lamp().angle(run.level.getGameTime()), 0, HALF, bright(), 10); tell("round", null); return; }
        }
        if (best == null) {
            if (part == 2 && clock >= turnsAt && dark > 30) { turnsAt = clock + 130; round = -round; to(KeeperAct.TURNS, 0, null); }
            return;
        }
        if (part == 2) {
            boolean drinks = best.body == best.of && BossLocks.has(best.of, NewPowers.SUNBORN) && learned;
            if (clock >= burnAt && !drinks) { burn(best); return; }
            if (best.body == best.of && flat(best.at, him.position()) > FROM && run.level.random.nextInt(5) < 2) { pull(best); return; }
        }
        reach(best);
    }

    /** By feel, round the lamp, a tap to the left and a tap to the right. */
    private void goesRound() {
        double r = flat(him.position(), foot), a = KeeperGeometry.angle(foot, him.position()) + .3 * round;
        walks(foot.add(polar(a, r + Mth.clamp(4.4 - r, -.8, .8))), WALKS[0], 4);
        if (clock % 28 == 0 && rest <= 0) sound(him.position(), SoundEvents.COPPER_HIT, .7F, .55F + .1F * (clock / 28 % 2));
    }
    /** The light in his arm goes where he goes, and he goes where he last had somebody. */
    private void carries(@Nullable Sight best) {
        Vec3 to = best != null ? best.at : clock - seenLast < 100 ? lastSeen : foot.add(polar(clock * .006 * round, 5));
        double far = flat(to, him.position());
        if (far > (best != null ? 4.5 : 1.2)) walks(to, WALKS[1], best != null ? 4.5F : 3); else if (far > .5) turns(to, 4);
    }
    private void walks(Vec3 to, double step, float most) {
        turns(to, most);
        Vec3 way = to.subtract(him.position()).multiply(1, 0, 1);
        if (way.lengthSqr() < 1e-4) return;
        way = way.normalize();
        // Round the lamp's foot and the posts, not through them.
        for (int i = 0; i < 5; i++) {
            boolean lamp = i == 4;
            if (lamp && part > 1) break;
            Vec3 post = lamp ? foot : foot.add(i % 2 == 0 ? POST : -POST, 0, i < 2 ? POST : -POST), off = him.position().subtract(post).multiply(1, 0, 1);
            double near = lamp ? 2.4 : 1.35, d = off.length();
            if (d < near && d > .01) { Vec3 out = off.scale(1 / d); double into = way.dot(out); if (into < .2) way = way.subtract(out.scale(into - .35)).normalize(); }
        }
        him.move(MoverType.SELF, way.scale(step));
    }
    private void turns(Vec3 at, float most) {
        float want = KeeperGeometry.yaw(KeeperGeometry.angle(him.position(), at));
        him.face(him.getYRot() + Mth.clamp(Mth.wrapDegrees(want - him.getYRot()), -most, most));
    }
    /** Where the light has {@code s}: for somebody whose light arrives late, where they were. */
    private Vec3 shown(Sight s) {
        if (s.body != s.of || !BossLocks.has(s.of, NewPowers.REDSHIFT)) return s.at;
        ArrayDeque<Vec3> t = trails.get(s.of.getUUID());
        return t == null || t.isEmpty() ? s.at : t.getFirst();
    }
    private Vec3 floor(Vec3 at) { return new Vec3(at.x, foot.y, at.z); }

    // ---- he can reach whatever it touches

    private void reach(Sight s) {
        Vec3 at = floor(shown(s));
        target = s.body == s.of ? s.of : null;
        to(KeeperAct.REACH, paced(REACH_LANDS), at);
        if (part == 1) lampTo(KeeperGeometry.angle(foot, at), 0, CLOSED, bright(), EASES); else lampTo(0, 0, CLOSED * 1.4, bright(), EASES);
        Telegraphs.circle(run.level, at, REACH, windup);
        sound(at, SoundEvents.ENDERMAN_STARE, 1.2F, .55F);
        tell("found", null);
    }
    private void reaches(List<ServerPlayer> in, int age) {
        turns(aim, 6);
        if (age > RING && age < windup - 3) {
            // Whatever is between the lamp and the place it has shut on, the light isn't there any more.
            Light light = him.light(0);
            List<Vec3> between = new ArrayList<>();
            for (Sight s : sights(in)) if (s.body != target && flat(s.at, aim) > .9) between.add(s.at);
            blocked = light.power() < .3 || !clear(run.level, light.from(), aim, between) ? blocked + 1 : 0;
            if (blocked >= BREAKS) { empty(); return; }
        }
        if (age == windup - 4) sound(aim, SoundEvents.TRIDENT_RIPTIDE_1.value(), 1, .7F);
        if (age < windup) return;
        boolean had = lands(in, aim, REACH, REACH_HURT, .45);
        sound(aim, SoundEvents.ANVIL_LAND, 1.4F, .5F);
        CameraShakePayload.sendAround(run.level, aim, 12, .35F, 6);
        to(had ? KeeperAct.CAUGHT : KeeperAct.MISSED, 0, aim);
        if (!had) tell("missed", null);
    }
    /** His hand comes back with nothing in it. */
    private void empty() {
        to(KeeperAct.GROPE, 0, null);
        sound(him.position(), SoundEvents.ENDERMAN_AMBIENT, 1.6F, .5F);
        lampGoes();
        tell("lost", null);
    }
    /** A blow that comes down on {@code at}; whether it had anybody. */
    private boolean lands(List<ServerPlayer> in, Vec3 at, double wide, float hurt, double up) {
        boolean had = false;
        for (ServerPlayer p : in) {
            if (flat(p.position(), at) > wide + p.getBbWidth() / 2 || p.getY() > at.y + 2.4 || BossAnswers.spared(p, DODGE)) continue;
            had = true;
            him.strike(p, hurt, true);
            Vec3 away = p.position().subtract(at).multiply(1, 0, 1);
            push(p, (away.lengthSqr() < .01 ? polar(run.level.random.nextDouble() * 6, 1) : away.normalize()).scale(.7).add(0, up, 0));
        }
        for (ServerPlayer p : in) for (LivingEntity body : BossAnswers.bodies(p)) if (flat(body.position(), at) <= wide && Math.abs(body.getY() - at.y) < 2.6) body.hurt(him.damageSources().mobAttack(him), hurt * blows());
        return had;
    }

    // ---- round with the lamp

    private void rounds(List<ServerPlayer> in, int age) {
        Light light = him.light(0);
        double bar = light.angle() - BEHIND;
        Vec3 stands = foot.add(polar(bar - .5, 2.6));
        if (age < SETS) {
            if (flat(him.position(), stands) > .15) walks(stands, .16, 12); else turns(foot, 10);
            if (age == SETS - 8) sound(foot, SoundEvents.COPPER_TRAPDOOR_CLOSE, 1.6F, .5F);
        } else if (age < SETS + OUT + CLUNK + BACK) {
            // The lamp takes him round with it.
            Vec3 by = stands.subtract(him.position());
            him.move(MoverType.SELF, new Vec3(by.x, 0, by.z));
            him.face(KeeperGeometry.yaw(bar - .5 + Math.PI + .7));
            if (age == SETS + OUT) sound(foot, SoundEvents.ANVIL_LAND, 1.6F, .7F);
            if (age % 6 == 0 && sweeps(age)) sound(foot, SoundEvents.GRINDSTONE_USE, .6F, .6F);
        }
        if (sweeps(age)) {
            int now = age < SETS + OUT ? 0 : 1;
            if (pass != now) { pass = now; hit.clear(); }
            double went = Math.abs(round(age) - round(age - 1));
            for (ServerPlayer p : in) {
                double r = flat(p.position(), foot);
                if (hit.contains(p.getUUID()) || r < POLE_IN || p.getY() > foot.y + JUMPED) continue;
                double off = Math.abs(wrap(KeeperGeometry.angle(foot, p.position()) - bar + (now == 0 ? -went : went) / 2));
                if (off > went / 2 + .3 / r || far(run.level, foot.add(0, POLE_HIGH - SIGHT, 0), bar, r, List.of()) < r - .8) continue;
                hit.add(p.getUUID());
                if (BossAnswers.spared(p, DODGE)) continue;
                him.strike(p, ROUND_HURT, false);
                push(p, polar(bar + (now == 0 ? 1 : -1) * Math.PI / 2, .8).add(0, .42, 0));
                sound(p.position(), SoundEvents.TRIDENT_HIT, 1, .6F);
            }
        }
        if (age >= act.length) { round = -round; double at = light.angle(); lampTo(at, 0, HALF, bright(), 1); rests(40); }
    }

    // ---- they find their way home by it

    private void home(List<ServerPlayer> in) {
        homeAt = clock + 700;
        // Out over the land, where the fewest of them stand.
        double best = 0, most = -1;
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6 + Math.PI / 12, near = 9;
            for (ServerPlayer p : in) near = Math.min(near, Math.abs(wrap(KeeperGeometry.angle(foot, p.position()) - a)));
            if (near > most) { most = near; best = a; }
        }
        to(KeeperAct.HOME, 0, foot.add(polar(best, WALL)));
        lampTo(best, 0, HALF * .8, bright(), 24);
        if (lens != null) lens.round(0);
        sound(foot, SoundEvents.PORTAL_TRIGGER, .8F, .6F);
        tell("home", null);
    }
    private void homes(int age) {
        turns(aim, 6);
        double a = KeeperGeometry.angle(foot, aim);
        for (int i = 0; i < COMES.length; i++) if (age == COMES[i] && standing() < MOST && (i < 2 || extra() > 0)) {
            EndbornEntity e = spawn(BlockPos.containing(foot.add(polar(a + (i - 1) * .06, WALL - 1.6))), i == 0 && part == 1 && weight > 2.5F ? EndbornEntity.Kind.HAULER : EndbornEntity.Kind.STRIDER, false);
            if (i == 1) gift(e);
        }
        if (age >= act.length) rests(30);
    }
    /** A hand on the lamp, or a power: what it takes. */
    private boolean handled(MirrorEntity glass, @Nullable ServerPlayer p, float to) {
        if (part != 1 || act == KeeperAct.DOWN || act == KeeperAct.TAKES) return false;
        if (p != null && covers(p)) return false;
        if (act != KeeperAct.HOME || age() < 12) return false;
        boolean heavy = p != null && BossLocks.has(p, NewPowers.HEAVYWEIGHT);
        if (to < glass.notches() && !heavy) return true;
        turnedOff();
        return false;
    }
    /** The lamp is shoved off its line, and whoever was on the light isn't any more. */
    private void turnedOff() {
        double now = him.lamp().angle(run.level.getGameTime());
        to(KeeperAct.GROPE, 0, null);
        lampTo(now + 1.75 * round, 0, HALF, bright(), 12);
        sound(foot, SoundEvents.ENDERMAN_TELEPORT, 1.6F, .5F);
        sound(foot, SoundEvents.GRINDSTONE_USE, 1.4F, .5F);
        if (lens != null) lens.round(0);
        tell("turned_off", null);
    }
    /** Leaves over the glass, rust in the foot of it, or a weight on it that nobody can shift: true if that is what {@code p} has just done. */
    private boolean covers(ServerPlayer p) {
        if (!BossLocks.usedWithin(p, 30)) return false;
        for (var power : List.of(NewPowers.OVERGROWTH, NewPowers.ENTROPY, NewPowers.HEAVYWEIGHT)) {
            if (!BossLocks.has(p, power) || clock < again.getOrDefault(power, 0) || power.equals(NewPowers.HEAVYWEIGHT) && (act == KeeperAct.HOME || part != 1)) continue;
            again.put(power, clock + LAMP_AGAIN);
            if (power.equals(NewPowers.HEAVYWEIGHT)) {
                // It looks where they like.
                if (act == KeeperAct.REACH || act == KeeperAct.ROUND) empty();
                lampTo(him.lamp().angle(run.level.getGameTime()) + 1.6 * round, 0, HALF, bright(), 20);
                stuckUntil = clock + 60;
            } else if (power.equals(NewPowers.OVERGROWTH) || part != 1) {
                coveredUntil = clock + (part == 1 ? COVERED : COVERED / 2);
                him.cover(power.equals(NewPowers.OVERGROWTH) ? 1 : 2);
                if (act == KeeperAct.REACH || act == KeeperAct.PULL || act == KeeperAct.BURN) empty(); else lampGoes();
            } else {
                stuckUntil = clock + STUCK;
                him.cover(2);
                if (act == KeeperAct.ROUND) empty(); else if (act == KeeperAct.WALK) lampGoes();
            }
            sound(him.holds() ? him.position() : foot, power.equals(NewPowers.OVERGROWTH) ? SoundEvents.AZALEA_LEAVES_PLACE : SoundEvents.COPPER_GRATE_BREAK, 1.6F, .6F);
            tell(power.equals(NewPowers.OVERGROWTH) ? "covered" : power.equals(NewPowers.ENTROPY) ? "stuck" : "shoved", null);
            return true;
        }
        return false;
    }

    // ---- the long hook

    private void pull(Sight s) {
        target = s.of;
        Vec3 at = floor(s.at);
        to(KeeperAct.PULL, paced(HOOK), at);
        lampTo(0, 0, HALF_HELD * .8, bright(), EASES);
        sound(at, SoundEvents.BEACON_AMBIENT, 2, 1.8F);
        tell("pull", null);
    }
    private void pulls(List<ServerPlayer> in, int age) {
        turns(aim, 6);
        if (target == null || !in.contains(target)) { empty(); return; }
        List<Vec3> between = new ArrayList<>();
        for (Sight s : sights(in)) if (s.of != target) between.add(s.at);
        Light light = him.light(0);
        if (age > 6) blocked = light.power() < .3 || !clear(run.level, light.from(), target.position(), between) ? blocked + 1 : 0;
        if (blocked >= 10) { empty(); return; }
        if (age < windup) return;
        if (flat(target.position(), aim) > SLIPS || target.getY() > foot.y + .6 || BossAnswers.spared(target, DODGE) || BossLocks.has(target, NewPowers.WORLDWALKING) && BossLocks.usedWithin(target, 20)) {
            sound(aim, SoundEvents.TRIDENT_HIT_GROUND, 1.4F, .5F);
            empty();
            return;
        }
        sound(aim, SoundEvents.CHAIN_PLACE, 1.6F, .5F);
        to(KeeperAct.STAMP, 0, floor(him.position().add(polar(KeeperGeometry.angle(him.getYRot()), 1.7))));
    }
    private void stamps(List<ServerPlayer> in, int age) {
        if (target != null && in.contains(target)) {
            if (age < THROUGH) { target.setDeltaMovement(0, 0, 0); target.hurtMarked = true; }
            if (age == THROUGH) {
                run.level.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY() + 1, target.getZ(), 20, .3, .6, .3, .05);
                target.teleportTo(run.level, aim.x, aim.y, aim.z, target.getYRot(), target.getXRot());
                target.setDeltaMovement(Vec3.ZERO);
                Dungeons.rightly(target, aim);
                sound(aim, SoundEvents.ENDERMAN_TELEPORT, 1.4F, .6F);
                Telegraphs.circle(run.level, aim, STRIKE, STAMPS - THROUGH);
            }
        }
        if (age == STAMPS) {
            lands(in, aim, STRIKE, STAMP_HURT, .5);
            sound(aim, SoundEvents.GENERIC_BIG_FALL, 1.8F, .5F);
            CameraShakePayload.sendAround(run.level, aim, 10, .35F, 6);
        }
        if (age >= act.length) rests(20);
    }

    // ---- his own face

    /** His light has come back to him, off a mirror or off somebody who can turn it. */
    private boolean sentBack(List<ServerPlayer> in) {
        if (part == 3) return false;
        Light light = him.light(0);
        boolean seen = light.power() > .3 && clock > 60;
        List<Vec3> people = in.stream().map(Entity::position).toList();
        for (int i = 0; i < mirrors.length; i++) {
            MirrorEntity m = mirrors[i];
            if (m == null || m.isRemoved() || m.spent()) continue;
            if (!m.turnedRound()) { turnedAt[i] = clock; continue; }
            // It swings back by itself, if the light takes too long.
            if (clock - turnedAt[i] > STAYS_TURNED) { m.round(0); turnedAt[i] = clock; continue; }
            if (!seen || light.off(m.position()) > light.half() || !clear(run.level, light.from(), m.position(), people.stream().filter(p -> flat(p, m.position()) > 1.6).toList())) continue;
            glass = m;
            faces(m.position());
            return true;
        }
        if (seen && clock >= faceAt) for (ServerPlayer p : in) {
            if (lit.getOrDefault(p.getId(), 0) < 1 || !BossLocks.usedWithin(p, 6) || !BossLocks.has(p, NewPowers.WORLDWALKING) && !BossLocks.has(p, NewPowers.AURORA)) continue;
            faceAt = clock + POWER_AGAIN;
            glass = null;
            faces(p.position());
            return true;
        }
        return false;
    }
    private void faces(Vec3 at) {
        to(KeeperAct.FACE, 0, floor(at));
        if (part == 1) lampTo(KeeperGeometry.angle(foot, at), 0, HALF, bright(), EASES); else lampTo(0, 0, HALF, bright(), EASES);
        sound(at, SoundEvents.AMETHYST_BLOCK_RESONATE, 2.5F, .5F);
        sound(him.position(), SoundEvents.ENDERMAN_STARE, 1.6F, .4F);
        tell("face", null);
    }
    private void faces(int age) {
        turns(aim, 14);
        if (age == act.length - 6) {
            if (glass != null) { glass.spend(true); sound(glass.position(), SoundEvents.GLASS_BREAK, 2, .6F); }
            CameraShakePayload.sendAround(run.level, him.position(), 16, .3F, 6);
        }
        if (age >= act.length) rests(34);
    }

    // ---- he takes it out, and carries it

    private void takes(int age) {
        Vec3 by = foot.add(polar(KeeperGeometry.angle(foot, him.position()), 2.1));
        if (age < GRIPS - 6) { if (flat(him.position(), by) > .12) walks(by, .13, 14); else turns(foot, 14); }
        else if (age < LIFTS + 10) turns(foot, 14);
        if (age == GRIPS) sound(foot, SoundEvents.COPPER_TRAPDOOR_OPEN, 2, .5F);
        if (age == LIFTS) {
            part = 2;
            him.part(2);
            him.holds(true);
            if (lens != null) { lens.discard(); lens = null; }
            lights(7);
            lampTo(0, 0, HALF_HELD, bright(), 10);
            sound(foot, SoundEvents.CONDUIT_DEACTIVATE, 2, .6F);
            sound(foot, SoundEvents.CHAIN_BREAK, 2, .5F);
            CameraShakePayload.sendAround(run.level, foot, 24, .45F, 12);
        }
        if (age == LIFTS + 26) { sound(him.position(), SoundEvents.BEACON_ACTIVATE, 1.6F, .7F); say("keeper.part.2"); }
        if (age >= act.length) { burnAt = clock + 220; turnsAt = clock + 60; coveredUntil = Math.min(coveredUntil, clock); rests(16); }
    }

    // ---- burning glass

    private void burn(Sight s) {
        burnAt = clock + 460;
        target = s.of;
        point = floor(s.at).add(floor(him.position()).subtract(floor(s.at)).normalize().scale(2.2));
        drank = 0;
        to(KeeperAct.BURN, 0, point);
        lampTo(0, 0, CLOSED, bright(), 20);
        sound(him.position(), SoundEvents.BEACON_AMBIENT, 2, 2);
        tell("burn", null);
    }
    private void points(List<ServerPlayer> in, int age) {
        turns(aim, 7);
        if (age >= BURN_STARTS && age < BURN_STOPS) {
            if (target == null || !in.contains(target)) target = in.stream().min(Comparator.comparingDouble(p -> flat(p.position(), point))).orElse(null);
            if (target == null) return;
            Vec3 way = floor(target.position()).subtract(point);
            double d = way.length();
            if (d > .05) point = point.add(way.scale(Math.min(1, POINT_SPEED / d)));
            Vec3 from = him.lens(0).with(Direction.Axis.Y, foot.y);
            double out = flat(from, point), a = KeeperGeometry.angle(from, point), r = far(run.level, from, a, out, in.stream().filter(p -> flat(p.position(), point) > .9).map(Entity::position).toList());
            boolean stopped = r < out - .5;
            Vec3 at = stopped ? from.add(polar(a, r)) : point;
            for (ServerPlayer p : in) {
                if (flat(p.position(), at) > POINT || p.getY() > foot.y + 2.5) continue;
                if (BossLocks.has(p, NewPowers.SUNBORN)) {
                    // They have been waiting all night for somebody to do exactly this.
                    if (learned) { goesWide(); return; }
                    Daylight.DAYLIGHT.give(p, Daylight.DAYLIGHT.capacity(p) * .016, true);
                    if (++drank == 1) { sound(p.position(), SoundEvents.BEACON_POWER_SELECT, 1.4F, 1.4F); tell("drinks", null); }
                    if (drank >= DRINKS) { learned = true; goesWide(); return; }
                } else if (age % 10 == 0 && !BossAnswers.spared(p, DODGE)) { him.strike(p, POINT_HURT, false); p.igniteForSeconds(2); }
            }
            if (!stopped && age % 3 == 0) {
                burning.add(new Burning(at, clock + BURNS_ON));
                SetPiecePayload.sendSeeded(run.level, Piece.KEEPER_BURN, at, at, 1, null, 0, BURNS_ON);
            }
            if (age % 2 == 0) { aim = at; him.aims(at); }
            if (age % 8 == 0) sound(at, SoundEvents.LAVA_EXTINGUISH, .5F, 1.6F);
        }
        if (age == BURN_STOPS) lampTo(0, 0, HALF_HELD, bright(), 14);
        if (age >= act.length) rests(20);
    }
    /** He has understood who that was, and lets it go wide. */
    private void goesWide() { to(KeeperAct.GROPE, 0, null); lampGoes(); sound(him.position(), SoundEvents.ENDERMAN_AMBIENT, 1.6F, .5F); }
    /** What it has crossed goes on burning. */
    private void burns(List<ServerPlayer> in) {
        burning.removeIf(b -> clock > b.until);
        if (burning.isEmpty() || clock % 10 != 0) return;
        for (ServerPlayer p : in) if (!BossLocks.has(p, NewPowers.SUNBORN) && p.getY() < foot.y + .6 && burning.stream().anyMatch(b -> flat(b.at, p.position()) < .8)) { him.strike(p, TRAIL_HURT, false); p.igniteForSeconds(1); }
    }

    // ---- the pole right round himself, and straight down

    private void swings(List<ServerPlayer> in, int age) {
        if (age == windup) {
            sound(him.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 2, .5F);
            for (ServerPlayer p : in) {
                if (flat(p.position(), him.position()) > SWING || p.getY() > foot.y + JUMPED || BossAnswers.spared(p, DODGE)) continue;
                him.strike(p, SWING_HURT, false);
                push(p, p.position().subtract(him.position()).multiply(1, 0, 1).normalize().scale(.9).add(0, .36, 0));
            }
        }
        if (age >= act.length(windup)) rests(14);
    }
    private void snuffs(int age) {
        if (age == 6) lampTo(0, 0, HALF_HELD, 0, SNUFFS - 6);
        if (age == SNUFFS) {
            lights(0);
            sound(him.position(), SoundEvents.FIRE_EXTINGUISH, 2, .5F);
            sound(him.position(), SoundEvents.CONDUIT_DEACTIVATE, 2, .5F);
            say(sun(fighters()) == null ? "keeper.part.3_alone" : "keeper.part.3");
        }
        if (age >= act.length) rests(10);
    }
    /** The third part: after whatever is lit, and with nothing lit he stands and feels about. */
    private void hunts(List<ServerPlayer> in, @Nullable Sight best) {
        if (rest > 0) rest--;
        if (best == null) {
            if (dark > 14 && act == KeeperAct.WALK) to(KeeperAct.FEEL, 0, null);
            return;
        }
        if (act == KeeperAct.FEEL) { to(KeeperAct.WALK, 0, null); rest = Math.max(rest, 10); }
        double far = flat(best.at, him.position());
        if (far > STRIKE_FAR) { walks(best.at, WALKS[2], 7); return; }
        turns(best.at, 9);
        if (rest > 0) return;
        Vec3 at = floor(shown(best));
        to(KeeperAct.STRIKE, paced(STRIKE_LANDS), at);
        Telegraphs.circle(run.level, at, STRIKE, windup);
        sound(him.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), 1, .6F);
    }
    private void strikes(List<ServerPlayer> in, int age) {
        if (age < windup - 4) turns(aim, 9);
        if (age == windup) {
            lands(in, aim, STRIKE, STRIKE_HURT, .4);
            sound(aim, SoundEvents.ANVIL_LAND, 1.3F, .55F);
            CameraShakePayload.sendAround(run.level, aim, 10, .3F, 6);
        }
        if (age >= act.length(windup)) rests(16);
    }

    // ------------------------------------------------------------------
    // What is done to him
    // ------------------------------------------------------------------

    boolean hurt(DamageSource source, float amount) {
        if (BossGear.unstoppable(source)) { if (act != KeeperAct.DOWN) falls(); return true; }
        if (act == KeeperAct.DOWN || act == KeeperAct.TAKES || clock < 52) return false;
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.FLY_INTO_WALL)
                || source.is(DamageTypeTags.IS_FIRE) && source.getEntity() == null) return false;
        Entity by = source.getEntity();
        // Nothing thrown in through the glass.
        if (by instanceof Player && flat(by.position(), foot) > WALL + 2) return false;
        boolean plain = BossLocks.plain(source);
        if (by instanceof ServerPlayer p) {
            struckOut.put(p.getUUID(), clock);
            if (!plain && part == 2) covers(p);
        }
        amount *= act.open * (plain ? PLAIN : 1);
        if (!(by instanceof Player) && !(by instanceof CompanionEntity)) amount = Math.min(amount, NON_PLAYER_CAP);
        if (plain) gear.plainBlow(clock, amount, him.getMaxHealth() * SECOND_CAP);
        float cap = gear.cap(source), max = him.getMaxHealth();
        amount = Math.min(amount, Math.max(HIT_FLOOR * cap, max * HIT_CAP * cap));
        while (!recent.isEmpty() && clock - recent.peekFirst()[0] >= 20) recent.removeFirst();
        float sum = 0;
        for (float[] r : recent) sum += r[1];
        if (!recent.isEmpty()) amount = Math.min(amount, max * SECOND_CAP * cap - sum);
        if (amount <= 0) return false;
        recent.addLast(new float[] {clock, amount});
        lastHurt = clock;
        float gate = part == 1 ? max * PART_TWO : part == 2 ? max * PART_THREE : 1;
        amount = Math.min(amount, him.getHealth() - gate);
        if (amount > 0 && !him.take(source, amount)) return false;
        if (him.getHealth() <= gate + .5F) next();
        return true;
    }
    private void next() {
        burning.clear();
        if (part == 1) {
            to(KeeperAct.TAKES, 0, null);
            lampTo(him.lamp().angle(run.level.getGameTime()), 0, HALF, bright(), EASES);
            coveredUntil = Math.min(coveredUntil, clock);
            stuckUntil = Math.min(stuckUntil, clock);
            him.cover(0);
        } else if (part == 2) {
            part = 3;
            him.part(3);
            coveredUntil = stuckUntil = 0;
            him.cover(0);
            to(KeeperAct.SNUFF, 0, null);
        } else falls();
    }
    /** He doesn't fall. He gets to the glass by feel, and sits down in front of it ({@code reborn/Morning} has the film). */
    private void falls() {
        for (EndbornEntity e : List.copyOf(foes)) e.discard();
        foes.clear();
        bar.removeAllPlayers();
        him.setHealth(1);
        him.shines(null, 0);
        him.cover(0);
        if (lens != null) { lens.discard(); lens = null; }
        him.part(3);
        him.holds(false);
        part = 3;
        lampTo(0, 0, HALF, 0, 6);
        Vec3 to = foot.add(Morning.SEAT);
        him.moveTo(to.x, to.y, to.z, -90, 0);
        him.face(-90);
        to(KeeperAct.DOWN, 0, null);
        lights(4);
        sound(him.position(), SoundEvents.ENDERMAN_DEATH, 1, .4F);
        beat = winners();
        Morning.begin(run, beat);
    }
    private boolean ends() {
        if (!Morning.tick()) return false;
        Lighthouse.beaten(run, foot.add(WALL - 1.6, 0, 1.2), winners());
        // (And whoever's game dropped out of the film.)
        Reborn.credit(run.level.getServer(), beat, Deed.KEEPER);
        return true;
    }
    /** Who has beaten him: everyone up here as he goes, and whoever fought him and is about. */
    private List<ServerPlayer> winners() {
        List<ServerPlayer> out = new ArrayList<>(run.fighters(room));
        for (UUID id : run.fought())
            if (run.level.getEntity(id) instanceof ServerPlayer p && !out.contains(p) && p.isAlive() && !p.isSpectator() && p.distanceToSqr(him) < 128 * 128) out.add(p);
        return out;
    }

    // ------------------------------------------------------------------
    // Small things
    // ------------------------------------------------------------------

    @Override public void stop() {
        super.stop();
        bar.removeAllPlayers();
        for (MirrorEntity m : mirrors) if (m != null) m.discard();
        if (lens != null) lens.discard();
        if (!him.isRemoved()) him.discard();
        lights(3);
        if (act == KeeperAct.DOWN && !over) Morning.stop();
    }
    /** How light it is up there by itself: enough to see your feet by, until he puts it out. */
    private void lights(int level) { dim(run, level); }
    public static void dim(Run run, int level) {
        Sealed.working(() -> {
            for (int[] d : new int[][] {{0, 5, 0, 4}, {5, 3, 0, 0}, {-5, 3, 0, 0}, {0, 3, 5, 0}, {0, 3, -5, 0}}) {
                BlockPos at = run.world(LighthouseGeometry.CX + d[0], LighthouseGeometry.LAMP + 1 + d[1], LighthouseGeometry.CZ + d[2]);
                var was = run.level.getBlockState(at);
                if (was.isAir() || was.is(Blocks.LIGHT)) run.level.setBlock(at, level <= 0 ? Blocks.AIR.defaultBlockState() : Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, Math.min(15, level + d[3])), Block.UPDATE_ALL);
            }
        });
    }
    private void bars(List<ServerPlayer> in) {
        bar.setProgress(Mth.clamp(him.getHealth() / him.getMaxHealth(), 0, 1));
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!in.contains(p)) bar.removePlayer(p);
        if (act != KeeperAct.DOWN) for (ServerPlayer p : in) bar.addPlayer(p);
    }
    private static void push(ServerPlayer p, Vec3 v) { p.setDeltaMovement(v); p.hurtMarked = true; }
    private void sound(Vec3 at, SoundEvent s, float volume, float pitch) { run.level.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch); }
    /** Once in a fight, to everybody up here or to {@code only}. */
    private void tell(String key, @Nullable ServerPlayer only) {
        if (!told.add(key)) return;
        if (only == null) say("keeper." + key);
        else only.displayClientMessage(Component.translatable("dungeon.heroesevolved.lighthouse.keeper." + key).withStyle(ChatFormatting.GOLD), true);
    }

    @Override public String describe() {
        return String.format(Locale.ROOT, "The keeper, part %d of 3: %.0f of %.0f health, %s, %d fighting him, %d Endborn, rematch tier %d. %s", part, him.getHealth(), him.getMaxHealth(), act.name().toLowerCase(Locale.ROOT),
                fighters().size(), standing(), tier, gear.describe(fighters()));
    }

    // ------------------------------------------------------------------
    // For the console, tests and previews
    // ------------------------------------------------------------------

    /** The fight going on up there, or null. */
    public static @Nullable KeeperFight of(@Nullable Run run) { return run != null && run.fight() instanceof KeeperFight f ? f : null; }
    /** He thinks of nothing by himself: only what {@link #cast} starts. */
    public void stage(boolean now) { staged = now; }
    /** Past the dark he begins in: the lamp is lit. */
    public void wakes() { if (clock < 90) { clock = 90; lampGoes(); } rest = 0; }
    /** He is at {@code at}, turned that way, at nothing; nothing burns, and the lamp looks {@code lamp} (staged: it stays there, or goes on round at {@code turns} a tick). */
    public void stands(Vec3 at, double facing, double lamp, double turns) {
        burning.clear();
        coveredUntil = stuckUntil = rest = 0;
        // Nor is anything great of his due: he would call somebody up the light before he looked round.
        homeAt = Math.max(homeAt, clock + 200);
        roundAt = Math.max(roundAt, clock + 200);
        him.cover(0);
        him.teleportTo(at.x, at.y, at.z);
        him.face(KeeperGeometry.yaw(facing));
        lit.clear();
        for (MirrorEntity m : mirrors) if (!m.spent()) m.round(0);
        to(KeeperAct.WALK, 0, null);
        lampTo(lamp, part == 1 ? turns : 0, part == 1 ? HALF : HALF_HELD, part == 3 ? 0 : 1, 1);
    }
    /** On to his next part. */
    public void nextPart() {
        if (act == KeeperAct.DOWN || act == KeeperAct.TAKES) return;
        him.setHealth(part == 1 ? him.getMaxHealth() * PART_TWO : part == 2 ? him.getMaxHealth() * PART_THREE : 1);
        next();
    }
    /** He starts {@code what} now, at {@code p}: whether he can. */
    public boolean cast(KeeperAct what, ServerPlayer p) {
        if (act == KeeperAct.DOWN || act == KeeperAct.TAKES || !fighters().contains(p)) return false;
        Sight s = new Sight(p.position(), p, p, p.getId());
        switch (what) {
            case REACH -> { if (part == 3) return false; reach(s); }
            case ROUND -> { if (part != 1) return false; to(what, 0, null); lampTo(him.lamp().angle(run.level.getGameTime()), 0, HALF, bright(), 10); }
            case HOME -> { if (part != 1) return false; home(fighters()); }
            case PULL -> { if (part != 2) return false; pull(s); }
            case BURN -> { if (part != 2) return false; burn(s); }
            case FACE -> { if (part == 3) return false; glass = null; faces(p.position()); }
            case SWING -> to(what, SWING_LANDS, him.position());
            case STRIKE -> to(what, STRIKE_LANDS, floor(p.position()));
            case BLIND -> { if (part != 3) return false; to(what, 0, p.position()); }
            default -> { return false; }
        }
        return true;
    }
}
