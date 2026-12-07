package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.company.CompanyGeometry.*;

/**
 * A breacher's flashbang: a grey canister lobbed along a fixed arc to where its target stood when he wound up (moving
 * beats it), that lands, hisses, and draws a white ring of its reach on the ground that closes as the fuse burns
 * ({@link CompanyGeometry#bangRing}). Then it goes off: anyone inside the ring who can see it is blinded and slowed,
 * longer if they were looking at it. It hurts nobody.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Flashbang {
    static final String TAG = "heroesevolved_flashbang";
    private static final Vector3f WHITE = new Vector3f(1, .97F, .85F);

    private final ServerLevel level;
    private final ItemEntity canister;
    private final Vec3 from, to;
    private final double height;
    private int age;
    private boolean gone;

    private static final List<Flashbang> LIVE = new ArrayList<>();

    private Flashbang(ServerLevel level, ItemEntity canister, Vec3 from, Vec3 to) {
        this.level = level;
        this.canister = canister;
        this.from = from;
        this.to = to;
        this.height = 1.5 + from.distanceTo(to) * .15;
    }

    /** Where it is {@code tick}s after the throw: along its arc, then lying where it landed. */
    Vec3 at(int tick) {
        double s = Math.min(1, tick / (double) BANG_FLIGHT);
        return from.add(to.subtract(from).scale(s)).add(0, 4 * height * s * (1 - s), 0);
    }

    /** Whether the arc from {@code from} to {@code to} is clear of blocks (a lob over a wall, not through a roof). */
    public static boolean clear(ServerLevel level, Vec3 from, Vec3 to, LivingEntity thrower) {
        Flashbang arc = new Flashbang(level, null, from, to);
        Vec3 last = from;
        for (int i = 1; i <= BANG_FLIGHT; i++) {
            Vec3 next = arc.at(i);
            var hit = level.clip(new ClipContext(last, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, thrower));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getLocation().distanceToSqr(to) > 1.2) return false;
            last = next;
        }
        return true;
    }

    /** Throws one from {@code thrower}'s hand to {@code to} (fixed now). */
    public static Flashbang toss(ServerLevel level, LivingEntity thrower, Vec3 to) {
        Vec3 from = thrower.getEyePosition().add(thrower.getLookAngle().scale(.4)).subtract(0, .3, 0);
        ItemEntity item = new ItemEntity(level, from.x, from.y, from.z, new ItemStack(Items.FIREWORK_STAR));
        item.setNeverPickUp();
        item.setNoGravity(true);
        item.setUnlimitedLifetime();
        item.addTag(TAG);
        item.setDeltaMovement(Vec3.ZERO);
        if (!level.addFreshEntity(item)) return null;
        Flashbang bang = new Flashbang(level, item, from, to.add(0, .1, 0));
        LIVE.add(bang);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.WITCH_THROW, SoundSource.HOSTILE, 1, .7F);
        return bang;
    }

    public static List<Flashbang> live() { return List.copyOf(LIVE); }
    public Vec3 where() { return at(age); }
    public int age() { return age; }
    public boolean gone() { return gone; }

    private void tick() {
        age++;
        if (canister.isRemoved()) { gone = true; return; }
        if (age <= BANG_FLIGHT) {
            Vec3 p = at(age);
            canister.moveTo(p.x, p.y, p.z);
            canister.setDeltaMovement(Vec3.ZERO);
            if (age == BANG_FLIGHT) {
                canister.setNoGravity(false);
                level.playSound(null, p.x, p.y, p.z, SoundEvents.CHAIN_FALL, SoundSource.HOSTILE, 1, 1.4F);
            }
            return;
        }
        Vec3 p = canister.position();
        if (age % 4 == 0) level.playSound(null, p.x, p.y, p.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, .35F, 1.6F + age * .005F);
        if (age % 2 == 0) {
            level.sendParticles(ParticleTypes.SMOKE, p.x, p.y + .15, p.z, 1, .02, .02, .02, .01);
            int points = 40, shown = Math.max(1, Math.round(points * bangRing(age)));
            DustParticleOptions dust = new DustParticleOptions(WHITE, 1.2F);
            for (int i = 0; i < shown; i++) {
                double angle = i * Math.PI * 2 / points;
                level.sendParticles(dust, p.x + Math.cos(angle) * BANG_RADIUS, p.y + .1, p.z + Math.sin(angle) * BANG_RADIUS, 1, 0, 0, 0, 0);
            }
        }
        if (age >= BANG_FUSE) bang(p);
    }

    private void bang(Vec3 p) {
        gone = true;
        canister.discard();
        Vec3 eye = p.add(0, .3, 0);
        level.sendParticles(ParticleTypes.FLASH, eye.x, eye.y, eye.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CLOUD, eye.x, eye.y, eye.z, 14, .4, .2, .4, .05);
        level.playSound(null, p.x, p.y, p.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 3, .6F);
        level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, .8F, 1.9F);
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (player.isCreative() || player.isSpectator() || player.distanceToSqr(eye) > BANG_RADIUS * BANG_RADIUS) continue;
            var hit = level.clip(new ClipContext(eye, player.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.BLOCK) continue;
            boolean facing = player.getLookAngle().dot(eye.subtract(player.getEyePosition()).normalize()) > .5;
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BANG_BLIND + (facing ? 30 : 0), 0, false, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BANG_SLOW, 1, false, false, true));
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("A white bang, and the world rings.")
                    .withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC));
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (LIVE.isEmpty()) return;
        for (Flashbang b : List.copyOf(LIVE)) {
            b.tick();
            if (b.gone) LIVE.remove(b);
        }
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        for (Flashbang b : LIVE) if (b.canister != null) b.canister.discard();
        LIVE.clear();
    }
}
