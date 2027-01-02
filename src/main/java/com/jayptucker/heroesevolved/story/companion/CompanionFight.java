package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.gifted.GuardianDown;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.progression.MasteryService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Peter and Claire in a fight, story-safe (docs/volume-one/way-back-plan.md, "Peter and Claire as companions"). They fight what
 * a good guardian fights ({@code gifted/MobMoves.foe}), and every blow of theirs passes through {@link #blow} (from
 * {@code MobMoves.hurt} and {@code magic}):
 * <ul>
 *     <li>never a player, whatever PvP allows;</li>
 *     <li>against a boss ({@link MasteryService#boss}, the one question), {@link #BOSS_SHARE} of the blow, at most
 *     {@link #BOSS_BLOW} of its health, and never below {@link #BOSS_FLOOR}: past that they leave it ({@link #leaves})
 *     so the last blow, the kill, its skill point and its Mastery are the players';</li>
 *     <li>a fight a player started stays theirs ({@link #keepClaim}): the player's claim on the kill is renewed before
 *     the blow lands, so its Mastery and its drops still go to them.</li>
 * </ul>
 * Claire's own touches live here too: mending her friends out of a fight ({@link #mend}) and, once every
 * {@link #CATCH_EVERY} ticks, catching a friend's death ({@link #caught}). And a creeper that went for one of them
 * explodes without breaking blocks: they leave players' blocks alone.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class CompanionFight {
    /** Against a boss: this share of a blow, at most this share of its health a blow, and nothing below this share. */
    public static final float BOSS_SHARE = 1 / 3F, BOSS_BLOW = .05F, BOSS_FLOOR = .15F;
    /** Claire mends a friend below this share of their health, by this much, this near, every {@link #MEND_EVERY} ticks. */
    public static final float MEND_BELOW = .7F, MEND = 4;
    public static final double MEND_REACH = 8;
    public static final int MEND_EVERY = 100;
    /** Claire catches a friend's death this near her, once every this many ticks, leaving them this much health. */
    public static final double CATCH_REACH = 12;
    public static final int CATCH_EVERY = 6000;
    public static final float CATCH_LEFT = 4;

    /** The game time of Claire's last catch (not saved: a restart has her ready). */
    private static long caughtAt = -100000;

    private CompanionFight() {}

    /** Whether {@code target} is a boss (the one question Mastery asks too) or a lock target of one. */
    public static boolean boss(LivingEntity target) {
        // A lock target (a Wither heart, a Seal knot, Claire's spool) is part of its boss: the share and the line hold.
        return MasteryService.boss(target) || target instanceof com.jayptucker.heroesevolved.combat.BossLocks.Lockable;
    }

    /** A boss worn down to its last stretch: they leave it to the players. */
    public static boolean leaves(LivingEntity target) {
        return boss(target) && target.getHealth() <= target.getMaxHealth() * BOSS_FLOOR;
    }

    /** What a blow of {@code amount} from Peter or Claire does to {@code target}: 0 for none. */
    public static float blow(LivingEntity target, float amount) { return blow(null, target, amount); }

    /**
     * What a blow of {@code amount} from {@code by} does to {@code target}: 0 for none. A lock target multiplies the blow
     * by its key afterwards ({@code BossLocks.hitFactor}), so the room left above its last stretch is divided by that
     * first: the key makes his blows count for more, never past the line.
     */
    public static float blow(@Nullable CompanionEntity by, LivingEntity target, float amount) {
        if (target instanceof Player || !Float.isFinite(amount) || amount <= 0) return 0;
        if (!boss(target)) return amount;
        float max = target.getMaxHealth(), room = target.getHealth() - max * BOSS_FLOOR;
        if (by != null && target instanceof com.jayptucker.heroesevolved.combat.BossLocks.Lockable l && l.lock() != null)
            room /= Math.max(1, com.jayptucker.heroesevolved.combat.BossLocks.hitFactor(by, l.lock()));
        return Math.max(0, Math.min(Math.min(amount * BOSS_SHARE, max * BOSS_BLOW), room));
    }

    /** Renews the claim of the player who last hurt {@code target}, so a kill Peter or Claire finishes is still theirs. */
    public static void keepClaim(LivingEntity target) {
        if (target.getKillCredit() instanceof Player p && p.isAlive()) target.setLastHurtByPlayer(p);
    }

    // ------------------------------------------------------------------
    // Claire
    // ------------------------------------------------------------------

    /** Out of a fight, Claire mends the most hurt of her friends near her (every few seconds). */
    static void mend(CompanionEntity claire) {
        if (claire.role() != CompanionEntity.Role.CLAIRE || claire.getTarget() != null || claire.tickCount - claire.mendAt < MEND_EVERY
                || !(claire.level() instanceof ServerLevel level)) return;
        ServerPlayer worst = null;
        float worstShare = MEND_BELOW;
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, claire.getBoundingBox().inflate(MEND_REACH),
                p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(claire) <= MEND_REACH * MEND_REACH && claire.befriends(p))) {
            float share = p.getHealth() / p.getMaxHealth();
            if (share < worstShare) { worstShare = share; worst = p; }
        }
        if (worst == null) return;
        claire.mendAt = claire.tickCount;
        worst.heal(MEND);
        claire.getLookControl().setLookAt(worst);
        AbilityEffects.send(level, Kind.BLOOD_THREAD, chest(claire), chest(worst), .8);
        level.playSound(null, claire.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.NEUTRAL, .5F, 1.3F);
    }

    /**
     * Claire catches a friend's death: a killing blow on a friend within {@link #CATCH_REACH} of her leaves them at
     * {@link #CATCH_LEFT} health instead, once every {@link #CATCH_EVERY} ticks. Never against the void or {@code /kill}.
     * Lowest priority, so it only catches what nothing else has already softened; a totem in hand stays unspent.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void caught(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getNewDamage() < p.getHealth() + p.getAbsorptionAmount()) return;
        if (!catches(p, event.getSource())) return;
        event.setNewDamage(0);
        rescue(p);
    }

    /** Whether Claire would catch {@code p}'s death from {@code source} now. */
    public static boolean catches(ServerPlayer p, DamageSource source) {
        if (com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source) || source.is(DamageTypes.GENERIC_KILL)
                || source.is(DamageTypes.FELL_OUT_OF_WORLD)) return false;
        MinecraftServer server = p.getServer();
        if (server == null || server.overworld().getGameTime() - caughtAt < CATCH_EVERY) return false;
        CompanionEntity claire = com.jayptucker.heroesevolved.story.claire.ClaireHome.find(server);
        return claire != null && claire.level() == p.level() && claire.isAlive() && !GuardianDown.down(claire) && !claire.isSleeping()
                && claire.distanceToSqr(p) <= CATCH_REACH * CATCH_REACH && claire.befriends(p);
    }

    private static void rescue(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        CompanionEntity claire = com.jayptucker.heroesevolved.story.claire.ClaireHome.find(server);
        caughtAt = server.overworld().getGameTime();
        p.setHealth(Math.max(p.getHealth(), CATCH_LEFT));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        ServerLevel level = p.serverLevel();
        if (claire != null) AbilityEffects.send(level, Kind.BLOOD_THREAD, chest(claire), chest(p), 1.2);
        AbilityEffects.send(level, Kind.REGEN_SECOND_LIFE, p.position(), p.getEyePosition(), 1);
        level.playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, .5F, 1.3F);
        for (ServerPlayer near : level.players())
            if (near.distanceToSqr(p) < 32 * 32)
                near.sendSystemMessage(Component.translatable("companion.heroesevolved.claire.caught", p.getDisplayName()).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
    }

    /** Ticks until Claire can catch a death again (0: ready). */
    public static long catchIn(MinecraftServer server) {
        return Math.max(0, CATCH_EVERY - (server.overworld().getGameTime() - caughtAt));
    }

    /** Ready to catch again (the console's reset, and tests). */
    public static void readyCatch() { caughtAt = -100000; }

    // ------------------------------------------------------------------
    // Leaving players' blocks alone
    // ------------------------------------------------------------------

    /** A creeper that went for Peter or Claire explodes without breaking blocks: a fight of theirs never scars a base. */
    @SubscribeEvent
    public static void blast(ExplosionEvent.Detonate event) {
        if (event.getExplosion().getDirectSourceEntity() instanceof Creeper creeper && creeper.getTarget() instanceof CompanionEntity)
            event.getAffectedBlocks().clear();
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { readyCatch(); }

    private static Vec3 chest(LivingEntity e) { return e.position().add(0, e.getBbHeight() * .65, 0); }

    /** For tests: a companion's blow by {@code companion} on {@code target}, as {@code MobMoves.hurt} lands it. */
    public static boolean strike(@Nullable CompanionEntity companion, LivingEntity target, float amount) {
        if (companion == null) return false;
        float landed = blow(companion, target, amount);
        if (landed <= 0) return false;
        keepClaim(target);
        target.invulnerableTime = 0;
        return target.hurt(companion.damageSources().mobAttack(companion), landed);
    }
}
