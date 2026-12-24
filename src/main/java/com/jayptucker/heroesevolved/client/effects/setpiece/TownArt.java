package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.client.effects.GroundLetters;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.town.TownAheadPayload;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;

/**
 * The first town at dusk, seen from much farther off than the game draws (the volume's title, {@code
 * client/newworld/VolumeTitle}): every building it has, of its own real blocks and where it really stands
 * ({@link TownAheadPayload.House}), its windows lit from inside; the land on the way there and round it, and some trees, which
 * nobody has made yet and so are only likely ones; its street lamps, and the lamp on the dome going round ({@link LampArt}).
 */
public final class TownArt {
    private static final float[] LAND = rgb(0x24301F), WOODS = rgb(0x182216), WARM = rgb(0xFFB765);
    /**
     * The likely land, laid in a fan from the lens: this far to each side of the way to the town (radians), in so many
     * strips; from so many blocks inside the edge of what the game draws (its last chunks are not always there) to so many past the town, in so many rows.
     */
    private static final double SPREAD = 1.2, INSIDE = 60, BEYOND = 520;
    private static final int STRIPS = 72, ROWS = 46;
    /** The trees round the town, and on the way there. */
    private static final int TREES = 220, ON_THE_WAY = 240;
    /** How much of the sky's light its walls still have, and how much haze lies before all of it. */
    private static final float DUSK = .4F, HAZE = .3F;
    /** Its lamp is what they are meant to see: so many times as bright as it is to someone walking there. */
    private static final float LAMP = 1.8F;
    private static final float[] COOL = {.78F, .88F, 1.12F};

    /** One drawing, as a model with its first block at 0, 0, 0; and the middles of its windows. */
    private record Model(OldLandView.Piece piece, List<Vec3> windows) {}
    private static final Map<String, Model> MODELS = new HashMap<>();
    /** Those still being read and lit, off the game's own thread. */
    private static final Map<String, CompletableFuture<Model>> COMING = new HashMap<>();
    private static final Canvas CANVAS = new Canvas();
    /** The land's corners, a strip at a time, and how much of the last light each has; where its trees stand; and where the lens rests, which all of it is laid from. */
    private static Vec3[] land;
    private static float[] shade;
    private static List<Tree> trees = List.of();
    private static Vec3 from = Vec3.ZERO;
    private record Tree(Vec3 at, String kind, float size) {}
    private static BlockPos of;

    private TownArt() {}

    /** Gets the town ready to be seen by a lens that comes to rest at {@code lens}: its models are baked off-thread, so ask some seconds before. */
    public static void prepare(TownAheadPayload.Place town, List<TownAheadPayload.House> houses, ClientLevel level, Vec3 lens) {
        end();
        of = town.bell();
        for (TownAheadPayload.House h : houses) if (Blueprint.exists(h.drawing()))
            COMING.computeIfAbsent(h.drawing(), name -> CompletableFuture.supplyAsync(() -> building(Blueprint.load(name), level), Util.backgroundExecutor()));
        for (String kind : new String[]{"oak", "birch", "spruce"}) COMING.put(kind, CompletableFuture.supplyAsync(() -> tree(kind, level), Util.backgroundExecutor()));
        from = lens;
    }

    /** Puts what has been baked on the graphics card: every tick, until {@link #end}. */
    public static void tick(List<TownAheadPayload.House> houses, ClientLevel level) {
        boolean more = false;
        for (var coming = COMING.entrySet().iterator(); coming.hasNext(); ) {
            var next = coming.next();
            if (!next.getValue().isDone()) continue;
            coming.remove();
            try { MODELS.put(next.getKey(), next.getValue().join()); more = true; }
            catch (RuntimeException broken) { HeroesEvolved.LOGGER.warn("A building of the town far off failed to build: {}", next.getKey(), broken); }
        }
        for (Model m : MODELS.values()) OldLandView.upload(m.piece);
        // The land lies as its houses do.
        if (more && land != null) lay(houses, level);
    }

    public static void end() {
        COMING.values().forEach(late -> late.thenAcceptAsync(m -> m.piece.close(), Minecraft.getInstance()));
        COMING.clear();
        MODELS.values().forEach(m -> m.piece.close());
        MODELS.clear();
        land = null;
        shade = null;
        trees = List.of();
        of = null;
    }

