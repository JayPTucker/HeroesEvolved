package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The rule the whole of Space-Time is made of: touch a foe and you take the next second of its life ({@link #take}). It stops where
 * it is for that long, whatever you do to it meanwhile lands at the end, and the second is yours, a mark on your {@link Dial}, to
 * spend or to give away ({@link #give}). The same foe has to live {@link #AGAIN} ticks of its own before it can be robbed again.
 *
 * <p>This is the one place that says who can be robbed, for how long, and when next. Being robbed is the hold every stopped creature
 * shares ({@link SpaceTimeSkills#holdFor}), so the blows wait and land by the code that was there already.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Seconds {
    /** A second; what a boss or a player loses of theirs. */
    public static final int SECOND = 20, HALF = 10;
    /** How long before the same one can be robbed again: anyone, anyone at dawn or dusk, and a boss or a player. */
    public static final int AGAIN = 80, AGAIN_TWILIGHT = 40, AGAIN_LONG = 160;
    /** How long before a hand on somebody it slipped off is worth trying again. */
    private static final int SLIPS = 40;
    /** How long an unspent second keeps, and the stamina one makes up for. */
    public static final int KEEPS = 600, WORTH = 10;
    /** How near a friend has to be to be given one. */
    public static final double REACH = 4;
    /** Whoever never had a second to take: made things. (Copies of somebody are asked for by name, {@link #lives}.) */
    public static final TagKey<EntityType<?>> NO_SECOND = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "no_second"));

    /** When each may be robbed again (game time). */
    private static final Map<UUID, Long> ROBBED = new HashMap<>();
    private record Gift(ServerPlayer from, LivingEntity to, long until) {}
    private static final Map<UUID, Gift> GIFTS = new HashMap<>();
    private static int quiet;

    private Seconds() {}

    private static long now(Entity e) { return e.getServer().overworld().getGameTime(); }

    /** Somebody else took one ({@link MobSeconds}): there isn't another to be had yet. */
    static void robbed(LivingEntity t, int ticks) { ROBBED.put(t.getUUID(), now(t) + ticks + AGAIN_LONG); }

    /** Whether this body has seconds of its own at all. */
    public static boolean lives(LivingEntity t) { return !(t instanceof ShapeDecoy) && !t.getType().is(NO_SECOND) && !com.jayptucker.heroesevolved.endgame.SylarCopies.is(t); }

    /** Dawn and dusk, when the hours change hands easily. */
    static boolean twilight(Entity e) {
        if (!e.level().dimensionType().natural()) return false;
        long t = Math.floorMod(e.level().getDayTime(), 24000L);
        return t >= 22300 || t < 1000 || t >= 11600 && t < 13800;
    }

    private static boolean holdsTime(LivingEntity t) {
        return t instanceof ServerPlayer other ? SpaceTimeService.wields(other) : ModAbilities.TIME_MANIPULATION_ID.equals(GiftedMobs.powerOf(t));
    }

    /** How long {@code p} could stop this foe for with a touch, or 0. {@code anyway}: even one that has just been robbed. */
    static int could(ServerPlayer p, LivingEntity t, boolean anyway) {
        if (t == p || !t.isAlive() || t.level() != p.level() || !SpaceTimeService.wields(p) || !lives(t)) return 0;
        if (holdsTime(t) || SpeedService.outrunsTime(t) || TimeStopService.isStopped(t) && !p.getUUID().equals(SpaceTimeService.holder(t))) return 0;
        // Mid second already: there isn't another inside it.
        if (SpaceTimeService.holder(t) != null) return 0;
        if (t instanceof ServerPlayer other && CutsceneGuard.watching(other) || !SpaceTimeSkills.hostileTo(p, t)) return 0;
        if (!anyway && now(p) < ROBBED.getOrDefault(t.getUUID(), -1000L)) return 0;
        return t instanceof ServerPlayer || Signatures.boss(t) ? HALF : SECOND;
    }

    /** A touch: true if it cost this foe its next second, and gave it to {@code p}. */
    public static boolean take(ServerPlayer p, LivingEntity t) { return take(p, t, false); }

    public static boolean take(ServerPlayer p, LivingEntity t, boolean anyway) {
        int ticks = could(p, t, anyway);
        if (ticks <= 0) return false;
        ticks = OwnClock.hold(t, ticks);
        if (ticks <= 0) {
            // Sylar, still wary of the last time somebody stopped him: he has it back before it is out of him.
            ROBBED.put(t.getUUID(), now(p) + SLIPS);
            OwnClock.slips(t);
            return false;
        }
        boolean slow = t instanceof ServerPlayer || Signatures.boss(t);
        ROBBED.put(t.getUUID(), now(p) + ticks + (slow ? AGAIN_LONG : twilight(p) ? AGAIN_TWILIGHT : AGAIN));
        if (t instanceof Creeper creeper && creeper.getSwelling(1) > 0) TimeTricks.cutFuse(p, creeper);
        SpaceTimeSkills.holdFor(p, t, ticks);
        gain(p, t.getBoundingBox().getCenter());
        return true;
    }

    /** A second comes to {@code p} from {@code from}: the mark flies, and joins the dial as it gets there. */
    static void gain(ServerPlayer p, Vec3 from) {
        Dial.DIAL.add(p);
        TimeGeometry.show(p.serverLevel(), Piece.SECOND_TAKEN, from, p.position().add(0, 1.4, 0), Dial.DIAL.count(p), p);
        p.serverLevel().playSound(null, from.x, from.y, from.z, SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS, .8F,
                .8F + .06F * Dial.DIAL.count(p));
    }

    /** Runs something whose blows aren't touches: a Super's, a hanging cut's, whatever has already taken its second. */
    static void quietly(Runnable what) { quiet++; try { what.run(); } finally { quiet--; } }

    /** Your fist, your blade, your hand: whatever lands first. */
    @SubscribeEvent
    public static void touched(LivingDamageEvent.Post event) {
        if (quiet > 0 || TimeStopService.landing() || !(event.getSource().getEntity() instanceof ServerPlayer p) || event.getSource().getDirectEntity() != p
                || event.getEntity() == p || event.getSource().is(DamageTypeTags.AVOIDS_GUARDIAN_THORNS)) return;
        if (!SpaceTimeService.wields(p)) return;
        take(p, event.getEntity(), HangingCuts.first(p));
    }

    // ---- Giving one away

    /** Whether {@code t} is carrying a second somebody gave them. */
    public static boolean carries(LivingEntity t) { Gift g = GIFTS.get(t.getUUID()); return g != null && g.to == t && now(t) < g.until; }

    /** Puts one of {@code p}'s seconds on a friend: the next blow that would have landed on them doesn't. */
    public static boolean give(ServerPlayer p, LivingEntity friend) {
        if (friend == p || !friend.isAlive() || carries(friend) || !Dial.DIAL.one(p)) return false;
        hand(p, friend);
        return true;
    }

    /** The same without paying for it (Borrowed Hours, whose seconds are its own). */
    static void hand(ServerPlayer p, LivingEntity friend) {
        GIFTS.put(friend.getUUID(), new Gift(p, friend, now(p) + KEEPS));
        TimeGeometry.show(p.serverLevel(), Piece.SECOND_GIVEN, p.position().add(0, 1.3, 0), friend.position().add(0, friend.getBbHeight() * .7, 0), KEEPS / 20F, friend);
        p.serverLevel().playSound(null, friend.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, net.minecraft.sounds.SoundSource.PLAYERS, .9F, 1.3F);
        if (friend instanceof ServerPlayer other) TimeMoves.say(other, "time.heroesevolved.second_given", p.getDisplayName());
    }

    /** An open hand on a friend. Anyone who would do something else with it (a villager, a pet) needs you to crouch. */
    @SubscribeEvent
    public static void open(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty()
                || !(event.getTarget() instanceof LivingEntity t) || !SpaceTimeService.wields(p) || t.distanceToSqr(p) > REACH * REACH) return;
        if (t instanceof ServerPlayer other && ThirteenthHour.wake(p, other)) { event.setCanceled(true); return; }
        if (Dial.DIAL.count(p) < 1 || !StyleOps.isFriend(p, t) && !(t instanceof net.minecraft.world.entity.npc.AbstractVillager) && !Allies.allied(p, t)) return;
        if (!(t instanceof ServerPlayer) && !p.isShiftKeyDown()) return;
        if (!give(p, t)) return;
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(p, com.jayptucker.heroesevolved.ability.ArmPose.TIME_GIVE, 14);
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }

    /** The blow stops an inch short of whoever is carrying one, and whoever threw it hangs there with it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void spared(LivingIncomingDamageEvent event) {
        LivingEntity t = event.getEntity();
        if (GIFTS.isEmpty() || t.level().isClientSide() || !carries(t) || !(event.getSource().getEntity() instanceof LivingEntity by) || by == t
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || Allies.allied(by, t) || event.getAmount() <= 0) return;
        Gift gift = GIFTS.remove(t.getUUID());
        event.setCanceled(true);
        t.invulnerableTime = Math.max(t.invulnerableTime, 12);
        if (event.getSource().getDirectEntity() instanceof Projectile shot) shot.setDeltaMovement(shot.getDeltaMovement().scale(-.05));
        else if (!gift.from.isRemoved() && gift.from.level() == by.level() && StyleOps.isFoe(gift.from, by)) {
            int ticks = could(gift.from, by, true);
            if (ticks > 0 && (ticks = OwnClock.hold(by, ticks)) > 0) SpaceTimeSkills.holdFor(gift.from, by, ticks);
        }
        Vec3 at = t.getBoundingBox().getCenter(), from = event.getSource().getSourcePosition() == null ? by.getEyePosition() : event.getSource().getSourcePosition();
        TimeGeometry.show((net.minecraft.server.level.ServerLevel) t.level(), Piece.SECOND_SPENT, at.add(from.subtract(at).normalize().scale(t.getBbWidth() * .5 + .35)), from, 1, t);
        t.level().playSound(null, t.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, 1, 1.2F);
    }

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now % 20 != 0) return;
        ROBBED.values().removeIf(until -> now >= until);
        GIFTS.values().removeIf(g -> now >= g.until || !g.to.isAlive());
    }

    /** When {@code t} may be robbed again, in ticks from now (tests, the console). */
    public static int wait(LivingEntity t) { return (int) Math.max(0, ROBBED.getOrDefault(t.getUUID(), 0L) - now(t)); }
    /** Lets somebody be robbed at once (tests, previews). */
    public static void rested(LivingEntity t) { ROBBED.remove(t.getUUID()); }

    static void forget(ServerPlayer p) { GIFTS.values().removeIf(g -> g.from == p); GIFTS.remove(p.getUUID()); }
    static void clear() { ROBBED.clear(); GIFTS.clear(); }
}
