package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.gifted.GuardianDown;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.claire.ClaireData;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.SecondSelf;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Peter and Claire are always in the End's fight (docs/the-living-seal.md, "Peter and Claire"; the user, December 21,
 * 2026), whatever they were told and wherever they were: at home, asleep, waiting, with someone else, in a chunk nobody
 * has loaded. Whoever didn't walk in with the party steps in {@link #FIRST} ticks into the fight, with the Dragon or at
 * Sylar's checkpoint:
 * <ul>
 *     <li><b>Peter taken home</b>: he folds in by Space-Time and brings Claire, and tells them not to fight without the two
 *     of them.</li>
 *     <li><b>Peter left on the street</b>: Claire comes on her own, through the portal, for him. (Already there, she says it
 *     all the same.)</li>
 * </ul>
 * One who leaves the fight (Peter beaten and mending at home, a fall into the void, their leader's death) is back
 * {@link #BACK} ticks later, without a word, and anyone still missing at Sylar's last hit is there for his death
 * ({@link #lastMoment}). They speak in chat, not the dialogue box: nobody stops to read one in the middle of this.
 *
 * <p>It watches the fight from outside ({@link EndBattle#current}); the fight itself only tells it of the last hit.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class EndArrival {
    /** Ticks of the fight, with somebody in it, before they step in; and how long one who left it stays away. */
    public static final int FIRST = 100, BACK = 300;
    /** From the seam's first light until they stand there: the drawing's own clock (TIME_SPLIT, time/SecondSelf). */
    public static final int STEP_OUT = SecondSelf.SOLID;
    /** Claire's line comes this long after Peter's. */
    public static final int ANSWER = 45;
    /** How far in front of the one they come to: Peter's fold, and Claire coming in alone at a run. */
    static final double FOLD_AT = 5, RUN_AT = 9;
    /** Ground more than this above or below the island's own is a tower's top or a pit. */
    static final double LEVEL = 9;

    /** On their way: where each of them steps out, and how long until they do. */
    private static final class Step {
        final List<Role> who;
        final Vec3[] at;
        final boolean fold;
        int left;
        Step(List<Role> who, Vec3[] at, boolean fold) { this.who = who; this.at = at; this.fold = fold; left = fold ? STEP_OUT : 0; }
    }
    private record Said(Role who, String key, int[] left) {}

    private static @Nullable EndBattle.Encounter fight;
    private static int fought;
    private static @Nullable Step step;
    private static final Set<Role> CAME = EnumSet.noneOf(Role.class);
    private static final Map<Role, Integer> AWAY = new EnumMap<>(Role.class);
    private static final List<Said> LINES = new ArrayList<>();
    private static boolean forPeter;

    private EndArrival() {}

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(EndBattle.current()); }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { forget(null); }

    private static void forget(@Nullable EndBattle.Encounter e) {
        fight = e;
        fought = 0;
        step = null;
        CAME.clear();
        AWAY.clear();
        LINES.clear();
        forPeter = false;
    }

    /** One tick of watching {@code e} (null: no End fight). */
    static void tick(@Nullable EndBattle.Encounter e) {
        if (e != fight) forget(e);
        if (e == null) return;
        speak(e);
        // Between the Dragon's fall and Sylar standing up nobody steps into the picture; after his last hit, lastMoment has.
        if (e.stage != EndBattle.DRAGON && e.stage != EndBattle.SYLAR) { step = null; return; }
        MinecraftServer server = e.level.getServer();
        for (Role role : Role.values()) {
            if (here(e, role)) { CAME.add(role); AWAY.remove(role); }
            else AWAY.merge(role, 1, Integer::sum);
        }
        if (step != null) {
            if (--step.left <= 0) { Step now = step; step = null; arrive(e, now); }
            return;
        }
        if (e.fighters().isEmpty()) return;
        if (fought < FIRST && ++fought < FIRST) return;
        List<Role> who = new ArrayList<>();
        for (Role role : Role.values()) if (due(e, role)) who.add(role);
        if (!who.isEmpty()) begin(e, who);
        else if (here(e, Role.CLAIRE)) forPeter(server);
    }

    // ------------------------------------------------------------------
    // Who comes
    // ------------------------------------------------------------------

    private static @Nullable CompanionEntity find(MinecraftServer server, Role role) {
        return role == Role.PETER ? PeterHome.find(server) : ClaireHome.find(server);
    }

    /** Whether there is a {@code role} to come at all: Peter taken home, Claire freed, and neither gone into the black hole since. */
    static boolean comes(MinecraftServer server, Role role) {
        return !crossed(server, role) && (role == Role.PETER ? PeterData.get(server).fate() == PeterData.Fate.TAKEN : ClaireData.get(server).freed());
    }

    private static boolean crossed(MinecraftServer server, Role role) {
        return role == Role.PETER ? PeterData.get(server).crossed() : ClaireData.get(server).crossed();
    }

    /** Whether an End fight is on that {@code role} comes back to by themselves, if they leave it now. */
    static boolean comesBack(MinecraftServer server, Role role) {
        EndBattle.Encounter e = EndBattle.current();
        return e != null && (e.stage == EndBattle.DRAGON || e.stage == EndBattle.SYLAR) && comes(server, role);
    }

    /** Whether {@code role} is in the End, at the fight. (Told to wait there, they are still there.) */
    static boolean here(EndBattle.Encounter e, Role role) {
        CompanionEntity c = find(e.level.getServer(), role);
        return c != null && atFight(e.level, c);
    }

    /** Whether {@code c} is on the island of {@code end}'s fight: asked too of who is there for Sylar's death (endgame/Reckoning). */
    public static boolean atFight(ServerLevel end, CompanionEntity c) {
        return c.isAlive() && c.level() == end && Math.hypot(c.getX(), c.getZ()) <= EndGeometry.ARENA_RADIUS + 48;
    }

    /** Missing, and their time has come: at once the first time, {@link #BACK} after they left the fight, once they're up. */
    private static boolean due(EndBattle.Encounter e, Role role) {
        MinecraftServer server = e.level.getServer();
        if (!comes(server, role) || here(e, role)) return false;
        if (!CAME.contains(role)) return true;
        CompanionEntity c = find(server, role);
        return AWAY.getOrDefault(role, 0) >= BACK && (c == null || !GuardianDown.down(c));
    }

    /** The one they come to: on the ground before in the air, and one who saved them before a stranger. */
    private static @Nullable ServerPlayer lead(EndBattle.Encounter e, List<ServerPlayer> among) {
        MinecraftServer server = e.level.getServer();
        ServerPlayer best = null;
        int most = -1;
        for (ServerPlayer p : among) {
            int worth = (p.onGround() ? 2 : 0) + (PeterData.get(server).savers().contains(p.getUUID())
                    || ClaireData.get(server).savers().contains(p.getUUID()) ? 1 : 0);
            if (worth > most) { most = worth; best = p; }
        }
        return best;
    }

    // ------------------------------------------------------------------
    // Stepping in
    // ------------------------------------------------------------------

    private static void begin(EndBattle.Encounter e, List<Role> who) {
        ServerPlayer lead = lead(e, e.fighters());
        boolean fold = who.contains(Role.PETER);
        Vec3[] at = lead == null ? null : spots(e, lead, fold ? FOLD_AT : RUN_AT, who.size());
        // Nowhere to stand near them this tick: the fight moves on, and so does the search.
        if (at == null) return;
        if (!fold) { arrive(e, new Step(who, at, false)); return; }
        step = new Step(who, at, true);
        // The seam opens where Peter will stand and tears across to Claire, or across to him if he comes alone.
        Vec3 seam = who.size() > 1 ? at[0] : at[0].add(side(at[0], lead.position()).scale(1.4));
        SetPiecePayload.send(e.level, Piece.TIME_SPLIT, seam, who.size() > 1 ? at[1] : at[0], 1, null);
        e.level.playSound(null, seam.x, seam.y, seam.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.NEUTRAL, 1.6F, .6F);
    }

    private static void arrive(EndBattle.Encounter e, Step s) {
        ServerPlayer lead = lead(e, e.fighters());
        // Whoever they were coming to is gone: they come when someone is back.
        if (lead == null) return;
        boolean spoken = false;
        for (int i = 0; i < s.who.size(); i++) {
            Role role = s.who.get(i);
            CompanionEntity c = bring(role, lead, s.at[i], s.fold);
            if (c == null) continue;
            if (role == Role.PETER) PacketDistributor.sendToPlayersTrackingEntity(c, new ArmPosePayload(c.getId(), ArmPose.TIME_SNAP, 14));
            if (!s.fold) {
                e.level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.getX(), c.getY() + 1, c.getZ(), 60, .3, .7, .3, .12);
                e.level.playSound(null, c.getX(), c.getY(), c.getZ(), SoundEvents.PORTAL_TRAVEL, SoundSource.NEUTRAL, .35F, 1.5F);
            }
            if (CAME.add(role)) { greet(e, role, s.who, spoken ? ANSWER : 0); spoken = true; }
            AWAY.remove(role);
        }
        e.companionsCame();
    }

    /**
     * {@code role} at {@code at}, following {@code lead}, on their feet. By a fold they come as they are; coming in alone,
     * or loaded nowhere (an unloaded chunk, on their way back from a death), they are placed anew, with the home and bed
     * they had, and an old body still in some unloaded chunk is turned away as a copy when it loads.
     */
    private static @Nullable CompanionEntity bring(Role role, ServerPlayer lead, Vec3 at, boolean fold) {
        CompanionEntity c = find(lead.getServer(), role);
        if (c != null && fold) {
            GuardianDown.revive(c);
            c.follow(lead);
            CompanionEntity there = c.crossTo(lead.serverLevel(), at, lead);
            if (there != null) return there;
        }
        return role == Role.PETER ? PeterHome.bring(lead, at) : ClaireHome.bring(lead, at);
    }

    /**
     * Sylar's last hit has landed on {@code e}: whoever isn't here yet (on their way, or mending) is, for his death. Quietly:
     * the film of it has the screen.
     */
    public static void lastMoment(EndBattle.Encounter e) {
        if (e != fight) forget(e);
        step = null;
        LINES.clear();
        List<ServerPlayer> there = e.party.values().stream()
                .filter(p -> p.level() == e.level && p.isAlive() && !p.isRemoved() && !p.isSpectator()).toList();
        ServerPlayer lead = lead(e, there);
        if (lead == null) return;
        for (Role role : Role.values()) {
            if (!comes(e.level.getServer(), role) || here(e, role)) continue;
            Vec3[] at = spots(e, lead, FOLD_AT, 1);
            if (bring(role, lead, at == null ? lead.position() : at[0], true) != null) CAME.add(role);
        }
    }

    // ------------------------------------------------------------------
    // Where they step out
    // ------------------------------------------------------------------

    /** Where {@code n} of them would fold in to {@code lead} now (tests). */
    public static @Nullable Vec3[] spots(EndBattle.Encounter e, ServerPlayer lead, int n) { return spots(e, lead, FOLD_AT, n); }

    /**
     * Open ground on the island for {@code n} of them, {@code far} blocks from {@code lead} where they are looking (or as
     * near to that as there is), side by side: never on a tower, in a wall or over the edge. Null if there is none.
     */
    static @Nullable Vec3[] spots(EndBattle.Encounter e, ServerPlayer lead, double far, int n) {
        Vec3 look = lead.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
        for (boolean seen : new boolean[] {true, false})
            for (double out : new double[] {far, far - 1, far + 1, far + 3, far - 2, far + 6})
                for (int turn : new int[] {0, 15, -15, 30, -30, 50, -50, 80, -80, 120, -120, 180}) {
                    Vec3 a = ground(e, lead, lead.position().add(look.yRot((float) Math.toRadians(turn)).scale(out)));
                    if (a == null || seen && !sees(e.level, lead, a)) continue;
                    if (n < 2) return new Vec3[] {a};
                    Vec3 side = side(a, lead.position());
                    for (double apart : new double[] {2, -2, 1.5, -1.5}) {
                        Vec3 b = ground(e, lead, a.add(side.scale(apart)));
                        if (b != null && Math.abs(b.y - a.y) <= 1) return new Vec3[] {a, b};
                    }
                }
        return null;
    }

    private static Vec3 side(Vec3 at, Vec3 from) {
        Vec3 way = at.subtract(from).multiply(1, 0, 1);
        return way.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(-way.z, 0, way.x).normalize();
    }

    private static @Nullable Vec3 ground(EndBattle.Encounter e, ServerPlayer lead, Vec3 near) {
        int x = (int) Math.floor(near.x), z = (int) Math.floor(near.z);
        if (!e.level.hasChunk(x >> 4, z >> 4)) return null;
        Vec3 at = new Vec3(near.x, e.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), near.z);
        return Math.abs(at.y - e.data.floor) <= LEVEL && EndBattle.inArena(at) && SpaceTimeService.safe(lead, e.level, at)
                && !e.level.noCollision(lead, lead.getBoundingBox().move(at.subtract(lead.position())).move(0, -.6, 0)) ? at : null;
    }

    private static boolean sees(ServerLevel level, ServerPlayer lead, Vec3 at) {
        return level.clip(new ClipContext(lead.getEyePosition(), at.add(0, 1.2, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, lead)).getType() == HitResult.Type.MISS;
    }

    // ------------------------------------------------------------------
    // What they say
    // ------------------------------------------------------------------

    /** The line {@code role} steps in with, by who came with them and what became of Peter. */
    private static void greet(EndBattle.Encounter e, Role role, List<Role> with, int after) {
        MinecraftServer server = e.level.getServer();
        if (role == Role.CLAIRE && PeterData.get(server).fate() == PeterData.Fate.LEFT) { forPeter(server); return; }
        say(role, role == Role.PETER ? with.size() > 1 ? "peter" : "peter.alone" : with.size() > 1 ? "claire" : "claire.alone", after);
    }

    /** Claire, with Peter left on the street: once a fight, whether she came with them or after them. */
    private static void forPeter(MinecraftServer server) {
        if (forPeter || PeterData.get(server).fate() != PeterData.Fate.LEFT) return;
        forPeter = true;
        say(Role.CLAIRE, "claire.for_peter", 0);
    }

    private static void say(Role who, String key, int after) {
        LINES.add(new Said(who, "companion.heroesevolved.end." + key, new int[] {after}));
    }

    private static void speak(EndBattle.Encounter e) {
        for (Said line : List.copyOf(LINES)) {
            if (line.left[0]-- > 0) continue;
            LINES.remove(line);
            for (ServerPlayer p : e.party.values()) if (p.level() == e.level && !p.isRemoved())
                Speech.aside(p, Component.literal(line.who.display).withStyle(line.who.color), Component.translatable(line.key));
        }
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** For the End's row: who is in the fight, and who is on the way. */
    public static String status(MinecraftServer server) {
        EndBattle.Encounter e = EndBattle.current();
        StringBuilder out = new StringBuilder();
        for (Role role : Role.values()) {
            out.append(' ').append(role.display).append(": ");
            if (crossed(server, role)) out.append("gone into the black hole");
            else if (!comes(server, role)) out.append(role == Role.PETER ? PeterData.get(server).fate() == PeterData.Fate.LEFT ? "left on the street" : "not met" : "not free yet");
            else if (e == null || e.stage != EndBattle.DRAGON && e.stage != EndBattle.SYLAR) out.append("joins the fight");
            else if (here(e, role)) out.append("in the fight");
            else if (e == fight && CAME.contains(role)) out.append("back in ").append(Math.max(0, BACK - AWAY.getOrDefault(role, 0)) / 20).append(" s");
            else out.append("steps in in ").append(Math.max(0, FIRST - (e == fight ? fought : 0)) / 20).append(" s");
            out.append('.');
        }
        return out.toString();
    }

    /** The console's Bring Peter and Claire: they step into the running fight now, as if for the first time. */
    public static String now(MinecraftServer server) {
        EndBattle.Encounter e = EndBattle.current();
        if (e == null || e.stage != EndBattle.DRAGON && e.stage != EndBattle.SYLAR || e.fighters().isEmpty())
            return "Nobody is fighting in the End now.";
        if (e != fight) forget(e);
        boolean any = false;
        for (Role role : Role.values()) if (comes(server, role) && !here(e, role)) {
            any = true;
            CAME.remove(role);
        }
        if (!any) return "Nobody left to bring." + status(server);
        fought = FIRST;
        return "They step in now.";
    }

    /** {@code /heroesevolved end allies [now]}: the End row's status and button. */
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("end").then(Commands.literal("allies")
                        .executes(c -> { c.getSource().sendSuccess(() -> Component.literal(status(c.getSource().getServer()).trim()), false); return 1; })
                        .then(Commands.literal("now").executes(c -> {
                            String said = AdminEvents.start(c.getSource().getServer(), c.getSource().getPlayer(), "dragon", AdminEvents.END_ALLIES);
                            c.getSource().sendSuccess(() -> Component.literal(said), true);
                            return 1;
                        })))));
    }
}
