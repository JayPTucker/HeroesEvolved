package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.client.effects.setpiece.Canvas;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.client.effects.setpiece.Shades;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.prologue.LastDayFight;
import com.jayptucker.heroesevolved.story.prologue.LastDayFight.Beat;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale;
import com.jayptucker.heroesevolved.story.prologue.PrologueTimeline;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.intro.IntroBlast;
import com.jayptucker.heroesevolved.time.intro.SkyFight;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The Last Day's light, fight and wave as this client sees them, all from the shared script ({@link LastDayFight},
 * {@link PrologueTimeline}) and the light's start, so they read from the far end of the avenue as well as from under them:
 * <ul>
 *   <li>Ted Sprague on his knees in the middle of the avenue at ground zero, burning, with shock waves rolling off him in
 *   Induced Radioactivity's colours, further and harder each time: a hot ring racing over the street, a sickly one behind
 *   it, a wall of heat haze and dust. Then the big one, which crosses the whole city.</li>
 *   <li>Peter and Sylar as themselves (their own skins and poses), Peter trailing condensation and Sylar dark smoke, their
 *   clashes drawn with the powers' own pieces: Flight's pressure fronts, a lightning bolt, Sylar's grip.</li>
 *   <li>The chunks Sylar tears out of the facades, tumbling through the air, and the stone and glass that come down on the
 *   sidewalk where they hit.</li>
 * </ul>
 * Every boom reaches you as late as sound would.
 */
public final class LastDayArt {
    private static final float[] VAPOR = Canvas.rgb(0xDCDDD5), SMOKE = Canvas.rgb(0x2A1416), EMBER = Canvas.rgb(0xFF4A0C),
            HEAT = Canvas.rgb(0xFF9330), WHITE_HOT = Canvas.rgb(0xFFF2D2), TOXIC = Canvas.rgb(0xC4F23C), HAZE = Canvas.rgb(0xFFD7A8),
            DUST = Canvas.rgb(0x9A968E), CORE = Canvas.rgb(0xF6F4EC);

    private static StoryActorEntity peter, sylar, ted;
    private static ClientLevel actorsOf;
    /** The facades' blocks, read when the light came, for the chunks Sylar tears out of them. */
    private static BlockState[] chunkStone = new BlockState[2];
    /** Beats already played for this light (rejoins and jumps don't replay a backlog). */
    private static final Set<Beat> played = EnumSet.noneOf(Beat.class);
    private static int pulsesSeen = -1;
    private static long playedFor = Long.MIN_VALUE;
    /** Sounds on their way to this ear: when each lands. */
    private record Heard(float at, Vec3 where, SoundEvent sound, float volume, float pitch) {}
    private static final List<Heard> HEARING = new ArrayList<>();

    /** The stone on Guynorman, read before Peter lifts it off him: each piece's cell and block. */
    private static final List<BlockPos> STONES = new ArrayList<>();
    private static final List<BlockState> STONE_STATES = new ArrayList<>();
    /** The rescue the stones were read for, and its moments already played. */
    private static int stonesFor = Integer.MIN_VALUE, rescueFor = Integer.MIN_VALUE, rescuePlayed;
    private static final float[] PETER_HOLD = Canvas.rgb(0xBFD9FF), PETER_CORE = Canvas.rgb(0xEAF3FF);

    private LastDayArt() {}

    /** While the Last Day's light is up. */
    public static boolean live() {
        return IntroScene.prologue && IntroScene.light != IntroScene.DARK && Minecraft.getInstance().level != null;
    }

    private static float since(float partial) { return IntroScene.sinceLight(partial); }

    /** The fight's own clock: the light's, held while Sylar's snatch plays. */
    private static float fight(float t) { return IntroScene.snatch.fight(t); }

    /** Peter and Sylar at light tick {@code t}: in the snatch while it plays, else where the fight's script has them. */
    private static Vec3 peterAt(float t, LastDayFight.Facades f) {
        LastDayFight.Snatch s = IntroScene.snatch;
        return s.playing(t) ? s.peter(t, f) : LastDayFight.peter(fight(t), f);
    }

    private static Vec3 sylarAt(float t, LastDayFight.Facades f) {
        LastDayFight.Snatch s = IntroScene.snatch;
        return s.playing(t) ? s.sylar(t, f) : LastDayFight.sylar(fight(t), f);
    }

    /** The snatch's moments already played (Sylar breaks off, his grip closes, Peter's hit), for the snatch that began at {@link #snatchFor}. */
    private static int snatchPlayed, snatchFor = -1, heartbeat;

    /** The light came (or a jump moved its start): the facades' stone is read now, before anything breaks. */
    static void lightCame() {
        ClientLevel level = Minecraft.getInstance().level;
        LastDayFight.Facades f = IntroScene.facades;
        for (int i = 0; i < 2; i++) {
            Vec3 at = i == 0 ? f.grabWest() : f.grabEast();
            BlockState s = level == null ? null : level.getBlockState(BlockPos.containing(at.x + (i == 0 ? -0.6 : 0.6), at.y, at.z));
            chunkStone[i] = s == null || s.isAir() ? Blocks.STONE_BRICKS.defaultBlockState() : s;
        }
        played.clear();
        HEARING.clear();
        JOLTS.clear();
        pulsesSeen = -1;
        playedFor = IntroScene.light;
    }

    static void reset() {
        peter = sylar = ted = null;
        actorsOf = null;
        STONES.clear();
        STONE_STATES.clear();
        stonesFor = rescueFor = Integer.MIN_VALUE;
        played.clear();
        HEARING.clear();
        JOLTS.clear();
        pulsesSeen = -1;
    }

    // ------------------------------------------------------------------
    // Every tick: the beats, and the sounds arriving
    // ------------------------------------------------------------------

    /** Whether the snatch has been driving DazeView's grip; out of the Last Day it clears only what it set (Sylar's drain drives it too). */
    private static boolean gripping;

    static void tick() {
        if (!live()) {
            if (gripping) {
                gripping = false;
                com.jayptucker.heroesevolved.client.DazeView.strangled = 0;
                com.jayptucker.heroesevolved.client.DazeView.held = false;
                com.jayptucker.heroesevolved.client.DazeView.heldAt = null;
                com.jayptucker.heroesevolved.client.DazeView.lookAt = null;
            }
            return;
        }
        gripping = true;
        Minecraft mc = Minecraft.getInstance();
        if (playedFor != IntroScene.light) lightCame();
        float t = since(0), ft = fight(t);
        Vec3 ear = mc.gameRenderer.getMainCamera().getPosition();
        LastDayFight.Facades f = IntroScene.facades;
        for (Beat beat : Beat.values()) {
            if (played.contains(beat) || ft < beat.tick()) continue;
            played.add(beat);
            // Long past (a jump, a rejoin): nothing to see of it now.
            if (ft - beat.tick() > 20) continue;
            play(beat, f, ear);
        }
        snatch(mc, t, f, ear);
        rescue(mc, t, ear);
        // Ted's small waves: each one's thud, as it leaves him.
        for (int i = 0; i < PrologueTimeline.PULSES.length; i++) {
            if (i <= pulsesSeen || t < PrologueTimeline.PULSES[i]) continue;
            pulsesSeen = i;
            if (t - PrologueTimeline.PULSES[i] > 20) continue;
            float power = PrologueTimeline.pulsePower(i);
            hear(LastDayFight.TED, SoundEvents.GENERIC_EXPLODE.value(), 0.6F + power, 0.45F + 0.2F * (1 - power), ear, t);
            if (power > 0.5F) hear(LastDayFight.TED, SoundEvents.WARDEN_SONIC_BOOM, 0.5F * power, 0.5F, ear, t);
        }
        // Sounds that have come the distance, and the ground jumping with them.
        HEARING.removeIf(h -> {
            if (t < h.at) return false;
            mc.level.playLocalSound(h.where.x, h.where.y, h.where.z, h.sound, SoundSource.HOSTILE, h.volume, h.pitch, false);
            return true;
        });
        JOLTS.removeIf(j -> {
            if (t < j[0]) return false;
            if (t - j[0] < 10) com.jayptucker.heroesevolved.network.ClientCameraShakeState.start(j[1], 22);
            return true;
        });
    }

