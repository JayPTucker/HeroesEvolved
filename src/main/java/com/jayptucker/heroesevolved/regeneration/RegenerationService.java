package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;

import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Rapid cellular regeneration, after Claire Bennet: the one who keeps getting back up. Damage she
 * takes becomes Regrowth (0 to 100), stored healing that her body burns to close wounds fast and
 * that her powers spend. She mends, shares her blood, turns reckless and unbreakable, takes her
 * friends' wounds onto herself, gives someone else a second life, and comes back from the dead.
 */
public final class RegenerationService {
    public static final ResourceLocation RESURRECTION_ID =
            ResourceLocation.fromNamespaceAndPath(
                    com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID,
                    "regeneration_resurrection"
            );

    private static final DustParticleOptions BLOOD =
            new DustParticleOptions(new Vector3f(0.82F, 0.03F, 0.08F), 1.0F);
    private static final DustParticleOptions BRIGHT_BLOOD =
            new DustParticleOptions(new Vector3f(1.00F, 0.25F, 0.25F), 1.4F);
    private static final float BLOOD_GIFT_SELF_COST = 3.0F;
    private static final int RESURRECTION_UNLOCK_LEVEL = 5;

    // Effects a regenerating body purges. Weakness, Nausea and Mining
    // Fatigue are left alone: those are overexertion's price, not toxins.
    private static final List<Holder<MobEffect>> TOXINS = List.of(
            MobEffects.POISON,
            MobEffects.WITHER,
            MobEffects.HUNGER,
            MobEffects.BLINDNESS,
            MobEffects.DARKNESS
    );

    public static final int MAX_REGROWTH = 100, SECOND_LIFE_COST = 50;
    public static final int SECOND_LIFE_COOLDOWN_TICKS = 20 * 90, SECOND_LIFE_TICKS = 20 * 60;
    public static final ResourceLocation SECOND_LIFE_ID = ResourceLocation.fromNamespaceAndPath(
            com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, "regeneration_second_life");
    private static final Map<UUID, Long> INDESTRUCTIBLE_UNTIL = new HashMap<>();
    /** Reckless Abandon: the few seconds after a Rapid Mending in which her punches are reckless too. */
    private static final Map<UUID, Long> RECKLESS_UNTIL = new HashMap<>();
    /** How long a Rapid Mending leaves her reckless with Reckless Abandon. */
    public static final int RECKLESS_TICKS = 80;
    private static final Map<UUID, Integer> REGROWTH = new HashMap<>();
    private static final Map<UUID, Integer> SENT = new HashMap<>();
    /** Creatures carrying Claire's blood, and when it stops protecting them. */
    private static final Map<UUID, Long> SECOND_LIFE = new HashMap<>();
    private static int sharing;

    private RegenerationService() {
    }

    // ------------------------------------------------------------------
    // Passive
    // ------------------------------------------------------------------

    public static int regrowth(ServerPlayer player) {
        return REGROWTH.getOrDefault(player.getUUID(), 0);
    }

    public static void addRegrowth(ServerPlayer player, int amount) {
        REGROWTH.put(player.getUUID(), Math.clamp(regrowth(player) + amount, 0, MAX_REGROWTH));
    }

    /** Spends up to {@code amount} Regrowth; returns how much was spent. */
    public static int spendRegrowth(ServerPlayer player, int amount) {
        int spent = Math.min(regrowth(player), Math.max(0, amount));
        REGROWTH.put(player.getUUID(), regrowth(player) - spent);
        return spent;
    }

    /** Every point of real damage becomes two points of Regrowth. */
    public static void wounded(ServerPlayer player, float damage) {
        if (damage > 0 && Float.isFinite(damage)) addRegrowth(player, Math.max(1, Math.round(damage * 2)));
    }

