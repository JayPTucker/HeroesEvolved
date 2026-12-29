package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.RegenerationStatePayload;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * What goes on in a regenerating body whether or not anyone presses anything: it mends, it flushes poison, it bleeds for a moment; and
 * the two things their blood does for somebody else, taking a wound off them ({@link #takeFor}) and keeping them from dying once
 * ({@link #ward}). What grows on them is {@link Growths}; going down and getting up is {@link BodyService}; the keys are
 * {@link RegenMoves}.
 */
public final class RegenerationService {
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(.71F, .13F, .18F), 1);
    // Effects a regenerating body purges. Weakness, Nausea and Mining Fatigue are left alone: those are overexertion's price, not toxins.
    private static final List<Holder<MobEffect>> TOXINS = List.of(MobEffects.POISON, MobEffects.WITHER, MobEffects.HUNGER, MobEffects.BLINDNESS, MobEffects.DARKNESS);
    public static final ResourceLocation SECOND_LIFE_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "regeneration_second_life");

    private static final Map<UUID, Integer> SENT = new HashMap<>();
    /** Creatures with their blood in them, and when it stops protecting them; and whose it is. */
    private record Warded(long until, ServerPlayer by) {}
    private static final Map<UUID, Warded> SECOND_LIFE = new HashMap<>();
    /** Shared Blood: whoever they've just healed, and until when a third of what hurts them comes to the healer. */
    private record Shared(ServerPlayer by, long until) {}
    private static final Map<UUID, Shared> SHARED = new HashMap<>();
    /** A wound being taken for somebody else: what it really was, whose it was, and who did it. */
    record Taking(@Nullable Growth kind, LivingEntity friend, @Nullable LivingEntity by, boolean twice) {}
    private static @Nullable Taking taking;
    private static int sharing;

    private RegenerationService() {}

    // ---- Every tick
    /** Keeps the owner's own gauges current: time left on the ground, and giving up. Only sends changes. */
    public static void syncHud(ServerPlayer player, int powerLevel) {
        int downed = BodyService.downedRemaining(player), recovery = Recovery.time(player, powerLevel), giveUp = BodyService.canGiveUp(player) ? BodyService.giveUpProgress(player) : -1;
        int key = java.util.Objects.hash(downed / 20, recovery / 20, giveUp);
        if (SENT.getOrDefault(player.getUUID(), Integer.MIN_VALUE) == key) return;
        SENT.put(player.getUUID(), key);
        PacketDistributor.sendToPlayer(player, new RegenerationStatePayload(downed, recovery, giveUp));
    }

    /** Passive healing grows with level: +25% per level above the first. */
    public static float passiveHealAmount(int powerLevel) { return 1 + .25F * (Math.max(1, powerLevel) - 1); }

    /** From Level 3 on, a regenerating body flushes toxins on its own. Not what its own blood has turned bitter from. */
    public static void purgeToxinsPassively(ServerPlayer player, int powerLevel) { if (powerLevel >= 2) purgeToxins(player); }

    static boolean purgeToxins(LivingEntity entity) {
        boolean purged = false;
        for (Holder<MobEffect> toxin : TOXINS) purged |= entity.removeEffect(toxin);
        return purged;
    }

    /** It bleeds when it's hurt, for a moment, and then the blood goes back in ({@code RegenArt}). */
    public static void bleed(ServerPlayer player, float damage) {
        player.serverLevel().sendParticles(BLOOD, player.getX(), player.getY() + 1, player.getZ(), Math.min(12, 3 + (int) damage), .25, .4, .25, 0);
    }

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (!SECOND_LIFE.isEmpty()) SECOND_LIFE.values().removeIf(w -> now >= w.until + 20);
        if (!SHARED.isEmpty()) SHARED.values().removeIf(s -> now >= s.until || s.by.isRemoved());
    }

    // ---- Friends
    /** A friend: no monster or undead, and a player only if they aren't fighting them (PvP off, or on their team). */
    static boolean bonded(ServerPlayer p, LivingEntity entity) {
        if (entity == p || entity instanceof net.minecraft.world.entity.monster.Enemy || entity.isInvertedHealAndHarm()) return false;
        return !(entity instanceof ServerPlayer other) || p.isAlliedTo(other) || !com.jayptucker.heroesevolved.expansion.ExpansionSkills.hostile(p, other);
    }

    /** Shared Blood: for six seconds after they've healed a friend, a third of what hurts them comes to the healer. */
    static void share(ServerPlayer p, LivingEntity friend) {
        if (friend == p || !RegenMoves.has(p, RegenSkills.SHARED_BLOOD) || !bonded(p, friend)) return;
        SHARED.put(friend.getUUID(), new Shared(p, Reserve.now(p) + RegenGeometry.SHARED));
    }
    static @Nullable ServerPlayer sharer(LivingEntity friend) {
        Shared s = SHARED.get(friend.getUUID());
        return s == null || Reserve.now(s.by) >= s.until || s.by.isRemoved() ? null : s.by;
    }

    /** True while a wound that has already been moved once is landing: it's never moved again. */
    static boolean moving() { return sharing > 0; }
    static @Nullable Taking taking() { return taking; }

    /**
     * A friend's wound, taken: it's all of what would have hurt them, whatever it was, and it grows on whoever takes it as if it had
     * hit them. {@code twice}: on two parts at once (All Mine).
     */
    static void takeFor(ServerPlayer p, LivingEntity friend, DamageSource source, float amount, boolean twice) {
        if (amount <= 0) return;
        Growth kind = Growth.of(source);
        Taking was = taking;
        taking = new Taking(kind == null ? Growth.BITTER : kind, friend, source.getEntity() instanceof LivingEntity by ? by : null, twice);
        sharing++;
        try {
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().magic(), amount);
        } finally {
            sharing--;
            taking = was;
        }
        Bonds.took(p, amount);
        MasteryService.awardRescue(p, Math.min(4, Math.round(amount)));
        if (!BodyService.isDowned(p)) RegenMoves.pose(p, ArmPose.REGEN_GUARD, 10);
        RegenMoves.show(p, Piece.REGEN_TAKEN, RegenMoves.middle(friend), p.position().add(0, p.getBbHeight() * .62, 0), Math.min(20, amount), p, friend.getId());
    }
    /** Fair Shares: somebody else in the bond takes their bit of it. It isn't passed on again. */
    static void shared(LivingEntity friend, float amount) {
        sharing++;
        try {
            friend.invulnerableTime = 0;
            friend.hurt(friend.damageSources().magic(), amount);
        } finally { sharing--; }
    }

    // ---- Second Life
    /** They can't be killed, once, for a minute. */
    static void ward(ServerPlayer p, LivingEntity t) {
        SECOND_LIFE.put(t.getUUID(), new Warded(Reserve.now(p) + RegenGeometry.WARD, p));
        purgeToxins(t);
        share(p, t);
        MasteryService.awardRescue(p, 6);
        AbilityEffects.send(p.serverLevel(), Kind.REGEN_SECOND_LIFE, t.position(), t.position().add(0, 1, 0), t.getBbHeight());
        if (t instanceof ServerPlayer friend) friend.displayClientMessage(Component.translatable("regen.heroesevolved.warded", p.getName()).withStyle(ChatFormatting.DARK_RED), false);
        RegenMoves.say(p, "regen.heroesevolved.ward", t.getDisplayName());
    }
    public static boolean hasSecondLife(LivingEntity entity) {
        Warded w = SECOND_LIFE.get(entity.getUUID());
        return w != null && Reserve.now(w.by) < w.until;
    }
    /** A creature with their blood in it would die: it gasps back instead, once. */
    public static boolean trySecondLife(LivingEntity entity, DamageSource source) {
        if (!hasSecondLife(entity) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypes.GENERIC_KILL)) return false;
        Warded w = SECOND_LIFE.remove(entity.getUUID());
        entity.setHealth(4);
        entity.clearFire();
        entity.invulnerableTime = 40;
        entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 2, false, false, true));
        if (entity.level() instanceof ServerLevel level) {
            AbilityEffects.send(level, Kind.REGEN_REVIVE, entity.position(), entity.position().add(0, 1, 0), entity.getBbHeight());
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5F, 1);
        }
        if (!w.by.isRemoved() && w.by.level() == entity.level()) Lives.warm(w.by, entity, Growth.of(source));
        if (entity instanceof ServerPlayer friend) friend.displayClientMessage(Component.translatable("regen.heroesevolved.held").withStyle(ChatFormatting.DARK_RED), false);
        return true;
    }

    // ---- Letting go
    public static void forget(ServerPlayer p) {
        RegenSkills.forget(p);
        SENT.remove(p.getUUID());
        SHARED.values().removeIf(s -> s.by == p);
    }
    public static void clear() { SENT.clear(); SECOND_LIFE.clear(); SHARED.clear(); taking = null; sharing = 0; }
}
