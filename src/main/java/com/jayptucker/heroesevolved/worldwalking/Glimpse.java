package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.network.OldLandPayload;
import com.jayptucker.heroesevolved.network.StayedPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Someone Stayed: behind the seam the bearer looks into stands a player who never crossed (or is home again). For as
 * long as it is open the two see each other: theirs opens where the other stands, onto this world, and each is drawn
 * behind the other's glass as they move. Nothing goes through but the look.
 */
public final class Glimpse {
    /** How near the seam they must stand, over there; and how far off the middle of the look, as a cosine. */
    private static final double NEAR = 26, WITHIN = Math.cos(Math.toRadians(24));

    private static final class Seen {
        final Seams.Seam seam, mouth;
        final ServerPlayer bearer, other;
        final BlockPos offset;
        @Nullable BreachSnapshot view;
        final Set<UUID> told = new HashSet<>();
        Seen(Seams.Seam seam, Seams.Seam mouth, ServerPlayer other, BlockPos offset) { this.seam = seam; this.mouth = mouth; bearer = seam.owner; this.other = other; this.offset = offset; }
    }
    private static final List<Seen> SEEN = new ArrayList<>();

    private Glimpse() {}

    public static boolean any(ServerPlayer p) { return SEEN.stream().anyMatch(s -> s.bearer == p || s.other == p); }

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now % 10 == 0) for (Reserve.Pool pool : Shards.SHARDS.pools()) look(pool.player);
        if (SEEN.isEmpty()) return;
        for (Seen s : List.copyOf(SEEN)) {
            if (s.seam.shut || s.bearer.level() != s.seam.level || s.other.level() != s.mouth.level || !s.other.isAlive() || s.other.hasDisconnected()) { end(server, s); continue; }
            if (s.view == null && BreachSnapshot.ready(s.seam.level, s.seam.at())) s.view = BreachSnapshot.capture(s.seam.level, s.seam.at());
            if (s.view != null && now % 5 == 0) {
                BlockPos there = BlockPos.containing(s.mouth.at());
                for (ServerPlayer viewer : s.mouth.level.players()) if (viewer.distanceToSqr(s.mouth.at()) < 96 * 96 && s.told.add(viewer.getUUID()))
                    send(viewer, new OldLandPayload(-1 - s.mouth.id, 0, there, s.offset.multiply(-1), s.view));
            }
            if (now % 2 != 0) continue;
            boolean dressed = now % 20 == 0 || now - s.mouth.born < 4;
            Vec3 off = Vec3.atLowerCornerOf(s.offset);
            // Each as they stand, moved into the other's world by how far the two lie apart.
            show(s.seam.level, s.seam, StayedPayload.of(s.bearer.getId(), s.other, off.scale(-1), dressed));
            show(s.mouth.level, s.mouth, StayedPayload.of(-1 - s.mouth.id, s.bearer, off, dressed));
        }
    }

    /** Whether the bearer is looking through one of their seams at somebody. */
    private static void look(ServerPlayer p) {
        if (Walk.walking(p) || SEEN.stream().anyMatch(s -> s.bearer == p)) return;
        BlockPos offset = OldLand.offset(p);
        ServerLevel far = OldLand.far(p);
        if (offset == null || far == null || far.players().isEmpty()) return;
        Seams.Seam seam = Seams.looked(p, 24, null);
        if (seam == null || seam.flat || seam.guard || seam.ring || seam.on != null) return;
        Vec3 eye = p.getEyePosition(), through = seam.at().subtract(eye).normalize();
        for (ServerPlayer other : far.players()) {
            Vec3 there = other.position().add(0, 1, 0).subtract(Vec3.atLowerCornerOf(offset)), way = there.subtract(eye);
            if (other.isSpectator() || !other.isAlive() || there.distanceTo(seam.at()) > NEAR || way.length() < eye.distanceTo(seam.at()) || way.normalize().dot(through) < WITHIN) continue;
            begin(seam, other, offset, far);
            return;
        }
    }

    static void begin(Seams.Seam seam, ServerPlayer other, BlockPos offset, ServerLevel far) {
        ServerPlayer p = seam.owner;
        Vec3 at = seam.at().add(Vec3.atLowerCornerOf(offset));
        // A door's mouth is what a seam that leads nowhere is made of: nothing walks into this one, or flies.
        Seams.Seam mouth = Seams.door(p, far, at, seam.along, seam.length, seam.width, (int) Math.max(40, seam.until - Reserve.now(p)));
        SEEN.add(new Seen(seam, mouth, other, offset));
        Techniques.find(p, NewPowers.WORLDWALKING, "someone_stayed");
        p.displayClientMessage(Component.translatable("worldwalking.heroesevolved.someone_stayed", other.getDisplayName()), true);
        other.displayClientMessage(Component.translatable("worldwalking.heroesevolved.someone_left", p.getDisplayName()), true);
        for (Seams.Seam s : new Seams.Seam[]{seam, mouth}) s.level.playSound(null, s.at().x, s.at().y, s.at().z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.4F, .6F);
    }

    private static void end(MinecraftServer server, Seen s) {
        SEEN.remove(s);
        Seams.shut(s.mouth, false);
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) if (s.told.contains(viewer.getUUID())) send(viewer, OldLandPayload.ended(-1 - s.mouth.id));
    }

    private static void show(ServerLevel level, Seams.Seam seam, StayedPayload payload) {
        for (ServerPlayer viewer : level.players()) if (viewer.connection != null && viewer.distanceToSqr(seam.at()) < 64 * 64) PacketDistributor.sendToPlayer(viewer, payload);
    }
    private static void send(ServerPlayer viewer, OldLandPayload payload) { if (viewer.connection != null) PacketDistributor.sendToPlayer(viewer, payload); }

    static void unseen(UUID viewer) { for (Seen s : SEEN) s.told.remove(viewer); }
    static void clear() { SEEN.clear(); }
}
