package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.combat.BossLives;
import com.jayptucker.heroesevolved.combat.BossLives.Fight;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.CutsceneSettings;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CastOffPayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.clean;
import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.fight;
import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.heard;
import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.player;
import static com.jayptucker.heroesevolved.endgame.EndBattleGameTests.toSylar;

/**
 * Out of lives in the End's fight (endgame/Spent; docs/the-living-seal.md, "Out of lives"): down on one knee, not dead; and
 * what comes of it once everyone is: thrown home by the Dragon ({@link CastOff}), or Sylar's end ({@link Grasp}).
 */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class SpentGameTests {

    /** Their last life goes the way it does in play: a death, with two behind them. (A FakePlayer never dies by itself: the event is sent for it.) */
    private static void lastDeath(ServerPlayer p) {
        BossLives.set(p, Fight.FINALE, BossLives.MAX - 1);
        p.setHealth(0);
        var death = new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(p, p.damageSources().genericKill());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(death);
        if (!death.isCanceled()) throw new net.minecraft.gametest.framework.GameTestAssertException("The last death in the End is no death");
    }
    private static ServerPlayer friend(GameTestHelper h, EndBattle.Encounter e, double x, double z) {
        ServerPlayer q = player(h, 16);
        q.setPos(x, 66, z);
        e.join(q);
        return q;
    }
    private static void spaceTime(ServerPlayer p) {
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
    }
    private static String told(String key, Object... with) { return Component.translatable(key, with).getString(); }

    @GameTest(template = "rewind_empty", batch = "endgame_spent1", timeoutTicks = 400)
    public static void outOfLivesTheyGoDownOnOneKneeAndNothingTouchesThem(GameTestHelper h) {
        clean(h);
        try {
            var p = player(h, 16);
            var e = fight(h, p);
            var q = friend(h, e, 15.5, 3.5);
            p.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 7));
            // A death with a life left is still a death.
            BossLives.set(q, Fight.FINALE, 1);
            h.assertTrue(!Spent.down(p) && !Spent.down(q) && e.fighters().size() == 2, "Both fight on with a life left");
            var beast = EntityType.ZOMBIE.create(e.level);
            beast.setPos(18.5, 66, .5);
            e.level.addFreshEntity(beast);
            beast.setTarget(p);
            h.assertTrue(beast.getTarget() == p, "Something is after them");
            lastDeath(p);
            h.assertTrue(p.isAlive() && p.getHealth() == p.getMaxHealth() && Spent.down(p) && !com.jayptucker.heroesevolved.asylum.Asylum.fell(p), "No death, no last light: they are down, and whole");
            h.assertTrue(p.getInventory().getItem(20).getCount() == 7, "with everything they carry");
            h.assertTrue(ArmPosePayload.playing(p) == ArmPose.END_SPENT, "on one knee: " + ArmPosePayload.playing(p));
            String said = told("lives.heroesevolved.spent", p.getDisplayName(), 1);
            h.assertTrue(heard(p, said) == 1 && heard(q, said) == 1, "Everyone is told in chat, with how many still stand: " + said);
            h.assertTrue(heard(p, told("lives.heroesevolved.spent.you")) == 1 && heard(q, told("lives.heroesevolved.spent.you")) == 0, "and the one who is down, what it means");
            h.assertTrue(e.fighters().equals(List.of(q)), "The fight counts only who still stands");
            h.assertTrue(beast.getTarget() == null, "What was after them has lost them");
            beast.setTarget(p);
            h.assertTrue(beast.getTarget() != p, "and nothing goes for them again");
            beast.discard();
            p.invulnerableTime = 0;
            h.assertTrue(!p.hurt(e.level.damageSources().mobAttack(e.dragon), 12) && p.getHealth() == p.getMaxHealth(), "Nothing hurts them");
            h.assertTrue(com.jayptucker.heroesevolved.capture.Downed.downed(p), "They have no powers, guns or hands: the one question for that says so");
            Vec3 knelt = p.position();
            p.setPos(knelt.x + 4, knelt.y, knelt.z);
            e.tick();
            h.assertTrue(p.position().distanceTo(knelt) < .1, "They stay where they knelt: " + p.position() + " from " + knelt);
            for (int i = 0; i < Spent.GRACE_OTHERS + 20; i++) e.tick();
            h.assertTrue(e.stage == EndBattle.DRAGON && Spent.down(p), "With somebody standing the fight goes on, however long");
            h.assertTrue(heard(q, said) == 1, "and it is said once");
            // Going and coming back to the same attempt is no way round it.
            e.join(p);
            h.assertTrue(Spent.down(p), "Coming back in, they are still out of lives");
            // A life given back (the console, a rewind) is the one thing that lifts them.
            BossLives.set(p, Fight.FINALE, BossLives.MAX - 1);
            e.tick();
            h.assertTrue(!Spent.down(p) && ArmPosePayload.playing(p) == ArmPose.END_SPENT_UP && e.fighters().size() == 2, "With a life again they get up, and are in the fight");
        } finally { clean(h); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_spent2", timeoutTicks = 400)
    public static void theDragonsFallGetsEveryoneUpWithOneLife(GameTestHelper h) {
        clean(h);
        try {
            var p = player(h, 16);
            var e = fight(h, p);
            var q = friend(h, e, 15.5, 3.5);
            BossLives.set(q, Fight.FINALE, 1);
            lastDeath(p);
            h.assertTrue(Spent.down(p), "One of them is down");
            EndBattle.operatorStart(q, 4);
            h.assertTrue(e.stage == EndBattle.FALL, "The other brings it down: stage " + e.stage);
            e.tick();
            h.assertTrue(!Spent.down(p) && BossLives.left(p, Fight.FINALE) == 1, "Whoever it had put down gets up, with one life for what comes next");
            h.assertTrue(BossLives.left(q, Fight.FINALE) == 2, "Nobody else gains or loses any");
            h.assertTrue(heard(p, told("lives.heroesevolved.spent.up.you")) == 1 && heard(q, told("lives.heroesevolved.spent.up", p.getDisplayName())) == 1, "They are told");
        } finally { clean(h); }
        h.succeed();
    }

    /** Everyone down, one after another: only then, and after a moment, is it over. */
    @GameTest(template = "rewind_empty", batch = "endgame_spent3", timeoutTicks = 400)
    public static void withEveryoneDownTheDragonThrowsThemHome(GameTestHelper h) {
        clean(h);
        try {
            var p = player(h, 16);
            var e = fight(h, p);
            var q = friend(h, e, 15.5, 3.5);
            for (var one : List.of(p, q)) {
                one.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 7));
                one.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
            }
            lastDeath(p);
            for (int i = 0; i < Spent.GRACE * 2; i++) e.tick();
            h.assertTrue(e.stage == EndBattle.DRAGON, "Not while somebody stands");
            lastDeath(q);
            h.assertTrue(heard(p, told("lives.heroesevolved.spent.last", q.getDisplayName(), 0)) == 1, "The last one's line says nobody is left");
            for (int i = 0; i < Spent.GRACE - 2; i++) e.tick();
            h.assertTrue(e.castOff == null, "A moment first");
            for (int i = 0; i < 6; i++) e.tick();
            h.assertTrue(e.castOff != null && CastOff.watching(p) && CastOff.watching(q), "Then it turns on all of them");
            for (int i = 0; i < CastOffGeometry.SET + 2; i++) e.tick();
            h.assertTrue(ArmPosePayload.playing(p) == ArmPose.END_SPENT && p.position().distanceTo(q.position()) < 4, "They are on their knees side by side");
            Vec3 rim = p.position();
            int spent = 0;
            double lowest = 100;
            while (EndBattle.current() == e && spent++ < 1200) {
                e.tick();
                if (p.level() == e.level) lowest = Math.min(lowest, p.getY());
                if (EndBattle.current() == e) h.assertTrue(p.getHealth() == p.getMaxHealth(), "Nothing about it hurts them");
            }
            h.assertTrue(spent > 100 && spent < 700, "It is over in a while: " + spent + " ticks");
            h.assertTrue(lowest < rim.y - 20, "Off the island, and down past it: from " + rim.y + " to " + lowest);
            for (var one : List.of(p, q)) {
                h.assertTrue(one.level().dimension() == Level.OVERWORLD && one.isAlive() && one.getHealth() == one.getMaxHealth(), "They come round at home, whole: " + one.level().dimension().location());
                h.assertTrue(one.getInventory().getItem(20).getCount() == 7 && one.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET), "with everything they carried");
                h.assertTrue(BossLives.left(one, Fight.FINALE) == BossLives.MAX, "and every life");
                h.assertTrue(heard(one, told("lives.heroesevolved.castoff")) == 1, "and are told so");
            }
            h.assertTrue(!EndBattle.active() && e.data.checkpoint != EndBattle.SYLAR && !e.data.completed, "The attempt is over, and nothing is won");
        } finally { clean(h); }
        h.succeed();
    }

    /** Someone with a life left who only stands about at the refuge, or is on their way back from a death, holds it off. */
    @GameTest(template = "rewind_empty", batch = "endgame_spent4", timeoutTicks = 400)
    public static void somebodyWithALifeLeftHoldsItOff(GameTestHelper h) {
        clean(h);
        try {
            var p = player(h, 16);
            var e = fight(h, p);
            var q = friend(h, e, 15.5, 3.5);
            lastDeath(p);
            q.setPos(e.data.refuge.x, e.data.refuge.y, e.data.refuge.z);
            h.assertTrue(EndBattle.sheltered(q) && e.fighters().isEmpty() && Spent.grace(e) == Spent.GRACE_OTHERS, "Someone at the refuge could still go back in: " + Spent.grace(e));
            for (int i = 0; i < Spent.GRACE * 3; i++) e.tick();
            h.assertTrue(e.castOff == null, "so it waits for them");
            lastDeath(q);
            h.assertTrue(Spent.grace(e) == -1 || Spent.grace(e) == Spent.GRACE, "Out of lives wherever they are, they don't count: " + Spent.grace(e));
        } finally { clean(h); }
        h.succeed();
    }

    /** Everyone out of lives before Sylar is his end, by the hand of the one with Space-Time, though they were down too. */
    @GameTest(template = "rewind_empty", batch = "endgame_spent5", timeoutTicks = 600)
    public static void withEveryoneDownSylarLiftsThemAllAndTheSpaceTimeOwnerEndsHim(GameTestHelper h) {
        clean(h);
        try {
            var owner = player(h, 16);
            spaceTime(owner);
            owner.getInventory().setItem(20, new ItemStack(ModItems.HIRO_SWORD.get()));
            var e = fight(h, owner);
            var q = friend(h, e, 15.5, 3.5);
            var r = friend(h, e, 9.5, -3.5);
            toSylar(e);
            e.holdOff(10_000);
            for (var one : List.of(owner, q, r)) lastDeath(one);
            h.assertTrue(e.stage == EndBattle.SYLAR && Spent.all(e).size() == 3, "All three are down before him");
            for (int i = 0; i < Spent.GRACE + 4 && e.stage == EndBattle.SYLAR; i++) e.tick();
            h.assertTrue(e.stage == EndBattle.VICTORY && e.cut != null && e.cut.grasp != null && e.cut.stabber() == owner && e.cut.blink, "It is his end, and the Space-Time owner's to make");
            var grasp = e.cut.grasp;
            h.assertTrue(grasp.held.size() == 3 && e.cut.lead() == GraspGeometry.GRASP, "He has all of them: " + grasp.held);
            for (var one : grasp.held) for (var other : grasp.held)
                if (one != other) h.assertTrue(one.mark().distanceTo(other.mark()) > 1.2, "nobody in anybody else");
            int from = e.stageAge + e.before();
            h.assertTrue(from <= -GraspGeometry.GRASP + 2 && from >= -GraspGeometry.GRASP - 1, "That comes before the blade, all of it: " + from);
            while (e.stageAge + e.before() < -GraspGeometry.GRASP + GraspGeometry.SPEAKS + 4) e.tick();
            h.assertTrue(ArmPosePayload.playing(q) == ArmPose.END_SPENT && ArmPosePayload.playing(owner) == ArmPose.END_SPENT, "On their knees before him, all of them");
            h.assertTrue(!q.hurt(e.level.damageSources().mobAttack(e.sylar), 40) && !e.sylar.isRemoved(), "Nothing hurts them in it");
            while (e.stageAge + e.before() < -GraspGeometry.GRASP + GraspGeometry.UP + 4) e.tick();
            h.assertTrue(ArmPosePayload.playing(q) == ArmPose.END_HUNG && ArmPosePayload.playing(owner) == ArmPose.END_HUNG && Grasp.holds(q) && LastCut.lifted(q), "Then off the ground, in his grip");
            while (e.stageAge + e.before() <= LastCutGeometry.THRUST) e.tick();
            h.assertTrue(owner.position().distanceTo(LastCutGeometry.front(e.cut.ground, e.cut.facing)) < .4, "Until the one with Space-Time is gone out of it, and in front of him: " + owner.position());
            h.assertTrue(owner.getMainHandItem().is(ModItems.HIRO_SWORD.get()), "with Hiro's sword");
            while (e.stageAge + e.before() <= grasp.drops() + GraspGeometry.FALLS + 6) e.tick();
            h.assertTrue(ArmPosePayload.playing(q) == ArmPose.END_SPENT && ArmPosePayload.playing(r) == ArmPose.END_SPENT && !Grasp.holds(q), "Everybody else has dropped back onto a knee");
            h.assertTrue(q.position().distanceTo(grasp.find(q.getId()).mark()) < 1, "where he had them");
            while (e.stageAge + e.before() <= LastCutGeometry.BLAST + 2) e.tick();
            h.assertTrue(BladeWounds.on(owner) && !BladeWounds.on(q), "and from there his death is the one it always was");
            for (int i = 0; i < 3000 && e.stageAge < EndGeometry.HOLE_OPEN - 5; i++) e.tick();
            h.assertTrue(e.stageAge >= EndGeometry.HOLE_OPEN - 5 && EndBattle.current() == e, "to the hole: " + e.stageAge);
            h.assertTrue(BossLives.left(q, Fight.FINALE) == BossLives.MAX && !Spent.down(q), "It counts as a win: nobody is out of lives after it");
        } finally { clean(h); }
        h.succeed();
    }

    /** With no blade among them he has to come apart by himself, and lets them fall when he does. */
    @GameTest(template = "rewind_empty", batch = "endgame_spent6", timeoutTicks = 600)
    public static void withNoSwordAmongThemTheyDropWhenHeCracks(GameTestHelper h) {
        clean(h);
        try {
            var p = player(h, 16);
            var e = fight(h, p);
            var q = friend(h, e, 15.5, 3.5);
            toSylar(e);
            e.holdOff(10_000);
            lastDeath(p);
            lastDeath(q);
            for (int i = 0; i < Spent.GRACE + 4 && e.stage == EndBattle.SYLAR; i++) e.tick();
            h.assertTrue(e.cut != null && e.cut.grasp != null && e.cut.stabber() == null && e.cut.grasp.drops() == LastCutGeometry.BLAST, "Nobody to run him through: he holds them until he bursts");
            while (e.stageAge + e.before() < LastCutGeometry.BLAST - 4) e.tick();
            h.assertTrue(Grasp.holds(p) && Grasp.holds(q), "Still in his hand");
            while (e.stageAge + e.before() <= LastCutGeometry.BLAST + GraspGeometry.FALLS + 6) e.tick();
            h.assertTrue(!Grasp.holds(p) && !Grasp.holds(q) && ArmPosePayload.playing(p) == ArmPose.END_SPENT, "and then on their knees again");
        } finally { clean(h); }
        h.succeed();
    }

    /** A server that shows neither film still has both ends. */
    @GameTest(template = "rewind_empty", batch = "endgame_spent7", timeoutTicks = 400)
    public static void withTheirFilmsOffBothEndsStillCome(GameTestHelper h) {
        clean(h);
        try {
            CutsceneSettings.set(Cutscene.CAST_OFF, false);
            CutsceneSettings.set(Cutscene.GRASP, false);
            var p = player(h, 16);
            var e = fight(h, p);
            lastDeath(p);
            for (int i = 0; i < Spent.GRACE + 6 && EndBattle.current() == e; i++) e.tick();
            h.assertTrue(p.level().dimension() == Level.OVERWORLD && !EndBattle.active() && BossLives.left(p, Fight.FINALE) == BossLives.MAX, "Home at once");
            clean(h);
            p = player(h, 16);
            p.getInventory().add(new ItemStack(Items.IRON_SWORD));
            e = fight(h, p);
            toSylar(e);
            e.holdOff(10_000);
            lastDeath(p);
            for (int i = 0; i < Spent.GRACE + 4 && e.stage == EndBattle.SYLAR; i++) e.tick();
            h.assertTrue(e.stage == EndBattle.VICTORY && e.cut != null && e.cut.grasp == null && e.cut.lead() == 0, "Straight to the last cut");
        } finally {
            CutsceneSettings.defaults();
            clean(h);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_spent8", timeoutTicks = 400)
    public static void theConsolePutsThemDownAndGetsThemUp(GameTestHelper h) {
        clean(h);
        try {
            var p = player(h, 16);
            var server = p.getServer();
            h.assertTrue(AdminEvents.start(server, p, "dragon", 17).contains("No End fight"), "Not with no fight on");
            var e = fight(h, p);
            var q = friend(h, e, 15.5, 3.5);
            h.assertTrue(AdminEvents.start(server, p, "dragon", 17).contains("out of lives") && Spent.down(p) && !Spent.down(q), "One of them goes down");
            var entry = AdminEvents.describe(server, p).stream().filter(x -> x.id().equals("dragon")).findFirst().orElseThrow();
            h.assertTrue(entry.status().contains("1 fighter(s), 1 out of lives on one knee (" + p.getName().getString() + ")"), "and the menu says who: " + entry.status());
            h.assertTrue(AdminEvents.start(server, p, "dragon", 17).contains("gets up"), "The same button gets them up");
            e.tick();
            h.assertTrue(!Spent.down(p) && BossLives.left(p, Fight.FINALE) == BossLives.MAX, "with every life");
            BossLives.set(q, Fight.FINALE, BossLives.MAX - 1);
            h.assertTrue(AdminEvents.start(server, p, "lives", 3).contains("one knee") && Spent.down(p), "Last light, in this fight, is a knee on the ground");
            AdminEvents.start(server, p, "lives", 2);
            h.assertTrue(AdminEvents.start(server, p, "dragon", 18).contains("2 player(s)") && Spent.all(e).size() == 2, "Everyone at once");
            for (int i = 0; i < Spent.GRACE + 6; i++) e.tick();
            h.assertTrue(e.castOff != null && EndBattle.status(server).contains("throwing them off the End"), "which it answers, and the menu says so: " + EndBattle.status(server));
            AdminEvents.cancel(server, p, "dragon");
            h.assertTrue(!EndBattle.active() && !CastOff.watching(p) && p.level() == e.level, "Called off in the middle, nobody is thrown anywhere");
        } finally { clean(h); }
        h.succeed();
    }

    /** Single player never encodes a packet. */
    @GameTest(template = "rewind_empty")
    public static void theDragonsFilmReachesARealClientWhole(GameTestHelper h) {
        for (var sent : List.of(new CastOffPayload(9_000_000_123L, new Vec3(1, 2, 3), new Vec3(0, 0, -1), 12, 170, List.of(3, 5), List.of(new Vec3(1, 2, 3), new Vec3(3, 2, 3))), CastOffPayload.HOME, CastOffPayload.STOP)) {
            var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
            CastOffPayload.STREAM_CODEC.encode(buffer, sent);
            h.assertTrue(CastOffPayload.STREAM_CODEC.decode(buffer).equals(sent) && buffer.readableBytes() == 0, "Whole, and nothing left over: " + sent);
        }
        h.succeed();
    }

    /** What both the server and the films go by. */
    @GameTest(template = "rewind_empty")
    public static void theyHangAndFallAsDrawn(GameTestHelper h) {
        for (boolean stabbed : new boolean[]{true, false}) for (int who = 0; who < 40; who++) {
            int drops = GraspGeometry.drops(stabbed);
            double was = 0, most = 0;
            for (int t = -GraspGeometry.GRASP; t < drops + GraspGeometry.FALLS + 4; t++) {
                double up = GraspGeometry.up(who, t, drops);
                h.assertTrue(up >= 0 && Math.abs(up - was) < .75, "Never under the ground, and never a jump: " + was + " to " + up + " at " + t);
                if (t < GraspGeometry.HOIST - GraspGeometry.GRASP) h.assertTrue(up == 0, "On the ground until he lifts them");
                if (t > GraspGeometry.UP - GraspGeometry.GRASP && t < drops) h.assertTrue(up > 1.2 && up < 2.3, "then clear of it: " + up);
                most = Math.max(most, up);
                was = up;
            }
            h.assertTrue(was == 0 && most > 1.4, "and back down");
        }
        // Off the rim, and never through the island on the way.
        Vec3 in = new Vec3(0, 0, -1), at = new Vec3(0, 60, 100);
        for (int count = 1; count <= 8; count++) for (int slot = 0; slot < count; slot++) for (float x = 0; x < CastOffGeometry.HOME; x++) {
            Vec3 mark = CastOffGeometry.mark(at, in, slot, count), now = CastOffGeometry.thrown(mark, in, slot, count, x);
            if (now.z < at.z + CastOffGeometry.FROM_RIM + 2) h.assertTrue(now.y >= mark.y - .01, "Over the ground they knelt on until they are past the rim: " + now + " at " + x);
        }
        Vec3 last = CastOffGeometry.thrown(at, in, 0, 1, CastOffGeometry.DARK);
        h.assertTrue(last.y < at.y - 40 && last.z > at.z + 30, "and gone, by the time it is dark: " + last);
        // His lines are typed out before what they lead to.
        int first = DialogueTiming.ticks(told("endgame.heroesevolved.grasp.0")), second = DialogueTiming.ticks(told("endgame.heroesevolved.grasp.1"));
        h.assertTrue(GraspGeometry.SPEAKS + first <= GraspGeometry.RAISES + 2, "His first line is said as his hand comes up: " + first);
        h.assertTrue(GraspGeometry.ASKS + second <= GraspGeometry.GRASP + LastCutGeometry.BLINK_OUT, "and his question asked before he is answered: " + second);
        h.succeed();
    }
}
