package com.jayptucker.heroesevolved.uitest;
import com.jayptucker.heroesevolved.client.*;
import com.jayptucker.heroesevolved.network.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import java.nio.file.*;
@EventBusSubscriber(modid="heroesevolved",value=Dist.CLIENT)
public final class TelepathyPreview {
    static net.minecraft.world.entity.Mob puppet, target; static Vec3 puppetStart;
    static int ticks,world;static boolean started;static String pending;
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        if(!Boolean.getBoolean("heroes.preview.telepathy"))return;
        Minecraft mc=Minecraft.getInstance();
        if(!started&&++ticks>40&&mc.screen!=null&&mc.getOverlay()==null){
            started=true;mc.options.pauseOnLostFocus=false;mc.options.guiScale().set(3);mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules=new GameRules();rules.getRule(GameRules.RULE_DAYLIGHT).set(false,null);rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false,null);
            mc.createWorldOpenFlows().createFreshLevel("Telepathy-"+System.currentTimeMillis(),new LevelSettings("Telepathy preview",GameType.SURVIVAL,false,Difficulty.NORMAL,true,rules,WorldDataConfiguration.DEFAULT),new WorldOptions(77L,false,false),access->access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(),mc.screen);
        }
        if(mc.player==null||mc.level==null)return;
        if(mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen)mc.setScreen(null);
        world++;
        if(world==180)mc.getSingleplayerServer().execute(()->{
            var p=mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
            com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
            p.connection.teleport(200.5,-60,200.5,0,0);p.serverLevel().setDayTime(11000);
        });
        if(world==225){mc.gui.getChat().clearMessages(true);mc.getToasts().clear();}
        if(world==230)IllusionClient.accept(new IllusionPayload(1,0,mc.player.getId(),new Vec3(200.5,-60,207),new Vec3(200.5,-60,202),180));
        if(world==255)pending="telepathy-double.png";
        if(world==275){IllusionClient.accept(new IllusionPayload(1,-1,0,Vec3.ZERO,Vec3.ZERO,0));IllusionClient.accept(new IllusionPayload(2,3,0,new Vec3(200.5,-60,205),Vec3.ZERO,120));}
        if(world==295)pending="telepathy-chest.png";
        if(world==310){IllusionClient.accept(new IllusionPayload(2,-1,0,Vec3.ZERO,Vec3.ZERO,0));IllusionClient.accept(new IllusionPayload(3,4,0,new Vec3(200.5,-60,206),Vec3.ZERO,120));}
        if(world==330)pending="telepathy-shelter.png";
        if(world>=350&&world<=380)TelepathyClient.update(new MindStatePayload(3,0,96,48,1,1,1,0));
        // The possessor is typing as you: their half-written line shows where your chat box would be.
        if(world==350)TelepathyClient.typed("meet me by the old water tow");
        if(world==365)pending="telepathy-resistance.png";
        if(world==395){TelepathyClient.update(new MindStatePayload(0,-1,0,0,0,0,0,0));TelepathyClient.update(new MindStatePayload(6,0,0,0,0,0,0,0));}
        if(world==405)pending="telepathy-choices.png";
        if(world==430){
            mc.setScreen(null);
            mc.getSingleplayerServer().execute(()->{
                var p=mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                var id=com.jayptucker.heroesevolved.ability.registry.ModAbilities.TELEPATHY_ID;
                p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES,com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().assignDormant(id).unlock(id));
                p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY).with(id));
                com.jayptucker.heroesevolved.progression.PlayerProgressionService.setLevel(p,5);
                p.connection.teleport(200.5,-60,200.5,0,0);
                puppet=net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
                puppet.moveTo(200.5,-60,204.5,0,0);puppet.setYHeadRot(0);puppet.setNoAi(true);p.serverLevel().addFreshEntity(puppet);puppetStart=puppet.position();
                target=net.minecraft.world.entity.EntityType.VILLAGER.create(p.serverLevel());target.setPos(200.5,-60,208);target.setNoAi(true);p.serverLevel().addFreshEntity(target);
                if(!com.jayptucker.heroesevolved.telepathy.TelepathyFocus.start(p,5))throw new AssertionError("Preview cannot read the mob");
            });
        }
        if(world==468)possess(mc,puppet);
        if(world==482)pending="telepathy-puppet-windup.png";
        // Puppet, from the moment control begins: the glide in, the body's eyes and screen, a walk that must need no
        // correction from the server, a strike, the view from behind and in front, and the glide home.
        if(world>468&&controlAt<0&&TelepathyClient.role()==2)controlAt=world;
        int c=controlAt<0?-1:world-controlAt;
        if(c==1)recording=true;
        if(c==4||c==42||c==62)mc.gui.getChat().clearMessages(false);
        if(c==6)pending="telepathy-puppet-glide.png";
        if(c==20){pending="telepathy-puppet-hud.png";snapsBefore=snaps();}
        // The villager steps aside while the husk walks (a shove between them is a real correction), then waits in front.
        if(c==21)mc.getSingleplayerServer().execute(()->target.setPos(204.5,-60,214));
        if(c==22){mc.options.keyUp.setDown(true);lastBody=body(mc).position();walkFrom=lastBody;}
        if(c>22&&c<=40){
            Vec3 now=body(mc).position();double step=now.z-lastBody.z;
            if(c>25){maxStep=Math.max(maxStep,step);minStep=Math.min(minStep,step);}
            lastBody=now;
        }
        if(c==40){
            mc.options.keyUp.setDown(false);recording=false;
            double moved=body(mc).position().distanceTo(walkFrom);
            PreviewQuiet.check("TELEPATHY_PUPPET_WALK",moved>2,"the body walks at a player's pace ("+String.format("%.2f",moved)+" blocks in 18 ticks)");
            PreviewQuiet.check("TELEPATHY_PUPPET_SMOOTH",snaps()==snapsBefore&&minStep>-.01&&maxStep<.6,
                    "walking on flat ground needs no correction (snaps "+snapsBefore+"->"+snaps()+") and every step goes forward evenly ("
                    +String.format("%.3f to %.3f",minStep,maxStep)+" a tick)");
            PreviewQuiet.check("TELEPATHY_PUPPET_VIEW",frameJump<1.5,"the view never cuts while gliding in and walking (fastest "+String.format("%.2f",frameJump)+" blocks a tick, measured between frames)");
            Vec3 here=body(mc).position();
            mc.getSingleplayerServer().execute(()->{
                PreviewQuiet.check("TELEPATHY_PUPPET_AGREE",puppet.position().distanceTo(here)<.5,"the server's body stands where the client walked it ("+String.format("%.2f",puppet.position().distanceTo(here))+")");
                target.setPos(puppet.position().add(0,0,1.8));
            });
        }
        if(c==30)mc.getSingleplayerServer().execute(()->{
            var p=mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
            PreviewQuiet.check("TELEPATHY_PUPPET_STAMINA",com.jayptucker.heroesevolved.energy.StaminaDrain.active(p,com.jayptucker.heroesevolved.telepathy.PossessionService.DRAIN)
                    &&com.jayptucker.heroesevolved.energy.StaminaDrain.rate(p)>0,"holding the body drains stamina ("+com.jayptucker.heroesevolved.energy.StaminaDrain.rate(p)+"/s)");
        });
        if(c==44){mc.options.keyAttack.setDown(true);net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey());}
        if(c==45){mc.options.keyAttack.setDown(false);pending="telepathy-mob-control.png";}
        if(c==55)mc.getSingleplayerServer().execute(()->PreviewQuiet.check("TELEPATHY_MOB_CLIENT_CHECK",target.getHealth()<target.getMaxHealth(),"the held husk's strike lands (villager health "+target.getHealth()+")"));
        if(c==56)mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        if(c==64)pending="telepathy-puppet-behind.png";
        if(c==66)mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        if(c==74)pending="telepathy-puppet-strings.png";
        if(c==76){mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);PacketDistributor.sendToServer(new MindInputPayload(2,0,0,0,0,0,0,false,false));}
        if(c==82)pending="telepathy-puppet-return.png";
        // A creeper next: the screen names its trick, and it swells only while the attack key is held.
        if(c==100)mc.getSingleplayerServer().execute(()->{
            var p=mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
            puppet.discard();target.discard();
            p.connection.teleport(200.5,-60,200.5,0,7);
            creeper=net.minecraft.world.entity.EntityType.CREEPER.create(p.serverLevel());
            creeper.moveTo(200.5,-60,206.5,0,0);creeper.setYHeadRot(0);creeper.setNoAi(true);p.serverLevel().addFreshEntity(creeper);
        });
        if(c==104)mc.getSingleplayerServer().execute(()->{
            var p=mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
            PreviewQuiet.check("TELEPATHY_PUPPET_READ",com.jayptucker.heroesevolved.telepathy.TelepathyFocus.start(p,5),"the telepath reads the creeper");
        });
        if(c==144)possess(mc,creeper);
        if(c>144&&creeperAt<0&&TelepathyClient.role()==2)creeperAt=world;
        int k=creeperAt<0?-1:world-creeperAt;
        if(k==10)mc.gui.getChat().clearMessages(false);
        if(k==12)mc.options.keyAttack.setDown(true);
        if(k==26)pending="telepathy-puppet-creeper.png";
        if(k==27)mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        if(k==34){pending="telepathy-puppet-creeper-outside.png";mc.getSingleplayerServer().execute(()->swelled=creeper.getSwelling(1));}
        if(k==36){mc.options.keyAttack.setDown(false);mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);}
        if(k==50)mc.getSingleplayerServer().execute(()->PreviewQuiet.check("TELEPATHY_PUPPET_SWELL",creeper.isAlive()&&swelled>.3&&creeper.getSwelling(1)<swelled,
                "the creeper swells while Attack is held and calms when it is let go ("+String.format("%.2f then %.2f",swelled,creeper.getSwelling(1))+")"));
        if(k==52)PacketDistributor.sendToServer(new MindInputPayload(2,0,0,0,0,0,0,false,false));
        if(!done&&(k==70||world>1300)){done=true;PreviewQuiet.check("TELEPATHY_PUPPET_RAN",controlAt>=0&&creeperAt>=0,"both bodies were taken on this client");PreviewQuiet.quit();}
    }
    static net.minecraft.world.entity.monster.Creeper creeper;
    static int controlAt=-1,creeperAt=-1,snapsBefore;static Vec3 walkFrom,lastBody,lastCamera;static double maxStep=-1,minStep=1,frameJump;static float swelled;static boolean recording,done;
    static void possess(Minecraft mc,net.minecraft.world.entity.Mob body){
        mc.getSingleplayerServer().execute(()->{
            var p=mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
            com.jayptucker.heroesevolved.telepathy.TelepathyFocus.stop(p);
            PreviewQuiet.check("TELEPATHY_PUPPET_START",com.jayptucker.heroesevolved.telepathy.PossessionService.start(p,body,5,false),"Puppet takes the "+body.getType().getDescription().getString());
        });
    }
    /** The body as this client has it (the server's entity is another object). */
    static net.minecraft.world.entity.Entity body(Minecraft mc){return mc.level.getEntity(puppet.getId());}
    static int snaps(){try{var f=PuppetClient.class.getDeclaredField("snap");f.setAccessible(true);return f.getInt(null);}catch(ReflectiveOperationException ex){throw new RuntimeException(ex);}}
    /**
     * How fast the view moves between frames while it glides in and walks, in blocks a game tick, so a slow frame rate
     * doesn't read as a jump: the glide peaks near 0.6, a walk is 0.2, and a cut to another place is many blocks at once.
     */
    @SubscribeEvent public static void frame(RenderFrameEvent.Post e){
        var mc=Minecraft.getInstance();
        if(!recording||mc.level==null){lastCamera=null;return;}
        Vec3 at=mc.gameRenderer.getMainCamera().getPosition();
        double t=mc.level.getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(true);
        if(lastCamera!=null&&t-lastFrameAt>1e-3)frameJump=Math.max(frameJump,at.distanceTo(lastCamera)/Math.max(t-lastFrameAt,.05));
        lastCamera=at;lastFrameAt=t;
    }
    static double lastFrameAt;
    @SubscribeEvent public static void render(RenderFrameEvent.Post e){if(pending==null)return;var mc=Minecraft.getInstance();try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){Path out=mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);Files.createDirectories(out.getParent());image.writeToFile(out);}catch(Exception ex){throw new RuntimeException(ex);}pending=null;}
}
