package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.dungeon.DungeonAdmin;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Freighter;
import com.jayptucker.heroesevolved.dungeon.FreighterGeometry;
import com.jayptucker.heroesevolved.dungeon.FreighterRooms;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.LandingAhead;
import com.jayptucker.heroesevolved.newworld.LandFirst;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldAdmin;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.companion.PeterStage;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.town.Barn;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.turning.Neighbour;
import com.jayptucker.heroesevolved.turning.NoonFight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * For {@code uitest/MultiplayerCheckServer}'s {@code -PcheckOnly=chapter} (four players, every run with {@code -PcheckPlayers=4}):
 * Volume Two, Chapter One, from the fall to the note on the door, as four real games on a real server meet it. The story is never told
 * where to be: this only takes the four of them where the Journal sends them, brings the hour on, and strikes what has to be beaten.
 * Every conversation is read, answered and closed by a real client ({@link ChapterCheckClient}), in the box, and at every scene one of
 * them is left somewhere else to be asked to come. A beat that never moves on is a failure, with everything known about it; then the
 * console skips it, so one fault doesn't hide the ones after it.
 */
public final class ChapterCheck {
    private ChapterCheck() {}

    /** The longest a beat may take, in ticks, before it counts as stuck. */
    private static final int LONGEST = 9_000;
    /** Somebody left behind to be asked has this long to be brought. */
    private static final int ASKED = 1_500;

    /** {@code -Dheroes.check.from=<beat>}: from there on, in a world where the four of them have crossed already, instead of from the fall. */
    public static final String FROM = System.getProperty("heroes.check.from", "");
    /** {@code -Dheroes.check.two=true}: Chapter Two ({@link SecondCheck}) instead of Chapter One, from the fall and then straight on to the note on the door. */
    public static final boolean TWO = Boolean.getBoolean("heroes.check.two") || !FROM.isEmpty() && Beat.byId(FROM).from(Beat.DONE);

    private static int step, ticks, total, sub, subTicks, strayed;
    private static Beat beat;
    private static Consumer<String> line, fail;
    private static List<String> names = List.of();
    /** Whoever is left behind at this scene to be asked, by name, or "". */
    private static String stray = "";
    private static final Map<String, Vec3> LEFT = new HashMap<>();
    private static boolean died;
    private static long began, last, slowest;

    /** One tick of it; true once it is over. */
    public static boolean tick(MinecraftServer server, List<String> who, Consumer<String> says, Consumer<String> fails) {
        line = says;
        fail = fails;
        names = who;
        ticks++;
        subTicks++;
        total++;
        List<ServerPlayer> all = all(server);
        if (all.size() < who.size()) { if (ticks > 1_200) { fail.accept("only " + all.size() + " of " + who.size() + " are on the server"); return true; } return false; }
        if (step == 0 && !FROM.isEmpty()) {
            // (The world of an earlier run, and the four of them as they were left in it.)
            line.accept(RebornAdmin.to(server, Beat.byId(FROM)));
            if (TWO) second(all);
            began = System.currentTimeMillis();
            step = 2;
            ticks = 0;
        }
        try { return step == 0 ? crosses(server, all) : step == 1 ? lands(server, all) : plays(server, all); }
        catch (RuntimeException broken) {
            com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.error("The chapter check broke", broken);
            fail.accept("the check itself broke at " + Reborn.beat(server) + ": " + broken);
            return true;
        }
    }

    /** The four of them as they are now (somebody who died is somebody else to the game). */
    private static List<ServerPlayer> all(MinecraftServer server) {
        List<ServerPlayer> out = new ArrayList<>();
        for (String name : names) { ServerPlayer p = server.getPlayerList().getPlayerByName(name); if (p != null) out.add(p); }
        return out;
    }

    // ------------------------------------------------------------------
    // The fall
    // ------------------------------------------------------------------

