package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Freighter;
import com.jayptucker.heroesevolved.dungeon.FreighterGeometry;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import com.jayptucker.heroesevolved.forcefield.StoryField;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.nights.Nights;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The walls round the two quest places Aurora and Sunborn are needed for: the Halcyon Drift and Noonday (docs/force-field.md).
 * They are how those quests wait for them. Nobody gets through until the two of them have torn it down with True Blue; from then
 * on it opens by itself while both are near ({@link Team#enough}) and shuts when they aren't, so nobody who dies in there has to
 * burn their way back in. An admin's "let anyone past" opens it where nobody on the server has the power that is missing.
 *
 * <p>None stands round anything else: the girders take Redshift alone, and at Guynorman's table their powers are still asleep.</p>
 */
public final class QuestWalls {
    /** The flags of {@link RebornData}: it has been torn; it has been seen. */
    static final String TORN = ":torn", SEEN = ":seen";
    /** How near the wall somebody is told that there is one; and how long before anyone is told again how it comes down. */
    private static final double SEES = 26;
    private static final int AGAIN = 20 * 15;
    private static final Map<UUID, Integer> TOLD = new HashMap<>();

    public static final Wall SHIP = new Wall("wall:ship", Team.Quest.SHIP, Beat.SHIP, FieldGeometry.SHIP_SKINS, 0xB56CFF) {
        private @Nullable Run run() { return Dungeons.run(Freighter.NAME); }
        @Override public @Nullable ServerLevel level(MinecraftServer server) { Run run = run(); return run == null ? null : run.level; }
        @Override public @Nullable Shape shape(MinecraftServer server) { Run run = run(); return run == null || !Ship.kept(server) ? null : Shape.round(Ship.hull(run), Ship.KEEP); }
        @Override List<ServerPlayer> round(MinecraftServer server) { Run run = run(); return run == null ? List.of() : Ship.round(run); }
        // (From on top of her, or inside her: off her bow, where her door is.)
        @Override public Vec3 doorstep(ServerPlayer p) { Run run = run(); return KeepOut.outside(run.level, Ship.hull(run), p.position(), run.world(0, 0, FreighterGeometry.WIDTH / 2.0), Ship.KEEP + 2); }
    };
    public static final Wall NOONDAY = new Wall("wall:noonday", Team.Quest.NOONDAY, Beat.HALL, FieldGeometry.NOONDAY_SKINS, 0xFFB45A) {
        @Override public @Nullable ServerLevel level(MinecraftServer server) { return NewWorld.world(server); }
        @Override public @Nullable Shape shape(MinecraftServer server) {
            if (!NoonTower.kept(server)) return null;
            Site site = com.jayptucker.heroesevolved.reborn.Noonday.site(server);
            return site == null ? null : Shape.round(NoonTower.box(site), TowerGeometry.KEEP);
        }
        @Override List<ServerPlayer> round(MinecraftServer server) {
            Site site = com.jayptucker.heroesevolved.reborn.Noonday.site(server);
            return site == null ? List.of() : NoonTower.round(NewWorld.world(server), site);
        }
        @Override public Vec3 doorstep(ServerPlayer p) {
            Site site = com.jayptucker.heroesevolved.reborn.Noonday.site(p.server);
            return KeepOut.outside(p.serverLevel(), NoonTower.box(site), p.position(), TowerGeometry.at(site, new Vec3(20.5, 0, 0)), TowerGeometry.KEEP + 2);
        }
    };
    public static final List<Wall> ALL = List.of(SHIP, NOONDAY);

    private QuestWalls() {}

    public abstract static class Wall implements StoryField.Place {
        private final String flag;
        private final Team.Quest quest;
        /**
         * From this beat on somebody has been inside it, so it has been torn whatever the flag says (a world older than the wall). Never a beat
         * that begins outside it: telling Guynorman where she is begins "On the way to Noonday", and that once let everyone who did
         * as they were asked walk in without True Blue.
         */
        private final Beat inside;
        private final int skins, colour;

        Wall(String flag, Team.Quest quest, Beat inside, int skins, int colour) { this.flag = flag; this.quest = quest; this.inside = inside; this.skins = skins; this.colour = colour; }

        /** Everybody near enough to it to be there together. */
        abstract List<ServerPlayer> round(MinecraftServer server);

        @Override public int skins() { return skins; }
        @Override public int colour() { return colour; }

        /** Whether the beam has been through it. */
        public boolean torn(MinecraftServer server) { return RebornData.get(server).flag(flag + TORN) || Reborn.from(server, inside); }
        /** The console, or the beam: it has been torn, or never was. */
        public void torn(MinecraftServer server, boolean now) { RebornData.get(server).flag(flag + TORN, now); }
        /** The story was put at {@code beat} by the console: the wall is as it would be by then. */
        void to(MinecraftServer server, Beat beat) { torn(server, beat.from(inside)); if (beat.before(inside)) RebornData.get(server).flag(flag + SEEN, false); }

        @Override public boolean opens(MinecraftServer server) {
            List<ServerPlayer> round = round(server);
            if (!Team.enough(server, round, quest)) return false;
            // (Everyone it takes is here, or an admin lets them past without. If they are here, it is theirs to tear.)
            return torn(server) || !Team.lacks(round, quest).isEmpty();
        }
        /** Whether it stands and has never been torn: these two can do it here, whatever their Level. */
        boolean asks(ServerPlayer p) {
            StoryField f = StoryField.of(this);
            return f != null && f.level() == p.level() && f.standing() && !torn(p.server) && f.shape().off(p.position()) < Ship.ROUND;
        }

        @Override public void told(ServerPlayer p) {
            List<ServerPlayer> round = round(p.server);
            if (!Team.enough(p.server, round, quest)) { Team.refuse(p, quest); return; }
            if (torn(p.server)) return;
            Component how = Component.translatable("reborn.heroesevolved.wall.how", Component.keybind("key.heroesevolved.combo")).withStyle(ChatFormatting.GOLD);
            p.displayClientMessage(how, true);
            int now = p.server.getTickCount();
            Integer told = TOLD.get(p.getUUID());
            if (told != null && now - told < AGAIN && now >= told) return;
            TOLD.put(p.getUUID(), now);
            p.sendSystemMessage(how);
        }

        @Override public void broken(ServerLevel level, TrueBlue.Run by) {
            torn(level.getServer(), true);
            StoryField f = StoryField.of(this);
            for (ServerPlayer p : level.players()) if (f == null || f.shape().off(p.position()) < 80) Nights.tell(List.of(p), Component.translatable("reborn.heroesevolved." + flag.replace(':', '.') + ".down"));
        }

        /** Said once, to whoever is first near enough to see it. */
        private void seen(MinecraftServer server) {
            StoryField f = StoryField.of(this);
            if (f == null || !f.standing() || server.getTickCount() % 20 != 3 || !Reborn.from(server, Beat.TRACKER) || torn(server) || RebornData.get(server).flag(flag + SEEN)) return;
            List<ServerPlayer> near = f.level().players().stream().filter(p -> p.isAlive() && !p.isSpectator() && f.shape().off(p.position()) < SEES).toList();
            if (near.isEmpty()) return;
            RebornData.get(server).flag(flag + SEEN, true);
            Nights.tell(near, Component.translatable("reborn.heroesevolved." + flag.replace(':', '.') + ".seen"));
        }
        /** What the Journal adds while they know of it and it still stands. */
        private @Nullable String lead(MinecraftServer server) {
            return StoryField.of(this) == null || torn(server) || !RebornData.get(server).flag(flag + SEEN) ? null
                    : "\n\nThere's a wall of light round it. Green light and gold can tear it, if the two of them stand together and mean it. Nothing else touches it.";
        }

        public String describe(MinecraftServer server) {
            StoryField f = StoryField.of(this);
            if (f == null) return "none (the story is off, before it or past it)";
            return (torn(server) ? "torn: it opens by itself while Aurora and Sunborn are both near" : "whole: only True Blue goes through it")
                    + (f.standing() ? "; shut now" : "; open now");
        }
    }

    public static void tick(MinecraftServer server) { for (Wall wall : ALL) wall.seen(server); }
    /** Whether they have come up against one of them, and it still stands whole. */
    static boolean puzzling(MinecraftServer server) { return ALL.stream().anyMatch(w -> w.lead(server) != null); }

    /** Where the quest places of {@code level} are: nobody's own force field may stand near one ({@code forcefield/FieldGround}). (The ship is a dungeon, and asked for as one.) */
    public static List<net.minecraft.world.phys.AABB> places(ServerLevel level) {
        Site site = level.dimension() == NewWorld.WORLD ? com.jayptucker.heroesevolved.reborn.Noonday.site(level.getServer()) : null;
        return site == null ? List.of() : List.of(NoonTower.box(site));
    }

    /** Whether {@code p} can do True Blue ({@code combo/TrueBlue}) here before the Power Level it takes: one of these is in the way. */
    public static boolean teaches(ServerPlayer p) {
        if (!Reborn.on(p.server)) return false;
        for (Wall wall : ALL) if (wall.asks(p)) return true;
        return false;
    }
    /** The Journal's line about the wall the story has come to, or "". */
    static String lead(MinecraftServer server) {
        for (Wall wall : ALL) if (Team.next(server) == wall.quest) { String said = wall.lead(server); if (said != null) return said; }
        return "";
    }
}
