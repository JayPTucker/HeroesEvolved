package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Mercy;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.sylar.SylarStalk.Outcome;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.village.PowerAnswers;
import com.jayptucker.heroesevolved.village.Rebuild;
import com.jayptucker.heroesevolved.village.VillageIncidents;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.jayptucker.heroesevolved.village.VillageTickets;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * The Ultimatum (Trello #241, December 2026: "He might even teleport to you speaking about a village at certain
 * coordinates to distract you, saying he did something, such as planting a bomb somewhere or threatening a villager.
 * You'll then get a timer to go and save them that will give you enough time to reach the village."). A third-act
 * sighting ({@link SylarStalk.Kind#ULTIMATUM}): he folds in a few steps away, names a village and what he did there, says
 * how long you have, and folds away. Then a bar counts down, long enough to get there at a walk and some to spare.
 * <ul>
 *     <li><b>The clockwork</b> ({@link Threat#BOMB}): a {@link ClockworkCharge} somewhere near the bell, ticking. Hold use
 *     on it for three seconds to take it apart, carry it out of the village, soak it, shock it, switch it off, or hold
 *     it still with a power. If it goes off in the village it really breaks the village round it (only where
 *     mobGriefing allows, never what a player built) and hurts whoever stands near; the village rebuilds over two days.</li>
 *     <li><b>The hostage</b> ({@link Threat#HOSTAGE}): one of the village pinned where they stand with the same works round
 *     their neck. Undo it, or he takes them.</li>
 *     <li><b>The lie</b> ({@link Threat#LIE}): nothing is there. He wanted you looking the other way, and a name comes off
 *     his list while you run. A telepath hears whether he is lying as he says it; nobody on the band calls for help.</li>
 * </ul>
 * One runs at a time (he is one man). The server keeps the clock: the charge only shows it ({@link ClockworkCharge#fuse}),
 * and its last ring on the ground ({@code ChargeArt}) reads {@link #LAST} and {@link #REACH} from here.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SylarUltimatum {
    /** What is really there. */
    public enum Threat { BOMB, HOSTAGE, LIE }

    /** The village he names is at least this far, and at most this far, from you. */
    public static final int NEAR = 160, FAR = 1100;
    /** The time you get: the walk at {@code PACE} blocks a second with {@code SLACK} for the ground, plus {@code SPARE} seconds. */
    public static final double PACE = 4.3, SLACK = 1.35;
    public static final int SPARE = 45, LEAST = 1800, MOST = 7200;
    /** Undoing it: each use (held, a use every four ticks) adds {@code TINKER}; {@code UNDO} stops it. Let go for {@code PAUSE} ticks and it winds back. */
    public static final int UNDO = 60, TINKER = 4, PAUSE = 10;
    /** A blow that is not fire, a blast or a shock jolts its hand forward this many ticks. */
    public static final int JOLT = 100;
    /** Its last stretch: the ticking quickens and its ring is drawn on the ground. */
    public static final int LAST = 200;
    /** Gone off this far from the bell, it went off clear of the village. */
    public static final double CLEAR = 20;
    /** What it breaks (a sphere this wide), how far its blast reaches, and what it does at the middle. */
    public static final int BREAK = 3;
    public static final double REACH = 7;
    public static final float HARM = 16;
    /** How near you must be to work at it, and the glow that finds it for anyone within {@code SHOW}. */
    public static final double WORK = 3.5, SHOW = 32;
    /** You hear it ticking this far (a Sonic Resonance user, {@code HEAR_SONIC}). */
    public static final double HEAR = 16, HEAR_SONIC = 48;
    /** The lie is found out when you come this near the village's middle. */
    public static final double ARRIVED = 48;
    /** His words, from his arrival: the claim (once the village has loaded), the time, the parting line, the fold. */
    static final int SAY_ARRIVE = 15, SAY_CLAIM = 60, SAY_TIME = 70, SAY_GO = 60, SAY_FOLD = 30, WAIT_LOAD = 600;
    static final String TICKET = HeroesEvolved.MOD_ID + ":sylar_ultimatum";

    /** What he will say and where, while he says it. */
    static final class Plan {
        /** Whom he told: their body now (a respawn makes a new ServerPlayer, and {@link #respawn} puts it here). */
        ServerPlayer player;
        final ServerLevel level;
        /** What is there; a hostage he can't find becomes his clockwork. */
        Threat threat;
        /** What he claims: a hostage (true), or a clockwork. The truth for a bomb or a hostage; the lie's story for a lie. */
        boolean claimsHostage;
        BlockPos site, bell;
        boolean ready;
        long loadedAt = -1;
        int ticks;
        UUID hostage;
        /** The hostage as he names them ("their librarian"), and as their village does ("our librarian"). */
        Component hostageName, ourName;
        Vec3 spot;
        final List<UUID> village = new ArrayList<>();
        /** Who was with you when he spoke: they see the clock too. */
        final Set<UUID> with = new HashSet<>();
        int step, nextAt;
        Plan(ServerPlayer player, Threat threat, BlockPos site) {
            this.player = player; this.level = player.serverLevel(); this.threat = threat; this.site = site;
        }
    }

    /** The clock, once he has gone. */
    static final class Run {
        final Plan plan;
        int left;
        float pace;
        ClockworkCharge charge;
        final ServerBossEvent bar;
        int undone;
        long lastTinker = -1000;
        ServerPlayer worker;
        final Set<UUID> taught = new HashSet<>();
        EmergencyBand.Call call;
        boolean jolted, ended;
        Run(Plan plan) {
            this.plan = plan;
            this.left = plan.ticks;
            this.bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
            bar.setDarkenScreen(false);
        }
    }

    private static Plan planned;
    private static Run run;
    /** The next Ultimatum's threat, set by an operator or a test; null to roll. */
    private static Threat forced;
    /** The next Ultimatum's village (a bell's place), set by a preview; null to find one. */
    private static BlockPos forcedSite;

    private SylarUltimatum() {}

    public static boolean running() { return planned != null || run != null; }
    public static void force(Threat threat) { forced = threat; }
    /** For previews: the next Ultimatum names the village round {@code bell}, wherever it is and however the world was made. */
    public static void forceSite(BlockPos bell) { forcedSite = bell; }
    public static String describe() {
        if (run != null) return run.plan.threat.name().toLowerCase(Locale.ROOT) + " for " + run.plan.player.getGameProfile().getName()
                + " at " + EmergencyBand.coords(run.plan.bell) + ", " + seconds(run.left) + " left";
        if (planned != null) return "telling " + planned.player.getGameProfile().getName() + " (" + planned.threat.name().toLowerCase(Locale.ROOT) + ")";
        return "none";
    }
    /** The clock's ticks left, or -1 (tests). */
    public static int left() { return run == null ? -1 : run.left; }
    public static ClockworkCharge charge() { return run == null ? null : run.charge; }
    public static BlockPos bell() { return run != null ? run.plan.bell : planned != null ? planned.bell : null; }
    public static UUID hostage() { return run != null ? run.plan.hostage : planned != null ? planned.hostage : null; }
    public static Threat threat() { return run != null ? run.plan.threat : planned != null ? planned.threat : null; }
    static boolean owns(ClockworkCharge charge) { return run != null && run.charge == charge; }
    /** Who sees the clock's bar now (tests). */
    static Set<ServerPlayer> seeing() { return run == null ? Set.of() : Set.copyOf(run.bar.getPlayers()); }

    // ------------------------------------------------------------------
    // Choosing the village
    // ------------------------------------------------------------------

    /**
     * Picks the village and what he did there, and starts loading it: a village on his list first (the names he has not
     * crossed out yet), else any village {@link #NEAR} to {@link #FAR} blocks off. Null if there is none, or one is running.
     */
    static Plan plan(ServerPlayer p) {
        BlockPos site = forcedSite;
        forcedSite = null;
        if (running() || site == null && !p.getServer().getWorldData().worldGenOptions().generateStructures()) return null;
        if (site == null) site = village(p);
        if (site == null) return null;
        Threat threat = forced != null ? forced : roll(p);
        forced = null;
        Plan plan = new Plan(p, threat, site);
        plan.claimsHostage = threat == Threat.HOSTAGE || threat == Threat.LIE && p.getRandom().nextBoolean();
        double d = Math.sqrt(p.position().subtract(Vec3.atCenterOf(site)).horizontalDistanceSqr());
        plan.ticks = deadline(d);
        for (ServerPlayer o : p.serverLevel().players()) if (o != p && !o.isSpectator() && o.distanceTo(p) <= 24) plan.with.add(o.getUUID());
        VillageTickets.hold(plan.level, site, TICKET);
        planned = plan;
        return plan;
    }

    /** The time you get to a village {@code distance} blocks off. */
    public static int deadline(double distance) {
        return (int) Mth.clamp((distance * SLACK / PACE + SPARE) * 20, LEAST, MOST);
    }

    private static Threat roll(ServerPlayer p) {
        int r = p.getRandom().nextInt(100);
        return r < 40 ? Threat.BOMB : r < 80 ? Threat.HOSTAGE : Threat.LIE;
    }

    private static BlockPos village(ServerPlayer p) {
        SylarData data = SylarData.get(p.getServer());
        List<BlockPos> listed = new ArrayList<>();
        for (SylarData.Entry e : data.list()) if (!e.crossed && e.village != null && between(p, e.village)) listed.add(e.village);
        if (!listed.isEmpty()) return listed.get(p.getRandom().nextInt(listed.size()));
        for (int i = 0; i < 3; i++) {
            BlockPos found = VillageIncidents.find(p.serverLevel(), p.blockPosition(), FAR, p.getRandom());
            if (found != null && between(p, found)) return found;
        }
        return null;
    }

    private static boolean between(ServerPlayer p, BlockPos at) {
        double d = p.position().subtract(Vec3.atCenterOf(at)).horizontalDistanceSqr();
        return d >= (double) NEAR * NEAR && d <= (double) FAR * FAR;
    }

    /** Once its ground is loaded and its people have arrived: the bell, the people, the hostage and the clockwork's spot. */
    static boolean load(Plan pl) {
        if (pl.ready) return true;
        ServerLevel level = pl.level;
        long now = level.getGameTime();
        if (!level.isPositionEntityTicking(pl.site)) return false;
        if (pl.loadedAt < 0) { pl.loadedAt = now; return false; }
        if (now - pl.loadedAt < 40) return false;
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pl.site);
        pl.bell = Villages.bell(level, top);
        VillageTickets.hold(level, pl.bell, TICKET);
        List<Villager> people = Villages.members(level, pl.bell);
        for (Villager v : people) pl.village.add(v.getUUID());
        if (pl.claimsHostage) {
            Villager pick = hostage(level, pl, people);
            if (pick == null) { pl.claimsHostage = false; }
            else { pl.hostage = pick.getUUID(); pl.hostageName = name(pick); pl.ourName = ours(pick); }
        }
        // Nobody there he could hold: his clockwork instead.
        if (pl.threat == Threat.HOSTAGE && pl.hostage == null) pl.threat = Threat.BOMB;
        pl.spot = spot(level, pl.bell);
        pl.ready = true;
        return true;
    }

    private static Villager hostage(ServerLevel level, Plan pl, List<Villager> people) {
        UUID listed = null;
        for (SylarData.Entry e : SylarData.get(level.getServer()).list())
            if (!e.crossed && e.village != null && e.village.equals(pl.site)) listed = e.villager;
        List<Villager> fit = new ArrayList<>();
        for (Villager v : people) {
            if (v.isBaby() || GiftedMobs.isEvil(v) || !v.isAlive()) continue;
            if (v.getUUID().equals(listed)) return v;
            fit.add(v);
        }
        return fit.isEmpty() ? null : fit.get(level.random.nextInt(fit.size()));
    }

    /** "Marta", "their librarian", or (with no trade to name them by) "one of their villagers". */
    static Component name(Villager v) { return named(v, "their"); }

    /** The same, as their own village says it: "Marta", "our librarian", "one of us". */
    static Component ours(Villager v) { return named(v, "our"); }

    private static Component named(Villager v, String whose) {
        if (v.hasCustomName()) return v.getCustomName();
        var trade = v.getVillagerData().getProfession();
        if (v.isBaby() || trade == net.minecraft.world.entity.npc.VillagerProfession.NONE || trade == net.minecraft.world.entity.npc.VillagerProfession.NITWIT)
            return Component.translatable("story.heroesevolved.sylar.ultimatum." + whose + ".one");
        return Component.translatable("story.heroesevolved.sylar.ultimatum." + whose, v.getName().getString().toLowerCase(Locale.ROOT));
    }

    /** Somewhere a few steps from the bell he could set it down: dry, on solid ground. */
    private static Vec3 spot(ServerLevel level, BlockPos bell) {
        for (int i = 0; i < 30; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, d = 4 + level.random.nextDouble() * 6;
            int x = Mth.floor(bell.getX() + .5 + Math.cos(a) * d), z = Mth.floor(bell.getZ() + .5 + Math.sin(a) * d);
            Vec3 at = SylarSightings.stand(level, x, z, bell.getY() + 4, bell.getY() - 6);
            if (at != null) return at;
        }
        return Vec3.atBottomCenterOf(bell.above());
    }

    // ------------------------------------------------------------------
    // What he says (from SylarSightings, while his actor stands there)
    // ------------------------------------------------------------------

    /** His speech, a beat at a time. Returns true once he has said it all and folds away. */
    static boolean speak(SylarSightings.Sighting s) {
        Plan pl = s.ultimatum;
        ServerPlayer p = s.player;
        load(pl);
        if (s.age < pl.nextAt) return false;
        switch (pl.step) {
            case 0 -> {
                if (s.age < SAY_ARRIVE) return false;
                SylarVoice.sayNow(p, "story.heroesevolved.sylar.ultimatum.arrive." + p.getRandom().nextInt(3));
                next(pl, s, SAY_CLAIM);
            }
            case 1 -> {
                if (!pl.ready) return false;
                String where = EmergencyBand.coords(pl.bell);
                if (pl.claimsHostage) SylarVoice.sayNow(p, "story.heroesevolved.sylar.ultimatum.claim.hostage." + p.getRandom().nextInt(2), where, pl.hostageName);
                else SylarVoice.sayNow(p, "story.heroesevolved.sylar.ultimatum.claim.bomb." + p.getRandom().nextInt(2), where);
                // A telepath hears whether he means it.
                for (ServerPlayer o : hearers(pl))
                    if (ModAbilities.TELEPATHY_ID.equals(GiftedMobs.powerOf(o)))
                        o.sendSystemMessage(Component.translatable("story.heroesevolved.sylar.ultimatum.mind." + (pl.threat == Threat.LIE ? "lie" : "true"))
                                .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
                next(pl, s, SAY_TIME);
            }
            case 2 -> {
                SylarVoice.sayNow(p, "story.heroesevolved.sylar.ultimatum.time." + p.getRandom().nextInt(2), spoken(pl.ticks));
                next(pl, s, SAY_GO);
            }
            case 3 -> {
                SylarVoice.sayNow(p, "story.heroesevolved.sylar.ultimatum.go." + p.getRandom().nextInt(2));
                next(pl, s, SAY_FOLD);
            }
            default -> { return true; }
        }
        return false;
    }

    private static void next(Plan pl, SylarSightings.Sighting s, int after) { pl.step++; pl.nextAt = s.age + after; }

    /** Struck while he talks: he finishes his sentence quickly, and the clock starts all the same. */
    static void rush(SylarSightings.Sighting s) {
        Plan pl = s.ultimatum;
        if (pl.step <= 1 || pl.step >= 4) return;
        if (pl.step == 2) SylarVoice.sayNow(s.player, "story.heroesevolved.sylar.ultimatum.time." + s.player.getRandom().nextInt(2), spoken(pl.ticks));
        SylarVoice.sayNow(s.player, "story.heroesevolved.sylar.ultimatum.struck");
        pl.step = 4;
        pl.nextAt = s.age;
    }

    /** Whether he got as far as naming the place (struck before that, he says nothing more and nothing starts). */
    static boolean named(SylarSightings.Sighting s) { return s.ultimatum != null && s.ultimatum.step >= 2; }

    /** Dropped before he got to the point (cancelled, or caught before he named the place). */
    static void drop(Plan pl) {
        if (planned == pl) planned = null;
        if (run == null) VillageTickets.release(TICKET);
    }

    private static List<ServerPlayer> hearers(Plan pl) {
        List<ServerPlayer> out = new ArrayList<>();
        out.add(pl.player);
        for (UUID id : pl.with) if (pl.level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer o) out.add(o);
        return out;
    }

    /** "four minutes", "a minute and a half". */
    static Component spoken(int ticks) {
        int halves = Math.max(1, Math.round(ticks / 600F));
        int whole = halves / 2;
        boolean half = halves % 2 == 1;
        String key = whole == 0 ? "half" : whole == 1 ? half ? "one_half" : "one" : half ? "many_half" : "many";
        return Component.translatable("story.heroesevolved.sylar.ultimatum.minutes." + key, whole);
    }

    static String seconds(int ticks) {
        int s = (Math.max(0, ticks) + 19) / 20;
        return s / 60 + ":" + String.format("%02d", s % 60);
    }

    // ------------------------------------------------------------------
    // The clock
    // ------------------------------------------------------------------

    /** He has said it and folded away: the clock starts. */
    static void begin(Plan pl) {
        if (planned == pl) planned = null;
        if (!pl.ready || !pl.player.isAlive() && pl.player.isRemoved()) { drop(pl); return; }
        Run r = new Run(pl);
        run = r;
        SylarData data = SylarData.get(pl.level.getServer());
        data.stalk(pl.player.getUUID()).ultimatums++;
        data.changed();
        if (pl.threat != Threat.LIE && !EmergencyBand.troubled(pl.level, pl.bell))
            r.call = EmergencyBand.call(pl.level, pl.bell, EmergencyBand.Trouble.SYLAR, callWords(r), pl.ticks + 200);
        for (ServerPlayer o : hearers(pl)) PowerAnswers.teach(o, EmergencyBand.Trouble.SYLAR, r.taught);
        bar(r);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        Run r = run;
        if (r == null || r.plan.level.getServer() != event.getServer()) return;
        tick(r);
    }

    private static void tick(Run r) {
        Plan pl = r.plan;
        ServerLevel level = pl.level;
        long now = level.getGameTime();
        if (pl.player.hasDisconnected()) { finish(r, Outcome.CANCELLED); return; }
        if (pl.threat == Threat.LIE) {
            r.left--;
            boolean there = pl.player.level() == level && pl.player.position().subtract(Vec3.atCenterOf(pl.bell)).horizontalDistanceSqr() <= ARRIVED * ARRIVED;
            if (there || r.left <= 0) lie(r);
            else if (now % 10 == 0) bar(r);
            return;
        }
        Villager held = pl.threat == Threat.HOSTAGE ? hostageOf(r) : null;
        if (pl.threat == Threat.HOSTAGE && held == null) {
            // Gone some other way (killed, or carried off past where he can reach): he takes the loss as his.
            taken(r, null);
            return;
        }
        if (r.charge == null || r.charge.isRemoved()) {
            if (r.charge != null && r.charge.getRemovalReason() != null && r.charge.getRemovalReason().shouldDestroy()) {
                // Removed by an operator (/kill): stopped.
                saved(r, null, "stopped");
                return;
            }
            r.charge = null;
            Vec3 at = held != null ? neck(held) : pl.spot;
            if (!level.isPositionEntityTicking(BlockPos.containing(at))) { r.left--; if (r.left <= 0) late(r, held); return; }
            r.charge = place(level, at, held != null);
            if (r.charge == null) { finish(r, Outcome.CANCELLED); return; }
        }
        ClockworkCharge c = r.charge;
        if (held != null) pin(held, c);
        // What stops it for good.
        if (com.jayptucker.heroesevolved.dampener.Dampening.dampened(c) || held != null && com.jayptucker.heroesevolved.dampener.Dampening.dampened(held)) {
            saved(r, nearest(r), "dampened"); return;
        }
        if (c.isInWaterOrBubble() || com.jayptucker.heroesevolved.hydro.HydroService.soaked(c)
                || held != null && com.jayptucker.heroesevolved.hydro.HydroService.soaked(held)) {
            saved(r, nearest(r), "water"); return;
        }
        // What holds it still (a carried one keeps ticking: carrying it away is the point).
        boolean carried = com.jayptucker.heroesevolved.entity.EntityCarryService.isBeingCarried(c);
        boolean still = Mercy.held(c) && !carried || held != null && Mercy.held(held)
                && !com.jayptucker.heroesevolved.entity.EntityCarryService.isBeingCarried(held);
        float share = still ? 0 : com.jayptucker.heroesevolved.village.VillagerMeltdown.slowed(held != null ? held : c);
        r.pace += share;
        while (r.pace >= 1) { r.pace -= 1; r.left--; }
        if (now - r.lastTinker > PAUSE && r.undone > 0) r.undone--;
        c.fuse(r.left);
        c.undone(r.undone);
        sounds(r, c, share > 0);
        if (now % 10 == 0) {
            show(r, c, held);
            bar(r);
            if (r.call != null && EmergencyBand.live(r.call)) r.call.say(callWords(r));
        }
        if (r.left <= 0) late(r, held);
    }

    private static Villager hostageOf(Run r) {
        Entity e = r.plan.level.getEntity(r.plan.hostage);
        return e instanceof Villager v && v.isAlive() ? v : null;
    }

    private static Vec3 neck(LivingEntity v) { return v.position().add(0, v.getEyeHeight() - .32, 0); }

    private static ClockworkCharge place(ServerLevel level, Vec3 at, boolean collar) {
        ClockworkCharge c = ModEntities.CLOCKWORK_CHARGE.get().create(level);
        if (c == null) return null;
        c.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360, 0);
        c.collar(collar);
        run.charge = c;
        if (!level.addFreshEntity(c)) { run.charge = null; return null; }
        SetPiecePayload.send(level, Piece.SYLAR_ARRIVE, at, at.add(0, .6, 0), .5F, null);
        return c;
    }

    /** The hostage stands where he left them, the works round their neck. */
    private static void pin(Villager v, ClockworkCharge c) {
        Vec3 at = neck(v);
        c.setPos(at.x, at.y, at.z);
        c.setDeltaMovement(Vec3.ZERO);
        c.setYRot(v.yBodyRot);
        if (com.jayptucker.heroesevolved.entity.EntityCarryService.isBeingCarried(v)) return;
        v.getNavigation().stop();
        v.setDeltaMovement(0, Math.min(0, v.getDeltaMovement().y), 0);
        v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 9, false, false, false));
    }

    /** Glowing to anyone near enough to look for it. */
    private static void show(Run r, ClockworkCharge c, Villager held) {
        boolean near = false;
        for (ServerPlayer p : r.plan.level.players()) if (!p.isSpectator() && p.distanceTo(c) <= SHOW) { near = true; break; }
        LivingEntity body = held != null ? held : c;
        if (near) body.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false, false));
        // Anyone who comes into the village hears what they can do.
        for (ServerPlayer p : r.plan.level.players())
            if (!p.isSpectator() && p.position().subtract(Vec3.atCenterOf(r.plan.bell)).horizontalDistanceSqr() <= (double) Villages.RADIUS * Villages.RADIUS)
                PowerAnswers.teach(p, EmergencyBand.Trouble.SYLAR, r.taught);
    }

    /** His watch's tick: once a second, quicker in the last stretch; heard close, or far by a Sonic Resonance user. */
    private static void sounds(Run r, ClockworkCharge c, boolean ticking) {
        if (!ticking) return;
        int every = r.left <= 60 ? 5 : r.left <= LAST ? 10 : 20;
        if (r.left % every != 0) return;
        float pitch = r.left <= LAST ? 1.15F + .35F * (1 - r.left / (float) LAST) : 1.0F;
        var sound = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.SYLAR_WATCH.get());
        for (ServerPlayer p : r.plan.level.players()) {
            double d = p.distanceTo(c);
            boolean sonic = ModAbilities.SONIC_RESONANCE_ID.equals(GiftedMobs.powerOf(p));
            if (d > (sonic ? HEAR_SONIC : HEAR)) continue;
            p.connection.send(new ClientboundSoundPacket(sound, SoundSource.HOSTILE, c.getX(), c.getY() + .3, c.getZ(),
                    sonic ? (float) (HEAR_SONIC / 16) : 1.0F, pitch, r.plan.level.random.nextLong()));
        }
    }

    /** The countdown and where, for whoever he told and whoever is in the village. */
    private static void bar(Run r) {
        Plan pl = r.plan;
        String where = EmergencyBand.coords(pl.bell);
        Component name = pl.claimsHostage
                ? Component.translatable("story.heroesevolved.sylar.ultimatum.bar.hostage", pl.hostageName, where, seconds(r.left))
                : Component.translatable("story.heroesevolved.sylar.ultimatum.bar.bomb", where, seconds(r.left));
        if (r.undone > 0) name = name.copy().append(Component.translatable("story.heroesevolved.sylar.ultimatum.bar.undoing",
                Math.round(100F * r.undone / UNDO)));
        r.bar.setName(name);
        r.bar.setProgress(Mth.clamp(r.left / (float) pl.ticks, 0, 1));
        r.bar.setColor(r.left <= LAST * 3 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW);
        Set<ServerPlayer> see = new HashSet<>(hearers(pl));
        for (ServerPlayer p : pl.level.players())
            if (!p.isSpectator() && p.position().subtract(Vec3.atCenterOf(pl.bell)).horizontalDistanceSqr() <= (double) (Villages.RADIUS + 48) * (Villages.RADIUS + 48))
                see.add(p);
        for (ServerPlayer p : List.copyOf(r.bar.getPlayers())) if (!see.contains(p)) r.bar.removePlayer(p);
        for (ServerPlayer p : see) if (!p.hasDisconnected()) r.bar.addPlayer(p);
    }

    private static Component callWords(Run r) {
        Plan pl = r.plan;
        String time = seconds(r.left);
        return pl.threat == Threat.HOSTAGE
                ? Component.translatable("story.heroesevolved.sylar.ultimatum.call.hostage", pl.ourName != null ? pl.ourName : pl.hostageName, time)
                : Component.translatable("story.heroesevolved.sylar.ultimatum.call.bomb", time);
    }

    // ------------------------------------------------------------------
    // Working at it, and blows
    // ------------------------------------------------------------------

    /** A use at the clockwork (or at the hostage wearing it): a little more of it undone. */
    static void tinker(ServerPlayer p) {
        Run r = run;
        if (r == null || r.charge == null || r.ended || p.distanceTo(r.charge) > WORK + 1) return;
        long now = r.plan.level.getGameTime();
        if (now == r.lastTinker) return;
        r.lastTinker = now;
        r.worker = p;
        r.undone += TINKER;
        r.charge.undone(r.undone);
        r.plan.level.playSound(null, r.charge.blockPosition(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, .5F, 1.6F + p.getRandom().nextFloat() * .3F);
        if (r.undone >= UNDO) saved(r, p, "undone");
    }

    /** Using the hostage works at their collar (and never opens their trades). */
    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        Run r = run;
        if (r == null || r.plan.hostage == null || r.plan.threat != Threat.HOSTAGE || !event.getTarget().getUUID().equals(r.plan.hostage)) return;
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isShiftKeyDown()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() == InteractionHand.MAIN_HAND) tinker(p);
    }

    /** A blow at the clockwork: fire or a blast sets it off; a shock stops it; anything else jolts its hand forward. */
    static void struck(ClockworkCharge c, DamageSource source) {
        Run r = run;
        if (r == null || r.charge != c || r.ended) return;
        ServerPlayer by = source.getEntity() instanceof ServerPlayer p ? p : null;
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION)) {
            for (ServerPlayer p : near(r)) p.sendSystemMessage(Component.translatable("story.heroesevolved.sylar.ultimatum.fire").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            r.left = 0;
            return;
        }
        if (source.is(DamageTypeTags.IS_LIGHTNING) || by != null && ModAbilities.ELECTROKINESIS_ID.equals(GiftedMobs.powerOf(by))) {
            saved(r, by, "shock");
            return;
        }
        // The ground, a wall, a cactus: nobody's blow, and nothing to the works.
        if (source.getEntity() == null && source.getDirectEntity() == null) return;
        r.left = Math.max(1, r.left - JOLT);
        c.fuse(r.left);
        r.plan.level.playSound(null, c.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, .6F, 1.4F);
        if (by != null && !r.jolted) {
            r.jolted = true;
            by.sendSystemMessage(Component.translatable("story.heroesevolved.sylar.ultimatum.jolt").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    // ------------------------------------------------------------------
    // How it ends
    // ------------------------------------------------------------------

    /** Stopped for good ({@code how}: undone, dampened, water, shock, stopped). */
    private static void saved(Run r, ServerPlayer hero, String how) {
        Plan pl = r.plan;
        if (r.charge != null && !r.charge.isRemoved()) { r.charge.stopped(true); r.charge.fuse(r.left); }
        Villager held = pl.threat == Threat.HOSTAGE ? hostageOf(r) : null;
        if (held != null) {
            held.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            com.jayptucker.heroesevolved.village.Shouts.say(pl.level, held, Component.translatable("story.heroesevolved.sylar.ultimatum.thanks").getString(), 60);
        }
        Component who = hero != null ? hero.getDisplayName() : Component.translatable("story.heroesevolved.sylar.ultimatum.someone");
        Component line = pl.threat == Threat.HOSTAGE
                ? Component.translatable("story.heroesevolved.sylar.ultimatum.freed", pl.hostageName, who, seconds(r.left))
                : Component.translatable("story.heroesevolved.sylar.ultimatum.saved." + how, who, seconds(r.left));
        for (ServerPlayer p : told(r)) p.sendSystemMessage(line.copy().withStyle(ChatFormatting.GREEN));
        record(r, VillageMemory.Outcome.SAVED, hero, alive(r), pl.village.size());
        SylarData data = SylarData.get(pl.level.getServer());
        data.stalk(pl.player.getUUID()).saved++;
        data.changed();
        whisper(pl.player, "saved." + pl.player.getRandom().nextInt(3));
        finish(r, Outcome.SPOTTED);
    }

    /** The clock ran out: it goes off (in the village, or clear of it), or he takes them. */
    private static void late(Run r, Villager held) {
        if (r.plan.threat == Threat.HOSTAGE) taken(r, held);
        else blast(r);
    }

    private static void blast(Run r) {
        Plan pl = r.plan;
        ServerLevel level = pl.level;
        ClockworkCharge c = r.charge;
        Vec3 at = c != null ? c.position().add(0, .3, 0) : pl.spot;
        boolean clear = at.subtract(Vec3.atCenterOf(pl.bell)).horizontalDistanceSqr() > CLEAR * CLEAR;
        SetPiecePayload.send(level, Piece.SYLAR_IMPACT, at, at.add(0, 1, 0), (float) REACH, null);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4.0F, .9F);
        Rebuild.Site site = clear ? null : Rebuild.note(level, pl.bell, BlockPos.containing(at), BREAK + 1);
        breakBlocks(level, BlockPos.containing(at), c, pl.bell);
        harm(level, at, c);
        int alive = alive(r), all = pl.village.size();
        VillageMemory.Outcome outcome = clear ? VillageMemory.Outcome.SAVED
                : all > 0 && alive == 0 ? VillageMemory.Outcome.FALLEN : VillageMemory.Outcome.HIT;
        ServerPlayer hero = clear && c != null ? carrierOf(c) : null;
        record(r, outcome, hero, alive, all);
        if (site != null) {
            if (outcome == VillageMemory.Outcome.FALLEN) Rebuild.drop(level, site);
            else Rebuild.begin(level, site);
        }
        Component place = place(pl);
        for (ServerPlayer p : told(r)) p.sendSystemMessage(Component.translatable("story.heroesevolved.sylar.ultimatum." + (clear ? "clear" : "blast"), place)
                .withStyle(clear ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        if (clear) {
            SylarData data = SylarData.get(level.getServer());
            data.stalk(pl.player.getUUID()).saved++;
            data.changed();
        }
        whisper(pl.player, (clear ? "clear." : "blast.") + pl.player.getRandom().nextInt(2));
        if (c != null) c.discard();
        r.charge = null;
        finish(r, clear ? Outcome.SPOTTED : Outcome.STUDIED);
    }

    /** Who is carrying it, if a player is. */
    private static ServerPlayer carrierOf(ClockworkCharge c) {
        Entity e = com.jayptucker.heroesevolved.entity.EntityCarryService.carrierOf(c);
        return e instanceof ServerPlayer p ? p : null;
    }

    /**
     * The village round it, broken: a ball {@link #BREAK} wide, only where mobGriefing (and any mod's veto) allows, never
     * a block a player placed, never the bell, never anything holding things (a chest), never what can't be broken.
     */
    private static void breakBlocks(ServerLevel level, BlockPos center, ClockworkCharge c, BlockPos bell) {
        if (c == null ? !level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING) : !EventHooks.canEntityGrief(level, c)) return;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-BREAK, -BREAK, -BREAK), center.offset(BREAK, BREAK, BREAK))) {
            if (p.distSqr(center) > (BREAK + .5) * (BREAK + .5) || !level.hasChunkAt(p) || p.equals(bell)) continue;
            BlockState s = level.getBlockState(p);
            if (s.isAir() || s.getDestroySpeed(level, p) < 0 || s.getBlock() instanceof BellBlock || s.hasBlockEntity()
                    || !s.getFluidState().isEmpty() || PlayerBuilt.is(level, p)) continue;
            // The outer shell holds a little: a ragged crater, not a ball.
            if (p.distSqr(center) > (BREAK - .5) * (BREAK - .5) && level.random.nextFloat() < .4F) continue;
            level.destroyBlock(p, false, c);
        }
    }

    /** Everyone near it is hurt by the blast, less further out; a shield-maker's shield covers whom it covers. */
    private static void harm(ServerLevel level, Vec3 at, ClockworkCharge c) {
        DamageSource source = level.damageSources().explosion(c, c);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(REACH), e -> e != c && e.isAlive())) {
            if (e instanceof ServerPlayer p && (p.isSpectator() || p.isCreative())) continue;
            double d = e.position().add(0, e.getBbHeight() / 2, 0).distanceTo(at);
            if (d > REACH) continue;
            float hurt = com.jayptucker.heroesevolved.radiation.NuclearShields.cover(e, at, HARM * (float) (1 - d / REACH), REACH);
            if (hurt > 0) e.hurt(source, hurt);
            Vec3 push = e.position().subtract(at).normalize().scale(.6 * (1 - d / REACH));
            e.push(push.x, .3 * (1 - d / REACH), push.z);
            e.hurtMarked = true;
        }
    }

    /** Time ran out on the hostage: he takes them (a fold, and they are gone). */
    private static void taken(Run r, Villager held) {
        Plan pl = r.plan;
        ServerLevel level = pl.level;
        if (held != null) {
            SetPiecePayload.send(level, Piece.SYLAR_ARRIVE, held.position(), held.getEyePosition(), 1, null);
            level.playSound(null, held.blockPosition(), ModSounds.SYLAR_WATCH.get(), SoundSource.HOSTILE, 1.0F, .6F);
            held.discard();
        }
        int all = pl.village.size(), alive = alive(r);
        record(r, all > 0 && alive == 0 ? VillageMemory.Outcome.FALLEN : VillageMemory.Outcome.HIT, null, alive, all);
        for (ServerPlayer p : told(r))
            p.sendSystemMessage(Component.translatable("story.heroesevolved.sylar.ultimatum.taken", pl.hostageName, place(pl)).withStyle(ChatFormatting.GOLD));
        whisper(pl.player, "taken." + pl.player.getRandom().nextInt(2));
        if (r.charge != null) r.charge.discard();
        r.charge = null;
        finish(r, Outcome.STUDIED);
    }

    /** Nothing was there: you find out when you get there (or when the clock runs out), and a name came off his list. */
    private static void lie(Run r) {
        Plan pl = r.plan;
        for (ServerPlayer p : told(r))
            p.sendSystemMessage(Component.translatable("story.heroesevolved.sylar.ultimatum.lie", place(pl)).withStyle(ChatFormatting.GRAY));
        SylarData data = SylarData.get(pl.level.getServer());
        boolean crossing = !data.giftsBack() && data.list().stream().anyMatch(e -> !e.crossed);
        if (crossing) data.owed(data.owed() + 1);
        whisper(pl.player, "lie." + pl.player.getRandom().nextInt(2));
        if (crossing) SylarVoice.narrate(pl.player, "story.heroesevolved.sylar.ultimatum.lie.name");
        finish(r, Outcome.STUDIED);
    }

    private static void record(Run r, VillageMemory.Outcome outcome, ServerPlayer hero, int alive, int all) {
        Plan pl = r.plan;
        String what = pl.threat == Threat.HOSTAGE ? "Sylar's hostage" : "Sylar's clockwork";
        VillageMemory.record(pl.level, pl.bell, what, outcome, hero, present(r), alive, all);
    }

    private static int alive(Run r) {
        int n = 0;
        for (UUID id : r.plan.village) if (r.plan.level.getEntity(id) instanceof Villager v && v.isAlive()) n++;
        return n;
    }

    private static Component place(Plan pl) {
        String named = VillageMemory.name(pl.level, pl.bell);
        return named != null ? Component.literal(named) : Component.literal(EmergencyBand.coords(pl.bell));
    }

    /** Players in the village now. */
    private static List<ServerPlayer> present(Run r) {
        List<ServerPlayer> out = new ArrayList<>();
        double reach = Villages.RADIUS + 32;
        for (ServerPlayer p : r.plan.level.players())
            if (!p.isSpectator() && p.position().subtract(Vec3.atCenterOf(r.plan.bell)).horizontalDistanceSqr() <= reach * reach) out.add(p);
        return out;
    }

    /** Players near the clockwork. */
    private static List<ServerPlayer> near(Run r) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : r.plan.level.players()) if (r.charge != null && p.distanceTo(r.charge) <= HEAR) out.add(p);
        return out;
    }

    private static ServerPlayer nearest(Run r) {
        ServerPlayer best = null;
        for (ServerPlayer p : r.plan.level.players())
            if (!p.isSpectator() && r.charge != null && p.distanceTo(r.charge) <= SHOW && (best == null || p.distanceTo(r.charge) < best.distanceTo(r.charge))) best = p;
        return best;
    }

    /** Who hears how it ended: whoever he told, and whoever is in the village. */
    private static List<ServerPlayer> told(Run r) {
        Set<ServerPlayer> out = new HashSet<>(hearers(r.plan));
        out.addAll(present(r));
        out.removeIf(ServerPlayer::hasDisconnected);
        return List.copyOf(out);
    }

    /** A line of his from wherever he is: a whisper in chat. */
    static void whisper(ServerPlayer p, String key) {
        if (p.hasDisconnected()) return;
        p.sendSystemMessage(Component.translatable("commands.message.display.incoming", Component.literal("Sylar"),
                Component.translatable("story.heroesevolved.sylar.ultimatum.whisper." + key)).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    private static void finish(Run r, Outcome outcome) {
        if (r.ended) return;
        r.ended = true;
        if (run == r) run = null;
        r.bar.removeAllPlayers();
        if (r.call != null) EmergencyBand.end(r.call);
        VillageTickets.release(TICKET);
        Villager held = r.plan.hostage != null ? hostageOf(r) : null;
        if (held != null) held.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if (r.charge != null && !r.charge.isRemoved()) {
            SetPiecePayload.send(r.plan.level, Piece.SYLAR_ARRIVE, r.charge.position(), r.charge.position().add(0, .6, 0), .5F, null);
            r.charge.discard();
        }
        r.charge = null;
        if (!r.plan.player.hasDisconnected() || outcome != Outcome.CANCELLED)
            SylarStalk.finished(r.plan.player, SylarStalk.Kind.ULTIMATUM, outcome, null);
    }

    /** Ended from outside (switched off, an operator, a test): nothing happens to the village, and nothing counts. */
    public static void cancel(MinecraftServer server) {
        if (planned != null && planned.level.getServer() == server) drop(planned);
        if (run != null && run.plan.level.getServer() == server) finish(run, Outcome.CANCELLED);
        planned = null;
        VillageTickets.release(TICKET);
    }

    /** Runs the clock out now (operators and tests): the bomb goes off, the hostage is taken, the lie is found out. */
    public static boolean expire() { return windTo(1); }

    /** Winds the clock on to {@code ticks} left (never back); false if none is running. For operators and previews. */
    public static boolean windTo(int ticks) {
        Run r = run;
        if (r == null) return false;
        r.left = Math.max(1, Math.min(r.left, ticks));
        return true;
    }

    /** Stops it now as if undone by {@code p} (operators and tests). */
    public static boolean defuse(ServerPlayer p) {
        Run r = run;
        if (r == null || r.plan.threat == Threat.LIE) return false;
        saved(r, p, "undone");
        return true;
    }

    /**
     * For tests: the clock started at once for {@code p}, at a village whose bell is {@code bell} and whose people are
     * {@code village} (the hostage among them, for {@link Threat#HOSTAGE}), the clockwork set at {@code spot}.
     */
    static boolean startAt(ServerPlayer p, Threat threat, BlockPos bell, Vec3 spot, Villager hostage, List<Villager> village, int ticks) {
        if (running()) return false;
        Plan pl = new Plan(p, threat, bell);
        pl.bell = bell;
        pl.spot = spot;
        pl.ticks = ticks;
        pl.ready = true;
        pl.claimsHostage = threat == Threat.HOSTAGE;
        if (hostage != null) { pl.hostage = hostage.getUUID(); pl.hostageName = name(hostage); pl.ourName = ours(hostage); }
        for (Villager v : village) pl.village.add(v.getUUID());
        VillageTickets.hold(pl.level, bell, TICKET);
        begin(pl);
        return run != null;
    }

    /** For tests: everything stopped and forgotten, with nothing reported. */
    static void reset() {
        Run r = run;
        run = null;
        planned = null;
        forced = null;
        forcedSite = null;
        VillageTickets.release(TICKET);
        if (r == null) return;
        r.ended = true;
        r.bar.removeAllPlayers();
        if (r.call != null) EmergencyBand.end(r.call);
        if (r.charge != null && !r.charge.isRemoved()) r.charge.discard();
        if (r.plan.hostage != null && r.plan.level.getEntity(r.plan.hostage) instanceof Villager v) v.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    /**
     * The one he told has died and come back (or come home from the End): a new ServerPlayer on the same connection. The
     * clock follows the new body. The old one leaves the bar first, or the bar would go on updating it after the new
     * body's removal (on the same connection) and the client, updating a bar it no longer has, disconnects.
     */
    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (planned != null && planned.player != p && planned.player.getUUID().equals(p.getUUID())) planned.player = p;
        Run r = run;
        if (r == null || r.ended || r.plan.player == p || !r.plan.player.getUUID().equals(p.getUUID())) return;
        r.bar.removePlayer(r.plan.player);
        r.plan.player = p;
        bar(r);
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        if (run != null) { run.bar.removeAllPlayers(); run.ended = true; }
        run = null;
        planned = null;
        forced = null;
    }

    /** For tests: whether {@code id} names a power that hears his lies. */
    static boolean hearsLies(ResourceLocation id) { return ModAbilities.TELEPATHY_ID.equals(id); }
}
