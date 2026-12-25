package com.jayptucker.heroesevolved.asylum;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.combat.BossLives;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Lives in the great fights and the Asylum they run out into (Trello #257). */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class AsylumGameTests {

    private static ServerPlayer player(GameTestHelper h) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "AsylumTester");
        ServerPlayer p = new FakePlayer(h.getLevel(), profile) {
            @Override public boolean isInvulnerableTo(DamageSource s) { return false; }
            @Override public void teleportTo(ServerLevel l, double x, double y, double z, float yaw, float pitch) {
                super.teleportTo(l, x, y, z, yaw, pitch);
                absMoveTo(x, y, z, yaw, pitch);
            }
            @Override public void teleportTo(double x, double y, double z) { absMoveTo(x, y, z, getYRot(), getXRot()); }
        };
        try {
            Connection connection = new Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
            Field channel = Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            channel.set(connection, new EmbeddedChannel());
            p.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(p.getServer(), connection, p,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false)) {
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {}
            };
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 4))));
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.PYROKINESIS_ID));
        PlayerProgressionService.setPowerLevel(p, 8);
        return p;
    }

    private static void fresh(GameTestHelper h) {
        h.getLevel().getServer().overworld().getDataStorage().set("heroesevolved_asylum", new AsylumData());
    }

    @GameTest(template = "rewind_empty", batch = "asylum")
    public static void theBlueprintMarksEveryRoom(GameTestHelper h) {
        for (int n = 1; n <= Asylum.VEILS; n++) h.assertTrue(Asylum.marks("veil:" + n).size() == 9, "Veil " + n + " is three by three");
        for (int i = 0; i < Asylum.BELLS; i++) h.assertTrue(Asylum.marks("bell:" + i).size() == 1, "Bell " + i);
        for (int i = 0; i < 5; i++) {
            BlockPos lever = Asylum.mark("lever:" + i), lamp = Asylum.mark("lamp:" + i), shown = Asylum.mark("shown:" + i);
            h.assertTrue(lever.getZ() == shown.getZ() && lamp.getZ() == shown.getZ(), "Lever, lamp and pattern " + i + " in one row across the room");
            h.assertTrue(lamp.getX() > lever.getX() + 1 && shown.getX() < 0, "Lamps east past their levers, pattern west");
        }
        for (int i = 0; i < 4; i++) h.assertTrue(Asylum.marks("plate:" + i).size() == 1, "Plate " + i);
        int[] tiles = Asylum.box("tile");
        h.assertTrue(Asylum.marks("tile").size() == (tiles[1] - tiles[0] + 1) * (tiles[3] - tiles[2] + 1), "The Lit Path is a whole rectangle");
        int[] maze = Asylum.box("maze");
        h.assertTrue(maze[0] % 2 == 0 && maze[1] % 2 == 0 && (maze[3] - maze[2]) % 2 == 0 && maze[0] == -maze[1],
                "The maze's halls fall on even offsets, centred on the anchor");
        h.assertTrue(Asylum.mark("landing").getZ() > Asylum.mark("stone:4").getZ(), "The Leap's far edge is past its last stone");
        h.assertTrue(Asylum.marks("light").size() == 9, "The light is three by three");
        h.assertTrue(Asylum.mark("door:west").getX() < 0 && Asylum.mark("door:east").getX() > 0, "Pale door west, dark door east");
        for (String s : Asylum.SPAWNS) h.assertTrue(Asylum.marks(s).size() == 1, s);
        for (int n = 0; n <= Asylum.THROUGH; n++) h.assertTrue(Asylum.marks("hiro:" + n).size() == 1, "hiro:" + n);
        for (String g : List.of("riddle", "light", "dark")) h.assertTrue(Asylum.marks("guide:" + g).size() == 1, "guide:" + g);
        for (int n = 1; n <= Asylum.VEILS; n++)
            h.assertTrue(Asylum.inRoom(Asylum.mark(Asylum.SPAWNS[n]), n), Asylum.SPAWNS[n] + " is inside trial " + n);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "asylum")
    public static void everySeedMakesFairPuzzles(GameTestHelper h) {
        int[] tiles = Asylum.box("tile"), box = Asylum.box("maze");
        for (long seed = 0; seed < 400; seed++) {
            AsylumData.Stay stay = new AsylumData().begin(UUID.randomUUID(), "WITHER", seed * 7919L, GameType.SURVIVAL);
            int[] tune = Asylum.tune(stay);
            h.assertTrue(tune.length == Asylum.ROUND_NOTES[Asylum.ROUND_NOTES.length - 1], "The tune is as long as the last round");
            for (int i = 1; i < tune.length; i++) h.assertTrue(tune[i] != tune[i - 1], "No bell rings twice running");
            int lamps = Asylum.lamps(stay), answer = Asylum.answer(lamps);
            h.assertTrue(answer >= 0 && Asylum.lit(answer) == lamps, "Every pattern can be lit: " + lamps);
            h.assertTrue(Integer.bitCount(answer) >= Asylum.LAMP_PULLS, "No pattern is too easy: " + lamps);
            var path = Asylum.path(stay);
            h.assertTrue(path.getFirst()[1] == tiles[2] && path.getLast()[1] == tiles[3], "The path crosses the whole floor");
            Set<Long> seen = new HashSet<>();
            for (int i = 0; i < path.size(); i++) {
                int[] c = path.get(i);
                h.assertTrue(c[0] >= tiles[0] && c[0] <= tiles[1], "In bounds");
                h.assertTrue(seen.add(Asylum.cell(c[0], c[1])), "No stone twice");
                if (i > 0) {
                    int[] b = path.get(i - 1);
                    h.assertTrue(Math.abs(c[0] - b[0]) + Math.abs(c[1] - b[1]) == 1, "Each stone touches the last side to side");
                }
            }
            // The maze: every hall reached, and the way through from the near middle to the far middle.
            Set<Long> open = Asylum.maze(stay);
            for (int x = box[0]; x <= box[1]; x += 2)
                for (int z = box[2]; z <= box[3]; z += 2) h.assertTrue(open.contains(Asylum.cell(x, z)), "Every hall is reached");
            Set<Long> reached = new HashSet<>(List.of(Asylum.cell(0, box[2])));
            java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>(List.of(new int[] {0, box[2]}));
            while (!queue.isEmpty()) {
                int[] c = queue.poll();
                for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    long next = Asylum.cell(c[0] + d[0], c[1] + d[1]);
                    if (open.contains(next) && reached.add(next)) queue.add(new int[] {c[0] + d[0], c[1] + d[1]});
                }
            }
            h.assertTrue(reached.contains(Asylum.cell(0, box[3])), "There is a way through the maze");
            h.assertTrue(Asylum.riddleAnswer(stay) >= 0 && Asylum.riddleAnswer(stay) < 4, "The riddle has an answer");
        }
        h.succeed();
    }

    private static BlockPos offset(ServerPlayer p, AsylumData.Stay stay) { return p.blockPosition().subtract(Asylum.base(stay.slot)); }

    private static void stand(ServerPlayer p, AsylumData.Stay stay, BlockPos offset) {
        BlockPos at = Asylum.at(stay, offset);
        p.teleportTo(at.getX() + .5, at.getY() + 1, at.getZ() + .5);
        p.setOnGround(true);
    }

    @GameTest(template = "rewind_empty", batch = "asylum", timeoutTicks = 600)
    public static void theLastLifeLeadsThroughTheAsylumAndHomeWithNothing(GameTestHelper h) {
        fresh(h);
        ServerPlayer p = player(h);
        p.getInventory().add(new ItemStack(Items.DIAMOND, 3));
        BossLives.restore(p);
        h.assertFalse(BossLives.fall(p, BossLives.Fight.WITHER), "First life lost, not the last");
        h.assertFalse(BossLives.fall(p, BossLives.Fight.WITHER), "Second life lost");
        h.assertTrue(BossLives.left(p, BossLives.Fight.WITHER) == 1 && BossLives.left(p, BossLives.Fight.FINALE) == 3, "Lives count per fight");
        h.assertTrue(BossLives.fall(p, BossLives.Fight.WITHER), "The third is the last: the death is cancelled");
        h.assertTrue(Asylum.staying(p), "On the way to the Asylum");
        // The wing's people come in with its held chunks, the far ones last: wait until all three can be found.
        h.startSequence().thenWaitUntil(() -> {
            AsylumData.Stay stay = AsylumData.get(p.getServer()).stay(p.getUUID());
            h.assertTrue(Asylum.inside(p) && stay != null, "Woke in the Asylum");
            for (String who : List.of(Asylum.HIRO, Asylum.WHITE, Asylum.BLACK))
                h.assertTrue(Asylum.person(p.serverLevel(), stay, who) != null, who + " is there");
        }).thenExecute(() -> {
            h.assertTrue(Asylum.inside(p), "Woke in the Asylum");
            h.assertTrue(p.gameMode.getGameModeForPlayer() == GameType.ADVENTURE, "Adventure mode inside");
            h.assertTrue(Dampening.dampened(p), "No power answers there");
            AsylumData.Stay stay = AsylumData.get(p.getServer()).stay(p.getUUID());
            h.assertTrue(stay != null && stay.opened <= 1, "A stay, at most the waking room open (Hiro greets after 2 s)");
            ServerLevel asylum = p.serverLevel();
            Dialogue.quit(p);
            h.assertTrue(asylum.getBlockState(Asylum.at(stay, Asylum.mark("bell:3"))).getBlock() instanceof BellBlock, "The wing is built");
            h.assertTrue(Asylum.person(asylum, stay, Asylum.HIRO) instanceof CivilianEntity hiro && hiro.look() == CivilianEntity.HIRO, "Hiro waits");
            CivilianEntity black = Asylum.person(asylum, stay, Asylum.BLACK);
            h.assertTrue(Asylum.person(asylum, stay, Asylum.WHITE) != null && black != null, "Both guides");
            h.assertTrue(black.blockPosition().equals(Asylum.at(stay, Asylum.mark("guide:riddle")).above()), "The one in black waits at the Riddle");

            // I. The Bells: three rounds, each longer; a wrong bell starts the round over.
            Asylum.open(asylum, p, stay, 1);
            h.assertTrue(asylum.getBlockState(Asylum.at(stay, Asylum.mark("veil:1"))).isAir(), "The first veil melted");
            Asylum.Live live = new Asylum.Live();
            int[] tune = Asylum.tune(stay);
            Asylum.rung(asylum, p, stay, live, (tune[0] + 1) % Asylum.BELLS);
            h.assertTrue(live.heard == 0 && stay.opened == 1, "A wrong bell starts the round over");
            for (int round = 0; round < Asylum.ROUND_NOTES.length; round++) {
                h.assertTrue(live.round == round, "Round " + round);
                for (int i = 0; i < Asylum.ROUND_NOTES[round]; i++) Asylum.rung(asylum, p, stay, live, tune[i]);
                if (round < Asylum.ROUND_NOTES.length - 1) h.assertTrue(stay.opened == 1, "One round isn't the whole trial");
            }
            h.assertTrue(stay.opened == 2, "Three rounds rung back open the Lamps");

            // II. The Lamps: each lever flips its lamp and those beside it.
            h.assertTrue(Asylum.lampsLit(asylum, stay) == 0, "The lamps start dark");
            Asylum.pull(asylum, p, stay, 2);
            h.assertTrue(Asylum.lampsLit(asylum, stay) == 0b01110, "The middle lever lights three lamps");
            Asylum.pull(asylum, p, stay, 0);
            h.assertTrue(Asylum.lampsLit(asylum, stay) == 0b01101, "The end lever flips two");
            Asylum.pull(asylum, p, stay, 0);
            Asylum.pull(asylum, p, stay, 2);
            h.assertTrue(Asylum.lampsLit(asylum, stay) == 0 && stay.opened == 2, "Pulled twice is undone");
            int answer = Asylum.answer(Asylum.lamps(stay));
            for (int i = 0; i < 5; i++) if ((answer >> i & 1) == 1) Asylum.pull(asylum, p, stay, i);
            h.assertTrue(stay.opened == 3, "The pattern lit opens the Lit Path");

            // III. The Lit Path: a wrong stone sends you back; the far edge opens the Leap.
            int[] tiles = Asylum.box("tile");
            int wrongX = tiles[0];
            while (Asylum.onPath(stay, wrongX, tiles[2])) wrongX++;
            stand(p, stay, new BlockPos(wrongX, 0, tiles[2]));
            Asylum.path(asylum, p, stay, live, offset(p, stay));
            h.assertTrue(p.blockPosition().equals(Asylum.at(stay, Asylum.mark("spawn:path")).above()), "A wrong stone puts you back at the edge");
            stand(p, stay, new BlockPos(0, 0, tiles[3] + 1));
            Asylum.path(asylum, p, stay, live, offset(p, stay));
            h.assertTrue(stay.opened == 4, "Across the path opens the Leap");

            // IV. The Leap: the pit gives you back; the far edge opens the Weights.
            BlockPos pit = Asylum.at(stay, Asylum.mark("pit"));
            h.assertTrue(asylum.getBlockState(pit.above()).isAir() && asylum.getBlockState(pit.above(2)).isAir(), "The pit is two deep");
            p.teleportTo(pit.getX() + .5, pit.getY() + 1, pit.getZ() + .5);
            Asylum.leap(asylum, p, stay, offset(p, stay));
            h.assertTrue(p.blockPosition().equals(Asylum.at(stay, Asylum.mark("spawn:leap")).above()) && stay.opened == 4, "A fall puts you back at the edge");
            stand(p, stay, Asylum.mark("landing"));
            Asylum.leap(asylum, p, stay, offset(p, stay));
            h.assertTrue(stay.opened == 5, "The far edge opens the Weights");

            // V. The Weights: the chest is a weight short for someone who carries something, and the room gives back what's put down.
            h.assertFalse(Asylum.platesHeld(asylum, stay), "No weights, no veil");
            int weights = 0;
            if (asylum.getBlockEntity(Asylum.at(stay, Asylum.mark("supply"))) instanceof ChestBlockEntity chest)
                for (int i = 0; i < chest.getContainerSize(); i++) if (Asylum.isWeight(chest.getItem(i))) weights += chest.getItem(i).getCount();
            h.assertTrue(weights == 2, "Two weights for four plates and one of you: " + weights);
            BlockPos plate = Asylum.at(stay, Asylum.mark("plate:0"));
            ItemEntity mine = new ItemEntity(asylum, plate.getX() + .5, plate.getY() + .2, plate.getZ() + .5, new ItemStack(Items.DIAMOND));
            ItemEntity theirs = new ItemEntity(asylum, plate.getX() + .5, plate.getY() + .2, plate.getZ() + .5, Asylum.weight());
            asylum.addFreshEntity(mine);
            asylum.addFreshEntity(theirs);
            stand(p, stay, Asylum.mark("spawn:weights"));
            Asylum.open(asylum, p, stay, 6);
            h.assertTrue(theirs.isRemoved(), "The room's own stone goes");
            h.assertTrue(!mine.isRemoved() && mine.distanceTo(p) < 1, "What was put down comes back to its owner");
            mine.discard();

            // VI. The Unlit Maze: carved for this stay, blind inside, open at the far middle.
            int[] maze = Asylum.box("maze");
            h.assertTrue(asylum.getBlockState(Asylum.at(stay, new BlockPos(0, 1, maze[2]))).isAir(), "The way in is carved");
            h.assertTrue(asylum.getBlockState(Asylum.at(stay, new BlockPos(1, 1, maze[2] + 1))).is(Blocks.QUARTZ_BRICKS), "A corner between halls stays solid");
            stand(p, stay, new BlockPos(0, 0, maze[2]));
            Asylum.maze(asylum, p, stay, live, offset(p, stay));
            h.assertTrue(p.hasEffect(MobEffects.BLINDNESS), "Nothing to see by inside");
            stand(p, stay, new BlockPos(0, 0, maze[3]));
            Asylum.maze(asylum, p, stay, live, offset(p, stay));
            h.assertTrue(stay.opened == 7 && !p.hasEffect(MobEffects.BLINDNESS), "Out the far side: the Riddle, and sight again");

            // VII. The Riddle: wrong earns a wait and another riddle; right sends him on to the doors.
            int first = Asylum.riddleAnswer(stay);
            Asylum.Live asked = new Asylum.Live();
            Asylum.ask(asylum, p, stay, asked, black);
            h.assertTrue(Dialogue.of(p) != null && Dialogue.advance(p), "He asks");
            h.assertTrue(Dialogue.choose(p, (first + 1) % 4), "A wrong answer");
            Dialogue.finish(p);
            h.assertTrue(stay.riddles == 1 && asked.riddleWait > 0 && stay.opened == 7, "Wrong: a wait and the next riddle");
            Asylum.ask(asylum, p, stay, asked, black);
            Dialogue.finish(p);
            h.assertTrue(stay.opened == 7, "Asking while he makes you wait gets nothing");
            asked.riddleWait = 0;
            Asylum.ask(asylum, p, stay, asked, black);
            Dialogue.advance(p);
            h.assertTrue(Dialogue.choose(p, Asylum.riddleAnswer(stay)), "The right answer");
            Dialogue.finish(p);
            h.assertTrue(stay.opened == 8, "Right: the doors");
            h.assertTrue(black.blockPosition().equals(Asylum.at(stay, Asylum.mark("guide:dark")).above()), "He's at the doors before you");

            // VIII. The Two Doors: the wrong one sends you back and shuffles them; the right one lets you through.
            BlockPos wrongDoor = Asylum.at(stay, Asylum.mark(stay.westRight ? "door:east" : "door:west")).south();
            p.teleportTo(wrongDoor.getX() + .5, wrongDoor.getY(), wrongDoor.getZ() + .5);
            int shuffles = stay.shuffles;
            Asylum.doors(asylum, p, stay, offset(p, stay));
            h.assertTrue(stay.opened == 8 && stay.shuffles == shuffles + 1, "Wrong door: back, and shuffled");
            BlockPos rightDoor = Asylum.at(stay, Asylum.mark(stay.westRight ? "door:west" : "door:east")).south();
            p.teleportTo(rightDoor.getX() + .5, rightDoor.getY(), rightDoor.getZ() + .5);
            Asylum.doors(asylum, p, stay, offset(p, stay));
            h.assertTrue(stay.opened == Asylum.THROUGH, "The right door lets you through");
            // Into the light.
            BlockPos light = Asylum.at(stay, Asylum.marks("light").get(4));
            p.teleportTo(light.getX() + .5, light.getY() + 1, light.getZ() + .5);
        }).thenExecuteAfter(Asylum.LIGHT_TICKS + 10, () -> {
            h.assertFalse(Asylum.inside(p), "The light sent them home");
            h.assertFalse(Asylum.staying(p), "The stay is over");
            h.assertTrue(PlayerAbilityService.getData(p).assignedPower().isEmpty(), "No power came home");
            h.assertTrue(PlayerProgressionService.getPowerLevel(p) <= 1, "Power Level gone");
            h.assertTrue(p.getInventory().countItem(Items.DIAMOND) == 3, "What they carried, they kept");
            h.assertTrue(BossLives.left(p, BossLives.Fight.WITHER) == BossLives.MAX, "Lives are whole again");
            h.assertTrue(p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "Back to survival");
            p.discard();
        }).thenSucceed();
    }

    // Its own batch: both walk-throughs reset the stays, so side by side they would build the same wing.
    @GameTest(template = "rewind_empty", batch = "asylum_admin", timeoutTicks = 100)
    public static void theAdminCanLetSomeoneOutWhole(GameTestHelper h) {
        fresh(h);
        ServerPlayer p = player(h);
        BossLives.lastLight(p, BossLives.Fight.WITHER);
        // A second blow in the same tick, before they wake there: nothing more is taken, and they aren't left at no health.
        p.setHealth(0);
        LivingDeathEvent again = new LivingDeathEvent(p, p.damageSources().genericKill());
        BossLives.died(again);
        h.assertTrue(again.isCanceled() && p.getHealth() == p.getMaxHealth(), "On the way in, a death is cancelled and healed");
        h.runAfterDelay(2, () -> {
            h.assertTrue(Asylum.inside(p), "In the Asylum");
            // /kill inside: no death, whole again at the start of the room, still carrying all they carried.
            AsylumData.Stay stay = AsylumData.get(p.getServer()).stay(p.getUUID());
            p.getInventory().add(new ItemStack(Items.DIAMOND, 2));
            stand(p, stay, Asylum.mark("spawn:bells"));
            p.setHealth(0);
            LivingDeathEvent killed = new LivingDeathEvent(p, p.damageSources().genericKill());
            BossLives.died(killed);
            h.assertTrue(killed.isCanceled() && p.getHealth() == p.getMaxHealth(), "A death in the Asylum is cancelled and healed");
            h.assertTrue(p.blockPosition().equals(Asylum.at(stay, Asylum.mark(Asylum.SPAWNS[Math.min(stay.opened, Asylum.THROUGH)])).above()),
                    "...and they're back at the start of the room they're on");
            h.assertTrue(p.getInventory().countItem(Items.DIAMOND) == 2, "...with everything they carried");
            h.assertTrue(Asylum.skip(p), "Pass this trial opens the waking room's veil");
            h.assertTrue(AsylumData.get(p.getServer()).stay(p.getUUID()).opened == 1, "One veil open");
            h.assertTrue(Asylum.release(p, false), "Let out as they were");
            h.assertFalse(Asylum.inside(p), "Home");
            h.assertTrue(PlayerAbilityService.getData(p).assignedPower().isPresent(), "Their power is kept on an admin's release");
            h.assertTrue(BossLives.left(p, BossLives.Fight.WITHER) == BossLives.MAX, "Lives restored");
            p.discard();
            h.succeed();
        });
    }

    /**
     * December 2026: the console's Cancel all events lets everyone out of the Asylum, and letting out someone who was
     * never there sent them to their bed, healed them and gave their lives back; "home through the light" took their
     * power. Someone outside the Asylum is left exactly as they were.
     */
    @GameTest(template = "rewind_empty", batch = "asylum_admin")
    public static void lettingOutSomeoneWhoIsNotThereLeavesThemBe(GameTestHelper h) {
        // The stays are left alone (this player has none): the test above may be standing in the Asylum, and someone there
        // whose stay is gone is sent home.
        ServerPlayer p = player(h);
        Vec3 at = p.position();
        p.setHealth(7);
        BossLives.set(p, BossLives.Fight.WITHER, 1);
        h.assertFalse(Asylum.release(p, false), "They weren't in the Asylum");
        h.assertTrue(p.position().equals(at), "...so they stay where they stand: " + p.position() + " vs " + at);
        h.assertTrue(p.getHealth() == 7 && BossLives.lost(p, BossLives.Fight.WITHER) == 1, "...not healed, no lives given back");
        h.assertFalse(Asylum.release(p, true), "Nor are they sent through the light");
        h.assertTrue(PlayerAbilityService.getData(p).assignedPower().isPresent() && p.position().equals(at),
                "...which takes no power from someone who was never there");
        h.assertTrue(com.jayptucker.heroesevolved.admin.AdminEvents.cancel(p.getServer(), p, "lives").contains("wasn't in the Asylum"),
                "The console says so");
        h.assertTrue(p.position().equals(at), "...and the console's cancel moves nobody either");
        BossLives.restore(p);
        p.discard();
        h.succeed();
    }
}
