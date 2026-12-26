package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.CryoRideClient;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.cryo.CryoBlastService;
import com.jayptucker.heroesevolved.cryo.CryoKitService;
import com.jayptucker.heroesevolved.cryo.CryoRideService;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.cryo.CryoTechniqueService;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.pyro.PyroService;
import com.jayptucker.heroesevolved.radiation.RadiationService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** Checks real survival controls and photographs solid ice from useful oblique views. */
@EventBusSubscriber(modid="heroesevolved", value=Dist.CLIENT)
public final class CryoPreview {
    private static boolean started;
    private static int ticks, world;
    private static String pending;
    private static Mob victim;
    private static ServerPlayer subject;
    private static Vec3 rideStart, ridePeak;
    private static float rideFoe;
    /** Where the ride's event-driven shots are, and the world tick each step began. */
    private static int rideStep = -1, rideMark;
    private CryoPreview() {}
    /** Fixes the camera this far to the rider's side (+x), above and ahead, looking at their middle. */
    private static void side(Minecraft mc, double dx, double dy, double dz) {
        Vec3 at = mc.player.position();
        TempestCamera.fix(at.add(dx, 1 + dy, dz), at.add(0, .9, .8));
    }
    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(mc.player.getUUID());
            if (p != null) action.accept(p);
        });
    }
    private static void scene(ServerPlayer p, double x, float yaw, float pitch) {
        CryoService.stopAll(p);
        if (victim != null) { victim.discard(); victim = null; }
        p.connection.teleport(x, -60, .5, yaw, pitch);
        p.setDeltaMovement(Vec3.ZERO); p.setOnGround(true); p.resetFallDistance();
        PlayerEnergyService.restore(p, 999);
        com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
    }
    private static Mob target(ServerPlayer p, double x, double z) {
        var t = EntityType.PILLAGER.create(p.serverLevel());
        t.setNoAi(true); t.setPersistenceRequired();
        t.moveTo(x, -60, z, 180, 0); p.serverLevel().addFreshEntity(t); return t;
    }
    private static void view(ServerPlayer p, Vec3 at) {
        Vec3 delta = at.subtract(p.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance()));
        p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, pitch);
    }
    private static void power(ServerPlayer player, ResourceLocation power) {
        player.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        player.setData(ModDataAttachments.POWER_INTRO_HISTORY,
                player.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        PlayerProgressionService.setLevel(player, 5);
        PlayerEnergyService.restore(player, 999);
    }
    @SuppressWarnings("unchecked")
    private static <T> T field(PlayerList list, String name) {
        try {
            Field field = PlayerList.class.getDeclaredField(name);
            field.setAccessible(true);
            return (T) field.get(list);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    private static void stageSubject(ServerPlayer owner, ResourceLocation power, String name) {
        subject = new FakePlayer(owner.serverLevel(), new GameProfile(UUID.randomUUID(), name));
        try {
            Field channel = Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            var connection = subject.connection.getConnection();
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        subject.moveTo(owner.getX(), owner.getY(), owner.getZ() + 6, -90, 0);
        power(subject, power);
        PlayerList list = owner.server.getPlayerList();
        CryoPreview.<List<ServerPlayer>>field(list, "players").add(subject);
        CryoPreview.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(subject.getUUID(), subject);
        owner.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(subject)));
        owner.serverLevel().addNewPlayer(subject);
        view(owner, subject.getBoundingBox().getCenter());
    }
    private static void removeSubject() {
        RadiationService.stopAll(subject);
        PyroService.forget(subject);
        PlayerList list = subject.server.getPlayerList();
        CryoPreview.<List<ServerPlayer>>field(list, "players").remove(subject);
        CryoPreview.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").remove(subject.getUUID());
        subject.serverLevel().removePlayerImmediately(subject, Entity.RemovalReason.DISCARDED);
        subject = null;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.cryo")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started=true; mc.options.pauseOnLostFocus=false; mc.options.guiScale().set(2);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules=new GameRules(); rules.getRule(GameRules.RULE_DAYLIGHT).set(false,null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false,null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false,null);
            mc.createWorldOpenFlows().createFreshLevel("Cryo-"+System.currentTimeMillis(),
                    new LevelSettings("Cryokinesis preview",GameType.SURVIVAL,false,Difficulty.EASY,true,rules,WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L,false,false),
                    access->access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(),mc.screen);
        }
        if(mc.player==null||mc.level==null)return;
        if(mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen)mc.setScreen(null);
        switch(++world) {
            case 180 -> server(mc,p->{
                com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
                power(p, ModAbilities.CRYOKINESIS_ID);
                PlayerPowerSyncService.sync(p);
                p.serverLevel().setDayTime(10000);p.serverLevel().setWeatherParameters(6000,0,false,false);
                scene(p,200.5,0,3);victim=target(p,200.5,6.5);view(p,victim.getBoundingBox().getCenter());
            });
            case 195 -> {mc.gui.getChat().clearMessages(true);mc.getToasts().clear();mc.options.hideGui=true;}
            // -PcryoFrom=<tick>: once the world is set up, jump to a later scene.
            case 196 -> { int from = Integer.getInteger("heroes.preview.cryo.from", 0); if (from > 197) world = from - 1; }
            case 200 -> {mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);ModKeyMappings.ABILITY_1.setDown(true);}
            case 201 -> pending="cryo-1a-ice-blast-windup.png";
            case 205 -> pending="cryo-1b-ice-blast-behind.png";
            case 209 -> pending="cryo-1b-ice-blast-profile.png";
            case 211 -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 213 -> pending="cryo-1c-ice-blast-front.png";
            case 216 -> {mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=false;}
            case 221 -> pending="cryo-1d-ice-blast-first-person.png";
            case 225 -> {ModKeyMappings.ABILITY_1.setDown(false);mc.options.hideGui=true;}
            case 229 -> pending="cryo-1e-ice-blast-aftermath.png";
            case 232 -> server(mc,p->{
                if(CryoBlastService.isStreaming(p)||CryoService.frostAmount(victim)<=0&&!CryoService.isFrozen(victim))throw new AssertionError("Ice Blast must build Frost and end on release");
                System.out.println("CRYO_CLIENT_BLAST PASS frost="+CryoService.frostAmount(victim));
            });
            case 245 -> {mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=false;server(mc,p->scene(p,400.5,0,30));}
            case 255 -> ModKeyMappings.ABILITY_2.setDown(true);
            case 256 -> ModKeyMappings.ABILITY_2.setDown(false);
            case 259 -> pending="cryo-2a-wall-frost-first-person.png";
            case 260 -> {mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.options.hideGui=true;}
            case 263 -> pending="cryo-2b-wall-frost-profile.png";
            case 269 -> server(mc,p->{
                if(CryoKitService.constructBlocks(p).isEmpty())throw new AssertionError("Sculpt must grow real terrain");
                var blocks=CryoKitService.constructBlocks(p);
                Vec3 center=Vec3.atCenterOf(blocks.get(blocks.size()/2));
                p.connection.teleport(405.5,-60,-2.5,40,0);view(p,center);
                System.out.println("CRYO_CLIENT_SCULPT PASS blocks="+blocks.size());
            });
            case 275 -> {mc.options.setCameraType(CameraType.FIRST_PERSON);pending="cryo-2-solid-sculpt-wall.png";}
            case 290 -> server(mc,p->scene(p,600.5,0,35));
            case 300 -> {mc.options.keyShift.setDown(true);ModKeyMappings.ABILITY_2.setDown(true);}
            case 301 -> {ModKeyMappings.ABILITY_2.setDown(false);mc.options.keyShift.setDown(false);}
            case 306 -> pending="cryo-3a-ramp-frost.png";
            case 315 -> server(mc,p->{
                var blocks=CryoKitService.constructBlocks(p);
                if(blocks.isEmpty())throw new AssertionError("Shift Sculpt must grow a ramp");
                Vec3 center=Vec3.atCenterOf(blocks.get(blocks.size()/2));
                p.connection.teleport(605.5,-60,-2.5,40,0);view(p,center);
            });
            case 320 -> pending="cryo-3-solid-sculpt-ramp.png";
            case 335 -> {mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);server(mc,p->{
                scene(p,800.5,0,0);rideStart=p.position();
                // A six-block water crossing makes the solid riding ribbon visible beneath the skates.
                for(int x=-2;x<=2;x++)for(int z=4;z<=10;z++)p.serverLevel().setBlock(BlockPos.containing(800.5+x,-61,z),Blocks.WATER.defaultBlockState(),3);
            });}
            case 345 -> ModKeyMappings.ABILITY_3.setDown(true);
            // Glacier Ride is held: the key stays down for the whole ride.
            case 346 -> mc.options.keyUp.setDown(true);
            case 360 -> pending="cryo-4-glacier-ribbon.png";
            case 366 -> mc.player.setYRot(mc.player.getYRot()+12);
            case 370 -> pending="cryo-5-glacier-carve.png";
            case 375 -> {mc.options.keyJump.setDown(true);mc.player.setXRot(-12);}
            case 382 -> pending="cryo-6-rising-ice-ramp.png";
            // The preview's server can fall behind its client-tick script, so these check only that the ribbon stepped up
            // and down at least once; the game tests own the climb and descent rates.
            case 391 -> {
                mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);mc.options.keyShift.setDown(true);
                server(mc,p->{
                    ridePeak=p.position();
                    if(ridePeak.y < rideStart.y+.45)throw new AssertionError("Space must lift the moving skater: "+ridePeak);
                });
            }
            case 401 -> pending="cryo-6b-descending-ice-ramp.png";
            case 409 -> {
                mc.options.keyShift.setDown(false);mc.options.keyUp.setDown(false);
                server(mc,p->{
                    double forward=p.position().subtract(ridePeak).horizontalDistance();
                    if(!CryoRideService.isRiding(p) || p.getY()>ridePeak.y-.45 || forward<5)
                        throw new AssertionError("Shift alone must descend and keep skating: peak="+ridePeak+", end="+p.position());
                    System.out.println("CRYO_CLIENT_RIDE PASS climb="+(ridePeak.y-rideStart.y)+" descent="+(ridePeak.y-p.getY())+" forward="+forward);
                    CryoRideService.stop(p,true);
                });
            }
            case 410 -> {ModKeyMappings.ABILITY_3.setDown(false);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=false;server(mc,p->{scene(p,1000.5,0,0);victim=target(p,1000.5,5.5);CryoService.chill(victim,60,p);view(p,victim.getBoundingBox().getCenter());});}
            case 420 -> ModKeyMappings.ABILITY_4.setDown(true);
            case 421 -> ModKeyMappings.ABILITY_4.setDown(false);
            case 425 -> pending="cryo-7a-prison-frost.png";
            case 430 -> pending="cryo-7-layered-prison.png";
            case 435 -> server(mc,p->{
                if(!CryoService.isFrozen(victim)||!CryoKitService.hasPrison(p))throw new AssertionError("Prepared Frost must create Crystal Prison");
                System.out.println("CRYO_CLIENT_PRISON PASS");
            });
            case 440 -> ModKeyMappings.ABILITY_4.setDown(true);
            case 441 -> ModKeyMappings.ABILITY_4.setDown(false);
            case 444 -> pending="cryo-8-shatter-shards.png";
            case 450 -> server(mc,p->{
                if(CryoService.isFrozen(victim)||CryoKitService.hasPrison(p))throw new AssertionError("Second prison key must shatter the prepared shell");
                System.out.println("CRYO_CLIENT_SHATTER PASS");
            });
            case 465 -> server(mc,p->{scene(p,1200.5,0,20);victim=target(p,1200.5,7.5);});
            case 475 -> ModKeyMappings.ABILITY_5.setDown(true);
            case 476 -> ModKeyMappings.ABILITY_5.setDown(false);
            case 481 -> pending="cryo-9a-whiteout-frost.png";
            case 485 -> pending="cryo-9-whiteout-growing.png";
            case 515 -> pending="cryo-10-whiteout-spires.png";
            case 535 -> server(mc,p->{
                p.connection.teleport(1210.5,-56,-9.5,0,0);view(p,new Vec3(1200.5,-59,5));
            });
            case 543 -> pending="cryo-10b-whiteout-field.png";
            case 550 -> {mc.options.keyShift.setDown(true);ModKeyMappings.ABILITY_5.setDown(true);}
            case 551 -> {ModKeyMappings.ABILITY_5.setDown(false);mc.options.keyShift.setDown(false);}
            case 555 -> pending="cryo-11-whiteout-collapse.png";
            case 565 -> server(mc,p->{
                if(CryoKitService.hasWhiteout(p))throw new AssertionError("Whiteout collapse must stop its active region");
                System.out.println("CRYO_CLIENT_WHITEOUT PASS");CryoService.stopAll(p);
            });
            case 575 -> {mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);mc.options.hideGui=true;server(mc,p->{
                scene(p,1400.5,0,0);
                p.setData(ModDataAttachments.PLAYER_ABILITIES,PlayerAbilityData.empty());PlayerPowerSyncService.sync(p);
                if(!CryoService.freezeSolid(p,60,null))throw new AssertionError("The local player must be trapped to exercise real shell inputs");
            });}
            case 582 -> pending="cryo-12-trapped-player.png";
            case 585,595,605 -> mc.options.keyJump.setDown(true);
            case 586,596,606 -> mc.options.keyJump.setDown(false);
            case 590,600 -> mc.options.keyAttack.setDown(true);
            case 591,601 -> mc.options.keyAttack.setDown(false);
            case 603 -> pending="cryo-13-prison-struggle.png";
            case 612 -> server(mc,p->{
                if(CryoService.isFrozen(p))throw new AssertionError("Alternating real Jump/Attack edges must crack the shell before its sixty-tick expiry");
                System.out.println("CRYO_CLIENT_STRUGGLE PASS");
            });
            case 625 -> server(mc,p->{
                power(p, ModAbilities.CRYOKINESIS_ID);
                PlayerPowerSyncService.sync(p);
                scene(p,1600.5,0,0);
            });
            case 640 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui=false;
                server(mc,p->{
                    stageSubject(p, ModAbilities.RADIATION_ID, "Reactor");
                    RadiationService.addMass(subject, 100);
                    RadiationService.beginDetonation(subject, 5, false);
                });
            }
            // The rescue needs twelve seconds of contact (240 ticks); the hold leaves room for the beam's wind-up.
            case 646 -> ModKeyMappings.ABILITY_1.setDown(true);
            case 735 -> pending="cryo-14-reactor-cooling.png";
            case 903 -> pending="cryo-15-reactor-stabilized.png";
            case 912 -> ModKeyMappings.ABILITY_1.setDown(false);
            case 916 -> server(mc,p->{
                boolean stable = !RadiationService.critical(subject) && RadiationService.mass(subject) <= 30;
                removeSubject();
                if (!stable) throw new AssertionError("Held Ice Blast must defuse the reactor");
                System.out.println("CRYO_CLIENT_REACTOR PASS");
            });
            case 931 -> server(mc,p->{
                scene(p,1800.5,0,0);
                p.serverLevel().setDayTime(13000);
                stageSubject(p, ModAbilities.PYROKINESIS_ID, "Pyro");
                if (!com.jayptucker.heroesevolved.pyro.PyroPreviewLink.press(subject, com.jayptucker.heroesevolved.pyro.PyroMoves.Move.BREATH, com.jayptucker.heroesevolved.newpower.Press.TAP)) throw new AssertionError("The Pyro stand-in must breathe fire");
            });
            case 940 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 941 -> pending="cryo-16-pyro-before.png";
            case 945 -> ModKeyMappings.ABILITY_1.setDown(true);
            case 954 -> pending="cryo-17-pyro-quenched.png";
            case 956 -> mc.options.setCameraType(CameraType.FIRST_PERSON);
            case 961 -> ModKeyMappings.ABILITY_1.setDown(false);
            case 969 -> server(mc,p->{
                boolean extinguished = com.jayptucker.heroesevolved.pyro.PyroMoves.free(subject);
                removeSubject();
                if (!extinguished) throw new AssertionError("Ice Blast must quench the breath");
                System.out.println("CRYO_CLIENT_PYRO PASS");
            });
            case 983 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.options.hideGui=true;
                server(mc,p->{
                    p.serverLevel().setDayTime(10000);
                    scene(p,2000.5,0,34);
                });
            }
            case 998 -> server(mc,p->{
                if (!CryoKitService.sculpt(p,5,true)) throw new AssertionError("Walkable stair preview could not place its first step");
            });
            case 1023 -> mc.options.keyUp.setDown(true);
            case 1051 -> pending="cryo-18-walking-ice-steps.png";
            case 1055 -> {
                mc.options.keyUp.setDown(false);
                server(mc,p->{
                    if (p.getY() < -58.5) throw new AssertionError("The player must walk up the real ice steps without jumping");
                    System.out.println("CRYO_CLIENT_RAMP_WALK PASS height="+p.getY());
                });
            }
            case 1071 -> server(mc,p->{
                scene(p,2200.5,0,5);
                // Double Weave is Rime Loom's Rank III reward (December 2026): the loom learned and used 75 times.
                p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.CRYOKINESIS_ID.toString(),
                        new SkillTreeData.Build(15, Set.of("cryokinesis_rime_loom"), Map.of())));
                p.setData(ModDataAttachments.POWER_JOURNEY, p.getData(ModDataAttachments.POWER_JOURNEY)
                        .withUses("cryokinesis", "cryokinesis_rime_loom", com.jayptucker.heroesevolved.ability.service.AbilityRanks.RANK_THREE));
                for (int x=-3;x<=3;x++) for (int z=2;z<=10;z++) for (int y=-62;y<=-61;y++)
                    p.serverLevel().setBlock(new BlockPos(2200+x,y,z),Blocks.AIR.defaultBlockState(),3);
            });
            case 1086 -> server(mc,p->{
                if (!CryoTechniqueService.activate(new AbilityUseContext(p,ModAbilities.CRYOKINESIS_ID,5,false),"rime_loom"))
                    throw new AssertionError("Rime Loom must start a deck over the gap");
            });
            case 1095 -> pending="cryo-19a-loom-frost.png";
            case 1117 -> pending="cryo-19-frost-bridge-growing.png";
            case 1142 -> mc.options.keyUp.setDown(true);
            case 1174 -> pending="cryo-20-crossing-frost-bridge.png";
            case 1178 -> {
                mc.options.keyUp.setDown(false);
                server(mc,p->{
                    if (p.getZ() < 5 || p.getY() < -60.15) throw new AssertionError("The woven deck must support a walking player over the gap");
                    System.out.println("CRYO_CLIENT_LOOM_WALK PASS at="+p.position());
                });
            }
            // Glacier Ride, reworked (December 2026): the stride from the side, the speed gauge, a ram, the leap and
            // the launch. The camera is fixed beside the rider each tick before a shot.
            case 1190 -> {mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);server(mc,p->{
                scene(p,1400.5,0,0);victim=target(p,1400.5,44.5);rideFoe=victim.getHealth();
            });}
            case 1198 -> ModKeyMappings.ABILITY_3.setDown(true);
            case 1199 -> mc.options.keyUp.setDown(true);
            case 1201 -> server(mc,p->{CryoRideService.changeSpeed(p,1);CryoRideService.changeSpeed(p,1);});
            case 1205, 1206 -> side(mc,4.2,1.1,1.2);
            case 1207 -> {side(mc,4.2,1.1,1.2);pending="cryo-21-ride-push-off.png";}
            case 1216, 1217 -> side(mc,4.5,1.2,1.5);
            case 1218 -> {side(mc,4.5,1.2,1.5);pending="cryo-22-ride-tuck.png";}
            case 1219 -> {TempestCamera.fix(null,null);mc.options.hideGui=false;}
            case 1224 -> pending="cryo-23-ride-gauge.png";
            case 1226 -> {mc.options.hideGui=true;rideStep=0;rideMark=world;}
            default -> { }
        }
        rideShots(mc);
    }
    /**
     * The rest of the ride's shots go by what the client sees, not by fixed ticks (the preview's server can run behind
     * its script): the frame the pillager is struck, then a double-tapped Space, the leap four and nine ticks up, the
     * landing, and letting go at speed for the launch.
     */
    private static double launchY;
    private static boolean sailed;

    private static void rideShots(Minecraft mc) {
        if (rideStep < 0) return;
        int id = mc.player.getId(), since = world - rideMark;
        float leap = CryoRideClient.leapAge(id, 0);
        switch (rideStep) {
            case 0 -> {
                var foe = victim == null ? null : mc.level.getEntity(victim.getId());
                boolean struck = foe instanceof net.minecraft.world.entity.LivingEntity body && body.hurtTime > 0;
                if (struck) { side(mc,-3.5,1.2,1.5); pending="cryo-24-ride-ram.png"; }
                if (struck || since > 80) { rideStep = 1; rideMark = world; }
            }
            case 1 -> {
                if (since == 1) TempestCamera.fix(null,null);
                if (since == 6 || since == 9) mc.options.keyJump.setDown(true);
                if (since == 7 || since == 10) mc.options.keyJump.setDown(false);
                if (leap >= 0) { rideStep = 2; rideMark = world; }
                else if (since > 40) throw new AssertionError("A double-tapped Space must leap");
            }
            case 2 -> {
                side(mc,5.5,.4,2);
                if (leap >= 4) { pending="cryo-25-ride-leap.png"; rideStep = 3; }
            }
            case 3 -> {
                side(mc,5,.2,1.2);
                if (leap >= 8 || leap < 0) { pending="cryo-26-ride-leap-spin.png"; rideStep = 4; rideMark = world; }
            }
            case 4 -> {
                side(mc,5,.6,1);
                if (leap < 0 && CryoRideClient.sinceLanding(id, 0) >= 1) { pending="cryo-27-ride-landing.png"; rideStep = 5; rideMark = world; }
                else if (since > 60) throw new AssertionError("The leap must come down");
            }
            case 5 -> {
                if (since == 1) TempestCamera.fix(null,null);
                if (since == 9) server(mc,p->{
                    if(!CryoRideService.isRiding(p))throw new AssertionError("The ride must survive its leap: "+p.position());
                });
                if (since >= 10 && since <= 13) side(mc,5,1,3);
                // Letting go of the held key at full speed is the launch.
                if (since == 11) ModKeyMappings.ABILITY_3.setDown(false);
                if (since == 13) pending="cryo-28-ride-launch.png";
                if (since == 13) launchY = mc.player.getY();
                // The sail, from the side, on the first frame the rider is clearly up off the field.
                if (since >= 14 && !sailed) {
                    side(mc,6,.2,2.5);
                    if (since >= 16 && !mc.player.onGround() && mc.player.getY() >= launchY + .8) { pending="cryo-29-ride-sailing.png"; sailed = true; }
                }
                if (since == 32) {
                    TempestCamera.fix(null,null);
                    if (!sailed) throw new AssertionError("Letting go at speed must throw the rider up off the ice: y " + launchY + " -> " + mc.player.getY());
                    mc.options.keyUp.setDown(false);
                    server(mc,p->{
                        if(CryoRideService.isRiding(p))throw new AssertionError("Letting go must end the ride");
                        if(victim==null||victim.getHealth()>=rideFoe)throw new AssertionError("The ride must ram the pillager in its lane");
                        System.out.println("CRYO_CLIENT_RIDE_REWORK PASS foe="+rideFoe+"->"+victim.getHealth()+" at="+p.position());
                    });
                }
                if (since == 42) { rideStep = -1; PreviewQuiet.quit(); }
            }
            default -> { }
        }
    }
    @SubscribeEvent public static void gui(RenderGuiEvent.Pre event) {
        if (Boolean.getBoolean("heroes.preview.cryo")
                && (world >= 216 && world < 225 || world >= 245 && world < 260 || world >= 410 && world < 575 || world >= 640)
                && !(world >= 1220 && world < 1230))
            event.setCanceled(true);
    }
    @SubscribeEvent public static void render(RenderFrameEvent.Post event) {
        if(pending==null)return;var mc=Minecraft.getInstance();
        try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out=mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);Files.createDirectories(out.getParent());image.writeToFile(out);
            System.out.println("CRYO_CAPTURE "+out);
        }catch(Exception ex){throw new RuntimeException(ex);}pending=null;
    }
}
