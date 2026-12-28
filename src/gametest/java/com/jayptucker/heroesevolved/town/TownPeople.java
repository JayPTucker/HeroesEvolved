package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/** The people of a placed town (called by {@link TownGameTests}): someone behind every counter, police at the station, and all of them talk. */
final class TownPeople {
    private TownPeople() {}

    static final class Visitor extends FakePlayer {
        Visitor(ServerLevel level, Vec3 at) {
            super(level, new GameProfile(UUID.randomUUID(), "Visitor"));
            setPos(at);
            setGameMode(GameType.SURVIVAL);
            setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            level.addNewPlayer(this);
        }
        @Override public void sendSystemMessage(Component c) {}
        void leave() {
            Dialogue.quit(this);
            serverLevel().removePlayerImmediately(this, Entity.RemovalReason.DISCARDED);
        }
        /** A right-click as the server hears it: at a point on them first (Minecraft Comes Alive answers that), then the plain use. */
        Dialogue.Talk use(Entity who) {
            setPos(who.position().add(1.5, 0, 0));
            if (CommonHooks.onInteractEntityAt(this, who, Vec3.ZERO, InteractionHand.MAIN_HAND) == null
                    && !who.interactAt(this, Vec3.ZERO, InteractionHand.MAIN_HAND).consumesAction()) interactOn(who, InteractionHand.MAIN_HAND);
            return Dialogue.of(this);
        }
    }

