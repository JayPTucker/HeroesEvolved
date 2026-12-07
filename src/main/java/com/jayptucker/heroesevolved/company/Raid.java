package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity.Kit;

import java.util.ArrayList;
import java.util.List;

/**
 * The Company comes for someone it hunts: at night, at home. Thirty seconds of warning (a radio in the dark); for the last
 * fifteen, two drones sweep the ground round the house with searchlights ({@link CompanyDrone}). Then it comes in
 * {@link CompanyGeometry#RAID_WAVES} waves, each from a new side {@link #DISTANCE} blocks out, with a quiet of
 * {@link CompanyGeometry#RAID_LULL} between them and a raid bar for everyone at home ({@link #WAVES}): riflemen first;
 * then a Nullifier gunner and a field tech who sets down Dampener pylons ({@link FieldTech}); then a breacher who flushes
 * out whoever hides ({@link Breacher}); last the Suppressor, whose quiet goes with him, and whatever is left. One more
 * rifleman a wave for each other player there. They fight as a squad ({@link Squad}, {@link RaidTactics}): from cover,
 * half moving while the rest keep shooting, one going round the side. Anyone a searchlight holds is marked: they glow,
 * every agent turns on them, and if it was before the agents came, they come at once. It ends when the last wave is down,
 * the subject goes down, the sun comes up, or the subject leaves; whatever pylons stand go with it.
 */
public final class Raid extends CompanyOps.Op {
    public enum Stage { WARNING, COMING, WITHDRAWING, BEATEN }
    public static final int WARN_TICKS = 600, WITHDRAW_TICKS = 200, GUARDS = 3, MOST_EXTRA = 2;
    /** Who comes in each wave (the last also brings the Suppressor, and anyone the Company took). */
    static final CompanyAgentEntity.Kit[][] WAVES = {
            {Kit.RIFLEMAN, Kit.RIFLEMAN, Kit.RIFLEMAN},
            {Kit.RIFLEMAN, Kit.RIFLEMAN, Kit.NULLIFIER, Kit.FIELD_TECH},
            {Kit.RIFLEMAN, Kit.RIFLEMAN, Kit.NULLIFIER, Kit.NULLIFIER, Kit.BREACHER},
            {Kit.FIELD_TECH, Kit.RIFLEMAN, Kit.RIFLEMAN, Kit.NULLIFIER, Kit.BREACHER},
    };
    /** The chance a rifle or MP5 drops from an agent a player puts down (most are wrecked or held on to). */
    public static final float GUN_DROP = .1F;
    /** They come from this far; they stop anyone this near home; the subject this far from home calls it off. */
    public static final double DISTANCE = 36, REACH = 48, GONE = 160;

    final BlockPos home;
    Stage stage = Stage.WARNING;
    int stageAge;
    Vec3 from, lastSuppressor;
    CompanyAgentEntity suppressor;
    final List<CompanyAgentEntity> guards = new ArrayList<>();
    /** The wave on (0 before the first), the quiet left before the next, and this wave's people at their full health. */
    int wave, lull;
    private float waveHealth;
    private final List<CompanyAgentEntity> waveMen = new ArrayList<>();
    final Squad squad = new Squad();
    private double side;
    private final net.minecraft.server.level.ServerBossEvent bar = new net.minecraft.server.level.ServerBossEvent(
            net.minecraft.network.chat.Component.literal("Company Raid"), net.minecraft.world.BossEvent.BossBarColor.WHITE,
            net.minecraft.world.BossEvent.BossBarOverlay.PROGRESS);
    /** A raid that started in the dark ends when the light comes (dawn, or the sun back after totality); one started by day (admin, tests) doesn't. */
    final boolean byNight;
    /** It came at totality, not at night. */
    final boolean byEclipse;
    boolean dronesUp;
    /** How long each player has stood in a searchlight. */
    final java.util.Map<ServerPlayer, Integer> lit = new java.util.HashMap<>();
    /** Who a searchlight has marked. */
    final java.util.Set<ServerPlayer> marked = new java.util.HashSet<>();

    private Raid(ServerLevel level, ServerPlayer subject, BlockPos home, Vec3 from) {
        super(level, subject);
        this.home = home.immutable();
        this.from = from;
        this.byNight = CompanyOps.dark(level);
        this.byEclipse = byNight && !CompanyOps.night(level);
    }

