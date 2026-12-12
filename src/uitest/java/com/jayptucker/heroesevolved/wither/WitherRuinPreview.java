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
import net.minecraft.core.registries.Registries;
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
 * Photographs the two moves the Wither makes with the room it broke. Undertow (Broken Vessel): it rears, drives its
 * claws into the floor with its back to the fallen east arc, and the breach drags the room (the running air, the still
 * air in a pillar's lee, a real client dragged with no keys held, and how far). Vaultfall (Critical Mass): it hooks a
 * bare rib, the band fills from the rim inward, the rib comes down length by length, lands, throws a straight wave each
 * side and leaves its scar and two stumps; then a second rib from floor height. Flag {@code heroes.preview.witherRuin};
 * shots in {@code build/wither-ruin-preview/screenshots/}.
 */
@EventBusSubscriber(modid="heroesevolved",value=Dist.CLIENT)
public final class WitherRuinPreview {
    private static boolean started;private static int startup,age;private static String capture;
    private static volatile Vec3 dragFrom;
    /** A falling rib is photographed by its own age, not the client's ticks: a screenshot outlasts a tick, and the fall is twelve. */
    private static float[] fallAt;private static String[] fall;private static int fallNext;
    private static void falls(float[] ages,String... names){fallAt=ages;fall=names;fallNext=0;}
    private static void server(Consumer<ServerPlayer> task){var mc=Minecraft.getInstance();var id=mc.player.getUUID();mc.getSingleplayerServer().execute(()->{try{task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id));}catch(Throwable e){e.printStackTrace();PreviewQuiet.report("WITHER_RUIN FAIL "+e);}});}
    private static void look(Vec3 eye,Vec3 at){Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);TempestCamera.fix(eye,at);}
    private static RiftWitherEntity boss(){var b=WitherArena.boss();if(b==null)throw new IllegalStateException("No Wither fight");return b;}
    private static void at(ServerPlayer p,Vec3 feet,Vec3 lookAt){p.teleportTo(p.serverLevel(),feet.x,feet.y,feet.z,0,0);p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,lookAt);p.connection.teleport(feet.x,feet.y,feet.z,p.getYRot(),p.getXRot());}
    private static void settle(Vec3 stand){var b=boss();b.transition=0;b.crash=0;b.stagger=0;b.cancelChain();b.still(true);b.holdOff(100000);b.setPos(stand);b.clock+=1000;}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(!Boolean.getBoolean("heroes.preview.witherRuin"))return;var mc=Minecraft.getInstance();
        if(!started&&++startup>35&&mc.screen!=null&&mc.getOverlay()==null){
            started=true;mc.options.pauseOnLostFocus=false;mc.options.renderDistance().set(8);mc.options.guiScale().set(2);mc.resizeDisplay();mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules=new GameRules();rules.getRule(GameRules.RULE_DAYLIGHT).set(false,null);rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false,null);
            mc.createWorldOpenFlows().createFreshLevel("Wither-Ruin-"+System.currentTimeMillis(),new LevelSettings("Wither Ruin",GameType.CREATIVE,false,Difficulty.NORMAL,true,rules,WorldDataConfiguration.DEFAULT),new WorldOptions(73,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(),mc.screen);
        }
        if(mc.player==null||mc.getSingleplayerServer()==null||mc.getOverlay()!=null)return;if(mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen)mc.setScreen(null);age++;
        mc.getToasts().clear();ClientScreenTintState.clear();
        Vec3 floor=WitherGeometry.floor();
        switch(age){
            case 104 -> server(PrologueService::skip);
            case 115 -> server(p->{CryoChamberService.release(p);p.removeAllEffects();WitherArena.reset(p.getServer(),false);p.teleportTo(p.getServer().overworld(),150.5,-60,150.5,0,0);
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY,p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.PYROKINESIS_ID));
                p.setData(ModDataAttachments.PLAYER_ABILITIES,PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.PYROKINESIS_ID));PlayerProgressionService.setPowerLevel(p,20);PlayerPowerSyncService.sync(p);});
            case 140 -> server(p->PreviewQuiet.report("WITHER_RUIN_BREACH "+WitherArena.operatorStart(p,0)));
            case 330 -> server(p->{PreviewQuiet.report("WITHER_RUIN_ENTER "+WitherArena.operatorStart(p,1));var b=boss();b.skipArrival();b.unward();settle(floor.add(0,.35,-2));p.setGameMode(GameType.SURVIVAL);p.getAbilities().invulnerable=true;p.onUpdateAbilities();});
            // ---- Broken Vessel: the east and west arcs of the wall fall, and it can drag the room toward one
            case 400 -> {mc.options.hideGui=true;server(p->{at(p,floor.add(6,0,-8),boss().core());boss().operatorPhase();});look(floor.add(-15,21,-15),floor.add(13,0,0));}
            case 500 -> server(p->{settle(floor.add(0,.35,-2));at(p,floor.add(6,0,-8),boss().core());});
            case 510 -> server(p->{var b=boss();b.start(WitherGeometry.Move.UNDERTOW);
                PreviewQuiet.report("WITHER_RUIN_TIDE_PICK "+(b.tideGap==0?"PASS":"FAIL")+" gap "+b.tideGap+" windup "+b.actionWindup()+" phase "+b.phase());});
            case 524 -> capture="01-undertow-it-rears-and-the-rim-lights.png";
            case 541 -> capture="02-claws-into-the-floor.png";
            case 546 -> server(p->dragFrom=p.position());
            case 553 -> capture="03-the-tide-takes-hold.png";
            case 566 -> capture="04-the-tide-at-full.png";
            case 568 -> look(floor.add(1,2.6,-10.5),floor.add(30,3,-1));
            case 575 -> capture="05-dragged-toward-the-gap.png";
            case 577 -> look(floor.add(-11,2.2,-9),floor.add(1,4.5,-2));
            case 585 -> capture="06-it-clings-with-its-back-to-the-breach.png";
            case 587 -> look(floor.add(4,14,19),floor.add(15,0,4));
            case 595 -> capture="07-still-air-in-a-pillars-lee.png";
            case 598 -> look(floor.add(-15,21,-15),floor.add(13,0,0));
            case 612 -> {capture="08-it-lets-go.png";server(p->{var b=boss();double dragged=dragFrom==null?-1:p.position().subtract(dragFrom).dot(WitherGeometry.undertow(dragFrom,0));
                PreviewQuiet.report("WITHER_RUIN_TIDE "+(b.motion==null&&dragged>5&&dragged<14?"PASS":"FAIL")+" dragged "+String.format("%.2f",dragged)+" blocks toward the gap with no keys held, to "+p.position().subtract(floor));});}
            // ---- Critical Mass: the hide is shed, and the bare ribs are its to pull down
            case 620 -> {server(p->{at(p,floor.add(5,0,-12),boss().core());boss().operatorPhase();});look(floor.add(-24,17,-13),floor.add(3,9,7));}
            case 735 -> {look(floor.add(7,15,-14),floor.add(-2,6,8));server(p->{settle(floor.add(-7,.35,3));at(p,floor.add(5,0,8),boss().core());
                PreviewQuiet.report("WITHER_RUIN_BARE "+(Ossuary.bare()&&boss().phase()==3?"PASS":"FAIL")+" broken "+Ossuary.broken()+" pending "+Ossuary.pending());});}
            case 748 -> capture="09-the-bare-vault-before.png";
            case 750 -> server(p->{var b=boss();b.start(WitherGeometry.Move.VAULT);
                PreviewQuiet.report("WITHER_RUIN_RIB_PICK "+(b.vaultRib==8?"PASS":"FAIL")+" rib "+b.vaultRib+" windup "+b.actionWindup());});
            case 759 -> capture="10-it-hooks-a-rib.png";
            // The game is slowed from here until the dust settles, so every age of the fall below gets a frame of its own
            // (a photograph this size outlasts six ordinary ticks, and the whole fall is twelve).
            case 762 -> {server(p->p.getServer().tickRateManager().setTickRate(4));falls(new float[]{1.5F,4,6.5F,9,11.5F,13.5F,18,26},"12-torn-loose.png","13-its-feet-strike-first.png","14-coming-down.png",
                    "15-nearly-down.png","16-the-crown-lands.png","17-a-straight-wave-each-side.png","18-the-wave-rolls-out.png","19-dust-along-the-line.png");}
            case 768 -> capture="11-the-band-fills-from-the-rim.png";
            case 800 -> server(p->p.getServer().tickRateManager().setTickRate(20));
            case 818 -> look(floor.add(-13,13,-9),floor.add(2,0,8));
            case 826 -> {capture="20-the-scar-and-two-stumps.png";server(p->PreviewQuiet.report("WITHER_RUIN_RIB "+(Ossuary.ribsDown()==1&&!Ossuary.ribStands(8)&&Ossuary.stump(0)&&Ossuary.stump(1)&&boss().fall==null?"PASS":"FAIL")
                    +" ribs down "+Ossuary.ribsDown()+" stumps "+Ossuary.stump(0)+" "+Ossuary.stump(1)));}
            // ---- a second rib, from the floor beside the band
            case 830 -> {server(p->{settle(floor.add(-7,.35,10.5));at(p,floor.add(4,0,16),boss().core());});look(floor.add(-21,2.4,23.5),floor.add(4,5,15));}
            case 840 -> server(p->boss().start(WitherGeometry.Move.VAULT));
            case 850 -> {server(p->p.getServer().tickRateManager().setTickRate(4));falls(new float[]{2,5,8,10.5F,13,18},"22-torn-loose-at-eye-height.png","23-falling-at-eye-height.png","24-its-feet-strike.png",
                    "25-the-crown-comes-down.png","26-landed-at-eye-height.png","27-the-wave-at-eye-height.png");}
            case 857 -> capture="21-the-band-at-eye-height.png";
            case 886 -> server(p->p.getServer().tickRateManager().setTickRate(20));
            case 905 -> {capture="28-what-is-left.png";server(p->PreviewQuiet.report("WITHER_RUIN_SECOND "+(Ossuary.ribsDown()==2&&!Ossuary.ribStands(16)&&WitherArena.status(p.getServer()).contains("2 rib(s)")?"PASS":"FAIL")
                    +" "+WitherArena.status(p.getServer())));}
            case 915 -> PreviewQuiet.quit();
            default -> {}
        }
    }
    @SubscribeEvent public static void frame(RenderFrameEvent.Post event){
        var mc=Minecraft.getInstance();
        if(capture==null&&fall!=null&&fallNext<fall.length){
            var falling=com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.running(com.jayptucker.heroesevolved.styles.Piece.WITHER_VAULTFALL);
            if(!falling.isEmpty()){float t=falling.getLast().age(mc.getTimer().getGameTimeDeltaPartialTick(false));
                if(t>=fallAt[fallNext]){capture=fall[fallNext++];System.out.println("WITHER_RUIN_FALL_AGE "+t+" "+capture);}}
        }
        if(capture==null)return;
        try(var shot=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            var path=mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);Files.createDirectories(path.getParent());shot.writeToFile(path);System.out.println("WITHER_RUIN_CAPTURE "+capture);
        }catch(Exception e){throw new RuntimeException(e);}capture=null;
    }
}
