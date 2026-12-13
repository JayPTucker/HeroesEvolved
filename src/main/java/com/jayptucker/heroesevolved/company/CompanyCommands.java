package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.village.Villages;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /heroesevolved company attention [player] [value]}, {@code company investigate|convoy|raid|knock [player]}, {@code company raid wave},
 * {@code company salvage [hurry]}, {@code company camp [hurry]}, {@code company calm}, and {@code company capture ...}
 * (capture/CaptureCommands).
 */
public final class CompanyCommands {
    private CompanyCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> company() {
        return Commands.literal("company")
                .then(Commands.literal("attention")
                        .executes(c -> describe(c, c.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> describe(c, EntityArgument.getPlayer(c, "player")))
                                .then(Commands.argument("value", FloatArgumentType.floatArg(0, CompanyAttention.MAX))
                                        .executes(c -> {
                                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                            CompanyAttention.set(p, FloatArgumentType.getFloat(c, "value"));
                                            return describe(c, p);
                                        }))))
                .then(operation("investigate"))
                .then(operation("convoy"))
                .then(operation("raid")
                        .then(Commands.literal("wave").executes(c -> say(c, nextWaveFor(c.getSource().getPlayerOrException())))))
                .then(operation("knock"))
                .then(Commands.literal("salvage")
                        .executes(c -> say(c, salvageFor(c.getSource().getPlayerOrException())))
                        .then(Commands.literal("hurry").executes(c -> {
                            int n = 0;
                            for (Salvage s : Salvage.all()) { s.hurry(); n++; }
                            int k = n;
                            c.getSource().sendSuccess(() -> Component.literal(k + " recovery team(s) hurried to their next step."), true);
                            return n;
                        })))
                .then(Commands.literal("camp")
                        .executes(c -> say(c, campFor(c.getSource().getPlayerOrException())))
                        .then(Commands.literal("hurry").executes(c -> {
                            int n = 0;
                            for (Camp camp : Camp.all()) { camp.age(Math.max(0, camp.left() - 200)); n++; }
                            int k = n;
                            c.getSource().sendSuccess(() -> Component.literal(k + " camp(s) will strike in ten seconds."), true);
                            return n;
                        })))
                .then(Commands.literal("taken")
                        .executes(c -> taken(c))
                        .then(Commands.literal("bring").executes(c -> bringTaken(c, c.getSource().getPlayerOrException())))
                        .then(Commands.literal("release").executes(c -> {
                            int n = Taken.clear(c.getSource().getLevel());
                            c.getSource().sendSuccess(() -> Component.literal("Released " + n + " person(s) the Company took."), true);
                            return n;
                        })))
                .then(com.jayptucker.heroesevolved.capture.CaptureCommands.capture())
                .then(Commands.literal("calm").executes(c -> {
                    int n = CompanyOps.callOffAll();
                    c.getSource().sendSuccess(() -> Component.literal(n + " Company operation(s) called off."), true);
                    return n;
                }));
    }

    /** Who the Company has taken, and who is with it now as one of its own. */
    private static int taken(CommandContext<CommandSourceStack> c) {
        var people = Taken.all(c.getSource().getLevel());
        String list = people.isEmpty() ? "nobody" : String.join(", ", people.stream()
                .map(p -> p.name() + " of " + (p.village() != null ? p.village() : "a village")).toList());
        c.getSource().sendSuccess(() -> Component.literal("The Company has taken " + list + "; " + Taken.assets().size()
                + " with it now as one of its own."), false);
        return people.size();
    }

    /** The home raid {@code p} is in brings its next wave now (the quiet cut short, or this wave sent home for it). */
    public static String nextWaveFor(ServerPlayer p) {
        Raid raid = Raid.around(p);
        return raid == null ? "No home raid round " + p.getName().getString() + "." : raid.nextWave();
    }

    /** The first person the Company took comes for {@code p} now, as one of its own (no wait for a raid). */
    public static String bringTakenFor(ServerPlayer p) {
        var people = Taken.all(p.serverLevel());
        if (people.isEmpty()) return "The Company has taken nobody.";
        Taken.Person person = people.getFirst();
        Vec3 at = p.position().add(p.getLookAngle().multiply(6, 0, 6));
        var mob = Taken.bring(p.serverLevel(), null, person, at, p);
        return mob != null ? person.name() + " comes for " + p.getName().getString() + " as one of the Company's own."
                : "Couldn't bring " + person.name() + " here.";
    }

    private static int bringTaken(CommandContext<CommandSourceStack> c, ServerPlayer p) {
        String line = bringTakenFor(p);
        c.getSource().sendSuccess(() -> Component.literal(line), true);
        return 1;
    }