    static void check(GameTestHelper h, ServerLevel level, BlockPos bell, TownPlan plan) {
        VillageMemory.Village v = VillageMemory.of(level, bell);
        level.setDayTime(level.getDayTime() / 24_000 * 24_000 + 3_000);
        List<Shops.Post> shops = Shops.posts(level, v, "keeper:"), officers = Shops.posts(level, v, "officer");
        long drawn = plan.lots().stream().filter(l -> l.design() != null && l.design().id().startsWith("shops/") && l.design() != TownPlan.STORE).count();   // the general store waits for whoever keeps it
        h.assertTrue(shops.size() == drawn && drawn >= 5, "A counter in every shop: " + shops.size() + " in " + drawn);
        for (Shops.Post post : shops) {
            h.assertTrue(!level.getBlockState(post.at().below()).isAir() && level.isEmptyBlock(post.at()) && level.isEmptyBlock(post.at().above()), "Room to stand at " + post);
            h.assertTrue(level.getEntitiesOfClass(Villager.class, new AABB(post.at())).stream().anyMatch(x -> Shops.trade(x) == post.trade()), "Its keeper starts there: " + post + ", but near it are " + level.getEntitiesOfClass(Villager.class, new AABB(post.at()).inflate(6)).stream().map(x -> x.getClass().getSimpleName() + x.getTags() + " at " + x.position()).toList());
        }
        h.assertTrue(Shops.staff(level, v, false) == drawn, "Every shop is kept");
        Villager keeper = Shops.keeper(level, shops.getFirst().at());
        h.assertTrue(keeper != null && keeper.getOffers().size() == Shops.SELLS + Shops.BUYS, "They have goods and buy some: " + (keeper == null ? "nobody" : keeper.getOffers().size()));
        // One who is gone is replaced, the next day or when an admin says so.
        keeper.discard();
        h.assertTrue(Shops.staff(level, v, false) == drawn - 1, "Not on the same day");
        h.assertTrue(Shops.staff(level, v, true) == drawn, "One of the townspeople takes the shop on");
        for (Shops.Post post : officers)
            h.assertTrue(level.getEntitiesOfClass(PoliceOfficerEntity.class, new AABB(post.at())).size() == 1, "An officer starts at " + post);

        Visitor p = new Visitor(level, Vec3.atBottomCenterOf(bell.above()));
        try {
            Villager grocer = Shops.keeper(level, shops.getLast().at());
            Dialogue.Talk talk = p.use(grocer);
            h.assertTrue(talk != null && Dialogue.with(grocer) == talk && talk.asking(), "Used, a keeper talks instead of trading");
            List<String> replies = Dialogue.replies(talk);
            h.assertTrue(replies.containsAll(List.of(TownTalk.SHOP, TownTalk.CITY, TownTalk.WEIRD, TownTalk.BUY, TownTalk.BYE)), "What can be asked: " + replies);
            choose(h, p, talk, TownTalk.CITY);
            h.assertTrue(!talk.asking() && !talk.line().toLowerCase().contains("sylar"), "Nobody here knows of it: " + talk.line());
            Dialogue.advance(p);
            h.assertTrue(talk.asking() && !Dialogue.replies(talk).contains(TownTalk.CITY), "and it isn't asked twice");
            choose(h, p, talk, TownTalk.BUY);
            List<String> kinds = Dialogue.replies(talk);
            h.assertTrue(talk.asking() && kinds.size() >= Math.min(8, shops.size()), "Every kind of shop: " + kinds);
            Dialogue.choose(p, 0);
            h.assertTrue(talk.line().contains("here") || talk.line().contains("blocks") || talk.line().contains("You're in it"), "and the way there: " + talk.line());
            Dialogue.quit(p);
            // The flare is nobody's news until a player finds the readings (flare/FlareWatch); then it is everyone's.
            var server = level.getServer();
            FlareWatch.clear(server);
            try {
                talk = p.use(grocer);
                choose(h, p, talk, TownTalk.WEIRD);
                String before = talk.line();
                Dialogue.quit(p);
                FlareWatch.hitsIn(server, FlareWatch.LENGTH);
                talk = p.use(grocer);
                choose(h, p, talk, TownTalk.WEIRD);
                h.assertTrue(!before.contains("flare") && !before.equals(talk.line()), "They wonder, and then they know: " + before + " / " + talk.line());
                Dialogue.quit(p);
            } finally {
                FlareWatch.clear(server);
            }
            talk = p.use(grocer);
            choose(h, p, talk, TownTalk.SHOP);
            h.assertTrue(grocer.getTradingPlayer() == null, "First they answer");
            Dialogue.advance(p);
            h.assertTrue(talk.over() && grocer.getTradingPlayer() == p, "then they trade");
            grocer.setTradingPlayer(null);
            p.setShiftKeyDown(true);
            h.assertTrue(p.use(grocer) == null, "Crouching goes straight to their own trading");
            p.setShiftKeyDown(false);
            grocer.setTradingPlayer(null);
            // Anyone else with a menu of their own keeps it as a reply: with Minecraft Comes Alive, everyone has one.
            if (grocer.getClass() != Villager.class) {
                talk = p.use(grocer);
                h.assertTrue(talk != null && Dialogue.replies(talk).contains("Can we talk about something else?"), "MCA's menu is a reply: " + (talk == null ? null : Dialogue.replies(talk)));
                Dialogue.quit(p);
            }
            System.out.println("TOWN PEOPLE " + grocer.getClass().getSimpleName());
            level.setDayTime(level.getDayTime() / 24_000 * 24_000 + 13_000);
            talk = p.use(grocer);
            h.assertTrue(talk != null && !Dialogue.replies(talk).contains(TownTalk.SHOP), "Shut at night: " + (talk == null ? null : Dialogue.replies(talk)));
            Dialogue.quit(p);
            level.setDayTime(level.getDayTime() / 24_000 * 24_000 + 3_000);
            if (!officers.isEmpty()) {
                talk = p.use(level.getEntitiesOfClass(PoliceOfficerEntity.class, new AABB(officers.getFirst().at())).getFirst());
                h.assertTrue(talk != null && Dialogue.replies(talk).contains(TownTalk.BUY), "The police talk, too");
            }
        } finally {
            p.leave();
        }
        lastDays(h, level, v, (int) drawn);
    }

