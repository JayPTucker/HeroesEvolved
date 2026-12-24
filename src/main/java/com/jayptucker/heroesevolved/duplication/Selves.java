package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.duplication.One.Job;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/**
 * All of one player. Their health is one number: what the game says it is, which is the sum of what every one of them has
 * left. Each {@link One} holds a share of it and the body they are looking out of has the rest ({@link #own}), so
 * splitting, folding, healing and Even Shares move hearts about and can never make any. A blow to any of them comes off
 * the whole; a body with none left folds shut, and if it was theirs they are the next one.
 */
public final class Selves {
    private static final Map<UUID, Selves> ALL = new HashMap<>();
    /** A body's own health is never what is asked: it is kept high, and what a blow takes off it is what the blow did. */
    private static final float STAND = 1000;

    public final ServerPlayer p;
    private final List<One> ones = new ArrayList<>();
    /** What the bodies that came home had taken, waiting in their next blow. */
    double owed;
    /** How many of them have fallen since they were last one, and until when that counts for something (Down to One). */
    int fallen;
    long alone = -1000, crossed = -1000, freshUntil = -1000, jolted = -1000;
    /** The foe they are fighting, and when they last struck it. */
    LivingEntity foe;
    long foeAt = -1000, handsAt = -1000;
    /** Set while a blow that the body they are in can't take is landing. */
    private boolean falling;
    private long tooThin = -1000;
    /** What has hurt one of them lately (Learned the Hard Way). */
    private final Map<String, Long> learned = new HashMap<>();

    private Selves(ServerPlayer p) { this.p = p; }

    public static Selves of(ServerPlayer p) {
        Selves s = ALL.get(p.getUUID());
        if (s == null || s.p != p) { s = new Selves(p); ALL.put(p.getUUID(), s); }
        return s;
    }
    static @Nullable Selves known(ServerPlayer p) { Selves s = ALL.get(p.getUUID()); return s != null && s.p == p ? s : null; }
    static List<Selves> everyone() { return List.copyOf(ALL.values()); }
    /** Whose body {@code body} is, or null. */
    public static @Nullable One whose(LivingEntity body) {
        if (!(body instanceof ShapeDecoy)) return null;
        for (Selves s : ALL.values()) for (One o : s.ones) if (o.body == body) return o;
        return null;
    }

    public List<One> ones() { return List.copyOf(ones); }
    /** How many bodies there are, the one they are in among them. */
    public int count() { return ones.size() + 1; }
    long now() { return p.getServer().overworld().getGameTime(); }

    /** Better Half: two of them, and both have all of it. */
    boolean whole() { return has(p, "better_half"); }

    /** What the body they are looking out of has. */
    public double own() {
        double out = 0;
        for (One o : ones) out += o.hearts;
        return p.getHealth() - out;
    }

    /** How many there can be of them now: their Level, their evolution, and what the server can bear. */
    public int limit() {
        int most = whole() ? 2 : DupGeometry.most(level(p)) + (has(p, "more_the_merrier") ? 1 : 0);
        int players = 0;
        for (Selves s : ALL.values()) if (!s.ones.isEmpty() || s == this) players++;
        int room = HeroesEvolvedConfig.COMMON.duplicationMostBodies.get();
        // Shared fairly: everyone's comes down together, and never to one.
        while (most > 2 && players * (most - 1) > room) most--;
        return most;
    }
    public int folded() { return Math.max(0, limit() - count()); }

    // ---- Going out

    /** Somewhere with room for a body, {@code wish} first and then round them, or null. */
    @Nullable Vec3 room(Vec3 wish) {
        Vec3 way = StyleHits.level(p), at = p.position();
        for (Vec3 to : new Vec3[]{wish, at.add(StyleHits.right(way).scale(LINK)), at.add(StyleHits.right(way).scale(-LINK)), at.add(way.scale(-LINK)), at.add(way.scale(LINK)), at}) {
            if (to == null) continue;
            for (double up : new double[]{0, .6, 1.05}) {
                Vec3 spot = to.add(0, up, 0);
                if (SpeedService.safe(p, spot) && p.level().noCollision(p, p.getBoundingBox().move(spot.subtract(at)))) return spot;
            }
        }
        return null;
    }

