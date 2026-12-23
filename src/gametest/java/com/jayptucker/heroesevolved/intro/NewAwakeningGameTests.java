package com.jayptucker.heroesevolved.intro;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.mixin.CreeperSwellAccess;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * The seven awakenings of the new world's powers, each played from the blow that starts it to the player having their
 * body back: against somebody with a sword, a lit creeper, and nobody at all. Whatever the scene does, its owner lives,
 * the blow never lands, and nothing it made is left behind.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class NewAwakeningGameTests {
    /** Longer than any of them, and then some. */
    private static final int OVER = 230;

    @GameTestGenerator
    public static List<TestFunction> everyAwakeningPlaysThrough() {
        List<TestFunction> tests = new ArrayList<>();
        for (ResourceLocation power : NewPowers.DRAWN) for (String what : List.of("sword", "creeper", "nobody")) {
            String name = power.getPath() + "." + what;
            // A batch each: some of them reach past the arena next door.
            tests.add(new TestFunction("new_awakening." + name, "newawakeninggametests." + name, "heroesevolved:rewind_empty", Rotation.NONE, OVER + 60, 0, true, false, 1, 1, true,
                    h -> play(h, power, what)));
        }
        return tests;
    }

    private static NewHero sleeper(GameTestHelper h, ResourceLocation power) {
        NewHero hero = new NewHero(h, power, 1, true);
        hero.p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power));
        return hero;
    }
    private static boolean awake(NewHero hero, ResourceLocation power) { return PlayerAbilityService.getData(hero.p).ability(power).filter(a -> a.isUnlocked()).isPresent(); }
    private static void tidy(NewHero hero, List<BlockPos> floor) {
        PowerIntroService.cancel(hero.p);
        PowerIntroService.forget(hero.p);
        AwakeningService.forget(hero.p);
        PowerOwnershipTestSupport.release(hero.p);
        hero.clean();
        for (BlockPos at : floor) hero.h.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static void play(GameTestHelper h, ResourceLocation power, String what) {
        NewHero hero = sleeper(h, power);
        var level = h.getLevel();
        // Somewhere to stand that isn't the arena's edge, with nothing over it.
        List<BlockPos> floor = new ArrayList<>();
        BlockPos under = hero.p.blockPosition().below();
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
            BlockPos at = under.offset(x, 0, z);
            if (level.getBlockState(at).isAir()) { level.setBlock(at, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS); floor.add(at); }
        }
        String name = power.getPath() + " (" + what + ")";
        Runnable tidy = () -> tidy(hero, floor);
        Pillager foe = what.equals("sword") ? hero.foe(0, 2.2, false) : null;
        Creeper creeper = null;
        try {
            if (foe != null) {
                // Its hands are full and its mind is on them, and nothing else: the scene is what moves it.
                // (One that strayed by, not one somebody keeps: Entropy leaves those what they carry.)
                var tag = foe.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                tag.putBoolean("PersistenceRequired", false);
                foe.load(tag);
                foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                foe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                foe.setTarget(hero.p);
                hero.p.setHealth(5);
                float left = AwakeningService.interceptDamage(hero.p, hero.p.damageSources().mobAttack(foe), 20);
                h.assertTrue(left < 5 && awake(hero, power), name + ": the blow that would have killed them wakes it, and doesn't: " + left);
            } else if (what.equals("creeper")) {
                creeper = EntityType.CREEPER.create(level);
                creeper.setNoAi(true);
                creeper.moveTo(hero.p.getX(), hero.p.getY(), hero.p.getZ() + 2);
                hero.add(creeper);
                ((CreeperSwellAccess) creeper).heroesEvolved$setSwell(22);
                ((CreeperSwellAccess) creeper).heroesEvolved$setOldSwell(22);
                creeper.setSwellDir(1);
                h.assertTrue(AwakeningService.answerBlast(hero.p) && awake(hero, power), name + ": what is about to go off wakes it");
            } else h.assertTrue(AwakeningService.wakes(hero.p) && awake(hero, power), name + ": it wakes by itself");
        } catch (RuntimeException | AssertionError failure) { tidy.run(); throw failure; }
        Creeper bomb = creeper;
        float[] least = {100}, far = {0};
        boolean[] held = {false}, moved = {false};
        Vec3 stood = hero.p.position(), there = foe == null ? stood : foe.position();
        for (int t = 1; t <= OVER; t++) h.runAfterDelay(t, () -> {
            least[0] = Math.min(least[0], hero.p.isAlive() ? hero.p.getHealth() : 0);
            far[0] = Math.max(far[0], (float) hero.p.position().distanceTo(stood));
            if (foe != null && foe.isAlive()) { held[0] |= Captives.bound(foe); moved[0] |= foe.position().distanceTo(there) > 3; }
        });
        h.runAfterDelay(12, () -> { if (!PowerIntroService.isActive(hero.p)) { tidy.run(); h.fail(name + ": its scene isn't playing"); } });
        h.runAfterDelay(OVER, () -> {
            try {
                h.assertTrue(!PowerIntroService.isActive(hero.p), name + ": the scene ends");
                h.assertTrue(hero.p.isAlive() && least[0] >= 1, name + ": they live: " + least[0]);
                h.assertTrue(hero.p.getHealth() > 5 || foe == null, name + ": and are on their feet again: " + hero.p.getHealth());
                h.assertTrue(!hero.p.isInvisible() && !hero.p.noPhysics && !hero.p.isNoGravity(), name + ": in their own body");
                h.assertTrue(hero.p.getY() > stood.y - 2 && hero.p.getY() < stood.y + 6, name + ": on the ground they stood on: " + hero.p.position());
                h.assertTrue(PlayerAbilityService.getData(hero.p).assignedPower().filter(e -> e.getKey().equals(power) && e.getValue().isUnlocked()).isPresent(), name + ": with their power");
                if (bomb != null) h.assertTrue(!bomb.isAlive() || bomb.getSwellDir() <= 0, name + ": and it never went off");
                if (foe != null) answered(h, power.getPath(), hero, foe, held[0], moved[0], far[0]);
            } finally { tidy.run(); }
            h.succeed();
        });
    }

    /** What each does about whoever swung. */
    private static void answered(GameTestHelper h, String power, NewHero hero, Pillager foe, boolean held, boolean moved, float far) {
        float hurt = NewHero.hurt(foe);
        switch (power) {
            case "aurora" -> h.assertTrue(moved && foe.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && foe.getMainHandItem().isEmpty(), "Aurora throws them, and their iron comes off: " + moved + " " + foe.getItemBySlot(EquipmentSlot.CHEST) + " " + foe.getMainHandItem());
            case "sunborn" -> h.assertTrue(moved, "Sunborn's flash throws them back");
            case "redshift" -> h.assertTrue(hurt > 0 && far > 4, "Redshift is somewhere else, and its light comes home through them: " + hurt + ", " + far);
            case "heavyweight" -> h.assertTrue(hurt > 0, "Heavyweight puts what it caught on top of them: " + hurt);
            case "shade", "overgrowth" -> h.assertTrue(held, power + " has them by the feet");
            case "entropy" -> h.assertTrue(foe.isAlive() && hurt < 5 && moved && !foe.getMainHandItem().is(Items.IRON_SWORD), "Entropy breaks the blade and nobody dies: " + hurt + ", " + foe.getMainHandItem());
            default -> throw new AssertionError(power);
        }
    }

    /** What each may wake for, and whom: a fight or a blast, never a fall, fire or water; and three of them only for their owner. */
    @GameTest(template = "rewind_empty", batch = "new_awakening.answers")
    public static void eachAnswersOnlyWhatItsSceneCan(GameTestHelper h) {
        for (ResourceLocation power : NewPowers.DRAWN) {
            String name = power.getPath();
            for (Danger.Peril peril : Danger.Peril.values())
                h.assertTrue(Danger.answers(name, peril) == (peril == Danger.Peril.FIGHT || peril == Danger.Peril.BLAST), name + " and " + peril);
            h.assertTrue(Danger.soloOnly(name) == List.of("redshift", "shade", "entropy").contains(name), name + ": for whom");
            h.assertTrue(AwakeningScenes.of(name) != null, name + " has a scene of its own");
        }
        h.succeed();
    }

    /** Sunborn needs the open sky and Overgrowth the ground: without, it stirs and waits, and the danger is left as it was. */
    @GameTest(template = "rewind_empty", batch = "new_awakening.places", skyAccess = true)
    public static void sunbornWaitsForTheSkyAndOvergrowthForTheGround(GameTestHelper h) {
        NewHero sun = sleeper(h, NewPowers.SUNBORN), green = sleeper(h, NewPowers.OVERGROWTH);
        BlockPos over = sun.p.blockPosition().above(4);
        var level = h.getLevel();
        try {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setBlock(over.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
            Pillager foe = sun.foe(0, 2, true);
            sun.p.setHealth(5);
            h.assertTrue(AwakeningService.interceptDamage(sun.p, sun.p.damageSources().mobAttack(foe), 20) == 20 && !awake(sun, NewPowers.SUNBORN), "Under a roof Sunborn can't");
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setBlock(over.offset(x, 0, z), Blocks.AIR.defaultBlockState(), 3);
            h.assertTrue(AwakeningService.answers(sun.p, sun.p, "sunborn"), "Out in the open it can");
            h.assertTrue(AwakeningService.answers(green.p, green.p, "overgrowth"), "Overgrowth can, on the ground");
            green.lift(14);
            h.assertTrue(!AwakeningService.answers(green.p, green.p, "overgrowth"), "and not with none near");
        } finally {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setBlock(over.offset(x, 0, z), Blocks.AIR.defaultBlockState(), 3);
            tidy(sun, List.of()); tidy(green, List.of());
        }
        h.succeed();
    }

    /** Four of them wake for a friend going down beside their owner; the other three don't. */
    @GameTest(template = "rewind_empty", batch = "new_awakening.friends", skyAccess = true)
    public static void fourOfThemWakeForAFriend(GameTestHelper h) {
        for (ResourceLocation power : NewPowers.DRAWN) {
            NewHero hero = sleeper(h, power), friend = new NewHero(h, ModAbilities.PYROKINESIS_ID, 5, true);
            try {
                hero.ally(friend);
                friend.p.setPos(friend.at(7, 2, 2));
                Pillager foe = friend.foe(1, 1, true);
                AwakeningService.recordCombat(friend.p, friend.p.damageSources().mobAttack(foe));
                friend.p.setHealth(3);
                boolean solo = Danger.soloOnly(power.getPath());
                h.assertTrue(AwakeningService.answerAlly(hero.p) == !solo && awake(hero, power) == !solo, power.getPath() + (solo ? " doesn't wake for a friend" : " wakes for a friend"));
            } finally { tidy(hero, List.of()); tidy(friend, List.of()); }
        }
        h.succeed();
    }
}
