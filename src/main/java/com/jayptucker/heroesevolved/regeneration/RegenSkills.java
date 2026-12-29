package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.regeneration.Growth.Part;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Regeneration's skill tree: three branches, each open from the start. <b>Adaptation</b>, what they're made of; <b>Martyr</b>, other
 * people's wounds; <b>Recovery</b>, going down and getting up. Ids are the older trees' wherever a skill is still what it was.
 */
public final class RegenSkills {
    // Adaptation
    public static final String RECKLESS_ABANDON = "regeneration_1_0", CALLUS = "regeneration_1_2", BELT_AND_BRACES = "regeneration_belt_and_braces", CLEAN_BREAK = "regeneration_clean_break",
            WRECKING_BALL = "regeneration_wrecking_ball", SPLINTERS = "regeneration_splinters", ALL_MINE = "regeneration_all_mine", FAIR_SHARES = "regeneration_fair_shares",
            MIXED_BLESSING = "regeneration_mixed_blessing", PERFECT_ADAPTATION = "regeneration_perfect_adaptation";
    // Martyr
    public static final String SHARED_BLOOD = "regeneration_0_0", STRONG_STUFF = "regeneration_strong_stuff", PASS_IT_ON = "regeneration_pass_it_on", SCAR_TISSUE = "regeneration_0_2",
            FAMILY_LIKENESS = "regeneration_family_likeness", MARTYR = "regeneration_martyr";
    // Recovery
    public static final String BACK_ON_YOUR_FEET = "regeneration_2_0", RAW_BONE = "regeneration_raw_bone", QUICK_RECOVERY = "regeneration_2_2", STILL_WARM = "regeneration_still_warm",
            EMPTY_SUIT = "regeneration_empty_suit", NOT_DEAD_YET = "regeneration_not_dead_yet", SECOND_WIND = "regeneration_second_wind";

    private RegenSkills() {}

    public static boolean has(ServerPlayer p, String id) { return SkillTreeService.has(p, id); }