    /** Whether its land is laid, and so it can be drawn. */
    public static boolean laid() { return land != null; }

    // ------------------------------------------------------------------
    // What it is made of
    // ------------------------------------------------------------------

    private static Model building(Blueprint drawing, ClientLevel level) {
        int sx = drawing.width(), sy = drawing.height(), sz = drawing.depth();
        Box box = new Box(sx, sy, sz);
        for (Blueprint.Cell cell : drawing.cells()) box.put(cell.offset().getX() + drawing.anchorX, cell.offset().getY() + drawing.anchorY, cell.offset().getZ() + drawing.anchorZ, cell.state());
        return box.model(level, true);
    }

    private static Model tree(String kind, ClientLevel level) {
        boolean spruce = kind.equals("spruce");
        BlockState log = (spruce ? Blocks.SPRUCE_LOG : kind.equals("birch") ? Blocks.BIRCH_LOG : Blocks.OAK_LOG).defaultBlockState();
        BlockState leaves = (spruce ? Blocks.SPRUCE_LEAVES : kind.equals("birch") ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        int high = spruce ? 11 : 8;
        Box box = new Box(7, high, 7);
        for (int y = 0; y < high; y++) {
            double r = spruce ? y < 2 ? 0 : (high - y) * .3 + (y % 2 == 0 ? .7 : 0) : y < 3 ? 0 : new double[]{2.3, 2.9, 2.6, 1.7, .9}[y - 3];
            for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) if (Math.hypot(x - 3, z - 3) <= r) box.put(x, y, z, leaves);
            if (y < high - 2) box.put(3, y, 3, log);
        }
        return box.model(level, false);
    }

    /** Blocks in a box, and the light in it: the sky's from outside and its own lamps', as the game would spread them. */
    private static final class Box {
        private final int sx, sy, sz;
        private final int[] states;

        Box(int sx, int sy, int sz) {
            this.sx = sx; this.sy = sy; this.sz = sz;
            states = new int[sx * sy * sz];
            java.util.Arrays.fill(states, Block.getId(Blocks.AIR.defaultBlockState()));
        }

        private int index(int x, int y, int z) { return (x * sz + z) * sy + y; }
        private boolean in(int x, int y, int z) { return x >= 0 && y >= 0 && z >= 0 && x < sx && y < sy && z < sz; }
        void put(int x, int y, int z, BlockState state) { if (in(x, y, z)) states[index(x, y, z)] = Block.getId(state); }
        private BlockState at(int i) { return Block.stateById(states[i]); }

        /** Spreads light from every cell {@code from} has any in, one less a block, through whatever isn't solid. */
        private byte[] spread(byte[] from) {
            ArrayDeque<int[]> left = new ArrayDeque<>();
            for (int x = 0; x < sx; x++) for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) if (from[index(x, y, z)] > 1) left.add(new int[]{x, y, z});
            while (!left.isEmpty()) {
                int[] p = left.poll();
                int light = from[index(p[0], p[1], p[2])] - 1;
                for (Direction way : Direction.values()) {
                    int x = p[0] + way.getStepX(), y = p[1] + way.getStepY(), z = p[2] + way.getStepZ();
                    if (!in(x, y, z)) continue;
                    int i = index(x, y, z);
                    if (from[i] >= light || at(i).isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) continue;
                    from[i] = (byte) light;
                    if (light > 1) left.add(new int[]{x, y, z});
                }
            }
            return from;
        }

