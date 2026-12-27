package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.turning.NoonFight;
import com.jayptucker.heroesevolved.turning.NoonGeometry;
import com.jayptucker.heroesevolved.turning.NoonMoves.Move;
import com.jayptucker.heroesevolved.turning.Turning;
import com.jayptucker.heroesevolved.turning.TurningCommands;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The Director's fight and the push at a Noonday the new world really made: the dome going up, each of his moves winding up
 * and landing, a mirror breaking, his phases, his end, the two rings, the flare thrown back, and a turned mast from far off.
 * {@code ./gradlew runClient --init-script tools/noon-preview.init.gradle [-Pparts=dome,moves,phases,end,push,item,masts]};
 * and what comes before and after it: {@code -Pparts=neighbour,signs,mast,town,landing};
 * shots land in {@code build/noon-preview/screenshots/}. Coordinates are the drawing's (NoonGeometry).
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class NoonPreview {
    private interface Step { boolean run(Minecraft mc, ServerPlayer p); }
    private record Shot(String name) {}
    private static final List<Object> SCRIPT = new ArrayList<>();
    private static final AtomicInteger STATE = new AtomicInteger();   // 0 idle, 1 running, 2 done, 3 not yet
    private static final Set<String> PARTS = Set.of(System.getProperty("heroes.preview.noon.parts", "dome,moves,phases,end,push,item,masts").split(","));
    private static boolean started;
    private static int ticks, age, index, waitUntil, retries, expected, taken, failures;
    /** Frames drawn since the lens moved: a slow computer draws fewer than there are ticks, and would photograph the place before. */
    private static int drawn;
    private static String pending;
    private static OutpostStructure.Site site;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.noon"); }
    private static void fail(String why) { failures++; System.out.println("NOON FAIL " + why); }
    private static void run(Step s) { SCRIPT.add(s); }
    private static void then(java.util.function.Consumer<ServerPlayer> s) { SCRIPT.add((Step) (mc, p) -> { s.accept(p); return true; }); }
    private static void wait(int n) { SCRIPT.add(n); }
    private static void shot(String name) { SCRIPT.add(new Shot(name)); expected++; }
    private static Vec3 spot(double x, double y, double z) { return site.point(x, y, z); }
    /** The camera at drawing coordinates; null: the player's own eyes. */
    private static void camera(double x, double y, double z, double lx, double ly, double lz) { SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> { TempestCamera.fix(spot(x, y, z), spot(lx, ly, lz)); drawn = 0; }); return true; }); }
    private static void eyes(boolean hud) { SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> { TempestCamera.fix(null, null); mc.options.hideGui = !hud; drawn = 0; }); return true; }); }
    private static void hud(boolean on) { SCRIPT.add((Step) (mc, p) -> { mc.execute(() -> mc.options.hideGui = !on); return true; }); }
    private static void stand(double x, double z, double lx, double lz) {
        then(p -> { Vec3 at = spot(x, NoonGeometry.FLOOR, z), to = spot(lx, NoonGeometry.FLOOR, lz).subtract(at); p.teleportTo(p.serverLevel(), at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), 0); });
    }
    /** How often the step now waiting has asked. */
    private static int tries;
    /** Him, at a spot, looking at the player. */
    private static void him(double x, double z) {
        run((mc, p) -> {
            var d = NoonFight.now() == null ? null : NoonFight.now().director();
            if (d == null && ++tries < 600) return false;                      // on a slow computer he takes his time to come out
            tries = 0;
            if (d == null) { fail("he isn't there"); return true; }
            Vec3 at = spot(x, NoonGeometry.FLOOR, z);
            d.teleportTo(at.x, at.y, at.z);
            NoonFight.hold(400);
            return true;
        });
    }
    /** {@code move} from the start, photographed at each of {@code at} (ticks in, rising). */
    private static void cast(Move move, String name, int... at) {
        run((mc, p) -> {
            p.setHealth(p.getMaxHealth()); p.clearFire(); NoonFight.hold(400);
            if (!NoonFight.castNow(move) && ++tries < 300) return false;       // he hasn't finished what he has to say
            if (tries >= 300) fail(name + " wouldn't start");
            tries = 0;
            return true;
        });
        int was = 0;
        for (int t : at) { wait(t - was); was = t; shot(name + "-" + t); }
        wait(move == Move.WICK ? 100 : 36);
    }

    private static void build() {
        if (PARTS.contains("neighbour")) neighbour();
        if (PARTS.contains("signs")) signs();
        if (PARTS.contains("mast")) mast();
        if (PARTS.contains("town")) town();
        if (PARTS.contains("landing")) landing();
        if (List.of("dome", "moves", "phases", "end", "push", "item", "masts").stream().noneMatch(PARTS::contains)) return;
        run((mc, p) -> { p.setGameMode(GameType.CREATIVE); p.getAbilities().flying = true; p.onUpdateAbilities(); FlareWatch.hitsIn(p.getServer(), 5 * 3_600_000L);
            site = Turning.noonday(NewWorld.world(p.getServer()), BlockPos.ZERO);
            if (site == null) { fail("no Noonday near the middle of the new world"); return true; }
            Vec3 at = spot(20.5, 60, 12.5);
            p.teleportTo(NewWorld.world(p.getServer()), at.x, at.y, at.z, 0, 60);
            System.out.println("NOON at " + BlockPos.containing(at).toShortString() + " turned " + site.turn());
            return true; });
        run((mc, p) -> { for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (!p.serverLevel().isPositionEntityTicking(p.blockPosition().offset(x * 16, 0, z * 16))) return false; return true; });
        wait(100);
        run((mc, p) -> { p.setGameMode(GameType.SURVIVAL); p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1 << 20, 4, false, false)); p.setInvulnerable(false); mc.execute(() -> mc.options.hideGui = true); return true; });
        if (PARTS.contains("dome")) {
            camera(52, 34, -26, 20, 24, 18);
            then(p -> System.out.println("NOON " + TurningCommands.startNow(p, false)));
            wait(16); shot("dome-16"); wait(20); shot("dome-36"); wait(34); shot("dome-70"); wait(26); shot("dome-96");
            camera(20.5, 18.7, 1.5, 20.5, 19.5, 20); wait(20); shot("dome-in");
        } else { then(p -> System.out.println("NOON " + TurningCommands.startNow(p, false))); wait(110); }
        then(p -> NoonFight.hold(4000));
        stand(20.5, 6, 20.5, 18); him(20.5, 16); wait(20);
        camera(14.5, 19.6, 11, 20.5, 18.4, 15.5); wait(6); shot("he-stands");
        run((mc, p) -> {                                           // to his face, wherever he has walked to
            var d = NoonFight.now().director();
            Vec3 at = d.position(), ahead = Vec3.directionFromRotation(0, d.yBodyRot);
            mc.execute(() -> { TempestCamera.fix(at.add(ahead.scale(2.3)).add(ahead.yRot(1.57F).scale(.7)).add(0, 1.75, 0), at.add(0, 1.2, 0)); drawn = 0; });
            return true;
        });
        wait(4); shot("he-close");
        eyes(true); wait(8); shot("eyes-shielded"); hud(false);
        if (PARTS.contains("moves")) {
            him(20.5, 12); stand(20.5, 9.4, 20.5, 14); wait(6);
            camera(14.6, 19.4, 8.4, 20.5, 18, 11); wait(4);
            cast(Move.SWEEP, "sweep", 9, 15, 25);
            him(20.5, 12); stand(20.5, 9, 20.5, 14); wait(4);
            cast(Move.THRUST, "thrust", 8, 17);
            stand(20.5, 4, 20.5, 16); him(20.5, 17); wait(6);
            camera(11.5, 23.5, 5.5, 20.5, 17, 11.5); wait(4);
            cast(Move.LINE, "line", 8, 20, 26);
            cast(Move.FOCUS, "focus", 10, 24, 30);
            stand(20.5, 4, 20.5, 16); him(20.5, 16); wait(4); camera(16, 19.4, 10, 20.5, 18.8, 16); wait(4);
            cast(Move.FLASH, "flash", 24, 31);
            stand(12.4, 5.8, 20.5, 14); him(20.5, 14); wait(6);
            camera(26, 28, 4.6, 17, 16, 12.5); wait(4);
            cast(Move.NOON, "noon", 20, 50, 74, 80);
            him(20.5, 14); camera(16, 19.4, 9.4, 20.5, 19.6, 14); wait(4);
            cast(Move.NOON, "noon-near", 60);
            eyes(true); stand(20.5, 6, 20.5, 14); him(20.5, 14); wait(6);
            cast(Move.NOON, "noon-eyes", 40, 68);
            hud(false);
        }
        if (PARTS.contains("phases")) {
            stand(20.5, 5, 20.5, 16); him(20.5, 15); camera(11.5, 23.5, 5.5, 20.5, 17.5, 14); wait(8);
            then(p -> { var f = NoonFight.now(); f.mirrors().getFirst().hurt(p.damageSources().playerAttack(p), 12); });
            wait(10); camera(14, 20, 5.5, 10.5, 19, 8.5); wait(4); shot("mirror-cracked"); camera(11.5, 23.5, 5.5, 20.5, 17.5, 14); wait(4);
            then(p -> { var f = NoonFight.now(); var m = f.mirrors().getFirst(); for (int i = 0; i < 12 && !m.isRemoved(); i++) m.hurt(p.damageSources().playerAttack(p), 60); if (!m.isRemoved()) fail("the mirror stands"); });
            wait(5); shot("mirror-broken-5"); wait(12); shot("mirror-broken-17"); wait(50);
            then(p -> System.out.println("NOON " + NoonFight.next())); wait(13); shot("phase-two-13"); wait(60); shot("phase-two-guards");
            then(p -> System.out.println("NOON " + NoonFight.next())); wait(75);
            stand(20.5, 5, 20.5, 16); him(20.5, 16); wait(4);
            cast(Move.WICK, "wick", 14, 50, 95);
            eyes(true); stand(20.5, 5, 20.5, 16); him(20.5, 16); wait(4); cast(Move.WICK, "wick-eyes", 80); hud(false);
        }
        if (PARTS.contains("end")) {
            camera(16, 19, 11, 20.5, 18, 16); him(20.5, 16); wait(4);
            then(p -> { for (int i = 0; i < 4 && NoonFight.now() != null && NoonFight.now().stage() == NoonFight.Stage.FIGHT; i++) NoonFight.next(); });
            wait(8); shot("end-8"); wait(24); shot("end-32"); wait(34); shot("end-66"); wait(34);
        } else { then(p -> { TurningCommands.startNow(p, true); }); wait(60); }
        if (PARTS.contains("push")) {
            stand(14.5, 12.5, 20.5, 6); camera(34, 27, -6, 20, 19, 14); wait(20); shot("push-empty");
            then(p -> feed(p, "aurora", 60)); wait(9); shot("push-feed"); stand(26.5, 12.5, 20.5, 6);
            wait(4); then(p -> feed(p, "sunborn", 50)); wait(60); shot("push-half");
            eyes(true); wait(6); shot("push-eyes"); hud(false);
            camera(62, 40, -44, 20, 34, 30); wait(6); shot("push-far");
            then(p -> NoonFight.next()); wait(30); shot("turn-30"); wait(30); shot("turn-60"); wait(60); shot("turn-120"); wait(30); shot("turn-150");
            run((mc, p) -> { mc.execute(() -> { Vec3 eye = spot(20.5, 40, -30); float a = mc.level.getTimeOfDay(0) * net.minecraft.util.Mth.TWO_PI; TempestCamera.fix(eye, eye.add(-Math.sin(a) * 40, Math.cos(a) * 40, 0)); }); return true; });
            wait(6); shot("turn-sky-after"); wait(90);
            run((mc, p) -> { if (!FlareWatch.turned(p.getServer())) fail("the flare isn't turned"); return true; });
        }
        if (PARTS.contains("item")) {
            run((mc, p) -> { NoonFight.stop(); return true; });
            then(p -> { p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(com.jayptucker.heroesevolved.registry.ModItems.NOON_GLASS.get())); });
            stand(20.5, 4, 20.5, 16); eyes(true); wait(12); shot("glass-hand");
            camera(18, 18.8, 6.6, 20.5, 18.1, 4); hud(false); wait(6); shot("glass-held");
            then(p -> { p.setXRot(20); }); eyes(true);
            then(p -> { p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot(), 14); });
            wait(6); then(p -> p.gameMode.useItem(p, p.level(), p.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND)); wait(10); shot("glass-mark"); wait(6); shot("glass-lands"); wait(10);
        }
        if (PARTS.contains("masts")) {
            hud(false);
            run((mc, p) -> { NoonFight.stop(); return true; });
            then(p -> p.getServer().overworld().setDayTime(18_000));   // the new world only borrows the clock
            camera(20.5, 40, -20, 20.5, 62, 60); wait(30); shot("masts-night");
        }
    }

    // ------------------------------------------------------------------
    // Before it, and after: Guynorman, the signs, a mast, the towns, the landing
    // ------------------------------------------------------------------

    private interface View { Vec3[] of(ServerLevel level, ServerPlayer p); }
    private static void view(View v) { run((mc, p) -> { Vec3[] at = v.of(p.serverLevel(), p); mc.execute(() -> { TempestCamera.fix(at[0], at[1]); mc.options.hideGui = true; }); return true; }); }
    private static void time(long t) { then(p -> p.getServer().overworld().setDayTime(t)); }
    private static ServerLevel world(ServerPlayer p) { return NewWorld.world(p.getServer()); }
    private static BlockPos bell(ServerPlayer p) { return com.jayptucker.heroesevolved.turning.TurningData.get(p.getServer()).town; }

    /** To Guynorman's town, and waits for him. */
    private static void home() {
        run((mc, p) -> { p.setGameMode(GameType.CREATIVE); System.out.println("NOON " + TurningCommands.visit(p)); return true; });
        run((mc, p) -> com.jayptucker.heroesevolved.turning.Neighbour.guynorman() != null && bell(p) != null);
        wait(100);
    }
    private static void say(String reply) {
        then(p -> {
            var talk = com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p);
            if (talk == null) { fail("nobody is talking"); return; }
            for (int i = 0; i < 12 && !talk.asking() && !talk.over(); i++) com.jayptucker.heroesevolved.story.dialogue.Dialogue.advance(p);
            int at = com.jayptucker.heroesevolved.story.dialogue.Dialogue.replies(talk).indexOf(reply);
            if (at < 0) { fail("no reply \"" + reply + "\" in " + com.jayptucker.heroesevolved.story.dialogue.Dialogue.replies(talk)); return; }
            com.jayptucker.heroesevolved.story.dialogue.Dialogue.choose(p, at);
        });
    }
    private static void hush() { then(com.jayptucker.heroesevolved.story.dialogue.Dialogue::quit); wait(6); }
    private static void greet() {
        then(p -> { var g = com.jayptucker.heroesevolved.turning.Neighbour.guynorman(); if (g == null) { fail("he isn't in"); return; }
            Vec3 by = g.position().add(g.getLookAngle().multiply(1, 0, 1).normalize().scale(2.2));
            p.teleportTo(p.serverLevel(), by.x, by.y, by.z, 0, 0);
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, g.getEyePosition());
            com.jayptucker.heroesevolved.turning.Neighbour.talk(p, g); });
        wait(20);
    }
    private static Vec3[] portrait(ServerLevel level, net.minecraft.world.entity.LivingEntity who, double far) {
        return com.jayptucker.heroesevolved.town.LastDaysScenes.portrait(level, who.getEyePosition(), who.getYHeadRot(), far);
    }

    private static void neighbour() {
        time(6000);
        home();
        run((mc, p) -> com.jayptucker.heroesevolved.turning.Neighbour.guynorman() != null);
        wait(40);
        view((l, p) -> portrait(l, com.jayptucker.heroesevolved.turning.Neighbour.guynorman(), 4.5)); wait(10); shot("guy-day");
        eyes(true); greet(); wait(60); shot("guy-hello");
        say("Guynorman?"); wait(80); shot("guy-how");
        hush(); greet(); wait(70); shot("guy-menu"); say("What's wrong with the sky?"); wait(110); shot("guy-sky"); hush();
        then(FlareWatch::found); wait(40); shot("found"); greet(); wait(50); shot("guy-readings-menu");
        say("Read this. It's from the Bureau."); wait(80); shot("guy-readings");
        then(p -> { var t = com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p); for (int i = 0; i < 20 && t != null && !t.asking(); i++) com.jayptucker.heroesevolved.story.dialogue.Dialogue.advance(p); });
        wait(20); hush();
        then(p -> { for (int i = 0; i < p.getInventory().items.size(); i++) if (p.getInventory().items.get(i).is(net.minecraft.world.item.Items.FILLED_MAP)) { ItemStack map = p.getInventory().items.get(i); p.getInventory().items.set(i, ItemStack.EMPTY); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, map); p.setXRot(60); System.out.println("NOON map " + map.getHoverName().getString()); return; } fail("no map to a mast"); });
        then(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot(), 50)); wait(60); shot("guy-map");
        then(p -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        time(15_000); wait(260);
        view((l, p) -> portrait(l, com.jayptucker.heroesevolved.turning.Neighbour.guynorman(), 5)); wait(10); shot("guy-night");
        then(p -> FlareWatch.clear(p.getServer()));
    }

    /** From outside his town: the sky by night, the scar on the sun, and the lamps faltering. */
    private static void signs() {
        time(15_000);
        home();
        then(p -> FlareWatch.clear(p.getServer()));
        wait(120);
        view((l, p) -> { Vec3 d = Vec3.atCenterOf(com.jayptucker.heroesevolved.turning.TurningData.get(p.getServer()).home.cell(10, 0, 10)); return new Vec3[] {d.add(-34, 9, 34), d.add(0, 16, 0)}; });
        wait(60); shot("signs-night");
        view((l, p) -> com.jayptucker.heroesevolved.town.LastDaysScenes.street(l, bell(p))); wait(60); shot("signs-lamps-on");
        then(p -> { Vec3[] v = com.jayptucker.heroesevolved.town.LastDaysScenes.street(p.serverLevel(), bell(p)); if (!com.jayptucker.heroesevolved.flare.PowerDip.strike(p.serverLevel(), BlockPos.containing(v[0].lerp(v[1], .35)), com.jayptucker.heroesevolved.flare.PowerDip.Kind.BROWNOUT)) fail("nothing to falter"); });
        wait(24); shot("signs-lamps-low"); wait(100); shot("signs-lamps-back");
        time(3500); wait(40);
        run((mc, p) -> { Vec3 eye = Vec3.atCenterOf(bell(p)).add(0, 12, 0); mc.execute(() -> { float a = mc.level.getTimeOfDay(0) * net.minecraft.util.Mth.TWO_PI; TempestCamera.fix(eye, eye.add(-Math.sin(a) * 40, Math.cos(a) * 40, 0)); mc.options.hideGui = true; }); return true; });
        wait(20); shot("signs-sun");
    }

    /** The nearest relay station: the coil filling, who comes, and what goes up. */
    private static void mast() {
        time(4000);
        run((mc, p) -> { p.setGameMode(GameType.CREATIVE); TurningCommands.plan(p.getServer());
            site = com.jayptucker.heroesevolved.turning.Masts.nearest(world(p), BlockPos.ZERO);
            if (site == null) { fail("no relay station"); return true; }
            BlockPos foot = com.jayptucker.heroesevolved.turning.Masts.foot(site);
            p.teleportTo(world(p), foot.getX() + .5, foot.getY(), foot.getZ() + .5, 0, 0);
            System.out.println("NOON a mast at " + foot.toShortString()); return true; });
        run((mc, p) -> { for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (!p.serverLevel().isPositionEntityTicking(p.blockPosition().offset(x * 16, 0, z * 16))) return false; return true; });
        wait(100);
        then(p -> { p.setGameMode(GameType.SURVIVAL); p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1 << 20, 4, false, false)); });
        // Dead, half plugged in, and with all its electricity: close by, and from off.
        view((l, p) -> socket(l, 2.6)); wait(20); shot("mast-socket-dead");
        eyes(true); then(p -> { BlockPos f = com.jayptucker.heroesevolved.turning.Masts.foot(site); Vec3[] v = socket(p.serverLevel(), 3.2); p.teleportTo(p.serverLevel(), v[0].x, f.getY(), v[0].z, 0, 0); p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, v[1]); });
        wait(10); then(POWER); wait(6); shot("mast-power-refused");
        then(p -> plug(p, .45F)); wait(50); shot("mast-status-half");
        view((l, p) -> socket(l, 2.6)); wait(8); shot("mast-socket-half");
        view((l, p) -> off(26, 9, 15)); wait(8); shot("mast-half"); time(17_000); wait(40); shot("mast-half-night"); time(4000); wait(20);
        then(p -> plug(p, 1)); wait(50); shot("mast-powered"); view((l, p) -> socket(l, 2.6)); wait(8); shot("mast-socket-powered");
        eyes(true);
        then(POWER);
        wait(14); shot("mast-charge");
        view((l, p) -> { Vec3 a = p.position(); return new Vec3[] {a.add(-9, 7, -9), a.add(0, 2, 0)}; }); wait(6); then(GUARDS); wait(74); then(GUARDS); shot("mast-guards"); wait(60); then(GUARDS); shot("mast-guards-near");
        view((l, p) -> { var g = l.getEntitiesOfClass(com.jayptucker.heroesevolved.outpost.MeridianGuard.class, new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(70)); if (g.isEmpty()) { fail("no guard came"); return new Vec3[] {p.position(), p.position().add(1, 0, 0)}; }
            Vec3 at = g.getFirst().position(); return new Vec3[] {at.add(5, 4, 5), at.add(0, 1, 0)}; }); wait(6); shot("mast-guard-close");
        then(POWER); then(POWER); view((l, p) -> off(26, 9, 15)); wait(50); shot("mast-coil"); time(17_000); wait(40); shot("mast-coil-night"); time(4000);
        then(p -> { for (int i = 0; i < 6; i++) POWER.accept(p); });
        view((l, p) -> { Vec3 a = p.position(); return new Vec3[] {a.add(-46, 16, -40), a.add(0, 30, 0)}; }); wait(50); shot("mast-turned");
        time(17_000); wait(40); shot("mast-turned-night");
        time(4000);
        view((l, p) -> socket(l, 2.6)); wait(20); shot("mast-socket-turned");
    }
    private static final java.util.function.Consumer<ServerPlayer> POWER = p -> Turning.used(p, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", "pyrokinesis"), 80);
    /** The side of its socket a cable would come to, seen from {@code far} off. */
    private static Vec3[] socket(ServerLevel l, double far) {
        BlockPos foot = com.jayptucker.heroesevolved.turning.Masts.foot(site);
        var side = net.minecraft.core.Direction.Plane.HORIZONTAL.stream().filter(d -> l.isEmptyBlock(foot.relative(d))).findFirst().orElse(net.minecraft.core.Direction.SOUTH);
        Vec3 at = Vec3.atCenterOf(foot), out = Vec3.atLowerCornerOf(side.getNormal()), across = new Vec3(-out.z, 0, out.x);
        return new Vec3[] {at.add(out.scale(far)).add(across.scale(far * .35)).add(0, far * .3, 0), at};
    }
    /** The whole mast. */
    private static Vec3[] off(double far, double up, double at) {
        Vec3 foot = Vec3.atBottomCenterOf(com.jayptucker.heroesevolved.turning.Masts.foot(site));
        return new Vec3[] {foot.add(-far * .8, up, -far * .6), foot.add(0, at, 0)};
    }
    /** As if a cable had filled it so far. */
    private static void plug(ServerPlayer p, float share) {
        var plug = p.serverLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, com.jayptucker.heroesevolved.turning.Masts.foot(site), null);
        if (plug == null) { fail("no socket at the mast's foot"); return; }
        for (int i = 0; i < 40 && plug.getEnergyStored() < plug.getMaxEnergyStored() * share; i++) plug.receiveEnergy((int) (plug.getMaxEnergyStored() * share) - plug.getEnergyStored(), false);
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(com.jayptucker.heroesevolved.turning.Masts.foot(site)));
    }

    private static final java.util.function.Consumer<ServerPlayer> GUARDS = p -> p.serverLevel().getEntitiesOfClass(com.jayptucker.heroesevolved.outpost.MeridianGuard.class, new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(70))
            .forEach(g -> System.out.println("NOON guard " + Math.round(g.distanceTo(p)) + " blocks off at " + g.blockPosition().toShortString() + ", after " + (g.getTarget() == null ? "nobody" : g.getTarget().getName().getString()) + (g.getNavigation().isInProgress() ? ", walking" : ", standing") + (g.aiming() ? ", aiming" : "")));

    private static void street(String name) {
        then(p -> System.out.println("NOON " + com.jayptucker.heroesevolved.town.LastDaysScenes.all(p.serverLevel(), bell(p))));
        view((l, p) -> com.jayptucker.heroesevolved.town.LastDaysScenes.street(l, bell(p))); wait(70); shot("town-" + name + "-street");
        view((l, p) -> com.jayptucker.heroesevolved.town.LastDaysScenes.front(l, bell(p), "shops/", 1)); wait(30); shot("town-" + name + "-shop");
        view((l, p) -> com.jayptucker.heroesevolved.town.LastDaysScenes.front(l, bell(p), "houses/", 1)); wait(30); shot("town-" + name + "-house");
    }
    private static void town() {
        time(4000);
        home();
        street("before");
        then(p -> FlareWatch.hitsIn(p.getServer(), 2 * 86_400_000L)); street("days");
        then(p -> FlareWatch.hitsIn(p.getServer(), 2 * 3_600_000L)); street("last");
        then(p -> FlareWatch.turn(p.getServer())); street("after");
        then(p -> FlareWatch.clear(p.getServer()));
    }

    /** What it does to the country round a town: before, as it lands, and three days on. */
    private static void landing() {
        time(4000);
        home();
        View air = (l, p) -> { Vec3 b = Vec3.atCenterOf(bell(p)); return new Vec3[] {b.add(-88, 42, -70), b.add(-30, 0, -20)}; };
        view(air); wait(100); shot("land-before");
        then(p -> FlareWatch.hitsIn(p.getServer(), 0)); wait(120); shot("land-hit");
        then(p -> FlareWatch.hitAgo(p.getServer(), 1)); wait(40);
        then(LANDS); wait(60); shot("land-day-one");
        then(p -> FlareWatch.hitAgo(p.getServer(), 3)); wait(40);
        then(LANDS); wait(60); shot("land-day-three");
        view((l, p) -> com.jayptucker.heroesevolved.town.LastDaysScenes.street(l, bell(p))); wait(60); shot("land-street");
        time(15_000); wait(60); shot("land-street-night");
        then(p -> FlareWatch.clear(p.getServer()));
    }
    /** An hour or so of the flare on the land, at once. */
    private static final java.util.function.Consumer<ServerPlayer> LANDS = p -> {
        ServerLevel level = p.serverLevel();
        var sky = com.jayptucker.heroesevolved.flare.FlareSky.over(level);
        BlockPos b = bell(p);
        for (int i = 0; i < 40_000; i++) {
            BlockPos at = b.offset(level.random.nextInt(180) - 120, 0, level.random.nextInt(180) - 120);
            if (level.hasChunkAt(at)) com.jayptucker.heroesevolved.flare.FlareLand.column(level, at, level.random, sky.heat(), sky.swelter(), true, false);
        }
        System.out.println("NOON land at heat " + sky.heat() + ", swelter " + sky.swelter());
    };

    /** The camera's own player must outlive every blow, and anything but the script that hurts him is a fault. */
    @SubscribeEvent public static void keep(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) {
        if (!on() || age < 60) return;
        for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) { p.setHealth(p.getMaxHealth()); p.clearFire(); }
    }
    @SubscribeEvent public static void hurt(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) {
        if (!on()) return;
        if (e.getEntity() instanceof ServerPlayer) { e.setAmount(Math.min(e.getAmount(), 6)); return; }
        if (e.getEntity() instanceof com.jayptucker.heroesevolved.turning.DirectorEntity && !(e.getSource().getEntity() instanceof ServerPlayer))
            System.out.println("NOON he is hurt " + e.getAmount() + " by " + e.getSource() + " from " + e.getSource().getEntity());
    }

    private static void feed(ServerPlayer p, String power, int cost) {
        for (int i = 0; i < 3; i++) Turning.used(p, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", power), cost);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            mc.options.gamma().set(.5);
            mc.options.renderDistance().set(10);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Noon-" + System.currentTimeMillis(),
                    new LevelSettings("Noon preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(Long.getLong("heroes.preview.noon.seed", 20261221L), true, false),
                    access -> access.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        age++;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (age == 60) {
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(p);
                com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
                p.setGameMode(GameType.CREATIVE);
            });
            build();
            waitUntil = age + 40;
            return;
        }
        if (age < 60 || age < waitUntil || pending != null) return;
        while (true) {
            if (index >= SCRIPT.size()) {
                if (index++ == SCRIPT.size()) {
                    System.out.println("NOON took " + taken + " of " + expected + ", " + failures + " failure(s)");
                    if (failures > 0 || taken < expected) PreviewQuiet.report("NOON FAIL " + failures + " failure(s), " + taken + " of " + expected + " shots");
                    PreviewQuiet.quit();
                }
                return;
            }
            Object next = SCRIPT.get(index);
            if (next instanceof Integer n) { index++; waitUntil = age + n; if (n > 0) return; continue; }
            if (next instanceof Shot s) { index++; pending = s.name; return; }
            Step step = (Step) next;
            if (STATE.get() == 0) {
                STATE.set(1);
                server.execute(() -> {
                    boolean done = true;
                    try { done = step.run(mc, server.getPlayerList().getPlayer(id)); } catch (RuntimeException error) { fail("step " + index + ": " + error); error.printStackTrace(); }
                    STATE.set(done ? 2 : 3);
                });
                return;
            }
            if (STATE.get() == 1) return;
            if (STATE.getAndSet(0) == 3 && ++retries < 900) { waitUntil = age + 2; return; }
            index++;
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (!on()) return;
        if (++drawn < 4 || pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path dir = mc.gameDirectory.toPath().resolve("screenshots");
            Files.createDirectories(dir);
            image.writeToFile(dir.resolve(pending + ".png"));
            taken++;
            System.out.println("NOON_CAPTURE " + pending);
        } catch (Exception error) { PreviewQuiet.report("NOON FAIL capture: " + error); }
        pending = null;
    }
}
