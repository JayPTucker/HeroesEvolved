package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.story.prologue.LastDayFight;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Rescue;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.story.prologue.PrologueTimeline;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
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
import java.util.function.BiConsumer;

/**
 * Plays the Last Day in a fresh world and photographs it, beat by beat, into build/prologue-preview/screenshots/: the
 * apartment, the evening street and Guynorman in the market, the light and the wave, Guynorman under the slab and
 * Theresa up the avenue, Sylar's snatch, the fight, Peter lifting the stone and opening the breach, the cinematic beat by
 * beat, the pod, the frost, the title card and the bunker waking (Pod 14, Guynorman's open pod).
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class ProloguePreview {
    private static boolean started, overworld, taken;
    private static int ticks, step, wakeTicks;
    private static String pending, shot, shotPhase;
    private static int shotAt = -1;

    /** {@code clock}: 0 the phase's own age, 1 the fight's clock, 2 ticks into Peter's rescue, 3 ticks into the cinematic. */
    private record Step(String phase, int age, BiConsumer<MinecraftServer, ServerPlayer> action, String shot, CameraType camera, int clock) {
        Step(String phase, int age, BiConsumer<MinecraftServer, ServerPlayer> action, String shot, CameraType camera) {
            this(phase, age, action, shot, camera, 0);
        }
    }

    /** A step timed on the fight's own clock (it holds while Sylar's snatch plays), not the light's. */
    private static Step onFight(int age, BiConsumer<MinecraftServer, ServerPlayer> action, String shot, CameraType camera) {
        return new Step("light", age, action, shot, camera, 1);
    }

    /** A step timed from Peter's coming for Guynorman. */
    private static Step onRescue(int age, BiConsumer<MinecraftServer, ServerPlayer> action, String shot, CameraType camera) {
        return new Step("light", age, action, shot, camera, 2);
    }

    /** A step timed from the cinematic's start. */
    private static Step onFinale(int age, BiConsumer<MinecraftServer, ServerPlayer> action, String shot) {
        return new Step("cinematic", age, action, shot, null, 3);
    }

    /** Where {@code s} is on its own clock now, or -1 before that clock has begun. */
    private static int clock(Step s, int age) {
        return switch (s.clock) {
            case 1 -> PrologueService.fightTime();
            case 2 -> PrologueService.rescueNow().on() ? PrologueService.sinceLight() - PrologueService.rescueNow().start() : -1;
            case 3 -> PrologueService.finaleNow().on() ? PrologueService.sinceLight() - PrologueService.finaleNow().start() : -1;
            default -> age;
        };
    }

    /** Stands {@code p} at {@code at} looking at {@code target}. */
    private static void look(ServerPlayer p, Vec3 at, Vec3 target) {
        Vec3 d = target.subtract(at.add(0, 1.62, 0));
        stand(p, at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
    }

    /** Where the rescue's slab, Peter's guard and the street mouth are (zero before Peter comes). */
    /** Peter's rescue's clock, and how long each of his lines takes to type. */
    private interface R {
        int FLY = Rescue.FLY, TALK = Rescue.TALK, FIRST = Rescue.FIRST, TALKED = Rescue.TALKED, LIFT = Rescue.LIFT, STRAIN = Rescue.STRAIN,
                RISEN = Rescue.RISEN, THROW = Rescue.THROW, LAND = Rescue.LAND, OPEN_FROM = Rescue.OPEN_FROM, OPEN = Rescue.OPEN;
    }
    private static final int TYPED_0 = com.jayptucker.heroesevolved.story.dialogue.DialogueTiming.ticks(Rescue.LINES[0]),
            TYPED_1 = com.jayptucker.heroesevolved.story.dialogue.DialogueTiming.ticks(Rescue.LINES[1]);

    private static Vec3 slab() { return PrologueService.rescueNow().slab(); }
    private static Vec3 guard() { return PrologueService.rescueNow().guard(); }
    private static Vec3 mouth() { return com.jayptucker.heroesevolved.story.prologue.LastDayFinale.mouth(PrologueService.rescueNow().entry()); }

    /** Sneaks and right-clicks Guynorman, freed, from the road beside him. */
    private static void liftGuy(MinecraftServer s, ServerPlayer p) {
        var guy = guy();
        if (guy == null) return;
        look(p, guy.position().add(-1.8, 0, 0), guy.position());
        p.setShiftKeyDown(true);
        boolean lifted = PrologueService.lift(p, guy.position());
        p.setShiftKeyDown(false);
        System.out.println("PROLOGUE_LIFT_GUY " + lifted + " carrying " + PrologueService.carrying(p));
    }

    /** How much later than before the steps after the snatch come: its longest likely run. */
    private static final int SNATCHED = 175;

    /** The run's length on the default config. STEPS is built when this class loads, before any config is: never {@code get()} here. */
    private static int run() { return PrologueTimeline.run(20 * com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.prologueRunSeconds.getDefault()); }

    private static void stand(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
        p.teleportTo(p.serverLevel(), x, y, z, yaw, pitch);
    }

    /** Relative to the safe house's origin. */
    private static void below(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
        BlockPos o = PrologueService.safeHouse();
        stand(p, o.getX() + x, o.getY() + y, o.getZ() + z, yaw, pitch);
    }

    /** A still camera for a view the player's own path doesn't give (cleared with nulls); see {@code TempestCamera.fix}. */
    private static void camera(net.minecraft.world.phys.Vec3 at, net.minecraft.world.phys.Vec3 lookAt) {
        Minecraft.getInstance().execute(() -> com.jayptucker.heroesevolved.client.effects.TempestCamera.fix(at, lookAt));
    }

    private static net.minecraft.world.phys.Vec3 v(double x, double y, double z) { return new net.minecraft.world.phys.Vec3(x, y, z); }

    /** Relative to the Odessa Arms' north-west corner, on the first floor (apartment 1A, where a lone player wakes). */
    private static net.minecraft.world.phys.Vec3 arms(double x, double y, double z) {
        return v(com.jayptucker.heroesevolved.time.intro.city.Apartments.X0 + x,
                com.jayptucker.heroesevolved.time.intro.city.Apartments.Y + com.jayptucker.heroesevolved.time.intro.city.Apartments.STOREY + y,
                com.jayptucker.heroesevolved.time.intro.city.Apartments.Z0 + z);
    }

    /** The City Market's door on the avenue (its west face) nearest the checkout, or null. */
    private static BlockPos marketDoor(ServerPlayer p) {
        BlockPos best = null;
        double mid = com.jayptucker.heroesevolved.time.intro.city.Market.checkout().z;
        for (BlockPos door : com.jayptucker.heroesevolved.time.intro.city.Market.doors(p.serverLevel()))
            if (door.getX() == com.jayptucker.heroesevolved.time.intro.city.Market.X0
                    && (best == null || Math.abs(door.getZ() - mid) < Math.abs(best.getZ() - mid))) best = door;
        return best;
    }

    /** The fight's beats, and when the wave reaches someone standing by the market's beacon. */
    private static final int WAVE_HERE = PrologueTimeline.hits(4.5, 52.5);

    /** When Sylar comes for you, on the way back from Theresa; and when you're back with Guynorman after it. */
    private static final int SNATCH_AT = WAVE_HERE + PrologueTimeline.DAZE + 92, BACK_AT = WAVE_HERE + PrologueTimeline.DAZE + SNATCHED + 92;

    /** Digs whatever gravel is still on the first victim, standing on the road beside them. */
    private static void dig(MinecraftServer s, ServerPlayer p) {
        var victims = PrologueService.victims();
        if (victims.isEmpty()) return;
        var v = victims.get(0);
        double x = v.getX() > 4 ? v.getX() - 2 : v.getX() + 2;
        stand(p, x, 65, v.getZ(), v.getX() > 4 ? -90 : 90, 35);
        for (BlockPos pin : PrologueService.pins(0)) if (!p.serverLevel().getBlockState(pin).isAir()) p.gameMode.destroyBlock(pin);
        System.out.println("PROLOGUE_DIG " + PrologueService.victimStates());
    }

    /** Sneaks and right-clicks the ground beside the first victim (the real way), then frames the carry from in front. */
    private static void lift(MinecraftServer s, ServerPlayer p) {
        var victims = PrologueService.victims();
        if (victims.isEmpty()) return;
        var v = victims.get(0);
        int dx = v.getX() > 4 ? -1 : 1;
        p.setShiftKeyDown(true);
        boolean lifted = PrologueService.lift(p, v.position().add(dx, 0, 0));
        p.setShiftKeyDown(false);
        System.out.println("PROLOGUE_LIFT " + lifted + " " + PrologueService.victimStates());
        stand(p, p.getX() + dx * 2.5, 65, p.getZ() + 4, 180, 5);
        camera(v(p.getX() + dx * 1.2, 66.6, p.getZ() - 3.2), v(p.getX(), 65.9, p.getZ()));
    }

    /** Guynorman, if he's still there. */
    private static com.jayptucker.heroesevolved.story.actor.StoryActorEntity guy() {
        for (var a : PrologueService.familyCast())
            if (a.role() == com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role.GUYNORMAN) return a;
        return null;
    }

    /**
     * A still camera on {@code target} from the first angle round it, starting at {@code from} degrees (0 is east, 90
     * south) and working outward both ways, with a clear line to it: street trees, lamp posts and shelves otherwise fill
     * the frame.
     */
    private static void view(net.minecraft.server.level.ServerLevel level, Vec3 target, double radius, double up, double from) {
        for (int step = 0; step < 16; step++) {
            double a = Math.toRadians(from + (step % 2 == 0 ? 1 : -1) * ((step + 1) / 2) * 22.5);
            Vec3 cam = target.add(Math.cos(a) * radius, up, Math.sin(a) * radius);
            if (!level.getBlockState(BlockPos.containing(cam)).getCollisionShape(level, BlockPos.containing(cam)).isEmpty()) continue;
            Vec3 near = target.add(cam.subtract(target).normalize().scale(0.6));
            var hit = level.clip(new net.minecraft.world.level.ClipContext(cam, near, net.minecraft.world.level.ClipContext.Block.VISUAL,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) continue;
            System.out.println("PROLOGUE_VIEW " + cam + " -> " + target);
            camera(cam, target);
            return;
        }
        camera(target.add(radius, up + 1, 0), target);
    }

    /** The dialogue box's main button, as the player presses it: finishes the typing, or goes on. */
    private static void press() { Minecraft.getInstance().execute(com.jayptucker.heroesevolved.gui.screen.DialogueScreen::press); }

    /** Picks reply {@code k} in the dialogue box. */
    private static void pick(int k) {
        Minecraft.getInstance().execute(() -> {
            com.jayptucker.heroesevolved.gui.screen.DialogueScreen.pick(k);
            com.jayptucker.heroesevolved.gui.screen.DialogueScreen.press();
        });
    }

    /** Logs the box's line, for checking a shot. */
    private static void box(String what) {
        Minecraft.getInstance().execute(() -> System.out.println("PROLOGUE_BOX " + what + ": "
                + com.jayptucker.heroesevolved.gui.screen.DialogueScreen.showing()));
    }

    /** Standing {@code distance} east of Guynorman in the aisle, facing him, near enough for a word. */
    private static void besideGuy(ServerPlayer p, double distance) {
        var guy = guy();
        if (guy == null) return;
        stand(p, guy.getX() + distance, guy.getY(), guy.getZ(), 90, 8);
        System.out.println("PROLOGUE_GUY at " + guy.position() + " pose " + guy.pose() + " inside "
                + com.jayptucker.heroesevolved.time.intro.city.Market.inside(guy.position()));
    }

    /** A field of view for a shot (the zoomed ones check the far fight; players see it at their own). */
    private static void zoom(int fov) { Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.fov().set(fov)); }

    private static final Step[] STEPS = {
            new Step("apartment", 60, null, "1-apartment", CameraType.FIRST_PERSON),
            new Step("apartment", 70, (s, p) -> p.setYRot(p.getYRot() + 180), null, null),
            new Step("apartment", 80, null, "1b-window", CameraType.FIRST_PERSON),
            // The whole room from its far corner: bed under the window, kitchen, table, radio.
            new Step("apartment", 84, (s, p) -> camera(arms(6.8, 2.4, 4.8), arms(1.5, 1.0, 1.5)), null, null),
            new Step("apartment", 88, null, "1c-apartment-room", null),
            new Step("apartment", 92, (s, p) -> camera(null, null), null, null),
            // Trying on Noah's glasses, seen from the front.
            new Step("apartment", 96, (s, p) -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,
                    new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HORN_RIMMED_GLASSES.get())), null, CameraType.THIRD_PERSON_FRONT),
            new Step("apartment", 102, null, "1d-glasses-on-you", CameraType.THIRD_PERSON_FRONT),
            new Step("apartment", 108, (s, p) -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.ItemStack.EMPTY), null, CameraType.FIRST_PERSON),
            // Down in the lobby: the prompt to say you're ready, then saying it.
            new Step("apartment", 112, (s, p) -> stand(p, arms(12.5, -4, 4.5).x, 65, arms(12.5, -4, 4.5).z, 0, 4), "1e-lobby-ready", CameraType.FIRST_PERSON),
            new Step("apartment", 130, (s, p) -> PrologueService.ready(p), null, null),
            // Out of the Arms: the thread of light up the street toward the market.
            new Step("evening", 30, (s, p) -> stand(p, -44.5, 65, 103.5, -90, 12), "2-odessa-arms", CameraType.FIRST_PERSON),
            new Step("evening", 40, (s, p) -> stand(p, -44.5, 65, 103.5, -90, 12), "2a-thread-behind", CameraType.THIRD_PERSON_BACK),
            // A guard close up: the pistol in its holster on his right hip.
            new Step("evening", 42, (s, p) -> camera(v(1.0, 65.6, 103.6), v(1.9, 65.3, 105.5)), null, null),
            new Step("evening", 45, null, "2c-holster-close", null),
            // The Company's men at Primatech's doors, guns on their hips.
            new Step("evening", 54, (s, p) -> camera(v(4.5, 66.3, 101.2), v(4.5, 65.4, 105.5)), null, null),
            new Step("evening", 58, null, "2b-agents-holstered", null),
            new Step("evening", 66, (s, p) -> camera(null, null), null, null),
            // The errand: the thread in at the market's avenue door, the door shut and opened by hand, the checkout inside.
            new Step("evening", 70, (s, p) -> {
                BlockPos door = marketDoor(p);
                System.out.println("PROLOGUE_MARKET_DOORS " + com.jayptucker.heroesevolved.time.intro.city.Market.doors(p.serverLevel()));
                if (door != null) stand(p, door.getX() - 3.5, 65, door.getZ() + 0.5, -90, 8);
            }, null, CameraType.THIRD_PERSON_BACK),
            new Step("evening", 76, null, "2d-thread-to-market-door", null),
            new Step("evening", 84, (s, p) -> {
                BlockPos door = marketDoor(p);
                if (door == null) return;
                stand(p, door.getX() - 2.5, 65, door.getZ() + 0.5, -90, 8);
                System.out.println("PROLOGUE_DOOR " + PrologueService.useDoor(p, door) + " open=" + p.serverLevel().getBlockState(door).getValue(net.minecraft.world.level.block.DoorBlock.OPEN));
            }, null, CameraType.FIRST_PERSON),
            new Step("evening", 88, null, "2e-market-door-used", null),
            new Step("evening", 94, (s, p) -> {
                BlockPos door = marketDoor(p);
                if (door != null) System.out.println("PROLOGUE_DOOR " + PrologueService.useDoor(p, door)
                        + " open=" + p.serverLevel().getBlockState(door).getValue(net.minecraft.world.level.block.DoorBlock.OPEN));
            }, null, null),
            // Inside, at the head of the passage along the east wall, out of the counter's reach: until Guynorman has talked
            // with them the thread ends in front of him (standing there counts as the counter), so it runs down the passage
            // and turns into his aisle. Then a step up to the counter.
            new Step("evening", 98, (s, p) -> {
                Vec3 c = com.jayptucker.heroesevolved.time.intro.city.Market.checkout();
                stand(p, c.x + 5, c.y, c.z - 2, 0, 12);
            }, null, CameraType.FIRST_PERSON),
            new Step("evening", 108, null, "2f-thread-to-checkout", null),
            new Step("evening", 114, (s, p) -> {
                Vec3 c = com.jayptucker.heroesevolved.time.intro.city.Market.checkout();
                stand(p, c.x + 2, c.y, c.z, 90, 14);
            }, null, null),
            new Step("evening", 126, null, "2g-groceries", null),
            // Guynorman inside, at the end of the aisle: step up to him and the conversation opens in the box. His hello
            // mid-type; the question and its replies; his answer to "Long day."; the second question; his answer.
            new Step("evening", 128, (s, p) -> besideGuy(p, 2.2), null, CameraType.FIRST_PERSON),
            new Step("evening", 140, (s, p) -> box("hello"), "2h-hello-typing", null),
            new Step("evening", 182, (s, p) -> press(), null, null),
            new Step("evening", 188, (s, p) -> press(), null, null),
            new Step("evening", 192, (s, p) -> press(), null, null),
            new Step("evening", 198, (s, p) -> press(), null, null),
            new Step("evening", 202, (s, p) -> box("asks"), "2i-guynorman-asks", null),
            new Step("evening", 208, (s, p) -> pick(1), null, null),
            new Step("evening", 214, (s, p) -> press(), null, null),
            new Step("evening", 218, (s, p) -> box("answer"), "2j-guynorman-answers", null),
            new Step("evening", 224, (s, p) -> press(), null, null),
            new Step("evening", 228, (s, p) -> press(), null, null),
            new Step("evening", 232, (s, p) -> press(), null, null),
            new Step("evening", 236, (s, p) -> press(), null, null),
            new Step("evening", 240, (s, p) -> press(), null, null),
            new Step("evening", 244, (s, p) -> press(), null, null),
            new Step("evening", 248, (s, p) -> box("pointing"), "2k-up-the-street", null),
            new Step("evening", 254, (s, p) -> press(), null, null),
            new Step("evening", 258, (s, p) -> press(), null, null),
            new Step("evening", 262, (s, p) -> box("lily question"), "2l-lily-question", null),
            new Step("evening", 268, (s, p) -> pick(0), null, null),
            new Step("evening", 272, (s, p) -> press(), null, null),
            new Step("evening", 276, (s, p) -> box("say hi"), "2m-say-hi", null),
            new Step("evening", 282, (s, p) -> press(), null, null),
            new Step("evening", 286, (s, p) -> press(), null, null),
            new Step("evening", 290, (s, p) -> press(), null, null),
            // With the groceries: the second conversation, the fireworks, cut off as the dash is typed.
            new Step("evening", 300, (s, p) -> press(), null, null),
            new Step("evening", 304, (s, p) -> press(), null, null),
            new Step("evening", 308, (s, p) -> press(), null, null),
            new Step("evening", 312, (s, p) -> press(), null, null),
            new Step("evening", 340, (s, p) -> box("fireworks"), "3-fireworks", null),
            // The light: the dash typed, then the rumble cuts in, "What was that??", "Lily's out there."
            new Step("light", 26, (s, p) -> box("cut off"), "3a-cut-off", null),
            new Step("light", 35, (s, p) -> box("what"), "3b-what-was-that", null),
            new Step("light", 46, (s, p) -> press(), null, null),
            new Step("light", 50, (s, p) -> press(), null, null),
            new Step("light", 56, (s, p) -> press(), null, null),
            new Step("light", 60, (s, p) -> press(), null, null),
            new Step("light", 64, (s, p) -> box("out there"), "3d-lilys-out-there", null),
            new Step("light", 70, (s, p) -> press(), null, null),
            new Step("light", 74, (s, p) -> press(), null, null),
            new Step("light", 78, (s, p) -> box("go"), "3e-go-get-them", null),
            new Step("light", 84, (s, p) -> press(), null, null),
            new Step("light", 112, (s, p) -> System.out.println("PROLOGUE_OUT " + PrologueService.age()), null, CameraType.FIRST_PERSON),
            // Out of the door to look: the day jumps on, and the wave is on its way.
            new Step("light", 122, (s, p) -> {
                Vec3 front = com.jayptucker.heroesevolved.time.intro.city.Market.front();
                stand(p, front.x - 2.5, 65, front.z, 180, -6);
            }, null, CameraType.FIRST_PERSON),
            new Step("light", PrologueTimeline.lookedAt() + 3, (s, p) -> System.out.println("PROLOGUE_LOOKED " + PrologueService.age()), "4-light", CameraType.FIRST_PERSON),
            // Ted close up, kneeling in the light.
            new Step("light", PrologueTimeline.lookedAt() + 5, (s, p) -> camera(v(4.5 + 2.2, 66.6, -77.5 + 3.8), v(4.5, 65.0, -77.5)), null, CameraType.THIRD_PERSON_BACK),
            new Step("light", PrologueTimeline.lookedAt() + 9, null, "4-ted-close", null),
            new Step("light", PrologueTimeline.lookedAt() + 12, (s, p) -> camera(null, null), null, CameraType.FIRST_PERSON),

            // The wave: coming down the avenue, then on you.
            new Step("light", PrologueTimeline.WAVE + 8, (s, p) -> stand(p, 4.5, 65, 52.5, 180, -2), "5-wave-coming", CameraType.FIRST_PERSON),
            // Looking the other way as it comes: the rumble builds, and the head is turned back to it, held there.
            new Step("light", PrologueTimeline.WAVE + 14, (s, p) -> stand(p, 4.5, 65, 52.5, 0, 4), "5-turned-away", CameraType.FIRST_PERSON),
            new Step("light", WAVE_HERE - 26, null, "5a-head-turning", CameraType.FIRST_PERSON),
            new Step("light", WAVE_HERE - 13, null, "5a-wave-close", CameraType.FIRST_PERSON),
            new Step("light", WAVE_HERE - 4, null, "5a-wave-here", CameraType.FIRST_PERSON),
            new Step("light", WAVE_HERE + 20, null, "5b-out-cold", CameraType.FIRST_PERSON),
            new Step("light", WAVE_HERE + PrologueTimeline.BLACKOUT * 82 / 100 - 4, null, "5b-trying-to-wake", CameraType.FIRST_PERSON),
            new Step("light", WAVE_HERE + 100, null, "5c-blinking", CameraType.FIRST_PERSON),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 12, null, "5d-up", CameraType.FIRST_PERSON),
            // Back on your feet: the thread to whoever is trapped; the burst windows round the market.
            // The city after it: facades torn open, rubble across the street, dust in the air, smoke rising.
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 20, (s, p) -> stand(p, 4.5, 65, 60.5, 180, -18), "5e-crumbling", CameraType.FIRST_PERSON),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 26, (s, p) -> { stand(p, -1.5, 65, 66.5, 160, 8);
                System.out.println("PROLOGUE_DAMAGE " + PrologueService.damageNear(p.position(), 32)); }, "5f-debris-street", CameraType.FIRST_PERSON),
            // Straight at the nearest hole the wave tore in a building, to see the damage close.
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 30, (s, p) -> {
                Vec3[] look = PrologueService.nearestHole(p.position());
                System.out.println("PROLOGUE_HOLE " + (look == null ? "none" : look[1]));
                if (look != null) camera(look[0], look[1]);
            }, null, CameraType.THIRD_PERSON_BACK),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 31, null, "5g-hole-close", null),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 35, (s, p) -> camera(null, null), null, CameraType.FIRST_PERSON),
            // Guynorman under the market's front by its door, calling out; close on his face.
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 36, (s, p) -> {
                Vec3[] at = PrologueService.familySpots();
                if (at == null) return;
                // Out on the road, behind the camera: near enough for his pleas, out of the shot.
                stand(p, at[0].x - 5.5, 65, at[0].z - 4.5, -50, 20);
                for (var a : PrologueService.familyCast()) System.out.println("PROLOGUE_FAMILY " + a.role() + " at " + a.position() + " pose " + a.pose() + " " + a.getPose());
            }, null, CameraType.FIRST_PERSON),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 38, (s, p) -> {
                Vec3[] at = PrologueService.familySpots();
                if (at != null) view(p.serverLevel(), at[0].add(0, 0.2, 0.4), 3.0, 3.2, 110);
            }, null, CameraType.THIRD_PERSON_BACK),

            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 41, null, "6-guynorman-pinned", null),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 56, (s, p) -> {
                Vec3[] at = PrologueService.familySpots();
                if (at != null) view(p.serverLevel(), at[0].add(0, 0.25, 0.1), 2.5, 1.8, 135);

            }, null, null),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 60, null, "6a-guynorman-close", null),
            // Face to face under the slab: his plea in the box, his face in the portrait.
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 64, (s, p) -> {
                camera(null, null);
                Vec3[] at = PrologueService.familySpots();
                if (at != null) stand(p, at[0].x - 2.3, 65, at[0].z + 0.3, -90, 38);
            }, null, CameraType.FIRST_PERSON),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 67, (s, p) -> { press(); box("plea"); }, "6a2-plea", null),
            // "I'll find her." Up the avenue: Theresa under the stone, told in the box; then the two of you there.
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 70, (s, p) -> com.jayptucker.heroesevolved.story.dialogue.Dialogue.finish(p), null, null),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 72, (s, p) -> {
                Vec3[] at = PrologueService.familySpots();
                if (at == null) return;
                double side = at[1].x > 4 ? -2.4 : 2.4;
                look(p, v(at[1].x + side, 65, at[1].z - 0.6), at[1].add(0, 0.2, 0.4));
            }, null, CameraType.FIRST_PERSON),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 75, (s, p) -> { press(); box("theresa"); }, "6b-theresa-found", null),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 79, (s, p) -> press(), null, null),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 81, (s, p) -> { press(); box("theresa back"); }, "6b2-theresa-back", null),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 84, (s, p) -> {
                com.jayptucker.heroesevolved.story.dialogue.Dialogue.finish(p);
                Vec3[] at = PrologueService.familySpots();
                if (at != null) view(p.serverLevel(), at[1].add(0, 0.3, 0.6), 2.8, 2.0, 70);
            }, null, CameraType.THIRD_PERSON_BACK),
            new Step("light", WAVE_HERE + PrologueTimeline.DAZE + 87, null, "6c-theresa", null),
            // Running back to Guynorman, Sylar breaks off from the fight and comes for you: lifted by the throat, "You...",
            // an answer, and Peter takes him off you before he can finish his.
            new Step("light", SNATCH_AT - 2, (s, p) -> {
                camera(null, null);
                Vec3[] at = PrologueService.familySpots();
                if (at != null) stand(p, 4.5, 65, (at[0].z + at[1].z) / 2, 0, -8);
            }, null, CameraType.FIRST_PERSON),
            new Step("light", SNATCH_AT, (s, p) -> System.out.println("PROLOGUE_SNATCH " + PrologueService.snatch(p)
                    + " fight " + PrologueService.fightTime()), null, null),
            new Step("light", SNATCH_AT + 28, null, "7a-sylar-comes", null),
            new Step("light", SNATCH_AT + 50, (s, p) -> HeldFrames.start(), null, null),
            new Step("light", SNATCH_AT + 58, (s, p) -> System.out.println("PROLOGUE_HELD y " + p.getY()), "7b-lifted", null),
            new Step("light", SNATCH_AT + 66, (s, p) -> box("you"), "7c-you", null),
            new Step("light", SNATCH_AT + 76, (s, p) -> {
                pick(0);
                System.out.println("PROLOGUE_HELD_SERVER y " + p.getY() + " state " + PrologueService.snatchState());
            }, null, null),
            new Step("light", SNATCH_AT + 100, (s, p) -> { box("his answer"); HeldFrames.report(); }, "7d-his-answer", null),
            // From the side, as someone else in the street would see it (without the held one's blur): held, then Peter's hit.
            new Step("light", SNATCH_AT + 104, (s, p) -> {
                com.jayptucker.heroesevolved.client.DazeView.clearSight = true;
                // Low in the road, looking up: the box covers the bottom of the frame.
                camera(p.position().add(7.5, -1.2, 2.5), p.position().add(0, 2.8, -1.6));
            }, null, CameraType.THIRD_PERSON_BACK),
            new Step("light", SNATCH_AT + 108, null, "7e-held-from-the-street", null),
            new Step("light", SNATCH_AT + 120, (s, p) -> System.out.println("PROLOGUE_SNATCH_STATE "
                    + PrologueService.snatchState()), "7f-peter-hits", null),
            new Step("light", SNATCH_AT + 132, null, "7g-carried-off", null),
            new Step("light", SNATCH_AT + 146, (s, p) -> {
                com.jayptucker.heroesevolved.client.DazeView.clearSight = false;
                camera(null, null);
            }, null, CameraType.FIRST_PERSON),
            // Back at the slab: "Is she okay?", "I'm so sorry. She's gone.", and he knows.
            new Step("light", BACK_AT, (s, p) -> {
                com.jayptucker.heroesevolved.story.dialogue.Dialogue.finish(p);
                Vec3[] at = PrologueService.familySpots();
                if (at != null) stand(p, at[0].x - 2.3, 65, at[0].z + 0.3, -90, 38);
            }, null, CameraType.FIRST_PERSON),
            new Step("light", BACK_AT + 3, (s, p) -> press(), null, null),
            new Step("light", BACK_AT + 6, (s, p) -> press(), null, null),
            new Step("light", BACK_AT + 9, (s, p) -> { press(); box("is she okay"); }, "6d-is-she-okay", null),
            new Step("light", BACK_AT + 13, (s, p) -> pick(0), null, null),
            new Step("light", BACK_AT + 17, (s, p) -> { press(); box("no"); }, "6e-no-no-no", null),
            new Step("light", BACK_AT + 22, (s, p) -> com.jayptucker.heroesevolved.story.dialogue.Dialogue.finish(p), null, null),
            // Peter and Sylar over the plaza (zoomed), from the avenue.
            onFight(LastDayFight.PLAZA.clashAt(1) - 4, (s, p) -> { stand(p, 4.5, 65, 44.5, 180, -12); zoom(30); }, null, null),
            onFight(LastDayFight.PLAZA.clashAt(1) + 1, null, "4c-plaza-zoom", CameraType.FIRST_PERSON),
            onFight(LastDayFight.PLAZA.clashAt(1) + 6, (s, p) -> zoom(70), null, null),
            // The agents at Primatech have drawn.
            onFight(LastDayFight.PLAZA.clashAt(1) + 10, (s, p) -> camera(v(4.5, 66.3, 101.2), v(4.5, 65.4, 105.5)), null, null),
            onFight(LastDayFight.PLAZA.clashAt(1) + 16, null, "4d-agents-drawn", null),
            onFight(LastDayFight.PLAZA.clashAt(1) + 22, (s, p) -> camera(null, null), null, null),
            // Sylar hurls Peter down the avenue, over the street, into a building's face.
            onFight(LastDayFight.HURLED - 6, (s, p) -> {
                Vec3 c = PrologueService.facades().crash();
                camera(v(2.0, 70.5, c.z - 9), c);
            }, null, CameraType.THIRD_PERSON_BACK),
            onFight(LastDayFight.HURLED - 2, null, "4e-hurled", null),
            onFight(LastDayFight.HURLED + 1, null, "4e-crash", null),
            onFight(LastDayFight.HURLED + 12, null, "4e-crash-after", null),
            onFight(LastDayFight.FREED + 4, null, "4e-pulls-free", null),
            onFight(LastDayFight.FREED + 10, (s, p) -> camera(null, null), null, CameraType.FIRST_PERSON),
            // Peter and Sylar close up, just before they meet over the cross street, and his lightning.
            onFight(LastDayFight.CLASH - 10, (s, p) -> camera(v(8.0, 84.6, 35.0), v(4.0, 84.0, 30.9)), null, CameraType.THIRD_PERSON_BACK),
            onFight(LastDayFight.CLASH - 5, null, "4f-wind-up", null),
            onFight(LastDayFight.CLASH + 1, null, "4f-bolt", null),
            onFight(LastDayFight.CLASH + 6, (s, p) -> camera(null, null), null, CameraType.FIRST_PERSON),
            onFight(LastDayFight.CLASH + 8, (s, p) -> stand(p, 4.5, 65, 46.5, 180, -38), "4f-clash-overhead", CameraType.FIRST_PERSON),
            // The first chunk, torn from the west side and thrown, from across the street.
            onFight(LastDayFight.TEAR_1 + 2, (s, p) -> camera(v(5.5, 70.0, 57.0), v(2.0, 78.0, 47.0)), null, null),
            onFight(LastDayFight.FLING_1 - 4, null, "4g-chunk-held", null),
            onFight(LastDayFight.FLING_1 - 1, null, "4g-chunk-flung", null),
            onFight(LastDayFight.RUBBLE_EAST - 1, null, "4h-chunk-hits", null),
            onFight(LastDayFight.pinnedAt(0) + 4, (s, p) -> camera(v(5.0, 67.5, 51.5), v(9.5, 65.3, 47.5)), null, null),
            onFight(LastDayFight.pinnedAt(0) + 8, null, "4i-rubble", null),
            // Peter hammers Sylar down into the avenue: the blow, the crater, Sylar lifting himself out, and his answer.
            onFight(LastDayFight.SMASH - 10, (s, p) -> camera(v(11.5, 70.5, 36.5), v(4.0, 74.0, 22.0)), null, null),
            onFight(LastDayFight.SMASH - 3, null, "4j-hammer-raised", null),
            onFight(LastDayFight.SMASH + 4, null, "4j-hammer", null),
            onFight(LastDayFight.CRATER - 1, (s, p) -> camera(v(9.5, 67.8, 33.5), v(4.0, 64.5, 26.5)), null, null),
            onFight(LastDayFight.CRATER + 2, null, "4k-crater", null),
            onFight(LastDayFight.CRATER + 24, null, "4k-crater-dust", null),
            onFight(LastDayFight.RISE + 12, null, "4l-rise", null),
            onFight(LastDayFight.BLAST + 3, (s, p) -> camera(v(10.5, 70.5, 36.5), v(4.0, 72.0, 30.0)), "4m-force", null),
            onFight(LastDayFight.BLAST + 12, (s, p) -> camera(null, null), null, CameraType.FIRST_PERSON),
            // Peter throws Sylar back up the avenue into the tower, and dives to Ted (zoomed).
            onFight(LastDayFight.TOWER - 6, (s, p) -> { stand(p, 4.5, 65, 40.5, 180, -10); zoom(30); }, null, null),
            onFight(LastDayFight.TOWER + 3, null, "4n-tower", CameraType.FIRST_PERSON),
            onFight(LastDayFight.LAND + 10, null, "4o-peter-with-ted", CameraType.FIRST_PERSON),
            onFight(LastDayFight.LAND + 14, (s, p) -> zoom(70), null, null),
            // Back with Guynorman when it's over: Peter comes.
            onFight(LastDayFight.LAND + 16, (s, p) -> {
                Vec3[] at = PrologueService.familySpots();
                if (at != null) look(p, v(at[0].x - 4.5, 65, at[0].z - 4.0), at[0]);
            }, null, CameraType.FIRST_PERSON),
            // Peter flying down the avenue to him, from beside the slab, looking up the avenue.
            onRescue(2, (s, p) -> camera(slab().add(-5.5, 2.4, 7.5), slab().add(-1, 7, -18)), null, CameraType.THIRD_PERSON_BACK),
            onRescue(R.FLY / 2, null, "8a-peter-coming", null),
            onRescue(R.FLY - 4, null, "8b-peter-arrives", null),
            // Settled, he talks to them: their own eyes, turned to him by the box; each line typed, then left up to read.
            onRescue(R.TALK - 2, (s, p) -> camera(null, null), null, CameraType.FIRST_PERSON),
            onRescue(R.TALK + TYPED_0 + 10, (s, p) -> box("peter, first line"), "8c-peter-talks", null),
            onRescue(R.TALK + R.FIRST + TYPED_1 + 10, (s, p) -> box("peter, the way out"), "8c2-the-way-out", null),
            // Read on: the box shuts and he goes straight on to the stone (the server moves his clock on to TALKED).
            onRescue(R.TALK + R.FIRST + TYPED_1 + 14, (s, p) -> press(), null, null),
            // From the road beside it: his grip on the stone, the stone straining, coming up slowly, thrown aside.
            onRescue(R.TALKED + 2, (s, p) -> camera(slab().add(-7.0, 2.6, 5.0), slab().add(-1.4, 2.4, 0)), null, CameraType.THIRD_PERSON_BACK),
            onRescue(R.LIFT - 6, null, "8c3-turns-to-the-stone", null),
            onRescue(R.LIFT + R.STRAIN - 3, null, "8d-tk-grip", null),
            onRescue(R.RISEN - 8, null, "8d2-tk-lift", null),
            onRescue(R.THROW + 3, null, "8e-stone-thrown", null),
            onRescue(R.THROW + 11, null, "8f-stone-flying", null),
            // Down beside the breach-to-be: soot and blood on him, close.
            onRescue(R.LAND - 4, (s, p) -> camera(guard().add(-2.2, 1.7, 2.4), guard().add(0, 1.5, 0)), null, null),
            onRescue(R.LAND + 2, null, "8g-peter-worn", null),
            // He tears the breach open; it's open; "Through there! GO!"
            onRescue(R.OPEN_FROM - 4, (s, p) -> camera(mouth().add(-4.8, 0.6, 4.2), mouth().add(0, -0.4, -0.6)), null, null),
            onRescue(R.OPEN_FROM + 8, null, "8h-breach-tearing", null),
            onRescue(R.OPEN_FROM + 20, null, "8i-breach-opening", null),
            onRescue(R.OPEN + 2, null, "8j-breach-open", null),
            // From up the avenue, through the street's mouth: the hall, and whoever is in it.
            onRescue(R.OPEN + 3, (s, p) -> camera(mouth().add(1.4, 0.2, -5.4), mouth().add(0, -0.1, 0)), null, null),
            onRescue(R.OPEN + 6, null, "8jj-into-the-hall", null),
            // The other side: the mouth in the stasis hall, Claire and Noah beyond it.
            onRescue(R.OPEN + 8, (s, p) -> {
                Vec3 m = com.jayptucker.heroesevolved.story.prologue.LastDayFinale.mouth(PrologueService.rescueNow().exit());
                camera(m.add(3.2, 0.4, 5.6), m);
            }, null, null),
            onRescue(R.OPEN + 12, null, "8k-hall-mouth", null),
            // Lift him and carry him through.
            onRescue(R.OPEN + 16, (s, p) -> { camera(null, null); liftGuy(s, p); }, null, CameraType.FIRST_PERSON),
            onRescue(R.OPEN + 20, (s, p) -> camera(p.position().add(-1.4, 1.5, 2.6), p.position().add(0, 1.0, 0)), null, CameraType.THIRD_PERSON_BACK),
            onRescue(R.OPEN + 24, null, "8l-carrying-guynorman", null),
            onRescue(R.OPEN + 28, (s, p) -> {
                camera(null, null);
                Vec3 e = PrologueService.rescueNow().entry();
                stand(p, e.x, e.y, e.z - 1.4, 0, 4);
            }, null, CameraType.FIRST_PERSON),
            onRescue(R.OPEN + 32, null, "8m-into-the-breach", null),
            onRescue(R.OPEN + 36, (s, p) -> {
                Vec3 e = PrologueService.rescueNow().entry();
                stand(p, e.x, e.y, e.z + 1.4, 0, 4);
            }, null, null),
            // The cinematic: its own camera, bars and words; nothing of ours but the photographs.
            onFinale(20, null, "9a-claire-runs"),
            onFinale(48, null, "9b-claire-held"),
            onFinale(70, null, "9c-ted-overhead"),
            onFinale(88, null, "9d-ted-rising"),
            onFinale(100, null, "9d2-ted-up"),
            onFinale(105, null, "9d3-surge"),
            onFinale(116, null, "9e-ted-close"),
            onFinale(134, null, "9e2-ted-close-heat"),
            onFinale(156, null, "9e3-ted-folding"),
            onFinale(170, null, "9e4-ted-crouched"),
            onFinale(177, null, "9f-ted-goes-off"),
            onFinale(185, null, "9h-above-flash"),
            onFinale(210, null, "9i-above-spreading"),
            onFinale(250, null, "9j-above-wide"),
            onFinale(275, null, "9k-peter-kneels"),
            onFinale(310, null, "9l-time-slowed"),
            onFinale(335, null, "9m-holding-it-back"),
            onFinale(362, null, "9n-runner"),
            onFinale(378, null, "9o-runner-burning"),
            onFinale(395, null, "9p-runner-ash"),
            onFinale(419, null, "9q-pair"),
            onFinale(438, null, "9r-pair-burning"),
            onFinale(462, null, "9s-pair-ash"),
            onFinale(490, null, "9t-hall-watching"),
            onFinale(540, null, "9u-hall-slowed"),
            onFinale(592, null, "9v-hall-closer"),
            onFinale(640, null, "9xa-peter-holds-close"),
            onFinale(716, null, "9xb-peter-rises"),
            onFinale(770, null, "9xc-staggers"),
            onFinale(826, null, "9xd-sylar-appears"),
            onFinale(846, null, "9xe-wind"),
            onFinale(856, null, "9xf-stab"),
            // In a world where the way back took Peter (-Ptaken): Sylar folds away and strangers stand round him; then
            // the flash that takes them all, and nobody is lifted. Without it, the stab held and the lift beginning. (A
            // step runs a few ticks late while the last shot is written, and one two ticks before the next is lost.)
            onFinale(866, null, "9xf2-strangers"),
            onFinale(874, null, "9xf3-gone"),
            onFinale(892, null, "9xg-lifted"),
            onFinale(926, null, "9xh-claire-screams"),
            onFinale(966, null, "9xi-on-the-sword"),
            // Time back, the breach shutting, the blast bursting through it into the hall (each shot lands 3 ticks on).
            onFinale(983, null, "9za-time-resumes"),
            onFinale(1000, null, "9zb-breach-shutting"),
            onFinale(1009, null, "9zc-burst-through"),
            onFinale(1016, null, "9zd-burst-hall"),
            // Their own eyes: the wall of fire down the hall at them, thrown into the wall, going under.
            onFinale(1022, null, "9ze-pov-coming"),
            onFinale(1026, null, "9zf-pov-on-you"),
            onFinale(1030, null, "9zg-thrown"),
            onFinale(1041, null, "9zh-against-the-wall"),
            onFinale(1059, null, "9zi-going-under"),
            onFinale(1097, null, "9zj-out"),
            // Sealed in without seeing it: dark until the title.
            new Step("pods", 30, null, "15-dark", CameraType.FIRST_PERSON),
            new Step("pods", 50, (s, p) -> { BlockPos o = PrologueService.safeHouse();
                camera(v(o.getX() + 0.5, o.getY() + 3.0, o.getZ() + 44.5), v(o.getX() - 8.0, o.getY() + 1.5, o.getZ() + 48.5)); }, null, null),
            new Step("pods", 54, null, "15b-pods-filled", null),
            new Step("pods", 60, (s, p) -> camera(null, null), null, null),
            new Step("pods", PrologueService.PODS_YEARS + 12, null, "18-years-later", CameraType.FIRST_PERSON),
    };

    /** The day's phases in order; "none" (before and after) sorts first. */
    private static final java.util.List<String> ORDER = java.util.List.of("none", "apartment", "evening", "light", "cinematic", "pods");

    private static void onServer(Minecraft mc, BiConsumer<MinecraftServer, ServerPlayer> action) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(mc.player.getUUID());
            if (p != null) action.accept(server, p);
        });
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.prologue")) return;
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.hideGui = false;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(12);
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Prologue-" + System.currentTimeMillis(),
                    new LevelSettings("Prologue preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(5L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        // -Ptaken: a world where the way back took Peter home, by this player and two strangers (default skins).
        if (Boolean.getBoolean("heroes.preview.prologue.taken") && !taken) {
            taken = true;
            onServer(mc, (s, p) -> System.out.println("PROLOGUE_TAKEN " + com.jayptucker.heroesevolved.story.companion.PeterHome.remember(s,
                    java.util.List.of(p.getUUID(), java.util.UUID.fromString("6f2b9c1e-7d1a-4c5e-9b0a-3e1f2d4c5b6a"),
                            java.util.UUID.fromString("0a9e8d7c-6b5a-4f3e-8d2c-1b0a9f8e7d6c")))));
        }
        if (overworld) {
            // Handed back: the bunker under spawn, 103 years later.
            if (++wakeTicks == 70) pending = "prologue-19-bunker-wake.png";
            if (wakeTicks == 150) pending = "prologue-20-bunker-awake.png";
            // Pod 14 in the present: open, its glass clawed through, Claire's note on the lectern beside it.
            if (wakeTicks == 155) {
                BlockPos o = com.jayptucker.heroesevolved.story.bunker.BunkerData.get(mc.getSingleplayerServer()).origin;
                camera(v(o.getX() + 2.2, o.getY() + 2.5, o.getZ() + 30.6), v(o.getX() + 5.0, o.getY() + 1.6, o.getZ() + 32.8));
            }
            if (wakeTicks == 165) pending = "prologue-21-pod-14.png";
            if (wakeTicks == 170) {
                BlockPos o = com.jayptucker.heroesevolved.story.bunker.BunkerData.get(mc.getSingleplayerServer()).origin;
                camera(v(o.getX() + 0.5, o.getY() + 3.0, o.getZ() + 40.5), v(o.getX() - 8.0, o.getY() + 1.6, o.getZ() + 46.5));
            }
            if (wakeTicks == 180) pending = "prologue-22-pods-deceased.png";
            if (wakeTicks == 184) {
                BlockPos o = com.jayptucker.heroesevolved.story.bunker.BunkerData.get(mc.getSingleplayerServer()).origin;
                camera(v(o.getX() - 5.0, o.getY() + 2.4, o.getZ() + 42.5), v(o.getX() - 8.0, o.getY() + 2.3, o.getZ() + 42.5));
            }
            if (wakeTicks == 194) pending = "prologue-23-deceased-close.png";
            if (wakeTicks == 198) {
                camera(null, null);
                onServer(mc, (s, p) -> {
                    BlockPos o = com.jayptucker.heroesevolved.story.bunker.BunkerData.get(s).origin;
                    p.teleportTo(s.overworld(), o.getX() + 6.0, o.getY() + 1, o.getZ() + 62.5, -90, 10);
                });
            }
            if (wakeTicks == 215) onServer(mc, (s, p) -> System.out.println("PROLOGUE_CLAIRE_NOTE "
                    + com.jayptucker.heroesevolved.data.LifelongFlags.has(p, com.jayptucker.heroesevolved.story.bunker.CryoChamberService.CLAIRE_NOTE)));
            if (wakeTicks == 218) pending = "prologue-24-claire-note.png";
            // Guynorman's pod, a hundred and three years on: open and empty, and his photograph in its frame.
            if (wakeTicks == 224) onServer(mc, (s, p) -> {
                var data = com.jayptucker.heroesevolved.story.bunker.BunkerData.get(s);
                System.out.println("PROLOGUE_GUY_POD " + data.guynorman);
                if (data.guynorman < 0)
                    for (int i = 0; i < com.jayptucker.heroesevolved.story.bunker.BunkerLayout.HALL_PODS && data.guynorman < 0; i++)
                        if (com.jayptucker.heroesevolved.story.bunker.PodSleepers.hallPod(i) && !data.pods.containsValue(i)) data.guynorman(i);
                com.jayptucker.heroesevolved.story.bunker.PodSleepers.present(s.overworld(), data);
                if (data.guynorman < 0) return;
                BlockPos base = data.origin.offset(data.layout().podOffset(data.guynorman));
                var facing = data.layout().podFacing(data.guynorman);
                Vec3 front = Vec3.atBottomCenterOf(base).add(facing.getStepX() * 2.2, 0, facing.getStepZ() * 2.2);
                float yaw = (float) Math.toDegrees(Math.atan2(facing.getStepX(), -facing.getStepZ()));
                p.teleportTo(s.overworld(), front.x, front.y, front.z, yaw, 12);
            });
            if (wakeTicks == 236) onServer(mc, (s, p) -> System.out.println("PROLOGUE_GUY_NOTE "
                    + com.jayptucker.heroesevolved.data.LifelongFlags.has(p, com.jayptucker.heroesevolved.story.bunker.CryoChamberService.GUYNORMAN_NOTE)));
            if (wakeTicks == 240) pending = "prologue-25-guynormans-pod.png";
            if (wakeTicks == 246) onServer(mc, (s, p) -> {
                for (var stack : p.getInventory().items)
                    if (stack.getHoverName().getString().contains("A Photograph")) System.out.println("PROLOGUE_GUY_PHOTO found");
            });
            if (wakeTicks > 252) PreviewQuiet.quit();
            return;
        }
        String phase = PrologueService.phase();
        int age = PrologueService.age();
        // Three ticks on, so a teleport has reached the client; at once if the day moved on to its next phase meanwhile.
        if (shot != null && (age >= shotAt || !phase.equals(shotPhase))) {
            if (shot.contains("thread") && phase.equals(shotPhase) && !threadShot(mc)) return;
            pending = shot;
            shot = null;
        }
        // A shot of the thread shows its own step: the next step (here a camera moved two ticks on) waits until it is
        // taken. Other shots are left to their ages: several are framed by the step after them (8jj is taken once the next
        // step has carried the player into the hall), so holding every step re-framed a dozen of them.
        if (shot != null && shot.contains("thread") || pending != null && pending.contains("thread")) return;
        if (step >= STEPS.length) {
            if (phase.equals("none") && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
                overworld = true;
                System.out.println("PROLOGUE_HOME");
            }
            return;
        }
        Step s = STEPS[step];
        // The day moved past this step's phase (a shortcut ended it early): skip the step rather than wait forever.
        if (ORDER.indexOf(phase) > ORDER.indexOf(s.phase)) {
            step++;
            System.out.println("PROLOGUE_SKIPPED " + step + " " + s.phase + " (now " + phase + ")");
            return;
        }
        if (!phase.equals(s.phase) || clock(s, age) < s.age) return;
        step++;
        if (s.camera != null) mc.options.setCameraType(s.camera);
        if (s.action != null) onServer(mc, s.action);
        if (s.shot != null) {
            shotAt = age + 3;
            shotPhase = phase;
            shot = "prologue-" + s.shot + ".png";
            // People lying or sitting at ground level: the chat box would cover them.
            mc.options.hideGui = BARE.contains(s.shot);
        }
        System.out.println("PROLOGUE_STEP " + step + " " + phase + " at " + age);
    }

    /** Client ticks a thread shot has waited for its way, and whether the player has been turned down it. */
    private static int threadWait;
    private static boolean threadTurned;

    /**
     * Readies a shot of the thread of light: false while it waits. The server sends a new way only every half second, so
     * just after a teleport the client still holds the way from where the player was. It waits for one that starts where
     * the player stands (two seconds at most), turns them to look down it, takes the shot a tick later, and fails the run
     * if no way came.
     */
    private static boolean threadShot(Minecraft mc) {
        var way = com.jayptucker.heroesevolved.client.effects.intro.GuideArt.showing();
        Vec3 me = mc.player.position();
        boolean here = !way.isEmpty() && way.getFirst().subtract(me).horizontalDistanceSqr() < 2.5 * 2.5;
        if (!here && ++threadWait < 40) return false;
        if (here && !threadTurned) {
            // Toward where the way is five blocks on (or its end), where the thread has come up to full: aimed further,
            // the market's shelves stood between the player and the way's turn. The step's pitch is kept.
            Vec3 aim = way.getLast(), last = way.getFirst();
            double walked = 0;
            for (Vec3 p : way) {
                double leg = p.distanceTo(last);
                if (walked + leg >= 5) { aim = last.lerp(p, (5 - walked) / leg); break; }
                walked += leg;
                last = p;
            }
            float yaw = (float) Math.toDegrees(Math.atan2(-(aim.x - me.x), aim.z - me.z));
            var player = mc.player;
            player.setYRot(yaw);
            player.yRotO = yaw;
            player.setYHeadRot(yaw);
            player.yHeadRotO = yaw;
            player.yBodyRot = player.yBodyRotO = yaw;
            threadTurned = true;
            return false;
        }
        PreviewQuiet.check("PROLOGUE_THREAD_SHOT", here, shot + " has a way from where the player stands");
        threadWait = 0;
        threadTurned = false;
        return true;
    }

    /**
     * Frame by frame while held by the throat (Trello #223: the turn shook): the camera's turn and height each frame. A
     * smooth view turns one way and eases, never stepping back and forth, and moves on every frame, not once a tick.
     */
    private static final class HeldFrames {
        private static volatile boolean on;
        private static final List<double[]> FRAMES = new ArrayList<>();

        static void start() { synchronized (FRAMES) { FRAMES.clear(); } on = true; }

        static void frame() {
            if (!on) return;
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            synchronized (FRAMES) { FRAMES.add(new double[]{cam.getYRot(), cam.getXRot(), cam.getPosition().y, System.nanoTime() / 1e9}); }
        }

        static void report() {
            on = false;
            List<double[]> f;
            synchronized (FRAMES) { f = List.copyOf(FRAMES); }
            int reversals = 0, still = 0, jolts = 0;
            double biggest = 0;
            for (int i = 1; i < f.size(); i++)
                System.out.printf("PROLOGUE_HELD_FRAME %d yaw %.2f pitch %.2f y %.4f dt %.4f%n", i, f.get(i)[0], f.get(i)[1], f.get(i)[2],
                        f.get(i)[3] - f.get(i - 1)[3]);
            for (int i = 2; i < f.size(); i++) {
                for (int a = 0; a < 2; a++) {
                    double d0 = net.minecraft.util.Mth.wrapDegrees(f.get(i - 1)[a] - f.get(i - 2)[a]);
                    double d1 = net.minecraft.util.Mth.wrapDegrees(f.get(i)[a] - f.get(i - 1)[a]);
                    // Turn speeds (degrees a second): a slow frame (a photograph being saved) takes a longer step at the same speed.
                    double v0 = d0 / Math.max(1e-3, f.get(i - 1)[3] - f.get(i - 2)[3]), v1 = d1 / Math.max(1e-3, f.get(i)[3] - f.get(i - 1)[3]);
                    biggest = Math.max(biggest, Math.abs(d1));
                    if (Math.abs(d0) > 0.3 && Math.abs(d1) > 0.3 && Math.signum(d0) != Math.signum(d1)) reversals++;
                    // A turn set once a tick: a jump, then frames that hardly move.
                    if (Math.abs(d1) > 0.5 && Math.abs(v1) > 3 * Math.abs(v0) + 5) jolts++;
                }
                if (Math.abs(f.get(i)[2] - f.get(i - 1)[2]) < 1e-6) still++;
            }
            PreviewQuiet.report("PROLOGUE_HELD_FRAMES " + f.size() + " turn reversals " + reversals + " jolts " + jolts
                    + " biggest step " + String.format("%.2f", biggest) + " frames without movement " + still);
            PreviewQuiet.check("PROLOGUE_HELD_TURN", f.size() > 20 && reversals <= 2 && jolts <= 3 && biggest < 8,
                    "the held view turns smoothly (no snapping back, no once-a-tick jolts, no big steps)");
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        HeldFrames.frame();
        if (pending == null) return;
        Minecraft mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println("PROLOGUE_CAPTURE " + pending);
            // Where the thread of light runs in this shot, if one is being drawn.
            var way = com.jayptucker.heroesevolved.client.effects.intro.GuideArt.showing();
            if (!way.isEmpty() && mc.player != null)
                System.out.println("PROLOGUE_THREAD " + pending + " from " + mc.player.position() + " " + way.size()
                        + " corners, " + way.getFirst() + " to " + way.getLast());
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
        mc.options.hideGui = false;
    }

    /** Shots taken without the HUD. */
    private static final java.util.Set<String> BARE = java.util.Set.of("7a-sylar-comes", "7b-lifted", "7e-held-from-the-street",
            "7f-peter-hits", "7g-carried-off", "6-guynorman-pinned", "6a-guynorman-close", "6c-theresa",
            "8a-peter-coming", "8b-peter-arrives", "8c-peter-over-stone", "8d-tk-lift", "8e-stone-thrown", "8f-stone-flying",
            "8g-peter-worn", "8h-breach-tearing", "8i-breach-opening", "8j-breach-open", "8jj-into-the-hall", "8k-hall-mouth", "8l-carrying-guynorman");
}
