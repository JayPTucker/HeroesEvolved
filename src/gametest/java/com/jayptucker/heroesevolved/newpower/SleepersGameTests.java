package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.endgame.EndBattleGameTests;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.formula.BloodPurity;
import com.jayptucker.heroesevolved.formula.FormulaService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.newworld.Crossing;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldAdmin;
import com.jayptucker.heroesevolved.newworld.NewWorldGameTests;
import com.jayptucker.heroesevolved.newworld.NewWorldTestSupport;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.StoryLead;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Who the new world gives a power, which, and when it wakes if nothing wakes it: the draw's rules; one lying down in
 * everyone who left one behind, once, whatever they log out of or die of; the first dawn; the Eclipse for whoever has
 * none; and nothing of the new world's ever handed out in the old one, nor the old one's in the new.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SleepersGameTests {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("heroesevolved", path); }

    // ---- Which

    private static Map<UUID, ResourceLocation> draw(int seed, List<ResourceLocation> free, ResourceLocation... old) {
        Map<UUID, ResourceLocation> who = new LinkedHashMap<>();
        for (int i = 0; i < old.length; i++) who.put(new UUID(7, i), old[i]);
        return Draw.draw(who, Draw.Wishes.NONE, free, Map.of(), RandomSource.create(seed));
    }

    /** Redshift first, then Aurora, then Sunborn, to different people; then no power twice while one is free; never the one that would feel like the old one. */
    @GameTest(template = "rewind_empty", batch = "sleepers.draw")
    public static void theMainOnesGoOutFirstAndNobodyGetsTheirOldPowerAgain(GameTestHelper h) {
        ResourceLocation fire = ModAbilities.PYROKINESIS_ID, speed = ModAbilities.SUPERSPEED_ID, earth = ModAbilities.PHASING_ID, heals = ModAbilities.REGENERATION_ID, hides = ModAbilities.INVISIBILITY_ID;
        h.assertTrue(NewPowers.DRAWN.size() == 9 && !NewPowers.DRAWN.contains(NewPowers.WORLDWALKING), "Nine are drawn; Worldwalking has its own way: " + NewPowers.DRAWN);
        Set<ResourceLocation> alone = new HashSet<>(), third = new HashSet<>();
        for (int seed = 0; seed < 300; seed++) {
            alone.addAll(draw(seed, NewPowers.DRAWN, fire).values());
            var two = draw(seed, NewPowers.DRAWN, fire, earth);
            h.assertTrue(new HashSet<>(two.values()).equals(Set.of(NewPowers.REDSHIFT, NewPowers.AURORA)), "Two: Redshift and Aurora, never without her for Chapter One's end: " + two);
            var three = draw(seed, NewPowers.DRAWN, fire, speed, earth);
            h.assertTrue(three.size() == 3 && new HashSet<>(three.values()).size() == 3 && three.values().containsAll(NewPowers.FIRST), "Three: the first three, none twice: " + three);
            draw(seed, NewPowers.DRAWN, fire, speed, earth, fire).values().stream().filter(p -> !NewPowers.FIRST.contains(p)).forEach(third::add);
            h.assertTrue(allowed(three, fire, speed, earth), "Never the old one again: " + three);
            // As tight as it gets: as many people as sets, and every rule there is.
            ResourceLocation[] all = {speed, earth, heals, hides, earth, null, fire, fire, ModAbilities.TIME_MANIPULATION_ID};
            var each = draw(seed, NewPowers.DRAWN, all);
            h.assertTrue(new HashSet<>(each.values()).size() == all.length && allowed(each, all), "One each, each allowed: " + each);
            // More people than sets: shared, evenly, and still allowed.
            ResourceLocation[] many = {speed, earth, heals, hides, earth, null, fire, fire, speed, earth, hides, heals};
            var twelve = draw(seed, NewPowers.DRAWN, many);
            Map<ResourceLocation, Integer> counts = new HashMap<>();
            twelve.values().forEach(p -> counts.merge(p, 1, Integer::sum));
            h.assertTrue(twelve.size() == 12 && counts.size() == NewPowers.DRAWN.size() && allowed(twelve, many) && counts.values().stream().allMatch(n -> n <= 3), "Everybody gets one: " + counts);
        }
        h.assertTrue(alone.equals(Set.of(NewPowers.REDSHIFT)), "One alone gets Redshift, which somebody must have: " + alone);
        h.assertTrue(third.size() >= 4, "The rest are random: " + third);
        // With the first three gone, what is free goes round.
        List<ResourceLocation> left = List.of(NewPowers.SHADE);
        h.assertTrue(draw(1, left, fire).containsValue(NewPowers.SHADE), "The last one free");
        h.assertTrue(!draw(1, left, hides).containsValue(NewPowers.SHADE), "but never to someone it isn't for: they share another");
        h.assertTrue(!Draw.allowed(hides, id("mirage")) && !Draw.allowed(ModAbilities.TIME_MANIPULATION_ID, id("duplication")) && !Draw.allowed(ModAbilities.TELEPATHY_ID, id("mirage"))
                && !Draw.allowed(ModAbilities.SHAPESHIFTING_ID, id("mirage")) && Draw.allowed(fire, id("mirage")), "Mirage and Duplication never go to whoever lost a power that feels like them");
        h.succeed();
    }
    private static boolean allowed(Map<UUID, ResourceLocation> drawn, ResourceLocation... old) {
        for (int i = 0; i < old.length; i++) if (!Draw.allowed(old[i], drawn.get(new UUID(7, i)))) return false;
        return true;
    }

    // ---- Who, and once

    /** Someone who has come down into the new world, on their feet; {@code power} null: with nothing. */
    static ServerPlayer landed(GameTestHelper h, ResourceLocation power) { return down(h, hero(h, power)); }

    /** Someone still in the old world, with {@code power} awake (null: nothing). */
    static ServerPlayer hero(GameTestHelper h, ResourceLocation power) {
        ServerPlayer p = EndBattleGameTests.player(h, 12);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, power == null ? PlayerAbilityData.empty() : PlayerAbilityData.empty().replaceWithUnlockedPower(power));
        return p;
    }

    /** They cross, and are on their feet in the new world. */
    static ServerPlayer down(GameTestHelper h, ServerPlayer p) {
        MinecraftServer server = h.getLevel().getServer();
        h.assertTrue(Crossing.cross(p, "admin", GameType.SURVIVAL, false), "They cross");
        NewWorldTestSupport.landed();
        var world = NewWorld.world(server);
        Vec3 at = NewWorld.ground(world, p.blockPosition());
        p.absMoveTo(at.x, at.y, at.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.setOnGround(true);
        p.resetFallDistance();
        return p;
    }
    static ResourceLocation asleep(ServerPlayer p) {
        return PlayerAbilityService.getData(p).assignedPower().filter(e -> !e.getValue().isUnlocked()).map(Map.Entry::getKey).orElse(null);
    }
    static boolean awake(ServerPlayer p) { return PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getValue().isUnlocked()).isPresent(); }
    static void start(GameTestHelper h) {
        NewWorldGameTests.clean(h);
        EndBattleGameTests.clean(h);
        MinecraftServer server = h.getLevel().getServer();
        Choices.clearAll(server);
        List.copyOf(SleeperData.get(server).all().keySet()).forEach(SleeperData.get(server)::forget);
        for (ResourceLocation power : NewPowers.DRAWN) PowerOwnershipSavedData.get(server).release(power);
    }
    static void done(GameTestHelper h, ServerPlayer... who) {
        for (ServerPlayer p : who) {
            PowerIntroService.cancel(p); PowerIntroService.forget(p); AwakeningService.forget(p);
            SleeperData.get(p.getServer()).forget(p.getUUID());
            PowerOwnershipTestSupport.release(p);
        }
        start(h);
    }

    /**
     * On their feet for a moment, one lies down in each of them, without a word, and different ones; it is kept with the
     * world; and nothing (another login, a death, the server's restart) gives them a second or another.
     */
    @GameTest(template = "rewind_empty", batch = "sleepers.crossing", timeoutTicks = 200)
    public static void whoeverLeftAPowerBehindIsGivenOneOnceAndItStays(GameTestHelper h) {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = landed(h, ModAbilities.PYROKINESIS_ID), q = landed(h, ModAbilities.SUPERSPEED_ID);
        List<ServerPlayer> both = List.of(p, q);
        long now = server.overworld().getGameTime();
        try {
            h.assertTrue(Sleepers.owed(p) && Sleepers.owed(q) && !Sleepers.without(p), "Each is owed one");
            Sleepers.tick(server, both, now);
            Sleepers.tick(server, both, now + Sleepers.SETTLE - 10);
            h.assertTrue(asleep(p) == null && asleep(q) == null, "Not the moment they land");
            Sleepers.tick(server, both, now + Sleepers.SETTLE);
            ResourceLocation his = asleep(p), hers = asleep(q);
            h.assertTrue(his != null && hers != null && !his.equals(hers) && NewPowers.REDSHIFT.equals(his) && NewPowers.FIRST.contains(hers), "Then two of the first three, one each, asleep, Redshift to the one who wasn't a speedster: " + his + ", " + hers);
            h.assertTrue(!PowerIntroService.isActive(p) && !awake(p), "and nothing wakes by being given");
            h.assertTrue(PowerOwnershipSavedData.get(server).owner(his).filter(p.getUUID()::equals).isPresent(), "It is theirs");
            h.assertTrue(Sleepers.status(p).contains("sleeps") && !Sleepers.owed(p) && !Sleepers.without(p), "The console says so: " + Sleepers.status(p));

            // The server stops and starts: the same person, the same power, nothing more owed.
            CompoundTag kept = SleeperData.get(server).save(new CompoundTag(), server.registryAccess());
            server.overworld().getDataStorage().set("heroesevolved_new_sleepers", SleeperData.load(kept, server.registryAccess()));
            Sleepers.logout(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
            for (int t = 0; t <= 600; t += 200) Sleepers.tick(server, both, now + 1000 + t);
            h.assertTrue(his.equals(asleep(p)) && hers.equals(asleep(q)), "After a restart and a relog: the same");
            var s = SleeperData.get(server).sleeper(p.getUUID());
            h.assertTrue(s != null && his.equals(s.power) && s.why.equals("crossing") && !s.woke && !s.told, "and the world remembers it");

            // It is lost to them some other way (the Shanti strain, a thief): nothing is owed for that; an Eclipse gives the next.
            PlayerAbilityService.removeAssignedAbility(p);
            Sleepers.tick(server, both, now + 5000);
            Sleepers.tick(server, both, now + 6000);
            h.assertTrue(asleep(p) == null && !Sleepers.owed(p) && Sleepers.without(p), "Lost since: without, until the Eclipse");
        } catch (RuntimeException | AssertionError failure) { done(h, p, q); throw failure; }
        done(h, p, q);
        h.succeed();
    }

    /** Someone who crossed before any of this was built, and has been powerless there since: the same, at their next login. Whoever has the blade: nothing. */
    @GameTest(template = "rewind_empty", batch = "sleepers.before", timeoutTicks = 200)
    public static void someoneWhoCrossedLongAgoIsGivenOneTooButNotTheBearer(GameTestHelper h) {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer old = landed(h, null);
        NewWorldTestSupport.crossed(server, old.getUUID(), "old", ModAbilities.PHASING_ID);
        ServerPlayer bearer = landed(h, ModAbilities.TIME_MANIPULATION_ID);
        List<ServerPlayer> both = List.of(old, bearer);
        long now = server.overworld().getGameTime();
        try {
            for (int t = 0; t <= 400; t += 100) Sleepers.tick(server, both, now + t);
            ResourceLocation got = asleep(old);
            h.assertTrue(got != null && Draw.allowed(ModAbilities.PHASING_ID, got), "Crossed long ago: one sleeps in them now: " + got);
            h.assertTrue(asleep(bearer) == null && !Sleepers.owed(bearer) && !Sleepers.without(bearer), "The one with the shards waits for Worldwalking, and nothing else is given to them");
            h.assertTrue(Sleepers.totality(server, both).isEmpty(), "not by an Eclipse either");
        } catch (RuntimeException | AssertionError failure) { tidyBearer(bearer); done(h, old, bearer); throw failure; }
        tidyBearer(bearer);
        done(h, old, bearer);
        h.succeed();
    }
    private static void tidyBearer(ServerPlayer p) {
        com.jayptucker.heroesevolved.newworld.NewWorldData.get(p.getServer()).bearer(null, "");
        com.jayptucker.heroesevolved.worldwalking.WalkerData.get(p.getServer()).all().remove(p.getUUID());
    }

    // ---- The first dawn, and the one place that says it has woken

    @GameTest(template = "rewind_empty", batch = "sleepers.dawn", timeoutTicks = 400)
    public static void nothingWokeItSoItWakesAtTheFirstDawnAndThatIsSaidOnce(GameTestHelper h) {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = landed(h, ModAbilities.PYROKINESIS_ID);
        List<ServerPlayer> online = List.of(p);
        List<ResourceLocation> said = new ArrayList<>();
        Consumer<NewPowerWokeEvent> ear = e -> { if (e.player() == p) said.add(e.power()); };
        NeoForge.EVENT_BUS.addListener(NewPowerWokeEvent.class, ear);
        long now = server.overworld().getGameTime(), clock = server.overworld().getDayTime();
        Runnable clean = () -> { NeoForge.EVENT_BUS.unregister(ear); server.overworld().setDayTime(clock); done(h, p); };
        try {
            // Shade: a scene that needs neither a clear sky nor anything else.
            h.assertTrue(Sleepers.sleep(p, NewPowers.SHADE).contains("sleeps") && NewPowers.SHADE.equals(asleep(p)), "Shade sleeps in them: " + Sleepers.status(p));
            SleeperData.Sleeper s = SleeperData.get(server).sleeper(p.getUUID());
            s.given = 1000;
            long dawn = Sleepers.dawn(1000);
            h.assertTrue(dawn == Days.DAY, "Given in the first morning: at the next dawn, after a whole night: " + dawn);
            h.assertTrue(Sleepers.dawn(20_000) == 2 * Days.DAY, "Given late in the night: not at the end of that one");
            server.overworld().setDayTime(dawn - 60);
            Sleepers.tick(server, online, now);
            h.assertTrue(asleep(p) != null, "Not before it is light");
            server.overworld().setDayTime(dawn + 60);
            p.setOnGround(false);
            Sleepers.tick(server, online, now + 10);
            h.assertTrue(asleep(p) != null, "Not in the middle of a jump");
            p.setOnGround(true);
            Sleepers.tick(server, online, now + 20);
            h.assertTrue(awake(p) && PowerIntroService.isActive(p), "Standing still at the first dawn: it wakes, in its scene");
            Sleepers.tick(server, online, now + 30);
            h.assertTrue(said.isEmpty() && SleeperData.get(server).sleeper(p.getUUID()).woke, "Written down at once, and not said while the scene plays");
        } catch (RuntimeException | AssertionError failure) { clean.run(); throw failure; }
        h.runAfterDelay(300, () -> {
            try {
                h.assertTrue(!PowerIntroService.isActive(p), "The scene ends");
                Sleepers.tick(server, online, now + 300);
                Sleepers.tick(server, online, now + 310);
                h.assertTrue(said.equals(List.of(NewPowers.SHADE)), "Said once, when it is over: " + said);
                // Another power, later: their first is behind them.
                PlayerAbilityService.removeAssignedAbility(p);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(NewPowers.ENTROPY));
                Sleepers.tick(server, online, now + 320);
                h.assertTrue(said.size() == 1, "Never a second time");
            } finally { clean.run(); }
            h.succeed();
        });
    }

    // ---- The Eclipse

    /** Whoever crossed with nothing, or came late, has nothing until this world's sun goes dark; then they all have one, asleep. */
    @GameTest(template = "rewind_empty", batch = "sleepers.eclipse", timeoutTicks = 200)
    public static void whoeverHasNoneIsGivenOneWhenTheSunGoesDark(GameTestHelper h) {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer newcomer = landed(h, null), another = landed(h, null), had = landed(h, ModAbilities.PYROKINESIS_ID);
        List<ServerPlayer> all = List.of(newcomer, another, had);
        long now = server.overworld().getGameTime();
        try {
            for (int t = 0; t <= 400; t += 100) Sleepers.tick(server, all, now + t);
            h.assertTrue(asleep(newcomer) == null && asleep(another) == null && asleep(had) != null, "Those who had nothing are given nothing by crossing");
            h.assertTrue(Sleepers.without(newcomer) && !Sleepers.owed(newcomer) && !Sleepers.without(had), "They are who the Eclipse is for");
            String lead = StoryLead.next(newcomer);
            h.assertTrue(lead.contains("Eclipse") && lead.length() <= 512 && !StoryLead.next(had).contains("Nothing sleeps in you"), "Their Journal says what to wait for: " + lead);
            ResourceLocation his = asleep(had);
            List<ServerPlayer> chosen = Sleepers.totality(server, all);
            h.assertTrue(chosen.size() == 2 && !chosen.contains(had), "Under totality, both, and only them");
            Set<ResourceLocation> got = new HashSet<>(List.of(asleep(newcomer), asleep(another), asleep(had)));
            h.assertTrue(got.size() == 3 && NewPowers.DRAWN.containsAll(got) && his.equals(asleep(had)), "New powers, asleep, and nobody else's: " + got);
            h.assertTrue(got.containsAll(NewPowers.FIRST), "Whichever of the first three were left go out before the rest");
            h.assertTrue(Sleepers.totality(server, all).isEmpty(), "Asked again while it is dark: nobody is given a second");
            var s = SleeperData.get(server).sleeper(newcomer.getUUID());
            h.assertTrue(s.why.equals("eclipse") && Sleepers.dawn(s.given) > Days.clock(newcomer.serverLevel()), "It wakes by the same rules, by the next dawn");
        } catch (RuntimeException | AssertionError failure) { done(h, newcomer, another, had); throw failure; }
        done(h, newcomer, another, had);
        h.succeed();
    }

    // ---- The two pools

    /** Nothing in the old world can hand out a new power, and the Formula in the new one never spends itself on an old one. */
    @GameTest(template = "rewind_empty", batch = "sleepers.pools", timeoutTicks = 200)
    public static void theOldWorldNeverHandsOutANewPowerNorTheNewOneAnOld(GameTestHelper h) {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        for (ResourceLocation power : AbilityRegistry.ABILITIES.keySet())
            h.assertTrue(ModAbilities.rollable(power) != NewPowers.is(power), power + " belongs to one world");
        h.assertTrue(GiftedMobs.powers().stream().noneMatch(NewPowers::is), "No mob or villager is born with one");
        ServerPlayer old = EndBattleGameTests.player(h, 5), crossed = landed(h, null), sleeper = landed(h, null);
        old.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
        var owners = PowerOwnershipSavedData.get(server);
        Set<ResourceLocation> before = new HashSet<>();
        for (ResourceLocation power : AbilityRegistry.ABILITIES.keySet()) if (owners.owner(power).isPresent()) before.add(power);
        UUID nobody = new UUID(3, 3);
        try {
            h.assertTrue(FormulaService.unclaimed(old).stream().noneMatch(NewPowers::is), "The Formula offers none in the old world");
            // Every old power taken: still not one of the new.
            for (ResourceLocation power : AbilityRegistry.ABILITIES.keySet()) if (ModAbilities.rollable(power) && !before.contains(power)) owners.claim(power, nobody);
            h.assertTrue(FormulaService.unclaimed(old).isEmpty(), "Not even with nothing else left");
            FormulaService.Choice next = FormulaService.next(old);
            h.assertTrue(next == null || !NewPowers.is(next.power()), "nor by sharing: " + next);

            // In the new one it does nothing at all, whoever they are, and says so: not for someone with nothing...
            unmoved(h, crossed, "Someone with no power");
            h.assertTrue(!PlayerAbilityService.getData(crossed).hasAssignedPower(), "Nothing given");
            // ...not for one with a power asleep in them, which wakes its own way or not at all...
            Sleepers.sleep(sleeper, NewPowers.ENTROPY);
            unmoved(h, sleeper, "Someone with one asleep");
            h.assertTrue(NewPowers.ENTROPY.equals(asleep(sleeper)), "Asleep still");
            // ...nor for one whose power is awake, who in the old world would lose the dose and be ill.
            crossed.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(NewPowers.SHADE));
            unmoved(h, crossed, "Someone with a power");
            h.assertTrue(awake(crossed) && !PowerIntroService.isActive(crossed), "and theirs is as it was");
            // A new power somebody was given in the old world is no more the Formula's to wake.
            old.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            h.assertTrue(PlayerAbilityService.assignDormantAbility(old, NewPowers.REDSHIFT), "(An admin's gift, asleep)");
            unmoved(h, old, "Someone in the old world with a new one asleep");
        } catch (RuntimeException | AssertionError failure) {
            for (ResourceLocation power : AbilityRegistry.ABILITIES.keySet()) if (!before.contains(power)) PowerOwnershipSavedData.get(server).release(power);
            done(h, crossed, sleeper, old);
            throw failure;
        }
        for (ResourceLocation power : AbilityRegistry.ABILITIES.keySet()) if (!before.contains(power)) PowerOwnershipSavedData.get(server).release(power);
        done(h, crossed, sleeper, old);
        h.succeed();
    }
    /** A dose that would certainly have worked: nothing happens to {@code p}, and the dose is still there. */
    private static void unmoved(GameTestHelper h, ServerPlayer p, String who) {
        ItemStack vial = vial();
        float health = p.getHealth();
        FormulaService.Injection result = FormulaService.inject(p, p, vial, 0);
        h.assertTrue(result == FormulaService.Injection.NOTHING_LEFT && vial.getCount() == 1, who + ": the dose is kept: " + result);
        h.assertTrue(p.getHealth() == health && !p.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION) && !p.hasEffect(net.minecraft.world.effect.MobEffects.POISON)
                && !p.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS), who + " is neither hurt nor ill");
    }

    /** A villager with the gift of Regeneration sells or loses blood in the old world; in the new one there is nothing to be had from them. */
    @GameTest(template = "rewind_empty", batch = "sleepers.healer", timeoutTicks = 200)
    public static void noGiftedHealerIsBledInTheNewWorld(GameTestHelper h) {
        start(h);
        ServerPlayer p = landed(h, null);
        var healer = net.minecraft.world.entity.EntityType.VILLAGER.create(p.serverLevel());
        try {
            healer.moveTo(p.position().add(2, 0, 0));
            healer.setNoAi(true);
            p.serverLevel().addFreshEntity(healer);
            GiftedMobs.bestow(healer, ModAbilities.REGENERATION_ID, com.jayptucker.heroesevolved.gifted.Rarity.RARE, false, com.jayptucker.heroesevolved.gifted.Gift.Origin.GUARDIAN, null, null);
            h.assertTrue(com.jayptucker.heroesevolved.formula.GiftedBlood.regenerative(healer), "A healer, as in any old village");
            ItemStack syringe = new ItemStack(ModItems.EMPTY_SYRINGE.get(), 3);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, syringe);
            p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.EMERALD, 64));
            // Asked nicely, with the money in hand, through the real right-click; then by force, on one who can't resist.
            for (boolean force : new boolean[]{false, true}) {
                p.setShiftKeyDown(force);
                if (force) healer.setHealth(2);
                float health = healer.getHealth();
                var click = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract(p, net.minecraft.world.InteractionHand.MAIN_HAND, healer);
                NeoForge.EVENT_BUS.post(click);
                h.assertTrue(click.isCanceled(), "They are told, and no trade screen opens instead");
                h.assertTrue(syringe.getCount() == 3 && p.getInventory().countItem(ModItems.BLOOD_SAMPLE.get()) == 0 && p.getInventory().countItem(net.minecraft.world.item.Items.EMERALD) == 64
                        && healer.getHealth() == health && !healer.hasEffect(ModItems.DRAINED), (force ? "By force" : "For money") + ": no blood, nothing paid, nobody hurt");
                h.assertTrue(com.jayptucker.heroesevolved.formula.GiftedBlood.draw(p, healer, syringe) == com.jayptucker.heroesevolved.formula.GiftedBlood.Draw.NEW_WORLD, "and that is why");
            }
        } catch (RuntimeException | AssertionError failure) { healer.discard(); done(h, p); throw failure; }
        healer.discard();
        done(h, p);
        h.succeed();
    }

    private static ItemStack vial() {
        ItemStack vial = new ItemStack(ModItems.FORMULA_VIAL.get());
        vial.set(ModItems.BLOOD_PURITY.get(), new BloodPurity(true, 1, "test"));
        return vial;
    }

    // ---- The console

    @GameTest(template = "rewind_empty", batch = "sleepers.console", timeoutTicks = 200)
    public static void theConsoleChoosesWakesForgetsAndUndoes(GameTestHelper h) {
        start(h);
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = landed(h, ModAbilities.PYROKINESIS_ID);
        try {
            var row = com.jayptucker.heroesevolved.admin.AdminEvents.describe(server, p).stream().filter(e -> e.id().equals("newpowers")).findFirst().orElseThrow();
            h.assertTrue(row.starts().size() == 3 && row.canStart() && row.status().startsWith("Main four: Worldwalking: "), "Three buttons, and how the main four stand: " + row.starts() + " " + row.status());
            h.assertTrue(Sleepers.sleep(p, NewPowers.SHADE).contains("shade") && NewPowers.SHADE.equals(asleep(p)), "The power it says");
            h.assertTrue(Sleepers.sleep(p, null).contains("already has"), "One at a time");
            com.jayptucker.heroesevolved.admin.AdminEvents.start(server, p, "newpowers", 2);
            h.assertTrue(asleep(p) == null && Sleepers.owed(p), "Forgotten: it begins again");
            com.jayptucker.heroesevolved.admin.AdminEvents.start(server, p, "newpowers", 0);
            h.assertTrue(NewPowers.REDSHIFT.equals(asleep(p)), "Drawn as usual");
            com.jayptucker.heroesevolved.admin.AdminEvents.start(server, p, "newpowers", 2);
            Sleepers.sleep(p, NewPowers.ENTROPY);
            h.assertTrue(com.jayptucker.heroesevolved.admin.AdminEvents.start(server, p, "newpowers", 1).contains("wakes") && awake(p) && PowerIntroService.isActive(p), "Woken now, with its scene");
            PowerIntroService.cancel(p);
            h.assertTrue(NewWorldAdmin.undo(p).contains("undone") && PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getKey().equals(ModAbilities.PYROKINESIS_ID)).isPresent()
                    && SleeperData.get(server).sleeper(p.getUUID()) == null, "Undone: their old power is back, and the new one gone");
        } catch (RuntimeException | AssertionError failure) { done(h, p); throw failure; }
        done(h, p);
        h.succeed();
    }
}
