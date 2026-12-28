package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.dungeon.FreighterGameTests;
import com.jayptucker.heroesevolved.mission.Missions;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.FirstTownTestSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Where and when somebody is in the middle of one of the story's missions ({@code mission/Missions}): the ship's are asked in {@link ShipGameTests}. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RebornMissionGameTests {
    private RebornMissionGameTests() {}

    private static void at(GameTestHelper h, ServerPlayer p, Vec3 at, String mission, String says) {
        p.setPos(at);
        String is = Missions.at(p);
        h.assertTrue(java.util.Objects.equals(is, mission), says + ": " + is + ", not " + mission);
    }

    @GameTest(template = "rewind_empty", batch = "reborn.missions", timeoutTicks = 200)
    public static void aMissionIsItsPlaceWhileTheStoryIsThere(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel world = NewWorld.world(server);
        RebornData data = RebornData.get(server);
        CompoundTag before = data.save(new CompoundTag(), server.registryAccess());
        ServerPlayer p = null;
        try (FirstTownTestSupport town = new FirstTownTestSupport(h)) {
            data.restart();
            Site site = new Site(new BlockPos(6_030, 150, 6_010), Rotation.CLOCKWISE_90);
            Noonday.stands(site);
            Vec3 yard = site.point(20.5, 17, -8), away = site.point(20.5, 17, -40);
            p = FreighterGameTests.player(world, away, NewPowers.AURORA);

            for (Beat b : new Beat[] {Beat.FAR, Beat.NOONDAY, Beat.HALL, Beat.RUN}) {
                data.beat = b;
                at(h, p, yard, "noonday", b + ", at Noonday");
                at(h, p, away, null, b + ", still on the way there");
            }
            for (Beat b : new Beat[] {Beat.SHOP, Beat.ABOARD, Beat.AFTER, Beat.DONE}) { data.beat = b; at(h, p, yard, null, b + ", which has nothing to do with Noonday"); }

            Vec3 barn = BarnNight.middle(FirstTown.barn(world));
            data.beat = Beat.BARN;
            at(h, p, barn, "barn", "The first night in the barn");
            at(h, p, barn.add(BarnNight.ROUND + 1, 0, 0), null, "Off in the wheat that night");
            data.beat = Beat.LOW;
            at(h, p, barn, null, "Any night after it");

            data.beat = Beat.TOUR;
            StoryActorEntity her = StoryActorEntity.spawn(world, Role.LILY, barn, 0, "test:lily");
            Lily.lend(her);
            // (She shows nobody round without whoever has it.)
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(NewPowers.REDSHIFT));
            at(h, p, barn, null, "Lily, not showing anybody round");
            Tour.call(p);
            at(h, p, barn.add(6, 0, 0), "tour", "Walking the town with her");
            at(h, p, barn.add(Tour.WITH + 1, 0, 0), null, "Nowhere near her");
            Tour.rest(server);
            at(h, p, barn, null, "The tour broken off");

            data.beat = Beat.RUN;
            data.off = true;
            at(h, p, yard, null, "With the story switched off");
        } finally {
            Tour.rest(server);
            Lily.lend((StoryActorEntity) null);
            Lily.lend(false);
            Noonday.forget();
            RebornData old = RebornData.load(before, server.registryAccess());
            data.restart();
            data.beat = old.beat; data.off = old.off; data.owed.clear(); data.without.clear();
            if (p != null) { com.jayptucker.heroesevolved.PowerOwnershipTestSupport.release(p); p.discard(); }
        }
        h.succeed();
    }
}
