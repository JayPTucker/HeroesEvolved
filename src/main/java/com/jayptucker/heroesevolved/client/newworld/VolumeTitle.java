package com.jayptucker.heroesevolved.client.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.GroundLetters;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.town.FirstTownClient;
import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import com.jayptucker.heroesevolved.render.FlareSkyRenderer;
import com.jayptucker.heroesevolved.render.PoseBracket;
import com.jayptucker.heroesevolved.town.LabGeometry;
import com.jayptucker.heroesevolved.town.TownAheadPayload;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The volume's title, once you have struck the new world (its clock is {@link LandfallClient}'s, its numbers {@link
 * VolumeGeometry}'s): the lens looks straight down on bare ground and goes slowly forward onto lettering that lies flat on it,
 * white with a soft shadow, as if painted there; it never stops, but goes on, up the screen, over you lying sprawled in
 * your crater and past you; then it rises and flies on over the land to the first town, the day going down to dusk meanwhile, and comes to rest
 * over its first roofs, the lamp on its dome sweeping round ({@code setpiece/LampArt}) and the chapter's title hanging in the sky in the same letters. All of that is
 * the world ({@code newworld/TitleLand} has it sent here in time). Where there is no first town by where you struck, it
 * looks up at the flaring sun instead ({@code render/FlareSkyRenderer}, on a sky of the film's own hour).
 *
 * <p>The lettering is laid over the land itself ({@link GroundLetters}), so it follows it and still reads true as it passes
 * under. Which way is forward is chosen once, for the most level, open ground to letter that isn't far off the way it will look. Only
 * you see it.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class VolumeTitle {
    private static final ResourceLocation LETTERS = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/effect/volume_two.png"),
            CHAPTER = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/effect/chapter_one.png");
    /** How far off the chapter's title is drawn (nothing hides it, so only its size on screen counts). */
    private static final float SKY = 40;
    /** Ways round tried for the one to face. */
    private static final int WAYS = 16;

    /** The ground they struck, the way up the screen, and the height the lens keeps; null when there is no title. */
    private static @Nullable Vec3 at;
    private static float yaw;
    private static double high;
    /** Where the sun stands on the film's sky, and the hour that puts it there. */
    private static Vec3 sun = new Vec3(0, 1, 0);
    private static int hour;
    /** The first town, if it goes there: what is known of it, its middle, and where the lens comes to rest by it. */
    private static TownAheadPayload.@Nullable Place town;
    private static Vec3 middle = Vec3.ZERO, rest = Vec3.ZERO;
    /** How much higher than its plain climb it flies half way, to clear what stands there. */
    private static double arched;
    /** The world's own time of day (and when it was that) and rain, put back after; and the hour the film last set. */
    private static long day, dayAt, set;
    private static float wet, thunder;
    /** The lettering on the land ({@link GroundLetters}). */
    private static @Nullable GroundLetters letters;

    private VolumeTitle() {}

    /** The title begins over the ground struck at {@code struck}. */
    static void begin(Vec3 struck) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        at = struck;
        com.jayptucker.heroesevolved.client.Warmup.picture(CHAPTER);
        town = FirstTownClient.town();
        if (town != null) {
            middle = town.middle();
            if (!VolumeGeometry.seen(struck, middle)) town = null;
        }
        double best = Double.MAX_VALUE;
        Vec3 east = FlareSkyRenderer.sunAt(VolumeGeometry.EAST), west = FlareSkyRenderer.sunAt(VolumeGeometry.WEST);
        for (int i = 0; i < WAYS; i++) {
            float way = i * 360F / WAYS;
            float turnEast = Math.abs(Mth.wrapDegrees(bearing(east) - way)), turnWest = Math.abs(Mth.wrapDegrees(bearing(west) - way));
            float turn = town != null ? Math.abs(Mth.wrapDegrees(bearing(middle.subtract(struck)) - way)) : Math.min(turnEast, turnWest);
            // It turns to the town, or the sun, as it looks up: a quarter turn at most, and less is better.
            double rough = rough(mc.level, struck, way) + turn * turn / 4000 + (turn > 60 ? 100 : 0);
            if (rough < best) {
                best = rough;
                yaw = way;
                hour = turnEast < turnWest ? VolumeGeometry.EAST : VolumeGeometry.WEST;
                sun = turnEast < turnWest ? east : west;
            }
        }
        day = mc.level.getDayTime();
        dayAt = mc.level.getGameTime();
        wet = mc.level.getRainLevel(1);
        thunder = mc.level.getThunderLevel(1);
        set = day;
        sky(0);
        // Over whatever stands in sight of it.
        high = struck.y + VolumeGeometry.UP;
        for (double along = -VolumeGeometry.START - 7; along <= 14; along++) for (double across = -9; across <= 9; across++) {
            Vec3 p = place(struck, yaw, along, across);
            high = Math.max(high, GroundLetters.top(mc.level, Mth.floor(p.x), Mth.floor(p.z)) + 5);
        }
        Vec3 held = place(struck, yaw, -VolumeGeometry.FROM, 0);
        letters = new GroundLetters(mc.level, LETTERS, place(struck, yaw, -VolumeGeometry.SHORT, 0), yaw, new Vec3(held.x, high, held.z));
        Vec3 from = place(struck, yaw, -VolumeGeometry.TO, 0);
        from = new Vec3(from.x, high, from.z);
        if (town != null) {
            rest = VolumeGeometry.rest(struck, middle, mc.gameRenderer.getRenderDistance());
            rest = new Vec3(rest.x, Math.max(middle.y + VolumeGeometry.REST_UP, high), rest.z);
            arched = 0;
            HeroesEvolved.LOGGER.info("The volume's title at {} {} {}, facing {}, the town {} blocks off at {}, the lens to rest {} from its middle (roughness {})", Mth.floor(struck.x), Mth.floor(struck.y), Mth.floor(struck.z), yaw,
                    Math.round(middle.subtract(struck).horizontalDistance()), Math.round(bearing(middle.subtract(struck))), Math.round(rest.subtract(middle).horizontalDistance()), Math.round(best * 10) / 10.0);
            return;
        }
        // No cloud before the sun: its light has torn them.
        com.jayptucker.heroesevolved.client.sky.ClientCloudHoles.local(from.add(sun.scale(20)), from.add(sun.scale(900)), 96, 100, 1, VolumeGeometry.TITLE * 3, false);
        HeroesEvolved.LOGGER.info("The volume's title at {} {} {}, facing {}, the sun at {} {} up (roughness {})", Mth.floor(struck.x), Mth.floor(struck.y), Mth.floor(struck.z), yaw, Math.round(bearing(sun)), Math.round(height()), Math.round(best * 10) / 10.0);
    }

    static void end() {
        if (at == null) return;
        at = null;
        letters = null;
        town = null;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        level.getLevelData().setDayTime(day + level.getGameTime() - dayAt);
        level.setRainLevel(wet);
        level.setThunderLevel(thunder);
    }

    private static float bearing(Vec3 way) { return (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG); }

    /** How high the sun stands, in degrees. */
    private static float height() { return (float) Math.toDegrees(Math.asin(Mth.clamp(sun.y, -1, 1))); }

    /** The film's own sky: its hour, and dry. What the server says of either meanwhile is kept for after. */
    private static void sky(float t) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        long now = level.getDayTime();
        // The clock runs on by itself a tick at a time from where the film set it; anything else is the server's word.
        if (Math.abs(now - set) > 40) { day = now; dayAt = level.getGameTime(); }
        set = day - Math.floorMod(day, 24000L) + (town == null ? hour : Math.round(VolumeGeometry.hour(t)));
        level.getLevelData().setDayTime(set);
        if (level.getRainLevel(1) > 0) { wet = level.getRainLevel(1); level.setRainLevel(0); }
        if (level.getThunderLevel(1) > 0) { thunder = level.getThunderLevel(1); level.setThunderLevel(0); }
    }

    /** Every frame, after the server's words are read and before anything is drawn. */
    @SubscribeEvent public static void frame(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event) { if (on()) sky(t(event.getPartialTick().getGameTimeDeltaPartialTick(false))); }

    /** How far along the flare the title's sun shows is, or -1 with no title up ({@link LandfallClient#flare}, for the sky). */
    public static float flare(float partial) {
        float t = t(partial);
        // It is the town they are to look at, not that.
        return t < 0 ? -1 : town != null ? VolumeGeometry.FLARE_FROM : VolumeGeometry.flare(t);
    }

    /** Ticks into the title, or -1 when it isn't up. */
    public static float t(float partial) { return at == null ? -1 : LandfallClient.title(partial); }

    /** Whether the title is on screen. */
    public static boolean on() { return t(0) >= 0; }

    /** Whether it is the first town that it goes on to. */
    public static boolean town() { return town != null && on(); }

    /**
     * Which way the dome's lamp points (radians) as the title looks at it: round as ever, and at the lens at {@link VolumeGeometry#FACES};
     * or null when it isn't looking at it, and the lamp turns by the world's clock.
     */
    public static @Nullable Double lamp(float partial) {
        float t = t(partial);
        if (town == null || t < 0) return null;
        return Math.atan2(rest.z - town.lamp().getZ() - .5, rest.x - town.lamp().getX() - .5) + (t - VolumeGeometry.FACES) / LabGeometry.SWEEP * Math.PI * 2;
    }

    /** The lens {@code t} ticks in on its way to the town, from {@code over}, where it would be if it stayed. */
    private static Vec3 flight(Vec3 over, float t) {
        double k = VolumeGeometry.flown(t);
        // It climbs early, and is level again by the time it is over the first roofs.
        return new Vec3(Mth.lerp(k, over.x, rest.x), Mth.lerp(1 - (1 - k) * (1 - k), over.y, rest.y) + arched * 4 * k * (1 - k), Mth.lerp(k, over.z, rest.z));
    }

    /** What the game takes for its view as it picks the land to build and draw: {@code seen}, but everything under the lens and before it on its way to the town, so that is there when it looks up. */
    public static Frustum ahead(Camera camera, Frustum seen) {
        return town() ? LoadingFall.facing(camera, bearing(middle.subtract(at)), 45, 172) : seen;
    }

    /**
     * The middle of the land the game builds and draws, for a lens at {@code lens}: that, or while the title goes to the town as far
     * on toward it as leaves the lens well inside. So the town is built in the long seconds the lens spends over the ground, and not once it is nearly there.
     */
    public static Vec3 drawn(Vec3 lens) {
        if (!town()) return lens;
        Vec3 way = new Vec3(middle.x - lens.x, 0, middle.z - lens.z);
        double off = way.length();
        return off < 1 ? lens : lens.add(way.scale(Math.clamp(Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 - 48, 0, off / 2) / off));
    }

    /** How much of the sun is in the title's sky: it goes down as the lens turns to the town, or it would stand in the corner of the picture, or behind the lettering. */
    public static float sun(float partial) {
        float t = t(partial);
        return town == null || t < 0 ? 1 : 1 - VolumeGeometry.soft((t - VolumeGeometry.LOOK + 30) / 60F);
    }

    /** Looks at the land it has still to fly over (more of it is here all the time) and climbs in time for whatever stands on it. */
    private static void climb(ClientLevel level, float t) {
        double need = 0, higher = 0;
        for (float at = Math.max(t, VolumeGeometry.FLY_FROM); at < VolumeGeometry.TITLE; at += 8) {
            double k = VolumeGeometry.flown(at), bend = 4 * k * (1 - k), top = Double.NEGATIVE_INFINITY;
            Vec3 p = flight(over(at), at);
            for (int[] by : new int[][]{{0, 0}, {5, 0}, {-5, 0}, {0, 5}, {0, -5}}) {
                BlockPos column = BlockPos.containing(p.x + by[0], 0, p.z + by[1]);
                if (level.hasChunkAt(column)) top = Math.max(top, GroundLetters.top(level, column.getX(), column.getZ()));
            }
            double lacks = top + VolumeGeometry.OVER - (p.y - arched * bend);
            // Where it comes to rest there is no arch left to lift it over anything: it rests higher.
            if (k > .85) higher = Math.max(higher, lacks);
            else if (k > .02) need = Math.max(need, lacks / bend);
        }
        rest = rest.add(0, Math.min(.3, higher), 0);
        arched += (Math.min(60, need) - arched) * .06;
    }

    /** The land under the lettering, looked at again now and then: rubble still coming down lands on it. */
    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (at == null || mc.level == null || mc.player == null) return;
        if (letters != null) letters.tick(mc.level);
        if (town != null) climb(mc.level, t(0));
        lie(mc.player);
    }

    /** The face looking straight up from the body. */
    private static void lie(LocalPlayer p) {
        p.yRotO = p.yBodyRot = p.yBodyRotO = p.yHeadRot = p.yHeadRotO = p.getYRot();
        p.setXRot(0);
        p.xRotO = 0;
    }

    /**
     * The body, turned to lie with its head up the screen and a little off true, its middle where they struck. A sleeping
     * player with no bed is drawn with the head to the west whatever way they face ({@code getBedOrientation} says UP,
     * which vanilla reads as no turn at all), so its own render is turned.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void turn(RenderPlayerEvent.Pre event) {
        if (!sprawled(event.getEntity())) return;
        var pose = event.getPoseStack();
        PoseBracket.open(pose, event.getEntity(), PoseBracket.Kind.PLAYER);
        pose.mulPose(Axis.YP.rotationDegrees(90 - yaw + 13));
        pose.translate(.95, 0, 0);
    }

    @SubscribeEvent public static void turned(RenderPlayerEvent.Post event) { PoseBracket.close(event.getPoseStack(), event.getEntity(), PoseBracket.Kind.PLAYER); }

    /** The ground they struck, while the title is on it; else null. */
    public static @Nullable Vec3 ground() { return on() ? at : null; }

    /** Whether this body is the one lying in the shot: {@code PowerArmPoses} throws its limbs out. */
    public static boolean sprawled(Player p) { return at != null && p == Minecraft.getInstance().player && on(); }

    /** The lens, or null when the title isn't up. */
    static @Nullable TempestCamera.Shot shot(float partial) {
        float t = t(partial);
        if (t < 0) return null;
        Vec3 over = over(t);
        float up = VolumeGeometry.up(t);
        if (town != null) {
            // Looking up, it turns to the town as it flies there.
            Vec3 eye = flight(over, t), way = middle.subtract(eye);
            return new TempestCamera.Shot(eye, yaw + Mth.wrapDegrees(bearing(way) - yaw) * up, Mth.lerp(up, 90, pitch(eye)));
        }
        // Looking up, it turns to the sun.
        return new TempestCamera.Shot(over, yaw + Mth.wrapDegrees(bearing(sun) - yaw) * up, Mth.lerp(up, 90, VolumeGeometry.SUN_OVER - height()));
    }

    /** How far down it looks at the town from {@code eye} (degrees), its lamp always clear of the lettering. */
    private static float pitch(Vec3 eye) {
        return (float) VolumeGeometry.pitch(down(middle.subtract(eye)), down(Vec3.atCenterOf(town.lamp()).subtract(eye)));
    }

    /** Where the lens is {@code t} ticks in as it goes over the lettering, the body and past. */
    private static Vec3 over(float t) {
        Vec3 over = at.add(VolumeGeometry.forward(yaw).scale(-VolumeGeometry.away(t, Math.max(1, (high - at.y) / VolumeGeometry.UP))));
        return new Vec3(over.x, high, over.z);
    }

    /** How far under the horizon {@code way} goes, in degrees. */
    private static double down(Vec3 way) { return Math.toDegrees(Math.atan2(-way.y, way.horizontalDistance())); }

    /** One lens for everyone: the lettering must fit the screen whatever their own field of view. */
    @SubscribeEvent public static void lens(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov() && on()) event.setFOV(VolumeGeometry.LENS);
    }

    // ------------------------------------------------------------------
    // The land it lies on
    // ------------------------------------------------------------------

    private static Vec3 place(Vec3 from, float way, double along, double across) {
        Vec3 f = VolumeGeometry.forward(way);
        return from.add(f.x * along - f.z * across, 0, f.z * along + f.x * across);
    }

    /** How badly the land {@code way} from {@code from} would take the lettering: steps, trees, snow, water. */
    private static double rough(ClientLevel level, Vec3 from, float way) {
        double rough = 0;
        int n = 0;
        for (double along = -VolumeGeometry.SHORT - VolumeGeometry.HEIGHT / 2 - 1; along <= -VolumeGeometry.SHORT + VolumeGeometry.HEIGHT / 2 + 1; along++)
            for (double across = -VolumeGeometry.WIDTH / 2 - 1; across <= VolumeGeometry.WIDTH / 2 + 1; across++, n++) {
                Vec3 p = place(from, way, along, across);
                int x = Mth.floor(p.x), z = Mth.floor(p.z);
                double top = GroundLetters.top(level, x, z);
                rough += Math.min(8, Math.abs(top - from.y));
                BlockState s = level.getBlockState(BlockPos.containing(x, top - .01, z));
                if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)) rough += 6;
                // White letters are lost on snow.
                else if (s.is(BlockTags.SNOW) || s.is(BlockTags.ICE) || s.getOptionalValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY).orElse(false)) rough += 3;
                else if (!s.getFluidState().isEmpty()) rough += 1.5;
            }
        // And the bare ground it opens on: nothing standing on it, whatever way it slopes.
        double bare = 0;
        int m = 0;
        for (double along = -VolumeGeometry.START - VolumeGeometry.seen(); along < -VolumeGeometry.SHORT - VolumeGeometry.HEIGHT / 2 - 1; along++)
            for (double across = -9; across <= 9; across += 1.5, m++) {
                Vec3 p = place(from, way, along, across);
                int x = Mth.floor(p.x), z = Mth.floor(p.z);
                double top = GroundLetters.top(level, x, z);
                BlockState s = level.getBlockState(BlockPos.containing(x, top - .01, z));
                bare += Math.min(8, Math.abs(top - from.y)) * .3 + (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) ? 6 : s.getFluidState().isEmpty() ? 0 : 3);
            }
        return rough / n + bare / Math.max(1, m) * .7;
    }

    /** The chapter's title, flat in the sky over the town or before the sun: over the finished picture, so no cloud or shader pack dims it. */
    @SubscribeEvent public static void chapter(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || !on() || t(0) < VolumeGeometry.LOOK) return;
        double wide = VolumeGeometry.WIDTH / VolumeGeometry.UP / 2, tall = VolumeGeometry.HEIGHT / VolumeGeometry.UP / 2;
        // It hangs over the town, however near that is by now; or under the sun.
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        Vec3 eye = town == null ? Vec3.ZERO : flight(over(t), t);
        float turn = bearing(town != null ? middle.subtract(eye) : sun), pitch = (float) (town != null
                ? pitch(eye) - VolumeGeometry.down(VolumeGeometry.LETTERS_UP, VolumeGeometry.LENS)
                : VolumeGeometry.SUN_OVER + VolumeGeometry.LETTERS_UNDER - height());
        double size = town != null ? SKY * VolumeGeometry.LETTERS : SKY;
        Vec3 ahead = Vec3.directionFromRotation(pitch, turn), f = VolumeGeometry.forward(turn), right = new Vec3(-f.z, 0, f.x), up = right.cross(ahead);
        // Over the town it comes up as the lens gets there: before that it lay across the first roofs.
        float seen = town == null ? 1 : VolumeGeometry.soft((t - VolumeGeometry.READ) / 34F);
        if (seen > 0) GroundLetters.hang(event, CHAPTER, ahead.scale(SKY), right.scale(wide * size), up.scale(tall * size), seen);
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES && letters != null && on()) letters.draw(event);
    }
}
