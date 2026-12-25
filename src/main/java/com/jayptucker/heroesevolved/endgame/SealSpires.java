package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The tower crystals (the user, December 24, 2026: "only two of the pillars are the harder ones out of the others and
 * everyone has to disable the crystals. They should heal the dragon a lot so we're forced to go break them"). One rule:
 * every crystal that stands mends the Dragon, every second, and lets its broken knots form again.
 *
 * <p>Two of the ten pillars, across the island from each other, are linked. Each has a wide flat top with an Ability
 * Dampener's dome over its crystal: no power answers in it and nothing shot from outside gets in. The Sealbound inside hold
 * it up; when they are dead it falls, and the crystal is broken by hand. Both have to break within
 * {@link SpireGeometry#together} of each other, or the first forms again. While anyone is up on a pillar and nobody below
 * hits the Dragon, it goes for them ({@link SealGeometry.Move#SWOOP}).</p>
 */
public final class SealSpires {
    /** What an {@code END_SPIRE} piece draws: the dome falling, a linked crystal breaking, one forming again, a shot stopped at the dome. */
    public static final int FALLS = 0, BREAKS = 1, FORMS = 2, STOPS = 3;

    static final class Spire {
        final Vec3 top, foot;
        EndCrystal crystal;
        final List<SealboundEntity> guards = new ArrayList<>();
        /** Whether the dome is up; whether one of its guards has been hurt yet; how long nobody has been up here. */
        boolean domed = true, fought;
        int empty;
        /** Its crystal is broken, for now; or it is over with, for the rest of the fight. */
        boolean broken, gone;
        Spire(Vec3 top, Vec3 foot) { this.top = top; this.foot = foot; }
        boolean standing() { return crystal != null && !crystal.isRemoved(); }
        /** Whether its dome is up over a crystal. */
        boolean shut() { return domed && !gone && standing(); }
        int state() { return gone ? SpireGeometry.GONE : broken ? SpireGeometry.BROKEN : !standing() ? SpireGeometry.NONE : domed ? SpireGeometry.DOMED : SpireGeometry.OPEN; }
    }

    private final SealFight fight;
    final List<Spire> spires = new ArrayList<>();
    /** The players' clock ({@code Encounter.now}) when the broken one forms again, or -1; and how long they had in all. */
    int formsAt = -1, window = SpireGeometry.TOGETHER;
    /** How far its patience has run out with whoever is on a pillar, when somebody below last hit it, and when it may swoop next. */
    int heed, held = -1000, nextSwoop;

    SealSpires(SealFight fight) { this.fight = fight; }
    /** Once the flat tops are up (EndScenery.crowns): the two pillars, and the updraft at each one's foot. */
    void raise() {
        spires.clear();
        for (Vec3 top : fight.e.data.crowns) {
            Vec3 foot = top.add(SpireGeometry.liftWay(top).scale(SpireGeometry.LIFT_OUT));
            spires.add(new Spire(top, new Vec3(foot.x, EndGeometry.waveHeight(fight.e.level, foot.x, foot.z, fight.e.data.floor + .1) - .1, foot.z)));
        }
    }

    // ------------------------------------------------------------------ what the rest of the fight asks

    /** Whether {@code entity} is in the dead air under one of the domes (dampener/Dampening asks: no power answers there). */
    public static boolean covers(Entity entity) {
        EndBattle.Encounter e = EndBattle.current();
        if (e == null || e.seal == null || entity.level() != e.level || e.stage != EndBattle.DRAGON && e.stage != EndBattle.GREETING) return false;
        return e.seal.spires.shuts(entity.position().add(0, entity.getBbHeight() * .5, 0)) != null;
    }
    /** The pillar whose dome {@code at} is under, or null. */
    Spire shuts(Vec3 at) { for (Spire s : spires) if (s.shut() && SpireGeometry.domed(s.top, at)) return s; return null; }
    /** Whether {@code p} is up on one of the linked pillars' tops while there is anything left to do there. */
    boolean on(ServerPlayer p) { return onTop(p) != null; }
    Spire onTop(ServerPlayer p) {
        for (Spire s : spires) if (!s.gone && p.getY() > s.top.y - 2 && p.getY() < s.top.y + 9 && SpireGeometry.over(s.top, p.position(), 1)) return s;
        return null;
    }
    /** How much of its whole health the standing crystals give back each second. */
    float mends() {
        int linked = 0, all = fight.crystals();
        for (Spire s : spires) if (s.standing()) linked++;
        return linked * SpireGeometry.LINKED_MENDS + (all - linked) * SpireGeometry.MENDS;
    }

    // ------------------------------------------------------------------ the crystals

    /** The pillars' crystals as their chunks wake (Encounter.discoverCrystals): the one over each flat top is its own. */
    void find() {
        for (Spire s : spires) if (!s.gone && !s.broken && !s.standing())
            for (EndCrystal c : fight.e.crystals) if (!c.isRemoved() && c.position().distanceToSqr(SpireGeometry.heart(s.top)) < 9) { s.crystal = c; break; }
    }
    /** A blow by {@code p} on {@code crystal}: null if it is an ordinary pillar's, or whether it did anything. */
    Boolean struck(EndCrystal crystal, ServerPlayer p, DamageSource source) {
        for (Spire s : spires) {
            if (s.crystal != crystal) continue;
            if (s.domed) { ring(s, p.getEyePosition(), crystal.position().add(0, 1, 0)); say(p, "spire.shut"); return false; }
            if (p.position().distanceTo(crystal.position()) > SpireGeometry.HAND || source.getDirectEntity() instanceof Projectile) { say(p, "spire.hand"); return false; }
            broke(s);
            return true;
        }
        return null;
    }
    /** A linked crystal goes: the last of the two for good, or the first of them for as long as they have. */
    void broke(Spire s) {
        s.crystal.discard();
        s.broken = true;
        Vec3 at = SpireGeometry.heart(s.top).add(0, 1, 0);
        piece(at, at, BREAKS, 0);
        sound(at, SoundEvents.GLASS_BREAK, 5, .45F); sound(at, SoundEvents.END_PORTAL_SPAWN, 1.2F, 1.6F);
        CameraShakePayload.sendAround(fight.e.level, at, 40, .3F, 12);
        boolean waits = false;
        for (Spire other : spires) if (other != s && other.standing()) waits = true;
        if (waits) {
            window = SpireGeometry.together(fight.fighters().size());
            formsAt = fight.e.now() + window;
            all("spire.one", window / 20);
        } else {
            for (Spire done : spires) if (done.broken) done.gone = true;
            formsAt = -1;
            all(fight.crystals() == 0 ? "starved" : "spire.both", fight.crystals());
        }
        fight.crystalGone();
        fight.e.broadcast();
    }
    /** They were too slow: the broken one is back. */
    private void form() {
        formsAt = -1;
        for (Spire s : spires) {
            if (!s.broken || s.gone) continue;
            EndCrystal crystal = EntityType.END_CRYSTAL.create(fight.e.level);
            if (crystal == null) continue;
            Vec3 at = SpireGeometry.heart(s.top);
            crystal.setPos(at);
            fight.e.level.addFreshEntity(crystal);
            fight.e.crystals.remove(s.crystal);
            fight.e.crystals.add(crystal);
            s.crystal = crystal;
            s.broken = false;
            piece(at.add(0, 1, 0), at, FORMS, 0);
            sound(at, SoundEvents.RESPAWN_ANCHOR_CHARGE, 4, .7F); sound(at, SoundEvents.AMETHYST_BLOCK_RESONATE, 4, .6F);
        }
        all("spire.again");
        fight.e.broadcast();
    }

    // ------------------------------------------------------------------ every tick

    /** On the boss's own time, while it fights. */
    void tick() {
        int now = fight.e.now();
        for (Spire s : spires) if (s.shut()) keep(s);
        shots();
        if (formsAt >= 0) {
            int left = formsAt - now;
            if (left <= 0) form();
            else if (left % 20 == 0 && left <= 200) for (ServerPlayer p : fight.fighters())
                p.displayClientMessage(Component.translatable("endgame.heroesevolved.seal.spire.count", left / 20).withStyle(left <= 60 ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE), true);
        }
        heeds(now);
        if (now % 20 == 0) for (Spire s : spires) if (!s.gone) for (ServerPlayer p : fight.fighters())
            if (!p.isShiftKeyDown() && p.onGround() && Math.abs(p.getY() - s.foot.y) < 4 && SpireGeometry.flat(p.position(), s.foot) < SpireGeometry.LIFT_RADIUS + 1) say(p, "spire.up");
        // (Not while a phase turns, nor while there is nobody left standing: the fight waits for them as they left it.)
        if (fight.e.clock % 20 == 0 && fight.e.transition <= 0 && !fight.fighters().isEmpty() && fight.mendBy(fight.dragon().getMaxHealth() * mends())) fight.tell("mending");
    }

    /** The Sealbound of one pillar: as many as the party asks for until the first is hurt, whole again if everyone leaves; and once they are dead, the dome falls. */
    private void keep(Spire s) {
        s.guards.removeIf(g -> !g.isAlive() || g.isRemoved());
        if (!s.fought) {
            if (fight.e.clock % 20 == 10 && s.guards.size() < SpireGeometry.guards(fight.fighters().size())) post(s);
            return;
        }
        if (s.guards.isEmpty()) { opens(s); return; }
        boolean somebody = false;
        for (ServerPlayer p : fight.fighters()) if (onTop(p) == s) { somebody = true; break; }
        s.empty = somebody ? 0 : s.empty + 1;
        if (s.empty == SpireGeometry.GUARDS_REST) for (SealboundEntity g : s.guards) g.setHealth(g.getMaxHealth());
    }
    private void post(Spire s) {
        SealboundEntity guard = ModEntities.SEALBOUND.get().create(fight.e.level);
        if (guard == null) return;
        int i = s.guards.size();
        double turn = i * Math.PI * 2 / SpireGeometry.guards(fight.fighters().size()) + .4;
        guard.binds(fight, s, new Vec3(s.top.x + Math.cos(turn) * SpireGeometry.POST, s.top.y, s.top.z + Math.sin(turn) * SpireGeometry.POST));
        if (fight.e.level.addFreshEntity(guard)) s.guards.add(guard);
    }
    /** The dome goes, for the rest of the fight: its crystal can be reached, and powers answer up there again. */
    void opens(Spire s) {
        s.domed = false;
        for (SealboundEntity g : s.guards) g.discard();
        s.guards.clear();
        piece(SpireGeometry.heart(s.top), s.top, FALLS, 0);
        sound(s.top, SoundEvents.BEACON_DEACTIVATE, 4, .6F); sound(s.top, SoundEvents.GLASS_BREAK, 4, .7F);
        boolean both = true;
        for (Spire other : spires) if (other.shut()) both = false;
        if (both) all("spire.ready", SpireGeometry.together(fight.fighters().size()) / 20); else all("spire.open");
        fight.e.broadcast();
    }

    /** Whether a shot by {@code owner} going from {@code from} to {@code to} runs into a dome from outside; where, or null. */
    private Vec3 meets(Entity owner, Vec3 from, Vec3 to) {
        for (Spire s : spires) {
            if (!s.shut() || SpireGeometry.domed(s.top, from) || owner != null && SpireGeometry.domed(s.top, owner.position().add(0, 1, 0))) continue;
            Vec3 heart = SpireGeometry.heart(s.top), way = to.subtract(from);
            double along = way.lengthSqr() < 1e-6 ? 0 : Mth.clamp(heart.subtract(from).dot(way) / way.lengthSqr(), 0, 1);
            Vec3 near = from.add(way.scale(along));
            if (!SpireGeometry.domed(s.top, near)) continue;
            Vec3 out = from.subtract(heart);
            return heart.add(out.normalize().scale(SpireGeometry.DOME));
        }
        return null;
    }
    /** Nothing shot from outside gets under a dome, whoever shot it: arrows, spells, and the Dragon's own shards. */
    private void shots() {
        for (Spire s : spires) {
            if (!s.shut()) continue;
            Vec3 heart = SpireGeometry.heart(s.top);
            for (Projectile shot : fight.e.level.getEntitiesOfClass(Projectile.class, new AABB(heart, heart).inflate(SpireGeometry.DOME + 6), q -> !q.isRemoved())) {
                Vec3 at = shot.position(), step = shot.getDeltaMovement(), edge = meets(shot.getOwner(), at.subtract(step), at.add(step));
                if (edge == null) continue;
                piece(edge, heart, STOPS, 0);
                sound(edge, SoundEvents.AMETHYST_BLOCK_HIT, 1.5F, .6F);
                if (shot.getOwner() instanceof ServerPlayer p) say(p, "spire.shut");
                shot.discard();
            }
        }
    }
    /** The same for a bullet about to land (weapons/TaczLink): too fast to be met in the air. */
    public static boolean stops(Entity shot, Vec3 from, Vec3 to) {
        EndBattle.Encounter e = EndBattle.current();
        if (e == null || e.seal == null || shot.level() != e.level || e.stage != EndBattle.DRAGON) return false;
        Entity owner = shot instanceof Projectile p ? p.getOwner() : null;
        Vec3 edge = e.seal.spires.meets(owner, from, to);
        if (edge == null) return false;
        e.seal.spires.piece(edge, from, STOPS, 0);
        if (owner instanceof ServerPlayer p) e.seal.spires.say(p, "spire.shut");
        shot.discard();
        return true;
    }
    /** A blow from outside rang off the dome over {@code s}. */
    void ring(Spire s, Vec3 from, Vec3 at) {
        Vec3 heart = SpireGeometry.heart(s.top), edge = heart.add(from.subtract(heart).normalize().scale(SpireGeometry.DOME));
        piece(edge, at, STOPS, 0);
        sound(edge, SoundEvents.AMETHYST_BLOCK_HIT, 1.5F, .6F);
    }

    // ------------------------------------------------------------------ what it does about them

    /** Whoever is up on a pillar that still has a crystal to lose: the linked two first, then any other. */
    ServerPlayer climber() {
        for (ServerPlayer p : fight.fighters()) if (on(p)) return p;
        for (ServerPlayer p : fight.fighters()) for (EndCrystal c : fight.e.crystals)
            if (!c.isRemoved() && p.getY() > c.getY() - 4 && p.getY() < c.getY() + 8 && SpireGeometry.flat(p.position(), c.position()) < 8) return p;
        return null;
    }
    /** The top {@code p} stands on, and how wide it is. */
    Vec3 topUnder(ServerPlayer p) {
        Spire s = onTop(p);
        if (s != null) return s.top;
        EndCrystal near = null;
        for (EndCrystal c : fight.e.crystals) if (!c.isRemoved() && (near == null || c.distanceToSqr(p) < near.distanceToSqr(p))) near = c;
        return near == null ? p.position() : near.position().add(0, -1, 0);
    }
    /** Somebody hit it, or its Seal: while they are not up on a pillar themselves, its eye is on them. */
    void busy(ServerPlayer by) { if (by != null && !on(by)) held = fight.e.now(); }
    private void heeds(int now) {
        if (climber() == null) heed = Math.max(0, heed - 1);
        else if (now - held < SpireGeometry.HOLDS) heed = Math.max(0, heed - 2);
        else heed++;
    }
    /** Whether it has had enough of them. */
    boolean swoops() { return heed >= SpireGeometry.NOTICES && fight.e.clock >= nextSwoop && climber() != null; }
    void swooped() { heed = 0; nextSwoop = fight.e.clock + SpireGeometry.SWOOP_EVERY; }

    // ------------------------------------------------------------------ the way up

    /** The updraft at a linked pillar's foot: crouching in it carries {@code p} up past the rim and in over the flat top. */
    void lift(ServerPlayer p) {
        if (!p.isShiftKeyDown()) return;
        for (Spire s : spires) {
            double off = SpireGeometry.flat(p.position(), s.foot);
            if (off > SpireGeometry.LIFT_RADIUS + 1.4 || p.getY() < s.foot.y - 4 || p.getY() > s.top.y + 7) continue;
            Vec3 v = p.getDeltaMovement(), in = s.top.subtract(p.position()).multiply(1, 0, 1).normalize();
            if (p.getY() < s.top.y + 3.4) {
                if (off > SpireGeometry.LIFT_RADIUS) continue;
                // Held to the middle of it as it climbs, so nobody comes up under the rim.
                Vec3 back = s.foot.subtract(p.position()).multiply(1, 0, 1).scale(.12);
                p.setDeltaMovement(back.x, Math.min(.85, v.y + .16), back.z);
            } else p.setDeltaMovement(in.x * .42, .12, in.z * .42);
            p.fallDistance = 0;
            p.hurtMarked = true;
            return;
        }
    }

    // ------------------------------------------------------------------ the view, the console and the end

    SpireView view() {
        if (spires.isEmpty()) return SpireView.EMPTY;
        List<Vec3> tops = new ArrayList<>(), feet = new ArrayList<>();
        List<Integer> states = new ArrayList<>();
        for (Spire s : spires) { tops.add(s.top); feet.add(s.foot); states.add(s.state()); }
        return new SpireView(List.copyOf(tops), List.copyOf(feet), List.copyOf(states), formsAt < 0 ? -1 : fight.e.clock + formsAt - fight.e.now(), window, fight.crystals());
    }
    String status() {
        StringBuilder out = new StringBuilder(fight.crystals() + " tower crystal(s) mend it "
                + String.format(java.util.Locale.ROOT, "%.2f%% a second; ", mends() * 100));
        for (int i = 0; i < spires.size(); i++) {
            Spire s = spires.get(i);
            out.append("linked pillar ").append(i + 1).append(": ").append(switch (s.state()) {
                case SpireGeometry.DOMED -> "domed, " + s.guards.size() + " Sealbound";
                case SpireGeometry.OPEN -> "open";
                case SpireGeometry.BROKEN -> "broken, forms again in " + Math.max(0, (formsAt - fight.e.now()) / 20) + " s";
                case SpireGeometry.GONE -> "broken for good";
                default -> "no crystal";
            }).append("; ");
        }
        return out.append(climber() == null ? "" : "patience with whoever is on a pillar " + heed + " / " + SpireGeometry.NOTICES + "; ").toString();
    }
    /** The console: both domes fall. */
    String operatorOpen() {
        int n = 0;
        for (Spire s : spires) if (s.shut()) { opens(s); n++; }
        return n == 0 ? "No dome is up." : n + " dome(s) fall: the linked crystals can be reached.";
    }
    /** The console: every tower crystal breaks, the linked ones together. */
    String operatorBreak() {
        int n = fight.crystals();
        if (n == 0) return "No tower crystal is standing.";
        for (EndCrystal c : List.copyOf(fight.e.crystals)) if (!c.isRemoved() && spires.stream().noneMatch(s -> s.crystal == c)) fight.crystalBroken(c, null);
        for (Spire s : spires) if (s.standing()) { if (s.domed) opens(s); broke(s); }
        return "Broke " + n + " tower crystal(s): nothing mends the Dragon now.";
    }
    /** The console: {@code target} is put on the first linked pillar there is still something to do on. */
    String operatorUp(ServerPlayer target) {
        for (Spire s : spires) if (!s.gone) {
            Vec3 at = s.top.add(s.foot.subtract(s.top).multiply(1, 0, 1).normalize().scale(SpireGeometry.CROWN - 1.2));
            EndBattle.place(target, fight.e.level, at, (float) Math.toDegrees(Math.atan2(at.x - s.top.x, s.top.z - at.z)), 0);
            return "Put " + target.getScoreboardName() + " on a linked pillar.";
        }
        return "Both linked crystals are broken for good.";
    }
    void cleanup() {
        for (Spire s : spires) { for (SealboundEntity g : s.guards) g.discard(); s.guards.clear(); s.gone = true; }
        formsAt = -1; heed = 0;
    }

    private void piece(Vec3 at, Vec3 to, int role, int extra) { SetPiecePayload.sendSeeded(fight.e.level, Piece.END_SPIRE, at, to, 1, null, 0, role | extra << 3); }
    private void sound(Vec3 at, SoundEvent sound, float volume, float pitch) { fight.e.level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch); }
    /** To everyone in it, each time it happens. */
    private void all(String key, Object... with) { for (ServerPlayer p : fight.e.party.values()) SylarVoice.narrate(p, "endgame.heroesevolved.seal." + key, with); }
    private final Map<java.util.UUID, Integer> said = new HashMap<>();
    /** To one of them over the hotbar, no more than once a second. */
    private void say(ServerPlayer p, String key) {
        int now = fight.e.now();
        if (now - said.getOrDefault(p.getUUID(), -1000) < 20) return;
        said.put(p.getUUID(), now);
        p.displayClientMessage(Component.translatable("endgame.heroesevolved.seal." + key).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }
}
