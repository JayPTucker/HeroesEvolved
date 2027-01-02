package com.jayptucker.heroesevolved.trailer;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.SealGeometry;
import com.jayptucker.heroesevolved.endgame.TrailerEnd;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.intro.PowerIntroHistory;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.story.sylar.SylarGeometry;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Supplier;

/**
 * The story's shots that are left, each in its own place: the hilltop for an awakening and for Freeze, and the End. (The rest were of
 * Volume One's places, and went with them.) Each is staged as the preview of that place stages it (named on each class), at normal speed, and
 * left cleanly after its cut. Their cameras are fixed moves ({@link #dolly}) with no ground lift.
 */
final class StoryShots {
    private StoryShots() {}

    static List<Shot> all() {
        return List.of(new Awakening(), new StillWorld(), new Unmaking(), new Inheritance());
    }

    /** A move between two camera spots, each looking at its own point. */
    static FilmCamera.Move dolly(int ticks, Vec3 from, Vec3 fromLook, Vec3 to, Vec3 toLook, double fov0, double fov1) {
        return FilmCamera.Move.of(ticks, FilmCamera.Ease.BOTH,
                new FilmCamera.Key(0, from, fromLook, fov0, 0), new FilmCamera.Key(1, to, toLook, fov1, 0));
    }

    /** A story shot: its own place, a fixed camera (no follow, so no ground lift), the overworld clock untouched. */
    abstract static class Place extends Shot {
        /** Camera spots and the like, worked out on the server while staging and read by the client at the roll. */
        volatile Vec3 a = Vec3.ZERO, b = Vec3.ZERO, c = Vec3.ZERO, d = Vec3.ZERO;

        Place(String name, int length, long time) { super(name, length, time); }

        @Override Supplier<Vec3> follow(Minecraft mc) { return null; }

        @Override int settle() { return 60; }

        @Override void cast(ServerPlayer p) {}

        /** The screen tints a story place lays over the view never reach the film. */
        @Override void watch(Minecraft mc, int tick) { com.jayptucker.heroesevolved.network.ClientScreenTintState.clear(); }
    }

    static void move(ServerPlayer p, ServerLevel level, Vec3 at, float yaw, float pitch) {
        p.teleportTo(level, at.x, at.y, at.z, yaw, pitch);
        p.setDeltaMovement(Vec3.ZERO);
    }

    // ================================================================== Shot 9: an awakening (AwakeningPreview)

    /**
     * 9. A creeper hissing beside you and a dormant power tearing out to stop it: Cryokinesis freezes it and runs its fuse
     * back. Close on the face, then pulling back as it wakes; slow motion from the moment it does.
     */
    static final class Awakening extends Shot {
        private volatile int awokeAt = -1;

        Awakening() { super("09-awakening", 150, Shots.SUNSET); }

        @Override void cast(ServerPlayer p) {
            awokeAt = -1;
            PowerIntroService.forget(p);
            AwakeningService.forget(p);
            PlayerAbilityService.removeAssignedAbility(p);
            p.setData(ModDataAttachments.POWER_INTRO_HISTORY, PowerIntroHistory.empty());
            PlayerAbilityService.assignDormantAbility(p, ModAbilities.CRYOKINESIS_ID);
            // The Odessa vision isn't this shot: marked as seen, as the awakening preview does.
            p.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
            // A blast counts as a danger only if, worked out the vanilla way, it would take them: no Resistance, a
            // hurt fighter, Normal difficulty as the awakening preview has, and the creeper close.
            p.removeAllEffects();
            p.setHealth(8);
            p.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            Creeper creeper = (Creeper) Stage.puppet(p, EntityType.CREEPER, .4, 2.4);
            creeper.goalSelector.removeAllGoals(g -> true);
            creeper.setTarget(p);
            creeper.ignite();
            Stage.aim(p, creeper.getEyePosition());
        }

        @Override FilmCamera.Move camera() {
            return dolly(length, Stage.at(1.3, 1.75, 2.1), Stage.at(0, 1.6, 0), Stage.at(5.5, 3.2, 7.5), Stage.at(0, 1.1, 2.2), 40, 56);
        }

        @Override double followRate() { return .1; }

        @Override double speed(double tick) { return awokeAt < 0 ? 1 : slow(tick, awokeAt - 1, awokeAt + 30, .4); }

        @Override void act(ServerPlayer p, int tick) {
            if (awokeAt < 0 && !AwakeningService.hasDormantPower(p)) {
                awokeAt = tick;
                Stage.mark("awaken");
            }
        }

        @Override void leave(ServerPlayer p) {
            PowerIntroService.forget(p);
            AwakeningService.forget(p);
            p.getServer().setDifficulty(net.minecraft.world.Difficulty.EASY, true);
        }
    }

    // ================================================================== Act III and the drop, on the hilltop (WitherPreview, TemporalInteractionPreview)

    /**
     * 39 and 40. Freeze: a volley stopped in the air round the fighter (arrows, fireballs, a skull, a trident, a
     * firework, rounds), the camera gliding through it; then time starts again and everything lands at once.
     */
    static final class StillWorld extends Shot {
        static final int STOP = 8, GO = 104;

        StillWorld() { super("39-still-world", 128, Shots.DUSK); }

        @Override void cast(ServerPlayer p) {
            TrailerPreview.grant(p, ModAbilities.TIME_MANIPULATION_ID, null, 10);
            PlayerEnergyService.setUnlimitedEnergy(p, true);
            Stage.puppet(p, EntityType.PILLAGER, 4, 9);
            Stage.puppet(p, EntityType.PILLAGER, -5, 8);
            Stage.puppet(p, EntityType.VINDICATOR, 0, 12);
        }

