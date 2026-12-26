package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Mercy;
import com.jayptucker.heroesevolved.gifted.SiegeGeometry;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * The people the Company took come back (December 2026): with the next raid, as one of its own. Beat the raid and they
 * stand lost; reach them and they go home to the village they were taken from, its guardian.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TakenGameTests {
    private static BlockPos at(GameTestHelper h, int x, int z) { return h.absolutePos(new BlockPos(x, 2, z)); }

    private static Vec3 spot(GameTestHelper h, int x, int z) { return Vec3.atBottomCenterOf(at(h, x, z)); }

    private static ServerPlayer player(GameTestHelper h, Vec3 at, String name) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setPos(at);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void cleanup(GameTestHelper h, Taken.Person person, Entity... entities) {
        if (person != null) Taken.forget(h.getLevel(), person.id());
        for (Entity e : entities) {
            if (e instanceof ServerPlayer p) {
                CompanyAttention.forget(p);
                p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            } else if (e != null && !e.isRemoved()) e.discard();
        }
        for (Villager v : h.getLevel().getEntitiesOfClass(Villager.class, new AABB(at(h, 6, 6)).inflate(24))) v.discard();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "company.taken.asset")
    public static void someoneTheCompanyTookComesBackWithARaidAndCanBeBroughtHome(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos far = at(h, 6, 6).offset(80, 0, 0);
        Villager was = EntityType.VILLAGER.create(level);
        if (was == null) throw new AssertionError("No villager");
        was.moveTo(spot(h, 1, 1));
        GiftedVillagers.give(was, ModAbilities.HYDROKINESIS_ID);
        Taken.Person person = Taken.add(level, was, ModAbilities.HYDROKINESIS_ID, far, "Elmwood");
        h.assertTrue(person != null && Taken.next(level) != person, "Taken today: not seen again until tomorrow");
        Taken.backdate(level, person.id(), 1000);
        h.assertTrue(Taken.next(level) != null && Taken.next(level).id().equals(person.id()), "A day later the Company brings them");
        ServerPlayer p = player(h, spot(h, 6, 6), "Wren");
        CompanyAttention.set(p, 90);
        Raid op = Raid.start(level, p, at(h, 6, 6), spot(h, 3, 3));
        h.assertTrue(op != null, "A raid");
        // The taken come with the last wave.
        op.lastWave();
        op.now();
        Mob[] asset = {null};
        h.runAfterDelay(4, () -> {
            try {
                for (Mob m : Taken.assets()) if (person.id().equals(m.getPersistentData().getUUID(Taken.ASSET_TAG))) asset[0] = m;
                h.assertTrue(op.stage() == Raid.Stage.COMING && asset[0] != null, "The raid brings one of its own: " + Taken.assets());
                Gift gift = Gift.read(asset[0]);
                h.assertTrue(gift != null && gift.evil() && gift.origin() == Gift.Origin.ASSET && gift.name().equals(person.name())
                        && gift.power().equals(ModAbilities.HYDROKINESIS_ID) && far.equals(gift.home()),
                        "It is them, their gift turned: " + gift);
                for (CompanyAgentEntity a : op.agents()) if (a.isAlive()) a.hurt(p.damageSources().playerAttack(p), 1000);
            } catch (RuntimeException | AssertionError e) { if (!op.over()) op.callOff(); cleanup(h, person, p, asset[0]); throw e; }
        });
        h.runAfterDelay(7, () -> {
            try {
                h.assertTrue(op.over() && Mercy.dazed(asset[0]), "The raid beaten, they stand lost with nobody giving orders");
                p.setPos(asset[0].position().add(1.5, 0, 0));
                p.setShiftKeyDown(true);
                p.setPose(Pose.CROUCHING);
            } catch (RuntimeException | AssertionError e) { cleanup(h, person, p, asset[0]); throw e; }
        });
        h.runAfterDelay(7 + SiegeGeometry.MERCY_TICKS + SiegeGeometry.RETURN_TICKS + 8, () -> {
            try {
                h.assertTrue(asset[0].isRemoved() && !Taken.assets().contains(asset[0]), "Reached, the Company's asset is gone");
                Villager back = null;
                for (Villager v : level.getEntitiesOfClass(Villager.class, asset[0].getBoundingBox().inflate(3)))
                    if (GiftedMobs.isGifted(v)) back = v;
                h.assertTrue(back != null && GiftedMobs.isGood(back), "and they are themselves again, their gift good");
                h.assertTrue(far.equals(GiftedMobs.of(back).gift().home()), "guarding the village they were taken from");
                h.assertTrue(Taken.all(level).stream().noneMatch(t -> t.id().equals(person.id())), "The Company no longer has them");
                var thanks = p.getEffect(MobEffects.HERO_OF_THE_VILLAGE);
                h.assertTrue(thanks != null && thanks.getAmplifier() == 1, "Whoever reached them is thanked as for a village saved");
                h.succeed();
            } finally { cleanup(h, person, p, asset[0]); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "company.taken.killed")
    public static void killedTheyAreGoneForGood(GameTestHelper h) {
        var level = h.getLevel();
        Villager was = EntityType.VILLAGER.create(level);
        if (was == null) throw new AssertionError("No villager");
        was.moveTo(spot(h, 1, 1));
        Taken.Person person = Taken.add(level, was, ModAbilities.PHASING_ID, at(h, 6, 6).offset(80, 0, 0), "Elmwood");
        ServerPlayer p = player(h, spot(h, 6, 6), "Wren");
        Mob asset = Taken.bring(level, null, person, spot(h, 3, 3), p);
        try {
            h.assertTrue(asset != null && Taken.asset(asset), "Brought as one of the Company's own");
            // A renegade fight caps any one blow (RenegadeFight), so it is worn down first.
            asset.setHealth(1);
            asset.invulnerableTime = 0;
            asset.hurt(p.damageSources().playerAttack(p), 10_000);
            h.assertTrue(!asset.isAlive() && Taken.all(level).stream().noneMatch(t -> t.id().equals(person.id())), "Killed, they are gone for good");
            h.succeed();
        } finally { cleanup(h, person, p, asset); }
    }
}
