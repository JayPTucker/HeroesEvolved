package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.jetbrains.annotations.Nullable;

/**
 * What this client knows of Sylar's last cut (network/LastCutPayload; endgame/LastCut): who runs him through, where,
 * with what, and when his last hit landed, so the film ({@link LastCutFilm}), the drawing
 * ({@code client/effects/setpiece/LastCutArt}) and the wounds ({@link WoundLayer}) all keep the server's beats
 * ({@link LastCutGeometry}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LastCutClient {
    private static @Nullable LastCutPayload cut;
    /** The island's floor and where the hole hangs, as the fight last said (the fight's view goes as it ends). */
    private static float floor = 64;

    private LastCutClient() {}

    /** The server's word. */
    public static void accept(LastCutPayload payload) {
        // (Not by its start: the console can move it to before the world began.)
        if (payload.sylar() < 0) { LastCutFilm.stop(); forget(); return; }
        boolean fresh = cut == null || cut.start() != payload.start() && Math.abs(cut.start() - payload.start()) > 200;
        cut = payload;
        if (EndClientState.view().stage() != 0) floor = EndClientState.view().floor();
        LastCutFilm.begin(fresh);
        HeroesEvolved.LOGGER.info("The last cut: film from tick {}", payload.start());
    }

    public static @Nullable LastCutPayload cut() { return cut; }

    /** Ticks since his last hit landed (the film's clock), or -1 with none. */
    public static float t(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (cut == null || mc.level == null) return -1;
        return com.jayptucker.heroesevolved.client.FilmClock.since(cut.start(), mc.isPaused() ? 0 : partial);
    }

    /** The cut's own clock at {@code t} on the film's: his beats stand still while the others see to the one he threw (LastCutGeometry.cut). */
    public static float beats(float t) { return cut == null ? t : cut.cut(t); }

    /** Ticks into the hole's hold on Peter and Claire (ReckoningGeometry's {@code h}), or far below 0 with no film. */
    static float h(float partial) { return cut == null ? -10_000 : t(partial) - cut.inrush(); }

    /**
     * How many ticks the film's slow motion (the blade's burst, and Peter losing his hold on Claire) has held everything
     * seen in it back by: 0 before it and outside the film.
     */
    public static float lag(float partial) { return cut == null ? 0 : lost(t(partial)); }

    /** The same at {@code t} on the film's clock. */
    private static float lost(float t) { return LastCutGeometry.lost(t) + ReckoningGeometry.lost(cut.company().cast(), t - cut.inrush()); }

    /** {@code age} (ticks up to now), less what of it the slow motion held back. */
    public static float slowed(float age, float partial) {
        if (cut == null || age <= 0) return age;
        return age - lag(partial) + lost(t(partial) - age);
    }

    /**
     * How hard the wind the hole makes blows on this client, 0 to 1: up a little as it tears open, hard as it turns on
     * everyone, and gone once this client is inside it.
     */
    public static float wind(float partial) {
        if (cut == null) return 0;
        float t = t(partial), in = LastCutFilm.inside(partial);
        float open = Mth.clamp((t - cut.open() - 8) / 30, 0, 1), hard = Mth.clamp((t - cut.inrush() + 24) / 40, 0, 1);
        return (.35F * open + .65F * hard * hard * (3 - 2 * hard)) * (in < 0 ? 1 : Mth.clamp(1 - in / 20, 0, 1));
    }

    /** Everyone still here for the wind to tear past: the players, and Peter and Claire. */
    public static java.util.List<Entity> pulled() {
        java.util.List<Entity> out = new java.util.ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        if (cut == null || mc.level == null) return out;
        for (ReckoningGeometry.Who who : new ReckoningGeometry.Who[]{ReckoningGeometry.Who.PETER, ReckoningGeometry.Who.CLAIRE}) {
            Entity e = company(who);
            if (e != null && !e.isRemoved()) out.add(e);
        }
        out.addAll(players());
        return out;
    }

    /** The players in the scene, this client's own last, the others always in the same order. */
    static java.util.List<net.minecraft.world.entity.player.Player> players() {
        Minecraft mc = Minecraft.getInstance();
        java.util.List<net.minecraft.world.entity.player.Player> out = new java.util.ArrayList<>();
        if (cut == null || mc.level == null) return out;
        for (var p : mc.level.players()) if (!p.isSpectator() && !(p instanceof UndoneFilm.Themself) && p.position().distanceToSqr(cut.ground()) < 48 * 48) out.add(p);
        out.sort(java.util.Comparator.<net.minecraft.world.entity.player.Player, Boolean>comparing(p -> p == mc.player).thenComparing(Entity::getId));
        return out;
    }

    public static @Nullable Entity stabber() { return entity(cut == null ? -1 : cut.stabber()); }

    /** Who tries to stop time in the hole's pull (endgame/HaltGeometry), or null with nobody here who can. */
    public static @Nullable Entity holder() { return entity(cut == null ? -1 : cut.holder()); }

    /**
     * Whether {@code body} is the one the burst threw with the lens on the side of their off hand: they lie skewed, and
     * bend, the other way round then, or the film sees the back of their head. (The ground decides the lens's side.)
     */
    public static boolean mirrored(Entity body) {
        if (cut == null || body.getId() != cut.stabber() || !(body instanceof net.minecraft.world.entity.LivingEntity living) || t(0) < LastCutGeometry.BLAST) return false;
        boolean right = cut.facing().reverse().cross(new Vec3(0, 1, 0)).dot(LastCutFilm.lensSide(cut)) > 0;
        return right != (living.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT);
    }

    /** Whether the film looks at him from his right (the ground decides): that arm of his keeps clear of the blade. */
    public static boolean seenFromHisRight() { return cut != null && cut.facing().cross(new Vec3(0, 1, 0)).dot(LastCutFilm.lensSide(cut)) > 0; }

    public static @Nullable Entity sylar() { return entity(cut == null ? -1 : cut.sylar()); }

    /** Peter's or Claire's stand-in in his death (endgame/Reckoning), if they came. */
    public static @Nullable Entity company(ReckoningGeometry.Who who) {
        return who == ReckoningGeometry.Who.SYLAR ? sylar() : entity(cut == null ? -1 : who == ReckoningGeometry.Who.PETER ? cut.company().peter() : cut.company().claire());
    }

    /** From his last hit until he gets up: the victory's clock starts at minus this. */
    public static int before() { return cut == null ? LastCutGeometry.CUT_TICKS + EndGeometry.WORDS_TICKS : cut.after(); }

    /** How far his face is lifted to Peter and Claire as they talk to him, 0 to 1: up when she tells him to look, down again after. */
    public static float faceUp(float partial) {
        if (cut == null || cut.talk() == 0) return 0;
        float u = t(partial) - cut.over();
        float up = Mth.clamp((u - ReckoningGeometry.lines(cut.company().cast())[0].at() - ReckoningGeometry.LOOKS_UP) / 14, 0, 1);
        float down = Mth.clamp((u - cut.talk() + 16) / 16, 0, 1);
        return up * up * (3 - 2 * up) * (1 - down * down * (3 - 2 * down));
    }

    private static @Nullable Entity entity(int id) {
        Minecraft mc = Minecraft.getInstance();
        return id < 0 || mc.level == null ? null : mc.level.getEntity(id);
    }

    /** Everyone he pulled to the island's heart with him, as this client knows them: himself, the watching, Peter and Claire. */
    public static java.util.List<Entity> gathered() {
        Minecraft mc = Minecraft.getInstance();
        java.util.List<Entity> out = new java.util.ArrayList<>();
        if (cut == null || mc.level == null) return out;
        for (Entity e : new Entity[]{sylar(), entity(cut.company().peter()), entity(cut.company().claire())}) if (e != null) out.add(e);
        for (var p : mc.level.players()) if (!p.isSpectator() && !(p instanceof UndoneFilm.Themself)) out.add(p);
        out.removeIf(e -> e.position().distanceToSqr(cut.ground()) > 24 * 24);
        return out;
    }

    /** Where the black hole hangs (or will): over where he stands for the cut. */
    public static Vec3 hole() {
        Vec3 known = HoleEatClient.core();
        if (cut == null) return known;
        return known != null && known.lengthSqr() > 0 ? known : HoleGeometry.spot(cut.ground(), floor);
    }

    /** The island's heart. */
    public static Vec3 centre() { return EndGeometry.center(floor); }

    /** Whether {@code e} is the stabber, out of sight as they cross to him. */
    public static boolean crossing(Entity e) {
        if (cut == null || e.getId() != cut.stabber()) return false;
        float t = t(0);
        return t >= LastCutGeometry.BLINK_OUT && t < LastCutGeometry.BLINK_IN;
    }

    /** Whether the stabber's blade is drawn running him through ({@code LastCutArt}) instead of in their hand. */
    public static boolean bladeDrawn(Entity e) {
        if (cut == null || e.getId() != cut.stabber() || cut.blade().isEmpty()) return false;
        float t = t(0);
        return t >= LastCutGeometry.THRUST - 2 && t < LastCutGeometry.BLAST;
    }

    /**
     * Whether {@code stack} in {@code holder}'s hand is the blade drawn running him through, or still on their back (the hand's own
     * is hidden). Only the item is asked: what else the sword carries can have changed since the scene was sent.
     */
    public static boolean hides(Entity holder, ItemStack stack) {
        return holder != null && cut != null && (bladeDrawn(holder) || UndoneFilm.bladeDrawn(holder) || UndoneFilm.sheathed(holder)) && ItemStack.isSameItem(stack, cut.blade());
    }

    /**
     * Where the stabber's fists belong on the blade in him ({@code LastCutArt} draws it there): the leading one, the other,
     * and a point ahead of the first along the blade. Null for anyone else, and before and after it.
     */
    public static Vec3 @Nullable [] fists(Entity e, float partial) {
        if (!bladeDrawn(e)) return UndoneFilm.fists(e, partial);
        Vec3 grip = LastCutGeometry.grip(cut.ground(), cut.facing(), t(partial)), lead = LastCutGeometry.fist(grip, cut.facing(), true);
        return new Vec3[]{lead, LastCutGeometry.fist(grip, cut.facing(), false), lead.add(LastCutGeometry.along(cut.facing()))};
    }

    /** Whom the server says the pieces are in (endgame/BladeWounds), by player: since when, and since when no longer (or -1). */
    private record Worn(long from, long gone) {}
    private static final java.util.Map<java.util.UUID, Worn> WORN = new java.util.HashMap<>();
    /** Ticks they take to sink out of sight once they are over. */
    private static final int SINK = 40;

    /** The server's word: this outlives the film and the End ({@link #forget} leaves it). */
    public static void wounds(java.util.UUID who, long from) {
        var level = Minecraft.getInstance().level;
        if (from >= 0) WORN.put(who, new Worn(from, -1));
        else if (level == null) WORN.remove(who);
        else WORN.computeIfPresent(who, (id, w) -> new Worn(w.from, level.getGameTime()));
    }

    /** How long {@code e} has worn the blade's shards (ticks since the burst), or -1. In the End's film, on the film's own clock. */
    public static float wounded(Entity e, float partial) {
        // On the film's own clock, slow motion and all.
        if (cut != null && e.getId() == cut.stabber() && !cut.blade().isEmpty()) {
            float since = LastCutGeometry.burst(t(partial));
            return since < 0 ? -1 : since;
        }
        Worn w = WORN.get(e.getUUID());
        if (w == null || kept(e, partial) <= 0) return -1;
        return Math.max(0, e.level().getGameTime() - w.from + partial);
    }

    /** How long since the burst threw the stabber {@code entity}, as the film has it, or -1 for anyone else or before it. */
    public static float thrown(int entity) {
        if (cut == null || entity != cut.stabber()) return -1;
        float since = LastCutGeometry.burst(t(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)));
        return since < 0 ? -1 : since;
    }

    /** How much of them is still to be seen, 1 to 0 as they sink out of sight. */
    static float kept(Entity e, float partial) {
        Worn w = WORN.get(e.getUUID());
        return w == null || w.gone < 0 ? 1 : Mth.clamp(1 - (e.level().getGameTime() - w.gone + partial) / SINK, 0, 1);
    }

    /** Out of sight while they cross (a Space-Time owner's blink; anyone else's rush is drawn as a streak). */
    @SubscribeEvent public static void hide(RenderPlayerEvent.Pre event) {
        if (crossing(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { forget(); WORN.clear(); }

    /** Done with it: the film is over, or this client left the End. */
    static void forget() { cut = null; }

    /** Whether this client is in the End, or the new one, where the console shows the film (the film needs it). */
    static boolean inEnd() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && (mc.level.dimension().equals(Level.END) || mc.level.dimension().equals(com.jayptucker.heroesevolved.newworld.NewWorld.END));
    }
}