    @Override public CompanyOps.Kind kind() { return CompanyOps.Kind.RAID; }
    public Stage stage() { return stage; }
    public CompanyAgentEntity suppressor() { return suppressor; }
    public List<CompanyAgentEntity> guards() { return List.copyOf(guards); }
    public int wave() { return wave; }
    public int lull() { return lull; }
    public Squad squad() { return squad; }
    public net.minecraft.server.level.ServerBossEvent bar() { return bar; }

    /** For the admin row: where it stands. */
    public String describe() {
        if (stage == Stage.WARNING) return "warning, agents in " + Math.max(0, (WARN_TICKS - stageAge) / 20) + " s";
        if (stage != Stage.COMING) return stage.name().toLowerCase(java.util.Locale.ROOT);
        return lull > 0 ? "wave " + (wave + 1) + " of " + WAVES.length + " in " + (lull + 19) / 20 + " s"
                : "wave " + wave + " of " + WAVES.length + ", " + standing().size() + " standing, " + RaidPylons.of(this).size() + " pylon(s)";
    }
    public BlockPos home() { return home; }
    public boolean marked(ServerPlayer p) { return marked.contains(p); }

    /** A raid on {@code subject} at {@code home}, coming from {@code from} (null: {@link #DISTANCE} out, wherever there's ground). */
    public static Raid start(ServerLevel level, ServerPlayer subject, BlockPos home, Vec3 from) {
        if (CompanyOps.current(subject) != null || !CompanyOps.prepare(level, home, subject)) return null;
        Raid op = new Raid(level, subject, home, from);
        op.keep(home, "home");
        CompanyOps.add(op);
        op.tell(Vec3.atCenterOf(home), 64, "Out in the dark, a radio crackles. A calm voice: \"All teams, the house is lit. Suppressor goes in first.\"");
        level.playSound(null, home, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.HOSTILE, 0.6F, 0.5F);
        return op;
    }

    private void to(Stage next) {
        stage = next;
        stageAge = 0;
        if (next != Stage.COMING) bar.removeAllPlayers();
    }

    /** A raid under way within {@code r} of {@code at}, or null. */
    public static Raid near(ServerLevel level, BlockPos at, double r) {
        for (CompanyOps.Op op : CompanyOps.all())
            if (op instanceof Raid raid && !raid.over() && raid.level == level && raid.home.distSqr(at) <= r * r) return raid;
        return null;
    }

    /** The raid whose reach {@code p} is in (near the home it came for, in survival), or null: they are in it too. */
    public static Raid around(ServerPlayer p) {
        for (CompanyOps.Op op : CompanyOps.all())
            if (op instanceof Raid raid && !raid.over() && raid.level == p.level() && raid.watched(p)) return raid;
        return null;
    }

    /** Tells everyone within {@link #GONE} of home whether they are in it (the ring's word and the raid's music follow). */
    private void tellAround() {
        Vec3 h = Vec3.atCenterOf(home);
        for (ServerPlayer p : List.copyOf(level.players()))
            if (p.distanceToSqr(h) <= GONE * GONE) CompanyAttention.sync(p);
    }

    @Override void finish(long rest) {
        super.finish(rest);
        RaidPylons.clear(this);
        bar.removeAllPlayers();
        tellAround();
    }

    /**
     * Its subject's attention is left at {@code value}; with {@code everyone}, so is that of anyone else at home who fought
     * it (a shared base's raid counts for all who were there), never raised.
     */
    private void settle(float value, boolean everyone) {
        CompanyAttention.set(subject, value);
        if (!everyone) return;
        for (ServerPlayer p : level.players())
            if (p != subject && !p.isSpectator() && !p.isCreative() && p.distanceToSqr(Vec3.atCenterOf(home)) <= REACH * REACH
                    && CompanyAttention.of(p) > value) CompanyAttention.set(p, value);
    }

    /** Skips the warning (tests, previews). */
    public void now() { if (stage == Stage.WARNING) stageAge = WARN_TICKS; }

