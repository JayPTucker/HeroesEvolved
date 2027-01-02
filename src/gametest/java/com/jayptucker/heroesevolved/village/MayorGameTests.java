package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The village mayor and the golden statues (Trello #269, #273): who is chosen and who takes the sash after them, the
 * thanks they give face to face and what each pick is worth, the unveiling, the traders' discount, and the old memorial
 * stones and busts turning into statues. Each test stands its own little village in its own batch.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MayorGameTests {
    private static BlockPos at(GameTestHelper h, int x, int z) { return h.absolutePos(new BlockPos(x, 2, z)); }

    private static BlockPos bell(GameTestHelper h) {
        BlockPos bell = at(h, 6, 6);
        h.getLevel().setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        return bell;
    }

    /** One of the village's people: with MCA loaded ({@code -- -Pmca}), one of its humans, as a town would have. */
    private static Villager villager(GameTestHelper h, BlockPos at, VillagerProfession job, int level) {
        Villager v = EntityType.VILLAGER.create(h.getLevel());
        v.moveTo(Vec3.atBottomCenterOf(at));
        v.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        v.setVillagerData(new VillagerData(VillagerType.PLAINS, job, level));
        v.setVillagerXp(level * 10);
        return Villagers.enter(h.getLevel(), v);
    }

    private static ServerPlayer player(GameTestHelper h, BlockPos at, String name, ResourceLocation power) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setPos(Vec3.atBottomCenterOf(at));
        p.setGameMode(GameType.SURVIVAL);
        var data = com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty();
        if (power != null) data = data.assignDormant(power).unlock(power);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, data);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void cleanup(GameTestHelper h, BlockPos bell, List<Entity> entities) {
        for (Entity e : entities) {
            if (e instanceof ServerPlayer p) {
                Dialogue.Talk talk = Dialogue.of(p);
                if (talk != null) Dialogue.end(talk);
                p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            } else if (e != null) e.discard();
        }
        for (HeroStatue s : h.getLevel().getEntitiesOfClass(HeroStatue.class, new AABB(bell).inflate(16))) s.discard();
        VillageMemory.forget(h.getLevel(), bell);
    }

    /** {@code trader} starts trading with {@code p}, as a right-click and MCA's Trade button both make it. */
    private static void trade(Villager trader, ServerPlayer p) {
        try {
            var start = Villager.class.getDeclaredMethod("startTrading", net.minecraft.world.entity.player.Player.class);
            start.setAccessible(true);
            start.invoke(trader, p);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    /** Clicks on through {@code p}'s talk until it asks something; false if it ended first. */
    private static boolean toQuestion(ServerPlayer p) {
        for (int i = 0; i < 12; i++) {
            Dialogue.Talk talk = Dialogue.of(p);
            if (talk == null) return false;
            if (talk.asking()) return true;
            Dialogue.advance(p);
        }
        return false;
    }

    private static int count(ServerPlayer p, net.minecraft.world.item.Item item) {
        int n = 0;
        for (var stack : p.getInventory().items) if (stack.is(item)) n += stack.getCount();
        return n;
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "mayor.chosen")
    public static void theMostSeasonedTraderTakesTheSashAndAnotherWhenTheyDie(GameTestHelper h) {
        BlockPos bell = bell(h);
        Villager farmer = villager(h, at(h, 3, 3), VillagerProfession.FARMER, 1);
        Villager smith = villager(h, at(h, 9, 3), VillagerProfession.WEAPONSMITH, 4);
        Villager idler = villager(h, at(h, 3, 9), VillagerProfession.NITWIT, 1);
        List<Entity> all = new ArrayList<>(List.of(farmer, smith, idler));
        try {
            var v = VillageMemory.of(h.getLevel(), bell);
            Villager mayor = Mayors.appoint(h.getLevel(), v);
            h.assertTrue(mayor == smith, "The most experienced trader is chosen: " + (mayor == null ? "nobody" : mayor.getVillagerData()));
            h.assertTrue(Mayors.isMayor(smith) && smith.hasCustomName() && smith.isPersistenceRequired(),
                    "They wear the sash, have a name and won't despawn: " + smith.getName().getString());
            h.assertTrue(v.office().name().equals(smith.getName().getString()), "The town knows its mayor's name");
            if (net.neoforged.fml.ModList.get().isLoaded("mca")) {
                h.assertTrue("mca".equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(smith.getType()).getNamespace()),
                        "With MCA the mayor is one of its people: " + smith.getType());
                h.assertTrue(!smith.getName().getString().equals(Mayors.nameFor(smith.getUUID())), "...and keeps the name MCA gave them");
            }
            String first = v.office().name();
            smith.kill();
            Mayors.office(h.getLevel(), v);
            Villager next = Mayors.mayor(h.getLevel(), v);
            h.assertTrue(next == farmer, "When they die the next in line takes the sash, never the nitwit: " + (next == null ? "nobody" : next.getVillagerData()));
            h.assertTrue(!v.office().name().equals(first) && Mayors.isMayor(farmer) && !Mayors.isMayor(idler), "A new name in the office");
            h.succeed();
        } finally { cleanup(h, bell, all); }
    }

    /** A new mayor's name is their own: not the last mayor's, nor anyone's in town, though two villagers' numbers can give the same one. */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "mayor.namesake")
    public static void aNewMayorNeverHasTheLastOnesName(GameTestHelper h) {
        BlockPos bell = bell(h);
        Villager smith = villager(h, at(h, 9, 3), VillagerProfession.WEAPONSMITH, 4);
        List<Entity> all = new ArrayList<>(List.of(smith));
        try {
            var v = VillageMemory.of(h.getLevel(), bell);
            String last = Mayors.nameFor(smith.getUUID());
            v.office.name = last;
            h.assertTrue(Mayors.appoint(h.getLevel(), v) == smith, "The smith is mayor");
            String own = smith.getName().getString();
            h.assertTrue(!own.equals(last), "The last mayor's name went with them: " + own);
            h.assertTrue(own.equals(v.office().name()), "The town knows the new one: " + v.office().name());
        } finally { cleanup(h, bell, all); }
        h.succeed();
    }

    /**
     * One sash at a time. A mayor whose part of town wasn't loaded while the town was away has not left (only time the
     * town is there counts), and an old mayor coming back into a loaded part of town after the office passed on loses
     * theirs; a body MCA swapped in (new UUID, same name) keeps it.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "mayor.away")
    public static void timeAwayIsNotLeavingAndOnlyOneWearsTheSash(GameTestHelper h) {
        BlockPos bell = bell(h);
        Villager smith = villager(h, at(h, 9, 3), VillagerProfession.WEAPONSMITH, 4);
        Villager farmer = villager(h, at(h, 3, 3), VillagerProfession.FARMER, 1);
        List<Entity> all = new ArrayList<>(List.of(smith, farmer));
        try {
            var level = h.getLevel();
            var v = VillageMemory.of(level, bell);
            h.assertTrue(Mayors.appoint(level, v) == smith, "The smith is mayor");
            UUID mayor = smith.getUUID();
            v.office.mayor = UUID.randomUUID();
            h.assertTrue(Mayors.mayor(level, v) == smith && mayor.equals(v.office().mayor()), "A body with a new UUID and their name keeps the sash");
            farmer.addTag(Mayors.TAG);
            Mayors.office(level, v);
            h.assertTrue(Mayors.isMayor(smith) && !Mayors.isMayor(farmer), "An old mayor back in a loaded part of town loses theirs");
            // The mayor's part of town is not loaded, and then the whole town was away a day.
            smith.discard();
            Mayors.office(level, v);
            v.office.lookedAt -= 30_000;
            Mayors.office(level, v);
            h.assertTrue(mayor.equals(v.office().mayor()) && !Mayors.isMayor(farmer), "A day the town wasn't there is not a day their mayor was missing");
            v.office.missing = Mayors.GONE - 1;
            v.office.lookedAt = Math.max(0, level.getGameTime() - 200);   // below 0 means never, in a world just made
            Mayors.office(level, v);
            h.assertTrue(Mayors.isMayor(farmer) && farmer.getUUID().equals(v.office().mayor()), "Missing a day while the town is there, they have left");
            h.succeed();
        } finally { cleanup(h, bell, all); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "mayor.thanks")
    public static void theMayorThanksEveryoneFaceToFaceAndTheHeroPicksBetter(GameTestHelper h) {
        BlockPos bell = bell(h);
        Villager mayor = villager(h, at(h, 4, 4), VillagerProfession.LIBRARIAN, 3);
        ServerPlayer hero = player(h, at(h, 10, 10), "Wren", null), friend = player(h, at(h, 1, 10), "Ash", null);
        List<Entity> all = new ArrayList<>(List.of(mayor, hero, friend));
        try {
            var level = h.getLevel();
            var v = VillageMemory.of(level, bell);
            h.assertTrue(Mayors.appoint(level, v) == mayor, "The village has its mayor");
            VillageMemory.record(level, bell, "the wildfire", VillageMemory.Outcome.SAVED, hero, List.of(hero, friend), 3, 3);
            Mayors.Thanks thanks = Mayors.owed(v, hero.getUUID());
            h.assertTrue(thanks != null && Mayors.owed(v, friend.getUUID()) == thanks, "The mayor owes them both their thanks");
            h.assertTrue(thanks.until() - level.getGameTime() == Mayors.WINDOW, "For three days");
            Mayors.look(level, v);
            h.assertTrue(Dialogue.of(hero) == null && mayor.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING),
                    "The mayor glows, but waits for them to come close");
            hero.setPos(mayor.getX() + 1.5, mayor.getY(), mayor.getZ());
            Mayors.look(level, v);
            Dialogue.Talk talk = Dialogue.of(hero);
            h.assertTrue(talk != null && talk.speaker == mayor, "Within two blocks the dialogue box opens with the mayor");
            h.assertTrue(talk.line().contains("Wren") && talk.line().contains("wildfire"), "They name the hero and what they ended: " + talk.line());
            h.assertTrue(toQuestion(hero), "...and ask them to pick");
            // (Saving the village was an objective too, and that paid them both already: only what the mayor gives counts here.)
            int had = count(hero, Items.EMERALD), friendHad = count(friend, Items.EMERALD);
            Dialogue.choose(hero, 0);
            Dialogue.finish(hero);
            h.assertTrue(count(hero, Items.EMERALD) - had == 24, "The hero's purse: " + had + " and then " + count(hero, Items.EMERALD));
            h.assertTrue(Mayors.owed(v, hero.getUUID()) == null && Mayors.owed(v, friend.getUUID()) == thanks, "The hero is thanked; the friend still waits");
            int before = v.standing(friend.getUUID());
            friend.setPos(mayor.getX(), mayor.getY(), mayor.getZ() + 1.5);
            Mayors.look(level, v);
            h.assertTrue(Dialogue.of(friend) != null && toQuestion(friend), "The friend gets their own word");
            h.assertTrue(Dialogue.of(friend).line().contains("take something"), "...and a smaller pick: " + Dialogue.of(friend).line());
            Dialogue.choose(friend, 3);
            Dialogue.finish(friend);
            h.assertTrue(count(friend, Items.EMERALD) == friendHad && v.standing(friend.getUUID()) == before + Mayors.REFUSED,
                    "Turning it down is remembered as standing: " + before + " -> " + v.standing(friend.getUUID()));
            h.assertTrue(v.office().thanks().isEmpty(), "Everyone thanked: the thanks are over");
            Mayors.look(level, v);
            h.assertTrue(Dialogue.of(friend) == null, "Nobody is thanked twice");
            h.succeed();
        } finally { cleanup(h, bell, all); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "mayor.walkout")
    public static void walkingOutLeavesTheThanksForLater(GameTestHelper h) {
        BlockPos bell = bell(h);
        Villager mayor = villager(h, at(h, 4, 4), VillagerProfession.CLERIC, 2);
        ServerPlayer hero = player(h, at(h, 10, 10), "Wren", null);
        List<Entity> all = new ArrayList<>(List.of(mayor, hero));
        try {
            var level = h.getLevel();
            var v = VillageMemory.of(level, bell);
            Mayors.appoint(level, v);
            VillageMemory.record(level, bell, "a meltdown", VillageMemory.Outcome.SAVED, hero, List.of(hero), 3, 3);
            hero.setPos(mayor.getX() + 1.5, mayor.getY(), mayor.getZ());
            Mayors.look(level, v);
            Dialogue.end(Dialogue.of(hero));
            h.assertTrue(Mayors.owed(v, hero.getUUID()) != null, "Walking out without picking leaves them owed");
            Mayors.look(level, v);
            h.assertTrue(Dialogue.of(hero) == null, "The mayor doesn't start again while they're still standing there");
            hero.setPos(mayor.getX() + 6, mayor.getY(), mayor.getZ());
            Mayors.look(level, v);
            hero.setPos(mayor.getX() + 1.5, mayor.getY(), mayor.getZ());
            Mayors.look(level, v);
            h.assertTrue(Dialogue.of(hero) != null, "Step away and come back, and they're thanked");
            h.succeed();
        } finally { cleanup(h, bell, all); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "mayor.unveil")
    public static void theMayorUnveilsASecondSavesStatueAndTradersTakeAFifthOff(GameTestHelper h) {
        BlockPos bell = bell(h);
        Villager mayor = villager(h, at(h, 4, 4), VillagerProfession.ARMORER, 3);
        Villager trader = villager(h, at(h, 1, 1), VillagerProfession.FARMER, 1);
        ServerPlayer hero = player(h, at(h, 10, 10), "Wren", ModAbilities.PYROKINESIS_ID);
        List<Entity> all = new ArrayList<>(List.of(mayor, trader, hero));
        try {
            var level = h.getLevel();
            var v = VillageMemory.of(level, bell);
            Mayors.appoint(level, v);
            VillageMemory.record(level, bell, "the wildfire", VillageMemory.Outcome.SAVED, hero, List.of(hero), 3, 3);
            VillageMemory.record(level, bell, "a renegade", VillageMemory.Outcome.SAVED, hero, List.of(hero), 3, 3);
            Statues.Statue statue = Statues.of(v, hero.getUUID());
            h.assertTrue(statue != null && !statue.raised(), "Their second save: a statue waits to be unveiled");
            hero.setPos(mayor.getX() + 1.5, mayor.getY(), mayor.getZ());
            Mayors.look(level, v);
            h.assertTrue(toQuestion(hero), "The hero talks it through with the mayor");
            h.assertTrue(statue.raised(), "The mayor unveils it during their thanks");
            HeroStatue figure = level.getEntitiesOfClass(HeroStatue.class, new AABB(bell).inflate(12)).stream().findFirst().orElse(null);
            h.assertTrue(figure != null && figure.veil() > 0 && figure.heroName().equals("Wren"), "Under a cloth that lifts off it");
            h.assertTrue(figure.gesture() == Statues.gesture("heroesevolved:pyrokinesis"), "Holding their power's gesture");
            Dialogue.choose(hero, 1);
            Dialogue.finish(hero);
            h.assertTrue(hero.getInventory().items.stream().anyMatch(s -> s.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)
                    && s.getHoverName().getString().equals(v.name() + "'s Thanks") && s.isEnchanted()), "The smith's finest, named for the town");
            List<MerchantOffer> offers = trader.getOffers();
            h.assertTrue(!offers.isEmpty(), "The farmer trades");
            ServerPlayer stranger = player(h, at(h, 1, 3), "Moss", null);
            all.add(stranger);
            trade(trader, stranger);
            int[] plain = offers.stream().mapToInt(MerchantOffer::getSpecialPriceDiff).toArray();
            trader.setTradingPlayer(null);
            trader.getGossips().remove(hero.getUUID(), net.minecraft.world.entity.ai.gossip.GossipType.MAJOR_POSITIVE);
            trader.getGossips().remove(hero.getUUID(), net.minecraft.world.entity.ai.gossip.GossipType.MINOR_POSITIVE);
            hero.removeEffect(net.minecraft.world.effect.MobEffects.HERO_OF_THE_VILLAGE);   // measure the statue alone
            trade(trader, hero);   // as vanilla's click and MCA's Trade button both do
            for (int i = 0; i < offers.size(); i++) {
                MerchantOffer o = offers.get(i);
                h.assertTrue(o.getSpecialPriceDiff() == plain[i] - Statues.discount(o) && Statues.discount(o) >= 1,
                        "A fifth off (at least one) for the hero on the plinth: " + o.getSpecialPriceDiff() + " against " + plain[i]
                                + " of " + o.getBaseCostA().getCount());
            }
            trader.setTradingPlayer(null);
            trade(trader, stranger);
            for (int i = 0; i < offers.size(); i++)
                h.assertTrue(offers.get(i).getSpecialPriceDiff() == plain[i], "...and none of it is left for the next customer");
            trader.setTradingPlayer(null);
            VillageMemory.record(level, bell, "a raid", VillageMemory.Outcome.FALLEN, null, List.of(), 0, 3);
            h.assertTrue(v.statues().isEmpty() && level.getEntity(statue.figure()) == null, "If the village falls, its statues fall with it");
            h.succeed();
        } finally { cleanup(h, bell, all); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "mayor.convert")
    public static void oldMemorialsAndBustsBecomeStatues(GameTestHelper h) {
        BlockPos bell = bell(h);
        ServerPlayer hero = player(h, at(h, 10, 10), "Wren", null);
        List<Entity> all = new ArrayList<>(List.of(hero));
        try {
            var level = h.getLevel();
            var v = VillageMemory.of(level, bell);
            VillageMemory.record(level, bell, "the wildfire", VillageMemory.Outcome.SAVED, hero, List.of(hero), 3, 3);
            VillageMemory.record(level, bell, "a meltdown", VillageMemory.Outcome.SAVED, hero, List.of(hero), 3, 3);
            v.statues.clear();   // as a world from before 1.4 had them: a stone, a bust and a stone for the lost
            BlockPos stone = at(h, 2, 2), bust = at(h, 10, 2), lost = at(h, 2, 10);
            level.setBlockAndUpdate(stone, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            level.setBlockAndUpdate(stone.above(), Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0));
            level.setBlockAndUpdate(bust, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            level.setBlockAndUpdate(bust.above(), Blocks.PLAYER_HEAD.defaultBlockState());
            level.setBlockAndUpdate(bust.relative(Direction.WEST), Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.WEST));
            level.setBlockAndUpdate(lost, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
            v.memorials.clear();
            v.memorials.addAll(List.of(stone, bust, lost));
            v.busts.clear();
            v.busts.add(hero.getUUID());
            v.statued = false;
            Statues.convert(level, v);
            h.assertTrue(level.getBlockState(stone).isAir() && level.getBlockState(stone.above()).isAir(), "The memorial stone and its sign come down");
            h.assertTrue(level.getBlockState(bust).isAir() && level.getBlockState(bust.above()).isAir()
                    && level.getBlockState(bust.relative(Direction.WEST)).isAir(), "The bust and its plaque come down");
            h.assertTrue(level.getBlockState(lost).is(Blocks.POLISHED_BLACKSTONE) && v.memorials().equals(List.of(lost)), "The stone for the lost stays");
            Statues.Statue statue = Statues.of(v, hero.getUUID());
            h.assertTrue(statue != null && statue.raised() && v.busts().isEmpty(), "The hero who had a bust has a statue now");
            h.succeed();
        } finally { cleanup(h, bell, all); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "mayor.admin")
    public static void theConsoleOpensAndClosesThanks(GameTestHelper h) {
        BlockPos bell = bell(h);
        Villager clerk = villager(h, at(h, 4, 4), VillagerProfession.LIBRARIAN, 2);
        ServerPlayer op = player(h, at(h, 8, 8), "Juniper", null);
        List<Entity> all = new ArrayList<>(List.of(clerk, op));
        try {
            var server = h.getLevel().getServer();
            var row = com.jayptucker.heroesevolved.admin.AdminEvents.describe(server, op).stream()
                    .filter(e -> e.id().equals("mayor")).findFirst().orElse(null);
            h.assertTrue(row != null && row.canStart() && row.starts().size() == 6, "The console has a Mayors and statues row for the player's village");
            String said = com.jayptucker.heroesevolved.admin.AdminEvents.start(server, op, "mayor", 0);
            var v = VillageMemory.of(h.getLevel(), bell);
            h.assertTrue(Mayors.mayor(h.getLevel(), v) == clerk, "Appoint chooses a mayor: " + said);
            said = com.jayptucker.heroesevolved.admin.AdminEvents.start(server, op, "mayor", 2);
            Statues.Statue statue = Statues.of(v, op.getUUID());
            h.assertTrue(Mayors.owed(v, op.getUUID()) != null && statue != null && !statue.raised(), "Thank with a statue opens thanks and owes a statue: " + said);
            h.assertTrue(com.jayptucker.heroesevolved.admin.AdminEvents.describe(server, op).stream().anyMatch(e -> e.id().equals("mayor") && e.active()),
                    "The row shows thanks open");
            said = com.jayptucker.heroesevolved.admin.AdminEvents.cancel(server, op, "mayor");
            h.assertTrue(Mayors.owed(v, op.getUUID()) == null && statue.raised(), "Cancel closes the thanks; the statue owed goes up anyway: " + said);
            said = com.jayptucker.heroesevolved.admin.AdminEvents.start(server, op, "mayor", 5);
            h.assertTrue(v.statues().isEmpty() && !h.getLevel().getBlockState(statue.foot()).is(Blocks.GOLD_BLOCK), "Take down removes it: " + said);
            h.succeed();
        } finally { cleanup(h, bell, all); }
    }
}