    /** What stops another of them stepping out, as a line to say, or null. */
    @Nullable String wont() {
        if (FullHouse.HOUSE.spent(p)) return "beside";
        if (folded() <= 0) return "all_out";
        return !whole() && share() < LEAST ? "too_thin" : null;
    }
    /** What each of them would have if one more stepped out. */
    private double share() {
        double all = own();
        int n = 2;
        for (One o : ones) if (near(o)) { all += o.hearts; n++; }
        return all / n;
    }
    private boolean near(One o) { return o.at().distanceToSqr(p.position()) < NEAR * NEAR; }

    /** Another of them steps out to {@code wish}; null (and why, said) if none can. */
    public @Nullable One stepOut(@Nullable Vec3 wish, Job job, boolean says) {
        String no = wont();
        Vec3 at = no == null ? room(wish) : null;
        if (no == null && at == null) no = "no_room";
        if (no != null) { if (says) refuse(no); return null; }
        ShapeDecoy body = ModEntities.SHAPE_DECOY.get().create(p.serverLevel());
        if (body == null) return null;
        // Everyone near enough to touch hands shares alike; one that is far off keeps what it has.
        double share = whole() ? 0 : share();
        if (!whole()) for (One o : ones) if (near(o)) o.hearts = share;
        One one = new One(p, body, share);
        body.moveTo(at.x, at.y, at.z, p.getYRot(), 0);
        body.setupCopy(p, (source, amount) -> hit(one, source, amount), STAND);
        body.runToward(Vec3.ZERO);
        body.face(p.getYRot());
        p.serverLevel().addFreshEntity(body);
        ones.add(one);
        one.told(job, null, body.position());
        fallen = 0;
        show(p, Piece.DUP_SPLIT, p.position(), body.position(), 1, p, body.getId());
        sound(p, body.position(), SoundEvents.BOOK_PAGE_TURN, 1.3F, .8F);
        sound(p, p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), .8F, 1.4F);
        FullHouse.HOUSE.sync(p, true);
        tell();
        return one;
    }
    void refuse(String why) { if (now() - tooThin > 10) { tooThin = now(); say(p, "duplication.heroesevolved." + why); } }

    // ---- Coming home

    /** It folds shut into them: whatever hearts it has left are theirs again, and everything it learned. */
    void fold(One o) {
        if (!ones.remove(o)) return;
        boolean unhurt = o.took <= 0 && o.now() - o.born > 40;
        // Homecoming: unhurt, it brings a heart for them and half a one for every friend it passes.
        if (has(p, "homecoming") && unhurt) {
            p.heal(2);
            for (LivingEntity f : Casts.friends(p, o.at().add(p.position()).scale(.5), Math.max(3, o.at().distanceTo(p.position()) * .5 + 1.5), false))
                if (off(f.position(), o.at(), p.position()) < 2.2) { f.heal(1); show(p, Piece.DUP_HEARTS, o.centre(), Casts.centre(f), .7, f, 1); }
        }
        bring(o);
        show(p, Piece.DUP_HOME, o.at(), p.position(), o.took > 0 ? 1 : .6, p, (int) Math.min(15, Math.round(o.hearts)));
        sound(p, o.at(), SoundEvents.BOOK_PAGE_TURN, 1.2F, 1.3F);
        gone(o);
    }
    /** What it had in its blood and its stomach. */
    private void bring(One o) {
        for (MobEffectInstance e : List.copyOf(o.body.getActiveEffects())) p.addEffect(new MobEffectInstance(e));
        if (o.body.getRemainingFireTicks() > 0) p.setRemainingFireTicks(Math.max(p.getRemainingFireTicks(), Math.min(60, o.body.getRemainingFireTicks())));
    }
    void gone(One o) {
        ones.remove(o);
        Feet.letGo(o);
        if (!o.body.isRemoved()) o.body.discard();
        FullHouse.HOUSE.sync(p, true);
        tell();
    }
    /** Its hearts are used up on purpose: all of them, or as much of them as the whole can lose. Returns how many. */
    double spend(One o) {
        double lost = Math.min(o.hearts, p.getHealth() - 1);
        gone(o);
        if (lost > 0) p.setHealth((float) (p.getHealth() - lost));
        return Math.max(0, lost);
    }
    void foldAll(boolean quietly) {
        for (One o : ones()) if (quietly) gone(o); else fold(o);
    }

    // ---- A blow to one of them

    /** Everything that hurts a body comes here ({@link ShapeDecoy#setupCopy}). */
    private boolean hit(One o, DamageSource source, float amount) {
        if (!ones.contains(o) || amount <= 0 || !p.isAlive()) return false;
        if (source.getEntity() == p || source.getDirectEntity() == p || p.getAbilities().invulnerable || !p.isAlive()) return false;
        if (source.getEntity() instanceof ServerPlayer by && !by.canHarmPlayer(p)) return false;
        if (source.is(DamageTypeTags.IS_FALL)) return false;
        // A Full House: whoever it was meant for, it is one of the crowd that folds.
        if (FullHouse.takes(p, source)) return false;
        Vec3 from = source.getSourcePosition();
        LivingEntity by = source.getEntity() instanceof LivingEntity one && one != p ? one : null;
        if (by != null) { o.saw.add(by.getUUID()); o.struckBy = by; o.struckAt = now(); }
        if (DuplicationNodes.walls(p, o.body, from)) return false;
        // They block, so it does, if it is copying them and it came from the front.
        if (o.copies() && p.isBlocking() && from != null && !source.is(DamageTypeTags.BYPASSES_SHIELD) && from.subtract(o.at()).multiply(1, 0, 1).normalize().dot(o.body.getLookAngle().multiply(1, 0, 1).normalize()) > 0) {
            ItemStack shield = p.getUseItem();
            sound(p, o.at(), SoundEvents.SHIELD_BLOCK, 1, 1);
            if (amount >= 3) shield.hurtAndBreak(1 + (int) amount, p, LivingEntity.getSlotForHand(p.getUsedItemHand()));
            return false;
        }
        // Better Half: what one of them loses, both lose.
        if (whole()) { o.took += amount; return p.hurt(source, amount); }
        float taken = amount;
        if (!source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            taken = CombatRules.getDamageAfterAbsorb(o.body, taken, source, p.getArmorValue(), (float) p.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
            // One suit: every blow any of them takes wears it.
            for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && p.getItemBySlot(slot).getItem() instanceof ArmorItem) p.getItemBySlot(slot).hurtAndBreak((int) Math.max(1, amount / 4), p, slot);
        }
        if (!source.is(DamageTypeTags.BYPASSES_RESISTANCE) && p.hasEffect(MobEffects.DAMAGE_RESISTANCE)) taken *= Math.max(0, 1 - .2F * (p.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier() + 1));
        if (!source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS)) taken = CombatRules.getDamageAfterMagicAbsorb(taken, EnchantmentHelper.getDamageProtection(p.serverLevel(), p, source));
        taken *= learns(source);
        o.body.setHealth(STAND);
        if (!o.body.takeHit(source, taken)) return false;
        double dealt = STAND - o.body.getHealth();
        if (o.body.isAlive()) o.body.setHealth(STAND);
        p.causeFoodExhaustion(source.getFoodExhaustion());
        lose(o, dealt, source);
        return true;
    }

    /** Learned the Hard Way: whatever has just hurt one of them hurts the next a third less. */
    double learns(DamageSource source) {
        if (!has(p, "learned") || count() < 2 && learned.isEmpty()) return 1;
        String kind = source.getMsgId() + (source.getEntity() == null ? "" : source.getEntity().getType().toString());
        boolean known = now() - learned.getOrDefault(kind, -1000L) < 400;
        learned.put(kind, now());
        return known ? 2 / 3.0 : 1;
    }

    /** {@code dealt} off one of them, or (Shared Out, over three hearts) off everyone near it alike. */
    private void lose(One o, double dealt, DamageSource source) {
        if (dealt <= 0) return;
        List<One> with = shares(o.at(), dealt);
        boolean mine = with != null && p.position().distanceToSqr(o.at()) < 64;
        if (with == null) { off(o, dealt); return; }
        double each = dealt / (with.size() + (mine ? 1 : 0));
        for (One other : with) off(other, each);
        if (mine) p.setHealth((float) Math.max(p.getHealth() - Math.min(each, own() - .5), 1));
        split(o.centre(), with, mine);
    }
    /** Everyone a heavy blow at {@code at} is shared between, or null if it isn't. */
    private @Nullable List<One> shares(Vec3 at, double dealt) {
        if (dealt <= 6 || whole() || !has(p, "shared_out")) return null;
        List<One> out = new ArrayList<>();
        for (One o : ones) if (o.at().distanceToSqr(at) < 64) out.add(o);
        return out;
    }
    private void split(Vec3 at, List<One> with, boolean mine) {
        for (One o : with) if (o.centre().distanceToSqr(at) > .5) show(p, Piece.DUP_SHARE, at, o.centre(), 1, o.body, 0);
        if (mine) show(p, Piece.DUP_SHARE, at, Casts.centre(p), 1, p, 0);
    }
    private void off(One o, double dealt) {
        double lost = Math.min(o.hearts, dealt);
        o.took += dealt;
        o.hearts -= lost;
        p.setHealth((float) Math.max(.5, p.getHealth() - lost));
        show(p, Piece.DUP_HEARTS, o.centre(), o.at().add(0, .1, 0), 1, null, 16 + Math.max(1, (int) Math.round(lost / 2)));
        if (o.hearts <= .01) fell(o); else tell();
    }
    /** One of them has nothing left: it folds shut where it stood, and drops nothing. */
    private void fell(One o) {
        fallen++;
        show(p, Piece.DUP_FALL, o.at(), o.at().add(o.body.getLookAngle().multiply(1, 0, 1)), 1, p, 0);
        sound(p, o.at(), SoundEvents.BOOK_PAGE_TURN, 1.6F, .5F);
        sound(p, o.at(), SoundEvents.PLAYER_HURT, .8F, .8F);
        gone(o);
        if (ones.isEmpty() && has(p, "down_to_one") && fallen > 0) {
            alone = now() + 160;
            show(p, Piece.DUP_FAN, Casts.centre(p), Casts.centre(p).add(StyleHits.level(p)), 1.3, p, fan(fallen + 1, fallen + 1, 1));
            say(p, "duplication.heroesevolved.down_to_one");
        } else say(p, "duplication.heroesevolved.one_fell");
    }

    // ---- A blow to the one they are in

    /**
     * How much of {@code amount} the body they are in can take (what hearts of their own they have over it included). A
     * blow past that ends the body, and only the body: {@link #after} puts them in the next.
     */
    float most(float amount, DamageSource source) {
        if (ones.isEmpty() || whole() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return amount;
        List<One> with = shares(p.position(), amount);
        if (with != null && !with.isEmpty()) {
            float each = amount / (with.size() + 1);
            for (One o : with) off(o, each);
            split(Casts.centre(p), with, false);
            amount = each;
            if (ones.isEmpty()) return amount;
        }
        double can = own() + p.getAbsorptionAmount();
        if (amount < can - .01) return amount;
        falling = true;
        return (float) Math.max(0, can);
    }
    void after() {
        if (!falling) return;
        falling = false;
        if (p.isAlive()) next();
    }
    /** The one they were in has gone down. They are the nearest of the rest. */
    boolean next() {
        One to = null;
        double least = Double.MAX_VALUE;
        for (One o : ones) if (o.here()) { double d = o.at().distanceToSqr(p.position()); if (d < least) { least = d; to = o; } }
        if (to == null) return false;
        fallen++;
        Vec3 was = p.position();
        show(p, Piece.DUP_FALL, was, was.add(StyleHits.level(p)), 1, p, 0);
        sound(p, was, SoundEvents.BOOK_PAGE_TURN, 1.6F, .5F);
        Told.screen(p);
        One into = to;
        if (p.getHealth() < into.hearts) p.setHealth((float) Math.min(p.getMaxHealth(), into.hearts));
        for (MobEffectInstance e : List.copyOf(p.getActiveEffects())) if (!e.getEffect().value().isBeneficial()) p.removeEffect(e.getEffect());
        p.clearFire();
        bring(into);
        move(p, into.at(), into.body.getYRot());
        gone(into);
        StyleMotion.evade(p, 10);
        p.invulnerableTime = 20;
        say(p, "duplication.heroesevolved.next_one");
        if (ones.isEmpty() && has(p, "down_to_one")) alone = now() + 160;
        pose(p, ArmPose.DUP_CHANGE, 12);
        return true;
    }
    static void move(ServerPlayer p, Vec3 to, float yaw) {
        p.teleportTo(p.serverLevel(), to.x, to.y, to.z, yaw, p.getXRot());
        // A test's player that never ticks has only what it is told.
        if (p.position().distanceToSqr(to) > .01) p.setPos(to);
        p.resetFallDistance();
        p.setDeltaMovement(Vec3.ZERO);
        if (p.connection != null) p.connection.send(new ClientboundSetEntityMotionPacket(p));
    }

    // ---- Which one they are in

    /** They are {@code o}, and {@code o} is where they were: places, hearts, what is in the blood, and how each was moving. */
    void change(One o) {
        if (!ones.contains(o) || !o.here()) return;
        Vec3 mine = p.position(), theirs = o.at(), motion = p.getDeltaMovement();
        float myYaw = p.getYRot(), theirYaw = o.body.getYRot();
        double own = own();
        List<MobEffectInstance> had = new ArrayList<>();
        for (MobEffectInstance e : List.copyOf(p.getActiveEffects())) if (!e.getEffect().value().isBeneficial()) { had.add(new MobEffectInstance(e)); p.removeEffect(e.getEffect()); }
        for (MobEffectInstance e : List.copyOf(o.body.getActiveEffects())) p.addEffect(new MobEffectInstance(e));
        o.body.removeAllEffects();
        for (MobEffectInstance e : had) o.body.addEffect(e);
        int fire = p.getRemainingFireTicks();
        p.setRemainingFireTicks(o.body.getRemainingFireTicks()); o.body.setRemainingFireTicks(fire);
        if (!whole()) o.hearts = Math.max(0, own);
        Feet.letGo(o);
        o.put(mine);
        o.body.face(myYaw);
        move(p, theirs, theirYaw);
        // Nothing moves: whoever they leave stands where they stood, if the one they are now had been standing somewhere.
        o.told(o.job.stays() && o.job != Job.FOLDED ? Job.SPOT : Job.FOLLOW, null, mine);
        crossed = now();
        if (has(p, "fresh_legs")) freshUntil = now() + 100;
        if (has(p, "mind_elsewhere")) MindElsewhere.leave(p, this, o, motion);
        lost(p, 0);
        tell();
    }

    /** Every foe that was after any of them has to look again; for {@code ticks} it can't find them. */
    void lost(ServerPlayer p, int ticks) {
        for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), m -> m.getTarget() != null && (m.getTarget() == p || whose(m.getTarget()) != null && whose(m.getTarget()).p == p)))
            if (!Casts.boss(mob)) { mob.setTarget(null); if (ticks > 0) Lost.add(mob, p, ticks); }
    }

    // ---- Each tick

    static void tickAll(MinecraftServer server) {
        for (Selves s : everyone()) s.tick();
        Lost.tick(server.overworld().getGameTime());
    }

    private void tick() {
        if (p.isRemoved() && !p.isAlive() || !wields(p)) { foldAll(true); ALL.remove(p.getUUID(), this); return; }
        after();
        long now = now();
        for (One o : ones()) {
            // Killed outright, or its place unloaded: hearts that aren't there can't be kept.
            if (!o.body.isAlive()) { off(o, o.hearts + .01); continue; }
            if (o.body.isRemoved()) { ones.remove(o); tell(); continue; }
            if (o.body.level() != p.level()) { gone(o); continue; }
        }
        // Whatever else sets their health never leaves the body they are in with less than nothing.
        if (!ones.isEmpty() && !whole() && own() < .5) {
            double others = p.getHealth() - own(), k = Math.max(0, p.getHealth() - .5) / Math.max(.01, others);
            for (One o : ones) o.hearts *= k;
        }
        if (whole()) while (ones.size() > 1) fold(ones.getLast());
        while (ones.size() > Math.max(1, limit() - 1)) { One last = ones.getLast(); fold(last); }
        if (foe != null && (!foe.isAlive() || foe.isRemoved() || foe.level() != p.level() || now - foeAt > 100 || foe.distanceToSqr(p) > 24 * 24)) foe = null;
        Feet.tick(this, now);
        if (now % 80 == 0 && !ones.isEmpty() && p.isAlive()) {
            // A full stomach feeds every one of them at once, and an empty one has all of them to feed.
            int food = p.getFoodData().getFoodLevel();
            if (food >= 18 && p.getHealth() < p.getMaxHealth()) for (One o : ones()) if (!whole()) { p.heal(1); p.causeFoodExhaustion(1.5F); }
            if (food <= 6) p.causeFoodExhaustion(1.2F * ones.size());
        }
        if (now % 10 == 0 && !ones.isEmpty()) tell();
        Reactions.tick(this, now);
        flag(p, DuplicationService.EYES, !ones.isEmpty() && has(p, "eyes_in_the_back"));
    }

    /** What is healed is healed in all of them alike: called before it lands, with how much will. */
    void healed(float amount) {
        if (ones.isEmpty() || whole()) return;
        double lands = Math.min(amount, p.getMaxHealth() - p.getHealth());
        if (lands <= 0) return;
        for (One o : ones) o.hearts += lands / count();
    }
    /** Even Shares: all of it, dealt out again, wherever they are. */
    boolean even() {
        if (ones.isEmpty() || whole()) return false;
        double each = p.getHealth() / (double) count();
        for (One o : ones) o.hearts = each;
        tell();
        return true;
    }

    /** Their own screen's little figures, and whose eyes are whose. */
    void tell() { Told.tell(this); }

    /** The one of them nearest the middle of their view, no more than {@code wide} radians off it, or null. */
    @Nullable One looked(double wide) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        One best = null;
        double least = Math.cos(wide);
        for (One o : ones) {
            if (!o.here()) continue;
            Vec3 to = o.centre().subtract(eye);
            double far = to.length(), dot = far < .5 ? 1 : to.scale(1 / far).dot(aim);
            // Near ones are wide: as far off the middle as half a body still counts.
            dot = Math.max(dot, Math.cos(Math.max(0, Math.acos(Math.clamp(dot, -1, 1)) - .45 / Math.max(1, far))));
            if (dot > least) { least = dot; best = o; }
        }
        return best;
    }
    @Nullable One nearest(Vec3 at, boolean free) {
        One best = null;
        double least = Double.MAX_VALUE;
        for (One o : ones) if (o.here() && (!free || o.job == Job.FOLLOW)) { double d = o.at().distanceToSqr(at); if (d < least) { least = d; best = o; } }
        return best;
    }

    static double off(Vec3 at, Vec3 a, Vec3 b) {
        Vec3 way = b.subtract(a);
        double len = way.lengthSqr(), t = len < 1e-6 ? 0 : Math.clamp(at.subtract(a).dot(way) / len, 0, 1);
        return at.distanceTo(a.add(way.scale(t)));
    }

    static void forget(ServerPlayer p) { Selves s = known(p); if (s != null) { s.foldAll(true); ALL.remove(p.getUUID()); } }
    static void clear() { for (Selves s : everyone()) for (One o : s.ones) if (!o.body.isRemoved()) o.body.discard(); ALL.clear(); Lost.clear(); }

    /** Foes that have lost track of which of them it was after. */
    static final class Lost {
        private record Seeker(ServerPlayer p, long until) {}
        private static final Map<UUID, Seeker> SEEKERS = new HashMap<>();
        static void add(Mob mob, ServerPlayer p, int ticks) { SEEKERS.put(mob.getUUID(), new Seeker(p, mob.getServer().overworld().getGameTime() + ticks)); }
        static boolean is(LivingEntity seeker, LivingEntity target) {
            Seeker s = SEEKERS.isEmpty() ? null : SEEKERS.get(seeker.getUUID());
            return s != null && (target == s.p || whose(target) != null && whose(target).p == s.p);
        }
        static void tick(long now) { if (!SEEKERS.isEmpty()) SEEKERS.values().removeIf(s -> now > s.until); }
        static void clear() { SEEKERS.clear(); }
    }
}