    /** The next wave to come is the last one (tests, previews): before it arrives, or the one on now sent home for it. */
    public void lastWave() {
        if (stage == Stage.WARNING) { wave = WAVES.length - 1; return; }
        if (stage != Stage.COMING || wave >= WAVES.length) return;
        for (CompanyAgentEntity a : standing()) CompanyOps.leave(a);
        wave = WAVES.length - 1;
        lull = 0;
        spawnWave(WAVES.length);
    }

    /**
     * The next wave now (admin): the quiet cut short, or the men of this one sent home and the next brought in. Returns
     * what happened.
     */
    public String nextWave() {
        if (stage == Stage.WARNING) { now(); return "The first wave comes now."; }
        if (stage != Stage.COMING) return "The raid is already " + stage.name().toLowerCase(java.util.Locale.ROOT) + ".";
        if (lull > 0) { lull = 1; return "Wave " + (wave + 1) + " comes now."; }
        if (wave >= WAVES.length) return "This is the last wave; cancel calls it off.";
        for (CompanyAgentEntity a : standing()) CompanyOps.leave(a);
        spawnWave(wave + 1);
        return "Sent wave " + (wave - 1) + " home; wave " + wave + " comes now.";
    }

    @Override void tick() {
        stageAge++;
        if (!dronesUp && (stage == Stage.WARNING && stageAge >= WARN_TICKS - CompanyGeometry.RAID_EARLY || stage == Stage.COMING)) launchDrones();
        if ((stage == Stage.WARNING || stage == Stage.COMING) && age % 2 == 0) searchlights();
        if (over) return;
        if (age % 20 == 1) tellAround();
        if (stage == Stage.COMING) showBar();
        switch (stage) {
            case WARNING -> { if (stageAge >= WARN_TICKS) arrive(); }
            case COMING -> coming();
            case WITHDRAWING -> {
                for (CompanyAgentEntity a : standing()) {
                    a.setTarget(null);
                    a.walkTo(from, 1.0);
                }
                if (stageAge >= WITHDRAW_TICKS) {
                    for (CompanyAgentEntity a : agents) CompanyOps.leave(a);
                    finish(CompanyOps.AFTER_OP);
                }
            }
            case BEATEN -> { }
        }
    }

    private void arrive() {
        Vec3 h = Vec3.atBottomCenterOf(home);
        if (from == null) {
            double a0 = level.random.nextDouble() * Math.PI * 2;
            for (int i = 0; i < 8 && from == null; i++) {
                Vec3 at = CompanyOps.out(level, h, a0 + i * Math.PI / 4, DISTANCE);
                if (level.hasChunkAt(BlockPos.containing(at))) from = at;
            }
            if (from == null) from = CompanyOps.out(level, h, a0, 16);
        }
        side = Math.atan2(from.z - h.z, from.x - h.x);
        to(Stage.COMING);
        if (!spawnWave(wave + 1)) callOff();
    }

    /**
     * Where wave {@code n} comes from: a quarter turn round the house from the last, as far out as the first came (a test's
     * or preview's raid, started with its own way in, keeps all its waves that close), if that ground is loaded.
     */
    private Vec3 sideFor(int n) {
        if (n <= 1) return from;
        Vec3 h = Vec3.atBottomCenterOf(home);
        double out = Math.max(4, Math.min(DISTANCE, Math.sqrt(from.subtract(h).multiply(1, 0, 1).lengthSqr())));
        for (int i = 0; i < 4; i++) {
            Vec3 at = CompanyOps.out(level, h, side + (n - 1 + i) * Math.PI / 2, out);
            if (level.hasChunkAt(BlockPos.containing(at))) return at;
        }
        return from;
    }

