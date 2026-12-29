package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.mimicry.MimicMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Empathic Mimicry as themselves: glimpses, the five keys however they're pressed, being in step, and the overcharge. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MimicKeysGameTests {
    static final ResourceLocation MIMIC = ModAbilities.MIMICRY_ID, FIRE = ModAbilities.PYROKINESIS_ID, COLD = ModAbilities.CRYOKINESIS_ID;

    static NewHero mimic(GameTestHelper h, int level, String... nodes) { return new NewHero(h, MIMIC, level, true, nodes); }
    /** A friend of {@code m}'s with a power, beside them. */
    static NewHero friend(GameTestHelper h, NewHero m, ResourceLocation power, int level) {
        NewHero f = new NewHero(h, power, level, true);
        f.p.setPos(m.at(7, 2, 2));
        m.ally(f);
        return f;
    }
    static AbilityAction core(ResourceLocation power, AbilitySlot slot) { return AbilityRegistry.ABILITIES.get(power).actions().get(slot); }
    static String id(ResourceLocation power, AbilitySlot slot) { return core(power, slot).definition().id().getPath(); }
    /** {@code who} does one of their power's five, as far as anybody watching can tell. */
    static void does(NewHero who, ResourceLocation power, AbilitySlot slot) { Glimpses.did(who.p, power, core(power, slot), Press.TAP); }

    /** What Copy That takes when it costs {@code cost}: less, for how long they've had it. */
    static int pays(NewHero m, int cost) { return com.jayptucker.heroesevolved.ability.service.AbilityRanks.energy(m.p, MIMIC, MimicMoves.on(AbilitySlot.PRIMARY), cost); }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 60)
    public static void theyDoWhatTheyveJustSeenAFriendDo(GameTestHelper h) {
        NewHero m = mimic(h, 10), f = friend(h, m, FIRE, 10);
        Pillager foe = m.foe(0, 6, true);
        f.look(Casts.centre(foe)); m.look(Casts.centre(foe));
        m.check(() -> {
            m.ok(MimicryService.themselves(m.p) && Glimpses.count(m.p) == 0, "They start as themselves, with nothing seen");
            m.ok(f.press(id(FIRE, AbilitySlot.PRIMARY)) == AbilityUseResult.SUCCESS, "The friend throws fire");
            Glimpse g = Glimpses.bright(m.p);
            m.ok(g != null && g.who == f.p && FIRE.equals(g.power) && g.action == core(FIRE, AbilitySlot.PRIMARY), "And they've a glimpse of it");
            double before = PlayerEnergyService.getStamina(m.p);
            int cost = pays(m, Copies.cost(m.p, g));
            m.ok(m.press("mimicry_copy_that") == AbilityUseResult.SUCCESS, "Copy That does the same thing");
            m.ok(Math.abs(before - PlayerEnergyService.getStamina(m.p) - cost) < .01 && cost > 0, "At what it costs a mimic, " + cost + ", took " + (before - PlayerEnergyService.getStamina(m.p)));
            m.ok(MimicryService.isBorrowing(m.p, FIRE) && MimicryService.channel(m.p) == null, "The fire's lent to them, and they're still themselves");
            m.ok(Glimpses.count(m.p) == 0, "It has stepped into them");
            m.ok(Copies.wait(m.p, g) > 0, "And that move wants a moment before they do it again");
        });
        m.finish(35, () -> { m.ok(NewHero.hurt(foe) > 0, "It hits whoever they're looking at, " + NewHero.hurt(foe)); f.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 40)
    public static void withNothingToCopyItsAPush(GameTestHelper h) {
        NewHero m = mimic(h, 6);
        Pillager foe = m.foe(0, 2.5, true);
        m.check(() -> {
            m.look(Casts.centre(foe));
            double before = PlayerEnergyService.getStamina(m.p);
            m.ok(m.press("mimicry_copy_that") == AbilityUseResult.SUCCESS, "There's always something: a palm");
            m.ok(Math.abs(NewHero.hurt(foe) - 4.8F) < .05F, "3 + .6 a tier: " + NewHero.hurt(foe));
            m.ok(Math.abs(before - PlayerEnergyService.getStamina(m.p) - pays(m, Copies.PUSH_COST)) < .01, "For 8, less what practice saves, took " + (before - PlayerEnergyService.getStamina(m.p)));
        });
        m.finish(2, () -> {});
    }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 60)
    public static void aSkeletonShootsAndSoDoThey(GameTestHelper h) {
        NewHero m = mimic(h, 1);
        Pillager foe = m.foe(0, 7, true);
        Skeleton skeleton = m.add(EntityType.SKELETON.create(h.getLevel()));
        skeleton.setNoAi(true);
        skeleton.moveTo(m.at(3, 2, 6));
        m.check(() -> {
            m.look(Casts.centre(foe));
            AbstractArrow shot = new net.minecraft.world.entity.projectile.Arrow(h.getLevel(), skeleton, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
            shot.setPos(skeleton.getEyePosition().add(0, 3, 0));
            m.add(shot);
            Glimpse g = Glimpses.bright(m.p);
            m.ok(g != null && g.seen == Seen.ARROW && g.who == skeleton, "An arrow from a skeleton is something to copy, not " + (g == null ? "nothing" : g.key()));
            m.ok(m.press("mimicry_copy_that") == AbilityUseResult.SUCCESS, "No bow");
        });
        m.after(1, () -> m.ok(!h.getLevel().getEntitiesOfClass(AbstractArrow.class, m.p.getBoundingBox().inflate(12), a -> a.getOwner() == m.p).isEmpty() || NewHero.hurt(foe) > 0, "There's an arrow, though"));
        m.finish(30, () -> m.ok(NewHero.hurt(foe) >= 3, "And it hurts like one: " + NewHero.hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 200)
    public static void whateverAnyCreatureDoesTheyCanDoAndNobodyLosesABlock(GameTestHelper h) {
        NewHero m = mimic(h, 10);
        Pillager foe = m.foe(1, 6, true);
        Skeleton who = m.add(EntityType.SKELETON.create(h.getLevel()));
        who.setNoAi(true);
        who.moveTo(m.at(2, 2, 5));
        int i = 0;
        for (Seen what : Seen.values()) {
            // A bell and a yawn have the whole village's ear: they've a test of their own.
            if (what == Seen.BELL || what == Seen.YAWN || what == Seen.WORK) continue;
            m.after(1 + i++ * 9, () -> {
                m.p.setPos(m.at(5, 2, 2)); m.p.setOnGround(true); m.ready(); m.look(Casts.centre(foe)); foe.setHealth(foe.getMaxHealth()); foe.setDeltaMovement(0, 0, 0); foe.setPos(m.at(6, 2, 7));
                Glimpses.forget(m.p);
                Glimpses.did(who, what);
                m.ok(Glimpses.bright(m.p) != null && Glimpses.bright(m.p).seen == what, "They saw it: " + what);
                m.ok(m.press("mimicry_copy_that") == AbilityUseResult.SUCCESS, what + " can be done, told: " + m.told);
                m.ok(m.p.isAlive() && m.p.getHealth() == m.p.getMaxHealth(), what + " doesn't hurt whoever copies it");
            });
        }
        m.finish(10 + i * 9, () -> m.ok(h.getLevel().getBlockState(net.minecraft.core.BlockPos.containing(m.at(5, 1, 2))).isSolid(), "The floor's still there"));
    }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 120)
    public static void aGlimpseGoesInThreeSecondsUnlessItsKept(GameTestHelper h) {
        NewHero m = mimic(h, 6), n = mimic(h, 6), f = friend(h, m, COLD, 6);
        n.p.setPos(m.at(3, 2, 2));
        m.check(() -> {
            does(f, COLD, AbilitySlot.PRIMARY);
            m.ok(Glimpses.bright(m.p) != null && Glimpses.bright(n.p) != null, "Both saw it");
            Press.down(m.p, Move.COPY.key);
            m.ok(MimicMoves.press(m.p, Move.COPY, Press.SNEAK) && Glimpses.kept(m.p, Glimpses.bright(m.p)), "Crouched, one keeps it");
            // A second one, seen later, doesn't take its place.
            does(f, COLD, AbilitySlot.TERTIARY);
            m.ok(Glimpses.count(m.p) == 2 && Glimpses.bright(m.p).action == core(COLD, AbilitySlot.TERTIARY), "The last thing they saw is the bright one");
        });
        m.finish(85, () -> {
            m.ok(Glimpses.bright(n.p) == null, "Three seconds later it's gone");
            m.ok(Glimpses.bright(m.p) != null && Glimpses.bright(m.p).action == core(COLD, AbilitySlot.PRIMARY), "But not the one that was kept");
            n.clean(); f.clean();
        });
    }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 60)
    public static void youCantCopyWhatYouCantSeeNorASuperNorStoppedTime(GameTestHelper h) {
        NewHero m = mimic(h, 10), f = friend(h, m, FIRE, 10);
        m.check(() -> {
            var wall = net.minecraft.core.BlockPos.containing(m.at(6, 2, 2));
            for (int y = 0; y < 4; y++) for (int z = -2; z <= 2; z++) h.getLevel().setBlockAndUpdate(wall.offset(0, y, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            does(f, FIRE, AbilitySlot.PRIMARY);
            for (int y = 0; y < 4; y++) for (int z = -2; z <= 2; z++) h.getLevel().setBlockAndUpdate(wall.offset(0, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            m.ok(Glimpses.bright(m.p) == null, "Not round a corner");
            for (AbilitySlot slot : AbilitySlot.values()) does(f, ModAbilities.TIME_MANIPULATION_ID, slot);
            m.ok(Glimpses.bright(m.p) == null, "And nobody copies stopped time off a glimpse");
            m.ok(!Glimpses.copyable(MIMIC, MimicMoves.on(AbilitySlot.PRIMARY)), "Nor somebody else's copying");
        });
        m.finish(2, f::clean);
    }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 80)
    public static void inStepTheTwoAreOneMoveAndItsBigger(GameTestHelper h) {
        NewHero m = mimic(h, 10, MimicSkills.SHARED_BREATH), f = friend(h, m, FIRE, 10), alone = mimic(h, 10);
        Pillager foe = m.foe(0, 3, true), other = m.foe(4, 3, true);
        m.check(() -> {
            does(f, FIRE, AbilitySlot.PRIMARY);
            Glimpse g = Glimpses.bright(m.p);
            m.ok(InStep.due(m.p, g.key()), "Somebody's just done it: the next one's in step");
            m.ok(Copies.cost(m.p, g) < Copies.cost(alone.p, new Glimpse(f.p, FIRE, g.action, java.util.List.of(), Press.TAP, null, 1, false)) || !InStep.due(alone.p, g.key()), "In step they pay what its owner pays");
            m.look(Casts.centre(foe));
            PlayerEnergyService.drain(f.p, 50); double was = PlayerEnergyService.getStamina(f.p);
            m.ok(m.press("mimicry_copy_that") == AbilityUseResult.SUCCESS, "They do it too");
            m.ok(m.told.contains("In step") || f.told.contains("In step"), "They're both told: " + m.told + " / " + f.told);
            m.ok(PlayerEnergyService.getStamina(f.p) - was >= 5.99, "Shared Breath gives 6 back, gave " + (PlayerEnergyService.getStamina(f.p) - was));
            float before = NewHero.hurt(foe);
            com.jayptucker.heroesevolved.combat.StyleHits.hurt(m.p, foe, 4);
            float bigger = NewHero.hurt(foe) - before;
            m.ok(bigger > 7.9F && bigger < 8.1F, "The late one's blow has both of them in it: 4 is " + bigger);
            m.ok(!InStep.due(m.p, g.key()), "And that's them, for six seconds");
        });
        m.finish(10, () -> { f.clean(); alone.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 60)
    public static void pickSomebodyAndWhateverTheyDoNextYouDoWithThem(GameTestHelper h) {
        NewHero m = mimic(h, 10), f = friend(h, m, FIRE, 10);
        Pillager foe = m.foe(0, 6, true);
        m.check(() -> {
            m.look(f.p.getEyePosition());
            m.ok(m.press("mimicry_in_step") == AbilityUseResult.SUCCESS && Threads.to(m.p, f.p), "They pick somebody, told: " + m.told);
            MimicMoves.release(m.p, Move.STEP);
            m.look(Casts.centre(foe)); f.look(Casts.centre(foe));
            m.ok(f.press(id(FIRE, AbilitySlot.PRIMARY)) == AbilityUseResult.SUCCESS, "Who throws fire");
        });
        m.after(4, () -> m.ok(MimicryService.isBorrowing(m.p, FIRE) && Copies.just(m.p, 10) != null, "And without pressing anything, so do they"));
        m.finish(30, () -> { m.ok(NewHero.hurt(foe) > 0, "At whoever they were looking at"); f.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 90)
    public static void aThreadGivesThemAPowerAndOneCanBeLent(GameTestHelper h) {
        NewHero m = mimic(h, 10), f = friend(h, m, FIRE, 10);
        m.check(() -> {
            m.look(f.p.getEyePosition());
            m.ok(m.press("mimicry_feel") == AbilityUseResult.SUCCESS && Threads.to(m.p, f.p), "A thread to them");
            m.ok(MimicryService.carries(m.p, FIRE) && MimicryService.channel(m.p) == null, "And they've fire now, and they're still themselves");
            m.ok(MimicryService.choose(m.p, MimicryService.memory(m.p).slots().size() - 1) && FIRE.equals(MimicryService.channel(m.p)), "They can be them");
            m.ok(MimicryService.beYourself(m.p) && MimicryService.themselves(m.p), "And be themselves again");
            m.ready();
            m.ok(MimicMoves.press(m.p, Move.FEEL, Press.SNEAK), "Crouched, they lend it, told: " + m.told);
        });
        NewHero cold = friend(h, m, COLD, 10);
        cold.p.setPos(m.at(5, 2, 6));
        m.after(3, () -> {
            m.ok(FIRE.equals(MimicryService.channel(f.p)) || MimicryService.borrows(f.p), "Even somebody with a power of their own can hold one");
            m.ok(MimicryService.out(m.p, FIRE) && !MimicryService.choose(m.p, MimicryService.memory(m.p).slots().size() - 1), "While they've got it, the mimic hasn't");
        });
        m.finish(80, () -> { f.clean(); cold.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 60)
    public static void theyPutUpTheLastGuardTheySawAndGiveTheBlowBack(GameTestHelper h) {
        NewHero m = mimic(h, 14, MimicSkills.RIGHT_BACK), f = friend(h, m, COLD, 10);
        Pillager foe = m.foe(0, 3, true);
        m.check(() -> {
            m.look(Casts.centre(foe));
            Likewise.guarded(f.p, COLD);
            m.ok(Likewise.saw(m.p) != null && COLD.equals(Likewise.saw(m.p).power()), "They saw a wall of ice go up");
            m.ok(m.press("mimicry_likewise") == AbilityUseResult.SUCCESS && Casts.running(m.p, Likewise.Guard.class) != null, "Likewise");
            m.ok(MimicryGuards.takes(m, foe, 6) < 3, "It stops most of a blow from in front");
        });
        m.after(12, () -> {
            m.ok(m.press("mimicry_likewise") == AbilityUseResult.SUCCESS || Casts.running(m.p, Likewise.Guard.class) == null, "Pressed again, it comes down");
            m.ok(NewHero.hurt(foe) > 0, "And whatever it stopped goes back: " + NewHero.hurt(foe));
        });
        m.finish(20, f::clean);
    }
    /** What a blow from {@code by} does to them. */
    static final class MimicryGuards {
        static float takes(NewHero m, LivingEntity by, float hard) {
            float was = m.p.getHealth();
            m.p.invulnerableTime = 0;
            m.p.hurt(m.p.damageSources().mobAttack(by), hard);
            return was - m.p.getHealth();
        }
    }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 100)
    public static void aMoveFromEverybodyTheyRemember(GameTestHelper h) {
        NewHero m = mimic(h, 15), all = mimic(h, 15);
        for (NewHero who : new NewHero[]{m, all}) for (var power : new ResourceLocation[]{ModAbilities.SONIC_RESONANCE_ID, ModAbilities.SHAPESHIFTING_ID, ModAbilities.HYDROKINESIS_ID}) MimicryService.remember(who.p, power, 5);
        for (NewHero who : new NewHero[]{m, all}) MimicryService.beYourself(who.p);
        all.p.setPos(m.at(9, 2, 2));
        Pillager foe = m.foe(0, 4, true), far = m.foe(4, 4, true);
        float worth = (float) (MimicGeometry.ALL_DAMAGE + 5 * MimicGeometry.ALL_TIER);
        m.check(() -> {
            m.ok(Everybody.who(m.p).size() == 4, "Three they carry, and one of their own");
            m.look(Casts.centre(foe)); all.look(Casts.centre(far));
            m.ok(m.press("mimicry_all_together") == AbilityUseResult.SUCCESS, "One after another");
            MimicMoves.release(m.p, Move.ALL);
            Press.down(all.p, Move.ALL.key);
            all.ok(MimicMoves.press(all.p, Move.ALL, Press.TAP), "And, held, the lot at once");
        });
        m.after(16, () -> {
            m.ok(NewHero.hurt(foe) > 0 && NewHero.hurt(foe) < worth * .8F, "Tapped, they're still coming at 16 ticks: " + NewHero.hurt(foe));
            m.ok(Math.abs(NewHero.hurt(far) - worth) < .5F, "Held, they've all landed: " + NewHero.hurt(far) + " of " + worth);
        });
        m.finish(50, () -> { m.ok(Math.abs(NewHero.hurt(foe) - worth) < .5F, "Either way it's worth the same: " + NewHero.hurt(foe) + " of " + worth); all.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 60)
    public static void straightDownStraightAheadAndEverybodyTogether(GameTestHelper h) {
        NewHero m = mimic(h, 15), f = friend(h, m, FIRE, 15);
        MimicryService.remember(m.p, ModAbilities.HYDROKINESIS_ID, 5); MimicryService.beYourself(m.p);
        Pillager under = m.foe(0, 1.5, true), ahead = m.foe(0, 8, true);
        m.check(() -> { m.lift(3); m.ok(MimicMoves.press(m.p, Move.ALL, Press.AIR), "Straight down"); });
        m.after(14, () -> {
            m.ok(NewHero.hurt(under) > 0 && NewHero.hurt(ahead) == 0, "On whoever's under them: " + NewHero.hurt(under));
            m.p.setPos(m.at(5, 2, 2)); m.p.setOnGround(true); m.ready(); m.look(Casts.centre(ahead));
            m.ok(MimicMoves.press(m.p, Move.ALL, Press.SPRINT), "Straight ahead");
        });
        m.after(30, () -> {
            m.ok(NewHero.hurt(ahead) > 0, "Through whoever's in the way: " + NewHero.hurt(ahead));
            Threads.tie(m.p, f.p);
            does(f, ModAbilities.HYDROKINESIS_ID, AbilitySlot.PRIMARY);
            m.ready(); f.look(Casts.centre(ahead));
            m.ok(MimicMoves.press(m.p, Move.ALL, Press.SNEAK), "And everybody they're threaded to does the same, told: " + m.told);
        });
        m.finish(40, () -> { m.ok(Copies.just(f.p, 20) != null && MimicryService.isBorrowing(f.p, ModAbilities.HYDROKINESIS_ID), "Who's never been water before"); f.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 260)
    public static void everyoneTheyveMetDoesItForThemAndThenItsQuiet(GameTestHelper h) {
        NewHero m = mimic(h, 10), f = friend(h, m, FIRE, 10);
        MimicryService.remember(m.p, COLD, 4); MimicryService.beYourself(m.p);
        Pillager foe = m.foe(0, 5, true);
        m.check(() -> { m.look(Casts.centre(foe)); m.ok(MetEveryone.MET.surge(m.p, true), "Everyone they've ever met"); does(f, FIRE, AbilitySlot.PRIMARY); });
        m.after(8, () -> m.ok(Copies.just(m.p, 10) != null, "A heartbeat after somebody does something, so do they"));
        m.after(12, () -> {
            MetEveryone.MET.endSurge(m.p);
            m.ok(MetEveryone.quiet(m.p), "And then it's quiet");
            m.ready();
            does(f, FIRE, AbilitySlot.TERTIARY);
            m.ok(m.press("mimicry_copy_that") != AbilityUseResult.SUCCESS, "They can't copy anything");
            m.ok(!MimicryService.memory(m.p).slots().isEmpty() && !MimicryService.choose(m.p, 0) && MimicryService.channel(m.p) == null, "Or be anybody");
        });
        m.finish(110, () -> { m.ok(!MetEveryone.quiet(m.p), "For four seconds"); f.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "mimic_keys", timeoutTicks = 60)
    public static void whatAGiftedMobDoesCanBeDoneBackToIt(GameTestHelper h) {
        NewHero m = mimic(h, 10, MimicSkills.BETTER);
        Pillager foe = m.foe(0, 5, true);
        m.check(() -> {
            var mob = com.jayptucker.heroesevolved.gifted.GiftedMobs.bestow(foe, FIRE, com.jayptucker.heroesevolved.gifted.Rarity.RARE, true, com.jayptucker.heroesevolved.gifted.Gift.Origin.ADMIN, null, null);
            var move = com.jayptucker.heroesevolved.gifted.MobMoves.of(FIRE).stream().filter(x -> x.id().equals("fire_bolt")).findFirst().orElseThrow();
            m.p.setInvulnerable(true);
            mob.land(move, m.p);
            Glimpse g = Glimpses.bright(m.p);
            m.ok(g != null && g.who == foe && FIRE.equals(g.power), "They saw what it did");
            foe.setHealth(foe.getMaxHealth());
            m.look(Casts.centre(foe));
            m.ok(m.press("mimicry_copy_that") == AbilityUseResult.SUCCESS, "And it can have it back, told: " + m.told);
        });
        m.finish(30, () -> { m.p.setInvulnerable(false); m.ok(foe.getHealth() < foe.getMaxHealth(), "At once"); });
    }
}
