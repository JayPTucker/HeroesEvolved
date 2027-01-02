package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.BreachViewClient;
import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.Canvas;
import com.jayptucker.heroesevolved.client.effects.setpiece.Shades;
import com.jayptucker.heroesevolved.entity.client.StoryActorRenderer;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.ArrayList;
import java.util.List;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;

/**
 * The Last Day's cinematic, about a minute long, for everyone once the last of them is through Peter's breach
 * ({@link Finale}: the timing, the places, the shots and what's said, shared with the server). The camera cuts between the
 * stasis hall and the street on the finale's own clock; letterbox bars; two lines of Claire's. Ted's light swelling until
 * he goes off, under a white flash; the city from high above as the blast spreads over it. Peter on one knee holding
 * the blast back, time slowed round him (rings and frozen dust); the front taking people in the street, who come apart
 * and char and blow away; the hall watching through the breach, slowed with the street; Peter up and going for the breach; Sylar out of
 * nowhere with Hiro Nakamura's sword; time back, the breach shut, the shockwave through it. Then the player's own eyes,
 * thrown into the wall, and the dark (the server's).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LastDayCinematic {
    private static final float[] SLOW = Canvas.rgb(0xE8A43C), SLOW_CORE = Canvas.rgb(0xFFD27A), EMBER = Canvas.rgb(0xFF6A1C),
            ASH = Canvas.rgb(0x2E2824), WHITE = Canvas.rgb(0xFFF6E6), HEAT = Canvas.rgb(0xFF9A3C), DUST = Canvas.rgb(0x9A968E);

    private static StoryActorEntity peter, sylar, claire, noah;
    /** Sylar with his hand on Claire, in the film of a world where he took her (Finale.thiefShown). */
    private static StoryActorEntity thief;
    private static com.jayptucker.heroesevolved.story.actor.CivilianEntity runner, pairA, pairB;
    private static ClientLevel actorsOf;
    private static CameraType before;
    private static int playedFor = Integer.MIN_VALUE, played;

    private LastDayCinematic() {}

    /** The finale, if one is playing for this client now. */
    private static Finale finale() { return IntroScene.finale; }

    /** Ticks into the cinematic, or -1 when none is playing. */
    static float c(float partial) {
        Finale f = finale();
        float since = IntroScene.sinceLight(partial);
        return IntroScene.prologue && f.playing(since) ? f.c(since) : -1;
    }

    /** Whether the cinematic is playing (and the scene's own drawing of Peter, Sylar and Ted stands down). */
    public static boolean playing() { return c(0) >= 0; }

    /**
     * The tick the film is drawn at: its own while it plays, or the Space-Time vision's held moment
     * ({@link IntroScene#stillAt}); -1 when neither. Only the drawing follows a still: the film's camera, bars, hush,
     * sounds and hold on the player are its own clock's ({@link #c}).
     */
    static float drawn(float partial) {
        float c = c(partial);
        return c >= 0 ? c : IntroScene.stillAt(partial);
    }

    /** Whether the film is being drawn, playing or held still. */
    public static boolean showing() { return drawn(0) >= 0; }

    /** Held dead still (the vision's moment before the grab spins it back): the bodies are drawn at a whole tick. */
    private static boolean held() {
        return c(0) < 0 && IntroScene.isStill() && IntroScene.stillSpun < 0 && !IntroScene.stabbing(0);
    }

    /** The film's clock in ticks ({@code Finale}'s {@code c}), or -1 when it isn't playing (for its music, FinaleMusic). */
    public static float clock() { return c(0); }

    /** Whether the film is in its shot from high over the city (the haze is thinned so the whole of it shows). */
    static boolean aerial() { float c = c(0); return c >= 0 && Finale.overhead(c); }

    /** Whether this film's blast has torn the clouds yet. */
    private static boolean cloudsTorn;

    /** Ticks the white of Ted going off takes to clear from the screen. */
    private static final float FLASH = 22;

    /** Ticks before he goes off that his full light floods the frame. */
    private static final float FLOOD = 10;

    /** How far Ted's light has swelled toward going off, 0 when his shot begins to 1 as he goes. */
    static float swell(float c) {
        float k = Mth.clamp((c - Finale.TED) / (Finale.DETONATE - Finale.TED), 0, 1);
        return k * k;
    }

    /**
     * How bright Ted is in the film, from how bright the day had him ({@code day}): swelling to unbearable through his
     * shot, then gone a moment after the flash (the fireball is all there is of him).
     */
    static float tedLight(float day) {
        float c = c(0);
        if (c < Finale.TED) return day;
        // Up close his great halo would fill the frame and white out the street: through his shot it's held low (the
        // swelling is drawn close round him, tedSwells) and only floods in over the last moments before he goes.
        if (c < Finale.DETONATE) {
            float flood = Mth.clamp((c - (Finale.DETONATE - FLOOD)) / FLOOD, 0, 1);
            return Mth.lerp(flood * flood, 0.12F, 1);
        }
        return Mth.clamp(1 - (c - Finale.DETONATE) / 5, 0, 1);
    }

    // ------------------------------------------------------------------
    // The camera, the bars and the words
    // ------------------------------------------------------------------

    /** The camera for this frame, or null for the player's own eyes. */
    public static TempestCamera.Shot shot(float partial) {
        float c = c(partial);
        if (c < 0) return null;
        Vec3[] cam = finale().camera(c);
        if (cam == null) return null;
        // From above: no higher than this player's render distance reaches down (chunks further below aren't drawn).
        if (Finale.overhead(c)) {
            float reach = Minecraft.getInstance().gameRenderer.getRenderDistance() - 24;
            cam = Finale.aerial(c, Mth.clamp(reach, 100, Finale.AERIAL_HIGH));
        }
        Vec3 look = cam[1].subtract(cam[0]);
        // A little of the ground's shaking reaches the lens: a tremble growing as Ted's light swells, the blast, and the
        // shock still rolling under the shot from above.
        float shake = c >= Finale.DETONATE && c < Finale.DETONATE + 30 ? 0.06F * (1 - (c - Finale.DETONATE) / 30) : 0;
        if (c >= Finale.TED && c < Finale.DETONATE) shake = 0.035F * swell(c) * swell(c);
        if (c >= Finale.RESUMES && c < Finale.THROWN) shake = 0.05F;
        float jx = shake * Mth.sin(c * 2.9F), jy = shake * Mth.sin(c * 3.7F + 1);
        return new TempestCamera.Shot(cam[0], (float) (Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG) + jx * 20,
                (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG) + jy * 20);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        float c = c(0);
        // Seen from where the camera is: the player's own body is drawn, the hand isn't. From POV on, their own eyes.
        if (c >= 0 && c < Finale.POV) {
            if (before == null) before = mc.options.getCameraType();
            if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else if (c >= Finale.POV) {
            before = null;
            if (!mc.options.getCameraType().isFirstPerson()) mc.options.setCameraType(CameraType.FIRST_PERSON);
        } else if (before != null) {
            // Stopped before it reached their eyes: their own view back.
            mc.options.setCameraType(before);
            before = null;
        }
        lying(mc);
        if (c < 0) unconscious(mc);
        // Ted going off tears the sky over the city open and shoves the cloud out into a ring (seen from the shot above).
        if (c >= Finale.DETONATE && !cloudsTorn) {
            cloudsTorn = true;
            Vec3 ted = com.jayptucker.heroesevolved.time.intro.IntroBlast.CENTER;
            com.jayptucker.heroesevolved.client.sky.ClientCloudHoles.local(ted.add(0, -64, 0), new Vec3(ted.x, 2048, ted.z),
                    60, 200, 160, 3600, true);
        } else if (c < Finale.DETONATE) cloudsTorn = false;
        if (c >= 0) {
            sounds(mc, c);
            taken(mc, c);
            // Nothing pops up over the film (advancements, recipes, tutorials).
            mc.getToasts().clear();
            slowTime(mc, c);
            knockedOut(mc, c);
        }
    }

    // ------------------------------------------------------------------
    // Your own eyes: the blast at you, the wall, going under
    // ------------------------------------------------------------------

    /** How far the player stood from the hall's mouth when the blast came through (what it races across to reach them). */
    private static double reach = 6;
    /** Which way from the hall's mouth they stood (where the blast is headed at them). */
    private static Vec3 toward = new Vec3(0, 0, 1);
    /** The film tick they hit the wall behind them, or -1; and the film it was for. */
    private static float struck = -1;
    private static int struckFor = Integer.MIN_VALUE;

    /**
     * Thrown back by it: the blow against the wall is played as it really lands (their own client knows when they meet
     * it), a heavy thud, the view knocked and reddened at the edges; then two tries at keeping the eyes open, and out.
     */
    private static void knockedOut(Minecraft mc, float c) {
        Finale f = finale();
        if (struckFor != f.start()) { struckFor = f.start(); struck = -1; }
        if (mc.player == null) return;
        if (c < Finale.THROWN) {
            Vec3 to = mc.player.getEyePosition().subtract(LastDayFinale.mouth(f.exit()));
            reach = to.length();
            if (reach > 0.5) toward = to.normalize();
            return;
        }
        if (struck < 0 && (c > Finale.THROWN + 1 && mc.player.horizontalCollision || c > Finale.THROWN + 16)) {
            struck = c;
            ui(mc, SoundEvents.PLAYER_BIG_FALL, 1, 0.6F);
            ui(mc, SoundEvents.PLAYER_HURT, 0.9F, 0.7F);
            ui(mc, SoundEvents.ANVIL_LAND, 0.4F, 0.5F);
            com.jayptucker.heroesevolved.network.ClientCameraShakeState.start(0.9F, 14);
            tint(0xA0500000, 22, com.jayptucker.heroesevolved.network.ScreenTintPayload.Style.VIGNETTE);
        }
        if (struck < 0) return;
        // A beat after the blow they slide down the wall and lie on the floor, and stay there through the dark.
        if (c - struck >= SLIDE) out = true;
        // The eyes close, open a little, close for longer, open less, and stay shut: drawn by the blackout (eyesShut),
        // which holds from here through the title and the move to the bunker until they come to in the pod.
    }

    /** Ticks after the blow against the wall before they're down on the floor. */
    private static final int SLIDE = 3;
    /** Out cold on the floor, from the slide down the wall until they wake (in the pod, after the title). */
    private static boolean out;

    /**
     * Lying on the floor, still: the pose is set on their own client too, because a forced pose isn't synced to the
     * player it belongs to (the server's alone left them standing against the wall, as DazeView found for the wave).
     */
    private static void lying(Minecraft mc) {
        // Only in the city, where they fell: never in the bunker they wake in, if the waking's word came first or was
        // missed (a player lay on the bunker floor after leaving the pod until they logged back in, December 2026).
        if (!out || comingTo || mc.player == null || mc.level == null
                || !com.jayptucker.heroesevolved.time.intro.TimeIntroService.isCity(mc.level)) return;
        if (mc.player.getForcedPose() != net.minecraft.world.entity.Pose.SLEEPING) mc.player.setForcedPose(net.minecraft.world.entity.Pose.SLEEPING);
        Vec3 v = mc.player.getDeltaMovement();
        mc.player.setDeltaMovement(0, Math.min(0, v.y), 0);
    }

    /**
     * The day is over and they're handed to the bunker: if they were knocked out, they stay in the dark (blurred, nothing
     * of the game's screen but the title) until the pod round them is loaded and drawn, then come to there
     * ({@link #unconscious}); otherwise up again at once.
     */
    public static void wake() {
        if (out) { comeTo(); return; }
        reset();
    }

    /** Coming to: held dark until the world they wake in is in place, then the eyes open and the blur clears. */
    private static void comeTo() {
        if (comingTo) return;
        comingTo = true;
        cameTo = -1;
        settled = waited = 0;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING
                && !com.jayptucker.heroesevolved.client.DazeView.active())
            mc.player.setForcedPose(null);
    }

    /** Everything back as it was, at once (leaving the world, or nobody was knocked out). */
    public static void reset() {
        Minecraft mc = Minecraft.getInstance();
        if (out && mc.player != null && mc.player.getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING
                && !com.jayptucker.heroesevolved.client.DazeView.active())
            mc.player.setForcedPose(null);
        out = comingTo = false;
        cameTo = -1;
    }

    // ------------------------------------------------------------------
    // Out cold: one blackout from the wall to the pod
    // ------------------------------------------------------------------

    /**
     * Coming to in the pod. The user's order: the vision blurs, they black out to "103 years later...", they're moved to
     * the overworld and into their pod while it's dark, and only then does the vision clear. Before, the film's clock
     * stopping gave the game's screen back for a moment (standing, hotbar and all) before the server's black, and the
     * view came back the instant they arrived. Now nothing of it shows until the bunker round them is drawn.
     */
    private static boolean comingTo;
    /** Ticks since the eyes began to open in the pod (-1: still dark), ticks the pod has been in place, ticks waited. */
    private static int cameTo = -1, settled, waited;
    /** In place this long before the eyes open; the eyes open over OPEN; the blur clears over CLEAR; never dark past WAIT. */
    static final int SETTLE = 20, OPEN = 30, CLEAR = 90, WAIT = 200;

    /** Whether they're out cold (or still coming to): nothing of the game's screen but the title shows. */
    public static boolean unconscious() { return out; }

    /** Each tick out of the film while out cold: wait for the pod's world, then open the eyes and clear the blur. */
    private static void unconscious(Minecraft mc) {
        if (!out || !comingTo) return;
        if (cameTo >= 0) {
            if (++cameTo > Math.max(OPEN, CLEAR)) { out = comingTo = false; cameTo = -1; }
            return;
        }
        waited++;
        boolean arrived = mc.level != null && mc.player != null && mc.screen == null
                && !com.jayptucker.heroesevolved.time.intro.TimeIntroService.isCity(mc.level)
                && mc.level.hasChunkAt(mc.player.blockPosition());
        if (arrived) settled++;
        // Arrived, the sections round them drawn (or long enough that they must be), or a hand-off that never moved them.
        if (arrived && settled >= SETTLE && (mc.levelRenderer.hasRenderedAllSections() || settled >= 3 * SETTLE) || waited > WAIT) cameTo = 0;
    }

    /** How dark the screen is now, 0 to 1: the eyes closing against the wall, then shut until they come to. */
    static float darkness(float partial) {
        float c = c(partial);
        if (c >= 0) return struck < 0 ? 0 : eyesShut(c - struck);
        if (!out) return 0;
        if (cameTo < 0) return 1;
        return 1 - ease(Mth.clamp((cameTo + partial) / OPEN, 0, 1));
    }

    /** The eyes against the wall: shut, a little open, shut for longer, open less, and shut for good. */
    static float eyesShut(float since) {
        return Math.max(Math.max(blink(since, 18, 24, 0.85F), blink(since, 32, 44, 0.95F)), blink(since, 48, Float.MAX_VALUE, 1));
    }

    private static float blink(float t, float from, float to, float depth) {
        float in = Mth.clamp((t - from) / 3, 0, 1), back = to == Float.MAX_VALUE ? 1 : Mth.clamp((to - t) / 4, 0, 1);
        return depth * ease(Math.min(in, back));
    }

    /** How far the world swims out of focus, in the menu blur's radius: deepening as they go under, clearing as they wake. */
    static int blur(float partial) {
        float c = c(partial);
        float breathe = 0.7F + 0.3F * Mth.sin((c >= 0 ? c : waited + cameTo) * 0.11F) * Mth.sin((c >= 0 ? c : waited + cameTo) * 0.11F);
        if (c >= 0) {
            float down = down(c);
            return down <= 0 ? 0 : Math.round(10 * Mth.clamp((down - 2) / 40, 0, 1) * breathe);
        }
        if (!out) return 0;
        if (cameTo < 0) return 10;
        return Math.round(10 * (1 - ease(Mth.clamp((cameTo + partial) / CLEAR, 0, 1))));
    }

    private static void tint(int argb, int ticks, com.jayptucker.heroesevolved.network.ScreenTintPayload.Style style) {
        com.jayptucker.heroesevolved.network.ClientScreenTintState.add(new com.jayptucker.heroesevolved.network.ScreenTintPayload(argb, ticks, style));
    }

    /** Ticks since they hit the wall (0 before). */
    private static float down(float c) { return struck < 0 ? 0 : Math.max(0, c - struck); }

    /**
     * Their own eyes from POV on: on the breach as the blast comes down the hall at them, still on it as they're thrown
     * back; against the wall the head drops and rolls and wanders as they go under. Before the shake, which adds to it.
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public static void eyes(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        float partial = (float) event.getPartialTick(), c = c(partial);
        Minecraft mc = Minecraft.getInstance();
        if (c < Finale.POV || mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        Vec3 look = LastDayFinale.mouth(finale().exit()).subtract(mc.player.getEyePosition(partial));
        float yaw = (float) (Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG);
        float down = down(c), slump = ease(Mth.clamp(down / 26, 0, 1)), wander = Mth.clamp(down / 12, 0, 1);
        event.setYaw(yaw + 6 * slump + Mth.sin(c * 0.06F) * 5 * wander);
        event.setPitch(pitch + 34 * slump + Mth.sin(c * 0.08F + 1) * 3 * wander);
        event.setRoll(14 * slump + Mth.sin(c * 0.05F) * 3 * wander);
    }

    /** Going under: the world swims out of focus (the game's own menu blur, as DazeView borrows it), more as they go. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void swim(RenderGuiEvent.Pre event) {
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Minecraft mc = Minecraft.getInstance();
        int radius = blur(partial);
        if (radius > 0) {
            var option = mc.options.menuBackgroundBlurriness();
            int was = option.get();
            try {
                option.set(radius);
                mc.gameRenderer.processBlurEffect(partial);
            } finally {
                option.set(was);
            }
            mc.getMainRenderTarget().bindWrite(false);
        }
        // The dark, under every layer still drawn (the title alone, and the bunker's first words as they come to).
        float dark = darkness(partial);
        if (dark > 0) {
            var g = event.getGuiGraphics();
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(255 * Mth.clamp(dark, 0, 1)) << 24);
        }
    }

    /** No hand in the film, their own eyes included. */
    @SubscribeEvent public static void hand(net.neoforged.neoforge.client.event.RenderHandEvent event) {
        if (c((float) event.getPartialTick()) >= 0 || out && cameTo < 0) event.setCanceled(true);
    }

    /** Between Seconds' own reach and its first level's pace: the street slowed round Peter as a time traveller slows it. */
    private static final float SLOW_REACH = 50;
    private static final int SLOW_INTERVAL = 7, SLOW_TINT = 0x1CFF9A30;
    /** The last film tick a slow pulse went out on. */
    private static int pulsed = -1;

    /**
     * Peter's slowed time looks like Space-Time's (Between Seconds): the client's time flow is slowed round him, so the
     * ground lifts at his feet, dust rises and hangs, and particles crawl ({@code SlowTimeEffects}, all of which falls
     * again as time comes back); the slow pulse's amber ring and the clock under him with its crawling hands, every ten
     * ticks as the server sends them for a real field; and its faint amber cast on the screen while the camera is in it.
     */
    private static void slowTime(Minecraft mc, float c) {
        Finale f = finale();
        if (f.slowed(c) < 0.25F || c >= Finale.RESUMES) return;
        Vec3 at = f.peter(c), hall = f.hallSlowCenter();
        // The street round Peter, and the hall where everyone watches through the breach: both crawl.
        com.jayptucker.heroesevolved.client.ClientTimeFlow.scene(0, at, SLOW_REACH, SLOW_INTERVAL);
        com.jayptucker.heroesevolved.client.ClientTimeFlow.scene(1, hall, Finale.HALL_SLOW_REACH, SLOW_INTERVAL);
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        boolean inside = com.jayptucker.heroesevolved.client.ClientTimeFlow.sceneRate(camera.x, camera.y, camera.z) < 1;
        var style = com.jayptucker.heroesevolved.network.ScreenTintPayload.Style.HOLD;
        // A shot outside both, the cast goes at once rather than fading after the cut.
        if (!inside) com.jayptucker.heroesevolved.network.ClientScreenTintState.add(
                new com.jayptucker.heroesevolved.network.ScreenTintPayload(SLOW_TINT, 0, style));
        int tick = (int) c;
        if (tick % 10 != 0 || tick == pulsed) return;
        pulsed = tick;
        com.jayptucker.heroesevolved.client.effects.AbilityEffectRenderer.play(new com.jayptucker.heroesevolved.network.AbilityEffectPayload(
                com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.TIME_SLOW_PULSE, at, at.add(0, 1, 0), SLOW_REACH));
        com.jayptucker.heroesevolved.client.effects.AbilityEffectRenderer.play(new com.jayptucker.heroesevolved.network.AbilityEffectPayload(
                com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.TIME_SLOW_PULSE, hall.add(0, -1, 0), hall, Finale.HALL_SLOW_REACH));
        if (inside) com.jayptucker.heroesevolved.network.ClientScreenTintState.add(
                new com.jayptucker.heroesevolved.network.ScreenTintPayload(SLOW_TINT, 14, style));
    }

    /** The cinematic's sounds, once each as their moment comes. */
    private static void sounds(Minecraft mc, float c) {
        Finale f = finale();
        if (playedFor != f.start()) { playedFor = f.start(); played = 0; }
        int[] at = {Finale.DETONATE, Finale.SLOWED, Finale.THRUST, Finale.RESUMES, Finale.SHOCK, Finale.POV, Finale.THROWN};
        for (int i = 0; i < at.length; i++) {
            if ((played & 1 << i) != 0 || c < at[i]) continue;
            played |= 1 << i;
            if (c - at[i] > 20) continue;
            // The explosion itself is silent (the user asked for it): the song carries it. What's heard is time stopping
            // and coming back, the sword going in, and the wall hitting you.
            switch (i) {
                // Time slows round Peter, and comes back, with Space-Time's own cue (TimeSlowService plays it so).
                case 1, 3 -> ui(mc, com.jayptucker.heroesevolved.sounds.ModSounds.TIME_SLOW_STOP.get(), 0.9F, 1);
                case 2 -> { ui(mc, SoundEvents.TRIDENT_HIT, 0.5F, 0.6F); ui(mc, SoundEvents.PLAYER_HURT, 0.6F, 0.6F); }
                case 6 -> ui(mc, SoundEvents.PLAYER_HURT, 0.8F, 0.7F);
                default -> { }
            }
        }
    }

    /** Which of the taken film's two moments (bit 0 TAKEN, bit 1 GONE) have played, and for which film. */
    private static int takenPlayed, takenFor = Integer.MIN_VALUE;

    /**
     * The film where strangers take Peter (Finale.taken): at TAKEN Sylar folds away in the holder's violet, as he does in
     * the way back's escape (FrozenCityFight: TIME_SNAP and the mirror's sound), and they are round him; at GONE they
     * and Peter go in Space-Time's release, as the way back's taking draws it (WayBackPeter.take).
     */
    private static void taken(Minecraft mc, float c) {
        Finale f = finale();
        if (takenFor != f.start()) { takenFor = f.start(); takenPlayed = 0; }
        stolen(mc, f, c);
        if (!f.taken()) return;
        int[] at = {Finale.TAKEN, Finale.GONE};
        for (int i = 0; i < at.length; i++) {
            if ((takenPlayed & 1 << i) != 0 || c < at[i]) continue;
            takenPlayed |= 1 << i;
            if (c - at[i] > 20) continue;
            Vec3 peterAt = f.peter(Finale.TAKEN);
            if (i == 0) {
                Vec3 s = f.sylar(Finale.TAKEN - 1);
                if (s != null) com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.play(
                        com.jayptucker.heroesevolved.styles.Piece.TIME_SNAP, s.add(0, 1, 0), s.add(0, 1.62, 0), 3, -1, f.start());
                ui(mc, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1, 0.5F);
                ui(mc, com.jayptucker.heroesevolved.sounds.ModSounds.TIME_BLINK.get(), 0.7F, 0.8F);
            } else {
                com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.play(
                        com.jayptucker.heroesevolved.styles.Piece.TIME_RELEASE, peterAt, peterAt.add(0, 1.62, 0), 2, -1, f.start() + 1);
                ui(mc, com.jayptucker.heroesevolved.sounds.ModSounds.TIME_BLINK.get(), 0.9F, 1.1F);
                ui(mc, SoundEvents.BELL_RESONATE, 0.8F, 1.3F);
            }
        }
    }

    /**
     * The film of a world where Sylar took Claire: at TAKEN he folds in in front of her (a second Sylar, the one who will
     * have learned to travel), at GONE both fold away. Bits 2 and 3 of {@link #takenPlayed}. Quiet if Peter's takers are
     * sounding the same beats.
     */
    private static void stolen(Minecraft mc, Finale f, float c) {
        if (!f.stolen()) return;
        int[] at = {Finale.TAKEN, Finale.GONE};
        for (int i = 0; i < at.length; i++) {
            int bit = 1 << (i + 2);
            if ((takenPlayed & bit) != 0 || c < at[i]) continue;
            takenPlayed |= bit;
            if (c - at[i] > 20) continue;
            Vec3 spot = i == 0 ? f.thief() : f.claire(Finale.TAKEN);
            com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.play(
                    com.jayptucker.heroesevolved.styles.Piece.TIME_SNAP, spot.add(0, 1, 0), spot.add(0, 1.62, 0), 3, -1, f.start() + 2 + i);
            if (!f.taken()) ui(mc, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.8F, i == 0 ? 0.55F : 0.45F);
        }
    }

    private static void ui(Minecraft mc, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        SimpleSoundInstance s = SimpleSoundInstance.forUI(sound, pitch, volume);
        OWN.add(s);
        mc.getSoundManager().play(s);
    }

    /** The film's own few sounds, the only ones (with its song) let through while it plays. */
    private static final java.util.Set<net.minecraft.client.resources.sounds.SoundInstance> OWN =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /**
     * While the film plays you hear only its song and its own few sounds: no screaming, no sirens, no explosions or
     * crumbling from the city (the user asked for it). Everything already playing was stopped as it began
     * ({@code IntroDirector}, PROLOGUE_FINALE).
     */
    @SubscribeEvent public static void hush(net.neoforged.neoforge.client.event.sound.PlaySoundEvent event) {
        var sound = event.getOriginalSound();
        if (sound == null || event.getSound() == null || c(0) < 0) return;
        if (OWN.contains(sound) || com.jayptucker.heroesevolved.client.sound.FinaleMusic.ours(sound)) return;
        event.setSound(null);
    }

    /** Nothing of the game's screen while it plays (their own eyes at the end included): just the film. */
    @SubscribeEvent public static void hud(RenderGuiLayerEvent.Pre event) {
        if (c(0) >= 0) { event.setCanceled(true); return; }
        if (!out) return;
        // Out cold: the title ("103 years later...") over the dark, and the bunker's first words once they're there;
        // nothing else (no hotbar, no hearts) until the eyes are open.
        var name = event.getName();
        if (name.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.TITLE)) return;
        if (comingTo && name.equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CHAT)) return;
        if (cameTo >= OPEN) return;
        event.setCanceled(true);
    }

    /** Letterbox bars, and the few words said, in the lower bar, until they're out. */
    @SubscribeEvent(priority = EventPriority.LOW) public static void bars(RenderGuiEvent.Post event) {
        float c = c(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (c < 0 || c >= Finale.BLACK) return;
        var g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight(), bar = Math.round(h * 0.11F);
        // Ted goes off: white fills the screen, and the cut to the city from above happens under it. Drawn here with the
        // bars, not as a screen tint: the film hides every HUD layer, the tints' included.
        float flash = c < Finale.DETONATE ? Finale.surge(c) * 0.92F : 1 - (c - Finale.DETONATE) / FLASH;
        if (flash > 0) {
            int alpha = Math.round(255 * com.jayptucker.heroesevolved.client.VisualComfort.flashAlpha(255) / 255F * Math.min(1, flash * 1.6F));
            if (alpha > 0) g.fill(0, 0, w, h, alpha << 24 | 0xFFF6E4);
        }
        float in = Mth.clamp(c / 12F, 0, 1);
        int b = Math.round(bar * in);
        g.fill(0, 0, w, b, 0xFF000000);
        g.fill(0, h - b, w, h, 0xFF000000);
        String[] line = finale().line(c);
        if (line == null) return;
        var font = Minecraft.getInstance().font;
        Role who = Role.valueOf(line[0]);
        net.minecraft.network.chat.Component name = net.minecraft.network.chat.Component.literal(who.display + ": ").withStyle(who.color);
        net.minecraft.network.chat.Component text = net.minecraft.network.chat.Component.translatable(line[1]);
        int tw = font.width(name) + font.width(text);
        int x = (w - tw) / 2, y = h - b / 2 - 4;
        g.drawString(font, name, x, y, 0xFFFFFFFF, true);
        g.drawString(font, text, x + font.width(name), y, 0xFFF4EEE2, true);
    }

    /**
     * In the cutscene, from the film's first frame until they wake in the bunker (the server's word on it is
     * {@code PrologueService.silenced}, which drops their voice and chat): set as the film is cued, cleared as the day ends.
     */
    static boolean silent;

    /** Nobody talks over the cutscene: the chat box doesn't open (the server drops anything sent anyway). */
    @SubscribeEvent public static void noChat(net.neoforged.neoforge.client.event.ScreenEvent.Opening event) {
        if (silent && event.getNewScreen() instanceof net.minecraft.client.gui.screens.ChatScreen) event.setCanceled(true);
    }

    /** Held still: you're watching, and then you're out. */
    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        float c = c(0);
        if (c < 0) return;
        event.getInput().forwardImpulse = 0;
        event.getInput().leftImpulse = 0;
        event.getInput().jumping = false;
        event.getInput().shiftKeyDown = false;
    }

    /** Your eyes too: the others see you in theirs, and your head goes where you look. */
    @SubscribeEvent public static void turn(net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent event) { if (playing()) event.setMouseSensitivity(-1 / 3D); }

    /** The hall's real Claire and Noah stand down while their doubles play the scene. */
    @SubscribeEvent public static void hideCast(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof StoryActorEntity actor) || actor == claire || actor == noah || actor == peter || actor == sylar
                || actor == thief) return;
        if (c(0) >= 0 && (actor.role() == Role.CLAIRE || actor.role() == Role.NOAH)) event.setCanceled(true);
    }

    // ------------------------------------------------------------------
    // The people
    // ------------------------------------------------------------------

    private static StoryActorEntity actor(ClientLevel level, Role role) {
        StoryActorEntity a = new StoryActorEntity(ModEntities.STORY_ACTOR.get(), level);
        a.role(role);
        return a;
    }

    /** One of Odessa's people for the film: a person in look {@code look} (a child drawn smaller). */
    private static com.jayptucker.heroesevolved.story.actor.CivilianEntity civilian(ClientLevel level, int look, boolean child) {
        var v = new com.jayptucker.heroesevolved.story.actor.CivilianEntity(ModEntities.CIVILIAN.get(), level);
        v.look(look);
        v.child(child);
        return v;
    }

    private static void cast(ClientLevel level) {
        if (actorsOf == level) return;
        actorsOf = level;
        peter = actor(level, Role.PETER_WORN);
        sylar = actor(level, Role.SYLAR);
        sword = new ItemStack(ModItems.HIRO_SWORD.get());
        sylar.setItemInHand(InteractionHand.MAIN_HAND, sword.copy());
        claire = actor(level, Role.CLAIRE);
        noah = actor(level, Role.NOAH);
        thief = actor(level, Role.SYLAR);
        // A man running, and a couple holding each other (a woman and a man).
        runner = civilian(level, 8, false);
        pairA = civilian(level, 13, false);
        pairB = civilian(level, 20, false);
    }

    /** Draws everyone in the cinematic (called after the world's entities). */
    static void render(Vec3 cam, float partial, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        float c = drawn(partial);
        if (c < 0) return;
        if (held()) partial = 0;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        cast(level);
        Finale f = finale();
        street(f, c, cam, null, partial, pose, buffers, level);
        hall(f, c, cam, null, partial, pose, buffers, level);
        // The people the front takes, whole until it reaches them and then coming apart. The runner runs (in slowed time,
        // a stride or so over the whole shot).
        Vec3 ran = f.runner(c);
        person(runner, ran, 180, ran.distanceTo(Finale.RUNNER_AT), 1, f, c, cam, partial, pose, buffers, level, 0);
        person(pairA, Finale.PAIR_AT, 150, 0, 0, f, c, cam, partial, pose, buffers, level, 1);
        person(pairB, Finale.PAIR_B, 200, 0, 0, f, c, cam, partial, pose, buffers, level, 2);
        buffers.endBatch();
    }

    /** How far through vanilla's walk cycle a block of ground takes (its own pace for anyone walking or running). */
    private static final float STRIDE = 4;
    /** Where the walk cycle has the feet together, so a stand-in starts walking from standing rather than mid-step. */
    private static final float FEET_TOGETHER = (float) (Math.PI / 2 / 0.6662);

    /**
     * A stand-in's legs stride over the ground it has covered ({@code covered} blocks so far), with vanilla's own walk
     * swing at {@code amount} (1 for a run, 0 standing). Moved on the film's clock rather than ticked, a stand-in never
     * walks by itself, and one that moves without it slides along the ground on still legs (which read as floating).
     */
    static void stride(net.minecraft.world.entity.LivingEntity e, double covered, float amount, float partial) {
        var walk = e.walkAnimation;
        float want = FEET_TOGETHER + (float) covered * STRIDE, step = want - walk.position() - amount * partial;
        // Two steps of the walk's own update land it exactly on that place and pace for this frame's partial tick.
        walk.setSpeed(step); walk.update(step, 0);
        walk.setSpeed(amount); walk.update(amount, 0);
    }

    /**
     * Where someone standing at {@code at} has their feet: on the top of whatever is under them, up to half a block above
     * or a few below (a shop's floor, a kerb, a slab), so nobody stands on air.
     */
    static Vec3 grounded(ClientLevel level, Vec3 at) {
        BlockPos.MutableBlockPos p = BlockPos.containing(at.x, at.y + 0.5, at.z).mutable();
        for (int i = 0; i < 5; i++, p.move(net.minecraft.core.Direction.DOWN)) {
            if (!level.hasChunkAt(p)) return at;
            var shape = level.getBlockState(p).getCollisionShape(level, p);
            if (shape.isEmpty()) continue;
            double top = p.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
            return top <= at.y + 0.5 ? new Vec3(at.x, top, at.z) : at;
        }
        return at;
    }

    /**
     * Peter, and Sylar once he's there, in the street: until the blast's edge reaches them once time is back. Seen from
     * {@code eye}; with {@code mouth} (a breach's far mouth, seen through it) only what lies beyond it from the eye.
     */
    private static void street(Finale f, float c, Vec3 eye, Vec3 mouth, float partial, PoseStack pose, MultiBufferSource buffers,
                               ClientLevel level) {
        if (IntroScene.inMoment() && IntroScene.fightAt >= 0) {
            // Sylar's second fight (the way back): the real Sylar drew the sword out of him and turned on everyone, so the
            // film's Sylar is gone, and Peter lies in the road where he slid off the blade.
            wound = null;
            // Once Sylar is gone a real Peter lies there (time/wayback/WayBackPeter), and is drawn as any entity is.
            if (IntroScene.peterAt >= 0) return;
            Vec3 at = grounded(level, f.peter(Finale.THRUST));
            place(peter, at, f.peterLook(Finale.THRUST), StoryActorEntity.Pose.DEAD, c);
            if (beyond(eye, mouth, at)) draw(peter, eye, partial, pose, buffers, level);
            return;
        }
        // Awake in the stopped second, before the fight: the two of them move on that film's clock.
        if (WakeFilm.awake()) { WakeStage.draw(sylar, peter, sword, eye, mouth, pose, buffers, level); return; }
        // Sylar first: from his thrust on the sword is drawn from where his palm really is, through Peter, and Peter is put
        // on it. In his hand the sword lies square across the fist, as any held sword does, which can't run anyone through.
        // Both on the road: the film's places are a block above it (Odessa's road blocks lie under STREET_Y).
        Vec3 s = f.sylar(c);
        if (s != null) s = grounded(level, s);
        boolean blade = s != null && c >= Finale.THRUST - Finale.DRIVE;
        ItemStack held = blade ? ItemStack.EMPTY : sword;
        if (!ItemStack.matches(sylar.getMainHandItem(), held)) sylar.setItemInHand(InteractionHand.MAIN_HAND, held.copy());
        Vec3 palm = null;
        if (s != null) {
            place(sylar, s, f.sylarLook(), f.sylarPose(c), c);
            if (beyond(eye, mouth, s)) draw(sylar, eye, partial, pose, buffers, level);
            // The vision's held moment: he glints as a combo's foe does (VisionReach), the sword in his hand with him.
            if (mouth == null && VisionReach.swordGlows()) {
                var outline = Minecraft.getInstance().renderBuffers().outlineBufferSource();
                outline.setColor(0xFF, 0xD2, 0x7A, 255);
                draw(sylar, eye, partial, pose, outline, level);
                Minecraft.getInstance().levelRenderer.requestOutlineEffect();
            }
            Vec3 from = StoryActorRenderer.palm(sylar);
            if (from != null) palm = s.add(from);
        }
        // In a world where the way back took him, the ones who did stand round him for an instant (Finale.TAKEN).
        if (f.takersShown(c)) takers(f, c, eye, mouth, partial, pose, buffers, level);
        // Once lifted, he goes with Sylar when the blast takes them; taken, nobody lifts him, and he goes with them.
        if (!f.peterShown(c) || c >= Finale.LIFTS && s == null && !f.taken()) return;
        Vec3 at = grounded(level, f.peter(c)), look = f.peterLook(c);
        if (blade && palm != null && c >= Finale.LIFTS) {
            // Lifted on it: the blade swings up with Sylar's arm, and Peter hangs on it by the belly, folded over it.
            float k = ease(Mth.clamp((c - Finale.LIFTS) / Finale.LIFT_TICKS, 0, 1));
            Vec3 heading = f.sylarLook().subtract(s).multiply(1, 0, 1).normalize();
            double up = Math.toRadians(Mth.lerp(k, STAB_UP, LIFT_UP));
            Vec3 along = heading.scale(Math.cos(up)).add(0, Math.sin(up), 0);
            Vec3 hung = palm.add(along.scale(THROUGH)).subtract(belly(peter));
            at = grounded(level, f.peter(Finale.THRUST)).lerp(hung, k);
            look = at.add(heading.scale(4));
        }
        place(peter, at, look, f.peterPose(c), c);
        // Stumbling for the breach, his feet step over the ground he covers (the stagger leaves the legs to the walk).
        boolean staggering = c >= Finale.STAGGER && c < Finale.THRUST;
        stride(peter, staggering ? f.peter(c).distanceTo(f.kneel()) : 0, staggering ? .6F : 0, partial);
        if (beyond(eye, mouth, at)) draw(peter, eye, partial, pose, buffers, level);
        if (blade && palm != null) {
            // The blade from Sylar's palm through the middle of Peter's belly, out of his front.
            Vec3 middle = at.add(belly(peter)), along = middle.subtract(palm);
            if (along.lengthSqr() < 1e-4) return;
            along = along.normalize();
            wound = middle.add(along.scale(0.14));
            if (beyond(eye, mouth, palm)) sword(palm, along, eye, pose, buffers, level);
        }
    }

    /** The ones who took Peter, as drawn: doubles in their own skins, for the film {@link #takersFor}. */
    private static final java.util.List<StoryActorEntity> TAKERS = new java.util.ArrayList<>();
    private static java.util.List<java.util.UUID> takersFor = java.util.List.of();
    private static ClientLevel takersIn;

    /**
     * The ones who took Peter, round him with their hands on him, in their own skins (the player's, as this client knows
     * it, or their default one) and with no name over them: to whoever watches, strangers.
     */
    private static void takers(Finale f, float c, Vec3 eye, Vec3 mouth, float partial, PoseStack pose, MultiBufferSource buffers,
                               ClientLevel level) {
        if (takersIn != level || !takersFor.equals(f.takers())) {
            takersIn = level;
            takersFor = f.takers();
            TAKERS.clear();
            for (java.util.UUID id : f.takers()) {
                StoryActorEntity a = actor(level, Role.TRAVELER);
                a.doubleOf(id, "");
                a.unnamed = true;
                TAKERS.add(a);
            }
        }
        Vec3 held = f.peter(Finale.TAKEN).add(0, 1.0, 0);
        for (int i = 0; i < TAKERS.size(); i++) {
            Vec3 at = grounded(level, f.taker(i));
            place(TAKERS.get(i), at, held, StoryActorEntity.Pose.REACH, c);
            if (beyond(eye, mouth, at)) draw(TAKERS.get(i), eye, partial, pose, buffers, level);
        }
    }

    /** Hiro Nakamura's sword, as Sylar holds it until it goes in. */
    private static ItemStack sword = ItemStack.EMPTY;
    /** Where the blade last came out of Peter's front (the stab's gleam is there). */
    private static Vec3 wound;
    /** How far from Sylar's palm the blade passes through Peter's middle: about a third of it comes out of his front. */
    private static final double THROUGH = 0.72;
    /** How far the blade rises above level as it goes in, and once Peter is lifted on it, in degrees. */
    private static final float STAB_UP = 15, LIFT_UP = 50;
    /** The sword drawn as Sylar holds it: its own model at a held sword's size (the held scale times a player's). */
    private static final float HELD = 0.9F * 0.9375F;
    /** The middle of the sword's grip, up its model from the model's centre (the grip runs from -0.4 to 6.4 sixteenths). */
    private static final float GRIP = 0.5F - 3 / 16F;

    private static float ease(float k) { return k * k * (3 - 2 * k); }

    /** The middle of Peter's belly as last drawn, from his feet (until he has been drawn, where it is standing). */
    static Vec3 belly(StoryActorEntity a) {
        Vec3 at = StoryActorRenderer.belly(a);
        return at != null ? at : new Vec3(0, 0.95, 0);
    }

    /** Hiro's sword with its grip in {@code palm} and its blade along {@code along}. */
    static void sword(Vec3 palm, Vec3 along, Vec3 eye, PoseStack pose, MultiBufferSource buffers, ClientLevel level) {
        pose.pushPose();
        pose.translate(palm.x - eye.x, palm.y - eye.y, palm.z - eye.z);
        pose.mulPose(new org.joml.Quaternionf().rotationTo(0, 1, 0, (float) along.x, (float) along.y, (float) along.z));
        pose.scale(HELD, HELD, HELD);
        pose.translate(0, GRIP, 0);
        Minecraft.getInstance().getItemRenderer().renderStatic(sword, net.minecraft.world.item.ItemDisplayContext.NONE,
                LevelRenderer.getLightColor(level, BlockPos.containing(palm)), OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
        pose.popPose();
    }

    /** Claire running at the breach and Noah holding her back, in the hall; thrown back by the shockwave at the end. */
    private static void hall(Finale f, float c, Vec3 eye, Vec3 mouth, float partial, PoseStack pose, MultiBufferSource buffers,
                             ClientLevel level) {
        // The shockwave takes them too: thrown back off their feet and lying where they land.
        float thrown = Mth.clamp((c - Finale.SHOCK - 2) / 8F, 0, 1);
        Vec3 back = new Vec3(0, 0, 2.6 * (1 - (1 - thrown) * (1 - thrown)));
        boolean down = c >= Finale.SHOCK + 2;
        // Their bodies move on the hall's own clock, slowed with the street (where they stand and what they do stay on
        // the film's, so every beat keeps its place in the song).
        float slow = hallClock(f, c);
        Vec3 at = f.claire(c).add(back);
        // Gone once Sylar took her: in the way back's moment (its theft, or an earlier one), or in the film of a world
        // where he did. Noah's arms hold nobody.
        if (f.claireShown(c) && !IntroScene.claireGone() && beyond(eye, mouth, at)) {
            place(claire, at, f.hallLook(), down ? StoryActorEntity.Pose.DEAD : f.clairePose(c), slow);
            draw(claire, eye, slow - (int) slow, pose, buffers, level);
        }
        if (f.thiefShown(c) && beyond(eye, mouth, f.thief())) {
            place(thief, f.thief(), f.thiefLook(), StoryActorEntity.Pose.HAND_ON_GLASS, slow);
            draw(thief, eye, slow - (int) slow, pose, buffers, level);
        }
        at = f.noah(c).add(back.scale(1.2));
        if (beyond(eye, mouth, at)) {
            place(noah, at, f.claire(c).add(0, 1.4, 0), down ? StoryActorEntity.Pose.DEAD : f.noahPose(c), slow);
            draw(noah, eye, slow - (int) slow, pose, buffers, level);
        }
    }

    /**
     * The hall's clock at film tick {@code c}: the film's own, except that while time is slowed it runs at the slowed
     * pace ({@link #SLOW_INTERVAL}), eased in and out with {@link Finale#slowed}. Summed tick by tick (at most the film's
     * length, a thousand small steps a frame).
     */
    static float hallClock(Finale f, float c) {
        if (c <= Finale.HOLD) return c;
        float lost = 0, keep = 1 - 1F / SLOW_INTERVAL;
        int whole = (int) c;
        for (int u = Finale.HOLD; u < whole; u++) lost += keep * f.slowed(u + 0.5F);
        lost += keep * f.slowed(c) * (c - whole);
        return c - lost;
    }

    /** Whether {@code at} lies beyond a far mouth from the eye carried through it (always, with no mouth). Mouths face along z. */
    static boolean beyond(Vec3 eye, Vec3 mouth, Vec3 at) {
        return mouth == null || (at.z - mouth.z) * (eye.z - mouth.z) < 0;
    }

    // ------------------------------------------------------------------
    // Through the breach
    // ------------------------------------------------------------------

    static {
        BreachViewClient.script(LastDayFinale.STREET_VIEW, LastDayCinematic::opening, LastDayCinematic::throughStreet);
        BreachViewClient.script(LastDayFinale.HALL_VIEW, LastDayCinematic::opening, LastDayCinematic::throughHall);
    }

    /** How open Peter's breach is now, 0 to 1: torn open in the rescue, shut as time comes back in the film. */
    static float opening(float partial) {
        // The way back's held frame: open, as it was the instant the blade went in.
        if (IntroScene.inMoment()) return finale().open(IntroScene.stillAt(partial));
        if (!IntroScene.prologue) return 0;
        float since = IntroScene.sinceLight(partial);
        Finale f = finale();
        if (f.on() && since >= f.start()) return f.open(f.c(since));
        return IntroScene.rescue.open(since);
    }

    /** Through the street's mouth, whose far side is the hall: Claire and Noah while the film plays (the real ones stand down). */
    private static void throughStreet(PoseStack pose, MultiBufferSource.BufferSource buffers, Vec3 eye, float partial) {
        float c = drawn(partial);
        ClientLevel level = Minecraft.getInstance().level;
        if (c < 0 || level == null) return;
        cast(level);
        Finale f = finale();
        hall(f, c, eye, LastDayFinale.mouth(f.exit()), partial, pose, buffers, level);
    }

    /**
     * Through the hall's mouth, whose far side is the street: Peter there, then (in the film) Sylar too, and the blast's
     * dust coming down the avenue behind them, which fills the breach and whitens as it shuts.
     */
    private static void throughHall(PoseStack pose, MultiBufferSource.BufferSource buffers, Vec3 eye, float partial) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        float c = drawn(partial);
        if (c < 0) { LastDayArt.farPeter(eye, partial, pose, buffers); return; }
        cast(level);
        Finale f = finale();
        Vec3 mouth = LastDayFinale.mouth(f.entry());
        street(f, c, eye, mouth, partial, pose, buffers, level);
        // As near as the way back's slipping grip has let it come (0 in the film).
        blastThrough(f, c, f.edge(c) + IntroScene.creep(partial), eye, mouth, pose, buffers);
    }

    private static final ResourceLocation SMOKE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/effects/nuclear_smoke.png");

    /**
     * The blast as it looks through the hall's mouth (the 3D blast is drawn round the street, not through a breach): a
     * wall of dust across the avenue at its visible edge, rolling smoke on its face; once it has reached the street mouth,
     * nothing but the blast in the opening, whitening as it shuts.
     */
    private static void blastThrough(Finale f, float c, float edge, Vec3 eye, Vec3 mouth, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        if (c < Finale.DETONATE) return;
        double cx = com.jayptucker.heroesevolved.time.intro.IntroBlast.CENTER.x, cz = com.jayptucker.heroesevolved.time.intro.IntroBlast.CENTER.z;
        double gap = com.jayptucker.heroesevolved.time.intro.IntroBlast.distance(mouth.x, mouth.z) - edge;
        org.joml.Matrix4f m = pose.last().pose();
        if (gap < 0.4) {
            // In the opening: the blast itself, white-hot by the time it shuts.
            float white = Mth.clamp((c - Finale.RESUMES) / (Finale.SHUT_FROM + 24 - Finale.RESUMES), 0, 1);
            float r = Mth.lerp(white, 0.5F, 1F), g = Mth.lerp(white, 0.42F, 0.96F), b = Mth.lerp(white, 0.36F, 0.86F);
            double z = mouth.z + (eye.z > mouth.z ? -0.3 : 0.3);
            var fill = buffers.getBuffer(EffectShaders.debugQuads());
            quad(fill, m, eye, new Vec3(mouth.x - 3, mouth.y - 3, z), new Vec3(mouth.x + 3, mouth.y - 3, z),
                    new Vec3(mouth.x + 3, mouth.y + 3, z), new Vec3(mouth.x - 3, mouth.y + 3, z), r, g, b, 1);
            if (white > 0) {
                var glow = buffers.getBuffer(EffectShaders.lightning());
                quad(glow, m, eye, new Vec3(mouth.x - 3, mouth.y - 3, z), new Vec3(mouth.x + 3, mouth.y - 3, z),
                        new Vec3(mouth.x + 3, mouth.y + 3, z), new Vec3(mouth.x - 3, mouth.y + 3, z), 1, 0.92F, 0.8F, 0.6F * white);
            }
            buffers.endBatch();
            return;
        }
        if (gap > 44) return;
        // The wall: an arc across the avenue at the edge, from the road to over the roofs, solid behind ...
        double around = Math.atan2(mouth.z - cz, mouth.x - cx), floor = CityGrid.STREET_Y + 0.5;
        int pieces = 16;
        double half = 30 / edge;
        var wall = buffers.getBuffer(EffectShaders.debugQuads());
        for (int i = 0; i < pieces; i++) {
            double a0 = around - half + 2 * half * i / pieces, a1 = around - half + 2 * half * (i + 1) / pieces;
            double r = edge - 2.5;
            Vec3 p0 = new Vec3(cx + Math.cos(a0) * r, floor, cz + Math.sin(a0) * r), p1 = new Vec3(cx + Math.cos(a1) * r, floor, cz + Math.sin(a1) * r);
            quad(wall, m, eye, p0, p1, p1.add(0, 34, 0), p0.add(0, 34, 0), 0.4F, 0.33F, 0.28F, 1);
        }
        buffers.endBatch();
        // ... and smoke rolling on its face, toward the eye.
        var smoke = buffers.getBuffer(RenderType.entityTranslucent(SMOKE));
        Vec3 view = mouth.subtract(eye).normalize();
        Vec3 side = view.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(view).normalize();
        float time = c * 0.02F;
        for (int row = 0; row < 6; row++)
            for (int i = 0; i < 14; i++) {
                double a = around - half + 2 * half * (i + 0.5 * (row % 2) + Canvas.hash(91 + row, i) * 0.4) / 14;
                double r = edge - 1.2 + Canvas.hash(93 + row, i) * 1.2;
                Vec3 at = new Vec3(cx + Math.cos(a) * r, floor + 1.5 + row * 5 + Canvas.hash(95 + row, i) * 2, cz + Math.sin(a) * r);
                float size = 3.5F + Canvas.hash(97 + row, i) * 2.5F + row * 0.4F;
                float spin = Canvas.hash(99 + row, i) * Mth.TWO_PI + time * (i % 2 == 0 ? 1 : -1);
                float shade = 0.82F + 0.18F * Canvas.hash(101 + row, i) + row * 0.03F;
                Vec3 sa = side.scale(Mth.cos(spin) * size).add(up.scale(Mth.sin(spin) * size));
                Vec3 sb = side.scale(-Mth.sin(spin) * size).add(up.scale(Mth.cos(spin) * size));
                float rr = 0.52F * shade, gg = 0.44F * shade, bb = 0.38F * shade;
                sprite(smoke, m, eye, at.subtract(sa).subtract(sb), at.add(sa).subtract(sb), at.add(sa).add(sb), at.subtract(sa).add(sb), rr, gg, bb, 0.92F);
            }
        buffers.endBatch();
    }

    private static void quad(com.mojang.blaze3d.vertex.VertexConsumer out, org.joml.Matrix4f m, Vec3 eye, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                             float r, float g, float bl, float alpha) {
        for (Vec3 v : new Vec3[] {a, b, c, d})
            out.addVertex(m, (float) (v.x - eye.x), (float) (v.y - eye.y), (float) (v.z - eye.z)).setColor(r, g, bl, alpha);
    }

    private static void sprite(com.mojang.blaze3d.vertex.VertexConsumer out, org.joml.Matrix4f m, Vec3 eye, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                               float r, float g, float bl, float alpha) {
        Vec3[] corners = {a, b, c, d};
        float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        for (int i = 0; i < 4; i++) {
            Vec3 v = corners[i];
            out.addVertex(m, (float) (v.x - eye.x), (float) (v.y - eye.y), (float) (v.z - eye.z)).setColor(r, g, bl, alpha)
                    .setUv(uv[i][0], uv[i][1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT)
                    .setNormal(0, 1, 0);
        }
    }

    private static void place(StoryActorEntity a, Vec3 at, Vec3 look, StoryActorEntity.Pose pose, float c) {
        Vec3 aim = look.subtract(at);
        float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        a.setPos(at.x, at.y, at.z);
        a.xo = a.xOld = at.x; a.yo = a.yOld = at.y; a.zo = a.zOld = at.z;
        a.setYRot(yaw); a.yRotO = yaw;
        a.setYBodyRot(yaw); a.yBodyRotO = yaw;
        a.setYHeadRot(yaw); a.yHeadRotO = yaw;
        a.setXRot(0); a.xRotO = 0;
        a.tickCount = (int) c;
        if (a.pose() != pose) a.pose(pose);
    }

    static void draw(net.minecraft.world.entity.Entity a, Vec3 cam, float partial, PoseStack pose, MultiBufferSource buffers, ClientLevel level) {
        if (a.position().distanceToSqr(cam) > 200 * 200) return;
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(a.position().add(0, 1, 0)));
        Careful.draw(a, pose, buffers, to -> Minecraft.getInstance().getEntityRenderDispatcher().render(a, a.getX() - cam.x, a.getY() - cam.y, a.getZ() - cam.z, a.getYRot(),
                partial, pose, to, light));
    }

    /** How far through coming apart someone is, 0 (whole) to 1 (gone): from the moment the front reaches them. */
    static float burned(Finale f, Vec3 at, float c) {
        float past = f.past(at, c);
        if (past < 0) return 0;
        // In slowed time the front takes a while to pass through someone.
        return Mth.clamp(past / Finale.BURN, 0, 1);
    }

    /** One of the street's people, on their feet and striding over what they've covered: whole, or coming apart in the front. */
    private static void person(com.jayptucker.heroesevolved.story.actor.CivilianEntity v, Vec3 at, float yaw, double covered, float amount, Finale f, float c, Vec3 cam, float partial,
                               PoseStack pose, MultiBufferSource buffers, ClientLevel level, int seed) {
        float k = burned(f, at, c);
        if (k >= 1) return;
        at = grounded(level, at);
        stride(v, covered, amount, partial);
        v.setPos(at.x, at.y, at.z);
        v.xo = v.xOld = at.x; v.yo = v.yOld = at.y; v.zo = v.zOld = at.z;
        v.setYRot(yaw); v.yRotO = yaw; v.yBodyRot = v.yBodyRotO = yaw; v.yHeadRot = v.yHeadRotO = yaw;
        v.tickCount = (int) c;
        if (k <= 0) { draw(v, cam, partial, pose, buffers, level); return; }
        dissolve(v, at, yaw, k, f, cam, pose, buffers, level, seed);
    }

    /**
     * Coming apart in the light: the body breaks at its joints (head, body, arms, legs), each piece charring black with a
     * glowing edge and carried off the way the blast is going, shrinking and fading as it goes; ash and embers come off
     * them (on the canvas, {@link #drawLive}).
     */
    private static void dissolve(com.jayptucker.heroesevolved.story.actor.CivilianEntity v, Vec3 at, float yaw, float k, Finale f, Vec3 cam,
                                 PoseStack pose, MultiBufferSource buffers, ClientLevel level, int seed) {
        var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(v);
        if (!(renderer instanceof LivingEntityRenderer<?, ?> living) || !(living.getModel() instanceof net.minecraft.client.model.PlayerModel<?> raw)) return;
        @SuppressWarnings("unchecked") var model = (net.minecraft.client.model.PlayerModel<com.jayptucker.heroesevolved.story.actor.CivilianEntity>) raw;
        model.young = false;
        model.setupAnim(v, 0, 0, v.tickCount, 0, 0);
        Vec3 wind = at.subtract(LastDayFinale.mouth(f.entry()).add(0, 0, -260)).multiply(1, 0, 1).normalize();
        // Each piece with its outer layer (hair, jacket, sleeve, trouser leg) on it.
        ModelPart[][] parts = {{model.head, model.hat}, {model.rightArm, model.rightSleeve}, {model.body, model.jacket},
                {model.leftArm, model.leftSleeve}, {model.rightLeg, model.rightPants}, {model.leftLeg, model.leftPants}};
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(at.add(0, 1, 0)));
        float scale = 0.9375F * v.getScale();
        var buffer = buffers.getBuffer(RenderType.entityTranslucent(com.jayptucker.heroesevolved.entity.client.CivilianRenderer.skin(v.look())));
        for (int i = 0; i < parts.length; i++) {
            ModelPart[] part = parts[i];
            float own = Mth.clamp((k - i * 0.08F) / 0.6F, 0, 1);
            if (own >= 1) continue;
            float hash = Canvas.hash(31 + seed, i);
            Vec3 drift = wind.scale(own * own * (3 + 3 * hash)).add(0, own * (0.6 + hash), 0);
            pose.pushPose();
            pose.translate(at.x + drift.x - cam.x, at.y + drift.y - cam.y, at.z + drift.z - cam.z);
            pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
            pose.mulPose(Axis.of(new org.joml.Vector3f(hash - .5F, 1, Canvas.hash(37 + seed, i) - .5F).normalize()).rotation(own * 2.2F));
            float shrink = 1 - own * 0.65F;
            pose.scale(-scale * shrink, -scale * shrink, scale * shrink);
            pose.translate(0, -1.501, 0);
            // Charring: the colour goes to black, and the whole of it fades as it blows away.
            float burn = Mth.clamp(own * 1.8F, 0, 1);
            int r = (int) Mth.lerp(burn, 255, 46), g = (int) Mth.lerp(burn, 255, 38), b = (int) Mth.lerp(burn, 255, 34);
            int a = (int) (255 * (1 - Mth.clamp((own - 0.45F) / 0.55F, 0, 1)));
            for (ModelPart piece : part) piece.render(pose, buffer, light, OverlayTexture.NO_OVERLAY, a << 24 | r << 16 | g << 8 | b);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------
    // Drawn on the canvas: time held round Peter, the breach, ash and embers, the shockwave
    // ------------------------------------------------------------------

    static void drawLive(Canvas c) {
        float t = drawn(c.partial());
        if (t < 0) return;
        Finale f = finale();
        WakeStage.drawLive(c);
        // Held still, nothing turns but what the film's own tick turns (and that runs back as time spins).
        float time = c(c.partial()) < 0 ? t : (float) (Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime() % 24000) + c.partial();
        // Both mouths of the breach, shutting as time comes back.
        float open = f.open(t);
        if (open > 0.001F) {
            com.jayptucker.heroesevolved.client.effects.setpiece.VibeArt.scriptedBreach(c, LastDayFinale.mouth(f.entry()), new Vec3(0, 0, 1),
                    LastDayFinale.BREACH_W, LastDayFinale.BREACH_H, open, 1, time);
            com.jayptucker.heroesevolved.client.effects.setpiece.VibeArt.scriptedBreach(c, LastDayFinale.mouth(f.exit()), new Vec3(0, 0, 1),
                    LastDayFinale.BREACH_W, LastDayFinale.BREACH_H, open, 1, time);
        }
        if (t >= Finale.TED && t < Finale.DETONATE) tedSwells(c, t);
        // Ted goes off: the street mouth flares white, and the hall's with it.
        if (t >= Finale.DETONATE && t < Finale.DETONATE + 30 && c.glow()) {
            float k = 1 - (t - Finale.DETONATE) / 30;
            c.glow(LastDayFinale.mouth(f.exit()), 2.6F * k + 0.5F, WHITE, 0.9F * k);
            c.glow(LastDayFinale.mouth(f.entry()), 3.2F * k + 0.5F, WHITE, 0.8F * k);
        }
        // Time held round Peter: slow rings about him, dust hanging still in the air, the front's edge pressing on it.
        float slowed = f.slowed(t);
        Vec3 p = f.peter(t).add(0, 1.0, 0);
        if (slowed > 0.01F && c.glow()) {
            for (int i = 0; i < 4; i++) {
                float r = 2.2F + i * 0.9F + 0.15F * Mth.sin(time * 0.05F + i);
                float spin = time * (0.004F + i * 0.002F) * (i % 2 == 0 ? 1 : -1);
                Vec3 axis = new Vec3(Mth.sin(spin + i), 1.6F + i * 0.3F, Mth.cos(spin * 0.7F + i)).normalize();
                c.ring(p, axis, r, 0.035F, spin, spin + Mth.PI * (1.1F + 0.2F * i), SLOW, 0.32F * slowed);
            }
            c.glow(p, 1.6F, SLOW_CORE, 0.12F * slowed);
            // The bubble's skin where the blast's edge leans on it, bright with strain.
            double near = com.jayptucker.heroesevolved.time.intro.IntroBlast.distance(p.x, p.z) - f.edge(t);
            float pushing = Mth.clamp((9 - (float) near) / 4, 0, 1);
            if (pushing > 0) {
                Vec3 toTed = com.jayptucker.heroesevolved.time.intro.IntroBlast.CENTER.subtract(p).multiply(1, 0, 1).normalize();
                Vec3 skin = p.add(toTed.scale(Math.max(1.2, near - 0.3)));
                c.ring(skin, toTed.scale(-1), 4.5F, 0.12F, 0, Mth.TWO_PI, SLOW_CORE, 0.45F * pushing * slowed);
            }
            for (int i = 0; i < 24; i++) {
                Vec3 mote = p.add((Canvas.hash(71, i) - .5) * 9, (Canvas.hash(73, i) - .3) * 5, (Canvas.hash(79, i) - .5) * 9);
                c.glow(mote, 0.05F + 0.04F * Canvas.hash(83, i), DUST, 0.6F * slowed);
            }
        }
        // The stab: a gleam where the blade comes out of him, the breach behind.
        if (t >= Finale.THRUST && t < Finale.THRUST + 10 && c.glow()) {
            float k = 1 - (t - Finale.THRUST) / 10;
            c.glow(wound != null ? wound : f.peter(t).add(0, 1.0, 0), 0.9F * k, WHITE, 0.7F * k);
        }
        // Sylar out of nowhere: dark smoke unrolling round him.
        float shows = t - Finale.APPEARS;
        if (shows >= 0 && shows < 40 && c.soft()) {
            Vec3 s = f.sylar(Finale.APPEARS);
            if (s != null) for (int i = 0; i < 6; i++) {
                float r = 0.5F + shows * 0.04F + i * 0.15F;
                c.cloud(s.add((Canvas.hash(5, i) - .5) * 1.6, 0.4 + Canvas.hash(7, i) * 1.6, (Canvas.hash(9, i) - .5) * 1.6), r, r * .8F, r,
                        i, shows * 0.02F, 0.6F * (1 - shows / 40), Shades.smoke(c, Canvas.rgb(0x1A1012), 0));
            }
        }
        // Everyone the front takes: embers along the burning edge and ash blowing away.
        ash(c, f, f.runner(t), t, 0);
        ash(c, f, Finale.PAIR_AT, t, 1);
        ash(c, f, Finale.PAIR_B, t, 2);
        burst(c, f, t);
    }

    /**
     * Ted's light swelling through his shot until he goes off: a white core through him that grows and throbs faster,
     * light splitting out of him in rays that lengthen and multiply, rings of heat racing over the road under him closer
     * and closer together, and the grit of the road lifting round him.
     */
    private static void tedSwells(Canvas c, float t) {
        Vec3 ted = com.jayptucker.heroesevolved.time.intro.IntroBlast.CENTER, chest = ted.add(0, Finale.tedChest(t), 0);
        roadBurns(c, ted, t);
        if (t >= Finale.TED_CLOSE && t < Finale.TED_LOW) heatPast(c, chest, t);
        float s = swell(t), beat = 0.5F + 0.5F * Mth.sin(t * (0.35F + 1.1F * s));
        if (c.glow()) {
            c.glow(chest, 0.7F + 1.6F * s + 0.25F * beat, WHITE, 0.45F + 0.5F * s);
            c.glow(chest, 1.8F + 3.2F * s, HEAT, 0.18F + 0.3F * s * beat);
            int rays = 3 + (int) (s * 10);
            for (int i = 0; i < rays; i++) {
                // Each ray holds for a few ticks, then breaks out somewhere new.
                int phase = (int) (t / 4) + i * 13;
                float yaw = Canvas.hash(301, phase) * Mth.TWO_PI, up = (Canvas.hash(303, phase) - 0.3F) * 1.3F;
                Vec3 dir = new Vec3(Mth.cos(yaw), up, Mth.sin(yaw)).normalize();
                float len = (0.8F + 3.8F * s) * (0.6F + 0.4F * Canvas.hash(307, phase));
                c.bolt(chest, chest.add(dir.scale(len)), phase * 7, 0.12F, 0.04F + 0.06F * s, WHITE, 0.45F + 0.45F * s);
            }
            float period = Mth.lerp(s, 18, 6);
            for (int i = 0; i < 3; i++) {
                float age = ((t + i * period / 3) % period) / period;
                c.ring(ted.add(0, 0.06, 0), Canvas.UP, 0.8F + age * (3 + 6 * s), 0.18F, 0, Mth.TWO_PI, HEAT,
                        0.6F * (1 - age) * (0.4F + 0.6F * s));
            }
        }
        if (c.soft() && s > 0.05F)
            for (int i = 0; i < 12; i++) {
                float h = Canvas.hash(311, i), rise = (t * 0.025F + h) % 1;
                float a = Canvas.hash(313, i) * Mth.TWO_PI, out = 1.2F + 3.5F * Canvas.hash(317, i);
                Vec3 at = ted.add(Mth.cos(a) * out, 0.1 + rise * 2.6 * s, Mth.sin(a) * out);
                float r = 0.12F + 0.25F * rise;
                c.cloud(at, r, r * 0.8F, r, i, t * 0.02F, 0.45F * s * (1 - rise), Shades.smoke(c, DUST, 0));
            }
    }

    /**
     * The road catching fire round him as his heat builds: a ring of flame tongues a couple of blocks out that starts as
     * a few and closes up, leaning out from him and taller the closer he is to going off, over a scorched disc of road.
     */
    private static void roadBurns(Canvas c, Vec3 ted, float t) {
        float s = swell(t), lit = Mth.clamp((t - Finale.TED) / 30F, 0, 1);
        if (lit <= 0) return;
        if (c.soft()) c.disc(ted.add(0, 0.03, 0), Canvas.UP, 1.8F + 1.6F * s, ASH, 0.7F * lit, 0.0F);
        if (!c.soft() && !c.glow()) return;
        int tongues = 10 + (int) (14 * s);
        for (int i = 0; i < tongues; i++) {
            // Each takes its place round the ring as it catches, a little out of order.
            if (Canvas.hash(401, i) > lit + s) continue;
            float a = (i + 0.4F * Canvas.hash(403, i)) / tongues * Mth.TWO_PI;
            float out = 1.9F + 0.9F * Canvas.hash(405, i) + 0.8F * s;
            Vec3 base = ted.add(Mth.cos(a) * out, 0.05, Mth.sin(a) * out);
            float tall = (0.5F + 0.9F * Canvas.hash(407, i)) * (0.5F + 1.3F * s) * (0.75F + 0.25F * Mth.sin(t * 0.5F + i * 1.7F));
            Vec3 lean = new Vec3(Mth.cos(a), 0, Mth.sin(a)).scale(0.25 + 0.6 * s);
            com.jayptucker.heroesevolved.client.effects.setpiece.PyroArt.emberFlame(c, base, base.add(lean).add(0, tall, 0),
                    0.16F + 0.12F * s, t * 0.31F + i * 2.1F, 0.85F * lit);
        }
    }

    /**
     * Close on his head, the heat coming off him in sheets: flame streaming sideways off his shoulders and past his face,
     * away from the lens, the way a strong wind would carry it.
     */
    private static void heatPast(Canvas c, Vec3 chest, float t) {
        if (!c.soft() && !c.glow()) return;
        Vec3 cam = c.camera(), toCam = cam.subtract(chest).multiply(1, 0, 1).normalize();
        Vec3 across = toCam.cross(Canvas.UP).normalize();
        float k = Mth.clamp((t - Finale.TED_CLOSE) / 6F, 0, 1);
        for (int i = 0; i < 7; i++) {
            float h = Canvas.hash(411, i), cycle = (t * 0.09F + h) % 1;
            Vec3 base = chest.add(0, -0.3 + 0.8 * Canvas.hash(413, i), 0).add(toCam.scale(-0.15 + 0.3 * Canvas.hash(417, i)));
            Vec3 tip = base.add(across.scale(1.2 + 1.8 * cycle)).add(0, 0.25 + 0.5 * cycle, 0);
            com.jayptucker.heroesevolved.client.effects.setpiece.PyroArt.emberFlame(c, base, tip, 0.14F + 0.1F * h,
                    t * 0.45F + i * 1.9F, 0.8F * k * (1 - cycle * cycle));
        }
    }

    /**
     * The blast through the closing breach: white-hot in the mouth while it's open, fire pouring out of it down the hall
     * with smoke rolling behind, its leading face a wall of flame that comes at the player's own eyes and reaches them as
     * they're thrown ({@link Finale#burst}, which the server's throw keeps to). It leaves the mouth along the hall and
     * bends to whoever is watching, so it meets each player where they stand. Clouds about to cover the lens fade, so
     * the wall fills the view without slicing through it; the server's white flash covers the moment it arrives.
     */
    private static void burst(Canvas c, Finale f, float t) {
        float d = Finale.burst(t, reach);
        if (d < 0) return;
        float since = t - Finale.SHOCK, fade = 1 - Mth.clamp((t - Finale.THROWN - 10) / 30, 0, 1);
        if (fade <= 0) return;
        Vec3 m = LastDayFinale.mouth(f.exit());
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        float open = f.open(t), in = Mth.clamp(since / 3, 0, 1);
        if (c.glow()) {
            // White-hot in the mouth while it's open.
            if (open > 0.01F) {
                c.glow(m, 1.4F + 1.4F * in, WHITE, 0.95F * open * in);
                c.glow(m.add(0, 0, 0.7), 2.8F, HEAT, 0.6F * open * in);
            }
            // Its leading face: a ring of heat on the front's plane, and a glow inside it.
            Vec3 axis = burstAxis(d), front = m.add(axis.scale(d));
            float r = 1.2F + Math.min(d, 4) * 0.35F, near = lens(front, eye, r);
            c.ring(front, axis, r, 0.3F, since * 0.05F, since * 0.05F + Mth.TWO_PI, HEAT, 0.8F * fade * near);
            c.glow(front, r * 1.3F, EMBER, 0.55F * fade * near);
        }
        if (c.soft()) {
            // The column: flame at the front, burning out into smoke behind it.
            for (int i = 0; i < 20; i++) {
                float h = Canvas.hash(211, i), g = Canvas.hash(223, i), e = Canvas.hash(227, i);
                float s = d * (0.12F + 0.88F * (i + h) / 20), behind = d - s, wide = Math.min(1, s / 2.5F);
                Vec3 axis = burstAxis(s), side = new Vec3(axis.z, 0, -axis.x).normalize();
                Vec3 at = m.add(axis.scale(s)).add(side.scale((g - .5) * 2.2 * wide)).add(0, (e - .5) * 1.5 * wide, 0);
                float r = 0.55F + Math.min(s, 4) * 0.3F + 0.3F * h, heat = Mth.clamp(1 - behind / 3.5F, 0, 1);
                float a = 0.85F * fade * lens(at, eye, r);
                if (a < 0.01F) continue;
                c.cloud(at, r, r * 0.8F, r, i, since * 0.03F + i, a, heat > 0.3F ? Shades.fire(heat) : Shades.smoke(c, ASH, heat * 2));
            }
        }
    }

    /** Which way the blast runs {@code s} blocks from the mouth: straight down the hall, bending to the player's eyes. */
    private static Vec3 burstAxis(float s) {
        float k = Mth.clamp((s - 1) / (float) Math.max(reach - 1, 1), 0, 1);
        Vec3 way = new Vec3(0, 0, 1).lerp(toward, k);
        return way.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : way.normalize();
    }

    /** 1 for a cloud of radius {@code r} well clear of the lens, falling to 0 as it is about to cover it. */
    private static float lens(Vec3 at, Vec3 eye, float r) {
        return (float) Mth.clamp((at.distanceTo(eye) - r * 0.6) / 1.2, 0, 1);
    }

    /** Ash and embers off someone coming apart in the front. */
    private static void ash(Canvas c, Finale f, Vec3 at, float t, int seed) {
        float k = burned(f, at, t);
        if (k <= 0 || k >= 1.2F) return;
        Vec3 wind = at.subtract(LastDayFinale.mouth(f.entry()).add(0, 0, -260)).multiply(1, 0, 1).normalize();
        for (int i = 0; i < 10; i++) {
            float h = Canvas.hash(41 + seed, i), along = Mth.clamp(k * 1.4F - h * 0.4F, 0, 1);
            Vec3 bit = at.add(0, 0.3 + h * 1.5, 0).add(wind.scale(along * (2 + 4 * h))).add(0, along * h, 0);
            if (c.glow() && along < 0.7F) c.glow(bit, 0.08F + 0.06F * h, EMBER, 0.9F * (1 - along));
            if (c.soft() && along > 0.1F) c.cloud(bit, 0.2F + along * 0.5F, 0.15F + along * 0.3F, 0.2F + along * 0.5F, i, t * 0.01F,
                    0.5F * (1 - along), Shades.smoke(c, ASH, 0));
        }
        if (c.glow() && k < 0.9F) c.glow(at.add(0, 1, 0), 0.9F, HEAT, 0.5F * (1 - k));
    }
}
