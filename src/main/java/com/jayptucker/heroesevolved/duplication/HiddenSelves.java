package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.duplication.DuplicationService.Move;
import com.jayptucker.heroesevolved.duplication.One.Job;
import com.jayptucker.heroesevolved.mixin.EnchantmentMenuAccessor;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/** What anybody finds out about being more than one: the hidden techniques. */
final class HiddenSelves {
    private static final class Found {
        long fived = -5000, beatAt = -1000;
        int beats;
        /** Who holds the other end of the lead, and how far each foe has been gone round. */
        One other;
        final Map<UUID, Double> round = new HashMap<>();
        final Map<UUID, Long> tripped = new HashMap<>();
        double was;
        int opinion;
        long slept = -1;
    }
    private static final Map<UUID, Found> FOUND = new HashMap<>();
    private static final int FIVE_AGAIN = 1200, FALLS_ASLEEP = 100;
    private static final double CORD = 14;

    private HiddenSelves() {}
    private static Found of(ServerPlayer p) { return FOUND.computeIfAbsent(p.getUUID(), id -> new Found()); }
    private static boolean find(ServerPlayer p, String id) { return Techniques.find(p, NewPowers.DUPLICATION, id); }

    // ---- A hand on one of them

    /** They have used what is in their hand on one of them. True if that meant something. */
    static boolean touched(ServerPlayer p, One o) {
        if (p.getMainHandItem().is(Items.LEAD)) return lead(p, o);
        if (!p.getMainHandItem().isEmpty()) return false;
        Found f = of(p);
        long now = o.now();
        find(p, "high_five");
        o.face(p.position());
        mine(p, ArmPose.DUP_FIVE, 14); o.pose(ArmPose.DUP_FIVE, 14);
        after(p, 4, () -> {
            Vec3 at = Casts.centre(p).lerp(o.centre(), .5).add(0, .75, 0);
            sound(p, at, SoundEvents.PLAYER_ATTACK_NODAMAGE, 1.4F, 1.7F);
            show(p, Piece.DUP_FAN, at, at.add(StyleHits.right(StyleHits.level(p))), .5, null, fan(2, 2, 0));
            if (now - f.fived < FIVE_AGAIN) return;
            f.fived = now;
            p.heal(2);
            // Anything small nearby runs off.
            for (LivingEntity t : StyleHits.foes(p, at, 8)) if (t instanceof net.minecraft.world.entity.PathfinderMob mob && t.getBbHeight() < 1.2) {
                mob.setTarget(null);
                mob.getNavigation().moveTo(t.getX() + (t.getX() - p.getX()) * 2, t.getY(), t.getZ() + (t.getZ() - p.getZ()) * 2, 1.5);
            }
        });
        return true;
    }

    // ---- Stand Tall: one on the other's shoulders

    /** They have just gone up off {@code under}'s shoulders. Still holding the key as they come down, they stay there. */
    static void stepped(ServerPlayer p, One under) {
        Casts.start(new Casts.Cast(p, NewPowers.DUPLICATION) {
            private boolean up;
            @Override protected boolean tick() {
                if (!under.here()) return false;
                if (!up) {
                    if (!Press.held(p, Move.STEP.key) || age > 60) return false;
                    if (age < 6 || p.getDeltaMovement().y > -.1) return true;
                    under.walk(p.position(), .6, .1);
                    if (p.getY() - under.at().y > 2.2) return true;
                    find(p, "stand_tall");
                    if (!p.startRiding(under.body, true)) return false;
                    up = true;
                    under.told(Job.SPOT, null, under.at());
                    flag(p, TOWER, true);
                    p.resetFallDistance();
                    sound(p, p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, .9F);
                    return true;
                }
                if (p.getVehicle() != under.body) return false;
                if (age % 20 == 0) { mine(p, ArmPose.DUP_TALL, 26); under.pose(ArmPose.DUP_UNDER_HELD, 26); }
                // The lower walks, the upper fights.
                Vec3 way = StyleHits.level(p), go = way.scale(Math.signum(p.zza)).add(StyleHits.right(way).scale(-Math.signum(p.xxa)));
                under.body.runToward(go.lengthSqr() < .01 ? Vec3.ZERO : go.normalize().scale(.25));
                under.body.face(p.getYRot());
                return true;
            }
            @Override protected void end() { if (!up) return; flag(p, TOWER, false); if (p.getVehicle() == under.body) p.stopRiding(); if (under.here()) under.told(Job.FOLLOW, null, null); StyleMotion.cushion(p, 40); }
        });
    }
    /** Nothing short can reach whoever is up there. */
    static boolean outOfReach(ServerPlayer p, LivingEntity by) { return flagged(p, TOWER) && by.getY() + by.getBbHeight() < p.getY() + .1; }

