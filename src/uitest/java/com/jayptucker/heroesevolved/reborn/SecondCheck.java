package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.dungeon.DungeonAdmin;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.Lighthouse;
import com.jayptucker.heroesevolved.dungeon.LighthouseGeometry;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.guynorman.GuyFight;
import com.jayptucker.heroesevolved.keeper.KeeperFight;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.turning.Theresa;
import com.jayptucker.heroesevolved.turning.TurningCommands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Volume Two, Chapter Two, for {@link ChapterCheck}: from the morning after the note to Theresa beside his bed. As there, the four of them are only taken where the
 * Journal sends them, the hour is brought on, and what has to be beaten is struck; every film plays on four real screens, and every talk is read by a real client.
 */
final class SecondCheck {
    private SecondCheck() {}

    private static int sub, at, said;
    private static Beat beat;

    /** How long this part of the beat has been going on, in ticks. */
    private static int in(int ticks) { return ticks - at; }
    private static void to(int next, int ticks) { sub = next; at = ticks; }
    private static void line(String what) { ChapterCheck.says(what); }
    private static void fail(String what) { ChapterCheck.fails(what); }
    /** Told once for each thing that keeps being said while it isn't ready. */
    private static boolean ready(String no) {
        if (no == null) return true;
        if (no.hashCode() != said) { said = no.hashCode(); line("not yet: " + no); }
        return false;
    }

