package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * A renegade's fight (a turned villager, or one of the Company's taken assets): the bosses skill's rules on a mob that
 * keeps its person inside ({@link Mercy}). Every number is in {@link RenegadeGeometry}.
 * <ul>
 *   <li><b>Phases.</b> I: its ordinary moves, in turn. II (at {@link RenegadeGeometry#PHASE_TWO}): unbound, its signature,
 *   follow-up patterns, and a ward. III (when its falter passes unreached): breaking, faster, its ward again at half.</li>
 *   <li><b>The ward</b> is a {@link BossLocks.Lock#SHIELD} lock: while it stands nothing reaches the body. Powers break it
 *   ({@link BossLocks#hitFactor}: plain weapons half, a power fully, its key more; an aimed key from range), and so does a
 *   Nullifier round, at once. Broken, it reels open.</li>
 *   <li><b>Anti-cheese.</b> A cap on one blow and on one second, falloff for blows from far off, a leash to its bell (it
 *   walks home; one whose power teleports blinks home when it is left alone far from it), healing when idle (never past
 *   its phase), and a drag that pulls a climber down to it.</li>
 *   <li><b>Party scaling</b> by {@link BossScaling}: the fighters' powers and levels set its health, blows and warnings.</li>
 * </ul>
 */
public final class RenegadeFight implements BossLocks.Lockable {
    private static final ResourceLocation BODY = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "renegade_body");
    private static final ResourceLocation PARTY = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "renegade_party");
    private static final String PHASE_TAG = HeroesEvolved.MOD_ID + "_renegade_phase";
    private static final String ANCHOR_TAG = HeroesEvolved.MOD_ID + "_renegade_anchor";

    final GiftedMob g;
    private int phase;
    private float ward, wardMax;
    private final float[] ring = new float[RenegadeGeometry.SECOND];
    private int ringAt = -1;
    private int climbing, dragReadyAt, awayTicks;
    private boolean leashed;
    private float weight = 1, average = 1;
    /** Its rematch tier ({@code combat/BossRematch}): the most renegades any fighter near has ended, held for the fight. */
    private int rematch;
    /** When each move was last used: the rotation picks the one longest unused ("rotation, not dice"). */
    final Map<String, Integer> lastUsed = new HashMap<>();
    /** The move that must come next (a pattern's second half), or null. */
    String followUp;
    private boolean inPattern;

    RenegadeFight(GiftedMob g) {
        this.g = g;
        Mob mob = g.mob;
        phase = Math.max(1, mob.getPersistentData().getInt(PHASE_TAG));
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && !health.hasModifier(BODY)) {
            float share = mob.getHealth() / mob.getMaxHealth();
            health.addOrReplacePermanentModifier(new AttributeModifier(BODY, RenegadeGeometry.HEALTH_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            mob.setHealth(Math.max(1, share * mob.getMaxHealth()));
        }
        if (phase >= 2) g.unbound = true;
        // A taken asset is leashed to where the Company set it down, not to the village it was taken from.
        if (g.gift.origin() == Gift.Origin.ASSET && !mob.getPersistentData().contains(ANCHOR_TAG))
            mob.getPersistentData().putLong(ANCHOR_TAG, mob.blockPosition().asLong());
    }

    /** Where its leash is tied: its village's bell, or where a taken asset was set down. */
    BlockPos anchor() {
        var data = g.mob.getPersistentData();
        return data.contains(ANCHOR_TAG) ? BlockPos.of(data.getLong(ANCHOR_TAG)) : g.gift.home();
    }

    /** Whether {@code gift} fights as a renegade: hostile, with a person inside to reach. */
    static boolean applies(Gift gift) { return Mercy.reachable(gift); }

    public int phase() { return phase; }
    public float ward() { return ward; }
    public float wardMax() { return wardMax; }
    public boolean warded() { return ward > 0; }
    public float weight() { return weight; }
    public boolean leashed() { return leashed; }
    /** Its blows against these fighters. */
    float blows() { return BossScaling.blowScale(average) * com.jayptucker.heroesevolved.combat.BossRematch.blows(rematch); }
    /** Its warnings against these fighters. */
    float windups() { return BossScaling.windupScale(average); }
    /** Its rest between moves: shorter while breaking. */
    float rest() { return phase >= 3 ? RenegadeGeometry.BREAKING_REST : 1; }
    /** How high idle healing may bring it: never back over the line of the phase it is in. */
    float healTop() { return phase >= 3 ? RenegadeGeometry.PHASE_THREE : phase == 2 ? RenegadeGeometry.PHASE_TWO : 1; }

    // ------------------------------------------------------------------
    // Each tick
    // ------------------------------------------------------------------

    void tick(int now, LivingEntity target, boolean dampened) {
        Mob mob = g.mob;
        if (dampened && ward > 0) breakWard(null, "The Nullifier's quiet tears " + g.gift.name() + "'s ward away!");
        if (now % 40 == 0) party(now);
        float share = mob.getHealth() / mob.getMaxHealth();
        if (phase < 2 && share <= RenegadeGeometry.PHASE_TWO) enter(2);
        // Breaking: it faltered, nobody reached the person inside, and it rose again.
        if (phase == 2 && Mercy.faltered(mob) && !g.staggered() && Mercy.reach(mob) <= 0 && share <= RenegadeGeometry.PHASE_THREE) enter(3);
        leash(now, target, dampened);
        if (target != null && !dampened && !g.staggered() && g.casting == null) climb(now, target);
    }

    // ------------------------------------------------------------------
    // Phases
    // ------------------------------------------------------------------

    /** A new phase: a shove, a breath of resistance, a sound, a line, the bar's colour, and (II, III) its ward. */
    void enter(int to) {
        if (to <= phase) return;
        Mob mob = g.mob;
        ServerLevel level = g.level();
        phase = to;
        mob.getPersistentData().putInt(PHASE_TAG, phase);
        followUp = null;
        if (g.casting != null) g.cancelCast(false);
        if (!g.unbound) g.unbind(); // its burst, roar and followers (an unbound renegade has its signature)
        Vec3 at = mob.position();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(RenegadeGeometry.SHOVE),
                e -> e != mob && MobMoves.foe(g, e))) {
            Vec3 away = e.position().subtract(at).multiply(1, 0, 1);
            if (away.lengthSqr() < 1e-4) away = new Vec3(1, 0, 0);
            MobMoves.push(e, away.normalize().scale(1.1).add(0, .45, 0));
        }
        mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, RenegadeGeometry.PHASE_GUARD, 2, false, false, false));
        wardMax = mob.getMaxHealth() * RenegadeGeometry.WARD_SHARE * (phase >= 3 ? .5F : 1);
        ward = wardMax;
        SetPiecePayload.send(level, Piece.GIFT_UNBOUND, at, at.add(0, 1, 0), MimicColors.index(g.movePower().getPath()) + .5F, mob);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.4F, phase >= 3 ? .6F : .9F);
        if (phase >= 3) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2, .8F);
            g.readyAt = g.now() + 10;
        }
        Component line = phase >= 3
                ? Component.literal(g.gift.name() + " is breaking apart. Its gift is all that's left of them now.").withStyle(ChatFormatting.DARK_RED)
                : Component.literal(g.gift.name() + " raises a ward. Break it with your powers.").withStyle(g.gift.rarity().color);
        for (ServerPlayer p : g.near(48)) p.displayClientMessage(line, true);
        g.sync();
    }

    /** The bar's colour for its phase: its rarity, then red when breaking. */
    BossEvent.BossBarColor color() { return phase >= 3 ? BossEvent.BossBarColor.RED : g.gift.rarity().bar; }

    /** What the bar adds after its name: the phase and the ward. */
    String barTag() {
        String s = phase >= 3 ? "BREAKING" : phase == 2 ? "UNBOUND" : "";
        if (ward > 0) s += (s.isEmpty() ? "" : "  ") + "Ward " + Math.round(100 * ward / wardMax) + "%";
        return s;
    }

    // ------------------------------------------------------------------
    // Blows on it
    // ------------------------------------------------------------------

    /** What reaches the body of a blow of {@code amount}: the ward first, then falloff and the caps. */
    float incoming(DamageSource source, float amount) {
        if (com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source)) return amount;
        Mob mob = g.mob;
        Entity attacker = source.getEntity();
        if (attacker != null && attacker != mob) {
            double d = attacker.distanceTo(mob);
            if (d > RenegadeGeometry.FALLOFF_FULL)
                amount *= (float) Math.clamp(1 - (d - RenegadeGeometry.FALLOFF_FULL) / (RenegadeGeometry.FALLOFF_NONE - RenegadeGeometry.FALLOFF_FULL), 0, 1);
        }
        if (amount <= 0) return 0;
        if (ward > 0) {
            float factor = BossLocks.hitFactor(source, BossLocks.Lock.SHIELD);
            if (factor <= 0) factor = .25F; // a golem, a trap: it chips, barely
            ward -= amount * factor;
            AbilityEffects.send(g.level(), Kind.PSYCHIC_IMPACT, mob.getBoundingBox().getCenter(),
                    attacker != null ? attacker.getEyePosition() : mob.getEyePosition(), .6);
            if (ward <= 0) breakWard(attacker instanceof ServerPlayer p ? p : null, null);
            else g.sync();
            return 0;
        }
        float max = mob.getMaxHealth();
        amount = Math.min(amount, Math.max(RenegadeGeometry.HIT_CAP_MIN, RenegadeGeometry.HIT_CAP * max));
        int now = g.now();
        if (ringAt != now) {
            // Clear the slots since the last blow (each slot is one tick of the last second).
            for (int t = Math.max(ringAt + 1, now - RenegadeGeometry.SECOND + 1); t <= now; t++) ring[Math.floorMod(t, RenegadeGeometry.SECOND)] = 0;
            if (ringAt < now - RenegadeGeometry.SECOND) java.util.Arrays.fill(ring, 0);
            ringAt = now;
        }
        float taken = 0;
        for (float f : ring) taken += f;
        amount = Math.min(amount, Math.max(0, RenegadeGeometry.SECOND_CAP * max - taken));
        ring[Math.floorMod(now, RenegadeGeometry.SECOND)] += amount;
        return amount;
    }

    /** The ward breaks: it reels open, and everyone near sees and hears it. */
    void breakWard(ServerPlayer by, String line) {
        if (ward <= 0 && wardMax <= 0) return;
        ward = 0;
        Mob mob = g.mob;
        ServerLevel level = g.level();
        g.falter(RenegadeGeometry.WARD_STAGGER);
        Vec3 c = mob.getBoundingBox().getCenter();
        AbilityEffects.send(level, Kind.PSYCHIC_IMPACT, c, c.add(0, 1, 0), 2.2);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.6F, .6F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.SHIELD_BREAK, SoundSource.HOSTILE, 1.2F, .5F);
        Component text = Component.literal(line != null ? line : (by != null ? by.getName().getString() + " breaks " : "Something breaks ")
                + g.gift.name() + "'s ward!").withStyle(ChatFormatting.YELLOW);
        for (ServerPlayer p : g.near(48)) p.displayClientMessage(text, true);
        g.sync();
    }

    @Override public BossLocks.Lock lock() { return ward > 0 && g.mob.isAlive() ? BossLocks.Lock.SHIELD : null; }
    @Override public Vec3 aimPoint() { return g.mob.getBoundingBox().getCenter(); }
    @Override public Entity body() { return g.mob; }

    /** An aimed power use answered the ward from range (a lance, a beam, a thrown stone). */
    @Override
    public void answered(ServerPlayer player, BossLocks.Key key) {
        if (ward <= 0) return;
        ward -= wardMax * (key.strong() ? BossLocks.STRONG_AIMED : BossLocks.GOOD_AIMED);
        Vec3 c = aimPoint();
        AbilityEffects.send(g.level(), Kind.PSYCHIC_IMPACT, c, player.getEyePosition(), 1.2);
        g.level().playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.4F, .7F);
        if (ward <= 0) breakWard(player, null);
        else g.sync();
    }

    /** The ward's share left, 0..100, for the client. */
    int wardPercent() { return wardMax <= 0 || ward <= 0 ? 0 : Math.max(1, Math.round(100 * ward / wardMax)); }

    /** Idle: the ward grows back while nobody fights it (leaving doesn't win the fight either). */
    void regrow() {
        if (phase >= 2 && wardMax > 0 && ward < wardMax) { ward = Math.min(wardMax, ward + wardMax / 40); g.sync(); }
    }

    // ------------------------------------------------------------------
    // Party scaling
    // ------------------------------------------------------------------

    private void party(int now) {
        Mob mob = g.mob;
        boolean fighting = now - g.lastCombat < 200 || now - g.lastDamaged < 200;
        int baseline = RenegadeGeometry.baseline(g.gift.rarity());
        float w = 0;
        int n = 0;
        java.util.List<ServerPlayer> fighters = new java.util.ArrayList<>();
        for (ServerPlayer p : g.near(RenegadeGeometry.PARTY_REACH)) {
            if (p.isCreative() || !p.isAlive()) continue;
            w += BossScaling.strength(p, baseline);
            n++;
            fighters.add(p);
        }
        float want = weight;
        int tier = rematch;
        if (fighting && n > 0) {
            average = w / n;
            // Peter or Claire with them counts a third of a fighter, on its health only (BossScaling.COMPANION).
            want = Math.max(weight, w + BossScaling.companionWeight(fighters)); // never shrinks mid-fight
            tier = Math.max(rematch, com.jayptucker.heroesevolved.combat.BossRematch.tier(fighters, com.jayptucker.heroesevolved.combat.BossRematch.Boss.RENEGADE));
        } else if (!fighting && now - g.lastCombat > 600 && now - g.lastDamaged > 600) { want = 1; average = 1; tier = 0; }
        if (Math.abs(want - weight) < .01F && tier == rematch) return;
        weight = want;
        rematch = tier;
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) return;
        float share = mob.getHealth() / mob.getMaxHealth();
        float scale = BossScaling.healthScale(weight) * com.jayptucker.heroesevolved.combat.BossRematch.health(rematch);
        if (Math.abs(scale - 1) < .01F) health.removeModifier(PARTY);
        else health.addOrUpdateTransientModifier(new AttributeModifier(PARTY, scale - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        mob.setHealth(Math.max(1, share * mob.getMaxHealth()));
        if (wardMax > 0) { float s = ward / wardMax; wardMax = mob.getMaxHealth() * RenegadeGeometry.WARD_SHARE * (phase >= 3 ? .5F : 1); ward = s * wardMax; }
    }

    // ------------------------------------------------------------------
    // The leash
    // ------------------------------------------------------------------

    private void leash(int now, LivingEntity target, boolean dampened) {
        Mob mob = g.mob;
        BlockPos home = anchor();
        if (home == null) return;
        double far = Math.sqrt(mob.blockPosition().distSqr(home));
        if (far > RenegadeGeometry.LEASH) leashed = true;
        else if (far < RenegadeGeometry.HOME) leashed = false;
        if (leashed) {
            mob.setTarget(null);
            if (now % 20 == 0) mob.getNavigation().moveTo(home.getX() + .5, home.getY(), home.getZ() + .5, 1.2);
        }
        if ((target == null || leashed) && far > RenegadeGeometry.HOME) awayTicks++;
        else awayTicks = 0;
        // Only a power that really teleports blinks (MobMoves.teleports), and not while nullified; the rest walk home,
        // and one walled in stays where it is (it heals there all the same, never past its phase).
        if (awayTicks >= RenegadeGeometry.LEASH_IDLE) { awayTicks = 0; if (!dampened && MobMoves.teleports(g.movePower())) blinkHome(home); }
    }

    /** It steps home through its gift (Space-Time or Vibe only): a burst where it was and where it lands. */
    private void blinkHome(BlockPos home) {
        Mob mob = g.mob;
        ServerLevel level = g.level();
        Vec3 from = mob.position();
        Vec3 to = null;
        for (int i = 0; i < 12 && to == null; i++) {
            BlockPos at = home.offset(mob.getRandom().nextInt(7) - 3, 0, mob.getRandom().nextInt(7) - 3);
            at = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
            Vec3 v = Vec3.atBottomCenterOf(at);
            if (level.noCollision(mob, mob.getType().getDimensions().makeBoundingBox(v))) to = v;
        }
        if (to == null) return;
        if (com.jayptucker.heroesevolved.ability.registry.ModAbilities.VIBE_ID.equals(g.movePower())) {
            if (MobVibe.step(g, to)) leashed = false;
            return;
        }
        AbilityEffects.send(level, Kind.TEMPORAL_BURST, from, from.add(0, 1, 0), 1.2);
        mob.teleportTo(to.x, to.y, to.z);
        mob.getNavigation().stop();
        leashed = false;
        AbilityEffects.send(level, Kind.TEMPORAL_BURST, to, to.add(0, 1, 0), 1.2);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1, .7F);
    }

    // ------------------------------------------------------------------
    // A foe it can't reach
    // ------------------------------------------------------------------

    private void climb(int now, LivingEntity target) {
        Mob mob = g.mob;
        if (!(target instanceof Player) || target.getY() - mob.getY() < RenegadeGeometry.DRAG_ABOVE || !target.onGround()) { climbing = 0; return; }
        if (now % 10 != 0) return;
        Path path = mob.getNavigation().createPath(target, 0);
        if (path != null && path.canReach()) { climbing = 0; return; }
        climbing += 10;
        if (climbing < RenegadeGeometry.DRAG_AFTER || now < dragReadyAt || mob.distanceTo(target) > RenegadeGeometry.DRAG_REACH || !mob.hasLineOfSight(target)) return;
        climbing = 0;
        dragReadyAt = now + RenegadeGeometry.DRAG_COOLDOWN;
        drag(target);
    }

    /**
     * Drags a climber down: a grip line from its hand that holds {@link RenegadeGeometry#DRAG_WINDUP} ticks (the warning:
     * step out of its sight and it misses), then a pull to the ground at its feet. No fall damage: it is a reposition,
     * not a blow.
     */
    void drag(LivingEntity target) {
        Mob mob = g.mob;
        ServerLevel level = g.level();
        g.face(target);
        level.playSound(null, mob.blockPosition(), SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.HOSTILE, 1.4F, .7F);
        for (int t = 0; t < RenegadeGeometry.DRAG_WINDUP; t += 4) {
            g.later(t, () -> { if (target.isAlive()) AbilityEffects.send(level, Kind.TK_GRIP, MobMoves.hand(mob), target.getBoundingBox().getCenter(), .7); });
        }
        g.later(RenegadeGeometry.DRAG_WINDUP, () -> {
            if (!target.isAlive() || target.level() != mob.level() || !mob.hasLineOfSight(target)
                    || mob.distanceTo(target) > RenegadeGeometry.DRAG_REACH + 4) return;
            Vec3 to = mob.position().add(mob.getLookAngle().multiply(1, 0, 1).normalize().scale(2.5));
            Vec3 v = to.subtract(target.position());
            MobMoves.push(target, new Vec3(v.x * .25, Math.min(0, v.y * .2) - .2, v.z * .25));
            target.fallDistance = 0;
            target.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, false, false, false));
            AbilityEffects.send(level, Kind.TK_LAUNCH, MobMoves.hand(mob), target.getBoundingBox().getCenter(), 1.2);
            level.playSound(null, target.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 1.2F, .6F);
            if (target instanceof ServerPlayer p)
                p.displayClientMessage(Component.literal(g.gift.name() + " drags you down!").withStyle(ChatFormatting.RED), true);
        });
    }

    // ------------------------------------------------------------------
    // Choosing: rotation and patterns
    // ------------------------------------------------------------------

    /** Records {@code move} as used, and sets up the pattern it opens (phases II and III). */
    void used(MobMoves.Move move, java.util.List<MobMoves.Move> known) {
        lastUsed.put(move.id(), g.now());
        if (inPattern) {
            // The pattern is over: it slumps, open (Mercy can reach the person inside while it is spent).
            inPattern = false;
            g.spent(GiftGeometry.SLUMP);
            return;
        }
        if (phase < 2) return;
        String next = GiftGeometry.follow(move.id());
        if (next == null) return;
        for (MobMoves.Move m : known) if (m.id().equals(next)) {
            followUp = next;
            inPattern = true;
            g.readyAt = g.now() + (phase >= 3 ? GiftGeometry.FOLLOW_GAP_BREAKING : GiftGeometry.FOLLOW_GAP);
            return;
        }
    }

    /** A broken pattern (its cast broken, it staggered) ends without a slump. */
    void interrupted() { followUp = null; inPattern = false; }

    /** Whether a mob of this gift keeps its full renegade fight (for tests and admin). */
    public static RenegadeFight of(Entity e) {
        GiftedMob g = GiftedMobs.of(e);
        return g == null ? null : g.fight;
    }

    /** Every renegade's ward in the level near {@code at}, for aimed answers ({@link BossLocks#used}). */
    public static java.util.List<BossLocks.Lockable> lockables(ServerLevel level, net.minecraft.world.phys.AABB box) {
        java.util.List<BossLocks.Lockable> out = new java.util.ArrayList<>();
        for (GiftedMob g : GiftedMobs.all())
            if (g.fight != null && g.mob.level() == level && g.fight.ward > 0 && box.contains(g.mob.position())) out.add(g.fight);
        return out;
    }

    /** Admin: forces its next phase. */
    public void advance() { enter(phase + 1); }

    /** One line for admins: its phase, health, ward, party weight and leash. */
    public String describe() {
        Mob mob = g.mob;
        return g.gift.name() + ": phase " + phase + (phase >= 3 ? " (breaking)" : phase == 2 ? " (unbound)" : "")
                + ", " + Math.round(mob.getHealth()) + "/" + Math.round(mob.getMaxHealth()) + " health"
                + (ward > 0 ? ", ward " + wardPercent() + "%" : ", no ward")
                + ", party x" + String.format(java.util.Locale.ROOT, "%.2f", weight)
                + (leashed ? ", walking home" : "") + (com.jayptucker.heroesevolved.dampener.Dampening.dampened(mob)
                        ? g.wits != null && g.wits.armed ? ", dampened (fighting with a sword)" : ", dampened" : "")
                + (g.wits != null && g.wits.stuck() ? ", stuck" : "")
                + (Renegades.wrecked(mob) > 0 ? ", " + Renegades.wrecked(mob) + " blocks torn out" : "");
    }

    /** The nearest renegade fight to {@code at} within {@code radius}, or null. */
    public static RenegadeFight nearest(ServerLevel level, Vec3 at, double radius) {
        RenegadeFight best = null;
        double bestD = radius * radius;
        for (GiftedMob g : GiftedMobs.all()) {
            if (g.fight == null || g.mob.level() != level || !g.mob.isAlive()) continue;
            double d = g.mob.distanceToSqr(at);
            if (d < bestD) { bestD = d; best = g.fight; }
        }
        return best;
    }

    /** Admin: what an admin action did to the nearest renegade ({@code what}: status, phase or ward). */
    public static String admin(ServerLevel level, Vec3 at, String what) {
        RenegadeFight f = nearest(level, at, 64);
        if (f == null) return "No renegade or Company asset within 64 blocks.";
        switch (what) {
            case "phase" -> { if (f.phase >= 3) return f.g.gift.name() + " is already breaking."; f.advance(); }
            case "ward" -> { if (f.ward <= 0) return f.g.gift.name() + " has no ward up."; f.breakWard(null, "An admin breaks " + f.g.gift.name() + "'s ward."); }
            case "wreck" -> {
                if (Renegades.of(f.g.mob) == null) return f.g.gift.name() + " isn't laying siege to a village.";
                int n = Renegades.wreckNow(f.g.mob);
                return n == 0 ? f.g.gift.name() + " found no house it could tear at (or mobGriefing is off)."
                        : f.g.gift.name() + " tore " + n + " blocks out of a house; " + Renegades.wrecked(f.g.mob) + " in all, mended when the siege ends.";
            }
            default -> { }
        }
        return f.describe();
    }
}