    /** With the sun coming (town/LastDays): boards over the houses, then every shop shut and its windows in; and when it is turned, all as it was. */
    private static void lastDays(GameTestHelper h, ServerLevel level, VillageMemory.Village v, int shops) {
        var pieces = com.jayptucker.heroesevolved.village.Projects.pieces(level, v);
        java.util.function.ToIntFunction<String> panes = folder -> pieces.stream().filter(x -> x.template().getPath().startsWith("town/" + folder + "/")).mapToInt(x ->
                (int) com.jayptucker.heroesevolved.village.Repairs.wanted(level, v, x).entrySet().stream().filter(e -> e.getValue().is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_PANES)
                        && level.getBlockState(e.getKey()).equals(e.getValue())).count()).sum();
        int homes = panes.applyAsInt("houses"), windows = panes.applyAsInt("shops");
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> were = new java.util.HashMap<>();
        for (var x : pieces) if (x.template().getPath().matches("town/(houses|shops)/.*")) for (BlockPos at : com.jayptucker.heroesevolved.village.Repairs.wanted(level, v, x).keySet()) were.put(at.immutable(), level.getBlockState(at));
        h.assertTrue(homes > 10 && windows > 10, "Windows to begin with: " + homes + ", " + windows);
        long houses = pieces.stream().filter(x -> x.template().getPath().startsWith("town/houses/")).count();
        for (int i = 0; i < 80; i++) { LastDays.pass(level, v, com.jayptucker.heroesevolved.flare.FlareNews.Stage.DAYS); LastDays.hurry(); }
        int half = LastDays.boarded(level, v.bell());
        h.assertTrue(half > 0 && half < houses && LastDays.broken(level, v.bell()) == 0 && panes.applyAsInt("houses") < homes, "Days to go: some houses are boarded up, " + half + " of " + houses + ", and no shop is touched");
        for (int i = 0; i < 80; i++) { LastDays.pass(level, v, com.jayptucker.heroesevolved.flare.FlareNews.Stage.LAST_DAY); LastDays.hurry(); }
        h.assertTrue(LastDays.boarded(level, v.bell()) == houses && LastDays.broken(level, v.bell()) == shops, "The last day: every house, " + LastDays.boarded(level, v.bell()) + " of " + houses + ", and every shop, " + LastDays.broken(level, v.bell()) + " of " + shops);
        int left = panes.applyAsInt("shops");
        h.assertTrue(left < windows * .85, "Their windows are in: " + left + " of " + windows);
        LastDays.pass(level, v, com.jayptucker.heroesevolved.flare.FlareNews.Stage.TURNED);
        // Whoever came home walks off again with every board still up (the land unloads, and what was to be done there is dropped): it is all done when they are back.
        LastDays.JOBS.clear();
        h.assertTrue(LastDays.boarded(level, v.bell()) > houses / 2, "The houses still have their boards to come down: " + LastDays.boarded(level, v.bell()) + " of " + houses);
        for (int i = 0; i < 2; i++) { LastDays.pass(level, v, com.jayptucker.heroesevolved.flare.FlareNews.Stage.TURNED); LastDays.hurry(); }
        for (var site : com.jayptucker.heroesevolved.village.Rebuild.all(level)) if (site.bell().equals(v.bell())) com.jayptucker.heroesevolved.village.Rebuild.hurry(level, site, 400);
        h.assertTrue(LastDays.boarded(level, v.bell()) == 0 && LastDays.broken(level, v.bell()) == 0, "It is over");
        List<String> odd = were.entrySet().stream().filter(e -> (e.getValue().is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_PANES) || e.getValue().is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS)) && !level.getBlockState(e.getKey()).is(e.getValue().getBlock()))   // it may join its neighbours better than it did
                .map(e -> e.getKey().toShortString() + " was " + e.getValue() + ", is " + level.getBlockState(e.getKey())).toList();
        h.assertTrue(odd.isEmpty(), "and every pane is back as it was, but " + odd.size() + ": " + odd.stream().limit(4).toList());
    }

    private static void choose(GameTestHelper h, Visitor p, Dialogue.Talk talk, String reply) {
        int at = Dialogue.replies(talk).indexOf(reply);
        h.assertTrue(at >= 0 && Dialogue.choose(p, at), "Can ask \"" + reply + "\" of " + Dialogue.replies(talk));
    }
}
