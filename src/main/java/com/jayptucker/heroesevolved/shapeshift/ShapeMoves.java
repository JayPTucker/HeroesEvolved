package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Shapeshifting's five keys, six presses each: all of you ({@link WholeMoves}), and four that are only part of you: an arm
 * ({@link ArmMoves}), your legs ({@link LegMoves}), your hide ({@link HideMoves}) and your head ({@link HeadMoves}). And what a blow
 * does by what it's made of ({@link #blow}), which is one place for the keys, the fighting, and a friend who's been lent something.
 */
public final class ShapeMoves {
    public enum Move {
        MORPH("shapeshift_morph", null, 0, 20), ARM("shapeshift_instinct", Slot.ARM, 10, 20), LEGS("shapeshift_decoy", Slot.LEGS, 12, 60), HIDE("shapeshift_reflection", Slot.HIDE, 14, 80), HEAD("shapeshift_nightmare", Slot.HEAD, 18, 100);
        public final String key; public final @Nullable Slot slot; public final int energy, cooldown;
        Move(String key, @Nullable Slot slot, int energy, int cooldown) { this.key = key; this.slot = slot; this.energy = energy; this.cooldown = cooldown; }
        /** What a press costs, by the balance table. */
        int cost() { return com.jayptucker.heroesevolved.ability.PowerBalance.energy(key, energy); }
        static Move of(Slot slot) { return values()[slot.ordinal() + 1]; }
    }
    private ShapeMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }
    static boolean mine(ServerPlayer p) { return !p.isSpectator() && NewPowers.wields(p, ModAbilities.SHAPESHIFTING_ID) && !EclipseService.arePowersSuppressed(p); }
    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.SHAPESHIFTING_ID); }
    static int tier(ServerPlayer p) { return Math.clamp(PlayerProgressionService.getLevel(p), 1, 5); }

    // ---- The keys
    public static boolean canUse(AbilityUseContext c, Move move) { return canUse(c.player(), move, Press.of(c.player())); }
    static boolean canUse(ServerPlayer p, Move move, Press how) {
        if (!mine(p) || !com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(p)) return false;
        if (move != Move.MORPH && Parts.PARTS.spent(p) && !ShapeshiftSkills.apex(p)) return refuse(p, "chicken_now");
        if (Casts.running(p, Hands.class) != null) return false;
        return switch (move) {
            case MORPH -> true;
            case ARM -> ArmMoves.canUse(p, how);
            case LEGS -> !p.isPassenger();
            case HIDE -> HideMoves.canUse(p, how);
            case HEAD -> HeadMoves.canUse(p, how);
        };
    }
    static boolean refuse(ServerPlayer p, String why, Object... with) { say(p, "shapeshift.heroesevolved." + why, with); return false; }

    /** Free, before any cooldown: marks the key as down, starts and ends Menagerie, opens a shell, flaps, and goes back to their own body. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.MORPH && Press.held(p, Move.ARM.key) || move == Move.ARM && Press.held(p, Move.MORPH.key)) {
            if (Parts.PARTS.surging(p)) {
                if (Reserve.now(p) - Parts.PARTS.pool(p).surgeAt >= 12) Parts.PARTS.endSurge(p);
                return true;
            }
            if (Parts.PARTS.ready(p) && mine(p)) { Casts.stop(p, Hands.class); return Parts.PARTS.surge(p, false); }
        }
        return switch (move) {
            case MORPH -> !p.isShiftKeyDown() && !Press.dodged(p) && ShapeshiftService.revertOnPress(p);
            case LEGS -> LegMoves.flap(p);
            case HIDE -> HideMoves.open(p);
            default -> false;
        };
    }
    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }
    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        paid.put(p.getUUID(), move);
        boolean cast = switch (move) {
            case MORPH -> WholeMoves.press(p, how);
            case ARM -> ArmMoves.press(p, how);
            case LEGS -> LegMoves.press(p, how);
            case HIDE -> HideMoves.press(p, how);
            case HEAD -> HeadMoves.press(p, how);
        };
        if (cast && how == Press.DODGE) { Press.spend(p); Parts.PARTS.grown(p); }
        if (cast) MasteryService.markPowerUse(p, ModAbilities.SHAPESHIFTING_ID);
        return cast;
    }
    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }
    /** The key each player pressed last, for a blow that costs nothing after all. */
    private static final java.util.Map<java.util.UUID, Move> paid = new java.util.HashMap<>();

    // ---- Shared by the moves
    /** Something of theirs that goes on whatever happens to them. */
    abstract static class Out extends Casts.Cast {
        Out(ServerPlayer p) { super(p, ModAbilities.SHAPESHIFTING_ID); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean allowed() { return mine(p); }
        final boolean held(Move move) { return Press.held(p, move.key); }
    }
    /** Has all of them, so only one at a time. It stops if they're stopped. */
    abstract static class Hands extends Out {
        Hands(ServerPlayer p) { super(p); }
        @Override protected boolean loose() { return false; }
    }
    private static final class Later extends Out {
        final int at; final Runnable what;
        Later(ServerPlayer p, int at, Runnable what) { super(p); this.at = at; this.what = what; }
        @Override protected boolean tick() { if (age < at) return true; what.run(); return false; }
    }
    static void after(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, what)); }

    /** The part for a key, grown now. Null, and they're told, if nothing they know has one. */
    static @Nullable Parts.Worn grow(ServerPlayer p, Slot slot, @Nullable LivingEntity t) { return grow(p, slot, Parts.PARTS.pick(p, slot, t)); }
    static @Nullable Parts.Worn grow(ServerPlayer p, Slot slot, @Nullable ShapeshiftForm form) {
        Parts.Worn w = Parts.PARTS.grow(p, slot, form, PartGeometry.SHOWN);
        if (w == null) refuse(p, "nothing_has_one");
        return w;
    }
    /** For a move that's always the same kind of part: the one they've chosen if it is, or the first they know that is. */
    static @Nullable Parts.Worn grow(ServerPlayer p, PartKind kind) {
        ShapeshiftForm f = Bestiary.of(p, kind);
        return grow(p, kind.slot, f != null ? f : Bestiary.chosen(p, kind.slot));
    }
    /** Held down long enough: the part they've just grown stays; or, if it was staying already, it goes. */
    static final class Keep extends Out {
        final Slot slot; final boolean was;
        Keep(ServerPlayer p, Slot slot, boolean was) { super(p); this.slot = slot; this.was = was; }
        @Override protected boolean tick() {
            if (!held(Move.of(slot))) return false;
            if (age < Press.HOLD) return true;
            if (was) { Parts.PARTS.drop(p, slot); say(p, "shapeshift.heroesevolved.dropped"); }
            else { Parts.PARTS.keep(p, slot); pose(p, ArmPose.SHIFT_FIT, 18); }
            return false;
        }
    }

    // ---- What a blow's made of
    /** How hard a key's blow lands, before anything it's made of. */
    static double power(ServerPlayer p) { return 5 + 1.1 * tier(p); }

    /**
     * One blow with one of their parts. Fresh, it's half as hard again and fills the glow. It does what the part does; with Chimera, what
     * the others they've got on do as well. Three different parts one after another, with Natural Weapons, and the third is free and puts
     * them on the ground.
     */
    static void blow(ServerPlayer p, LivingEntity t, Parts.Worn w, double damage, Vec3 way) {
        if (!foe(p, t)) return;
        boolean fresh = Parts.PARTS.fresh(p, w, t);
        w.used = true;
        List<PartKind> tricks = new ArrayList<>(List.of(w.kind));
        if (has(p, ShapeshiftSkills.CHIMERA)) for (Parts.Worn o : Parts.PARTS.all(p)) if (o.slot != w.slot && o.form.type() != w.form.type() && !tricks.contains(o.kind)) tricks.add(o.kind);
        double k = t instanceof Player ? 2 / 3.0 : 1;
        if (w.kind == PartKind.CLAW && t instanceof Player q && q.isBlocking()) q.disableShield();
        StyleHits.hurt(p, t, (float) (damage * (fresh ? PartGeometry.FRESH_HITS : 1)));
        for (PartKind kind : tricks) if (t.isAlive()) trick(p, t, kind, kind == w.kind ? k : k * .6, way);
        boolean flat = streak(p, w.slot);
        if (flat && t.isAlive()) {
            if (!Casts.boss(t)) { Casts.hurl(p, t, way.scale(.5).add(0, .62, 0), 2); ShapeshiftTricks.hush(t, 20); }
            refund(p);
            say(p, "shapeshift.heroesevolved.natural_weapons");
        }
        Vec3 at = PartGeometry.on(t, p.position());
        show(p, Piece.SHIFT_BLOW, at, at.add(way), Math.clamp(.7 + damage / 14 + (fresh ? .3 : 0), .7, 1.9), null, w.kind.ordinal() | (fresh ? 16 : 0) | (flat ? 32 : 0));
        if (fresh) { Parts.PARTS.glow(p, 1.0 / PartGeometry.GLOWS); sound(p, at, SoundEvents.PLAYER_ATTACK_CRIT, .7F, .8F); }
        CameraShakePayload.sendAround(p.serverLevel(), at, 8, fresh ? .22F : .12F, 4);
        herd(p, t);
        ShapeHidden.struck(p, t, w);
    }
    /** What a part does to whoever it lands on, besides hurting. */
    static void trick(ServerPlayer p, LivingEntity t, PartKind kind, double k, Vec3 way) {
        int tier = tier(p);
        switch (kind) {
            case CLUB -> { Casts.hurl(p, t, way.scale(1.15 * k).add(0, .4, 0), (1.5 + .4 * tier) * k); sound(p, t.position(), SoundEvents.IRON_GOLEM_ATTACK, .9F, 1); }
            case CLAW -> { Cut.on(p, t, (int) Math.ceil(tier * k)); sound(p, t.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .9F, 1.35F); }
            case TENTACLE -> { if (!Casts.boss(t)) { Vec3 to = p.position().subtract(t.position()); StyleMotion.push(t, to.multiply(1, 0, 1).normalize().scale(Math.min(1.5, .28 * to.horizontalDistance()) * k).add(0, .22, 0)); } sound(p, t.position(), SoundEvents.SQUID_SQUIRT, .8F, .8F); }
            case HOOVES -> { Casts.hurl(p, t, way.scale(1.35 * k).add(0, .34, 0), (1.5 + .3 * tier) * k); sound(p, t.position(), SoundEvents.HORSE_LAND, 1, .8F); }
            case SPRINGS -> { if (!Casts.boss(t)) StyleHits.shove(t, way.scale(.45 * k).add(0, .5 * k, 0)); }
            case CLIMBERS -> hold(p, t, (int) (24 * k));
            case SHELL -> { if (!Casts.boss(t)) StyleHits.shove(t, way.scale(.8 * k).add(0, .2, 0)); ShapeshiftTricks.hush(t, Casts.boss(t) || t instanceof Player ? 0 : (int) (16 * k)); }
            case SPINES -> { Cut.on(p, t, (int) Math.ceil(.7 * tier * k)); }
            case JELLY -> { if (!Casts.boss(t)) StyleMotion.push(t, way.scale(.35 * k).add(0, .85 * k, 0)); sound(p, t.position(), SoundEvents.SLIME_BLOCK_HIT, 1, .8F); }
            case JAWS -> { hold(p, t, (int) (PartGeometry.GRIPS * k)); sound(p, t.position(), SoundEvents.EVOKER_FANGS_ATTACK, .8F, 1.2F); }
            case HORNS -> { Casts.hurl(p, t, way.scale(1.2 * k).add(0, .5, 0), (2 + .4 * tier) * k); sound(p, t.position(), SoundEvents.GOAT_RAM_IMPACT, 1, .9F); }
            case EARS -> { if (!(t instanceof Player) && !Casts.boss(t)) ShapeshiftTricks.confuse(t, (int) (PartGeometry.RINGS * k)); }
        }
    }
    /** Held where they stand. Never a boss, and only a slow for a player. */
    static void hold(ServerPlayer p, LivingEntity t, int ticks) {
        if (ticks <= 0 || Casts.boss(t)) return;
        if (t instanceof Player) { t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, ticks, 3, false, false), p); return; }
        t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, ticks, 6, false, false), p);
        if (t instanceof Mob mob) mob.getNavigation().stop();
        StyleMotion.push(t, new Vec3(0, Math.min(0, t.getDeltaMovement().y), 0));
    }
    /** Three deep lines that go on for two seconds. */
    static final class Cut extends Out {
        final LivingEntity t; int tier, until = 40;
        Cut(ServerPlayer p, LivingEntity t, int tier) { super(p); this.t = t; this.tier = tier; }
        static void on(ServerPlayer p, LivingEntity t, int tier) {
            for (Cut b : Casts.all(Cut.class)) if (b.p == p && b.t == t) { b.until = b.age + 40; b.tier = Math.max(b.tier, tier); return; }
            Casts.start(new Cut(p, t, tier));
        }
        @Override protected boolean tick() {
            if (!t.isAlive() || t.level() != level || age > until) return false;
            if (age % 10 == 0) { Vec3 was = t.getDeltaMovement(); StyleHits.hurt(t, p.damageSources().thorns(p), .5F + .1F * tier); t.setDeltaMovement(was); }
            return true;
        }
    }
    /** The last three places a blow came from, close together and all different. */
    private static boolean streak(ServerPlayer p, Slot slot) {
        Parts.Body b = Parts.PARTS.body(p);
        long now = Reserve.now(p);
        if (now - b.blowAt > PartGeometry.WEAPONS) b.blows.clear();
        b.blowAt = now;
        if (!b.blows.isEmpty() && b.blows.peekLast() == slot) return false;
        b.blows.addLast(slot);
        while (b.blows.size() > 3) b.blows.removeFirst();
        if (!has(p, ShapeshiftSkills.NATURAL_WEAPONS) || b.blows.size() < 3 || b.blows.stream().distinct().count() < 3) return false;
        b.blows.clear();
        return true;
    }
    /** What the key they pressed last cost them, back. */
    private static void refund(ServerPlayer p) {
        Move move = paid.remove(p.getUUID());
        if (move != null && move.cost() > 0) PlayerEnergyService.restore(p, move.cost());
    }
    /** Pack Leader: whoever they've got a part of is on their side about it. */
    static void herd(ServerPlayer p, LivingEntity t) {
        if (!has(p, ShapeshiftSkills.PACK_LEADER) || !t.isAlive()) return;
        List<String> kin = Parts.PARTS.all(p).stream().map(w -> ShapeshiftForms.kin(ShapeshiftForms.example(p.serverLevel(), w.form.type()))).toList();
        if (kin.isEmpty()) return;
        String theirs = ShapeshiftForms.kin(t);
        for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(PartGeometry.HERD), m -> m != t && m.isAlive() && !Casts.boss(m) && !(m instanceof ShapeDecoy))) {
            String of = ShapeshiftForms.kin(mob);
            if (!kin.contains(of) || of.equals(theirs)) continue;
            Followers.set(p, mob, t);
        }
    }

    // ---- Small things
    static boolean foe(ServerPlayer p, LivingEntity t) { return StyleHits.hostile(p, t) && !(t instanceof ShapeDecoy); }
    static List<LivingEntity> foes(ServerPlayer p, Vec3 at, double radius) { return StyleHits.foes(p, at, radius).stream().filter(t -> !(t instanceof ShapeDecoy)).toList(); }
    static List<ServerPlayer> friends(ServerPlayer p, double radius) {
        return Casts.friends(p, p.position(), radius, false).stream().filter(t -> t instanceof ServerPlayer).map(t -> (ServerPlayer) t).toList();
    }
    /** Whoever a dodge has just got out of the way of, or the foe they look at, or whoever is nearest. */
    static @Nullable LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.distanceToSqr(p) <= reach * reach && foe(p, foe)) return foe;
        return ahead(p, reach, 1);
    }
    /** The foe they look at; or, a bit to one side of it, the nearest in front of them. */
    static @Nullable LivingEntity ahead(ServerPlayer p, double reach, double wide) {
        LivingEntity t = StyleHits.aimed(p, reach, wide);
        if (t != null && !(t instanceof ShapeDecoy)) return t;
        Vec3 way = forward(p);
        return foes(p, middle(p), Math.min(reach, 5)).stream().filter(x -> away(p.position(), x.position(), way).dot(way) > .5 && StyleHits.exposed(p, p.getEyePosition(), middle(x)))
                .min(Comparator.comparingDouble(x -> x.distanceToSqr(p))).orElse(null);
    }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, @Nullable Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, @Nullable Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static Vec3 forward(ServerPlayer p) { return StyleHits.level(p); }
    static Vec3 hand(ServerPlayer p) { return StyleHits.hand(p, 1, true); }
    static Vec3 middle(LivingEntity t) { return t.getBoundingBox().getCenter(); }
    static Vec3 away(Vec3 from, Vec3 to, Vec3 or) { Vec3 d = to.subtract(from).multiply(1, 0, 1); return d.lengthSqr() < 1e-4 ? or : d.normalize(); }

    static void forget(ServerPlayer p) { paid.remove(p.getUUID()); Casts.forget(p, ModAbilities.SHAPESHIFTING_ID); Parts.PARTS.forget(p); Bestiary.forget(p); Followers.forget(p); ShapeHidden.forget(p); Partners.forget(p); }
    static void clear() { paid.clear(); Parts.PARTS.clear(); Bestiary.clear(); Followers.clear(); ShapeHidden.clear(); Partners.clear(); }
}
