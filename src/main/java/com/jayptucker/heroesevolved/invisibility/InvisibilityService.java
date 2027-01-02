package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.OpticalStatePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.UnseenPayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Invisibility: gone, with your friends and the things you touch. A body's like anything else it makes ({@link Found}): what hits you
 * shows you, and once all of you's been found there you are. The force fields live in {@link ForceFieldService} and {@link Panes}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class InvisibilityService {
    private static final class Fade {
        final ServerPlayer player;
        final ServerLevel level;
        final long began;
        final MobEffectInstance priorPotion;
        long until;
        /** Held: whoever's near goes with them. Quiet: somebody else is keeping it steady. */
        boolean drains, shares, quiet;
        int sharing;
        double spent;
        final Found found;
        /** Smeared: what's still going to miss them, and until when. */
        int misses; long smearUntil = -1000;
        Vec3 previous, lastSeen;
        /** The optical state last sent to this player and when: unchanged, it is re-sent only as the client's heartbeat. */
        OpticalStatePayload sent;
        long sentAt = -1000;
        Fade(ServerPlayer player, long until, boolean drains) {
            this.player = player; this.level = player.serverLevel(); this.began = now(player.getServer());
            this.until = until; this.drains = drains;
            this.previous = this.lastSeen = player.position();
            found = new Found(ForceMoves.most(player));
            var potion = player.getEffect(MobEffects.INVISIBILITY);
            this.priorPotion = potion == null ? null : new MobEffectInstance(potion);
        }
    }
    /** Something other than a player made unseen by Vanishing Touch, Vanishing Squad or a shared Fade. */
    private record Hidden(Entity entity, ServerLevel level, long until, Found found) {}
    private record Search(Mob mob, Entity hidden, ServerLevel level, Vec3 clue, long until) {}

    static final double SHARE_REACH = 3, ROOM_REACH = 8, SQUAD_REACH = 8, TOUCH_RANGE = 16;
    static final int TOUCH_TICKS = 400, SQUAD_TICKS = 200, MAX_SHARED = 4, ROOM_SHARED = 5;
    /** A smear, and how many blows go through where they were; how long they look where somebody was; and how long before one who's been found can go again. */
    public static final int SMEAR_TICKS = 60, SMEAR_MISSES = 3, FOOLED_TICKS = 40, FOUND_TICKS = 60;
    /** What a blow of their own shows, what running shows a tick and what walking does, out of all of them. */
    static final double GIVES = .55, RUNS = .005, WALKS = .0015;

    private static final Map<UUID, Fade> FADES = new HashMap<>();
    private static final Map<UUID, Long> REVEALED = new HashMap<>(), SQUADS = new HashMap<>(), FOUND_OUT = new HashMap<>();
    private static final Map<UUID, Hidden> HIDDEN = new HashMap<>();
    private static final Map<UUID, Search> SEARCHES = new HashMap<>();
    private static final Map<UUID, Boolean> SYNCED = new HashMap<>();
    private static final long FOREVER = Long.MAX_VALUE;
    private InvisibilityService() {}
    private static long now(MinecraftServer server) { return server.overworld().getGameTime(); }

    public static boolean isInvisibilityOwner(ServerPlayer p) {
        return PlayerAbilityService.getData(p).assignedPower()
                .filter(e -> e.getKey().equals(ModAbilities.INVISIBILITY_ID) && e.getValue().isUnlocked()).isPresent()
                && !EclipseService.arePowersSuppressed(p);
    }
    public static boolean isFaded(ServerPlayer p) { return FADES.containsKey(p.getUUID()); }
    public static boolean isUnseen(ServerPlayer p) {
        Fade fade = FADES.get(p.getUUID());
        return fade != null && fade.level == p.level() && p.isAlive() && !p.isOnFire()
                && REVEALED.getOrDefault(p.getUUID(), 0L) <= now(p.getServer());
    }
    /** Whether a creature or object (not a player) is hidden by Vanishing Touch or a shared veil. */
    public static boolean isHidden(Entity e) { return HIDDEN.containsKey(e.getUUID()); }
    /** How much of them has been found, 0 to 1, and as a percentage. */
    public static double found(ServerPlayer p) { Fade f = FADES.get(p.getUUID()); return f == null ? 0 : f.found.share(now(p.getServer())); }
    public static int exposure(ServerPlayer p) { return (int) Math.round(found(p) * 100); }
    static int fadedFor(ServerPlayer p) { Fade f = FADES.get(p.getUUID()); return f == null ? 0 : (int) (now(p.getServer()) - f.began); }
    /** All of them was found a moment ago: they can't go again yet. */
    public static boolean justFound(ServerPlayer p) { return FOUND_OUT.getOrDefault(p.getUUID(), -1000L) > now(p.getServer()); }
    static void forgetFound(ServerPlayer p) { Fade f = FADES.get(p.getUUID()); if (f != null) { f.found.forget(); sync(p); } }
    /** Nobody's found any of them: what they do next comes from nowhere. */
    public static boolean clear(ServerPlayer p) { Fade f = FADES.get(p.getUUID()); return f != null && isUnseen(p) && f.found.share(now(p.getServer())) < .08; }
    public static List<Found.Patch> patches(ServerPlayer p) { Fade f = FADES.get(p.getUUID()); return f == null ? List.of() : f.found.patches(now(p.getServer())); }
    public static int sharing(ServerPlayer p) { Fade f = FADES.get(p.getUUID()); return f == null ? 0 : f.sharing; }
    public static boolean squadActive(ServerPlayer p) { return SQUADS.getOrDefault(p.getUUID(), 0L) > now(p.getServer()); }

    /** Something's found a bit of them: {@code amount} out of a hundred. */
    public static void addExposure(ServerPlayer p, double amount) {
        Fade fade = FADES.get(p.getUUID());
        if (fade == null || !(amount > 0) || !Double.isFinite(amount) || Panes.nobody(p)) return;
        find(p, fade, amount / 100, 0, .2F);
    }
    private static void find(ServerPlayer p, Fade fade, double share, float across, float up) {
        if (Panes.nobody(p)) return;
        long now = now(p.getServer());
        fade.found.find(share * fade.found.most, across, up, now);
        if (!fade.found.cracked(now)) return;
        // All of them: there they are.
        unfade(p);
        FOUND_OUT.put(p.getUUID(), now + FOUND_TICKS);
        ForceMoves.sound(p, p.position(), SoundEvents.GLASS_BREAK, .8F, 1.5F);
        ForceMoves.say(p, "invisibility.heroesevolved.found_out");
    }

    /** Timed shares refresh their expiry without replaying the dissolve every heartbeat. */
    public static void fade(ServerPlayer p, int ticks, boolean drains) {
        long until = drains ? FOREVER : now(p.getServer()) + Math.max(1, ticks);
        Fade state = FADES.get(p.getUUID());
        boolean fresh = state == null;
        if (fresh) { state = new Fade(p, until, drains); FADES.put(p.getUUID(), state); }
        else if (drains) { state.until = FOREVER; state.drains = true; }
        else if (!state.drains) state.until = Math.max(until, state.until);
        if (fresh) {
            loseTargets(p, 32, state.lastSeen);
            AbilityEffects.send(p.serverLevel(), Kind.OPTIC_FADE, p.position(), p.getEyePosition(), 1);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.PLAYERS, .6F, 1.4F);
        }
        sync(p);
    }
    /** A Fade given by someone else: with Quiet Light, whoever shares it keeps it steady, and walking or running doesn't show them. */
    private static void shareFade(ServerPlayer from, ServerPlayer friend, int ticks) {
        fade(friend, ticks, false);
        Fade f = FADES.get(friend.getUUID());
        if (f != null && friend != from) f.quiet = SkillTreeService.has(from, InvisibilitySkills.QUIET_LIGHT);
    }
    public static boolean unfade(ServerPlayer p) {
        Fade state = FADES.remove(p.getUUID());
        if (state == null) return false;
        SQUADS.remove(p.getUUID());
        p.removeEffect(MobEffects.INVISIBILITY);
        AbilityEffects.send(p.serverLevel(), Kind.OPTIC_REFORM, p.position(), p.getEyePosition(), 1);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, .5F, 1.2F);
        sync(p);
        if (state.priorPotion != null) {
            boolean infinite = state.priorPotion.isInfiniteDuration();
            int remaining = infinite ? -1 : state.priorPotion.getDuration() - (int) (now(p.getServer()) - state.began);
            if (infinite || remaining > 0) p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, remaining,
                    state.priorPotion.getAmplifier(), state.priorPotion.isAmbient(), state.priorPotion.isVisible()));
        }
        return true;
    }
    /** Something of somebody else's shows them for a while: a flare, a scan. */
    public static void reveal(ServerPlayer p, int ticks) {
        if (!isFaded(p) || Panes.nobody(p)) return;
        REVEALED.merge(p.getUUID(), now(p.getServer()) + Math.max(1, ticks), Math::max);
        FADES.get(p.getUUID()).lastSeen = p.position();
        sync(p);
    }
    public static void revealAround(ServerLevel level, Vec3 center, double radius, int ticks) {
        for (ServerPlayer p : level.players()) if (p.position().distanceToSqr(center) <= radius * radius) reveal(p, ticks);
        for (Hidden h : List.copyOf(HIDDEN.values()))
            if (h.level == level && h.entity.position().distanceToSqr(center) <= radius * radius) unhide(h.entity);
    }
    /** A move of theirs shows them as much as a blow does; from a clear start with Unseen Force, it doesn't. */
    static void gives(ServerPlayer p) {
        Fade f = FADES.get(p.getUUID());
        if (f == null || ForceMoves.has(p, InvisibilitySkills.UNSEEN_FORCE) && f.found.share(now(p.getServer())) < .08) return;
        find(p, f, GIVES, 0, .35F);
        if (isFaded(p)) sync(p);
    }
    private static void sync(ServerPlayer p) {
        boolean hidden = isUnseen(p);
        if (!hidden && isFaded(p)) p.removeEffect(MobEffects.INVISIBILITY);
        if (SYNCED.getOrDefault(p.getUUID(), false) != hidden) {
            SYNCED.put(p.getUUID(), hidden);
            if (hidden) p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60, 0, false, false));
            else p.removeEffect(MobEffects.INVISIBILITY);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new UnseenPayload(p.getId(), hidden));
        }
        boolean faded = isFaded(p), veil = sharing(p) > 0, ghost = squadActive(p);
        int exposure = exposure(p);
        Fade fade = FADES.get(p.getUUID());
        if (fade != null) {
            // Sent every 5 ticks while faded, changed or not (December 2026 performance audit). The client lets the
            // fade lapse 25 ticks after the last one, so an unchanged state still goes out every OPTICAL_HEARTBEAT.
            OpticalStatePayload state = new OpticalStatePayload(faded, hidden, Math.clamp(exposure, 0, 100), veil, ghost);
            long now = now(p.getServer());
            if (state.equals(fade.sent) && now - fade.sentAt >= 0 && now - fade.sentAt < OPTICAL_HEARTBEAT) return;
            fade.sent = state;
            fade.sentAt = now;
        }
        OpticalStatePayload.send(p, faded, hidden, exposure, veil, ghost);
    }
    /** An unchanged optical state is sent again this often: well inside the client's 25-tick lapse. */
    private static final int OPTICAL_HEARTBEAT = 15;
    private static void search(Mob mob, Entity hidden, Vec3 clue) { search(mob, hidden, clue, 60); }
    private static void search(Mob mob, Entity hidden, Vec3 clue, int ticks) {
        if (mob.level() != hidden.level()) return;
        mob.setTarget(null);
        SEARCHES.put(mob.getUUID(), new Search(mob, hidden, (ServerLevel) mob.level(), clue, now(mob.getServer()) + ticks));
        mob.getNavigation().moveTo(clue.x, clue.y, clue.z, .9);
        mob.getLookControl().setLookAt(clue.x, clue.y + 1, clue.z);
    }
    /** How near somebody has to be to have seen them: right beside them, if none of them's been found. */
    static double notices(ServerPlayer p) { return 2 + 14 * found(p); }
    private static void loseTargets(LivingEntity e, double radius, Vec3 clue) {
        for (Mob mob : e.level().getEntitiesOfClass(Mob.class, e.getBoundingBox().inflate(radius), m -> m.getTarget() == e && (!(e instanceof ServerPlayer p) || m.distanceTo(p) > notices(p)))
                .stream().limit(24).toList()) search(mob, e, clue);
    }

    // ================================================================ G: Fade

    static boolean press(ServerPlayer p, Press how) {
        if (how == Press.SNEAK) return HiddenThings.hide(p);
        if (isFaded(p)) return unfade(p);
        if (justFound(p) || Panes.shining(p)) return false;
        Vec3 was = p.position();
        fade(p, 0, true);
        Fade f = FADES.get(p.getUUID());
        ArmPosePayload.show(p, ArmPose.FORCE_FOLD, 14);
        switch (how) {
            // All the way down, and nobody hears them land.
            case AIR -> StyleMotion.cushion(p, 200);
            case SPRINT -> {
                f.smearUntil = now(p.getServer()) + SMEAR_TICKS; f.misses = SMEAR_MISSES;
                ForceFieldService.show(p, Piece.FORCE_VANISH, was, p.getEyePosition(), 1.2, p, false);
            }
            // They hit where they were, and go on looking there.
            case DODGE -> {
                for (Mob mob : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), m -> ForceFieldService.foe(p, m) && !Casts.boss(m)).stream().limit(16).toList()) {
                    search(mob, p, was, FOOLED_TICKS);
                    mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                }
                AbilityEffects.send(p.serverLevel(), Kind.OPTIC_RIPPLE, was, was.add(0, 1.6, 0), .8);
            }
            // Kept hold of: whoever's close goes with them.
            default -> Casts.start(new ForceMoves.Out(p) {
                @Override protected boolean tick() {
                    if (!held(ForceMoves.Move.FADE) || !isFaded(p)) return false;
                    if (age < Press.HOLD) return true;
                    Fade now = FADES.get(p.getUUID());
                    now.shares = true;
                    share(p, now);
                    ArmPosePayload.show(p, ArmPose.FORCE_GATHER, 12);
                    ForceFieldService.show(p, Piece.FORCE_VANISH, p.position(), p.getEyePosition(), shareReach(p), p, true);
                    return false;
                }
            });
        }
        ForceMoves.say(p, "invisibility.heroesevolved.faded");
        return true;
    }
    /** Gone, and whoever's near with them; or back again. */
    public static boolean toggleFade(ServerPlayer p) {
        if (unfade(p)) return true;
        if (!PowerRules.canAct(p) || Panes.shining(p) || justFound(p)) return false;
        fade(p, 0, true);
        FADES.get(p.getUUID()).shares = true;
        ArmPosePayload.show(p, ArmPose.FORCE_FOLD, 14);
        ForceMoves.say(p, "invisibility.heroesevolved.faded");
        return true;
    }
    public static void awaken(ServerPlayer p) {
        fade(p, 100, false);
        p.displayClientMessage(Component.translatable("invisibility.heroesevolved.awakened").withStyle(ChatFormatting.GRAY), false);
    }

    // ================================================================ objects and creatures

    /** Hides a creature or object that isn't a player: everyone's client stops drawing it until it returns. */
    public static void hide(Entity e, int ticks) {
        if (e instanceof ServerPlayer) return;
        long until = now(e.getServer()) + ticks;
        Hidden old = HIDDEN.get(e.getUUID());
        HIDDEN.put(e.getUUID(), new Hidden(e, (ServerLevel) e.level(), old == null ? until : Math.max(until, old.until), old == null ? new Found(20) : old.found));
        if (e instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks + 20, 0, false, false));
            loseTargets(living, 32, living.position());
        }
        if (old == null) {
            PacketDistributor.sendToPlayersTrackingEntity(e, new UnseenPayload(e.getId(), true));
            AbilityEffects.send((ServerLevel) e.level(), Kind.OPTIC_FADE, e.position(), e.position().add(0, e.getBbHeight(), 0), 1);
        }
    }
    public static void unhide(Entity e) {
        if (HIDDEN.remove(e.getUUID()) == null) return;
        if (e instanceof LivingEntity living) living.removeEffect(MobEffects.INVISIBILITY);
        if (!e.isRemoved()) {
            PacketDistributor.sendToPlayersTrackingEntity(e, new UnseenPayload(e.getId(), false));
            AbilityEffects.send((ServerLevel) e.level(), Kind.OPTIC_REFORM, e.position(), e.position().add(0, e.getBbHeight(), 0), 1);
        }
    }

    /** Vanishing Touch: the friend, pet or thing under your aim fades from sight for twenty seconds. */
    public static boolean vanishingTouch(ServerPlayer p) {
        if (!PowerRules.canAct(p)) return false;
        double range = TOUCH_RANGE;
        int ticks = TOUCH_TICKS;
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(range));
        HitResult wall = p.serverLevel().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        var hit = ProjectileUtil.getEntityHitResult(p, eye, end, p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
                e -> e != p && !e.isSpectator() && !(e instanceof Projectile) && !(e instanceof net.minecraft.world.entity.monster.Enemy)
                        && !(e instanceof ServerPlayer other && !ExpansionSkills.friendly(p, other)),
                eye.distanceToSqr(end));
        if (hit == null) return false;
        Entity target = hit.getEntity();
        if (target instanceof ServerPlayer friend) {
            if (!ExpansionSkills.friendly(p, friend) || !PowerRules.canAct(friend)) return false;
            shareFade(p, friend, ticks);
        } else hide(target, ticks);
        SetPiecePayload.send(p.serverLevel(), Piece.FORCE_VANISH, target.position(), target.position().add(0, target.getBbHeight(), 0),
                (float) ForceGeometry.bubbleRadius(target), target);
        ArmPosePayload.show(p, ArmPose.OPTICAL_SPLIT, 14);
        p.serverLevel().playSound(null, target.blockPosition(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.PLAYERS, .7F, 1.6F);
        return true;
    }

    /** Vanishing Squad: you and every friend, pet and companion around you fade at once. */
    public static boolean vanishingSquad(ServerPlayer p) {
        if (!PowerRules.canAct(p)) return false;
        double reach = SQUAD_REACH;
        int ticks = SQUAD_TICKS;
        fade(p, ticks, false);
        SQUADS.put(p.getUUID(), now(p.getServer()) + ticks);
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach),
                e -> e != p && e.isAlive() && e.distanceTo(p) <= reach && ForceFieldService.friend(p, e))) {
            if (t instanceof ServerPlayer friend) { if (PowerRules.canAct(friend)) shareFade(p, friend, ticks); }
            else hide(t, ticks);
        }
        SetPiecePayload.send(p.serverLevel(), Piece.FORCE_VANISH, p.position(), p.getEyePosition(), (float) reach, null);
        ArmPosePayload.show(p, ArmPose.OPTICAL_DISPERSE, 16);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, .8F, 1.3F);
        sync(p);
        return true;
    }

    // ================================================================ tick

    /** Fade's walking upkeep a second, from the balance table. */
    public static final double FADE_UPKEEP = 2;

    /**
     * Stamina a second a held Fade costs: half while crouched or standing still (nothing, standing still with Long Vanish), the table's rate while walking, twice
     * it while sprinting (Trello, November 2026: the cost never cared how you moved), and one more for each friend
     * sharing it.
     */
    public static double upkeep(ServerPlayer p, boolean moving, int sharing) {
        double stance = !moving && ForceMoves.has(p, InvisibilitySkills.LONG_VANISH) ? 0 : !moving || p.isShiftKeyDown() ? .5 : p.isSprinting() ? 2 : 1;
        return PowerBalance.scaledDrain("invisibility_fade", FADE_UPKEEP) * stance + sharing * PowerBalance.costScale();
    }

    /**
     * Whether the owner's powers are locked, which ends a Fade. An awakening locks them while its release plays, but a
     * timed Fade given then is that release (Invisibility's solo awakening), so the awakening alone doesn't end it: it
     * once did on the very next tick, and the owner it was meant to hide was found and beaten standing still.
     */
    private static boolean locked(ServerPlayer p, Fade fade) {
        return !PowerRules.canAct(p) && (fade.drains || !com.jayptucker.heroesevolved.intro.PowerIntroService.isActive(p));
    }

    public static void tick(MinecraftServer server) {
        long time = now(server);
        for (Fade fade : List.copyOf(FADES.values())) {
            ServerPlayer p = fade.player;
            if (p.isRemoved() || p.level() != fade.level || locked(p, fade) || time >= fade.until
                    || fade.drains && !isInvisibilityOwner(p)
                    && !com.jayptucker.heroesevolved.mimicry.MimicryService.isBorrowingInvisibility(p)) { unfade(p); continue; }
            if (fade.shares && time % 10 == 0) share(p, fade);
            double distance = p.position().distanceTo(fade.previous);
            fade.previous = p.position();
            boolean moving = distance > .02 && distance < 4;
            if (fade.drains) {
                double cost = upkeep(p, moving, fade.sharing) / 20;
                if (!com.jayptucker.heroesevolved.energy.OverexertionService.drain(p, cost)) {
                    p.displayClientMessage(Component.translatable("invisibility.heroesevolved.exhausted").withStyle(ChatFormatting.GRAY), true);
                    unfade(p); continue;
                }
                if (!com.jayptucker.heroesevolved.energy.OverexertionService.straining(p)) fade.spent += cost;
                if (fade.spent >= 1) { MasteryService.awardEnergySpent(p, (int) fade.spent); fade.spent -= (int) fade.spent; }
            }
            boolean quiet = SkillTreeService.has(p, InvisibilitySkills.QUIET_LIGHT), still = !moving && ForceMoves.has(p, InvisibilitySkills.LONG_VANISH);
            double shows = !moving || p.isShiftKeyDown() || fade.quiet || time < fade.smearUntil ? 0 : p.isSprinting() ? quiet ? RUNS / 2 : RUNS : quiet ? 0 : WALKS;
            var at = p.getRandom();
            if (shows > 0 && time % 4 == 0) find(p, fade, shows * 4, (at.nextFloat() - .5F) * .7F, (at.nextFloat() - .5F) * 1.4F);
            // Rain, snow and water find anybody.
            if (!still && time % 10 == 0 && FADES.get(p.getUUID()) == fade && !ForceMoves.has(p, InvisibilitySkills.DRY) && (p.isInWaterOrBubble() || Panes.wet(fade.level, p.getEyePosition())))
                find(p, fade, 1 / fade.found.most, (at.nextFloat() - .5F) * .7F, (at.nextFloat() - .5F) * 1.4F);
            if (FADES.get(p.getUUID()) != fade) continue;
            if (still) fade.found.forget();
            if (p.isOnFire()) reveal(p, 20);
            if (!isUnseen(p)) fade.lastSeen = p.position();
            if (isUnseen(p) && time % 5 == 0) loseTargets(p, 24, fade.lastSeen);
            if (time % 40 == 0 && isUnseen(p)) p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60, 0, false, false));
            if (time % 5 == 0) sync(p);
        }
        REVEALED.values().removeIf(until -> until <= time);
        SQUADS.values().removeIf(until -> until <= time);
        FOUND_OUT.values().removeIf(until -> until <= time);
        for (Hidden h : List.copyOf(HIDDEN.values()))
            if (time >= h.until || h.entity.isRemoved() || h.entity.level() != h.level
                    || h.entity instanceof LivingEntity l && (!l.isAlive() || l.isOnFire())) unhide(h.entity);
        for (Search search : List.copyOf(SEARCHES.values())) {
            Mob mob = search.mob;
            if (!mob.isAlive() || mob.isRemoved() || mob.level() != search.level || time >= search.until || mob.getTarget() != null) {
                SEARCHES.remove(mob.getUUID()); continue;
            }
            // Here, not as the target's refused: vanilla's own "who hit me" goal is in the middle of asking that then, and reads it again (it crashed the server).
            if (mob.getLastHurtByMob() == search.hidden) mob.setLastHurtByMob(null);
            mob.getNavigation().moveTo(search.clue.x, search.clue.y, search.clue.z, .8);
            mob.getLookControl().setLookAt(search.clue.x, search.clue.y + 1, search.clue.z);
        }
    }

    static double shareReach(ServerPlayer p) { return ForceMoves.has(p, InvisibilitySkills.ROOM_FOR_MORE) ? ROOM_REACH : SHARE_REACH; }
    /** A held Fade covers friends and pets close by; each one shared costs a stamina a second. */
    private static void share(ServerPlayer p, Fade fade) {
        int shared = 0, most = ForceMoves.has(p, InvisibilitySkills.ROOM_FOR_MORE) ? ROOM_SHARED : MAX_SHARED;
        double reach = shareReach(p);
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach),
                e -> e != p && e.isAlive() && e.distanceTo(p) <= reach && ForceFieldService.friend(p, e) && p.hasLineOfSight(e))) {
            if (shared >= most) break;
            if (t instanceof ServerPlayer friend) {
                if (!ExpansionSkills.friendly(p, friend) || !PowerRules.canAct(friend)) continue;
                shareFade(p, friend, 15);
            } else if (t instanceof TamableAnimal pet && p.getUUID().equals(pet.getOwnerUUID())) hide(pet, 15);
            else continue;
            shared++;
        }
        if (shared != fade.sharing) { fade.sharing = shared; sync(p); }
    }

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }
    @SubscribeEvent public static void target(LivingChangeTargetEvent event) {
        LivingEntity next = event.getNewAboutToBeSetTarget();
        if (next != null && event.getEntity() instanceof Mob called && Sore.unheard(called, next)) { event.setNewAboutToBeSetTarget(null); return; }
        // Blindfolded against its caster and their friends: it can't take one of them, however close.
        if (Blindfold.cannotSee(event.getEntity(), next)) { event.setNewAboutToBeSetTarget(null); return; }
        double near = next instanceof ServerPlayer seen && isFaded(seen) ? notices(seen) : 2;
        if (next == null || event.getEntity().distanceToSqr(next) <= near * near) return;
        if (next instanceof ServerPlayer p && isUnseen(p)) {
            if (event.getEntity() instanceof Mob mob) search(mob, p, FADES.get(p.getUUID()).lastSeen);
        } else if (!isHidden(next)) return;
        else if (event.getEntity() instanceof Mob mob) search(mob, next, next.position());
        // Canceling preserves the previous target. Replace it with null so an existing chase really ends.
        event.setNewAboutToBeSetTarget(null);
    }
    @SubscribeEvent public static void visibility(LivingEvent.LivingVisibilityEvent event) {
        // A blindfolded creature looks past its caster and their friends to whoever else is there.
        if (event.getLookingEntity() instanceof LivingEntity looker && Blindfold.cannotSee(looker, event.getEntity())) event.modifyVisibility(0);
        else if (event.getEntity() instanceof ServerPlayer p && isFaded(p)) event.modifyVisibility(isUnseen(p) ? .05 + .55 * found(p) : 1);
        else if (isHidden(event.getEntity())) event.modifyVisibility(.05);
    }
    private static void attack(ServerPlayer p) { gives(p); }
    @SubscribeEvent(priority = EventPriority.LOW) public static void damage(LivingIncomingDamageEvent event) {
        if (event.getAmount() <= 0) return;
        var harm = event.getSource();
        if (harm.getEntity() instanceof ServerPlayer attacker && harm.getDirectEntity() == attacker
                && harm.is(DamageTypes.PLAYER_ATTACK) && !ForceFieldService.striking()) {
            // Their own fist, from nowhere, is as good as a pane.
            if (clear(attacker)) event.setAmount((float) (event.getAmount() * Panes.nowhere(attacker, true) * ForceHidden.behind(attacker, event.getEntity())));
            attack(attacker);
        }
    }
    /**
     * What a blow finds of whoever is hidden. After everything that stands round them has had its say (Vanishing Act's bubble, which
     * {@code Ultimates.incoming} asks at LOW): with both at LOW the order was whichever class the loader found first, so the
     * same blow broke a bubble on one machine and not on another.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void found(LivingIncomingDamageEvent event) {
        if (event.getAmount() <= 0) return;
        var harm = event.getSource();
        if (event.getEntity() instanceof ServerPlayer victim && FADES.get(victim.getUUID()) instanceof Fade fade) {
            long time = now(victim.getServer());
            if (time < fade.smearUntil && fade.misses > 0 && harm.getDirectEntity() instanceof LivingEntity) {
                fade.misses--;
                event.setCanceled(true);
                ForceMoves.sound(victim, victim.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.5F);
                return;
            }
            if (harm.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
            Vec3 from = harm.getSourcePosition();
            float up = from == null ? 0 : (float) Math.clamp(from.y + 1 - victim.getY(.5), -.7, .7);
            float hurt = event.getAmount();
            // What's hidden gives: half of it, and it shows them where.
            event.setAmount(hurt * .5F);
            find(victim, fade, hurt / fade.found.most, (victim.getRandom().nextFloat() - .5F) * .6F, up);
            if (isFaded(victim)) sync(victim);
        } else if (HIDDEN.get(event.getEntity().getUUID()) instanceof Hidden h) {
            h.found.find(event.getAmount(), 0, 0, now(event.getEntity().getServer()));
            if (h.found.cracked(now(event.getEntity().getServer()))) unhide(event.getEntity()); else event.setAmount(event.getAmount() * .5F);
        }
    }
    /** Never Here: finished before they'd been found, and it goes as quietly as they came. */
    @SubscribeEvent public static void finished(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || p == event.getEntity() || !isUnseen(p) || !ForceMoves.has(p, InvisibilitySkills.NEVER_HERE) || ForceFieldService.friend(p, event.getEntity())) return;
        forgetFound(p);
        LivingEntity body = event.getEntity();
        if (!(body instanceof ServerPlayer) && !Casts.boss(body)) hide(body, 30);
        for (Mob mob : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), m -> m.getTarget() == p || m.getLastHurtByMob() == p)) {
            mob.setTarget(null); mob.setLastHurtByMob(null); mob.getNavigation().stop();
        }
        ForceMoves.sound(p, body.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .6F, .6F);
    }
    @SubscribeEvent public static void projectile(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Projectile shot && shot.getOwner() instanceof ServerPlayer p) attack(p);
    }
    @SubscribeEvent public static void block(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer p && isFaded(p)) addExposure(p, 6);
    }
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer viewer)) return;
        if (event.getTarget() instanceof ServerPlayer target)
            PacketDistributor.sendToPlayer(viewer, new UnseenPayload(target.getId(), isUnseen(target), false));
        else if (isHidden(event.getTarget()))
            PacketDistributor.sendToPlayer(viewer, new UnseenPayload(event.getTarget().getId(), true, false));
    }
    public static void forget(ServerPlayer p) {
        unfade(p); SQUADS.remove(p.getUUID());
        REVEALED.remove(p.getUUID()); SYNCED.remove(p.getUUID()); FOUND_OUT.remove(p.getUUID());
        ForceFieldService.forget(p);
        OpticalStatePayload.send(p, false, false, 0, false, false);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) forget(p);
        else HIDDEN.remove(event.getEntity().getUUID());
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) {
        for (Fade fade : List.copyOf(FADES.values())) unfade(fade.player);
        FADES.clear(); REVEALED.clear(); SYNCED.clear(); SQUADS.clear(); SEARCHES.clear(); HIDDEN.clear(); FOUND_OUT.clear();
    }
    public static List<ServerPlayer> faded() { return FADES.values().stream().map(f -> f.player).toList(); }
}
