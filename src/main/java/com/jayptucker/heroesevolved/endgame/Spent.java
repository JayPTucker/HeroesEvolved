package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.BossLives;
import com.jayptucker.heroesevolved.combat.BossLives.Fight;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Out of lives in the End's fight (the user, December 24, 2026: "if a player dies after the three lives, they just go down
 * on the ground like they're on a knee pretty much trying to catch their breath and it'll stay in chat that they have gone
 * down"). They don't die of it: they drop to one knee where they fell and stay there, out of the fight, with no power, no
 * gun and no hands. Nothing hurts them, nothing goes for them, and the fight no longer counts them. No friend can lift
 * them: only the Dragon's fall gives them one life back, for Sylar.
 *
 * <p>With everyone down the fight turns, once ({@link #GRACE}): the Dragon throws them all off the End ({@link CastOff}), and
 * Sylar takes hold of them all, which is the beginning of his own end ({@link LastCut}, {@link UndoneGeometry}).</p>
 *
 * <p>{@link #down} is the one question, and it is asked of the lives themselves ({@code combat/BossLives}): so a life given
 * back by the console or a rewind lifts them, and whoever leaves and comes back is still down.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Spent {
    /** The colour of everything said in chat about someone going down or getting up: its own, so it is found again. */
    public static final TextColor COLOR = TextColor.fromRgb(0xFF8A3C);
    /** How long everyone has been down before it does something about it, in server ticks. */
    public static final int GRACE = 50;
    /** The same while somebody with a life left stands about outside the fight (at the refuge): as long as it waits for anyone. */
    static final int GRACE_OTHERS = 400;
    /** How often the kneel is sent again, and how long each sending lasts. */
    private static final int AGAIN = 20, LASTS = 45;

    /** Someone on their knee, as the player they are, and where. */
    private record Knee(ServerPlayer player, Vec3 at) {}
    private static final Map<UUID, Knee> KNEES = new HashMap<>();

    private Spent() {}

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    /** Whether {@code entity} is out of lives in the fight that is on, and down on one knee for it (server side). */
    public static boolean down(Entity entity) {
        EndBattle.Encounter e = EndBattle.current();
        return e != null && e.stage >= EndBattle.DRAGON && e.stage <= EndBattle.SYLAR && entity instanceof ServerPlayer p
                && p.level() == e.level && !p.isSpectator() && e.party.containsKey(p.getUUID()) && BossLives.left(p, Fight.FINALE) <= 0;
    }

    /** Everyone in {@code e} who is down now. */
    public static List<ServerPlayer> all(EndBattle.Encounter e) { return e.live().stream().filter(p -> !p.hasDisconnected() && down(p)).toList(); }

    /** How long everyone has to have been down for the fight to turn on them: -1 while anybody fights on, or is on their way back. */
    static int grace(EndBattle.Encounter e) {
        if (all(e).isEmpty() || !e.fighters().isEmpty() || e.returning()) return -1;
        for (ServerPlayer p : e.live()) if (!p.hasDisconnected() && p.isAlive() && p.level() == e.level && !p.isSpectator() && !down(p)) return GRACE_OTHERS;
        return GRACE;
    }

    // ------------------------------------------------------------------
    // Going down, staying down, getting up
    // ------------------------------------------------------------------

    /** One server tick of the fight: whoever has run out of lives goes down and stays there, and whoever has one again gets up. */
    static void tick(EndBattle.Encounter e) {
        for (ServerPlayer p : e.live()) {
            UUID id = p.getUUID();
            if (e.owed.contains(id) && !p.hasDisconnected() && p.isAlive() && p.level() == e.level) {
                e.owed.remove(id);
                if (BossLives.left(p, Fight.FINALE) <= 0) BossLives.set(p, Fight.FINALE, BossLives.MAX - 1);
            }
            Knee knee = KNEES.get(id);
            if (p.isAlive() && !p.hasDisconnected() && down(p)) {
                if (knee == null || knee.player != p) kneel(e, p, knee == null);
                else hold(e, knee);
            } else if (knee != null) up(p);
        }
    }

    /** Their last life is gone ({@code BossLives.fall}): it is no death. They are whole again but for the fight in them. */
    public static void fall(ServerPlayer p) {
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        p.removeAllEffects();
        EndBattle.Encounter e = EndBattle.current();
        if (e != null && down(p)) kneel(e, p, true);
    }

    private static void kneel(EndBattle.Encounter e, ServerPlayer p, boolean told) {
        LastCut.letGo(p);
        p.stopUsingItem();
        p.closeContainer();
        p.stopRiding();
        p.ejectPassengers();
        Vec3 at = LastCut.ground(e.level, p.position(), e.data.floor);
        EndBattle.place(p, e.level, at, p.getYRot(), 10);
        KNEES.put(p.getUUID(), new Knee(p, at));
        ArmPosePayload.show(p, ArmPose.END_SPENT, LASTS);
        for (Mob mob : e.level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(64), m -> m.getTarget() == p)) mob.setTarget(null);
        if (!told) return;
        e.level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_BIG_FALL, SoundSource.PLAYERS, 1.4F, .7F);
        CameraShakePayload.sendAround(e.level, at, 16, .35F, 10);
        int standing = e.fighters().size();
        for (ServerPlayer q : hears(e)) q.sendSystemMessage(says(standing == 0 ? "lives.heroesevolved.spent.last" : "lives.heroesevolved.spent", p.getDisplayName(), standing));
        if (standing > 0) p.sendSystemMessage(says(e.stage == EndBattle.SYLAR ? "lives.heroesevolved.spent.you.sylar" : "lives.heroesevolved.spent.you"));
        HeroesEvolved.LOGGER.info("{} is out of lives in the End ({} still standing)", p.getName().getString(), standing);
    }

    /** Kept where they knelt, and breathing hard. */
    private static void hold(EndBattle.Encounter e, Knee knee) {
        ServerPlayer p = knee.player;
        LastCut.down(p);
        Vec3 at = knee.at;
        int now = e.now() + Math.floorMod(p.getId(), AGAIN);
        // (The ground can be blown out from under them.)
        if (now % 10 == 0) {
            Vec3 ground = LastCut.ground(e.level, at, e.data.floor);
            if (ground.distanceToSqr(at) > .01) { at = ground; KNEES.put(p.getUUID(), new Knee(p, at)); }
            p.clearFire();
        }
        if (p.position().distanceToSqr(at) > .3 * .3) EndBattle.place(p, e.level, at, p.getYRot(), p.getXRot());
        else p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        if (now % AGAIN == 0) ArmPosePayload.show(p, ArmPose.END_SPENT, LASTS);
        if (now % 60 == 7) e.level.playSound(null, at.x, at.y + 1, at.z, SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, .55F, .8F);
    }

    /** They have a life again, or the fight is over: back on their feet. */
    private static void up(ServerPlayer p) {
        if (KNEES.remove(p.getUUID()) == null || p.hasDisconnected()) return;
        ArmPosePayload.clearIf(p, ArmPose.END_SPENT);
        if (!p.isAlive()) return;
        p.setHealth(p.getMaxHealth());
        if (EndBattle.active() && BossLives.left(p, Fight.FINALE) > 0) rise(p);
    }

    /** {@code p} pushes themselves up off their knee. */
    static void rise(ServerPlayer p) { ArmPosePayload.show(p, ArmPose.END_SPENT_UP, (int) SpentMotion.UP + 2); }

    /** The Dragon has fallen: everyone it put down has it in them to stand once more, with one life for what comes next. */
    static void secondWind(EndBattle.Encounter e) {
        e.owed.addAll(e.party.keySet());
        List<ServerPlayer> up = all(e);
        if (up.isEmpty()) return;
        for (ServerPlayer p : up) for (ServerPlayer q : hears(e)) q.sendSystemMessage(says("lives.heroesevolved.spent.up", p.getDisplayName()));
        for (ServerPlayer p : up) p.sendSystemMessage(says("lives.heroesevolved.spent.up.you"));
    }

    /** The fight has turned on them, or is over: nobody is held on their knee by this any more. */
    static void release() {
        for (Knee knee : List.copyOf(KNEES.values())) {
            KNEES.remove(knee.player.getUUID());
            if (!knee.player.hasDisconnected()) ArmPosePayload.clearIf(knee.player, ArmPose.END_SPENT);
        }
    }

    // ------------------------------------------------------------------

    static Component says(String key, Object... with) { return Component.translatable(key, with).withStyle(s -> s.withColor(COLOR)); }

    /** Everyone who is told: the party wherever they are, and whoever else is in the End. */
    static Set<ServerPlayer> hears(EndBattle.Encounter e) {
        Set<ServerPlayer> out = new LinkedHashSet<>(e.live());
        out.addAll(((ServerLevel) e.level).players());
        out.removeIf(ServerPlayer::hasDisconnected);
        return out;
    }

    /** Nothing hurts them. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) { if (down(event.getEntity())) event.setCanceled(true); }

    /** And nothing goes for them. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hunt(LivingChangeTargetEvent event) { if (down(event.getNewAboutToBeSetTarget())) event.setCanceled(true); }

    // ------------------------------------------------------------------
    // The admin menu
    // ------------------------------------------------------------------

    /** Who is down, for its line on the fight, after how many still fight. */
    static String status(EndBattle.Encounter e) {
        List<ServerPlayer> down = all(e);
        return down.isEmpty() ? "" : ", " + down.size() + " out of lives on one knee (" + String.join(", ", down.stream().map(p -> p.getName().getString()).toList()) + ")";
    }

    /** {@code p} loses every life they have left, as a last death would have it, or has all of them back. */
    static String operatorOne(ServerPlayer p) {
        String name = p.getName().getString();
        if (down(p)) {
            BossLives.set(p, Fight.FINALE, 0);
            return name + " has every life back, and gets up.";
        }
        EndBattle.Encounter e = EndBattle.current();
        if (p.level() != e.level || p.isSpectator() || !p.isAlive() || !e.party.containsKey(p.getUUID())) return name + " isn't in the End fight.";
        empty(p);
        return name + " is out of lives, down on one knee.";
    }
    /** Everyone in the fight at once: what comes of it follows by itself. */
    static String operatorAll(EndBattle.Encounter e) {
        int count = 0;
        for (ServerPlayer p : e.live()) if (p.level() == e.level && !p.isSpectator() && p.isAlive() && !p.hasDisconnected() && !down(p)) { empty(p); count++; }
        return count + " player(s) out of lives. " + (e.stage == EndBattle.SYLAR ? "Sylar takes hold of them all in a moment." : "The Dragon throws them all off the End in a moment.");
    }
    private static void empty(ServerPlayer p) {
        BossLives.set(p, Fight.FINALE, BossLives.MAX);
        fall(p);
    }
}