    /** One look at it, every ten ticks; true once the chapter is over. */
    static boolean plays(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, ServerPlayer lead, Beat now, int ticks) {
        if (now != beat) { beat = now; to(0, 0); }
        int in = in(ticks);
        boolean idle = ChapterCheck.idle(all);
        OldPeter.Shop shop = OldPeter.shop(world);
        if (shop == null) { fail("Peter has no shop"); return true; }
        switch (now) {
            // The morning after, his lamp is lit.
            case DONE -> { if (ticks == 200) { RebornData.get(server).flag(Aftermath.TOLD, true); ChapterCheck.nextDay(server); } else if (ticks > 200) ChapterCheck.hour(server, 1_600, 9_000); ChapterCheck.keep(world, all, shop.middle(), 7, shop.players()); }
            case SMOKE, COUNTED, FOLLOWS -> {
                ChapterCheck.hour(server, 1_600, 9_000);
                ChapterCheck.keep(world, all, shop.middle(), 7, shop.players());
                if (OldPeter.actor() != null && idle && in > 100 && in % 100 == 0) ChapterCheck.uses(now == Beat.FOLLOWS ? all.get(in / 100 % all.size()) : lead, OldPeter.actor());
            }
            case FALL -> falls(server, world, all, lead, ticks, in, idle);
            case CLAIRE -> {
                ChapterCheck.hour(server, 1_600, 9_000);
                if (Reunion.playing() || !idle) return false;
                // She walks: a little way at a time, and then his door.
                if (sub == 0) { ready(Stages.claire(world, all)); if (in > 300) to(1, ticks); return false; }
                if (sub == 1) { ChapterCheck.strays(all, 2); to(2, ticks); }
                // (She comes in after them: nobody has met him until she is in his shop.)
                ChapterCheck.scene(world, all, shop.middle(), 5, shop.players());
                if (in > 1_800 && in % 600 == 0 && ClaireBack.actor() != null) { line("Claire is " + ClaireBack.describe(server) + "; she is put by them"); ClaireBack.actor().place(lead.position().add(1, 0, 0), 0); }
            }
            case HOME -> {
                ChapterCheck.hour(server, 9_000, 12_000);
                if (Supper.playing() || !idle) return false;
                List<BlockPos> spots = FirstTown.marked(world, "table_player");
                if (sub == 0) { ChapterCheck.strays(all, 1); to(1, ticks); }
                ChapterCheck.scene(world, all, Vec3.atBottomCenterOf(FirstTown.marked(world, "table_middle").getFirst()), 6, spots);
                if (in > 900 && in % 300 == 0) ready(Stages.supper(world));
            }
            case QUIET -> {
                // Three evenings on his bench, the days between them gone by.
                if (sub % 2 == 0) { if (!idle) return false; line("the evening of night " + (sub / 2 + 1) + ", nights gone " + Hammering.nights(server)); ChapterCheck.hour(server, 12_300, 13_500); ready(Stages.bench(world, all)); to(sub + 1, ticks); return false; }
                if (in > 100 && in % 100 == 0 && in < 700 && idle && OldPeter.actor() != null) ChapterCheck.uses(all.get(in / 100 % all.size()), OldPeter.actor());
                if (in > 800 && idle) { ChapterCheck.nextDay(server); to(sub + 1, ticks); }
            }
            case DOWN -> {
                ChapterCheck.hour(server, 1_600, 9_000);
                if (!idle || !ready(Stages.open(server))) return false;
                if (sub == 0) { if (ready(Stages.table(world, all))) to(1, ticks); return false; }
                if (in % 160 != 0) return false;
                // One thing after another, each of them walked up to and looked at by one, with the rest close by.
                Underneath.Find[] finds = Underneath.Find.values();
                Underneath.Find next = finds[(sub - 1) % finds.length];
                Vec3 it = Underneath.at(world, next);
                if (it == null) { fail("there is no " + next + " under his kitchen"); to(sub + 1, ticks); return false; }
                Vec3 by = ChapterCheck.near(world, it, sub);
                for (int i = 0; i < all.size(); i++) if (ChapterCheck.free(all.get(i))) ChapterCheck.inside(world, all.get(i), i == sub % all.size() ? by : ChapterCheck.near(world, it, sub + i), it);
                to(sub + 1, ticks);
                if (sub > finds.length * 5) { fail("they couldn't read what he left: " + ChapterCheck.told(server, all)); line(Underneath.skip(server)); }
            }
            case PLAN -> {
                if (sub == 0) { if (in > 300 && idle && ready(Stages.shop(world, all))) to(1, ticks); return false; }
                if (in < 200) return false;
                if (!NightCall.playing()) { ChapterCheck.hour(server, NightCall.THREE, NightCall.LATE - 100); if (idle && in % 400 == 0) ready(Stages.shop(world, all)); }
            }
            case NIGHT -> {
                if (NightCall.part() != NightCall.Part.ROUND) { to(0, ticks); return false; }
                if (sub == 0) { line("he is in the street: " + NightCall.describe()); to(1, ticks); }
                if (in % 600 == 590) line("the night: " + NightCall.describe());
                if (in % 200 == 0 && GuyFight.now() != null && GuyFight.now().him() != null) hits(GuyFight.now().him(), all.get(in / 200 % all.size()), 8);
                if (in > 2_400) { line(NightCall.skip(server)); to(0, ticks); }
            }
            case TAKEN -> taken(server, world, all, lead, ticks, in, idle);
            case MORNING -> {
                if (Morning.playing() || CountedIn.playing() || !idle) return false;
                if (sub == 0) { if (in > 200) { ChapterCheck.strays(all, 3); to(1, ticks); } return false; }
                ChapterCheck.scene(world, all, Vec3.atBottomCenterOf(shop.doorway()).add(Vec3.atLowerCornerOf(shop.out().getNormal()).scale(4)), 6, List.of());
            }
            case MASTS -> {
                if (ThirdMast.playing() || !idle) return false;
                ChapterCheck.hour(server, 1_600, 9_000);
                // By turns: on the way to the next one, and at its foot.
                if (sub % 2 == 0) { if (ready(TurningCommands.foot(all))) to(sub + 1, ticks); return false; }
                if (in < 200) return false;
                line("mast: " + TurningCommands.power(lead) + " " + TurningCommands.mast(lead));
                to(sub + 1, ticks);
            }
            case KITE -> {
                if (ThirdMast.playing()) { to(0, ticks); return false; }
                GuyFight f = GuyFight.now();
                if (sub == 0) { line("the third mast: " + ThirdMast.describe()); to(1, ticks); }
                if (f != null && f.him() != null && in % 100 == 0) hits(f.him(), all.get(in / 100 % all.size()), 20);
                if (in > 1_200) { line(ThirdMast.skip(server)); to(1, ticks); }
            }
            case NOON -> noon(server, world, all, ticks, in, idle);
            case WORN -> {
                if (Mending.playing()) { if (sub < 3) { line("supper"); to(3, ticks); } return false; }
                if (!idle) return false;
                if (sub == 0) {
                    if (!ready(Stages.barn(world, all))) return false;
                    for (ServerPlayer p : all) line(p.getScoreboardName() + " has " + (Worn.out(p) ? "two worn-out days, " + Math.round(Worn.maximum(p) * 100) + "% of their stamina" : "all of their strength"));
                    if (all.stream().filter(Worn::out).count() != 2) fail("two of them ought to be worn out: " + Worn.describe(server));
                    ChapterCheck.hour(server, 6_000, 11_000);
                    to(1, ticks);
                    return false;
                }
                if (sub == 1) {
                    if (in == 300 && Bedside.him() == null) fail("Guynorman isn't in the barn");
                    if (in == 400 && Theresa.actor() != null) ChapterCheck.uses(lead, Theresa.actor());
                    if (in < 600) return false;
                    ChapterCheck.strays(all, 2);
                    ready(Stages.supperTime(world));
                    server.forceTimeSynchronization();
                    to(2, ticks);
                }
                ChapterCheck.scene(world, all, Mending.barn(world).point(7.5, 1, 3.5), 8, FirstTown.marked(world, "barn_arrive"));
            }
            case MENDING -> { return after(server, world, all, lead, shop, ticks, in, idle); }
            default -> {}
        }
        return false;
    }

