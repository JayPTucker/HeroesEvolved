package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.regeneration.Growth.Part;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Regeneration's five keys, six presses each: shut it ({@link Mends}), share it ({@link Gifts}), hit with it ({@link Strikes}), take
 * theirs ({@link Bonds}), and get up ({@link Lives}). And what a blow does by what it's made of ({@link #blow}), which is one place for
 * all of them, the fighting and the friends who've been lent some.
 */
public final class RegenMoves {
    public enum Move {
        MEND("regeneration_rapid_mending"), GIFT("regeneration_blood_gift"), STRIKE("regeneration_indestructible"), BOND("regeneration_healing_aura"), LIFE("regeneration_second_life");
        public final String key;
        Move(String key) { this.key = key; }
    }
    private RegenMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }
    static boolean mine(ServerPlayer p) { return !p.isSpectator() && NewPowers.wields(p, ModAbilities.REGENERATION_ID) && !EclipseService.arePowersSuppressed(p); }
    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.REGENERATION_ID); }
    static int tier(ServerPlayer p) { return Math.clamp(PlayerProgressionService.getLevel(p), 1, 5); }

    // ---- The keys
    public static boolean canUse(AbilityUseContext c, Move move) { return canUse(c.player(), move, Press.of(c.player())); }
    static boolean canUse(ServerPlayer p, Move move, Press how) {
        if (!mine(p) || p.isPassenger() || BodyService.isDowned(p) || !com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(p) && !(move == Move.MEND && how == Press.SPRINT) || Casts.running(p, Hands.class) != null) return false;
        return switch (move) {
            case MEND -> true;
            case GIFT -> Gifts.canUse(p, how);
            case STRIKE -> how != Press.DODGE || !BodyService.missing(p, BodyService.Limb.RIGHT_ARM) || refuse(p, "regen.heroesevolved.no_arm");
            case BOND -> Bonds.canUse(p, how);
            case LIFE -> Lives.canUse(p, how);
        };
    }
    static boolean refuse(ServerPlayer p, String why) { say(p, why); return false; }

    /** Free, before any cooldown: marks the key as down, starts and ends Every Scar, throws what's just grown, and gets up off the floor. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.MEND && Press.held(p, Move.GIFT.key) || move == Move.GIFT && Press.held(p, Move.MEND.key)) {
            if (Growths.GROWTHS.surging(p)) {
                if (Reserve.now(p) - Growths.GROWTHS.pool(p).surgeAt >= 12) Growths.GROWTHS.endSurge(p);
                return true;
            }
            if (Growths.GROWTHS.ready(p) && mine(p) && !BodyService.isDowned(p)) { Casts.stop(p, Hands.class); return Growths.GROWTHS.surge(p, false); }
        }
        return switch (move) {
            case MEND -> Mends.snap(p);
            case BOND -> false;
            case LIFE -> Lives.feigning(p) && Lives.getUp(p);
            default -> false;
        };
    }
    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }
    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        if (Lives.feigning(p)) Lives.getUp(p);
        boolean cast = switch (move) {
            case MEND -> Mends.press(p, how);
            case GIFT -> Gifts.press(p, how);
            case STRIKE -> Strikes.press(p, how);
            case BOND -> Bonds.press(p, how);
            case LIFE -> Lives.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) MasteryService.markPowerUse(p, ModAbilities.REGENERATION_ID);
        return cast;
    }
    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves
    /** Something of theirs that goes on whatever happens to them. */
    abstract static class Out extends Casts.Cast {
        Out(ServerPlayer p) { super(p, ModAbilities.REGENERATION_ID); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean allowed() { return mine(p); }
        final boolean held(Move move) { return Press.held(p, move.key); }
    }
    /** Has their hands, so only one at a time. It stops if they're stopped, or down. */
    abstract static class Hands extends Out {
        Hands(ServerPlayer p) { super(p); }
        @Override protected boolean loose() { return false; }
        @Override protected boolean allowed() { return super.allowed() && !BodyService.isDowned(p); }
    }
    private static final class Later extends Out {
        final int at; final Runnable what;
        Later(ServerPlayer p, int at, Runnable what) { super(p); this.at = at; this.what = what; }
        @Override protected boolean tick() { if (age < at) return true; what.run(); return false; }
    }
    static void after(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, what)); }
    static boolean planted(ServerPlayer p) { return Casts.running(p, Strikes.Plant.class) != null; }

    // ---- What a blow's made of
    /** How hard a key's blow lands, before what it's made of. */
    static double power(ServerPlayer p) { return 5 + 1.1 * tier(p); }
    /** One blow with one part of them: what it's made of goes with it, and it's half as hard again for four seconds after it's in. */
    static void blow(ServerPlayer p, LivingEntity t, Part part, double damage, Vec3 way) {
        boolean raw = part.limb() != null && BodyService.missing(p, part.limb()) && has(p, RegenSkills.RAW_BONE);
        blow(p, t, Growths.GROWTHS.on(p, part), damage * (has(p, RegenSkills.RECKLESS_ABANDON) && Growths.GROWTHS.fresh(p, part) ? 1.5 : 1), way);
        if (raw && t.isAlive()) Bleeding.on(p, t, tier(p));
    }
    static void blow(ServerPlayer p, LivingEntity t, List<Growth> of, double damage, Vec3 way) {
        if (!foe(p, t)) return;
        double k = t instanceof net.minecraft.world.entity.player.Player ? 2 / 3.0 : 1;
        // Plate goes round a shield: it's down before the blow is.
        if (of.contains(Growth.PLATE) && t instanceof net.minecraft.world.entity.player.Player q && q.isBlocking()) q.disableShield();
        StyleHits.hurt(p, t, (float) damage);
        int seed = 0;
        for (Growth g : of) { seed |= 1 << g.ordinal(); if (t.isAlive()) leave(p, t, g, k, way); }
        if (of.isEmpty()) StyleHits.shove(t, way.scale(.5).add(0, .12, 0));
        Vec3 at = RegenGeometry.on(t, p.position());
        show(p, Piece.REGEN_BLOW, at, at.add(way), Math.clamp(.7 + damage / 14, .7, 1.8), null, seed);
        Strikes.splinter(p, t, of, damage * k, way);
    }
    /** What somebody's left with by a thing like this. */
    static void leave(ServerPlayer p, LivingEntity t, Growth g, double k, Vec3 way) {
        int tier = tier(p);
        switch (g) {
            case CHAR -> { t.igniteForSeconds((float) (4 * k)); sound(p, t.position(), SoundEvents.FIRECHARGE_USE, .7F, 1.2F); }
            case PLATE -> {
                t.invulnerableTime = 0;
                StyleHits.hurt(t, p.damageSources().indirectMagic(p, p), (float) ((1.2 + .4 * tier) * k));
                sound(p, t.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.5F);
            }
            case BONE -> { Casts.hurl(p, t, way.scale(1.15 * k).add(0, .38, 0), (1.5 + .4 * tier) * k); sound(p, t.position(), SoundEvents.BONE_BLOCK_BREAK, 1, .7F); }
            case BARBS -> Bleeding.on(p, t, (int) Math.ceil(tier * k));
            case BITTER -> {
                t.addEffect(new MobEffectInstance(t.isInvertedHealAndHarm() ? MobEffects.WITHER : MobEffects.POISON, (int) (80 * k), tier >= 4 ? 1 : 0, false, false, true), p);
                sound(p, t.position(), SoundEvents.HONEY_BLOCK_BREAK, .8F, .6F);
            }
        }
    }
    /** Barbs, still in them: a bit every half second, for three. */
    static final class Bleeding extends Out {
        final LivingEntity t; int tier, until = 60;
        Bleeding(ServerPlayer p, LivingEntity t, int tier) { super(p); this.t = t; this.tier = tier; }
        static void on(ServerPlayer p, LivingEntity t, int tier) {
            for (Bleeding b : Casts.all(Bleeding.class)) if (b.p == p && b.t == t) { b.until = b.age + 60; b.tier = Math.max(b.tier, tier); return; }
            Casts.start(new Bleeding(p, t, tier));
            show(p, Piece.REGEN_STUCK, RegenGeometry.on(t, p.position()), t.position(), t.getBbHeight(), t);
        }
        @Override protected boolean tick() {
            if (!t.isAlive() || t.level() != level || age > until) return false;
            if (age % 10 == 0) {
                Vec3 was = t.getDeltaMovement();
                StyleHits.hurt(t, p.damageSources().thorns(p), .5F + .12F * tier);
                t.setDeltaMovement(was);
            }
            return true;
        }
    }

    // ---- What it costs them
    /** Their own blood. It never takes the last heart, it doesn't count as a wound, and it isn't practice. */
    static void pay(ServerPlayer p, float health) {
        if (p.getAbilities().invulnerable) return;
        p.setHealth(Math.max(Math.min(p.getHealth(), 2), p.getHealth() - health));
    }
    static void heal(ServerPlayer p, LivingEntity t, float amount) {
        boolean dying = t.getHealth() < t.getMaxHealth() * .5F, hurt = t.getHealth() < t.getMaxHealth();
        t.heal(amount);
        if (t != p && hurt) MasteryService.awardRescue(p, dying ? 6 : 2);
    }

    // ---- Small things
    static boolean foe(ServerPlayer p, LivingEntity t) { return StyleHits.hostile(p, t); }
    /** Somebody to look after: an ally, or anything living that isn't out to get anybody. */
    static boolean friend(ServerPlayer p, LivingEntity t) { return RegenerationService.bonded(p, t); }
    static List<LivingEntity> friends(ServerPlayer p, Vec3 at, double radius) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(radius + 1), t -> t != p && t.isAlive() && !t.isSpectator() && friend(p, t) && t.position().distanceToSqr(at) <= radius * radius);
    }
    static List<LivingEntity> foes(ServerPlayer p, Vec3 at, double radius) { return StyleHits.foes(p, at, radius); }
    /** The friend they look at; or, a little to one side of it, the one nearest to where they look. */
    static LivingEntity aimFriend(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        return friends(p, p.position(), reach).stream().filter(t -> StyleHits.exposed(p, eye, middle(t)))
                .filter(t -> { Vec3 d = middle(t).subtract(eye); double on = d.dot(look); return on > 0 && d.subtract(look.scale(on)).length() < .7 + t.getBbWidth() * .5 + on * .06; })
                .min(Comparator.comparingDouble(t -> middle(t).subtract(eye).normalize().dot(look) * -10 + t.distanceTo(p) * .1)).orElse(null);
    }
    /** Whoever a Brace has just taken it from, or the foe they look at, or whoever is nearest. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.distanceToSqr(p) <= reach * reach && foe(p, foe)) return foe;
        foe = StyleHits.aimed(p, reach, 1);
        return foe != null ? foe : foes(p, middle(p), reach).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static Vec3 forward(ServerPlayer p) { return StyleHits.level(p); }
    static Vec3 hand(ServerPlayer p) { return StyleHits.hand(p, 1, true); }
    static Vec3 middle(LivingEntity t) { return t.getBoundingBox().getCenter(); }
    /** Which way from {@code from} to {@code to}, along the ground; {@code or} if they're in the same place. */
    static Vec3 away(Vec3 from, Vec3 to, Vec3 or) { Vec3 d = to.subtract(from).multiply(1, 0, 1); return d.lengthSqr() < 1e-4 ? or : d.normalize(); }
}
