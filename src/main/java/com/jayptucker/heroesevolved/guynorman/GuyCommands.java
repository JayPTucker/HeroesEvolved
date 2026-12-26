package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.Locale;

/**
 * Guynorman's fight for admins, under {@code /heroesevolved guynorman} (the console's "Guynorman, changed" row runs the same lines):
 * {@code start}: in front of whoever asks, wherever that is; {@code next}: his next part, then his end; {@code cast <act>};
 * {@code break <blade>}; {@code wedge}: something is in the split; {@code dark}: the shield grows; {@code status}; {@code stop}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class GuyCommands {
    private static final String NOBODY = "Nobody is fighting Guynorman.";
    /** How far in front of whoever starts it he stands. */
    private static final double AHEAD = 9;

    private GuyCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        var cast = Commands.literal("cast");
        for (GuyAct act : GuyAct.values()) if (act.his() || act == GuyAct.SPLIT) cast.then(Commands.literal(name(act)).executes(c -> reply(c.getSource(), cast(act))));
        var snap = Commands.literal("break");
        for (GuyBlade blade : GuyBlade.values()) snap.then(Commands.literal(name(blade)).executes(c -> reply(c.getSource(), snap(blade))));
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("guynorman")
                        .then(Commands.literal("start").executes(c -> reply(c.getSource(), start(c.getSource().getPlayerOrException()))))
                        .then(Commands.literal("next").executes(c -> reply(c.getSource(), GuyFight.nextPart())))
                        .then(cast)
                        .then(snap)
                        .then(Commands.literal("wedge").executes(c -> reply(c.getSource(), wedge())))
                        .then(Commands.literal("dark").executes(c -> reply(c.getSource(), cast(GuyAct.DARK))))
                        .then(Commands.literal("status").executes(c -> reply(c.getSource(), GuyFight.status())))
                        .then(Commands.literal("stop").executes(c -> reply(c.getSource(), stop())))));
    }
    private static int reply(CommandSourceStack source, String line) { source.sendSuccess(() -> Component.literal(line), true); return 1; }
    private static String name(Enum<?> of) { return of.name().toLowerCase(Locale.ROOT); }

    /** He is there, in front of {@code p}, with everybody of their team near them in it. */
    public static String start(ServerPlayer p) {
        Vec3 to = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(AHEAD));
        List<ServerPlayer> with = p.serverLevel().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(GuyGeometry.GROUND), o -> o == p || Allies.allied(p, o));
        return GuyFight.begin(p.serverLevel(), to, with) == null ? "He can't stand there." : "Guynorman stands in front of " + p.getGameProfile().getName() + ". Nothing of the story is touched. " + GuyFight.status();
    }
    public static String cast(GuyAct act) { return GuyFight.castNow(act) ? act == GuyAct.DARK ? "There is no light in his arm." : "He starts it now." : NOBODY; }
    public static String snap(GuyBlade blade) { return GuyFight.breakNow(blade) ? "That blade is broken for the rest of this fight." : GuyFight.now() == null ? NOBODY : "He hasn't got that one any more."; }
    /** Breaks the one that is lit, or else the first he has left. */
    public static String snap() {
        GuyFight f = GuyFight.now();
        if (f == null) return NOBODY;
        GuyBlade first = f.act().blade;
        if (first == null || f.gone(first)) { first = null; for (GuyBlade b : GuyBlade.values()) if (first == null && !f.gone(b)) first = b; }
        return first == null ? "He has none left." : snap(first);
    }
    public static String wedge() { return GuyFight.wedgeNow() ? "It can't close." : "His arm isn't open just now."; }
    public static String stop() {
        if (GuyFight.now() == null) return NOBODY;
        GuyFight.stop();
        return "Guynorman's fight is over, and everything of it is gone.";
    }
}