    /** Wave {@code n} comes out of the dark. False if nobody could be put in the world. */
    private boolean spawnWave(int n) {
        wave = n;
        lull = 0;
        guards.clear();
        waveMen.clear();
        Vec3 h = Vec3.atBottomCenterOf(home), at0 = sideFor(n);
        int extra = 0;
        for (ServerPlayer p : level.players())
            if (p != subject && !p.isCreative() && !p.isSpectator() && p.distanceToSqr(h) <= REACH * REACH) extra++;
        List<Kit> kits = new ArrayList<>(List.of(WAVES[n - 1]));
        for (int i = 0; i < Math.min(MOST_EXTRA, extra); i++) kits.add(Kit.RIFLEMAN);
        boolean last = n >= WAVES.length;
        // Helixite the Company dug out of a crater (Salvage) makes the last wave one agent stronger.
        if (last && CompanyAttention.spendHelixite(level.getServer())) {
            kits.add(Kit.NULLIFIER);
            tell(Vec3.atCenterOf(home), 64, "One more of them than you'd expect, his gun glowing faintly blue: the Company has put a crater's Helixite to use.");
        }
        Vec3 toward = h.subtract(at0).multiply(1, 0, 1).normalize(), side = new Vec3(-toward.z, 0, toward.x);
        if (last) {
            // The Suppressor a step ahead of the line.
            Vec3 point = CompanyOps.ground(level, at0.x + toward.x * 2, at0.z + toward.z * 2, at0.y);
            suppressor = spawn(CompanyAgentEntity.Role.SUPPRESSOR, point, CompanyOps.yaw(point, h));
            if (suppressor != null) {
                lastSuppressor = suppressor.position();
                waveMen.add(suppressor);
            }
        }
        for (int i = 0; i < kits.size(); i++) {
            double across = (i - (kits.size() - 1) / 2.0) * 3;
            Vec3 at = CompanyOps.ground(level, at0.x + side.x * across, at0.z + side.z * across, at0.y);
            Kit kit = kits.get(i);
            CompanyAgentEntity g = spawn(CompanyAgentEntity.Role.GUARD, at, CompanyOps.yaw(at, h), a -> a.kit(kit));
            if (g == null) continue;
            guards.add(g);
            waveMen.add(g);
            squad.join(g);
        }
        if (waveMen.isEmpty()) return false;
        waveHealth = 0;
        for (CompanyAgentEntity a : waveMen) waveHealth += a.getMaxHealth();
        // Someone the Company took, brought along as one of its own (Taken): a step behind the last line.
        if (last) {
            Taken.Person taken = Taken.next(level);
            if (taken != null) {
                Vec3 behind = CompanyOps.ground(level, at0.x - toward.x * 3, at0.z - toward.z * 3, at0.y);
                if (Taken.bring(level, this, taken, behind, subject) != null)
                    tell(h, 96, "Walking behind them is someone the Company took: " + taken.first() + ", from " + taken.village()
                            + ". Their gift is awake, and their eyes are empty.");
            }
        }
        tell(h, 96, switch (n) {
            case 1 -> "Out of the dark, three men in suits with rifles, spreading out as they come.";
            case 2 -> "A radio: \"Second team, go. Tech, get a pylon up.\" More of them, from another side.";
            case 3 -> "A radio: \"Breach team moving. Flush them out.\" They come from another side.";
            default -> "A radio, calm as ever: \"All teams. Suppressor's going in.\" The last of them, and the man in grey.";
        });
        level.playSound(null, BlockPos.containing(at0), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.HOSTILE, 1, .5F);
        return true;
    }

    /** The raid bar: this wave's people left, or the next wave coming as the quiet runs out; for everyone it's about. */
    private void showBar() {
        if (age % 5 == 0)
            for (ServerPlayer p : List.copyOf(level.players())) {
                if (watched(p)) bar.addPlayer(p);
                else bar.removePlayer(p);
            }
        String name = "Company Raid \u00b7 Wave " + (lull > 0 ? wave + 1 : wave) + " of " + WAVES.length + (lull > 0 ? " coming" : "");
        // Sent only when it changes (setName sends every time; setProgress only if it moved).
        if (!bar.getName().getString().equals(name)) bar.setName(net.minecraft.network.chat.Component.literal(name));
        if (lull > 0) {
            bar.setProgress(1 - lull / (float) CompanyGeometry.RAID_LULL);
            return;
        }
        float left = 0;
        for (CompanyAgentEntity a : waveMen) if (!CompanyOps.downed(a)) left += a.getHealth();
        bar.setProgress(waveHealth <= 0 ? 0 : Math.clamp(left / waveHealth, 0, 1));
    }

