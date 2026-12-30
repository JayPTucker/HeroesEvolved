package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.formula.FormulaService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Hands;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Move;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Out;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;

/** Blood Gift: theirs, for whoever needs it. And what a friend's been lent, for as long as they've got it. */
final class Gifts {
    private Gifts() {}

    // ---- What a friend's been lent
    record Lent(ServerPlayer by, LivingEntity to, List<Growth> of, long until) {}
    private static final Map<UUID, Lent> LENT = new HashMap<>();
    static void lend(ServerPlayer p, LivingEntity to, List<Growth> of, int ticks) {
        if (of.isEmpty()) return;
        LENT.put(to.getUUID(), new Lent(p, to, List.copyOf(of), Reserve.now(p) + ticks));
        RegenMoves.show(p, Piece.REGEN_LENT, to.position(), to.position().add(0, to.getBbHeight(), 0), ticks / 20F, to, Mends.seed(of));
        RegenMoves.sound(p, to.position(), SoundEvents.BONE_BLOCK_PLACE, .8F, 1.1F);
    }
    static Lent lent(LivingEntity t) {
        Lent l = LENT.get(t.getUUID());
        return l == null || l.to != t || l.by.getServer() == null || Reserve.now(l.by) > l.until ? null : l;
    }

    static boolean canUse(ServerPlayer p, Press how) {
        if (holds(p, ModItems.EMPTY_SYRINGE.get()) || how == Press.SNEAK && holds(p, Items.GLASS_BOTTLE)) return true;
        return switch (how) {
            case SNEAK -> RegenMoves.refuse(p, "regen.heroesevolved.no_bottle");
            case DODGE -> RegenMoves.attacker(p, RegenGeometry.EYES) != null || RegenMoves.refuse(p, "regen.heroesevolved.nobody");
            case TAP -> target(p) != null || RegenMoves.refuse(p, "regen.heroesevolved.no_friend");
            default -> true;
        };
    }
    private static boolean holds(ServerPlayer p, net.minecraft.world.item.Item item) { for (InteractionHand h : InteractionHand.values()) if (p.getItemInHand(h).is(item)) return true; return false; }
    /** A friend, or something dead that it'll burn. */
    static LivingEntity target(ServerPlayer p) {
        LivingEntity f = RegenMoves.aimFriend(p, RegenGeometry.GIFT_REACH);
        if (f != null) return f;
        LivingEntity t = StyleHits.aimed(p, RegenGeometry.GIFT_REACH, .6);
        return t != null && t.isInvertedHealAndHarm() ? t : null;
    }

    static boolean press(ServerPlayer p, Press how) {
        // Holding an empty syringe bottles the gift instead: a donated sample for the Formula.
        if (FormulaService.bottleBloodGift(p, RegenMoves.tier(p))) { RegenMoves.pose(p, ArmPose.REGEN_BOTTLE, 14); RegenMoves.pay(p, 3); return true; }
        return switch (how) {
            case AIR -> rain(p);
            case SPRINT -> { Casts.start(new Slap(p)); yield true; }
            case SNEAK -> bottle(p);
            case DODGE -> eyes(p);
            default -> { LivingEntity t = target(p); if (t == null) yield RegenMoves.refuse(p, "regen.heroesevolved.no_friend"); Casts.start(new Gift(p, t)); yield true; }
        };
    }
    /** What their blood does to whoever it lands on: three hearts to a friend, and three out of anything dead. */
    private static void into(ServerPlayer p, LivingEntity t, float amount) {
        if (t.isInvertedHealAndHarm()) {
            if (com.jayptucker.heroesevolved.team.Allies.spares(p, t)) return;
            StyleHits.hurt(t, com.jayptucker.heroesevolved.ability.PowerDamage.of(p), amount + RegenMoves.tier(p));
            t.igniteForSeconds(2);
            RegenMoves.sound(p, t.position(), SoundEvents.FIRE_EXTINGUISH, 1, .6F);
            return;
        }
        RegenMoves.heal(p, t, amount);
        RegenerationService.purgeToxins(t);
        RegenerationService.share(p, t);
        RegenMoves.show(p, Piece.REGEN_KNIT, t.position(), t.position(), t.getBbHeight() / 1.8, t);
        RegenMoves.sound(p, t.position(), SoundEvents.HONEY_DRINK, .8F, 1.3F);
    }