    private static int say(CommandContext<CommandSourceStack> c, String line) {
        c.getSource().sendSuccess(() -> Component.literal(line), true);
        return 1;
    }

    /** Where {@code p} is looking, {@code distance} blocks off, on the ground. */
    private static Vec3 ahead(ServerPlayer p, double distance) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : look.normalize();
        return CompanyOps.ground(p.serverLevel(), p.getX() + look.x * distance, p.getZ() + look.z * distance, p.getY());
    }

    /**
     * A recovery team comes now: for the crater of a team on its way within 256 blocks (the wait skipped), else for the
     * ground ten blocks in front of {@code p}. Shared by the command and the operator menu.
     */
    public static String salvageFor(ServerPlayer p) {
        var level = p.serverLevel();
        Vec3 site = Salvage.skipWait(level, p.position(), 256);
        boolean crater = site != null;
        if (site == null) site = ahead(p, 10);
        Salvage s = Salvage.start(level, site);
        return s == null ? "No room for a recovery team there."
                : "A Company recovery team is coming for " + (crater ? "the crater at " : "the ground at ")
                + BlockPos.containing(site).toShortString() + ".";
    }

    /**
     * A holding camp for the first person the Company took and isn't holding yet, pitched twenty blocks in front of
     * {@code p}. Shared by the command and the operator menu.
     */
    public static String campFor(ServerPlayer p) {
        var level = p.serverLevel();
        Taken.Person person = null;
        for (Taken.Person t : Taken.all(level))
            if (Camp.all().stream().noneMatch(c -> c.person().id().equals(t.id()))) { person = t; break; }
        if (person == null) return Taken.all(level).isEmpty()
                ? "The Company has taken nobody to hold (a convoy or a home raid takes someone)."
                : "Everyone the Company took is already held in a camp.";
        Vec3 ahead = ahead(p, 20);
        BlockPos ground = Camp.land(level, (int) Math.floor(ahead.x), (int) Math.floor(ahead.z), p.getY());
        Camp camp = Camp.pitch(level, person, ground, p.position());
        return camp == null ? "Couldn't pitch a camp there (not loaded, or no room)."
                : "The Company pitched a holding camp for " + person.name() + " at " + ground.toShortString() + ".";
    }

    private static LiteralArgumentBuilder<CommandSourceStack> operation(String name) {
        return Commands.literal(name)
                .executes(c -> start(c, name, c.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player()).executes(c -> start(c, name, EntityArgument.getPlayer(c, "player"))));
    }

    private static int describe(CommandContext<CommandSourceStack> c, ServerPlayer p) {
        float a = CompanyAttention.of(p);
        CompanyOps.Op op = CompanyOps.current(p);
        String doing = op == null ? "nothing under way" : op.kind().name().toLowerCase() + " under way";
        c.getSource().sendSuccess(() -> Component.literal(p.getName().getString() + ": Company attention " + Math.round(a) + " ("
                + CompanyAttention.band(a).name().toLowerCase() + "), " + doing + "."), false);
        return Math.round(a);
    }

    /** Shared by the command and the operator menu. */
    public static CompanyOps.Op startFor(String name, ServerPlayer p) {
        var level = p.serverLevel();
        BlockPos at = p.blockPosition();
        CompanyOps.Op op = switch (name) {
            case "investigate" -> Investigation.start(level, p, at, Villages.bell(level, at), null);
            case "convoy" -> {
                BlockPos bell = CompanyOps.convoyVillage(p);
                yield bell == null ? null : Convoy.start(level, p, bell, null);
            }
            case "knock" -> {
                // At their bed if they are near it, otherwise wherever they stand (no door: the agents walk up to them).
                BlockPos home = CompanyOps.home(p);
                yield Canvass.start(level, p, home != null && home.distSqr(at) <= 64L * 64 ? home : at, null);
            }
            default -> {
                BlockPos home = CompanyOps.home(p);
                Raid r = Raid.start(level, p, home != null && home.distSqr(at) <= 64L * 64 ? home : at, null);
                if (r != null) r.now();
                yield r;
            }
        };
        return op;
    }

    private static int start(CommandContext<CommandSourceStack> c, String name, ServerPlayer p) throws CommandSyntaxException {
        CompanyOps.Op op = startFor(name, p);
        if (op == null) {
            c.getSource().sendFailure(Component.literal("The Company can't do that now (already busy with " + p.getName().getString()
                    + ", a visit already under way at that home, or no village near enough with someone to take)."));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.literal("Company " + name + " started for " + p.getName().getString() + "."), true);
        return 1;
    }
}