    private static void hits(LivingEntity him, ServerPlayer by, float much) { him.invulnerableTime = 0; him.hurt(by.damageSources().playerAttack(by), much); }

    /** To the furrow, up to the ones who listen, and round the tree. */
    private static void falls(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, ServerPlayer lead, int ticks, int in, boolean idle) {
        ChapterCheck.hour(server, 1_600, 9_000);
        if (!CrashSite.dug(server)) { if (in % 600 == 0) line("the crash site: " + CrashSite.describe(server)); return; }
        switch (sub) {
            case 0 -> { if (idle && ready(Stages.furrow(world, all, false))) to(1, ticks); }
            case 1 -> { if (in > 200) { line("the crash site: " + Listeners.describe(server)); ready(Stages.furrow(world, all, true)); to(2, ticks); } }
            default -> {
                if (Listeners.won(server)) { if (idle && in % 200 == 0) ready(Stages.furrow(world, all, true)); return; }
                if (in % 60 != 0) return;
                List<EndbornEntity> they = Listeners.alive();
                if (!they.isEmpty() && in > 300) hits(they.getFirst(), all.get(in / 60 % all.size()), they.getFirst().getMaxHealth());
                if (Listeners.seam() != null && in > 600) Listeners.seam().hurt(lead.damageSources().playerAttack(lead), 20);
                if (idle && in % 600 == 0) { line("the crash site: " + Listeners.describe(server)); ready(Stages.furrow(world, all, true)); }
            }
        }
    }

    /** One of them is under it, and the rest are at its jetty; then up, and the keeper. */
    private static void taken(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, ServerPlayer lead, int ticks, int in, boolean idle) {
        if (Morning.playing()) return;
        Run run = Dungeons.run(Lighthouse.NAME);
        switch (sub) {
            case 0 -> {
                if (Undercroft.held(server) != null) { line("the lighthouse has " + server.getPlayerList().getPlayer(Undercroft.held(server))); to(1, ticks); }
                else if (in % 1_200 == 1_190) line("nobody has been taken yet: " + ChapterCheck.told(server, all));
            }
            case 1 -> {
                List<ServerPlayer> rest = all.stream().filter(p -> !p.getUUID().equals(Undercroft.held(server))).toList();
                if (in > 400 && idle && ready(Stages.lighthouse(world, rest))) to(2, ticks);
            }
            // Each room as long as it takes to see what is in it.
            case 2, 3, 4 -> {
                if (run == null) { if (in > 1_200) { fail("the lighthouse never stood"); to(5, ticks); } return; }
                if (in < 400 || run.open() >= LighthouseGeometry.TOP) { if (run.open() >= LighthouseGeometry.TOP) to(5, ticks); return; }
                line("a room of the lighthouse: " + (run.fight() == null ? "nothing in it" : run.fight().describe()) + "; " + DungeonAdmin.open(run.plan));
                to(sub + 1, ticks);
            }
            case 5 -> {
                if (in < 200) return;
                line("under it: " + Undercroft.skip(server));
                ready(Stages.keeper(world, all));
                to(6, ticks);
            }
            default -> {
                if (in < 200 || run == null) return;
                KeeperFight fight = KeeperFight.of(run);
                if (fight == null) { if (in % 200 == 0) for (int i = 0; i < all.size(); i++) if (ChapterCheck.free(all.get(i))) ChapterCheck.inside(world, all.get(i), run.world(LighthouseGeometry.MX - 3 + 2 * i, LighthouseGeometry.LAMP + 1, LighthouseGeometry.MZ - 4), run.world(LighthouseGeometry.MX, LighthouseGeometry.LAMP + 2, LighthouseGeometry.MZ)); return; }
                if (in % 400 == 0) line("the keeper: " + fight.describe());
                if (in < 1_600 && in % 100 == 50) hits(fight.him(), all.get(in / 100 % all.size()), 20);
                if (in > 1_600 && in % 200 == 0) { line("the keeper, struck down"); fight.him().hurt(lead.damageSources().genericKill(), 1); }
            }
        }
    }

