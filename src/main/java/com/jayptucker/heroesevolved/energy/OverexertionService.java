package com.jayptucker.heroesevolved.energy;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.network.DazePayload;
import com.jayptucker.heroesevolved.network.OverexertionEffectPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pushing a power past an empty stamina bar: the body pays instead. One place for both ways of doing it.
 *
 * <ul>
 *   <li><b>A move you can't afford</b> ({@link #apply}): hold Shift and it goes anyway, for health, Weakness and
 *   Nausea.</li>
 *   <li><b>A held power with nothing left</b> ({@link #drain}): every held power pays its upkeep through here. While
 *   stamina lasts it is an ordinary {@link PlayerEnergyService#drain}; once the bar is empty the power keeps running
 *   and the body pays a heart and a half at a time, the hits coming faster the longer it is held ({@link #gap}). Letting go
 *   ends it.</li>
 * </ul>
 *
 * <p><b>It never kills.</b> Nothing here takes health below {@link #FLOOR} (one heart). A hit that reaches it, or a
 * move whose price would, makes the body give out instead: every held power ends, the player drops to the ground
 * blind and unable to move, lies there for {@link #KNOCKDOWN} ticks seen from inside ({@code client/DazeView}, the
 * radiation awakening's blinks) and comes to with Weakness. Their own fall is forgiven, and nothing they can do stops
 * anyone else's blows.</p>
 *
 * <p>Both show the same way: a nosebleed on the face others can see ({@link Piece#OVEREXERTION}) and a red edge
 * closing in on the player's own view the lower their health is ({@link OverexertionEffectPayload}).</p>
 */
public final class OverexertionService {
    /** A heart and a half: what each strain of a held power costs (Trello #240). */
    public static final float HIT = 3.0F;
    /** Weakness II: what straining leaves behind, for {@code weaknessIISeconds} (30 by default). */
    public static final int WEAKNESS_LEVEL = 1;
    /** One heart: over-exertion never takes health below this; reaching it, the body gives out. */
    public static final float FLOOR = 2.0F;
    /** Ticks with no payment before a strain is over. The slowest held power pays once a second. */
    public static final int GRACE = 22;
    /** How long a collapsed body lies on the ground once it lands, and how much of that is out cold. */
    public static final int KNOCKDOWN = 80, BLACKOUT = 30;
    /** The longest a collapse waits for the body to land before it lies down anyway. */
    public static final int LONGEST_FALL = 200;
    /** How long the nosebleed lingers once a strain is over. */
    public static final int BLEED_AFTER = 80;

    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "overexertion"));

    private static final List<net.minecraft.core.Holder<MobEffect>> HELD_DOWN = List.of(MobEffects.BLINDNESS,
            MobEffects.DARKNESS, MobEffects.MOVEMENT_SLOWDOWN, MobEffects.JUMP);

    /** One player's strain: a held power running on an empty bar, or a body that has given out. */
    private static final class Strain {
        final ServerPlayer player;
        final long since;
        long lastPaid, nextHit;
        int hits;
        /** When the body gave out ({@code -1000} while it hasn't), and when it lies still until once landed. */
        long collapsedAt = -1000, downUntil = -1;
        Vec3 downAt;
        /** The most health the body may have while this lasts: it only ever goes down ({@link #holdDown}). */
        float ceiling;

        Strain(ServerPlayer player, long now) {
            this.player = player;
            this.since = now;
            this.lastPaid = now;
            this.nextHit = now + gap(0);
            this.ceiling = player.getHealth();
        }

        boolean collapsed() { return collapsedAt >= 0; }
    }

    private static final Map<UUID, Strain> STRAINS = new ConcurrentHashMap<>();

    private OverexertionService() {
    }

    /** Ticks from one strain to the next after {@code hits} of them: 30 at first, quicker each time, never under 8. */
    public static int gap(int hits) {
        return Math.max(8, Math.round(30 * (float) Math.pow(0.85, Math.max(0, hits))));
    }

    /**
     * A held power's upkeep for this tick or pulse. Paid from stamina while there is enough; past that, what is left
     * goes and the body strains instead. True while the power may keep going; false once the body has given out, when
     * the caller ends the power as it would have at an empty bar.
     */
    public static boolean drain(ServerPlayer player, double amount) {
        if (collapsed(player)) return false;
        if (PlayerEnergyService.drain(player, amount)) return true;
        double left = PlayerEnergyService.getStamina(player);
        if (left > 0) PlayerEnergyService.drain(player, left);
        return strain(player);
    }

    /** True while a held power is running on an empty bar, or the body has given out and not yet come to. */
    public static boolean straining(ServerPlayer player) {
        return STRAINS.containsKey(player.getUUID());
    }

    /** True from the moment the body gives out until the player comes to. Powers can't be used meanwhile. */
    public static boolean collapsed(ServerPlayer player) {
        Strain s = STRAINS.get(player.getUUID());
        return s != null && s.collapsed();
    }

    /** Half-hearts a held power has cost in this strain so far. */
    public static int hits(ServerPlayer player) {
        Strain s = STRAINS.get(player.getUUID());
        return s == null ? 0 : s.hits;
    }

    private static long now(ServerPlayer player) {
        return player.getServer() == null ? player.level().getGameTime() : player.getServer().getTickCount();
    }

    /**
     * One unpaid payment. A strain that has come due lands here, on a payment, never between them: a power let go
     * costs nothing more, and one that pays in pulses (Flight, once a second) takes at most one strain a pulse.
     */
    private static boolean strain(ServerPlayer player) {
        long now = now(player);
        Strain s = STRAINS.get(player.getUUID());
        if (s == null) {
            STRAINS.put(player.getUUID(), new Strain(player, now));
            player.sendSystemMessage(Component.translatable("message.heroesevolved.overexertion.held")
                    .withStyle(ChatFormatting.DARK_RED));
            // The nosebleed starts as the bar empties and stays until the strain is over (BLEED_AFTER lets it fade).
            bleed(player, Piece.OVEREXERTION.ticks, 1);
            tint(player);
            return true;
        }
        s.lastPaid = now;
        if (now < s.nextHit) return true;
        s.hits++;
        s.nextHit = now + gap(s.hits);
        if (!harm(player, HIT)) return false;
        weaken(player);
        bleed(player, Piece.OVEREXERTION.ticks, 2);
        return true;
    }

    /** Ticks every strain: the red edge, the end of a strain once let go, and a collapse's fall and rest. */
    public static void tick(MinecraftServer server) {
        for (Strain s : List.copyOf(STRAINS.values())) {
            ServerPlayer player = s.player;
            if (player.isRemoved() || !player.isAlive()) {
                STRAINS.remove(player.getUUID(), s);
                if (s.collapsed()) getUp(player);
                continue;
            }
            holdDown(s);
            long now = now(player);
            if (s.collapsed()) {
                down(s, now);
                continue;
            }
            if (now - s.lastPaid > GRACE) {
                // Let go: the strain is over, recovery starts again, and the nosebleed dries up.
                STRAINS.remove(player.getUUID(), s);
                bleed(player, BLEED_AFTER, 2);
                continue;
            }
            if ((now - s.since) % 10 == 0) tint(player);
        }
    }

    /**
     * No healing while the body is paying, from anything: vanilla's food regeneration and the Regeneration effect,
     * our own healers, or another mod's. Those that heal through {@code heal} are refused by {@link #refuseHeal}; this
     * catches the ones that set health directly. Health that falls (a blow, a lower maximum) lowers the ceiling.
     */
    private static void holdDown(Strain s) {
        float health = s.player.getHealth();
        if (health > s.ceiling + 1e-3F) s.player.setHealth(s.ceiling);
        else s.ceiling = health;
    }

    /** A heal while straining or collapsed is refused, whoever sends it (wired in {@code StaminaEvents.heal}). */
    public static boolean refuseHeal(ServerPlayer player) {
        return straining(player);
    }

    /**
     * Health over-exertion costs, never below {@link #FLOOR}: what would take it lower makes the body give out
     * instead. True while the player is still on their feet. The price is paid in full whatever else is running:
     * another mod that cuts or cancels the hit, or absorption hearts that would soak it, still leave health where the
     * price puts it. Only a player who can't be hurt at all (creative, spectator) is spared.
     */
    private static boolean harm(ServerPlayer player, float amount) {
        float target = Math.max(FLOOR, player.getHealth() - amount);
        if (amount > 0 && player.getHealth() - target > 1e-3F) {
            float absorption = player.getAbsorptionAmount();
            player.hurt(source(player), player.getHealth() - target);
            if (player.isAlive() && !player.getAbilities().invulnerable) {
                // The body pays, not a golden apple's hearts: give back what they soaked and take it from health.
                if (player.getAbsorptionAmount() < absorption) player.setAbsorptionAmount(absorption);
                if (player.getHealth() > target) player.setHealth(target);
            }
        }
        Strain s = STRAINS.get(player.getUUID());
        if (s != null) s.ceiling = Math.min(s.ceiling, player.getHealth());
        if (player.isAlive() && player.getHealth() <= FLOOR + 1e-3F && amount > 0) {
            collapse(player);
            return false;
        }
        return true;
    }

    public static DamageSource source(ServerPlayer player) {
        return new DamageSource(player.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE));
    }

    /**
     * The body gives out: every held power ends (each asks {@link #drain} or {@code PowerRules.canAct} and gets no),
     * and the player drops, blind and still, until they land and lie there for {@link #KNOCKDOWN} ticks.
     */
    public static void collapse(ServerPlayer player) {
        long now = now(player);
        Strain s = STRAINS.computeIfAbsent(player.getUUID(), key -> new Strain(player, now));
        if (s.collapsed()) return;
        s.collapsedAt = now;
        s.downUntil = -1;
        player.sendSystemMessage(Component.translatable("message.heroesevolved.overexertion.collapse")
                .withStyle(ChatFormatting.DARK_RED));
        int hold = LONGEST_FALL + KNOCKDOWN + 20;
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, hold, 0, false, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, hold, 0, false, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, hold, 9, false, false, false));
        // Jump Boost 200 wraps round to a negative boost: no jumping while down (as SylarDuel's knockdown).
        player.addEffect(new MobEffectInstance(MobEffects.JUMP, hold, 200, false, false, false));
        player.stopUsingItem();
        bleed(player, Piece.OVEREXERTION.ticks, 2);
        // Every held power's next payment ends it; held drains end on the next tick.
    }

    private static void down(Strain s, long now) {
        ServerPlayer player = s.player;
        player.resetFallDistance();
        if (s.downUntil < 0) {
            boolean landed = player.onGround() || player.isInWater() || player.isInLava() || player.isPassenger()
                    || now - s.collapsedAt > LONGEST_FALL;
            if (!landed) return;
            s.downUntil = now + KNOCKDOWN;
            s.downAt = player.position();
            player.setForcedPose(Pose.SLEEPING);
            // Blind only for the fall: once down, the daze's own blackout and blinks are what they see.
            player.removeEffect(MobEffects.BLINDNESS);
            player.removeEffect(MobEffects.DARKNESS);
            player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_SMALL_FALL, SoundSource.PLAYERS, 0.9F, 0.7F);
            PacketDistributor.sendToPlayer(player, new DazePayload(KNOCKDOWN, false, BLACKOUT));
            return;
        }
        if (now < s.downUntil) {
            player.setForcedPose(Pose.SLEEPING);
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(0, Math.min(0, v.y), 0);
            if (s.downAt != null && player.position().distanceToSqr(s.downAt) > 1 && !player.isInWater())
                player.teleportTo(s.downAt.x, s.downAt.y, s.downAt.z);
            return;
        }
        wake(player);
    }

    /** Comes to: on their feet, their sight back, weak for a while. Admins can call it to end a collapse early. */
    public static void wake(ServerPlayer player) {
        Strain s = STRAINS.remove(player.getUUID());
        if (s == null || !s.collapsed()) return;
        getUp(player);
        weaken(player);
        bleed(player, BLEED_AFTER, 2);
    }

    /** Weakness II for the configured time (30 seconds by default), started fresh by every strain. */
    private static void weaken(ServerPlayer player) {
        int weakness = HeroesEvolvedConfig.COMMON.overexertionWeaknessDurationSeconds.get() * 20;
        if (weakness > 0) player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, weakness, WEAKNESS_LEVEL));
    }

    private static void getUp(ServerPlayer player) {
        if (player.getForcedPose() == Pose.SLEEPING) player.setForcedPose(null);
        for (var effect : HELD_DOWN) player.removeEffect(effect);
    }

    /** Keeps the red edge on the player's own view for the next second and a half. */
    private static void tint(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new OverexertionEffectPayload(30));
    }

    /**
     * The nosebleed, seen by everyone near. {@code mode} 1 starts it fresh; 2 carries on one already running (no
     * fade-in), lasting {@code ticks} before it fades.
     */
    private static void bleed(ServerPlayer player, int ticks, int mode) {
        SetPiecePayload.sendSeeded(player.serverLevel(), Piece.OVEREXERTION, player.position(), player.getEyePosition(),
                mode, player, 0, ticks);
    }

    /** A player leaving or a world closing: no strain carries over (a collapse's effects run out on their own). */
    public static void forget(ServerPlayer player) {
        Strain s = STRAINS.remove(player.getUUID());
        if (s != null && s.collapsed()) getUp(player);
    }

    public static void clear() {
        STRAINS.clear();
    }

    public static int apply(

        ServerPlayer player,
        int energyCost
    ) {
        int nauseaDurationTicks = HeroesEvolvedConfig.COMMON
        .overexertionNauseaDurationSeconds
        .get() * 20;

        Objects.requireNonNull(player, "Player cannot be null.");

        if (energyCost < 0) {
            throw new IllegalArgumentException(
                "Energy cost cannot be negative."
            );
        }

        int availableEnergy = PlayerEnergyService.getEnergy(player);

        // This method should only run if the player lacks enough energy.
        // Calling it with sufficient energy would be a programming mistake.
        if (availableEnergy >= energyCost) {
            throw new IllegalStateException(
                "Overexertion requires insufficient energy."
            );
        }

        int missingEnergy = energyCost - availableEnergy;

        // The ability consumes every bit of remaining energy.
        int consumed = PlayerEnergyService.consumeUpTo(player, energyCost);

        // Larger energy shortages cause greater physical strain.
        float damage = (float) Math.min(
            20.0D,
            HeroesEvolvedConfig.COMMON.overexertionBaseDamage.get()
                + (
                missingEnergy
                    * HeroesEvolvedConfig.COMMON
                    .overexertionDamagePerMissingEnergy
                    .get()
            )
        );

        player.sendSystemMessage(
            Component.translatable(
                "message.heroesevolved.overexertion"
            )
            .withStyle(ChatFormatting.DARK_RED)
        );

        weaken(player);

        // CONFUSION is Minecraft's internal name for Nausea.
        // Amplifier 0 means Nausea I.
        player.addEffect(new MobEffectInstance(
            MobEffects.CONFUSION,
            nauseaDurationTicks,
            0
        ));

        // Only the affected player receives this packet.
        PacketDistributor.sendToPlayer(
            player,
            new OverexertionEffectPayload(nauseaDurationTicks)
        );
        bleed(player, nauseaDurationTicks, 1);

        // The player's own doing: no attacker, and never past one heart; a price that would go further knocks them out.
        harm(player, damage);
        return consumed;
    }
}
