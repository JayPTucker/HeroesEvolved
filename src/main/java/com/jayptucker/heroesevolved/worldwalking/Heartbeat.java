package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * The burden: the bearer's heart is part steel and skips, and time skips with it. Two slow beats are heard first and
 * panes gather in the air; then every foe near stops mid-step for half a second, arrows and all. Friends never do. The
 * bearer does too only with more than half their shards cracked.
 *
 * <p>A stopped body's ticks are simply not run, here and on each client that was told ({@code Piece.WW_FROZEN}), so it
 * hangs exactly as it was; its blows land when it goes on.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Heartbeat {
    /** Between one skip and the next, in ticks. */
    public static final int LEAST = 400, MOST = 800, QUICK = 40;

    private static final class Heart { ServerPlayer p; long next; long heldUntil = -1000; boolean warned; }
    private static final Map<UUID, Heart> HEARTS = new HashMap<>();
    private record Frozen(Entity body, ServerPlayer by, long until) {}
    private static final Map<UUID, Frozen> FROZEN = new HashMap<>();

    private Heartbeat() {}

    private static Heart heart(ServerPlayer p) {
        Heart h = HEARTS.get(p.getUUID());
        if (h == null || h.p != p) { h = new Heart(); h.p = p; h.next = Reserve.now(p) + between(p); HEARTS.put(p.getUUID(), h); }
        return h;
    }
    private static int between(ServerPlayer p) {
        if (Shards.SHARDS.surging(p)) return QUICK;
        int n = LEAST + p.getRandom().nextInt(MOST - LEAST);
        return p.level().isThundering() ? n / 2 : p.level().isRaining() ? n * 3 / 4 : n;
    }

    /** In the skipped beat right now. */
    public static boolean skipping(ServerPlayer p) { Heart h = HEARTS.get(p.getUUID()); return h != null && h.p == p && Reserve.now(p) < h.heldUntil; }
    /** Nothing cracks in a skipped beat, with Between Beats. */
    static boolean safe(ServerPlayer p) { return skipping(p) && has(p, "between_beats"); }
    /** A cut that lands in it hits harder. */
    static double edge(ServerPlayer p) { return skipping(p) ? 1.5 : 1; }
    static void quicken(ServerPlayer p) { heart(p).next = Reserve.now(p) + QUICK; }
    public static boolean frozen(Entity e) { return !FROZEN.isEmpty() && FROZEN.containsKey(e.getUUID()); }
    /** Ticks until the next one, for the console and tests; and to bring it on now. */
    public static int wait(ServerPlayer p) { return (int) (heart(p).next - Reserve.now(p)); }
    public static void next(ServerPlayer p, int ticks) { heart(p).next = Reserve.now(p) + ticks; heart(p).warned = false; }

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        FROZEN.values().removeIf(f -> now >= f.until || f.body.isRemoved());
        for (Reserve.Pool pool : Shards.SHARDS.pools()) {
            ServerPlayer p = pool.player;
            // The hilt holds the shards, and the heart is only a heart.
            if (BrokenBlade.drawn(p) || p.isSpectator() || !p.isAlive() || held(p)) {
                heart(p).next = Math.max(heart(p).next, now + 100);
                flag(p, LISTENING, false);
                continue;
            }
            Heart h = heart(p);
            int left = (int) (h.next - now);
            if (left == 40 && p.getMainHandItem().is(Items.CLOCK) | p.getOffhandItem().is(Items.CLOCK)) {
                Techniques.find(p, NewPowers.WORLDWALKING, "clockwatcher");
                sound(p, p.position(), SoundEvents.LEVER_CLICK, .7F, 1.8F);
                say(p, "worldwalking.heroesevolved.clock");
            }
            if (left == BEAT_WARNING || left == BEAT_WARNING - 11) {
                flag(p, LISTENING, true);
                sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.1F, .7F);
                show(p, Piece.WW_BEAT, Shards.heart(p), Shards.heart(p).add(0, 1, 0), BEAT_REACH, p, left);
            }
            if (left > 0) continue;
            skip(p, BEAT_REACH, BEAT_HOLDS);
            h.next = now + between(p);
        }
    }
    /** Every scene holds it back: its panes hung over a close-up in the middle of a film. */
    private static boolean held(ServerPlayer p) {
        return com.jayptucker.heroesevolved.cutscene.CutsceneGuard.watching(p) || com.jayptucker.heroesevolved.newworld.NewWorld.crossed(p) && p.isInvulnerable() && !p.isCreative();
    }

    /** The beat is missed: every foe within {@code reach} stops for {@code ticks}. */
    static void skip(ServerPlayer p, double reach, int ticks) {
        Heart h = heart(p);
        long now = Reserve.now(p);
        h.heldUntil = now + ticks;
        flag(p, LISTENING, false);
        flag(p, SKIPPING, true);
        Casts.start(later(p, ticks, () -> flag(p, SKIPPING, false)));
        Vec3 at = Shards.heart(p);
        show(p, Piece.WW_BEAT, at, at.add(0, 1, 0), reach, p, 0);
        sound(p, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, .5F);
        sound(p, at, SoundEvents.GLASS_BREAK, .6F, .5F);
        for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0), reach)) {
            if (Casts.boss(t)) { t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 3, false, false, false), p); continue; }
            // A player's own ticks can't be left out: they are held instead.
            if (t instanceof ServerPlayer) { Captives.hold(p, t, Captives.How.HELD, ticks * 2); show(p, Piece.WW_FROZEN, Casts.centre(t), t.position(), Math.max(.6, t.getBbHeight()), t, ticks); continue; }
            freeze(p, t, ticks);
        }
        for (Projectile shot : Shots.near(p, at, reach)) freeze(p, shot, ticks);
        if (!has(p, "between_beats") && !Shards.SHARDS.surging(p) && Shards.SHARDS.cracked(p) * 2 > Shards.SHARDS.count(p)) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 9, false, false, false));
            p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0); p.hurtMarked = true;
        }
    }
    /** As they wake ({@link Waking}) it is everything near that stops, till {@code until}: beasts, shots, a burning fuse, a thing thrown down. Friends and people never. */
    static void stop(ServerPlayer p, double reach, long until) {
        int left = (int) (until - Reserve.now(p));
        if (left < 2) return;
        for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(reach), e -> e.isAlive() && !FROZEN.containsKey(e.getUUID()) && e.distanceToSqr(p) <= reach * reach)) {
            if (FROZEN.size() >= MOST_STOPPED) return;
            if (e instanceof LivingEntity t && Casts.foe(p, t)) {
                if (Casts.boss(t)) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 5, false, false, false), p);
                else if (!(t instanceof ServerPlayer)) freeze(p, t, left);
                else if (!Captives.bound(t)) { Captives.hold(p, t, Captives.How.HELD, left * 2); show(p, Piece.WW_FROZEN, Casts.centre(t), t.position(), Math.max(.6, t.getBbHeight()), t, left); }
            } else if (e instanceof Projectile shot ? shot.getOwner() != p
                    : e instanceof Animal beast ? !Allies.allied(p, beast)
                    : e instanceof WaterAnimal || e instanceof AmbientCreature || e instanceof ItemEntity || e instanceof PrimedTnt || e instanceof FallingBlockEntity) freeze(p, e, left);
        }
    }
    private static final int MOST_STOPPED = 64;
    /** Everything {@code p} stopped goes on now. */
    static void thaw(ServerPlayer p) { FROZEN.values().removeIf(f -> f.by == p); }

    private static void freeze(ServerPlayer p, Entity e, int ticks) {
        FROZEN.put(e.getUUID(), new Frozen(e, p, Reserve.now(p) + ticks));
        show(p, Piece.WW_FROZEN, e.getBoundingBox().getCenter(), e.position(), Math.max(.4, e.getBbHeight()), e, ticks);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void hold(EntityTickEvent.Pre event) {
        if (FROZEN.isEmpty() || event.getEntity().level().isClientSide || event.getEntity() instanceof ServerPlayer) return;
        Frozen f = FROZEN.get(event.getEntity().getUUID());
        if (f != null && f.body == event.getEntity()) event.setCanceled(true);
    }

    static void forget(ServerPlayer p) { HEARTS.remove(p.getUUID()); thaw(p); }
    static void clear() { HEARTS.clear(); FROZEN.clear(); }
}
