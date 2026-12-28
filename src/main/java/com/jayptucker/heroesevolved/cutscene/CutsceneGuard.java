package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.endportal.Plunge;
import com.jayptucker.heroesevolved.flare.SolarFlare;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.story.bunker.BunkerService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.time.wayback.WayBack;
import com.jayptucker.heroesevolved.wither.ClaireCage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * No mob attacks anyone in a cutscene (the user, December 22, 2026): none takes them for a target, whoever was after them
 * loses them, and nothing a mob does lands on them, whichever mob and whatever mod it is from. {@link #watching} is the one
 * place that says who is in one; a new cutscene adds its line there. (What a scene protects its watchers from besides mobs
 * is its own business.)
 *
 * <p>An awakening isn't in it: {@code intro/PowerIntroService.shields} already keeps its owner and their ward from every
 * harm, and its release goes for whoever has them for a target, so they keep it.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class CutsceneGuard {
    /** How far off a mob that was after them is made to lose them (blocks), and how often it is looked for (ticks). */
    private static final int REACH = 64, EVERY = 5;

    private CutsceneGuard() {}

    /** Whether {@code p} is in a cutscene now: the console's showings, and each of the story's own. */
    public static boolean watching(ServerPlayer p) {
        return Cutscenes.showing(p) || ChapterTitles.watching(p) || com.jayptucker.heroesevolved.reborn.Girders.watching(p) || com.jayptucker.heroesevolved.reborn.Leaving.watching(p) || com.jayptucker.heroesevolved.reborn.TrackerScene.watching(p) || com.jayptucker.heroesevolved.reborn.ColdRoom.watching(p)
                || com.jayptucker.heroesevolved.reborn.DeepHall.watching(p) || com.jayptucker.heroesevolved.reborn.IronDoor.watching(p) || com.jayptucker.heroesevolved.reborn.Reunion.watching(p) || com.jayptucker.heroesevolved.reborn.Morning.watching(p) || com.jayptucker.heroesevolved.reborn.CountedIn.watching(p) || com.jayptucker.heroesevolved.reborn.NineFifteen.watching(p) || com.jayptucker.heroesevolved.reborn.ThirdMast.watching(p) || com.jayptucker.heroesevolved.reborn.LastNight.watching(p) || com.jayptucker.heroesevolved.reborn.Mending.watching(p) || com.jayptucker.heroesevolved.reborn.Supper.watching(p) || com.jayptucker.heroesevolved.reborn.NightCall.watching(p) || com.jayptucker.heroesevolved.nights.Felt.watching(p)
                || EndBattle.revealing(p) || LastCut.watching(p) || BlackHole.held(p) || BlackHole.drawing(p) || Plunge.watching(p)
                || SolarFlare.watching(p) || Landfall.falling(p)
                || WayBack.filming(p) || TimeIntroService.isVisiting(p)
                || PrologueService.isMember(p) || PrologueService.isWaiting(p) || BunkerService.inPod(p)
                || ClaireCage.telling(p);
    }

    private static boolean watching(Entity e) { return e instanceof ServerPlayer p && p.getServer() != null && watching(p); }

    /** Whether a mob is behind {@code source}: its own blow, what it shot, threw, breathed or blew up. */
    static boolean byMob(DamageSource source) {
        Entity by = source.getEntity(), with = source.getDirectEntity();
        if (by instanceof Player) return false;
        return by instanceof LivingEntity || with instanceof LivingEntity && !(with instanceof Player)
                || with instanceof Projectile shot && !(shot.getOwner() instanceof Player);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer && byMob(event.getSource()) && watching(event.getEntity())) event.setCanceled(true);
    }

    /** (Goals and brains both ask this.) */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hunt(LivingChangeTargetEvent event) {
        if (watching(event.getNewAboutToBeSetTarget())) event.setCanceled(true);
    }

    /** A creeper's blast doesn't throw them either. */
    @SubscribeEvent
    public static void thrown(ExplosionKnockbackEvent event) {
        if (event.getExplosion().getIndirectSourceEntity() instanceof Mob && watching(event.getAffectedEntity())) event.setKnockbackVelocity(Vec3.ZERO);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 0) return;
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) if (watching(p)) lose(p);
    }

    /** Whoever was after {@code p} when it began loses them. */
    static void lose(ServerPlayer p) {
        for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(REACH), m -> m.isAlive())) {
            if (mob.getTarget() == p) mob.setTarget(null);
            var brain = mob.getBrain();
            if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET) && brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == p)
                brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
    }
}
