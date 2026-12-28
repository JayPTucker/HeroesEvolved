package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.GrowthPayload;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.regeneration.Growth.Part;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Where harm meets what's grown: what's kept out, what's let in and grows, what a fall does, and what a fire can't. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RegenBody {
    private RegenBody() {}

    /** What's left of a blow once everything they've grown, been lent or are standing beside has had its go at it. Nothing cancels it. */
    public static float incoming(LivingEntity victim, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return amount;
        // Their own blow first: a blow from the floor, a club, the lightning they kept.
        if (source.getEntity() instanceof ServerPlayer by && by != victim && source.getDirectEntity() == by && RegenMoves.mine(by)) {
            if (Lives.ambush(by)) { amount *= 2; RegenMoves.show(by, com.jayptucker.heroesevolved.styles.Piece.REGEN_BLOW, RegenMoves.middle(victim), RegenMoves.middle(victim).add(0, 1, 0), 1.6, null, 0); }
            amount += RegenHidden.landing(by, victim);
        }
        if (!RegenerationService.moving()) amount = Bonds.passes(victim, source, amount);
        if (amount <= 0) return 0;
        RegenerationService.Taking taking = RegenerationService.taking();
        Growth k = taking != null ? taking.kind() : Growth.of(source);
        if (victim instanceof ServerPlayer p && RegenMoves.mine(p)) {
            if (k == Growth.CHAR && (wades(p) || Partners.burning(p)) && burnsThere(source)) return 0;
            amount *= Growths.GROWTHS.guard(p, k);
            if (RegenMoves.planted(p)) amount *= .6F;
        } else if (k != null) {
            Gifts.Lent lent = Gifts.lent(victim);
            if (lent != null && lent.of().contains(k)) amount *= RegenGeometry.guard(1);
            amount *= likeness(victim, k);
        }
        if (victim.getServer() != null) answered(victim, source);
        return amount;
    }
    /** Family Likeness: half of what somebody near them is guarded from. */
    private static float likeness(LivingEntity victim, Growth k) {
        float best = 1;
        if (!(victim.level() instanceof net.minecraft.server.level.ServerLevel level)) return 1;
        for (ServerPlayer p : level.players()) if (p != victim && p.distanceToSqr(victim) <= RegenGeometry.LIKENESS * RegenGeometry.LIKENESS && RegenMoves.mine(p) && RegenMoves.has(p, RegenSkills.FAMILY_LIKENESS) && RegenMoves.friend(p, victim))
            best = Math.min(best, 1 - (1 - Growths.GROWTHS.guard(p, k)) / 2);
        return Math.min(1, best);
    }
    /** A hand put on barbs, or on bitter: it's theirs now. A friend who's been lent some does the same. */
    private static void answered(LivingEntity victim, DamageSource source) {
        if (!(source.getEntity() instanceof LivingEntity by) || source.getDirectEntity() != by || source.is(DamageTypes.THORNS) || by == victim) return;
        ServerPlayer p; java.util.List<Growth> of;
        if (victim instanceof ServerPlayer mine && RegenMoves.mine(mine)) { p = mine; of = Growths.GROWTHS.kinds(mine); }
        else { Gifts.Lent lent = Gifts.lent(victim); if (lent == null) return; p = lent.by(); of = lent.of(); }
        if (!of.contains(Growth.BARBS) && !of.contains(Growth.BITTER) || !RegenMoves.foe(p, by)) return;
        if (of.contains(Growth.BARBS)) RegenMoves.leave(p, by, Growth.BARBS, .7, RegenMoves.away(victim.position(), by.position(), RegenMoves.forward(p)));
        if (of.contains(Growth.BITTER)) RegenMoves.leave(p, by, Growth.BITTER, .7, RegenMoves.away(victim.position(), by.position(), RegenMoves.forward(p)));
    }

    /** It got through. That's a wound, and there's something growing on it already. What they do to themselves with a weapon isn't one. */
    public static void hurt(ServerPlayer p, DamageSource source, float amount) {
        Recovery.hurt(p);
        RegenHidden.hurt(p, source);
        RegenerationService.Taking taking = RegenerationService.taking();
        if (taking != null) {
            Part part = Growths.GROWTHS.partFor(p, source);
            Growths.GROWTHS.wound(p, taking.kind(), part, amount, taking.by());
            if (taking.twice()) Growths.GROWTHS.wound(p, taking.kind(), part.other(), Math.max(amount, RegenGeometry.REAL), taking.by());
            if (RegenMoves.has(p, RegenSkills.SCAR_TISSUE)) { Growths.GROWTHS.mark(p, part, taking.friend()); if (taking.twice()) Growths.GROWTHS.mark(p, part.other(), taking.friend()); }
            return;
        }
        Growth k = Growth.of(source);
        if (k == null || source.getEntity() == p) return;
        LivingEntity by = source.getEntity() instanceof LivingEntity e ? e : null;
        if (source.is(DamageTypeTags.IS_FALL)) {
            Growths.GROWTHS.wound(p, k, Part.RIGHT_LEG, amount, by);
            Growths.GROWTHS.wound(p, k, Part.LEFT_LEG, amount, by);
            if (Mends.limping(p)) Mends.landed(p, amount);
            RegenHidden.crater(p, RegenSkills.fell(p));
            return;
        }
        Growths.GROWTHS.wound(p, k, Growths.GROWTHS.partFor(p, source), amount, by);
    }

    /** What's left of a fall: half, or nothing if they meant it. And on bone, it isn't a fall, it's a start. */
    public static float falls(ServerPlayer p, float blocks) {
        RegenSkills.falls(p, blocks);
        if (Partners.landed(p)) return 0;
        if (Strikes.slamming(p)) return 0;
        if (blocks > 3 && (Growths.GROWTHS.has(p, Part.RIGHT_LEG, Growth.BONE) || Growths.GROWTHS.has(p, Part.LEFT_LEG, Growth.BONE)))
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, RegenGeometry.FAST, 1, false, false));
        return .5F;
    }
    public static boolean stands(ServerPlayer p) { return RegenMoves.planted(p) || LastOneStanding.standing(p); }

    /** Charred legs, from Level 10: through fire, over hot stone, and through lava. */
    static boolean wades(ServerPlayer p) { return RegenMoves.level(p) >= 10 && (Growths.GROWTHS.has(p, Part.RIGHT_LEG, Growth.CHAR) || Growths.GROWTHS.has(p, Part.LEFT_LEG, Growth.CHAR)); }
    private static boolean burnsThere(DamageSource s) { return s.getEntity() == null && s.is(DamageTypeTags.IS_FIRE); }

    public static boolean martyr(LivingEntity t, DamageSource source) { return Recovery.martyr(t, source); }

    // ---- Each tick
    public static void tick(MinecraftServer server) {
        Growths.GROWTHS.tick(server);
        long now = server.overworld().getGameTime();
        Gifts.tick(now);
        for (Reserve.Pool pool : Growths.GROWTHS.pools()) {
            ServerPlayer p = pool.player;
            if (!p.isAlive() || p.isRemoved() || p.getServer() != server) continue;
            Lives.tick(p, now);
            RegenHidden.tick(p, now);
            Partners.tick(p, now);
            if (p.isInLava() && wades(p)) {
                Growths.GROWTHS.stay(p);
                p.resetFallDistance();
                var v = p.getDeltaMovement();
                if (now % 2 == 0 && v.y < 0 && !p.isShiftKeyDown()) com.jayptucker.heroesevolved.combat.StyleMotion.push(p, new net.minecraft.world.phys.Vec3(v.x * 1.25, Math.min(.12, v.y + .1), v.z * 1.25));
            }
        }
    }
    public static void clear() { RegenSkills.clear(); }

    /** Nothing goes for somebody it thinks is dead. */
    @SubscribeEvent public static void target(LivingChangeTargetEvent e) { if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && Lives.feigning(p)) e.setCanceled(true); }
    /** Nobody swings lying down: trying gets them up. */
    @SubscribeEvent public static void attack(AttackEntityEvent e) { if (e.getEntity() instanceof ServerPlayer p && Lives.feigning(p)) { Lives.getUp(p); e.setCanceled(true); } }
    /** Whoever comes into view sees what's grown (vanilla only syncs your own). */
    @SubscribeEvent public static void track(PlayerEvent.StartTracking e) {
        if (!(e.getTarget() instanceof ServerPlayer target) || !(e.getEntity() instanceof ServerPlayer viewer) || !Growths.GROWTHS.authorized(target)) return;
        GrowthPayload seen = Growths.GROWTHS.payload(target);
        for (int k : seen.kinds()) if (k != 0) { PacketDistributor.sendToPlayer(viewer, seen); return; }
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) Growths.GROWTHS.told(p); }
}
