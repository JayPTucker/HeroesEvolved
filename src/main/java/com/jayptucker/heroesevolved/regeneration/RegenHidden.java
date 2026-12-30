package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Out;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/** What isn't written down: the seven things a body like that finds out by trying. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RegenHidden {
    /** How long gills last without coming up, how long a coat does, and how long an arm lies there. */
    static final int GILLS = 6000, COAT = 12000, LIES = 300;
    private static final class Known { int under; long coat = -1; boolean struck, club; int meals; boolean air; }
    private static final Map<UUID, Known> KNOWN = new HashMap<>();
    private RegenHidden() {}
    private static Known known(ServerPlayer p) { return KNOWN.computeIfAbsent(p.getUUID(), id -> new Known()); }

    /** True once they know it, and tells them the first time. */
    static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.REGENERATION_ID, technique); }
    private static boolean knows(ServerPlayer p, String technique) { return Techniques.found(p, ModAbilities.REGENERATION_ID, technique); }

    static void tick(ServerPlayer p, long now) {
        Known k = known(p);
        // Gills: out of air, and down to the last heart.
        if (p.isUnderWater()) {
            if (p.getAirSupply() <= 0 && p.getHealth() <= 2 && !BodyService.isDowned(p) && !knows(p, "gills") && find(p, "gills")) { p.heal(6); k.under = 0; RegenMoves.sound(p, p.position(), SoundEvents.TURTLE_EGG_CRACK, 1, .6F); }
            if (knows(p, "gills") && k.under++ < GILLS) p.setAirSupply(p.getMaxAirSupply());
        } else if (k.under > 0) k.under = Math.max(0, k.under - 20);
        // Thick Coat: it's in the fur once they've frozen for it, and it comes in again whenever it's cold.
        if (knows(p, "thick_coat")) {
            if (p.getTicksFrozen() > 20 && now >= k.coat) k.coat = now + COAT;
            if (now < k.coat) p.setTicksFrozen(0);
        }
    }
    /** What just hurt them may have taught them something. */
    static void hurt(ServerPlayer p, net.minecraft.world.damagesource.DamageSource s) {
        if (s.is(net.minecraft.tags.DamageTypeTags.IS_FREEZING) && find(p, "thick_coat")) known(p).coat = Reserve.now(p) + COAT;
        if (s.is(net.minecraft.tags.DamageTypeTags.IS_LIGHTNING) && !BodyService.isDowned(p) && find(p, "struck_twice")) known(p).struck = true;
    }
    @SubscribeEvent public static void wolves(LivingChangeTargetEvent e) {
        if (e.getEntity() instanceof Wolf && e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && KNOWN.containsKey(p.getUUID()) && Reserve.now(p) < known(p).coat && RegenMoves.mine(p)) e.setCanceled(true);
    }

    /** Pincushion: all of them at once, every way there is. */
    static void pincushion(ServerPlayer p, int arrows) {
        List<LivingEntity> foes = RegenMoves.foes(p, RegenMoves.middle(p), 10).stream().filter(t -> StyleHits.exposed(p, p.getEyePosition(), RegenMoves.middle(t))).sorted(Comparator.comparingDouble(t -> t.distanceToSqr(p))).toList();
        for (int i = 0; i < Math.min(16, arrows); i++) {
            double a = i * Math.PI * 2 / Math.min(16, arrows);
            Vec3 from = RegenMoves.middle(p), to = from.add(Math.cos(a) * 9, .4, Math.sin(a) * 9);
            if (i < foes.size()) {
                LivingEntity t = foes.get(i);
                to = RegenMoves.middle(t);
                StyleHits.hurt(p, t, 5);
                RegenMoves.leave(p, t, Growth.BARBS, 1, RegenMoves.away(from, to, RegenMoves.forward(p)));
            }
            RegenMoves.show(p, Piece.REGEN_THROWN, from, to, 5, null, 1 << Growth.BARBS.ordinal());
        }
        RegenMoves.sound(p, p.position(), SoundEvents.ARROW_SHOOT, 1.4F, .7F);
    }

    /** The next blow that lands lets the lightning out; and a club's a club. What it adds. */
    static float landing(ServerPlayer p, LivingEntity t) {
        Known k = KNOWN.get(p.getUUID());
        if (k == null) return 0;
        float more = 0;
        if (k.struck) {
            k.struck = false;
            more += 8;
            t.igniteForSeconds(2);
            RegenMoves.show(p, Piece.ELECTRO_ARC, RegenMoves.hand(p), RegenMoves.middle(t), 1.4, p);
            RegenMoves.sound(p, t.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 1, 1.2F);
        }
        if (k.club) {
            if (!BodyService.missing(p, BodyService.Limb.RIGHT_ARM) && !BodyService.missing(p, BodyService.Limb.LEFT_ARM)) k.club = false;
            else { more += 5; StyleHits.shove(t, RegenMoves.away(p.position(), t.position(), RegenMoves.forward(p)).scale(.9).add(0, .25, 0)); RegenMoves.sound(p, t.position(), SoundEvents.BONE_BLOCK_HIT, 1, .7F); }
        }
        return more;
    }
    static boolean club(ServerPlayer p) { return KNOWN.containsKey(p.getUUID()) && known(p).club; }

    /** Arm Yourself: it lies where it fell. With the other hand, crouching, it's a club until there are two again. */
    static void dropped(ServerPlayer p, BodyService.Limb limb) { if (limb.arm()) Casts.start(new Fallen(p, limb)); }
    private static final class Fallen extends Out {
        final Vec3 at; final BodyService.Limb limb;
        Fallen(ServerPlayer p, BodyService.Limb limb) {
            super(p); this.limb = limb;
            Vec3 way = RegenMoves.forward(p), side = StyleHits.right(way).scale(limb.right() ? 1.4 : -1.4);
            at = com.jayptucker.heroesevolved.styles.StyleOps.ground(level, p.position().add(side).add(0, .5, 0));
            RegenMoves.show(p, Piece.REGEN_LIMB, at, at.add(side), LIES / 20F, null);
        }
        @Override protected boolean tick() {
            if (!BodyService.missing(p, limb)) return false;
            if (p.isShiftKeyDown() && age > 10 && p.position().distanceToSqr(at) < 1.6 && !BodyService.missing(p, limb.right() ? BodyService.Limb.LEFT_ARM : BodyService.Limb.RIGHT_ARM) && find(p, "arm_yourself")) {
                known(p).club = true;
                RegenMoves.show(p, Piece.REGEN_LIMB, at, at, 0, null);
                RegenMoves.pose(p, ArmPose.REGEN_HARDEN, 10);
                RegenMoves.sound(p, at, SoundEvents.ITEM_PICKUP, 1, .5F);
                RegenMoves.say(p, "regen.heroesevolved.club");
                return false;
            }
            return age < LIES;
        }
    }

    // ---- Iron Stomach
    private static final java.util.Set<Item> RAW = java.util.Set.of(Items.BEEF, Items.PORKCHOP, Items.MUTTON, Items.RABBIT, Items.COD, Items.SALMON), BAD = java.util.Set.of(Items.POISONOUS_POTATO, Items.SPIDER_EYE, Items.PUFFERFISH);
    @SubscribeEvent public static void eats(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !RegenMoves.mine(p)) return;
        ItemStack ate = e.getItem();
        if (ate.getFoodProperties(p) == null) return;
        Known k = known(p);
        int now = ate.is(Items.ROTTEN_FLESH) ? 1 : RAW.contains(ate.getItem()) || ate.is(Items.CHICKEN) ? 2 : BAD.contains(ate.getItem()) ? 4 : 0;
        k.meals = now == 0 ? 0 : k.meals | now;
        if (k.meals == 7) { k.meals = 0; find(p, "iron_stomach"); }
        if (now == 0 || !knows(p, "iron_stomach")) return;
        for (var bad : List.of(MobEffects.HUNGER, MobEffects.POISON, MobEffects.CONFUSION)) p.removeEffect(bad);
        p.getFoodData().eat(4, .6F);
    }

    /** Geronimo: they've done it before, from sixty blocks. Now it's a crater, and nobody in it is standing. */
    static void crater(ServerPlayer p, float fell) {
        if (fell < 20 || !knows(p, "geronimo")) return;
        Vec3 at = p.position();
        for (LivingEntity t : RegenMoves.foes(p, at.add(0, .5, 0), 6)) {
            StyleHits.hurt(p, t, Math.min(14, 4 + fell / 5));
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 6, false, false));
            StyleHits.shove(t, new Vec3(0, .4, 0));
        }
        RegenMoves.show(p, Piece.REGEN_SLAM, at, at, 6, null, 1 << Growth.BONE.ordinal());
        RegenMoves.sound(p, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4F, .6F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(p.serverLevel(), at, 24, .9F, 10);
    }
    static void forget(ServerPlayer p) { KNOWN.remove(p.getUUID()); }
    static void clear() { KNOWN.clear(); }
}
