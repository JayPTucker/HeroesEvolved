package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.town.PictureHouse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.jayptucker.heroesevolved.reborn.ReunionGeometry.*;

/**
 * Claire coming in at Peter's door, on the screens of whoever came with her ({@code reborn/Reunion}): the lens, and where the
 * players in it look. Everything is on {@code reborn/ReunionGeometry}'s beats, and every place but those in the wood is in the
 * shop's own drawing. The shop is one narrow aisle there, so the lens stands in it with them, or over the shelf by the window.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ReunionFilm {
    private static @Nullable GirdersPayload told;
    private static @Nullable PictureHouse.Spot shop;
    private static @Nullable ClientLevel where;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) {
            if (t < DARK) return Math.max(1 - Mth.clamp(t / 10, 0, 1), Mth.clamp((t - GOES) / (DARK - GOES), 0, 1));
            return Math.max(1 - Mth.clamp((t - LIGHT) / 12, 0, 1), Mth.clamp((t - (END - 12)) / 12, 0, 1));
        }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) {}
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return ReunionFilm.looks(t); }
        // (In the wood they stand as they came; and in the dark they are put in the shop.)
        @Override public @Nullable Vec3 stands(Player who, int t) {
            int i = told == null || shop == null ? -1 : told.people().indexOf(who.getId());
            return t < DARK || i < 0 ? FilmBodies.spot(who) : at(player(i));
        }
    };

    private ReunionFilm() {}

    static void begin(GirdersPayload p, ClientLevel level) {
        told = p;
        shop = p.spot();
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
    /** The shop it plays in while it is on this screen, for the drawing of the string; null else. */
    public static @Nullable PictureHouse.Spot shows(float partial) { return t(partial) >= DARK && here() ? shop : null; }

    /** One of them carries Lily's scarf; the rest have nothing in their hands. Null for anybody else. */
    static @Nullable ItemStack holds(LivingEntity who, boolean main) {
        if (told == null || !here() || !playing() || !told.people().contains(who.getId())) return null;
        return main && told.people().getFirst() == who.getId() ? FilmHands.SCARF : ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ the lens

    private static Vec3 at(Vec3 in) { return shop.at(in.x, in.y, in.z); }
    private static Vec3[] shot(double x, double y, double z, double tx, double ty, double tz) { return new Vec3[] {shop.at(x, y, z), shop.at(tx, ty, tz)}; }
    private static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }

    private static @Nullable Vec3[] lens(float t) {
        if (told == null || shop == null || where == null) return null;
        if (t < DARK) return through(t);
        // Over his hands: an old man winding string, and the light coming in round somebody at the door behind him.
        if (t < SIGN.at() - 4) { float in = k(t, LIGHT, SIGN.at()); return shot(13.02 - .1 * in, 2.66, 7.86 - .16 * in, 12.46, 2.44, 5.6); }
        // From behind her: his back, and what is in his hands.
        if (t < DROPS - 2) { float in = k(t, SIGN.at() - 4, DROPS); return shot(13.0, 2.74, 2.96 + .12 * in, 12.34, 2.36, 6.2); }
        // Along the floor: it runs all the way to her, and he still doesn't turn round.
        if (t < LATE.at() - 6) { float in = k(t, DROPS, LATE.at() - 6); return shot(13.3, 1.2 + .06 * in, 3.1, 12.6, 1.55 + .2 * in, 6.1); }
        // His face, and hers behind it, out of reach.
        if (t < TURNS + 8) { float in = k(t, LATE.at() - 6, TURNS); return shot(12.0 + .06 * in, 2.6, 7.72 - .42 * in, 12.52, 2.58, 5.9); }
        // Over her shoulder as he turns.
        if (t < OLD.at() - 4) { float in = k(t, TURNS + 8, OLD.at()); return shot(13.02, 2.72, 2.98 + .1 * in, 12.42, 2.6, 6.2); }
        // Hers.
        if (t < ARM.at() - 4) { float in = k(t, OLD.at() - 4, ARM.at()); return shot(12.02, 2.6, 5.74 - .22 * in, 12.5, 2.56, 3.75); }
        // He comes to her, saying it.
        if (t < NOW.at() - 3) { float in = k(t, ARM.at(), NOW.at()); return shot(13.0, 2.7, 2.86 - .04 * in, 12.4, 2.58, 5.6); }
        if (t < WEEPS + 4) { float in = k(t, NOW.at() - 3, WEEPS); return shot(12.02, 2.58, 5.1 - .1 * in, 12.52, 2.56, 3.7); }
        // Both of them, over the shelf by the window, for as long as it takes and with no cut in it: nearer while he says what the nine years were.
        if (t < ANY.at() - 8) { float in = k(t, WEEPS + 4, ANY.at() - 8); return shot(9.55 + 1.35 * in, 2.66, 4.36 + .1 * in, 12.5, 2.22 + .18 * in, 4.58); }
        // And then past her, at all of them, with the lens where they stand.
        if (t < ANY.at() + 26) { float in = k(t, ANY.at() - 8, ANY.at() + 26); return shot(10.8 + .12 * in, 2.64, 4.08, 12.5, 2.52, 5.02); }
        // Them. (From this side of the tall pot at the end of the shelf, which takes up half the picture from any nearer the door.)
        if (t < SEES) { float in = k(t, ANY.at() + 26, SEES); return shot(11.9 - .15 * in, 2.8, 4.2, 8.7, 2.3, 4.9); }
        // Her sleeve; his hand under hers.
        if (t < GONE.at() - 3) { float in = k(t, SEES, GONE.at()); return shot(11.28 + .1 * in, 2.52, 4.02, 12.46, 2.06, 4.66); }
        // Him, telling her.
        if (t < CAREFUL.at() - 3) { float in = k(t, GONE.at(), CAREFUL.at()); return shot(11.78 + .1 * in, 2.6, 4.1 + .05 * in, 12.5, 2.54, 5.22); }
        // Her, hearing it.
        if (t < SHOW.at() - 3) { float in = k(t, CAREFUL.at(), SHOW.at()); return shot(11.8 + .12 * in, 2.6, 4.96 - .08 * in, 12.5, 2.54, 4.18); }
        // The two of them; and then what he is looking at.
        if (t < SCARF + 6) { float in = k(t, SHOW.at(), SCARF); return shot(10.4 - .3 * in, 2.56, 4.2, 12.5, 2.34, 4.7); }
        float in = k(t, SCARF, END);
        return shot(11.35 - .35 * in, 2.6, 4.3, player(0).x, 2.12, player(0).z);
    }

    /** In the wood, from behind her and on past her shoulder: a door standing among the trees, and through it a shop, and somebody's back. */
    private static @Nullable Vec3[] through(float t) {
        Entity her = where.getEntity(told.lily());
        if (her == null) return null;
        Vec3 look = Vec3.directionFromRotation(0, her.getYRot()), feet = her.position();
        float in = k(t, LOOKS, DARK), side = 1;
        // (Low, for the leaves begin two blocks up; and on her other side if a trunk is in the way of this one.)
        for (float u = 0; u < .8F && side > 0; u += .2F) if (!where.getBlockState(BlockPos.containing(past(feet, look, u, 1))).getCollisionShape(where, BlockPos.ZERO).isEmpty()) side = -1;
        return new Vec3[] {past(feet, look, in, side), feet.add(look.scale(6)).add(0, 1.35, 0)};
    }
    /** So much of the way past her, clear of her shoulder, and then in front of the doorway. */
    private static Vec3 past(Vec3 feet, Vec3 look, float in, float side) {
        return feet.add(look.scale(-1.7 + 2.55 * in)).add(new Vec3(-look.z, 0, look.x).scale(side * (.78 - .74 * k(in, .6F, 1)))).add(0, 1.72, 0);
    }

    /** In the wood the lens is where whoever came with her stands: nobody is in front of it but her. (Before every pose drawn on a player, which a body never drawn mustn't start.) */
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void clear(RenderPlayerEvent.Pre event) {
        float t = t(event.getPartialTick());
        if (t >= 0 && t < DARK && here() && event.getEntity().position().add(0, 1.2, 0).distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) < NEAR * NEAR)
            event.setCanceled(true);
    }
    private static final double NEAR = 3.4;

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t < 0) return;
        event.setFOV(t < DARK ? 54 - 6 * k(t, LOOKS, DARK) : t < SIGN.at() - 4 ? 62 : t < DROPS - 2 ? 60 : t < LATE.at() - 6 ? 66 : t < TURNS + 8 ? 58 : t < OLD.at() - 4 ? 58 : t < ARM.at() - 4 ? 48 : t < NOW.at() - 3 ? 56
                : t < WEEPS + 4 ? 46 : t < ANY.at() - 8 ? 50 : t < ANY.at() + 26 ? 44 : t < SEES ? 62 : t < GONE.at() - 3 ? 46 : t < CAREFUL.at() - 3 ? 56 : t < SHOW.at() - 3 ? 51 : t < SCARF + 6 ? 50 : 46);
    }

    // ------------------------------------------------------------------ what they look at

    private static @Nullable Vec3 looks(int t) {
        if (told == null || shop == null) return null;
        if (t < DARK) { Entity her = where == null ? null : where.getEntity(told.lily()); return her == null ? null : her.position().add(Vec3.directionFromRotation(0, her.getYRot()).scale(3)).add(0, 1.5, 0); }
        return at((t < SIGN.at() || t >= DROPS && t < OLD.at() || t >= PARTS ? t < HUG ? HIS : COMES_TO : STEP).add(0, 1.5, 0));
    }
}
