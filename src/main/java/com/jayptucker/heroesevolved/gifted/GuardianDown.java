package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.regeneration.BodyService;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * A guardian with Regeneration can't die, the same as a player with it (Trello #291): a blow that would kill them puts
 * them down on their back instead, past hurting, and they get up again whole after a while (60 seconds for an uncommon
 * gift, 12 for a mythic one, Regeneration's own table). What still truly kills a Regeneration player kills them too:
 * the void and /kill, Sylar, and a body Drained of its blood. A renegade with the gift keeps its own rule (a mini-boss
 * gets up once, {@link GiftedMobs#died}). The wait is kept on the body, so it survives a restart.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class GuardianDown {
    static final String TAG = "HeroesGuardianDown";
    private static final List<Mob> DOWN = new ArrayList<>();

    private GuardianDown() {}

    /** Power Level the gift heals like: an uncommon gift as a Level 2 player, a mythic one as Level 5. */
    static int level(Rarity rarity) { return Math.min(5, rarity.ordinal() + 2); }

    /** The same things that still kill a Regeneration player. */
    static boolean trulyKills(Mob mob, DamageSource source) {
        // Claire heals from what kills Peter (Sylar's blows, a drained body): only the void and /kill end her.
        if (mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c
                && c.role() == com.jayptucker.heroesevolved.story.companion.CompanionEntity.Role.CLAIRE)
            return com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source) || source.is(DamageTypes.GENERIC_KILL);
        return com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source) || source.is(DamageTypes.GENERIC_KILL)
                || source.getEntity() instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity
                || mob.hasEffect(ModItems.DRAINED);
    }

    public static boolean down(Entity entity) { return entity.getPersistentData().contains(TAG); }

    /**
     * Whether a good gift heals from a killing blow: Regeneration's, and Peter's (story/companion/CompanionEntity), who
     * picked up Claire's ability as an empath whatever he is copying now.
     */
    static boolean heals(GiftedMob g) {
        return g.gift.power().equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.REGENERATION_ID)
                || g.mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity;
    }

    /** Ticks left on the ground (0 standing). */
    public static long left(Mob mob) {
        return down(mob) ? Math.max(0, mob.getPersistentData().getCompound(TAG).getLong("Until") - mob.level().getGameTime()) : 0;
    }

    /** A killing blow on a guardian with Regeneration: down instead of dead. False if this blow really kills them. */
    static boolean goDown(GiftedMob g, DamageSource source) {
        Mob mob = g.mob;
        if (g.evil() || !heals(g) || !(mob.level() instanceof ServerLevel level) || trulyKills(mob, source)) return false;
        mob.setHealth(1);
        if (down(mob)) return true;
        int ticks = BodyService.recoveryTicks(level(g.gift.rarity()));
        // Claire gets straight back up (story/companion).
        if (mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c) ticks = c.downTicks(ticks);
        CompoundTag tag = new CompoundTag();
        tag.putLong("Until", level.getGameTime() + ticks);
        tag.putBoolean("NoAi", com.jayptucker.heroesevolved.newpower.Lent.WILL.without(mob));
        tag.putBoolean("Invulnerable", mob.isInvulnerable());
        mob.getPersistentData().put(TAG, tag);
        mob.clearFire();
        mob.stopRiding();
        mob.getNavigation().stop();
        lie(mob);
        // Everything that was after them thinks they're dead and walks away.
        for (Mob hunter : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(48), m -> m.getTarget() == mob)) {
            hunter.setTarget(null);
            if (hunter.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) hunter.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
        level.playSound(null, mob.blockPosition(), SoundEvents.VILLAGER_DEATH, SoundSource.NEUTRAL, 1, .9F);
        for (ServerPlayer p : g.near(32))
            p.sendSystemMessage(Component.literal(g.gift.name() + " is down. Their body is already mending itself.").withStyle(ChatFormatting.DARK_RED));
        if (!DOWN.contains(mob)) DOWN.add(mob);
        return true;
    }

    /**
     * The killing blow is turned here, before the body dies: by the time the death event comes, a villager's death has
     * already let go of its bed and job site and told the village it was murdered, and cancelling that undoes none of it.
     * Lowest priority, to see the damage every other handler left. ({@link GiftedMobs#died} still catches a death that
     * came some other way.)
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void struck(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) return;
        if (event.getNewDamage() < mob.getHealth() + mob.getAbsorptionAmount()) return;
        GiftedMob g = GiftedMobs.of(mob);
        // No damage at all: goDown leaves them at 1 health, and the blow taking more would kill them after all.
        if (g != null && goDown(g, event.getSource())) event.setNewDamage(0);
    }

    /** On their back, still, past hurting. */
    private static void lie(Mob mob) {
        mob.setNoAi(true);
        mob.setInvulnerable(true);
        mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        if (mob.getPose() != Pose.SLEEPING) mob.setPose(Pose.SLEEPING);
    }

    static void standUp(Mob mob) {
        CompoundTag tag = mob.getPersistentData().getCompound(TAG);
        mob.getPersistentData().remove(TAG);
        mob.setNoAi(tag.getBoolean("NoAi"));
        mob.setInvulnerable(tag.getBoolean("Invulnerable"));
        mob.setPose(Pose.STANDING);
        mob.setHealth(Math.max(mob.getHealth(), mob.getMaxHealth() / 2));
        mob.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
        if (!(mob.level() instanceof ServerLevel level)) return;
        AbilityEffects.send(level, Kind.REGEN_SECOND_LIFE, mob.position(), mob.getEyePosition(), 1.2);
        level.playSound(null, mob.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, .6F, 1.1F);
        GiftedMob g = GiftedMobs.of(mob);
        if (g != null) for (ServerPlayer p : g.near(32))
            p.sendSystemMessage(Component.literal(g.gift.name() + " gets back up.").withStyle(ChatFormatting.GREEN));
        // Peter wakes at home, where he mended asleep in his bed; Claire carries on.
        if (mob instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c) c.gotUp();
    }

    /** Ends the wait now (the admin's revive, and tests). */
    public static boolean revive(Mob mob) {
        if (!down(mob)) return false;
        DOWN.remove(mob);
        standUp(mob);
        return true;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (DOWN.isEmpty() || event.getServer().getTickCount() % 5 != 0) return;
        for (Mob mob : List.copyOf(DOWN)) {
            if (mob.isRemoved() || !down(mob)) { DOWN.remove(mob); continue; }
            if (left(mob) <= 0) { DOWN.remove(mob); standUp(mob); }
            else lie(mob);
        }
    }

    /** A guardian who was down when their part of the world unloaded (or the server stopped) goes on waiting. */
    @SubscribeEvent
    public static void loaded(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob mob && down(mob) && !DOWN.contains(mob)) DOWN.add(mob);
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { DOWN.clear(); }
}
