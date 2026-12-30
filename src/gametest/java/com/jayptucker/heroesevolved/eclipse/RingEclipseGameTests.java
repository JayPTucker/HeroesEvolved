package com.jayptucker.heroesevolved.eclipse;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.combat.Supercharge;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.EclipsePass;
import com.jayptucker.heroesevolved.data.EclipseSavedData;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import com.jayptucker.heroesevolved.data.EclipseTimeline.Phase;
import com.jayptucker.heroesevolved.events.Blackout;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.events.Ringlight;
import com.jayptucker.heroesevolved.events.WorldEventSettings;
import com.jayptucker.heroesevolved.helix.EclipseCharging;
import com.jayptucker.heroesevolved.helix.EclipseGlasses;
import com.jayptucker.heroesevolved.helix.HelixItems;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.ore.OreItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The ring of fire: now and then the moon is too small to cover the sun. It never goes dark, silences nobody and brings no blackout; it
 * hands out powers as any Eclipse does, makes everyone out under it stronger, and leaves its own mark on Helixite. And looking at an
 * Eclipse burns bare eyes wherever the sun they see really is.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RingEclipseGameTests {
    private RingEclipseGameTests() {}

    /** The sky's side of it: a ring that closes, holds all round and breaks, no jump anywhere, and never dark. */
    @GameTest(template = "rewind_empty", batch = "eclipse.calendar")
    public static void theSunBurnsAllTheWayRoundASmallMoon(GameTestHelper h) {
        EclipseTimeline timeline = new EclipseTimeline(1000, 3600, 4200, 3600, true);
        h.assertTrue(timeline.phaseAt(999) == Phase.NONE && timeline.phaseAt(1000) == Phase.APPROACH && timeline.phaseAt(timeline.totalityStart()) == Phase.RING
                && timeline.phaseAt(timeline.totalityEnd()) == Phase.DEPARTURE && timeline.phaseAt(timeline.endGameTime()) == Phase.NONE, "Its middle is a ring, never totality");
        for (boolean round : new boolean[] {false, true}) {
            String sky = round ? "round: " : "square: ";
            EclipsePass before = EclipsePass.at(timeline, 1000, round);
            h.assertTrue(before.shows() > .999F && before.fire() == 0 && before.moon() < 1, sky + "it starts with all of the sun left, and a moon smaller than it: " + before);
            for (int t = 1005; t < timeline.endGameTime(); t += 5) {
                EclipsePass now = EclipsePass.at(timeline, t, round);
                double far = round ? Math.hypot(now.x(), now.z()) : Math.max(Math.abs(now.x()), Math.abs(now.z()));
                h.assertTrue(timeline.phaseAt(t) == Phase.RING ? far + now.moon() <= 1 + 1e-3 : far + now.moon() >= 1 - 1e-3, sky + "the ring is whole for as long as it is up and only then, at " + t + ": " + now);
                h.assertTrue(now.shows() > .2F && now.dark() <= EclipseTimeline.RING_SHADOW && now.corona() == 0 && now.blaze() == 0, sky + "a quarter of the sun is always left, and it is never night, at " + t + ": " + now);
                h.assertTrue(Math.abs(now.shows() - before.shows()) < .02F && Math.abs(now.dark() - before.dark()) < .1F && Math.abs(now.fire() - before.fire()) < .1F && now.z() <= before.z() + 1e-4F,
                        sky + "nothing jumps or turns back, at " + t + ": " + before + " then " + now);
                before = now;
            }
            h.assertTrue(EclipsePass.at(timeline, timeline.totalityStart() + 2100, round).fire() == 1 && EclipsePass.at(timeline, timeline.totalityStart() - 200, round).fire() == 0, sky + "it burns while it is up");
        }
        h.succeed();
    }

    /** Which of the calendar's they are: never a world's first, its third, and then every fifth; kept with the world, and as often as the server says. */
    @GameTest(template = "rewind_empty", batch = "eclipse.calendar")
    public static void oneEclipseInFiveIsARing(GameTestHelper h) {
        h.assertTrue(HeroesEvolvedConfig.COMMON.eclipseRingEvery.getDefault() == 5, "One in five");
        h.assertTrue(rings(5, 14).equals("--*----*----*-"), "The third, then every fifth: " + rings(5, 14));
        h.assertTrue(rings(0, 14).equals("--------------"), "None at all, if a server says so: " + rings(0, 14));
        h.assertTrue(rings(1, 5).equals("-****"), "All but the first: " + rings(1, 5));
        // A world from before there were any: it has had Eclipses, and nothing was counted.
        CompoundTag old = new CompoundTag();
        EclipseSavedData had = new EclipseSavedData();
        had.begin(new EclipseTimeline(0, 20, 20, 20), 4);
        old = had.save(old, h.getLevel().registryAccess());
        old.remove("since_ring");
        EclipseSavedData loaded = EclipseSavedData.load(old, h.getLevel().registryAccess());
        h.assertTrue(!loaded.nextIsRing(5), "Its next is not one");
        loaded.counted(false, 5);
        loaded.counted(false, 5);
        h.assertTrue(EclipseSavedData.load(loaded.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess()).nextIsRing(5), "The third from now is, and it is kept");
        loaded.begin(new EclipseTimeline(100, 20, 20, 20, true), 9);
        h.assertTrue(EclipseSavedData.load(loaded.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess()).timeline().ring(), "One under way is still a ring after a restart");
        loaded.ringNext(false, 5);
        h.assertTrue(!loaded.nextIsRing(5), "An admin can put it off");
        loaded.ringNext(true, 5);
        h.assertTrue(loaded.nextIsRing(5), "or bring it on");
        h.succeed();
    }

    /** A new world's first {@code n} Eclipses, a star for each ring. */
    private static String rings(int every, int n) {
        EclipseSavedData data = new EclipseSavedData();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            boolean ring = data.nextIsRing(every);
            data.begin(new EclipseTimeline(0, 20, 20, 20, ring), i * 20L);
            data.counted(ring, every);
            data.end();
            out.append(ring ? '*' : '-');
        }
        return out.toString();
    }

    private static ItemStack ours(String id) { return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("heroesevolved", id))); }

    private static void clear(MinecraftServer server) {
        EclipseService.end(server, EclipseSky.OLD);
        EclipseService.end(server, EclipseSky.NEW);
    }

    /** Up over either world, no power falls silent and nothing of the dark comes; whoever has no power may still be given one. */
    @GameTest(template = "rewind_empty", batch = "eclipse.ring")
    public static void aRingSilencesNobodyAndStillWakesPowers(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel old = server.overworld(), fresh = NewWorld.world(server);
        ServerPlayer player = EclipseGameTests.player(h);
        double chance = HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.get();
        try {
            clear(server);
            HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.set(1.0D);
            AdminEvents.start(server, null, "eclipse", 2);
            h.assertTrue(EclipseService.phase(server) == Phase.RING && EclipseService.isRing(server, EclipseSky.OLD) && !EclipseService.isActive(server, EclipseSky.NEW), "The console brings one over the old world, and only there");
            h.assertTrue(!EclipseService.isTotality(server) && !EclipseService.silencesPowersIn(old) && !EclipseService.arePowersSuppressed(player), "No power falls silent");
            h.assertTrue(!Blackout.sunGone(old), "The dead still burn: it is day");
            h.assertTrue(!EclipseService.beginRing(server, EclipseSky.OLD), "It is not begun again while it is up");
            h.assertTrue(EclipseService.tryAssignDormantAbility(player) && PlayerAbilityService.getData(player).hasAssignedPower(), "Someone with no power is given one, as under any Eclipse");
            h.assertTrue(EclipseService.beginTotality(server) && EclipseService.silencesPowersIn(old), "An admin can still have it go dark");
            clear(server);
            AdminEvents.start(server, null, WorldEventSettings.NEW_ECLIPSE, 3);
            h.assertTrue(EclipseService.phaseOver(fresh) == Phase.RING && !EclipseService.silencesPowersIn(fresh) && !EclipseService.isActive(server), "The same over the new world");
            h.succeed();
        } finally {
            HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.set(chance);
            clear(server);
            EclipseGameTests.remove(player);
        }
    }

    /** Out under it they are stronger, whatever they can do; under a roof they aren't; and it wears off when they leave it. */
    @GameTest(template = "rewind_empty", batch = "eclipse.ring", timeoutTicks = 60)
    public static void whoeverStandsInItsLightIsStronger(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        NewHero hero = new NewHero(h, ModAbilities.AURORA_ID, 10, true);
        BlockPos roof = BlockPos.containing(hero.p.getEyePosition()).above(2);
        var was = h.getLevel().getBlockState(roof);
        try {
            clear(server);
            // (Whatever the test ground has over it, they stand above it.)
            hero.p.setPos(Vec3.atBottomCenterOf(h.getLevel().getHeightmapPos(Heightmap.Types.WORLD_SURFACE, hero.p.blockPosition())));
            roof = BlockPos.containing(hero.p.getEyePosition()).above(2);
            was = h.getLevel().getBlockState(roof);
            h.assertTrue(!Ringlight.under(hero.p), "With no Eclipse there is no light to stand in");
            EclipseService.beginTotality(server);
            h.assertTrue(!Ringlight.under(hero.p), "Nor in the dark");
            EclipseService.beginRing(server, EclipseSky.OLD);
            h.assertTrue(Ringlight.under(hero.p), "Out under a ring there is");
            h.getLevel().setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
            h.assertTrue(!Ringlight.under(hero.p), "Under a roof there isn't");
            h.getLevel().setBlockAndUpdate(roof, was);

            LivingEntity foe = hero.foe(0, 4, true);
            double runs = hero.p.getAttributeValue(Attributes.MOVEMENT_SPEED);
            float plain = struck(hero, foe);
            h.assertTrue(Supercharge.cost(hero.p) == 1 && Supercharge.cooldown(hero.p) == 1 && Supercharge.drain(hero.p) == 1, "Before it, everything costs what it costs");
            Ringlight.light(hero.p, Ringlight.LASTS);
            h.assertTrue(Ringlight.lit(hero.p), "Lit");
            float lit = struck(hero, foe);
            h.assertTrue(plain > 0 && Math.abs(lit / plain - Ringlight.DAMAGE) < .02F, "They hit a fifth harder: " + plain + " then " + lit);
            h.assertTrue(Math.abs(hero.p.getAttributeValue(Attributes.MOVEMENT_SPEED) / runs - 1 - Ringlight.SPEED) < 1e-3, "and run faster: " + runs + " then " + hero.p.getAttributeValue(Attributes.MOVEMENT_SPEED));
            h.assertTrue(Supercharge.cost(hero.p) == Ringlight.COST && Supercharge.cooldown(hero.p) == Ringlight.COOLDOWN && Supercharge.drain(hero.p) == Ringlight.DRAIN,
                    "and their powers cost, wait and drain less");
            h.assertTrue(!Supercharge.surged(hero.p), "It is not a supercharge");
            hero.p.removeEffect(com.jayptucker.heroesevolved.registry.ModItems.RINGLIT);
            h.assertTrue(Math.abs(struck(hero, foe) - plain) < 1e-3, "Without it they are as they were");
            h.succeed();
        } finally {
            h.getLevel().setBlockAndUpdate(roof, was);
            clear(server);
            hero.clean();
        }
    }

    /** What ten points of the hero's magic do to {@code foe}. */
    private static float struck(NewHero hero, LivingEntity foe) {
        foe.setHealth(foe.getMaxHealth());
        foe.invulnerableTime = 0;
        foe.hurt(hero.p.damageSources().indirectMagic(hero.p, hero.p), 10);
        return NewHero.hurt(foe);
    }

    /** A Block of Helixite drinks a ring as it does the dark, and comes out as something else, which both of its recipes take. */
    @GameTest(template = "rewind_empty", batch = "eclipse.ring")
    public static void helixiteDrinksARingToo(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = h.getLevel();
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, h.absolutePos(new BlockPos(2, 2, 2)));
        ServerPlayer player = EclipseGameTests.player(h);
        try {
            clear(server);
            for (boolean ring : new boolean[] {true, false}) {
                level.setBlockAndUpdate(at, HelixItems.HELIXITE_BLOCK.get().defaultBlockState());
                if (ring) EclipseService.beginRing(server, EclipseSky.OLD); else EclipseService.beginTotality(server);
                for (int i = 0; i < EclipseCharging.SECONDS; i++) EclipseCharging.soak(level);
                h.assertTrue(level.getBlockState(at).is(ring ? HelixItems.RINGFIRE_HELIXITE.get() : HelixItems.ECLIPSED_HELIXITE.get()), (ring ? "A ring" : "Totality") + " made " + level.getBlockState(at));
            }
            for (String id : new String[] {"ringfire_core", "eclipsed_helixite_from_ringfire"}) {
                var recipe = level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("heroesevolved", id)).orElseThrow(() -> new AssertionError("No recipe " + id)).value();
                h.assertTrue(recipe.getIngredients().stream().anyMatch(i -> i.test(ours("ringfire_helixite"))), id + " takes it");
                h.assertTrue(recipe.getResultItem(level.registryAccess()).is(id.equals("ringfire_core") ? OreItems.RINGFIRE_CORE.get() : HelixItems.ECLIPSED_HELIXITE_ITEM.get()), id + " makes what it says");
            }
            h.succeed();
        } finally {
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            clear(server);
            EclipseGameTests.remove(player);
        }
    }

    /**
     * Staring at it hurts (the user, December 25, 2026: "looking at an eclipse to where it blinds you a bit sometimes doesn't work"): at the sun
     * they see, which a shader pack may draw far from the game's own; from under a tree as well as out in the open; and all through a ring.
     */
    @GameTest(template = "rewind_empty", batch = "eclipse.ring")
    public static void bareEyesBurnWhereverTheirSunIs(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = h.getLevel();
        long time = level.getDayTime();
        ServerPlayer player = EclipseGameTests.player(h);
        player.setPos(Vec3.atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, player.blockPosition()).above(3)));
        BlockPos over = BlockPos.containing(player.getEyePosition()).above(2), west = null;
        try {
            clear(server);
            level.setDayTime(6000);
            // Rain hides the sun, and a storm somebody called in another test may still be going.
            level.setWeatherParameters(6000, 0, false, false);
            level.setRainLevel(0);
            look(player, EclipseGlasses.sun(level, 0));
            h.assertTrue(!EclipseGlasses.exposed(player), "On any other day the sun is only the sun");
            EclipseService.start(server);
            h.assertTrue(EclipseGlasses.exposed(player), "With a bite out of it, it burns");
            look(player, EclipseGlasses.sun(level, -40));
            h.assertTrue(!EclipseGlasses.exposed(player), "Forty degrees off it, it doesn't");
            EclipseGlasses.leans(player, -40);
            h.assertTrue(EclipseGlasses.exposed(player), "unless that is where their shader pack has it");
            look(player, new Vec3(0, 1, 0));
            h.assertTrue(!EclipseGlasses.exposed(player), "and then straight up is only sky");
            EclipseGlasses.leans(player, 0);
            h.assertTrue(EclipseGlasses.exposed(player), "Without the pack it is there again");

            level.setBlockAndUpdate(over, Blocks.OAK_LEAVES.defaultBlockState());
            h.assertTrue(!EclipseGlasses.exposed(player), "Behind a leaf there is nothing to burn them");
            // Half past two or so: the sun comes in under what is over their head.
            level.setDayTime(9000);
            look(player, EclipseGlasses.sun(level, 0));
            h.assertTrue(EclipseGlasses.exposed(player), "From under a tree they can still see it, and it burns");
            Vec3 sun = EclipseGlasses.sun(level, 0);
            west = BlockPos.containing(player.getEyePosition().add(sun.scale(3)));
            level.setBlockAndUpdate(west, Blocks.STONE.defaultBlockState());
            h.assertTrue(!EclipseGlasses.exposed(player), "With a wall in front of it, no");
            level.setBlockAndUpdate(west, Blocks.GLASS.defaultBlockState());
            h.assertTrue(EclipseGlasses.exposed(player), "Plain glass is no help");
            level.setBlockAndUpdate(west, Blocks.AIR.defaultBlockState());

            EclipseService.beginTotality(server);
            h.assertTrue(!EclipseGlasses.exposed(player), "Totality is safe to look at");
            EclipseService.beginRing(server, EclipseSky.OLD);
            h.assertTrue(EclipseGlasses.exposed(player), "A ring of fire never is");
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(HelixItems.ECLIPSE_GLASSES.get()));
            h.assertTrue(!EclipseGlasses.exposed(player), "but through the glasses");
            h.succeed();
        } finally {
            level.setBlockAndUpdate(over, Blocks.AIR.defaultBlockState());
            if (west != null) level.setBlockAndUpdate(west, Blocks.AIR.defaultBlockState());
            EclipseGlasses.leans(player, 0);
            clear(server);
            level.setDayTime(time);
            EclipseGameTests.remove(player);
        }
    }

    private static void look(ServerPlayer player, Vec3 way) {
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, player.getEyePosition().add(way.scale(10)));
    }

    /** The calendar on the wall and the console's line both know which kind is coming. */
    @GameTest(template = "rewind_empty", batch = "eclipse.ring")
    public static void theCalendarSaysWhichKindIsComing(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        EclipseSavedData data = EclipseSavedData.get(server, EclipseSky.OLD);
        try {
            clear(server);
            data.begin(new EclipseTimeline(0, 20, 20, 20), EclipseCalendar.day(server.overworld().getDayTime()) - 1);
            data.end();
            String said = AdminEvents.start(server, null, "eclipse", 3);
            h.assertTrue(said.contains("a ring of fire at noon") && EclipseService.nextIsRing(server, EclipseSky.OLD), "The console says so: " + said);
            var page = new com.jayptucker.heroesevolved.events.EclipseCalendarBlockEntity(h.absolutePos(new BlockPos(3, 2, 3)), com.jayptucker.heroesevolved.registry.ModBlocks.ECLIPSE_CALENDAR.get().defaultBlockState());
            page.setLevel(h.getLevel());
            page.refresh(server.overworld());
            h.assertTrue(page.ring() && !page.active(), "and the page is drawn for one");
            data.ringNext(false, 5);
            page.refresh(server.overworld());
            h.assertTrue(!page.ring(), "till it isn't");
            h.succeed();
        } finally {
            data.ringNext(false, 5);
            clear(server);
        }
    }
}
