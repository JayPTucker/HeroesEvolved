package com.jayptucker.heroesevolved.expansion;

import com.google.gson.*;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class UnwrittenGameTests {
    private static ServerPlayer player(GameTestHelper h, String power) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "unwritten-test")) {
            @Override public boolean isInvulnerableTo(DamageSource s) { return false; }
            // FakePlayer skips vanilla death hooks; exercise the same hook ServerPlayer uses.
            @Override public void die(DamageSource source) { net.neoforged.neoforge.common.CommonHooks.onLivingDeath(this, source); }
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                setServerLevel(level); absMoveTo(x, y, z, yaw, pitch);
            }
        };
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        var id = ResourceLocation.fromNamespaceAndPath("heroesevolved", power);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(id).unlock(id));
        PlayerProgressionService.setLevel(p, 5);
        try { var field = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime"); field.setAccessible(true); field.setInt(p, 0); }
        catch (Exception ex) { throw new AssertionError(ex); }
        return p;
    }
    private static LivingEntity enemy(GameTestHelper h, Vec3 pos) {
        var t = EntityType.PILLAGER.create(h.getLevel()); t.setNoAi(true); t.setPos(pos);
        t.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); t.setHealth(100); h.getLevel().addFreshEntity(t); return t;
    }
    private static AbilityUseContext context(ServerPlayer p, String power) { return new AbilityUseContext(p, ResourceLocation.fromNamespaceAndPath("heroesevolved", power), 5, false); }
    private static void clear(ServerPlayer p) { ExpansionSkills.forget(p); com.jayptucker.heroesevolved.cryo.CryoService.releaseEntity(p); }
    @GameTest(template="rewind_empty", batch="unwritten.migration")
    public static void legacySavesRetainPurchasesAndNewTrainingDefaultsToZero(GameTestHelper h) {
        var json = JsonParser.parseString("{\"heroesevolved:quake\":{\"highest_level\":5,\"learned\":[\"quake_0_0\",\"quake_0_1\"],\"slots\":{\"PRIMARY\":\"quake_0_1\"}}}");
        var data = SkillTreeData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(); var b = data.build("heroesevolved:quake");
        h.assertTrue(b.training() == 0 && b.highestLevel() == 15 && b.earned() == com.jayptucker.heroesevolved.progression.PowerLevels.points(15)
                && SkillCatalog.spent("quake", b) == 3, "A legacy Level 5 is Power Level 15: purchases kept, the new points added");
        h.assertTrue(SkillCatalog.find("quake", b.slots().get("PRIMARY")).orElseThrow().active(), "Legacy equipped ID still resolves");
        var core = SkillCatalog.nodes("quake").stream().filter(n -> !n.signature()).toList();
        h.assertTrue(core.size() == 18 && core.stream().mapToInt(SkillCatalog.Node::tier).max().orElse(0) == 5,
                "Expanded tree has two pages and stable old IDs (its signature sits beside them)"); h.succeed();
    }
    @GameTest(template="rewind_empty", batch="unwritten.capstones")
    public static void namedPrerequisitesCapstonesAndRespecializationAreEnforced(GameTestHelper h) {
        var p = player(h, "quake"); var power = ResourceLocation.fromNamespaceAndPath("heroesevolved", "quake");
        try {
            com.jayptucker.heroesevolved.skills.ClassTestSupport.chooseClass(h, p);
            h.assertTrue(!SkillTreeService.purchase(p, "quake_fault_script"), "Named action needs its explicit parent");
            for (String id : List.of("quake_0_0", "quake_fault_script", "quake_liquefaction")) h.assertTrue(SkillTreeService.purchase(p, id), "Advanced path purchase " + id);
            // 1.2: capstones open at Power Level 18, past the tiers, and Evolving (20) opens a second.
            h.assertTrue(!SkillTreeService.purchase(p, "quake_undertow"), "A capstone waits for Level 18 at Level 15");
            PlayerProgressionService.setPowerLevel(p, 18);
            h.assertTrue(PlayerProgressionService.getLevel(p) == 5 && SkillTreeService.purchase(p, "quake_undertow"), "At 18 (still tier 5) the capstone is bought");
            SkillTreeService.awardTraining(p); SkillTreeService.awardTraining(p); SkillTreeService.awardTraining(p);
            for (String id : List.of("quake_1_0", "quake_counterforce", "quake_shake_loose")) h.assertTrue(SkillTreeService.purchase(p, id), "Second branch purchase");
            h.assertTrue(!SkillTreeService.purchase(p, "quake_stolen_thunder"), "Only one capstone before Evolving");
            PlayerProgressionService.setPowerLevel(p, 20);
            h.assertTrue(SkillTreeService.purchase(p, "quake_stolen_thunder"), "Evolving opens a second capstone");
            h.assertTrue(SkillCatalog.capstones(20) == 2 && SkillCatalog.capstones(19) == 1, "Two at most, Evolved");
            int earned = SkillTreeService.build(p, power).earned();
            h.assertTrue(SkillTreeService.respecialize(p) && SkillTreeService.build(p, power).earned() == earned && SkillTreeService.build(p, power).learned().stream().allMatch(id -> SkillCatalog.find("quake", id).map(SkillCatalog.Node::style).orElse(false)),
                    "Respecialization refunds purchases without minting points, and keeps only the class");
            p.setData(ModDataAttachments.PLAYER_COMBAT, new com.jayptucker.heroesevolved.combat.PlayerCombatData(p.level().getGameTime()));
            h.assertTrue(!SkillTreeService.respecialize(p), "Cannot respecialize immediately after damage"); h.succeed();
        } finally { clear(p); }
    }
    @GameTest(template="rewind_empty", batch="unwritten.circuit")
    public static void circuitsFollowMaterialsAndHaveAFixedWorkBound(GameTestHelper h) {
        BlockPos start = h.absolutePos(new BlockPos(1, 2, 1));
        for (int i = 0; i < 6; i++) h.getLevel().setBlock(start.east(i), Blocks.COPPER_BLOCK.defaultBlockState(), 2);
        h.getLevel().setBlock(start.east(7), Blocks.COPPER_BLOCK.defaultBlockState(), 2);
        h.assertTrue(com.jayptucker.heroesevolved.electro.Conduction.network(h.getLevel(), start).blocks().size() == 6, "Ordinary circuit cannot cross an air gap");
        h.assertTrue(com.jayptucker.heroesevolved.electro.Conduction.network(h.getLevel(), start, true).blocks().size() == 7, "Copper Choir's circuit leaps one air block");
        h.assertTrue(com.jayptucker.heroesevolved.electro.Conduction.network(h.getLevel(), start.below()).blocks().isEmpty(), "Non-conductive ground is not a circuit");
        for (int x = 0; x < 20; x++) for (int z = 0; z < 10; z++) h.getLevel().setBlock(start.offset(x, 0, z), Blocks.COPPER_BLOCK.defaultBlockState(), 2);
        h.assertTrue(com.jayptucker.heroesevolved.electro.Conduction.network(h.getLevel(), start).blocks().size() == com.jayptucker.heroesevolved.electro.ElectroGeometry.SURGE_MOST_BLOCKS,
                "A large connected network stops at its conductor budget"); h.succeed();
    }
    @GameTest(template="rewind_empty", batch="unwritten.reactions")
    public static void frozenReactionsConsumeTheSetupAndCannotRepeat(GameTestHelper h) {
        var p = player(h, "quake"); var first = enemy(h, p.position().add(0, 0, 3)); var second = enemy(h, first.position().add(0, 0, 2));
        try {
            com.jayptucker.heroesevolved.cryo.CryoService.freezeSolid(first, 100, null);
            h.assertTrue(PowerReactions.quake(p, first) && second.getHealth() < 100, "Brittle fan damages a real enemy behind its frozen origin");
            h.assertTrue(!PowerReactions.quake(p, first), "Consuming the frozen setup prevents recursive or repeated reactions");
            var third = enemy(h, p.position().add(2, 0, 3));
            try { com.jayptucker.heroesevolved.cryo.CryoService.freezeSolid(third, 100, null); second.invulnerableTime = 0; float before = second.getHealth();
                h.assertTrue(PowerReactions.electric(p, third) && second.getHealth() < before, "Frozen conductors release a bounded electrical arc");
            } finally { third.discard(); }
            h.succeed();
        } finally { first.discard(); second.discard(); clear(p); }
    }
    @GameTest(template="rewind_empty", batch="unwritten.fault", timeoutTicks=160)
    public static void faultHasARealDelayAndDamagesAnEnemyOnce(GameTestHelper h) {
        var p = player(h, "quake"); p.setYRot(0); var t = enemy(h, p.position().add(0, -1, 4));
        h.assertTrue(ExpansionSkills.activate(context(p, "quake"), "fault_script"), "Fault should find nearby supported ground");
        h.runAfterDelay(20, () -> h.assertTrue(t.getHealth() == 100, "Fault is visibly armed before damage"));
        // Nearby tests can pause entity ticks (a time stop), so wait for the wave, then make sure it hit only once.
        h.runAfterDelay(60, () -> h.succeedWhen(() -> {
            h.assertTrue(t.getHealth() <= 94, "The wave arrives");
            h.assertTrue(t.getHealth() == 94, "One wave hits the same enemy once");
            t.discard(); clear(p);
        }));
    }
    @GameTest(template="rewind_empty", batch="unwritten.cocoon", timeoutTicks=100)
    public static void preservationRestrictsActionsReducesDamageAndReleasesNormally(GameTestHelper h) {
        var p = player(h, "cryokinesis"); p.setShiftKeyDown(true); p.setHealth(10);
        h.assertTrue(ExpansionSkills.activate(context(p, "cryokinesis"), "stillheart"), "Self preservation should activate even though the caster resists ordinary freezing");
        h.assertTrue(!PowerRules.canAct(p) && ExpansionSkills.preserved(p), "Preserved players cannot use abilities");
        p.hurt(p.damageSources().generic(), 10);
        h.assertTrue(p.getHealth() >= 7.9F && p.getHealth() < 10, "Cocoon reduces rather than cancels ordinary damage");
        h.runAfterDelay(70, () -> { try { h.assertTrue(!ExpansionSkills.preserved(p) && PowerRules.canAct(p) && p.getHealth() >= 9.9, "Cocoon opens, heals and restores actions"); h.succeed(); } finally { clear(p); } });
    }
    @GameTest(template="rewind_empty", batch="unwritten.painting")
    public static void theLastSignalCanvasIsALockedShareableMap(GameTestHelper h) {
        var p = player(h, "telepathy");
        p.getInventory().clearContent();
        PropheticPainting.giveSignal(p);
        var stack = net.minecraft.world.item.ItemStack.EMPTY;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++)
            if (p.getInventory().getItem(i).is(net.minecraft.world.item.Items.FILLED_MAP)) stack = p.getInventory().getItem(i);
        h.assertTrue(!stack.isEmpty(), "The Last Signal canvas is handed over");
        var map = net.minecraft.world.item.MapItem.getSavedData(stack, p.getServer().overworld());
        h.assertTrue(map != null && map.locked && map.colors.length == 16384, "The canvas is a real locked map with persistent pixel data");
        h.assertTrue(!Arrays.equals(PropheticPainting.image(false), PropheticPainting.image(true)), "Saving the sleepers changes the picture");
        p.getInventory().clearContent(); h.succeed();
    }
    @GameTest(template="rewind_empty", batch="unwritten.incident_save")
    public static void discoveriesAndLeftoverReturnTicketsSurviveARestart(GameTestHelper h) {
        var d = new FacilityData(); UUID id = UUID.randomUUID();
        d.visitors.put(id, new FacilityData.ReturnPoint(ResourceLocation.parse("minecraft:overworld"), 12, 70, -40, 15, 20));
        h.assertTrue(d.discover(id, "rime_circuit") && !d.discover(id, "rime_circuit"), "A discovery can be rewarded once only");
        var copy = FacilityData.load(d.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertTrue(copy.visitors.equals(d.visitors) && copy.discovered(id, "rime_circuit"), "Restart keeps discoveries and the way home");
        h.succeed();
    }
    @GameTest(template="rewind_empty", batch="unwritten.retired")
    public static void aSaveLeftInTheRetiredAnnexComesHomeByItsTicket(GameTestHelper h) {
        var p = player(h, "telepathy"); var server = p.getServer(); var d = FacilityData.get(server);
        var annex = server.getLevel(com.jayptucker.heroesevolved.story.RetiredEpisodes.ANNEX);
        h.assertTrue(annex != null, "The retired annex's dimension still loads, so such a save lands there");
        Vec3 origin = p.position();
        d.visitors.put(p.getUUID(), new FacilityData.ReturnPoint(p.level().dimension().location(), origin.x, origin.y, origin.z, 0, 0));
        p.teleportTo(annex, 14.5, 65, 3.5, 0, 0);
        h.assertTrue(com.jayptucker.heroesevolved.story.RetiredEpisodes.recover(p), "Someone inside is taken home");
        h.assertTrue(!com.jayptucker.heroesevolved.story.RetiredEpisodes.inside(p.level()) && p.position().distanceToSqr(origin) < .01,
                "By the ticket saved before they crossed");
        h.assertTrue(!d.visitors.containsKey(p.getUUID()) && !com.jayptucker.heroesevolved.story.RetiredEpisodes.recover(p), "The ticket is spent once");
        clear(p); h.succeed();
    }
}
