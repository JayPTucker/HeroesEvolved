package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What they're carrying: somebody else's thoughts, going round their head. One, then two at Level 10 and three at 20. They're kept until
 * they're given away, or a blow of three or more knocks one out. What fills the ring is taking and giving; full, for eight seconds they
 * can hear everybody within thirty-two blocks, and whatever they give to one goes to all of them.
 */
public final class Thoughts extends Reserve {
    public static final Thoughts THOUGHTS = new Thoughts();
    /** Everyone at Once: how long it's free, the longest, how long it's all noise after; how far off they can be, and how many. */
    public static final int SAFE = 160, MOST = 400, NOISE = 40, CROWD = 24;
    public static final double HEARS = 32;
    /** The blow that makes them drop one, and what the art has room for. */
    public static final float KNOCKS = 3;
    public static final int ROOM = 4;
    private static final Map<UUID, ArrayDeque<Thought>> HELD = new HashMap<>();
    /** What each of them has taken lately (a fight's worth), and when. */
    private record Taken(ThoughtKind kind, long at) {}
    private static final Map<UUID, ArrayDeque<Taken>> TAKEN = new HashMap<>();
    static final int A_FIGHT = 900, REMEMBERED = 8;

    private Thoughts() { super(ModAbilities.TELEPATHY_ID); }

    @Override public boolean authorized(ServerPlayer p) { return super.authorized(p) || MimicryService.isBorrowing(p, ModAbilities.TELEPATHY_ID); }
    @Override public double capacity(ServerPlayer p) { return room(p); }
    public static int room(ServerPlayer p) {
        int n = NewPowers.level(p, ModAbilities.TELEPATHY_ID);
        return Math.min(ROOM, (n >= 20 ? 3 : n >= 10 ? 2 : 1) + (TelepathySkills.has(p, TelepathySkills.CARBON_COPY) ? 1 : 0) + (TelepathySkills.sharesBurden(p) ? 1 : 0));
    }
    @Override protected double income(ServerPlayer p, Pool pool) { pool.amount = Math.min(capacity(p), count(p)); return 0; }
    /** What each one is, four bits apiece. */
    @Override protected int flags(ServerPlayer p) {
        int out = 0, i = 0;
        for (Thought t : list(p)) if (i < ROOM) out |= t.kind().ordinal() << 4 * i++;
        return out;
    }

    // ---- What they've got
    private static ArrayDeque<Thought> held(ServerPlayer p) { return HELD.computeIfAbsent(p.getUUID(), id -> new ArrayDeque<>()); }
    public static List<Thought> list(ServerPlayer p) { var held = HELD.get(p.getUUID()); return held == null ? List.of() : new ArrayList<>(held); }
    public static int count(ServerPlayer p) { var held = HELD.get(p.getUUID()); return held == null ? 0 : held.size(); }
    public static boolean full(ServerPlayer p) { return count(p) >= room(p); }
    /** Whether something that came out of {@code t} is going round their head. */
    public static boolean from(ServerPlayer p, LivingEntity t) { var held = HELD.get(p.getUUID()); return held != null && held.stream().anyMatch(x -> x.about() == t); }
    /** The one they'd give away next: the last one they took. */
    public static Thought next(ServerPlayer p) { var held = HELD.get(p.getUUID()); return held == null ? null : held.peekLast(); }
    /** One more. When there's no room the oldest is forgotten, unless {@code politely}, when this one is. */
    static boolean add(ServerPlayer p, Thought t, boolean politely) {
        if (t == null || t.kind() == ThoughtKind.NOTHING) return false;
        var held = held(p);
        if (held.size() >= room(p)) { if (politely) return false; held.pollFirst(); }
        held.addLast(t);
        var taken = TAKEN.computeIfAbsent(p.getUUID(), id -> new ArrayDeque<>());
        taken.addLast(new Taken(t.kind(), Minds.now(p)));
        if (taken.size() > REMEMBERED) taken.pollFirst();
        THOUGHTS.did(p, .06);
        return true;
    }
    /** Every one they've had out of somebody in this fight, oldest first. */
    static List<ThoughtKind> lately(ServerPlayer p) {
        var taken = TAKEN.get(p.getUUID());
        return taken == null ? List.of() : taken.stream().filter(t -> Minds.now(p) - t.at < A_FIGHT).map(Taken::kind).toList();
    }
    static Thought spend(ServerPlayer p) { var held = HELD.get(p.getUUID()); Thought t = held == null ? null : held.pollLast(); if (t != null) THOUGHTS.sync(p, true); return t; }
    /** Back where it was: it didn't go in. */
    static void back(ServerPlayer p, Thought t) { held(p).addLast(t); THOUGHTS.sync(p, true); }
    /** Knocked out of them. */
    static void knocked(ServerPlayer p, float damage) {
        if (damage < KNOCKS || count(p) == 0) return;
        Thought t = held(p).pollLast();
        TelepathyMoves.show(p, Piece.MIND_DROPS, p.getEyePosition().add(0, .3, 0), p.position(), 1 + t.kind().ordinal(), p);
        TelepathyMoves.sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, .7F, 1.5F);
        TelepathyMoves.say(p, "telepathy.heroesevolved.dropped", t.kind().title());
        THOUGHTS.sync(p, true);
    }
    void did(ServerPlayer p, double share) { if (authorized(p)) { glow(p, share); sync(p, false); } }
    @Override public void forget(ServerPlayer p) { HELD.remove(p.getUUID()); TAKEN.remove(p.getUUID()); super.forget(p); }
    @Override public void clear() { HELD.clear(); TAKEN.clear(); super.clear(); }

    // ---- Everyone at Once
    @Override protected int safeTicks(ServerPlayer p) { return SAFE; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return NOISE + Math.max(0, held - SAFE); }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        TelepathyMoves.pose(p, ArmPose.MIND_EVERYONE, 24);
        TelepathyMoves.show(p, Piece.MIND_NOISE, p.getEyePosition(), p.getEyePosition().add(TelepathyMoves.forward(p)), 1, p);
        TelepathyMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6F, .5F);
        TelepathyMoves.sound(p, p.position(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1, .6F);
        TelepathyMoves.say(p, "telepathy.heroesevolved.everyone");
    }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        int age = (int) (now(p) - pool.surgeAt);
        if (age % 10 == 0) for (LivingEntity t : crowd(p)) Reads.read(p, t, Reads.READ);
        if (age >= MOST) endSurge(p);
        else if (over > 0 && over % 20 == 0) TelepathyService.whisper(p, .6F + over / 200F);
    }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        int ticks = spentTicks(p, held);
        TelepathyMoves.pose(p, ArmPose.MIND_NOISE, ticks);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 1, false, false));
        ScreenTintPayload.send(p, 0x60402A60, ticks, ScreenTintPayload.Style.VIGNETTE);
        for (int i = 0; i < 4; i++) TelepathyService.whisper(p, .6F + i * .2F);
        TelepathyMoves.say(p, "telepathy.heroesevolved.noise");
    }
    /** Every mind near enough to hear, nearest first. */
    static List<LivingEntity> crowd(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(HEARS), t -> t != p && t instanceof Mob && TelepathySkills.mind(t) && (Casts.foe(p, t) || !com.jayptucker.heroesevolved.team.Allies.allied(p, t)))
                .stream().sorted(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).limit(CROWD).toList();
    }
}
