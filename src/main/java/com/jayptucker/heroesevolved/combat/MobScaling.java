package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Monsters that keep pace with the players they meet (Trello #229, December 2026): a hostile mob that spawns near
 * players with high Power Levels has more health and hits harder. The one rule, every number and the events that apply
 * them; the console's "Mob scaling" row and {@code /heroesevolved mobscaling} change its config
 * ({@link MobScalingSettings}).
 * <ul>
 *     <li><b>Whose level.</b> The average Power Level of the players within {@link #REACH} blocks of where it appears,
 *     counting a player without an awakened power as Level 0 (the card: a Level 10 and a Level 5 together meet
 *     something in between; a Level 10 with a friend who has no power meets far less than a Level 10 alone). With
 *     nobody that close, the nearest player within {@link #FAR_REACH} alone (a structure's mobs, made as the land
 *     generates). Creative and spectating players don't count.</li>
 *     <li><b>When.</b> Once, as the mob first joins the world, saved on it ({@link #TAG}): leaving and coming back,
 *     or a weaker friend walking up, changes nothing.</li>
 *     <li><b>What.</b> Health {@link #HEALTH_PER_LEVEL} and damage {@link #DAMAGE_PER_LEVEL} more per level, times the
 *     server's strength: twice the health and half again the damage at Level 20. A creeper's blast is not scaled
 *     (it is already deadly); a tougher creeper takes longer to bring down instead.</li>
 *     <li><b>Which.</b> Hostile mobs ({@link Enemy}) that came naturally, with the land, from a structure, a patrol, a
 *     spawner or trial spawner, as reinforcements or jockeys, or in a raid. Never a boss (the bosses' own party
 *     scaling, {@link BossScaling}), never one of this mod's own creatures (story actors, Company agents, civilians),
 *     never inside this mod's own dimensions (the new world and its Nether and End aside: those are worlds), never anything converted, bred, hatched or commanded, and never a type in
 *     {@code #heroesevolved:no_level_scaling}. A summon takes its summoner's scale ({@link #inherit}: an evoker's vexes,
 *     a gifted mob's followers), and the mod's own open-world fighters are sent through the same rule where they are
 *     made ({@link #keepPace}: the Company's operations, a caravan's ambush).</li>
 * </ul>
 * Kill Mastery reads the health a mob had before it was scaled ({@link #unscaledMaxHealth}), so tougher mobs never
 * speed up the slow climb to Level 20.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MobScaling {
    /** How far a player may be and still count: the distance past which a mob with no player near despawns. */
    public static final double REACH = 128;
    /** With nobody within {@link #REACH}, the nearest player this close counts alone. */
    public static final double FAR_REACH = 512;
    /** Health and damage added per Power Level at strength 1: twice the health and half again the damage at 20. */
    public static final float HEALTH_PER_LEVEL = .05F, DAMAGE_PER_LEVEL = .025F;
    /** The highest a server may set the strength: three times the health and twice the damage at Level 20. */
    public static final double MAX_STRENGTH = 2;
    /** Where the decision is saved on the mob: its level, health and damage multipliers. */
    public static final String TAG = HeroesEvolved.MOD_ID + "_level_scale";
    /** The health modifier's id (permanent, so it saves with the mob). */
    public static final ResourceLocation HEALTH = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "level_health");
    /** Marks a mob a spawner made that was left with no spawn reason ({@link #spawnType}). */
    public static final String FROM_SPAWNER = HeroesEvolved.MOD_ID + "_from_spawner";
    /** Types a pack leaves alone (another mod's boss that isn't in {@code c:bosses}, say). */
    public static final TagKey<EntityType<?>> UNSCALED = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "no_level_scaling"));

    /** What a mob was given when it appeared: the party's level and its health and damage multipliers. */
    public record Scale(float level, float health, float damage) {
        public static final Scale NONE = new Scale(0, 1, 1);
        public boolean scaled() { return health != 1 || damage != 1; }
    }

    private MobScaling() {}

    // ------------------------------------------------------------------
    // The numbers
    // ------------------------------------------------------------------

    public static boolean enabled() { return HeroesEvolvedConfig.COMMON.mobLevelScaling.get(); }
    public static double strength() { return Math.clamp(HeroesEvolvedConfig.COMMON.mobLevelScalingStrength.get(), 0, MAX_STRENGTH); }

    /** Health for a party at {@code level} on a server whose strength is {@code strength}. */
    public static float healthScale(float level, double strength) {
        return (float) (1 + HEALTH_PER_LEVEL * Math.clamp(level, 0, PowerLevels.EVOLVED) * Math.clamp(strength, 0, MAX_STRENGTH));
    }
    /** Damage the same way. */
    public static float damageScale(float level, double strength) {
        return (float) (1 + DAMAGE_PER_LEVEL * Math.clamp(level, 0, PowerLevels.EVOLVED) * Math.clamp(strength, 0, MAX_STRENGTH));
    }
    /** The scale a mob appearing for a party at {@code level} gets now: none while scaling is off. */
    public static Scale scaleFor(float level) {
        if (!enabled() || level <= 0) return new Scale(Math.max(0, level), 1, 1);
        double s = strength();
        return new Scale(level, healthScale(level, s), damageScale(level, s));
    }

    /** What one player counts for: their Power Level with an awakened power, 0 without. */
    public static int levelOf(ServerPlayer player) {
        return BossLocks.gifted(player) ? PlayerProgressionService.getPowerLevel(player) : 0;
    }

    /** The average of these players' levels ({@link #levelOf}); 0 for nobody. */
    public static float average(List<ServerPlayer> players) {
        if (players.isEmpty()) return 0;
        float sum = 0;
        for (ServerPlayer p : players) sum += levelOf(p);
        return sum / players.size();
    }

    /** The players a mob appearing at {@code at} is scaled for: everyone within {@link #REACH}, else the nearest within {@link #FAR_REACH}. */
    public static List<ServerPlayer> party(ServerLevel level, Vec3 at) {
        List<ServerPlayer> near = new ArrayList<>();
        ServerPlayer nearest = null;
        double best = FAR_REACH * FAR_REACH;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative() || !p.isAlive()) continue;
            double d = p.distanceToSqr(at);
            if (d <= REACH * REACH) near.add(p);
            if (d <= best) { best = d; nearest = p; }
        }
        if (near.isEmpty() && nearest != null) near.add(nearest);
        return near;
    }

    /** The level a mob appearing at {@code at} would be scaled to now. */
    public static float levelAt(ServerLevel level, Vec3 at) { return average(party(level, at)); }

    // ------------------------------------------------------------------
    // Asking about a mob
    // ------------------------------------------------------------------

    /** What this mob was given, or {@link Scale#NONE} if it never was. */
    public static Scale of(Entity entity) {
        if (entity == null || !entity.getPersistentData().contains(TAG)) return Scale.NONE;
        CompoundTag tag = entity.getPersistentData().getCompound(TAG);
        return new Scale(tag.getFloat("level"), Math.max(1, tag.getFloat("health")), Math.max(1, tag.getFloat("damage")));
    }

    /** Whether this mob has been decided (scaled or not). */
    public static boolean decided(Entity entity) { return entity != null && entity.getPersistentData().contains(TAG); }

    /** Its maximum health before scaling: what Mastery and the awakenings' kill line read. */
    public static float unscaledMaxHealth(LivingEntity entity) { return entity.getMaxHealth() / of(entity).health(); }

    /** The one question: does this kind of mob, appearing this way, keep pace with players? */
    public static boolean eligible(Mob mob) {
        if (!(mob instanceof Enemy) || com.jayptucker.heroesevolved.expansion.Signatures.boss(mob)) return false;
        if (mob.getType().is(UNSCALED)) return false;
        if (HeroesEvolved.MOD_ID.equals(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace())) return false;
        // Our own places (the Ossuary, the past) keep their numbers; the new world is a world, and its wild monsters keep up in it.
        if (HeroesEvolved.MOD_ID.equals(mob.level().dimension().location().getNamespace()) && !NewWorld.is(mob.level())) return false;
        MobSpawnType type = spawnType(mob);
        if (type == null) return false;
        return switch (type) {
            case NATURAL, CHUNK_GENERATION, STRUCTURE, PATROL, SPAWNER, TRIAL_SPAWNER, REINFORCEMENT, JOCKEY -> true;
            // A raid's raiders; the mod's own events (the blackout's things, the Company's) keep their own numbers.
            case EVENT -> mob instanceof Raider raider && raider.getCurrentRaid() != null;
            default -> false;
        };
    }

    /**
     * How it appeared. A spawner calls finalizeSpawn only for an entry that is just an id (vanilla's rule), so a modded
     * dungeon's spawner with any more data makes mobs with no spawn reason; NeoForge's event still says a spawner made
     * them ({@link #spawner}).
     */
    public static MobSpawnType spawnType(Mob mob) {
        if (mob.getSpawnType() != null) return mob.getSpawnType();
        return mob.getPersistentData().getBoolean(FROM_SPAWNER) ? MobSpawnType.SPAWNER : null;
    }

    @SubscribeEvent
    public static void spawner(FinalizeSpawnEvent event) {
        if (event.getSpawner() != null) event.getEntity().getPersistentData().putBoolean(FROM_SPAWNER, true);
    }

    // ------------------------------------------------------------------
    // Giving it
    // ------------------------------------------------------------------

    /** Scales {@code mob} for these players now and saves the decision; its health keeps its fraction. */
    public static Scale apply(Mob mob, List<ServerPlayer> players) {
        return apply(mob, scaleFor(average(players)));
    }

    /** Gives {@code mob} this scale and saves it; re-applying replaces the old one. */
    public static Scale apply(Mob mob, Scale scale) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("level", scale.level());
        tag.putFloat("health", scale.health());
        tag.putFloat("damage", scale.damage());
        mob.getPersistentData().put(TAG, tag);
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            float fraction = mob.getMaxHealth() > 0 ? mob.getHealth() / mob.getMaxHealth() : 1;
            if (scale.health() > 1)
                health.addOrReplacePermanentModifier(new AttributeModifier(HEALTH, scale.health() - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            else health.removeModifier(HEALTH);
            mob.setHealth(mob.getMaxHealth() * Math.clamp(fraction, 0, 1));
        }
        return scale;
    }

    /**
     * Scales a mob our code makes that {@link #eligible} leaves out by its kind or spawn reason, for the players near it
     * now: the Company's agents, a caravan's ambushers. Call it before the mob joins the world.
     */
    public static Scale keepPace(Mob mob) {
        return apply(mob, mob.level() instanceof ServerLevel level ? party(level, mob.position()) : List.of());
    }

    /** A summon fights at its summoner's scale; an unscaled (or no) summoner leaves it as its kind. */
    public static void inherit(Mob summon, Entity summoner) {
        if (decided(summoner)) apply(summon, of(summoner));
    }

    /** Takes a mob's scale away (admin, tests): back to its kind's own health and damage. */
    public static void clear(Mob mob) {
        mob.getPersistentData().remove(TAG);
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getModifier(HEALTH) != null) {
            float fraction = mob.getHealth() / mob.getMaxHealth();
            health.removeModifier(HEALTH);
            mob.setHealth(mob.getMaxHealth() * Math.clamp(fraction, 0, 1));
        }
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob) || decided(mob)) return;
        // A vanilla summon that knows its summoner (an evoker's vexes); our own summoners call inherit where they summon.
        if (mob.getSpawnType() == MobSpawnType.MOB_SUMMONED && mob instanceof TraceableEntity summon) inherit(mob, summon.getOwner());
        else if (eligible(mob)) apply(mob, party(level, mob.position()));
    }

    /** Its blows, arrows, fireballs and fangs land harder by its saved damage scale; blasts are left as they are. */
    @SubscribeEvent
    public static void hit(LivingIncomingDamageEvent event) {
        Entity by = event.getSource().getEntity();
        if (by == null || by == event.getEntity() || event.getSource().is(DamageTypeTags.IS_EXPLOSION)) return;
        float damage = of(by).damage();
        if (damage != 1) event.setAmount(event.getAmount() * damage);
    }

    /** One line for the console, commands and tests: what a mob appearing near {@code player} now would get. */
    public static String near(ServerPlayer player) {
        List<ServerPlayer> party = party(player.serverLevel(), player.position());
        Scale s = scaleFor(average(party));
        return "A monster appearing near " + player.getName().getString() + " now would face "
                + party.size() + " player(s) at an average Power Level of " + String.format(java.util.Locale.ROOT, "%.1f", s.level())
                + ": " + times(s.health()) + " health, " + times(s.damage()) + " damage" + (enabled() ? "." : " (scaling is off).");
    }

    public static String times(float scale) { return "x" + String.format(java.util.Locale.ROOT, "%.2f", scale); }
}