        Model model(ClientLevel level, boolean house) {
            byte[] sky = new byte[states.length], own = new byte[states.length], light = new byte[states.length];
            for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) for (int y = sy - 1; y >= 0; y--) {
                int i = index(x, y, z);
                if (at(i).isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) break;
                sky[i] = 15;
            }
            for (int i = 0; i < states.length; i++) own[i] = (byte) at(i).getLightEmission(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            spread(sky);
            spread(own);
            for (int i = 0; i < states.length; i++) light[i] = (byte) (sky[i] << 4 | own[i]);
            List<Vec3> windows = new ArrayList<>();
            if (house) for (int x = 0; x < sx; x++) for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) {
                BlockState s = at(index(x, y, z));
                boolean pane = s.getBlock() instanceof IronBarsBlock && s.getBlock() != Blocks.IRON_BARS || s.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS);
                // Those the evening is on the other side of, not the panes of a screen indoors.
                boolean out = false;
                for (Direction way : Direction.Plane.HORIZONTAL) out |= !in(x + way.getStepX(), y, z + way.getStepZ()) || sky[index(x + way.getStepX(), y, z + way.getStepZ())] >= 13;
                if (pane && out && own[index(x, y, z)] >= 5) windows.add(new Vec3(x + .5, y + .5, z + .5));
            }
            BreachSnapshot blocks = new BreachSnapshot(BlockPos.ZERO, sx, sy, sz, states, light, 0, -1, 0x3F76E4);
            return new Model(OldLandView.model(blocks, level, DUSK), windows);
        }
    }

    /**
     * The land: it goes on from where the game's own leaves off, as high as that is there, to the town, where it is at each house
     * as high as that house stands, in slow slopes. Laid once the game's own land has come ({@code VolumeTitle}).
     */
    public static void lay(List<TownAheadPayload.House> houses, ClientLevel level) {
        if (of == null) return;
        double drawn = Minecraft.getInstance().gameRenderer.getRenderDistance();
        Vec3 bell = Vec3.atLowerCornerOf(of), way = bell.subtract(from);
        double far = way.horizontalDistance(), to = Math.atan2(way.z, way.x);
        // The edge of the game's own land, all the way across, as low as it is there: from over it, what lies lower behind it is out of sight, and what lies higher would stand off it.
        double[] rough = new double[STRIPS + 1], edge = new double[STRIPS + 1];
        for (int i = 0; i <= STRIPS; i++) {
            double a = to + SPREAD * (2.0 * i / STRIPS - 1), low = Double.MAX_VALUE;
            for (double d = drawn - 46; d <= drawn - 14; d += 4) {
                int x = Mth.floor(from.x + Math.cos(a) * d), z = Mth.floor(from.z + Math.sin(a) * d);
                if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
                low = Math.min(low, GroundLetters.top(level, x, z));
            }
            rough[i] = low;
        }
        for (int i = 0; i <= STRIPS; i++) {
            double low = Double.MAX_VALUE;
            for (int j = Math.max(0, i - 2); j <= Math.min(STRIPS, i + 2); j++) low = Math.min(low, rough[j]);
            edge[i] = low == Double.MAX_VALUE ? Math.min(from.y - 20, bell.y) : low;
        }
        Vec3[] out = new Vec3[(STRIPS + 1) * (ROWS + 1)];
        for (int i = 0; i <= STRIPS; i++) for (int j = 0; j <= ROWS; j++) {
            double a = to + SPREAD * (2.0 * i / STRIPS - 1), d = Mth.lerp(Math.pow((double) j / ROWS, 1.4), drawn - INSIDE, far + BEYOND);
            out[i * (ROWS + 1) + j] = on(houses, a - to, d, edge[i], drawn, bell, far, to);
        }
        // What light is left comes from the side, low.
        float[] light = new float[out.length];
        for (int i = 0; i <= STRIPS; i++) for (int j = 0; j <= ROWS; j++) {
            Vec3 across = out[Math.min(STRIPS, i + 1) * (ROWS + 1) + j].subtract(out[Math.max(0, i - 1) * (ROWS + 1) + j]);
            Vec3 along = out[i * (ROWS + 1) + Math.min(ROWS, j + 1)].subtract(out[i * (ROWS + 1) + Math.max(0, j - 1)]);
            light[i * (ROWS + 1) + j] = (float) Mth.clamp(1 + 1.7 * across.y / Math.max(1, across.horizontalDistance()) - 1.2 * along.y / Math.max(1, along.horizontalDistance()), .7, 1.35);
        }
        List<Tree> stand = new ArrayList<>();
        for (int i = 0, n = 0; i < TREES * 4 && n < TREES; i++) {
            double a = hash(1201, i) * Mth.TWO_PI, r = 30 + (BEYOND * .8 - 30) * Math.pow(hash(1203, i), .8);
            Vec3 at = bell.add(Math.cos(a) * r, 0, Math.sin(a) * r), off = at.subtract(from);
            if (plant(stand, houses, i, Mth.wrapDegrees((Math.atan2(off.z, off.x) - to) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD, off.horizontalDistance(), edge, drawn, bell, far, to)) n++;
        }
        for (int i = 0, n = 0; i < ON_THE_WAY * 4 && n < ON_THE_WAY; i++)
            if (plant(stand, houses, i + 5000, (hash(1209, i) * 2 - 1) * SPREAD * .8, Mth.lerp(Math.pow(hash(1211, i), .7), drawn * 1.02, Math.max(drawn * 1.1, far - 40)), edge, drawn, bell, far, to)) n++;
        shade = light;
        land = out;
        trees = stand;
    }

    /** The land {@code d} blocks from the lens and {@code a} to the side of the way to the town. */
    private static Vec3 on(List<TownAheadPayload.House> houses, double a, double d, double edge, double drawn, Vec3 bell, double far, double to) {
        double x = from.x + Math.cos(to + a) * d, z = from.z + Math.sin(to + a) * d, dx = x - bell.x, dz = z - bell.z;
        double k = Mth.clamp((d - drawn) / Math.max(40, far - 90 - drawn), 0, 1), there = bell.y + height(houses, dx, dz);
        k = k * k * (3 - 2 * k);
        // Hills on the way, none of them where it meets the game's own land.
        double hills = 34 * Math.sin(Math.PI * k) * (SpaceStage.noise((float) x * .009F, 23, (float) z * .009F) - .45);
        // Under the game's own until that ends.
        double y = Mth.lerp(k, edge, there) + hills - Math.max(0, drawn - 30 - d) * .8;
        if (d < far - 60) {
            // Nothing before the town.
            double aside = Mth.clamp((Math.abs(a) - 90 / far) / .25, 0, 1);
            y = Math.min(y, sight(d, bell, far) - 3 + aside * 40);
        }
        return new Vec3(x, y, z);
    }

    /** How high the line from the lens to the town's ground is, {@code d} blocks off. */
    private static double sight(double d, Vec3 bell, double far) { return Mth.lerp(d / far, from.y, bell.y); }

    /** A tree there, if trees would stand there: in stands, never in a house or on its doorstep, nor before the town. */
    private static boolean plant(List<Tree> stand, List<TownAheadPayload.House> houses, int i, double a, double d, double[] edge, double drawn, Vec3 bell, double far, double to) {
        if (Math.abs(a) >= SPREAD) return false;
        Vec3 at = on(houses, a, d, edge[Mth.clamp((int) Math.round((a / SPREAD + 1) * STRIPS / 2), 0, STRIPS)], drawn, bell, far, to);
        if (SpaceStage.noise((float) (at.x - bell.x) * .03F + 7, 3, (float) (at.z - bell.z) * .03F) < .5F) return false;
        for (TownAheadPayload.House h : houses) if (off(h, at.x - bell.x, at.z - bell.z) <= 7) return false;
        String kind = hash(1205, i) < .5F ? "oak" : hash(1205, i) < .75F ? "spruce" : "birch";
        float size = .8F + .6F * hash(1207, i);
        if (d < far - 40 && Math.abs(a) < 100 / far && at.y + 11 * size > sight(d, bell, far)) return false;
        stand.add(new Tree(at, kind, size));
        return true;
    }

    /** How far {@code x, z} (from the bell) is from a house's walls, roughly. */
    private static double off(TownAheadPayload.House h, double x, double z) {
        Model m = MODELS.get(h.drawing());
        if (m == null) return 1000;
        BreachSnapshot b = m.piece.snapshot;
        BlockPos far = new BlockPos(b.sizeX() - 1, 0, b.sizeZ() - 1).rotate(h.turn()), at = h.at().subtract(of);
        double x0 = at.getX() + Math.min(0, far.getX()), x1 = at.getX() + Math.max(0, far.getX()) + 1, z0 = at.getZ() + Math.min(0, far.getZ()), z1 = at.getZ() + Math.max(0, far.getZ()) + 1;
        return Math.hypot(Math.max(0, Math.max(x0 - x, x - x1)), Math.max(0, Math.max(z0 - z, z - z1)));
    }

    private static float height(List<TownAheadPayload.House> houses, double x, double z) {
        double sum = 0, weight = 0, near = 1000;
        for (TownAheadPayload.House h : houses) {
            double off = off(h, x, z), w = 1 / (4 + off * off);
            sum += (h.at().getY() + .9 - of.getY()) * w;
            weight += w;
            near = Math.min(near, off);
        }
        double wild = Mth.clamp((near - 12) / 90, 0, 1);
        return (float) ((weight == 0 ? 0 : sum / weight) + wild * wild * 22 * (SpaceStage.noise((float) x * .012F, 11, (float) z * .012F) - .42));
    }

    // ------------------------------------------------------------------
    // Drawing it
    // ------------------------------------------------------------------

    /**
     * The town over the finished picture, at AFTER_LEVEL, behind whatever the world drew before it: {@code turn} is the way the dome's
     * lamp points, in radians.
     */
    public static void draw(RenderLevelStageEvent event, TownAheadPayload.Place town, List<TownAheadPayload.House> houses, double turn) {
        Minecraft mc = Minecraft.getInstance();
        if (land == null || mc.level == null || !town.bell().equals(of)) return;
        Vec3 eye = event.getCamera().getPosition();
        Canvas c = CANVAS;
        c.cx = eye.x; c.cy = eye.y; c.cz = eye.z;
        c.partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        c.level = mc.level;
        c.daylight = 1;
        c.lag = 0;
        // Past what the game draws, all of it is drawn nearer and as much smaller, so that it looks the same (as its lamp is).
        double near = LampArt.near(mc, Vec3.atCenterOf(town.lamp()).distanceTo(eye));
        float lit = LampArt.lit(mc.level);
        var view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.set(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        float fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
        FogShape shape = RenderSystem.getShaderFogShape();
        float[] haze = RenderSystem.getShaderFogColor().clone();
        try {
            mc.getMainRenderTarget().bindWrite(false);
            state(false);
            clear();
            SpaceStage.pass(c, Canvas.Pass.SOFT, set -> ground(set, eye, near, haze));
            // Its walls, with the evening's haze before them.
            RenderSystem.setShaderFogStart(0);
            RenderSystem.setShaderFogEnd((float) (Vec3.atCenterOf(of).distanceTo(eye) * near / HAZE));
            RenderSystem.setShaderFogShape(FogShape.SPHERE);
            Vec3 look = new Vec3(event.getCamera().getLookVector());
            for (Tree tree : trees) {
                Model m = MODELS.get(tree.kind);
                Vec3 at = tree.at.subtract(eye);
                if (at.normalize().dot(look) < .5) continue;
                // Those round the town are drawn as much nearer as it is, so that they and its houses stand before each other as they should.
                double nearer = tree.at.distanceTo(Vec3.atLowerCornerOf(of)) < 160 ? near : nearer(at.length(), eye, near);
                at = at.scale(nearer);
                float s = (float) nearer * tree.size;
                OldLandView.model(mc, m.piece, new Matrix4f().translation((float) at.x, (float) at.y, (float) at.z).scale(s).translate(-3.5F, 0, -3.5F), COOL);
            }
            for (TownAheadPayload.House h : houses) {
                Model m = MODELS.get(h.drawing());
                if (m != null) OldLandView.model(mc, m.piece, pose(h, eye, (float) near), COOL);
            }
            clear();
            state(false);
            float lift = EffectShaders.lift();
            RenderSystem.setShaderColor(lift, lift, lift, 1);
            SpaceStage.pass(c, Canvas.Pass.SOFT, set -> LampArt.draw(set, town, lit, turn, LAMP));
            Radiance.flush(c);
            state(true);
            SpaceStage.pass(c, Canvas.Pass.GLOW, set -> windows(set, houses, eye, (float) near, lit));
        } catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.warn("The town far off failed to draw", broken);
        } finally {
            RenderSystem.setShaderFogStart(fogStart);
            RenderSystem.setShaderFogEnd(fogEnd);
            RenderSystem.setShaderFogShape(shape);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }

    /** No fog on what is drawn next. */
    private static void clear() {
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        RenderSystem.setShaderFogEnd(Float.MAX_VALUE);
    }

    private static void state(boolean light) {
        RenderSystem.setShader(EffectShaders::positionColor);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (light) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
    }

    /** From a drawing's own cells to where the house stands, from the eye. */
    private static Matrix4f pose(TownAheadPayload.House h, Vec3 eye, float near) {
        Vec3 at = Vec3.atLowerCornerOf(h.at()).subtract(eye).scale(near);
        return new Matrix4f().translation((float) at.x, (float) at.y, (float) at.z).scale(near).translate(.5F, 0, .5F).rotateY(angle(h.turn())).translate(-.5F, 0, -.5F);
    }
    private static float angle(Rotation turn) {
        return switch (turn) { case NONE -> 0; case CLOCKWISE_90 -> -Mth.HALF_PI; case CLOCKWISE_180 -> Mth.PI; case COUNTERCLOCKWISE_90 -> Mth.HALF_PI; };
    }

    /**
     * How many times nearer what is {@code d} blocks off is drawn: nothing nearer than what the game draws is moved, and from there on
     * it closes up, to where the town is drawn, so that the likely land begins behind the real land's edge.
     */
    private static double nearer(double d, Vec3 eye, double near) {
        double drawn = Minecraft.getInstance().gameRenderer.getRenderDistance(), far = Vec3.atLowerCornerOf(of).distanceTo(eye);
        return d <= drawn ? 1 : (drawn + (d - drawn) * Math.max(.05, (far * near - drawn) / Math.max(1, far - drawn))) / d;
    }

    /** The land on the way there and round it, out of the mist at the edge of the game's own and into the haze past the town. */
    private static void ground(Canvas c, Vec3 eye, double near, float[] haze) {
        double drawn = Minecraft.getInstance().gameRenderer.getRenderDistance(), far = Vec3.atLowerCornerOf(of).distanceTo(eye);
        // The farthest first: it hides nothing by itself.
        for (int j = ROWS - 1; j >= 0; j--) for (int i = 0; i < STRIPS; i++) {
            int a = i * (ROWS + 1) + j, b = a + ROWS + 1;
            corner(c, a, eye, near, haze, drawn, far); corner(c, a + 1, eye, near, haze, drawn, far); corner(c, b + 1, eye, near, haze, drawn, far);
            corner(c, a, eye, near, haze, drawn, far); corner(c, b + 1, eye, near, haze, drawn, far); corner(c, b, eye, near, haze, drawn, far);
        }
    }
    private static void corner(Canvas c, int i, Vec3 eye, double near, float[] haze, double drawn, double far) {
        Vec3 p = land[i], way = p.subtract(eye), at = eye.add(way.scale(nearer(way.length(), eye, near)));
        double off = way.horizontalDistance();
        float[] tint = mix(LAND, WOODS, Mth.clamp((SpaceStage.noise((float) (p.x - of.getX()) * .03F + 7, 3, (float) (p.z - of.getZ()) * .03F) - .4F) * 4, 0, 1));
        tint = mix(new float[]{tint[0] * shade[i], tint[1] * shade[i], tint[2] * shade[i]}, haze, (float) Mth.clamp(off < far ? HAZE * off / far : HAZE + .7 * (off - far) / (BEYOND * .8), 0, 1));
        c.v(at.x, at.y, at.z, tint[0], tint[1], tint[2], (float) (Mth.clamp((off - drawn + INSIDE) / 24, 0, 1) * Mth.clamp((far + BEYOND - off) / (BEYOND * .3), 0, 1)));
    }

    /** Lamplight in the windows. */
    private static void windows(Canvas c, List<TownAheadPayload.House> houses, Vec3 eye, float near, float lit) {
        if (lit <= .01F) return;
        for (TownAheadPayload.House h : houses) {
            Model m = MODELS.get(h.drawing());
            if (m == null) continue;
            Matrix4f pose = pose(h, eye, near);
            for (Vec3 w : m.windows) {
                var at = pose.transformPosition(new org.joml.Vector3f((float) w.x, (float) w.y, (float) w.z));
                c.glow(eye.add(at.x, at.y, at.z), .95F * near, WARM, .45F * lit);
            }
        }
    }
}
