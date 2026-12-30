package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.grid.GridGameTests;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** The tree's actives and passives for a whole shape, the trial and the awakening: what a part does is {@link ShapeReworkGameTests}'s. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ShapeshiftSkillsGameTests {
    private static ServerPlayer shifter(GameTestHelper h, int tier, String... nodes) {
        ServerPlayer p = GridGameTests.player(h, ModAbilities.SHAPESHIFTING_ID, tier);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.SHAPESHIFTING_ID.toString(),
                new SkillTreeData.Build(28, Set.of(nodes), Map.of())));
        return p;
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, int x, int z) {
        T mob = type.create(h.getLevel());
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 2, z))));
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void close(double a, double b, String message, GameTestHelper h) {
        h.assertTrue(Math.abs(a - b) < 1.0E-3, message + " (" + a + " vs " + b + ")");
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.tree")
    public static void theTreeHasThreeBranchesASignatureAndThreeClasses(GameTestHelper h) {
        var nodes = SkillCatalog.nodes("shapeshifting");
        for (int b = 0; b < 3; b++) { int branch = b; h.assertTrue(nodes.stream().filter(n -> n.branch() == branch).count() >= 9, "Branch " + SkillCatalog.branchName("shapeshifting", b) + " has nine or more"); }
        h.assertTrue(nodes.stream().map(SkillCatalog.Node::branch).distinct().count() == 3, "Three branches");
        h.assertTrue(nodes.stream().filter(SkillCatalog.Node::signature).map(SkillCatalog.Node::id).toList().equals(List.of(ShapeshiftSkills.APEX_FORM)),
                "Apex Form is the signature");
        h.assertTrue(SkillCatalog.styles("shapeshifting").stream().map(SkillCatalog.Node::id).toList().equals(List.of(
                "shapeshifting_many_hands", "shapeshifting_plate_mail", "shapeshifting_masquerade")), "Offense, Defense, Support");
        for (var node : nodes) if (node.active()) h.assertTrue(node.action() != null, node.id() + " can be cast");
        h.assertTrue(EvolutionTrials.trial("shapeshifting").goal() == 1800, "The trial is thirty minutes among your kind");
        h.assertTrue(ModAbilities.rollable(ModAbilities.SHAPESHIFTING_ID), "With its tree and classes, the power can be handed out");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.tree")
    public static void quickChangeSwapsBackAndForth(GameTestHelper h) {
        ServerPlayer p = shifter(h, 2);
        try {
            h.assertTrue(!ShapeshiftSkills.quickChange(p), "Nothing to change back to yet");
            h.assertTrue(ShapeshiftService.morph(p, EntityType.ZOMBIE) && ShapeshiftService.morph(p, EntityType.COW), "A zombie, then a cow");
            h.assertTrue(ShapeshiftSkills.quickChange(p) && ShapeshiftService.form(p) == EntityType.ZOMBIE, "Running: the zombie again");
            h.assertTrue(ShapeshiftSkills.quickChange(p) && ShapeshiftService.form(p) == EntityType.COW, "and back to the cow");
            h.assertTrue(ShapeshiftService.revert(p) && ShapeshiftSkills.quickChange(p) && ShapeshiftService.form(p) == EntityType.COW,
                    "From your own body it brings back the last shape");
        } finally { ShapeshiftService.forget(p); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.apex")
    public static void apexFormIsAllFourOfTheirPartsAtOnce(GameTestHelper h) {
        ServerPlayer p = shifter(h, 4, ShapeshiftSkills.FERAL_HAND, ShapeshiftSkills.APEX_FORM);
        var pillager = mob(h, EntityType.PILLAGER, 3, 6);
        try {
            float before = p.getMaxHealth();
            h.assertTrue(Parts.PARTS.all(p).isEmpty(), "Nothing of anybody else's on them");
            h.assertTrue(ShapeshiftSkills.apexForm(p) && ShapeshiftSkills.apex(p), "Apex Form, out of their own body");
            h.assertTrue(Parts.PARTS.all(p).size() == 4, "All four at once, whatever there's room for: " + Parts.PARTS.all(p).size());
            for (PartKind.Slot slot : PartKind.Slot.ALL) h.assertTrue(Parts.PARTS.worn(p, slot).form.type() == Bestiary.chosen(p, slot).type(), "The " + slot.key() + " is the one on its key");
            close(p.getScale(), ShapeshiftSkills.APEX_SCALE, "Two and a half times the size", h);
            h.assertTrue(p.getMaxHealth() > before * 2, "with a boss's health");
            h.assertTrue(ShapeshiftInstinct.move(p) == InstinctMove.SLAM, "Their attack becomes a slam");
            float hp = pillager.getHealth();
            h.assertTrue(ShapeshiftInstinct.perform(p, InstinctMove.SLAM) && pillager.getHealth() < hp, "that throws what is near");
            ShapeshiftSkills.endApex(p);
            close(p.getScale(), 1, "and then it's over", h);
            h.assertTrue(Parts.PARTS.all(p).isEmpty() && p.getMaxHealth() == before, "all of it");
        } finally { ShapeshiftService.forget(p); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.identity")
    public static void borrowedFaceSwapsLooksAndTurnsItsKindOnIt(GameTestHelper h) {
        ServerPlayer p = shifter(h, 4, ShapeshiftSkills.BORROWED_FACE);
        var pillager = mob(h, EntityType.PILLAGER, 3, 6);
        var vindicator = mob(h, EntityType.VINDICATOR, 7, 7);
        try {
            h.assertTrue(ShapeshiftTricks.borrowFace(p), "Borrowing the pillager's face");
            h.assertTrue(ShapeshiftService.form(p) == EntityType.PILLAGER, "You wear the pillager");
            var face = ShapeshiftTricks.borrowed(pillager);
            h.assertTrue(face != null && face.person() && face.isOf(p), "and it wears yours");
            h.assertTrue(vindicator.getTarget() == pillager && ShapeshiftTricks.turned(vindicator), "The vindicator goes for it");
            vindicator.setTarget(p);
            h.assertTrue(vindicator.getTarget() == pillager, "and can't be talked out of it");
        } finally { ShapeshiftService.forget(p); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.identity", timeoutTicks = 60)
    public static void aDoppelgangerWalksOnAhead(GameTestHelper h) {
        ServerPlayer p = shifter(h, 4, ShapeshiftSkills.DOPPELGANGER);
        var zombie = mob(h, EntityType.ZOMBIE, 9, 3);
        zombie.setTarget(p);
        ShapeDecoy copy;
        try {
            h.assertTrue(ShapeshiftTricks.doppelganger(p), "A doppelganger sets off");
            copy = ShapeshiftTricks.decoyOf(p);
            h.assertTrue(copy != null && copy.walking(), "walking");
            h.assertTrue(zombie.getTarget() == copy, "and your hunter follows it");
        } catch (RuntimeException e) { ShapeshiftService.forget(p); throw e; }
        Vec3 start = copy.position();
        h.runAfterDelay(20, () -> {
            try { h.assertTrue(copy.position().distanceTo(start) > 2, "A second later it has walked on (" + copy.position().distanceTo(start) + ")"); }
            finally { ShapeshiftService.forget(p); }
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.passives")
    public static void passivesChangeTheCoreWhereItDecides(GameTestHelper h) {
        ServerPlayer plain = shifter(h, 4);
        ServerPlayer skilled = shifter(h, 4, ShapeshiftSkills.BLEND_IN, ShapeshiftSkills.SECOND_SKIN, ShapeshiftSkills.AMBUSH, ShapeshiftSkills.SOCIAL, ShapeshiftSkills.GLANCE);
        try {
            close(ShapeshiftSkills.suspicionGain(plain, 30, false), 30, "Plain Suspicion", h);
            close(ShapeshiftSkills.suspicionGain(skilled, 30, false), 20, "Blend In: a third slower", h);
            close(ShapeshiftSkills.decay(skilled, false), 2 * ShapeshiftSkills.decay(plain, false), "and it falls twice as fast", h);
            h.assertTrue(ShapeshiftSkills.loseSight(skilled) * 2 == ShapeshiftSkills.loseSight(plain), "and hunters lose them in half the time");
            close(ShapeshiftSkills.heavyBlow(skilled), .5, "Second Skin: a blow must take half", h);
            close(ShapeshiftSkills.studyReach(skilled), 12, "At a Glance: from twelve blocks", h);
            h.assertTrue(ShapeshiftSkills.familiarTicks(skilled) == 600, "Social Engineering: thirty seconds");
            h.assertTrue(ShapeshiftService.morph(skilled, EntityType.IRON_GOLEM), "An iron golem");
            close(ShapeshiftSkills.ambush(skilled), 1.5, "The first attack after a change hits harder", h);
            close(ShapeshiftSkills.ambush(skilled), 1, "and only the first", h);
        } finally { ShapeshiftService.forget(plain); ShapeshiftService.forget(skilled); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.awakening")
    public static void theAwakeningTurnsThreatsOnTheirOwnKind(GameTestHelper h) {
        ServerPlayer p = shifter(h, 1);
        var threat = mob(h, EntityType.ZOMBIE, 3, 6);
        var other = mob(h, EntityType.ZOMBIE, 8, 8);
        var lonely = mob(h, EntityType.SPIDER, 1, 9);
        threat.setTarget(p);
        try {
            ShapeshiftTricks.awaken(p, p, List.of(threat, lonely));
            h.assertTrue(ShapeshiftService.form(p) == EntityType.ZOMBIE, "The owner ripples into the nearest threat's shape");
            h.assertTrue(threat.getTarget() == other && ShapeshiftTricks.turned(threat), "The zombie turns on the other zombie");
            h.assertTrue(ShapeshiftTricks.cowed(lonely), "A threat with none of its kind near stands confused");
        } finally { ShapeshiftService.forget(p); }
        h.succeed();
    }
}