    private void coming() {
        if (suppressor != null && !CompanyOps.downed(suppressor)) lastSuppressor = suppressor.position();
        List<CompanyAgentEntity> standing = standing();
        if (standing.isEmpty() && lull == 0) {
            if (wave >= WAVES.length) { beaten(); return; }
            lull = CompanyGeometry.RAID_LULL;
            tell(Vec3.atCenterOf(home), 96, "The last of that team goes down. Out in the dark, a radio: \"Team down. Send the next.\"");
        }
        if (subject.isDeadOrDying()) {
            withdraw(CompanyAttention.RAID_WON, false, "They check you're down, then pull back into the dark.");
            return;
        }
        if (byNight && !CompanyOps.dark(level)) {
            withdraw(CompanyAttention.RAID_DAWN, true, byEclipse
                    ? "The sun comes back round the moon. The agents pull back from the light and are gone."
                    : "Dawn comes up grey. The agents pull back into the trees and are gone.");
            return;
        }
        if (subject.level() != level || subject.distanceToSqr(Vec3.atCenterOf(home)) > GONE * GONE) {
            withdraw(-1, false, "Out in the dark, someone says \"Not tonight.\" The agents fade back the way they came.");
            return;
        }
        if (lull > 0) {
            if (--lull == 0 && !spawnWave(wave + 1)) callOff();
            return;
        }
        // The squad keeps count of how long whoever they're after has been out of sight (a breacher's cue).
        net.minecraft.world.entity.LivingEntity after = null;
        for (CompanyAgentEntity a : standing) if (a.getTarget() != null) { after = a.getTarget(); break; }
        squad.watch(after);
        if (stageAge % 10 != 0) return;
        Vec3 h = Vec3.atBottomCenterOf(home);
        // Whoever a searchlight marked is who they are after.
        ServerPlayer markedOne = null;
        for (ServerPlayer m : marked) if (watched(m) && m.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING)) { markedOne = m; break; }
        for (CompanyAgentEntity a : standing) {
            if (a.getTarget() == null && markedOne != null) a.setTarget(markedOne);
            if (a.getTarget() != null) continue;
            // The Suppressor makes for the subject; the rest for the house, then for whoever is in it.
            Vec3 to = a == suppressor || a.distanceToSqr(h) < 64 ? subject.position() : h;
            a.walkTo(to, 1.0);
        }
    }

    // ------------------------------------------------------------------
    // Searchlights
    // ------------------------------------------------------------------

    /** Two drones lift over the trees on the side they will come from and sweep the ground round the house. */
    private void launchDrones() {
        dronesUp = true;
        Vec3 h = Vec3.atBottomCenterOf(home);
        double a0 = from != null ? Math.atan2(from.z - h.z, from.x - h.x) : level.random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 2; i++) {
            Vec3 at = CompanyOps.out(level, h, a0 + (i == 0 ? -.5 : .5), DISTANCE * .8);
            CompanyDrone d = launch(at);
            if (d != null) d.sweep(h, CompanyGeometry.RAID_SWEEP, CompanyGeometry.RAID_HEIGHT);
        }
        if (!drones().isEmpty())
            tell(h, 96, "Two lights lift over the trees and start to sweep the ground round the house.");
    }

    /**
     * Who the searchlights find: held in one for {@link CompanyGeometry#MARK_TICKS}, a player is marked. A light that
     * loses whoever it had for {@link CompanyGeometry#LOSE_TICKS} goes back to its sweep.
     */
    private void searchlights() {
        List<CompanyDrone> flying = drones();
        if (flying.isEmpty()) { lit.clear(); return; }
        java.util.Set<ServerPlayer> seen = new java.util.HashSet<>();
        for (CompanyDrone d : flying) {
            if (d.mode() == CompanyDrone.Mode.TRACK) {
                if (d.lost() > CompanyGeometry.LOSE_TICKS) d.resume();
                continue;
            }
            for (ServerPlayer p : level.players()) {
                if (!watched(p) || !d.sees(p)) continue;
                seen.add(p);
                if (lit.merge(p, 2, Integer::sum) >= CompanyGeometry.MARK_TICKS) mark(p, d);
            }
        }
        lit.keySet().retainAll(seen);
    }

    /** Someone the raid is about: near home, in survival. */
    private boolean watched(ServerPlayer p) {
        return !p.isCreative() && !p.isSpectator() && p.isAlive() && p.distanceToSqr(Vec3.atCenterOf(home)) <= REACH * REACH;
    }

    /** A searchlight has {@code p}: they glow, it stays on them, every agent turns on them, and if they hadn't come yet, they come now. */
    public void mark(ServerPlayer p, CompanyDrone by) {
        lit.remove(p);
        if (by != null) by.track(p);
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING,
                CompanyGeometry.MARK_GLOW, 0, false, false, true));
        boolean first = marked.add(p);
        if (first) p.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "A searchlight finds you. Out in the dark, a radio: \"Eyes on one. Moving.\"")
                .withStyle(net.minecraft.ChatFormatting.DARK_AQUA, net.minecraft.ChatFormatting.ITALIC));
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.HOSTILE, .8F, .5F);
        if (stage == Stage.WARNING) stageAge = WARN_TICKS;
        // The light gives every agent the same target.
        for (CompanyAgentEntity a : standing()) a.setTarget(p);
    }

    /** A power used where a searchlight can see it gives them away at once. */
    @Override boolean powerUsed(ServerPlayer p, int cost) {
        if (!watched(p) || CompanyAttention.hidden(p)) return false;
        CompanyDrone d = eyesOn(p);
        if (d == null || marked.contains(p) && d.mode() == CompanyDrone.Mode.TRACK) return false;
        mark(p, d);
        return false;
    }

    @Override void droneDown(CompanyDrone d, DamageSource source) {
        if (over) return;
        tell(Vec3.atCenterOf(home), 96, drones().isEmpty() ? "The last searchlight goes out, spinning down into the dark."
                : "One of the searchlights goes out, spinning down into the dark.");
    }

    @Override boolean stops(CompanyAgentEntity agent, ServerPlayer p) {
        return stage == Stage.COMING && !p.isCreative() && !p.isSpectator()
                && (p.distanceToSqr(Vec3.atCenterOf(home)) <= REACH * REACH || p.distanceToSqr(agent) <= 24 * 24);
    }

    /** One of its agents died: now and then a player gets his rifle or MP5. */
    @Override void down(CompanyAgentEntity agent, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer) || agent.kit() != Kit.RIFLEMAN && agent.kit() != Kit.BREACHER
                || level.random.nextFloat() >= GUN_DROP) return;
        ItemStack gun = agent.pistol();
        if (!gun.isEmpty() && PowerWeapons.gunId(gun) != null && !PowerWeapons.is(gun, PowerWeapons.AGENT_PISTOL))
            CompanyOps.drop(level, agent.position(), List.of(gun.copy()));
    }

    private void beaten() {
        to(Stage.BEATEN);
        Taken.beaten(this);
        settle(CompanyAttention.RAID_BEATEN, true);
        List<ItemStack> spoils = new ArrayList<>();
        spoils.add(PowerWeapons.gun(PowerWeapons.DAMPENER_GUN));
        spoils.add(PowerWeapons.ammo(PowerWeapons.DAMPENER_ROUND, 6));
        spoils.add(PowerWeapons.ammo(PowerWeapons.TASER_CARTRIDGE, 4));
        CompanyOps.drop(level, lastSuppressor != null ? lastSuppressor : Vec3.atCenterOf(home), spoils);
        tell(Vec3.atCenterOf(home), 96, "The last of them goes down. Out in the dark, an engine starts and drives away.");
        com.jayptucker.heroesevolved.radio.BandChatter.news(level, home, "Gunfire out at " + subject.getName().getString()
                + "'s place last night. They say the men in suits came off worst.", 48_000);
        finish(CompanyOps.AFTER_OP);
    }

    /** They pull back the way they came; attention is left at {@code value} (or as it is, if negative). */
    private void withdraw(float value, boolean everyone, String line) {
        if (value >= 0) settle(value, everyone);
        tell(Vec3.atCenterOf(home), 96, line);
        com.jayptucker.heroesevolved.radio.BandChatter.news(level, home, "Lights and gunfire out at " + subject.getName().getString()
                + "'s place last night. Nobody's saying what it was.", 48_000);
        to(Stage.WITHDRAWING);
    }
}