    /** A node's own key, by what it's called. */
    public static AbilityAction action(SkillCatalog.Node node) {
        String what = node.id().substring("regeneration_".length());
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> canUse(c.player(), what))
                .activate(c -> {
                    boolean done = activate(c.player(), what);
                    if (done) MasteryService.markPowerUse(c.player(), ModAbilities.REGENERATION_ID);
                    return done;
                })
                .followUp(c -> followUp(c, what)).build();
    }
    /** Whether a skill can be used now. Each says why not, so a refused press costs nothing. */
    static boolean canUse(ServerPlayer p, String what) {
        if (!RegenMoves.mine(p) || p.isSpectator() || BodyService.isDowned(p) || Lives.feigning(p)) return false;
        return switch (what) {
            case "1_1" -> Growths.GROWTHS.grown(p) > 0 && !Growths.GROWTHS.surging(p) || RegenMoves.refuse(p, "regen.heroesevolved.nothing_grown");
            case "last_one_standing" -> LastOneStanding.canUse(p);
            case "take_the_wound" -> wounded(p) != null || RegenMoves.refuse(p, "regen.heroesevolved.nobody_hurt");
            case "give_it_here" -> !cursed(p).isEmpty() || RegenMoves.refuse(p, "regen.heroesevolved.nothing_on_them");
            case "lend_a_hand" -> !BodyService.missing(p, BodyService.Limb.LEFT_ARM) ? reached(p) != null || control(p) != null || RegenMoves.refuse(p, "regen.heroesevolved.nothing_there") : RegenMoves.refuse(p, "regen.heroesevolved.no_arm");
            case "revive" -> dying(p) != null || RegenMoves.refuse(p, "regen.heroesevolved.nobody_dying");
            default -> true;
        };
    }
    static boolean activate(ServerPlayer p, String what) {
        return switch (what) {
            case "0_1" -> bloodletting(p);
            case "1_1" -> adrenalRush(p);
            case "last_one_standing" -> LastOneStanding.activate(p, RegenMoves.tier(p));
            case "take_the_wound" -> takeTheWound(p);
            case "give_it_here" -> giveItHere(p);
            case "lend_a_hand" -> lendAHand(p);
            case "revive" -> revive(p);
            default -> false;
        };
    }
    public static boolean followUp(AbilityUseContext c, String what) { return what.equals("last_one_standing") && LastOneStanding.followUp(c.player()); }

    // ---- Adaptation
    /** Adrenal Rush: everything they've grown comes off at once. Each one's a heart, and it all goes in the legs. */
    static boolean adrenalRush(ServerPlayer p) {
        List<Growth> of = Growths.GROWTHS.kinds(p);
        int n = Growths.GROWTHS.shed(p);
        if (n == 0) return false;
        p.heal(2 * n);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 3, false, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.JUMP, 40, 1, false, false));
        RegenMoves.pose(p, ArmPose.REGEN_PUMP, 14);
        RegenMoves.show(p, Piece.REGEN_BURST, p.position(), p.position().add(0, 1, 0), 1.6, null, Mends.seed(of));
        RegenMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.4F, 1.6F);
        RegenMoves.sound(p, p.position(), SoundEvents.BONE_BLOCK_BREAK, 1, 1.4F);
        return true;
    }

    // ---- Martyr
    /** Bloodletting: a cut palm, and a fan of it six blocks ahead. Friends mend and are clean, and the dead burn. */
    static boolean bloodletting(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        float amount = 4 + RegenMoves.tier(p);
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(RegenGeometry.LET), x -> x != p && x.isAlive() && !x.isSpectator())) {
            Vec3 to = RegenMoves.middle(t).subtract(eye);
            if (to.length() > RegenGeometry.LET || to.normalize().dot(aim) < .55 || !StyleHits.exposed(p, eye, RegenMoves.middle(t))) continue;
            if (t.isInvertedHealAndHarm()) {
                if (!Allies.spares(p, t)) { StyleHits.hurt(t, com.jayptucker.heroesevolved.ability.PowerDamage.of(p), amount); t.igniteForSeconds(2); }
            } else if (RegenMoves.friend(p, t)) {
                RegenMoves.heal(p, t, amount);
                clean(t);
                RegenerationService.share(p, t);
            }
        }
        RegenMoves.pay(p, 2);
        RegenMoves.show(p, Piece.REGEN_FAN, eye.add(0, -.3, 0), eye.add(aim.scale(6)), 1, p);
        RegenMoves.pose(p, ArmPose.REGEN_FLING, 12);
        RegenMoves.sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.3F);
        RegenMoves.sound(p, p.position(), SoundEvents.HONEY_BLOCK_BREAK, 1, .7F);
        return true;
    }
    private static int clean(LivingEntity t) {
        int n = t.isOnFire() ? 1 : 0;
        t.clearFire();
        for (MobEffectInstance e : List.copyOf(t.getActiveEffects())) if (!e.getEffect().value().isBeneficial() && t.removeEffect(e.getEffect())) n++;
        return n;
    }
    private static LivingEntity wounded(ServerPlayer p) {
        LivingEntity f = RegenMoves.aimFriend(p, RegenGeometry.PALM);
        if (f != null && f.getHealth() < f.getMaxHealth()) return f;
        return RegenMoves.friends(p, p.position(), RegenGeometry.PALM).stream().filter(t -> t.getHealth() < t.getMaxHealth()).max(java.util.Comparator.comparingDouble(t -> t.getMaxHealth() - t.getHealth())).orElse(null);
    }
    /** Take the Wound: a palm on it, and it's theirs: up to four hearts of it, and whatever it was. */
    static boolean takeTheWound(ServerPlayer p) {
        LivingEntity f = wounded(p);
        if (f == null) return false;
        float taken = Math.min(8, f.getMaxHealth() - f.getHealth());
        var source = f.getLastDamageSource();
        RegenMoves.heal(p, f, taken);
        RegenerationService.takeFor(p, f, source == null ? p.damageSources().generic() : source, Math.max(RegenGeometry.REAL, taken * .6F), false);
        RegenerationService.share(p, f);
        RegenMoves.pose(p, ArmPose.REGEN_DRAW, 14);
        RegenMoves.show(p, Piece.REGEN_STREAM, RegenMoves.middle(f), RegenMoves.hand(p), 6, p);
        RegenMoves.sound(p, f.position(), SoundEvents.HONEY_BLOCK_SLIDE, 1, .8F);
        return true;
    }
    private static boolean ill(LivingEntity t) { return t.isOnFire() || t.getTicksFrozen() > 0 || t.getActiveEffects().stream().anyMatch(e -> !e.getEffect().value().isBeneficial()); }
    private static List<LivingEntity> cursed(ServerPlayer p) { return RegenMoves.friends(p, p.position(), RegenGeometry.JUMPS).stream().filter(RegenSkills::ill).toList(); }
    /** Give It Here: every fire, poison and curse on them. It's one good wound, and fire if any of it was. */
    static boolean giveItHere(ServerPlayer p) {
        boolean fire = false;
        int n = 0;
        for (LivingEntity f : cursed(p)) {
            fire |= f.isOnFire();
            f.setTicksFrozen(0);
            n += clean(f);
            RegenMoves.show(p, Piece.REGEN_STREAM, RegenMoves.middle(f), RegenMoves.middle(p), RegenGeometry.JUMPS_TICKS, p);
        }
        if (n == 0) return false;
        boolean burnt = fire;
        float hurt = Math.min(8, RegenGeometry.REAL + n);
        RegenMoves.pose(p, ArmPose.REGEN_EMBRACE, 14);
        RegenMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.4F, .8F);
        RegenMoves.after(p, RegenGeometry.JUMPS_TICKS, () -> {
            RegenMoves.pay(p, hurt * Growths.GROWTHS.guard(p, burnt ? Growth.CHAR : Growth.BITTER));
            Growths.GROWTHS.wound(p, burnt ? Growth.CHAR : Growth.BITTER, Part.BODY, hurt, null);
        });
        return true;
    }

    // ---- Recovery
    private static BlockHitResult sight(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        return p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(RegenGeometry.THROW)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
    }
    private static ItemEntity reached(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        return p.serverLevel().getEntitiesOfClass(ItemEntity.class, new AABB(eye, eye.add(look.scale(RegenGeometry.THROW))).inflate(1), i -> i.isAlive() && !i.hasPickUpDelay()).stream()
                .filter(i -> { Vec3 d = i.position().subtract(eye); double on = d.dot(look); return on > 0 && d.subtract(look.scale(on)).length() < .9 && StyleHits.exposed(p, eye, i.position().add(0, .2, 0)); })
                .min(java.util.Comparator.comparingDouble(i -> i.distanceToSqr(p))).orElse(null);
    }
    private static BlockHitResult control(ServerPlayer p) {
        BlockHitResult hit = sight(p);
        if (hit.getType() != HitResult.Type.BLOCK || !p.level().mayInteract(p, hit.getBlockPos()) || !p.level().getWorldBorder().isWithinBounds(hit.getBlockPos())) return null;
        return works(p.level().getBlockState(hit.getBlockPos()).getBlock()) ? hit : null;
    }
    private static boolean works(Block b) {
        return b instanceof LeverBlock || b instanceof ButtonBlock || b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceGateBlock || b instanceof BellBlock;
    }
    /** Lend a Hand: the left one, all sixteen blocks of the way. It does what a hand does there, and then it's no use to anybody. */
    static boolean lendAHand(ServerPlayer p) {
        ItemEntity item = reached(p);
        BlockHitResult hit = item == null ? control(p) : null;
        if (item == null && hit == null) return false;
        Vec3 from = StyleHits.hand(p, 1, false), to = item != null ? item.position() : hit.getLocation();
        int flies = Math.max(3, (int) Math.ceil(from.distanceTo(to) / 2));
        BodyService.shatter(p, BodyService.Limb.LEFT_ARM, flies * 2, 30);
        RegenMoves.pose(p, ArmPose.REGEN_THROW, 12);
        RegenMoves.show(p, Piece.REGEN_ARM, from, to, flies, null, item != null ? 1 : 0);
        RegenMoves.sound(p, from, SoundEvents.PLAYER_ATTACK_SWEEP, 1, .7F);
        RegenMoves.after(p, flies, () -> {
            if (hit != null) {
                BlockPos at = hit.getBlockPos();
                if (works(p.level().getBlockState(at).getBlock()) && WorldMutationPolicy.mayUse(p, p.serverLevel(), at)) p.level().getBlockState(at).useWithoutItem(p.level(), p, hit);
            } else if (item.isAlive()) { com.jayptucker.heroesevolved.newpower.Lent.WEIGHT.take(item); Casts.start(new Fetch(p, item, flies)); }
        });
        return true;
    }
    /** It crawls back with it, quickly. */
    private static final class Fetch extends RegenMoves.Out {
        final ItemEntity item; final int over;
        Fetch(ServerPlayer p, ItemEntity item, int over) { super(p); this.item = item; this.over = over + 20; }
        @Override protected boolean tick() {
            if (!item.isAlive() || item.level() != level) return false;
            Vec3 to = RegenMoves.middle(p).subtract(item.position());
            if (to.length() < 1.2 || age > over) { if (to.length() < 1.2) item.setNoPickUpDelay(); return false; }
            item.setDeltaMovement(to.normalize().scale(Math.min(1.6, to.length() * .6)));
            item.hurtMarked = true;
            return true;
        }
        @Override protected void end() { com.jayptucker.heroesevolved.newpower.Lent.WEIGHT.back(item); }
    }
    private static LivingEntity dying(ServerPlayer p) {
        return java.util.stream.Stream.concat(java.util.stream.Stream.ofNullable(RegenMoves.aimFriend(p, RegenGeometry.REVIVE)), RegenMoves.friends(p, p.position(), RegenGeometry.REVIVE).stream())
                .filter(t -> Lives.down(t) || t.getHealth() < t.getMaxHealth() / 3).findFirst().orElse(null);
    }
    /** Revive: both hands on their chest, and push. */
    static boolean revive(ServerPlayer p) {
        LivingEntity t = dying(p);
        if (t == null) return false;
        if (Lives.down(t)) Lives.up(p, t);
        t.setHealth(Math.max(t.getHealth(), t.getMaxHealth() * .65F));
        t.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, false, false, true));
        RegenerationService.share(p, t);
        MasteryService.awardRescue(p, 8);
        RegenMoves.pose(p, ArmPose.REGEN_COMPRESS, RegenGeometry.PUSHES);
        RegenMoves.show(p, Piece.REGEN_CPR, t.position(), t.getEyePosition(), t.getBbHeight(), t);
        RegenMoves.sound(p, t.position(), SoundEvents.WARDEN_HEARTBEAT, 1.6F, 1);
        return true;
    }

    // ---- What other parts ask
    private static final Map<UUID, Float> FELL = new HashMap<>();
    static void falls(ServerPlayer p, float blocks) { FELL.put(p.getUUID(), blocks); }
    static float fell(ServerPlayer p) { return FELL.getOrDefault(p.getUUID(), 0F); }
    /** Lying there as if they were dead: they're drawn on their back, and nothing's after them. */
    public static boolean feigning(ServerPlayer p) { return Lives.feigning(p); }
    public static boolean ambushing(ServerPlayer p) { return Lives.ambushing(p); }

    public static void forget(ServerPlayer p) {
        FELL.remove(p.getUUID());
        Casts.forget(p, ModAbilities.REGENERATION_ID);
        Growths.GROWTHS.forget(p);
        Mends.forget(p); Gifts.forget(p); Bonds.forget(p); Lives.forget(p); Recovery.forget(p); RegenHidden.forget(p); Partners.forget(p); LastOneStanding.forget(p);
    }
    static void clear() { FELL.clear(); Growths.GROWTHS.clear(); Mends.clear(); Gifts.clear(); Bonds.clear(); Lives.clear(); Recovery.clear(); RegenHidden.clear(); Partners.clear(); }
    static long now(ServerPlayer p) { return Reserve.now(p); }
}