    /** A sound made at {@code where} now, heard here when it has crossed the distance (about 17 blocks a tick). */
    private static void hear(Vec3 where, SoundEvent sound, float volume, float pitch, Vec3 ear, float t) {
        double d = ear.distanceTo(where);
        // Heard from far off, loud enough to reach you: what plays is at your end of the street, in its direction.
        Vec3 near = d > 24 ? ear.add(where.subtract(ear).normalize().scale(20)) : where;
        float v = d > 24 ? (float) (volume * Mth.clamp(1.6 - d / 260, 0.25, 1.2)) : volume;
        HEARING.add(new Heard(t + (float) (d / 17), near, sound, v, pitch));
    }

    /**
     * The ground jumps under you when a blow lands near, as hard as {@code strength} right under it and nothing at
     * {@code reach}: when the sound of it would arrive.
     */
    private static void jolt(Vec3 at, Vec3 ear, float strength, double reach) {
        double d = ear.distanceTo(at);
        if (d >= reach) return;
        JOLTS.add(new float[] {since(0) + (float) (d / 17), strength * (float) (1 - d / reach)});
    }

    /** Jolts on their way: when each lands, and how hard. */
    private static final List<float[]> JOLTS = new ArrayList<>();

    private static void play(Beat beat, LastDayFight.Facades f, Vec3 ear) {
        float t = beat.tick(), lt = IntroScene.snatch.light(t);
        Vec3 at = beat.where(f);
        Vec3 p = LastDayFight.peter(t, f), s = LastDayFight.sylar(t, f);
        switch (beat) {
            case ENTRY_BOOM -> {
                Vec3 ahead = LastDayFight.peter(t + 1, f).subtract(p);
                SetPieceClient.play(Piece.FLIGHT_SKYBURST, p.add(0, 1, 0), p.add(0, 1, 0).add(ahead.normalize()), 4, -1, 11);
                hear(p, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 1.3F, ear, lt);
                hear(p, SoundEvents.WIND_CHARGE_BURST.value(), 1.2F, 0.6F, ear, lt);
            }
            case SYLAR_SHOWS -> hear(at, SoundEvents.EVOKER_PREPARE_ATTACK, 1.2F, 0.6F, ear, lt);
            case MEET, PASS_0, PASS_1, PASS_2 -> {
                if (s == null) return;
                Vec3 a = p.add(0, 1.1, 0), b = s.add(0, 1.1, 0);
                if (beat.peterWins()) {
                    SetPieceClient.play(Piece.FLIGHT_SKYBURST, at.add(0, 1, 0), at.add(0, 1, 0).add(b.subtract(a).normalize()), 4, -1, beat.ordinal());
                    SetPieceClient.play(Piece.STORY_BOLT, a, b, 1.2F, -1, beat.ordinal());
                    hear(at, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.4F, 1.4F, ear, lt);
                } else {
                    SetPieceClient.play(Piece.STORY_GRIP, a, b, 0.3F, -1, beat.ordinal());
                    hear(at, SoundEvents.EVOKER_CAST_SPELL, 1.4F, 0.6F, ear, lt);
                }
                hear(at, SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 1.3F, ear, lt);
            }
            case GRIPPED -> {
                if (s != null) SetPieceClient.play(Piece.STORY_GRIP, s.add(0, 1.2, 0), p.add(0, 1, 0), 0.4F, -1, 3);
                hear(at, SoundEvents.EVOKER_CAST_SPELL, 1.5F, 0.5F, ear, lt);
            }
            case HURLED_DOWN -> {
                Vec3 toward = LastDayFight.peter(t + 4, f).subtract(p).normalize();
                SetPieceClient.play(Piece.FLIGHT_SKYBURST, p.add(0, 1, 0), p.add(0, 1, 0).add(toward), 5, -1, 5);
                hear(at, SoundEvents.WIND_CHARGE_BURST.value(), 1.6F, 0.5F, ear, lt);
                hear(at, SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.9F, ear, lt);
            }
            case ARRIVES -> hear(at, SoundEvents.ELYTRA_FLYING, 0.8F, 0.7F, ear, lt);
            case BOLT -> {
                if (s == null) return;
                Vec3 hand = p.add(0, 1.3, 0), chest = s.add(0, 1.1, 0);
                SetPieceClient.play(Piece.STORY_BOLT, hand, chest, 1.4F, -1, 17);
                SetPieceClient.play(Piece.FLIGHT_SKYBURST, at.add(0, 1, 0), at.add(0, 1, 0).add(chest.subtract(hand).normalize()), 4.5F, -1, 17);
                hear(at, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.9F, 1.6F, ear, lt);
                hear(at, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.6F, 1.2F, ear, lt);
            }
            case TORN_1, TORN_2 -> {
                int which = beat == Beat.TORN_1 ? 0 : 1;
                if (s != null) SetPieceClient.play(Piece.STORY_GRIP, s.add(0, 1.2, 0), at, 0.5F, -1, 21 + which);
                hear(at, SoundEvents.EVOKER_CAST_SPELL, 1.6F, 0.55F, ear, lt);
            }
            case FLUNG_1, FLUNG_2 -> {
                int which = beat == Beat.FLUNG_1 ? 0 : 1;
                Vec3 next = LastDayFight.chunk(which, t + 1, f);
                if (next != null) SetPieceClient.play(Piece.FLIGHT_SKYBURST, at, at.add(next.subtract(at).normalize()), 2.5F, -1, 31 + which);
                hear(at, SoundEvents.WIND_CHARGE_BURST.value(), 1.4F, 0.7F, ear, lt);
            }
            case HIT_1, HIT_2 -> {
                Vec3 out = beat == Beat.HIT_1 ? new Vec3(-1, 0, 0) : new Vec3(1, 0, 0);
                SetPieceClient.play(Piece.FLIGHT_IMPACT, at, at.add(out), 3.2F, -1, 41);
                jolt(at, ear, 0.35F, 44);
            }
            case CRASH -> {
                // Peter, hurled down the avenue, into the building's face: the whole front shudders.
                SetPieceClient.play(Piece.FLIGHT_IMPACT, at, at.add(-1, 0, 0), 4.2F, -1, 91);
                SetPieceClient.play(Piece.FLIGHT_SKYBURST, at.add(-1, 0, 0), at.add(-2, 0, 0), 4, -1, 92);
                hear(at, SoundEvents.GENERIC_EXPLODE.value(), 2.2F, 0.5F, ear, lt);
                hear(at, SoundEvents.DEEPSLATE_BREAK, 2, 0.5F, ear, lt);
                hear(at, SoundEvents.GLASS_BREAK, 1.6F, 0.6F, ear, lt);
                jolt(at, ear, 0.5F, 60);
            }
            case PULLS_FREE -> {
                hear(at, SoundEvents.STONE_BREAK, 1.6F, 0.55F, ear, lt);
                hear(at, SoundEvents.WIND_CHARGE_BURST.value(), 1, 0.8F, ear, lt);
            }
            case HAMMER -> {
                // Both fists brought down on him from above: a pressure front, and he drops like a stone.
                SetPieceClient.play(Piece.FLIGHT_SKYBURST, at.add(0, 1, 0), at.add(0, 0, 0), 5, -1, 101);
                if (p != null) SetPieceClient.play(Piece.STORY_BOLT, p.add(0, 1.2, 0), at, 1.3F, -1, 102);
                hear(at, SoundEvents.PLAYER_ATTACK_STRONG, 2, 0.5F, ear, lt);
                hear(at, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.6F, 0.9F, ear, lt);
                jolt(at, ear, 0.3F, 50);
            }
            case INTO_ROAD -> {
                // Sylar into the avenue: the road comes up in a ring.
                SetPieceClient.play(Piece.FLIGHT_IMPACT, at.add(0, 1, 0), at.add(0, 2, 0), 5, -1, 111);
                SetPieceClient.play(Piece.FLIGHT_SKYBURST, at.add(0, 1.2, 0), at.add(0, 2.2, 0), 6, -1, 112);
                hear(at, SoundEvents.GENERIC_EXPLODE.value(), 2.4F, 0.42F, ear, lt);
                hear(at, SoundEvents.ANVIL_LAND, 1.4F, 0.4F, ear, lt);
                hear(at, SoundEvents.WARDEN_SONIC_BOOM, 0.8F, 0.6F, ear, lt);
                jolt(at, ear, 0.7F, 70);
            }
            case LIFTS -> {
                SetPieceClient.play(Piece.STORY_GRIP, at.add(0, 1, 0), at.add(0, 6, 0), 0.6F, -1, 121);
                hear(at, SoundEvents.EVOKER_PREPARE_SUMMON, 1.6F, 0.5F, ear, lt);
            }
            case FORCE -> {
                // His power thrown back at Peter: a grip that becomes a shove, and Peter flung down the avenue.
                Vec3 to = LastDayFight.peter(t + 4, f);
                if (to != null) {
                    SetPieceClient.play(Piece.STORY_GRIP, at, to.add(0, 1, 0), 0.6F, -1, 131);
                    SetPieceClient.play(Piece.FLIGHT_SKYBURST, to.add(0, 1, 0), to.add(0, 1, 1), 4, -1, 132);
                }
                hear(at, SoundEvents.EVOKER_CAST_SPELL, 2, 0.45F, ear, lt);
                hear(at, SoundEvents.WIND_CHARGE_BURST.value(), 1.8F, 0.5F, ear, lt);
                jolt(at, ear, 0.25F, 40);
            }
            case TACKLED -> {
                SetPieceClient.play(Piece.FLIGHT_SKYBURST, at.add(0, 1, 0), at.add(0, 2, -1), 3, -1, 51);
                hear(at, SoundEvents.PLAYER_ATTACK_STRONG, 1.6F, 0.7F, ear, lt);
            }
            case THROWN_NORTH -> {
                Vec3 toward = LastDayFight.PLAZA.impactGuess().subtract(at).normalize();
                SetPieceClient.play(Piece.FLIGHT_SKYBURST, at.add(0, 1, 0), at.add(0, 1, 0).add(toward), 5, -1, 61);
                hear(at, SoundEvents.WIND_CHARGE_BURST.value(), 2, 0.55F, ear, lt);
                hear(at, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 1.1F, ear, lt);
            }
            case INTO_TOWER -> {
                SetPieceClient.play(Piece.FLIGHT_IMPACT, at, at.add(1, 0, 0.4), 3.2F, -1, 71);
                hear(at, SoundEvents.GENERIC_EXPLODE.value(), 2, 0.55F, ear, lt);
                hear(at, SoundEvents.GLASS_BREAK, 1.5F, 0.7F, ear, lt);
            }
            case LANDS -> {
                SetPieceClient.play(Piece.FLIGHT_IMPACT, SkyFight.LANDING, SkyFight.LANDING.add(0, 1, 0), 1.8F, -1, 81);
                hear(at, SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 1.5F, ear, lt);
            }
        }
    }

