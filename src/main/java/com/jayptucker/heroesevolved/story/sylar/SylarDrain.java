package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.company.Canvass;
import com.jayptucker.heroesevolved.company.CompanyOps;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.SylarGripPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * "Too fast" (docs/sylar.md): once in each player's life, after their Power Level first passes
 * {@code sylar.drainToLevel} (6), Sylar comes for them and drains them back down to that Level. What they learned stays
 * learned (a build's points follow the highest Level reached), and the climb back pays no points twice.
 *
 * <p>He doesn't come at once. Passing the Level sets a time in the player's own active play
 * ({@code sylar.drainMinMinutes} to {@code drainMaxMinutes}; the Mastery ledger's active ticks, so time away from the
 * keys doesn't bring him closer), and from then on he waits for them to be at home (within {@link #AT_HOME} of their
 * bed; anywhere, if they have none or he has waited {@link #OVERDUE} more) with nobody within
 * {@code sylar.drainAloneBlocks}: they may well reach 8 first. One visit at a time across the server, never while a
 * sighting, the duel, the Collection or a Company visit to them is running, and never once he is beaten.</p>
 *
 * <p>The trick (the user, December 2026): he comes as a Company agent, in a borrowed body drawn by the Shapeshifting
 * client ({@link SylarEntity#wear}). He walks up to their door and knocks (indoors) or to them (outside), lets himself
 * in after three rounds of knocks, and talks to them in the dialogue box as Agent So-and-so, notebook in hand: reports
 * of someone growing strong very fast, their name. Their answer gets one line back while the agent's face comes apart
 * in the shifting plates ({@link #REVEAL}); the box goes on in Sylar's name, his hand comes up, and the rest is the
 * grip. Walking out on the agent, striking him, a telepath reading him, or someone else turning up drops the act
 * early.</p>
 *
 * <p>Nobody gets in his way (the user): once the talk has begun, anyone else within {@link #INTERFERE} of the one he
 * came for (or {@link #CROWD} of him) is thrown back by telekinesis and told in chat they'll be next; whatever they
 * throw at him goes back at them, blows, shots and harmful effects alike ({@link #struck}, {@link #impact},
 * {@link #effect}), though a blow never leaves a player under {@link #SPARE} health. Kept at it {@link #MEANS_IT}
 * times, someone above the Level is next: due now.</p>
 *
 * <p>The grip's timing and the held body's path are {@link SylarGrip}'s, shared with the drawing: the client holds its
 * own body on that path ({@code client/SylarGripView}), the server only corrects drift. He drains them when the talk
 * reaches "This should slow you down", or when they walk out of it; the level drops as the last tooth of the drain
 * reaches his hand ({@link SylarGrip#DRAIN}).</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SylarDrain {
    /** Not alone, or not quiet: he looks again this much later. */
    public static final int RETRY = 600;
    /** How long a talk may sit on one beat before he moves it on (the act, or the grip). */
    static final int PATIENCE = 90 * 20;
    /** After letting go, how long he stays to finish what he's saying before he folds away; the whole scene at most. */
    static final int LINGER = 160, LONGEST = 300 * 20;
    static final int VOICE = SylarDuel.VOICE, AGENT_VOICE = 84;
    /** He walks up from this far out, and talks from this close, in sight. */
    static final double START = 18, TALK = 4.5;
    /** At home: this close to their bed. Gone out: this far from it. */
    public static final double AT_HOME = 24, GONE = 64;
    /** Active ticks past due after which he stops waiting for them to be home and comes wherever they are. */
    public static final long OVERDUE = 60 * 1200L;
    /** Knocks: a round every {@code KNOCK_EVERY} ticks, {@code KNOCKS} rounds before he lets himself in; walking up at most {@code COME_MAX}. */
    static final int KNOCK_EVERY = 140, KNOCKS = 3, COME_MAX = 1200;
    /** Walking up with no headway (a block nearer) for this long, he's stuck: he steps up close instead. */
    static final int STUCK = 100;
    /** The plates' turn: how long the box holds the agent's last line while his face comes apart. */
    public static final int REVEAL = 40;
    /** Anyone else this close to the one he came for, or to him, once the talk has begun, is in his way. */
    public static final double INTERFERE = 10, CROWD = 6;
    /** How often one person is thrown back, and spoken to; how many throws before he means it about "next". */
    static final int SHOVE_EVERY = 15, WARN_EVERY = 100, MEANS_IT = 3;
    /** A blow he sends back leaves a player this much health at least. */
    static final float SPARE = 2;

    enum Beat { COMING, KNOCKING, AGENT, REVEAL, HELD }

    private static Scene scene;
    /** Server tick each player may next be tried, after a moment that wasn't right. */
    private static final Map<UUID, Long> TRY_AT = new HashMap<>();

    private SylarDrain() {}

    /** One visit: who, where they live, and when each beat began (level game time; -1 not yet). */
    static final class Scene {
        final ServerPlayer player;
        final SylarEntity sylar;
        final int to, level;
        final long start;
        final String surname;
        /** Their bed, if he came to their home; its door: lower half, the cell outside, the cell inside (or nulls). */
        final BlockPos home, door, outside, inside;
        /** Where they stood when his hand came up, and where they hang. */
        Vec3 from = Vec3.ZERO, hold = Vec3.ZERO;
        Beat beat = Beat.COMING;
        long beatAt;
        int knocks;
        boolean doorOpened, letIn;
        /** The nearest he has got to where he's walking, and when. */
        double closest = Double.MAX_VALUE;
        long closestAt;
        long talkAt = -1, revealed = -1, gripped = -1, drain = -1, release = -1;
        Dialogue.Talk talk;
        boolean talkOver, drained;
        /** Per person in his way: when last thrown back and warned, how many throws, how many warnings. */
        final Map<UUID, Long> shoved = new HashMap<>(), warned = new HashMap<>();
        final Map<UUID, Integer> meddled = new HashMap<>(), warnings = new HashMap<>();

        Scene(ServerPlayer player, SylarEntity sylar, BlockPos home, BlockPos[] door, int to, int level, long start) {
            this.player = player; this.sylar = sylar; this.home = home;
            this.door = door[0]; this.outside = door[1]; this.inside = door[2];
            this.to = to; this.level = level; this.start = start; this.beatAt = start;
            this.surname = CompanyOps.surname(sylar);
        }

        long now() { return player.level().getGameTime(); }

        SylarGripPayload payload() {
            return new SylarGripPayload(sylar.getId(), from, hold, gripped, drain, release);
        }

        Component agent() { return Component.literal("Agent " + surname); }
    }

    // ------------------------------------------------------------------
    // When he comes
    // ------------------------------------------------------------------

    /** The Level he takes people down to, or 0 when he never does. */
    public static int to() { return HeroesEvolvedConfig.COMMON.sylarDrainToLevel.get(); }

    /** Every second, from {@link SylarStalk#tick}: who has passed the Level, and whether one of them is due, home and alone. */
    static void schedule(MinecraftServer server, SylarData data) {
        int to = to();
        if (to <= 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (stale(p, data.drainOrNull(p.getUUID()), to)) { data.changed(); TRY_AT.remove(p.getUUID()); }
        if (!able(server, data)) return;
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
            if (!ready(p) || !placed(p, d) || !begin(p, false).isEmpty()) TRY_AT.put(p.getUUID(), tick + RETRY);
            if (scene != null) return;
        }
    }

    /**
     * Forgets the time set for {@code d} once it can't be right: it is counted in the Mastery ledger's active ticks, and a
     * power taken or wiped (the Asylum's light, the Shanti strain, an operator's reset) puts the ledger back to 0 and the
     * Level to 1, so an old time would wait out all their earlier play again. Back at or under the Level before he came,
     * or due further off than {@code drainMaxMinutes} could ever set (a wipe while his story was off), they wait again
     * from when they next pass it. True if it forgot.
     */
    static boolean stale(ServerPlayer p, SylarData.Drain d, int to) {
        if (d == null || d.done || d.due < 0) return false;
        int most = Math.max(HeroesEvolvedConfig.COMMON.sylarDrainMinMinutes.get(), HeroesEvolvedConfig.COMMON.sylarDrainMaxMinutes.get());
        if (PlayerProgressionService.getPowerLevel(p) > to && d.due - PlayerProgressionService.getData(p).activeTicks() <= most * 1200L) return false;
        d.due = -1;
        return true;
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
        return scene != null || SylarSightings.running() || SylarUltimatum.running() || SylarDuel.running() || CollectionArena.open();
    }

    /**
     * Whether this is his moment with {@code p}: quiet ({@link SylarStalk#quiet}), on their feet and riding nothing,
     * not hidden by the Haitian's necklace, in no awakening scene, conversation or Company visit, and nobody else within
     * {@code sylar.drainAloneBlocks}.
     */
    public static boolean ready(ServerPlayer p) {
        if (!SylarStalk.quiet(p) || !p.onGround() || p.isPassenger() || p.isVehicle() || p.getAbilities().flying) return false;
        if (com.jayptucker.heroesevolved.item.HaitianNecklaceItem.worn(p)) return false;
        // Never over an awakening or a replayed one: its scene owns the camera and would end his talk.
        if (com.jayptucker.heroesevolved.intro.PowerIntroService.isActive(p)) return false;
        if (Dialogue.of(p) != null || CompanyOps.current(p) != null) return false;
        return alone(p);
    }

    /** Nobody else (alive, playing) within {@code sylar.drainAloneBlocks}. */
    public static boolean alone(ServerPlayer p) {
        double r = HeroesEvolvedConfig.COMMON.sylarDrainAloneBlocks.get();
        for (ServerPlayer o : p.serverLevel().players())
            if (o != p && o.isAlive() && !o.isSpectator() && o.distanceToSqr(p) <= r * r) return false;
        return true;
    }

    /** Their bed, if {@code p} is at home now (within {@link #AT_HOME} of it, in the Overworld); null otherwise. */
    static BlockPos home(ServerPlayer p) {
        BlockPos h = CompanyOps.home(p);
        return h != null && p.level().dimension() == Level.OVERWORLD && h.distSqr(p.blockPosition()) <= AT_HOME * AT_HOME ? h : null;
    }

    /** Whether he can come for {@code p} where they are: at home, with no home to come to, or {@link #OVERDUE}. */
    static boolean placed(ServerPlayer p, SylarData.Drain d) {
        if (CompanyOps.home(p) == null || home(p) != null) return true;
        return d != null && d.due >= 0 && PlayerProgressionService.getData(p).activeTicks() >= d.due + OVERDUE;
    }

    // ------------------------------------------------------------------
    // The visit
    // ------------------------------------------------------------------

    /**
     * He comes for {@code p} now, as an agent walking up to their door (or to them). Unless {@code forced} (an operator),
     * their record must be due. Returns why he couldn't, or "" if he came.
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
        BlockPos home = home(p);
        BlockPos[] door = home != null ? Canvass.door(world, home) : new BlockPos[3];
        Vec3 at = approach(p, door);
        if (at == null) return "No ground for him to stand on near " + p.getGameProfile().getName() + ".";
        SylarEntity sylar = ModEntities.SYLAR.get().create(world);
        if (sylar == null) return "He couldn't be made.";
        Vec3 goal = door[1] != null ? Vec3.atBottomCenterOf(door[1]) : p.position();
        float yaw = CompanyOps.yaw(at, goal);
        sylar.moveTo(at.x, at.y, at.z, yaw, 0);
        sylar.setYHeadRot(yaw);
        sylar.setYBodyRot(yaw);
        sylar.actor(true);
        // A Company agent with his notebook out: the face is drawn by the Shapeshifting client, the notebook is his own.
        sylar.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WRITABLE_BOOK));
        sylar.setDropChance(EquipmentSlot.MAINHAND, 0);
        if (!world.addFreshEntity(sylar)) return "He couldn't be placed.";
        sylar.wear(ShapeshiftForm.of(ModEntities.COMPANY_AGENT.get()), false);
        scene = new Scene(p, sylar, home, door, to, level, world.getGameTime());
        SylarData data = SylarData.get(server);
        SylarData.Drain d = data.drain(p.getUUID());
        d.name = p.getGameProfile().getName();
        data.changed();
        TRY_AT.remove(p.getUUID());
        HeroesEvolved.LOGGER.info("Sylar came to drain {} (Power Level {} to {}) as Agent {}, {} blocks off{}{}", d.name, level, to,
                scene.surname, String.format(java.util.Locale.ROOT, "%.1f", at.distanceTo(p.position())),
                home != null ? (door[0] != null ? ", to their door" : ", to their home") : "", forced ? ", by an operator" : "");
        return "";
    }

    /**
     * Where he starts walking from: {@link #START} out from the door on the side it faces (or from {@code p}, any way),
     * nearer if that ground isn't loaded; failing all of that, a few steps from them ({@link #spot}).
     */
    static Vec3 approach(ServerPlayer p, BlockPos[] door) {
        ServerLevel world = p.serverLevel();
        Vec3 goal = door[1] != null ? Vec3.atBottomCenterOf(door[1]) : p.position();
        double angle = p.getRandom().nextDouble() * Math.PI * 2;
        if (door[1] != null && door[2] != null) {
            Vec3 out = Vec3.atCenterOf(door[1]).subtract(Vec3.atCenterOf(door[2]));
            angle = Math.atan2(out.z, out.x) + (p.getRandom().nextDouble() - .5) * 1.2;
        }
        // Out on open ground: never out of a hillside, a cellar or the house next door (Trello #277).
        Vec3 open = CompanyOps.approach(world, goal, angle, START, 12, 8);
        if (open != null) return open;
        for (double d : new double[] {START, 12, 8}) {
            Vec3 at = CompanyOps.out(world, goal, angle, d);
            if (CompanyOps.ready(world, BlockPos.containing(at)) && Math.abs(at.y - goal.y) <= 8 && world.canSeeSky(BlockPos.containing(at))) return at;
        }
        return spot(p);
    }

    /**
     * Where he stands to grip them: {@link SylarGrip#NEAR} to {@link SylarGrip#FAR} from {@code p}, within two blocks of
     * their height and in their sight; failing that, a little nearer or farther and four blocks up or down, seen or not.
     * Never far above or below them: the talk breaks off past {@code Dialogue.REACH}.
     */
    static Vec3 spot(ServerPlayer p) { return spot(p, SylarGrip.NEAR, SylarGrip.FAR); }

    /** As {@link #spot(ServerPlayer)}, from {@code near} to {@code far} blocks off (the second try: 1.5 nearer, 1 farther). */
    static Vec3 spot(ServerPlayer p, double near, double far) {
        ServerLevel level = p.serverLevel();
        for (int pass = 0; pass < 2; pass++) {
            double min = pass == 0 ? near : Math.max(1.5, near - 1.5), max = pass == 0 ? far : far + 1;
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
        switch (s.beat) {
            case COMING -> coming(s, now);
            case KNOCKING -> knocking(s, world, now);
            default -> {
                s.sylar.getNavigation().stop();
                s.sylar.getLookControl().setLookAt(p, 30, 30);
            }
        }
        if (scene != s) return;
        if (s.talkAt >= 0) interference(s, world);
        if (scene != s) return;
        // The box brings his hand up as the plates fall; this only catches a box that closed before it got there.
        if (s.revealed >= 0 && s.gripped < 0 && now >= s.revealed + REVEAL + 10) grip(s);
        if (s.gripped >= 0 && s.release < 0) hold(s, world, now);
        Dialogue.Talk talk = s.talk;
        if (talk != null && !talk.over()) {
            if (s.revealed < 0 && now >= s.talkAt + PATIENCE)
                Dialogue.interrupt(talk, reveal(s, new Dialogue.Script(), "I can see you're not going to make this easy."));
            else if (s.gripped >= 0 && s.drain < 0 && now >= s.gripped + PATIENCE)
                Dialogue.interrupt(talk, ending(s, new Dialogue.Script()));
        }
        // Walked out of it once his hand was up: he drains them anyway, once the lift is done.
        if (s.talkOver && s.gripped >= 0 && s.drain < 0 && now >= s.gripped + SylarGrip.LIFT + 6) drain(s);
        if (s.drain >= 0 && !s.drained && now >= s.drain + SylarGrip.DRAIN) drained(s, world);
        if (s.release >= 0 && (s.talkOver && now >= s.release + 20 || now >= s.release + LINGER)) leave(s);
    }

    /** Walking up: to the door if they're indoors, else to them; talking as soon as they're face to face. */
    private static void coming(Scene s, long now) {
        ServerPlayer p = s.player;
        SylarEntity a = s.sylar;
        if (out(s) || !alone(p)) { stop(s, null); return; }
        if (meets(s)) { agentTalk(s); return; }
        long age = now - s.beatAt;
        boolean knock = s.outside != null && s.door != null && !s.letIn && indoors(p);
        Vec3 goal = knock ? Vec3.atBottomCenterOf(s.outside) : p.position();
        if (age % 10 == 0) a.getNavigation().moveTo(goal.x, goal.y, goal.z, 0.9);
        a.getLookControl().setLookAt(goal.x, goal.y + 1.5, goal.z);
        double left = a.position().distanceTo(goal);
        if (left < s.closest - 1) { s.closest = left; s.closestAt = now; }
        boolean stuck = age > COME_MAX || now - s.closestAt > STUCK && age > STUCK;
        if (knock && (left <= 1.25 || stuck && left <= 16)) {
            beat(s, Beat.KNOCKING, now);
            s.knocks = 0;
            return;
        }
        if (stuck) {
            // He couldn't walk there (fenced off, across water): he steps up close, still wearing the agent. Close enough to
            // talk: the grip's own spot is 4.5 to 8 blocks off, and talking from there failed "he came right up to them".
            // Only somewhere they can see him from: stepping in behind a wall would talk through it (Trello #277).
            Vec3 at = spot(p, TALK - 2, TALK - 1);
            if (at == null || !SylarSightings.sees(p, p.getEyePosition(), at.add(0, 1.6, 0))) { stop(s, null); return; }
            a.getNavigation().stop();
            a.teleportTo(at.x, at.y, at.z);
            agentTalk(s);
        }
    }

    /** At the door: three raps a round, three rounds, then he lets himself in. */
    private static void knocking(Scene s, ServerLevel world, long now) {
        ServerPlayer p = s.player;
        SylarEntity a = s.sylar;
        if (out(s) || !alone(p)) { stop(s, null); return; }
        if (meets(s)) { agentTalk(s); return; }
        a.getNavigation().stop();
        Vec3 d = Vec3.atCenterOf(s.door);
        a.getLookControl().setLookAt(d.x, d.y + .5, d.z);
        long age = now - s.beatAt;
        int cycle = (int) (age % KNOCK_EVERY);
        if (cycle == 1 || cycle == 7 || cycle == 13) {
            BlockState state = world.getBlockState(s.door);
            SoundEvent hit = state.getBlock() instanceof DoorBlock ? state.getSoundType().getHitSound() : SoundEvents.WOOD_HIT;
            world.playSound(null, s.door, hit, SoundSource.BLOCKS, 1.4F, .75F);
            a.swing(InteractionHand.MAIN_HAND);
        }
        if (cycle == 1) {
            s.knocks++;
            if (s.knocks == 1) SylarVoice.narrateNow(p, "story.heroesevolved.sylar.drain.knock");
            else if (s.knocks == 2) agentSays(s, "Company. A word, if you've got a minute.");
            else if (s.knocks == KNOCKS) agentSays(s, "I know you're in there. I'll let myself in.");
        }
        if (s.knocks >= KNOCKS && cycle == KNOCK_EVERY - 1) {
            openDoor(s, world);
            s.letIn = true;
            SylarVoice.narrateNow(p, "story.heroesevolved.sylar.drain.let_in");
            beat(s, Beat.COMING, now);
        }
    }

    private static void beat(Scene s, Beat beat, long now) { s.beat = beat; s.beatAt = now; s.closest = Double.MAX_VALUE; s.closestAt = now; }

    /** Whether they have gone out: well away from the home he came to. */
    private static boolean out(Scene s) {
        return s.home != null && s.player.distanceToSqr(Vec3.atCenterOf(s.home)) > GONE * GONE;
    }

    /** Whether they're face to face with him: within {@link #TALK}, in sight. */
    private static boolean meets(Scene s) {
        return CompanyOps.faceToFace(s.sylar, s.player, TALK);
    }

    /** Whether {@code p} is under a roof. */
    private static boolean indoors(ServerPlayer p) {
        return !p.level().canSeeSky(BlockPos.containing(p.getEyePosition()));
    }

    /** The agent's words, to whoever is near enough to hear them through the door: in the dialogue box (Speech). */
    private static void agentSays(Scene s, String words) {
        Component name = Component.literal("Agent").withStyle(ChatFormatting.GRAY);
        for (ServerPlayer o : s.player.serverLevel().players())
            if (o.distanceToSqr(s.sylar) <= 24 * 24)
                com.jayptucker.heroesevolved.story.dialogue.Speech.say(o, s.sylar, name, com.jayptucker.heroesevolved.company.CompanyOps.AGENT_VOICE, words, false);
    }

    private static void openDoor(Scene s, ServerLevel world) {
        if (s.door == null) return;
        BlockState state = world.getBlockState(s.door);
        if (state.getBlock() instanceof DoorBlock d && !d.isOpen(state)) {
            d.setOpen(s.sylar, world, state, s.door, true);
            s.doorOpened = true;
        }
    }

    private static void closeDoor(Scene s) {
        if (!s.doorOpened || s.door == null) return;
        s.doorOpened = false;
        ServerLevel world = (ServerLevel) s.sylar.level();
        if (!world.hasChunkAt(s.door)) return;
        BlockState state = world.getBlockState(s.door);
        if (state.getBlock() instanceof DoorBlock d && d.isOpen(state)) d.setOpen(null, world, state, s.door, false);
    }

    // ------------------------------------------------------------------
    // The talk: the agent, the change, the grip
    // ------------------------------------------------------------------

    /** Face to face: the agent's questions, in the box. */
    private static void agentTalk(Scene s) {
        long now = s.now();
        beat(s, Beat.AGENT, now);
        s.talkAt = now;
        s.sylar.getNavigation().stop();
        s.sylar.getLookControl().setLookAt(s.player, 30, 30);
        s.talk = Dialogue.start(s.player, s.sylar, s.agent(), AGENT_VOICE, agentScript(s), () -> talkEnded(s));
    }

    private static Dialogue.Script agentScript(Scene s) {
        String name = s.player.getGameProfile().getName();
        Dialogue.Script script = new Dialogue.Script()
                .say(s.home != null ? "Hello. Sorry to trouble you at home." : "Hello. Sorry to stop you. This won't take long.")
                .narrate(Component.literal("He holds up a card: PRIMATECH PAPER, a name, and nothing else. He has come alone."))
                .say("Agent " + s.surname + ". We've had reports from round here. Someone getting very strong, very quickly.")
                .say("Your name keeps coming up, " + name + ".");
        script.ask("So I have to ask. Have you noticed anything... different about yourself lately?", null,
                Dialogue.option("No. Nothing.", then -> reveal(s, then, "Funny. That's what they all say.")),
                Dialogue.option("Who gave you my name?", then -> reveal(s, then, "Nobody had to. I've been keeping count myself.")),
                Dialogue.option("I think you should leave.", then -> reveal(s, then, "I will. When we're finished.")));
        return script;
    }

    /**
     * The act drops: {@code lead} in the agent's name while his face comes apart ({@link #REVEAL} ticks of shifting
     * plates), then the box goes on in Sylar's, his hand comes up, and the rest of it. Appended to {@code script}.
     */
    static Dialogue.Script reveal(Scene s, Dialogue.Script script, String lead) {
        script.hold(lead, () -> unmask(s), REVEAL, false);
        script.then(() -> Dialogue.rename(Dialogue.with(s.sylar), sylarName(), VOICE));
        script.hold("Shh. Don't fight it. It only gets tighter.", () -> grip(s), SylarGrip.LIFT + 24, true);
        return held(s, script);
    }

    private static Component sylarName() { return Component.literal("Sylar").withStyle(ChatFormatting.DARK_RED); }

    /** The agent's face comes apart, and it's him. Far off (dropped early, out in the yard), he folds in close first. */
    static void unmask(Scene s) {
        if (s.revealed >= 0) return;
        ServerPlayer p = s.player;
        SylarEntity sylar = s.sylar;
        ServerLevel world = p.serverLevel();
        s.revealed = s.now();
        beat(s, Beat.REVEAL, s.revealed);
        sylar.getNavigation().stop();
        if (sylar.distanceTo(p) > SylarGrip.FAR + 2) {
            Vec3 at = spot(p);
            if (at != null) {
                SetPiecePayload.send(world, Piece.SYLAR_ARRIVE, sylar.position(), sylar.getEyePosition(), 1, null);
                sylar.teleportTo(at.x, at.y, at.z);
                SetPiecePayload.send(world, Piece.SYLAR_ARRIVE, at, at.add(0, 1.6, 0), 1, null);
            }
        }
        sylar.getLookControl().setLookAt(p, 30, 30);
        sylar.wear(null, true);
        sylar.sound(sylar.position(), SoundEvents.BELL_RESONATE, 0.8F, 0.5F);
        HeroesEvolved.LOGGER.info("Sylar dropped Agent {} in front of {}", s.surname, p.getGameProfile().getName());
    }

    /**
     * Drops the act now, whatever the talk was saying ({@code lead}, in the agent's voice). Before any talk (still
     * walking up or knocking), it starts one.
     */
    static void dropAct(Scene s, String lead) {
        if (s.revealed >= 0 || scene != s) return;
        Dialogue.Talk talk = s.talk;
        if (talk != null && !talk.over()) { Dialogue.interrupt(talk, reveal(s, new Dialogue.Script(), lead)); return; }
        if (s.talkAt < 0) s.talkAt = s.now();
        s.talkOver = false;
        s.talk = Dialogue.start(s.player, s.sylar, s.agent(), AGENT_VOICE, reveal(s, new Dialogue.Script(), lead), () -> talkEnded(s));
    }

    /** The box shut. On the agent: he drops the act and starts again as himself. After it: the drain goes ahead. */
    private static void talkEnded(Scene s) {
        if (scene != s) return;
        s.talkOver = true;
        if (s.revealed < 0) dropAct(s, "Leaving? We're not finished.");
    }

    /** His hand comes up: they rise off their feet. */
    private static void grip(Scene s) {
        if (s.gripped >= 0 || scene != s) return;
        ServerPlayer p = s.player;
        p.stopRiding();
        s.gripped = s.now();
        beat(s, Beat.HELD, s.gripped);
        s.from = p.position();
        s.hold = s.from.add(0, headroom(p), 0);
        s.sylar.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        s.sylar.scenePose(SylarEntity.Pose.HOLD);
        SylarGripPayload.send(p, s.payload());
        s.sylar.sound(p.position(), SoundEvents.WARDEN_ATTACK_IMPACT, 1.0F, 0.7F);
        p.stopUsingItem();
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

    /** What he says with them in his grip: who they are to him, the others, and why; then the ending. */
    private static Dialogue.Script held(Scene s, Dialogue.Script script) {
        ServerPlayer p = s.player;
        String name = p.getGameProfile().getName();
        script.say(name + ". Power Level " + s.level + ". I've been keeping count.");
        script.say("You're learning too fast. Faster than you can understand what you're holding.");
        for (String line : others(p.getServer(), p, s.to)) script.say(line);
        script.ask("Do you know what happens to someone who grows faster than they understand?", null,
                Dialogue.option("Let... go...", then -> then.say("Soon.")),
                Dialogue.option("Why are you doing this?", then -> then
                        .say("Because I've seen it. Someone took in more than they understood, and you saw what was left of the city. You were there.")
                        .say("And because I'd rather what you have is still whole the day I come for it.")));
        return ending(s, script);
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
        if (s.drain >= 0 || s.gripped < 0 || scene != s) return;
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
        // Walked out of the box: what he would have said there, he says in passing.
        if (s.talkOver) SylarVoice.tell(p, s.sylar, "story.heroesevolved.sylar.drain.there", s.to);
        SylarVoice.narrateNow(p, "story.heroesevolved.sylar.drain.after", from, s.to);
        HeroesEvolved.LOGGER.info("Sylar drained {} from Power Level {} to {}", p.getGameProfile().getName(), from, s.to);
    }

    /** He's done: he folds away (and the door he opened swings shut). */
    private static void leave(Scene s) {
        if (s.talk != null && !s.talk.over()) Dialogue.end(s.talk);
        closeDoor(s);
        if (!s.sylar.isRemoved()) s.sylar.foldAway();
        if (scene == s) scene = null;
    }

    /**
     * The visit breaks off before the drain (they went out, someone came before the talk, they logged out, died, left
     * the Overworld, or it ran past {@link #LONGEST}): nothing is taken, and he tries again later. Still in the agent's
     * face, he simply isn't there any more; as himself, he lets go and folds away.
     */
    private static void stop(Scene s, String key) {
        if (scene == s) scene = null;
        ServerPlayer p = s.player;
        if (s.talk != null && !s.talk.over()) { s.talkOver = true; Dialogue.end(s.talk); }
        closeDoor(s);
        if (!s.sylar.isRemoved()) {
            if (s.revealed < 0) s.sylar.discard();
            else s.sylar.foldAway();
        }
        if (p.isRemoved() || p.hasDisconnected()) return;
        if (s.gripped >= 0) {
            SylarGripPayload.send(p, SylarGripPayload.NONE);
            p.fallDistance = 0;
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));
        }
        if (s.drained) return;
        TRY_AT.put(p.getUUID(), p.getServer().getTickCount() + RETRY * 4L);
        if (key != null && s.revealed >= 0 && p.isAlive()) SylarVoice.narrateNow(p, key);
    }

    // ------------------------------------------------------------------
    // Nobody gets in his way
    // ------------------------------------------------------------------

    /** Anyone else who comes close once the talk has begun: the act drops, and they're thrown back. */
    private static void interference(Scene s, ServerLevel world) {
        for (ServerPlayer o : List.copyOf(world.players())) {
            if (o == s.player || !o.isAlive() || o.isSpectator() || o.isCreative()) continue;
            if (o.distanceToSqr(s.player) > INTERFERE * INTERFERE && o.distanceToSqr(s.sylar) > CROWD * CROWD) continue;
            meddle(s, o, false);
            if (scene != s) return;
        }
    }

    /**
     * {@code o} is in his way ({@code struck}: they struck at him). The act drops; once he is himself again, they're
     * thrown back by telekinesis and told they're next; kept at it, they are.
     */
    static void meddle(Scene s, ServerPlayer o, boolean struck) {
        if (s.revealed < 0) dropAct(s, struck ? "That was a mistake." : "Hm. Company. We'll have to skip the rest of the questions.");
        long now = s.now();
        if (scene != s || s.revealed < 0 || now < s.revealed + REVEAL / 2) return;
        if (!struck && now < s.shoved.getOrDefault(o.getUUID(), -1000L) + SHOVE_EVERY) return;
        s.shoved.put(o.getUUID(), now);
        SylarEntity sylar = s.sylar;
        ServerLevel world = (ServerLevel) sylar.level();
        Vec3 away = SylarEntity.flat(o.position().subtract(sylar.position()));
        SylarEntity.push(o, away.scale(1.7).add(0, 0.6, 0));
        o.fallDistance = 0;
        SetPiecePayload.send(world, Piece.SYLAR_SHOVE, sylar.hand(), o.getBoundingBox().getCenter(), 1, sylar);
        sylar.sound(o.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.6F);
        if (s.gripped < 0) sylar.swing(InteractionHand.OFF_HAND);
        int n = s.meddled.merge(o.getUUID(), 1, Integer::sum);
        if (now >= s.warned.getOrDefault(o.getUUID(), -1000L) + WARN_EVERY) {
            s.warned.put(o.getUUID(), now);
            int said = s.warnings.merge(o.getUUID(), 1, Integer::sum);
            SylarVoice.tell(o, sylar, "story.heroesevolved.sylar.drain.back." + Math.min(2, said - 1), o.getGameProfile().getName());
        }
        if (n == MEANS_IT) meansIt(o);
    }

    /** Kept at it: if they're above the Level and he hasn't been to them, they're next (due now). */
    private static void meansIt(ServerPlayer o) {
        int to = to();
        if (to <= 0 || SylarMoves.power(o) == null || PlayerProgressionService.getPowerLevel(o) <= to) return;
        SylarData data = SylarData.get(o.getServer());
        SylarData.Drain d = data.drain(o.getUUID());
        if (d.done) return;
        long active = PlayerProgressionService.getData(o).activeTicks();
        if (d.due < 0 || d.due > active) {
            d.due = active;
            d.name = o.getGameProfile().getName();
            data.changed();
            HeroesEvolved.LOGGER.info("{} kept getting in Sylar's way: they're next", d.name);
        }
    }

    /**
     * A blow at him ({@link SylarEntity#hurt}): it goes back at whoever sent it (never leaving a player under
     * {@link #SPARE} health), with a flash from him to them. The one he came for drops the act; anyone else is meddling.
     */
    public static void struck(SylarEntity sylar, DamageSource source, float amount) {
        Scene s = scene;
        if (s == null || s.sylar != sylar || !(source.getEntity() instanceof LivingEntity by) || by == sylar) return;
        Vec3 at = source.getDirectEntity() != null && source.getDirectEntity() != by
                ? source.getDirectEntity().position() : sylar.getBoundingBox().getCenter();
        sendBack(s, by, at);
        float back = by instanceof Player ? Math.min(amount, by.getHealth() - SPARE) : amount;
        if (back > 0) by.hurt(sylar.damageSources().thorns(sylar), back);
        answer(s, by);
    }

    /** A shot that reaches him turns round and goes back at whoever fired it. */
    @SubscribeEvent
    public static void impact(ProjectileImpactEvent event) {
        Scene s = scene;
        if (s == null || !(event.getRayTraceResult() instanceof EntityHitResult hit) || hit.getEntity() != s.sylar) return;
        event.setCanceled(true);
        Projectile shot = event.getProjectile();
        Entity owner = shot.getOwner();
        if (owner == s.sylar) return;
        Vec3 v = shot.getDeltaMovement();
        Vec3 dir = owner != null ? owner.getEyePosition().subtract(shot.position()) : v.reverse();
        if (dir.lengthSqr() < 1e-6) dir = new Vec3(0, 1, 0);
        dir = dir.normalize();
        shot.setPos(shot.position().add(dir.scale(0.8)));
        shot.setDeltaMovement(dir.scale(Math.max(0.8, v.length())));
        shot.setOwner(s.sylar);
        shot.hurtMarked = true;
        if (owner instanceof LivingEntity by) {
            sendBack(s, by, shot.position());
            answer(s, by);
        }
    }

    /** A harmful effect meant for him lands on whoever cast it instead. */
    @SubscribeEvent
    public static void effect(MobEffectEvent.Applicable event) {
        Scene s = scene;
        if (s == null || event.getEntity() != s.sylar) return;
        event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        MobEffectInstance meant = event.getEffectInstance();
        Entity source = event.getEffectSource();
        if (source instanceof Projectile shot) source = shot.getOwner();
        if (!(source instanceof LivingEntity by) || by == s.sylar || meant.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) return;
        by.addEffect(new MobEffectInstance(meant), s.sylar);
        sendBack(s, by, s.sylar.getBoundingBox().getCenter());
        answer(s, by);
    }

    /** The flash of something going back: from where it met him to whoever sent it. */
    private static void sendBack(Scene s, LivingEntity by, Vec3 at) {
        ServerLevel world = (ServerLevel) s.sylar.level();
        ResourceLocation power = by instanceof ServerPlayer o ? SylarMoves.power(o) : null;
        SetPiecePayload.sendSeeded(world, Piece.SYLAR_BACKFIRE, at, by.getBoundingBox().getCenter(), 1, by, 0, SylarEntity.colour(power));
        s.sylar.sound(at, SoundEvents.SHIELD_BLOCK, 1.0F, 0.7F);
        s.sylar.sound(at, SoundEvents.BELL_RESONATE, 0.5F, 1.8F);
    }

    /** Whoever struck at him: the one he came for drops the act; anyone else is in his way. */
    private static void answer(Scene s, LivingEntity by) {
        if (scene != s) return;
        if (by == s.player) dropAct(s, "That was a mistake.");
        else if (by instanceof ServerPlayer o && !o.isCreative() && !o.isSpectator()) {
            if (s.talkAt < 0) s.talkAt = s.now();
            meddle(s, o, true);
        }
    }

    /** A telepath's read (or Read the Vibe) on him in the agent's face: they know him, and the act drops. */
    public static boolean read(ServerPlayer reader, SylarEntity sylar) {
        Scene s = scene;
        if (s == null || s.sylar != sylar) return false;
        if (s.revealed < 0) {
            reader.displayClientMessage(Component.translatable("story.heroesevolved.sylar.drain.read").withStyle(ChatFormatting.DARK_RED), false);
            if (reader == s.player) dropAct(s, "Ah. You can hear me thinking. That's a shame.");
            else answer(s, reader);
        }
        return true;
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

    /** Whether he is still wearing the agent, and whether the talk has begun (tests and previews). */
    public static boolean disguised() { return scene != null && scene.revealed < 0; }
    public static boolean talking() { return scene != null && scene.talkAt >= 0; }

    /** Nothing hurts the one he's come for once they're face to face: he's not finished with them. ({@code /kill} and the void still do.) */
    @SubscribeEvent
    public static void hurt(LivingIncomingDamageEvent event) {
        Scene s = scene;
        if (s != null && event.getEntity() == s.player && s.talkAt >= 0 && s.release < 0
                && !com.jayptucker.heroesevolved.combat.BossGear.unstoppable(event.getSource())) event.setCanceled(true);
    }

    // ------------------------------------------------------------------
    // Operators
    // ------------------------------------------------------------------

    /** What is running, for the admin console. */
    public static String describe() {
        Scene s = scene;
        if (s == null) return "nothing";
        String beat = s.drained ? "letting go" : s.drain >= 0 ? "draining" : s.gripped >= 0 ? "holding them"
                : s.revealed >= 0 ? "dropping the act" : switch (s.beat) {
                    case COMING -> s.letIn ? "letting himself in as Agent " + s.surname : "walking up as Agent " + s.surname;
                    case KNOCKING -> "knocking as Agent " + s.surname;
                    default -> "talking as Agent " + s.surname;
                };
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
                : !placed(p, d) ? " (waiting for them to be home)" : !ready(p) ? " (waiting for a quiet moment)" : "";
        return name + " passed " + to + ": " + (left > 0 ? "due in " + (left / 1200) + " active minutes" : "due now" + why) + ".";
    }

    /** Makes {@code p} due now (he still waits for them to be home and alone). */
    public static String dueNow(ServerPlayer p) {
        if (PlayerProgressionService.getPowerLevel(p) <= to()) return p.getGameProfile().getName() + " isn't above Power Level " + to() + ".";
        SylarData data = SylarData.get(p.getServer());
        SylarData.Drain d = data.drain(p.getUUID());
        d.done = false;
        d.due = PlayerProgressionService.getData(p).activeTicks();
        d.name = p.getGameProfile().getName();
        data.changed();
        TRY_AT.remove(p.getUUID());
        return p.getGameProfile().getName() + " is due now; he comes when they are next home, alone and quiet.";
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
