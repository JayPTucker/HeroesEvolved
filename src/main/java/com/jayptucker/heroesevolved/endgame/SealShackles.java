package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The Dragon's shackles: what it does about a crowd (the user, December 23, 2026: up to six of them fight it, and it must be
 * difficult). Four chains held it here for years; it throws lengths of its own at them, and chains them to each other, two by
 * two, while it goes on fighting. What one end of a chain takes the other feels, so two who stay together are hit twice. The
 * answer is each other's: run opposite ways and it breaks.
 */
public final class SealShackles {
    /** One chain, between two of them. */
    static final class Chain {
        final ServerPlayer a, b;
        int age;
        Chain(ServerPlayer a, ServerPlayer b) { this.a = a; this.b = b; }
        boolean shut() { return age >= SealGeometry.SHACKLE; }
        boolean holds(ServerPlayer p) { return p == a || p == b; }
        ServerPlayer other(ServerPlayer p) { return p == a ? b : a; }
    }

    private final SealFight f;
    final List<Chain> chains = new ArrayList<>();
    /** When it may next, on the fight's clock. */
    int next = 380;
    /** A blow is already on its way along a chain: it goes no further than the one it is on. */
    private boolean passing;

    SealShackles(SealFight f) { this.f = f; }

    void tick() {
        for (Chain chain : List.copyOf(chains)) tick(chain);
        var e = f.e;
        if (e.clock < next || !chains.isEmpty() || e.still || e.transition > 0 || f.crash > 0 || f.playing == SealGeometry.Move.UNMAKING || f.casting == SealGeometry.Move.UNMAKING) return;
        next = e.clock + (begin() > 0 ? Crowd.rest(SealGeometry.shackleEvery(f.phase()), f.fighters().size()) : 40);
    }

    /** The nearest two of them are chained together, then the nearest two of the rest: how many chains. */
    int begin() {
        // (Nobody who is up on a linked pillar: the chain would drag them, or whoever is below, out of their own half of the fight.)
        List<ServerPlayer> free = new ArrayList<>(f.fighters().stream().filter(p -> !f.spires.on(p)).toList());
        int most = SealGeometry.shackles(free.size());
        while (chains.size() < most) {
            ServerPlayer a = null, b = null;
            double best = SealGeometry.SHACKLE_REACH;
            for (int i = 0; i < free.size(); i++) for (int j = i + 1; j < free.size(); j++) {
                double d = free.get(i).distanceTo(free.get(j));
                if (d < best) { best = d; a = free.get(i); b = free.get(j); }
            }
            if (a == null) break;
            free.remove(a);
            free.remove(b);
            chain(a, b);
        }
        if (!chains.isEmpty()) f.tell("shackles");
        return chains.size();
    }

    void chain(ServerPlayer a, ServerPlayer b) {
        chains.add(new Chain(a, b));
        SetPiecePayload.sendSeeded(f.e.level, Piece.END_SHACKLE, a.position().add(0, 1, 0), b.position().add(0, 1, 0), 1, a, 0, b.getId());
        for (ServerPlayer p : List.of(a, b)) {
            sound(p.position(), SoundEvents.CHAIN_PLACE, 1.8F, 0.5F);
            SylarVoice.warn(p, "endgame.heroesevolved.seal.warn.shackled", (p == a ? b : a).getDisplayName());
        }
    }

    private void tick(Chain chain) {
        ServerPlayer a = chain.a, b = chain.b;
        var fighters = f.fighters();
        if (!fighters.contains(a) || !fighters.contains(b)) { end(chain, 1); return; }
        if (++chain.age < SealGeometry.SHACKLE) return;
        if (chain.age == SealGeometry.SHACKLE) for (ServerPlayer p : List.of(a, b)) sound(p.position(), SoundEvents.ANVIL_LAND, 0.7F, 1.4F);
        if (a.distanceTo(b) >= SealGeometry.SHACKLE_SNAPS) {
            sound(a.position().lerp(b.position(), .5), SoundEvents.CHAIN_BREAK, 2.4F, 0.7F);
            end(chain, 1);
            return;
        }
        int left = SealGeometry.SHACKLE + SealGeometry.SHACKLE_HOLDS - chain.age;
        // It rattles faster as it is about to shut.
        if (left > 0) { if (left <= 40 && left % 8 == 0 || left % 24 == 0) for (ServerPlayer p : List.of(a, b)) sound(p.position(), SoundEvents.CHAIN_STEP, 1.6F, left <= 40 ? 1.3F : 0.8F); return; }
        Vec3 mid = a.position().lerp(b.position(), .5);
        end(chain, 2);
        passing = true;
        try {
            for (ServerPlayer p : List.of(a, b)) {
                if (!f.hit(p, null, SealGeometry.SHACKLE_DAMAGE)) continue;
                Vec3 way = mid.subtract(p.position());
                p.setDeltaMovement(way.scale(Math.min(.28, 2.2 / Math.max(.1, way.length()))).add(0, .3, 0));
                p.hurtMarked = true;
            }
        } finally { passing = false; }
        CameraShakePayload.sendAround(f.e.level, mid, 18, .5F, 9);
        sound(mid, SoundEvents.ANVIL_LAND, 1.4F, 0.6F);
    }

    /** What the Dragon's blow did to {@code p} runs along any chain on them to whoever is at its other end. */
    void passOn(ServerPlayer p, float amount) {
        if (passing) return;
        for (Chain chain : List.copyOf(chains)) {
            if (!chain.shut() || !chain.holds(p)) continue;
            passing = true;
            try { f.hit(chain.other(p), null, amount * SealGeometry.SHACKLE_SHARE); } finally { passing = false; }
        }
    }

    /** {@code how}: 1 it is pulled apart (or an end of it is gone), 2 it shuts. */
    private void end(Chain chain, int how) {
        if (!chains.remove(chain)) return;
        SetPiecePayload.sendSeeded(f.e.level, Piece.END_SHACKLE_ENDS, chain.a.position().add(0, 1, 0), chain.b.position().add(0, 1, 0), how, chain.a, 0, chain.b.getId());
    }

    void clear() { for (Chain chain : List.copyOf(chains)) end(chain, 1); }

    private void sound(Vec3 at, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        f.e.level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    /** For the console: who is chained to whom. */
    String status() {
        if (chains.isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        for (Chain chain : chains) out.append(chain.a.getScoreboardName()).append(" chained to ").append(chain.b.getScoreboardName()).append("; ");
        return out.toString();
    }
}
