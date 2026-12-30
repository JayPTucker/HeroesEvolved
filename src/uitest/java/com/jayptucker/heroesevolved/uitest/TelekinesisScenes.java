package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.telekinesis.KineticMoves.Move;
import com.jayptucker.heroesevolved.telekinesis.KineticPreviewLink;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Lens;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.uitest.NewPowersPreview.*;
import static com.jayptucker.heroesevolved.uitest.RemadeScenes.*;

/** Telekinesis's scenes for {@link NewPowersPreview} ({@code -Ppower=telekinesis}): the hands and everything they can hold, and each of the five keys by each way it can be pressed. */
final class TelekinesisScenes {
    private TelekinesisScenes() {}

    private static final boolean[] BOTH = {false, true};

    private static Scene out(String name, Lens lens, Move move, Press how, int until) { return new Scene(name, lens).with(20).at(0, p -> pressed(p, name, move, how)).at(until, p -> KineticPreviewLink.release(p, move)); }
    private static void pressed(ServerPlayer p, String name, Move move, Press how) { if (!KineticPreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }
    private static Consumer<ServerPlayer> taps(String name, Move move, Press how) { return p -> { pressed(p, name, move, how); KineticPreviewLink.release(p, move); }; }
    private static LivingEntity actor(int i) { return (LivingEntity) ACTORS.get(i); }
    private static Consumer<ServerPlayer> holds(Item... what) { return p -> { for (Item i : what) KineticPreviewLink.holds(p, new ItemStack(i)); }; }
    private static Consumer<ServerPlayer> grabs(int... which) { return p -> { for (int i : which) KineticPreviewLink.holds(p, actor(i)); }; }
    private static void one(ServerPlayer p) { foe(p, 0, 5, false); look(p, 0, 1.4, 5); }
    private static void two(ServerPlayer p) { foe(p, -2, 5, false); foe(p, 2, 5, false); look(p, 0, 1.4, 5); }
    private static void near(ServerPlayer p) { ((Mob) foe(p, 0, 2.4, false)).setTarget(p); }
    private static void crowd(ServerPlayer p) { for (int i = 0; i < 5; i++) { double a = Math.toRadians(-50 + 25 * i); foe(p, Math.sin(a) * 6, Math.cos(a) * 6, false); } look(p, 0, 1.2, 6); }
    private static void ring(ServerPlayer p) { for (int i = 0; i < 5; i++) { double a = Math.toRadians(72 * i); foe(p, Math.sin(a) * 2.8, Math.cos(a) * 2.8, false); } }
    private static Consumer<ServerPlayer> at(double x, double y, double z) { return p -> look(p, x, y, z); }
    private static Consumer<ServerPlayer> atActor(int i) { return p -> p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, actor(i).getBoundingBox().getCenter()); }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> { FightingStyles.dodge(p, way); Press.dodge(p, ACTORS.isEmpty() ? null : actor(0)); }; }
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }
    private static void friend(ServerPlayer p, double x, double z) { Mates.join(p, ModAbilities.TELEKINESIS_ID, p.position().add(x, 0, z), 180, true); }
    private static int when(boolean night) { return night ? NIGHT : NOON; }
    private static String dark(boolean night) { return night ? "-night" : ""; }
    private static void drops(ServerPlayer p, double x, double z, Item... what) {
        for (int i = 0; i < what.length; i++) { var item = new ItemEntity(p.serverLevel(), p.getX() + x + i * .7, p.getY() + .2, p.getZ() + z, new ItemStack(what[i])); item.setDeltaMovement(Vec3.ZERO); item.setPickUpDelay(400); p.serverLevel().addFreshEntity(item); }
    }
    private static void armed(ServerPlayer p, double x, double z) {
        Mob m = foe(p, x, z, false);
        m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD)); m.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD)); m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
    }
    private static Mob animal(ServerPlayer p, EntityType<? extends Mob> type, double x, double z) { Mob m = foe(p, type, x, z, false); m.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY); return m; }
    private static void shoots(ServerPlayer p, double x) {
        var arrow = new net.minecraft.world.entity.projectile.Arrow(p.serverLevel(), p.getX() + x, p.getY() + 1.4, p.getZ() + 8, new ItemStack(Items.ARROW), null);
        arrow.setOwner(actor(0)); arrow.shoot(0, .02, -1, 1.6F, 0); p.serverLevel().addFreshEntity(arrow);
    }
    private static void wall(ServerPlayer p, int z, int high) { for (int x = -4; x < 5; x++) for (int y = 0; y < high; y++) block(p, x, y, z, Blocks.STONE_BRICKS.defaultBlockState()); }

    static List<Scene> all() {
        Move grip = Move.GRIP, shove = Move.SHOVE, clap = Move.CLAP, catches = Move.CATCH, juggle = Move.JUGGLE;
        Lens wide = Lens.still(-11, 4, 1, 0, 3.4, 3), field = Lens.still(-6, 3, .5, 0, 1.2, 3), high = Lens.still(-7, 7, -3, 0, .4, 3.5), near = Lens.still(-3.6, 2, 2.6, 0, 1.3, .6), front = Lens.still(-2.2, 2, 3.6, 0, 1.3, 0),
                beside = Lens.along(-5, 2.2, 1, 0, 1.2, 1), over = Lens.still(-9, 5.5, 1, 0, 2.4, 5);
        List<Scene> s = new ArrayList<>();
        s.add(new Scene("a00-first", field).with(20).shoot(2));
        // The hands, and what they hold.
        for (boolean night : BOTH) {
            s.add(new Scene("a01-hands" + dark(night), front).time(when(night)).with(20).shoot(2, 12, 24, 36));
            s.add(new Scene("a02-sword-and-shield" + dark(night), front).time(when(night)).with(20).at(-11, holds(Items.IRON_SWORD, Items.SHIELD)).shoot(2, 12, 24));
            s.add(new Scene("a03-somebody" + dark(night), field).time(when(night)).with(20).set(TelekinesisScenes::one).at(-11, grabs(0)).shoot(2, 12, 24, 36));
        }
        s.add(new Scene("a04-torch-and-bucket", front).time(NIGHT).with(20).at(-11, holds(Items.TORCH, Items.WATER_BUCKET)).shoot(2, 12, 24));
        s.add(new Scene("a05-bow-and-block", front).with(20).at(-11, holds(Items.BOW, Items.COBBLESTONE)).shoot(2, 12, 24));
        s.add(new Scene("a06-behind", BACK).hud().with(20).at(-11, holds(Items.IRON_SWORD, Items.SHIELD)).shoot(4, 16));
        s.add(new Scene("a07-first", FIRST).hud().with(20).at(-11, holds(Items.IRON_SWORD, Items.SHIELD)).shoot(4, 16));
        s.add(new Scene("a08-spent", front).with(20).at(-6, KineticPreviewLink::spent).shoot(2, 12, 24));
        s.add(new Scene("a09-walks", beside).with(20).at(-11, holds(Items.IRON_SWORD)).walk(0, 30).shoot(4, 12, 20, 30));
        s.add(new Scene("a10-first-empty", FIRST).hud().with(20).shoot(4, 16));
        // Grip.
        for (boolean night : BOTH) s.add(out("b01-takes" + dark(night), field, grip, Press.TAP, 1).time(when(night)).set(TelekinesisScenes::one).shoot(1, 2, 3, 4, 6, 9, 14, 20));
        s.add(out("b02-takes-first", FIRST, grip, Press.TAP, 1).hud().set(TelekinesisScenes::one).shoot(1, 2, 3, 4, 6, 9, 14, 20));
        s.add(new Scene("b03-swings", field).with(20).set(TelekinesisScenes::one).at(-11, holds(Items.IRON_SWORD)).at(0, p -> pressed(p, "b03", grip, Press.TAP)).at(30, p -> KineticPreviewLink.release(p, grip)).shoot(4, 8, 10, 12, 14, 16, 20, 24, 28));
        s.add(new Scene("b04-swings-first", FIRST).hud().with(20).set(TelekinesisScenes::one).at(-11, holds(Items.IRON_SWORD)).at(0, p -> pressed(p, "b04", grip, Press.TAP)).at(30, p -> KineticPreviewLink.release(p, grip)).shoot(4, 8, 10, 12, 14, 16, 20, 24, 28));
        s.add(new Scene("b05-off-the-ground", field).with(20).set(p -> { drops(p, -.6, 4, Items.IRON_AXE, Items.SHIELD); look(p, -.6, .2, 4); }).at(0, taps("b05", grip, Press.TAP)).at(14, p -> look(p, -.8, .2, 4)).at(15, taps("b05", grip, Press.TAP)).shoot(1, 3, 6, 10, 16, 18, 22, 30));
        s.add(out("b06-passing", beside, grip, Press.SPRINT, 1).set(p -> { armed(p, 1.4, 5); }).run(-6, 24).shoot(1, 4, 8, 12, 16, 20, 26));
        s.add(out("b07-puts", field, grip, Press.SNEAK, 1).set(TelekinesisScenes::one).at(-11, grabs(0)).at(-2, at(-1, 0, 3)).shoot(1, 4, 8, 14));
        s.add(out("b08-the-arm", near, grip, Press.DODGE, 1).set(TelekinesisScenes::near).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10, 16));
        s.add(out("b09-haul", Lens.still(-13, 7, 1, 0, 4.5, 6), grip, Press.AIR, 1).set(p -> { wall(p, 9, 9); look(p, 0, 7, 9); }).at(-6, hop(.6)).shoot(1, 3, 6, 10, 14, 18, 24, 32));
        s.add(out("b10-haul-first", FIRST, grip, Press.AIR, 1).hud().set(p -> { wall(p, 9, 9); look(p, 0, 7, 9); }).at(-6, hop(.6)).shoot(1, 3, 6, 10, 14, 18, 24, 32));
        s.add(new Scene("b11-bow", field).with(20).set(p -> { foe(p, 0, 9, false); look(p, 0, 1.4, 9); p.getInventory().add(new ItemStack(Items.ARROW, 8)); }).at(-11, holds(Items.BOW)).at(0, p -> pressed(p, "b11", grip, Press.TAP)).at(40, p -> KineticPreviewLink.release(p, grip)).shoot(4, 10, 14, 18, 22, 26, 28, 30, 34));
        s.add(new Scene("b12-shield", near).with(20).set(TelekinesisScenes::near).at(-11, holds(Items.SHIELD)).at(4, p -> p.hurt(p.damageSources().mobAttack(actor(0)), 6)).shoot(2, 5, 6, 8, 12));
        s.add(new Scene("b13-bat", field).with(20).set(TelekinesisScenes::two).at(-11, grabs(0)).each(0, 12, p -> look(p, -4 + .7 * T(p), 1.3, 5)).shoot(1, 4, 6, 8, 10, 12, 16));
        s.add(new Scene("b14-iron-golem", field).with(20).set(p -> { foe(p, EntityType.IRON_GOLEM, 0, 5, false); look(p, 0, 1.4, 5); }).at(0, taps("b14", grip, Press.TAP)).shoot(1, 3, 6, 10, 16, 24, 34));
        // Shove.
        for (boolean night : BOTH) s.add(out("c01-throws" + dark(night), field, shove, Press.TAP, 1).time(when(night)).set(TelekinesisScenes::one).set(p -> foe(p, 0, 9, false)).at(-11, grabs(0)).at(-2, atActor(1)).shoot(1, 2, 3, 4, 6, 8, 12, 18));
        s.add(out("c02-heaves", field, shove, Press.TAP, 26).set(TelekinesisScenes::one).set(p -> foe(p, 0, 11, false)).at(-11, grabs(0)).at(-2, atActor(1)).shoot(4, 10, 16, 22, 27, 28, 30, 34, 40));
        for (boolean night : BOTH) s.add(out("c03-palm" + dark(night), field, shove, Press.TAP, 1).time(when(night)).set(TelekinesisScenes::two).shoot(1, 2, 3, 4, 6, 9, 14));
        s.add(out("c04-palm-first", FIRST, shove, Press.TAP, 1).hud().set(TelekinesisScenes::two).shoot(1, 2, 3, 4, 6, 9, 14));
        s.add(out("c05-leans", field, shove, Press.TAP, 40).set(p -> { wall(p, 8, 3); two(p); }).shoot(4, 10, 16, 24, 32, 40, 46));
        s.add(out("c06-jump", over, shove, Press.AIR, 1).at(-7, hop(.62)).at(10, taps("c06", shove, Press.AIR)).shoot(1, 2, 4, 7, 11, 13, 16, 22));
        s.add(out("c07-plough", beside, shove, Press.SPRINT, 24).set(p -> { foe(p, 0, 5, false); foe(p, .8, 8, false); }).run(-6, 30).shoot(1, 4, 8, 12, 18, 24, 30));
        s.add(out("c08-aside", near, shove, Press.SNEAK, 1).set(TelekinesisScenes::ring).shoot(1, 3, 6, 10));
        s.add(out("c09-club", near, shove, Press.DODGE, 1).set(TelekinesisScenes::near).at(-11, holds(Items.IRON_AXE)).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 3, 5, 7, 10, 16));
        s.add(out("c10-throws-first", FIRST, shove, Press.TAP, 1).hud().set(TelekinesisScenes::one).set(p -> foe(p, 0, 9, false)).at(-11, grabs(0)).at(-2, atActor(1)).shoot(1, 2, 3, 4, 6, 8, 12));
        // Clap.
        for (boolean night : BOTH) s.add(out("d01-clap" + dark(night), field, clap, Press.TAP, 1).time(when(night)).set(TelekinesisScenes::one).shoot(1, 2, 3, 4, 5, 6, 8, 12));
        s.add(out("d02-two-heads", field, clap, Press.TAP, 1).set(TelekinesisScenes::two).at(-11, grabs(0, 1)).shoot(1, 2, 3, 4, 5, 6, 8, 12, 18));
        s.add(out("d03-clap-first", FIRST, clap, Press.TAP, 1).hud().set(TelekinesisScenes::one).shoot(1, 2, 3, 4, 5, 6, 8, 12));
        s.add(out("d04-both-on-one", field, clap, Press.TAP, 20).set(TelekinesisScenes::one).shoot(4, 8, 10, 14, 20, 30));
        s.add(out("d05-overhead", over, clap, Press.AIR, 1).set(p -> { for (int i = -1; i < 2; i++) { Mob m = foe(p, i * 3, 4, false); m.setNoGravity(true); m.setNoAi(true); m.setPos(m.getX(), m.getY() + 6, m.getZ()); m.setOnGround(false); } }).at(-6, hop(.6)).shoot(1, 3, 5, 7, 9, 11, 14, 20));
        s.add(out("d07-pulls", field, clap, Press.SNEAK, 1).set(p -> { armed(p, 0, 5); look(p, 0, 1.4, 5); }).shoot(1, 3, 5, 7, 9, 12, 18));
        s.add(out("d08-blade", near, clap, Press.DODGE, 1).set(p -> { armed(p, 0, 2.4); ((Mob) actor(0)).setTarget(p); }).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 5, 7, 10, 16));
        // Catch.
        for (boolean night : BOTH) s.add(out("e01-catches" + dark(night), field, catches, Press.TAP, 1).time(when(night)).set(p -> { foe(p, 0, 9, false); foe(p, 3, 8, false); look(p, 0, 1.4, 9); }).at(2, p -> shoots(p, -.5)).at(4, p -> shoots(p, .4)).at(6, p -> shoots(p, 0)).at(8, p -> shoots(p, .6)).at(24, atActor(1)).at(25, p -> KineticPreviewLink.again(p, Press.TAP)).shoot(1, 4, 7, 10, 14, 20, 26, 27, 28, 30));
        s.add(out("e02-catches-first", FIRST, catches, Press.TAP, 1).hud().set(p -> { foe(p, 0, 9, false); look(p, 0, 1.4, 9); }).at(2, p -> shoots(p, -.5)).at(4, p -> shoots(p, .4)).at(6, p -> shoots(p, 0)).at(25, p -> KineticPreviewLink.again(p, Press.TAP)).shoot(1, 4, 7, 10, 14, 20, 26, 28, 30));
        s.add(out("e03-running", beside, catches, Press.SPRINT, 1).set(p -> foe(p, 0, 16, false)).at(4, p -> shoots(p, -.3)).at(8, p -> shoots(p, .3)).run(-6, 26).shoot(2, 6, 9, 12, 16, 22));
        s.add(out("e04-drops", field, catches, Press.TAP, 1).set(p -> { foe(p, 0, 9, false); look(p, 0, 1.4, 9); }).at(2, p -> shoots(p, -.5)).at(4, p -> shoots(p, .4)).at(18, p -> KineticPreviewLink.again(p, Press.SNEAK)).shoot(12, 17, 19, 21, 24, 30));
        s.add(out("e05-back", field, catches, Press.DODGE, 1).set(p -> { foe(p, 0, 8, false); look(p, 0, 1.4, 8); }).at(-3, step(FightingStyles.Dodge.LEFT)).at(-1, p -> shoots(p, 0)).shoot(1, 2, 3, 4, 6, 9));
        // Juggle.
        for (boolean night : BOTH) s.add(out("f01-juggles" + dark(night), wide, juggle, Press.TAP, 1).time(when(night)).set(TelekinesisScenes::two).set(p -> { foe(p, 0, 4, false); drops(p, -1, 2, Items.IRON_BLOCK, Items.TNT, Items.ANVIL); }).at(50, p -> { foe(p, 0, 9, false); look(p, 0, 1.3, 9); }).at(52, p -> KineticPreviewLink.again(p, Press.TAP)).shoot(2, 6, 12, 20, 28, 36, 44, 53, 55, 58, 62, 68));
        s.add(out("f02-juggles-first", FIRST, juggle, Press.TAP, 1).hud().set(TelekinesisScenes::two).set(p -> foe(p, 0, 4, false)).shoot(2, 6, 12, 20, 28, 36, 44));
        s.add(out("f03-all-of-it", high, juggle, Press.AIR, 1).set(TelekinesisScenes::ring).at(-6, hop(.7)).shoot(1, 3, 6, 9, 12, 16, 22));
        s.add(out("f04-running", wide, juggle, Press.SPRINT, 1).set(TelekinesisScenes::two).run(-4, 30).shoot(2, 8, 14, 20, 28));
        s.add(out("f05-row", field, juggle, Press.SNEAK, 1).set(TelekinesisScenes::crowd).shoot(2, 6, 12, 20, 30));
        // (Seven ticks late: the client's clock is put right every twenty, and a slow one jumps right over it.)
        s.add(new Scene("f06-sweep", high).with(20).set(TelekinesisScenes::crowd).at(7, p -> { p.setSprinting(true); taps("f06", clap, Press.SPRINT).accept(p); }).run(-4, 12).shoot(8, 10, 12, 14, 16, 18, 21, 24, 28));
        // Eight Hands.
        for (boolean night : BOTH) s.add(new Scene("g01-eight" + dark(night), front).time(when(night)).with(20).at(0, p -> KineticPreviewLink.surge(p, true)).shoot(1, 3, 6, 10, 16, 24, 36));
        s.add(new Scene("g02-eight-full", field).with(20).set(TelekinesisScenes::crowd).at(0, p -> KineticPreviewLink.surge(p, true)).at(6, holds(Items.IRON_SWORD, Items.SHIELD, Items.IRON_AXE)).at(8, grabs(0, 1, 2, 3, 4)).shoot(4, 8, 12, 18, 26, 40));
        s.add(new Scene("g03-eight-first", FIRST).hud().with(20).set(TelekinesisScenes::crowd).at(0, p -> KineticPreviewLink.surge(p, true)).at(6, holds(Items.IRON_SWORD, Items.SHIELD, Items.IRON_AXE)).at(8, grabs(0, 1, 2, 3, 4)).shoot(4, 8, 12, 18, 26, 40));
        s.add(new Scene("g04-limp", front).with(20).at(0, p -> KineticPreviewLink.surge(p, true)).at(20, p -> KineticPreviewLink.surge(p, false)).shoot(18, 21, 24, 28, 36, 50));
        // What the tree adds.
        s.add(node("h01-flick", field, 20, "telekinesis_flick").set(TelekinesisScenes::one).shoot(1, 2, 3, 4, 6, 9));
        s.add(node("h02-round-up", high, 20, "telekinesis_1_1").set(TelekinesisScenes::crowd).shoot(2, 5, 8, 12, 16, 22, 30));
        s.add(node("h03-skyfall", Lens.still(-16, 7, 1, 0, 5, 9), 20, "telekinesis_skyfall").set(p -> { foe(p, 0, 9, false); foe(p, 1.5, 10, false); look(p, 0, 1.2, 9); }).shoot(2, 6, 10, 14, 18, 22, 24, 26, 28, 32, 40));
        s.add(new Scene("h04-spike", field).with(20, "telekinesis_iron_rain").set(TelekinesisScenes::one).at(-11, grabs(0)).at(0, p -> { press(p, "h04", "telekinesis_iron_rain"); release(p, "telekinesis_iron_rain"); }).shoot(1, 2, 3, 4, 6, 9, 14));
        s.add(node("h05-pin", wide, 20, "telekinesis_0_1").set(TelekinesisScenes::one).shoot(1, 2, 3, 5, 8, 16, 30));
        s.add(node("h06-pickpocket", field, 20, "telekinesis_pickpocket").set(p -> { armed(p, 0, 5); look(p, 0, 1.4, 5); }).shoot(1, 2, 4, 6, 8, 12, 18));
        s.add(new Scene("h07-hold-that", field).with(20, "telekinesis_hold_that").set(TelekinesisScenes::one).at(-11, grabs(0)).at(0, p -> { press(p, "h07", "telekinesis_hold_that"); release(p, "telekinesis_hold_that"); }).walk(6, 30).shoot(1, 4, 8, 14, 22, 32));
        s.add(node("h08-hands-up", field, 20, "telekinesis_hands_up").set(TelekinesisScenes::crowd).shoot(1, 3, 6, 10, 18, 30));
        s.add(new Scene("h09-lends", near).with(20, "telekinesis_lend_a_hand").set(p -> { friend(p, 0, 3); look(p, 0, 1.4, 3); }).at(-11, holds(Items.SHIELD)).at(0, taps("h09", grip, Press.SNEAK)).shoot(1, 4, 8, 14, 24));
        s.add(node("h10-step", beside, 20, "telekinesis_2_1").set(at(0, 1.8, 8)).shoot(1, 2, 3, 5, 8, 12));
        s.add(node("h11-up-you-get", field, 20, "telekinesis_up_you_get").shoot(1, 4, 8, 14, 24, 40));
        s.add(node("h12-catch-me", over, 20, "telekinesis_catch_me").set(p -> { friend(p, 0, 3); look(p, 0, 1.4, 3); }).shoot(1, 4, 8, 12, 16, 22, 30));
        s.add(node("h13-weightless", field, 20, "telekinesis_weightless").set(TelekinesisScenes::crowd).shoot(1, 4, 8, 14, 24, 40));
        s.add(new Scene("h14-levitate", over).with(20).at(-6, hop(.6)).at(0, p -> KineticPreviewLink.levitate(p)).walk(10, 40).shoot(1, 4, 8, 14, 22, 34, 46));
        s.add(new Scene("h15-levitate-first", FIRST).hud().with(20).at(-6, hop(.6)).at(0, p -> KineticPreviewLink.levitate(p)).walk(10, 40).shoot(1, 8, 22, 34));
        s.add(new Scene("h16-boat", Lens.along(-6, 2.6, 1, 0, 1, 1)).with(20).set(p -> { Boat b = new Boat(p.serverLevel(), p.getX(), p.getY(), p.getZ()); b.setYRot(p.getYRot()); p.serverLevel().addFreshEntity(b); ACTORS.add(b); p.startRiding(b, true); }).at(0, taps("h16", grip, Press.TAP)).walk(4, 50).shoot(1, 6, 12, 20, 30, 44));
        s.add(new Scene("h17-soft-landing", near).with(20, "telekinesis_0_0").at(4, p -> p.causeFallDamage(12, 1, p.damageSources().fall())).shoot(3, 5, 7, 10, 14, 20));
        s.add(new Scene("h18-busy", field).with(20, "telekinesis_busy_hands").set(p -> { wall(p, 4, 3); look(p, 0, 1.4, 4); }).at(-11, holds(Items.IRON_PICKAXE)).at(0, p -> pressed(p, "h18", grip, Press.TAP)).at(60, p -> KineticPreviewLink.release(p, grip)).shoot(8, 14, 20, 28, 36, 48, 60));
        // Ultimates.
        for (boolean night : BOTH) s.add(new Scene("i01-wrecking" + dark(night), Lens.still(-12, 6, 0, 0, 3, 7)).time(when(night)).with(20).set(TelekinesisScenes::one).set(p -> foe(p, 3, 8, false)).at(0, p -> ultimate(p, "implosion")).shoot(4, 10, 16, 22, 28, 34, 40, 46, 52, 58, 64, 70, 78, 90));
        s.add(new Scene("i02-stops", high).with(20).set(TelekinesisScenes::crowd).at(0, p -> ultimate(p, "debris_halo")).each(6, 9, p -> shoots(p, -1 + .5 * T(p))).shoot(2, 6, 10, 16, 24, 40, 60, 80));
        s.add(new Scene("i03-cradle", Lens.still(-13, 6, 1, 0, 2, 1)).with(20).set(p -> { friend(p, 1.5, 2); friend(p, -1.5, 2); foe(p, 0, 7, false); }).at(0, p -> ultimate(p, "gathering_hand")).shoot(4, 10, 18, 28, 40, 60, 80));
        s.add(new Scene("i04-wrecking-first", FIRST).hud().with(20).set(TelekinesisScenes::one).at(0, p -> ultimate(p, "implosion")).shoot(4, 16, 28, 40, 52, 64, 78));
        // Fighting.
        s.add(strikes("j01-style", NOON)); s.add(strikes("j02-style-night", NIGHT));
        Scene first = new Scene("j04-style-first", FIRST).hud().with(20).set(TelekinesisScenes::near);
        for (int n = 0; n < 3; n++) first.at(n * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        int d = 5;
        for (FightingStyles.Dodge way : FightingStyles.Dodge.values()) s.add(new Scene("j0" + d++ + "-scruff-" + way.name().toLowerCase(Locale.ROOT), near).with(20).set(TelekinesisScenes::near).at(0, step(way)).shoot(1, 3, 6, 10, 16));
        // What nobody tells you.
        s.add(new Scene("t01-chicken", Lens.along(-6, 2, 2, 0, 1, 0)).with(20).set(p -> { animal(p, EntityType.CHICKEN, 0, 3); }).at(-11, grabs(0)).at(-1, p -> p.teleportTo(p.getX(), p.getY() + 12, p.getZ())).walk(4, 40).shoot(2, 8, 14, 22, 32));
        s.add(new Scene("t02-rabbit", Lens.still(-2.4, 2.2, -2.6, 0, 1.4, 5)).time(NIGHT).with(20).set(p -> { wall(p, 5, 5); foe(p, 3, 3, false); look(p, 0, 1.6, 5); }).at(-11, holds(Items.TORCH)).shoot(20, 34, 44, 60, 80));
        s.add(new Scene("t03-slingshot", field).with(20).set(p -> { foe(p, 0, 9, false); look(p, 0, 1.4, 9); }).at(-11, holds(Items.SLIME_BALL)).at(0, p -> pressed(p, "t03", clap, Press.TAP)).at(44, p -> KineticPreviewLink.release(p, clap)).shoot(8, 16, 26, 36, 43, 45, 46, 48, 52));
        s.add(new Scene("t04-net", field).with(20).set(TelekinesisScenes::two).at(-11, holds(Items.STRING, Items.STRING)).at(0, taps("t04", clap, Press.TAP)).shoot(1, 4, 8, 14, 22, 40));
        // The awakening.
        for (boolean night : BOTH) s.add(new Scene("l01-awakens" + dark(night), Lens.still(-3.4, 2.6, 5.4, 0, 1.9, 0)).time(when(night)).set(p -> { foe(p, -3, -2, false); foe(p, 3, -3, false); foe(p, 0, 4, false); }).at(7, NewPowersPreview::awakens).shoot(9, 12, 16, 20, 24, 28, 32, 36, 40, 44, 48, 52, 56, 62, 70, 76, 80, 86, 92, 100));
        // What one scene had hold of is still in their hands in the next.
        for (Scene scene : s) { Consumer<ServerPlayer> sets = scene.build; scene.build = p -> { KineticPreviewLink.fresh(p); sets.accept(p); }; }
        return s;
    }
    /** How many ticks it is into a repeated act: each call is the next. */
    private static long started = -1000;
    private static int T(ServerPlayer p) { long now = p.serverLevel().getGameTime(); if (now - started > 60) started = now; return (int) (now - started); }
}
