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
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.Meridian;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.redshift.FirstRun;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock.Condition;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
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
 * tower that only shuts from the inside. They get Lily out of the glass and out of the room, she reads the dials, and she goes
 * back in and shuts it. One film for everybody, on {@link TowerGeometry}'s beats; {@link LastRun} begins it once they are all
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
        int t = -1;
        boolean shut, gone;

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
        s.brush.leaf(NoonTower.Leaf.OPEN);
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
        GirdersPayload film = GirdersPayload.door(world.getGameTime() + 1, site, her.getId(), ids, s.light);
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, film);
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
                if (lit(s, t, GOES, DROWNS) || lit(s, t, MOVES + 5, DIMS)) return;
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
        }
        return t >= from && t < to;
    }

    /** What each of them does with their hands, on the same clock as where they are. */
    private static void gestures(Scene s, int t) {
        if (t == HANDS - 6) s.parts.forEach((part, p) -> s.pose(part, ArmPose.RB_GLASS, part == RUNS_IN || part == BOTH ? FALLS - 6 : OPENS + 4));
        if (t == FALLS - 5) { s.pose(RUNS_IN, ArmPose.RS_CRADLE, RUNS + 2); s.pose(BOTH, ArmPose.RS_CRADLE, RUNS + 2); }
        if (t == NO_WHEEL + 8) s.pose(s.other(), ArmPose.RB_GLASS, DIALS - 8);
        if (t == CATCHES - 9) { s.pose(RUNS_IN, ArmPose.RB_CATCH, LEANS + 6); s.pose(BOTH, ArmPose.RB_CATCH, LEANS + 6); }
        if (t == MOVES + 5 && !s.light) { s.pose(RUNS_IN, ArmPose.RB_SLOW, DIMS); s.pose(BOTH, ArmPose.RB_SLOW, DIMS); }
        if (t == DIMS) { s.pose(RUNS_IN, ArmPose.RB_TOO_LATE, DRAGGED + RebornMotion.TORN_OFF); s.pose(BOTH, ArmPose.RB_TOO_LATE, DRAGGED + RebornMotion.TORN_OFF); }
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
        s.lily.hang(s.at(TowerGeometry.lily(t)), yaw, t >= DIALS && t < BACK_IN ? 4 : 0);
        // She shakes her head at them, and all through it her face is to them and not to the wheel.
        float to = t >= LEANS - 6 && t < SHUT ? NoonTower.yaw(s.site, 92) : yaw;
        if (t >= SHAKES && t < SHAKES + 40) to += 24 * (float) Math.sin((t - SHAKES) * Math.PI / 10) * (1 - (t - SHAKES) / 46F);
        s.lily.setYHeadRot(to);
        Pose pose = t < SEES + 10 ? Pose.SEALED : t < FALLS ? Pose.HAND_ON_GLASS : t < CAUGHT - 4 ? Pose.STAGGER : t < RUNS ? Pose.CARRIED : t < OUT - 4 ? Pose.RUN : t < BACK_IN ? Pose.IDLE
                : t < BACK_IN + 18 ? Pose.RUN : t < SAYS_1 ? Pose.PLEAD : t < THROWS - 8 ? Pose.TALK : t < THROWS + 12 ? Pose.THROW : t < LEANS - 12 ? Pose.IDLE : t < SHUT + 22 ? Pose.BRACE
                : t < WINDOW_AT - 6 ? Pose.IDLE : Pose.AT_WINDOW;
        if (s.lily.pose() != pose) s.lily.pose(pose);
        if (t == SAYS_1) say(s, "That won't stop at this room. That's everything you can see from here.");
        if (t == SAYS_2) say(s, "It told me what's coming, the tall one. It said nobody could stop it. And it only ever sounded frightened when it said your names.");
        if (t == SAYS_3) say(s, "So it has to be you. All of you. It doesn't have to be me.");
        if (t == TELLS) say(s, "Tell Dad I went and looked.");
        if (t == THROWS + 2) { s.lily.role(Role.LILY_BARE); scarf(s); }
        if (s.scarf != null) {
            float u = Math.clamp((t - THROWS - 2) / (float) (CATCHES - THROWS - 2), 0, 1);
            Vec3 a = TowerGeometry.lily(t).add(-.4, 1.35, 0), b = TowerGeometry.mark(RUNS_IN, s.alone, t).add(.35, 1.55, .1);
            Vec3 now = s.at(a.lerp(b, u).add(0, 1.15 * Math.sin(u * Math.PI), 0));
            s.scarf.setPos(now);
            s.scarf.setYRot(s.scarf.getYRot() + 13);
            if (u >= 1) { s.scarf.discard(); s.scarf = null; s.sound(b, SoundEvents.ARMOR_EQUIP_LEATHER.value(), .9F, 1.2F); }
        }
    }
    private static void scarf(Scene s) {
        s.scarf = Prop.hang(s.world, s.at(TowerGeometry.lily(THROWS).add(-.4, 1.35, 0)), new ItemStack(ModItems.LILY_SCARF.get()), .7F, NoonTower.yaw(s.site, 90));
        s.sound(TowerGeometry.lily(THROWS).add(0, 1, 0), SoundEvents.WOOL_STEP, 1.2F, .8F);
    }
    private static void say(Scene s, String line) { s.lily.say(line, false, s.watching.values(), null); }

    /** The room, the door, the noise, and what is left of it. */
    private static void things(Scene s, int t) {
        if (t < WHITE && t % 62 == 4 && (t < SLOW - 30 || t > SHUT)) s.sound(HEART, ModSounds.NUCLEAR_SIREN.get(), .55F, .8F);
        if (t == GAUGES + 6) { s.brush.gauges(true); s.sound(new Vec3(20, 35, 59), SoundEvents.COPPER_BULB_BREAK, 1.4F, .6F); }
        if (t >= HANDS && t < CLEARS && t % 9 == 0) s.sound(new Vec3(18, 34, 54.5), SoundEvents.GLASS_HIT, .9F, .7F + .5F * (t - HANDS) / (CLEARS - HANDS));
        if (t == CLEARS) { s.brush.pod(true, false, Condition.SOUND); s.sound(new Vec3(18, 34, 54.5), SoundEvents.POWDER_SNOW_BREAK, 1.4F, .7F); }
        if (t == OPENS) {
            s.brush.pod(true, true, Condition.SOUND);
            s.sound(new Vec3(18, 34, 54.5), SoundEvents.IRON_DOOR_OPEN, 1, .6F);
            s.sound(new Vec3(18, 34, 54.5), SoundEvents.FIRE_EXTINGUISH, .6F, 1.4F);
            Vec3 at = s.at(18, 33.9, 54.5);
            if (!s.show) s.world.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 26, .4, .6, .4, .02);
        }
        if (t == NO_WHEEL + 14 || t == NO_WHEEL + 30) s.sound(new Vec3(13.5, 34, 53), SoundEvents.CHAIN_HIT, 1.2F, .6F);
        if (t == LEANS + 2) s.sound(new Vec3(14.5, 34, 53), SoundEvents.CHAIN_PLACE, 1.4F, .5F);
        if (t == MOVES) { s.brush.leaf(NoonTower.Leaf.NONE); s.sound(new Vec3(14.5, 34, 53), SoundEvents.PISTON_CONTRACT, 1.6F, .5F); }
        if (t == SHUT) {
            s.shut = true;
            s.brush.leaf(NoonTower.Leaf.SHUT);
            s.sound(WINDOW, ModSounds.REBORN_DOOR.get(), 3, 1);
            shake(s, 1.4F, 20);
            if (!s.show) Reborn.credit(s.world.getServer(), Deed.REACH);
        }
        for (int blow : RebornMotion.HAMMERS) if (t == HITS + blow) { s.sound(WINDOW, SoundEvents.ANVIL_LAND, .5F, .5F); s.sound(WINDOW, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, .8F, .75F); }
        if (t == CURTAINS + 4) s.sound(FIELD, ModSounds.REBORN_HUM.get(), 1.6F, .8F);
        if (t == BLUE) s.sound(FIELD, ModSounds.REBORN_BEAM.get(), 1.4F, 1.1F);
        // White, and no sound at all; and then all of it.
        // (Remembered as it is done: a world that stops in the middle of this has its tower put back by NoonTower.keep.)
        if (t == WHITE + 2) { s.gone = true; if (!s.show) RebornData.get(s.world.getServer()).flag(NoonTower.WRECKED, true); s.brush.wrecked(true); s.brush.leaf(NoonTower.Leaf.SHUT); }
        if (t == GONE) {
            s.sound(BLAST, ModSounds.NUCLEAR_BLAST.get(), 5, .9F);
            shake(s, 3, 90);
            if (!s.show) burst(s);
        }
        if (t == CLOSES) s.sound(FIELD, SoundEvents.BEACON_DEACTIVATE, 1, 1.3F);
        if (t == LAST_WORDS) Speech.say(s.runner, s.runner.getDisplayName(), 100, "Oh no... Lily...", false, s.watching.values());
    }
    /** For whoever else is near enough to see it go. */
    private static void burst(Scene s) {
        Vec3 at = s.at(BLAST);
        for (ServerPlayer p : s.world.players()) if (!s.watched(p)) s.world.sendParticles(p, ParticleTypes.EXPLOSION_EMITTER, true, at.x, at.y, at.z, 14, 4, 4, 4, 0);
    }
    private static void shake(Scene s, float size, int ticks) {
        if (s.show) PacketDistributor.sendToPlayer(s.runner, new CameraShakePayload(size, ticks));
        else CameraShakePayload.sendAround(s.world, s.at(BALCONY), 60, size, ticks);
    }

    /** It has played, or been skipped by everyone, or is switched off: the door is shut, and there is nothing behind it but sky. */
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
        if (!s.gone) { s.brush.wrecked(true); s.brush.leaf(NoonTower.Leaf.SHUT); }
        RebornData.get(server).flag(NoonTower.WRECKED, true);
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
        return "It is over: the door is shut, and the reactor room is gone.";
    }
    static void stop() {
        Scene s = scene;
        if (s == null || s.show) return;
        scene = null;
        s.watching.values().forEach(p -> PacketDistributor.sendToPlayer(p, GirdersPayload.STOP));
        if (s.scarf != null) s.scarf.discard();
        FirstRun.stop(s.runner);
        for (ServerPlayer p : s.parts.values()) if (!p.hasDisconnected()) { PowerCombos.still(p); ArmPosePayload.clear(p); }
        // (Gone already, the tower is put back by NoonTower.keep, which knows it for a wreck.)
        if (s.gone) s.lily.discard(); else none(s);
    }

    /** The film for one player: on nobody else's screen does the tower go. */
    public static final class Showing implements Rehearsal {
        private @Nullable Scene s;
        @Override public @Nullable String refuses(ServerPlayer p) {
            Site site = Noonday.site(p.server);
            return site == null ? "there is no Noonday near a first town here" : scene != null || DeepHall.playing() || LastRun.running() ? "the story is up there now"
                    : RebornData.get(p.server).flag(NoonTower.WRECKED) ? "the reactor room has gone: go back to an earlier beat first" : null;
        }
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
