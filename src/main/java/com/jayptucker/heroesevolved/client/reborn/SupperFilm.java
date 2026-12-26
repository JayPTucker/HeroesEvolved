package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.town.PictureHouse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.jayptucker.heroesevolved.reborn.SupperGeometry.*;

/**
 * How supper at Guynorman's ends, on the screens of whoever sat down to it ({@code reborn/Supper}): the lens, and where they look. All
 * of it is on {@code reborn/SupperGeometry}'s beats and in the lab's own drawing: the kitchen, and then the street in front of his door.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SupperFilm {
    private static @Nullable GirdersPayload told;
    private static @Nullable PictureHouse.Spot lab;
    private static @Nullable ClientLevel where;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) {
            if (t < DARK + 6) return Math.max(1 - Mth.clamp(t / 8, 0, 1), Mth.clamp((t - DARK) / 4, 0, 1));
            return Math.max(1 - Mth.clamp((t - LIGHT) / 6, 0, 1), Mth.clamp((t - (END - 16)) / 16, 0, 1));
        }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) {}
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return lab == null ? null : at(t < STREET ? HIS.add(0, 1.5, 0) : t < clock(CLOCKS - 2) ? DOOR.add(0, .6, 0) : DOOR.add(0, 9, 8)); }
    };

    private SupperFilm() {}

    static void begin(GirdersPayload p, ClientLevel level) {
        told = p;
        lab = p.spot();
        where = level;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    static void stop() { MomentFilm.stop(REEL); told = null; where = null; }

    private static boolean here() { return where != null && Minecraft.getInstance().level == where; }

    /** Ticks into the film on this screen, or -1. */
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }
    /** The lab it plays in while they are in his kitchen, for the drawing of what is in the drawer; null else. */
    public static @Nullable PictureHouse.Spot shows(float partial) { float t = t(partial); return t >= 0 && t < DARK && here() ? lab : null; }

    /** They came to supper: nothing in their hands. Null for anybody else. */
    static @Nullable ItemStack holds(LivingEntity who) { return told != null && here() && playing() && told.people().contains(who.getId()) ? ItemStack.EMPTY : null; }

    // ------------------------------------------------------------------ the lens

    private static Vec3 at(Vec3 in) { return lab.at(in.x, in.y, in.z); }
    private static Vec3[] shot(double x, double y, double z, double tx, double ty, double tz) { return new Vec3[] {lab.at(x, y, z), lab.at(tx, ty, tz)}; }
    private static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }

    private static @Nullable Vec3[] lens(float t) {
        if (told == null || lab == null || where == null) return null;
        // Him, over his own table; and his eyes go off it.
        if (t < DRAWER) { float in = k(t, 0, DRAWER); return shot(7.7 - .1 * in, 2.72, 24.2 + .12 * in, 6.36, 2.56, 26.62); }
        // What he is looking at: a drawer like any other, and something behind the front of it.
        if (t < BACK) { float in = k(t, DRAWER, BACK); return shot(10.7 + .5 * in, 2.12 - .14 * in, 27.0 + .24 * in, KEPT.x, KEPT.y + .06, KEPT.z); }
        // Low along the table, over the supper on it.
        if (t < AGAIN.at() - 3) { float in = k(t, BACK, AGAIN.at()); return shot(7.0 - .06 * in, 2.42, 23.75 + .2 * in, 6.5, 2.34, 26.42); }
        // Them.
        if (t < SHOUT.at() - 1) { float in = k(t, AGAIN.at() - 3, SHOUT.at()); return shot(6.5, 2.66, 25.75 - .15 * in, 7.5, 2.5, 22.7); }
        // All of it, from the corner over their shoulders.
        if (t < SPENT) { float in = k(t, SHOUT.at() - 1, SPENT); return shot(11.7 - .2 * in, 3.42 - .1 * in, 21.6 + .1 * in, 7.0, 1.95, 25.6); }
        // Her place, and him behind it.
        if (t < DARK + 6) { float in = k(t, SPENT, DARK); return shot(10.3 - .1 * in, 2.6, 23.75, 7.2 + .2 * in, 2.12, 26.0); }
        // The street. His door goes to.
        if (t < FIRST - 6) { float in = k(t, LIGHT, FIRST); return shot(12.4 - .2 * in, 2.9, -8.6 + .5 * in, 10.4, 2.9, 1.2); }
        // Their faces, while they count.
        if (t < clock(5) - 3) { float in = k(t, FIRST - 6, clock(5)); return shot(10.5, 2.75, .2 - .5 * in, 10.2, 2.45, -4.2); }
        // The white dome over all their heads, and the lamps in it.
        float in = k(t, clock(5) - 3, END);
        return shot(8.6 - .3 * in, 3.0 + .5 * in, -13.4 - .8 * in, 10.4, 6.2 + .8 * in, 6);
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t < 0) return;
        event.setFOV(t < DRAWER ? 44 : t < BACK ? 42 : t < AGAIN.at() - 3 ? 46 : t < SHOUT.at() - 1 ? 62 : t < SPENT ? 66 : t < DARK + 6 ? 50 : t < FIRST - 6 ? 58 : t < clock(5) - 3 ? 56 : 62);
    }
}
