package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.Meridian;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.redshift.FirstRun;
import com.jayptucker.heroesevolved.redshift.RedshiftSounds;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock.Condition;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.reborn.TowerGeometry.*;

/**
 * The end of Volume Two, Chapter One (docs/volume-two-chapter-one.md, "The ending", 3): the iron door at the top of Noonday's
 * tower that only shuts from the inside. They get Lily out of the glass, and that sets it off, as she tells them: the Endborn rigged it so.
 * They get her out of the room, she reads the dials, and without a word she runs back in, to the far end of it, and hits the button. Whoever has Redshift holds the light back to get to her, and the reactor's puts it
 * out, and all their hand shuts on is her scarf. They hammer on the door and shout to her, and Sunborn throws the whole sun at it, and
 * all that does is mark it. What she has to say, she says through the window in the shut door; and then
 * all of it goes up in there with her, and the room and the door hold it. One film for everybody, on {@link TowerGeometry}'s beats; {@link LastRun} begins it once they are all
 * at the top. Everyone in it is moved along a track of their own, and does what they do with a gesture on the same clock
 * ({@code reborn/RebornMotion}); the lens, the light and the blast are {@code client/reborn/DoorFilm} and
 * {@code client/effects/setpiece/TowerArt}.
 * <ul>
 *   <li><b>Who does what:</b> whoever has Redshift runs (or, without one, one of those with no other part); Aurora holds the
 *   blast back and Sunborn gives it the sun. With only those two there, Sunborn runs as well.</li>
 *   <li>Broken off before it has shut, none of it has happened: she is behind the glass again, and it waits for them. After
 *   that it has, whoever is left to see it.</li>
 *   <li>With the film switched off, or skipped by everyone, all of it has happened at once.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class IronDoor {
    private static @Nullable Scene scene;
    /** How long before the blow she draws her hand back for it ({@code story/actor/ActorMotion}). */
    private static final int PRESSES = 7;

    private IronDoor() {}

    /** One playing of it: the story's, or the console's showing to one player ({@code show}), which changes nothing. */
    private static final class Scene {
        final ServerLevel world;
        final Site site;
        final boolean show;
        final NoonTower.Brush brush;
        final StoryActorEntity lily;
        /** Everybody in it, by the part they play ({@link TowerGeometry#mark}). */
        final Map<Integer, ServerPlayer> parts;
        final ServerPlayer runner;
        final boolean alone, light;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        @Nullable Prop.Thing scarf;
        /** The lamps in the room under the reactor, nearest it first. */
        final List<BlockPos> lamps = NoonTower.lamps().keySet().stream().filter(c -> c.getY() > 26 && c.getY() < 32 && c.getX() > 16 && c.getX() < 24 && c.getZ() > 50 && c.getZ() < 58)
                .sorted(java.util.Comparator.comparingDouble(c -> Vec3.atCenterOf(c).distanceToSqr(HEART))).toList();
        int t = -1;
        boolean shut, gone;
        /** What their screens are told, by the level tick it began on. */
        @Nullable java.util.function.LongFunction<GirdersPayload> film;

        Scene(ServerLevel world, Site site, StoryActorEntity lily, Map<Integer, ServerPlayer> parts, boolean show) {
            this.world = world;
            this.site = site;
            this.lily = lily;
            this.parts = parts;
            this.show = show;
            runner = parts.getOrDefault(RUNS_IN, parts.get(BOTH));
            alone = !parts.containsKey(REST);
            light = show || NewPowers.wields(runner, NewPowers.REDSHIFT);
            brush = new NoonTower.Brush(world, site, show ? runner : null);
        }
        Vec3 at(Vec3 in) { return TowerGeometry.at(site, in); }
        Vec3 at(double x, double y, double z) { return site.point(x, y, z); }
        Vec3 mark(int part, float t) { return at(TowerGeometry.mark(part, alone, t)); }
        void sound(Vec3 in, SoundEvent sound, float volume, float pitch) {
            Vec3 at = at(in);
            if (show) runner.playNotifySound(sound, SoundSource.BLOCKS, Math.min(volume, 1), pitch);
            else world.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
        }
        void pose(int part, ArmPose pose, int until) { ServerPlayer p = parts.get(part); if (p != null && watching.containsKey(p.getUUID())) ArmPosePayload.show(p, pose, until - t); }
        boolean watched(ServerPlayer p) { return watching.containsKey(p.getUUID()); }
        /** It goes on from after {@code t}, on every screen and here. */
        void send(int t) {
            this.t = t;
            GirdersPayload now = film.apply(world.getGameTime() - t);
            for (ServerPlayer p : watching.values()) PacketDistributor.sendToPlayer(p, now);
        }
        /** Whoever turns to the door, starts after her, and drags the runner off it. */
        int other() { return !alone ? REST : LENDS; }
    }

    static boolean playing() { return scene != null; }
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    public static void skipped(ServerPlayer p) { if (scene != null) scene.watching.remove(p.getUUID()); }
    /** Ticks into the film, or -1 (tests, previews, the console). */
    public static int ticks() { return scene == null ? -1 : scene.t; }

    // ------------------------------------------------------------------
    // Who does what
    // ------------------------------------------------------------------

    private static @Nullable ServerPlayer having(List<ServerPlayer> from, ResourceLocation power) {
        for (ServerPlayer p : from) if (NewPowers.wields(p, power)) return p;
        return null;
    }
    /** Everybody's part in it. (Where an admin has let them through without somebody, whoever is left plays theirs.) */
    static Map<Integer, ServerPlayer> parts(List<ServerPlayer> all) {
        List<ServerPlayer> left = new ArrayList<>(all);
        Map<Integer, ServerPlayer> out = new LinkedHashMap<>();
        ServerPlayer aurora = having(left, NewPowers.AURORA), runs = having(left, NewPowers.REDSHIFT);
        left.remove(aurora);
        ServerPlayer sun = having(left, NewPowers.SUNBORN);
        left.remove(sun);
        if (runs == null || runs == aurora || runs == sun) runs = left.isEmpty() ? null : left.getFirst();
        left.remove(runs);
        if (runs == null) { runs = sun; sun = null; }
        if (runs == null) { runs = aurora; aurora = null; }
        // Two of them: the one who runs is the one who gives it the sun.
        out.put(sun == null && aurora != null ? BOTH : RUNS_IN, runs);
        if (aurora != null) out.put(SHIELDS, aurora);
        if (sun != null) out.put(LENDS, sun);
        for (int i = 0; i < left.size(); i++) out.put(REST + i, left.get(i));
        return out;
    }

    // ------------------------------------------------------------------
    // The film
    // ------------------------------------------------------------------

    /** Everyone is stood on the balcony, and it begins. */
    static void play(ServerLevel world, Site site, List<ServerPlayer> all, boolean show) {
        StoryActorEntity her = show ? StoryActorEntity.spawn(world, Role.LILY, TowerGeometry.at(site, TowerGeometry.lily(0)), NoonTower.yaw(site, 90), HeroesEvolved.MOD_ID + "_shown") : NoonTower.lily(world, site);
        if (her == null || all.isEmpty()) return;
        her.pose(Pose.SEALED);
        her.role(Role.LILY);
        Scene s = scene = new Scene(world, site, her, parts(all), show);
        // (Taken back to it in the second after it ended, NoonTower.keep hasn't put the room back yet, and leaves it alone from here on.)
        if (!show && RebornData.get(world.getServer()).flag(NoonTower.BURNT)) {
            s.brush.burnt(false);
            RebornData.get(world.getServer()).flag(NoonTower.BURNT, false);
        }
        s.brush.leaf(NoonTower.Leaf.OPEN);
        s.brush.button(false);
        s.brush.gauges(false);
        s.brush.pod(true, false, Condition.FROSTED);
        s.parts.forEach((part, p) -> {
            TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            Gathering.put(p, world, s.mark(part, 0), s.at(TowerGeometry.lily(0)).add(0, 1.2, 0));
            s.watching.put(p.getUUID(), p);
        });
        if (!show) for (EndbornEntity e : world.getEntitiesOfClass(EndbornEntity.class, NoonTower.box(site).inflate(6))) e.away();
        if (!Cutscenes.on(Cutscene.DOOR)) { played(s); return; }
        List<Integer> ids = new ArrayList<>();
        for (int part : new int[] {RUNS_IN, SHIELDS, LENDS}) { ServerPlayer p = s.parts.get(part); ids.add(part == RUNS_IN ? s.runner.getId() : p == null ? part == LENDS && s.parts.containsKey(BOTH) ? s.runner.getId() : -1 : p.getId()); }
        s.parts.forEach((part, p) -> { if (part >= REST && part < BOTH && ids.size() < 16) ids.add(p.getId()); });
        s.film = start -> GirdersPayload.door(start, site, her.getId(), ids, s.light);
        s.send(-1);
    }

    /** One tick of it. True once it has played out, or nobody is left watching. */
    private static boolean step(Scene s) {
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world);
        if (s.watching.isEmpty() || s.lily.isRemoved() && s.t < WHITE) return true;
        int t = ++s.t;
        for (ServerPlayer p : s.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        people(s, t);
        gestures(s, t);
        if (t <= WHITE) lily(s, t);
        things(s, t);
        return t >= DOOR_END;
    }

    private static void people(Scene s, int t) {
        s.parts.forEach((part, p) -> {
            if (!s.watched(p)) return;
            boolean runs = p == s.runner;
            if (runs && s.light) {
                // In at the doorway flat out, and at the very end of it only somebody running; and once more, with everything hanging.
                if (lit(s, t, GOES, DROWNS) || lit(s, t, FLIES, DIMS)) return;
            }
            Vec3 now = s.mark(part, t), next = s.mark(part, t + 1);
            boolean moves = now.distanceToSqr(next) > 1e-6;
            if (moves || p.position().distanceToSqr(now) > .01) PowerCombos.glide(p, now, next);
            else if (s.mark(part, t - 1).distanceToSqr(now) > 1e-6) PowerCombos.still(p);
        });
    }
    /** The runner's light falls behind them between {@code from} and {@code to}: true while that is what moves them. */
    private static boolean lit(Scene s, int t, int from, int to) {
        if (t == from - 1) FirstRun.ready(s.runner);
        if (t == from) {
            List<Vec3> way = new ArrayList<>();
            int part = s.parts.containsKey(BOTH) ? BOTH : RUNS_IN;
            for (int k = 0; k <= 24; k++) way.add(s.mark(part, from + (to - from) * k / 24F));
            FirstRun.begin(s.runner, way, to - from);
        }
        if (t == to) {
            FirstRun.stop(s.runner);
            s.sound(new Vec3(12, 34, 54.5), SoundEvents.BEACON_DEACTIVATE, .7F, 1.7F);
            if (to == DIMS) s.sound(new Vec3(12, 34, 54.5), RedshiftSounds.RESUME, 1.4F, .8F);
        }
        return t >= from && t < to;
    }

    /** What each of them does with their hands, on the same clock as where they are. */
    private static void gestures(Scene s, int t) {
        if (t == HANDS - 6) s.parts.forEach((part, p) -> { if (TowerGeometry.opens(part)) s.pose(part, ArmPose.RB_GLASS, FALLS - 6); });
        if (t == FALLS - 5) { s.pose(RUNS_IN, ArmPose.RS_CRADLE, RUNS + 2); s.pose(BOTH, ArmPose.RS_CRADLE, RUNS + 2); }
        if (t == NO_BUTTON + 8) s.pose(s.other(), ArmPose.RB_GLASS, DIALS - 8);
        // The runner throws their light out, as they would anywhere, and everything goes red. (Whoever has no such light only runs for it.)
        if (t == SLOW - 4 && s.light) { s.pose(RUNS_IN, ArmPose.RS_HOLD, FLIES); s.pose(BOTH, ArmPose.RS_HOLD, FLIES); }
        if (t == SLOW && s.light) {
            Vec3 at = s.runner.position();
            SetPiecePayload.send(s.world, Piece.RS_SLOW, at, at.add(s.at(WINDOW).subtract(at).multiply(1, 0, 1).normalize()), 1, s.runner);
        }
        if (t == FLIES && !s.light) { s.pose(RUNS_IN, ArmPose.RB_SLOW, DIMS); s.pose(BOTH, ArmPose.RB_SLOW, DIMS); }
        // Out for her, the last of the way; and what is in reach is her scarf. (Without the light, that hand has been out all along.)
        if (t == CATCHES - (int) RebornMotion.CAUGHT && s.light) { s.pose(RUNS_IN, ArmPose.RB_CATCH, DIMS); s.pose(BOTH, ArmPose.RB_CATCH, DIMS); }
        if (t == DIMS) { s.pose(RUNS_IN, ArmPose.RB_TOO_LATE, DRAGGED + RebornMotion.TORN_OFF); s.pose(BOTH, ArmPose.RB_TOO_LATE, SHIES); }
        // All the sun there is in them, at the door. (Whoever ran as well does it from where they get out of the way to.)
        if (t == GATHERS) s.pose(LENDS, ArmPose.SUN_GATHER, BLASTS);
        if (t == SHIES) s.pose(BOTH, ArmPose.SUN_GATHER, BLASTS);
        if (t == BLASTS) { s.pose(LENDS, ArmPose.SUN_BLAST_HOLD, FADES); s.pose(BOTH, ArmPose.SUN_BLAST_HOLD, FADES); }
        if (t == WINDOW_AT - 6) s.pose(BOTH, ArmPose.RB_GLASS, DRAGGED);
        if (t == DRAGGED - 4) s.pose(s.other(), ArmPose.RB_DRAG, DRAGGED + RebornMotion.TORN_OFF);
        if (t == CURTAINS - 4) s.pose(SHIELDS, ArmPose.RB_SHIELD, ALONE + 30);
        if (t == JOINED - 8) { s.pose(LENDS, ArmPose.RB_LEND, CLOSES + 12); s.pose(BOTH, ArmPose.RB_LEND, CLOSES + 12); }
        if (t == WHITE - 14) {
            s.pose(RUNS_IN, ArmPose.RB_COVER, ALONE - 6);
            s.parts.forEach((part, p) -> { if (part >= REST && part < BOTH) s.pose(part, ArmPose.RB_COVER, ALONE - 6); });
        }
        if (t == ALONE + 14) { s.pose(RUNS_IN, ArmPose.RB_SCARF, DOOR_END - 40); s.pose(BOTH, ArmPose.RB_SCARF, DOOR_END - 40); }
    }

    private static void lily(Scene s, int t) {
        if (t == WHITE) { if (!s.show) s.lily.discard(); else s.lily.setInvisible(true); return; }
        float yaw = NoonTower.yaw(s.site, lilyYaw(t));
        s.lily.hang(s.at(TowerGeometry.lily(t)), yaw, lilyDown(t));
        s.lily.setYHeadRot(NoonTower.yaw(s.site, lilyLooks(t)));
        Pose pose = t < SEES + 10 ? Pose.SEALED : t < FALLS ? Pose.HAND_ON_GLASS : t < CAUGHT - 4 ? Pose.STAGGER : t < RUNS ? Pose.CARRIED : t < OUT - 4 ? Pose.RUN : t < BACK_IN ? Pose.IDLE
                : t < SLAMS - PRESSES ? Pose.RUN : t < THROWS - 2 ? Pose.PRESS : t < SHAKES - 2 ? Pose.THROW : t < WINDOW_AT - 6 ? Pose.IDLE : Pose.AT_WINDOW;
        if (s.lily.pose() != pose) s.lily.pose(pose);
        // What her leaving has done, as soon as she has the breath for it.
        if (t == RIGGED) say(s, "They rigged this place to explode the second I left that pod!");
        if (t == HURRY) say(s, "We don't have much time. We have to go!");
        // And the rest of it, once the door is shut.
        if (t == SORRY) say(s, "I'm so sorry...");
        if (t == SAYS_1) say(s, "That won't stop at this room. That's everything you can see from here.");
        if (t == SAYS_2) say(s, "It told me what's coming, the tall one. It said nobody could stop it. And it only ever sounded frightened when it said your names.");
        if (t == SAYS_3) say(s, "So it has to be you. All of you. It doesn't have to be me.");
        if (t == TELLS) say(s, "Please make sure my dad makes it... I did this for him.");
        if (t == THROWS) { s.lily.role(Role.LILY_BARE); scarf(s); }
        if (s.scarf != null) {
            s.scarf.setPos(s.at(TowerGeometry.scarf(t)));
            s.scarf.setYRot(s.scarf.getYRot() + (t < SLOW ? 19 : .8F));
            if (t >= CATCHES) { s.scarf.discard(); s.scarf = null; s.sound(TowerGeometry.scarf(t), SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.2F, .8F); }
        }
    }
    private static void scarf(Scene s) {
        s.scarf = Prop.hang(s.world, s.at(TowerGeometry.scarf(THROWS)), new ItemStack(ModItems.LILY_SCARF.get()), .6F, NoonTower.yaw(s.site, 90));
        s.sound(TowerGeometry.lily(THROWS).add(0, 1, 0), SoundEvents.WOOL_STEP, 1.2F, .8F);
    }
    private static void say(Scene s, String line) { s.lily.say(line, false, s.watching.values(), null); }

    /** The room, the door, the noise, and what is left of it. */
    private static void things(Scene s, int t) {
        // (Behind the iron it is a long way off, and what she says is not.)
        // (Nothing in there is wrong until her glass is open.)
        if (t > OPENS && t < WHITE && (t - OPENS) % 62 == 5 && (t < SLOW - 30 || t > SHUT)) s.sound(HEART, ModSounds.NUCLEAR_SIREN.get(), t > SHUT && t < DRAGGED ? .3F : .55F, .8F);
        // (In the red it is the same siren, twice as slow.)
        if (t == SLOW + 5) s.sound(HEART, ModSounds.NUCLEAR_SIREN.get(), .6F, .5F);
        if (t == OPENS + 4) { s.sound(HEART, ModSounds.NUCLEAR_CHARGE.get(), 1, .7F); shake(s, .5F, 40); }
        if (t == NEEDLES) { s.brush.gauges(true); s.sound(new Vec3(20, 35, 59), SoundEvents.COPPER_BULB_BREAK, 1.4F, .6F); shake(s, .4F, 24); }
        if (t >= HANDS && t < CLEARS && t % 9 == 0) s.sound(new Vec3(18, 34, 54.5), SoundEvents.GLASS_HIT, .9F, .7F + .5F * (t - HANDS) / (CLEARS - HANDS));
        if (t == CLEARS) { s.brush.pod(true, false, Condition.SOUND); s.sound(new Vec3(18, 34, 54.5), SoundEvents.POWDER_SNOW_BREAK, 1.4F, .7F); }
        if (t == OPENS) {
            s.brush.pod(true, true, Condition.SOUND);
            s.sound(new Vec3(18, 34, 54.5), SoundEvents.IRON_DOOR_OPEN, 1, .6F);
            s.sound(new Vec3(18, 34, 54.5), SoundEvents.FIRE_EXTINGUISH, .6F, 1.4F);
            Vec3 at = s.at(18, 33.9, 54.5);
            if (!s.show) s.world.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 26, .4, .6, .4, .02);
        }
        if (t == NO_BUTTON + 14 || t == NO_BUTTON + 30) s.sound(new Vec3(13.5, 34, 53), SoundEvents.CHAIN_HIT, 1.2F, .6F);
        if (t == SLAMS) {
            s.brush.button(true);
            s.sound(PUSH, SoundEvents.IRON_TRAPDOOR_CLOSE, 1.8F, .7F);
            s.sound(PUSH, SoundEvents.STONE_BUTTON_CLICK_ON, 2, .5F);
        }
        // The bolts that hold it open let go, and then it goes.
        if (t == MOVES - 5) s.sound(new Vec3(14.5, 34, 51), SoundEvents.IRON_TRAPDOOR_OPEN, 2, .5F);
        if (t == MOVES) {
            s.brush.leaf(NoonTower.Leaf.NONE);
            s.sound(new Vec3(14.5, 34, 53), SoundEvents.PISTON_EXTEND, 2, .55F);
            s.sound(new Vec3(14.5, 34, 53), SoundEvents.IRON_DOOR_CLOSE, 2, .5F);
            shake(s, .5F, 10);
        }
        if (t == SLOW && s.light) s.sound(TowerGeometry.mark(RUNS_IN, s.alone, t), RedshiftSounds.SLOW, 1.5F, 1);
        if (t == SHUT) {
            s.shut = true;
            s.brush.leaf(NoonTower.Leaf.SHUT);
            s.sound(WINDOW, ModSounds.REBORN_DOOR.get(), 3, 1);
            shake(s, 1.4F, 20);
            if (!s.show) Reborn.credit(s.world.getServer(), Deed.REACH);
        }
        for (int blow : RebornMotion.HAMMERS) if (t == HITS + blow) { s.sound(WINDOW, SoundEvents.ANVIL_LAND, .5F, .5F); s.sound(WINDOW, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, .8F, .75F); }
        // They shout in to her, and the sun is thrown at it; and it is iron, and made to hold more than that. It is marked.
        if (t == PLEADS) Speech.say(s.runner, s.runner.getDisplayName(), 100, "Open the door! Please! Lily, you have to open the door!", true, s.watching.values());
        if (t == GATHERS) s.sound(new Vec3(11, 34, 54.4), SoundEvents.BEACON_ACTIVATE, 1.2F, 1.5F);
        if (t == BLASTS) {
            s.sound(MARK, SoundEvents.TRIDENT_THUNDER.value(), 1.8F, 1.3F);
            s.sound(MARK, ModSounds.REBORN_BEAM.get(), 1.8F, 1.35F);
            shake(s, 1.3F, FADES - BLASTS);
        }
        if (t == BLASTS + 2) { s.sound(MARK, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 1.3F); s.sound(MARK, ModSounds.REBORN_IRON.get(), 2, .9F); }
        if (t == BLASTS + 6) s.brush.leaf(NoonTower.Leaf.MARKED);
        if (t > BLASTS && t < FADES && t % 8 == 0) s.sound(MARK, SoundEvents.GENERIC_BURN, 1, .7F);
        if (t == FADES) { s.sound(new Vec3(11, 34, 54.4), SoundEvents.BEACON_DEACTIVATE, .9F, 1.2F); s.sound(MARK, SoundEvents.FIRE_EXTINGUISH, 1, .6F); }
        if (t == CURTAINS + 4) s.sound(FIELD, ModSounds.REBORN_HUM.get(), 1.6F, .8F);
        if (t == BLUE) s.sound(FIELD, ModSounds.REBORN_BEAM.get(), 1.4F, 1.1F);
        // It fills the room.
        if (t == FILLS) s.sound(HEART, ModSounds.NUCLEAR_CHARGE.get(), 1.8F, .9F);
        if (t == FILLS + 14) s.sound(new Vec3(20, 35, 59), SoundEvents.GLASS_BREAK, 1.4F, .6F);
        // It hits the door; and the door gives a little, and a little more, and holds.
        // (Remembered as it is done: a world that stops in the middle of this has its tower put back by NoonTower.keep.)
        if (t == STRIKES_IT) {
            s.gone = true;
            if (!s.show) RebornData.get(s.world.getServer()).flag(NoonTower.BURNT, true);
            s.brush.pod(false, false, Condition.SOUND);
            s.sound(HEART, ModSounds.NUCLEAR_BLAST.get(), 5, .8F);
            s.sound(WINDOW, ModSounds.REBORN_DOOR.get(), 3, .55F);
            shake(s, 3, 60);
            if (!s.show) flash(s);
        }
        for (int groan : GROANS) if (t == groan) { s.sound(WINDOW, ModSounds.REBORN_IRON.get(), 2.4F, .55F + .06F * (groan - STRIKES_IT) / 18F); shake(s, 1.4F, 10); }
        if (t == SET) s.brush.leaf(NoonTower.Leaf.BOWED);
        // The rest of the place: every lamp near it comes on at once, as bright as they go, and bursts; and the cracks run out of the room and down.
        if (t == QUAKES) shake(s, 1.9F, LEAKS - QUAKES);
        if (t >= QUAKES && t < LEAKS) cracks(s, t);
        if (t == LEAKS) shake(s, 1.2F, SPENT - LEAKS);
        if (t >= LEAKS && t < SPENT - 12 && t % 17 == 0) s.sound(WINDOW, SoundEvents.GENERIC_BURN, 1.2F, .5F);
        if (t == NEARLY - 6) s.sound(FIELD, SoundEvents.GLASS_BREAK, 1.2F, .5F);
        if (t == CLOSES) s.sound(FIELD, SoundEvents.BEACON_DEACTIVATE, 1, 1.3F);
        if (t == LAST_WORDS) Speech.say(s.runner, s.runner.getDisplayName(), 100, "Lily...", false, s.watching.values());
    }
    /** How far from the heart of it the cracks have got by {@code t}, in blocks. */
    private static double cracked(int t) { return 27 * TowerGeometry.smooth(t, QUAKES - 6, YARD + 22); }
    /** One tick of the cracks, and of the lamps that burst as they pass. */
    private static void cracks(Scene s, int t) {
        s.brush.burnt(true, cracked(t - 1), cracked(t));
        if (t == QUAKES) s.lamps.forEach(at -> s.brush.set(at, NoonTower.lamps().get(at)));
        for (int i = 0; i < s.lamps.size(); i++) {
            BlockPos at = s.lamps.get(i);
            Vec3 mid = Vec3.atCenterOf(at);
            int since = t - QUAKES - i * 4;
            if (since == 0) SetPiecePayload.sendSeeded(s.world, Piece.LAMP_BURSTS, s.at(mid), s.at(mid).add(0, 1, 0), 1, null, 0, i % 2);
            if (since != LastRun.FLARES) continue;
            s.brush.set(at, NoonTower.burst(NoonTower.lamps().get(at)));
            s.sound(mid, SoundEvents.GLASS_BREAK, 1, .7F + .05F * i);
        }
        if (t % 9 == 0) s.sound(new Vec3(20.5, 30, 54.5), SoundEvents.DEEPSLATE_BREAK, 2, .5F);
    }
    /** For whoever else is near enough to see it go. */
    private static void flash(Scene s) {
        Vec3 at = s.at(HEART);
        for (ServerPlayer p : s.world.players()) if (!s.watched(p)) s.world.sendParticles(p, ParticleTypes.FLASH, true, at.x, at.y, at.z, 3, 1, 1, 1, 0);
    }
    private static void shake(Scene s, float size, int ticks) {
        if (s.show) PacketDistributor.sendToPlayer(s.runner, new CameraShakePayload(size, ticks));
        else CameraShakePayload.sendAround(s.world, s.at(BALCONY), 60, size, ticks);
    }

    /** It has played, or been skipped by everyone, or is switched off: the door is shut, and bowed, and there is nothing alive behind it. */
    private static void played(Scene s) {
        scene = null;
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
        if (s.scarf != null) s.scarf.discard();
        FirstRun.stop(s.runner);
        for (ServerPlayer p : s.parts.values()) if (!p.hasDisconnected()) { PowerCombos.still(p); ArmPosePayload.clear(p); }
        if (s.show) {
            s.lily.discard();
            s.brush.real();
            return;
        }
        MinecraftServer server = s.world.getServer();
        // Everybody left before it shut: none of it has happened, and she is behind the glass.
        if (!s.shut && s.t >= 0 && s.t < SHUT && s.watching.isEmpty() && s.parts.values().stream().allMatch(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world)) {
            none(s);
            return;
        }
        s.lily.discard();
        s.brush.burnt(true);
        s.brush.leaf(NoonTower.Leaf.BOWED);
        RebornData.get(server).flag(NoonTower.BURNT, true);
        s.parts.forEach((part, p) -> { if (!p.hasDisconnected() && p.level() == s.world) Gathering.put(p, s.world, s.mark(part, DOOR_END), s.at(WINDOW)); });
        Reborn.credit(server, Deed.REACH);
        Reborn.go(server, Beat.AFTER);
        LastRun.over();
        Meridian.standDown(server);
        ServerPlayer holds = s.runner.hasDisconnected() ? s.parts.values().stream().filter(p -> !p.hasDisconnected()).findFirst().orElse(null) : s.runner;
        if (holds != null) scarf(holds); else RebornData.get(server).flag(SCARF, true);
        for (ServerPlayer p : s.parts.values()) if (!p.hasDisconnected()) p.sendSystemMessage(Component.translatable("reborn.heroesevolved.noonday.after", (holds == null ? p : holds).getDisplayName()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        NoonTower.tell(s.world, s.site);
        says = server.getTickCount() + BREATH;
    }
    /** How long after the title they are left alone with it, and the tick the day of the flare is said across their screens, or -1. */
    private static final int BREATH = 100;
    private static int says = -1;

    /** None of it has happened: the door stands open, and she is behind the glass. */
    private static void none(Scene s) {
        s.lily.discard();
        s.brush.leaf(NoonTower.Leaf.OPEN);
        s.brush.button(false);
        s.brush.gauges(false);
        s.brush.pod(true, false, Condition.FROSTED);
    }

    /** The flag of {@link RebornData}: nobody was left to hold her scarf when it was over. */
    static final String SCARF = "noonday:scarf";
    /** The first of them to come back has it. */
    private static void owed(MinecraftServer server) {
        RebornData d = RebornData.get(server);
        if (!d.flag(SCARF)) return;
        if (!Reborn.from(server, Beat.AFTER)) { d.flag(SCARF, false); return; }
        for (java.util.UUID id : Reborn.cast(server).keySet()) {
            ServerPlayer p = com.jayptucker.heroesevolved.worldwalking.Bearer.online(server, id);
            if (p == null || !p.isAlive() || p.isSpectator()) continue;
            d.flag(SCARF, false);
            scarf(p);
            p.sendSystemMessage(Component.translatable("reborn.heroesevolved.noonday.after", p.getDisplayName()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            return;
        }
    }

    /** Lily's scarf is in {@code p}'s things, in hand if there is nothing in it. */
    static void scarf(ServerPlayer p) {
        ItemStack scarf = new ItemStack(ModItems.LILY_SCARF.get());
        if (p.getMainHandItem().isEmpty()) p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, scarf);
        else if (!p.getInventory().add(scarf)) p.drop(scarf, false);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (says >= 0 && event.getServer().getTickCount() >= says) { says = -1; FlareWatch.announce(event.getServer()); }
        if (scene != null) { if (!scene.show && step(scene)) played(scene); }
        else if (event.getServer().getTickCount() % 20 == 17) owed(event.getServer());
    }

    // ------------------------------------------------------------------ the console

    static String skip(MinecraftServer server) {
        if (scene == null || scene.show) return "Nothing is playing at the iron door.";
        Scene s = scene;
        s.shut = true;
        played(s);
        return "It is over: the door is shut, and the reactor room is burnt out behind it.";
    }
    /**
     * The console: everything up to the shut door has happened, and the film goes on from all of them standing in front of it: her name,
     * the title, and the sky. (A film told of late plays every sound it is behind with at once; there is a cut to silence in it after
     * the last loud one, so none of that is heard.)
     */
    static String late(MinecraftServer server) {
        Scene s = scene;
        if (s == null || s.show) return "Nothing is playing at the iron door.";
        if (s.t >= TOGETHER) return LATE;
        s.shut = s.gone = true;
        RebornData.get(server).flag(NoonTower.BURNT, true);
        if (s.scarf != null) { s.scarf.discard(); s.scarf = null; }
        s.lily.discard();
        FirstRun.stop(s.runner);
        s.brush.button(true);
        s.brush.burnt(true);
        s.brush.leaf(NoonTower.Leaf.BOWED);
        for (ServerPlayer p : s.watching.values()) { PowerCombos.still(p); ArmPosePayload.clear(p); }
        s.parts.forEach((part, p) -> { if (s.watched(p)) Gathering.put(p, s.world, s.mark(part, TOGETHER), s.at(WINDOW)); });
        s.send(TOGETHER - 1);
        return LATE;
    }
    static final String LATE = "The door is shut, and they stand in front of it.";

    static void stop() {
        Scene s = scene;
        if (s == null || s.show) return;
        scene = null;
        s.watching.values().forEach(p -> PacketDistributor.sendToPlayer(p, GirdersPayload.STOP));
        if (s.scarf != null) s.scarf.discard();
        FirstRun.stop(s.runner);
        for (ServerPlayer p : s.parts.values()) if (!p.hasDisconnected()) { PowerCombos.still(p); ArmPosePayload.clear(p); }
        // (Gone up already, the tower is put back by NoonTower.keep, which knows it for burnt.)
        if (s.gone) s.lily.discard(); else none(s);
    }

    /** The film for one player: on nobody else's screen does the reactor go. */
    public static final class Showing implements Rehearsal {
        private @Nullable Scene s;
        @Override public @Nullable String refuses(ServerPlayer p) {
            Site site = Noonday.site(p.server);
            return site == null ? "there is no Noonday near a first town here" : scene != null || DeepHall.playing() || LastRun.running() ? "the story is up there now"
                    : RebornData.get(p.server).flag(NoonTower.BURNT) ? "the reactor room is burnt out: go back to an earlier beat first" : null;
        }
        @Override public BlockPos where(ServerPlayer p) { return BlockPos.containing(TowerGeometry.at(Noonday.site(p.server), BALCONY)); }
        @Override public void set(ServerPlayer p) {
            Site site = Noonday.site(p.server);
            if (site != null) Cutscenes.place(p, NewWorld.world(p.server), TowerGeometry.at(site, BALCONY), NoonTower.yaw(site, -90), 0);
        }
        @Override public boolean ready(ServerPlayer p) {
            Site site = Noonday.site(p.server);
            ServerLevel world = NewWorld.world(p.server);
            return site != null && NoonTower.loaded(world, site) && world.isPositionEntityTicking(site.cell(18, 33, 54)) && world.isPositionEntityTicking(BlockPos.containing(TowerGeometry.at(site, BALCONY)));
        }
        @Override public void begin(ServerPlayer p) {
            Site site = Noonday.site(p.server);
            if (site == null) return;
            play(NewWorld.world(p.server), site, List.of(p), true);
            s = scene;
        }
        @Override public boolean tick(ServerPlayer p, int t) { return s == null || scene != s || step(s); }
        @Override public void end(ServerPlayer p) {
            if (s != null && scene == s) played(s);
            s = null;
            PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
        }
    }

    /** Nothing at all hurts whoever is watching. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (scene != null && event.getEntity() instanceof ServerPlayer p && watching(p) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    /** The world is about to be saved for the last time: the door has shut, and all of it has happened, or none of it has. */
    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        if (scene == null || scene.show) return;
        if (scene.shut) played(scene); else stop();
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { scene = null; says = -1; }
}