    // ---- Both Ends: a lead between them

    private static boolean lead(ServerPlayer p, One o) {
        Found f = of(p);
        if (f.other == o) { f.other = null; say(p, "duplication.heroesevolved.lets_go"); return true; }
        find(p, "both_ends");
        f.other = o; f.round.clear();
        o.pose(ArmPose.DUP_KEEP, 14);
        sound(p, o.at(), SoundEvents.LEASH_KNOT_PLACE, 1, 1);
        cord(p, o);
        return true;
    }
    private static void cord(ServerPlayer p, One o) { show(p, Piece.DUP_CORD, p.position(), o.at(), 1, p, o.body.getId()); }
    private static void ends(ServerPlayer p, Found f, long now) {
        One o = f.other;
        if (o == null) return;
        if (!o.here() || !Selves.of(p).ones().contains(o) || o.at().distanceToSqr(p.position()) > CORD * CORD || !p.getMainHandItem().is(Items.LEAD) && !p.getOffhandItem().is(Items.LEAD)) { f.other = null; return; }
        if (now % 20 == 0) cord(p, o);
        Vec3 a = p.position(), b = o.at(), mid = a.lerp(b, .5);
        double turn = Math.atan2(b.z - a.z, b.x - a.x), swept = f.was == 0 ? 0 : Math.abs(net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(turn - f.was)));
        f.was = turn;
        for (LivingEntity t : StyleHits.foes(p, mid, a.distanceTo(b) * .5 + 1)) {
            double off = Selves.off(t.position(), a, b);
            if (t.position().distanceToSqr(mid) < 16) {
                double done = f.round.merge(t.getUUID(), swept, Double::sum);
                if (done > 330) { f.round.put(t.getUUID(), 0D); Captives.hold(p, t, Captives.How.HELD, 100); show(p, Piece.DUP_CORD, t.position(), t.position(), 2, t, -1); sound(p, t.position(), SoundEvents.LEASH_KNOT_PLACE, 1.4F, .8F); say(p, "duplication.heroesevolved.tied"); }
            }
            if (off > .45 + t.getBbWidth() * .5 || t.getDeltaMovement().horizontalDistance() + t.getKnownMovement().horizontalDistance() < .06 || now - f.tripped.getOrDefault(t.getUUID(), -1000L) < 40) continue;
            f.tripped.put(t.getUUID(), now);
            Vec3 v = t.getDeltaMovement();
            Casts.move(t, new Vec3(v.x * 1.4, .28, v.z * 1.4));
            Captives.hold(p, t, Captives.How.HELD, 24);
            Casts.hurt(p, t, 2);
            sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, 1.2F);
        }
    }

    // ---- Sleep on It

    /** One of them has been left sitting here: in a bed, it lies down in it. */
    static void sits(ServerPlayer p, One o) { if (bed(o)) find(p, "sleep_on_it"); }
    private static boolean bed(One o) {
        for (BlockPos at : BlockPos.betweenClosed(o.body.blockPosition().offset(-1, -1, -1), o.body.blockPosition().offset(1, 1, 1))) if (o.level().getBlockState(at).is(BlockTags.BEDS)) return true;
        return false;
    }
    private static void sleeps(ServerPlayer p, Selves s, Found f, long now) {
        One o = null;
        for (One one : s.ones()) if (one.job == Job.SIT && one.here() && bed(one)) { o = one; break; }
        if (o == null) { f.slept = -1; return; }
        // It sleeps for all of them: phantoms never come.
        p.getStats().setValue(p, Stats.CUSTOM.get(Stats.TIME_SINCE_REST), 0);
        if (now % 20 == 0) o.pose(ArmPose.DUP_ASLEEP, 26);
        if (!o.level().isNight() || !o.level().dimensionType().bedWorks()) { f.slept = -1; return; }
        if (f.slept < 0) f.slept = now;
        if (now - f.slept < FALLS_ASLEEP || now % 20 != 0) return;
        ServerLevel level = o.level();
        int awake = 0, asleep = 0;
        for (ServerPlayer q : level.players()) if (!q.isSpectator()) { awake++; Found g = FOUND.get(q.getUUID()); if (q.isSleeping() || g != null && g.slept >= 0 && now - g.slept >= FALLS_ASLEEP) asleep++; }
        int percent = level.getGameRules().getInt(GameRules.RULE_PLAYERS_SLEEPING_PERCENTAGE);
        if (percent > 100 || asleep < Math.max(1, (int) Math.ceil(awake * percent / 100D))) return;
        if (level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) { long day = level.getDayTime() + 24000; level.setDayTime(net.neoforged.neoforge.event.EventHooks.onSleepFinished(level, day - day % 24000, level.getDayTime())); }
        if (level.getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE) && level.isRaining()) level.setWeatherParameters(6000, 0, false, false);
        for (ServerPlayer q : level.players()) if (q.isSleeping()) q.stopSleepInBed(false, false);
        f.slept = -1;
        o.told(Job.FOLLOW, null, null);
        p.sendSystemMessage(Component.translatable("duplication.heroesevolved.slept_for_you").withStyle(ChatFormatting.GRAY));
    }

    // ---- Second Opinion

    /** Two of them at an enchanting table read out more of what each choice will give than one can. */
    private static void opinion(ServerPlayer p, Selves s, Found f) {
        if (!(p.containerMenu instanceof EnchantmentMenu menu) || s.count() < 2) { f.opinion = 0; return; }
        ItemStack on = menu.getSlot(0).getItem();
        int key = on.isEmpty() ? 0 : ItemStack.hashItemAndComponents(on) * 31 + menu.getEnchantmentSeed() * 17 + menu.costs[0] * 7 + menu.costs[1] * 3 + menu.costs[2];
        if (key == f.opinion) return;
        f.opinion = key;
        if (key == 0) return;
        BlockPos table = ((EnchantmentMenuAccessor) menu).heroes$access().evaluate((level, pos) -> pos).orElse(null);
        if (table == null || s.ones().stream().noneMatch(o -> o.here() && table.distToCenterSqr(o.at()) < 20)) return;
        find(p, "second_opinion");
        for (int i = 0; i < 3; i++) {
            if (menu.costs[i] <= 0) continue;
            List<EnchantmentInstance> list = ((EnchantmentMenuAccessor) menu).heroes$list(p.registryAccess(), on, i, menu.costs[i]);
            if (list == null || list.isEmpty()) continue;
            // The table shows one of these already; the second pair of eyes picks out another, if there is one.
            net.minecraft.network.chat.MutableComponent line = Component.translatable("duplication.heroesevolved.choice", i + 1);
            int said = 0;
            for (EnchantmentInstance e : list) { if (said++ == 2) break; line.append(said == 1 ? " " : ", ").append(Enchantment.getFullname(e.enchantment, e.level)); }
            p.sendSystemMessage(line.withStyle(ChatFormatting.GRAY));
        }
    }

    // ---- Keep the Beat, Good Catch

    /** Everybody's blow has just landed: was it on the beat? The fourth in a row is as strong as one from a Full House. */
    static boolean beat(ServerPlayer p) {
        Found f = of(p);
        long now = p.getServer().overworld().getGameTime();
        if (!DuplicationEvents.onBeat(p)) { f.beats = 0; return false; }
        f.beats = now - f.beatAt < 160 ? f.beats + 1 : 1;
        f.beatAt = now;
        sound(p, p.position(), SoundEvents.NOTE_BLOCK_SNARE.value(), 1, .8F + .15F * f.beats);
        if (f.beats < 4) return false;
        f.beats = 0;
        return find(p, "keep_the_beat");
    }

    /** One of them has caught the pearl, and throws it on. */
    static boolean caught(ServerPlayer p, One o, ThrownEnderpearl pearl) {
        find(p, "good_catch");
        Vec3 v = pearl.getDeltaMovement(), aim = v.multiply(1, 0, 1).normalize();
        o.body.face(DupGeometry.yaw(aim));
        o.pose(ArmPose.DUP_THROW, 14);
        // Twice as far: thrown again from here as hard as it was to begin with.
        pearl.setPos(o.body.getEyePosition().add(aim.scale(.9)));
        pearl.shoot(aim.x, .62, aim.z, 1.6F, 0);
        pearl.getPersistentData().putBoolean("heroesevolved_good_catch", true);
        sound(p, o.at(), SoundEvents.ENDER_PEARL_THROW, 1, .8F);
        return true;
    }

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (Selves s : Selves.everyone()) {
            Found f = of(s.p);
            ends(s.p, f, now);
            if (now % 5 == 0) { sleeps(s.p, s, f, now); opinion(s.p, s, f); }
        }
    }
    static void forget(ServerPlayer p) { FOUND.remove(p.getUUID()); }
    static void clear() { FOUND.clear(); }
}
