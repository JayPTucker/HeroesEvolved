package com.jayptucker.heroesevolved.meteor;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.UUID;

/**
 * Starfall: the night it falls on, falling stars landing (and what they leave), and the rock in the sky every power can
 * strike: its body, what each kind of blow takes off it, its caps, the pieces it sheds and how it breaks. Meteors land on
 * the test's own floor; each test has its own batch, since a blast reaches past a plot.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MeteorGameTests {
    private static Vec3 floor(GameTestHelper helper, double dx, double dz) {
        // The arena's stone floor is at absolutePos y 1 (a gap of air lies under it): stand on top of it.
        return Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 2, 5))).add(dx, 0, dz);
    }

    private static ServerPlayer player(GameTestHelper helper, Vec3 at, ResourceLocation power) {
        ServerPlayer p = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "starfall-helper")) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
        };
        try {
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(at);
        p.setNoGravity(true);
        p.setGameMode(GameType.SURVIVAL);
        if (power != null)
            p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty()
                    .assignDormant(power).unlock(power));
        helper.getLevel().addNewPlayer(p);
        return p;
    }

    private static Pig pig(GameTestHelper helper, Vec3 at) {
        Pig p = EntityType.PIG.create(helper.getLevel());
        if (p == null) throw new AssertionError("No pig");
        p.setPos(at);
        // It stands where it is put: a pig that strolls out of a small blast fails the test for nothing.
        p.setNoAi(true);
        helper.getLevel().addFreshEntity(p);
        return p;
    }

    private static void cleanup(Meteor m, Entity... entities) {
        if (m != null) {
            Meteors.cancel(m);
            com.jayptucker.heroesevolved.village.VillageTickets.release(skyKey(m));
        }
        for (Entity e : entities) {
            if (e == null) continue;
            if (e instanceof ServerPlayer p) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            else e.discard();
        }
    }

    private static boolean meteoriteNear(GameTestHelper helper, Vec3 at, int r) {
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(at).offset(-r, -r, -r), BlockPos.containing(at).offset(r, r, r)))
            if (helper.getLevel().getBlockState(p).is(ModBlocks.HELIXITE_METEORITE.get())) return true;
        return false;
    }

    /** The blocks down the column under {@code at}, for messages. */
    private static String column(GameTestHelper helper, Vec3 at) {
        StringBuilder out = new StringBuilder();
        BlockPos top = BlockPos.containing(at);
        for (int dy = 2; dy >= -5; dy--)
            out.append(top.getY() + dy).append('=').append(helper.getLevel().getBlockState(top.above(dy)).getBlock().getDescriptionId()
                    .replace("block.minecraft.", "").replace("block.heroesevolved.", "")).append(' ');
        return out.toString();
    }

    /** What the crater floor round {@code at} is made of, for messages. */
    private static String survey(GameTestHelper helper, Vec3 at) {
        java.util.Map<String, Integer> counts = new java.util.TreeMap<>();
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(at).offset(-7, -7, -7), BlockPos.containing(at).offset(7, 4, 7))) {
            var b = helper.getLevel().getBlockState(p).getBlock();
            if (b == net.minecraft.world.level.block.Blocks.AIR || b == net.minecraft.world.level.block.Blocks.STONE) continue;
            counts.merge(b.getDescriptionId().replace("block.minecraft.", "").replace("block.heroesevolved.", ""), 1, Integer::sum);
        }
        return counts.toString() + " top " + helper.getLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                BlockPos.containing(at).getX(), BlockPos.containing(at).getZ());
    }

    private static int shardsNear(GameTestHelper helper, Vec3 at, double r) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(r),
                i -> i.getItem().is(ModItems.HELIXITE_SHARD.get())).stream().mapToInt(i -> i.getItem().getCount()).sum();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "meteor.night")
    /**
     * Starfall comes at random, rarely (December 2026, the user: "random times on rare occasion, not before every
     * eclipse"): about one night in twenty at the default chance, never within {@link Starfall#GAP} nights of the last,
     * the same nights every time it is asked, different in another world, and with nothing to do with the Eclipse.
     */
    public static void starfallComesOnRareRandomNights(GameTestHelper helper) {
        long seed = 8_675_309L, tpd = EclipseCalendar.TICKS_PER_DAY, span = 2_000;
        java.util.List<Long> nights = new java.util.ArrayList<>();
        int eves = 0, evesChosen = 0;
        for (long d = 0; d < span; d++) {
            if (Starfall.chosen(seed, d)) nights.add(d);
            if (EclipseCalendar.isEclipseDay(d + 1)) { eves++; if (Starfall.chosen(seed, d)) evesChosen++; }
        }
        helper.assertTrue(nights.size() >= span / 40 && nights.size() <= span / 12,
                "Rare: " + nights.size() + " starfalls in " + span + " nights");
        for (int i = 1; i < nights.size(); i++)
            helper.assertTrue(nights.get(i) - nights.get(i - 1) > Starfall.GAP, "Never close together: days " + nights.get(i - 1) + " and " + nights.get(i));
        helper.assertTrue(evesChosen * 2 < eves, "Not the night before every Eclipse: " + evesChosen + " of " + eves);
        helper.assertTrue(nights.stream().anyMatch(d -> !EclipseCalendar.isEclipseDay(d + 1)), "Mostly on ordinary nights");
        helper.assertTrue(nights.stream().allMatch(d -> Starfall.chosen(seed, d)), "The same nights every time it is asked");
        helper.assertTrue(java.util.stream.LongStream.range(0, span).anyMatch(d -> Starfall.chosen(seed, d) != Starfall.chosen(seed + 1, d)),
                "Another world has other nights");
        long night = nights.get(0);
        helper.assertTrue(Starfall.night(seed, night * tpd + 14_000) && Starfall.night(seed, night * tpd + 22_900),
                "Its night, dusk to dawn, is starfall");
        helper.assertTrue(!Starfall.night(seed, night * tpd + 12_000) && !Starfall.night(seed, (night + 1) * tpd + 14_000),
                "Not before dusk, nor the next night");
        helper.assertTrue(Starfall.nextNight(seed, night + 1) == nights.get(1), "The admins' next night is the next one");
        Vec3 start = new Vec3(0, 200, 0), land = new Vec3(100, 0, 0);
        helper.assertTrue(MeteorGeometry.position(start, land, 0, false).distanceTo(start) < 1e-6 && MeteorGeometry.position(start, land, 1, false).distanceTo(land) < 1e-6,
                "Its path runs from where it starts to where it lands");
        double whole = start.distanceTo(land);
        helper.assertTrue(MeteorGeometry.position(start, land, MeteorGeometry.SPLIT, false).distanceTo(land) <= whole * MeteorGeometry.ENTRY + 1e-6,
                "Its long approach brings it near in the first part of its fall");
        helper.assertTrue(MeteorGeometry.position(start, land, 0.7F, false).distanceTo(land) > whole * MeteorGeometry.ENTRY * 0.3,
                "and it spends the rest coming down, in reach of the ground");
        Vec3 low = new Vec3(0, 40, 0);
        Vec3 mid = MeteorGeometry.position(low, land, 0.5F, false);
        helper.assertTrue(mid.y < low.y && mid.y > land.y && mid.distanceTo(low) < low.distanceTo(land) * 0.5,
                "A piece breaking off low falls straight down its path, faster as it nears: " + mid);
        helper.assertTrue(Math.abs(MeteorGeometry.left(1) - 1) < 1e-6 && Math.abs(MeteorGeometry.left(0) - MeteorGeometry.LEAST_BLAST) < 1e-6,
                "A blast shrinks with the rock it has lost");
        helper.assertTrue(MeteorGeometry.secondCap(100) >= MeteorGeometry.hitCap(100), "A second's cap is never under a blow's");
        helper.succeed();
    }

    /**
     * A piece of the End never slows on its way down (December 2026, the user: "make the end debris falling in 2.0 not slow
     * down before it hits the ground"): every tick of its fall takes it further than the last, and it strikes at its
     * fastest. On the falling stars' path it stopped short, some 27 blocks up, and drifted down from there.
     */
    @GameTest(template = "rewind_empty", batch = "meteor_end_fall", timeoutTicks = 100)
    public static void aPieceOfTheEndNeverSlowsOnItsWayDown(GameTestHelper helper) {
        int fall = com.jayptucker.heroesevolved.newworld.NewWorldGeometry.DEBRIS_FALL;
        Meteor m = Meteors.endChunk(helper.getLevel(), floor(helper, 0, 0), fall);
        try {
            double before = 0, whole = m.start().distanceTo(m.land());
            Vec3 at = m.sky();
            for (int tick = 1; tick <= fall; tick++) {
                m.elapsed = tick;
                Vec3 now = m.sky();
                double step = now.distanceTo(at);
                helper.assertTrue(step > before && now.y < at.y, "Tick " + tick + " of " + fall + ", " + Math.round(m.height())
                        + " blocks up: it came " + step + " blocks, after " + before + " the tick before");
                before = step;
                at = now;
            }
            helper.assertTrue(at.distanceTo(m.land()) < 1e-6, "It comes down where it was going to land");
            helper.assertTrue(before > whole / fall * 1.5, "and strikes far faster than it fell on average: " + before + " blocks in its last tick");
        } finally {
            cleanup(m);
        }
        helper.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "meteor.lands")
    public static void aFallingStarLandsHurtsAndLeavesMeteorite(GameTestHelper helper) {
        Vec3 land = floor(helper, 0, 0);
        Pig close = pig(helper, floor(helper, 1.5, 0)), far = pig(helper, floor(helper, -9, -9));
        Meteor m = Meteors.drop(helper.getLevel(), land, false, 40, 0.5, null);
        float health = close.getHealth();
        helper.runAfterDelay(30, () -> {
            try {
                helper.assertTrue(Meteors.get(m.id()) == m && m.left() > 0 && m.left() <= 12, "Still falling, nearly down: " + m.left());
                helper.assertTrue(m.sky().y > land.y && m.sky().distanceTo(land) < m.start().distanceTo(land), "Coming down out of the sky");
            } catch (RuntimeException e) { cleanup(m, close, far); throw e; }
        });
        helper.runAfterDelay(52, () -> {
            try {
                helper.assertTrue(Meteors.get(m.id()) == null, "It has landed");
                Impact impact = Impact.last();
                helper.assertTrue(impact != null && impact.done() && impact.crater() == Math.round(MeteorGeometry.CRATER),
                        "Its ring has run out and its crater is a falling star's: " + (impact == null ? null : impact.describe()));
                helper.assertTrue(!close.isAlive() || close.getHealth() < health, "Close by, it hurts: " + close.getHealth());
                helper.assertTrue(far.getHealth() >= far.getMaxHealth(), "Past its blast, nothing");
                helper.assertTrue(meteoriteNear(helper, land, 5), "It leaves Helixite meteorite in its crater: " + column(helper, land) + " " + survey(helper, land));
                Meteors.Sent boom = Meteors.lastBoom;
                helper.assertTrue(boom != null && boom.boom() == MeteorGeometry.Boom.LANDED && !boom.great() && boom.at().distanceTo(land) < 1e-3,
                        "Its landing booms where it struck: " + boom);
                helper.succeed();
            } finally { cleanup(null, close, far); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "meteor.gentle")
    public static void withoutMobGriefingItDropsItsShardsInstead(GameTestHelper helper) {
        var griefing = helper.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean was = griefing.get();
        griefing.set(false, helper.getLevel().getServer());
        Vec3 land = floor(helper, 0, 0);
        Meteor m = Meteors.drop(helper.getLevel(), land, false, 20, 1.2, null);
        helper.runAfterDelay(26, () -> {
            try {
                helper.assertTrue(!meteoriteNear(helper, land, 5), "No crater, no meteorite block");
                helper.assertTrue(helper.getLevel().getBlockState(BlockPos.containing(land).below()).isSolid(), "The ground is untouched: " + column(helper, land));
                helper.assertTrue(shardsNear(helper, land, 6) >= 3, "Its shards lie on the ground: " + shardsNear(helper, land, 6));
                helper.succeed();
            } finally { griefing.set(was, helper.getLevel().getServer()); cleanup(m); }
        });
    }

    /** A meteor low over its ring, with a body in the sky (a fall of {@code fall}, {@code fallen} of the way down). */
    private static Meteor low(GameTestHelper helper, Vec3 land, boolean great, int fall, float fallen) {
        Meteor m = Meteors.drop(helper.getLevel(), land, great, fall, 0.4, great ? BlockPos.containing(land) : null);
        Meteors.fallen(m, fallen);
        return m;
    }

    /** The test's own hold on the ground under {@code m}'s place in the sky. */
    private static String skyKey(Meteor m) { return "meteor-test:" + m.id(); }

    /**
     * Waits for {@code m}'s body; runs {@code then} once it is there. A body is only over ground whose creatures tick, and
     * past the plot's own chunks that is wherever the test's players happen to be: hold the sky's ground ticking first
     * (released by {@link #cleanup}), as a player standing there would.
     */
    private static void withBody(GameTestHelper helper, Meteor m, Entity[] cleanup, java.util.function.Consumer<MeteorEntity> then) {
        com.jayptucker.heroesevolved.village.VillageTickets.hold(helper.getLevel(), BlockPos.containing(m.sky()), skyKey(m),
                com.jayptucker.heroesevolved.village.VillageTickets.SPOT + 1);
        awaitBody(helper, m, cleanup, then, 0);
    }

    /**
     * How long to wait for a body, in ticks. A great meteor staged high is over ground far from the plot, and in the full
     * suite a freshly held chunk took more than 30 ticks before its creatures ticked (it passed alone), and once more
     * than 80 (December 6, 2026). The tests that wait for one have 160 ticks more than they need to spare.
     */
    private static final int AWAIT_BODY = 180;

    /**
     * Waits in a sequence, never by calling {@code runAfterDelay} from inside a delayed task: the runner is walking its
     * task map then, and enough additions rehash it under the walk and crash the test server.
     */
    private static void awaitBody(GameTestHelper helper, Meteor m, Entity[] cleanup, java.util.function.Consumer<MeteorEntity> then, int waited) {
        int[] left = {AWAIT_BODY - waited};
        boolean[] gaveUp = {false};
        helper.startSequence().thenWaitUntil(() -> {
            MeteorEntity body = m.body();
            if (body == null || !body.isAlive()) {
                if (--left[0] < 0 && !gaveUp[0]) { gaveUp[0] = true; cleanup(m, cleanup); }
                throw new net.minecraft.gametest.framework.GameTestAssertException("It has a body in the sky over loaded ground");
            }
        }).thenExecute(() -> {
            try {
                then.accept(m.body());
            } catch (RuntimeException | AssertionError e) { cleanup(m, cleanup); throw e; }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "meteor.body")
    public static void aMeteorIsABodyInTheSkyThatFollowsItsPath(GameTestHelper helper) {
        Meteor m = low(helper, floor(helper, 0, 0), false, 400, 0.9F);
        withBody(helper, m, new Entity[0], body -> {
            helper.assertTrue(body.getBoundingBox().getCenter().distanceTo(m.sky()) < 0.6,
                    "Its body is where it is drawn: " + body.getBoundingBox().getCenter() + " / " + m.sky());
            helper.assertTrue(body.getBbWidth() >= MeteorGeometry.rock(false) * 2 && body.meteor() == m && !body.great(),
                    "A little wider than the rock drawn, so a hit that looks like it struck, strikes");
            helper.assertTrue(body.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES),
                    "It takes powers as a boss does (never frozen solid, lifted or embedded)");
            helper.assertTrue(body.getName().getString().equals("Falling Star"), "Jade names it: " + body.getName().getString());
            Vec3 before = m.sky();
            helper.runAfterDelay(6, () -> {
                try {
                    helper.assertTrue(m.sky().distanceTo(before) > 0.05 && body.getBoundingBox().getCenter().distanceTo(m.sky()) < 0.6,
                            "It moves with its meteor");
                    cleanup(m);
                    helper.runAfterDelay(2, () -> {
                        helper.assertTrue(body.isRemoved(), "Gone with it");
                        helper.succeed();
                    });
                } catch (RuntimeException | AssertionError e) { cleanup(m); throw e; }
            });
        });
    }

    /**
     * What each blow takes off it (December 2026, the user: guns barely, arrows practically nothing): a gifted fighter's
     * power with a key out of reach two and a half times, an explosion fully, a sword or an ungifted fist a quarter, an
     * arrow a fiftieth, a mob's nothing.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "meteor.blows")
    public static void powersAndExplosionsBreakItArrowsBarelyScratch(GameTestHelper helper) {
        Meteor m = low(helper, floor(helper, 0, 0), false, 400, 0.9F);
        ServerPlayer pyro = player(helper, floor(helper, 3, 0).add(0, 1, 0), ModAbilities.PYROKINESIS_ID);
        ServerPlayer plain = player(helper, floor(helper, -3, 0).add(0, 1, 0), null);
        withBody(helper, m, new Entity[]{pyro, plain}, body -> {
            try {
                var sources = helper.getLevel().damageSources();
                net.minecraft.world.entity.projectile.Arrow arrow = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, helper.getLevel());
                arrow.setOwner(plain);
                helper.assertTrue(Math.abs(MeteorEntity.factor(sources.arrow(arrow, plain)) - MeteorGeometry.ARROW) < 1e-6, "An arrow: almost nothing");
                helper.assertTrue(MeteorEntity.factor(sources.explosion(null, null)) == 1, "An explosion: fully, whoever set it off");
                helper.assertTrue(Math.abs(MeteorEntity.factor(sources.playerAttack(plain)) - MeteorGeometry.PLAIN) < 1e-6, "An ungifted fist: a quarter");
                helper.assertTrue(MeteorEntity.factor(sources.playerAttack(pyro)) == com.jayptucker.heroesevolved.combat.BossLocks.STRONG_HITS,
                        "A firebender's blows reach it hard");
                helper.assertTrue(MeteorEntity.factor(sources.mobAttack(EntityType.ZOMBIE.create(helper.getLevel()))) == 0, "A mob's: nothing");
                float whole = m.health();
                body.hurt(sources.arrow(arrow, plain), 10);
                helper.assertTrue(Math.abs(m.health() - (whole - 10 * MeteorGeometry.ARROW)) < 1e-3, "Ten from an arrow is a fifth of a point: " + m.health());
                float before = m.health();
                body.hurt(sources.playerAttack(pyro), 2);
                helper.assertTrue(Math.abs(m.health() - (before - 5)) < 1e-3, "Two from a firebender's fist is five: " + m.health());
                helper.assertTrue(m.mass() < 1 && body.mass() < 1, "Its rock and its body show what came off it");
                helper.succeed();
            } finally { cleanup(m, pyro, plain); }
        });
    }

    /** No blow takes more than its share, nor any second more than its share, whoever strikes (the boss rules). */
    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "meteor.caps")
    public static void blowsAndSecondsAreCapped(GameTestHelper helper) {
        Meteor m = Meteors.drop(helper.getLevel(), floor(helper, 0, 0), true, 1600, 0.4, BlockPos.containing(floor(helper, 0, 0)));
        ServerPlayer pyro = player(helper, floor(helper, 3, 0).add(0, 1, 0), ModAbilities.PYROKINESIS_ID);
        try {
            float max = m.maxHealth(), hit = MeteorGeometry.hitCap(max), second = MeteorGeometry.secondCap(max);
            helper.assertTrue(max >= MeteorGeometry.GREAT_HEALTH * 0.7F, "A great one is raised for whoever is near: " + max);
            float took = Meteors.struck(m, 100_000, pyro, m.sky(), false);
            helper.assertTrue(Math.abs(took - hit) < 1e-3, "One blow takes at most its share: " + took + " of " + hit);
            took = Meteors.struck(m, 100_000, pyro, m.sky(), false);
            helper.assertTrue(Math.abs(took - Math.min(hit, second - hit)) < 1e-3, "The second blow that second takes what is left of its share: " + took);
            Meteors.struck(m, 100_000, pyro, m.sky(), false);
            helper.assertTrue(Meteors.struck(m, 100_000, pyro, m.sky(), false) == 0, "Then nothing more that second");
            helper.assertTrue(m.credit() == pyro, "Who struck it is remembered");
        } catch (RuntimeException | AssertionError e) { cleanup(m, pyro); throw e; }
        helper.runAfterDelay(22, () -> {
            try {
                helper.assertTrue(Meteors.struck(m, 100_000, pyro, m.sky(), false) > 0, "The next second it takes blows again");
                helper.succeed();
            } finally { cleanup(m, pyro); }
        });
    }

    /** An aimed power use takes a piece at once; a telepath's finds no mind in a rock (they get everyone out instead). */
    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "meteor.aimed")
    public static void anAimedPowerBreaksAPieceOff(GameTestHelper helper) {
        // High enough that its body is over the arena's barrier roof.
        Meteor m = low(helper, floor(helper, 0, 0), false, 400, 0.8F);
        ServerPlayer mover = player(helper, floor(helper, -6, 0).add(0, 1, 0), ModAbilities.TELEKINESIS_ID);
        ServerPlayer reader = player(helper, floor(helper, -6, 2).add(0, 1, 0), ModAbilities.TELEPATHY_ID);
        withBody(helper, m, new Entity[]{mover, reader}, body -> {
            try {
                // Level with it, over the arena's barrier roof, so nothing stands between their eyes and the rock.
                Vec3 middle = body.aimPoint();
                mover.setPos(middle.add(-8, -mover.getEyeHeight(), 0));
                reader.setPos(middle.add(-8, -reader.getEyeHeight(), 2));
                float whole = m.health();
                reader.lookAt(EntityAnchorArgument.Anchor.EYES, body.aimPoint());
                com.jayptucker.heroesevolved.combat.BossLocks.used(reader, ModAbilities.TELEPATHY_ID, "test", 20);
                helper.assertTrue(m.health() == whole, "A telepath's aim does nothing to it: " + m.health());
                mover.lookAt(EntityAnchorArgument.Anchor.EYES, body.aimPoint());
                com.jayptucker.heroesevolved.combat.BossLocks.used(mover, ModAbilities.TELEKINESIS_ID, "test", 20);
                float expect = Math.min(MeteorGeometry.aimed(m.maxHealth(), true), MeteorGeometry.hitCap(m.maxHealth()));
                Vec3 eye = mover.getEyePosition(), to = body.aimPoint().subtract(eye);
                var clip = helper.getLevel().clip(new net.minecraft.world.level.ClipContext(eye, body.aimPoint(),
                        net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
                        net.minecraft.world.phys.shapes.CollisionContext.empty()));
                helper.assertTrue(Math.abs(whole - m.health() - expect) < 1e-3, "A telekinetic's aim breaks a piece off: " + (whole - m.health()) + " of " + expect
                        + " (key " + com.jayptucker.heroesevolved.combat.BossLocks.key(mover, com.jayptucker.heroesevolved.combat.BossLocks.Lock.OUT_OF_REACH)
                        + ", angle " + Math.toDegrees(Math.acos(to.normalize().dot(mover.getLookAngle()))) + ", " + to.length() + " off, clip "
                        + clip.getType() + " at " + clip.getLocation() + " / " + clip.getBlockPos() + " " + helper.getLevel().getBlockState(clip.getBlockPos()) + ")");
                helper.succeed();
            } finally { cleanup(m, mover, reader); }
        });
    }

    /**
     * Stopped time round its body holds it where it is. Checked within one tick: Freeze ends a field whose owner is
     * not in the player list on the next server tick, and a game test's player is not.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "meteor.hold")
    public static void stoppedTimeHoldsItInTheSky(GameTestHelper helper) {
        Meteor m = low(helper, floor(helper, 0, 0), false, 400, 0.9F);
        ServerPlayer keeper = player(helper, floor(helper, 3, 3).add(0, 1, 0), ModAbilities.TIME_MANIPULATION_ID);
        withBody(helper, m, new Entity[]{keeper}, body -> {
            try {
                keeper.setPos(body.getBoundingBox().getCenter().add(2, 0, 0));
                com.jayptucker.heroesevolved.time.TimeStopService.start(keeper, 5);
                int before = m.elapsed();
                for (int i = 0; i < 5; i++) Meteors.tick(m);
                helper.assertTrue(m.held() && m.elapsed() == before, "Stopped time round it holds it: " + before + " then " + m.elapsed());
                com.jayptucker.heroesevolved.time.TimeStopService.stop(keeper);
                for (int i = 0; i < 5; i++) Meteors.tick(m);
                helper.assertTrue(!m.held() && m.elapsed() == before + 5, "Let go, it falls again: " + m.elapsed());
                helper.succeed();
            } finally { com.jayptucker.heroesevolved.time.TimeStopService.stop(keeper); cleanup(m, keeper); }
        });
    }

    /** A great one sheds a piece as it passes each quarter: a falling star of its own, coming down round its ring. */
    @GameTest(template = "rewind_empty", timeoutTicks = 30, batch = "meteor.shed")
    public static void aGreatOneShedsPiecesThatFallAsStars(GameTestHelper helper) {
        Vec3 land = floor(helper, 0, 0);
        Meteor m = Meteors.drop(helper.getLevel(), land, true, 1600, 0.4, BlockPos.containing(land));
        try {
            long before = Meteors.all().stream().filter(x -> onRing(x, land)).count();
            m.health = m.maxHealth * (MeteorGeometry.SHED[0] + 0.01F);
            Meteors.struck(m, m.maxHealth * 0.05F, null, m.sky(), false);
            long after = Meteors.all().stream().filter(x -> onRing(x, land)).count();
            helper.assertTrue(m.shed() == 1 && after == before + 1, "A quarter gone, one piece falls: " + m.shed() + ", " + before + " -> " + after);
            Meteor piece = Meteors.all().stream().filter(x -> onRing(x, land)).findFirst().orElseThrow();
            helper.assertTrue(piece.start().distanceTo(m.sky()) < 1e-3, "From where the great one is");
            helper.assertTrue(Meteors.get(m.id()) == m, "The great one falls on, smaller");
            Meteors.Sent boom = Meteors.lastBoom;
            helper.assertTrue(boom != null && boom.boom() == MeteorGeometry.Boom.SHED && boom.great() && boom.at().distanceTo(m.sky()) < 1e-3,
                    "The piece breaking off booms in the sky: " + boom);
            helper.succeed();
        } finally {
            for (Meteor x : Meteors.all()) if (onRing(x, land)) Meteors.cancel(x);
            cleanup(m);
        }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 30, batch = "meteor.shatter")
    public static void brokenLowAGreatOneFallsAsStars(GameTestHelper helper) {
        Vec3 land = floor(helper, 0, 0);
        Meteor m = Meteors.drop(helper.getLevel(), land, true, 1600, 4.0, BlockPos.containing(land));
        Meteors.fallen(m, 0.97F);
        try {
            helper.assertTrue(m.height() < MeteorGeometry.BURN_UP, "Low over its ring: " + m.height());
            long before = Meteors.all().stream().filter(x -> onRing(x, land)).count();
            Meteors.struck(m, m.health() + 1, null, m.sky(), true);
            helper.assertTrue(Meteors.get(m.id()) == null, "Broken, the great meteor is gone");
            long stars = Meteors.all().stream().filter(x -> onRing(x, land)).count() - before;
            helper.assertTrue(stars == MeteorGeometry.SHARDS, "It falls as " + MeteorGeometry.SHARDS + " falling stars round its ring: " + stars);
            helper.assertTrue(!EmergencyBand.live(m.call()), "Its own call ends");
            helper.succeed();
        } finally {
            for (Meteor x : Meteors.all()) if (onRing(x, land)) Meteors.cancel(x);
            cleanup(m);
        }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 30, batch = "meteor.burn")
    public static void brokenHighAGreatOneBurnsUp(GameTestHelper helper) {
        Vec3 land = floor(helper, 0, 0);
        Meteor m = Meteors.drop(helper.getLevel(), land, true, 1600, 2.0, BlockPos.containing(land));
        Meteors.fallen(m, 0.3F);
        try {
            helper.assertTrue(m.height() >= MeteorGeometry.BURN_UP, "High over its ring: " + m.height());
            long before = Meteors.all().stream().filter(x -> onRing(x, land)).count();
            Vec3 sky = m.sky();
            String said = Meteors.breakNearest(helper.getLevel(), sky);
            helper.assertTrue(said != null && said.contains("burned up"), "The admin's break says what happened: " + said);
            helper.assertTrue(Meteors.get(m.id()) == null && Meteors.all().stream().filter(x -> onRing(x, land)).count() == before,
                    "Gone, and nothing falls");
            Meteors.Sent boom = Meteors.lastBoom;
            helper.assertTrue(boom != null && boom.boom() == MeteorGeometry.Boom.BURST && boom.great() && boom.at().distanceTo(sky) < 1e-3,
                    "It bursts with a boom high in the sky: " + boom);
            helper.succeed();
        } finally {
            for (Meteor x : Meteors.all()) if (onRing(x, land)) Meteors.cancel(x);
            cleanup(m);
        }
    }

    /**
     * A strike is heard far away and felt harder nearer (December 2026, the user: heard from far away, the ground shaking
     * like the grocery store's wave, more the closer you are): the numbers both sides read, and who each boom reaches.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "meteor.heard")
    public static void aStrikeIsHeardFarAwayAndFeltHarderNearer(GameTestHelper helper) {
        var landed = MeteorGeometry.Boom.LANDED;
        // Late by the distance: sound at 343 m/s, the jolt through the ground well before it.
        helper.assertTrue(MeteorGeometry.heardAfter(0) == 0 && MeteorGeometry.heardAfter(1000) >= 55 && MeteorGeometry.heardAfter(1000) <= 60,
                "A kilometre off, it is heard about three seconds late: " + MeteorGeometry.heardAfter(1000));
        helper.assertTrue(MeteorGeometry.feltAfter(1000) * 5 < MeteorGeometry.heardAfter(1000), "and felt before it is heard");
        // Loudest close by; a great one heard much further than a falling star; smaller for the rock it lost.
        float at0 = MeteorGeometry.loud(true, landed, 1, 0), at300 = MeteorGeometry.loud(true, landed, 1, 300),
                at1000 = MeteorGeometry.loud(true, landed, 1, 1000);
        helper.assertTrue(at0 > at300 && at300 > at1000 && at1000 > 0.02F, "A great one's boom fades with distance but carries: " + at0 + " " + at300 + " " + at1000);
        helper.assertTrue(MeteorGeometry.loud(true, landed, 1, MeteorGeometry.GREAT_HEARD + 1) == 0
                && MeteorGeometry.loud(false, landed, 1, MeteorGeometry.HEARD + 1) == 0, "Nothing past earshot");
        helper.assertTrue(MeteorGeometry.loud(false, landed, 1, 300) < at300 && MeteorGeometry.loud(false, landed, 1, 300) > 0,
                "A falling star is heard too, softer");
        helper.assertTrue(MeteorGeometry.loud(true, landed, MeteorGeometry.left(0), 300) < at300, "What was broken off it makes it softer");
        // Shaken hardest at the middle, nothing past where it is felt, for longer close by.
        helper.assertTrue(Math.abs(MeteorGeometry.jolt(true, 1, 0) - MeteorGeometry.GREAT_JOLT) < 1e-4
                && MeteorGeometry.jolt(true, 1, 0) > MeteorGeometry.jolt(true, 1, 100) && MeteorGeometry.jolt(true, 1, 100) > MeteorGeometry.jolt(true, 1, 400)
                && MeteorGeometry.jolt(true, 1, 400) > 0 && MeteorGeometry.jolt(true, 1, MeteorGeometry.GREAT_FELT + 1) == 0,
                "A great one's jolt is hardest at its middle and felt hundreds of blocks off");
        helper.assertTrue(MeteorGeometry.jolt(false, 1, 40) < MeteorGeometry.jolt(true, 1, 40) && MeteorGeometry.jolt(false, 1, MeteorGeometry.FELT + 1) == 0,
                "A falling star's is smaller and nearer");
        helper.assertTrue(MeteorGeometry.joltTicks(true, 0) == MeteorGeometry.GREAT_JOLT_TICKS
                && MeteorGeometry.joltTicks(true, MeteorGeometry.GREAT_FELT) == MeteorGeometry.JOLT_LEAST_TICKS, "and lasts longest at the middle");
        helper.assertTrue(MeteorGeometry.rattle(true, MeteorGeometry.Boom.BURST, 1, 50) > 0
                && MeteorGeometry.rattle(true, MeteorGeometry.Boom.BURST, 1, 50) < MeteorGeometry.jolt(true, 1, 50), "A burst's air blast rattles, less than a landing");
        // Before it lands the ground rumbles, building as it comes, harder nearer, only round where it will land.
        int span = MeteorGeometry.GREAT_RUMBLE_TICKS;
        helper.assertTrue(MeteorGeometry.rumble(true, 1, span, 0) == 0 && MeteorGeometry.rumbleLoud(true, 1, span, 0) == 0, "No rumble before its time");
        helper.assertTrue(MeteorGeometry.rumble(true, 1, span / 2, 0) < MeteorGeometry.rumble(true, 1, 10, 0), "It builds as it comes");
        helper.assertTrue(MeteorGeometry.rumble(true, 1, 10, 50) > MeteorGeometry.rumble(true, 1, 10, 200)
                && MeteorGeometry.rumble(true, 1, 10, MeteorGeometry.GREAT_RUMBLE + 1) == 0, "harder nearer, nothing past its reach");
        helper.assertTrue(MeteorGeometry.rumble(true, 1, 10, 0) < MeteorGeometry.jolt(true, 1, 0) / 3, "and well short of the landing itself");
        helper.assertTrue(MeteorGeometry.rumble(false, 1, 5, 0) > 0 && MeteorGeometry.rumble(false, 1, 5, 0) < MeteorGeometry.rumble(true, 1, 5, 0),
                "A falling star rumbles too, less");
        helper.assertTrue(MeteorGeometry.rumbleLoud(true, 1, 10, 50) > MeteorGeometry.rumbleLoud(true, 1, 300, 50), "and is heard building");
        // Who each boom reaches: sent at once to everyone in earshot.
        Vec3 land = floor(helper, 0, 0);
        ServerPlayer close = player(helper, land.add(4, 0, 0), null), mid = player(helper, land.add(6, 0, 0), null),
                far = player(helper, land.add(8, 0, 0), null), farther = player(helper, land.add(10, 0, 0), null);
        try {
            // Moved after joining, so the level never loads chunks round them.
            mid.setPos(land.add(300, 0, 0));
            far.setPos(land.add(0, 0, 1000));
            farther.setPos(land.add(-1500, 0, 0));
            var heard = Meteors.boom(helper.getLevel(), land, true, landed, 1);
            helper.assertTrue(heard.contains(close) && heard.contains(mid) && heard.contains(far) && !heard.contains(farther),
                    "A great one's landing reaches a kilometre off, not a kilometre and a half: " + heard.size());
            heard = Meteors.boom(helper.getLevel(), land, false, landed, 1);
            helper.assertTrue(heard.contains(close) && heard.contains(mid) && !heard.contains(far),
                    "A falling star's reaches 300 blocks off, not a kilometre: " + heard.size());
            helper.succeed();
        } finally { cleanup(null, close, mid, far, farther); }
    }

    /** A falling star from this great meteor's ring. Across the ground only: a star lands on whatever is tallest there. */
    private static boolean onRing(Meteor star, Vec3 land) {
        return !star.great() && Math.hypot(star.land().x - land.x, star.land().z - land.z) <= MeteorGeometry.SHARD_SPREAD + 1;
    }

    /** Players near a great meteor are told what their own power can do about it (Trello, November 2026: nobody knew). */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "meteor.teach")
    public static void aGreatMeteorTellsEachPlayerWhatTheyCanDo(GameTestHelper helper) {
        ServerPlayer mover = player(helper, floor(helper, -4, 0).add(0, 1, 0), ModAbilities.TELEKINESIS_ID);
        ServerPlayer pyro = player(helper, floor(helper, 4, 0).add(0, 1, 0), ModAbilities.PYROKINESIS_ID);
        ServerPlayer reader = player(helper, floor(helper, 0, 4).add(0, 1, 0), ModAbilities.TELEPATHY_ID);
        ServerPlayer clock = player(helper, floor(helper, 0, -4).add(0, 1, 0), ModAbilities.TIME_MANIPULATION_ID);
        Meteor m = Meteors.great(helper.getLevel(), BlockPos.containing(floor(helper, 0, 0)), 1200);
        try {
            var gripping = Meteors.teach(m, mover);
            helper.assertTrue(gripping.size() == 4 && gripping.get(0).contains("Grip it") && gripping.get(1).contains("shield covers")
                    && gripping.get(2).contains("Arrows and bullets barely scratch it") && gripping.get(3).contains("carry"),
                    "A telekinetic is told to grip and steer it, that their shield covers the village, what breaks it, and how anyone helps: " + gripping);
            helper.assertTrue(Meteors.teach(m, mover).isEmpty(), "Only once");
            var heat = Meteors.teach(m, pyro);
            helper.assertTrue(heat.get(0).contains("hits it hard") && heat.get(1).contains("white-hot"),
                    "A firebender is told their blows reach it hard and leave it white-hot: " + heat);
            helper.assertTrue(Meteors.how(clock).contains("Stop time round it"), "A time-stopper is told they can hold it");
            var nothing = Meteors.teach(m, reader);
            helper.assertTrue(nothing.size() == 2 && nothing.get(1).contains("can't break it") && nothing.get(1).contains("carry"),
                    "A telepath is told how to save the village instead: " + nothing);
            helper.succeed();
        } finally { cleanup(m, mover, pyro, reader, clock); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "meteor.great")
    public static void aGreatMeteorCallsForHelpAndItsVillageRuns(GameTestHelper helper) {
        // They are sent 44 blocks out, past the arena's own chunks. With the way there not loaded yet the brain finds no
        // path and drops the target before this test can see it (1 run in 16, and one full run on GitHub).
        BlockPos middle = BlockPos.containing(floor(helper, 0, 0));
        java.util.List<BlockPos> way = new java.util.ArrayList<>();
        for (int cx = -3; cx <= 3; cx++) for (int cz = -3; cz <= 3; cz++) way.add(middle.offset(cx * 16, 0, cz * 16));
        com.jayptucker.heroesevolved.harness.LoadedGround.hold(helper, way.toArray(BlockPos[]::new));
        Villager v = EntityType.VILLAGER.create(helper.getLevel());
        v.moveTo(floor(helper, 2, 1));
        helper.getLevel().addFreshEntity(v);
        Meteor m = Meteors.great(helper.getLevel(), middle, 1200);
        // The run is a walk target set every five ticks, which the brain drops when it can't path: look over a window.
        boolean[] ran = new boolean[1];
        for (int t = 1; t <= 24; t++)
            helper.runAfterDelay(t, () -> v.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET)
                    .ifPresent(w -> { if (w.getSpeedModifier() >= 0.9F) ran[0] = true; }));
        helper.runAfterDelay(26, () -> {
            try {
                helper.assertTrue(m.great() && EmergencyBand.live(m.call()) && m.call().trouble() == EmergencyBand.Trouble.METEOR,
                        "It calls for help, with a meteor's flare");
                helper.assertTrue(m.inVillage(v), "Its village is everyone round where it lands");
                helper.assertTrue(v.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "Inside its ring, they glow");
                helper.assertTrue(ran[0], "And run");
                helper.assertTrue(m.fall() == 1200 && MeteorGeometry.blast(true) == MeteorGeometry.GREAT_BLAST, "Its blast is a great one's");
                helper.succeed();
            } finally { cleanup(m, v); }
        });
    }

    // ------------------------------------------------------------------
    // The landing (step 3: bigger, paced on one clock)
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "meteor.clock")
    public static void aLandingRunsOnOneClockBiggerForAGreatOne(GameTestHelper helper) {
        for (boolean great : new boolean[] {false, true}) {
            String which = great ? "A great meteor's" : "A falling star's";
            float shock = MeteorGeometry.shock(great), blast = MeteorGeometry.blast(great), crater = MeteorGeometry.crater(great);
            int ticks = MeteorGeometry.shockTicks(great);
            helper.assertTrue(shock > blast && blast > crater, which + " ring runs past its blast, which is wider than its crater");
            helper.assertTrue(MeteorGeometry.front(great, 1, 0) == 0 && Math.abs(MeteorGeometry.front(great, 1, ticks) - shock) < 1e-4
                    && MeteorGeometry.front(great, 1, ticks + 20) == MeteorGeometry.front(great, 1, ticks), which + " ring runs out to its edge and stops");
            float before = 0;
            for (int t = 1; t <= ticks; t++) {
                float f = MeteorGeometry.front(great, 1, t);
                helper.assertTrue(f > before, which + " ring only runs out");
                before = f;
            }
            // Its radius grows as the root of the time, so it covers the same ground every tick: the work is even.
            double first = Math.pow(MeteorGeometry.front(great, 1, 1), 2),
                    last = Math.pow(MeteorGeometry.front(great, 1, ticks), 2) - Math.pow(MeteorGeometry.front(great, 1, ticks - 1), 2);
            helper.assertTrue(Math.abs(first - last) / first < 0.05, which + " ring covers as much ground each tick: " + first + " vs " + last);
            helper.assertTrue(MeteorGeometry.front(great, MeteorGeometry.LEAST_BLAST, ticks) < shock, which + " ring shrinks with the rock it lost");
            float mid = MeteorGeometry.glass(great, 1, (blast + shock) / 2);
            helper.assertTrue(MeteorGeometry.glass(great, 1, blast) == 1 && MeteorGeometry.glass(great, 1, shock + 0.5) == 0
                    && mid < MeteorGeometry.FIRST_GLASS && mid > MeteorGeometry.LAST_GLASS, which + " windows: all in the blast, fewer further, none past the ring");
            double shove = MeteorGeometry.shove(great, 1, (blast + shock) / 2);
            helper.assertTrue(MeteorGeometry.shove(great, 1, shock + 1) == 0 && shove > 0 && shove < 1, which + " ring shoves less the further out");
            helper.assertTrue(MeteorGeometry.greatBlast(blast) == great && MeteorGeometry.greatBlast(blast * MeteorGeometry.LEAST_BLAST) == great,
                    which + " drawing can tell what it is from its blast, however much rock it lost");
            helper.assertTrue(MeteorGeometry.digTicks(great) < ticks && MeteorGeometry.TREES * shock > crater + Impact.GONE,
                    which + " crater is dug before the ring stops, and trees fall past it");
            helper.assertTrue(com.jayptucker.heroesevolved.styles.Piece.METEOR_IMPACT.ticks >= MeteorGeometry.dustTicks(great),
                    which + " landing is drawn as long as its dust hangs");
        }
        helper.assertTrue(MeteorGeometry.GREAT_SHOCK >= MeteorGeometry.SHOCK * 3 && MeteorGeometry.GREAT_CRATER >= MeteorGeometry.CRATER * 3,
                "A great meteor's landing is far bigger");
        helper.succeed();
    }

    /** A small oak at {@code x, z} of the large arena: soil under it, {@code height} logs, leaves that grew round its top. */
    private static void tree(GameTestHelper helper, int x, int z, int height) {
        helper.setBlock(new BlockPos(x, 3, z), Blocks.DIRT.defaultBlockState());
        for (int y = 4; y < 4 + height; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.OAK_LOG.defaultBlockState());
        BlockState grown = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
        int top = 4 + height - 1;
        for (int dy = -1; dy <= 1; dy++)
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++) {
                    if (dy == 1 && (Math.abs(dx) == 2 || Math.abs(dz) == 2)) continue;
                    BlockPos p = new BlockPos(x + dx, top + dy, z + dz);
                    if (helper.getBlockState(p).isAir()) helper.setBlock(p, grown);
                }
    }

    private static boolean is(GameTestHelper helper, int x, int y, int z, net.minecraft.world.level.block.Block block) {
        return helper.getBlockState(new BlockPos(x, y, z)).is(block);
    }

    private static int grownLeaves(GameTestHelper helper, BlockPos from, BlockPos to) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(from, to)) {
            BlockState s = helper.getBlockState(p);
            if (s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT)) n++;
        }
        return n;
    }

    @GameTest(template = "cryo_rework_arena", timeoutTicks = 140, batch = "meteor.impact")
    public static void itsRingBreaksWindowsFellsTreesAndThrowsRubble(GameTestHelper helper) {
        // Ground three deep (the arena is one layer of stone), the landing in its middle at (16, 4, 40).
        for (int x = 0; x < 32; x++) for (int z = 14; z < 66; z++) for (int y = 1; y <= 3; y++)
            helper.setBlock(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState());
        tree(helper, 16, 35, 5);   // 5 off: by the crater, it goes whole
        tree(helper, 16, 48, 5);   // 8 off: past the blast, felled with its crown
        // A bough of its leaves reaching out past where its own crown search looks (from six steps off its wood).
        for (int x = 18; x <= 23; x++) helper.setBlock(new BlockPos(x, 9, 48), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
        tree(helper, 3, 40, 5);    // 13 off: past where trees fall, it stands
        // A post of logs on soil, topped with leaves a player put down: never a tree.
        helper.setBlock(new BlockPos(25, 3, 40), Blocks.DIRT.defaultBlockState());
        for (int y = 4; y <= 7; y++) helper.setBlock(new BlockPos(25, y, 40), Blocks.OAK_LOG.defaultBlockState());
        helper.setBlock(new BlockPos(25, 8, 40), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        // Windows: 6 off (inside the blast, they always break) and 17 off (past the ring, never).
        for (int y = 4; y <= 5; y++) {
            helper.setBlock(new BlockPos(22, y, 40), Blocks.GLASS.defaultBlockState());
            helper.setBlock(new BlockPos(16, y, 57), Blocks.GLASS_PANE.defaultBlockState());
        }
        ServerPlayer watcher = player(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(16, 4, 28))), null);
        Vec3 land = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(16, 4, 40)));
        Meteor m = Meteors.drop(helper.getLevel(), land, false, 20, 0.5, null);
        int[] airborne = {0};
        helper.runAfterDelay(24, () -> airborne[0] = helper.getLevel().getEntitiesOfClass(FallingBlockEntity.class, new AABB(land, land).inflate(24)).size());
        helper.runAfterDelay(34, () -> {
            try {
                Vec3 v = watcher.getDeltaMovement();
                helper.assertTrue(v.z < -0.1 && v.y > 0, "Past the blast the ring shoves, away from the strike: " + v);
                helper.assertTrue(watcher.getHealth() >= watcher.getMaxHealth(), "and does not hurt");
            } catch (RuntimeException e) { cleanup(m, watcher); throw e; }
        });
        helper.runAfterDelay(110, () -> {
            try {
                Impact impact = Impact.last();
                helper.assertTrue(impact != null && impact.done(), "The landing is over: " + (impact == null ? null : impact.describe()));
                com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("Falling star landing: " + impact.describe() + ", slowest tick " + String.format("%.2f", impact.slowest()) + " ms");
                helper.assertTrue(impact.thrown() == MeteorGeometry.EJECTA && airborne[0] > 0, "Rubble is thrown out as falling blocks: " + airborne[0] + " in the air");
                helper.assertTrue(helper.getLevel().getEntitiesOfClass(FallingBlockEntity.class, new AABB(land, land).inflate(24)).isEmpty()
                        && helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(land, land).inflate(24)).isEmpty(),
                        "and it has all come down, dropping nothing");
                helper.assertTrue(!is(helper, 22, 4, 40, Blocks.GLASS) && !is(helper, 22, 5, 40, Blocks.GLASS), "Windows in the blast break");
                helper.assertTrue(is(helper, 16, 4, 57, Blocks.GLASS_PANE) && is(helper, 16, 5, 57, Blocks.GLASS_PANE), "Windows past the ring don't");
                helper.assertTrue(impact.windows() >= 2, "It counts the windows it broke: " + impact.windows());
                // By the crater: gone, root and crown.
                for (int y = 4; y <= 8; y++) helper.assertTrue(!is(helper, 16, y, 35, Blocks.OAK_LOG), "The tree by the crater is gone, stump and all");
                helper.assertTrue(grownLeaves(helper, new BlockPos(14, 6, 33), new BlockPos(18, 10, 37)) == 0, "and so is its crown");
                // Past the blast: felled away from the strike, its stump left.
                helper.assertTrue(is(helper, 16, 4, 48, Blocks.OAK_LOG), "A felled tree leaves its stump");
                for (int y = 5; y <= 8; y++) helper.assertTrue(!is(helper, 16, y, 48, Blocks.OAK_LOG), "and its trunk no longer stands");
                int lying = 0;
                for (int z = 49; z <= 53; z++) {
                    BlockState s = helper.getBlockState(new BlockPos(16, 4, z));
                    if (s.is(Blocks.OAK_LOG) && s.getValue(RotatedPillarBlock.AXIS) == net.minecraft.core.Direction.Axis.Z) lying++;
                }
                helper.assertTrue(lying >= 3, "Its trunk lies on the ground pointing away from the strike: " + lying);
                helper.assertTrue(grownLeaves(helper, new BlockPos(14, 4, 50), new BlockPos(18, 6, 55)) >= 3, "with its crown at the far end");
                helper.assertTrue(grownLeaves(helper, new BlockPos(14, 7, 46), new BlockPos(18, 10, 50)) == 0, "and none of it left in the air");
                helper.assertTrue(grownLeaves(helper, new BlockPos(19, 9, 48), new BlockPos(23, 9, 48)) == 0,
                        "nor its bough past where its own search reaches: " + grownLeaves(helper, new BlockPos(19, 9, 48), new BlockPos(23, 9, 48)));
                // Past where trees fall, and a post with placed leaves: standing.
                for (int y = 4; y <= 8; y++) helper.assertTrue(is(helper, 3, y, 40, Blocks.OAK_LOG), "A tree past where trees fall stands");
                for (int y = 4; y <= 7; y++) helper.assertTrue(is(helper, 25, y, 40, Blocks.OAK_LOG), "A post with leaves a player put down is no tree");
                helper.assertTrue(is(helper, 25, 8, 40, Blocks.OAK_LEAVES), "and keeps its leaves");
                helper.assertTrue(impact.felled() == 2, "Two trees went: " + impact.felled());
                helper.assertTrue(meteoriteNear(helper, land, 6), "Its meteorite sits in its crater: " + column(helper, land));
                helper.succeed();
            } finally { cleanup(m, watcher); }
        });
    }

    // ------------------------------------------------------------------
    // Power answers (step 4, December 2026: hold it back, crack it, shock it, brace for it, shield the village, a Super)
    // ------------------------------------------------------------------

    /** A test player at tier 5 with a full bar, whose payloads (a pose, a Super's camera) go nowhere. */
    private static ServerPlayer hero(GameTestHelper helper, Vec3 at, ResourceLocation power) {
        ServerPlayer p = player(helper, at, power);
        try {
            var connection = p.connection.getConnection();
            Field channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        com.jayptucker.heroesevolved.progression.PlayerProgressionService.setLevel(p, 5);
        com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(p, com.jayptucker.heroesevolved.energy.PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    /** Puts {@code p} level with {@code at}, {@code off} from it, looking at it. */
    private static void face(ServerPlayer p, Vec3 at, Vec3 off) {
        p.setPos(at.add(off).subtract(0, p.getEyeHeight(), 0));
        p.lookAt(EntityAnchorArgument.Anchor.EYES, at);
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "meteor.answers")
    public static void theAnswersRunOnNumbersBothSidesRead(GameTestHelper helper) {
        helper.assertTrue(Math.abs(MeteorGeometry.gripPace(true, 1) - MeteorGeometry.GRIP_PACE) < 1e-6
                && MeteorGeometry.gripPace(true, 2) < MeteorGeometry.gripPace(true, 1) && MeteorGeometry.gripPace(true, 0) == 1,
                "Each hand on a great one slows it more");
        helper.assertTrue(MeteorGeometry.gripPace(false, 1) == 0, "One hand holds a falling star still");
        helper.assertTrue(MeteorGeometry.gripCost(true, 1) > MeteorGeometry.gripCost(true, 0.2F) && MeteorGeometry.gripCost(true, 1) <= 1,
                "A great one costs more to hold the more rock is left on it");
        helper.assertTrue(MeteorGeometry.steerMost(true) > MeteorGeometry.steer(true) * 20 && MeteorGeometry.fling(true) > MeteorGeometry.steer(true),
                "A held one is steered a little a tick, flung further, never past its reach");
        helper.assertTrue(MeteorGeometry.thermal(MeteorGeometry.GREAT_HEALTH) > MeteorGeometry.hitCap(MeteorGeometry.GREAT_HEALTH)
                && MeteorGeometry.thermal(MeteorGeometry.HEALTH) >= MeteorGeometry.HEALTH, "Thermal shock takes more than any blow, and breaks a falling star");
        helper.assertTrue(MeteorGeometry.CRACKED > 1 && MeteorGeometry.BRACED < 1 && MeteorGeometry.BRACED_CRATER < 1, "Ringing cracks deeper; bracing softens");
        // Every Super's timeline is in order, for any rock it can reach.
        for (int approach = 0; approach < 3; approach++)
            for (double d : new double[] {4, 16, 40, MeteorGeometry.STRIKE_REACH + MeteorGeometry.GREAT_ROCK}) {
                MeteorGeometry.Strike t = MeteorGeometry.strike(approach, d);
                helper.assertTrue(t.wind() <= t.arrive() && t.arrive() < t.strike() && t.strike() <= t.home() && t.home() < t.length(),
                        "A Super's timeline runs wind, arrive, strike, home, end: " + approach + " at " + d + " " + t);
                if (approach == 0) helper.assertTrue(d / (t.arrive() - t.wind()) <= 3.9, "A rising caster climbs at a speed the client follows: " + d + " " + t);
            }
        // Fourteen Offense Supers have a meteor version; the powers that get everyone out instead have none.
        java.util.Set<String> without = java.util.Set.of("superspeed", "telepathy", "vibe", "regeneration", "empathic_mimicry", "power_amplification",
                "power_absorption");
        int versions = 0;
        for (String path : java.util.List.of("superspeed", "pyrokinesis", "electrokinesis", "hydrokinesis", "cryokinesis", "flight",
                "sonic_resonance", "telepathy", "telekinesis", "time_manipulation", "regeneration", "invisibility", "empathic_mimicry",
                "matter_assembly", "vibe", "power_amplification", "shapeshifting", "phasing", "radiation", "power_absorption"))
            for (var node : com.jayptucker.heroesevolved.skills.SkillCatalog.styles(path)) {
                if (!"offense".equals(node.role())) continue;
                MeteorStrikes.Style style = MeteorStrikes.of(node.mechanic());
                if (without.contains(path)) helper.assertTrue(style == null, path + "'s Super has no meteor version: they get everyone out");
                else {
                    helper.assertTrue(style != null && style.power().equals(path) && com.jayptucker.heroesevolved.combat.Ultimates.handles(node.mechanic()),
                            path + "'s Offense Super " + node.mechanic() + " has a meteor version");
                    versions++;
                }
            }
        helper.assertTrue(versions == MeteorStrikes.all().size() && versions == 13, "Thirteen, and no version without its Super: " + versions);
        helper.succeed();
    }

    /**
     * Telekinesis holds it back and steers where it lands (December 2026, the user: "having to hold it back somehow or
     * move it to go a different direction"): the hold slows a great one, pays its drain, steers toward the aim no further
     * than its reach, flings, and lets go when the bar runs dry.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 240, batch = "meteor.grip")
    public static void aTelekineticHoldsItBackAndSteersWhereItLands(GameTestHelper helper) {
        Meteor m = low(helper, floor(helper, 0, 0), true, 1600, 0.8F);
        ServerPlayer mover = hero(helper, floor(helper, -6, 0).add(0, 1, 0), ModAbilities.TELEKINESIS_ID);
        ServerPlayer reader = hero(helper, floor(helper, -6, 3).add(0, 1, 0), ModAbilities.TELEPATHY_ID);
        Entity[] all = {mover, reader};
        withBody(helper, m, all, body -> {
            Vec3 middle = body.getBoundingBox().getCenter();
            // Level with it, looking flat along +x: the aim is far out that way.
            face(mover, middle, new Vec3(-14, 0, 0));
            face(reader, middle, new Vec3(-14, 0, 3));
            helper.assertTrue(MeteorGrips.target(reader) == null, "A telepath has no far hand to take it with");
            helper.assertTrue(MeteorGrips.target(mover) == m && MeteorGrips.take(mover), "A telekinetic's far hand closes on it");
            helper.assertTrue(MeteorGrips.holding(mover) && m.grips().contains(mover)
                    && com.jayptucker.heroesevolved.energy.StaminaDrain.active(mover, MeteorGrips.DRAIN), "and holds it, paying as it does");
            double stamina = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(mover);
            int elapsed = m.elapsed();
            Vec3 land = m.land();
            helper.runAfterDelay(20, () -> {
                try {
                    int came = m.elapsed() - elapsed;
                    helper.assertTrue(came >= 6 && came <= 10 && Math.abs(m.pace() - MeteorGeometry.GRIP_PACE) < 1e-6,
                            "Held, it falls at " + MeteorGeometry.GRIP_PACE + " of its pace: " + came + " ticks of fall in 20");
                    double moved = m.land().x - land.x;
                    helper.assertTrue(moved > 1.5 && moved < 2.5 && Math.abs(m.land().z - land.z) < 0.3,
                            "Its landing slides toward the aim, a tenth of a block a tick: " + m.land().subtract(land));
                    double paid = stamina - com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(mover);
                    helper.assertTrue(paid > 3, "The hold has paid its drain: " + paid);
                    // Grip again: flung on toward the aim, and let go.
                    Vec3 before = m.land();
                    helper.assertTrue(MeteorGrips.fling(mover) && !MeteorGrips.holding(mover) && m.grips().isEmpty()
                            && !com.jayptucker.heroesevolved.energy.StaminaDrain.active(mover, MeteorGrips.DRAIN), "Grip again flings it and lets go");
                    helper.assertTrue(Math.abs(m.land().x - before.x - MeteorGeometry.fling(true)) < 0.3, "Flung " + MeteorGeometry.fling(true) + " on: "
                            + m.land().subtract(before));
                    // No hand moves it further than its reach from where it was going.
                    MeteorGrips.steer(m, m.aimed().add(500, 0, 0), 1000);
                    helper.assertTrue(Math.abs(Math.hypot(m.land().x - m.aimed().x, m.land().z - m.aimed().z) - MeteorGeometry.steerMost(true)) < 0.05,
                            "never more than " + MeteorGeometry.steerMost(true) + " from where it was going");
                    // Out of stamina the hold over-exerts; when the body gives out, the hand slips.
                    face(mover, body.getBoundingBox().getCenter(), new Vec3(-14, 0, 0));
                    helper.assertTrue(MeteorGrips.take(mover), "Taken again");
                    com.jayptucker.heroesevolved.energy.PlayerEnergyService.drain(mover, com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(mover));
                } catch (RuntimeException | AssertionError e) { cleanup(m, all); throw e; }
                helper.runAfterDelay(3, () -> {
                    try {
                        helper.assertTrue(MeteorGrips.holding(mover) && com.jayptucker.heroesevolved.energy.OverexertionService.straining(mover), "With nothing left to pay, the hold over-exerts");
                        com.jayptucker.heroesevolved.energy.OverexertionService.collapse(mover);
                    } catch (RuntimeException | AssertionError e) { com.jayptucker.heroesevolved.energy.OverexertionService.forget(mover); cleanup(m, all); throw e; }
                });
                helper.runAfterDelay(6, () -> {
                    try {
                        helper.assertTrue(!MeteorGrips.holding(mover) && m.grips().isEmpty() && m.pace() == 1, "When the body gives out, the hand slips: it falls at its own pace");
                        helper.succeed();
                    } finally { com.jayptucker.heroesevolved.energy.OverexertionService.forget(mover); cleanup(m, all); }
                });
            });
        });
    }

    /** A falling star hangs still under one hand, and Shift + Grip lets it go. */
    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "meteor.grip_star")
    public static void oneHandHoldsAFallingStarStill(GameTestHelper helper) {
        Meteor m = low(helper, floor(helper, 0, 0), false, 400, 0.8F);
        ServerPlayer mover = hero(helper, floor(helper, -6, 0).add(0, 1, 0), ModAbilities.TELEKINESIS_ID);
        withBody(helper, m, new Entity[]{mover}, body -> {
            face(mover, body.getBoundingBox().getCenter(), new Vec3(-8, 0, 0));
            helper.assertTrue(MeteorGrips.take(mover), "Taken");
            int elapsed = m.elapsed();
            helper.runAfterDelay(10, () -> {
                try {
                    helper.assertTrue(m.elapsed() == elapsed && m.held(), "It hangs still in the hand: " + elapsed + " then " + m.elapsed());
                    helper.assertTrue(MeteorGrips.release(mover) && !MeteorGrips.holding(mover) && m.grips().isEmpty(), "Shift + Grip lets it go");
                    for (int i = 0; i < 3; i++) Meteors.tick(m);
                    helper.assertTrue(m.elapsed() > elapsed && !m.held(), "and it falls again");
                    helper.succeed();
                } finally { cleanup(m, mover); }
            });
        });
    }

    /**
     * From far outside its ring (Trello #251): a telekinetic 90 blocks off the rock still breaks a piece off it with an
     * aimed move and takes it in the far hand, and so does an empath channeling Telekinesis; 140 off is out of reach.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "meteor.grip_far")
    public static void aTelekineticReachesItFromFarOutsideItsRing(GameTestHelper helper) {
        Meteor m = low(helper, floor(helper, 0, 0), false, 400, 0.8F);
        ServerPlayer mover = hero(helper, floor(helper, -6, 0).add(0, 1, 0), ModAbilities.TELEKINESIS_ID);
        ServerPlayer empath = hero(helper, floor(helper, -6, 3).add(0, 1, 0), ModAbilities.MIMICRY_ID);
        Entity[] all = {mover, empath};
        withBody(helper, m, all, body -> {
            try {
                Vec3 middle = body.getBoundingBox().getCenter();
                // From up out of the way: 90 blocks along the ground goes through the barrier box round some other test's plot.
                Vec3 up = new Vec3(-1, 3, 0).normalize();
                face(mover, middle, up.scale(140));
                helper.assertTrue(MeteorGrips.target(mover) == null, "140 blocks off is out of the far hand's reach");
                face(mover, middle, up.scale(90));
                float whole = m.health();
                com.jayptucker.heroesevolved.combat.BossLocks.used(mover, ModAbilities.TELEKINESIS_ID, "test", 20);
                helper.assertTrue(m.health() < whole, "An aimed move 90 blocks off breaks a piece off: " + whole + " -> " + m.health());
                helper.assertTrue(MeteorGrips.target(mover) == m && MeteorGrips.take(mover), "and the far hand closes on it from 90 blocks off");
                helper.assertTrue(MeteorGrips.release(mover), "Let go");
                face(empath, middle, up.scale(90).add(0, 0, 3));
                helper.assertTrue(MeteorGrips.target(empath) == null, "An empath with nothing channeled has no far hand");
                com.jayptucker.heroesevolved.mimicry.MimicryService.remember(empath, ModAbilities.TELEKINESIS_ID, 5);
                helper.assertTrue(MeteorGrips.target(empath) == m && MeteorGrips.take(empath), "Channeling Telekinesis, an empath grips it too");
                helper.runAfterDelay(3, () -> {
                    try {
                        helper.assertTrue(MeteorGrips.holding(empath) && m.held(), "and holds it there");
                        MeteorGrips.release(empath);
                        helper.succeed();
                    } finally {
                        com.jayptucker.heroesevolved.mimicry.MimicryService.forget(empath);
                        cleanup(m, all);
                    }
                });
            } catch (RuntimeException | AssertionError e) {
                com.jayptucker.heroesevolved.mimicry.MimicryService.forget(empath);
                cleanup(m, all);
                throw e;
            }
        });
    }

    /** Sonic sets it ringing: while it rings every blow cracks deeper, and more comes off it at once. */
    @GameTest(template = "rewind_empty", timeoutTicks = 110, batch = "meteor.ring")
    public static void aSonicBlowSetsItRingingAndEveryBlowCracksDeeper(GameTestHelper helper) {
        Vec3 land = floor(helper, 0, 0);
        Meteor m = Meteors.drop(helper.getLevel(), land, true, 1600, 0.4, BlockPos.containing(land));
        ServerPlayer sonic = player(helper, floor(helper, 3, 0).add(0, 1, 0), ModAbilities.SONIC_RESONANCE_ID);
        ServerPlayer fist = player(helper, floor(helper, -3, 0).add(0, 1, 0), ModAbilities.ELECTROKINESIS_ID);
        try {
            float max = m.maxHealth(), hit = MeteorGeometry.hitCap(max), second = MeteorGeometry.secondCap(max);
            helper.assertTrue(!m.ringing(), "Still at first");
            Meteors.struck(m, 1, sonic, m.sky(), false, false);
            helper.assertTrue(!m.ringing(), "A sonic user's arrow or sword doesn't ring it");
            Meteors.struck(m, 1, sonic, m.sky(), false, true);
            helper.assertTrue(m.ringing(), "Their power does");
            float took = Meteors.struck(m, 100_000, fist, m.sky(), false, true);
            float expect = Math.min(hit * MeteorGeometry.CRACKED, second * MeteorGeometry.CRACKED - 2);
            helper.assertTrue(took > hit && Math.abs(took - expect) < 1e-2, "Ringing, a blow takes more than any blow could: " + took + " of " + expect + " (cap " + hit + ")");
        } catch (RuntimeException | AssertionError e) {
            for (Meteor x : Meteors.all()) if (onRing(x, land)) Meteors.cancel(x);
            cleanup(m, sonic, fist);
            throw e;
        }
        helper.runAfterDelay(MeteorGeometry.RING_TICKS + 2, () -> {
            try {
                helper.assertTrue(!m.ringing(), "It rings itself out");
                helper.succeed();
            } finally {
                for (Meteor x : Meteors.all()) if (onRing(x, land)) Meteors.cancel(x);
                cleanup(m, sonic, fist);
            }
        });
    }

    /** Cryo and Pyro together: cold on white-hot rock bursts a share off it past every cap, credited to both. */
    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "meteor.thermal")
    public static void coldOnWhiteHotRockShattersAShareOffIt(GameTestHelper helper) {
        Vec3 land = floor(helper, 0, 0);
        Meteor m = Meteors.drop(helper.getLevel(), land, true, 1600, 0.4, BlockPos.containing(land));
        ServerPlayer pyro = player(helper, floor(helper, 3, 0).add(0, 1, 0), ModAbilities.PYROKINESIS_ID);
        ServerPlayer cryo = player(helper, floor(helper, -3, 0).add(0, 1, 0), ModAbilities.CRYOKINESIS_ID);
        try {
            float max = m.maxHealth();
            Meteors.struck(m, 1, cryo, m.sky(), false, true);
            helper.assertTrue(Math.abs(m.health() - (max - 1)) < 1e-3 && !m.hot(), "Cold on cold rock is only a blow: " + (max - m.health()));
            Meteors.struck(m, 1, pyro, m.sky(), false, true);
            helper.assertTrue(m.hot(), "A firebender's power leaves it white-hot");
            float before = m.health(), heater = m.struckBy.getOrDefault(pyro, 0F);
            Meteors.struck(m, 1, cryo, m.sky(), false, true);
            float share = MeteorGeometry.thermal(max), lost = before - m.health();
            helper.assertTrue(Math.abs(lost - (1 + share)) < 1e-2 && share > MeteorGeometry.hitCap(max),
                    "Cold on it then bursts a share off it, past every cap: " + lost + " (share " + share + ")");
            helper.assertTrue(!m.hot(), "and cools it");
            helper.assertTrue(Math.abs(m.struckBy.getOrDefault(pyro, 0F) - heater - share * 0.5F) < 1e-2, "Who heated it shares the credit");
            helper.succeed();
        } finally {
            for (Meteor x : Meteors.all()) if (onRing(x, land)) Meteors.cancel(x);
            cleanup(m, pyro, cryo);
        }
    }

    /** Geokinesis braces the ground: used inside its ring just as it lands, the harm is halved and the crater shallower. */
    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "meteor.brace")
    public static void aGeokineticBracesTheGroundAsItLands(GameTestHelper helper) {
        Vec3 land = floor(helper, 0, 0);
        Pig close = pig(helper, floor(helper, 1.5, 0));
        ServerPlayer earth = player(helper, floor(helper, -3, 0), ModAbilities.PHASING_ID);
        Meteor m = Meteors.drop(helper.getLevel(), land, false, 40, 0.5, null);
        try {
            helper.assertTrue(Meteors.bracer(m) == null, "Standing in its ring is not bracing");
        } catch (RuntimeException | AssertionError e) { cleanup(m, close, earth); throw e; }
        helper.runAfterDelay(32, () -> {
            try {
                com.jayptucker.heroesevolved.combat.BossLocks.markUsed(earth);
                helper.assertTrue(Meteors.bracer(m) == earth, "Using their power inside its ring as it comes braces it");
            } catch (RuntimeException | AssertionError e) { cleanup(m, close, earth); throw e; }
        });
        helper.runAfterDelay(50, () -> {
            try {
                Impact impact = Impact.last();
                helper.assertTrue(impact != null && impact.braced && impact.crater() == Math.round(MeteorGeometry.CRATER * MeteorGeometry.BRACED_CRATER),
                        "Braced, its crater is shallower: " + (impact == null ? null : impact.describe()));
                double d = close.position().distanceTo(land);
                float k = (float) (1 - d / MeteorGeometry.BLAST);
                float expect = (Impact.LEAST + (Impact.MOST - Impact.LEAST) * k) * MeteorGeometry.BRACED, took = close.getMaxHealth() - close.getHealth();
                helper.assertTrue(close.isAlive() && took > expect - 0.5 && took < expect + 1.5,
                        "and it hurts half as much: " + took + " (braced " + expect + ", unbraced " + expect / MeteorGeometry.BRACED + ")");
                helper.succeed();
            } finally { cleanup(null, close, earth); }
        });
    }

    /** A shield-maker's shield covers the villagers near them from the blast; those out of its reach are not covered. */
    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "meteor.cover")
    public static void aShieldCoversTheVillagersNearIt(GameTestHelper helper) {
        Vec3 land = floor(helper, 0, 0);
        Villager near = com.jayptucker.heroesevolved.village.Villagers.actor(helper.getLevel()), far = com.jayptucker.heroesevolved.village.Villagers.actor(helper.getLevel());
        near.setNoAi(true); far.setNoAi(true);
        near.moveTo(floor(helper, -1.5, 0)); far.moveTo(floor(helper, 3, 0));
        helper.getLevel().addFreshEntity(near); helper.getLevel().addFreshEntity(far);
        ServerPlayer shield = player(helper, floor(helper, -4, 0), ModAbilities.INVISIBILITY_ID);
        com.jayptucker.heroesevolved.progression.PlayerProgressionService.setLevel(shield, com.jayptucker.heroesevolved.radiation.NuclearShields.MIN_TIER);
        Meteor m = Meteors.drop(helper.getLevel(), land, false, 30, 0.5, null);
        helper.runAfterDelay(38, () -> {
            try {
                helper.assertTrue(com.jayptucker.heroesevolved.radiation.NuclearShields.shielded(near) && near.isAlive(),
                        "A villager within " + MeteorGeometry.COVER + " of the shield-maker is covered");
                float unshielded = Impact.LEAST + (Impact.MOST - Impact.LEAST) * (float) (1 - near.position().distanceTo(land) / MeteorGeometry.BLAST);
                float took = near.getMaxHealth() - near.getHealth();
                helper.assertTrue(took < unshielded * 0.5F + 0.5F, "and takes half: " + took + " of " + unshielded);
                helper.assertTrue(!com.jayptucker.heroesevolved.radiation.NuclearShields.shielded(far) && far.getHealth() < far.getMaxHealth(),
                        "One out of its reach is not: " + far.getHealth());
                helper.assertTrue(com.jayptucker.heroesevolved.radiation.NuclearShields.shielded(shield), "The shield-maker's own shield went up");
                helper.succeed();
            } finally {
                com.jayptucker.heroesevolved.radiation.NuclearShields.forget(near);
                com.jayptucker.heroesevolved.radiation.NuclearShields.forget(far);
                com.jayptucker.heroesevolved.radiation.NuclearShields.forget(shield);
                cleanup(m, near, far, shield);
            }
        });
    }

    /**
     * An Offense Super plays its meteor version on a great meteor in sight (December 2026, the user: "a fire user having
     * to use their ultimate on it"): Rising Sun jets up over it and axe-kicks it. It hangs still while the Super plays, the
     * kick takes its share past every cap and leaves it white-hot, and the caster comes home.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 320, batch = "meteor.sunfall")
    public static void risingSunJetsUpAndAxeKicksAGreatMeteor(GameTestHelper helper) {
        Meteor m = low(helper, floor(helper, 0, 0), true, 1600, 0.8F);
        ServerPlayer pyro = hero(helper, floor(helper, -6, 0).add(0, 1, 0), ModAbilities.PYROKINESIS_ID);
        withBody(helper, m, new Entity[]{pyro}, body -> {
            Vec3 middle = body.getBoundingBox().getCenter();
            face(pyro, middle, new Vec3(-18, -2, 0));
            Vec3 home = pyro.position();
            var c = new com.jayptucker.heroesevolved.ability.AbilityUseContext(pyro, ModAbilities.PYROKINESIS_ID, 5, false);
            helper.assertTrue(MeteorStrikes.target(pyro, "sunfall") == m, "The meteor in sight is the Super's target");
            helper.assertTrue(com.jayptucker.heroesevolved.combat.Ultimates.canUse(c, "sunfall"), "With no foe near, a meteor in sight is enough");
            float before = m.health();
            helper.assertTrue(com.jayptucker.heroesevolved.combat.Ultimates.cast(c, "sunfall"), "Rising Sun starts");
            if (!(com.jayptucker.heroesevolved.combat.Ultimates.run(pyro) instanceof MeteorStrike s) || s.meteor() != m) {
                cleanup(m, pyro);
                throw new AssertionError("Its meteor version plays on it");
            }
            int elapsed = m.elapsed();
            float expect = m.maxHealth() * MeteorGeometry.STRIKE_SHARE * com.jayptucker.heroesevolved.combat.SuperMeter.boost(s.rank);
            helper.runAfterDelay(s.time.strike() - 3, () -> {
                try {
                    helper.assertTrue(m.elapsed() == elapsed && m.held(), "It hangs still while the Super plays");
                    helper.assertTrue(pyro.getY() > middle.y + s.rock, "The firebender is up over it: " + (pyro.getY() - middle.y));
                } catch (RuntimeException | AssertionError e) { com.jayptucker.heroesevolved.combat.Ultimates.stop(pyro); cleanup(m, pyro); throw e; }
            });
            helper.runAfterDelay(s.time.strike() + 2, () -> {
                try {
                    float took = before - m.health();
                    helper.assertTrue(Math.abs(took - expect) < 0.5F && took > MeteorGeometry.hitCap(m.maxHealth()),
                            "The kick takes its share, past every cap: " + took + " of " + expect);
                    helper.assertTrue(m.hot(), "and leaves it white-hot");
                } catch (RuntimeException | AssertionError e) { com.jayptucker.heroesevolved.combat.Ultimates.stop(pyro); cleanup(m, pyro); throw e; }
            });
            helper.runAfterDelay(s.ticks() + 4, () -> {
                try {
                    helper.assertTrue(!com.jayptucker.heroesevolved.combat.Ultimates.running(pyro), "It ends on time");
                    helper.assertTrue(m.strikes == 0 && !m.held() && m.elapsed() > elapsed, "Let go, it falls on");
                    helper.assertTrue(pyro.position().distanceTo(home) < 2, "The caster is home: " + pyro.position().distanceTo(home) + " off");
                    helper.succeed();
                } finally {
                    com.jayptucker.heroesevolved.combat.Ultimates.stop(pyro);
                    for (Meteor x : Meteors.all()) if (onRing(x, floor(helper, 0, 0))) Meteors.cancel(x);
                    cleanup(m, pyro);
                }
            });
        });
    }

    /** A thrown Super breaks a falling star outright: Glacier Fall's lance of ice. */
    @GameTest(template = "rewind_empty", timeoutTicks = 260, batch = "meteor.glacier")
    public static void glacierFallBreaksAFallingStar(GameTestHelper helper) {
        Meteor m = low(helper, floor(helper, 0, 0), false, 400, 0.8F);
        ServerPlayer cryo = hero(helper, floor(helper, -6, 0).add(0, 1, 0), ModAbilities.CRYOKINESIS_ID);
        withBody(helper, m, new Entity[]{cryo}, body -> {
            face(cryo, body.getBoundingBox().getCenter(), new Vec3(-12, -1, 0));
            var c = new com.jayptucker.heroesevolved.ability.AbilityUseContext(cryo, ModAbilities.CRYOKINESIS_ID, 5, false);
            helper.assertTrue(com.jayptucker.heroesevolved.combat.Ultimates.cast(c, "hailstorm"), "Glacier Fall starts");
            if (!(com.jayptucker.heroesevolved.combat.Ultimates.run(cryo) instanceof MeteorStrike s) || s.style().approach() != MeteorStrikes.Approach.LAUNCH) {
                cleanup(m, cryo);
                throw new AssertionError("Its meteor version is thrown at it");
            }
            helper.runAfterDelay(s.time.strike() - 2, () -> {
                try {
                    helper.assertTrue(Meteors.get(m.id()) == m && m.held(), "It hangs whole until the lance arrives");
                } catch (RuntimeException | AssertionError e) { com.jayptucker.heroesevolved.combat.Ultimates.stop(cryo); cleanup(m, cryo); throw e; }
            });
            helper.runAfterDelay(s.time.strike() + 2, () -> {
                try {
                    helper.assertTrue(Meteors.get(m.id()) == null, "The lance breaks it");
                } catch (RuntimeException | AssertionError e) { com.jayptucker.heroesevolved.combat.Ultimates.stop(cryo); cleanup(m, cryo); throw e; }
            });
            helper.runAfterDelay(s.ticks() + 4, () -> {
                try {
                    helper.assertTrue(!com.jayptucker.heroesevolved.combat.Ultimates.running(cryo), "and the Super plays out with nothing left to strike");
                    helper.succeed();
                } finally { com.jayptucker.heroesevolved.combat.Ultimates.stop(cryo); cleanup(m, cryo); }
            });
        });
    }

    // ------------------------------------------------------------------
    // Anywhere, by the night's shape, and what stopping one pays (step 5)
    // ------------------------------------------------------------------

    /**
     * A pool on the arena's floor round its middle: water {@code deep} deep, {@code half} out each way, walled in stone.
     * Its tests need {@code skyAccess}: without it the plot has a barrier ceiling, which the heightmaps count as the top.
     */
    private static void pool(GameTestHelper helper, int half, int deep) {
        BlockPos mid = helper.absolutePos(new BlockPos(5, 2, 5));
        for (int dx = -half - 1; dx <= half + 1; dx++)
            for (int dz = -half - 1; dz <= half + 1; dz++)
                for (int dy = 0; dy < deep; dy++) {
                    boolean wall = Math.abs(dx) > half || Math.abs(dz) > half;
                    helper.getLevel().setBlockAndUpdate(mid.offset(dx, dy, dz), (wall ? Blocks.STONE : Blocks.WATER).defaultBlockState());
                }
    }

    private static long mastery(ServerPlayer p) {
        return com.jayptucker.heroesevolved.progression.PlayerProgressionService.getData(p).mastery();
    }

    private static int itemsNear(GameTestHelper helper, Vec3 at, double r, net.minecraft.world.item.Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(r),
                i -> i.getItem().is(item)).stream().mapToInt(i -> i.getItem().getCount()).sum();
    }

    /**
     * A starfall night has a shape (December 2026, step 5): few at dusk, thickest at midnight, thinning toward dawn, about
     * as many over the night as an even shower. A great one comes down on a village, into the sea or in the open (the
     * user: "random landings"), and breaking one earns a boss's Mastery from a quarter of the rock up.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "meteor.curve")
    public static void theNightIsThickestAtMidnightAndAGreatOneFallsAnywhere(GameTestHelper helper) {
        helper.assertTrue(Math.abs(Starfall.progress(Starfall.DUSK)) < 1e-6 && Math.abs(Starfall.progress(18_000) - 0.5F) < 1e-6,
                "The night starts at dusk and is half over at midnight");
        float dusk = MeteorGeometry.intensity(0), midnight = MeteorGeometry.intensity(0.5F), dawn = MeteorGeometry.intensity(1);
        helper.assertTrue(dusk < 0.5F && dawn < 0.5F && midnight > 1.2F, "Few at dusk and dawn, most at midnight: " + dusk + " " + midnight + " " + dawn);
        float sum = 0;
        int n = 1000;
        for (int i = 0; i < n; i++) sum += MeteorGeometry.intensity((i + 0.5F) / n);
        helper.assertTrue(Math.abs(sum / n - 1) < 0.05F, "and about as many over the whole night as an even shower: " + sum / n);
        helper.assertTrue(Starfall.roll(0.1) == Starfall.Target.VILLAGE && Starfall.roll(0.6) == Starfall.Target.SEA
                && Starfall.roll(0.9) == Starfall.Target.WILD, "A great one comes down on a village, into the sea or in the open");
        helper.assertTrue(Math.abs(MeteorGeometry.VILLAGE_SHARE - 0.5) < 1e-9 && Math.abs(MeteorGeometry.SEA_SHARE - 0.2) < 1e-9,
                "half the time on a village, one time in five into the sea");
        float max = 400;
        helper.assertTrue(MeteorGeometry.mastery(0, max) == 0 && MeteorGeometry.mastery(1, max) >= 1, "Any share of the rock earns something");
        helper.assertTrue(MeteorGeometry.mastery(max * MeteorGeometry.FULL_SHARE, max) == MeteorGeometry.GREAT_MASTERY
                && MeteorGeometry.mastery(max, max) == MeteorGeometry.GREAT_MASTERY && MeteorGeometry.GREAT_MASTERY >= 120,
                "a quarter of it a boss's reward, and no more for the rest");
        helper.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "meteor.splash", skyAccess = true)
    public static void aFallingStarSplashesDownAndItsMeteoriteSinks(GameTestHelper helper) {
        pool(helper, 3, 3);
        Vec3 bed = floor(helper, 0, 0), land = Meteors.ground(helper.getLevel(), bed);
        helper.assertTrue(land.y > bed.y + 2.5 && Meteors.wet(helper.getLevel(), land), "It comes down on the water: " + land);
        Meteor m = Meteors.drop(helper.getLevel(), land, false, 20, 1.2, null);
        helper.runAfterDelay(36, () -> {
            try {
                Impact impact = Impact.last();
                helper.assertTrue(impact != null && impact.wet() && impact.done(), "It came down in water: " + (impact == null ? null : impact.describe()));
                helper.assertTrue(helper.getLevel().getFluidState(BlockPos.containing(bed).above()).is(net.minecraft.tags.FluidTags.WATER),
                        "The water takes the blow: no crater is dug: " + column(helper, land));
                helper.assertTrue(meteoriteNear(helper, bed, 2), "Its meteorite lies on the bottom: " + column(helper, bed));
                helper.assertTrue(helper.getLevel().getBlockState(BlockPos.containing(bed).offset(4, 2, 0)).is(Blocks.STONE)
                        && helper.getLevel().getBlockState(BlockPos.containing(bed).offset(4, 3, 0)).isAir(), "and no rubble is heaped on the shore");
                helper.succeed();
            } finally { cleanup(m); }
        });
    }

    /**
     * A frozen lake is still a lake (December 2026, the user: meteors on iced-over water "spread dirt all over the
     * surface, leaving random blocks on top of the water when the ice melts"): the ice breaks, the meteorite sinks, and
     * nothing is dug, thrown or heaped on the ice.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "meteor.ice", skyAccess = true)
    public static void aFallingStarBreaksThroughTheIceAndLeavesNothingOnIt(GameTestHelper helper) {
        pool(helper, 4, 3);
        var level = helper.getLevel();
        BlockPos mid = helper.absolutePos(new BlockPos(5, 2, 5));
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -4; dz <= 4; dz++) level.setBlockAndUpdate(mid.offset(dx, 2, dz), Blocks.ICE.defaultBlockState());
        Vec3 bed = floor(helper, 0, 0), land = Meteors.ground(level, bed);
        helper.assertTrue(level.getBlockState(BlockPos.containing(land).below()).is(Blocks.ICE) && Meteors.wet(level, land),
                "It comes down on ice over water, which counts as water: " + column(helper, land));
        helper.assertTrue(!Meteors.wet(level, BlockPos.containing(Meteors.ground(level, floor(helper, 6, 0)))), "and the stone shore is dry");
        Meteor m = Meteors.drop(level, land, false, 20, 1.2, null);
        helper.runAfterDelay(36, () -> {
            try {
                Impact impact = Impact.last();
                helper.assertTrue(impact != null && impact.wet() && impact.done(), "It came down in water: " + (impact == null ? null : impact.describe()));
                helper.assertTrue(level.getFluidState(mid.above(2)).is(net.minecraft.tags.FluidTags.WATER), "The ice where it struck is broken: " + column(helper, land));
                helper.assertTrue(meteoriteNear(helper, bed, 2), "Its meteorite lies on the bottom: " + column(helper, bed));
                for (int dx = -5; dx <= 5; dx++)
                    for (int dz = -5; dz <= 5; dz++)
                        for (int dy = 3; dy <= 4; dy++) {
                            BlockPos over = mid.offset(dx, dy, dz);
                            helper.assertTrue(level.getBlockState(over).isAir() || level.getBlockState(over).is(ModBlocks.HELIXITE_METEORITE.get()),
                                    "Nothing is left on the ice or the shore: " + level.getBlockState(over) + " at " + over);
                        }
                helper.succeed();
            } finally { cleanup(m); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "meteor.find", skyAccess = true)
    public static void theSeaIsDeepOpenWater(GameTestHelper helper) {
        pool(helper, 3, 3);
        var level = helper.getLevel();
        BlockPos mid = BlockPos.containing(Meteors.ground(level, floor(helper, 0, 0)));
        helper.assertTrue(Starfall.open(level, mid, 2), "Deep water with water all round is open sea: " + column(helper, Vec3.atBottomCenterOf(mid)));
        helper.assertTrue(!Starfall.open(level, mid, 5), "but not with the shore nearer than the width it needs");
        helper.assertTrue(!Starfall.open(level, BlockPos.containing(Meteors.ground(level, floor(helper, 3, 0))), 2), "nor beside it");
        level.setBlockAndUpdate(BlockPos.containing(floor(helper, 0, 0)), Blocks.STONE.defaultBlockState());
        helper.assertTrue(!Starfall.open(level, mid, 2), "nor in the shallows");
        helper.succeed();
    }

    /**
     * Where a great meteor may come down, apart from where the dice put it: in the open only on loaded dry ground, at sea
     * only on loaded open water, and always 64 to 160 blocks from the player it was rolled for.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "meteor.spots", skyAccess = true)
    public static void aGreatOneComesDownOnlyWhereItsRulesAllow(GameTestHelper helper) {
        pool(helper, 3, 3);
        var level = helper.getLevel();
        BlockPos sea = BlockPos.containing(floor(helper, 0, 0)), shore = BlockPos.containing(floor(helper, -5, 0));
        BlockPos seaTop = BlockPos.containing(Meteors.ground(level, floor(helper, 0, 0)));
        BlockPos shoreTop = BlockPos.containing(Meteors.ground(level, floor(helper, -5, 0)));
        helper.assertTrue(shoreTop.equals(Starfall.dry(level, shore)), "In the open it comes down on the ground: " + Starfall.dry(level, shore) + ", not " + shoreTop);
        helper.assertTrue(Starfall.dry(level, sea) == null, "and never on water");
        helper.assertTrue(seaTop.equals(Starfall.water(level, sea, 2)), "At sea it comes down on open water: " + Starfall.water(level, sea, 2) + ", not " + seaTop);
        helper.assertTrue(Starfall.water(level, shore, 2) == null, "and never on land");
        BlockPos unloaded = new BlockPos(29_000_000, 0, 29_000_000);
        helper.assertTrue(!level.hasChunkAt(unloaded) && Starfall.dry(level, unloaded) == null && Starfall.water(level, unloaded, 2) == null,
                "Nowhere that isn't loaded");
        var random = net.minecraft.util.RandomSource.create(208);
        Vec3 from = floor(helper, 0, 0);
        for (int i = 0; i < 200; i++) {
            BlockPos c = Starfall.pick(random, from, MeteorGeometry.WILD_NEAREST, MeteorGeometry.WILD_FURTHEST);
            double d = Math.hypot(c.getX() + 0.5 - from.x, c.getZ() + 0.5 - from.z);
            helper.assertTrue(d >= MeteorGeometry.WILD_NEAREST - 1 && d <= MeteorGeometry.WILD_FURTHEST + 1, "Its spot is 64 to 160 blocks off: " + d);
        }
        helper.succeed();
    }

    /** A great meteor with no village under it calls for help where it will land and says so (the user: no home protection). */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "meteor.open")
    public static void aGreatMeteorCanComeDownWhereNobodyLives(GameTestHelper helper) {
        ServerPlayer reader = player(helper, floor(helper, 0, 4).add(0, 1, 0), ModAbilities.TELEPATHY_ID);
        Meteor m = Meteors.greatAt(helper.getLevel(), floor(helper, 0, 0), 1200);
        try {
            helper.assertTrue(m.great() && m.bell() == null && EmergencyBand.live(m.call()) && m.call().trouble() == EmergencyBand.Trouble.METEOR,
                    "It calls for help with no village under it");
            var lines = Meteors.teach(m, reader);
            helper.assertTrue(lines.size() == 2 && lines.get(1).contains("Nobody lives under it") && lines.get(1).contains("Helixite"),
                    "Nobody is told to carry villagers out; they are told to stay clear, and what breaking it gives: " + lines);
        } catch (RuntimeException | AssertionError e) { cleanup(m, reader); throw e; }
        helper.runAfterDelay(24, () -> {
            try {
                helper.assertTrue(m.bar.getName().getString().contains("In the open"), "Its bar says where: " + m.bar.getName().getString());
                helper.succeed();
            } finally { cleanup(m, reader); }
        });
    }

    /**
     * Stopping a meteor pays better than letting it land (step 5): a falling star struck down rains its shards and teaches
     * its breaker; a great one's heart falls where it was coming down, and everyone who struck it earns Mastery by their
     * share, half of it if it lands anyway.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 30, batch = "meteor.reward")
    public static void stoppingOnePaysItsHeartAndMasteryToThoseWhoStruckIt(GameTestHelper helper) {
        ServerPlayer breaker = player(helper, floor(helper, -4, 0).add(0, 1, 0), ModAbilities.PYROKINESIS_ID);
        ServerPlayer chipper = player(helper, floor(helper, 4, 0).add(0, 1, 0), ModAbilities.CRYOKINESIS_ID);
        Vec3 land = floor(helper, 0, 0), starLand = floor(helper, 0, 7);
        Meteor m = Meteors.greatAt(helper.getLevel(), land, 1600);
        Meteor star = Meteors.drop(helper.getLevel(), starLand, false, 400, 0.4, null);
        try {
            // High over its ring, so it burns up and nothing else falls.
            Meteors.fallen(m, 0.3F);
            long a0 = mastery(breaker), b0 = mastery(chipper);
            m.struckBy.merge(chipper, m.maxHealth * 0.05F, Float::sum);
            Meteors.struck(m, m.health() + 1, breaker, m.sky(), true);
            helper.assertTrue(Meteors.get(m.id()) == null, "Broken");
            long a = mastery(breaker) - a0, b = mastery(chipper) - b0;
            helper.assertTrue(a == MeteorGeometry.GREAT_MASTERY, "Whoever broke most of it earns a boss's Mastery: " + a);
            helper.assertTrue(b == MeteorGeometry.mastery(m.maxHealth * 0.05F, m.maxHealth) && b > 0 && b < a, "a smaller share, less: " + b);
            helper.assertTrue(itemsNear(helper, land, 4, ModItems.HELIXITE_METEORITE.get()) == MeteorGeometry.HEART_METEORITE
                    && shardsNear(helper, land, 4) >= MeteorGeometry.HEART_SHARDS, "Its heart falls where it was coming down: "
                    + itemsNear(helper, land, 4, ModItems.HELIXITE_METEORITE.get()) + " meteorite, " + shardsNear(helper, land, 4) + " shards");
            long before = mastery(breaker);
            Meteors.reward(m, 0.5F);
            helper.assertTrue(mastery(breaker) - before == MeteorGeometry.GREAT_MASTERY / 2, "Had it landed, half: " + (mastery(breaker) - before));
            before = mastery(breaker);
            Meteors.fallen(star, 0.5F);
            Meteors.struck(star, star.health() + 1, breaker, star.sky(), true);
            helper.assertTrue(mastery(breaker) - before == MeteorGeometry.STAR_MASTERY, "A falling star struck down teaches its breaker a little: "
                    + (mastery(breaker) - before));
            helper.assertTrue(shardsNear(helper, starLand, 3) >= MeteorGeometry.STAR_SHARDS, "and rains its shards where it was going: "
                    + shardsNear(helper, starLand, 3));
            helper.succeed();
        } finally { cleanup(m); cleanup(star, breaker, chipper); }
    }
}
