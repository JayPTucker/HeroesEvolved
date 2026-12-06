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

import java.util.ArrayList;
import java.util.List;

/**
 * The Company comes for someone it hunts: at night, at home. Thirty seconds of warning (a radio in the dark); for the last
 * fifteen, two drones sweep the ground round the house with searchlights ({@link CompanyDrone}). Then a Suppressor and
 * three armed agents (one more for each other player there) come out of the dark {@link #DISTANCE} blocks away and close
 * in. The Suppressor makes for the subject, and his quiet goes with him. Anyone a searchlight holds is marked: they glow,
 * every agent turns on them, and if it was before the agents came, they come at once. It ends when every agent is down,
 * the subject goes down, the sun comes up, or the subject leaves.
 */
public final class Raid extends CompanyOps.Op {
    public enum Stage { WARNING, COMING, WITHDRAWING, BEATEN }
    public static final int WARN_TICKS = 600, WITHDRAW_TICKS = 200, GUARDS = 3, MOST_GUARDS = 5;
    /** They come from this far; they stop anyone this near home; the subject this far from home calls it off. */
    public static final double DISTANCE = 36, REACH = 48, GONE = 160;

    final BlockPos home;
    Stage stage = Stage.WARNING;
    int stageAge;
    Vec3 from, lastSuppressor;
    CompanyAgentEntity suppressor;
    final List<CompanyAgentEntity> guards = new ArrayList<>();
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
    }

    /** A raid under way within {@code r} of {@code at}, or null. */
    public static Raid near(ServerLevel level, BlockPos at, double r) {
        for (CompanyOps.Op op : CompanyOps.all())
            if (op instanceof Raid raid && !raid.over() && raid.level == level && raid.home.distSqr(at) <= r * r) return raid;
        return null;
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

    @Override void tick() {
        stageAge++;
        if (!dronesUp && (stage == Stage.WARNING && stageAge >= WARN_TICKS - CompanyGeometry.RAID_EARLY || stage == Stage.COMING)) launchDrones();
        if ((stage == Stage.WARNING || stage == Stage.COMING) && age % 2 == 0) searchlights();
        if (over) return;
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
        int extra = 0;
        for (ServerPlayer p : level.players())
            if (p != subject && !p.isCreative() && !p.isSpectator() && p.distanceToSqr(h) <= REACH * REACH) extra++;
        // Helixite the Company dug out of a crater (Salvage) makes it one agent stronger.
        boolean armed = CompanyAttention.spendHelixite(level.getServer());
        int count = Math.min(MOST_GUARDS, GUARDS + extra + (armed ? 1 : 0));
        if (armed) tell(Vec3.atCenterOf(home), 64, "One more of them than you'd expect, his gun glowing faintly blue: the Company has put a crater's Helixite to use.");
        Vec3 toward = h.subtract(from).multiply(1, 0, 1).normalize(), side = new Vec3(-toward.z, 0, toward.x);
        // The Suppressor a step ahead, the rest in a line abreast.
        Vec3 point = CompanyOps.ground(level, from.x + toward.x * 2, from.z + toward.z * 2, from.y);
        suppressor = spawn(CompanyAgentEntity.Role.SUPPRESSOR, point, CompanyOps.yaw(point, h));
        for (int i = 0; i < count; i++) {
            double across = (i - (count - 1) / 2.0) * 3;
            Vec3 at = CompanyOps.ground(level, from.x + side.x * across, from.z + side.z * across, from.y);
            CompanyAgentEntity g = spawn(CompanyAgentEntity.Role.GUARD, at, CompanyOps.yaw(at, h));
            if (g != null) guards.add(g);
        }
        if (suppressor == null) { callOff(); return; }
        lastSuppressor = suppressor.position();
        // Someone the Company took, brought along as one of its own (Taken): a step behind the line.
        Taken.Person taken = Taken.next(level);
        if (taken != null) {
            Vec3 behind = CompanyOps.ground(level, from.x - toward.x * 3, from.z - toward.z * 3, from.y);
            if (Taken.bring(level, this, taken, behind, subject) != null)
                tell(h, 96, "Walking behind them is someone the Company took: " + taken.first() + ", from " + taken.village()
                        + ". Their gift is awake, and their eyes are empty.");
        }
        to(Stage.COMING);
    }

    private void coming() {
        if (!CompanyOps.downed(suppressor)) lastSuppressor = suppressor.position();
        List<CompanyAgentEntity> standing = standing();
        if (standing.isEmpty()) { beaten(); return; }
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
