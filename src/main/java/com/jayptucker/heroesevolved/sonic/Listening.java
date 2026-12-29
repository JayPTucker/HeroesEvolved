package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.invisibility.InvisibilityService;
import com.jayptucker.heroesevolved.network.NoteOresPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Move;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Out;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.sonic.SonicMoves.*;

/**
 * Listen. What's made a sound lately shows, through walls. Held, they go on listening, and every ring of theirs shows what it runs
 * over. In the air it's everything under them; on the run it's their own feet, that nobody hears; crouching it's one voice, a long way
 * off; after a dodge it's the next blow, before it's thrown.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Listening {
    /** When anything last made a sound that somebody could have heard. */
    private static final Map<UUID, Long> HEARD = new HashMap<>();
    private static final Map<UUID, Long> SOFT = new HashMap<>(), NEXT = new HashMap<>();
    /** Who each of them has listened to properly (Good Ear), and until when they know them. */
    private static final Map<UUID, Map<UUID, Long>> KNOWN = new HashMap<>();
    private static final int KNOWS = 600;
    /** Nobody's listening anywhere: the log isn't kept. */
    private static long wanted = -1000;
    private Listening() {}
    private static long now(ServerPlayer p) { return Notes.now(p); }

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> { listen(p); Casts.start(new Ears(p)); }
            case AIR -> below(p);
            case SPRINT -> {
                SOFT.put(p.getUUID(), now(p) + SonicGeometry.NO_FEET);
                pose(p, ArmPose.SONIC_SOFT, 12);
                Notes.NOTES.sync(p, true);
                sound(p, p.position(), SoundEvents.WOOL_STEP, .7F, .6F);
            }
            case SNEAK -> { return oneVoice(p); }
            case DODGE -> {
                NEXT.put(p.getUUID(), now(p) + SonicGeometry.NEXT_BLOW);
                pose(p, ArmPose.SONIC_LISTEN, 14);
                sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .8F, 1.9F);
                Notes.NOTES.sync(p, true);
            }
        }
        return true;
    }
    static double reach(ServerPlayer p) { return SonicGeometry.LISTEN * (p.isUnderWater() ? 2 : 1); }

    /** Everything near enough that's made a sound lately. */
    static int listen(ServerPlayer p) {
        pose(p, ArmPose.SONIC_LISTEN, 24);
        double reach = reach(p);
        int n = 0;
        for (LivingEntity t : around(p, reach)) if (loudEnough(p, t)) { shows(p, t, SonicGeometry.SHOWS); if (++n >= 48) break; }
        show(p, reach);
        sound(p, p.position(), SoundEvents.SCULK_CLICKING, .9F, .8F);
        return n;
    }
    private static void show(ServerPlayer p, double reach) {
        if (p.connection != null) SonicGeometry.show(p.serverLevel(), Piece.NOTE_LISTEN, p.position(), p.position(), reach, p);
    }
    private static List<LivingEntity> around(ServerPlayer p, double reach) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach), t -> t != p && t.isAlive() && !t.isSpectator() && t.distanceToSqr(p) <= reach * reach);
    }
    /** They've moved, or shouted, or hit something; and nothing's keeping it in. */
    private static boolean loudEnough(ServerPlayer p, LivingEntity t) {
        if (t instanceof ServerPlayer q && soft(q) || SonicSkills.inQuiet(t.level(), t.position()) || Walls.hushes(t.level(), t.getEyePosition(), p.getEyePosition())) return false;
        // Whatever's chasing somebody has a noise of its own.
        return now(p) - HEARD.getOrDefault(t.getUUID(), -1000L) <= SonicGeometry.HEARD || !t.isShiftKeyDown() && t.getDeltaMovement().horizontalDistanceSqr() > .002 || t instanceof Mob m && m.getTarget() != null;
    }
    /** {@code t} shows for them; for their friends as well, with Pass It Round. */
    static void shows(ServerPlayer p, LivingEntity t, int ticks) {
        PrivateGlow.glow(p, t, ticks);
        if (has(p, SonicSkills.PASS_IT_ROUND)) for (LivingEntity f : Casts.friends(p, p.position(), 48, false)) if (f instanceof ServerPlayer friend && friend != t) PrivateGlow.glow(friend, t, ticks);
    }
    static boolean showing(ServerPlayer p) { return Casts.running(p, Ears.class) != null; }
    /** Listened to for two seconds: they know just where to hit it. */
    static boolean known(ServerPlayer p, LivingEntity t) {
        return has(p, SonicSkills.GOOD_EAR) && KNOWN.getOrDefault(p.getUUID(), Map.of()).getOrDefault(t.getUUID(), -1000L) > now(p);
    }
    static void know(ServerPlayer p, LivingEntity t) { KNOWN.computeIfAbsent(p.getUUID(), q -> new HashMap<>()).put(t.getUUID(), now(p) + KNOWS); }

    /** The hand's still at the ear. It hasn't got their breath: they can sing while they do it. */
    private static final class Ears extends Out {
        final Map<UUID, Integer> listened = new HashMap<>();
        Ears(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (!held(Move.LISTEN)) return false;
            if (age < Press.HOLD) return true;
            if (age % 10 == 0 && !OverexertionService.drain(p, 1.5)) return false;
            if (age % 12 == 8 && Casts.running(p, SonicMoves.Hands.class) == null) pose(p, ArmPose.SONIC_LISTENING, 18);
            if (age % 5 == 0) {
                Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
                for (LivingEntity t : around(p, reach(p))) {
                    if (loudEnough(p, t)) shows(p, t, 14);
                    if (!SonicService.canHit(p, t) || middle(t).subtract(eye).normalize().dot(look) < .9) continue;
                    if (listened.merge(t.getUUID(), 5, Integer::sum) == 40) {
                        know(p, t);
                        if (has(p, SonicSkills.GOOD_EAR)) { sound(p, t.position(), SoundEvents.NOTE_BLOCK_BELL.value(), .7F, 1.8F); say(p, "sonic.heroesevolved.known", t.getDisplayName()); }
                    }
                }
            }
            if (age % 4 == 0) ores(p);
            return true;
        }
    }
    static boolean ore(BlockState s) { return s.is(Tags.Blocks.ORES) || s.is(ModBlocks.HELIXITE_ORE.get()) || s.is(ModBlocks.DEEPSLATE_HELIXITE_ORE.get()); }
    /** Whatever ore their rings are running over, six blocks under it as well. */
    private static void ores(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        List<BlockPos> found = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Note n : Notes.theirs(p)) for (int i = 0; i < n.out; i++) {
            double r = n.radii[i];
            int round = Math.max(6, (int) (r * 6));
            for (int a = 0; a < round; a++) {
                double turn = a * Math.PI * 2 / round, x = n.base.x + Math.cos(turn) * r, z = n.base.z + Math.sin(turn) * r;
                if (!level.hasChunkAt(at.set(x, n.base.y, z))) continue;
                for (int y = -6; y <= 4; y++) if (ore(level.getBlockState(at.set(x, n.base.y + y, z)))) found.add(at.immutable());
            }
        }
        shine(p, found.stream().distinct().limit(NoteOresPayload.MOST).toList(), 40);
    }
    static void shine(ServerPlayer p, List<BlockPos> ore, int ticks) {
        if (ore.isEmpty() || p.connection == null) return;
        try { PacketDistributor.sendToPlayer(p, new NoteOresPayload(ore, ticks)); } catch (RuntimeException ignored) { /* A game test's fake player sees nothing. */ }
    }

    /** Everything that's alive, straight down. */
    private static void below(ServerPlayer p) {
        pose(p, ArmPose.SONIC_LISTEN, 20);
        Vec3 at = p.position();
        AABB under = new AABB(at.x - 12, at.y - SonicGeometry.BELOW, at.z - 12, at.x + 12, at.y + 1, at.z + 12);
        int n = 0;
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, under, t -> t != p && t.isAlive() && !t.isSpectator())) { shows(p, t, SonicGeometry.SHOWS); if (++n >= 48) break; }
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_LISTEN, at, at.add(0, -SonicGeometry.BELOW, 0), 12, p);
        sound(p, at, SoundEvents.SCULK_CLICKING, .9F, .6F);
    }

    /** Whoever's furthest off and nearest to where they're looking: somebody, by name, or a creature that's been given one. */
    static LivingEntity voice(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        LivingEntity best = null;
        double most = -2;
        for (ServerPlayer q : p.serverLevel().players()) {
            if (q == p || q.isSpectator() || !q.isAlive() || soft(q) || InvisibilityService.isUnseen(q) || q.distanceToSqr(p) > SonicGeometry.ONE_VOICE * SonicGeometry.ONE_VOICE) continue;
            double on = q.position().subtract(eye).normalize().dot(look) + 1;
            if (on > most) { most = on; best = q; }
        }
        if (best != null) return best;
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(128), t -> t != p && t.isAlive() && !(t instanceof ServerPlayer)
                && (t.hasCustomName() || t instanceof net.minecraft.world.entity.npc.AbstractVillager))) {
            double on = t.position().subtract(eye).normalize().dot(look);
            if (on > most) { most = on; best = t; }
        }
        return best;
    }
    private static boolean oneVoice(ServerPlayer p) {
        LivingEntity t = voice(p);
        if (t == null) return false;
        pose(p, ArmPose.SONIC_LISTEN, 40);
        shows(p, t, SonicGeometry.SHOWS * 2);
        Vec3 way = t.getEyePosition().subtract(p.getEyePosition());
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_FAR, p.getEyePosition(), p.getEyePosition().add(way.normalize().scale(Math.min(20, way.length()))), 1, p);
        String side = net.minecraft.core.Direction.getNearest(way.x, 0, way.z).getName();
        say(p, "sonic.heroesevolved.voice", t.getDisplayName(), Math.round(way.length()), Component.translatable("sonic.heroesevolved.way." + side));
        sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .8F, .7F);
        return true;
    }

    /** Their feet don't make a sound just now. */
    public static boolean soft(ServerPlayer p) { return SOFT.getOrDefault(p.getUUID(), -1000L) > now(p); }
    static boolean ready(ServerPlayer p) { return NEXT.getOrDefault(p.getUUID(), -1000L) > now(p); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void blow(LivingIncomingDamageEvent event) {
        if (NEXT.isEmpty() || !(event.getEntity() instanceof ServerPlayer p) || !ready(p) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !(event.getSource().getEntity() instanceof LivingEntity by) || by == p || event.getSource().getDirectEntity() == null) return;
        event.setCanceled(true);
        NEXT.remove(p.getUUID());
        Vec3 side = StyleHits.right(StyleHits.level(p));
        if (p.onGround()) com.jayptucker.heroesevolved.combat.StyleMotion.push(p, side.scale(p.getRandom().nextBoolean() ? .35 : -.35).add(0, .06, 0));
        pose(p, ArmPose.SONIC_OFFBEAT, 10);
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_MISSED, middle(p), by.getEyePosition(), 1, p);
        sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.4F);
        Notes.NOTES.sync(p, true);
    }
    /** Nobody hears a soft step. */
    @SubscribeEvent public static void hears(VanillaGameEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Entity by = event.getCause();
        boolean step = event.getVanillaEvent().is(GameEvent.STEP) || event.getVanillaEvent().is(GameEvent.HIT_GROUND);
        if (step && !SOFT.isEmpty() && by instanceof ServerPlayer p && soft(p)) { event.setCanceled(true); return; }
        if (event.getVanillaEvent().is(GameEvent.BLOCK_CHANGE) && event.getContext() != null && !event.isCanceled()) {
            BlockPos at = BlockPos.containing(event.getEventPosition());
            if (level.getBlockState(at).is(net.minecraft.world.level.block.Blocks.BELL)) Notes.loud(level, event.getEventPosition());
        }
        if (by instanceof ServerPlayer p && !event.isCanceled()) SonicHidden.noise(p);
        if (by instanceof LivingEntity t && level.getGameTime() - wanted < 200) {
            HEARD.put(t.getUUID(), level.getServer().overworld().getGameTime());
            if (!step) SonicSkills.noise(level, t, event.getVanillaEvent());
        }
    }
    @SubscribeEvent public static void seen(LivingEvent.LivingVisibilityEvent event) {
        if (!SOFT.isEmpty() && event.getEntity() instanceof ServerPlayer p && soft(p)) event.modifyVisibility(.5);
    }

    static void each(ServerPlayer p, long now) {
        if (now % 20 == 0) wanted = p.level().getGameTime();
        // Only blind and in the dark for somebody who isn't listening.
        if (now % 10 == 0 && showing(p) && SonicHidden.seesInTheDark(p)) { p.removeEffect(MobEffects.BLINDNESS); p.removeEffect(MobEffects.DARKNESS); }
        if (now % 20 == 0 && has(p, SonicSkills.CARTOGRAPHER)) {
            for (LivingEntity t : around(p, SonicGeometry.LISTEN)) PrivateGlow.glow(p, t, 40);
            InvisibilityService.revealAround(p.serverLevel(), p.position(), SonicGeometry.LISTEN, 40);
        }
    }
    static void tidy(long now) { if (now % 100 == 0) HEARD.values().removeIf(when -> now - when > 200); }
    static void forget(ServerPlayer p) { SOFT.remove(p.getUUID()); NEXT.remove(p.getUUID()); KNOWN.remove(p.getUUID()); }
    static void clear() { SOFT.clear(); NEXT.clear(); KNOWN.clear(); HEARD.clear(); }
}
