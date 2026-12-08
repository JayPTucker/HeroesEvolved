package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.SylarGripPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * "Too fast" (docs/sylar.md): once in each player's life, after their Power Level first passes
 * {@code sylar.drainToLevel} (6), Sylar finds them alone, lifts them by the throat from a few steps off, tells them they
 * are learning too fast (naming the others: who he has already slowed, who is next, who isn't there yet), and drains
 * them back down to that Level. What they learned stays learned (a build's points follow the highest Level reached), and
 * the climb back pays no points twice.
 *
 * <p>He doesn't come at once. Passing the Level sets a time in the player's own active play
 * ({@code sylar.drainMinMinutes} to {@code drainMaxMinutes}; the Mastery ledger's active ticks, so time away from the
 * keys doesn't bring him closer), and from then on he waits for a quiet moment with nobody within
 * {@code sylar.drainAloneBlocks}: they may well reach 8 first. One visit at a time across the server, never while a
 * sighting, the duel or the Collection is running, and never once he is beaten.</p>
 *
 * <p>The scene's timing and the held body's path are {@link SylarGrip}'s, shared with the drawing: the client holds its
 * own body on that path ({@code client/SylarGripView}), the server only corrects drift. The talk is a dialogue box
 * (face to face), and he drains them when it reaches "This should slow you down", or when they walk out of it; the
 * level drops as the last tooth of the drain reaches his hand ({@link SylarGrip#DRAIN}).</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SylarDrain {
    /** Not alone, or not quiet: he looks again this much later. */
    public static final int RETRY = 600;
    /** When the talk begins (the lift done), and how long he waits on it before he drains them anyway. */
    static final int TALK_AT = SylarGrip.ARRIVE + SylarGrip.LIFT + 6, PATIENCE = 90 * 20;
    /** After letting go, how long he stays to finish what he's saying before he folds away; the whole scene at most. */
    static final int LINGER = 160, LONGEST = 150 * 20;
    static final int VOICE = SylarDuel.VOICE;

    private static Scene scene;
    /** Server tick each player may next be tried, after a moment that wasn't right. */
    private static final Map<UUID, Long> TRY_AT = new HashMap<>();

    private SylarDrain() {}

    /** One visit: who, where he stands, where they hang, and when each beat began (level game time; -1 not yet). */
    static final class Scene {
        final ServerPlayer player;
        final SylarEntity sylar;
        final Vec3 from, hold;
        final int to, level;
        final long start;
        long gripped = -1, drain = -1, release = -1;
        Dialogue.Talk talk;
        boolean talking, talkOver, drained;

        Scene(ServerPlayer player, SylarEntity sylar, Vec3 from, Vec3 hold, int to, int level, long start) {
            this.player = player; this.sylar = sylar; this.from = from; this.hold = hold; this.to = to; this.level = level; this.start = start;
        }

        long now() { return player.level().getGameTime(); }

        SylarGripPayload payload() {
            return new SylarGripPayload(sylar.getId(), from, hold, gripped, drain, release);
        }
    }

    // ------------------------------------------------------------------
    // When he comes
    // ------------------------------------------------------------------

    /** The Level he takes people down to, or 0 when he never does. */
    public static int to() { return HeroesEvolvedConfig.COMMON.sylarDrainToLevel.get(); }

    /** Every second, from {@link SylarStalk#tick}: who has passed the Level, and whether one of them is due and alone. */
    static void schedule(MinecraftServer server, SylarData data) {
        int to = to();
        if (to <= 0 || !able(server, data)) return;
        long tick = server.getTickCount();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (SylarMoves.power(p) == null || PlayerProgressionService.getPowerLevel(p) <= to) continue;
            SylarData.Drain d = data.drain(p.getUUID());
            if (d.done) continue;
            String name = p.getGameProfile().getName();
            if (!name.equals(d.name)) { d.name = name; data.changed(); }
            long active = PlayerProgressionService.getData(p).activeTicks();
            if (d.due < 0) { d.due = active + delay(p); data.changed(); continue; }
            if (active < d.due || busy() || tick < TRY_AT.getOrDefault(p.getUUID(), 0L)) continue;
            if (!ready(p) || !begin(p, false).isEmpty()) TRY_AT.put(p.getUUID(), tick + RETRY);
            if (scene != null) return;
        }
    }

    /** Whether his story lets him come at all: on, awake (in or out of his cell), not beaten, the End not won. */
    static boolean able(MinecraftServer server, SylarData data) {
        return SylarStory.enabled() && (data.stage() == SylarData.AWAKE || data.stage() == SylarData.OUT)
                && !EndData.get(server).completed;
    }

    /** Active ticks between passing the Level and his visit: between the configured fewest and most minutes. */
    static long delay(ServerPlayer p) {
        int min = HeroesEvolvedConfig.COMMON.sylarDrainMinMinutes.get();
        int max = Math.max(min, HeroesEvolvedConfig.COMMON.sylarDrainMaxMinutes.get());
        return (min + (max > min ? p.getRandom().nextInt(max - min + 1) : 0)) * 1200L;
    }

    /** Whether he or anything else of his is on stage somewhere on the server. */
    static boolean busy() {
        return scene != null || SylarSightings.running() || SylarDuel.running() || CollectionArena.open();
    }

    /**
     * Whether this is his moment with {@code p}: quiet ({@link SylarStalk#quiet}), on their feet and riding nothing,
     * not hidden by the Haitian's necklace, in no awakening scene, and nobody else within {@code sylar.drainAloneBlocks}.
     */
    public static boolean ready(ServerPlayer p) {
        if (!SylarStalk.quiet(p) || !p.onGround() || p.isPassenger() || p.isVehicle() || p.getAbilities().flying) return false;
        if (com.jayptucker.heroesevolved.item.HaitianNecklaceItem.worn(p)) return false;
        // Never over an awakening or a replayed one: its scene owns the camera and would end his talk.
        if (com.jayptucker.heroesevolved.intro.PowerIntroService.isActive(p)) return false;
        return alone(p);
    }

    /** Nobody else (alive, playing) within {@code sylar.drainAloneBlocks}. */
    public static boolean alone(ServerPlayer p) {
        double r = HeroesEvolvedConfig.COMMON.sylarDrainAloneBlocks.get();
        for (ServerPlayer o : p.serverLevel().players())
            if (o != p && o.isAlive() && !o.isSpectator() && o.distanceToSqr(p) <= r * r) return false;
        return true;
    }

    // ------------------------------------------------------------------
    // The visit
    // ------------------------------------------------------------------

    /**
     * He comes for {@code p} now. Unless {@code forced} (an operator), their record must be due. Returns why he couldn't,
     * or "" if he came.
     */
    public static String begin(ServerPlayer p, boolean forced) {
        MinecraftServer server = p.getServer();
        int to = to(), level = PlayerProgressionService.getPowerLevel(p);
        if (to <= 0) return "He never drains anyone here (sylar.drainToLevel = 0).";
        if (busy()) return "He is busy (" + running() + ").";
        if (SylarMoves.power(p) == null) return p.getGameProfile().getName() + " has no power for him to drain.";
        if (level <= to) return p.getGameProfile().getName() + " is Power Level " + level + "; he drains only above " + to + ".";
        if (p.level().dimension() != Level.OVERWORLD) return "He only walks the Overworld.";
        if (!p.isAlive() || p.isSpectator()) return "They aren't playing.";
        ServerLevel world = p.serverLevel();
        Vec3 at = spot(p);
        if (at == null) return "No ground for him to stand on near " + p.getGameProfile().getName() + ".";
        SylarEntity sylar = ModEntities.SYLAR.get().create(world);
        if (sylar == null) return "He couldn't be made.";
        Vec3 face = p.position().subtract(at);
        float yaw = (float) (Mth.atan2(face.z, face.x) * Mth.RAD_TO_DEG) - 90;
        sylar.moveTo(at.x, at.y, at.z, yaw, 0);
        sylar.setYHeadRot(yaw);
        sylar.setYBodyRot(yaw);
        sylar.actor(true);
        if (!world.addFreshEntity(sylar)) return "He couldn't be placed.";
        p.stopRiding();
        Vec3 from = p.position();
        scene = new Scene(p, sylar, from, from.add(0, headroom(p), 0), to, level, world.getGameTime());
        SetPiecePayload.send(world, Piece.SYLAR_ARRIVE, at, at.add(0, 1.6, 0), 2, null);
        sylar.sound(at, SoundEvents.BELL_RESONATE, 1.0F, 0.6F);
        SylarData data = SylarData.get(server);
        SylarData.Drain d = data.drain(p.getUUID());
        d.name = p.getGameProfile().getName();
        data.changed();
        TRY_AT.remove(p.getUUID());
        HeroesEvolved.LOGGER.info("Sylar came to drain {} (Power Level {} to {}), {} blocks off{}", d.name, level, to,
                String.format(java.util.Locale.ROOT, "%.1f", at.distanceTo(from)), forced ? ", by an operator" : "");
        return "";
    }

    /**
     * Where he stands: {@link SylarGrip#NEAR} to {@link SylarGrip#FAR} from {@code p}, within two blocks of their height
     * and in their sight; failing that, a little nearer or farther and four blocks up or down, seen or not. Never far above
     * or below them: the talk breaks off past {@code Dialogue.REACH} (SylarSightings.place allows eight down, which on a
     * hillside put him out of it).
     */
    static Vec3 spot(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (int pass = 0; pass < 2; pass++) {
            double min = pass == 0 ? SylarGrip.NEAR : SylarGrip.NEAR - 1.5, max = pass == 0 ? SylarGrip.FAR : SylarGrip.FAR + 1;
            int dy = pass == 0 ? 2 : 4;
            for (int i = 0; i < 40; i++) {
                double angle = p.getRandom().nextDouble() * Math.PI * 2, d = min + p.getRandom().nextDouble() * (max - min);
                int x = Mth.floor(p.getX() + Math.cos(angle) * d), z = Mth.floor(p.getZ() + Math.sin(angle) * d);
                Vec3 at = SylarSightings.stand(level, x, z, p.getBlockY() + dy, p.getBlockY() - dy);
                if (at == null) continue;
                if (pass == 0 && !SylarSightings.sees(p, p.getEyePosition(), at.add(0, 1.6, 0))) continue;
                return at;
            }
        }
        return null;
    }

    /** How high he can lift {@code p} here: {@link SylarGrip#LIFT_HEIGHT}, less under a low ceiling. */
    static double headroom(ServerPlayer p) {
        for (double h = SylarGrip.LIFT_HEIGHT; h > 0.05; h -= 0.1)
            if (p.level().noCollision(p, p.getBoundingBox().move(0, h, 0))) return h;
        return 0;
    }

    /** Every tick, from {@link SylarStalk#tick}. */
    static void tick(MinecraftServer server) {
        Scene s = scene;
        if (s == null) return;
        ServerPlayer p = s.player;
        long now = s.now(), t = now - s.start;
        boolean gone = p.isRemoved() || p.hasDisconnected() || !p.isAlive() || p.level() != s.sylar.level() || s.sylar.isRemoved();
        if (gone || t > LONGEST && !s.drained) { stop(s, "story.heroesevolved.sylar.drain.slipped"); return; }
        ServerLevel world = p.serverLevel();
        s.sylar.getLookControl().setLookAt(p, 30, 30);
        if (s.gripped < 0 && t >= SylarGrip.ARRIVE) grip(s, world);
        if (s.gripped >= 0 && s.release < 0) hold(s, world, now);
        if (!s.talking && s.gripped >= 0 && t >= TALK_AT) talk(s);
        if (s.talking && !s.drained && s.drain < 0 && t >= TALK_AT + PATIENCE && s.talk != null)
            Dialogue.interrupt(s.talk, ending(s, new Dialogue.Script()));
        if (s.drain >= 0 && !s.drained && now >= s.drain + SylarGrip.DRAIN) drained(s, world);
        if (s.release >= 0 && (s.talkOver && now >= s.release + 20 || now >= s.release + LINGER)) leave(s);
    }

    /** His hand comes up: they rise off their feet, and the box can't be far behind. */
    private static void grip(Scene s, ServerLevel world) {
        s.gripped = s.now();
        s.sylar.scenePose(SylarEntity.Pose.HOLD);
        SylarGripPayload.send(s.player, s.payload());
        s.sylar.sound(s.player.position(), SoundEvents.WARDEN_ATTACK_IMPACT, 1.0F, 0.7F);
        s.player.stopUsingItem();
    }

    /**
     * Holds them on {@link SylarGrip#held}'s path. Their own client moves them there (smooth); the server only puts them
     * back if they have drifted off it, and keeps them from falling, flying or being kicked for floating.
     */
    private static void hold(Scene s, ServerLevel world, long now) {
        ServerPlayer p = s.player;
        float t = now - s.gripped;
        Vec3 at = SylarGrip.held(s.from, s.hold, t);
        if (p.position().distanceToSqr(at) > 1.0)
            p.teleportTo(world, at.x, at.y, at.z, EnumSet.of(RelativeMovement.X_ROT, RelativeMovement.Y_ROT), 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        com.jayptucker.heroesevolved.ability.Airborne.moved(p);
        // The gear rings round them, full of their power's colour, until the drain takes them apart (SYLAR_DRAIN).
        if (s.drain < 0 && (now - s.gripped) % 10 == 0)
            SetPiecePayload.sendSeeded(world, Piece.SYLAR_HOLD, p.position().add(0, 0.9, 0), s.sylar.hand(), 1, p, 0,
                    SylarEntity.colour(SylarMoves.power(p)) * 100);
    }

    /** The talk, in the box: who they are to him, the others, and why. */
    private static void talk(Scene s) {
        s.talking = true;
        ServerPlayer p = s.player;
        String name = p.getGameProfile().getName();
        Dialogue.Script script = new Dialogue.Script();
        script.say("Shh. Don't fight it. It only gets tighter.");
        script.say(name + ". Power Level " + s.level + ". I've been keeping count.");
        script.say("You're learning too fast. Faster than you can understand what you're holding.");
        for (String line : others(p.getServer(), p, s.to)) script.say(line);
        script.ask("Do you know what happens to someone who grows faster than they understand?", null,
                Dialogue.option("Let... go...", then -> then.say("Soon.")),
                Dialogue.option("Why are you doing this?", then -> then
                        .say("Because I've seen it. Someone took in more than they understood, and you saw what was left of the city. You were there.")
                        .say("And because I'd rather what you have is still whole the day I come for it.")));
        ending(s, script);
        s.talk = Dialogue.start(p, s.sylar, Component.literal("Sylar").withStyle(ChatFormatting.DARK_RED), VOICE, script, () -> {
            s.talkOver = true;
            if (scene == s && s.drain < 0) drain(s);
        });
    }

    /** The last of it: "This should slow you down" (and the drain with it), then what it cost. */
    private static Dialogue.Script ending(Scene s, Dialogue.Script script) {
        script.hold("This should slow you down.", () -> drain(s), SylarGrip.DRAIN + 6, true);
        script.timed("There. Level " + s.to + ". Everything you learned is still in there; you'll find it again on the way back up. Slowly, this time.",
                null, 120);
        return script;
    }

    /**
     * What he tells them about the others with powers: who he has already slowed (most recent first), who has passed
     * the Level and is next, and who isn't there yet (on his watch list, or about now); just them if nobody else.
     * Package-private for tests.
     */
    static List<String> others(MinecraftServer server, ServerPlayer p, int to) {
        SylarData data = SylarData.get(server);
        List<String> drained = new ArrayList<>(), next = new ArrayList<>(), notYet = new ArrayList<>();
        data.drains().entrySet().stream()
                .filter(e -> !e.getKey().equals(p.getUUID()) && e.getValue().done && !e.getValue().name.isEmpty())
                .sorted(Comparator.comparingLong((Map.Entry<UUID, SylarData.Drain> e) -> e.getValue().at).reversed())
                .forEach(e -> drained.add(e.getValue().name));
        List<UUID> seen = new ArrayList<>();
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            if (o == p || SylarMoves.power(o) == null) continue;
            seen.add(o.getUUID());
            SylarData.Drain d = data.drainOrNull(o.getUUID());
            if (d != null && d.done) continue;
            String name = o.getGameProfile().getName();
            (PlayerProgressionService.getPowerLevel(o) > to ? next : notYet).add(name);
        }
        for (var e : data.drains().entrySet())
            if (!e.getKey().equals(p.getUUID()) && !e.getValue().done && !seen.contains(e.getKey()) && !e.getValue().name.isEmpty()) {
                next.add(e.getValue().name);
                seen.add(e.getKey());
            }
        for (var e : data.listed().entrySet())
            if (!e.getKey().equals(p.getUUID()) && !seen.contains(e.getKey()) && data.drainOrNull(e.getKey()) == null) notYet.add(e.getValue());
        List<String> lines = new ArrayList<>();
        if (!drained.isEmpty()) lines.add(drained.size() == 1
                ? names(drained) + " said the same thing you're about to say. I slowed them down anyway."
                : names(drained) + " all said the same thing you're about to say. I slowed them down anyway.");
        if (!next.isEmpty()) lines.add(names(next) + (next.size() == 1 ? " is" : " are") + " next. I'll find them alone, the way I found you.");
        if (!notYet.isEmpty()) lines.add("And " + names(notYet) + "... not yet. When they climb this far, they'll get the same lesson.");
        if (lines.isEmpty()) lines.add("Nobody else has climbed this far. Just you. You should be proud. Briefly.");
        return lines;
    }

    /** "A", "A and B", "A, B and C", at most three and "the others". */
    static String names(List<String> names) {
        List<String> shown = names.size() > 3 ? new ArrayList<>(names.subList(0, 3)) : names;
        if (names.size() > 3) return String.join(", ", shown) + " and the others";
        if (shown.size() == 1) return shown.getFirst();
        return String.join(", ", shown.subList(0, shown.size() - 1)) + " and " + shown.getLast();
    }

    /** "This should slow you down": the rings come apart and fly to his hand ({@link SylarGrip#DRAIN} ticks). */
    private static void drain(Scene s) {
        if (s.drain >= 0) return;
        ServerPlayer p = s.player;
        ServerLevel world = p.serverLevel();
        s.drain = s.now();
        SylarGripPayload.send(p, s.payload());
        ResourceLocation power = SylarMoves.power(p);
        SetPiecePayload.sendSeeded(world, Piece.SYLAR_DRAIN, p.position().add(0, 0.9, 0), s.sylar.hand(), 1, p, 0, SylarEntity.colour(power));
        s.sylar.sound(p.position(), SoundEvents.BEACON_DEACTIVATE, 1.0F, 0.55F);
        s.sylar.sound(s.sylar.position(), SoundEvents.BELL_RESONATE, 0.7F, 1.4F);
    }

    /** The last tooth is in his hand: the Level drops, and he lets go. */
    private static void drained(Scene s, ServerLevel world) {
        ServerPlayer p = s.player;
        s.drained = true;
        int from = PlayerProgressionService.getPowerLevel(p);
        SylarData data = SylarData.get(p.getServer());
        SylarData.Drain d = data.drain(p.getUUID());
        d.done = true;
        d.from = from;
        d.at = world.getGameTime();
        data.changed();
        if (from > s.to) PlayerProgressionService.setPowerLevel(p, s.to);
        PlayerPowerSyncService.sync(p);
        s.release = s.now();
        SylarGripPayload.send(p, s.payload());
        s.sylar.scenePose(SylarEntity.Pose.NONE);
        p.fallDistance = 0;
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 400, 0, false, true));
        s.sylar.sound(p.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.6F);
        // Walked out of the box: what he would have said there goes to chat.
        if (s.talkOver) SylarVoice.sayNow(p, "story.heroesevolved.sylar.drain.there", s.to);
        SylarVoice.narrateNow(p, "story.heroesevolved.sylar.drain.after", from, s.to);
        HeroesEvolved.LOGGER.info("Sylar drained {} from Power Level {} to {}", p.getGameProfile().getName(), from, s.to);
    }

    /** He's done: he folds away. */
    private static void leave(Scene s) {
        if (s.talk != null && !s.talk.over()) Dialogue.end(s.talk);
        if (!s.sylar.isRemoved()) s.sylar.foldAway();
        if (scene == s) scene = null;
    }

    /**
     * The visit breaks off before the drain (they logged out, died, left the Overworld, or it ran past
     * {@link #LONGEST}): he lets go and goes, nothing is taken, and he tries again later.
     */
    private static void stop(Scene s, String key) {
        if (scene == s) scene = null;
        ServerPlayer p = s.player;
        if (s.talk != null && !s.talk.over()) { s.talkOver = true; Dialogue.end(s.talk); }
        if (!s.sylar.isRemoved()) s.sylar.foldAway();
        if (p.isRemoved() || p.hasDisconnected()) return;
        SylarGripPayload.send(p, SylarGripPayload.NONE);
        p.fallDistance = 0;
        if (s.gripped >= 0) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));
        if (s.drained) return;
        TRY_AT.put(p.getUUID(), p.getServer().getTickCount() + RETRY * 4L);
        if (key != null && p.isAlive()) SylarVoice.narrateNow(p, key);
    }

    // ------------------------------------------------------------------
    // While it runs
    // ------------------------------------------------------------------

    /** Whether {@code player} is in his grip (from the lift to the release): no powers, no harm. */
    public static boolean held(ServerPlayer player) {
        Scene s = scene;
        return s != null && s.player == player && s.gripped >= 0 && s.release < 0;
    }

    /** Whether a visit is running, and the Sylar in it (null if none). */
    public static boolean running() { return scene != null; }
    public static SylarEntity actor() { return scene == null ? null : scene.sylar; }

    /** Nothing hurts the one he's come for while he's there: he's not finished with them. */
    @SubscribeEvent
    public static void hurt(LivingIncomingDamageEvent event) {
        Scene s = scene;
        if (s != null && event.getEntity() == s.player && s.release < 0) event.setCanceled(true);
    }

    // ------------------------------------------------------------------
    // Operators
    // ------------------------------------------------------------------

    /** What is running, for the admin console. */
    public static String describe() {
        Scene s = scene;
        if (s == null) return "nothing";
        String beat = s.drained ? "letting go" : s.drain >= 0 ? "draining" : s.talking ? "talking" : s.gripped >= 0 ? "lifting" : "arriving";
        return "draining " + s.player.getGameProfile().getName() + " (" + beat + ")";
    }

    /** Calls off the visit running (nothing taken; they're due again soon). Returns what it stopped, or null. */
    public static String cancel(MinecraftServer server) {
        Scene s = scene;
        if (s == null) return null;
        String was = describe();
        stop(s, null);
        return was;
    }

    /** One player's record, for the admin console and commands. */
    public static String status(ServerPlayer p) {
        String name = p.getGameProfile().getName();
        int to = to();
        if (to <= 0) return "Too fast is off (sylar.drainToLevel = 0).";
        SylarData data = SylarData.get(p.getServer());
        SylarData.Drain d = data.drainOrNull(p.getUUID());
        if (d != null && d.done) return name + " was drained from Power Level " + d.from + " to " + to + "; he won't come again.";
        if (scene != null && scene.player == p) return name + ": " + describe() + ".";
        int level = PlayerProgressionService.getPowerLevel(p);
        if (d == null || d.due < 0) return name + " is Power Level " + level + "; he comes once they pass " + to + ".";
        long left = d.due - PlayerProgressionService.getData(p).activeTicks();
        String why = !able(p.getServer(), data) ? " (his story doesn't let him come now)" : !alone(p) ? " (waiting: not alone)"
                : !ready(p) ? " (waiting for a quiet moment)" : "";
        return name + " passed " + to + ": " + (left > 0 ? "due in " + (left / 1200) + " active minutes" : "due now" + why) + ".";
    }

    /** Makes {@code p} due now (he still waits for them to be alone). */
    public static String dueNow(ServerPlayer p) {
        if (PlayerProgressionService.getPowerLevel(p) <= to()) return p.getGameProfile().getName() + " isn't above Power Level " + to() + ".";
        SylarData data = SylarData.get(p.getServer());
        SylarData.Drain d = data.drain(p.getUUID());
        d.done = false;
        d.due = PlayerProgressionService.getData(p).activeTicks();
        d.name = p.getGameProfile().getName();
        data.changed();
        TRY_AT.remove(p.getUUID());
        return p.getGameProfile().getName() + " is due now; he comes when they are next alone and quiet.";
    }

    /** Forget {@code p}'s record: he may come for them again once they pass the Level. */
    public static void forget(ServerPlayer p) {
        SylarData.get(p.getServer()).forgetDrain(p.getUUID());
        TRY_AT.remove(p.getUUID());
    }

    public static void clear() {
        scene = null;
        TRY_AT.clear();
    }
}
