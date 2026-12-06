package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.mixin.ExplosionAccess;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Explosions in bent time take time. A blast set off where time is slowed goes off as a front spreading from its heart at
 * {@link TimeGeometry#blastStep} (two blocks a tick in running time, so a seventh of that at one tick in seven): each
 * block breaks and each creature is struck as the front reaches it, so whoever moves faster than the world can outrun it.
 * One set off where time is stopped is held, a fireball hanging in the air, and goes off whole the moment time runs
 * there again. The clients draw both from {@link Kind#TIME_BLAST} cues on the same numbers.
 * <p>
 * Vanilla works a blast out in one call: rays find the blocks, every creature within twice its radius is struck, then
 * the blocks break. Taking one in hand cancels its start ({@code ExplosionEvent.Start}), so the bang isn't sent either
 * ({@code TimeBlockTicksMixin}); a paced blast's rays still run at once (so every other listener's say on blocks and
 * creatures still counts: a force field's bubble, protected story blocks), but its creatures are kept back here and its
 * blocks are broken a shell at a time with vanilla's own {@code finalizeExplosion}. Creatures are struck with a copy of
 * vanilla's own blow (damage, line of sight, knockback resistance, NeoForge's knockback event).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TimeBlasts {
    /** How often a blast's cue is sent again, so a client that missed it (or walked up) draws it. */
    private static final int CUE = 10;
    /** The cue's height over the heart says what the blast is doing: going off whole (below), held, or its front. */
    public static final double CUE_DONE = -1, CUE_HELD = 0.5, CUE_FRONT = 1;

    /** One blast bent time took in hand. */
    private static final class Blast {
        final ServerLevel level;
        final Explosion explosion;
        final Vec3 center;
        /** How far it strikes creatures: twice its radius, as vanilla's. */
        final double reach;
        /** Its blocks and spared creatures are known and its front is spreading. */
        boolean paced;
        double front;
        /** Its blocks nearest first, what each was when the rays found it, and how many have been reached. */
        List<BlockPos> blocks = List.of();
        List<BlockState> states = List.of();
        int reached;
        final Set<Entity> struck = Collections.newSetFromMap(new IdentityHashMap<>());
        /** Creatures another listener kept out of it (a force field's bubble): the front passes them by. */
        final Set<Entity> spared = Collections.newSetFromMap(new IdentityHashMap<>());
        int age;

        Blast(ServerLevel level, Explosion explosion) {
            this.level = level;
            this.explosion = explosion;
            this.center = explosion.center();
            this.reach = explosion.radius() * 2.0;
        }
    }

    private static final List<Blast> BLASTS = new ArrayList<>();
    /** Blasts taken this tick, whose bang must not be sent ({@code TimeBlockTicksMixin}). */
    private static final Set<Explosion> TAKEN = Collections.newSetFromMap(new IdentityHashMap<>());
    /** The blast whose rays are running now, so its creatures are kept back for the front. */
    private static Blast working;

    private TimeBlasts() {}

    /** Whether bent time took {@code explosion} in hand this tick. */
    public static boolean taken(Explosion explosion) { return !TAKEN.isEmpty() && TAKEN.contains(explosion); }

    /** Blasts hanging in stopped time. */
    public static int held() { return (int) BLASTS.stream().filter(b -> !b.paced).count(); }

    /** Blasts going off slowly. */
    public static int going() { return (int) BLASTS.stream().filter(b -> b.paced).count(); }

    /** Runs last, so a blast another listener cancelled stays cancelled and a field never takes one it shouldn't. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void start(ExplosionEvent.Start event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)) return;
        Explosion explosion = event.getExplosion();
        Vec3 at = explosion.center();
        if (!level.hasChunkAt(BlockPos.containing(at))) return;
        int interval = TimeFlow.interval(level, at.x, at.z);
        if (interval == 1) return;
        event.setCanceled(true);
        TAKEN.add(explosion);
        Blast blast = new Blast(level, explosion);
        BLASTS.add(blast);
        if (interval > 1) pace(blast);
        cue(blast, blast.paced ? CUE_FRONT : CUE_HELD);
    }

    /**
     * The rays of a paced blast have run: every listener before this one has had its say on the creatures, so whoever is
     * still in the list is struck when the front reaches them (anyone in reach then, too), and whoever was taken out is
     * spared. Vanilla's own blow strikes nobody now.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void detonate(ExplosionEvent.Detonate event) {
        Blast blast = working;
        if (blast == null || event.getExplosion() != blast.explosion) return;
        Set<Entity> kept = Collections.newSetFromMap(new IdentityHashMap<>());
        kept.addAll(event.getAffectedEntities());
        for (Entity entity : blast.level.getEntities(blast.explosion.getDirectSourceEntity(), reachBox(blast, blast.reach + 1)))
            if (!kept.contains(entity)) blast.spared.add(entity);
        event.getAffectedEntities().clear();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        TAKEN.clear();
        if (BLASTS.isEmpty()) return;
        MinecraftServer server = event.getServer();
        for (Blast blast : List.copyOf(BLASTS)) {
            if (blast.level.getServer() != server) { BLASTS.remove(blast); continue; }
            // Its heart's chunk unloaded (everyone walked off): it waits there, as everything in an unloaded place does.
            if (!blast.level.hasChunkAt(BlockPos.containing(blast.center))) continue;
            blast.age++;
            int interval = TimeFlow.interval(blast.level, blast.center.x, blast.center.z);
            if (interval == 0) {
                if (blast.age % CUE == 0) cue(blast, blast.paced ? CUE_FRONT + blast.front : CUE_HELD);
                continue;
            }
            if (!blast.paced) {
                if (interval == 1) {
                    BLASTS.remove(blast);
                    whole(blast);
                    continue;
                }
                pace(blast);
            }
            // Time runs there again: the rest of the blast goes off at once.
            blast.front = interval == 1 ? blast.reach
                    : Math.min(blast.reach, blast.front + TimeGeometry.blastStep(1.0 / interval));
            spread(blast);
            if (blast.front >= blast.reach) {
                BLASTS.remove(blast);
                cue(blast, CUE_DONE);
            } else if (blast.age % CUE == 0) {
                cue(blast, CUE_FRONT + blast.front);
            }
        }
    }

    /** Runs a blast's rays now (the blocks as they are), keeping its creatures back and its blocks for the front. */
    private static void pace(Blast blast) {
        Explosion explosion = blast.explosion;
        working = blast;
        try {
            explosion.explode();
        } finally {
            working = null;
        }
        List<BlockPos> blocks = explosion.interactsWithBlocks() ? new ArrayList<>(explosion.getToBlow()) : new ArrayList<>();
        explosion.clearToBlow();
        blocks.sort(Comparator.comparingDouble(pos -> pos.distToCenterSqr(blast.center)));
        List<BlockState> states = new ArrayList<>(blocks.size());
        for (BlockPos pos : blocks) states.add(blast.level.getBlockState(pos));
        blast.blocks = blocks;
        blast.states = states;
        blast.paced = true;
        // The bang, slowed: as deep as a sound goes.
        blast.level.playSound(null, blast.center.x, blast.center.y, blast.center.z, explosion.getExplosionSound().value(),
                SoundSource.BLOCKS, 4.0F, 0.5F);
    }

    /** Breaks every block the front has reached and strikes every creature in it. */
    private static void spread(Blast blast) {
        ServerLevel level = blast.level;
        Explosion explosion = blast.explosion;
        double front = blast.front, frontSqr = front * front;
        List<BlockPos> shell = new ArrayList<>();
        while (blast.reached < blast.blocks.size()) {
            BlockPos pos = blast.blocks.get(blast.reached);
            if (pos.distToCenterSqr(blast.center) > frontSqr) break;
            BlockState was = blast.states.get(blast.reached++);
            // A block changed since the rays found it (mined, or built there after) is left alone.
            if (level.hasChunkAt(pos) && level.getBlockState(pos) == was) shell.add(pos);
        }
        if (!shell.isEmpty()) {
            explosion.getToBlow().addAll(shell);
            explosion.finalizeExplosion(false);
            explosion.clearToBlow();
            for (int i = 0; i < Math.min(2, shell.size()); i++) {
                Vec3 at = Vec3.atCenterOf(shell.get(level.random.nextInt(shell.size())));
                level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
        }
        strike(blast);
    }

    /** Vanilla's blow, struck on each creature as the front reaches it. */
    private static void strike(Blast blast) {
        Explosion explosion = blast.explosion;
        ExplosionDamageCalculator calculator = ((ExplosionAccess) explosion).heroesevolved$damageCalculator();
        Vec3 c = blast.center;
        double front = Math.min(blast.front, blast.reach);
        for (Entity entity : blast.level.getEntities(explosion.getDirectSourceEntity(), reachBox(blast, front + 1))) {
            if (blast.struck.contains(entity) || blast.spared.contains(entity) || entity.ignoreExplosion(explosion)) continue;
            double distance = Math.sqrt(entity.distanceToSqr(c));
            if (distance > front) continue;
            blast.struck.add(entity);
            double dx = entity.getX() - c.x, dy = (entity instanceof PrimedTnt ? entity.getY() : entity.getEyeY()) - c.y,
                    dz = entity.getZ() - c.z, length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (length == 0) continue;
            if (calculator.shouldDamageEntity(explosion, entity))
                entity.hurt(((ExplosionAccess) explosion).heroesevolved$damageSource(), calculator.getEntityDamageAmount(explosion, entity));
            double push = (1 - distance / blast.reach) * Explosion.getSeenPercent(c, entity) * calculator.getKnockbackMultiplier(entity);
            if (entity instanceof LivingEntity living) push *= 1 - living.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE);
            Vec3 knock = EventHooks.getExplosionKnockback(blast.level, explosion, entity,
                    new Vec3(dx / length * push, dy / length * push, dz / length * push));
            entity.setDeltaMovement(entity.getDeltaMovement().add(knock));
            // A player moves themselves: vanilla sends the push in the bang, this sends it as a motion update.
            if (entity instanceof ServerPlayer player && !player.isSpectator()
                    && (!player.isCreative() || !player.getAbilities().flying)) player.hurtMarked = true;
            entity.onExplosionHit(explosion.getDirectSourceEntity());
        }
    }

    /** A held blast, let go: it goes off whole and at once, as vanilla's would have, bang and all. */
    private static void whole(Blast blast) {
        Explosion explosion = blast.explosion;
        ServerLevel level = blast.level;
        Vec3 c = blast.center;
        cue(blast, CUE_DONE);
        explosion.explode();
        explosion.finalizeExplosion(false);
        if (!explosion.interactsWithBlocks()) explosion.clearToBlow();
        for (ServerPlayer player : level.players())
            if (player.distanceToSqr(c) < 4096.0)
                player.connection.send(new ClientboundExplodePacket(c.x, c.y, c.z, explosion.radius(), explosion.getToBlow(),
                        explosion.getHitPlayers().get(player), explosion.getBlockInteraction(),
                        explosion.getSmallExplosionParticles(), explosion.getLargeExplosionParticles(), explosion.getExplosionSound()));
    }

    private static AABB reachBox(Blast blast, double reach) {
        return new AABB(blast.center, blast.center).inflate(reach);
    }

    /** Tells the clients near it what the blast is doing: hanging, its front at {@code height - 1}, or done. */
    private static void cue(Blast blast, double height) {
        AbilityEffects.send(blast.level, Kind.TIME_BLAST, blast.center, blast.center.add(0, height, 0), blast.reach);
    }

    /**
     * The admin console's way out: every blast goes off now, whole, wherever it had got to; one whose heart's chunk isn't
     * loaded is forgotten instead (its blocks can't be touched). How many went off.
     */
    public static int release() {
        int released = 0;
        for (Blast blast : List.copyOf(BLASTS)) {
            BLASTS.remove(blast);
            if (!blast.level.hasChunkAt(BlockPos.containing(blast.center))) continue;
            released++;
            if (!blast.paced) {
                whole(blast);
            } else {
                blast.front = blast.reach;
                spread(blast);
                cue(blast, CUE_DONE);
            }
        }
        return released;
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { clear(); }

    public static void clear() {
        BLASTS.clear();
        TAKEN.clear();
        working = null;
    }
}