    /** It leaves the palm, and it's there six ticks on. Held a moment longer, what's grown last goes with it. */
    static final class Gift extends Hands {
        final LivingEntity t;
        Gift(ServerPlayer p, LivingEntity t) {
            super(p); this.t = t;
            RegenMoves.pay(p, 3);
            RegenMoves.pose(p, ArmPose.REGEN_OFFER, 14);
            RegenMoves.show(p, Piece.REGEN_STREAM, RegenMoves.hand(p), RegenMoves.middle(t), RegenGeometry.GIFT_RUN, t);
            RegenMoves.sound(p, p.position(), SoundEvents.HONEY_BLOCK_SLIDE, .9F, .8F);
        }
        @Override protected boolean tick() {
            if (!t.isAlive() || t.level() != level) return false;
            if (age == RegenGeometry.GIFT_RUN) {
                into(p, t, 6);
                if (!t.isInvertedHealAndHarm() && RegenMoves.has(p, RegenSkills.PASS_IT_ON)) Casts.start(new Runs(p, t));
            }
            if (age < Press.HOLD) return true;
            if (held(Move.GIFT) && !t.isInvertedHealAndHarm()) lendNewest(p, t);
            return false;
        }
    }
    private static void lendNewest(ServerPlayer p, LivingEntity t) {
        Growth.Part part = Growths.GROWTHS.newest(p);
        if (part == null) { RegenMoves.say(p, "regen.heroesevolved.nothing_grown"); return; }
        List<Growth> of = Growths.GROWTHS.on(p, part);
        boolean strong = RegenMoves.has(p, RegenSkills.STRONG_STUFF);
        RegenMoves.pose(p, ArmPose.REGEN_STREAM, 14);
        lend(p, t, of, strong ? RegenGeometry.LENT_STRONG : RegenGeometry.LENT);
        if (strong) for (LivingEntity f : RegenMoves.friends(p, t.position(), RegenGeometry.BESIDE)) if (f != t) lend(p, f, of, RegenGeometry.LENT_STRONG);
    }
    /** Pass It On: from each friend to the next one that's hurt, four at most, and what's left comes home. */
    static final class Runs extends Out {
        final List<LivingEntity> been = new ArrayList<>(); LivingEntity at;
        Runs(ServerPlayer p, LivingEntity first) { super(p); at = first; been.add(first); }
        @Override protected boolean tick() {
            if (age % RegenGeometry.JUMPS_TICKS != 1) { if (age % RegenGeometry.JUMPS_TICKS == 0 && been.size() > 1) into(p, at, 4); return age < 60; }
            LivingEntity next = been.size() > 4 ? null : RegenMoves.friends(p, at.position(), RegenGeometry.RUNS_ON).stream().filter(f -> !been.contains(f) && f.getHealth() < f.getMaxHealth())
                    .max(Comparator.comparingDouble(f -> f.getMaxHealth() - f.getHealth())).orElse(null);
            LivingEntity to = next == null ? p : next;
            RegenMoves.show(p, Piece.REGEN_STREAM, RegenMoves.middle(at), RegenMoves.middle(to), RegenGeometry.JUMPS_TICKS, to);
            if (next == null) { RegenMoves.after(p, RegenGeometry.JUMPS_TICKS, () -> { p.heal(3); RegenMoves.show(p, Piece.REGEN_KNIT, p.position(), p.position(), .8, p); }); return false; }
            been.add(next);
            at = next;
            return true;
        }
    }