    // ------------------------------------------------------------------
    // Sylar's snatch
    // ------------------------------------------------------------------

    /**
     * Every tick: the snatch's sounds and flashes as they come, and, for the one he has hold of, the choke (blurred,
     * closing in, the pulse in their ears) and their eyes drawn to him.
     */
    private static void snatch(Minecraft mc, float t, LastDayFight.Facades f, Vec3 ear) {
        LastDayFight.Snatch sn = IntroScene.snatch;
        boolean mine = sn.on() && mc.player != null && mc.player.getId() == sn.victim();
        com.jayptucker.heroesevolved.client.DazeView.strangled = mine ? sn.choke(t) * 0.9F : 0;
        com.jayptucker.heroesevolved.client.DazeView.held = mine && sn.gripping(t);
        // Where their own client carries them next tick, along the server's path: moved, not teleported, so it is smooth.
        com.jayptucker.heroesevolved.client.DazeView.heldAt = mine && sn.gripping(t + 1) ? sn.held(t + 1, f) : null;
        com.jayptucker.heroesevolved.client.DazeView.lookAt = null;
        if (!sn.on()) return;
        if (snatchFor != sn.start()) { snatchFor = sn.start(); snatchPlayed = 0; }
        float u = t - sn.start();
        Vec3 s = sylarAt(t, f);
        // He breaks off: a burst of his smoke where he was, and the sound of his power gathering.
        if ((snatchPlayed & 1) == 0 && u >= 0) {
            snatchPlayed |= 1;
            if (u < 20) hear(sn.sylarFrom(f), SoundEvents.EVOKER_PREPARE_ATTACK, 1.6F, 0.5F, ear, t);
        }
        Entity victim = mc.level.getEntity(sn.victim());
        Vec3 neck = victim != null ? victim.position().add(0, victim.getBbHeight() * 0.86, 0) : sn.held(t, f).add(0, 1.55, 0);
        // His grip closes on them.
        if ((snatchPlayed & 2) == 0 && u >= LastDayFight.Snatch.GRIP) {
            snatchPlayed |= 2;
            if (u < LastDayFight.Snatch.GRIP + 20 && s != null) {
                SetPieceClient.play(Piece.STORY_GRIP, s.add(0, 1.3, 0), neck, 0.35F, -1, 201);
                hear(neck, SoundEvents.EVOKER_CAST_SPELL, 1.4F, 0.5F, ear, t);
                if (mine) mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.PLAYER_HURT_DROWN, 0.7F, 0.9F));
            }
        }
        // Peter's hit: a pressure front where he takes Sylar off them.
        if ((snatchPlayed & 4) == 0 && sn.rescue() >= 0 && t >= sn.rescue()) {
            snatchPlayed |= 4;
            if (t - sn.rescue() < 20 && s != null) {
                Vec3 at = s.add(0, 1, 0);
                SetPieceClient.play(Piece.FLIGHT_SKYBURST, at, at.add(sn.hold(f).subtract(sn.from()).normalize()), 4.5F, -1, 211);
                hear(at, SoundEvents.GENERIC_EXPLODE.value(), 1.8F, 0.8F, ear, t);
                hear(at, SoundEvents.PLAYER_ATTACK_STRONG, 2, 0.6F, ear, t);
                jolt(at, ear, 0.45F, 40);
            }
        }
        if (!mine || !sn.gripping(t)) return;
        // The pulse loud in their ears, faster as it goes on.
        if (--heartbeat <= 0) {
            heartbeat = Math.max(9, 18 - (int) (u / 20));
            mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.WARDEN_HEARTBEAT, 0.85F, 0.9F));
        }
        // Held facing him: the eyes keep going back to his, eased every frame (DazeView.turn), not stepped each tick.
        if (s != null) com.jayptucker.heroesevolved.client.DazeView.lookAt = s.add(0, 1.6, 0);
    }

    // ------------------------------------------------------------------
    // Peter frees Guynorman and opens the breach
    // ------------------------------------------------------------------

    /**
     * Every tick: the rescue's moments as they come (his rush overhead as he arrives, his grip on the stone, the stone
     * giving, thrown, landing).
     */
    private static void rescue(Minecraft mc, float t, Vec3 ear) {
        LastDayFinale.Rescue r = IntroScene.rescue;
        if (!r.on() || t < r.start()) return;
        if (rescueFor != r.start()) { rescueFor = r.start(); rescuePlayed = 0; }
        float u = t - r.start();
        int[] at = {0, LastDayFinale.Rescue.FLY - 14, LastDayFinale.Rescue.LIFT, LastDayFinale.Rescue.LIFT + LastDayFinale.Rescue.STRAIN,
                LastDayFinale.Rescue.THROW, LastDayFinale.Rescue.THROW + 18, LastDayFinale.Rescue.LAND};
        for (int i = 0; i < at.length; i++) {
            if ((rescuePlayed & 1 << i) != 0 || u < at[i]) continue;
            rescuePlayed |= 1 << i;
            if (u - at[i] > 20) continue;
            Vec3 p = r.peter(t), hand = p.add(0, 1.3, 0);
            switch (i) {
                case 0 -> {
                    // He takes off from where the fight left him, as a flyer bursts up.
                    SetPieceClient.play(Piece.FLIGHT_SKYBURST, p.add(0, 0.9, 0), p.add(0, 1.9, 0), 2.6F, -1, 300);
                    hear(p, SoundEvents.ELYTRA_FLYING, 1, 0.8F, ear, t);
                    hear(p, SoundEvents.WIND_CHARGE_BURST.value(), 1.4F, 0.7F, ear, t);
                }
                case 1 -> {
                    // Coming in over the street: a rush of air going over, so whoever is with Guynorman looks up.
                    hear(p, SoundEvents.WIND_CHARGE_BURST.value(), 1.2F, 0.55F, ear, t);
                    hear(p, SoundEvents.ELYTRA_FLYING, 0.6F, 1.3F, ear, t);
                }
                case 2 -> SetPieceClient.play(Piece.STORY_GRIP, hand, r.slab(), 0.45F, -1, 301);
                case 3 -> {
                    // The stone gives, grinding out of its bed.
                    hear(r.slab(), SoundEvents.GRINDSTONE_USE, 1.4F, 0.5F, ear, t);
                    hear(r.slab(), SoundEvents.STONE_BREAK, 1.2F, 0.6F, ear, t);
                }
                case 4 -> {
                    Vec3 out = new Vec3(-1, 0.3, 0);
                    SetPieceClient.play(Piece.FLIGHT_SKYBURST, r.slab().add(0, 2.4, 0), r.slab().add(0, 2.4, 0).add(out), 3.5F, -1, 302);
                    hear(r.slab(), SoundEvents.WIND_CHARGE_BURST.value(), 1.6F, 0.6F, ear, t);
                }
                case 5 -> {
                    Vec3 down = r.slab().add(-7, 0, 0);
                    hear(down, SoundEvents.STONE_BREAK, 1.8F, 0.5F, ear, t);
                    hear(down, SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 1.2F, ear, t);
                    jolt(down, ear, 0.3F, 30);
                }
                default -> {
                    SetPieceClient.play(Piece.FLIGHT_IMPACT, r.guard(), r.guard().add(0, 1, 0), 1.4F, -1, 303);
                    hear(r.guard(), SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 1.5F, ear, t);
                }
            }
        }
    }

    /** Reads the stone on Guynorman while it's still there, so its pieces can be drawn as Peter lifts them. */
    private static void readStones(ClientLevel level, LastDayFinale.Rescue r) {
        stonesFor = r.start();
        STONES.clear();
        STONE_STATES.clear();
        BlockPos middle = BlockPos.containing(r.slab());
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-2, -1, -2), middle.offset(2, 1, 2))) {
            BlockState s = level.getBlockState(pos);
            if (s.is(Blocks.CRACKED_STONE_BRICKS) || s.is(Blocks.STONE_BRICK_SLAB) || s.is(Blocks.COBBLESTONE_SLAB) || s.is(Blocks.COBBLESTONE)) {
                STONES.add(pos.immutable());
                STONE_STATES.add(s);
            }
        }
    }

    /** What Peter shouts, over his head: on his way in, as he lands, and with the breach open. */
    private static String shout(LastDayFinale.Rescue r, float t) {
        float u = t - r.start();
        if (u >= 20 && u < LastDayFinale.Rescue.TALK - 4) return "prologue.heroesevolved.peter_hold_on";
        if (u >= LastDayFinale.Rescue.LAND - 4 && u < LastDayFinale.Rescue.OPEN) return "prologue.heroesevolved.peter_carry";
        if (u >= LastDayFinale.Rescue.OPEN && u < LastDayFinale.Rescue.OPEN + 120
                || u >= LastDayFinale.Rescue.OPEN + 240 && u % 300 < 80) return "prologue.heroesevolved.peter_go";
        return null;
    }

    /** Words over someone's head, as a speech bubble draws them (shouts bold and red). */
    private static void words(String key, Vec3 at, Vec3 cam, PoseStack pose, MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        Component text = Component.translatable(key).withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        Font font = mc.font;
        pose.pushPose();
        pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(0.015F, -0.015F, 0.015F);
        font.drawInBatch(text, -font.width(text) / 2F, 0, 0xFFFFFFFF, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL,
                0xA0101418, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    // ------------------------------------------------------------------
    // The people and the stone, as models
    // ------------------------------------------------------------------

    private static StoryActorEntity actor(ClientLevel level, Role role) {
        StoryActorEntity a = new StoryActorEntity(ModEntities.STORY_ACTOR.get(), level);
        a.role(role);
        return a;
    }

    /** Draws Peter, Sylar and Ted where the script has them, the chunks in flight, and the stone coming down. */
    static void render(Vec3 cam, float partial, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        if (!live()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (actorsOf != level) {
            actorsOf = level;
            peter = actor(level, Role.PETER);
            sylar = actor(level, Role.SYLAR);
            ted = actor(level, Role.TED);
            com.jayptucker.heroesevolved.gui.screen.DialogueScreen.STAND_INS.put(LastDayFight.Snatch.PORTRAIT, () -> sylar);
            com.jayptucker.heroesevolved.gui.screen.DialogueScreen.STAND_INS.put(LastDayFinale.Rescue.PORTRAIT, () -> peter);
        }
        float lt = since(partial), t = fight(lt);
        // While Peter talks to us from over the stone, he looks at us.
        LastDayFinale.Rescue.listener = mc.gameRenderer.getMainCamera().getPosition();
        LastDayFight.Facades f = IntroScene.facades;
        LastDayFight.Snatch sn = IntroScene.snatch;
        boolean snatching = sn.playing(lt);
        LastDayFinale.Rescue r = IntroScene.rescue;
        LastDayFinale.Finale fin = IntroScene.finale;
        boolean rescuing = r.on() && lt >= r.start(), ending = fin.on() && lt >= fin.start();
        // Ted, on his knees in the light, shaking with it, until he goes off.
        tedGlow = !ending || fin.c(lt) < LastDayFinale.Finale.DETONATE;
        if (tedGlow) {
            // In the film's shot of him, his last six seconds (forced up, staggering, folded round the light, thrown open).
            boolean surging = ending && fin.c(lt) >= LastDayFinale.Finale.TED;
            place(ted, LastDayFight.TED, LastDayFight.TED.add(0, 1, 5), surging ? StoryActorEntity.Pose.SURGE : StoryActorEntity.Pose.GLOW, lt);
            draw(ted, cam, partial, pose, buffers, level);
        }
        // Peter is black with the fight's soot and bleeding once it's over.
        Role worn = t >= LastDayFight.LAND || rescuing ? Role.PETER_WORN : Role.PETER;
        if (peter.role() != worn) peter.role(worn);
        if (rescuing) {
            float u = lt - r.start();
            if (stonesFor != r.start() && u < LastDayFinale.Rescue.LIFT) readStones(level, r);
            if (!ending) {
                Vec3 p = r.peter(lt), before = r.peter(lt - 1);
                place(peter, p, flying(p, before) ? null : r.peterLook(lt), r.peterPose(lt), lt, before);
                draw(peter, cam, partial, pose, buffers, level);
                String said = shout(r, lt);
                if (said != null) words(said, p.add(0, 2.35, 0), cam, pose, buffers);
            }
            // The stone coming up off him in Peter's grip, turning, and flung out over the road.
            if (stonesFor == r.start()) {
                var blocks = mc.getBlockRenderer();
                for (int i = 0; i < STONES.size(); i++) {
                    Vec3 cell = Vec3.atCenterOf(STONES.get(i)), at = r.stone(lt, cell, i);
                    if (at == null) continue;
                    float spin = r.stoneTurn(lt, i);
                    pose.pushPose();
                    pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
                    pose.mulPose(Axis.of(new org.joml.Vector3f(Canvas.hash(61, i) - .5F, 1, Canvas.hash(67, i) - .5F).normalize()).rotation(spin));
                    pose.translate(-0.5, -0.5, -0.5);
                    blocks.renderSingleBlock(STONE_STATES.get(i), pose, buffers, LevelRenderer.getLightColor(level, BlockPos.containing(at)),
                            OverlayTexture.NO_OVERLAY);
                    pose.popPose();
                }
            }
            buffers.endBatch();
            return;
        }
        if (ending) { buffers.endBatch(); return; }
        Vec3 p = peterAt(lt, f), s = sylarAt(lt, f);
        if (p != null) {
            Vec3 before = peterAt(lt - 1, f);
            Vec3 look = snatching ? (s != null ? s.add(0, 1, 0) : null) : LastDayFight.peterLook(t, f);
            place(peter, p, flying(p, before) ? null : look, snatching ? sn.peterPose(lt) : LastDayFight.peterPose(t), lt, before);
            draw(peter, cam, partial, pose, buffers, level);
        }
        if (s != null) {
            Vec3 before = sylarAt(lt - 1, f);
            if (before == null) before = s;
            Entity victim = snatching ? level.getEntity(sn.victim()) : null;
            Vec3 look = victim != null ? victim.getEyePosition() : p != null ? p.add(0, 1, 0) : LastDayFight.TED;
            place(sylar, s, flying(s, before) ? null : look, snatching ? sn.sylarPose(lt) : LastDayFight.sylarPose(t), lt, before);
            draw(sylar, cam, partial, pose, buffers, level);
        }
        for (int which = 0; which < 2; which++) {
            Vec3 c = LastDayFight.chunk(which, t, f);
            if (c != null) chunk(c, which, t, cam, pose, buffers, level);
            int hit = which == 0 ? LastDayFight.RUBBLE_EAST : LastDayFight.RUBBLE_WEST;
            float since = t - hit;
            if (since >= 0 && since < LastDayFight.FALL + 2) falling(LastDayFight.impact(which, f), which, since, cam, pose, buffers, level);
        }
        // Brick blown out of the wall Peter hit, and the road thrown up round Sylar.
        float crashed = t - LastDayFight.HURLED;
        if (crashed >= 0 && crashed < 36) thrown(f.crash(), new Vec3(-1, 0.2, 0), crashed, 22, 0.55F, Blocks.BRICKS.defaultBlockState(), 7, cam, pose, buffers, level);
        float cratered = t - LastDayFight.CRATER;
        if (cratered >= 0 && cratered < 40)
            thrown(LastDayFight.CRATER_AT.add(0, 0.6, 0), new Vec3(0, 1, 0), cratered, 30, 0.7F, Blocks.GRAY_CONCRETE.defaultBlockState(), 13, cam, pose, buffers, level);
        buffers.endBatch();
    }

    /**
     * Pieces of stone flung from {@code from}, mostly along {@code out}, on arcs that fall back to the street and lie there
     * a moment (the server puts down the real rubble).
     */
    private static void thrown(Vec3 from, Vec3 out, float since, int count, float speed, BlockState state, int seed, Vec3 cam,
                               PoseStack pose, MultiBufferSource buffers, ClientLevel level) {
        var blocks = Minecraft.getInstance().getBlockRenderer();
        double floor = CityGrid.STREET_Y + 0.6;
        for (int i = 0; i < count; i++) {
            float h1 = Canvas.hash(seed, i), h2 = Canvas.hash(seed + 3, i), h3 = Canvas.hash(seed + 5, i);
            Vec3 v = out.add((h1 - 0.5) * 1.6, (h2 - 0.2) * 1.2, (h3 - 0.5) * 1.6).normalize().scale(speed * (0.5 + h2));
            double x = from.x + v.x * since, z = from.z + v.z * since, y = from.y + v.y * since - 0.04 * since * since;
            boolean down = y <= floor;
            if (down) y = floor;
            float size = 0.22F + 0.4F * h3 * h3;
            pose.pushPose();
            pose.translate(x - cam.x, y - cam.y, z - cam.z);
            if (!down) pose.mulPose(Axis.of(new org.joml.Vector3f(h1 - 0.5F, h2, h3 - 0.5F).normalize()).rotation(since * (0.3F + h1)));
            pose.scale(size, size, size);
            pose.translate(-0.5, -0.5, -0.5);
            blocks.renderSingleBlock(i % 5 == 0 ? Blocks.COBBLESTONE.defaultBlockState() : state, pose, buffers,
                    LevelRenderer.getLightColor(level, BlockPos.containing(x, y, z)), OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    /**
     * Peter in the street, drawn through the hall's mouth of his breach (its far side, carried through to {@code eye})
     * while he holds it open for them.
     */
    static void farPeter(Vec3 eye, float partial, PoseStack pose, MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        if (!live() || peter == null || mc.level == null || actorsOf != mc.level) return;
        LastDayFinale.Rescue r = IntroScene.rescue;
        LastDayFinale.Finale fin = IntroScene.finale;
        float lt = since(partial);
        if (!r.on() || lt < r.start() || fin.on() && lt >= fin.start()) return;
        Vec3 p = r.peter(lt), before = r.peter(lt - 1);
        // Only what lies beyond the street's mouth from where the eye comes through it.
        if ((p.z - r.entry().z) * (eye.z - r.entry().z) >= 0) return;
        place(peter, p, flying(p, before) ? null : r.peterLook(lt), r.peterPose(lt), lt, before);
        draw(peter, eye, partial, pose, buffers, mc.level);
    }

    private static boolean flying(Vec3 now, Vec3 before) { return before != null && now.distanceToSqr(before) > 0.04; }

    private static void place(StoryActorEntity a, Vec3 at, Vec3 look, StoryActorEntity.Pose pose, float t) { place(a, at, look, pose, t, at); }

    /** Puts a stand-in where the script says, facing along its flight (lying into it) or toward {@code look}. */
    private static void place(StoryActorEntity a, Vec3 at, Vec3 look, StoryActorEntity.Pose pose, float t, Vec3 before) {
        Vec3 aim = look == null ? at.subtract(before) : look.subtract(at);
        float yaw = a.getYRot(), pitch = 0;
        if (aim.lengthSqr() > 1e-6) {
            yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
            if (look == null) pitch = (float) -Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance()));
        }
        a.setPos(at.x, at.y, at.z);
        a.xo = a.xOld = at.x; a.yo = a.yOld = at.y; a.zo = a.zOld = at.z;
        a.setYRot(yaw); a.yRotO = yaw;
        a.setYBodyRot(yaw); a.yBodyRotO = yaw;
        a.setYHeadRot(yaw); a.yHeadRotO = yaw;
        a.setXRot(pitch); a.xRotO = pitch;
        a.tickCount = (int) t;
        if (a.pose() != pose) a.pose(pose);
    }

    private static void draw(StoryActorEntity a, Vec3 cam, float partial, PoseStack pose, MultiBufferSource buffers, ClientLevel level) {
        if (a.position().distanceToSqr(cam) > 240 * 240) return;
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(a.position().add(0, 1, 0)));
        Careful.draw(a, pose, buffers, to -> Minecraft.getInstance().getEntityRenderDispatcher().render(a, a.getX() - cam.x, a.getY() - cam.y, a.getZ() - cam.z, a.getYRot(),
                partial, pose, to, light));
    }

    /** A chunk of facade, a few blocks of it held together, turning as it flies. */
    private static void chunk(Vec3 at, int which, float t, Vec3 cam, PoseStack pose, MultiBufferSource buffers, ClientLevel level) {
        var blocks = Minecraft.getInstance().getBlockRenderer();
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(at));
        int tear = which == 0 ? LastDayFight.TEAR_1 : LastDayFight.TEAR_2;
        float spin = (t - tear) * (which == 0 ? 9 : -11);
        int[][] parts = {{0, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, 0, 1}, {1, 1, 0}, {0, -1, 0}, {-1, 0, 1}, {1, 0, 1}, {0, 1, 1}};
        pose.pushPose();
        pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
        pose.scale(1.25F, 1.25F, 1.25F);
        pose.mulPose(Axis.YP.rotationDegrees(spin * 0.7F));
        pose.mulPose(Axis.XP.rotationDegrees(spin));
        for (int[] q : parts) {
            pose.pushPose();
            pose.translate(q[0] * 0.95 - 0.5, q[1] * 0.95 - 0.5, q[2] * 0.95 - 0.5);
            blocks.renderSingleBlock(q[1] == 1 && which == 0 ? Blocks.GLASS.defaultBlockState() : chunkStone[which], pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Stone and glass coming down off the facade onto the sidewalk below, in the moments before it lands. */
    private static void falling(Vec3 from, int which, float since, Vec3 cam, PoseStack pose, MultiBufferSource buffers, ClientLevel level) {
        var blocks = Minecraft.getInstance().getBlockRenderer();
        double sidewalk = which == 0 ? 9.5 : -1.5, floor = CityGrid.STREET_Y + 1;
        for (int i = 0; i < 14; i++) {
            float h1 = Canvas.hash(97 + which, i), h2 = Canvas.hash(131 + which, i), h3 = Canvas.hash(173 + which, i);
            double x0 = from.x + (which == 0 ? -0.4 : 0.4), y0 = from.y + (h1 - 0.5) * 2, z0 = from.z + (h2 - 0.5) * 3;
            double x1 = sidewalk + (h3 - 0.5) * 2.4, z1 = from.z + (h2 - 0.5) * 7;
            float k = Mth.clamp(since / LastDayFight.FALL, 0, 1);
            double y = Math.max(floor, y0 + (floor - y0) * k * k);
            Vec3 at = new Vec3(Mth.lerp(k, x0, x1), y, Mth.lerp(k, z0, z1));
            float size = i % 3 == 0 ? 0.55F : 0.35F;
            BlockState state = i % 4 == 1 ? Blocks.GLASS.defaultBlockState() : chunkStone[which == 0 ? 1 : 0];
            pose.pushPose();
            pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
            pose.mulPose(Axis.of(new org.joml.Vector3f(h1 - 0.5F, h2 - 0.5F, h3 - 0.5F).normalize()).rotation(since * (0.4F + h1)));
            pose.scale(size, size, size);
            pose.translate(-0.5, -0.5, -0.5);
            blocks.renderSingleBlock(state, pose, buffers, LevelRenderer.getLightColor(level, BlockPos.containing(at)), OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------
    // Drawn on the canvas: trails, Ted's waves, the crash in the tower
    // ------------------------------------------------------------------

    /** Whether Ted has been drawn (his own halo then hugs him, so his shape reads inside the light from far off). */
    private static boolean tedGlow;

    public static void drawLive(Canvas c) {
        // The Space-Time vision's held moment draws only the film's own art (the breach, the held time round Peter).
        if (!live()) { if (IntroScene.isStill()) LastDayCinematic.drawLive(c); return; }
        float lt = since(c.partial()), t = fight(lt);
        LastDayFight.Facades f = IntroScene.facades;
        // Sylar's grip on whoever he has taken: his power from his hand to their throat, writhing.
        LastDayFight.Snatch sn = IntroScene.snatch;
        if (sn.gripping(lt) && c.glow()) {
            Vec3 s = sylarAt(lt, f);
            Entity victim = Minecraft.getInstance().level.getEntity(sn.victim());
            Vec3 neck = victim != null ? victim.getPosition(c.partial()).add(0, victim.getBbHeight() * 0.86, 0) : sn.held(lt, f).add(0, 1.55, 0);
            if (s != null) {
                float k = sn.choke(lt);
                Vec3 hand = s.add(0, 1.35, 0).add(neck.subtract(s.add(0, 1.35, 0)).normalize().scale(0.6));
                int n = 8;
                Vec3[] pts = new Vec3[n];
                float[] width = new float[n], alpha = new float[n];
                for (int i = 0; i < n; i++) {
                    float a = i / (float) (n - 1);
                    double wob = Math.sin(lt * 0.7 + i * 1.3) * 0.12 * Math.sin(a * Math.PI);
                    pts[i] = hand.lerp(neck, a).add(wob, Math.cos(lt * 0.6 + i) * 0.1 * Math.sin(a * Math.PI), wob);
                    width[i] = 0.08F + 0.06F * k;
                    alpha[i] = 0.55F + 0.3F * k;
                }
                c.ribbon(pts, width, Canvas.rgb(0x9A7CFF), alpha);
                c.glow(neck, 0.7F + 0.3F * k, Canvas.rgb(0x9A7CFF), 0.45F + 0.25F * k);
                c.ring(neck.add(0, -0.1, 0), Canvas.UP, 0.32F, 0.05F, 0, Mth.TWO_PI, Canvas.rgb(0xC9B8FF), 0.5F + 0.3F * k);
            }
        }
        // Ted burns where he kneels: a white-hot halo close round him, pulsing, so you can see him from the market.
        if (tedGlow && c.glow()) {
            float pulse = 0.85F + 0.15F * Mth.sin(lt * 0.4F);
            Vec3 chest = LastDayFight.TED.add(0, 0.8, 0);
            c.glow(chest, 1.4F * pulse, WHITE_HOT, 0.85F);
            c.glow(chest, 3.2F * pulse, HEAT, 0.45F);
            c.ring(LastDayFight.TED.add(0, 0.05, 0), Canvas.UP, 1.6F + 0.3F * pulse, 0.5F, 0, Mth.TWO_PI, HEAT, 0.6F);
        }
        // The chunks in Sylar's grip: dust streaming off them, his hold glowing round them.
        for (int which = 0; which < 2; which++) {
            Vec3 at = LastDayFight.chunk(which, t, f), before = LastDayFight.chunk(which, t - 2, f);
            if (at == null) continue;
            if (c.glow()) c.glow(at, 2.2F, Canvas.rgb(0x9A7CFF), 0.35F);
            if (c.soft() && before != null && at.distanceToSqr(before) > 0.5)
                for (int i = 0; i < 4; i++) {
                    Vec3 puff = before.lerp(at, i / 4.0);
                    c.cloud(puff, 0.9F + i * 0.2F, 0.7F, 0.9F + i * 0.2F, 90 + i, t * 0.05F, 0.4F, Shades.smoke(c, DUST, 0));
                }
        }
        // The way each has come: pale condensation behind Peter, dark smoke behind Sylar.
        trail(c, lt, f, true);
        trail(c, lt, f, false);
        // Sylar shows himself: dark smoke unrolling round him.
        float shows = t - LastDayFight.SYLAR_IN;
        if (shows >= 0 && shows < 40 && c.soft()) {
            Vec3 s = SkyFight.sylarStart(LastDayFight.PLAZA, 0).add(0, 0.9, 0);
            float fade = 1 - shows / 40;
            for (int i = 0; i < 5; i++) {
                float r = 0.8F + shows * 0.05F + i * 0.2F;
                c.cloud(s.add((Canvas.hash(5, i) - 0.5) * 2, (Canvas.hash(7, i) - 0.5) * 2, (Canvas.hash(9, i) - 0.5) * 2), r, r * 0.8F, r, i,
                        shows * 0.02F, 0.6F * fade, Shades.smoke(c, SMOKE, 0));
            }
        }
        // Sylar into the tower: a flash, then dust rolling out of the hole.
        float crash = t - LastDayFight.TOWER;
        if (crash >= 0 && crash < 100) tower(c, LastDayFight.PLAZA.impactGuess(), crash);
        // Dust rolling out of the wall Peter was smashed into, and up out of the crater, slow to settle.
        float wall = t - LastDayFight.HURLED;
        if (wall >= 0 && wall < 160) plume(c, f.crash(), new Vec3(-1, -0.4, 0), wall, 160, 1);
        float road = t - LastDayFight.CRATER;
        if (road >= 0 && road < 220) plume(c, LastDayFight.CRATER_AT.add(0, 1.5, 0), new Vec3(0, 1.6, 0), road, 220, 0.9F);
        // Lightning crawling over Peter while he drives a bolt out of both palms.
        if (t >= LastDayFight.CLASH && t < LastDayFight.CLASH + 10 && c.glow()) {
            Vec3 p = LastDayFight.peter(t, f);
            if (p != null) for (int i = 0; i < 3; i++)
                c.bolt(p.add(0, 1.2, 0), p.add((Canvas.hash(41, i + (int) t) - 0.5) * 2, 0.4 + Canvas.hash(43, i + (int) t) * 1.4,
                        (Canvas.hash(47, i + (int) t) - 0.5) * 2), (int) t * 3 + i, 0.25F, 0.03F, Canvas.rgb(0xBFE4FF), 0.8F);
        }
        // Peter in his dive into the light.
        if (t > LastDayFight.DIVE && t < LastDayFight.LAND + 6 && c.glow()) {
            Vec3 p = LastDayFight.peter(t, f);
            if (p != null) c.glow(p.add(0, 0.9, 0), 1.8F, CORE, 0.5F);
        }
        // Ted's waves.
        for (int i = 0; i < PrologueTimeline.PULSES.length; i++) {
            float age = lt - PrologueTimeline.PULSES[i];
            if (age >= 0 && age < PrologueTimeline.PULSE_TICKS + 14) pulse(c, age, PrologueTimeline.pulseReach(i), PrologueTimeline.pulsePower(i), i);
        }
        float wave = lt - PrologueTimeline.WAVE;
        if (wave >= 0 && wave < 200) bigWave(c, wave);
        rescueLive(c, lt);
        LastDayCinematic.drawLive(c);
    }

    /** Peter's hold on the stone (his power from both hands to every piece) and the breach he tears open, both mouths. */
    private static void rescueLive(Canvas c, float lt) {
        LastDayFinale.Rescue r = IntroScene.rescue;
        LastDayFinale.Finale fin = IntroScene.finale;
        if (!r.on() || lt < r.start() || fin.on() && lt >= fin.start()) return;
        float u = lt - r.start();
        // Flying in, and gliding down to stand guard: Flight's wake on him, as on any flyer.
        if (u < LastDayFinale.Rescue.FLY + 2 || u >= LastDayFinale.Rescue.THROW + 8 && u < LastDayFinale.Rescue.LAND) {
            Vec3 now = r.peter(lt), velocity = r.peter(lt + .5F).subtract(r.peter(lt - .5F));
            com.jayptucker.heroesevolved.client.effects.setpiece.FlightArt.scriptedWake(c, now.add(0, 0.9, 0), velocity, lt);
        }
        if (c.glow() && u >= LastDayFinale.Rescue.LIFT - 4 && u < LastDayFinale.Rescue.THROW + 4 && stonesFor == r.start()) {
            float k = Mth.clamp((u - LastDayFinale.Rescue.LIFT + 4) / 6, 0, 1) * (u > LastDayFinale.Rescue.THROW ? 1 - (u - LastDayFinale.Rescue.THROW) / 4 : 1);
            Vec3 hand = r.peter(lt).add(0, 1.3, 0);
            for (int i = 0; i < STONES.size(); i++) {
                Vec3 at = r.stone(lt, Vec3.atCenterOf(STONES.get(i)), i);
                if (at == null) continue;
                int n = 6;
                Vec3[] pts = new Vec3[n];
                float[] width = new float[n], alpha = new float[n];
                for (int j = 0; j < n; j++) {
                    float a = j / (float) (n - 1);
                    double wob = Math.sin(lt * 0.5 + i * 1.7 + j) * 0.08 * Math.sin(a * Math.PI);
                    pts[j] = hand.lerp(at, a).add(wob, wob * 0.5, -wob);
                    width[j] = 0.05F;
                    alpha[j] = 0.45F * k;
                }
                c.ribbon(pts, width, PETER_HOLD, alpha);
                c.glow(at, 0.85F, PETER_HOLD, 0.3F * k);
            }
            c.glow(hand, 0.5F, PETER_CORE, 0.6F * k);
        }
        // Torn open from his palm, as a viber opens one: Vibe's own blast from his hand into the street mouth, from the
        // moment his arm comes up level until the breach is open.
        float blast = Mth.clamp((u - LastDayFinale.Rescue.OPEN_FROM - 1) / 2, 0, 1) * (1 - Mth.clamp((u - LastDayFinale.Rescue.OPEN) / 6, 0, 1));
        if (blast > 0)
            com.jayptucker.heroesevolved.client.effects.setpiece.VibeArt.scriptedBlast(c, peterPalm(r, lt), LastDayFinale.mouth(r.entry()),
                    blast, lt, 7);
        float open = r.open(lt);
        if (open > 0.001F) {
            float time = lt;
            com.jayptucker.heroesevolved.client.effects.setpiece.VibeArt.scriptedBreach(c, LastDayFinale.mouth(r.entry()), new Vec3(0, 0, 1),
                    LastDayFinale.BREACH_W, LastDayFinale.BREACH_H, open, 1, time);
            com.jayptucker.heroesevolved.client.effects.setpiece.VibeArt.scriptedBreach(c, LastDayFinale.mouth(r.exit()), new Vec3(0, 0, 1),
                    LastDayFinale.BREACH_W, LastDayFinale.BREACH_H, open, 1, time);
        }
    }

    /**
     * Peter's right palm while he tears the breach open (the aim's right arm held level along his look at the street
     * mouth): his shoulder, 1.3 up and a quarter block to his right, and an arm's length on toward the mouth.
     */
    private static Vec3 peterPalm(LastDayFinale.Rescue r, float lt) {
        Vec3 feet = r.peter(lt), look = r.peterLook(lt).subtract(feet).multiply(1, 0, 1);
        Vec3 forward = look.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        Vec3 shoulder = feet.add(0, 1.3, 0).add(right.scale(0.24));
        return shoulder.add(LastDayFinale.mouth(r.entry()).subtract(shoulder).normalize().scale(0.62));
    }

    private static void trail(Canvas c, float t, LastDayFight.Facades f, boolean isPeter) {
        if (isPeter ? !c.glow() : !c.soft()) return;
        int n = 12;
        Vec3[] points = new Vec3[n];
        float[] width = new float[n], alpha = new float[n];
        for (int i = 0; i < n; i++) {
            Vec3 at = isPeter ? peterAt(t - i * 0.8F, f) : sylarAt(t - i * 0.8F, f);
            if (at == null) return;
            points[i] = at.add(0, 0.9, 0);
            float k = 1 - i / (float) n;
            width[i] = 0.18F + 0.45F * k;
            alpha[i] = (isPeter ? 0.5F : 0.55F) * k;
        }
        // Only while they're really moving: no smear while they hover.
        if (points[0].distanceTo(points[n - 1]) < 2) return;
        c.ribbon(points, width, isPeter ? VAPOR : SMOKE, alpha);
    }

    /** A flash where it hit, then dust rolling out along {@code out}, swelling, drifting down and thinning over {@code life}. */
    private static void plume(Canvas c, Vec3 at, Vec3 out, float since, float life, float size) {
        if (c.glow() && since < 8) c.glow(at, (3 + since) * size, CORE, 1 - since / 8);
        if (!c.soft()) return;
        float fade = Mth.clamp(1 - since / life, 0, 1), grow = Mth.clamp(since / 26, 0, 1);
        for (int i = 0; i < 7; i++) {
            float h = Canvas.hash(53, i);
            Vec3 puff = at.add(out.scale(1.2 + i * 0.8 * grow)).add((h - 0.5) * 3, -since * 0.012 + (Canvas.hash(59, i) - 0.3) * 1.5,
                    (Canvas.hash(61, i) - 0.5) * 3);
            float r = (1 + 2.8F * grow + i * 0.25F) * size;
            c.cloud(puff, r, r * 0.8F, r, 140 + i, since * 0.008F, 0.6F * fade, Shades.smoke(c, DUST, 0));
        }
    }

    private static void tower(Canvas c, Vec3 impact, float since) {
        if (c.glow() && since < 12) c.glow(impact, 4 + since, CORE, 1 - since / 12);
        if (c.soft()) {
            float fade = Mth.clamp(1 - since / 100, 0, 1), grow = Mth.clamp(since / 30, 0, 1);
            for (int i = 0; i < 5; i++) {
                Vec3 at = impact.add(1.5 + i * 0.9, -since * 0.03 - i * 0.6, (i - 2) * 0.8);
                float r = 1.2F + 2.6F * grow + i * 0.3F;
                c.cloud(at, r, r * 0.8F, r, i, since * 0.01F, 0.55F * fade, Shades.smoke(c, DUST, 0));
            }
        }
    }

    private static float out(float x) { x = Mth.clamp(x, 0, 1); return 1 - (1 - x) * (1 - x) * (1 - x); }

    /** One of Ted's small waves: a hot ring racing out over the avenue, a sickly one behind it, a dome of haze over it. */
    private static void pulse(Canvas c, float age, float reach, float power, int seed) {
        Vec3 o = new Vec3(IntroBlast.CENTER.x, CityGrid.STREET_Y + 1.06, IntroBlast.CENTER.z);
        float front = reach * out(age / PrologueTimeline.PULSE_TICKS);
        float fade = 1 - Canvas.smooth(PrologueTimeline.PULSE_TICKS * 0.55F, PrologueTimeline.PULSE_TICKS + 14, age);
        if (c.glow()) {
            if (age < 4) c.glow(o.add(0, 1.2, 0), 2 + 5 * power, WHITE_HOT, 0.9F * (1 - age / 4) * power);
            c.ring(o, Canvas.UP, front, 0.25F + 0.6F * power, 0, Mth.TWO_PI, WHITE_HOT, 0.85F * fade * (0.4F + 0.6F * power));
            c.ring(o, Canvas.UP, front * 1.03F, 0.9F + 1.6F * power, 0, Mth.TWO_PI, HEAT, 0.4F * fade);
            if (age > 2) c.ring(o.add(0, 0.02, 0), Canvas.UP, front * 0.86F, 0.4F, 0, Mth.TWO_PI, TOXIC, 0.5F * fade);
            for (int i = 0; i < 6; i++) {
                float ang = (i + Canvas.hash(seed, i)) * Mth.TWO_PI / 6, len = front * (0.35F + 0.4F * Canvas.hash(seed, i + 9));
                c.bolt(o, o.add(Mth.cos(ang) * len, 0, Mth.sin(ang) * len), seed * 7 + i, 0.4F, 0.05F, EMBER, 0.55F * fade * power);
            }
        }
        if (c.soft()) {
            float dome = 1 - Canvas.smooth(PrologueTimeline.PULSE_TICKS * 0.4F, PrologueTimeline.PULSE_TICKS, age);
            c.shell(o, front, front * (0.25F + 0.25F * power), front, Mth.HALF_PI, HAZE, 0.25F * power * dome, 0.05F, Canvas.PLAIN, 0);
            wall(c, o, front, 8 + 26 * power, HAZE, 0.26F * power * fade);
            wall(c, o, front * 0.97F, 3 + 4 * power, DUST, 0.35F * power * fade);
        }
        if (c.glow()) wall(c, o, front, 5 + 14 * power, HEAT, 0.12F * power * fade);
    }

    /**
     * The big wave: the light whites out, then a wall of pressure and dust crosses the whole city, a burning ring under
     * it, bright where it is, faint far round the other side of it.
     */
    private static void bigWave(Canvas c, float age) {
        Vec3 o = new Vec3(IntroBlast.CENTER.x, CityGrid.STREET_Y + 1.08, IntroBlast.CENTER.z);
        float front = PrologueTimeline.front(age);
        float fade = 1 - Canvas.smooth(120, 200, age);
        if (c.glow()) {
            if (age < 10) c.glow(o.add(0, 6, 0), 20 + age * 8, WHITE_HOT, 1 - age / 10);
            c.ring(o, Canvas.UP, front, 1.8F, 0, Mth.TWO_PI, WHITE_HOT, 0.95F * fade);
            c.ring(o, Canvas.UP, front * 1.02F, 6F, 0, Mth.TWO_PI, HEAT, 0.55F * fade);
            c.ring(o.add(0, 0.03, 0), Canvas.UP, front * 0.9F, 2.2F, 0, Mth.TWO_PI, TOXIC, 0.45F * fade);
            // The pressure front itself: a bright sheet of compressed air, then the heat behind it.
            wall(c, o, front + 1.5F, 60, WHITE_HOT, 0.35F * fade);
            wall(c, o, front * 0.985F, 44, HEAT, 0.3F * fade);
        }
        if (c.solid()) flung(c, o, front, age);
        if (c.soft()) {
            // A wall of dust and debris as high as the towers, thickest at the street.
            wall(c, o, front * 0.99F, 70, HAZE, 0.42F * fade);
            wall(c, o, front * 0.975F, 26, DUST, 0.75F * fade);
            Vec3 cam = c.camera();
            double toCam = Math.atan2(cam.z - o.z, cam.x - o.x);
            int n = 40;
            for (int i = -n / 2; i <= n / 2; i++) {
                double ang = toCam + i * 0.035 * Math.max(0.3, 120 / Math.max(front, 20));
                for (int layer = 0; layer < 3; layer++) {
                    Vec3 at = o.add(Math.cos(ang) * (front - layer * 2.5), 1.5 + layer * 5.5, Math.sin(ang) * (front - layer * 2.5));
                    if (at.distanceToSqr(cam) > 160 * 160) continue;
                    float size = 3.2F + 2.4F * Canvas.hash(13 + layer, i + 20) + age * 0.03F;
                    c.cloud(at, size * 1.7F, size * 1.2F, size * 1.7F, 60 + i + layer * 50, (float) ang + age * 0.02F,
                            0.7F * fade * (1 - layer * 0.2F), Shades.smoke(c, DUST, 0));
                }
            }
        }
    }

    private static final float[][] GRIT = {Canvas.rgb(0x6E6A64), Canvas.rgb(0x8C8378), Canvas.rgb(0x4A4642), Canvas.rgb(0xA89A86), Canvas.rgb(0x5C3A26)};

    /**
     * Debris the front throws ahead of it near you: stone, brick and splinters tumbling out of the dust and skipping along
     * the street, carried a few blocks past where you stand.
     */
    private static void flung(Canvas c, Vec3 o, float front, float age) {
        Vec3 cam = c.camera();
        if (Math.abs(IntroBlast.distance(cam.x, cam.z) - front) > 70) return;
        double toCam = Math.atan2(cam.z - o.z, cam.x - o.x);
        for (int i = 0; i < 90; i++) {
            float h1 = Canvas.hash(301, i), h2 = Canvas.hash(307, i), h3 = Canvas.hash(311, i), h4 = Canvas.hash(313, i);
            double ang = toCam + (h1 - 0.5) * Math.min(1.2, 60 / Math.max(front, 20));
            // Each piece rides a little behind or ahead of the front, rising and falling as it's carried.
            float r = front + 3 - h2 * 12;
            float life = (age * 0.6F + h3 * 10) % 10;
            float y = 0.3F + h4 * h4 * 16 * Mth.sin(life / 10 * Mth.PI);
            Vec3 at = o.add(Math.cos(ang) * r, y, Math.sin(ang) * r);
            if (at.distanceToSqr(cam) > 70 * 70) continue;
            float size = 0.12F + 0.42F * h3 * h3;
            float spin = (age + h1 * 20) * (0.3F + h2);
            c.box(at, size, size * (0.5F + h4), size * (0.6F + h1 * 0.6F), spin, spin * 0.7F, spin * 0.4F, GRIT[i % GRIT.length], 1);
        }
    }

    /** An upright band of haze round ground zero at {@code radius}, only the arc facing the camera, fading upward. */
    private static void wall(Canvas c, Vec3 o, float radius, float height, float[] col, float alpha) {
        if (alpha <= 0.004F || radius < 1) return;
        Vec3 cam = c.camera();
        double toCam = Math.atan2(cam.z - o.z, cam.x - o.x);
        int n = 48;
        double span = Math.min(Math.PI, 160 / Math.max(radius, 1) + 0.3);
        for (int i = 0; i < n; i++) {
            double a0 = toCam - span + 2 * span * i / n, a1 = toCam - span + 2 * span * (i + 1) / n;
            Vec3 p0 = o.add(Math.cos(a0) * radius, -0.5, Math.sin(a0) * radius), p1 = o.add(Math.cos(a1) * radius, -0.5, Math.sin(a1) * radius);
            Vec3 q0 = p0.add(0, height, 0), q1 = p1.add(0, height, 0);
            float edge0 = (float) (1 - Math.abs(i - n / 2F) / (n / 2F)), edge1 = (float) (1 - Math.abs(i + 1 - n / 2F) / (n / 2F));
            float a = alpha * Mth.sqrt(edge0), b = alpha * Mth.sqrt(edge1);
            c.tri(p0, p1, q1, col, a, b, 0);
            c.tri(p0, q1, q0, col, a, 0, 0);
        }
    }
}
