package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedMoves.Move;
import com.jayptucker.heroesevolved.speed.SpeedPreviewLink;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Lens;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.uitest.NewPowersPreview.*;
import static com.jayptucker.heroesevolved.uitest.RemadeScenes.*;

/** Superspeed's scenes for {@link NewPowersPreview} ({@code -Ppower=superspeed}): the wake and what's in it, stopping, and each of the five keys by each way it can be pressed. */
final class SpeedScenes {
    private SpeedScenes() {}

    private static final boolean[] BOTH = {false, true};

    private static Scene out(String name, Lens lens, Move move, Press how, int until) { return new Scene(name, lens).with(20).at(0, p -> pressed(p, name, move, how)).at(until, p -> SpeedPreviewLink.release(p, move)); }
    private static void pressed(ServerPlayer p, String name, Move move, Press how) { if (!SpeedPreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }
    private static LivingEntity actor(int i) { return (LivingEntity) ACTORS.get(i); }
    private static void one(ServerPlayer p) { foe(p, 0, 2.6, false); }
    private static void far(ServerPlayer p) { foe(p, 0, 9, false); }
    private static void three(ServerPlayer p) { foe(p, 0, 5, false); foe(p, 2.2, 6, false); foe(p, -2, 6.6, false); }
    /** Stood along the way they're going to run. */
    private static Consumer<ServerPlayer> road(double... z) { return p -> { for (int i = 0; i < z.length; i++) foe(p, i % 2 == 0 ? 1 : -1.1, z[i], false); }; }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> { FightingStyles.dodge(p, way); Press.dodge(p, actor(0)); }; }
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }
    private static Consumer<ServerPlayer> ground(Block of) { return p -> { for (int x = -4; x <= 4; x++) for (int z = -3; z <= 40; z++) block(p, x, -1, z, of.defaultBlockState()); }; }
    private static Consumer<ServerPlayer> wall(int z) { return p -> { for (int x = -4; x <= 4; x++) for (int y = 0; y < 5; y++) block(p, x, y, z, Blocks.STONE_BRICKS.defaultBlockState()); }; }
    private static Consumer<ServerPlayer> go(int gear) { return p -> SpeedPreviewLink.go(p, gear); }
    /** Looking there from wherever they are, and still going. */
    private static Consumer<ServerPlayer> aim(double x, double y, double z) {
        return p -> {
            Vec3 to = anchor.add(x, y, z).subtract(p.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, pitch, java.util.EnumSet.of(net.minecraft.world.entity.RelativeMovement.X, net.minecraft.world.entity.RelativeMovement.Y, net.minecraft.world.entity.RelativeMovement.Z));
        };
    }
    private static int when(boolean night) { return night ? NIGHT : NOON; }
    private static String dark(boolean night) { return night ? "-night" : ""; }

    static List<Scene> all() {
        Move run = Move.RUN, blitz = Move.BLITZ, stop = Move.STOP, arms = Move.ARMS, lap = Move.CYCLONE;
        Lens beside = Lens.along(-6, 2.2, -1.5, 0, 1, -2.5), long_ = Lens.along(-10, 4, -3, 0, .8, -4), heels = Lens.along(-2.6, 1.3, 2.2, 0, .8, -1), after = Lens.along(-8, 3, 5, 0, 1, 3);
        Lens field = Lens.still(-9, 5, 0, 0, .8, 5), high = Lens.still(-8, 10, -5, 0, 0, 3), near = Lens.still(-4.4, 2, 2.6, 0, 1.1, .8);
        List<Scene> s = new ArrayList<>();
        // The wake.
        for (boolean night : BOTH) {
            s.add(new Scene("a01-empty" + dark(night), beside).time(when(night)).with(20).at(-13, go(0)).run(-12, 30).shoot(-4, 2, 8, 14, 20));
            s.add(new Scene("a02-five" + dark(night), long_).time(when(night)).with(20).set(road(4, 7, 9, 12, 14)).at(-13, go(0)).run(-12, 30).shoot(0, 4, 8, 12, 16, 22));
        }
        s.add(new Scene("a03-level-one", beside).with(1).set(road(4, 7)).at(-13, go(2)).run(-12, 40).shoot(-4, 4, 12, 20, 28));
        s.add(new Scene("a04-heavy", beside).with(1).set(road(3, 4, 5, 6, 7, 8)).at(-13, go(2)).run(-12, 44).shoot(16, 26, 36));
        s.add(new Scene("a05-heels", heels).with(20).at(-13, go(0)).run(-12, 30).shoot(0, 1, 2, 3, 12));
        s.add(new Scene("a06-standing", Lens.still(-2.4, 1.2, 2, 0, .6, 0)).with(20).at(-4, go(1)).shoot(2, 8, 14));
        s.add(new Scene("a07-sand", long_).with(20).set(ground(Blocks.SAND)).set(road(6, 9)).at(-13, go(0)).run(-12, 24).shoot(0, 6, 12, 18));
        s.add(new Scene("a08-snow", long_).with(20).set(ground(Blocks.SNOW_BLOCK)).set(road(6, 9)).at(-13, go(0)).run(-12, 24).shoot(6, 12, 18));
        s.add(new Scene("a09-items", beside).with(20).set(p -> { for (int i = 0; i < 6; i++) { var e = new net.minecraft.world.entity.item.ItemEntity(p.serverLevel(), p.getX() + (i % 2 == 0 ? .8 : -.8), p.getY(), p.getZ() + 5 + i, new ItemStack(i % 2 == 0 ? Items.APPLE : Items.GOLD_INGOT)); e.setPickUpDelay(200); p.serverLevel().addFreshEntity(e); ACTORS.add(e); } }).at(-13, go(0)).run(-12, 24).shoot(4, 10, 16));
        s.add(new Scene("a10-first", FIRST).hud().with(20).set(road(6, 9, 12)).at(-13, go(0)).run(-12, 30).shoot(0, 6, 12, 18));
        s.add(new Scene("a11-back", BACK).hud().with(20).set(road(6, 9, 12)).at(-13, go(0)).run(-12, 30).shoot(0, 6, 12, 18));
        // Accelerate.
        s.add(out("b01-off", near, run, Press.TAP, 1).run(2, 20).shoot(1, 2, 4, 7, 12));
        for (boolean night : BOTH) s.add(out("b02-wind" + dark(night), near, run, Press.TAP, 26).time(when(night)).run(24, 50).shoot(4, 12, 20, 26, 28, 31, 36));
        s.add(out("b03-kick", WIDE, run, Press.AIR, 1).at(-8, go(3)).at(-7, hop(.9)).shoot(1, 2, 4, 7, 11));
        s.add(out("b04-swerve", after, run, Press.SPRINT, 1).set(road(-4, -2)).at(-13, go(0)).run(-12, 16).shoot(1, 3, 5, 8, 12));
        s.add(out("b05-hush", near, run, Press.SNEAK, 1).at(-10, go(3)).shoot(2, 8, 16));
        s.add(out("b06-gone", near, run, Press.DODGE, 1).set(SpeedScenes::one).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 2, 4, 7, 12));
        // Blitz.
        for (boolean night : BOTH) s.add(out("c01-through" + dark(night), field, blitz, Press.TAP, 1).time(when(night)).set(p -> foe(p, 0, 7, false)).shoot(1, 2, 3, 5, 8, 13));
        s.add(out("c02-line", high, blitz, Press.TAP, 26).set(SpeedScenes::three).shoot(8, 18, 26, 27, 28, 30, 34, 40));
        s.add(out("c03-dive", WIDE, blitz, Press.AIR, 1).set(SpeedScenes::three).at(-7, hop(1.1)).at(-1, aim(0, 0, 6)).shoot(1, 3, 5, 8, 12, 16));
        s.add(out("c04-shoulder", beside, blitz, Press.SPRINT, 1).set(road(20, 23, 26)).at(-13, go(0)).run(-12, 24).shoot(1, 4, 8, 13));
        s.add(out("c05-snatch", field, blitz, Press.SNEAK, 1).set(p -> { Mob m = foe(p, 0, 7, false); m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD)); }).shoot(1, 3, 6, 10));
        s.add(out("c06-behind", field, blitz, Press.DODGE, 1).set(SpeedScenes::one).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 2, 4, 7, 12));
        s.add(out("c07-through-first", FIRST, blitz, Press.TAP, 1).hud().set(p -> foe(p, 0, 7, false)).shoot(1, 2, 4, 8));
        // Full Stop.
        for (boolean night : BOTH) s.add(new Scene("d01-stop" + dark(night), after).time(when(night)).with(20).set(road(1, 3, 5, 7, 9)).at(-13, go(0)).run(-12, 0).at(0, p -> pressed(p, "d01", stop, Press.TAP)).at(1, p -> SpeedPreviewLink.release(p, stop)).shoot(-1, 1, 2, 3, 5, 7, 10, 14, 22));
        s.add(new Scene("d02-wall", Lens.along(-9, 4, 4, 0, 1, 4)).with(20).set(road(1, 3, 5, 7)).at(-13, go(0)).run(-12, 0).at(0, p -> { Vec3 at = p.position(); for (int x = -4; x <= 4; x++) for (int y = 0; y < 5; y++) { var b = net.minecraft.core.BlockPos.containing(at.add(x, y, 9)); p.serverLevel().setBlockAndUpdate(b, Blocks.STONE_BRICKS.defaultBlockState()); BLOCKS.add(b); } pressed(p, "d02", stop, Press.TAP); }).at(1, p -> SpeedPreviewLink.release(p, stop)).shoot(3, 5, 7, 9, 12, 18));
        s.add(new Scene("d03-hang", after).with(20).set(road(1, 3, 5, 7)).at(-13, go(0)).run(-12, 0).at(0, p -> pressed(p, "d03", stop, Press.TAP)).at(24, p -> SpeedPreviewLink.release(p, stop)).shoot(6, 12, 18, 24, 26, 29, 34));
        s.add(new Scene("d04-drop", after).with(20).set(road(1, 3, 5)).at(-13, go(0)).run(-12, -6).at(-5, hop(.8)).at(0, p -> pressed(p, "d04", stop, Press.AIR)).at(1, p -> SpeedPreviewLink.release(p, stop)).shoot(1, 3, 5, 8, 12, 18));
        for (boolean night : BOTH) s.add(new Scene("d05-turn" + dark(night), high).time(when(night)).with(20).set(road(-6, -4, -2, 0)).at(-13, go(3)).run(-12, 12).at(0, p -> pressed(p, "d05", stop, Press.SPRINT)).at(1, p -> SpeedPreviewLink.release(p, stop)).shoot(1, 3, 5, 7, 9, 12, 16));
        s.add(new Scene("d06-ease", after).with(20).set(road(1, 3, 5)).at(-13, go(0)).run(-12, 0).at(0, p -> pressed(p, "d06", stop, Press.SNEAK)).at(1, p -> SpeedPreviewLink.release(p, stop)).shoot(2, 6, 12, 20, 30));
        s.add(out("d07-gone", near, stop, Press.DODGE, 1).set(p -> foe(p, 0, 3, false)).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 5, 9));
        s.add(new Scene("d08-stop-first", FIRST).hud().with(20).set(road(1, 3, 5, 7, 9)).at(-13, go(0)).run(-12, 0).at(0, p -> pressed(p, "d08", stop, Press.TAP)).at(1, p -> SpeedPreviewLink.release(p, stop)).shoot(1, 3, 6, 10, 16));
        // Wind Arms.
        for (boolean night : BOTH) s.add(out("e01-clap" + dark(night), field, arms, Press.TAP, 1).time(when(night)).set(SpeedScenes::three).shoot(1, 2, 3, 5, 8, 12));
        for (boolean night : BOTH) s.add(out("e02-arms" + dark(night), near, arms, Press.TAP, 40).time(when(night)).set(p -> foe(p, 0, 8, false)).at(20, p -> arrow(p, 0, 9)).shoot(8, 16, 24, 27, 34));
        s.add(out("e03-below", WIDE, arms, Press.AIR, 1).at(-7, hop(.9)).shoot(1, 3, 6, 10));
        s.add(out("e04-wedge", heels, arms, Press.SPRINT, 1).at(-13, go(0)).run(-12, 24).shoot(2, 6, 10, 16));
        s.add(out("e05-draught", high, arms, Press.SNEAK, 1).set(p -> { for (int i = 0; i < 8; i++) { double a = i * .785; var e = new net.minecraft.world.entity.item.ItemEntity(p.serverLevel(), p.getX() + 6 * Math.cos(a), p.getY(), p.getZ() + 6 * Math.sin(a), new ItemStack(i % 2 == 0 ? Items.APPLE : Items.GOLD_INGOT)); e.setPickUpDelay(200); p.serverLevel().addFreshEntity(e); ACTORS.add(e); } }).shoot(2, 6, 12, 18, 26));
        s.add(out("e06-back", near, arms, Press.DODGE, 1).set(SpeedScenes::one).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 2, 4, 7, 12));
        s.add(out("e07-arms-first", FIRST, arms, Press.TAP, 40).hud().set(p -> foe(p, 0, 8, false)).at(20, p -> arrow(p, 0, 9)).shoot(1, 10, 20, 26, 34));
        // Cyclone.
        for (boolean night : BOTH) s.add(out("f01-lap" + dark(night), high, lap, Press.TAP, 1).time(when(night)).set(SpeedScenes::three).at(-1, p -> look(p, 0, 0, 5)).shoot(1, 3, 6, 9, 13, 18, 26));
        for (boolean night : BOTH) s.add(out("f02-stands" + dark(night), FAR, lap, Press.TAP, 90).time(when(night)).set(SpeedScenes::three).at(-1, p -> look(p, 0, 0, 5)).shoot(12, 24, 40, 60, 80));
        s.add(out("f03-top", FAR, lap, Press.AIR, 1).set(SpeedScenes::three).at(-7, hop(.9)).shoot(1, 4, 8, 14, 22, 32));
        s.add(out("f04-with", beside, lap, Press.SPRINT, 1).set(road(8, 12, 16)).at(-13, go(3)).run(-12, 40).shoot(4, 12, 20, 32));
        s.add(out("f05-backwards", high, lap, Press.SNEAK, 40).set(SpeedScenes::three).at(-1, p -> look(p, 0, 0, 5)).shoot(4, 10, 20, 34));
        s.add(out("f06-tight", near, lap, Press.DODGE, 1).set(SpeedScenes::one).at(-3, step(FightingStyles.Dodge.RIGHT)).shoot(2, 6, 12, 20, 28));
        // Can't Stop.
        for (boolean night : BOTH) s.add(new Scene("g01-cant-stop" + dark(night), long_).time(when(night)).with(20).set(road(4, 7, 9, 12, 14, 17, 20)).at(-13, go(0)).run(-12, 40).at(-2, SpeedPreviewLink::surge).shoot(0, 4, 8, 14, 20, 28));
        s.add(new Scene("g02-cant-stop-first", FIRST).hud().with(20).set(road(4, 7, 9, 12, 14, 17, 20)).at(-13, go(0)).run(-12, 40).at(-2, SpeedPreviewLink::surge).shoot(2, 12, 22));
        s.add(new Scene("g03-falls", after).with(20).at(-13, go(0)).run(-12, 6).at(-2, SpeedPreviewLink::surge).set(wall(42)).shoot(4, 8, 12, 16, 22, 30));
        // What the tree adds.
        s.add(node("h01-momentum", field, 20, "superspeed_1_1").set(p -> foe(p, 0, 12, false)).shoot(1, 2, 4, 8));
        s.add(node("h02-rescue", high, 20, "superspeed_2_1").set(p -> { Mates.join(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.SUPERSPEED_ID, p.position().add(1, 0, 8), 180, true); }).shoot(1, 4, 8, 12));
        s.add(node("h03-delivery", WIDE, 20, "superspeed_special_delivery").set(p -> foe(p, 0, 4, false)).shoot(2, 6, 12, 18, 24));
        s.add(node("h04-focus", near, 20, "superspeed_0_1").set(SpeedScenes::one).shoot(1, 4, 8, 14));
        s.add(node("h05-perception", field, 20, "superspeed_perception").set(SpeedScenes::three).at(4, p -> arrow(p, 0, 9)).shoot(2, 8, 16, 30));
        s.add(node("h06-perception-first", FIRST, 20, "superspeed_perception").hud().set(SpeedScenes::three).at(4, p -> arrow(p, 0, 9)).shoot(2, 8, 16, 30));
        s.add(node("h07-round", high, 20, "superspeed_lightning_round").set(SpeedScenes::three).shoot(4, 10, 16, 24, 32, 40));
        s.add(node("h08-delayed", near, 20, "superspeed_delayed_reaction").set(SpeedScenes::one).shoot(2, 8, 20, 30, 33, 38));
        s.add(node("h10-mirage", near, 20, "superspeed_mirage").shoot(2, 8, 16));
        s.add(node("h11-watch", near, 20, "superspeed_close_call").set(SpeedScenes::one).at(10, p -> { p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack(actor(0)), 6); }).shoot(4, 11, 14, 20));
        // Ultimates.
        s.add(new Scene("i01-world", FAR).with(20).set(SpeedScenes::far).at(0, p -> ultimate(p, "lightning_flurry")).shoot(6, 16, 30, 44, 50, 54, 60, 68, 76, 84, 92, 100, 108, 116));
        s.add(new Scene("i02-world-close", WIDE).with(20).set(SpeedScenes::far).at(0, p -> ultimate(p, "lightning_flurry")).shoot(6, 46, 52, 58, 66, 74, 82, 90, 98, 106, 114, 124, 134));
        s.add(new Scene("i03-heartbeats", field).with(20).set(SpeedScenes::three).at(0, p -> ultimate(p, "phase_blur")).shoot(6, 20, 40, 60, 90));
        s.add(new Scene("i04-relay", field).with(20).set(p -> { three(p); Mates.join(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.SUPERSPEED_ID, p.position().add(1, 0, 6), 180, true); }).at(0, p -> ultimate(p, "relay_run")).shoot(6, 14, 24, 40, 60));
        // Fighting.
        s.add(strikes("j01-style", NOON)); s.add(strikes("j02-style-night", NIGHT));
        Scene first = new Scene("j04-style-first", FIRST).hud().with(20).set(SpeedScenes::one);
        for (int n = 0; n < 3; n++) first.at(n * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        int d = 5;
        for (FightingStyles.Dodge way : FightingStyles.Dodge.values()) s.add(new Scene("j0" + d++ + "-skid-" + way.name().toLowerCase(java.util.Locale.ROOT), near).with(20).set(SpeedScenes::one).at(0, step(way)).shoot(1, 4, 7, 11));
        for (boolean night : BOTH) s.add(new Scene("k01-awakens" + dark(night), Lens.still(-3.4, 1.9, 5.2, 0, 1.5, 0)).time(when(night)).at(0, NewPowersPreview::awakens).shoot(4, 14, 17, 20, 25, 32, 45, 60));
        // The one before may have ended at a run, and they're still coming off it.
        for (Scene one : s) if (!one.sprints) one.at(-10, p -> { if (p.distanceToSqr(anchor) > .04) p.teleportTo(p.serverLevel(), anchor.x, anchor.y, anchor.z, p.getYRot(), p.getXRot()); });
        return s;
    }
}
