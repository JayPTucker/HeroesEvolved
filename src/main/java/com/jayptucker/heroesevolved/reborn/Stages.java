package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.dungeon.Dungeon;
import com.jayptucker.heroesevolved.dungeon.DungeonAdmin;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Freighter;
import com.jayptucker.heroesevolved.dungeon.FreighterGeometry;
import com.jayptucker.heroesevolved.dungeon.Lighthouse;
import com.jayptucker.heroesevolved.dungeon.LighthouseGeometry;
import com.jayptucker.heroesevolved.dungeon.Tunnel;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.newworld.LandFirst;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.town.TownPlan;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.turning.NoonGeometry;
import com.jayptucker.heroesevolved.turning.Turning;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Where each scene of the new world's story is begun from, for the admin menu's jump to it ({@code admin/AdminJump}): people
 * are stood where the scene looks for them, and it begins as it always does. Nothing here moves the story's own record
 * ({@link RebornAdmin#to}): that has been done by then.
 *
 * <p>Each answers null once it is so, or why it isn't yet, and is asked again until it is: the town's people are only there once
 * somebody is near enough for them, and a scene only begins once its people have come.</p>
 */
public final class Stages {
    private Stages() {}

    // ------------------------------------------------------------------
    // Who it takes
    // ------------------------------------------------------------------

    /** The quest line {@code n} of the story comes to, or null. */
    private static @Nullable Team.Quest quest(int n) {
        return n <= 2 ? Team.Quest.GIRDERS : n <= 6 ? Team.Quest.TABLE : n <= 8 ? Team.Quest.SHIP : n <= 11 ? Team.Quest.NOONDAY : n <= 13 ? Team.Quest.CRASH : null;
    }
    /** The powers line {@code n}'s quest takes that nobody on the server has. */
    public static List<ResourceLocation> lacks(MinecraftServer server, int n) {
        Team.Quest quest = quest(n);
        return quest == null ? List.of() : Team.lacks(Team.everyone(server), quest);
    }
    /** Whether the quests go on without the people they take ({@link Team#ANYONE}). */
    public static boolean anyone(MinecraftServer server) { return Team.anyone(server); }
    public static void letAnyone(MinecraftServer server) { RebornData.get(server).flag(Team.ANYONE, true); }

    /**
     * Whatever plays or is said of the chapter is broken off, on everybody's screen, and the story stays at the beat it is at.
     * (Two places of one beat are a jump apart, and that moves no record: the first one's film went on over the second.)
     */
    public static void still(MinecraftServer server) { if (Reborn.on(server)) RebornAdmin.to(server, Reborn.beat(server)); }

    // ------------------------------------------------------------------
    // The town
    // ------------------------------------------------------------------

    /** Everyone of {@code who} on a spot of their own, looking at {@code look}. */
    private static void stand(ServerLevel world, List<ServerPlayer> who, List<Vec3> spots, Vec3 look) {
        for (int i = 0; i < who.size(); i++) Gathering.put(who.get(i), world, spots.get(i % spots.size()), look);
    }
    private static List<Vec3> feet(List<BlockPos> spots) { return spots.stream().map(Vec3::atBottomCenterOf).toList(); }
    /** A ring of open ground round {@code middle}, {@code r} blocks off. */
    private static List<Vec3> ring(ServerLevel world, BlockPos middle, double r) {
        List<Vec3> out = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i + .4;
            out.add(NewWorld.ground(world, middle.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r))));
        }
        return out;
    }
    private static @Nullable String marked(ServerLevel world, List<ServerPlayer> who, String marker, String look, String none) {
        List<BlockPos> spots = FirstTown.marked(world, marker), at = FirstTown.marked(world, look);
        if (spots.isEmpty()) return none;
        if (!LandFirst.made(world, spots, 4)) return LandFirst.MAKING;
        stand(world, who, feet(spots), Vec3.atBottomCenterOf(at.isEmpty() ? spots.getFirst().north() : at.getFirst()));
        return null;
    }

    /** Round the town's bell. */
    public static @Nullable String town(ServerLevel world, List<ServerPlayer> who) {
        BlockPos bell = FirstTown.bell(world);
        if (bell == null) return "This world has no first town.";
        if (!LandFirst.made(world, List.of(bell), 8)) return LandFirst.MAKING;
        stand(world, who, ring(world, bell, 4), Vec3.atCenterOf(bell));
        return null;
    }
    /** Round Guynorman's kitchen table. */
    public static @Nullable String table(ServerLevel world, List<ServerPlayer> who) { return marked(world, who, "table_player", "table_middle", "There is no kitchen table in this world's town."); }
    /** He has been told they are all here, and comes to it. */
    public static @Nullable String sit(MinecraftServer server) {
        if (KitchenTable.playing()) return null;
        if (Neighbour.guynorman() == null) return "Guynorman isn't in the lab yet";
        KitchenTable.call(server);
        return KitchenTable.playing() ? null : "Guynorman is still waiting for somebody";
    }
    /** In the street by the picture house once its girders are down: by the shop next door, where nothing lies on the footpath. */
    public static @Nullable String street(ServerLevel world, List<ServerPlayer> who) { return PictureHouse.fallen(world) ? shop(world, who) : girders(world, who); }
    /** Outside the barn, looking out into the wheat: whoever comes in the night comes from there. */
    public static @Nullable String wheat(ServerLevel world, List<ServerPlayer> who) {
        List<BlockPos> spots = FirstTown.marked(world, "barn_arrive"), door = FirstTown.marked(world, "barn_lamp");
        if (spots.isEmpty() || door.isEmpty()) return "There is no barn in this world.";
        if (!LandFirst.made(world, spots, 4)) return LandFirst.MAKING;
        Vec3 at = Vec3.atBottomCenterOf(spots.getFirst());
        stand(world, who, feet(spots), at.add(at.subtract(Vec3.atBottomCenterOf(door.getFirst())).scale(4)));
        return null;
    }
    /** {@code who} turn to look at {@code look}, where they are. */
    public static void look(ServerLevel world, List<ServerPlayer> who, Vec3 look) { for (ServerPlayer p : who) if (p.level() == world) Gathering.put(p, world, p.position(), look); }
    /** Where people get to the barn. */
    public static @Nullable String barn(ServerLevel world, List<ServerPlayer> who) { return marked(world, who, "barn_arrive", "barn_lamp", "There is no barn in this world."); }
    /** Out in the street under the picture house's girders. */
    public static @Nullable String girders(ServerLevel world, List<ServerPlayer> who) { return marked(world, who, "girders_player", "girders_player", "There is no picture house in this world's town."); }
    /** Outside Peter's shop. */
    public static @Nullable String shop(ServerLevel world, List<ServerPlayer> who) {
        TownPlan plan = FirstTown.plan(world);
        BlockPos front = plan == null ? null : Tour.Stop.SHOP.at(plan);
        if (front == null) return "There is no general store in this world's town.";
        if (!LandFirst.made(world, List.of(front), 8)) return LandFirst.MAKING;
        stand(world, who, ring(world, front, 3), Vec3.atCenterOf(front));
        return null;
    }
    /** Inside it, looking at where he stands by day. */
    public static @Nullable String counter(ServerLevel world, List<ServerPlayer> who) { return marked(world, who, "shop_player", "shop_counter", "There is no general store in this world's town."); }
    /** Whether he is there, and they have turned to him. */
    public static @Nullable String peter(ServerLevel world, List<ServerPlayer> who) {
        var him = OldPeter.actor();
        if (him == null) return "Peter isn't in his shop yet";
        look(world, who, him.position().add(0, 1.4, 0));
        return null;
    }

    /** Outside the lab, where Lily waits for them: she is only there while somebody is near. */
    public static @Nullable String lab(ServerLevel world, List<ServerPlayer> who) {
        BlockPos hers = FirstTown.marked(world, "lily_waits").stream().findFirst().orElse(null);
        if (hers == null) return "There is no lab in this world's town.";
        if (!LandFirst.made(world, List.of(hers), 8)) return LandFirst.MAKING;
        List<BlockPos> spots = NewWorld.round(world, hers, 4);
        stand(world, who, spots.isEmpty() ? ring(world, hers, 3) : feet(spots), Vec3.atCenterOf(hers));
        return null;
    }
    /** Whether Lily is out and about. */
    public static @Nullable String lily() { return Lily.actor() == null ? "Lily isn't outside yet" : null; }
    /** Her tour has got as far as Peter's shop, or, {@code over}, to its end. */
    public static @Nullable String tour(MinecraftServer server, boolean over) {
        if (Lily.actor() == null) return "Lily isn't outside yet";
        Tour.Stop next = Tour.next(server);
        if (over ? next == null : next == null || next.ordinal() >= Tour.Stop.SHOP.ordinal() && Reborn.at(server, Beat.TOUR)) return null;
        return Tour.skip(server);
    }
    /** "NO!" begins, or has. */
    public static @Nullable String falls(MinecraftServer server) { return Girders.ticks() >= 0 ? null : over(Girders.skip(server), "\"NO!\" begins."); }
    /** They are running for the barn. */
    public static @Nullable String leave(MinecraftServer server) {
        if (Leaving.playing()) return null;
        ServerLevel world = NewWorld.world(server);
        PictureHouse.Spot spot = world == null ? null : PictureHouse.spot(world);
        if (spot != null) {
            // (The two of them stand in that street already in the story: the girders' own scene brought them, and it hasn't been played.)
            Vec3 at = spot.at(GirdersGeometry.SAFE.x, GirdersGeometry.SAFE.y, GirdersGeometry.SAFE.z);
            if (Lily.actor() == null && StoryActorEntity.spawn(world, Role.LILY, at, 0, Lily.TAG) instanceof StoryActorEntity her) Lily.lend(her);
            if (OldPeter.here(server) && OldPeter.actor() == null) { OldPeter.lend(true); OldPeter.bring(world, BlockPos.containing(at)); }
            // (Nobody's screen has them until that street is awake: they were heard and not seen.)
            if (Lily.actor() == null || Lily.actor().tickCount < 10) return "Lily isn't in the street yet";
            if (OldPeter.here(server) && (OldPeter.actor() == null || OldPeter.actor().tickCount < 10)) return "Peter isn't in the street yet";
        }
        return over(Leaving.skip(server), "They run for the barn.");
    }
    /** The two of them reach for the tracker. */
    public static @Nullable String tracker(MinecraftServer server) { return over(TrackerScene.skip(server), "The two of them reach for it."); }
    private static @Nullable String over(String said, String done) { return said.equals(done) ? null : said; }

    /** Each of them has a radio on Guynorman's channel. */
    public static void radios(List<ServerPlayer> who) { who.forEach(Radios::give); }

    // ------------------------------------------------------------------
    // The ship
    // ------------------------------------------------------------------

    private static Dungeon ship() { return Dungeons.byName(Freighter.NAME); }
    /** At her door, building her first if need be. */
    public static @Nullable String door(List<ServerPlayer> who) {
        String land = DungeonAdmin.land(who.getFirst(), ship());
        if (land != null) return land;
        for (ServerPlayer p : who) {
            String said = DungeonAdmin.goNow(p, ship());
            if (Dungeons.run(Freighter.NAME) == null) return said;
        }
        // (The console's own way puts everyone on the one doorstep: side by side in front of it instead.)
        ServerLevel world = who.getFirst().serverLevel();
        Vec3 step = who.getFirst().position();
        for (int i = 1; i < who.size(); i++) {
            Vec3 at = NewWorld.ground(world, BlockPos.containing(step.x - 2 * ((i + 1) / 4), step.y, step.z + new int[] {0, 2, -2, 4}[i % 4]));
            Gathering.put(who.get(i), world, Math.abs(at.y - step.y) > 2 ? step : at, step.add(10, 1.6, 0));
        }
        return null;
    }
    /** Tomas has got her open. */
    public static @Nullable String opened(MinecraftServer server) {
        if (Ship.shut(server)) return Ship.skip(server);
        // (He may have begun on why she is shut the moment they came up.)
        if (Ship.tomas() != null) Dialogue.end(Dialogue.with(Ship.tomas()));
        return null;
    }
    /** Every room before the After Hold is won, and that one is still to be. */
    public static @Nullable String rooms() {
        Run run = Dungeons.run(Freighter.NAME);
        if (run == null) return "She isn't standing yet";
        if (run.open() > FreighterGeometry.AFTER) DungeonAdmin.reset(ship());
        return run.open() == FreighterGeometry.AFTER ? null : DungeonAdmin.open(ship());
    }
    /** At the last room's door, where the glass is. */
    public static @Nullable String glass(List<ServerPlayer> who) {
        Run run = Dungeons.run(Freighter.NAME);
        if (run == null) return "She isn't standing yet";
        for (int i = 0; i < who.size(); i++) {
            Vec3 to = ShipGeometry.mark(i % 8), look = ShipGeometry.pod(ShipGeometry.HERS);
            Gathering.put(who.get(i), run.level, run.world(to.x, to.y, to.z), run.world(look.x, look.y, look.z));
        }
        return null;
    }
    /** Whether the film at the glass is playing, or has (it can be switched off). */
    public static boolean cold() { return ColdRoom.playing() || ColdRoom.taken(); }
    /** The film at the glass is over, and the Navigator is loose. */
    public static @Nullable String loose(MinecraftServer server) {
        if (!ColdRoom.playing()) return ColdRoom.taken() ? null : "Her film hasn't begun";
        ColdRoom.skip(server);
        return null;
    }

    // ------------------------------------------------------------------
    // Noonday
    // ------------------------------------------------------------------

    private static @Nullable String noonday(MinecraftServer server, List<ServerPlayer> who, java.util.function.BiFunction<Site, Integer, Vec3> spot, java.util.function.Function<Site, Vec3> look) {
        ServerLevel world = NewWorld.world(server);
        Site site = world == null ? null : Noonday.site(server);
        if (site == null) return "There is no Noonday near this world's town.";
        List<BlockPos> at = new ArrayList<>(List.of(BlockPos.containing(look.apply(site))));
        for (int i = 0; i < who.size(); i++) at.add(BlockPos.containing(spot.apply(site, i)));
        if (!LandFirst.made(world, at, 4)) return LandFirst.MAKING;
        for (int i = 0; i < who.size(); i++) Gathering.put(who.get(i), world, spot.apply(site, i), look.apply(site));
        return null;
    }
    /** Just inside the gate, in the Director's yard. */
    public static @Nullable String yard(MinecraftServer server, List<ServerPlayer> who) {
        return noonday(server, who, (site, i) -> NoonGeometry.at(site, Yard.spot(i)), NoonGeometry::centre);
    }
    /** On the last stair, at the iron, with the pass for its slot. */
    public static @Nullable String iron(MinecraftServer server, List<ServerPlayer> who) {
        String no = noonday(server, who, (site, i) -> TowerGeometry.at(site, new Vec3(TowerGeometry.HALL_X + .5 + i % 3, TowerGeometry.HALL_Y, TowerGeometry.HALL_Z + 2.5 + i / 3)),
                site -> TowerGeometry.at(site, new Vec3(TowerGeometry.HALL_X + 1.5, TowerGeometry.HALL_Y + 1, TowerGeometry.HALL_Z)));
        if (no != null) return no;
        for (ServerPlayer p : who) if (!p.getInventory().contains(new ItemStack(ModItems.SURVEY_PASS.get()))) {
            ItemStack pass = new ItemStack(ModItems.SURVEY_PASS.get());
            if (!p.getInventory().add(pass)) p.drop(pass, false);
        }
        return null;
    }
    /** In the locked room itself, round its table. */
    public static @Nullable String hall(MinecraftServer server, List<ServerPlayer> who) {
        return noonday(server, who, (site, i) -> TowerGeometry.at(site, TowerGeometry.hallMark(i)), site -> TowerGeometry.at(site, TowerGeometry.TABLE));
    }
    /** The run is on. */
    public static @Nullable String running() { return LastRun.running() ? null : "The lamps haven't gone out"; }
    /** At the top of the tower, by the iron door. */
    public static @Nullable String top(MinecraftServer server) { return over(LastRun.skip(server), "They are at the iron door."); }

    /** Whether the film at the iron door is playing, or has (it can be switched off). */
    public static boolean door(MinecraftServer server) { return IronDoor.playing() || shut(server); }
    /** Whether that is behind them. */
    private static boolean shut(MinecraftServer server) { return Reborn.from(server, Beat.AFTER); }
    /** That film, from everyone standing in front of the shut door: the title, and the sky after it. */
    public static @Nullable String sky(MinecraftServer server) { return shut(server) ? null : over(IronDoor.late(server), IronDoor.LATE); }
    /** That film is over, and they are as it leaves them. */
    public static @Nullable String after(MinecraftServer server) {
        if (!shut(server)) IronDoor.skip(server);
        return shut(server) ? null : "The door hasn't shut";
    }
    /** Outside Guynorman's door, a few steps from the note on it. */
    public static @Nullable String note(ServerLevel world, List<ServerPlayer> who) {
        BlockPos note = Aftermath.note(world), front = Aftermath.before(world, 8);
        if (note == null || front == null) return "There is no lab in this world's town.";
        if (!LandFirst.made(world, List.of(note, front), 8)) return LandFirst.MAKING;
        BlockPos ground = BlockPos.containing(NewWorld.ground(world, front));
        List<BlockPos> spots = NewWorld.round(world, ground, 3);
        stand(world, who, spots.isEmpty() ? List.of(Vec3.atBottomCenterOf(ground)) : feet(spots), Vec3.atCenterOf(note));
        return null;
    }
    /** They have read it. */
    public static @Nullable String read(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        BlockPos note = world == null ? null : Aftermath.note(world);
        if (note == null) return "There is no lab in this world's town.";
        if (Reborn.at(server, Beat.AFTER)) Aftermath.read(server, world, note);
        return Reborn.at(server, Beat.DONE) ? null : "The note isn't up yet";
    }

    // ------------------------------------------------------------------
    // Chapter Two
    // ------------------------------------------------------------------

    /** Where the light came down is found and dug, and they are after its smoke. */
    public static @Nullable String crash(MinecraftServer server) {
        if (!CrashSite.dug(server)) return "the wood it came down in is still being looked for";
        if (Reborn.at(server, Beat.SMOKE)) Smoke.skip(server);
        return null;
    }
    /** Nobody is left there but whoever is behind the tree. */
    public static @Nullable String quiet(MinecraftServer server) { return Listeners.won(server) ? null : over(Listeners.skip(server), Listeners.QUIET); }
    /** On the ploughed ground, out of anything's hearing; or, {@code near}, before the tree. */
    public static @Nullable String furrow(ServerLevel world, List<ServerPlayer> who, boolean near) {
        CrashGeometry.Place place = CrashSite.place(world.getServer());
        if (place == null) return "the wood it came down in is still being looked for";
        List<Vec3> spots = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            double[] at = near ? CrashGeometry.STAND[i] : new double[] {CrashGeometry.LENGTH - 8 + 2 * (i / 4), (i % 4 - 1.5) * 2 };
            world.getChunk(BlockPos.containing(place.at(at)));
            spots.add(CrashSite.stand(world, place, at));
        }
        stand(world, who, spots, near ? CrashSite.stand(world, place, CrashGeometry.OUT).add(0, 1.5, 0) : Vec3.atCenterOf(place.crater()));
        return null;
    }
    /** She is with them. */
    public static @Nullable String claire(ServerLevel world, List<ServerPlayer> who) {
        StoryActorEntity her = ClaireBack.actor();
        if (her == null || her.level() != world) return "Claire isn't there yet";
        look(world, who, her.position().add(0, 1.4, 0));
        return null;
    }

    // ---- at Guynorman's again

    /** He has seen that Claire is there: she comes in with them, and supper begins. */
    public static @Nullable String supper(ServerLevel world) {
        StoryActorEntity her = ClaireBack.actor();
        PictureHouse.Spot lab = TrackerScene.lab(world);
        if (Supper.playing()) return null;
        if (lab == null) return "This world has no lab.";
        if (her == null) return "Claire isn't there yet";
        if (com.jayptucker.heroesevolved.turning.Neighbour.guynorman() == null) return "Guynorman isn't in the lab yet";
        if (!Hammering.inside(lab, her.position())) her.place(lab.at(7.5, 1, 22.6), 0);
        return "Supper hasn't begun";
    }
    /** Dusk, {@code nights} nights after he threw them out. */
    public static @Nullable String evening(ServerLevel world, int nights) {
        Hammering.evening(world, nights);
        return null;
    }
    /** By the bench outside Peter's shop. */
    public static @Nullable String bench(ServerLevel world, List<ServerPlayer> who) {
        OldPeter.Shop shop = OldPeter.there(world);
        if (shop == null || shop.bench().isEmpty()) return "Peter doesn't keep the shop in this world.";
        BlockPos bench = shop.bench().getFirst();
        stand(world, who, NewWorld.round(world, bench.relative(shop.out(), 3), 3).stream().map(Vec3::atBottomCenterOf).toList(), Vec3.atCenterOf(bench));
        return null;
    }
    /** The hatch under his map table is open, and everything under it is as he left it. */
    public static @Nullable String open(MinecraftServer server) { return RebornData.get(server).flag(Hammering.BELOW) ? null : "The rooms under the lab aren't ready yet"; }
    /** At the foot of his ladder. */
    public static @Nullable String below(ServerLevel world, List<ServerPlayer> who) { return marked(world, who, "downstairs_foot", "downstairs_papers", "There is nothing under the lab in this world."); }

    /** The hour of the night he comes to town at. */
    public static @Nullable String three(ServerLevel world) {
        ServerLevel clock = world.getServer().overworld();
        clock.setDayTime(Math.max(clock.getDayTime(), NightCall.comes(RebornData.get(world.getServer()).since)));
        return null;
    }
    /** That evening, or the next one: Theresa has supper ready in the barn. */
    public static @Nullable String supperTime(ServerLevel world) {
        ServerLevel clock = world.getServer().overworld();
        long now = clock.getDayTime(), hour = Math.floorMod(now, com.jayptucker.heroesevolved.village.Days.DAY);
        if (!Mending.evening(clock)) clock.setDayTime(now - hour + Mending.EVENING + (hour >= Mending.LATE ? com.jayptucker.heroesevolved.village.Days.DAY : 0));
        return null;
    }
    /** He has broken the first door already. */
    public static @Nullable String knocks(ServerLevel world, List<ServerPlayer> who) {
        if (NightCall.playing()) return null;
        NightTown town = NightTown.of(world);
        if (town == null) return "The street isn't all there yet";
        NightCall.begin(town, who, false);
        return null;
    }

    /** At the shore end of its jetty; whoever it takes is taken from there. */
    public static @Nullable String lighthouse(ServerLevel world, List<ServerPlayer> who) {
        String no = DungeonAdmin.land(who.getFirst(), Dungeons.byName(Lighthouse.NAME));
        if (no != null) return no;
        for (ServerPlayer p : who) DungeonAdmin.goNow(p, Dungeons.byName(Lighthouse.NAME));
        return null;
    }
    /** Its three rooms are won, whoever was under it is up, and they are all in the hall. */
    public static @Nullable String keeper(ServerLevel world, List<ServerPlayer> who) {
        Run run = Dungeons.run(Lighthouse.NAME);
        if (run == null) return "The lighthouse isn't built";
        while (run.open() < LighthouseGeometry.TOP) DungeonAdmin.open(run.plan);
        // (It takes whoever has Sunborn first, if somebody has: up at once, with the rest.)
        if (Undercroft.held(world.getServer()) == null) Undercroft.skip(world.getServer());
        if (Undercroft.held(world.getServer()) != null) Undercroft.skip(world.getServer());
        for (ServerPlayer p : who) { Gathering.put(p, world, Lighthouse.inside(run), run.world(LighthouseGeometry.MX, LighthouseGeometry.GROUND + 2, LighthouseGeometry.MZ)); Dungeons.rightly(p, p.position()); }
        return null;
    }

    /** The nine have been counted in, and he has the second page on his counter. */
    public static @Nullable String counted(MinecraftServer server) {
        if (Reborn.at(server, Beat.MORNING)) CountedIn.skip(server);
        return Reborn.from(server, Beat.COUNTED) ? null : "They aren't home yet";
    }
    /** Hugh has said where it is, and they are at the mouth of it with him. */
    public static @Nullable String tunnel(ServerLevel world, List<ServerPlayer> who) {
        String no = DungeonAdmin.land(who.getFirst(), Dungeons.byName(Tunnel.NAME));
        if (no != null) return no;
        if (!RedLamp.told(world.getServer())) RedLamp.tells(world.getServer());
        for (ServerPlayer p : who) DungeonAdmin.goNow(p, Dungeons.byName(Tunnel.NAME));
        return null;
    }
    /** At the foot of the third mast, turned; with {@code seen}, he has come for it already. */
    public static @Nullable String mast(MinecraftServer server, List<ServerPlayer> who, boolean seen) {
        ServerLevel world = NewWorld.world(server);
        BlockPos foot = world == null ? null : SecondPage.mast(world);
        if (foot == null) return "No relay station within reach.";
        if (!LandFirst.made(world, List.of(foot), 24)) return LandFirst.MAKING;
        Site site = ThirdMast.site(world);
        if (site == null) return LandFirst.MAKING;
        RebornData.get(server).flag(ThirdMast.SEEN, seen);
        for (int i = 0; i < who.size(); i++) Gathering.put(who.get(i), world, KiteGeometry.crowd(site, i), KiteGeometry.lamp(site));
        return null;
    }

    /** In Noonday's yard on the last night: at the start of it, past the first film ({@code "yard"}), or up on the light ({@code "light"}). */
    public static @Nullable String last(MinecraftServer server, List<ServerPlayer> who, String stop) {
        String no = ring(server, who);
        if (no != null) return no;
        RebornData.get(server).flag(LastNight.SEEN, !stop.isEmpty());
        RebornData.get(server).flag(LastNight.UP, stop.equals("light"));
        return null;
    }

    /** By Noonday's ring, with nothing begun. */
    public static @Nullable String ring(MinecraftServer server, List<ServerPlayer> who) {
        ServerLevel world = NewWorld.world(server);
        Site site = world == null ? null : Turning.noonday(world, who.getFirst().serverLevel() == world ? who.getFirst().blockPosition() : world.getSharedSpawnPos());
        if (site == null) return "Noonday isn't within reach of there.";
        Vec3 middle = NoonGeometry.centre(site);
        if (!LandFirst.made(world, List.of(BlockPos.containing(middle)), 24)) return LandFirst.MAKING;
        for (int i = 0; i < who.size(); i++) Gathering.put(who.get(i), world, NoonGeometry.at(site, Yard.spot(i)), middle);
        return null;
    }
}
