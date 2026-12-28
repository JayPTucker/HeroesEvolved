package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.dungeon.TrainPayload;
import com.jayptucker.heroesevolved.dungeon.Tunnel;
import com.jayptucker.heroesevolved.dungeon.TunnelGeometry;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.dungeon.TunnelGeometry.*;
import static com.jayptucker.heroesevolved.signal.SignalGeometry.*;

/**
 * Get them off (docs/the-nine-fourteen.md): the Signalman is on one knee with his arm still up, and while it is up the 9:14 still hasn't hit. Everybody who
 * can gets under the arm with him, and whoever has Redshift carries the seven out of the carriages, one at a time, Nell last. Where nobody in there has
 * Redshift anybody may carry them.
 */
public final class Rescue {
    private final SignalFight f;
    /** Who has somebody over the shoulder, and which of the seven. */
    private final Map<UUID, Integer> carries = new HashMap<>();
    private final Set<UUID> running = new HashSet<>();
    private double left = 1;
    /** Bits of those who are off the train, and of those who are in the hall. */
    private int off, out;
    private int ticks, slipped, letsGo, hands;
    private float on;

    Rescue(SignalFight f) {
        this.f = f;
        on = (float) (f.dips() * DIP_TAKES);
        f.act(SignalAct.KNEELS);
        f.armTo(Aspect.RED);
        f.says("holds");
        f.him.face(90);
    }

    float left() { return (float) Mth.clamp(left, 0, 1); }
    public int saved() { return Integer.bitCount(out); }
    public int off() { return off; }
    public int hands() { return hands; }
    public boolean slipping() { return slipped > 0; }
    boolean runs(ServerPlayer p) { return running.contains(p.getUUID()) && p.isAlive() && f.run().room(p.position()) >= 0; }
    List<HungPayload.Carried> carried() {
        List<HungPayload.Carried> now = new ArrayList<>();
        carries.forEach((id, who) -> { if (f.run().level.getEntity(id) instanceof ServerPlayer p) now.add(new HungPayload.Carried(p.getId(), who)); });
        for (int i = 0; i < ABOARD.size(); i++) if ((out >> i & 1) != 0) now.add(new HungPayload.Carried(-1, i));
        return now;
    }

    /** Everybody in the hall or up by the train. */
    private List<ServerPlayer> all() {
        List<ServerPlayer> all = new ArrayList<>(f.fighters());
        for (ServerPlayer p : f.run().fighters(TRAIN_ROOM)) if (!all.contains(p)) all.add(p);
        return all;
    }
    /** Whether {@code p} is one who may carry them: whoever has Redshift, or, with nobody here who has, anybody. */
    private static boolean may(ServerPlayer p, List<ServerPlayer> all) { return BossLocks.has(p, NewPowers.REDSHIFT) || all.stream().noneMatch(o -> BossLocks.has(o, NewPowers.REDSHIFT)); }

    /** One tick of it; true once it is over. */
    boolean tick() {
        ticks++;
        if (letsGo > 0) return lets();
        List<ServerPlayer> all = all();
        if (all.isEmpty()) return false;
        carries.keySet().removeIf(id -> all.stream().noneMatch(p -> p.getUUID().equals(id)) && putBack(id));
        hands = 0;
        for (ServerPlayer p : all) if (!carries.containsKey(p.getUUID()) && under(p)) hands++;
        if (slipped > 0) {
            if (--slipped == 0) { left = .45; f.armTo(Aspect.RED); f.sound(f.him.position(), SoundEvents.BELL_BLOCK, 2.4F, .8F); }
        } else {
            left -= 1. / (HOLDS + HOLDS_MORE * hands);
            if (left <= 0) slips();
        }
        f.him.holds(left());
        for (ServerPlayer p : all) carry(p, all);
        if (ticks % 110 == 40) f.comes(1 + f.more());
        if (ticks % 20 == 0) counts(all);
        if (saved() == ABOARD.size()) letsGo = 1;
        return false;
    }
    /** In under the arm: near enough to it to have a hand on it. */
    private boolean under(ServerPlayer p) {
        Vec3 from = f.him.position(), to = from.add(new Vec3(-SignalRig.LONG - SignalRig.SHOULDER, 0, 0).yRot((float) Math.toRadians(-f.him.facing(0)))), way = to.subtract(from);
        double k = Mth.clamp(p.position().subtract(from).dot(way) / way.lengthSqr(), 0, 1);
        return p.position().subtract(from.add(way.scale(k))).horizontalDistance() < UNDER && Math.abs(p.getY() - from.y) < 1.5;
    }
    private void slips() {
        slipped = SLIPS;
        left = 0;
        on += 1;
        f.armTo(Aspect.CLEAR);
        Tunnel.train(f.run(), new TrainPayload(TrainPayload.Hang.HELD, on, SLIPS, off));
        Vec3 at = f.run().world(HALL_WAITS - on, FEET + 1, MZ);
        f.sound(at, SoundEvents.WARDEN_SONIC_BOOM, 2.4F, .5F);
        f.sound(at, SoundEvents.ANVIL_LAND, 2, .45F);
        CameraShakePayload.sendAround(f.run().level, at, 60, .6F, 30);
        f.says("slips");
    }

