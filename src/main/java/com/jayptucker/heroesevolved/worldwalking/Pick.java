package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.network.WorldcutPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

import static com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/** Choosing where a door leads (Worldcut, Crossroads): the places hang before the bearer, and the one they look at is meant. */
final class Pick {
    private final ServerPlayer p;
    private final List<Doors.Choice> choices;
    private final float yaw;
    /** Whether the cracks it will cost are told. */
    private final boolean costs;
    private int picked;

    Pick(ServerPlayer p, List<Doors.Choice> choices, boolean costs) {
        this.p = p; this.choices = choices; this.costs = costs;
        String last = WalkerData.get(p.getServer()).of(p.getUUID()).last;
        int again = -1;
        for (int i = 0; i < choices.size(); i++) if (choices.get(i).key().equals(last)) again = i;
        // The place they went to last hangs straight ahead, so letting go at once goes there again.
        picked = Math.max(0, again);
        yaw = p.getYRot() - (again < 0 ? 0 : WorldwalkingGeometry.choiceTurn(again, choices.size()));
        flag(p, CHOOSING, true);
        Doors.ready(p, picked());
        tell();
    }

    Doors.Choice picked() { return choices.get(picked); }

    /** Each tick: the one nearest to where they look, if they look at any. */
    void look(int age) {
        int best = -1;
        double least = 17;
        for (int i = 0; i < choices.size(); i++) {
            Vec3 to = WorldwalkingGeometry.choice(p.getEyePosition(), yaw, i, choices.size()).subtract(p.getEyePosition()).normalize();
            double off = Math.toDegrees(Math.acos(Math.clamp(to.dot(p.getLookAngle()), -1, 1)));
            if (off < least) { least = off; best = i; }
        }
        if (best >= 0 && best != picked && age > 3) {
            Doors.unready(p, picked());
            picked = best;
            Doors.ready(p, picked());
            sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .7F, .9F + .12F * picked);
            tell();
        } else if (age % 20 == 0) tell();
    }

    private void tell() {
        int[] colours = new int[choices.size()];
        for (int i = 0; i < colours.length; i++) colours[i] = choices.get(i).colour();
        broadcast(new WorldcutPayload(p.getId(), yaw, colours, picked));
        Doors.Choice c = picked();
        Component where = c.level().equals(p.level().dimension())
                ? Component.translatable("worldwalking.heroesevolved.door.far", c.name(), String.format("%,d", (int) Math.sqrt(c.at().distToCenterSqr(p.position())))) : c.name();
        if (!costs) { p.displayClientMessage(Component.translatable("worldwalking.heroesevolved.door.to", where).withStyle(ChatFormatting.LIGHT_PURPLE), true); return; }
        boolean breaks = SHARDS.cracked(p) + c.cracks() > SHARDS.count(p) && !SHARDS.safe(p);
        p.displayClientMessage(Component.translatable(breaks ? "worldwalking.heroesevolved.door.breaks" : "worldwalking.heroesevolved.door.cost", where, c.cracks())
                .withStyle(breaks ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE), true);
    }
    private void broadcast(WorldcutPayload payload) {
        try { PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, payload); } catch (RuntimeException ignored) { /* A game-test fake player has no connection. */ }
    }

    /** They have let go: {@code cut} if a door is on its way to what they meant. */
    void done(boolean cut) {
        flag(p, CHOOSING, false);
        broadcast(new WorldcutPayload(p.getId(), 0, new int[0], 0));
        if (!cut) Doors.unready(p, picked());
    }
}
