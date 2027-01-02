package com.jayptucker.heroesevolved.flare;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.jayptucker.heroesevolved.hazard.BodyBurn;
import com.jayptucker.heroesevolved.hazard.HazardDamage;
import com.jayptucker.heroesevolved.hazard.Suits;
import com.jayptucker.heroesevolved.endgame.hole.DriftGeometry;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.network.EruptionPayload;
import com.jayptucker.heroesevolved.network.FlarePayload;
import com.jayptucker.heroesevolved.radio.RadioVoice;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;
import static com.jayptucker.heroesevolved.flare.FlareGeometry.*;

/**
 * The solar flare, the story's last event so far (docs/volume-one/way-back-plan.md, "The eruption and the countdown"). Sylar
 * stored every power he stole and the Eclipse light he fed the Dragon for years; when he dies for good at the end of
 * the Inheritance it all goes out of him at once, crosses space and strikes the sun, and the sun erupts: a film for
 * everyone online ({@link DriftGeometry}, {@link #erupt}). It hits Earth {@code flare.countdownDays} Minecraft days
 * later by the world's clock, counted only while someone is online (sleep brings it nearer), once a world.
 * <ul>
 *   <li><b>The storm</b> (from its start until it hits): a large countdown at the top of every screen, static breaking
 *   in on every carried radio from the first minutes, and auroras at night and brownouts round every player in the
 *   Overworld (machines, Create's rotation and redstone stop for a few seconds; nothing drained or broken) that build
 *   from faint and rare to their strongest. The sun's disc swells a little and rings, and the flare itself is seen
 *   coming, a front round the sun that grows over the sky ({@link FlareGeometry#front}).</li>
 *   <li><b>Its last day</b> ({@link FlareGeometry#CLOSE} on): its heat reaches the ground, faint, building to the hit
 *   ({@link FlareGeometry#heat}). Anyone standing under open sky by day overheats (a gauge; past its top they burn,
 *   {@link HazardDamage#SOLAR_FLARE}, and in its second half catch fire). Every mob in the open now and then catches
 *   fire, fire hurts more ({@link FlareGeometry#fireScale}), villagers head home, and the land begins to suffer
 *   ({@link FlareLand}: grass dies, snow melts, and now and then something in the open catches fire). Shade, a roof,
 *   night and the protective suits keep it off.</li>
 *   <li><b>It hits</b>, held at its peak until the story continues: the sun flares white and swells, the countdown
 *   reads that it has hit, the undead in the open burn by day, rain or not, and the land goes on getting worse for days
 *   ({@link FlareGeometry#swelter}): the ground parches, open water boils about a day on (water is no shelter then, and
 *   it scalds, {@link HazardDamage#BOILING_WATER}), and mobs lie down by day, worn out ({@link HeatFatigue}).</li>
 * </ul>
 * The new world has a flare of its own ({@link FlareWatch}), and the same storm, heat and land come with it: every rule here
 * asks {@link FlareSky#over} which flare, if any, is over the level it looks at.
 * <p>Never: a machine drained, a radio broken. The Nether, the End and the past are spared, and so are the bosses, the
 * story's actors and companions ({@link #spares}). The user, December 19, 2026: "There is no way around this just yet."
 * Music: none is made here; hooks for the user's own cues are marked {@code MUSIC HOOK}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SolarFlare {
    /** The flare's first lines come as that film ends (an older world, with no film: a second after loading). */
    public static final int ANNOUNCE_DELAY = DriftGeometry.LENGTH + 10;
    private static long announceAt = -1;
    private static boolean announceOld;
    /** When the film began for everyone online (the server's game time), or -1 while none plays. */
    private static long filmAt = -1;
    /** Who is watching it, and until when: nothing hurts them till then (except what ends anything outright). */
    private static final Map<UUID, Long> WATCHING = new HashMap<>();

    private static final class Body {
        ServerPlayer player;
        float heat, sent = -1;
        long nextHurt, nextBrownout = -1, nextStatic = -1;
        Body(ServerPlayer player) { this.player = player; }
    }
    private static final Map<UUID, Body> BODIES = new HashMap<>();

    private SolarFlare() {}

    // ------------------------------------------------------------------
    // Questions
    // ------------------------------------------------------------------

    public static boolean begun(@Nullable MinecraftServer server) { return server != null && FlareData.get(server).begun(); }
    public static boolean arrived(@Nullable MinecraftServer server) { return server != null && FlareData.get(server).arrived(); }
    public static Stage stage(MinecraftServer server) { return FlareGeometry.stage(FlareData.get(server).progress()); }
    /** How strong the sun's heat is now, 0 to 1 ({@link FlareGeometry#heat}); 0 with no flare. */
    public static float heat(@Nullable MinecraftServer server) {
        return server == null ? 0 : FlareGeometry.heat(FlareData.get(server).progress());
    }

    /**
     * Who the flare's heat leaves alone: the bosses and their lock targets (their fights are balanced without it), the
     * story's actors and the companions.
     */
    public static boolean spares(net.minecraft.world.entity.LivingEntity e) {
        return com.jayptucker.heroesevolved.story.companion.CompanionFight.boss(e)
                || e instanceof com.jayptucker.heroesevolved.story.actor.StoryActorEntity
                || e instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity
                // The Bureau's coats are made for it, and nothing of it comes through the dome (turning/NoonFight).
                || e instanceof com.jayptucker.heroesevolved.outpost.MeridianGuard
                || com.jayptucker.heroesevolved.turning.NoonFight.sheltered(e);
    }
    /** A player's heat gauge, 0 to 1 (past 1 they burn). */
    public static float heat(ServerPlayer p) { Body b = BODIES.get(p.getUUID()); return b == null ? 0 : b.heat; }

    // ------------------------------------------------------------------
    // The start
    // ------------------------------------------------------------------

    /**
     * Sylar is dead for good (endgame/EndBattle's victory): the flare begins, once a world. {@code old}: a world that won
     * its End before the flare existed, told so. False if this world already had its flare.
     */
    public static boolean begin(MinecraftServer server, boolean old) { return begin(server, old, List.of()); }

    /**
     * As {@link #begin(MinecraftServer, boolean)}, and the film also reaches {@code fighters} (the End's party, straight
     * after his last words), whether or not the player list holds them.
     */
    public static boolean begin(MinecraftServer server, boolean old, java.util.Collection<ServerPlayer> fighters) {
        FlareData data = FlareData.get(server);
        if (data.begun()) return false;
        long length = (long) COMMON.flareCountdownDays.get() * 24000L;
        data.begin(length, server.overworld().getDayTime());
        data.say(0);
        long now = server.overworld().getGameTime();
        announceAt = now + (old ? 20 : ANNOUNCE_DELAY);
        announceOld = old;
        // An older world gets no film: nobody was there to see him die.
        if (!old) erupt(server, fighters);
        HeroesEvolved.LOGGER.info("The solar flare has begun: it hits in {} ticks of the world's day, counted while someone is online", length);
        syncAll(server);
        return true;
    }

    // ------------------------------------------------------------------
    // The film
    // ------------------------------------------------------------------

    /** The sun struck, seen adrift in space, for everyone online, from its start. */
    public static void erupt(MinecraftServer server, java.util.Collection<ServerPlayer> fighters) {
        filmAt = server.overworld().getGameTime();
        Set<ServerPlayer> all = new LinkedHashSet<>(everyone(server));
        for (ServerPlayer p : fighters) if (!p.hasDisconnected() && !p.isRemoved()) all.add(p);
        for (ServerPlayer p : all) if (com.jayptucker.heroesevolved.cutscene.Cutscenes.on(com.jayptucker.heroesevolved.cutscene.Cutscene.SPACE)) watch(p, 0);
    }

    /** The console showing it to someone (cutscene/Cutscenes): the film alone, wherever they stand. */
    public static com.jayptucker.heroesevolved.cutscene.Rehearsal rehearsal() {
        return new com.jayptucker.heroesevolved.cutscene.Rehearsal() {
            @Override public void begin(ServerPlayer p) { watch(p, 0); }
            @Override public boolean tick(ServerPlayer p, int t) { return t >= DriftGeometry.LENGTH; }
            @Override public void end(ServerPlayer p) {
                if (WATCHING.remove(p.getUUID()) != null && !p.hasDisconnected()) PacketDistributor.sendToPlayer(p, new EruptionPayload(EruptionPayload.STOP));
            }
        };
    }

    /** The console's Replay the eruption: the film again, for {@code p} alone. */
    public static String replay(ServerPlayer p) {
        watch(p, 0);
        return "Playing the eruption for " + p.getGameProfile().getName() + " (" + DriftGeometry.LENGTH / 20 + " s).";
    }

    /** {@code p} sees the film from {@code into} ticks in, and nothing hurts them until it ends. */
    static void watch(ServerPlayer p, int into) {
        long now = p.serverLevel().getServer().overworld().getGameTime();
        WATCHING.put(p.getUUID(), now + DriftGeometry.LENGTH - into);
        com.jayptucker.heroesevolved.builds.BuildSky.send(p);
        PacketDistributor.sendToPlayer(p, new EruptionPayload(into));
    }

    /** Whether {@code p} is watching the film now (and so can't be hurt). */
    public static boolean watching(ServerPlayer p) {
        Long until = WATCHING.get(p.getUUID());
        return until != null && p.getServer() != null && p.getServer().overworld().getGameTime() < until;
    }

    /** Tests: the film for everyone began at {@code at} (the server's game time). */
    static void filmStartedAt(long at) { filmAt = at; }

    /** Ticks of the film played for everyone online so far, or -1 when none plays. */
    public static int filmPlayed(MinecraftServer server) {
        if (filmAt < 0) return -1;
        long played = server.overworld().getGameTime() - filmAt;
        return played >= DriftGeometry.LENGTH ? -1 : (int) played;
    }

    @SubscribeEvent
    public static void spared(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && watching(p)
                && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    private static void announce(MinecraftServer server) {
        announceAt = -1;
        // MUSIC HOOK (the user's own cue): the flare begins; the sun flares over everyone.
        for (ServerPlayer p : everyone(server)) {
            if (announceOld) say(p, "story.heroesevolved.flare.old", ChatFormatting.GRAY);
            for (int i = 0; i < 3; i++) say(p, "story.heroesevolved.flare.begin." + i, i == 0 ? ChatFormatting.GOLD : ChatFormatting.YELLOW);
            p.playNotifySound(SoundEvents.BEACON_POWER_SELECT, SoundSource.AMBIENT, 1, .5F);
            p.playNotifySound(SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, .7F, .6F);
            send(p, true);
        }
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel overworld = server.overworld();
        FlareData data = FlareData.get(server);
        // Its clock runs only while someone is on (the player list, or a test's own players).
        data.advance(overworld.getDayTime(), data.begun() && !everyone(server).isEmpty());
        long now = overworld.getGameTime();
        if (filmAt >= 0 && now - filmAt >= DriftGeometry.LENGTH) filmAt = -1;
        if (now % 200 == 0) WATCHING.values().removeIf(until -> until <= now);
        // No flare starts by itself in this world any more (2.0 part one): Sylar's explosion inside the black hole starts
        // the new world's, and that waits for 2.0. A world that won its End before gets the hole instead
        // (endgame/hole/BlackHole), and a countdown already running was cleared by the update. The console can still
        // start one, to test the flare's code for 2.0. The new world's own (FlareWatch) says its own lines.
        if (data.begun() && announceAt >= 0 && now >= announceAt) announce(server);
        if (now % 20 != 0) return;
        if (data.begun()) beats(server, data);
        for (ServerPlayer p : everyone(server)) {
            FlareSky sky = FlareSky.over(p.level());
            // No flare over them, and no heat left in them from one: nothing to do.
            if (!sky.any() && !BODIES.containsKey(p.getUUID())) continue;
            step(p, now, sky.progress(), sky.swelter());
            around(p, sky.progress(), sky.swelter());
        }
        BODIES.values().removeIf(b -> b.player.hasDisconnected() || b.player.isRemoved() && b.player.getRemovalReason() != null
                && b.player.getRemovalReason().shouldDestroy() && server.getPlayerList().getPlayer(b.player.getUUID()) == null
                || b.heat <= 0 && b.sent <= 0 && !FlareSky.over(b.player.level()).any());
        if (now % 100 == 0) syncAll(server);
    }

    /** The old world's flare says how near it is, in chat, as it passes each mark. */
    private static void beats(MinecraftServer server, FlareData data) {
        float progress = data.progress();
        for (int i = 1; i < BEATS.length; i++) if (progress >= BEATS[i] && !data.said(i)) {
            data.say(i);
            // MUSIC HOOK (the user's own cue): each mark of the countdown (beat 3 is the last warning).
            for (ServerPlayer p : everyone(server)) say(p, "story.heroesevolved.flare.beat." + i, i >= 3 ? ChatFormatting.GOLD : ChatFormatting.YELLOW);
            // Its heat reaching the ground: a second line, how to keep out of it.
            if (i == 4) for (ServerPlayer p : everyone(server)) say(p, "story.heroesevolved.flare.beat.4.shelter", ChatFormatting.GRAY);
        }
        if (data.arrived() && !data.arrivedSaid()) {
            data.sayArrived();
            // MUSIC HOOK (the user's own cue): the flare hits.
            for (ServerPlayer p : everyone(server)) {
                say(p, "story.heroesevolved.flare.arrived.0", ChatFormatting.GOLD);
                say(p, "story.heroesevolved.flare.arrived.1", ChatFormatting.GRAY);
                p.playNotifySound(SoundEvents.BEACON_POWER_SELECT, SoundSource.AMBIENT, 1, .4F);
                p.playNotifySound(SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, .8F, .5F);
                com.jayptucker.heroesevolved.journal.Objectives.complete(p, "flare");
                // The sun flares white as it hits.
                send(p, true);
            }
        }
    }

    /** One second of the flare for {@code p} (public for tests, whose players are never in the player list). */
    public static void step(ServerPlayer p, long now, float progress) {
        MinecraftServer server = p.getServer();
        float swelter = progress < 1 || server == null ? FlareGeometry.swelter(progress, 0)
                : Math.max(FlareGeometry.swelter(1, 0), FlareSky.over(p.level()).swelter());
        step(p, now, progress, swelter);
    }

    /** As {@link #step(ServerPlayer, long, float)}, with the land as far gone as {@code swelter} ({@link FlareGeometry#swelter}). */
    public static void step(ServerPlayer p, long now, float progress, float swelter) {
        Body b = BODIES.computeIfAbsent(p.getUUID(), id -> new Body(p));
        b.player = p;
        Stage stage = FlareGeometry.stage(progress);
        boolean here = progress >= 0 && FlareSky.sunlit(p.level().dimension()) && !p.isSpectator() && p.isAlive();
        float heat = FlareGeometry.heat(progress);
        float shield = Suits.radiation(p);
        // The heat: in the open by day, a gauge that rises as fast as the heat is strong; past its top it burns.
        if (here && heat > 0 && exposed(p, swelter)) {
            b.heat = Math.min(1.25F, b.heat + HEAT_RISE * heat * (1 - shield));
            if (shield > 0) Suits.wear(p, .02F * shield);
        } else b.heat = Math.max(0, b.heat - HEAT_FALL);
        if (b.heat >= 1 && now >= b.nextHurt && !p.getAbilities().invulnerable) {
            b.nextHurt = now + HEAT_HURT_EVERY;
            p.hurt(HazardDamage.source(p.level(), HazardDamage.SOLAR_FLARE), HEAT_HURT);
            BodyBurn.raise(p, .06F, .6F);
            // In the second half of its last day, and after, past the top of the gauge they catch fire.
            if (heat >= PLAYER_FIRE_HEAT && p.getRemainingFireTicks() < 20) p.igniteForSeconds(PLAYER_FIRE / 20F);
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .5F, 1.6F);
        }
        if (here) {
            ServerLevel level = p.serverLevel();
            boolean hot = stage == Stage.ARRIVED;
            // Brownouts round them now and then: rare at first, closer together as it nears (a quarter of the gap as it hits).
            if (b.nextBrownout < 0) b.nextBrownout = now + Math.round(spread(level, BROWNOUT_MIN, BROWNOUT_MAX) * brownoutGap(progress));
            else if (now >= b.nextBrownout) {
                b.nextBrownout = now + Math.round(spread(level, BROWNOUT_MIN, BROWNOUT_MAX) * brownoutGap(progress));
                // Nothing electric near them: nothing to notice, so it comes round again soon.
                if (!PowerDip.strike(p, PowerDip.roll(level.getRandom(), progress))) b.nextBrownout = now + 600;
            }
            // Static breaks in on a carried radio from the first minutes (its light comes first), twice as often once it hits. Never in the
            // new world: everybody there carries Guynorman's radio, every radio on his channel hears every burst, and Simple Radio plays it
            // louder than a voice, so six people had one about every fifteen seconds for as long as the sun was struck.
            if (NewWorld.is(level)) b.nextStatic = -1;
            else if (b.nextStatic < 0) b.nextStatic = now + spread(level, STATIC_MIN / 4, STATIC_MIN);
            else if (now >= b.nextStatic) {
                b.nextStatic = now + spread(level, STATIC_MIN, STATIC_MAX) / (hot ? 2 : 1);
                RadioVoice.hiss(p, ClaireStory.crackle(now ^ p.getUUID().getLeastSignificantBits(), STATIC_SECONDS));
            }
        }
        if (Math.abs(b.heat - b.sent) > .02F || b.heat == 0 && b.sent != 0) { b.sent = b.heat; send(p, false); }
    }

    /**
     * One second of the flare on the world round {@code p}, by day while its heat is on: {@link #world} within reach of
     * them, and the land ({@link FlareLand}). Apart from {@link #step}, so a test's players feel the heat without the
     * tests beside theirs catching fire.
     */
    static void around(ServerPlayer p, float progress, float swelter) {
        if (!FlareSky.sunlit(p.level().dimension()) || p.isSpectator() || !p.isAlive()) return;
        ServerLevel level = p.serverLevel();
        float heat = FlareGeometry.heat(progress);
        if (heat <= 0 || !level.isDay()) return;
        // (Where the story keeps it standing over them for as long as they like, their animals live, and next to nothing takes fire.)
        boolean stands = NewWorld.is(level) && FlareWatch.stands(level.getServer());
        world(level, p.getBoundingBox().inflate(UNDEAD_REACH, 24, UNDEAD_REACH), heat, progress >= 1, swelter, !stands);
        FlareLand.second(level, p, heat, swelter, stands ? STANDS_FIRE : 1);
    }

    /**
     * The flare's heat on what lives within {@code box}, for one second: mobs in the open catch fire, boiling water
     * scalds, villagers head home, and after the hit mobs lie down. Public for tests, which give their own bounds.
     */
    public static void world(ServerLevel level, AABB box, float heat, boolean hot, float swelter) { world(level, box, heat, hot, swelter, true); }
    private static void world(ServerLevel level, AABB box, float heat, boolean hot, float swelter, boolean burns) {
        if (heat <= 0 || !level.isDay()) return;
        if (burns) burnMobs(level, box, heat, hot);
        if (FlareGeometry.boiling(swelter)) scald(level, box);
        shelterVillagers(level, box);
        HeatFatigue.second(level, box, FlareGeometry.afterHit(swelter));
    }

    /** Under open sky by day, out of water (or in open water once it boils): where the flare's heat reaches. */
    public static boolean exposed(ServerPlayer p) {
        return exposed(p, FlareSky.over(p.level()).swelter());
    }

    static boolean exposed(ServerPlayer p, float swelter) {
        Level level = p.level();
        // The moon is in front of it: totality is shade for everyone.
        if (level instanceof ServerLevel under && com.jayptucker.heroesevolved.events.EclipseService.silencesPowersIn(under)) return false;
        // Under the dome at Noonday the flare breaks on the aurora (turning/NoonFight), and under a Sky Shield on its dome; a Cooling Syringe keeps it out of one body.
        if (!level.isDay() || p.isCreative() || com.jayptucker.heroesevolved.turning.NoonFight.sheltered(p)
                || com.jayptucker.heroesevolved.helix.MeteorDeflector.sheltered(p) || com.jayptucker.heroesevolved.ore.DoseItem.cooled(p)) return false;
        // Water keeps it off until it boils; then open water is no shelter.
        if (p.isInWaterOrBubble()) return FlareGeometry.boiling(swelter) && FlareLand.openWater(level, p.blockPosition());
        // A friend's hedge or tree is shade too, for whoever grew it to be (Cool Shade).
        return level.canSeeSky(BlockPos.containing(p.getEyePosition())) && !com.jayptucker.heroesevolved.overgrowth.OvergrowthEvents.shaded(p);
    }

    /** A brownout round {@code p}: machines, Create's rotation and redstone stop for a few seconds, nothing drained. */
    public static int brownout(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        int stopped = GridDisruption.brownout(level, p.blockPosition(), BROWNOUT_RADIUS, BROWNOUT_TICKS);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.AMBIENT, .7F, .5F);
        return stopped;
    }

    /**
     * Mobs in the open near {@code p} by day: now and then each catches fire, more often as the heat builds; once it has
     * hit, the undead burn outright, rain or no rain. A helmet keeps it off, as it keeps the sun off the undead.
     */
    private static void burnMobs(ServerLevel level, AABB around, float heat, boolean hot) {
        for (Mob mob : level.getEntitiesOfClass(Mob.class, around, m -> m.isAlive() && !m.fireImmune() && !spares(m)
                && !com.jayptucker.heroesevolved.helix.MeteorDeflector.sheltered(m))) {
            if (mob.isInWaterOrBubble() || !level.canSeeSky(BlockPos.containing(mob.getEyePosition())) || !mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) continue;
            boolean rain = level.isRainingAt(mob.blockPosition());
            if (hot && mob.getType().is(EntityTypeTags.UNDEAD)) {
                if (mob.getRemainingFireTicks() < 20) mob.igniteForSeconds(UNDEAD_FIRE / 20F);
                // Rain puts their fire out; the flare's heat goes on.
                if (rain) mob.hurt(HazardDamage.source(level, HazardDamage.SOLAR_FLARE), 1);
            } else if (!rain && mob.getRemainingFireTicks() <= 0 && level.getRandom().nextFloat() < MOB_FIRE * heat) {
                mob.igniteForSeconds(MOB_BURN / 20F);
            }
        }
    }

    /** Anything in boiling open water is scalded, now and then: a sealed suit keeps it off as it keeps the sun. */
    private static void scald(ServerLevel level, AABB around) {
        for (net.minecraft.world.entity.LivingEntity e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, around,
                e -> e.isAlive() && e.isInWater() && !spares(e)
                && !com.jayptucker.heroesevolved.helix.MeteorDeflector.sheltered(e) && !com.jayptucker.heroesevolved.ore.DoseItem.cooled(e))) {
            if (e instanceof ServerPlayer sp && (sp.isCreative() || sp.isSpectator() || watching(sp))) continue;
            if (!FlareLand.openWater(level, BlockPos.containing(e.getX(), e.getY() + .2, e.getZ())) || level.getRandom().nextFloat() >= BOIL_CHANCE) continue;
            float shield = e instanceof ServerPlayer sp ? Suits.radiation(sp) : 0;
            if (shield < 1) e.hurt(HazardDamage.source(level, HazardDamage.BOILING_WATER), BOIL_HURT * (1 - shield));
        }
    }

    /** Villagers in the open by day head home to a roofed bed while the sun burns (village/Shouts, as for a storm). */
    private static void shelterVillagers(ServerLevel level, AABB around) {
        for (net.minecraft.world.entity.npc.Villager v : level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, around, v -> v.isAlive() && !v.isNoAi() && !spares(v)
                && !com.jayptucker.heroesevolved.helix.MeteorDeflector.sheltered(v)))
            if (level.canSeeSky(BlockPos.containing(v.getEyePosition()))) com.jayptucker.heroesevolved.village.Shouts.shelter(v);
    }

    /** Fire hurts more while its heat is on (the user, December 19, 2026: "catching on fire will do more damage"). */
    @SubscribeEvent
    public static void fire(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        var source = event.getSource();
        if (!source.is(net.minecraft.world.damagesource.DamageTypes.ON_FIRE) && !source.is(net.minecraft.world.damagesource.DamageTypes.IN_FIRE)) return;
        var entity = event.getEntity();
        if (entity.level().isClientSide()) return;
        float heat = FlareSky.over(entity.level()).heat();
        if (heat > 0) event.setAmount(event.getAmount() * fireScale(heat));
    }

    private static int spread(ServerLevel level, int min, int max) { return min + level.getRandom().nextInt(Math.max(1, max - min)); }

    private static void say(ServerPlayer p, String key, ChatFormatting colour) {
        p.sendSystemMessage(Component.translatable(key).withStyle(colour));
    }

    /** Everyone it reaches: the player list (tests call {@link #step} for their own). */
    private static List<ServerPlayer> everyone(MinecraftServer server) {
        Set<ServerPlayer> all = new LinkedHashSet<>(server.getPlayerList().getPlayers());
        for (Body b : BODIES.values()) if (!b.player.hasDisconnected() && b.player.getServer() == server && !b.player.isRemoved()) all.add(b.player);
        return List.copyOf(all);
    }

    // ------------------------------------------------------------------
    // What each client is told
    // ------------------------------------------------------------------

    static void syncAll(MinecraftServer server) { for (ServerPlayer p : server.getPlayerList().getPlayers()) send(p, false); }

    static void send(ServerPlayer p, boolean flash) {
        MinecraftServer server = p.getServer();
        if (server == null) return;
        // In the new world, that world's own (anywhere else, the old world's).
        if (p.level().dimension() == com.jayptucker.heroesevolved.newworld.NewWorld.WORLD) {
            FlareSky sky = FlareSky.over(p.level());
            PacketDistributor.sendToPlayer(p, new FlarePayload(sky.any() ? sky.kind() == FlareSky.Kind.SIGNS ? FlarePayload.Sun.SIGNS : FlarePayload.Sun.NEW
                    : FlareWatch.turned(server) ? FlarePayload.Sun.TURNED : FlarePayload.Sun.QUIET,
                    Math.round((double) Math.max(0, sky.progress()) * FlarePayload.WHOLE), sky.any() ? FlarePayload.WHOLE : 0, heat(p), flash, sky.swelter()));
            return;
        }
        FlareData data = FlareData.get(server);
        PacketDistributor.sendToPlayer(p, new FlarePayload(data.begun() ? FlarePayload.Sun.OLD : FlarePayload.Sun.QUIET, data.begun() ? data.elapsed() : 0, data.begun() ? data.length() : 0, heat(p), flash, data.swelter()));
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.getServer() == null) return;
        FlareData data = FlareData.get(p.getServer());
        send(p, false);
        // In while the film plays: the rest of it, if enough is left; its first lines then reach them with everyone's.
        int played = filmPlayed(p.getServer());
        if (played >= 0 && DriftGeometry.LENGTH - played >= DriftGeometry.LATE_MIN
                && com.jayptucker.heroesevolved.cutscene.Cutscenes.on(com.jayptucker.heroesevolved.cutscene.Cutscene.SPACE)) { watch(p, played); return; }
        if (data.begun() && announceAt < 0) say(p, data.arrived() ? "story.heroesevolved.flare.login.arrived" : "story.heroesevolved.flare.login", ChatFormatting.GOLD);
    }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) send(p, false);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Body b = BODIES.get(p.getUUID());
        if (b != null) { b.player = p; b.heat = 0; }
        send(p, false);
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { BODIES.clear(); WATCHING.clear(); announceAt = -1; filmAt = -1; }

    // ------------------------------------------------------------------
    // What to do next
    // ------------------------------------------------------------------

    /** What to do next while the flare is on its way or here; null before it began. */
    public static @Nullable String lead(MinecraftServer server) {
        FlareData data = FlareData.get(server);
        if (!data.begun()) return null;
        float progress = data.progress();
        if (progress >= LAST_HOURS && progress < 1)
            return "The flare is in its last hours and its heat is building fast: anyone, and anything, in the open by day burns. Keep under a roof by day, or sealed in a protective suit; water still cools you, for now. Fires start in the open, and fire burns hotter. The countdown at the top of your screen says how long.";
        if (progress >= CLOSE && progress < 1)
            return "The flare is on its last day, filling the sky round the sun, and its heat has reached the ground: faint, and building until it hits. In the open by day your heat gauge rises; under a roof, in water, at night or sealed in a protective suit it doesn't. Grass is dying, and now and then something in the open catches fire. The countdown at the top of your screen says how long.";
        return switch (FlareGeometry.stage(progress)) {
            case ARRIVED -> "The flare has hit and holds at its peak: the sun burns anyone and anything in the open by day, and fire burns hotter. The land gets worse each day: the ground parches, open water boils about a day on (no shelter then: it scalds), and mobs lie down by day, worn out. Stay under a roof by day, or sealed in a protective suit. There is no way around it yet: the story continues in a later update.";
            default -> "Sylar's death let go of everything he stored, every power he stole and the Eclipse light he fed the Dragon. It struck the sun, and a solar flare is on its way: you can see it round the sun, growing as it nears. Radios hiss, and machines brown out and auroras fill the night more as it nears. The countdown at the top of your screen counts the world's days while anyone is online; on its last day its heat reaches the ground, so know where your shelter is.";
        };
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    public static String status(MinecraftServer server) {
        FlareData data = FlareData.get(server);
        if (!data.begun()) return "No flare in this world.";
        int played = filmPlayed(server);
        float swelter = data.swelter();
        return String.format(java.util.Locale.ROOT, "%s: %d%% of the way, %d ticks of the world's day left (of %d), %s; heat %d%%%s, land %d%% gone%s%s%s",
                FlareGeometry.stage(data.progress()), Math.round(100 * data.progress()), data.remaining(), data.length(),
                everyone(server).isEmpty() ? "held: nobody is online" : "counting while someone is online",
                Math.round(100 * FlareGeometry.heat(data.progress())),
                data.arrived() ? String.format(java.util.Locale.ROOT, ", %.1f days since it hit", data.daysAfter()) : "",
                Math.round(100 * swelter), FlareGeometry.boiling(swelter) ? ", open water boiling" : "",
                HeatFatigue.count() > 0 ? ", " + HeatFatigue.count() + " mobs lying down" : "",
                played >= 0 ? "; the eruption is playing (" + played / 20 + " s in)" : "");
    }

    /** The console's Start: the flare begins now (a world that already had one is refused). */
    public static String start(MinecraftServer server) {
        return begin(server, false) ? "The solar flare has begun." : "This world already has its flare; clear it first.";
    }

    /** The console's marks after the hit: it hit {@code days} of the world's days ago, the land as it is by then. */
    public static String after(MinecraftServer server, double days) {
        FlareData data = FlareData.get(server);
        if (!data.begun()) begin(server, false);
        data.jumpAfter(days);
        syncAll(server);
        return String.format(java.util.Locale.ROOT, "The flare hit %.1f days ago: the land is %d%% gone%s.", data.daysAfter(),
                Math.round(100 * data.swelter()), FlareGeometry.boiling(data.swelter()) ? ", open water boiling" : "");
    }

    /** The console's marks: jump to {@code progress} of the way (0 its start, .75 its last day, .9 its last hours, 1 it hits). */
    public static String jump(MinecraftServer server, float progress) {
        FlareData data = FlareData.get(server);
        if (!data.begun()) begin(server, false);
        data.jump(progress);
        syncAll(server);
        return String.format(java.util.Locale.ROOT, "The flare is now %d%% of the way (%s).", Math.round(100 * Math.clamp(progress, 0, 1)), stage(server));
    }

    /** The console's Clear: no flare in this world (its End stays won), and every gauge and sky goes back. */
    public static String clear(MinecraftServer server) {
        FlareData.get(server).clear();
        announceAt = -1; filmAt = -1;
        // Nobody goes on watching the sun struck, and unhurt, for a flare that isn't there. (The console showing the film to
        // someone is no part of the flare: that ends by itself.)
        long now = server.overworld().getGameTime();
        for (UUID id : List.copyOf(WATCHING.keySet())) {
            if (com.jayptucker.heroesevolved.cutscene.Cutscenes.showing(id)) continue;
            boolean playing = WATCHING.remove(id) > now;
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (playing && p != null) PacketDistributor.sendToPlayer(p, new EruptionPayload(EruptionPayload.STOP));
        }
        for (Body b : BODIES.values()) b.heat = 0;
        BODIES.clear();
        int stood = HeatFatigue.standAll(server);
        syncAll(server);
        return "The solar flare is cleared" + (stood > 0 ? " (" + stood + " mobs got up)" : "") + ". What it did to the land stays.";
    }
}
