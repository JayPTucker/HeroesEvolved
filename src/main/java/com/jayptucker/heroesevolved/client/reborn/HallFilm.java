package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.reborn.TowerGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.reborn.TowerGeometry.*;

/**
 * What is in Noonday's locked hall, on the screen of whoever went in ({@code reborn/DeepHall}): the open case, the sun on the
 * table with somebody's shadow in it, all the way up the light to whose it is, and what has been waiting on the far side of the
 * table. The light and the shadow are {@code client/effects/setpiece/TowerArt}'s. Every place is in Noonday's own drawing, on
 * {@link TowerGeometry}'s beats.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class HallFilm {
    private static @Nullable GirdersPayload told;
    private static @Nullable Site site;
    private static @Nullable ClientLevel where;
    /** The glass of the light's shaft, out of the way while it plays. */
    private static final Map<BlockPos, BlockState> GLASS = new HashMap<>();

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return HALL_END; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) { return Math.max(1 - Mth.clamp(t / 12, 0, 1), Mth.clamp((t - (HALL_END - 8)) / 6, 0, 1)); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) {
            // Up the light, and out at the top of it.
            if (at == UP_AT - 2) MomentFilm.play(SoundEvents.ELYTRA_FLYING, .35F, 1.5F);
            if (at == HER_AT - 3) MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, .9F, .5F);
            if (at == FIRST_AT) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, 1, .6F);
        }
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return site == null ? null : HallFilm.looks(t); }
        @Override public float quick(Player who, int t) { return t < 2 ? 1 : .16F; }
        @Override public @Nullable Vec3 placed(Player who) {
            int i = told == null || site == null ? -1 : told.people().indexOf(who.getId());
            if (i < 0) return null;
            Vec3 in = hallMark(i);
            return at(in.x, in.y, in.z);
        }
    };

    private HallFilm() {}

    static void begin(GirdersPayload p, ClientLevel level) {
        told = p;
        site = TowerGeometry.site(p.origin(), p.turn());
        where = level;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) mc.setScreen(null);
        clear(level);
        MomentFilm.start(REEL, p.start());
    }
    /**
     * The light comes down between panes of yellow glass, which stand between the lens and everything in the hall: for as long as
     * this plays they are nowhere on this screen, and only the light {@code TowerArt} draws is there.
     */
    private static void clear(ClientLevel level) {
        back();
        BlockPos.betweenClosed(site.cell(15, 1, 15), site.cell(26, 31, 48)).forEach(at -> {
            BlockState is = level.getBlockState(at);
            if (is.is(Blocks.YELLOW_STAINED_GLASS)) { GLASS.put(at.immutable(), is); level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); }
        });
    }
    private static void back() {
        if (here()) GLASS.forEach((at, was) -> { if (where.getBlockState(at).isAir()) where.setBlock(at, was, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); });
        GLASS.clear();
    }
    static void stop() { MomentFilm.stop(REEL); back(); told = null; site = null; where = null; }

    private static boolean here() { return where != null && Minecraft.getInstance().level == where; }
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }
    /** Where it plays, while there is one. */
    public static @Nullable Site site() { return here() ? site : null; }

    // ------------------------------------------------------------------ the lens

    private static Vec3 at(double x, double y, double z) { return site.point(x, y, z); }
    private static Vec3[] shot(double x, double y, double z, double tx, double ty, double tz) { return new Vec3[] {at(x, y, z), at(tx, ty, tz)}; }
    private static float k(float t, float from, float to) { return smooth(t, from, to); }

    private static @Nullable Vec3[] lens(float t) {
        if (site == null) return null;
        // From beside them, over the rail: the hall, and the only light in it.
        if (t < CASE_AT) { float in = k(t, -14, CASE_AT + 16); return shot(31 - 1.7 * in, 10.2 - .7 * in, 25.3 - .2 * in, 21.6 - .9 * in, 4.6 - 1.2 * in, 18.4 - 1.4 * in); }
        // Somebody has been reading.
        if (t < SUN_AT) { float in = k(t, CASE_AT - 10, SUN_AT + 10); return shot(22.6 - .7 * in, 3.4 - .15 * in, 11.6 + .5 * in, 20.4 + .15 * in, 1.9, 14.6); }
        // The sun, scar and all. That is not a scar.
        if (t < UP_AT) { float in = k(t, SUN_AT, UP_AT + 20); return shot(21.7 - .5 * in, 6.4 - 1.5 * in, 21.6 - .9 * in, 20.5 + .15 * in, 2, 18.4 - .2 * in); }
        // Up it.
        if (t < HER_AT) { float u = (t - UP_AT) / (HER_AT - UP_AT); Vec3 eye = shaft(19.4 + 29.6 * u * u * (1.6 - .6 * u)); return shot(eye.x, eye.y + 1.55, eye.z, eye.x, eye.y + 6.5, eye.z + 5); }
        // And there she is, her hand against it.
        if (t < FIRST_AT) { float in = k(t, HER_AT, FIRST_AT + 14); return shot(15.4 + .5 * in, 34.9 - .2 * in, 52.3 + .3 * in, 18.4, 34.4, 54.5); }
        // Across the table from them.
        if (t < BURNS - 4) { float in = k(t, FIRST_AT, BURNS); return shot(20.5 + .35 * in, 3 + .1 * in, 21.9 - .9 * in, 20.5, 3.35, 12.1); }
        // Its face, lit from underneath by the sun.
        if (t < NOON - 4) { float in = k(t, BURNS - 4, NOON); return shot(22.6 - .5 * in, 2.75, 15.9 - .5 * in, 20.5, 3.6, 12.1); }
        if (t < LEAVES + 6) { float in = k(t, NOON - 4, LEAVES); return shot(20.5, 3.05 + .1 * in, 16.7 - .7 * in, 20.5, 3.55, 12.1); }
        // And every light in the place.
        float in = k(t, LEAVES + 6, HALL_END);
        return shot(27.6 + .8 * in, 8.9 + .4 * in, 23.6 + .5 * in, 19.5, 4.2, 14.5);
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t < 0) return;
        event.setFOV(t < CASE_AT ? 62 : t < SUN_AT ? 46 : t < UP_AT ? 58 : t < HER_AT ? 72 + 24 * k(t, UP_AT, HER_AT) : t < FIRST_AT ? 48 : t < BURNS - 4 ? 50 - 6 * k(t, FIRST_AT, BURNS) : t < NOON - 4 ? 44 : t < LEAVES + 6 ? 38 - 4 * k(t, NOON, LEAVES) : 64);
    }

    /** The light in the eyes, coming out at the top of it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void white(RenderGuiEvent.Post event) {
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (t < HER_AT - 9 || t > HER_AT + 9) return;
        float a = t < HER_AT ? k(t, HER_AT - 9, HER_AT - 1) : 1 - k(t, HER_AT, HER_AT + 9);
        event.getGuiGraphics().fill(0, 0, event.getGuiGraphics().guiWidth(), event.getGuiGraphics().guiHeight(), Math.round(255 * a) << 24 | 0xFFF3D6);
    }

    /** What they all look at. */
    private static Vec3 looks(int t) {
        Vec3 to = t < CASE_AT + 30 ? CASE : t < FIRST_AT ? TABLE : t < LEAVES + 8 ? FIRST.add(0, 2.2, 0) : HALL;
        return at(to.x, to.y, to.z);
    }

    /** For previews: a frame of it as the lens would have it. */
    static @Nullable TempestCamera.Shot frame(float t) { return REEL.shot(t); }
}
