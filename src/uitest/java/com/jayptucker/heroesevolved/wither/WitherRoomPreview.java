package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.*;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import java.nio.file.Files;
import java.util.function.Consumer;

/**
 * Photographs the Ossuary coming apart (wither/Ossuary): the closed vault and its hide, the floor's rings and glass
 * channels, the breach's own sky through the tears; then the vessel breaking (the wall going, the middle rib falling and
 * lying along the rim, the channels lit), Critical Mass (the hide shed and drunk by the star, the floor's fissures, the
 * open ribs against the breach), and the scars a fight leaves (a slam's hollow, a pillar broken to a stump, a beam's
 * scorch glowing and cooled). Flag {@code heroes.preview.witherRoom}; shots in
 * {@code build/wither-room-preview/screenshots/}.
 */
@EventBusSubscriber(modid="heroesevolved",value=Dist.CLIENT)
public final class WitherRoomPreview {
    private static boolean started;private static int startup,age;private static String capture;
    private static void server(Consumer<ServerPlayer> task){var mc=Minecraft.getInstance();var id=mc.player.getUUID();mc.getSingleplayerServer().execute(()->{try{task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id));}catch(Throwable e){e.printStackTrace();PreviewQuiet.report("WITHER_ROOM FAIL "+e);}});}
    private static void look(Vec3 eye,Vec3 at){Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);TempestCamera.fix(eye,at);}
    private static void power(ServerPlayer p,ResourceLocation power){
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY,p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        p.setData(ModDataAttachments.PLAYER_ABILITIES,PlayerAbilityData.empty().replaceWithUnlockedPower(power));PlayerProgressionService.setPowerLevel(p,20);PlayerPowerSyncService.sync(p);
    }
    private static RiftWitherEntity boss(){var b=WitherArena.boss();if(b==null)throw new IllegalStateException("No Wither fight");return b;}
    private static void at(ServerPlayer p,Vec3 feet,Vec3 lookAt){p.teleportTo(p.serverLevel(),feet.x,feet.y,feet.z,0,0);p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,lookAt);p.connection.teleport(feet.x,feet.y,feet.z,p.getYRot(),p.getXRot());}
    private static void settle(){var b=boss();b.transition=0;b.crash=0;b.cancelChain();b.still(true);b.holdOff(100000);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(!Boolean.getBoolean("heroes.preview.witherRoom"))return;var mc=Minecraft.getInstance();
        if(!started&&++startup>35&&mc.screen!=null&&mc.getOverlay()==null){
            started=true;mc.options.pauseOnLostFocus=false;mc.options.renderDistance().set(8);mc.options.guiScale().set(2);mc.resizeDisplay();mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules=new GameRules();rules.getRule(GameRules.RULE_DAYLIGHT).set(false,null);rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false,null);
            mc.createWorldOpenFlows().createFreshLevel("Wither-Room-"+System.currentTimeMillis(),new LevelSettings("Wither Room",GameType.CREATIVE,false,Difficulty.NORMAL,true,rules,WorldDataConfiguration.DEFAULT),new WorldOptions(73,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(),mc.screen);
        }
        if(mc.player==null||mc.getSingleplayerServer()==null||mc.getOverlay()!=null)return;if(mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen)mc.setScreen(null);age++;
        mc.getToasts().clear();ClientScreenTintState.clear();
        Vec3 floor=WitherGeometry.floor();
        switch(age){
            case 104 -> server(PrologueService::skip);
            case 115 -> server(p->{CryoChamberService.release(p);p.removeAllEffects();WitherArena.reset(p.getServer(),false);p.teleportTo(p.getServer().overworld(),150.5,-60,150.5,0,0);power(p,ModAbilities.PYROKINESIS_ID);});
            case 140 -> server(p->PreviewQuiet.report("WITHER_ROOM_BREACH "+WitherArena.operatorStart(p,0)));
            case 330 -> server(p->{PreviewQuiet.report("WITHER_ROOM_ENTER "+WitherArena.operatorStart(p,1));var b=boss();b.skipArrival();b.unward();settle();b.setPos(floor.add(0,.35,0));p.setGameMode(GameType.SURVIVAL);p.getAbilities().invulnerable=true;});
            // ---- the room whole: the way in at eye height, the vault, the floor, the wall, a tear and the breach's sky
            case 430 -> {mc.options.hideGui=true;look(WitherGeometry.entrance().add(0,1.62,-1.5),floor.add(0,6,2));server(p->at(p,floor.add(5,0,-12),boss().core()));}
            case 450 -> capture="01-the-way-in.png";
            case 455 -> look(floor.add(-3,1.7,-17),floor.add(1,44,8));
            case 470 -> capture="02-the-vault-overhead.png";
            case 475 -> look(floor.add(-21,24,22),floor.add(1,1,-1));
            case 490 -> capture="03-the-floor-from-above.png";
            case 495 -> {look(floor.add(17,2.2,12),floor.add(27,2.5,-6));server(p->at(p,floor.add(21,0,2),floor.add(30,3,-3)));}
            case 510 -> capture="04-the-wall-and-its-dead.png";
            case 515 -> {look(floor.add(-6,3,-6),floor.add(24,27,9));server(p->at(p,floor.add(5,0,-12),boss().core()));}
            case 530 -> capture="05-a-tear-and-the-breach.png";
            case 535 -> look(floor.add(-13,1.9,-3),floor.add(6,.4,3));
            case 550 -> capture="06-the-channels-dark.png";
            // ---- the vessel breaks: the wall goes, the middle rib cracks, falls and lies along the rim
            case 560 -> {look(floor.add(3,7,-11),floor.add(28,7,1));server(p->{at(p,floor.add(13,0,-4),floor.add(30,5,0));boss().setPos(floor.add(-6,.35,4));boss().operatorPhase();});}
            case 571 -> capture="07-the-wall-goes.png";
            case 580 -> capture="08-the-rib-cracks.png";
            case 588 -> capture="09-the-rib-falls.png";
            case 594 -> capture="10-the-rib-lands.png";
            case 606 -> capture="11-dust.png";
            case 640 -> {server(p->{settle();boss().setPos(floor.add(0,.35,0));});look(floor.add(9,1.9,-1.5),floor.add(30,5,0));}
            case 655 -> capture="12-the-east-breach-at-eye-height.png";
            case 660 -> look(floor.add(-21,24,22),floor.add(1,1,-1));
            case 675 -> capture="13-broken-vessel-from-above.png";
            case 680 -> look(floor.add(-13,1.9,-3),floor.add(6,.4,3));
            case 695 -> capture="14-the-channels-lit.png";
            case 700 -> {look(floor.add(19,2,-9),floor.add(25,1.5,3));server(p->at(p,floor.add(21,0,-3),floor.add(26,2,3)));}
            case 715 -> capture="15-the-fallen-rib-as-cover.png";
            case 720 -> {look(floor.add(22,3,0),floor.add(-27,9,0));server(p->at(p,floor.add(-14,0,5),floor.add(-30,5,0)));}
            case 735 -> capture="16-the-west-breach-across-the-floor.png";
            // ---- Critical Mass: the hide is shed and drunk, the floor cracks open, four more arcs fall
            case 745 -> {look(floor.add(-3,1.7,-17),floor.add(1,40,6));server(p->{at(p,floor.add(5,0,-12),boss().core());boss().operatorPhase();});}
            case 766 -> capture="17-the-hide-tears-from-the-crown.png";
            case 784 -> capture="18-shed-and-drunk.png";
            case 800 -> {look(floor.add(-24,7,-12),floor.add(6,22,6));}
            case 806 -> capture="19-the-last-of-the-hide.png";
            case 840 -> {server(p->settle());look(floor.add(-3,1.7,-17),floor.add(1,44,8));}
            case 855 -> capture="20-open-ribs-and-the-breach.png";
            case 860 -> look(floor.add(-21,24,22),floor.add(1,1,-1));
            case 875 -> capture="21-critical-mass-from-above.png";
            case 880 -> look(floor.add(-13,1.9,-3),floor.add(6,.4,3));
            case 895 -> capture="22-fissures-and-fire-under-glass.png";
            case 900 -> {look(WitherGeometry.entrance().add(0,1.62,-1.5),floor.add(0,6,2));}
            case 915 -> capture="23-the-way-in-at-critical-mass.png";
            case 920 -> {look(floor.add(5,2.2,7),floor.add(22,8,21));server(p->at(p,floor.add(12,0,13),floor.add(22,5,21)));}
            case 935 -> capture="24-piers-and-sky.png";
            // ---- the scars a fight leaves
            case 940 -> {server(p->{var cage=p.serverLevel();Ossuary.slam(cage,floor.add(-17,0,-4),WitherGeometry.SLAM_RADIUS,7);at(p,floor.add(-21,0,-8),floor.add(-17,0,-4));});look(floor.add(-13,9,-13),floor.add(-17,0,-4));}
            case 955 -> capture="25-a-slam-leaves-a-hollow.png";
            case 960 -> {int[] pillar=WitherGeometry.PILLARS[1];Vec3 face=floor.add(pillar[0]+.5,3,pillar[1]+.5-pillar[2]-.6);
                look(floor.add(pillar[0]-11,5,pillar[1]-9),floor.add(pillar[0],4,pillar[1]));
                server(p->{at(p,floor.add(pillar[0]-5,0,pillar[1]-4),face);Ossuary.crash(p.serverLevel(),face,new Vec3(0,0,1));
                    SetPiecePayload.send(p.serverLevel(),com.jayptucker.heroesevolved.styles.Piece.WITHER_IMPACT,face,face.add(0,0,1),3,boss());});}
            case 964 -> capture="26-a-pillar-breaks.png";
            case 985 -> capture="27-the-stump-is-still-cover.png";
            case 990 -> {Vec3 struck=floor.add(4.5,0,-13.5);look(floor.add(1,3.2,-18),struck);
                server(p->{at(p,floor.add(8,0,-17),struck);for(int i=0;i<3;i++)Ossuary.scorch(p.serverLevel(),struck.add(i*2.2,9,0),struck.add(i*2.2,0,i*.8));});}
            case 1002 -> capture="28-a-beam-leaves-it-glowing.png";
            case 1115 -> capture="29-cooled-to-dark-stone.png";
            case 1120 -> server(p->{var cage=p.serverLevel();int east=0;for(int y=0;y<14;y++)if(!cage.getBlockState(BlockPos.containing(floor.add(30.5,y-2,0))).isAir())east++;
                PreviewQuiet.report("WITHER_ROOM_BROKEN "+(Ossuary.broken()==3&&Ossuary.pending()==0&&east==0&&Ossuary.stump(1)?"PASS":"FAIL")+" broken "+Ossuary.broken()+" pending "+Ossuary.pending()+" east wall cells "+east);});
            case 1130 -> PreviewQuiet.quit();
            default -> {}
        }
    }
    @SubscribeEvent public static void frame(RenderFrameEvent.Post event){
        if(capture==null)return;var mc=Minecraft.getInstance();
        try(var shot=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            var path=mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);Files.createDirectories(path.getParent());shot.writeToFile(path);System.out.println("WITHER_ROOM_CAPTURE "+capture);
        }catch(Exception e){throw new RuntimeException(e);}capture=null;
    }
}
