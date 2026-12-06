package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.company.CompanyAttention;
import com.jayptucker.heroesevolved.company.CompanyDrone;
import com.jayptucker.heroesevolved.company.CompanyOps;
import com.jayptucker.heroesevolved.company.Convoy;
import com.jayptucker.heroesevolved.company.Investigation;
import com.jayptucker.heroesevolved.company.Raid;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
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
import java.util.function.Consumer;

/**
 * The Company's drones, photographed from the side: one up close by day (body, arms, rotors, lens, lamp) and from
 * under it, an investigator's drone over a village, the Company File lifted from his hand (three pages), a raid's
 * searchlights sweeping a home at night and one pool up close, a player caught in the light (the pool red, the player
 * glowing), the drone that caught them shot down and falling, and a convoy's drone over its march. Run with
 * {@code ./gradlew runClient --init-script tools/company-drone-preview.init.gradle}; shots land in
 * {@code build/company-drone-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class CompanyDronePreview {
    private static final int PHOTOS = 13;
    private static final BlockPos HOME = new BlockPos(1100, -60, 0);
    private static boolean started;
    private static int ticks, age, photos;
    private static String pending;
    private static Investigation inv;
    private static Raid raid;
    private static Convoy convoy;
    private static CompanyDrone caught;
    private static Vec3 wreck;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.companydrone"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("DRONE_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void camera(Vec3 at, Vec3 look) { TempestCamera.fix(at, look); }

    private static void shot(String name) { pending = "drone-" + name + ".png"; }

    private static void move(ServerPlayer p, Vec3 at, float yaw, float pitch) {
        p.teleportTo(p.getServer().overworld(), at.x, at.y, at.z, yaw, pitch);
        p.setDeltaMovement(Vec3.ZERO);
    }

    private static void fly(ServerPlayer p, boolean flying) {
        p.getAbilities().flying = flying;
        p.onUpdateAbilities();
    }

    /** The drone this client draws nearest {@code to}, or null. */
    private static CompanyDrone near(Vec3 to, boolean litOnly) {
        CompanyDrone best = null;
        for (CompanyDrone d : CompanyDrone.client())
            if (d.isAlive() && (!litOnly || d.lit()) && (best == null || d.distanceToSqr(to) < best.distanceToSqr(to))) best = d;
        return best;
    }

    private static CompanyDrone client(CompanyDrone server) {
        if (server == null) return null;
        var e = Minecraft.getInstance().level.getEntity(server.getId());
        return e instanceof CompanyDrone d ? d : null;
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) { level.setBlockAndUpdate(new BlockPos(x, y, z), state); }

    private static void hold(ServerLevel level, int x, int z) {
        for (int cx = (x - 64) >> 4; cx <= (x + 64) >> 4; cx++)
            for (int cz = (z - 64) >> 4; cz <= (z + 64) >> 4; cz++) level.setChunkForced(cx, cz, true);
    }

    /** A plank house with a door, glass windows, a slab roof, a bed and a torch, its corner at {@code hx, hz}. */
    private static void house(ServerLevel level, int hx, int hz, boolean doorSouth) {
        for (int dx = 0; dx < 5; dx++) for (int dz = 0; dz < 5; dz++) for (int y = -60; y <= -58; y++) {
            boolean wall = dx == 0 || dx == 4 || dz == 0 || dz == 4, corner = (dx == 0 || dx == 4) && (dz == 0 || dz == 4);
            BlockState s = !wall ? Blocks.AIR.defaultBlockState() : corner ? Blocks.OAK_LOG.defaultBlockState()
                    : y == -59 && (dx == 2 || dz == 2) ? Blocks.GLASS_PANE.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState();
            set(level, hx + dx, y, hz + dz, s);
        }
        int dz = doorSouth ? 4 : 0;
        Direction facing = doorSouth ? Direction.SOUTH : Direction.NORTH;
        set(level, hx + 2, -60, hz + dz, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(level, hx + 2, -59, hz + dz, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int x = -1; x < 6; x++) for (int z = -1; z < 6; z++)
            set(level, hx + x, -57, hz + z, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        set(level, hx + 3, -60, hz + 3, Blocks.TORCH.defaultBlockState());
        set(level, hx + 2, -58, hz + (doorSouth ? 5 : -1), Blocks.WALL_TORCH.defaultBlockState()
                .setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, facing));
    }

    /** A little village round {@code x, z}: a square with a bell, four houses, grass and flowers, still villagers. */
    private static BlockPos village(ServerLevel level, int x, int z, int people, double spread) {
        hold(level, x, z);
        RandomSource r = RandomSource.create(x * 31L + z);
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++)
            set(level, x + dx, -61, z + dz, ((Math.abs(dx) + Math.abs(dz)) % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState());
        set(level, x, -60, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
        set(level, x, -59, z, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        int[][] houses = {{-13, -11}, {9, -11}, {-13, 9}, {9, 9}};
        for (int[] h : houses) house(level, x + h[0], z + h[1], h[1] < 0);
        for (int i = 0; i < 160; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 7 + r.nextDouble() * 30;
            int px = x + (int) Math.round(Math.cos(a) * d), pz = z + (int) Math.round(Math.sin(a) * d);
            if (!level.getBlockState(new BlockPos(px, -61, pz)).is(Blocks.GRASS_BLOCK) || !level.getBlockState(new BlockPos(px, -60, pz)).isAir()) continue;
            set(level, px, -60, pz, (r.nextInt(4) == 0 ? Blocks.POPPY : Blocks.SHORT_GRASS).defaultBlockState());
        }
        for (int i = 0; i < people; i++) {
            double a = i * Math.PI * 2 / people;
            var v = EntityType.VILLAGER.create(level);
            v.moveTo(x + 0.5 + Math.cos(a) * spread, -60, z + 0.5 + Math.sin(a) * spread, (float) Math.toDegrees(a) + 90, 0);
            v.getPersistentData().putBoolean(com.jayptucker.heroesevolved.gifted.GiftedMobs.ROLLED, true);
            v.setNoAi(true);
            level.addFreshEntity(v);
        }
        return new BlockPos(x, -59, z);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Drones-" + System.currentTimeMillis(),
                    new LevelSettings("Drone preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, PrologueService::skip); return; }
        if (age == 110) {
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 900, 4, false, false));
                p.getAbilities().invulnerable = true; p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                ServerLevel level = p.getServer().overworld();
                level.setDayTime(6_000);
                level.setWeatherParameters(24000, 0, false, false);
                // Only what this preview starts: the Company never acts on its own here.
                CompanyAttention.file(p);
                move(p, new Vec3(700.5, -40, -40.5), 0, 20);
            });
            return;
        }
        if (age == 112) server(mc, p -> {
            try {
                var f = CompanyAttention.File.class.getDeclaredField("nextOp");
                f.setAccessible(true);
                f.setLong(CompanyAttention.file(p), Long.MAX_VALUE / 4);
            } catch (ReflectiveOperationException ex) { throw new RuntimeException(ex); }
        });
        if (age < 160) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - 160);
    }

    private static void script(Minecraft mc, int t) {
        if (t > 538 && t < 590 && caught != null && mc.level.getEntity(caught.getId()) instanceof CompanyDrone d) wreck = d.position();
        switch (t) {
            // ---- By day: an investigator's drone ----
            case 0 -> server(mc, p -> {
                mc.options.hideGui = true;
                ServerLevel level = p.serverLevel();
                BlockPos bell = village(level, 700, 0, 5, 5);
                p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES,
                        com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().assignDormant(ModAbilities.PYROKINESIS_ID).unlock(ModAbilities.PYROKINESIS_ID));
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
                CompanyAttention.raise(p, 32, null, "preview");
                inv = Investigation.start(level, p, new BlockPos(703, -60, 3), bell, new Vec3(684.5, -60, -10.5));
                System.out.println("DRONE_PREVIEW investigation " + (inv != null));
            });
            // Held still once it is up at its height, for the close-ups.
            case 200 -> server(mc, p -> {
                System.out.println("DRONE_PREVIEW investigation drone " + inv.drone());
                if (inv.drone() == null) PreviewQuiet.report("DRONE_PREVIEW FAIL the investigator sent up no drone");
                else inv.drone().setNoAi(true);
            });
            case 206 -> {
                CompanyDrone d = client(inv.drone());
                if (d != null) camera(d.position().add(1.5, 0.55, 1.9), d.position().add(0, 0.15, 0));
            }
            case 210 -> shot("01-close");
            case 212 -> {
                CompanyDrone d = client(inv.drone());
                if (d != null) camera(d.position().add(-1.6, -1.3, 1.4), d.position().add(0, 0.1, 0));
            }
            case 216 -> shot("02-from-under");
            case 218 -> server(mc, p -> { if (inv.drone() != null) inv.drone().setNoAi(false); });
            // Over its shoulder, down at the village it watches.
            case 250 -> {
                CompanyDrone d = client(inv.drone());
                Vec3 bell = new Vec3(700.5, -60, 0.5);
                if (d != null) {
                    Vec3 back = d.position().subtract(bell).multiply(1, 0, 1).normalize();
                    camera(d.position().add(back.scale(3.2)).add(0, 1.4, 0), bell);
                }
            }
            case 256 -> shot("03-over-the-village");
            // ---- His notebook, lifted from behind ----
            case 330 -> server(mc, p -> {
                CompanyAgentEntity a = inv.agent();
                Vec3 look = a.getViewVector(1).multiply(1, 0, 1).normalize();
                fly(p, false);
                move(p, a.position().subtract(look.scale(1.5)), a.getYRot(), 10);
                System.out.println("DRONE_PREVIEW lifted " + inv.lift(p) + " stage " + inv.stage() + " questioned " + inv.questioned());
            });
            case 336 -> {
                ItemStack file = ItemStack.EMPTY;
                for (ItemStack s : mc.player.getInventory().items) if (s.is(Items.WRITTEN_BOOK)) file = s;
                var access = BookViewScreen.BookAccess.fromItem(file);
                if (file.isEmpty() || access == null) PreviewQuiet.report("DRONE_PREVIEW FAIL no Company File in hand");
                else {
                    mc.options.hideGui = false;
                    mc.setScreen(new BookViewScreen(access));
                }
            }
            case 342 -> shot("04-file-subject");
            case 344 -> { if (mc.screen instanceof BookViewScreen b) b.setPage(1); }
            case 348 -> shot("05-file-seen");
            case 350 -> { if (mc.screen instanceof BookViewScreen b) b.setPage(2); }
            case 354 -> shot("06-file-statements");
            case 356 -> {
                mc.setScreen(null);
                mc.options.hideGui = true;
            }
            // ---- At night: a raid's searchlights ----
            case 360 -> server(mc, p -> {
                CompanyOps.callOffAll();
                ServerLevel level = p.serverLevel();
                hold(level, HOME.getX(), HOME.getZ());
                house(level, HOME.getX() - 2, HOME.getZ() - 2, true);
                p.setRespawnPosition(Level.OVERWORLD, HOME.offset(-1, 0, -1), 0, true, false);
                level.setDayTime(18_000);
                CompanyAttention.set(p, 86);
                fly(p, true);
                // High over the house, out of every light's pool.
                move(p, Vec3.atBottomCenterOf(HOME).add(0, 34, 0), 180, 10);
                raid = Raid.start(level, p, HOME, new Vec3(1072.5, -60, 22.5));
                System.out.println("DRONE_PREVIEW raid " + (raid != null));
                if (raid != null) raid.now();
            });
            case 470 -> {
                Vec3 home = Vec3.atBottomCenterOf(HOME);
                camera(home.add(22, 8, -18), home.add(-3, 2, 4));
            }
            case 476 -> shot("07-searchlights");
            case 478 -> {
                CompanyDrone d = near(Vec3.atBottomCenterOf(HOME), true);
                if (d != null) camera(d.beam().add(5.5, 3.2, 4.5), d.beam().add(0, 0.6, 0));
            }
            case 480 -> shot("08-pool");
            case 482 -> server(mc, p -> {
                fly(p, false);
                move(p, Vec3.atBottomCenterOf(HOME).add(7, 0, 9), 200, 0);
                caught = raid.drones().isEmpty() ? null : raid.drones().getFirst();
                if (caught == null) PreviewQuiet.report("DRONE_PREVIEW FAIL the raid sent up no drones");
                else raid.mark(p, caught);
                System.out.println("DRONE_PREVIEW marked " + raid.marked(p) + " drones " + raid.drones().size());
            });
            case 530 -> {
                Vec3 at = mc.player.position();
                camera(at.add(9, 3.5, 7), at.add(0, 3.2, 0));
            }
            case 536 -> shot("09-caught");
            // ---- Shot down ----
            case 538 -> server(mc, p -> { if (caught != null) caught.hurt(p.damageSources().playerAttack(p), 100); });
            case 541 -> {
                var e = caught == null ? null : mc.level.getEntity(caught.getId());
                if (e != null) camera(e.position().add(2.2, 0.6, 2.0), e.position().add(0, 0.1, 0));
            }
            case 543 -> shot("10-shot-down");
            case 549 -> {
                var e = caught == null ? null : mc.level.getEntity(caught.getId());
                if (e != null) camera(e.position().add(3.0, 1.2, 2.6), e.position().add(0, 0.2, 0));
            }
            case 551 -> shot("11-falling");
            case 590 -> {
                System.out.println("DRONE_PREVIEW wreck " + wreck + " gone " + (mc.level.getEntity(caught.getId()) == null));
                if (wreck != null) camera(wreck.add(3.2, 2.4, 2.8), wreck.add(0, 0.2, 0));
            }
            case 594 -> shot("12-wreck");
            // ---- By day again: a convoy's drone ----
            case 600 -> server(mc, p -> {
                CompanyOps.callOffAll();
                ServerLevel level = p.serverLevel();
                level.setDayTime(6_000);
                BlockPos bell = village(level, 900, 0, 4, 6);
                var guardian = level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, new net.minecraft.world.phys.AABB(bell).inflate(10)).getFirst();
                guardian.setNoAi(false);
                com.jayptucker.heroesevolved.gifted.Renegades.guard(guardian, ModAbilities.CRYOKINESIS_ID);
                CompanyAttention.set(p, 58);
                fly(p, true);
                move(p, new Vec3(900.5, -30, -90.5), 0, 20);
            });
            // Once the village's chunks are ready (a convoy waits for them).
            case 620, 630, 640, 650, 660 -> server(mc, p -> {
                if (convoy != null) return;
                convoy = Convoy.start(p.serverLevel(), p, new BlockPos(900, -59, 0), new Vec3(1, 0, 0.25));
                System.out.println("DRONE_PREVIEW convoy " + (convoy != null) + " drone " + (convoy == null ? null : convoy.drone()));
            });
            // From the side, framing the march and the drone circling over it.
            case 720 -> server(mc, p -> {
                if (convoy == null) { PreviewQuiet.report("DRONE_PREVIEW FAIL no convoy set out"); return; }
                Vec3 c = convoy.center();
                int id = convoy.drone() == null ? -1 : convoy.drone().getId();
                mc.execute(() -> {
                    var d = mc.level.getEntity(id);
                    Vec3 top = d != null ? d.position() : c.add(0, 11, 0);
                    Vec3 mid = c.add(top).scale(.5), side = new Vec3(-(top.z - c.z), 0, top.x - c.x);
                    side = side.lengthSqr() < 1e-3 ? new Vec3(0, 0, -1) : side.normalize();
                    camera(mid.add(side.scale(17)).add(0, -2.5, 0), mid);
                });
            });
            case 726 -> shot("13-convoy");
            case 740 -> {
                System.out.println("DRONE_PREVIEW_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report("DRONE_PREVIEW FAIL only " + photos + " photos");
                PreviewQuiet.quit();
            }
            default -> { }
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("DRONE_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("DRONE_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