        @Override FilmCamera.Move camera() {
            Vec3 feet = Stage.feet();
            return FilmCamera.Move.orbit(length, FilmCamera.Ease.BOTH, feet, feet.add(-1.2, 1.5, 0), 20, 150,
                    5.6, 4.4, 1.8 + Stage.lift, 1.5 + Stage.lift, 52, 46, 0);
        }

        @Override double speed(double tick) { return slow(tick, GO - 2, GO + 14, .45); }

        @Override void act(ServerPlayer p, int tick) {
            if (tick == STOP) {
                TimeStopService.start(p, 5);
                volley(p);
                Stage.mark("stop");
            }
            if (tick == GO) {
                TimeStopService.stop(p);
                Stage.mark("resume");
            }
        }

        /** Shots on their way in from every side, spawned inside stopped time so they hang where they are. */
        private static void volley(ServerPlayer p) {
            ServerLevel level = p.serverLevel();
            Entity owner = Stage.ACTORS.isEmpty() ? p : Stage.ACTORS.getFirst();
            Vec3 chest = p.position().add(0, 1.3, 0);
            fly(level, EntityType.ARROW.create(level), owner, Stage.at(3.2, 1.6, 6.5), chest, 2.2);
            fly(level, EntityType.ARROW.create(level), owner, Stage.at(-3.8, 1.5, 6), chest, 2.2);
            fly(level, EntityType.ARROW.create(level), owner, Stage.at(.4, 1.8, 8.5), chest, 2.2);
            fly(level, EntityType.SMALL_FIREBALL.create(level), owner, Stage.at(1.5, 2.2, 4.5), chest, .6);
            fly(level, EntityType.SMALL_FIREBALL.create(level), owner, Stage.at(-2, 2.6, 5.5), chest, .6);
            fly(level, EntityType.WITHER_SKULL.create(level), owner, Stage.at(-.8, 2.4, 3.5), chest, .5);
            fly(level, EntityType.TRIDENT.create(level), owner, Stage.at(2.4, 1.9, 3), chest, 2.0);
            fly(level, new FireworkRocketEntity(level, 0, 0, 0, new ItemStack(Items.FIREWORK_ROCKET)), owner, Stage.at(.8, 3.2, 6), chest, .8);
            fly(level, EntityType.ARROW.create(level), owner, Stage.at(-1.6, 1.7, 3.2), chest, 2.2);
            fly(level, EntityType.SPECTRAL_ARROW.create(level), owner, Stage.at(1.1, 1.5, 2.4), chest, 2.2);
            // No TaCZ rounds: a bullet made without a gun has no start point, and its damage sum crashes the server
            // (EntityKineticBullet.getDamage) the moment it hits someone after time starts again.
        }

        private static void fly(ServerLevel level, Entity shot, Entity owner, Vec3 from, Vec3 to, double speed) {
            if (shot == null) return;
            if (shot instanceof Projectile projectile) projectile.setOwner(owner);
            shot.setPos(from);
            shot.setDeltaMovement(to.subtract(from).normalize().scale(speed));
            level.addFreshEntity(shot);
        }

        @Override void leave(ServerPlayer p) {
            TimeStopService.stop(p);
            PlayerEnergyService.setUnlimitedEnergy(p, false);
            Stage.clear(p);
        }
    }

    // ================================================================== Finale: the End (EndgamePreview, through endgame/TrailerEnd)

    /** 41. The Living Seal's Unmaking over the island, seen wide from high on its side. */
    static final class Unmaking extends Place {
        Unmaking() { super("41-unmaking", 120, 6000); }

        @Override void stage(ServerPlayer p) { TrailerEnd.stage(p); }

        @Override boolean ready(ServerPlayer p) { return TrailerEnd.ready(p); }

        @Override int settle() { return 120; }

        @Override void cast(ServerPlayer p) {
            TrailerEnd.finale();
            TrailerEnd.land(p);
            Vec3 chest = TrailerEnd.chest();
            a = chest.add(26, 14, 26);
            b = chest.add(17, 8, 17);
            c = chest;
        }

        @Override FilmCamera.Move camera() { return dolly(length, a, c, b, c.add(0, 4, 0), 58, 52); }

        @Override void act(ServerPlayer p, int tick) {
            if (tick == 6) { TrailerEnd.move(SealGeometry.Move.UNMAKING); Stage.mark("unmaking"); }
            if (tick == 6 + SealGeometry.Move.UNMAKING.windup) Stage.mark("impact");
        }
    }

    /** 42. The rupture: the Dragon's light drawn out of it into Sylar's brass, the Inheritance unfurling. */
    static final class Inheritance extends Place {
        Inheritance() { super("42-inheritance", 170, 6000); }

        @Override void stage(ServerPlayer p) { if (!TrailerEnd.ready(p)) TrailerEnd.stage(p); }

        @Override boolean ready(ServerPlayer p) { return TrailerEnd.ready(p); }

        @Override int settle() { return 120; }

        @Override void cast(ServerPlayer p) {
            // Framed on the Dragon where it is (a fixed point 25 blocks off left the light small and to one side).
            c = TrailerEnd.chest();
            a = c.add(14, 5, 14);
            b = c.add(9, 3, 9);
        }

        @Override FilmCamera.Move camera() { return dolly(length, a, c, b, c.add(0, 3, 0), 60, 52); }

        @Override void act(ServerPlayer p, int tick) {
            if (tick == 8) { TrailerEnd.inherit(); Stage.mark("inherit"); }
        }

        @Override void leave(ServerPlayer p) {
            TrailerEnd.leave(p);
            Stage.place(p, 0, 0);
        }
    }
}
