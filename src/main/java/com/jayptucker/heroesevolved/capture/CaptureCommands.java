package com.jayptucker.heroesevolved.capture;

import com.jayptucker.heroesevolved.company.Camp;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.company.CompanyOps;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.function.Function;

/**
 * {@code /heroesevolved company capture down|cuff|camp|treat|release [player]} and {@code company capture status [player]}:
 * the downed state, the cuffs and a captured player's camp, by hand. Shared with the operator menu ({@code AdminEvents}).
 */
public final class CaptureCommands {
    private CaptureCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> capture() {
        return Commands.literal("capture")
                .then(verb("status", CaptureCommands::status))
                .then(verb("down", CaptureCommands::downFor))
                .then(verb("cuff", CaptureCommands::cuffFor))
                .then(verb("camp", CaptureCommands::campFor))
                .then(verb("treat", CaptureCommands::treatFor))
                .then(verb("release", CaptureCommands::releaseFor));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> verb(String name, Function<ServerPlayer, String> run) {
        return Commands.literal(name)
                .executes(c -> say(c, run.apply(c.getSource().getPlayerOrException())))
                .then(Commands.argument("player", EntityArgument.player()).executes(c -> say(c, run.apply(EntityArgument.getPlayer(c, "player")))));
    }

    private static int say(CommandContext<CommandSourceStack> c, String line) throws CommandSyntaxException {
        c.getSource().sendSuccess(() -> Component.literal(line), true);
        return 1;
    }

    private static String name(ServerPlayer p) { return p.getName().getString(); }

    /** What capture holds for {@code p}: down, cuffed, on the road, held, and their gear. */
    public static String status(ServerPlayer p) {
        StringBuilder out = new StringBuilder(name(p)).append(": ");
        if (Downed.downed(p)) out.append("down (").append(Downed.left(p) / 20).append(" s to bleed out").append(Capture.coming(p) ? ", an agent coming" : "").append("), ");
        if (Cuffs.cuffed(p)) out.append("cuffed (").append(Math.round(Cuffs.progress(p) * 100)).append("% struggled), ");
        if (Capture.inTransit(p)) out.append("hooded on the road, ");
        Camp camp = Camp.holding(p);
        if (camp != null) out.append("held: ").append(camp.describe()).append(", treatment ")
                .append(camp.released() ? "given" : "in " + Math.max(0, Camp.INJECT_AT - camp.heldFor()) / 20 + " s").append(", ");
        if (Capture.holdsGear(p)) out.append("gear locked away, ");
        String s = out.toString();
        return s.endsWith(": ") ? s + "free." : s.substring(0, s.length() - 2) + ".";
    }

    /** Downs {@code p} as a Company blow would (the nearest agent comes to cuff them, if one is within reach). */
    public static String downFor(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator()) return name(p) + " is in creative or spectator: only survival players go down.";
        if (Downed.downed(p)) return name(p) + " is already down.";
        CompanyAgentEntity agent = null;
        for (CompanyAgentEntity a : p.serverLevel().getEntitiesOfClass(CompanyAgentEntity.class, p.getBoundingBox().inflate(Capture.CALL),
                a -> a.isAlive() && !a.outCold()))
            if (agent == null || a.distanceToSqr(p) < agent.distanceToSqr(p)) agent = a;
        Downed.down(p, agent);
        return name(p) + " is down for " + Downed.BLEED / 20 + " s" + (agent != null ? "; an agent is coming to cuff them." : "; no agent near to cuff them.");
    }

    public static String cuffFor(ServerPlayer p) {
        if (Cuffs.cuffed(p)) return name(p) + " is already cuffed.";
        Cuffs.cuff(p, false);
        return name(p) + " is cuffed (an ordinary pair: a friend unlocks it, or they struggle free).";
    }

    /** Cuffs {@code p} and holds them in a camp pitched twenty blocks ahead of them, now. */
    public static String campFor(ServerPlayer p) {
        if (Camp.holding(p) != null) return name(p) + " is already held in a camp.";
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : look.normalize();
        BlockPos at = Camp.land(p.serverLevel(), (int) Math.floor(p.getX() + look.x * 20), (int) Math.floor(p.getZ() + look.z * 20), p.getY());
        Downed.end(p);
        if (!Cuffs.cuffed(p)) Cuffs.cuff(p, true);
        Camp camp = Camp.hold(p.serverLevel(), p, at, p.position());
        if (camp == null) { Cuffs.release(p, false); return "Couldn't pitch a camp there (not loaded, or no room)."; }
        return name(p) + " is held in a camp at " + camp.center().toShortString() + "; treatment in " + Camp.INJECT_AT / 20 + " s.";
    }

    /** Brings {@code p}'s treatment on: the doctor comes now. */
    public static String treatFor(ServerPlayer p) {
        Camp camp = Camp.holding(p);
        if (camp == null) return name(p) + " isn't held in a camp.";
        if (camp.released()) return name(p) + " has had the treatment already.";
        camp.hurry(Math.max(0, Camp.INJECT_AT - 200 - camp.heldFor()));
        return "The doctor is on his way to " + name(p) + " with the syringe.";
    }

    /** Frees {@code p} of all of it: up, uncuffed, their camp packed up and their gear given back. */
    public static String releaseFor(ServerPlayer p) {
        boolean any = Downed.downed(p) || Cuffs.cuffed(p) || Capture.inTransit(p) || Camp.pendingFor(p) || Camp.holding(p) != null
                || Capture.holdsGear(p);
        Downed.end(p);
        Capture.dropped(p);
        // A camp still to be pitched for them would take them back from wherever they stand.
        Camp.dropPending(p);
        Camp camp = Camp.holding(p);
        if (camp != null) camp.lost(p);
        if (Cuffs.cuffed(p)) Cuffs.release(p, false);
        Capture.giveBack(p, "capture.heroesevolved.gear_returned");
        return any ? name(p) + " is free: up, uncuffed, any camp holding them packed up and their gear back." : name(p) + " wasn't captured.";
    }

    /** Frees every player online (the operator menu's cancel). */
    public static String releaseAll(MinecraftServer server) {
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (Downed.downed(p) || Cuffs.cuffed(p) || Camp.holding(p) != null || Capture.holdsGear(p) || Capture.inTransit(p)
                    || Camp.pendingFor(p)) { releaseFor(p); n++; }
        return "Freed " + n + " captured, cuffed or downed player(s).";
    }

    /** Whether anything of capture is going on for anyone online. */
    public static boolean active(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (Downed.downed(p) || Cuffs.cuffed(p) || Camp.holding(p) != null || Capture.inTransit(p)) return true;
        return false;
    }
}
