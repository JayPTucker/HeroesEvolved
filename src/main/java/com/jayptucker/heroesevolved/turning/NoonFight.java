package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.BossRematch;
import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.data.LifelongFlags;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.outpost.Meridian;
import com.jayptucker.heroesevolved.outpost.MeridianGuard;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.TimeFlow;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Noon at Noonday (docs/the-director.md): the masts answer, a dome of aurora goes up over the yard and the flare comes down on
 * it, and the Director comes out for the only thing that can turn it: the people who fell out of the sky. Beaten, he leaves
 * them the rest: two rings, the field and the light, filled with whatever powers they have until the flare goes back.
 * One at a time in a world ({@link Turning} starts it). Nothing of it is saved: a world that stops in the middle starts it
 * again at the ring, past him if he has been beaten.
 *
 * <p>In Volume Two, Chapter One he is fought first of all for the way in ({@link Why#STORY}, {@code reborn/Yard}): no masts have
 * been turned and nothing is falling yet, so there is no dome and no push, and the mirrors take their light from the big one on
 * his tower.</p>
 */
public final class NoonFight {
    /** Set on a player for good once they have been given his Glass. */
    private static final String GLASS_FLAG = "noon_glass";
    /** Whoever is this near its middle is there for it, under the dome or not. */
    private static final double ROUND = 64;

    public enum Stage { RISING, FIGHT, DYING, PUSH, FINISH }
    /** What he is fought for: the flare; the way into Noonday, in the story; or its own sake, with the Noon Glass. */
    public enum Why { TURNING, STORY, AGAIN }

    final ServerLevel level;
    final OutpostStructure.Site site;
    /** Fought again for its own sake, with the Noon Glass; or in the story, for the way in: no push after either. */
    final boolean again, story;
    final BossGear.Read gear = new BossGear.Read();
    Stage stage = Stage.RISING;
    /** Ticks in this stage, and since he came out. */
    int age, clock;
    @Nullable DirectorEntity director;
    final List<NoonMirror> mirrors = new ArrayList<>();
    private final List<MeridianGuard> guards = new ArrayList<>();
    int phase = 1, rest = 40, reel, spent, change, noonAt = 420, flashAt = 200, wickAt, wickLeft, wickDark;
    NoonMoves.@Nullable Cast cast;
    NoonMoves.@Nullable Move last;
    @Nullable ServerPlayer wick;
    private int empty, mirrorsAt = -1, lastHurt, tier, said = -400;
    private float average = 1, weight = 1;
    private final Map<UUID, Float> strengths = new HashMap<>();
    /** Everyone who has been under the dome, and players no list of the level's holds (tests). */
    private final Set<UUID> party = new HashSet<>();
    private final Set<ServerPlayer> guests = new LinkedHashSet<>();
    private final Set<UUID> toldPlain = new HashSet<>();
    /** In the story, whoever has been carried out, and the world's tick they may come back at. */
    private final Map<UUID, Long> carried = new HashMap<>();
    private final ArrayDeque<float[]> recent = new ArrayDeque<>();
    private @Nullable DamageSource killing;
    /** The field and the light, 0 to 1. */
    float field, light;
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("turning.heroesevolved.director.1"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
    private final ServerBossEvent fieldBar = new ServerBossEvent(Component.translatable("turning.heroesevolved.field"), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
    private final ServerBossEvent lightBar = new ServerBossEvent(Component.translatable("turning.heroesevolved.light"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);

    private static @Nullable NoonFight now;

    private NoonFight(ServerLevel level, OutpostStructure.Site site, Why why) { this.level = level; this.site = site; again = why == Why.AGAIN; story = why == Why.STORY; }

    /** The one going on now, or null. */
    public static @Nullable NoonFight now() { return now; }
    public Stage stage() { return stage; }
    public int phase() { return phase; }
    public @Nullable DirectorEntity director() { return director; }
    public List<NoonMirror> mirrors() { return List.copyOf(mirrors); }
    public float field() { return field; }
    public float light() { return light; }
    public int age() { return age; }
    public OutpostStructure.Site site() { return site; }
    /** Whether the one going on now is the story's. */
    public static boolean story() { return now != null && now.story; }

    // ------------------------------------------------------------------
    // Starting and stopping
    // ------------------------------------------------------------------

    /** The masts answer: the dome rises over {@code site}. {@code callers} are fighting whether or not the level lists them. */
    static NoonFight begin(ServerLevel level, OutpostStructure.Site site, Collection<ServerPlayer> callers, Why why) {
        if (now != null) now.close();
        NoonFight f = now = new NoonFight(level, site, why);
        for (ServerPlayer p : callers) { f.party.add(p.getUUID()); if (!level.players().contains(p)) f.guests.add(p); }
        for (MeridianGuard g : f.nearGuards()) g.standDown();
        if (f.story) {
            f.sound(NoonGeometry.at(site, NoonGeometry.DOORS), SoundEvents.BELL_BLOCK, 4, .5F);
            Turning.sync(level.getServer());
            return f;
        }
        f.sound(NoonGeometry.centre(site), SoundEvents.BEACON_ACTIVATE, 4, .6F);
        f.sound(NoonGeometry.centre(site), SoundEvents.CONDUIT_ACTIVATE, 4, .7F);
        // MUSIC HOOK (the user's own theme): the dome going up, then one loop for each of his phases (change()).
        Neighbour.radio(f.fighters(), f.past() ? "There it goes! It's going up! And nobody's there to stop you this time! Field on the left of the line, light on the right!"
                : "That's it, that's them, all three, I can hear them from here! It's going up! Don't go outside of it, whatever you do, the flare's coming down on the other side!");
        Turning.sync(level.getServer());
        return f;
    }

    /** The story's ({@code reborn/Yard}): he comes out to bar the way. */
    public static void bar(ServerLevel level, OutpostStructure.Site site, Collection<ServerPlayer> callers) { begin(level, site, callers, Why.STORY); }

    /** Whether he is already dealt with, and this is only the push. */
    private boolean past() { return !again && !story && TurningData.get(level.getServer()).beaten > 0; }

    /** It is over, however it went: the dome is down and everything of it is gone. */
    void close() {
        if (now == this) now = null;
        cast = null;
        if (director != null && !director.isRemoved()) director.discard();
        mirrors.forEach(Entity::discard);
        mirrors.clear();
        guards.forEach(Entity::discard);
        guards.clear();
        bar.removeAllPlayers(); fieldBar.removeAllPlayers(); lightBar.removeAllPlayers();
        Turning.sync(level.getServer());
    }
    public static void stop() { if (now != null) now.close(); now = null; }

    boolean owns(Entity e) { return now == this && (e == director || mirrors.contains(e)); }
    boolean fighting() { return now == this && stage == Stage.FIGHT && change <= 0; }

    // ------------------------------------------------------------------
    // Who is in it
    // ------------------------------------------------------------------

    /** Everyone alive under the dome. */
    public List<ServerPlayer> fighters() {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (in(p)) out.add(p);
        for (ServerPlayer p : guests) if (in(p) && !out.contains(p)) out.add(p);
        return out;
    }
    /** Whether {@code p} is at the one going on now, under the dome or just outside it, whatever has become of them. */
    static boolean near(ServerPlayer p) { return now != null && now.level == p.level() && NoonGeometry.flat(p.position(), NoonGeometry.centre(now.site)) < ROUND; }
    private boolean in(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isRemoved() && p.level() == level && NoonGeometry.flat(p.position(), NoonGeometry.centre(site)) <= NoonGeometry.DOME + 1
                && Math.abs(p.getY() - NoonGeometry.centre(site).y) < 24 && carried.getOrDefault(p.getUUID(), 0L) <= level.getGameTime();
    }
    /** Everybody of the level's, and those no list of it holds. */
    private List<ServerPlayer> everyone() {
        List<ServerPlayer> all = new ArrayList<>(level.players());
        for (ServerPlayer g : guests) if (!all.contains(g)) all.add(g);
        return all;
    }
    /** Whoever has his Glass coming: everyone there at the end; and in the story whoever fought him and is near, on their feet or carried out. */
    private List<ServerPlayer> winners() {
        List<ServerPlayer> out = fighters();
        if (story) for (ServerPlayer p : everyone()) if (!out.contains(p) && party.contains(p.getUUID()) && p.isAlive() && !p.isSpectator() && p.level() == level
                && NoonGeometry.flat(p.position(), NoonGeometry.centre(site)) < ROUND) out.add(p);
        return out;
    }

    // ---- in the story nobody dies of him

    /** {@code p} would have died in the story's fight: they are out of it for a while instead. False if it is none of its business. */
    public static boolean carry(ServerPlayer p) {
        NoonFight f = now;
        if (f == null || !f.story || p.level() != f.level || !f.party.contains(p.getUUID()) || NoonGeometry.flat(p.position(), NoonGeometry.centre(f.site)) > NoonGeometry.DOME + 24) return false;
        f.carried.put(p.getUUID(), f.level.getGameTime() + NoonGeometry.CARRIED);
        return true;
    }
    /** Ticks until {@code p}, who was carried out, may go back in: 0 the moment they may, and -1 for anyone else. */
    public static int breath(ServerPlayer p) {
        NoonFight f = now;
        Long until = f == null ? null : f.carried.get(p.getUUID());
        if (until == null) return -1;
        int left = (int) (until - f.level.getGameTime());
        if (left <= 0) f.carried.remove(p.getUUID());
        return Math.max(0, left);
    }
    /** Whether {@code p} is one of those it is for, and so none of the guards' business while he holds them back. */
    public static boolean truce(Player p) {
        NoonFight f = now;
        return f != null && f.party.contains(p.getUUID()) && (f.stage != Stage.FIGHT || f.phase == 1);
    }
    /** Under the dome the flare doesn't reach anyone ({@code flare/SolarFlare}). */
    public static boolean sheltered(Entity p) {
        NoonFight f = now;
        return f != null && !f.story && p.level() == f.level && NoonGeometry.flat(p.position(), NoonGeometry.centre(f.site)) <= NoonGeometry.DOME + 2;
    }

    float blows() { return BossScaling.blowScale(average) * BossRematch.blows(tier) * (1 + .15F * (phase - 1)); }
    float windupScale() { return BossScaling.windupScale(average); }

    private void size() {
        List<ServerPlayer> in = fighters();
        for (ServerPlayer p : in) {
            party.add(p.getUUID());
            strengths.merge(p.getUUID(), BossScaling.strength(p, NoonGeometry.BASELINE), Math::max);
        }
        BossScaling.companions(in, strengths);
        weight = 0;
        for (float s : strengths.values()) weight += s;
        weight = Math.max(.5F, weight);
        float sum = 0;
        for (ServerPlayer p : in) sum += BossScaling.strength(p, NoonGeometry.BASELINE);
        average = in.isEmpty() ? average : sum / in.size();
        tier = Math.max(tier, BossRematch.tier(in, BossRematch.Boss.DIRECTOR));
        if (director == null) return;
        double health = NoonGeometry.HEALTH * BossScaling.healthScale(weight) * BossRematch.health(tier);
        var attribute = director.getAttribute(Attributes.MAX_HEALTH);
        if (attribute == null || health <= attribute.getValue() && clock > 0) return;
        float share = director.getHealth() / Math.max(1, director.getMaxHealth());
        attribute.setBaseValue(health);
        director.setHealth((float) health * share);
    }

    // ------------------------------------------------------------------
    // Each tick
    // ------------------------------------------------------------------

    static void tick() { if (now != null) now.step(); }

    /** Whether bent time holds it: he stands in it, so his fight waits for him. */
    private boolean held() {
        Vec3 at = director != null ? director.position() : NoonGeometry.centre(site);
        return TimeFlow.skips(level, BlockPos.containing(at));
    }

    void step() {
        if (held()) return;
        age++;
        List<ServerPlayer> in = fighters();
        if (age % 10 == 0) { bars(in); Turning.sync(level.getServer()); }
        if (age % 20 == 0) size();
        if (stage != Stage.FINISH && stage != Stage.DYING) {
            empty = in.isEmpty() ? empty + 1 : 0;
            if (empty > NoonGeometry.EMPTY) { lost(); return; }
        }
        edge();
        switch (stage) {
            case RISING -> rising(in);
            case FIGHT -> fight(in);
            case DYING -> dying();
            case PUSH -> push(in);
            case FINISH -> finish();
        }
    }

    private void to(Stage next) { stage = next; age = 0; Turning.sync(level.getServer()); }

    /** The flare comes down all round the dome: outside it anyone who has been in this burns, and is told to come back. */
    private void edge() {
        if (age % 10 != 5 || stage == Stage.FINISH || stage == Stage.RISING || story && stage != Stage.FIGHT) return;
        Vec3 c = NoonGeometry.centre(site);
        for (ServerPlayer p : everyone()) {
            double d = NoonGeometry.flat(p.position(), c);
            if (!party.contains(p.getUUID()) || p.isSpectator() || p.isCreative() || !p.isAlive() || p.level() != level || d <= NoonGeometry.DOME + .5 || d > NoonGeometry.DOME + 24) continue;
            if (story) { if (!carried.containsKey(p.getUUID())) tell(p, "warn.yard"); continue; }
            tell(p, "warn.outside");
            p.hurt(flare(), 3);
            p.igniteForSeconds(2);
        }
    }
    private DamageSource flare() { return com.jayptucker.heroesevolved.hazard.HazardDamage.source(level, com.jayptucker.heroesevolved.hazard.HazardDamage.SOLAR_FLARE); }

    private void rising(List<ServerPlayer> in) {
        if (past()) {
            if (age >= NoonGeometry.RISE / 2) startPush();
            return;
        }
        if (age == 30) appear();
        if (age == 40 && story) line("That's far enough. I watched you come down. All of you. I wrote down the hour.");
        else if (age == 40) line(again ? "You kept it, then. The Glass. Let us see whether you ever learned to hold it." : "Two hundred and eleven times I ran it. Two hundred and eleven times, the light comes down.");
        if (age == NoonGeometry.RISE - 20 && story) line("Everything that is wrong with that sky came in behind you. So it can go back into you.");
        else if (age == NoonGeometry.RISE - 20 && !again) line("Then you fell out of the sky, and it came in after you. So it can go back into you.");
        if (director != null && age > 32) {
            Vec3 to = NoonGeometry.centre(site).add(site.point(NoonGeometry.CX, NoonGeometry.FLOOR, NoonGeometry.CZ + 5).subtract(NoonGeometry.centre(site)));
            if (age % 10 == 0) director.getNavigation().moveTo(to.x, to.y, to.z, .8);
        }
        if (age < NoonGeometry.RISE) return;
        size();
        raise();
        to(Stage.FIGHT);
        lastHurt = 0;
    }

    /** He comes out of his own front door. */
    private void appear() {
        DirectorEntity d = ModEntities.DIRECTOR.get().create(level);
        if (d == null) { close(); return; }
        d.fight = this;
        director = d;
        Vec3 at = ground(NoonGeometry.at(site, NoonGeometry.DOORS));
        d.moveTo(at.x, at.y, at.z, 0, 0);
        d.arm();
        NoonMoves.face(d, NoonMoves.level(NoonGeometry.centre(site).subtract(at)));
        d.getAttribute(Attributes.MAX_HEALTH).setBaseValue(NoonGeometry.HEALTH);
        d.setHealth(d.getMaxHealth());
        size();
        level.addFreshEntity(d);
        sound(at, SoundEvents.IRON_DOOR_OPEN, 1.5F, .8F);
    }

    private void fight(List<ServerPlayer> in) {
        clock++;
        gear.tick(clock);
        DirectorEntity d = director;
        if (d == null || d.isRemoved()) { lost(); return; }
        mirrors.removeIf(Entity::isRemoved);
        guards.removeIf(g -> !g.isAlive() || g.isRemoved());
        if (change > 0) { changing(); return; }
        if (phase > 1 && clock % 60 == 0) Meridian.rouse(level, guards, in);
        // Left alone, he gets his breath back, as far as this phase began.
        float full = d.getMaxHealth() * (phase == 1 ? 1 : phase == 2 ? NoonGeometry.PHASE_TWO : NoonGeometry.PHASE_THREE);
        if (clock - lastHurt > NoonGeometry.IDLE && clock % 20 == 0 && d.getHealth() < full) d.setHealth(Math.min(full, d.getHealth() + d.getMaxHealth() * NoonGeometry.IDLE_HEAL));
        if (mirrorsAt >= 0 && clock >= mirrorsAt) { mirrorsAt = -1; line(phase == 3 ? "Up! Bring them up! All of them!" : "Mirrors!"); raise(); }
        if (reel > 0) { if (--reel == 0) d.state(DirectorEntity.STANDING); return; }
        if (spent > 0) { if (--spent == 0) d.state(DirectorEntity.STANDING); return; }
        if (cast != null) { NoonMoves.tick(this); return; }
        if (in.isEmpty()) return;
        ServerPlayer target = target(in);
        NoonMoves.Move next = rest > 0 && --rest > 0 ? null : NoonMoves.choose(this, target);
        if (next != null) { NoonMoves.begin(this, next, target); return; }
        walk(target);
    }

    /** The nearest, mostly; now and then whoever thinks they are being left alone. */
    private ServerPlayer target(List<ServerPlayer> in) {
        int turn = clock / 100;
        if (in.size() > 1 && turn % 3 == 2) return in.get(turn / 3 % in.size());
        return in.stream().min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(director))).orElseThrow();
    }

    /** Toward them to use the staff, never out from under the dome. */
    private void walk(ServerPlayer target) {
        DirectorEntity d = director;
        NoonMoves.face(d, NoonMoves.level(target.position().subtract(d.position())));
        if (clock % 5 != 0) return;
        Vec3 c = NoonGeometry.centre(site), to = target.position();
        if (NoonGeometry.flat(to, c) > NoonGeometry.DOME - 3) to = c.add(NoonMoves.level(to.subtract(c)).scale(NoonGeometry.DOME - 3));
        if (NoonGeometry.flat(d.position(), c) > NoonGeometry.DOME + 2 || d.getY() < c.y - 6) { Vec3 g = ground(c); d.teleportTo(g.x, g.y, g.z); return; }
        if (NoonGeometry.flat(to, d.position()) > 2.6) d.getNavigation().moveTo(to.x, to.y, to.z, phase == 3 ? 1.35 : phase == 2 ? 1.2 : 1.05); else d.getNavigation().stop();
    }

    // ------------------------------------------------------------------
    // The mirrors
    // ------------------------------------------------------------------

    Vec3 mirrorAt(int index) { return NoonGeometry.at(site, NoonGeometry.MIRRORS[index]); }

    /** As many as this phase has, whole. */
    private void raise() {
        for (int i = 0; i < NoonGeometry.LIT[phase - 1]; i++) {
            int index = i;
            if (mirrors.stream().anyMatch(m -> m.index() == index)) continue;
            NoonMirror m = NoonMirror.raise(this, i, NoonGeometry.MIRROR_HEALTH * BossScaling.lockScale(weight));
            if (m == null) continue;
            mirrors.add(m);
            sound(m.position(), SoundEvents.PISTON_EXTEND, 1.6F, .6F);
        }
        for (ServerPlayer p : fighters()) tell(p, "warn.mirrors");
    }

    /** Whether any mirror throws its light on him now: hardly anything reaches him through it. */
    boolean shielded() { return !mirrors.isEmpty() && reel <= 0; }
    /** Whether one of them keeps the light at {@code glass} off {@code at}. */
    boolean shadow(Vec3 glass, Vec3 at) { return mirrors.stream().anyMatch(m -> NoonGeometry.shaded(glass, at, m.position())); }

    /** One is broken: its light swings off him and back through him. */
    void mirrorBroken(NoonMirror m, @Nullable ServerPlayer by) {
        mirrors.remove(m);
        DirectorEntity d = director;
        if (d == null || !fighting()) return;
        SetPiecePayload.send(level, Piece.NOON_BACKFIRE, m.glass(), d.getBoundingBox().getCenter(), 1, d);
        sound(m.position(), SoundEvents.GLASS_BREAK, 2.5F, .7F);
        sound(d.position(), SoundEvents.FIRECHARGE_USE, 1.6F, .6F);
        CameraShakePayload.sendAround(level, m.position(), 32, .35F, 8);
        NoonMoves.cancel(this);
        stagger(NoonGeometry.BACKFIRE_REEL);
        if (by != null) lose(d.damageSources().playerAttack(by), d.getMaxHealth() * NoonGeometry.BACKFIRE);
        if (mirrors.isEmpty() && mirrorsAt < 0) mirrorsAt = clock + 560;
        speak(mirrors.isEmpty() ? "You have no idea what those cost." : "Careful! That is the only way we ever had of seeing it!");
    }

    /** Somebody struck him, or one of his mirrors: he isn't being left alone. */
    void struck() { lastHurt = clock; }

    void stagger(int ticks) { reel = Math.max(reel, ticks); spent = 0; if (director != null) { director.getNavigation().stop(); director.state(DirectorEntity.REELING); } }

    /** A charged blow in the middle of it, or someone cut the line: what he was doing falls apart. */
    void concentrationBroken(@Nullable ServerPlayer by) {
        if (cast == null || director == null) return;
        NoonMoves.cancel(this);
        stagger(NoonGeometry.CONCENTRATION);
        SetPiecePayload.send(level, Piece.NOON_CRACK, director.glass(), director.glass(), 1.5F, null);
        sound(director.position(), SoundEvents.GLASS_BREAK, 1.2F, 1.6F);
        CameraShakePayload.sendAround(level, director.position(), 24, .3F, 6);
    }
    void wickOver() { wick = null; wickDark = 0; }

    // ------------------------------------------------------------------
    // Blows, his and theirs
    // ------------------------------------------------------------------

    void hit(ServerPlayer p, float amount, boolean heavy) { if (!p.isCreative() && director != null) director.strike(p, amount, heavy); }

    boolean hurt(DamageSource source, float amount) {
        DirectorEntity d = director;
        if (d == null || stage != Stage.FIGHT || change > 0) return false;
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN) || source.is(DamageTypes.CRAMMING)
                || source.is(DamageTypes.FLY_INTO_WALL) || source.is(DamageTypeTags.IS_FIRE) && source.getEntity() == null) return false;
        // Nothing thrown in from outside the dome.
        if (source.getEntity() instanceof Player p && NoonGeometry.flat(p.position(), NoonGeometry.centre(site)) > NoonGeometry.DOME + 1) return false;
        boolean charged = SylarEntity.charged(source, amount), player = source.getEntity() instanceof Player;
        if (charged && cast != null && (cast.move.breakable() && cast.age <= cast.windup || wick != null)) concentrationBroken(null);
        if (shielded()) {
            amount *= NoonGeometry.SHIELDED;
            if (source.getEntity() instanceof ServerPlayer p && toldPlain.add(p.getUUID())) tell(p, "warn.shielded");
        }
        if (BossLocks.plain(source)) amount *= NoonGeometry.PLAIN;
        if (reel > 0) amount *= NoonGeometry.REELING;
        if (spent > 0) amount *= NoonGeometry.SPENT;
        if (!player) amount = Math.min(amount, NoonGeometry.NON_PLAYER_CAP);
        if (source.getEntity() != null) {
            double far = source.getEntity().distanceTo(d);
            if (far > NoonGeometry.FALLOFF_FULL) amount *= (float) Math.max(0, 1 - (far - NoonGeometry.FALLOFF_FULL) / (NoonGeometry.FALLOFF_NONE - NoonGeometry.FALLOFF_FULL));
        }
        if (BossLocks.plain(source)) gear.plainBlow(clock, amount, d.getMaxHealth() * NoonGeometry.SECOND_CAP);
        float cap = gear.cap(source);
        amount = Math.min(amount, Math.max(NoonGeometry.HIT_FLOOR * cap, d.getMaxHealth() * NoonGeometry.HIT_CAP * cap));
        while (!recent.isEmpty() && clock - recent.peekFirst()[0] >= 20) recent.removeFirst();
        float sum = 0;
        for (float[] r : recent) sum += r[1];
        if (!recent.isEmpty()) amount = Math.min(amount, d.getMaxHealth() * NoonGeometry.SECOND_CAP * cap - sum);
        if (amount <= 0) return false;
        recent.addLast(new float[] {clock, amount});
        lastHurt = clock;
        return lose(source, amount);
    }

    /** He loses {@code amount}, no further than the next thing it brings on. */
    private boolean lose(DamageSource source, float amount) {
        DirectorEntity d = director;
        float gate = phase == 1 ? d.getMaxHealth() * NoonGeometry.PHASE_TWO : phase == 2 ? d.getMaxHealth() * NoonGeometry.PHASE_THREE : 1;
        amount = Math.min(amount, d.getHealth() - gate);
        if (amount > 0 && !d.take(source, amount)) return false;
        if (d.getHealth() > gate + .5F) return true;
        if (phase < 3) startChange(); else fall(source);
        return true;
    }

    // ------------------------------------------------------------------
    // His phases
    // ------------------------------------------------------------------

    private void startChange() {
        phase++;
        change = NoonGeometry.CHANGE;
        reel = spent = 0;
        NoonMoves.cancel(this);
        director.getNavigation().stop();
        director.phase(phase);
        director.state(DirectorEntity.CALLING);
        bar.setName(Component.translatable("turning.heroesevolved.director." + phase));
        // MUSIC HOOK: his second and third loops.
        line(phase == 2 ? "Noon, then. All of you, out here! Now!" : "It has to go somewhere! It has to go somewhere!");
        if (story) com.jayptucker.heroesevolved.reborn.Yard.radio(fighters(), phase == 2 ? "Hello? What's that noise? Is that glass? If it's a mirror and it goes bright, get behind another one! It only goes where it's pointed!"
                : "It's light, isn't it? I can hear it humming. It goes in straight lines, that's all it knows! If it's on somebody, get in front of them!");
        else Neighbour.radio(fighters(), phase == 2 ? "Get something between you and that glass when it goes bright! Anything! Get behind one of his own mirrors!"
                : "He's leaning on it! The dome's leaning! If he gets that light on somebody, get in front of it, or get in his way, or, or hit him!");
        for (ServerPlayer p : fighters()) if (p.distanceTo(director) < 8) NoonMoves.push(p, NoonMoves.level(p.position().subtract(director.position())).scale(1.2).add(0, .4, 0));
        SetPiecePayload.send(level, Piece.NOON_FLASH, director.glass(), director.glass(), 1.6F, director);
        sound(director.position(), SoundEvents.BELL_BLOCK, 3, .5F);
        sound(director.position(), SoundEvents.BEACON_POWER_SELECT, 2, .6F);
        CameraShakePayload.sendAround(level, director.position(), 40, .45F, 14);
        Turning.sync(level.getServer());
    }

    private void changing() {
        if (--change > 0) return;
        director.state(DirectorEntity.STANDING);
        mirrorsAt = -1;
        raise();
        callGuards();
        noonAt = Math.min(Math.max(noonAt, clock + 160), clock + 320);
        wickAt = clock + 60;
        rest = 20;
    }

    /** Two of them for one fighter and one more for every two after that; in the last phase only to make up the number. */
    private void callGuards() {
        int want = Math.min(5, 2 + Math.max(0, fighters().size() - 1) / 2);
        for (int i = guards.size(); i < want; i++) {
            MeridianGuard g = ModEntities.MERIDIAN_GUARD.get().create(level);
            if (g == null) return;
            Vec3 at = ground(site.point(NoonGeometry.DOORS[0] + (i % 2) * 2, NoonGeometry.FLOOR, NoonGeometry.DOORS[1] - i / 2));
            g.moveTo(at.x, at.y, at.z, 0, 0);
            g.finalizeSpawn(level, level.getCurrentDifficultyAt(g.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
            level.addFreshEntity(g);
            guards.add(g);
        }
        Meridian.rouse(level, guards, fighters());
    }
    private List<MeridianGuard> nearGuards() { return level.getEntitiesOfClass(MeridianGuard.class, new AABB(BlockPos.containing(NoonGeometry.centre(site))).inflate(48), Entity::isAlive); }

    // ------------------------------------------------------------------
    // His end
    // ------------------------------------------------------------------

    private void fall(DamageSource source) {
        killing = source;
        NoonMoves.cancel(this);
        reel = spent = 0;
        director.getNavigation().stop();
        director.setDeltaMovement(Vec3.ZERO);
        director.state(DirectorEntity.KNEELING);
        mirrors.forEach(Entity::discard);
        mirrors.clear();
        for (MeridianGuard g : nearGuards()) g.standDown();
        bar.removeAllPlayers();
        sound(director.position(), SoundEvents.BEACON_DEACTIVATE, 3, .7F);
        to(Stage.DYING);
    }

    private void dying() {
        DirectorEntity d = director;
        if (d == null) { afterHim(); return; }
        if (age == 10 && story) line("The bottom room. It came in the night, with a girl, and I locked the door on it.");
        else if (age == 10) line(again ? "Yes. ...Yes, that is how it is held." : "Two hundred and eleven. I never once put people in it.");
        if (age == 52 && !again) line("We should have told them.");
        if (age == NoonGeometry.DEATH - 34) {
            SetPiecePayload.send(level, Piece.NOON_FALL, d.position(), d.position().add(0, NoonGeometry.DOME_HIGH, 0), 1, d);
            sound(d.position(), SoundEvents.BEACON_POWER_SELECT, 3, 1.3F);
        }
        if (age < NoonGeometry.DEATH) return;
        List<ServerPlayer> in = winners();
        d.take(killing == null || killing.getEntity() == null || killing.getEntity().isRemoved() ? d.damageSources().generic() : killing, Float.MAX_VALUE);
        if (d.isAlive()) d.kill();
        d.discard();
        director = null;
        TurningData data = TurningData.get(level.getServer());
        data.beaten++;
        data.setDirty();
        for (ServerPlayer p : in) {
            BossRematch.won(p, BossRematch.Boss.DIRECTOR);
            Turning.award(p, "the_man_who_wrote_no");
            // One each, for good: his Glass, or what is left of it, thrown to whoever stands there.
            if (LifelongFlags.has(p, GLASS_FLAG)) continue;
            LifelongFlags.set(p, GLASS_FLAG);
            ItemStack glass = new ItemStack(ModItems.NOON_GLASS.get());
            if (!p.getInventory().add(glass)) p.drop(glass, false);
            p.sendSystemMessage(Component.translatable("turning.heroesevolved.glass").withStyle(ChatFormatting.GOLD));
        }
        if (story) { ServerLevel world = level; close(); com.jayptucker.heroesevolved.reborn.Yard.won(world, in); return; }
        afterHim();
    }

    private void afterHim() { if (again || story || FlareWatch.turned(level.getServer())) { close(); } else startPush(); }

    /** Everyone is down or gone: the dome comes down with nothing turned, and it can all be tried again from the ring. */
    private void lost() {
        if (story) {
            List<ServerPlayer> all = everyone().stream().filter(p -> party.contains(p.getUUID())).toList();
            sound(NoonGeometry.at(site, NoonGeometry.DOORS), SoundEvents.IRON_DOOR_CLOSE, 2, .6F);
            close();
            com.jayptucker.heroesevolved.reborn.Yard.lost(level, all);
            return;
        }
        for (ServerPlayer p : level.players()) if (party.contains(p.getUUID())) p.sendSystemMessage(Component.translatable("turning.heroesevolved.lost").withStyle(ChatFormatting.GRAY));
        close();
    }

    // ------------------------------------------------------------------
    // The push
    // ------------------------------------------------------------------

    private void startPush() {
        to(Stage.PUSH);
        field = light = 0;
        for (ServerPlayer p : fighters()) p.sendSystemMessage(Component.translatable("turning.heroesevolved.push").withStyle(ChatFormatting.YELLOW));
        Neighbour.radio(fighters(), "Now! Two rings! The one on the west is the field, that's what holds it up, and the one on the east is the light, that's what's coming through! Fill them both! Anything you've got!");
        sound(NoonGeometry.centre(site), SoundEvents.RESPAWN_ANCHOR_CHARGE, 3, .6F);
    }

    /** {@code p} used {@code power} for {@code cost}: in one of the rings, it goes into it. Whether it did. */
    static boolean used(ServerPlayer p, ResourceLocation power, int cost) {
        NoonFight f = now;
        if (f == null || f.stage != Stage.PUSH || cost <= 0 || p.level() != f.level) return false;
        int ring = f.ring(p);
        if (ring == 0) return false;
        boolean own = power.getPath().equals(ring == 1 ? "aurora" : "sunborn");
        f.feed(ring, cost * (own ? NoonGeometry.OWN : 1));
        SetPiecePayload.sendSeeded(f.level, Piece.NOON_FEED, p.getEyePosition().add(p.getLookAngle().scale(.6)).add(0, -.3, 0), NoonGeometry.tower(f.site), 1, null, 0, ring);
        f.sound(p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, ring == 1 ? .8F : 1.2F);
        return true;
    }
    /** 1 in the field's ring, 2 in the light's, 0 in neither. */
    int ring(Player p) {
        if (Math.abs(p.getY() - NoonGeometry.centre(site).y) > 6) return 0;
        return NoonGeometry.flat(p.position(), NoonGeometry.at(site, NoonGeometry.FIELD)) <= NoonGeometry.FEED + .3 ? 1
                : NoonGeometry.flat(p.position(), NoonGeometry.at(site, NoonGeometry.LIGHT)) <= NoonGeometry.FEED + .3 ? 2 : 0;
    }
    private void feed(int ring, float worth) {
        float share = worth / (NoonGeometry.FILL * Mth.clamp(weight, .7F, 4));
        if (ring == 1) field = Math.min(1, field + share); else light = Math.min(1, light + share);
    }

    private void push(List<ServerPlayer> in) {
        if (age % 20 == 0) {
            boolean f = false, l = false;
            for (ServerPlayer p : in) {
                int ring = ring(p);
                f |= ring == 1; l |= ring == 2;
                if (ring != 0 && p.isCrouching()) feed(ring, NoonGeometry.HAND);
            }
            float leak = NoonGeometry.LEAK / NoonGeometry.FILL;
            // A full ring holds; one that isn't, with nobody in it, runs back.
            if (!f && field < 1) field = Math.max(0, field - leak);
            if (!l && light < 1) light = Math.max(0, light - leak);
        }
        // The flare pushes back: a piece of it comes through over each of them.
        if (age % NoonGeometry.SURGE == NoonGeometry.SURGE - NoonGeometry.SURGE_WARN) {
            surges.clear();
            for (ServerPlayer p : in) NoonMoves.ring(this, surges, ground(p.position()), NoonGeometry.SURGE_R, NoonGeometry.SURGE_WARN, 0);
            sound(NoonGeometry.centre(site), SoundEvents.AMETHYST_BLOCK_CHIME, 2, .5F);
        }
        if (age % NoonGeometry.SURGE == 0 && !surges.isEmpty()) {
            for (Vec3 at : surges) SetPiecePayload.send(level, Piece.NOON_RING, at, at.add(0, 24, 0), (float) NoonGeometry.SURGE_R, null);
            for (ServerPlayer p : in) for (Vec3 at : surges) if (NoonGeometry.flat(p.position(), at) <= NoonGeometry.SURGE_R && !p.isCreative()) { p.hurt(flare(), NoonGeometry.SURGE_HURT); p.igniteForSeconds(2); break; }
            sound(NoonGeometry.centre(site), SoundEvents.FIRECHARGE_USE, 2.5F, .6F);
            CameraShakePayload.sendAround(level, NoonGeometry.centre(site), 32, .25F, 8);
            surges.clear();
        }
        if (field >= .5F && light >= .5F && !half) {
            half = true;
            Neighbour.radio(in, "It's moving! It's moving, I've got it on the glass, it's going back! Don't stop!");
        }
        if (field >= 1 && light >= 1) {
            to(Stage.FINISH);
            SetPiecePayload.send(level, Piece.NOON_TURN, NoonGeometry.tower(site), NoonGeometry.centre(site), 1, null);
            // MUSIC HOOK: the flare thrown back.
            sound(NoonGeometry.centre(site), SoundEvents.BEACON_ACTIVATE, 5, .5F);
            sound(NoonGeometry.centre(site), SoundEvents.TRIDENT_THUNDER.value(), 4, .5F);
            CameraShakePayload.sendAround(level, NoonGeometry.centre(site), 48, .8F, 60);
        }
    }
    private final List<Vec3> surges = new ArrayList<>();
    private boolean half;

    private void finish() {
        List<ServerPlayer> in = fighters();
        if (age == NoonGeometry.THROWN) {
            FlareWatch.turn(level.getServer());
            sound(NoonGeometry.centre(site), SoundEvents.LIGHTNING_BOLT_THUNDER, 5, .5F);
            CameraShakePayload.sendAround(level, NoonGeometry.centre(site), 64, 1, 30);
            for (ServerPlayer p : in) Turning.award(p, "two_hundred_and_twelve");
        }
        if (age == NoonGeometry.THROWN + 60) Neighbour.radio(in, "...Hello? Is it... Have you looked? Have you looked up?");
        if (age < NoonGeometry.FINISH) return;
        Neighbour.radio(in, "It's just a sun. It's just a great big ordinary sun. Somebody write to Theresa! Two hundred and twelve!");
        for (ServerPlayer p : level.players()) p.sendSystemMessage(Component.translatable("turning.heroesevolved.turned").withStyle(ChatFormatting.YELLOW));
        close();
    }

    // ------------------------------------------------------------------
    // Telling them
    // ------------------------------------------------------------------

    private void bars(List<ServerPlayer> in) {
        boolean fight = stage == Stage.FIGHT || stage == Stage.RISING && director != null, push = stage == Stage.PUSH;
        show(bar, in, fight);
        show(fieldBar, in, push);
        show(lightBar, in, push);
        if (director != null) bar.setProgress(Mth.clamp(director.getHealth() / director.getMaxHealth(), 0, 1));
        fieldBar.setProgress(field);
        lightBar.setProgress(light);
    }
    private static void show(ServerBossEvent bar, List<ServerPlayer> in, boolean on) {
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!on || !in.contains(p)) bar.removePlayer(p);
        if (on) for (ServerPlayer p : in) if (p.connection != null) bar.addPlayer(p);
    }

    /** His words, in the chat like anything said in the middle of a fight. */
    private void line(String words) {
        said = clock;
        Speech.aside(Component.translatable("entity.heroesevolved.director").withStyle(ChatFormatting.GOLD), words, fighters());
    }
    /** One he can leave out if he has only just spoken. */
    private void speak(String words) { if (clock - said >= 200) line(words); }

    /** What they must act on now, over the hotbar. */
    void tell(ServerPlayer p, String key) { p.displayClientMessage(Component.translatable("turning.heroesevolved." + key).withStyle(ChatFormatting.GOLD), true); }

    void sound(Vec3 at, SoundEvent s, float volume, float pitch) { level.playSound(null, at.x, at.y + 1, at.z, s, SoundSource.HOSTILE, volume, pitch); }

    /** The ground under {@code at}, no lower than the yard. */
    Vec3 ground(Vec3 at) {
        double floor = NoonGeometry.centre(site).y;
        var hit = level.clip(new ClipContext(new Vec3(at.x, Math.max(at.y, floor) + .6, at.z), new Vec3(at.x, floor - 3, at.z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? new Vec3(at.x, floor, at.z) : hit.getLocation();
    }

    // ------------------------------------------------------------------
    // The console and tests
    // ------------------------------------------------------------------

    public static String status() {
        NoonFight f = now;
        if (f == null) return "Nothing is happening at Noonday.";
        String who = f.fighters().size() + (f.story ? " in the yard" : " under the dome");
        return switch (f.stage) {
            case RISING -> (f.story ? "The Director is coming out: " : "The dome is going up: ") + who + ".";
            case FIGHT -> String.format(java.util.Locale.ROOT, "The Director, phase %d of 3: %.0f of %.0f health, %d mirror(s) up, %d guard(s); %s.%s", f.phase, f.director == null ? 0 : f.director.getHealth(),
                    f.director == null ? 0 : f.director.getMaxHealth(), f.mirrors.size(), f.guards.size(), who, f.cast == null ? "" : " He is using " + f.cast.move.name().toLowerCase(java.util.Locale.ROOT) + ".");
            case DYING -> "The Director is beaten; " + who + ".";
            case PUSH -> String.format(java.util.Locale.ROOT, "The push: the field %d%%, the light %d%%; %s.", Math.round(100 * f.field), Math.round(100 * f.light), who);
            case FINISH -> "The flare is being thrown back.";
        };
    }
    /** On to the next thing: his next phase, his end, the push, the rings full. */
    public static String next() {
        NoonFight f = now;
        if (f == null) return "Nothing is happening at Noonday.";
        switch (f.stage) {
            case RISING -> {
                // (He comes out part of the way through it, and there is no fight without him.)
                if (!f.past() && f.director == null) f.appear();
                f.age = Math.max(f.age, f.past() ? NoonGeometry.RISE : NoonGeometry.RISE - 1);
            }
            case FIGHT -> { if (f.change > 0) f.change = 1; else { f.director.setHealth(f.director.getMaxHealth() * (f.phase == 1 ? NoonGeometry.PHASE_TWO : f.phase == 2 ? NoonGeometry.PHASE_THREE : 0) + 1); f.lose(f.director.damageSources().generic(), 1); } }
            case DYING -> f.age = Math.max(f.age, NoonGeometry.DEATH - 1);
            case PUSH -> f.field = f.light = 1;
            case FINISH -> {}
        }
        return status();
    }
    /** He starts {@code move} now, at whoever is nearest. */
    public static boolean castNow(NoonMoves.Move move) {
        NoonFight f = now;
        if (f == null || !f.fighting() || f.fighters().isEmpty()) return false;
        NoonMoves.cancel(f);
        f.reel = f.spent = 0;
        f.director.state(DirectorEntity.STANDING);
        NoonMoves.begin(f, move, f.target(f.fighters()));
        return true;
    }
    /** Nothing from him by himself for {@code ticks}: previews and tests time his moves themselves. */
    public static void hold(int ticks) { if (now != null) { now.rest = ticks; now.noonAt = Math.max(now.noonAt, now.clock + ticks); now.wickAt = Math.max(now.wickAt, now.clock + ticks); } }
}
