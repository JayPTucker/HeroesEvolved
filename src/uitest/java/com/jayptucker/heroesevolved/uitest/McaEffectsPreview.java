package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import com.jayptucker.heroesevolved.amplify.AmpHooks;
import com.jayptucker.heroesevolved.amplify.AmpService;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Renegades;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.radiation.RadiationService;
import com.jayptucker.heroesevolved.telekinesis.TelekinesisService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import com.jayptucker.heroesevolved.village.VillagerMeltdown;
import com.jayptucker.heroesevolved.village.Villagers;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Our effects on MCA's humans, each beside the same effect on a vanilla villager (a story scene's, which MCA leaves
 * alone), in this order: frozen solid, a Vibe echo of each, stunned, gripped from afar, carried (name tag upright), held
 * in stopped time, supercharged, irradiated, a shapeshifter in the human's own look and then a vanilla villager's, a gift
 * turning one of them, and a meltdown last (its fire would burn the others). The vanilla villager is on the right.
 * Staged 2600 blocks from spawn; shots go to build/mca-effects-preview/screenshots.
 *
 * <pre>./gradlew runClient --init-script tools/mca-effects-preview.init.gradle -Pmca</pre>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class McaEffectsPreview {
    private static final int X = 2600, Y = -60, Z = 0;
    private static final double LEFT = X - 1.0, RIGHT = X + 2.0, TURNER = X + 5.5, LINE = Z + 5.5;
    private static boolean started;
    private static int ticks, worldTicks, failed;
    private static String pending;
    private static Villager vanilla, human, turner;
    private static Mob turned;

    private static void check(String what, boolean ok) {
        if (!ok) failed++;
        PreviewQuiet.report("MCA_EFFECTS " + (ok ? "PASS" : "FAIL") + ": " + what);
    }

    private static void note(String what) { PreviewQuiet.report("MCA_EFFECTS NOTE: " + what); }

    private static boolean human(Entity e) { return e != null && "mca".equals(EntityType.getKey(e.getType()).getNamespace()); }

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try {
                action.accept(server.getPlayerList().getPlayer(mc.player.getUUID()));
            } catch (Throwable t) {
                PreviewQuiet.report("MCA_EFFECTS FAIL: server step threw " + t);
                t.printStackTrace();
            }
        });
    }

    private static void both(Minecraft mc, String what, Consumer<Villager> action) {
        onServer(mc, p -> {
            for (Villager v : new Villager[] {vanilla, human}) {
                try {
                    action.accept(v);
                } catch (Throwable t) {
                    PreviewQuiet.report("MCA_EFFECTS FAIL: " + what + " on " + (human(v) ? "the MCA human" : "the vanilla villager") + " threw " + t);
                    t.printStackTrace();
                }
            }
        });
    }

    private static void shot(String name) { pending = "mca-effects-" + name + ".png"; }

    /** Stands the player {@code back} blocks north of the line, looking at {@code x}, {@code aim} above the feet. */
    private static void look(Minecraft mc, double x, double back, double aim) {
        double dy = aim - 1.62;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, back));
        onServer(mc, p -> {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.teleportTo(p.serverLevel(), x, Y, LINE - back, 0, pitch);
        });
    }

    private static Villager person(ServerLevel level, double x, VillagerProfession job) {
        Villager v = EntityType.VILLAGER.create(level);
        v.moveTo(x, Y, LINE, 180, 0);
        v.setVillagerData(v.getVillagerData().setProfession(job).setLevel(2));
        v.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        Villager in = Villagers.enter(level, v);
        stand(in);
        return in;
    }

    private static void stand(Villager v) {
        v.setNoAi(true);
        v.setPersistenceRequired();
        v.setYRot(180);
        v.setYHeadRot(180);
        v.setYBodyRot(180);
    }

    private static void stage(ServerLevel level) {
        for (int dx = -10; dx <= 12; dx++)
            for (int dz = -8; dz <= 9; dz++)
                level.setBlockAndUpdate(new BlockPos(X + dx, Y - 1, Z + dz),
                        ((dx + dz) % 5 == 0 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS).defaultBlockState());
        for (int dx = -10; dx <= 12; dx++) for (int dy = 0; dy < 5; dy++)
            level.setBlockAndUpdate(new BlockPos(X + dx, Y + dy, Z + 9), Blocks.SMOOTH_STONE.defaultBlockState());
        vanilla = Villagers.actor(level);
        vanilla.moveTo(LEFT, Y, LINE, 180, 0);
        vanilla.setVillagerData(vanilla.getVillagerData().setProfession(VillagerProfession.FARMER).setLevel(2));
        vanilla.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        vanilla.setCustomName(Component.literal("Vanilla"));
        stand(vanilla);
        check("the vanilla villager is added", level.addFreshEntity(vanilla));
        human = person(level, RIGHT, VillagerProfession.FARMER);
        turner = person(level, TURNER, VillagerProfession.CLERIC);
        check("the right-hand villager is MCA's human", human(human));
        check("the third villager is MCA's human", human(turner));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.mcaeffects")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            System.out.println("MCA_EFFECTS mca=" + ModList.get().isLoaded("mca"));
            check("MCA is loaded", ModList.get().isLoaded("mca"));
            mc.options.pauseOnLostFocus = false;
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("McaEffects-" + System.currentTimeMillis(),
                    new LevelSettings("MCA effects preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen != null) mc.setScreen(null);
        int t = ++worldTicks;
        if (t >= 100) mc.getToasts().clear();
        switch (t) {
            case 104 -> onServer(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip);
            case 110 -> {
                com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
                onServer(mc, com.jayptucker.heroesevolved.story.bunker.CryoChamberService::release);
            }
            case 150 -> onServer(mc, p -> {
                ServerLevel world = p.getServer().overworld();
                for (int cx = (X - 16) >> 4; cx <= (X + 16) >> 4; cx++)
                    for (int cz = (Z - 16) >> 4; cz <= (Z + 16) >> 4; cz++) world.setChunkForced(cx, cz, true);
                world.setDayTime(6000);
                p.getAbilities().invulnerable = true;
                p.onUpdateAbilities();
                p.teleportTo(world, X + 1, Y, Z - 2, 0, 5);
                p.removeAllEffects();
                stage(world);
            });
            case 220 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui = true;
                look(mc, X + .5, 5.5, 1.0);
            }
            case 290 -> shot("0-pair");

            // Frozen solid: the ice shell is sized from the body's box.
            case 296 -> both(mc, "freezing", v -> check("freezing takes " + kind(v), CryoService.freezeSolid(v, 120, null)));
            case 326 -> shot("1-frozen");
            case 330 -> both(mc, "thawing", CryoService::releaseEntity);

            // The Vibe's echo of a blow: a ghost of each body a step in front of it.
            case 340 -> onServer(mc, p -> {
                for (Villager v : new Villager[] {vanilla, human}) {
                    Vec3 at = new Vec3(v.getX(), Y + v.getBbHeight() * .5, LINE - 1.6);
                    PacketDistributor.sendToPlayer(p, new SetPiecePayload(Piece.VIBE_ECHO.ordinal(), at, at.add(0, 0, -3), 1F,
                            v.getId(), BuiltInRegistries.ENTITY_TYPE.getId(v.getType()), 0));
                }
            });
            case 352 -> shot("2-vibe-echoes");

            // Stunned.
            case 370 -> both(mc, "stunning", v -> AmpService.stun(v, 60));
            case 386 -> shot("3-stunned");

            // Gripped from afar: aim at the human and take hold.
            case 450 -> look(mc, RIGHT, 4.5, 1.0);
            case 460 -> onServer(mc, p -> check("the human can be gripped", TelekinesisService.grip(p, 5)));
            case 500 -> {
                shot("4-gripped");
                onServer(mc, TelekinesisService::cancelGrip);
            }

            // Carried in both arms, seen from the front.
            case 520 -> onServer(mc, p -> {
                stand(human);
                human.teleportTo(RIGHT, Y, LINE);
                p.teleportTo(p.serverLevel(), RIGHT, Y, LINE - 1.6, 0, 20);
            });
            case 530 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                onServer(mc, p -> check("the human can be carried", EntityCarryService.pickUp(p, human)));
            }
            case 560 -> shot("5-carried-human");
            case 564 -> onServer(mc, EntityCarryService::release);
            case 572 -> onServer(mc, p -> {
                stand(human);
                human.teleportTo(RIGHT, Y, LINE);
                p.teleportTo(p.serverLevel(), LEFT, Y, LINE - 1.6, 0, 20);
            });
            case 582 -> onServer(mc, p -> check("the vanilla villager can be carried", EntityCarryService.pickUp(p, vanilla)));
            case 612 -> shot("6-carried-vanilla");
            case 616 -> onServer(mc, EntityCarryService::release);
            case 624 -> onServer(mc, p -> {
                stand(vanilla);
                vanilla.teleportTo(LEFT, Y, LINE);
            });

            // Stopped time.
            case 630 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                look(mc, X + .5, 5.5, 1.0);
            }
            case 640 -> onServer(mc, p -> TimeStopService.start(p, 5));
            case 666 -> shot("7-stopped-time");
            case 672 -> onServer(mc, TimeStopService::stop);

            // Supercharged (a layer drawn over the renderer's own model), then irradiated.
            case 690 -> both(mc, "supercharging", v -> AmpHooks.supercharge(v, false));
            case 716 -> shot("8-supercharged");
            case 730 -> both(mc, "irradiating", v -> RadiationService.irradiate(v, 200));
            case 760 -> shot("9-irradiated");

            // Shapeshifting into the human's own kind, then into a vanilla villager, seen from the front.
            case 780 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                onServer(mc, p -> {
                    p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                            .assignDormant(ModAbilities.SHAPESHIFTING_ID).unlock(ModAbilities.SHAPESHIFTING_ID));
                    p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.SHAPESHIFTING_ID));
                    PlayerProgressionService.setPowerLevel(p, 20);
                    PlayerEnergyService.setUnlimitedEnergy(p, true);
                    PlayerPowerSyncService.sync(p);
                    p.teleportTo(p.serverLevel(), X + .5, Y, LINE - 3, 0, 0);
                    var form = ShapeshiftService.formOf(human);
                    check("the MCA human's form keeps their look", form.look().isPresent());
                    check("the player can take the MCA human's form", ShapeshiftService.morph(p, form));
                });
            }
            case 820 -> shot("10-shapeshift-mca");
            case 824 -> onServer(mc, p -> check("the player can take a vanilla villager's form", ShapeshiftService.morph(p, EntityType.VILLAGER)));
            case 864 -> shot("11-shapeshift-vanilla");
            case 868 -> onServer(mc, ShapeshiftService::revert);

            // A gift that turns: the third villager becomes a renegade.
            case 890 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                look(mc, TURNER, 4.5, 1.0);
                onServer(mc, p -> {
                    GiftedVillagers.give(turner, ModAbilities.PYROKINESIS_ID);
                    turned = Renegades.awaken(turner, true);
                    check("the gift begins to turn the human", turned == turner && Renegades.turning(turner));
                });
            }
            case 902 -> shot("12-turning");
            case 930 -> onServer(mc, p -> {
                Mob renegade = Renegades.turnedFrom(turner.getUUID());
                check("the human became a renegade", renegade != null);
                if (renegade != null) {
                    renegade.setNoAi(true);
                    renegade.setYRot(180);
                    renegade.setYBodyRot(180);
                    renegade.setYHeadRot(180);
                }
                turned = renegade;
            });
            case 940 -> shot("13-renegade");

            // A meltdown runs on the body itself. Last: it sets the floor alight.
            case 950 -> look(mc, X + .5, 5.5, 1.0);
            case 960 -> both(mc, "a meltdown", v -> note("meltdown on " + kind(v) + ": " + (VillagerMeltdown.start(v, 2000) != null)));
            case 1000 -> shot("14-meltdown");
            case 1006 -> both(mc, "ending the meltdown", VillagerMeltdown::cancel);
            case 1016 -> {
                onServer(mc, p -> {
                    for (Entity v : new Entity[] {vanilla, human, turner, turned}) if (v != null) {
                        Renegades.cancel(v);
                        v.discard();
                    }
                });
                System.out.println("MCA_EFFECTS done, failed=" + failed);
                PreviewQuiet.quit();
            }
            default -> { }
        }
    }

    private static String kind(Entity v) { return human(v) ? "the MCA human" : "the vanilla villager"; }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
        } catch (Exception ex) {
            PreviewQuiet.report("MCA_EFFECTS FAIL: screenshot " + pending + " " + ex);
        }
        pending = null;
    }
}