    // ---- In the air
    /** On everybody under them, whoever they are: friends mend, and the dead burn. */
    static boolean rain(ServerPlayer p) {
        RegenMoves.pay(p, 3);
        RegenMoves.pose(p, ArmPose.REGEN_FLING, 14);
        Vec3 at = p.position(), ground = StyleOps.ground(p.serverLevel(), at);
        if (at.y - ground.y > RegenGeometry.RAIN_DEEP) ground = at.add(0, -RegenGeometry.RAIN_DEEP, 0);
        Vec3 low = ground;
        RegenMoves.show(p, Piece.REGEN_RAIN, at, low, RegenGeometry.RAIN_WIDE, null);
        RegenMoves.sound(p, at, SoundEvents.PLAYER_SPLASH, .8F, .6F);
        RegenMoves.after(p, 8, () -> {
            for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, low).inflate(RegenGeometry.RAIN_WIDE, 1, RegenGeometry.RAIN_WIDE), t -> t != p && t.isAlive()
                    && t.position().subtract(at).horizontalDistance() <= RegenGeometry.RAIN_WIDE && t.getY() < at.y))
                if (t.isInvertedHealAndHarm() ? RegenMoves.foe(p, t) : RegenMoves.friend(p, t)) into(p, t, 4);
        });
        return true;
    }

    // ---- Sprinting
    /** A hand out, and whoever's there to slap it on the way by. */
    static final class Slap extends Hands {
        final List<LivingEntity> been = new ArrayList<>();
        Slap(ServerPlayer p) { super(p); RegenMoves.pose(p, ArmPose.REGEN_SLAP, RegenGeometry.SLAP_TICKS); }
        @Override protected boolean tick() {
            for (LivingEntity f : RegenMoves.friends(p, p.position(), RegenGeometry.SLAP)) {
                if (been.contains(f)) continue;
                if (been.isEmpty()) RegenMoves.pay(p, 1);
                been.add(f);
                RegenMoves.heal(p, f, 4);
                RegenerationService.share(p, f);
                for (LivingEntity t : new LivingEntity[]{p, f}) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, RegenGeometry.FAST, 1, false, false, true));
                Vec3 at = RegenMoves.middle(p).lerp(RegenMoves.middle(f), .5).add(0, .3, 0);
                RegenMoves.show(p, Piece.REGEN_TORN, at, at.add(RegenMoves.forward(p)), .6, null);
                RegenMoves.sound(p, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, 1.7F);
            }
            return age < RegenGeometry.SLAP_TICKS;
        }
    }

    // ---- Sneaking
    /** A glass bottle, filled: a drink of healing, for later or for somebody else. */
    static boolean bottle(ServerPlayer p) {
        for (InteractionHand h : InteractionHand.values()) {
            ItemStack held = p.getItemInHand(h);
            if (!held.is(Items.GLASS_BOTTLE)) continue;
            if (!p.getAbilities().instabuild) held.shrink(1);
            ItemStack full = PotionContents.createItemStack(Items.POTION, Potions.HEALING);
            full.set(DataComponents.POTION_CONTENTS, new PotionContents(java.util.Optional.of(Potions.HEALING), java.util.Optional.of(0xB5202F), List.of()));
            full.set(DataComponents.ITEM_NAME, Component.translatable("item.heroesevolved.bottled_blood"));
            if (!p.getInventory().add(full)) p.drop(full, false);
            RegenMoves.pay(p, 3);
            RegenMoves.pose(p, ArmPose.REGEN_BOTTLE, 16);
            RegenMoves.sound(p, p.position(), SoundEvents.BOTTLE_FILL, 1, .7F);
            RegenMoves.say(p, "regen.heroesevolved.bottled");
            return true;
        }
        return RegenMoves.refuse(p, "regen.heroesevolved.no_bottle");
    }

    // ---- After a Brace
    static boolean eyes(ServerPlayer p) {
        LivingEntity t = RegenMoves.attacker(p, RegenGeometry.EYES);
        if (t == null) return RegenMoves.refuse(p, "regen.heroesevolved.nobody");
        RegenMoves.pay(p, 1);
        RegenMoves.pose(p, ArmPose.REGEN_EYES, 12);
        RegenMoves.show(p, Piece.REGEN_FAN, RegenMoves.hand(p), t.getEyePosition(), .4, null);
        RegenMoves.sound(p, t.position(), SoundEvents.SLIME_BLOCK_BREAK, 1, .8F);
        Captives.hold(p, t, Captives.How.BLIND, RegenGeometry.BLIND);
        if (t.isInvertedHealAndHarm()) into(p, t, 6); else StyleHits.hurt(p, t, 1);
        return true;
    }
    static void tick(long now) { if (!LENT.isEmpty() && now % 20 == 0) LENT.values().removeIf(l -> now > l.until || l.to.isRemoved()); }
    static void forget(ServerPlayer p) { LENT.values().removeIf(l -> l.by == p); }
    static void clear() { LENT.clear(); }
}