    /** Keeps the owner's HUD current: Regrowth, time left on the ground, and giving up. Only sends changes. */
    public static void syncHud(ServerPlayer player, int powerLevel) {
        int downed = BodyService.downedRemaining(player);
        int recovery = RegenSkills.recovery(player, BodyService.recoveryTicks(powerLevel, regrowth(player)));
        int giveUp = BodyService.canGiveUp(player) ? BodyService.giveUpProgress(player) : -1;
        broadcastRegrowth(player, false);
        int key = java.util.Objects.hash(regrowth(player), downed / 20, recovery / 20, giveUp);
        if (SENT.getOrDefault(player.getUUID(), Integer.MIN_VALUE) == key) return;
        SENT.put(player.getUUID(), key);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new com.jayptucker.heroesevolved.network.RegenerationStatePayload(regrowth(player), downed, recovery, giveUp));
    }

    private static final Map<UUID, Integer> SHOWN_REGROWTH = new HashMap<>();

    /**
     * Tells everyone who can see her how much Regrowth she carries (it glows in her veins), when it moves by a step of
     * four, or always when {@code force}.
     */
    public static void broadcastRegrowth(ServerPlayer player, boolean force) {
        int now = regrowth(player), step = now / 4;
        Integer last = SHOWN_REGROWTH.get(player.getUUID());
        if (!force && last != null && last == step) return;
        SHOWN_REGROWTH.put(player.getUUID(), step);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new com.jayptucker.heroesevolved.network.RegrowthPayload(player.getId(), now));
    }

    /** Passive healing burns stored Regrowth: up to 10 a tick, each 5 of it one more point of healing. */
    public static float passiveHeal(ServerPlayer player, int powerLevel) {
        int burned = spendRegrowth(player, 10);
        return passiveHealAmount(powerLevel) + burned / 5.0F;
    }

    /** Passive healing grows with level: +25% per level above the first. */
    public static float passiveHealAmount(int powerLevel) {
        return 1.0F + 0.25F * (Math.max(1, powerLevel) - 1);
    }

    /** From Level 2 on, a regenerating body flushes toxins on its own. */
    public static void purgeToxinsPassively(ServerPlayer player, int powerLevel) {
        if (powerLevel >= 2) {
            purgeToxins(player);
        }
    }

    // ------------------------------------------------------------------
    // Rapid Mending
    // ------------------------------------------------------------------

    /**
     * Rapid Mending: the wound closes at once. It spends all stored Regrowth (one more point of healing
     * per 8), and healing past full health stays on as up to four hearts of Absorption.
     */
    public static void rapidMending(ServerPlayer player, int powerLevel) {
        // The glass comes out first: every arrow and stinger lodged in her is pushed out, and each one feeds Regrowth.
        int lodged = pullOutLodged(player);
        int spent = spendRegrowth(player, MAX_REGROWTH);
        float heal = (4.0F + 2.0F * powerLevel + spent / 8.0F) * (com.jayptucker.heroesevolved.amplify.Amplification.surged(player) ? 1.5F : 1);
        float overflow = Math.max(0, player.getHealth() + heal - player.getMaxHealth());
        player.heal(heal);
        if (overflow > 0) {
            // Absorption hearts need the effect: it raises the cap that a bare absorption value is clamped to.
            float total = Math.min(8.0F, player.getAbsorptionAmount() + overflow);
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 20 * 30, (int) Math.ceil(total / 4.0F) - 1, false, false, true));
            player.setAbsorptionAmount(total);
        }
        boolean purged = purgeToxins(player);
        player.clearFire();
        // Missing limbs grow back in a second.
        BodyService.regrowAll(player);
        AbilityEffects.send(player.serverLevel(), Kind.REGEN_MEND, player.position(), player.position().add(0, 1, 0), 1.0D + spent / 50.0D);

        ServerLevel level = player.serverLevel();
        // The successful-action cue builds the healing strands on each client.
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 1.0F, 0.7F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BONE_BLOCK_PLACE, SoundSource.PLAYERS, 0.9F, 1.3F);
        ScreenTintPayload.send(player, 0x50A01010, 20, ScreenTintPayload.Style.VIGNETTE);
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(player, com.jayptucker.heroesevolved.ability.ArmPose.REGEN_MEND, 14);
        player.displayClientMessage(Component.literal(lodged > 0
                ? "You push " + lodged + (lodged == 1 ? " arrow" : " arrows") + " out of the wound and it closes behind them."
                : purged ? "Your body burns the poison away."
                : "Your bones click back into place.")
                .withStyle(ChatFormatting.RED), true);
        // Reckless Abandon (1.3, so the node works from Level 1 and not only once Indestructible opens at 6): fresh bones
        // don't care what they break, for a few seconds.
        if (com.jayptucker.heroesevolved.skills.SkillTreeService.has(player, RegenSkills.RECKLESS_ABANDON))
            RECKLESS_UNTIL.put(player.getUUID(), level.getGameTime() + RECKLESS_TICKS);
        MasteryService.markPowerUse(player, ModAbilities.REGENERATION_ID);
    }

    /** Are her punches reckless: Indestructible, or just mended with Reckless Abandon? */
    public static boolean reckless(ServerPlayer player) {
        Long until = RECKLESS_UNTIL.get(player.getUUID());
        return isIndestructible(player) || until != null && player.serverLevel().getGameTime() < until;
    }

    /** Pushes every lodged arrow and stinger out (arrows drop at her feet). Each gives 4 Regrowth; returns how many. */
    public static int pullOutLodged(ServerPlayer player) {
        int arrows = player.getArrowCount(), stingers = player.getStingerCount();
        if (arrows + stingers == 0) return 0;
        player.setArrowCount(0);
        player.setStingerCount(0);
        ServerLevel level = player.serverLevel();
        Vec3 wound = player.position().add(0, 1.1, 0);
        if (arrows > 0) {
            var item = new net.minecraft.world.entity.item.ItemEntity(level, wound.x, wound.y, wound.z,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW, arrows));
            item.setDeltaMovement(0, 0.15, 0);
            item.setPickUpDelay(10);
            level.addFreshEntity(item);
        }
        for (int i = 0; i < Math.min(4, arrows + stingers); i++) {
            double yaw = i * Math.PI / 2 + player.getRandom().nextDouble();
            AbilityEffects.send(level, Kind.REGEN_EJECT, wound, wound.add(Math.cos(yaw), 0.2, Math.sin(yaw)), 1.0D);
        }
        addRegrowth(player, 4 * (arrows + stingers));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 1.6F);
        return arrows + stingers;
    }

    // ------------------------------------------------------------------
    // Blood Gift
    // ------------------------------------------------------------------

    public static LivingEntity findBloodGiftTarget(ServerPlayer player) {
        return Targeting.livingEntityInSight(player, 6.0D, target -> true);
    }

    /**
     * Claire's blood heals others. It costs her a little of her own
     * health, which she regrows, and it burns the undead.
     */
    public static boolean bloodGift(ServerPlayer player, int powerLevel) {
        // Holding an empty syringe bottles the gift instead: a donated sample for the Formula.
        if (com.jayptucker.heroesevolved.formula.FormulaService.bottleBloodGift(player, powerLevel)) {
            return true;
        }
        LivingEntity target = findBloodGiftTarget(player);
        if (target == null) {
            player.displayClientMessage(Component.literal(
                    "There is no one close enough to share your blood with."
            ), true);
            return false;
        }

        ServerLevel level = player.serverLevel();
        float potency = 6.0F + 2.0F * powerLevel + regrowth(player) / 10.0F;
        if (target.isInvertedHealAndHarm()) {
            target.hurt(PowerDamage.of(player),
                    potency);
            level.sendParticles(ParticleTypes.SMOKE, target.getX(),
                    target.getY() + target.getBbHeight() / 2, target.getZ(),
                    20, 0.3D, 0.4D, 0.3D, 0.02D);
            level.playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0F, 0.6F);
        } else {
            // Saving someone badly hurt is worth far more than topping them up.
            boolean dying = target.getHealth() < target.getMaxHealth() * 0.5F;
            boolean hurt = target.getHealth() < target.getMaxHealth();
            target.heal(potency);
            purgeToxins(target);
            if (hurt) MasteryService.awardRescue(player, dying ? 10 : 2);
            target.addEffect(new MobEffectInstance(
                    MobEffects.REGENERATION, 20 * 5, 1));
            level.sendParticles(ParticleTypes.HEART, target.getX(),
                    target.getY() + target.getBbHeight() + 0.3D, target.getZ(),
                    5, 0.4D, 0.2D, 0.4D, 0.0D);
            level.playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS,
                    0.6F, 1.6F);
            if (target instanceof ServerPlayer healed) {
                healed.displayClientMessage(Component.literal(
                        player.getName().getString()
                                + "'s blood knits your wounds closed."
                ).withStyle(ChatFormatting.RED), true);
            }
        }

        // A thread of blood from Claire to the one she saves.
        Vec3 from = player.position().add(0.0D, 1.1D, 0.0D);
        Vec3 to = target.position().add(0.0D, target.getBbHeight() / 2, 0.0D);
        AbilityEffects.send(level,
                Kind.BLOOD_THREAD,
                from, to, 1.0D);
        AbilityEffects.send(level,
                Kind.REGENERATION,
                target.position(), target.position(), 1.0D);

        if (!target.isInvertedHealAndHarm()) share(player, target);
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(player, com.jayptucker.heroesevolved.ability.ArmPose.REGEN_OFFER, 14);
        // Her own cut, never fatal: she will regrow it in seconds, and it feeds her Regrowth.
        player.setHealth(Math.max(1.0F, player.getHealth() - BLOOD_GIFT_SELF_COST));
        addRegrowth(player, 6);
        MasteryService.markPowerUse(player, ModAbilities.REGENERATION_ID);
        return true;
    }

    // ------------------------------------------------------------------
    // Indestructible
    // ------------------------------------------------------------------

    /**
     * Claire jumps from buildings and walks out of fires. For a while,
     * falls cannot hurt her, nothing knocks her down, and other damage is
     * dulled.
     */
    public static void indestructible(ServerPlayer player, int powerLevel) {
        int durationTicks = 20 * (10 + 2 * Math.max(0, powerLevel - 3));
        INDESTRUCTIBLE_UNTIL.put(player.getUUID(),
                player.serverLevel().getGameTime() + durationTicks);
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,
                durationTicks, powerLevel >= 5 ? 1 : 0));
        player.serverLevel().playSound(null, player.getX(), player.getY(),
                player.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(),
                SoundSource.PLAYERS, 1.0F, 0.7F);
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(player, com.jayptucker.heroesevolved.ability.ArmPose.REGEN_BRACE, 20);
        player.displayClientMessage(Component.literal(
                "You can't feel pain anymore. Hit as hard as you like. Press again to jump."
        ).withStyle(ChatFormatting.RED), true);
        MasteryService.markPowerUse(player, ModAbilities.REGENERATION_ID);
    }

    public static boolean isIndestructible(ServerPlayer player) {
        Long until = INDESTRUCTIBLE_UNTIL.get(player.getUUID());
        return until != null && player.serverLevel().getGameTime() < until;
    }

    /**
     * Reckless: while Indestructible, Claire punches without caring what breaks. Each blow lands
     * 3 + level harder and breaks her own hand a little (1 health), which she regrows.
     *
     * @return the extra damage for this punch
     */
    public static float recklessBlow(ServerPlayer player, LivingEntity target, int powerLevel) {
        player.setHealth(Math.max(1.0F, player.getHealth() - 1.0F));
        boolean abandon = com.jayptucker.heroesevolved.skills.SkillTreeService.has(player, RegenSkills.RECKLESS_ABANDON);
        addRegrowth(player, abandon ? 4 : 2);
        if (abandon) {
            // Reckless Abandon: she doesn't hold back, and the blow throws them.
            Vec3 away = target.position().subtract(player.position()).multiply(1, 0, 1);
            if (away.lengthSqr() > 1.0E-4) {
                target.setDeltaMovement(away.normalize().scale(1.2).add(0, 0.35, 0));
                target.hurtMarked = true;
            }
        }
        AbilityEffects.send(player.serverLevel(), Kind.REGEN_RECKLESS, target.getBoundingBox().getCenter(),
                player.getEyePosition(), 1.0D);
        player.serverLevel().playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
        // Just mended (Reckless Abandon) rather than Indestructible: the throw and the Regrowth, and a lighter blow.
        return isIndestructible(player) ? 3.0F + powerLevel : 2.0F;
    }

    /**
     * The bullet comes back out. A projectile that hits her while Indestructible does half damage, and
     * an arrow pushes out of the wound and drops at her feet.
     */
    public static void ejectProjectile(ServerPlayer player, net.minecraft.world.entity.Entity projectile) {
        ServerLevel level = player.serverLevel();
        net.minecraft.world.item.ItemStack dropped = projectile instanceof net.minecraft.world.entity.projectile.SpectralArrow
                ? new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SPECTRAL_ARROW)
                : projectile instanceof net.minecraft.world.entity.projectile.Arrow
                ? new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW) : net.minecraft.world.item.ItemStack.EMPTY;
        Vec3 wound = player.position().add(0, 1.1, 0);
        if (!dropped.isEmpty()) {
            var item = new net.minecraft.world.entity.item.ItemEntity(level, wound.x, wound.y, wound.z, dropped);
            item.setDeltaMovement(player.getLookAngle().scale(-0.1).add(0, 0.15, 0));
            item.setPickUpDelay(10);
            level.addFreshEntity(item);
            projectile.discard();
        }
        AbilityEffects.send(level, Kind.REGEN_EJECT, wound, wound.add(projectile.getDeltaMovement().normalize().scale(-1)), 1.0D);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 1.6F);
    }

    // ------------------------------------------------------------------

    public static void tick(MinecraftServer server) {
        long gameTime = server.overworld().getGameTime();
        INDESTRUCTIBLE_UNTIL.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || gameTime >= entry.getValue()) {
                return true;
            }
            if (gameTime % 12 == 0) {
                AbilityEffects.at(player,
                        Kind.REGENERATION, 1.2D);
            }
            return false;
        });

        SECOND_LIFE.values().removeIf(until -> gameTime >= until + 20);
        SHARED.values().removeIf(shared -> gameTime >= shared.until);
        HEALING_AURAS.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || gameTime >= entry.getValue().until()) {
                return true;
            }
            if (gameTime % 20 == 0) {
                pulseHealingAura(player, entry.getValue().powerLevel());
            }
            return false;
        });
    }

    // ------------------------------------------------------------------
    // Healing Aura
    // ------------------------------------------------------------------

    private static final double AURA_RADIUS = 8.0D;
    private static final Map<UUID, Aura> HEALING_AURAS = new HashMap<>();

    public static boolean hasHealingAura(ServerPlayer player) {
        return HEALING_AURAS.containsKey(player.getUUID());
    }

    /**
     * Blood Bond: for ten seconds, everyone friendly within eight blocks heals with Claire each second,
     * the undead burn, and 35% of any damage her friends take is drawn onto her instead.
     */
    public static void healingAura(ServerPlayer player, int powerLevel) {
        HEALING_AURAS.put(player.getUUID(), new Aura(
                player.serverLevel().getGameTime() + 20 * 10, powerLevel));
        pulseHealingAura(player, powerLevel);
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(player, com.jayptucker.heroesevolved.ability.ArmPose.REGEN_EMBRACE, 30);
        player.serverLevel().playSound(null, player.getX(), player.getY(),
                player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS,
                0.9F, 1.4F);
        MasteryService.markPowerUse(player, ModAbilities.REGENERATION_ID);
    }

    private static void pulseHealingAura(ServerPlayer player, int powerLevel) {
        ServerLevel level = player.serverLevel();
        float potency = 1.0F + powerLevel * 0.5F;

        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(AURA_RADIUS),
                entity -> entity.isAlive()
                        && Targeting.reachSqr(entity, player) <= AURA_RADIUS * AURA_RADIUS)) {
            if (entity.isInvertedHealAndHarm()) {
                // The undead burn in it, unless one is an ally in an undead form.
                if (!com.jayptucker.heroesevolved.team.Allies.spares(player, entity)) entity.hurt(PowerDamage.of(player), potency);
            } else if (entity == player || bonded(player, entity)) {
                // Allies and peaceful creatures only: monsters, and players she is fighting, are not healed.
                entity.heal(potency);
                if (entity != player) {
                    AbilityEffects.send(level, Kind.BLOOD_THREAD,
                            player.position().add(0.0D, 1.0D, 0.0D),
                            entity.position().add(0.0D, entity.getBbHeight() / 2, 0.0D),
                            0.6D);
                }
            }
        }

        AbilityEffects.at(player, Kind.HEALING_AURA, AURA_RADIUS);
    }

    private static final class Aura {
        final long until; final int powerLevel;
        /** How much of her friends' wounds she has taken onto herself during this bond. */
        float taken;
        Aura(long until, int powerLevel) { this.until = until; this.powerLevel = powerLevel; }
        long until() { return until; }
        int powerLevel() { return powerLevel; }
    }

    /** Friends Shared Blood bonded through a gift: friend → {Claire's id, until}. */
    private record Shared(UUID claire, long until) {}
    private static final Map<UUID, Shared> SHARED = new HashMap<>();

    /** Shared Blood: a friend she has just healed is bonded to her for six seconds, as if by Blood Bond. */
    static void share(ServerPlayer claire, LivingEntity friend) {
        if (friend == claire || !com.jayptucker.heroesevolved.skills.SkillTreeService.has(claire, RegenSkills.SHARED_BLOOD)) return;
        if (!bonded(claire, friend)) return;
        SHARED.put(friend.getUUID(), new Shared(claire.getUUID(), claire.serverLevel().getGameTime() + 120));
    }

    /**
     * Blood Bond's follow-up, Pay It Back: she ends the bond and gives back what she took. Everyone still in it heals by the
     * wounds she drew onto herself (up to 20 between them), and she gains twice that in Regrowth. Free.
     */
    public static boolean payItBack(ServerPlayer claire) {
        Aura aura = HEALING_AURAS.remove(claire.getUUID());
        if (aura == null) return false;
        ServerLevel level = claire.serverLevel();
        List<LivingEntity> friends = level.getEntitiesOfClass(LivingEntity.class, claire.getBoundingBox().inflate(AURA_RADIUS),
                e -> e != claire && e.isAlive() && Targeting.reachSqr(e, claire) <= AURA_RADIUS * AURA_RADIUS && bonded(claire, e));
        float pool = Math.min(20, aura.taken + 2 * aura.powerLevel);
        if (!friends.isEmpty()) {
            float each = pool / friends.size();
            for (LivingEntity friend : friends) {
                friend.heal(each);
                AbilityEffects.send(level, Kind.BLOOD_THREAD, claire.position().add(0, 1.1, 0), friend.getBoundingBox().getCenter(), 1.0D);
            }
        }
        addRegrowth(claire, Math.round(aura.taken * 2));
        RegenSkills.show(level, com.jayptucker.heroesevolved.styles.Piece.REGEN_PAYBACK, claire.position(), claire.position(), AURA_RADIUS, claire);
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(claire, com.jayptucker.heroesevolved.ability.ArmPose.REGEN_PAYBACK, 14);
        level.playSound(null, claire.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.4F, 1.3F);
        level.playSound(null, claire.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, 0.8F);
        return true;
    }

    /** Is this creature sheltered by someone's Blood Bond? Returns the Claire holding it, or null. */
    public static ServerPlayer bondHolder(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level) || sharing > 0) return null;
        for (UUID id : HEALING_AURAS.keySet()) {
            ServerPlayer claire = level.getServer().getPlayerList().getPlayer(id);
            if (claire == null || claire == entity || claire.level() != entity.level() || !claire.isAlive()) continue;
            if (entity.distanceToSqr(claire) <= AURA_RADIUS * AURA_RADIUS && bonded(claire, entity)) return claire;
        }
        // Shared Blood: bonded for a few seconds by a gift, wherever she is.
        Shared shared = SHARED.get(entity.getUUID());
        if (shared != null && level.getGameTime() < shared.until) {
            ServerPlayer claire = level.getServer().getPlayerList().getPlayer(shared.claire);
            if (claire != null && claire != entity && claire.level() == entity.level() && claire.isAlive()) return claire;
        }
        return null;
    }

    /** A friend: no monster or undead, and a player only if Claire is not fighting them (PvP off, or on her team). */
    static boolean bonded(ServerPlayer claire, LivingEntity entity) {
        if (entity == claire || entity instanceof net.minecraft.world.entity.monster.Enemy || entity.isInvertedHealAndHarm()) return false;
        return !(entity instanceof ServerPlayer other) || claire.isAlliedTo(other)
                || !com.jayptucker.heroesevolved.expansion.ExpansionSkills.hostile(claire, other);
    }

    /** Takes {@code share} of a bonded friend's wound onto Claire. */
    public static void takeShare(ServerPlayer claire, LivingEntity friend, float share) {
        sharing++;
        try {
            claire.hurt(claire.damageSources().magic(), share);
        } finally {
            sharing--;
        }
        Aura aura = HEALING_AURAS.get(claire.getUUID());
        if (aura != null) aura.taken += share;
        scar(claire, share);
        MasteryService.awardRescue(claire, Math.min(4, Math.round(share)));
        AbilityEffects.send(claire.serverLevel(), Kind.REGEN_BOND, friend.getBoundingBox().getCenter(),
                claire.position().add(0, 1.1, 0), 1.0D);
    }

    // ------------------------------------------------------------------
    // Second Life
    // ------------------------------------------------------------------

    /** The friend Second Life would reach: in sight within twelve blocks, friendly, alive. */
    public static LivingEntity findSecondLifeTarget(ServerPlayer player) {
        return Targeting.livingEntityInSight(player, 6.0D, target -> bonded(player, target));
    }

    /**
     * Second Life: Claire's blood brought Nathan back. Inject it into a friend: they heal to full, and for
     * a minute the next killing blow leaves them standing. Costs 50 Regrowth and 6 of her own health.
     */
    public static boolean secondLife(ServerPlayer player) {
        LivingEntity target = findSecondLifeTarget(player);
        if (target == null) return false;
        if (regrowth(player) < SECOND_LIFE_COST) {
            player.displayClientMessage(Component.literal("You need " + SECOND_LIFE_COST + " Regrowth to give a second life (you have "
                    + regrowth(player) + "). Take a few hits first.").withStyle(ChatFormatting.RED), true);
            return false;
        }
        spendRegrowth(player, SECOND_LIFE_COST);
        target.heal(target.getMaxHealth());
        purgeToxins(target);
        SECOND_LIFE.put(target.getUUID(), player.serverLevel().getGameTime() + SECOND_LIFE_TICKS);
        player.setHealth(Math.max(1.0F, player.getHealth() - 6.0F));
        share(player, target);
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(player, com.jayptucker.heroesevolved.ability.ArmPose.REGEN_INJECT, 14);
        ServerLevel level = player.serverLevel();
        AbilityEffects.send(level, Kind.BLOOD_THREAD, player.position().add(0, 1.1, 0), target.getBoundingBox().getCenter(), 1.4D);
        AbilityEffects.send(level, Kind.REGEN_SECOND_LIFE, target.position(), target.position().add(0, 1, 0), target.getBbHeight());
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.4F, 1.2F);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS, 0.6F, 1.8F);
        if (target instanceof ServerPlayer friend) friend.displayClientMessage(Component.literal(
                player.getName().getString() + "'s blood is in your veins. Death will not take you this minute.")
                .withStyle(ChatFormatting.DARK_RED), false);
        player.displayClientMessage(Component.literal("Your blood will keep them alive.").withStyle(ChatFormatting.RED), true);
        MasteryService.markPowerUse(player, ModAbilities.REGENERATION_ID);
        MasteryService.awardRescue(player, 20);
        return true;
    }

    /** Scar Tissue: a wound she takes for someone else feeds twice the Regrowth (the second half added here). */
    public static void scar(ServerPlayer claire, float taken) {
        if (taken > 0 && com.jayptucker.heroesevolved.skills.SkillTreeService.has(claire, RegenSkills.SCAR_TISSUE))
            addRegrowth(claire, Math.max(1, Math.round(taken * 2)));
    }

    public static boolean hasSecondLife(LivingEntity entity) {
        Long until = SECOND_LIFE.get(entity.getUUID());
        return until != null && entity.level().getGameTime() < until;
    }

    /** A creature with Claire's blood in it would die: it gasps back instead, once. */
    public static boolean trySecondLife(LivingEntity entity, DamageSource source) {
        if (!hasSecondLife(entity) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypes.GENERIC_KILL)) return false;
        SECOND_LIFE.remove(entity.getUUID());
        entity.setHealth(4.0F);
        entity.clearFire();
        entity.invulnerableTime = 40;
        entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 5, 2));
        if (entity.level() instanceof ServerLevel level) {
            AbilityEffects.send(level, Kind.REGEN_REVIVE, entity.position(), entity.position().add(0, 1, 0), entity.getBbHeight());
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5F, 1.0F);
        }
        if (entity instanceof ServerPlayer friend) friend.sendSystemMessage(Component.literal("You gasp back to life. Her blood held.")
                .withStyle(ChatFormatting.DARK_RED));
        return true;
    }

    /**
     * A regenerator bleeds visibly when hurt, and the wound starts closing
     * at once: a spray of blood, then a few drops drawn back in.
     */
    public static void bleed(ServerPlayer player, float damage) {
        ServerLevel level = player.serverLevel();
        int count = Math.min(30, 6 + (int) (damage * 3.0F));
        level.sendParticles(BLOOD, player.getX(), player.getY() + 1.0D,
                player.getZ(), count, 0.25D, 0.4D, 0.25D, 0.0D);
        level.sendParticles(BRIGHT_BLOOD, player.getX(), player.getY() + 1.1D,
                player.getZ(), count / 3, 0.15D, 0.2D, 0.15D, 0.0D);
    }

    public static void forget(ServerPlayer player) {
        RegenSkills.forget(player);
        INDESTRUCTIBLE_UNTIL.remove(player.getUUID());
        RECKLESS_UNTIL.remove(player.getUUID());
        HEALING_AURAS.remove(player.getUUID());
        REGROWTH.remove(player.getUUID());
        SENT.remove(player.getUUID());
    }

    public static void clear() {
        INDESTRUCTIBLE_UNTIL.clear(); RECKLESS_UNTIL.clear(); HEALING_AURAS.clear(); REGROWTH.clear(); SENT.clear(); SECOND_LIFE.clear(); SHARED.clear();
    }

    private static boolean purgeToxins(LivingEntity entity) {
        boolean purged = false;
        for (Holder<MobEffect> toxin : TOXINS) {
            purged |= entity.removeEffect(toxin);
        }
        return purged;
    }
}