    /** All four of them in the yard; then a step of it every half a minute. */
    private static void noon(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, int ticks, int in, boolean idle) {
        if (!LastNight.playing()) {
            if (sub == 0) { ChapterCheck.strays(all, 0); to(1, ticks); }
            com.jayptucker.heroesevolved.outpost.OutpostStructure.Site site = Noonday.site(server);
            if (site == null) { fail("there is no Noonday"); return; }
            if (idle && in % 200 == 0) {
                List<ServerPlayer> there = in < 1_200 ? all.stream().filter(p -> !ChapterCheck.stray(p)).toList() : all;
                ready(Stages.last(server, there, ""));
            }
            return;
        }
        if (LastNight.ticks() >= 0) { to(sub, ticks); return; }
        if (in == 100) line("the last night: " + LastNight.part() + ", " + LastNight.describe());
        if (GuyFight.now() != null && GuyFight.now().him() != null && in % 60 == 0) hits(GuyFight.now().him(), all.get(in / 60 % all.size()), 10);
        for (ServerPlayer p : all) if (NewPowers.wields(p, NewPowers.AURORA) || NewPowers.wields(p, NewPowers.SUNBORN)) {
            boolean hers = NewPowers.wields(p, NewPowers.AURORA);
            if (ChapterCheck.free(p) && !LastNight.inShop(p) && in % 200 == 20) ChapterCheck.inside(world, p, LastNightGeometry.at(Noonday.site(server), hers ? LastNightGeometry.AURORA : LastNightGeometry.SUNBORN), LastNightGeometry.at(Noonday.site(server), LastNightGeometry.CENTRE));
            if (in % 40 == 0) LastNight.used(p, hers ? NewPowers.AURORA : NewPowers.SUNBORN, 25);
        }
        if (in > 900) { line("the last night: " + LastNight.describe() + "; " + LastNight.skip(server)); to(sub, ticks); }
    }

    /** The morning after: whoever was at supper has been, and everybody has something to say about it. */
    private static boolean after(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, ServerPlayer lead, OldPeter.Shop shop, int ticks, int in, boolean idle) {
        if (sub == 0) {
            if (in < 200) return false;
            for (ServerPlayer p : all) if (!Reborn.did(p, Deed.SUPPED)) fail(p.getScoreboardName() + " was at supper, and it doesn't count");
            to(1, ticks);
            return false;
        }
        ChapterCheck.hour(server, 1_600, 9_000);
        ChapterCheck.keep(world, all, sub < 3 ? shop.middle() : Mending.barn(world).point(7.5, 1, 8.5), 7, sub < 3 ? shop.players() : List.of());
        StoryActorEntity who = sub == 1 ? OldPeter.actor() : sub == 2 ? ClaireBack.actor() : Theresa.actor();
        if (in % 200 == 100 && idle && who != null && !talked) { ChapterCheck.uses(all.get(sub % all.size()), who); talked = true; return false; }
        if (talked && idle && in > 300) { talked = false; if (sub == 3) { over(server, all); return true; } to(sub + 1, ticks); return false; }
        if (in > 3_000) { fail((sub == 1 ? "Peter" : sub == 2 ? "Claire" : "Theresa") + " isn't to be spoken to"); talked = false; if (sub == 3) { over(server, all); return true; } to(sub + 1, ticks); }
        return false;
    }
    private static boolean talked;

    private static void over(MinecraftServer server, List<ServerPlayer> all) {
        for (ServerPlayer p : all) {
            List<Deed> not = new java.util.ArrayList<>();
            for (Deed d : Deed.values()) if (!Reborn.did(p, d)) not.add(d);
            line(p.getScoreboardName() + " at the end of Chapter Two: not done " + not + "; Journal: " + com.jayptucker.heroesevolved.story.StoryLead.next(p));
        }
        line("Chapter Two is over: " + RebornAdmin.status(server));
    }
}