    private void carry(ServerPlayer p, List<ServerPlayer> all) {
        Vec3 at = p.position().subtract(Vec3.atLowerCornerOf(f.run().corner));
        Integer who = carries.get(p.getUUID());
        if (who != null) {
            if (at.x >= FALL) return;
            carries.remove(p.getUUID());
            out |= 1 << who;
            f.tellHung();
            f.sound(p.position(), SoundEvents.PLAYER_LEVELUP, .7F, .8F + .08F * saved());
            counts(all);
            return;
        }
        if (at.x < FALL_END || !may(p, all)) return;
        running.add(p.getUUID());
        int next = -1;
        double near = REACHES_IN;
        for (int i = 0; i < ABOARD.size(); i++) {
            // She won't go before the others.
            if ((off >> i & 1) != 0 || i == NELL && Integer.bitCount(off) < ABOARD.size() - 1) continue;
            TunnelGeometry.Aboard a = ABOARD.get(i);
            Vec3 seat = CARS.get(a.car()).point(a.x(), a.y(), a.z(), on);
            double d = Math.hypot(seat.x - at.x, seat.z - at.z);
            if (d < near) { near = d; next = i; }
        }
        if (next < 0) return;
        off |= 1 << next;
        carries.put(p.getUUID(), next);
        Tunnel.train(f.run(), new TrainPayload(TrainPayload.Hang.HELD, on, 0, off));
        f.tellHung();
        f.sound(p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.4F, .8F);
    }
    /** Whoever had them is down, or gone: they are where they were. */
    private boolean putBack(UUID id) {
        off &= ~(1 << carries.get(id));
        Tunnel.train(f.run(), new TrainPayload(TrainPayload.Hang.HELD, on, 0, off));
        return true;
    }
    private void counts(List<ServerPlayer> all) {
        for (ServerPlayer p : all) {
            String key = carries.containsKey(p.getUUID()) ? "carry" : may(p, all) ? "run" : under(p) ? "holding" : "under";
            p.displayClientMessage(Component.translatable("dungeon.heroesevolved.tunnel.signalman." + key, saved(), ABOARD.size()).withStyle(slipped > 0 ? ChatFormatting.RED : ChatFormatting.AQUA), true);
        }
    }

    /** All seven are out. He looks round, and lets it come down. */
    private boolean lets() {
        if (letsGo == 1) {
            f.stopFoes();
            f.act(SignalAct.LETS_GO);
            for (ServerPlayer p : all()) if (BossLocks.has(p, NewPowers.REDSHIFT)) { f.speaks("How fast are you?", 40); break; }
        }
        if (++letsGo < SignalAct.LETS_GO.length) return false;
        Tunnel.train(f.run(), new TrainPayload(TrainPayload.Hang.ARRIVED, 0, 0, ~0));
        return true;
    }
    void stop() { carries.clear(); }

    String describe() { return "Held up by " + hands + ", " + Math.round(left() * 100) + "% left, " + saved() + " of " + ABOARD.size() + " out"; }

    /** For tests and previews: this much of his strength is left. */
    public void left(double now) { left = now; }
    /** For the console: all but {@code n} of them are out. */
    public void saves(int n) { off = out = (1 << ABOARD.size()) - 1 & ~((1 << n) - 1 << ABOARD.size() - n); Tunnel.train(f.run(), new TrainPayload(TrainPayload.Hang.HELD, on, 0, off)); f.tellHung(); }
}