    private static boolean crosses(MinecraftServer server, List<ServerPlayer> all) {
        // As they come to the hole: four old powers, one of them Hiro's, and Peter through it before them.
        List<ResourceLocation> old = List.of(ModAbilities.TIME_MANIPULATION.getId(), ModAbilities.PYROKINESIS.getId(), ModAbilities.CRYOKINESIS.getId(), ModAbilities.TELEKINESIS.getId());
        PeterStage.crossed(server);
        // (The hole makes the land each comes down on while its films play, one of them at a time.)
        long now = System.nanoTime();
        if (ticks > 1) slowest = Math.max(slowest, now - last);
        last = now;
        if (ticks < 2_400) for (ServerPlayer p : all) if (!LandingAhead.made(p)) return false;
        line.accept("the land under them is made after " + ticks + " ticks, the slowest of them " + slowest / 1_000_000 + " ms");
        for (int i = 0; i < all.size(); i++) {
            ServerPlayer p = all.get(i);
            p.setGameMode(GameType.SURVIVAL);
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(old.get(i % old.size())));
            line.accept(NewWorldAdmin.crossNow(p));
        }
        began = System.currentTimeMillis();
        step = 1;
        ticks = 0;
        return false;
    }

    private static boolean lands(MinecraftServer server, List<ServerPlayer> all) {
        ServerLevel world = NewWorld.world(server);
        if (ticks % 400 == 0) line.accept("t=" + ticks + " " + Landfall.status());
        if (ticks > LONGEST) { fail.accept("they never landed: " + Landfall.status()); return true; }
        if (all.stream().anyMatch(p -> Landfall.falling(p) || p.level() != world || !p.onGround() && !p.isInWater()) || !Reborn.on(server) || ticks < 100) return false;
        line.accept("everyone is down after " + ticks + " ticks (" + (System.currentTimeMillis() - began) / 1000 + " s): " + all.stream().map(p -> p.getGameProfile().getName() + " " + p.blockPosition().toShortString()).toList()
                + ", the town's bell at " + FirstTown.bell(world));
        if (TWO) { line.accept(RebornAdmin.to(server, Beat.DONE)); second(all); }
        step = 2;
        ticks = 0;
        return false;
    }

    /** The four it takes, as Chapter One would have left them. */
    private static void second(List<ServerPlayer> all) {
        List<ResourceLocation> has = List.of(NewPowers.REDSHIFT, NewPowers.WORLDWALKING, NewPowers.AURORA, NewPowers.SUNBORN);
        for (int i = 0; i < all.size(); i++) {
            ServerPlayer p = all.get(i);
            p.setGameMode(GameType.SURVIVAL);
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(has.get(i % has.size())));
            com.jayptucker.heroesevolved.progression.PlayerProgressionService.setPowerLevel(p, 20);
            com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
            Radios.give(p);
        }
        line.accept("they have " + powers(all));
    }

    // ------------------------------------------------------------------
    // The chapter
    // ------------------------------------------------------------------

    private static boolean plays(MinecraftServer server, List<ServerPlayer> all) {
        ServerLevel world = NewWorld.world(server);
        Beat now = Reborn.beat(server);
        if (now != beat) {
            line.accept("beat " + (beat == null ? "none" : beat.id()) + " took " + ticks + " ticks; now " + now.id() + " (day " + RadioCalls.day(server) + ", hour " + hour(server) + "; " + powers(all) + ")");
            beat = now;
            ticks = 0;
            to(0);
            stray = "";
        }
        // Nobody starves, burns or drowns while they are taken about; a blow is still a blow.
        if (total % 20 == 0) for (ServerPlayer p : all) if (p.isAlive()) {
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 3, false, false, false));
            p.getFoodData().setFoodLevel(20);
            // (Nobody is at their keys: nothing would come at night for somebody who has walked away from them.)
            p.resetLastActionTime();
            if (p.getHealth() < p.getMaxHealth() * .5F && !Landfall.falling(p)) p.heal(4);
        }
        if (ticks > LONGEST) {
            fail.accept("the story never got past " + beat.id() + " (part " + sub + " of it): " + told(server, all));
            RebornAdmin.to(server, beat.step(1));
            return false;
        }
        if (ticks % 600 == 599) line.accept("still at " + beat.id() + ", part " + sub + ": " + told(server, all));
        if (total % 10 != 0) return false;
        // (A beat begins on any tick: its own count keeps step with the tenths this looks at.)
        ticks -= ticks % 10;
        subTicks -= subTicks % 10;
        if (all.stream().anyMatch(p -> !p.isAlive())) return false;
        ServerPlayer lead = all.getFirst();
        if (TWO) return SecondCheck.plays(server, world, all, lead, beat, ticks);
        switch (beat) {
            case TOWN -> town(server, world, all, lead);
            case PATCHED -> {
                hour(server, 1_500, 9_000);
                Vec3 out = marked(world, "lily_waits", 0);
                keep(world, all, out, 9, List.of());
                if (Lily.actor() != null && idle(all) && ticks % 60 == 0) Lily.talk(lead, Lily.actor());
            }
            case TOUR -> tour(server, world, all, lead);
            case GIRDERS -> { if (ticks > 3_000 && !Girders.playing() && !Leaving.playing()) { fail.accept("nobody ran for the barn: " + told(server, all)); Leaving.skip(server); ticks = 0; } }
            case BARN -> barn(server, world, all);
            case LOW -> low(server, world, all, lead);
            case SHOP -> { if (ticks > 200) hour(server, 1_600, 9_000); }
            case VISITED -> visited(server, world, all, lead);
            case CALL -> {
                if (ticks < 260) return false;
                hour(server, 1_600, 11_000);
                Vec3 table = marked(world, "table_middle", 0);
                scene(world, all, table, 6, FirstTown.marked(world, "table_player"));
            }
            case TRACKER -> wall(server, world, all, true);
            case SHIP -> ship(server, world, all, lead);
            case ABOARD -> aboard(server, world, all);
            case GLASS -> glass(server, world, all);
            case FAR -> far(server, world, all, lead);
            case NOONDAY -> { if (QuestWalls.NOONDAY.torn(server)) yard(server, world, all); else wall(server, world, all, false); }
            case HALL -> hall(server, world, all, lead);
            case RUN -> run(server, world, all);
            case AFTER -> {
                if (ticks < 200) return false;
                BlockPos note = Aftermath.note(world), before = Aftermath.before(world, 3);
                hour(server, 1_600, 11_000);
                keep(world, all, Vec3.atBottomCenterOf(before), 12, List.of());
                if (ticks % 100 == 0) put(world, lead, Vec3.atBottomCenterOf(before), Vec3.atCenterOf(note));
            }
            case DONE -> { return over(server, world, all, lead); }
        }
        return false;
    }

    private static void town(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, ServerPlayer lead) {
        hour(server, 1_500, 9_000);
        Vec3 out = marked(world, "lily_waits", 0), table = marked(world, "table_middle", 0);
        switch (sub) {
            // Where they walk in, and somebody waves at them.
            case 0 -> {
                keep(world, all, out, 12, List.of());
                if (subTicks > 100 && Reborn.missing(server).isEmpty() && Lily.actor() != null) to(1);
            }
            case 1 -> { if (idle(all)) { Lily.talk(lead, Lily.actor()); to(2); } }
            case 2 -> { if (subTicks > 60 && idle(all)) to(3); }
            // In at his door, and one of them still out in the town.
            case 3 -> {
                StoryActorEntity he = Neighbour.guynorman();
                if (KitchenTable.playing()) { strays(all, 1); to(4); }
                else if (he == null) keep(world, all.subList(0, 1), Vec3.atBottomCenterOf(FirstTown.marked(world, "table_player").getFirst()), 6, List.of());
                else { keep(world, all.subList(0, 1), he.position(), 3, List.of()); if (idle(all) && subTicks % 80 == 0) Neighbour.talk(lead, he); }
            }
            default -> {
                scene(world, all, table, 6, FirstTown.marked(world, "table_player"));
                if (!KitchenTable.playing() && subTicks > 400) to(3);
            }
        }
    }

    private static void tour(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, ServerPlayer lead) {
        if (!Girders.playing()) hour(server, 1_500, 9_000);
        StoryActorEntity her = Lily.actor();
        if (Girders.ticks() >= 0 || Leaving.playing()) return;
        if (Tour.next(server) == null) {
            if (sub < 1) { strays(all, 2); to(1); }
            Vec3 middle = marked(world, "girders_player", 0);
            scene(world, all, middle, 7, FirstTown.marked(world, "girders_player"));
            return;
        }
        if (her == null) { keep(world, all, marked(world, "lily_waits", 0), 9, List.of()); return; }
        if (PeterScene.playing()) {
            OldPeter.Shop shop = OldPeter.shop(world);
            if (shop != null) { if (!LEFT.containsKey("shop")) { strays(all, 3); LEFT.put("shop", Vec3.ZERO); } scene(world, all, shop.middle(), 6, shop.players()); }
            return;
        }
        if (!idle(all)) return;
        if (!Tour.going()) { keep(world, all, her.position(), 6, List.of()); if (ticks % 60 == 0) Lily.talk(lead, her); return; }
        keep(world, all, her.position(), 7, List.of());
    }

    private static void barn(MinecraftServer server, ServerLevel world, List<ServerPlayer> all) {
        Barn.Spot barn = FirstTown.barn(world);
        if (barn == null) { fail.accept("this town has no barn"); RebornAdmin.to(server, Beat.SHOP); return; }
        if (ticks < 200 || !idle(all)) return;
        // Peter needs as long as it takes to get to town and back.
        if (ticks < 1_100) { keep(world, all, BarnNight.middle(barn), 9, FirstTown.marked(world, "barn_arrive")); return; }
        if (sub == 0) { strays(all, 0); to(1); }
        hour(server, 13_800, 20_000);
        scene(world, all, BarnNight.middle(barn), 9, FirstTown.marked(world, "barn_arrive"));
    }

    /** The rest of that night, when the First has felt one of them wake and the tall ones come, and the morning after. */
    private static void low(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, ServerPlayer lead) {
        Barn.Spot barn = FirstTown.barn(world);
        if (barn == null) return;
        Vec3 in = BarnNight.middle(barn), field = ground(world, Vec3.atCenterOf(barn.door().relative(barn.facing(), 30)));
        switch (sub) {
            case 0 -> { if (ticks > 200 && idle(all) && !BarnNight.playing()) { hour(server, 12_900, 16_500); keep(world, all, field, 10, List.of()); to(3); } }
            case 1 -> {
                keep(world, all, in, 9, FirstTown.marked(world, "barn_arrive"));
                if (RebornData.get(server).flag("barn:dawn") && !BarnNight.playing() && idle(all) && subTicks > 200) { line.accept("the morning has been: " + powers(all)); to(5); }
                else if (subTicks > 1_600) { fail.accept("Peter never came at first light: " + told(server, all)); to(5); }
            }
            case 2 -> { if (idle(all) && subTicks > 200) { line.accept("they have been: " + com.jayptucker.heroesevolved.nights.NightsAdmin.status(server)); hour(server, 100, 900); to(1); } }
            case 3 -> {
                if (idle(all)) keep(world, all, field, 24, List.of());
                List<EndbornEntity> they = world.getEntitiesOfClass(EndbornEntity.class, lead.getBoundingBox().inflate(80), EndbornEntity::isAlive);
                // One of them goes down out there, for good, and wakes again in their own game.
                if (!died && they.size() > 1 && subTicks > 900) {
                    died = true;
                    ServerPlayer p = all.getLast();
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CLOCK));
                    line.accept(p.getGameProfile().getName() + " dies in the first visit");
                    p.removeAllEffects();
                    p.hurt(p.damageSources().genericKill(), 1_000);
                    to(4);
                }
                if (RebornData.get(server).flag(Reborn.VISITED)) to(2);
            }
            case 4 -> {
                if (subTicks < 120) return;
                ServerPlayer p = all.getLast();
                if (!p.getInventory().contains(s -> s.is(net.minecraft.world.item.Items.CLOCK))) fail.accept(p.getGameProfile().getName() + " lost what they carried in the first visit: it is a mission, and keeps everything");
                line.accept(p.getGameProfile().getName() + " woke again at " + p.blockPosition().toShortString() + " in " + p.level().dimension().location());
                if (p.level() != world) fail.accept(p.getGameProfile().getName() + " woke in " + p.level().dimension().location() + ", not in the new world");
                to(6);
            }
            case 6 -> {
                keep(world, all, field, 24, List.of());
                if (total % 60 == 0) world.getEntitiesOfClass(EndbornEntity.class, lead.getBoundingBox().inflate(80), EndbornEntity::isAlive).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(lead)))
                        .ifPresent(e -> { e.invulnerableTime = 0; e.hurt(lead.damageSources().playerAttack(lead), e.getMaxHealth()); });
                if (RebornData.get(server).flag(Reborn.VISITED)) to(2);
            }
            default -> { if (idle(all)) { if (RadioCalls.day(server) < RadioCalls.OPENS) hour(server, 1_600, 1_700); else hour(server, 1_600, 9_000); } }
        }
    }

    private static void visited(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, ServerPlayer lead) {
        OldPeter.Shop shop = OldPeter.shop(world);
        if (shop == null) { fail.accept("Peter has no shop"); RebornAdmin.to(server, Beat.CALL); return; }
        hour(server, 1_600, 9_000);
        switch (sub) {
            case 0 -> {
                keep(world, all, shop.middle(), 7, shop.players());
                if (OldPeter.actor() != null && idle(all) && subTicks % 80 == 0) uses(lead, OldPeter.actor());
                if (RebornData.get(server).flag(Reborn.TOLD_PETER)) { line.accept("Peter has been told"); to(1); }
                else if (subTicks > 2_400) { fail.accept("nobody could tell Peter: " + told(server, all)); to(1); }
            }
            case 1 -> { if (idle(all) && subTicks > 200) to(2); }
            // On to the day he calls, a morning at a time.
            default -> { if (idle(all) && subTicks % 200 == 0 && RadioCalls.day(server) < RadioCalls.calls(server)) { nextDay(server); line.accept("day " + RadioCalls.day(server) + " of " + RadioCalls.calls(server)); } }
        }
    }

    // ------------------------------------------------------------------
    // The walls, the ship
    // ------------------------------------------------------------------

    /** The two of them tear the wall that keeps {@code ship}, or Noonday, with their own hands: the Combo key, the one and then the other. */
    private static void wall(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, boolean ship) {
        if (ticks < 100) return;
        if (!ship && NoonFight.now() != null) return;
        QuestWalls.Wall wall = ship ? QuestWalls.SHIP : QuestWalls.NOONDAY;
        ServerPlayer aurora = whose(all, NewPowers.AURORA), sunborn = whose(all, NewPowers.SUNBORN);
        if (aurora == null || sunborn == null) { fail.accept("the tracker's two aren't awake: " + powers(all)); for (ServerPlayer p : all) line.accept(com.jayptucker.heroesevolved.newpower.Sleepers.status(p)); RebornAdmin.to(server, beat.step(1)); return; }
        Vec3 door = ship ? ship(all.getFirst(), -34) : noon(world, 20.5, -34);
        if (door == null) return;
        Vec3 on = ship ? ship(all.getFirst(), 0) : noon(world, 20.5, 0);
        switch (sub) {
            case 0 -> {
                hour(server, 1_600, 5_000);
                // From a little way off first, as they would walk up to it.
                Vec3 far = ship ? ship(all.getFirst(), -90) : noon(world, 20.5, -80);
                keep(world, all, far, 8, List.of());
                if (subTicks > 300) to(1);
            }
            case 1 -> {
                hour(server, 1_600, 9_000);
                if (wall.torn(server)) {
                    line.accept("the wall round " + (ship ? "the ship" : "Noonday") + " is torn");
                    to(2);
                    return;
                }
                if (TrueBlue.running(aurora)) return;
                if (subTicks % 200 == 10) {
                    for (ServerPlayer p : all) if (p != aurora && p != sunborn) put(world, p, door.add(-4, 0, all.indexOf(p) * 1.5), on);
                    // (Wherever the ground is level enough for two of them, side by side, and nobody ends up in a tree.)
                    Vec3 way = on.subtract(door).multiply(1, 0, 1).normalize(), side = new Vec3(-way.z, 0, way.x);
                    for (int k = subTicks / 200, tried = 0; tried < 40; k++, tried++) {
                        Vec3 at = door.add(side.scale((k % 2 == 0 ? 1 : -1) * (k % 20) * 1.5)).add(way.scale(k % 3)), a = ground(world, at.add(side.scale(.8))), b = ground(world, at.add(side.scale(-.8)));
                        if (Math.abs(a.y - b.y) > .6 && tried < 39 || a.y > door.y + 5 && tried < 39 || world.getBlockState(BlockPos.containing(a).below()).is(net.minecraft.tags.BlockTags.LOGS)
                                || !world.getFluidState(BlockPos.containing(a).below()).isEmpty() || !world.getFluidState(BlockPos.containing(b).below()).isEmpty()) continue;
                        put(world, aurora, a, on);
                        put(world, sunborn, b, on);
                        break;
                    }
                    PlayerEnergyService.restore(aurora, 1_000);
                    PlayerEnergyService.restore(sunborn, 1_000);
                }
                if (subTicks % 200 == 60) { boolean held = TrueBlue.press(aurora), taken = TrueBlue.press(sunborn); line.accept("they press the Combo key at the wall: " + held + ", " + taken + "; " + wall.describe(server)); }
                if (subTicks > 3_000) { fail.accept("True Blue never tore the wall round " + (ship ? "the ship: " : "Noonday: ") + wall.describe(server) + "; " + told(server, all)); wall.torn(server, true); to(2); }
            }
            default -> {
                hour(server, 1_600, 9_000);
                if (!ship) return;
                Vec3 him = Ship.tomas() == null ? ship(all.getFirst(), -8) : Ship.tomas().position().add(-3, 0, 0);
                if (idle(all)) keep(world, all, him, 4, List.of());
            }
        }
    }

    /** {@code x} along the ship's own drawing, off her bow, on the ground there: building her first if nobody has been near. */
    private static Vec3 ship(ServerPlayer p, double x) {
        Run run = Dungeons.run(Freighter.NAME);
        if (run == null) { if (!LandFirst.waiting(p)) line.accept(DungeonAdmin.go(p, Dungeons.ALL.getFirst())); return null; }
        return ground(run.level, run.world(x, 3, FreighterGeometry.WIDTH / 2.0));
    }
    private static Vec3 noon(ServerLevel world, double x, double z) {
        Site site = Noonday.site(world.getServer());
        return site == null ? null : ground(world, TowerGeometry.at(site, new Vec3(x, 17, z)));
    }

    private static void ship(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, ServerPlayer lead) {
        hour(server, 1_600, 9_000);
        EndbornEntity he = Ship.tomas();
        if (he == null || !idle(all)) return;
        if (Ship.shut(server)) {
            keep(world, all, he.position().add(-3, 0, 0), 5, List.of());
            if (ticks % 80 == 0 && he.act() == EndbornEntity.Act.SIT) uses(lead, he);
        }
    }

    private static void aboard(MinecraftServer server, ServerLevel world, List<ServerPlayer> all) {
        Run run = Dungeons.run(Freighter.NAME);
        if (run == null || ColdRoom.playing()) return;
        if (sub == 0) { if (ticks > 200) to(1); return; }
        int room = run.open();
        // Each room as far as its fight has begun and been seen, and then it is won for them.
        if (room < FreighterGeometry.AFTER) {
            var in = FreighterGeometry.ROOMS.get(room).inside();
            Vec3 at = run.world((in.minX() + in.maxX() + 1) / 2.0, in.minY(), (in.minZ() + in.maxZ() + 1) / 2.0);
            if (subTicks % 100 == 0) for (int i = 0; i < all.size(); i++) inside(world, all.get(i), at.add((i - 1.5) * 1.2, 0, 0), at.add(10, 0, 0));
            if (subTicks > 400) { line.accept("room " + room + " of the ship: " + (run.fight() == null ? "nothing in it" : run.fight().describe())); FreighterRooms.won(run, room + 1); to(1); }
            return;
        }
        if (sub == 1) { strays(all, 1); LEFT.clear(); to(2); }
        var her = FreighterRooms.keeper(run);
        Vec3 door = run.world(ShipGeometry.mark(0).x, ShipGeometry.mark(0).y, ShipGeometry.mark(0).z);
        if (her == null || ColdRoom.due(run)) {
            // (One of them is still out on deck, in the first room.)
            for (int i = 0; i < all.size(); i++) {
                ServerPlayer p = all.get(i);
                Vec3 m = ShipGeometry.mark(i), at = run.world(m.x, m.y, m.z);
                if (stray(p) && subTicks < ASKED) { if (LEFT.putIfAbsent(p.getScoreboardName(), at) == null) inside(world, p, run.world(12, FreighterGeometry.ROOMS.getFirst().inside().minY(), 11.5), at); continue; }
                if (free(p) && p.position().distanceToSqr(at) > 9) inside(world, p, at, at.add(6, 0, 0));
            }
            return;
        }
        if (sub == 2) { line.accept("the film of the glass is over; the Navigator is on them"); to(3); }
        if (subTicks > 600) { line.accept("the Navigator, struck down"); her.hurt(all.getFirst().damageSources().genericKill(), 1); to(3); }
    }

    private static void glass(MinecraftServer server, ServerLevel world, List<ServerPlayer> all) {
        Run run = Dungeons.run(Freighter.NAME);
        if (run == null || ticks < 200) return;
        List<Integer> left = ColdRoom.left(RebornData.get(server));
        if (left.isEmpty() || ticks % 60 != 0) return;
        ServerPlayer p = all.get(ticks / 60 % all.size());
        Vec3 at = ShipGeometry.before(left.getFirst(), 1.2);
        inside(world, p, run.world(at.x, at.y, at.z), run.world(at.x, at.y, at.z).add(Vec3.directionFromRotation(0, ShipGeometry.podYaw(left.getFirst()) + 180)));
        ColdRoom.power(p);
    }

    private static void far(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, ServerPlayer lead) {
        // Out of the ship, and his radio; then home, to say it to his face.
        if (sub == 0) { Vec3 out = ship(lead, -20); if (ticks > 300 && out != null) { line.accept("the pass: " + all.stream().filter(p -> p.getInventory().contains(s -> s.is(ModItems.SURVEY_PASS.get()))).map(ServerPlayer::getScoreboardName).toList()); keep(world, all, out, 6, List.of()); to(1); } return; }
        if (sub == 1) { if (subTicks > 700 && idle(all)) to(2); return; }
        hour(server, 1_600, 9_000);
        keep(world, all, Vec3.atBottomCenterOf(FirstTown.marked(world, "table_player").getFirst()), 9, FirstTown.marked(world, "table_player"));
        StoryActorEntity he = Neighbour.guynorman();
        if (he != null && idle(all) && subTicks % 100 == 0) { put(world, lead, near(world, he.position(), 0), he.position()); Neighbour.talk(lead, he); }
    }

    // ------------------------------------------------------------------
    // Noonday
    // ------------------------------------------------------------------

    private static void yard(MinecraftServer server, ServerLevel world, List<ServerPlayer> all) {
        Site site = Noonday.site(server);
        if (site == null) return;
        if (sub < 3) { to(3); return; }
        if (NoonFight.now() == null) {
            for (int i = 0; i < all.size(); i++) {
                ServerPlayer p = all.get(i);
                double[] s = Yard.spot(i);
                Vec3 at = TowerGeometry.at(site, new Vec3(s[0], 17, s[1]));
                if (free(p) && p.position().distanceToSqr(at) > 36) inside(world, p, at, TowerGeometry.at(site, new Vec3(20.5, 18, 18)));
            }
            return;
        }
        // As long as it takes to see each of his three phases, and then on.
        if (subTicks % 500 == 0) line.accept("the yard: " + NoonFight.next());
    }

    private static void hall(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, ServerPlayer lead) {
        Site site = Noonday.site(server);
        if (site == null || DeepHall.playing() || ticks < 200 || !idle(all)) return;
        if (NoonTower.shut(server)) {
            BlockPos iron = site.cell(25, 9, 26);
            Vec3 at = TowerGeometry.at(site, new Vec3(25.5, 7, 29.5));
            for (int i = 0; i < all.size(); i++) if (all.get(i).position().distanceToSqr(at) > 25) inside(world, all.get(i), at.add(0, 0, 0), Vec3.atCenterOf(iron));
            ServerPlayer has = all.stream().filter(p -> p.getInventory().contains(s -> s.is(ModItems.SURVEY_PASS.get()))).findFirst().orElse(null);
            if (has == null) { fail.accept("nobody has the survey man's pass"); RebornAdmin.start(server, lead, 19); return; }
            if (ticks % 40 == 0) NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(has, InteractionHand.MAIN_HAND, iron, new BlockHitResult(Vec3.atCenterOf(iron), Direction.SOUTH, iron, false)));
            return;
        }
        if (sub == 0) { strays(all, 2); LEFT.clear(); to(1); }
        for (int i = 0; i < all.size(); i++) {
            ServerPlayer p = all.get(i);
            Vec3 at = TowerGeometry.at(site, TowerGeometry.hallMark(i));
            if (stray(p) && subTicks < ASKED) { if (LEFT.putIfAbsent(p.getScoreboardName(), at) == null) inside(world, p, TowerGeometry.at(site, new Vec3(20.5, 17, 6.5)), at); continue; }
            if (free(p) && p.position().distanceToSqr(at) > 9) inside(world, p, at, TowerGeometry.at(site, new Vec3(20.5, 9, 14)));
        }
    }

    private static void run(MinecraftServer server, ServerLevel world, List<ServerPlayer> all) {
        Site site = Noonday.site(server);
        if (site == null || IronDoor.playing() || ticks < 100) return;
        // Up its stairs, a flight every few seconds, one behind the other; whoever is left at the bottom is asked.
        if (sub < TowerGeometry.STAIRS.length) {
            if (subTicks < 80) return;
            Vec3 at = TowerGeometry.at(site, TowerGeometry.STAIRS[sub]);
            if (sub == 0) { strays(all, 3); LEFT.clear(); }
            for (ServerPlayer p : all) if (free(p) && !stray(p)) inside(world, p, at, TowerGeometry.at(site, TowerGeometry.STAIRS[Math.min(sub + 1, TowerGeometry.STAIRS.length - 1)]));
            to(sub + 1);
            return;
        }
        for (int i = 0; i < all.size(); i++) {
            ServerPlayer p = all.get(i);
            Vec3 at = TowerGeometry.at(site, TowerGeometry.mark(i, false, 0));
            if (stray(p) && subTicks < ASKED) continue;
            if (free(p) && p.position().distanceToSqr(at) > 16) inside(world, p, at, TowerGeometry.at(site, TowerGeometry.WINDOW));
        }
    }

    // ------------------------------------------------------------------
    // The end
    // ------------------------------------------------------------------

    private static boolean over(MinecraftServer server, ServerLevel world, List<ServerPlayer> all, ServerPlayer lead) {
        OldPeter.Shop shop = OldPeter.shop(world);
        if (ticks < 100 || shop == null) return false;
        hour(server, 1_600, 9_000);
        keep(world, all, shop.middle(), 7, shop.players());
        boolean told = RebornData.get(server).flag(Aftermath.TOLD);
        if (!told && OldPeter.actor() != null && idle(all) && ticks % 80 == 0) uses(lead, OldPeter.actor());
        if (!told && ticks < 3_000) return false;
        if (!told) fail.accept("nobody could tell Peter about the door: " + told(server, all));
        if (!idle(all) && ticks < 4_000) return false;
        for (ServerPlayer p : all) {
            List<Deed> not = new ArrayList<>();
            for (Deed d : Deed.values()) if (d != Deed.NIGHT && !Reborn.did(p, d)) not.add(d);
            line.accept(p.getScoreboardName() + " at the end: " + com.jayptucker.heroesevolved.newpower.Sleepers.status(p) + "; not done " + not + "; Journal: " + com.jayptucker.heroesevolved.story.StoryLead.next(p));
        }
        line.accept("Chapter One is over after " + total + " ticks, " + (System.currentTimeMillis() - began) / 1000 + " s");
        return true;
    }

    // ------------------------------------------------------------------
    // Hands
    // ------------------------------------------------------------------

    static void says(String what) { line.accept(what); }
    static void fails(String what) { fail.accept(what); }
    private static void to(int next) { sub = next; subTicks = 0; }
    /** The {@code i}th of them stays behind at the scene that comes now, to be asked. */
    static void strays(List<ServerPlayer> all, int i) { stray = all.size() > 1 ? all.get(i % all.size()).getScoreboardName() : ""; strayed = 0; LEFT.clear(); }
    static boolean stray(ServerPlayer p) { return p.getScoreboardName().equals(stray); }

    /** Everybody is at {@code at}, on {@code spots}, but the one who is left to be asked: they are well off, until they say yes. */
    static void scene(ServerLevel world, List<ServerPlayer> all, Vec3 at, double reach, List<BlockPos> spots) {
        strayed += 10;
        List<ServerPlayer> there = new ArrayList<>(all);
        for (ServerPlayer p : all) if (stray(p)) {
            if (LEFT.putIfAbsent(p.getScoreboardName(), at) == null) { put(world, p, ground(world, at.add(66, 0, 20)), at); line.accept(p.getScoreboardName() + " is left behind to be asked"); }
            if (strayed == ASKED && p.position().distanceToSqr(at) > 30 * 30) fail.accept(p.getScoreboardName() + " was never brought to the scene at " + beat.id() + ": " + told(world.getServer(), all));
            if (strayed < ASKED) there.remove(p);
        }
        keep(world, there, at, reach, spots);
    }

    /** Each of {@code who} within {@code reach} of {@code at}: whoever isn't, and isn't in the middle of something, is put on one of {@code spots}, or round it. */
    static void keep(ServerLevel world, List<ServerPlayer> who, Vec3 at, double reach, List<BlockPos> spots) {
        for (int i = 0; i < who.size(); i++) {
            ServerPlayer p = who.get(i);
            if (!free(p) || p.level() == world && p.position().distanceToSqr(at) <= reach * reach && Math.abs(p.getY() - at.y) < 5) continue;
            double a = i * Math.PI / 2 + .7;
            put(world, p, spots.isEmpty() ? near(world, at, a) : Vec3.atBottomCenterOf(spots.get(i % spots.size())), at);
        }
    }
    static Vec3 near(ServerLevel world, Vec3 at, double a) {
        for (double r = 2.5; r > .5; r -= .5) {
            BlockPos on = Tour.ground(world, BlockPos.containing(at.x + Math.cos(a) * r, at.y, at.z + Math.sin(a) * r).below());
            Vec3 to = Vec3.atBottomCenterOf(on);
            if (Math.abs(to.y - at.y) < 2.5 && world.noCollision(net.minecraft.world.entity.EntityType.PLAYER.getDimensions().makeBoundingBox(to))) return to;
        }
        return at;
    }
    private static void put(ServerLevel world, ServerPlayer p, Vec3 to, Vec3 look) {
        world.getChunk(BlockPos.containing(to));
        Gathering.put(p, world, to, look);
        Vec3 way = look.subtract(p.getEyePosition());
        p.connection.teleport(to.x, to.y, to.z, Girders.yaw(way), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
    }
    static void inside(ServerLevel world, ServerPlayer p, Vec3 to, Vec3 look) { NoonTower.rightly(p, to); Dungeons.rightly(p, to); put(world, p, to, look); }
    private static Vec3 ground(ServerLevel world, Vec3 at) {
        BlockPos c = BlockPos.containing(at);
        world.getChunk(c);
        return new Vec3(at.x, world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ()), at.z);
    }
    private static Vec3 marked(ServerLevel world, String name, int i) { List<BlockPos> all = FirstTown.marked(world, name); return Vec3.atBottomCenterOf(all.get(i % all.size())); }
    /** As the use key would, with nothing in the hand. */
    static void uses(ServerPlayer p, Entity who) { NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, who)); }

    static boolean free(ServerPlayer p) { return p.isAlive() && Dialogue.of(p) == null && !CutsceneGuard.watching(p) && !Landfall.falling(p) && !TrueBlue.running(p) && !com.jayptucker.heroesevolved.intro.PowerIntroService.isActive(p); }
    static boolean idle(List<ServerPlayer> all) { return all.stream().allMatch(ChapterCheck::free); }
    private static ServerPlayer whose(List<ServerPlayer> all, ResourceLocation power) { return all.stream().filter(p -> NewPowers.wields(p, power)).findFirst().orElse(null); }

    private static long hour(MinecraftServer server) { return Math.floorMod(server.overworld().getDayTime(), 24_000L); }
    /** The hour is brought on to {@code from}, unless it is between that and {@code till} already: never back. */
    static void hour(MinecraftServer server, int from, int till) {
        long hour = hour(server), time = server.overworld().getDayTime();
        if (hour >= from && hour < till) return;
        server.overworld().setDayTime(time - hour + from + (hour >= from ? 24_000 : 0));
        server.forceTimeSynchronization();
        line.accept("the hour goes from " + hour + " to " + from + ", day " + RadioCalls.day(server) + " since the girders");
    }
    static void nextDay(MinecraftServer server) {
        long time = server.overworld().getDayTime();
        server.overworld().setDayTime(time - hour(server) + 24_000 + 1_600);
        server.forceTimeSynchronization();
    }

    private static String powers(List<ServerPlayer> all) {
        return String.join(", ", all.stream().map(p -> p.getScoreboardName() + " " + com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(p).assignedPower()
                .map(e -> e.getKey().getPath() + (e.getValue().isUnlocked() ? "" : " asleep")).orElse("nothing")).toList());
    }
    static String told(MinecraftServer server, List<ServerPlayer> all) {
        StringBuilder out = new StringBuilder("day " + RadioCalls.day(server) + " hour " + hour(server) + "; ");
        for (ServerPlayer p : all) {
            Dialogue.Talk talk = Dialogue.of(p);
            out.append(p.getScoreboardName()).append(" at ").append(p.blockPosition().toShortString()).append(p.isAlive() ? "" : " DEAD").append(CutsceneGuard.watching(p) ? " watching" : "")
                    .append(talk == null ? "" : " in a talk at \"" + talk.line() + "\"" + (talk.asking() ? " " + Dialogue.replies(talk) : "") + " led by " + talk.player.getScoreboardName())
                    .append(com.jayptucker.heroesevolved.intro.PowerIntroService.isActive(p) ? " waking" : "").append("; ");
        }
        return out + RebornAdmin.status(server);
    }
}
