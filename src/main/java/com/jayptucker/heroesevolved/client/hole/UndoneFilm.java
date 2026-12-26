package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.cutscene.FilmTurn;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.TriesGeometry;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry.Part;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry.Scene;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.UndoneActors;
import com.jayptucker.heroesevolved.sword.KatanaMotion;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.endgame.UndoneGeometry.*;
import static com.jayptucker.heroesevolved.endgame.UndoneMotion.*;

/**
 * The ending that nearly happened, on this client: the opening of Sylar's death ({@link LastCutFilm}; the beats and places are
 * {@link UndoneGeometry}'s). The server only keeps everyone on their marks and says the lines. Everything seen is put together
 * here, on every screen alike and from the film's clock alone, because all of it has to run backwards: where everyone is
 * ({@link #tick}), what their bodies are doing and how far into it they are ({@link #cue}, which {@code ClientArmPoseState}
 * asks before anything the server showed; {@link #company} for Peter and Claire), who is out of sight, what it sounds like
 * ({@link #sounds}), and the one who comes back for this moment: another of the player who can stop time, that only this
 * client has ({@link Later}). Its lens is {@link UndoneLens}, its light and fire {@code setpiece/UndoneArt}. With time stopped
 * in the middle of it, every other time they have tried is {@link TriesFilm}'s.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class UndoneFilm {
    private UndoneFilm() {}

    /** What a body is doing, how many ticks into it, and which of the things it does this is (the same gesture twice is two). */
    public record Cue(@Nullable ArmPose pose, float age, int part) {}
    /** In the film's hands, and doing nothing: on their feet, or running. */
    private static final Cue FREE = new Cue(null, 0, 0);

    /** Which way the film last had each of them turned; and the ground along the way each of them rolls. */
    private static final Map<Integer, FilmBodies.Body> TURNED = new HashMap<>();
    private static final Map<Integer, double[]> GROUND = new HashMap<>();
    private static @Nullable LastCutPayload of;
    private static @Nullable Later later;
    /** The film's tick the sounds have been played up to. */
    private static float heard = -1;

    // ------------------------------------------------------------------ the clock

    /** The film's tick (UndoneGeometry's {@code u}), or -1 with none of this on it. */
    public static float u(float partial) {
        LastCutPayload cut = LastCutClient.cut();
        return cut == null || cut.lead() == 0 ? -1 : LastCutClient.t(partial) + cut.lead();
    }
    private static float u() { return u(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)); }

    /** How white the whole picture is: as he goes off, and for a moment as all of it is back in him. */
    static float flash(float u) {
        float x = UndoneGeometry.scene(u) - BLAST;
        return u > REWIND ? .45F * Math.max(0, 1 - Math.abs(x) / 7) : x < 0 ? .5F * Mth.clamp(1 + x / 4, 0, 1) : Math.max(0, 1 - x / 9);
    }

    /** Whether it is on now: until the last cut's own beats begin. */
    public static boolean on() { return on(u(0)); }
    private static boolean on(float u) { return u >= 0 && u < LEAD; }

    /** Whether this screen's player is the film's to place, and the server isn't to hear where it has them (mixin/UndoneStillMixin). */
    public static boolean holds() { float u = u(0); return u >= 0 && u < DROPS + FALLS + 6; }

    static Scene scene() { LastCutPayload cut = LastCutClient.cut(); return cut == null ? Scene.NONE : cut.undone(); }

    private static @Nullable Entity entity(int id) {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? null : level.getEntity(id);
    }

    // ------------------------------------------------------------------ where they are

    /** How many places the ground is looked at on the way somebody rolls. */
    private static final int ALONG = 40;

    /** Where {@code p}'s feet are, on the ground there really is under them as they roll. */
    static Vec3 at(LastCutPayload cut, Part p, float u) {
        Vec3 at = UndoneGeometry.at(cut.undone(), p, cut.ground(), u);
        float s = UndoneGeometry.scene(u);
        double far = p.rest().subtract(p.land()).horizontalDistance();
        if (again(u) || s < touches(p) || far < .1) return at;
        double[] ground = GROUND.get(p.who());
        if (ground == null) {
            ground = new double[ALONG + 1];
            ClientLevel level = Minecraft.getInstance().level;
            double was = p.land().y;
            for (int i = 0; i <= ALONG; i++) {
                Vec3 on = p.land().lerp(p.rest(), i / (double) ALONG);
                Double top = level == null ? null : LastCut.top(level, new Vec3(on.x, was, on.z), was + 2, was - 3);
                if (top != null) was = top;
                ground[i] = was - on.y;
            }
            // (A step is a slope to a body going over it.)
            double[] eased = ground.clone();
            for (int i = 0; i <= ALONG; i++) { double sum = 0; int n = 0; for (int j = Math.max(0, i - 2); j <= Math.min(ALONG, i + 2); j++) { sum += ground[j]; n++; } eased[i] = sum / n; }
            eased[0] = ground[0]; eased[ALONG] = ground[ALONG];
            GROUND.put(p.who(), ground = eased);
        }
        double k = Mth.clamp(at.subtract(p.land()).horizontalDistance() / far, 0, 1) * ALONG;
        int i = Math.min(ALONG - 1, (int) k);
        return at.add(0, Mth.lerp(k - i, ground[i], ground[i + 1]), 0);
    }

    /** One tick of it (from LastCutFilm's), {@code t} on the last cut's clock: until the others run to whoever the blade threw. */
    static void tick(LastCutPayload cut, float t) {
        float u = t + LEAD;
        if (cut.lead() == 0 || t >= LastCutGeometry.RUN) { if (of != null) clear(); return; }
        if (of == null || of.sylar() != cut.sylar() || Math.abs(of.start() - cut.start()) > 200) { clear(); of = cut; heard = u - 1; }
        of = cut;
        Scene scene = cut.undone();
        Vec3 him = cut.ground();
        Entity sylar = LastCutClient.sylar();
        if (sylar != null && t < LastCutGeometry.THRUST) {
            float yaw = UndoneGeometry.yaw(scene, him, cut.facing(), u + 1);
            FilmBodies.turn(sylar, TURNED.computeIfAbsent(cut.sylar(), id -> new FilmBodies.Body(him, yaw)), yaw, yaw, 0, 1);
        }
        for (Part p : scene.parts()) {
            Entity e = entity(p.who());
            boolean one = p == scene.witness();
            if (e == null || one && t >= LastCutGeometry.BLINK_OUT) continue;
            float s = UndoneGeometry.scene(u);
            if (u < DROPS + FALLS + 3) {
                Vec3 was = at(cut, p, u), at = at(cut, p, u + 1);
                FilmBodies.put(e, was, at);
                e.setDeltaMovement(Vec3.ZERO);
                e.fallDistance = 0;
                if (e instanceof LivingEntity body) body.walkAnimation.setSpeed(!again(u) && s < scene.upon() ? (float) Math.min(1, 4 * at.subtract(was).horizontalDistance()) : 0);
            }
            // Their faces are his from first to last. (Flat on the ground the whole body is turned that way instead.)
            float yaw = LastCutGeometry.yaw(LastCutGeometry.facing(e.position(), him, cut.facing().reverse()));
            boolean flat = !again(u) && s > THROW && s < lies(p) + KNEE;
            boolean low = again(u) ? u > DROPS + FALLS && u < (one ? STANDS : OTHERS) + 8 : one && s >= lies(p) || scene.down() && s < RISES;
            double far = Math.max(1, e.position().subtract(him).horizontalDistance());
            float pitch = flat ? 0 : Mth.clamp((float) -Math.toDegrees(Math.atan2(him.y + 1.55 - e.getY() - (low ? 1 : 1.5), far)), -40, 40);
            FilmBodies.turn(e, TURNED.computeIfAbsent(p.who(), id -> new FilmBodies.Body(e.position(), yaw)), yaw, yaw, pitch, .4F);
        }
        TriesFilm.tick(cut, u);
        later(cut, u);
        sounds(cut, u);
    }

    static void clear() {
        TURNED.clear();
        GROUND.clear();
        TriesFilm.clear();
        of = null;
        heard = -1;
        gone();
    }

    // ------------------------------------------------------------------ what they are doing

    /** How many times over whoever this is goes along the ground, thrown: the one who goes the furthest, more. */
    public static int turns(Entity e) { Part w = scene().witness(); return w != null && w.who() == e.getId() ? 2 : 0; }

    /** What {@code entity} is doing now, for a player this has in hand; null for anyone else, and when it isn't on. */
    public static @Nullable Cue cue(int entity) {
        LastCutPayload cut = LastCutClient.cut();
        if (cut == null || cut.lead() == 0) return null;
        float u = u();
        if (!on(u)) return null;
        if (later != null && later.getId() == entity) return new Cue(ArmPose.END_BACKSTAB, Math.max(0, u - ARRIVES), 30);
        TriesFilm.Another other = TriesFilm.of(entity);
        if (other != null) return TriesFilm.cue(other, u);
        Part p = cut.undone().of(entity);
        return p == null ? null : cue(cut.undone(), p, cut.ground(), u);
    }

    static Cue cue(Scene scene, Part p, Vec3 him, float u) {
        boolean one = p == scene.witness();
        float s = UndoneGeometry.scene(u);
        if (again(u)) {
            float lands = DROPS + FALLS - 2, up = one ? STANDS : OTHERS;
            if (u < lands) return new Cue(ArmPose.END_HUNG, s - GRAB, 4);
            if (u < up) return new Cue(ArmPose.END_SPENT, u - lands, 20);
            if (u < up + 20) return new Cue(ArmPose.END_SPENT_UP, u - up, 21);
            // Out of its sheath, for the first time.
            if (one && u >= TAKES && u < TAKES + KatanaMotion.DRAW) return new Cue(ArmPose.KATANA_DRAW, u - TAKES, 22);
            return FREE;
        }
        if (s < scene.upon()) {
            if (scene.down() && s < RISES) return new Cue(ArmPose.END_SPENT, 100 + s, 0);
            if (scene.down() && s < RISES + 20) return new Cue(ArmPose.END_SPENT_UP, s - RISES, 1);
            return new Cue(ArmPose.END_RUSH, s, 2);
        }
        if (s < GRAB) return new Cue(ArmPose.END_ONSET, Mth.positiveModulo(s - lag(p), ROUND), 3);
        if (s < THROW) return new Cue(ArmPose.END_HUNG, s - GRAB, 4);
        float lies = lies(p), air = air(p), x = s - THROW;
        if (s < lies) return new Cue(ArmPose.END_HURLED, x < air ? x / air * AIR : AIR + (x - air) / roll(p) * (LIES - AIR), 5);
        float since = moved(s) - lies;
        if (!one) {
            float burnt = UndoneGeometry.burnt(scene, p, him, s);
            return new Cue(ArmPose.END_BRACED, burnt > 0 ? BURNING + (BONE - BURNING) * Math.min(1, burnt) : Math.min(BURNING - 1, since), 6);
        }
        // (All of the way back they do in reverse what they did on the way here, but for what they did with time stopped.)
        if (u >= STOP - THROWS_UP && u < LEAVES) {
            Cue last = TriesFilm.last(u);
            if (last != null) return last;
            if (u >= DRAWS && u < DRAWS + KatanaMotion.DRAW) return new Cue(ArmPose.KATANA_DRAW, u - DRAWS, 8);
            return new Cue(ArmPose.END_STAYS, u - STOP + THROWS_UP, u < DRAWS ? 7 : 9);
        }
        return new Cue(ArmPose.END_WITNESS, s <= BLAST ? Math.min(FLASH - 1, since) : FLASH + moved(s) - BLAST, 6);
    }

    /** Peter's or Claire's body for the frame ({@code StoryActorRenderer}), or null to leave it to the pose the server has them in. */
    public static float @Nullable [] company(int entity, float partial) {
        LastCutPayload cut = LastCutClient.cut();
        float u = u(partial);
        if (cut == null || !on(u)) return null;
        Part p = cut.undone().of(entity);
        return p == null ? null : UndoneActors.company(cut.undone(), p, cut.ground(), u);
    }

    /** His body, until the last cut's blade is in him; null outside this. */
    public static float @Nullable [] sylar(float partial) {
        LastCutPayload cut = LastCutClient.cut();
        float u = u(partial);
        if (cut == null || u < 0 || u >= LEAD + LastCutGeometry.THRUST) return null;
        return UndoneActors.sylar(cut.undone(), cut.ground(), UndoneGeometry.yaw(cut.undone(), cut.ground(), cut.facing(), u), u);
    }

    /**
     * Whether Hiro's sword is still on the back of whoever this is, though it is in their hand by the game's reckoning (the server
     * put it there for the whole of the scene): it comes out once time has stopped, and the first time it ever came out is after that.
     */
    public static boolean sheathed(Entity e) {
        Part w = scene().witness();
        float u = u();
        return w != null && w.who() == e.getId() && on(u) && (u < DRAWS || u >= LEAVES && u < TAKES);
    }

    // ------------------------------------------------------------------ who isn't there

    /** How burnt {@code e} is now (UndoneGeometry.burnt), for whoever draws it so. */
    public static float burnt(Entity e, float partial) {
        LastCutPayload cut = LastCutClient.cut();
        float u = u(partial);
        if (cut == null || !on(u) || again(u)) return 0;
        Part p = cut.undone().of(e.getId());
        return p == null ? 0 : UndoneGeometry.burnt(cut.undone(), p, cut.ground(), UndoneGeometry.scene(u));
    }

    /** How much of what {@code e} wears the fire has had (client/aged/SearedArmor), 0 to 1: whoever stops it, and all of that on who they come back as. */
    public static float seared(Entity e, float partial) {
        if (later != null && e == later) return 1;
        TriesGeometry.Like like = TriesFilm.like(e);
        if (like != null) return like.seared();
        LastCutPayload cut = LastCutClient.cut();
        float u = u(partial);
        if (cut == null || !on(u) || again(u)) return 0;
        Part w = cut.undone().witness();
        return w == null || w.who() != e.getId() ? 0 : UndoneGeometry.seared(UndoneGeometry.scene(u));
    }
    /** Whether that is long enough ago to have gone cold, but for its edges; and how brightly those still burn. */
    public static boolean cooled(Entity e) { return later != null && e == later || TriesFilm.like(e) != null || last(e); }
    public static float embers(Entity e, float partial) {
        if (!cooled(e)) return 1;
        float u = u(partial);
        // (Longer ago for whoever has been at it all this time; and it has all but gone out by the time they go.)
        return (e == later ? Mth.lerp(ease(u, ARRIVES, GOES), .9F, .5F) : .62F) + .07F * Mth.sin(u * .31F + e.getId()) + .05F * Mth.sin(u * .83F + 1);
    }
    /** Whether {@code e} is whoever it really happened to, and has every other time they tried behind them. */
    private static boolean last(Entity e) {
        Part w = scene().witness();
        float u = u();
        return w != null && w.who() == e.getId() && u >= TriesGeometry.ALL && u < LEAVES;
    }
    /**
     * Whether the dust and the blood of all of it is on {@code e} (the user, December 25, 2026: "add the blood and dust on the player's
     * character after, too. Like how we will have after the fall into the 2.0 world"; "when he gets done going through all the possible
     * timelines"): on the last of them, and on who they come back as. Whoever that was said to has none of it on them, because none of it has
     * happened to them; until the same sword bursts in their hands and they come down in the dust, and then to the end of the film.
     */
    public static boolean filthy(@Nullable Entity e) { return e != null && LastCutClient.cut() != null && (later != null && e == later || last(e) || thrown(e)); }
    private static boolean thrown(Entity e) { return e.getId() == LastCutClient.cut().stabber() && LastCutClient.wounded(e, 0) >= LastCutGeometry.AIRBORNE; }
    /** Which side of {@code e} the fire was on when it had what they wear (aged/SearedArmor); and which burnt look this is: the same for everyone it is the same on. */
    public static int side(Entity e) { TriesGeometry.Like like = TriesFilm.like(e); return like == null ? 0 : like.side(); }
    public static int look(Entity e) { int which = TriesFilm.which(e); return which >= 0 ? -1 - which : filthy(e) ? -1000 - LastCutClient.cut().stabber() : e.getId(); }

    /** How much of {@code e} was never there now, 0 to 1: only ever the one who came back ({@link Later}). */
    public static float never(Entity e, float partial) { return e == later && later != null ? 1 - there(u(partial)) : 0; }

    /** Whether nothing of {@code e} is to be seen: he is inside the light, the fire has them, or they have left this whole time behind. */
    static boolean hidden(Entity e, float partial) {
        LastCutPayload cut = LastCutClient.cut();
        float u = u(partial);
        if (cut == null || !on(u)) return false;
        float s = UndoneGeometry.scene(u);
        if (e.getId() == cut.sylar()) return !again(u) && front(s, far(cut.undone(), cut.ground())) > 1.1F;
        if (TriesFilm.hidden(e, u, false)) return true;
        Part p = cut.undone().of(e.getId());
        if (p == null) return false;
        if (p == cut.undone().witness() && TriesFilm.hidden(e, u, true)) return true;
        // (The one going back isn't in it while it burns; whoever they were then is, by the time the ground is whole.)
        if (p == cut.undone().witness()) return u >= LEAVES && u < RETURN && s > BLAST;
        return UndoneGeometry.burnt(cut.undone(), p, cut.ground(), s) >= 2;
    }

    @SubscribeEvent(priority = EventPriority.HIGH) public static void hide(RenderLivingEvent.Pre<?, ?> event) {
        if (hidden(event.getEntity(), event.getPartialTick())) event.setCanceled(true);
    }

    // ------------------------------------------------------------------ the one who comes back

    /** Whoever stopped time, over again: their own skin, what they wear, and a sword. */
    public static class Themself extends RemotePlayer {
        private final AbstractClientPlayer whose;

        Themself(ClientLevel level, AbstractClientPlayer whose, int id, ItemStack blade) {
            super(level, new GameProfile(UUID.randomUUID(), whose.getGameProfile().getName()));
            this.whose = whose;
            setId(id);
            getEntityData().set(DATA_PLAYER_MODE_CUSTOMISATION, whose.getEntityData().get(DATA_PLAYER_MODE_CUSTOMISATION));
            setMainArm(whose.getMainArm());
            for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) setItemSlot(slot, whose.getItemBySlot(slot).copy());
            setItemSlot(EquipmentSlot.MAINHAND, blade);
        }

        /** Whose body this is. */
        public AbstractClientPlayer whose() { return whose; }
        // (Asked by the look of a player before this is even made: the skin is its player's.)
        @Override protected @Nullable PlayerInfo getPlayerInfo() {
            var connection = Minecraft.getInstance().getConnection();
            return whose == null || connection == null ? null : connection.getPlayerInfo(whose.getUUID());
        }
        @Override public boolean shouldShowName() { return false; }
    }

    /** The one from the end of the time that never was, with Hiro's sword. */
    public static final class Later extends Themself {
        Later(ClientLevel level, AbstractClientPlayer whose) { super(level, whose, -7_410_000 - whose.getId(), blade()); }
    }
    static ItemStack blade() { LastCutPayload cut = LastCutClient.cut(); return cut == null ? ItemStack.EMPTY : cut.blade().copy(); }

    /** The one who came back, if they are here now. */
    public static @Nullable Later later() { return later; }

    /** There from when they arrive until they never were. */
    private static void later(LastCutPayload cut, float u) {
        if (u < ARRIVES - 1 || u >= NEVER) { gone(); return; }
        Minecraft mc = Minecraft.getInstance();
        if (later == null) {
            if (!(LastCutClient.stabber() instanceof AbstractClientPlayer whose) || mc.level == null) return;
            later = new Later(mc.level, whose);
            mc.level.addEntity(later);
        }
        Vec3 out = UndoneGeometry.behind(cut.undone(), cut.ground(), cut.facing()), at = LastCutGeometry.front(cut.ground(), out);
        Double top = LastCut.top(mc.level, at, cut.ground().y + 2, cut.ground().y - 2);
        if (top != null) at = new Vec3(at.x, top, at.z);
        FilmBodies.put(later, at, at);
        later.setDeltaMovement(Vec3.ZERO);
        later.walkAnimation.setSpeed(0);
        // Past him, at the one they were.
        float ahead = LastCutGeometry.yaw(out.reverse());
        Part w = cut.undone().witness();
        float look = w == null ? ahead : LastCutGeometry.yaw(LastCutGeometry.facing(at, w.mark(), out.reverse()));
        FilmBodies.turn(later, TURNED.computeIfAbsent(later.getId(), id -> new FilmBodies.Body(later.position(), ahead)), ahead,
                ahead + (u < CALLS - 14 ? 0 : Mth.clamp(Mth.wrapDegrees(look - ahead), -FilmTurn.NECK, FilmTurn.NECK)), u < CALLS - 14 ? 0 : 8, .3F);
    }

    private static void gone() {
        if (later == null) return;
        if (later.level() instanceof ClientLevel level) level.removeEntity(later.getId(), Entity.RemovalReason.DISCARDED);
        TURNED.remove(later.getId());
        later = null;
    }

    /** Whether the blade of the one behind him is drawn running him through ({@code UndoneArt}) instead of in their hand. */
    static boolean bladeDrawn(Entity e) { float u = u(); return e == later && u >= STABS - 2; }

    /** Where their fists belong on it, as {@link LastCutClient#fists}. */
    static Vec3 @Nullable [] fists(Entity e, float partial) {
        LastCutPayload cut = LastCutClient.cut();
        if (cut == null || !bladeDrawn(e)) return null;
        Vec3 out = UndoneGeometry.behind(cut.undone(), cut.ground(), cut.facing()), grip = LastCutGeometry.grip(cut.ground(), out, thrust(u(partial))), lead = LastCutGeometry.fist(grip, out, true);
        return new Vec3[]{lead, LastCutGeometry.fist(grip, out, false), lead.add(LastCutGeometry.along(out))};
    }

    // ------------------------------------------------------------------ what it sounds like

    /**
     * Everything it sounds like, played here and not by the server: the film moves this client's ears the length of the island
     * and back, and the server would only send them what is near where everybody really is. (Its lines are the server's.) No
     * music: MUSIC HOOKs are on the beats.
     */
    private static void sounds(LastCutPayload cut, float u) {
        float from = heard;
        heard = u;
        if (u <= from) return;
        // (A game that stood still for a moment is told all it missed, or time would stop and the fire go on roaring. Brought in late, or
        // moved by the console: nothing of what it missed all at once.)
        if (u - from > 30) { if (from < STOP && u >= STOP) hush(); return; }
        Scene scene = cut.undone();
        Vec3 him = cut.ground().add(0, 1.2, 0);
        Part w = scene.witness();
        Vec3 there = w.rest().add(0, 1, 0);
        // Each of them, blow after blow.
        for (Part p : scene.parts()) for (float at = lag(p) + LANDS; at < GRAB - 2; at += BLOW)
            if (at > scene.upon() && now(from, u, at)) play(him, Math.round(at) % 3 == 0 ? SoundEvents.PLAYER_ATTACK_KNOCKBACK : SoundEvents.PLAYER_ATTACK_STRONG, .8F, .75F + .1F * (p.who() % 5));
        if (now(from, u, GRAB)) { play(him, SoundEvents.WARDEN_SONIC_CHARGE, 3, 1.5F); play(him, SoundEvents.ILLUSIONER_MIRROR_MOVE, 3, .5F); play(him, SoundEvents.PISTON_CONTRACT, 2, .5F); }
        if (now(from, u, GRAB + 14)) play(him, SoundEvents.BEACON_AMBIENT, 3, .6F);
        if (now(from, u, THROW)) { play(him, SoundEvents.WARDEN_SONIC_BOOM, 4, .75F); play(him, ModSounds.SONIC_BURST.get(), 3, .7F); shake(.7F, 14); }
        for (Part p : scene.parts()) {
            boolean one = p == w;
            if (one && now(from, u, THROW + 3)) play(p.mark(), SoundEvents.BREEZE_JUMP, 2, .5F);
            for (float at : one ? new float[]{0, 9, 15, 21} : new float[]{0}) if (now(from, u, touches(p) + at)) {
                Vec3 on = UndoneGeometry.at(scene, p, cut.ground(), touches(p) + at);
                play(on, SoundEvents.PLAYER_BIG_FALL, one ? 1.6F - .04F * at : 1, .7F + .02F * at);
                if (one) { play(on, SoundEvents.GRAVEL_BREAK, 1.2F, .6F); if (at == 0) { play(on, SoundEvents.PLAYER_HURT, 1, .85F); shake(.5F, 8); } }
            }
        }
        if (now(from, u, SHOUT)) shake(.25F, 12);
        // It gathers in him; and comes off him, wave after wave.
        if (now(from, u, GLOW)) { play(him, ModSounds.NUCLEAR_CHARGE.get(), 4, .8F); play(him, SoundEvents.BEACON_ACTIVATE, 4, .5F); }
        // MUSIC HOOK (the user's own cue): the first wave.
        for (int i = 0; i < WAVES; i++) if (now(from, u, WAVE + i * EVERY)) {
            play(him, SoundEvents.WARDEN_SONIC_BOOM, 5, .5F + .06F * i);
            play(there, ModSounds.VIBE_PULSE.get(), .5F, .5F + .05F * i);
            shake(.22F + .06F * i, 9);
        }
        if (now(from, u, BLAST - 9)) play(there, SoundEvents.WARDEN_SONIC_CHARGE, 1.2F, .6F);
        if (now(from, u, BLAST)) {
            // MUSIC HOOK (the user's own cue): he goes off.
            play(there, ModSounds.NUCLEAR_BLAST.get(), 1.4F, .55F);
            play(there, SoundEvents.GENERIC_EXPLODE.value(), 1.6F, .5F);
            play(there, ModSounds.TIME_SLOW_START.get(), 1, .8F);
            shake(1, 26);
        }
        for (float at = BLAST + 20; at < STOP - 4; at += 17) if (now(from, u, at)) { play(there, SoundEvents.FIRE_AMBIENT, 1.4F, .5F); play(there, SoundEvents.LIGHTNING_BOLT_THUNDER, .7F, .5F); shake(.16F, 14); }
        for (Part p : scene.parts()) if (p != w) {
            float burns = when(scene, p, cut.ground());
            if (burns > 0 && now(from, u, burns)) { play(p.rest(), SoundEvents.FIRECHARGE_USE, 2, .5F); play(p.rest(), SoundEvents.SKELETON_HURT, 1.2F, .5F); }
        }
        if (now(from, u, STOP - 24)) play(there, SoundEvents.BREEZE_CHARGE, 1.6F, .5F);
        // It gets to what they wear: metal hissing, and then pieces of it going.
        if (now(from, u, SEARS + 6)) play(there, SoundEvents.LAVA_EXTINGUISH, .8F, .6F);
        for (int i = 0; i < 3; i++) if (now(from, u, SEARS + 18 + 8 * i)) { play(there, SoundEvents.FIRECHARGE_USE, .7F, .7F + .1F * i); play(there, SoundEvents.ITEM_BREAK, .6F, .5F + .08F * i); }
        // Time stops: only the sound of it starting to (the user, December 25, 2026: "just have it be the starting sound effect, not
        // the music while time IS slowed"), and then nothing but them until they go.
        if (now(from, u, STOP - 1)) {
            hush();
            play(there, ModSounds.TIME_SLOW_STOP.get(), 1.4F, 1);
        }
        if (now(from, u, DRAWS)) play(there, ModSounds.KATANA_DRAW.get(), 1.2F, .95F);
        TriesFilm.sounds(from, u, there);
        if (now(from, u, REWIND - 7)) play(there, ModSounds.KATANA_HEAVY.get(), .8F, .8F);
        // They go, and come in behind him, each with the teleport's own sound and nothing over it (it swells for BLINKS ticks first).
        if (now(from, u, LEAVES - BLINKS)) play(there, ModSounds.TIME_BLINK.get(), 2, 1);
        if (now(from, u, LEAVES + 12)) play(there, SoundEvents.PORTAL_TRIGGER, .35F, 1.7F);
        if (now(from, u, RETURN - 18)) play(him, ModSounds.TIME_SLOW_END.get(), 2, 1);
        if (now(from, u, RETURN - 6)) stop(SoundEvents.PORTAL_TRIGGER.getLocation());
        if (now(from, u, ARRIVES - BLINKS)) play(him, ModSounds.TIME_BLINK.get(), 2, 1);
        if (now(from, u, STABS)) { play(him, SoundEvents.TRIDENT_HIT, 2, .6F); play(him, SoundEvents.PLAYER_ATTACK_CRIT, 1.8F, .5F); shake(.3F, 8); }
        if (now(from, u, DROPS)) { play(him, SoundEvents.ILLUSIONER_MIRROR_MOVE, 2, .7F); play(him, SoundEvents.PISTON_EXTEND, 1.4F, .5F); }
        for (Part p : scene.parts()) if (now(from, u, DROPS + FALLS + p.who() % 3)) play(p.mark(), SoundEvents.PLAYER_SMALL_FALL, 1.4F, .8F);
        if (now(from, u, GOES)) play(him, SoundEvents.AMETHYST_BLOCK_CHIME, 2, .6F);
        for (int i = 0; i < 3; i++) if (now(from, u, GOES + 7 + 6 * i)) play(him, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6F, .8F + .25F * i);
        if (now(from, u, NEVER - 2)) play(him, ModSounds.TIME_BLINK.get(), 1.2F, 1.5F);
        if (now(from, u, TAKES)) play(w.mark(), ModSounds.KATANA_DRAW.get(), 1.4F, 1);
    }

    /** How long the teleport's sound swells before it is loudest, in ticks. */
    static final int BLINKS = 7;

    static boolean now(float from, float to, float at) { return at > from && at <= to; }

    /** When the fire first has {@code p}, or -1. */
    static float when(Scene scene, Part p, Vec3 him) {
        for (float s = BLAST; s < STOP; s += 1) if (UndoneGeometry.burnt(scene, p, him, s) > .1F) return s;
        return -1;
    }

    static void play(Vec3 at, SoundEvent sound, float volume, float pitch) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch, false);
    }
    /** Everything the fire sounds like, over at once. */
    private static void hush() {
        for (SoundEvent on : new SoundEvent[]{ModSounds.NUCLEAR_BLAST.get(), ModSounds.TIME_SLOW_START.get(), SoundEvents.FIRE_AMBIENT, SoundEvents.LIGHTNING_BOLT_THUNDER,
                SoundEvents.GENERIC_EXPLODE.value(), SoundEvents.FIRECHARGE_USE, SoundEvents.SKELETON_HURT, SoundEvents.BREEZE_CHARGE, SoundEvents.LAVA_EXTINGUISH}) stop(on);
    }
    private static void stop(SoundEvent sound) { stop(sound.getLocation()); }
    private static void stop(net.minecraft.resources.ResourceLocation sound) { Minecraft.getInstance().getSoundManager().stop(sound, null); }
    private static void shake(float strength, int ticks) { com.jayptucker.heroesevolved.network.ClientCameraShakeState.start(strength, ticks); }
}
