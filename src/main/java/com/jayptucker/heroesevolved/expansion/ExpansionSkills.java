package com.jayptucker.heroesevolved.expansion;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.service.*;
import com.jayptucker.heroesevolved.cryo.*;
import com.jayptucker.heroesevolved.effects.*;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.*;
import java.util.*;

/** Bounded, short-lived techniques. No persistent AI flags or unbounded terrain scans. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ExpansionSkills {
    private ExpansionSkills() {}
    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
    public static boolean hostile(ServerPlayer p, LivingEntity t) {
        // Your own pets are allied (Allies.side), so never foes; nor are armor stands.
        return com.jayptucker.heroesevolved.team.Allies.foe(p, t);
    }
    public static boolean friendly(ServerPlayer p, LivingEntity t) {
        return t == p || !(t instanceof Enemy) && (!(t instanceof ServerPlayer other) || p.isAlliedTo(other) || other.isShiftKeyDown());
    }
    public static List<LivingEntity> enemies(ServerPlayer p, Vec3 point, double radius) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(point, point).inflate(radius),
                t -> hostile(p, t) && Targeting.reachSqr(t, point) <= radius * radius && p.hasLineOfSight(t))
                .stream().sorted(Comparator.comparingDouble(t -> t.position().distanceToSqr(point))).limit(24).toList();
    }
    public static BlockPos aim(ServerPlayer p) {
        var hit = p.level().clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(24)),
                net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.ANY, p));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : BlockPos.containing(p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(8))).below();
    }
    public static boolean canUse(AbilityUseContext c, String mechanic) {
        if (c.player().isPassenger() || !PowerRules.canAct(c.player())) return false;
        // Signature abilities: one of each at a time.
        return switch (mechanic) {
            case "blindfold", "skipping_lens", "pressure_mine" -> com.jayptucker.heroesevolved.invisibility.InvisibilitySkills.canUse(c.player(), mechanic);
            case "saw_it_coming" -> com.jayptucker.heroesevolved.telepathy.SawItComing.canUse(c.player());
            case "supersonic" -> com.jayptucker.heroesevolved.sonic.Supersonic.canUse(c.player());
            case "counterpoint" -> com.jayptucker.heroesevolved.sonic.Counterpoint.canUse(c.player());
            case "blowback", "fuel_rod", "quarantine" -> com.jayptucker.heroesevolved.radiation.RadiationSkills.canUse(c.player(), mechanic);
            case "special_delivery", "delayed_reaction", "close_call" -> com.jayptucker.heroesevolved.speed.SpeedActives.canUse(c.player(), mechanic);
            case "absolute_zero" -> com.jayptucker.heroesevolved.cryo.AbsoluteZero.canUse(c.player());
            case "frost_wheel" -> com.jayptucker.heroesevolved.cryo.FrostWheel.canUse(c.player());
            case "floe_step" -> com.jayptucker.heroesevolved.cryo.FloeStep.canUse(c.player());
            case "permafrost" -> com.jayptucker.heroesevolved.cryo.Permafrost.canUse(c.player());
            case "last_one_standing" -> com.jayptucker.heroesevolved.regeneration.LastOneStanding.canUse(c.player());
            case "in_harms_way", "no_holding_back", "pass_it_on" -> com.jayptucker.heroesevolved.regeneration.RegenSkills.canTechnique(c.player(), mechanic);
            default -> true;
        };
    }
    /** Whether pressing this technique's key now ends it: a held one that is running (Perception). */
    public static boolean running(AbilityUseContext c, String mechanic) {
        return mechanic.equals("perception") && AdvancedTechniques.perceiving(c.player());
    }

    /** Ends a held technique (its key pressed again, or Shift and its key); false if nothing was running. */
    public static boolean end(AbilityUseContext c, String mechanic) {
        return mechanic.equals("perception") && AdvancedTechniques.stopPerception(c.player());
    }

    public static boolean activate(AbilityUseContext c, String mechanic) {
        switch (mechanic) {
            case "absolute_zero" -> { return com.jayptucker.heroesevolved.cryo.AbsoluteZero.activate(c.player(), c.abilityLevel()); }
            case "last_one_standing" -> { return com.jayptucker.heroesevolved.regeneration.LastOneStanding.activate(c.player(), c.abilityLevel()); }
            case "rime_loom", "stillheart", "brittle_constellation", "frost_wheel", "floe_step", "permafrost" -> { return CryoTechniqueService.activate(c, mechanic); }
            case "smoke_and_mirrors", "pickpocket", "cloak_field", "blindfold", "skipping_lens", "pressure_mine" -> { return com.jayptucker.heroesevolved.invisibility.InvisibilitySkills.technique(c, mechanic); }
            case "sense_powers", "overcharge", "absorb_pain" -> { return com.jayptucker.heroesevolved.mimicry.MimicryService.technique(c, mechanic); }
            case "persuasion", "memory_walk", "hive_link", "own_worst_enemy", "saw_it_coming", "daydream" -> {
                return com.jayptucker.heroesevolved.telepathy.TelepathySkills.technique(c, mechanic);
            }
            default -> { return AdvancedTechniques.activate(c, mechanic); }
        }
    }
    public static boolean has(ServerPlayer p, String id) { return SkillTreeService.has(p, id); }
    public static boolean preserved(Entity entity) { return CryoTechniqueService.preserved(entity); }
    public static int activeFields() { return CryoTechniqueService.activeFields(); }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void damage(LivingIncomingDamageEvent e) {
        if (e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        CryoTechniqueService.damage(e);
    }
    @SubscribeEvent public static void pause(EntityTickEvent.Pre e) {
        if (e.getEntity() instanceof Mob && preserved(e.getEntity())) e.setCanceled(true);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e) { tick(e.getServer()); }
    public static void tick(MinecraftServer server) {
        CryoTechniqueService.tick(server);
    }
    public static void forget(ServerPlayer p) {
        CryoTechniqueService.forget(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { if (e.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent e) { CryoTechniqueService.clear(); }
    private static void message(ServerPlayer p, String text) { p.displayClientMessage(net.minecraft.network.chat.Component.literal(text), true); }
}
