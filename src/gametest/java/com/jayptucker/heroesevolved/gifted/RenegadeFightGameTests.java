package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A renegade's fight (December 2026, 1.2): phases, a ward that powers break, caps on burst, falloff from afar, a leash,
 * scaling by the fighters' powers, a rotation with patterns, telegraph floors, the drag that pulls a climber down, the
 * Nullifier silencing a gifted spellcaster, and what it drops.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RenegadeFightGameTests {
    private RenegadeFightGameTests() {}

    private static Mob renegade(GameTestHelper h, ResourceLocation power, Rarity rarity) {
        return renegade(h, EntityType.PILLAGER, power, rarity);
    }

    private static <T extends Mob> T renegade(GameTestHelper h, EntityType<T> type, ResourceLocation power, Rarity rarity) {
        T mob = h.spawn(type, new BlockPos(7, 2, 7));
        mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        mob.setNoAi(true);
        GiftedMobs.bestow(mob, power, rarity, true, Gift.Origin.RENEGADE, h.absolutePos(new BlockPos(7, 2, 7)), "Test Renegade");
        Renegades.disarm(mob);
        return mob;
    }

    private static ServerPlayer player(GameTestHelper h, Vec3 at, ResourceLocation power) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Fighter" + h.getLevel().random.nextInt(1000)));
        p.setPos(at);
        p.setGameMode(GameType.SURVIVAL);
        var data = com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty();
        if (power != null) data = data.assignDormant(power).unlock(power);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, data);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void cleanup(GameTestHelper h, List<Entity> made) {
        for (Entity e : made) {
            if (e instanceof ServerPlayer p) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            else if (e instanceof Mob m) { GiftedMobs.cleanse(m); m.discard(); }
            else if (e != null) e.discard();
        }
        for (ItemEntity item : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(40))) item.discard();
        // Raiders who answered a phase change walk on their own: they mustn't wander into the next test.
        for (Mob m : h.getLevel().getEntitiesOfClass(Mob.class, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(40),
                m -> m.getPersistentData().getBoolean(GiftedMobs.FOLLOWER))) m.discard();
    }

    private static void run(GameTestHelper h, List<Entity> made, Runnable check) {
        try { check.run(); } catch (RuntimeException | AssertionError e) { cleanup(h, made); throw e; }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "gifted.renegade.phases")
    public static void itRaisesAWardAtItsSecondPhaseThatOnlyPowersBreakWell(GameTestHelper h) {
        Mob mob = renegade(h, ModAbilities.PHASING_ID, Rarity.RARE);
        GiftedMob g = GiftedMobs.of(mob);
        ServerPlayer plain = player(h, mob.position().add(3, 0, 0), null), gifted = player(h, mob.position().add(-3, 0, 0), ModAbilities.PYROKINESIS_ID);
        List<Entity> made = new ArrayList<>(List.of(mob, plain, gifted));
        run(h, made, () -> {
            h.assertTrue(g.fight() != null && g.fight().phase() == 1, "A renegade fights as one, starting in phase 1");
            mob.setHealth(mob.getMaxHealth() * .6F);
        });
        h.runAfterDelay(2, () -> run(h, made, () -> {
            RenegadeFight f = g.fight();
            h.assertTrue(f.phase() == 2 && g.unbound() && f.warded(), "Below 65% it is unbound and raises a ward");
            float health = mob.getHealth(), ward = f.ward();
            mob.invulnerableTime = 0;
            mob.hurt(mob.damageSources().playerAttack(plain), 4);
            float plainTook = ward - f.ward();
            h.assertTrue(mob.getHealth() == health, "While the ward stands nothing reaches the body");
            ward = f.ward();
            mob.invulnerableTime = 0;
            mob.hurt(mob.damageSources().playerAttack(gifted), 4);
            float giftedTook = ward - f.ward();
            h.assertTrue(giftedTook > plainTook * 1.5F, "A gifted fighter's blow breaks more of it than a plain one: " + giftedTook + " vs " + plainTook);
            f.breakWard(gifted, null);
            h.assertTrue(!f.warded() && g.staggered(), "Broken, it reels open");
            h.succeed();
            cleanup(h, made);
        }));
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "gifted.renegade.nullifier")
    public static void aNullifierRoundTearsTheWardAwayAndGreysIt(GameTestHelper h) {
        Mob mob = renegade(h, ModAbilities.CRYOKINESIS_ID, Rarity.RARE);
        GiftedMob g = GiftedMobs.of(mob);
        List<Entity> made = new ArrayList<>(List.of(mob));
        g.fight().advance();
        run(h, made, () -> {
            h.assertTrue(g.fight().warded(), "Its ward is up");
            Dampening.strike(null, mob, mob.getBoundingBox().getCenter());
        });
        h.runAfterDelay(2, () -> run(h, made, () -> {
            h.assertTrue(!g.fight().warded(), "A Nullifier round tears the ward away");
            h.assertTrue((g.flags() & GiftedMob.DAMPENED) != 0, "and the client is told it is dampened (its sigil greys)");
            h.assertTrue(!g.ready(), "It can't start a move");
            h.succeed();
            cleanup(h, made);
        }));
    }

    /** A round lasts as long on a renegade as on a player, even when it is beaten past its phase line meanwhile. */
    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "gifted.renegade.nullifier")
    public static void aNullifierRoundOutlastsItsPhaseChange(GameTestHelper h) {
        Mob mob = renegade(h, ModAbilities.PHASING_ID, Rarity.RARE);
        GiftedMob g = GiftedMobs.of(mob);
        List<Entity> made = new ArrayList<>(List.of(mob));
        run(h, made, () -> {
            int ticks = Dampening.strike(null, mob, mob.getBoundingBox().getCenter());
            h.assertTrue(ticks == com.jayptucker.heroesevolved.dampener.DampenerGeometry.ROUND_TICKS, "A round holds a renegade exactly as long as a player");
            mob.setHealth(mob.getMaxHealth() * .6F);
        });
        h.runAfterDelay(3, () -> run(h, made, () -> {
            h.assertTrue(g.fight().phase() == 2 && g.unbound(), "Below 65% it is unbound");
            var round = mob.getEffect(ModItems.DAMPENED);
            h.assertTrue(round != null && round.getDuration() > com.jayptucker.heroesevolved.dampener.DampenerGeometry.ROUND_TICKS - 10,
                    "Its unbinding clears its effects, but not the round: " + (round == null ? "gone" : round.getDuration()));
            h.assertTrue(Dampening.dampened(mob) && !g.ready() && !g.fight().warded(), "It stays switched off, its new ward torn away");
            h.succeed();
            cleanup(h, made);
        }));
    }

    /** A fake player whose next swing is a full one (FakePlayers aren't ticked, so their swing never recharges). */
    private static final class Swordsman extends FakePlayer {
        Swordsman(GameTestHelper h) { super(h.getLevel(), new GameProfile(UUID.randomUUID(), "Swordsman" + h.getLevel().random.nextInt(1000))); }
        void charge() { attackStrengthTicker = 100; }
    }

    private static Swordsman swordsman(GameTestHelper h, Vec3 at) {
        Swordsman p = new Swordsman(h);
        p.setPos(at);
        p.setGameMode(GameType.SURVIVAL);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    /**
     * The one finisher (gifted/Beheading): a Mythic renegade with Regeneration, worn down, loses its head to a full swing
     * of a blade and stays dead (no second life). A fist, a tap or a healthy neck don't take it.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 80, batch = "gifted.renegade.behead")
    public static void aRegenRenegadeLosesItsHeadToABladeAndStaysDead(GameTestHelper h) {
        Mob mob = renegade(h, EntityType.VINDICATOR, ModAbilities.REGENERATION_ID, Rarity.MYTHIC);
        GiftedMob g = GiftedMobs.of(mob);
        Swordsman p = swordsman(h, mob.position().add(1.5, 0, 0));
        var sword = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        List<Entity> made = new ArrayList<>(List.of(mob, p));
        run(h, made, () -> {
            h.assertTrue(!Beheading.open(g), "Healthy, its neck isn't open");
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword.copy());
            p.charge();
            p.attack(mob);
            h.assertTrue(mob.isAlive(), "A full swing at a healthy renegade only wounds it");
            mob.setHealth(mob.getMaxHealth() * .25F);
        });
        // Its falter staggers it (a quarter more damage): the cut must still kill (an infinite blow once left it NaN).
        h.runAfterDelay(3, () -> run(h, made, () -> {
            h.assertTrue(g.staggered(), "Worn down, it falters");
            h.assertTrue(Beheading.open(g) && (g.flags() & GiftedMob.OPEN) != 0, "Worn down, its neck is open, and the client is told");
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
            p.charge();
            mob.invulnerableTime = 0;
            p.attack(mob);
            h.assertTrue(mob.isAlive(), "A fist doesn't take a head");
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword.copy());
            mob.invulnerableTime = 0;
            p.attack(mob);
            h.assertTrue(mob.isAlive(), "Nor does a tap of the blade (the swing just spent)");
            p.charge();
            mob.invulnerableTime = 0;
            p.attack(mob);
            h.assertTrue(mob.isDeadOrDying() && mob.getHealth() == 0, "A full swing of a blade takes its head: " + mob.getHealth());
        }));
        h.runAfterDelay(30, () -> run(h, made, () -> {
            h.assertTrue(mob.isDeadOrDying() && !Gift.spentSecondLife(mob), "It stays dead: no second life, no getting up");
            h.succeed();
            cleanup(h, made);
        }));
    }

    /** Away from the finisher, a renegade with Regeneration keeps mending as it fights. */
    @GameTest(template = "rewind_empty", timeoutTicks = 120, batch = "gifted.renegade.behead")
    public static void aRegenRenegadeKeepsMendingOtherwise(GameTestHelper h) {
        Mob mob = renegade(h, EntityType.VINDICATOR, ModAbilities.REGENERATION_ID, Rarity.RARE);
        GiftedMob g = GiftedMobs.of(mob);
        List<Entity> made = new ArrayList<>(List.of(mob));
        float[] before = new float[1];
        run(h, made, () -> {
            mob.setHealth(mob.getMaxHealth() * .8F);
            before[0] = mob.getHealth();
            h.assertTrue(!Beheading.open(g), "Above its line, nothing is open");
        });
        h.runAfterDelay(70, () -> run(h, made, () -> {
            h.assertTrue(mob.isAlive() && mob.getHealth() > before[0], "It mends as it fights: " + before[0] + " -> " + mob.getHealth());
            h.succeed();
            cleanup(h, made);
        }));
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "gifted.renegade.caps")
    public static void noBlowOrSecondTakesMoreThanItsCap(GameTestHelper h) {
        Mob mob = renegade(h, ModAbilities.TELEKINESIS_ID, Rarity.EPIC);
        ServerPlayer p = player(h, mob.position().add(2, 0, 0), ModAbilities.PYROKINESIS_ID);
        List<Entity> made = new ArrayList<>(List.of(mob, p));
        run(h, made, () -> {
            float max = mob.getMaxHealth(), before = mob.getHealth();
            mob.invulnerableTime = 0;
            mob.hurt(mob.damageSources().playerAttack(p), 500);
            float one = before - mob.getHealth();
            h.assertTrue(mob.isAlive() && one <= Math.max(RenegadeGeometry.HIT_CAP_MIN, RenegadeGeometry.HIT_CAP * max) + .01F,
                    "One huge blow takes no more than its cap: " + one + " of " + max);
            for (int i = 0; i < 5; i++) { mob.invulnerableTime = 0; mob.hurt(mob.damageSources().playerAttack(p), 500); }
            float second = before - mob.getHealth();
            h.assertTrue(second <= RenegadeGeometry.SECOND_CAP * max + .01F, "A second of them takes no more than its cap: " + second);
            h.succeed();
            cleanup(h, made);
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "gifted.renegade.falloff")
    public static void blowsFromFarOffFallAway(GameTestHelper h) {
        Mob mob = renegade(h, ModAbilities.TELEKINESIS_ID, Rarity.RARE);
        ServerPlayer near = player(h, mob.position().add(3, 0, 0), null), far = player(h, mob.position().add(RenegadeGeometry.FALLOFF_NONE + 2, 0, 0), null);
        List<Entity> made = new ArrayList<>(List.of(mob, near, far));
        run(h, made, () -> {
            float before = mob.getHealth();
            mob.invulnerableTime = 0;
            mob.hurt(mob.damageSources().playerAttack(far), 4);
            h.assertTrue(mob.getHealth() == before, "From " + RenegadeGeometry.FALLOFF_NONE + " blocks a blow does nothing");
            mob.invulnerableTime = 0;
            mob.hurt(mob.damageSources().playerAttack(near), 4);
            h.assertTrue(mob.getHealth() < before, "From close by it lands");
            h.succeed();
            cleanup(h, made);
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "gifted.renegade.party")
    public static void itGrowsWithAGiftedParty(GameTestHelper h) {
        Mob mob = renegade(h, ModAbilities.TELEKINESIS_ID, Rarity.RARE);
        GiftedMob g = GiftedMobs.of(mob);
        List<Entity> made = new ArrayList<>(List.of(mob));
        for (int i = 0; i < 3; i++) made.add(player(h, mob.position().add(3 + i, 0, 2), ModAbilities.PYROKINESIS_ID));
        float alone = mob.getMaxHealth();
        run(h, made, () -> {
            mob.invulnerableTime = 0;
            mob.hurt(mob.damageSources().playerAttack((ServerPlayer) made.get(1)), 1);
        });
        h.runAfterDelay(45, () -> run(h, made, () -> {
            h.assertTrue(g.fight().weight() > 1.5F, "Three gifted fighters weigh more than one: " + g.fight().weight());
            h.assertTrue(mob.getMaxHealth() > alone * 1.4F, "and it has more health for them: " + mob.getMaxHealth() + " vs " + alone);
            h.succeed();
            cleanup(h, made);
        }));
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "gifted.renegade.rotation")
    public static void itsMovesComeInPatternsWithASlumpAfter(GameTestHelper h) {
        Mob mob = renegade(h, ModAbilities.TELEKINESIS_ID, Rarity.EPIC);
        GiftedMob g = GiftedMobs.of(mob);
        List<Entity> made = new ArrayList<>(List.of(mob));
        run(h, made, () -> {
            RenegadeFight f = g.fight();
            f.advance();
            List<MobMoves.Move> known = MobMoves.known(g.movePower(), g.gift().rarity(), true);
            MobMoves.Move pin = known.stream().filter(m -> m.id().equals("tk_pin")).findFirst().orElse(null);
            h.assertTrue(pin != null, "A telekinetic knows its pin: " + known.stream().map(MobMoves.Move::id).toList());
            f.used(pin, known);
            h.assertTrue("tk_throw".equals(f.followUp), "In phase 2 a pin is followed by a throw: " + f.followUp);
            MobMoves.Move thrown = known.stream().filter(m -> m.id().equals("tk_throw")).findFirst().orElseThrow();
            f.used(thrown, known);
            h.assertTrue(g.spentNow(), "and after the pattern it slumps, open");
            for (MobMoves.Move m : known)
                h.assertTrue(g.windupOf(m) >= (GiftGeometry.around(m.id()) > 0 && !GiftGeometry.FIXED.contains(m.id()) ? GiftedMob.AREA_FLOOR : GiftGeometry.FIXED.contains(m.id()) ? 0 : GiftedMob.REACTION_FLOOR),
                        m.id() + " gives warning enough: " + g.windupOf(m));
            h.succeed();
            cleanup(h, made);
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "gifted.renegade.leash")
    public static void draggedFarFromHomeItGoesBack(GameTestHelper h) {
        // Its bell far off (rather than it far off: the test's chunks only tick near the test).
        Mob mob = h.spawn(EntityType.PILLAGER, new BlockPos(7, 2, 7));
        mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        GiftedMob g = GiftedMobs.bestow(mob, ModAbilities.TELEKINESIS_ID, Rarity.RARE, true, Gift.Origin.RENEGADE,
                h.absolutePos(new BlockPos(7 + (int) RenegadeGeometry.LEASH + 6, 2, 7)), "Test Renegade");
        List<Entity> made = new ArrayList<>(List.of(mob));
        h.runAfterDelay(3, () -> run(h, made, () -> {
            h.assertTrue(g.fight().leashed() && mob.getTarget() == null, "Past its leash it drops its foe and goes home");
            h.succeed();
            cleanup(h, made);
        }));
    }

    /** A stone box round (7, 2, 7): three blocks square inside, floored and roofed, nothing to see or walk out through. */
    private static void box(GameTestHelper h) {
        for (int x = 5; x <= 9; x++) for (int z = 5; z <= 9; z++) for (int y = 1; y <= 5; y++)
            if (x == 5 || x == 9 || z == 5 || z == 9 || y == 1 || y == 5) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
    }

    private static boolean boxed(Mob mob, Vec3 start) {
        return Math.abs(mob.getX() - start.x) < 1.6 && Math.abs(mob.getZ() - start.z) < 1.6 && Math.abs(mob.getY() - start.y) < 2.5;
    }

    /** Walled in, alone and past its walk home: only a power that teleports (Barry's report, December 2026) blinks out. */
    private static void walledIn(GameTestHelper h, ResourceLocation power, boolean blinks) {
        box(h);
        Mob mob = h.spawn(EntityType.PILLAGER, new BlockPos(7, 2, 7));
        mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        BlockPos home = h.absolutePos(new BlockPos(7 + (int) RenegadeGeometry.HOME + 2, 2, 7));
        GiftedMobs.bestow(mob, power, Rarity.RARE, true, Gift.Origin.RENEGADE, home, "Test Renegade");
        Renegades.disarm(mob);
        Vec3 start = mob.position();
        List<Entity> made = new ArrayList<>(List.of(mob));
        h.runAfterDelay(RenegadeGeometry.LEASH_IDLE + 40, () -> run(h, made, () -> {
            if (blinks) h.assertTrue(Math.hypot(mob.getX() - (home.getX() + .5), mob.getZ() - (home.getZ() + .5)) < 5,
                    power.getPath() + " steps home through its gift: " + mob.position() + " home " + home);
            else h.assertTrue(boxed(mob, start), power.getPath() + " has no teleport and stays in its box: " + mob.position() + " from " + start);
            h.succeed();
            cleanup(h, made);
        }));
    }

    @GameTest(template = "rewind_empty", timeoutTicks = RenegadeGeometry.LEASH_IDLE + 80, batch = "gifted.renegade.walled")
    public static void walledInWithoutATeleportItStaysPut(GameTestHelper h) {
        walledIn(h, ModAbilities.PYROKINESIS_ID, false);
    }

    @GameTest(template = "rewind_empty", timeoutTicks = RenegadeGeometry.LEASH_IDLE + 80, batch = "gifted.renegade.walled_vibe")
    public static void walledInAVibeRenegadeBreachesHome(GameTestHelper h) {
        walledIn(h, ModAbilities.VIBE_ID, true);
    }

    /** Its moves from inside the box at a foe outside it: Invisibility's vanish and Flight's dive can't pass walls; a fold can. */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "gifted.renegade.walled_moves")
    public static void boxedInOnlyATeleportMoveGetsOut(GameTestHelper h) {
        box(h);
        // Inside the template's 12 blocks (barriers wall it), facing away from the box: behind it is between them.
        ServerPlayer p = player(h, h.absoluteVec(new Vec3(2.5, 2, 7.5)), null);
        p.setYRot(90); p.setYHeadRot(90);
        List<Entity> made = new ArrayList<>(List.of(p));
        run(h, made, () -> {
            for (String id : List.of("vanish", "dive", "time_fold")) {
                MobMoves.Move move = MobMoves.byId(id);
                Mob mob = renegade(h, move.power(), Rarity.RARE);
                made.add(mob);
                GiftedMob g = GiftedMobs.of(mob);
                Vec3 start = mob.position();
                move.telegraph().run(g, h.getLevel(), p, 1);
                move.execute().run(g, h.getLevel(), p, 1);
                if (MobMoves.teleports(move.power())) h.assertTrue(!boxed(mob, start), id + " folds it out of the box: " + mob.position());
                else h.assertTrue(boxed(mob, start), id + " can't take it through walls: " + mob.position() + " from " + start);
                GiftedMobs.cleanse(mob);
                mob.discard();
            }
        });
        h.succeed();
        cleanup(h, made);
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "gifted.renegade.drag")
    public static void aClimberIsDraggedDown(GameTestHelper h) {
        Mob mob = renegade(h, ModAbilities.TELEKINESIS_ID, Rarity.RARE);
        GiftedMob g = GiftedMobs.of(mob);
        ServerPlayer p = player(h, mob.position().add(3, 0, 0), null);
        List<Entity> made = new ArrayList<>(List.of(mob, p));
        run(h, made, () -> g.fight().drag(p));
        h.runAfterDelay(RenegadeGeometry.DRAG_WINDUP + 2, () -> run(h, made, () -> {
            h.assertTrue(p.getDeltaMovement().y < 0, "After its warning it pulls the climber down: " + p.getDeltaMovement());
            h.assertTrue(p.fallDistance == 0, "without fall damage");
            h.succeed();
            cleanup(h, made);
        }));
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "gifted.renegade.spells")
    public static void aDampenedGiftedEvokerCantCastItsSpells(GameTestHelper h) {
        Evoker evoker = h.spawn(EntityType.EVOKER, new BlockPos(7, 2, 7));
        evoker.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        GiftedMobs.bestow(evoker, ModAbilities.PHASING_ID, Rarity.RARE, true, Gift.Origin.RAID, null, "Test Champion");
        ServerPlayer p = player(h, evoker.position().add(4, 0, 0), null);
        List<Entity> made = new ArrayList<>(List.of(evoker, p));
        run(h, made, () -> {
            evoker.setTarget(p);
            WrappedGoal spell = evoker.goalSelector.getAvailableGoals().stream()
                    .filter(w -> w.getGoal().getClass().getSuperclass() != null
                            && w.getGoal().getClass().getSuperclass().getSimpleName().equals("SpellcasterUseSpellGoal")
                            && w.getGoal().getClass().getSimpleName().contains("Attack"))
                    .findFirst().orElse(null);
            h.assertTrue(spell != null, "An evoker has its fang spell");
            h.assertTrue(spell.getGoal().canUse(), "With a foe in front of it, it would cast");
            Dampening.strike(null, evoker, evoker.getBoundingBox().getCenter());
            h.assertTrue(Dampening.dampened(evoker) && GiftedMobs.of(evoker) != null, "It is a gifted mob, dampened");
            h.assertTrue(!spell.getGoal().canUse(), "A Nullifier round stops its spells too");
            h.succeed();
            cleanup(h, made);
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "gifted.renegade.loot")
    public static void theFirstOfEachPowerIsWorthMore(GameTestHelper h) {
        ServerPlayer p = player(h, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 7))), ModAbilities.PYROKINESIS_ID);
        RenegadeLoot.forget(p);
        List<Entity> made = new ArrayList<>(List.of(p));
        int[] counts = new int[2];
        run(h, made, () -> {
            for (int i = 0; i < 2; i++) {
                Mob mob = renegade(h, ModAbilities.SONIC_RESONANCE_ID, Rarity.RARE);
                GiftedMob g = GiftedMobs.of(mob);
                int base = RenegadeLoot.shards(g);
                RenegadeLoot.award(g, p, false);
                int n = 0;
                for (ItemEntity item : h.getLevel().getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(4)))
                    if (item.getItem().is(ModItems.HELIXITE_SHARD.get())) { n += item.getItem().getCount(); item.discard(); }
                counts[i] = n;
                h.assertTrue(n >= base, "It drops at least its shards: " + n + " of " + base);
                GiftedMobs.cleanse(mob);
                mob.discard();
            }
            h.assertTrue(counts[0] > counts[1], "The first of a power is worth more than the next: " + counts[0] + " vs " + counts[1]);
            RenegadeLoot.forget(p);
            h.succeed();
            cleanup(h, made);
        });
    }
}
