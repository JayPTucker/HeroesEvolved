package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.assembly.AssemblyMoves.Move;
import com.jayptucker.heroesevolved.assembly.AssemblyPreviewLink;
import com.jayptucker.heroesevolved.assembly.BitKind;
import com.jayptucker.heroesevolved.assembly.MachineKind;
import com.jayptucker.heroesevolved.assembly.Work;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Lens;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Scene;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.assembly.BitKind.*;
import static com.jayptucker.heroesevolved.uitest.NewPowersPreview.*;
import static com.jayptucker.heroesevolved.uitest.RemadeScenes.*;

/** Matter Assembly's scenes for {@link NewPowersPreview} ({@code -Ppower=matter_assembly}): the five pieces, the ten machines at work, and each of the five keys by each way it can be pressed. */
final class AssemblyScenes {
    private AssemblyScenes() {}

    private static final boolean[] BOTH = {false, true};
    /** Whatever was put down last, for a scene to do something to. */
    private static final List<Work> OUT = new ArrayList<>();

    private static Scene out(String name, Lens lens, Move move, Press how, int until) { return new Scene(name, lens).with(20).at(0, p -> pressed(p, name, move, how)).at(until, p -> AssemblyPreviewLink.release(p, move)); }
    private static void pressed(ServerPlayer p, String name, Move move, Press how) { if (!AssemblyPreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }
    private static LivingEntity actor(int i) { return (LivingEntity) ACTORS.get(i); }
    private static Vec3 at(ServerPlayer p, double x, double y, double z) { return p.position().add(x, y, z); }
    private static Consumer<ServerPlayer> stands(double x, double z, float yaw, BitKind... bits) { return p -> OUT.add(AssemblyPreviewLink.stands(p, at(p, x, 0, z), yaw, bits)); }
    private static Consumer<ServerPlayer> locks(double x, double z, float yaw, BitKind... bits) { return p -> OUT.add(AssemblyPreviewLink.locks(p, at(p, x, 0, z), yaw, bits)); }
    private static Consumer<ServerPlayer> plate(double x, double z, Direction facing, boolean flat, int wide) { return p -> OUT.add(AssemblyPreviewLink.plate(p, at(p, x, .1, z), facing, flat, wide)); }
    private static Work last() { return OUT.getLast(); }
    private static void one(ServerPlayer p) { foe(p, 0, 5, false); look(p, 0, 1.4, 5); }
    private static void near(ServerPlayer p) { ((Mob) foe(p, 0, 2.4, false)).setTarget(p); }
    private static void crowd(ServerPlayer p) { for (int i = 0; i < 5; i++) { double a = Math.toRadians(-50 + 25 * i); foe(p, Math.sin(a) * 6, Math.cos(a) * 6, false); } look(p, 0, 1.2, 6); }
    private static void ring(ServerPlayer p) { for (int i = 0; i < 5; i++) { double a = Math.toRadians(72 * i); foe(p, Math.sin(a) * 2.8, Math.cos(a) * 2.8, false); } }
    private static Consumer<ServerPlayer> floor(double z) { return p -> look(p, 0, 0, z); }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> { FightingStyles.dodge(p, way); Press.dodge(p, ACTORS.isEmpty() ? null : actor(0)); }; }
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }
    private static void friend(ServerPlayer p, double x, double z) { Mates.join(p, ModAbilities.MATTER_ASSEMBLY_ID, p.position().add(x, 0, z), 180, true); }
    private static int when(boolean night) { return night ? NIGHT : NOON; }
    private static String dark(boolean night) { return night ? "-night" : ""; }
    /** Somebody on their feet and coming, who'll walk into whatever's in the way. */
    private static Consumer<ServerPlayer> comes(double x, double z) {
        return p -> {
            Mob m = foe(p, x, z, false);
            m.discard(); ACTORS.remove(m);
            Mob w = EntityType.ZOMBIE.create(p.serverLevel());
            w.getPersistentData().putBoolean(com.jayptucker.heroesevolved.gifted.GiftedMobs.ROLLED, true);
            w.moveTo(m.getX(), m.getY(), m.getZ(), m.getYRot(), 0); w.setYHeadRot(m.getYRot()); w.yBodyRot = m.getYRot(); w.setPersistenceRequired();
            w.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400); w.setHealth(400);
            w.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            p.serverLevel().addFreshEntity(w); ACTORS.add(w); w.setTarget(p);
        };
    }
    /** A tree somebody might have grown. */
    private static void oak(ServerPlayer p, int x, int z) {
        for (int y = 3; y < 6; y++) for (int a = -2; a < 3; a++) for (int b = -2; b < 3; b++) if (Math.abs(a) + Math.abs(b) < (y == 5 ? 2 : 4)) block(p, x + a, y, z + b, Blocks.OAK_LEAVES.defaultBlockState());
        for (int y = 0; y < 5; y++) block(p, x, y, z, Blocks.OAK_LOG.defaultBlockState());
    }
    /** A shot at them from off to one side, so whatever's in its way has to reach. */
    private static void shootsFrom(ServerPlayer p, double x, double z) {
        LivingEntity by = actor(0);
        var arrow = new net.minecraft.world.entity.projectile.Arrow(p.serverLevel(), by, new ItemStack(Items.ARROW), null);
        Vec3 from = at(p, x, 1.4, z);
        arrow.setPos(from); arrow.setDeltaMovement(p.getEyePosition().add(0, -.3, 0).subtract(from).normalize().scale(1.6));
        p.serverLevel().addFreshEntity(arrow);
    }
    /** The ten of them in two rows, facing whoever's looking. */
    private static void ten(ServerPlayer p, boolean twice) {
        MachineKind[] all = MachineKind.values();
        for (int i = 0; i < all.length; i++) {
            Vec3 at = at(p, 7 - i % 5 * 3.5, 0, i < 5 ? 5 : 9.5);
            OUT.add(twice ? AssemblyPreviewLink.stands(p, at, 180, all[i].a, all[i].b, all[i].b) : AssemblyPreviewLink.stands(p, at, 180, all[i].a, all[i].b));
        }
        look(p, 0, 1, 7);
    }

    static List<Scene> all() {
        Move plate = Move.PLATE, blade = Move.BLADE, spring = Move.SPRING, wheel = Move.WHEEL, eye = Move.EYE;
        Lens field = Lens.still(-6, 3, .5, 0, 1.2, 3), high = Lens.still(-7, 7, -3, 0, .4, 3.5), near = Lens.still(-3.6, 2, 2.6, 0, 1.3, .6), row = Lens.still(0, 3.4, -1.5, 0, .9, 7), rows = Lens.still(0, 6, -4, 0, .6, 7),
                beside = Lens.along(-5, 2.2, 1, 0, 1.2, 1), over = Lens.still(-9, 5.5, 1, 0, 2.4, 5), work = Lens.still(-4.2, 2.4, 1.4, 0, 1, 4.5);
        List<Scene> s = new ArrayList<>();
        s.add(new Scene("a00-first", field).with(20).set(p -> OUT.clear()).shoot(2));
        // The pieces, and what they make.
        for (boolean night : BOTH) {
            s.add(new Scene("a01-pieces" + dark(night), row).time(when(night)).with(20).set(plate(-4, 6, Direction.SOUTH, false, 2)).set(stands(2, 6, 180, BLADE)).set(stands(0, 6, 180, SPRING)).set(stands(-1.8, 6, 90, WHEEL)).set(stands(4, 6, 180, EYE)).set(floor(6)).shoot(4, 14, 24));
            s.add(new Scene("a02-machines" + dark(night), rows).time(when(night)).with(20).set(p -> ten(p, false)).shoot(4, 16, 30));
            s.add(new Scene("a04-matter" + dark(night), Lens.still(-1.9, 1.7, 2.1, 0, 1, 0)).time(when(night)).with(20).shoot(2, 12, 24, 36));
        }
        s.add(new Scene("a03-twice", rows).with(20).set(p -> ten(p, true)).shoot(4, 16, 30));
        s.add(new Scene("a05-matter-1", Lens.still(-1.9, 1.7, 2.1, 0, 1, 0)).with(1).shoot(2, 12));
        s.add(new Scene("a06-spent", Lens.still(-1.9, 1.7, 2.1, 0, 1, 0)).with(20).at(-4, AssemblyPreviewLink::empty).shoot(2, 12));
        s.add(new Scene("a07-behind", BACK).hud().with(20).set(p -> ten(p, false)).shoot(4, 16));
        s.add(new Scene("a08-first", FIRST).hud().with(20).set(p -> ten(p, false)).shoot(4, 16));
        // Each of the ten at work.
        s.add(new Scene("m01-chopper", work).with(20).set(comes(0, 8)).set(locks(0, 4, 180, PLATE, BLADE)).shoot(2, 10, 20, 26, 30, 34, 38, 42, 46, 52, 60));
        s.add(new Scene("m02-kicker", over).with(20).set(p -> foe(p, 0, 4, false)).set(locks(0, 4, 0, PLATE, SPRING)).shoot(6, 10, 12, 14, 18, 24, 32));
        s.add(new Scene("m03-snapper", work).with(20).set(comes(0, 6.5)).set(locks(0, 4, 180, SPRING, BLADE)).shoot(6, 12, 18, 20, 22, 24, 26, 28, 30, 34, 40));
        s.add(new Scene("m04-cart", Lens.along(-3.2, 1.8, 1.4, 0, 1, .2)).with(20).set(locks(0, 1.2, 0, PLATE, WHEEL)).run(-2, 40).shoot(4, 12, 20, 30));
        s.add(new Scene("m05-runaway", high).with(20).set(p -> { foe(p, 0, 6, false); foe(p, 1, 8, false); for (int x = -4; x < 5; x++) for (int y = 0; y < 2; y++) block(p, x, y, 11, Blocks.STONE_BRICKS.defaultBlockState()); }).set(locks(0, 3, 0, SPRING, WHEEL)).shoot(4, 10, 14, 18, 24, 30, 38, 50));
        s.add(new Scene("m06-saw", Lens.still(-5.5, 4, 0, 0, 1.6, 5.5)).with(20).set(p -> { oak(p, 0, 8); foe(p, 0, 5, false); }).set(locks(0, 3, 0, BLADE, WHEEL)).shoot(2, 4, 6, 10, 14, 18, 24, 30, 38, 50));
        s.add(new Scene("m07-shutter", field).with(20).set(locks(0, 3, 0, PLATE, EYE)).set(p -> foe(p, 0, 9, false)).each(6, 6, p -> shoots(p, 9)).each(22, 22, p -> shoots(p, 9)).shoot(4, 7, 8, 9, 10, 12, 16, 22, 23, 24, 25, 26, 30).each(40, 40, p -> shootsFrom(p, 5, 7)).shoot(41, 42, 43, 44, 46));
        s.add(new Scene("m08-flinger", over).with(20).set(p -> foe(p, 0, 5, false)).set(locks(0, 4, 0, SPRING, EYE)).shoot(6, 9, 11, 13, 16, 20, 28));
        for (boolean night : BOTH) s.add(new Scene("m09-thrower" + dark(night), field).time(when(night)).with(20).set(p -> foe(p, 0, 9, false)).set(locks(0, 2.5, 0, BLADE, EYE)).shoot(6, 10, 12, 14, 18, 28, 30, 32));
        s.add(new Scene("m10-errand", high).with(20).set(locks(0, 2, 0, WHEEL, EYE)).set(p -> { var item = new net.minecraft.world.entity.item.ItemEntity(p.serverLevel(), p.getX(), p.getY() + .2, p.getZ() + 7, new ItemStack(Items.GOLD_INGOT, 3)); item.setNoPickUpDelay(); p.serverLevel().addFreshEntity(item); }).shoot(4, 12, 20, 30, 42, 56, 70));
        s.add(new Scene("m11-broken", work).with(20).set(stands(0, 4, 180, PLATE, BLADE)).at(4, p -> AssemblyPreviewLink.breaks(last())).shoot(2, 5, 8, 12, 18));
        s.add(new Scene("m12-taken-apart", work).with(20).set(stands(0, 4, 180, BLADE, EYE)).at(4, p -> AssemblyPreviewLink.home(last())).shoot(2, 5, 8, 12, 18));
        // Plate.
        s.add(new Scene("m04-cart-cow", Lens.still(-4, 2.4, 1, 0, .8, 3)).with(20).set(p -> { Mob cow = EntityType.COW.create(p.serverLevel()); cow.moveTo(p.getX(), p.getY() + .2, p.getZ() + 3, 0, 0); cow.setNoAi(false); p.serverLevel().addFreshEntity(cow); ACTORS.add(cow); }).set(locks(0, 3, 0, PLATE, WHEEL)).shoot(4, 14, 30));
        for (boolean night : BOTH) s.add(out("b01-plate" + dark(night), field, plate, Press.TAP, 1).time(when(night)).set(TOWARDS).shoot(1, 2, 3, 5, 8, 12, 18));
        s.add(out("b02-goes-on", field, plate, Press.TAP, 30).set(TOWARDS).shoot(3, 8, 14, 20, 29, 32, 36, 42, 50));
        s.add(out("b03-goes-on-first", FIRST, plate, Press.TAP, 30).hud().set(TOWARDS).shoot(3, 8, 14, 20, 29, 32, 36));
        s.add(out("b04-floor", field, plate, Press.TAP, 1).set(p -> look(p, 0, 0, 1.2)).shoot(1, 3, 6, 10));
        s.add(out("b05-under", beside, plate, Press.AIR, 1).at(-7, hop(.6)).run(-4, 24).shoot(1, 3, 6, 10, 16, 24));
        s.add(out("b06-step", beside, plate, Press.SPRINT, 1).run(-12, 20).shoot(1, 3, 6, 10, 16));
        s.add(out("b07-exactly", field, plate, Press.SNEAK, 14).set(TOWARDS).shoot(3, 10, 15, 20));
        s.add(out("b08-slam", near, plate, Press.DODGE, 1).set(AssemblyScenes::near).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10));
        s.add(out("b09-locks", field, plate, Press.TAP, 12).set(stands(0, 4, 180, BLADE)).set(p -> look(p, 0, .6, 4)).shoot(3, 9, 13, 15, 18, 22, 28, 36));
        s.add(out("b10-locks-first", FIRST, plate, Press.TAP, 12).hud().set(stands(0, 4, 180, BLADE)).set(p -> look(p, 0, .6, 4)).shoot(3, 9, 13, 15, 18, 22, 28));
        // Blade.
        for (boolean night : BOTH) s.add(out("c01-flick" + dark(night), field, blade, Press.TAP, 1).time(when(night)).set(AssemblyScenes::one).shoot(1, 2, 3, 4, 6, 9));
        s.add(out("c02-long", field, blade, Press.TAP, 20).set(p -> { one(p); foe(p, 0, 7.5, false); }).shoot(4, 10, 16, 21, 22, 23, 25, 30));
        s.add(out("c03-three", over, blade, Press.AIR, 1).set(p -> { foe(p, 0, 1.6, false); }).at(-9, hop(.62)).shoot(1, 2, 3, 5, 7, 10));
        s.add(out("c04-disc", beside, blade, Press.SPRINT, 1).set(p -> foe(p, 1, 8, false)).run(-12, 24).shoot(1, 2, 3, 4, 5, 6, 8, 10, 12, 14, 16, 18));
        s.add(out("c05-edge-up", field, blade, Press.SNEAK, 14).set(floor(3)).shoot(3, 10, 15, 20));
        s.add(out("c06-parry", near, blade, Press.DODGE, 1).set(AssemblyScenes::near).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 2, 4, 7, 11));
        s.add(out("c07-first", FIRST, blade, Press.TAP, 1).hud().set(AssemblyScenes::one).shoot(1, 2, 3, 4, 6, 9));
        s.add(out("c08-long-first", FIRST, blade, Press.TAP, 20).hud().set(AssemblyScenes::one).shoot(4, 10, 16, 21, 22, 24, 28));
        s.add(out("c09-bounces", high, blade, Press.TAP, 1).set(plate(0, 6, Direction.NORTH, false, 5)).set(p -> { foe(p, 3, 1.6, false); look(p, -1.4, 1.2, 6); }).shoot(1, 2, 3, 4, 5, 6, 8));
        // Spring.
        for (boolean night : BOTH) s.add(out("d01-spring" + dark(night), field, spring, Press.TAP, 1).time(when(night)).set(floor(3.4)).shoot(1, 2, 3, 5, 8, 12));
        s.add(out("d02-wound", field, spring, Press.TAP, 34).set(floor(3.4)).shoot(3, 8, 12, 16, 20, 26, 33, 36, 40, 46));
        s.add(out("d03-wound-first", FIRST, spring, Press.TAP, 34).hud().set(floor(3.4)).shoot(3, 8, 12, 16, 20, 26, 33, 36, 40));
        s.add(out("d04-caught", over, spring, Press.AIR, 1).at(-9, hop(.6)).shoot(1, 3, 6, 10, 16));
        s.add(out("d05-stride", beside, spring, Press.SPRINT, 1).run(-12, 26).shoot(1, 3, 6, 10, 14, 18, 24));
        s.add(out("d06-line", field, spring, Press.SNEAK, 24).set(floor(2.4)).at(3, p -> look(p, 1, 0, 10)).shoot(3, 10, 20, 25, 30, 40));
        s.add(out("d07-under-them", over, spring, Press.DODGE, 1).set(AssemblyScenes::near).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10, 16));
        s.add(new Scene("d08-goes", over).with(20).set(stands(0, 4, 0, SPRING)).set(p -> foe(p, 0, 4, false)).shoot(1, 3, 5, 8, 12, 18));
        // Wheel.
        for (boolean night : BOTH) s.add(out("e01-bowl" + dark(night), field, wheel, Press.TAP, 1).time(when(night)).set(p -> foe(p, 0, 7, false)).shoot(1, 2, 3, 5, 8, 11, 15, 20));
        s.add(out("e02-ride", beside, wheel, Press.TAP, 60).run(10, 50).shoot(3, 8, 12, 18, 26, 34, 44));
        s.add(out("e03-ride-first", FIRST, wheel, Press.TAP, 60).hud().run(10, 50).shoot(3, 12, 26, 40));
        s.add(out("e04-lands", beside, wheel, Press.AIR, 1).at(-7, hop(1)).run(-6, 24).shoot(1, 3, 6, 10, 14, 20));
        s.add(out("e05-skates", beside, wheel, Press.SPRINT, 1).set(p -> foe(p, .4, 14, false)).run(-12, 36).shoot(1, 4, 8, 14, 20, 28));
        s.add(out("e06-turning", field, wheel, Press.SNEAK, 14).set(floor(3)).shoot(3, 10, 15, 20, 26));
        s.add(out("e07-toes", near, wheel, Press.DODGE, 1).set(AssemblyScenes::near).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 3, 6, 10, 14));
        // Eye.
        for (boolean night : BOTH) s.add(out("f01-eye" + dark(night), field, eye, Press.TAP, 1).time(when(night)).set(floor(3.2)).set(p -> foe(p, 1, 8, false)).shoot(1, 3, 6, 10, 16, 24));
        s.add(out("f02-points", field, eye, Press.TAP, 40).set(AssemblyScenes::crowd).shoot(4, 10, 16, 24, 34));
        s.add(out("f03-points-first", FIRST, eye, Press.TAP, 40).hud().set(AssemblyScenes::crowd).shoot(4, 10, 16, 24, 34));
        s.add(out("f04-hangs", over, eye, Press.AIR, 1).at(-7, hop(.6)).shoot(1, 4, 10, 18, 26));
        s.add(out("f05-shoulder", beside, eye, Press.SPRINT, 1).run(-12, 24).shoot(1, 4, 10, 18));
        s.add(out("f06-guard", field, eye, Press.SNEAK, 14).set(floor(3)).shoot(3, 10, 15, 20));
        s.add(out("f07-seen-it", near, eye, Press.DODGE, 1).set(AssemblyScenes::near).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 4, 8, 14, 22));
        // The Big Machine.
        for (boolean night : BOTH) s.add(new Scene("g01-suit" + dark(night), field).time(when(night)).with(20).set(stands(-2, 3, 180, PLATE, BLADE)).set(stands(2, 3, 180, SPRING, EYE)).set(stands(0, 5, 180, PLATE, WHEEL)).set(p -> foe(p, 0, 3.4, false)).at(0, p -> AssemblyPreviewLink.surge(p, true)).shoot(2, 6, 10, 14, 18, 24, 32));
        s.add(new Scene("g02-walks", Lens.along(-7, 3, 2, 0, 1.6, 1)).with(20).set(stands(-2, 3, 180, PLATE, BLADE)).set(stands(2, 3, 180, SPRING, EYE)).set(p -> foe(p, 0, 9, false)).at(0, p -> AssemblyPreviewLink.surge(p, true)).walk(24, 60).at(40, NewPowersPreview::strike).at(52, NewPowersPreview::strike).shoot(26, 30, 34, 38, 41, 43, 46, 53, 55, 58));
        s.add(new Scene("g03-stamps", field).with(20).set(stands(-2, 3, 180, PLATE, BLADE)).set(stands(2, 3, 180, SPRING, EYE)).set(AssemblyScenes::ring).at(0, p -> AssemblyPreviewLink.surge(p, true)).at(30, p -> pressed(p, "g03", spring, Press.TAP)).at(31, p -> AssemblyPreviewLink.release(p, spring)).shoot(28, 32, 36, 40, 44, 50, 56));
        s.add(new Scene("g04-falls", field).with(20).set(stands(-2, 3, 180, PLATE, BLADE)).set(stands(2, 3, 180, SPRING, EYE)).at(0, p -> AssemblyPreviewLink.surge(p, true)).at(30, p -> AssemblyPreviewLink.surge(p, false)).shoot(28, 31, 34, 38, 44, 54, 70));
        s.add(new Scene("g05-first", FIRST).hud().with(20).set(stands(-2, 3, 180, PLATE, BLADE)).set(stands(2, 3, 180, SPRING, EYE)).set(p -> foe(p, 0, 3.4, false)).at(0, p -> AssemblyPreviewLink.surge(p, true)).at(30, NewPowersPreview::strike).at(42, NewPowersPreview::strike).shoot(4, 12, 24, 31, 33, 36, 43, 45));
        // What the tree adds.
        s.add(node("h01-scattershot", field, 20, "matter_assembly_scattershot").set(AssemblyScenes::crowd).shoot(1, 2, 3, 4, 6, 9));
        s.add(node("h02-round-trip", high, 20, "matter_assembly_round_trip").set(AssemblyScenes::one).shoot(1, 4, 8, 12, 16, 22));
        s.add(node("h03-ballista", field, 20, "matter_assembly_ballista").set(p -> foe(p, 0, 9, false)).shoot(2, 6, 10, 14, 18, 22, 26, 30, 44, 60));
        s.add(node("h04-ballista-loaded", field, 20, "matter_assembly_ballista").set(p -> { foe(p, 0, 9, false); look(p, 0, 0, 3.5); }).at(24, p -> { look(p, 0, .4, 3.5); pressed(p, "h04", blade, Press.SNEAK); }).at(25, p -> AssemblyPreviewLink.release(p, blade)).shoot(12, 22, 27, 32, 40, 44, 48, 60));
        s.add(node("h05-kaleidoscope", field, 20, "matter_assembly_faultline").set(AssemblyScenes::one).at(16, p -> pressed(p, "h05", blade, Press.TAP)).at(17, p -> AssemblyPreviewLink.release(p, blade)).shoot(2, 6, 10, 16, 18, 20, 24, 30, 50));
        s.add(new Scene("h06-chain", rows).with(20, "matter_assembly_one_thing_leads_to_another").set(stands(3, 6, 180, PLATE, BLADE)).set(stands(0, 6, 180, PLATE, SPRING)).set(stands(-3, 6, 180, SPRING, EYE)).set(p -> { for (int x = -3; x <= 3; x += 3) foe(p, x, 6.4, false); }).at(4, p -> AssemblyPreviewLink.go(OUT.get(OUT.size() - 3))).shoot(5, 8, 12, 16, 20, 26));
        s.add(node("h07-switchback", Lens.still(-12, 7, 1, 0, 2.6, 5), 20, "matter_assembly_switchback").set(p -> look(p, 0, 4, 5)).shoot(2, 5, 8, 12, 16, 24, 34));
        s.add(node("h08-felled-span", over, 20, "matter_assembly_felled_span").set(AssemblyScenes::one).shoot(2, 8, 14, 20, 26, 32, 40, 54));
        s.add(node("h09-drawbridge", Lens.still(-17, 8, 3, 0, 5, 11), 20, "matter_assembly_drawbridge").set(p -> look(p, 0, 4.6, 7)).at(44, AssemblyPreviewLink::bridge).shoot(2, 5, 8, 12, 16, 26, 40, 46, 50, 56));
        s.add(node("h10-flat-pack", field, 20, "matter_assembly_flat_pack").set(stands(0, 3.4, 180, PLATE, BLADE)).set(p -> look(p, 0, 1, 3.4)).shoot(1, 4, 8, 14, 22));
        s.add(node("h11-shelter", over, 20, "matter_assembly_shelter").shoot(2, 8, 16, 26, 40));
        s.add(node("h12-breakaway", near, 20, "matter_assembly_breakaway").set(p -> { friend(p, 0, 2.4); look(p, 0, 1.4, 2.4); }).shoot(2, 6, 12, 20, 30));
        s.add(node("h13-threshold", field, 20, "matter_assembly_threshold").set(plate(0, 3, Direction.SOUTH, false, 5)).set(p -> look(p, 0, 1, 3)).shoot(2, 8, 16, 26));
        s.add(node("h14-cradle", over, 20, "matter_assembly_cradle").set(p -> friend(p, 0, 5)).at(-1, p -> { Mates.one(0).teleportTo(p.getX(), p.getY() + 9, p.getZ() + 5); Mates.one(0).setPos(p.getX(), p.getY() + 9, p.getZ() + 5); look(p, 0, 9, 5); }).shoot(2, 5, 8, 14, 20, 30));
        s.add(new Scene("h15-hinge", field).with(20, "matter_assembly_hinge").set(plate(0, 3, Direction.SOUTH, false, 2)).set(p -> { foe(p, 0, 4.4, false); look(p, 0, 1, 3); }).at(4, p -> pressed(p, "h15", plate, Press.TAP)).at(5, p -> AssemblyPreviewLink.release(p, plate)).shoot(3, 5, 7, 9, 12, 18, 26));
        s.add(new Scene("h16-lift", Lens.still(-11, 8, 1, 0, 4.5, 5)).with(20).set(p -> { for (int x = -2; x < 3; x++) for (int y = 0; y < 9; y++) block(p, x, y, 5, Blocks.STONE_BRICKS.defaultBlockState()); }).set(locks(0, 3.6, 0, PLATE, SPRING, WHEEL)).walk(2, 17).shoot(4, 26, 32, 38, 44, 50, 56, 62, 70, 84));
        // Ultimates.
        s.add(new Scene("i01-design", field).with(20).set(AssemblyScenes::one).at(0, p -> ultimate(p, "forge_cannon")).shoot(4, 14, 26, 36, 44, 54, 60, 64, 67, 69, 72, 80, 90));
        s.add(new Scene("i02-design-bigger", field).with(20).set(AssemblyScenes::one).set(stands(-2.5, -1, 0, PLATE, BLADE)).set(stands(2.5, -1, 0, SPRING, EYE)).set(stands(0, -2.5, 0, PLATE, WHEEL)).at(0, p -> ultimate(p, "forge_cannon")).shoot(4, 14, 54, 60, 67, 69, 74));
        s.add(new Scene("i03-twelve", field).with(20).set(AssemblyScenes::crowd).at(0, p -> ultimate(p, "bulwark_lattice")).shoot(4, 12, 24, 36, 44, 60));
        s.add(new Scene("i04-hospital", over).with(20).set(p -> { friend(p, 1.5, 2); friend(p, -1.5, 2); foe(p, 0, 7, false); }).at(0, p -> ultimate(p, "mending_lattice")).shoot(4, 14, 24, 36, 46, 60));
        // Fighting.
        s.add(strikes("j01-style", NOON)); s.add(strikes("j02-style-night", NIGHT));
        Scene first = new Scene("j04-style-first", FIRST).hud().with(20).set(AssemblyScenes::near);
        for (int n = 0; n < 3; n++) first.at(n * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        int d = 5;
        for (FightingStyles.Dodge way : FightingStyles.Dodge.values()) s.add(new Scene("j0" + d++ + "-door-" + way.name().toLowerCase(Locale.ROOT), near).with(20).set(AssemblyScenes::near).at(0, step(way)).shoot(1, 3, 6, 10, 16));
        // What nobody tells you.
        s.add(new Scene("t01-cradle", field).with(20).set(p -> { for (int i = 0; i < 5; i++) plate(0, 2 + i, Direction.SOUTH, false, 2).accept(p); foe(p, 0, 7.4, false); look(p, 0, 1, 2); }).at(10, p -> AssemblyPreviewLink.push(p, OUT.get(OUT.size() - 5))).shoot(8, 11, 13, 16, 20, 26));
        s.add(new Scene("t02-lighthouse", Lens.still(-13, 5, 1, 0, 4.5, 8)).time(NIGHT).with(20).set(p -> { for (int i = 0; i < 4; i++) OUT.add(AssemblyPreviewLink.plate(p, at(p, 0, i * 2, 8), Direction.SOUTH, false, 2)); foe(p, 5, 14, false); look(p, 0, 7, 8); }).at(12, p -> AssemblyPreviewLink.eyeOn(p, at(p, 0, 8, 8))).shoot(10, 24, 40, 60, 80));
        // The awakening.
        for (boolean night : BOTH) s.add(new Scene("l01-awakens" + dark(night), Lens.still(-2.4, 2, 3.4, 0, 1.4, 0)).time(when(night)).at(0, NewPowersPreview::awakens).shoot(2, 8, 14, 20, 24, 30, 36, 40, 46, 50, 53, 56, 60, 66, 70, 76));
        return s;
    }
    private static final Consumer<ServerPlayer> TOWARDS = p -> look(p, 0, 1.3, 4);
    private static void shoots(ServerPlayer p, double z) {
        var arrow = new net.minecraft.world.entity.projectile.Arrow(p.serverLevel(), p.getX(), p.getY() + 1.4, p.getZ() + z - .8, new ItemStack(Items.ARROW), null);
        arrow.setOwner(actor(0)); arrow.shoot(0, .02, -1, 1.6F, 0); p.serverLevel().addFreshEntity(arrow);
    }
}
