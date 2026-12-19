package com.jayptucker.heroesevolved.client;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid=HeroesEvolved.MOD_ID,value=Dist.CLIENT)
public final class TelepathyClient {
    private static MindStatePayload state=new MindStatePayload(0,-1,0,0,0,0,0,0);
    private static long seen, roleSince=-1000; private static int previousRole;
    /** The possessor's half-typed line as the possessed player sees it, and the last line this possessor sent. */
    private static String typing="", sentTyping="";
    public static void typed(String text){typing=text;}
    public static int bodyId(){return role()==2?state.entity():Minecraft.getInstance().player.getId();}
    public static int role(){return state.role();}
    public static boolean immobilized(){return role()==1||role()==2||role()==4||role()==3&&state.focus()==1;}
    /** Whether someone else is moving this player's body now (not only reaching for it). */
    public static boolean controlled(){return role()==3&&state.focus()==1;}
    /** When the current role began, in game ticks. */
    public static long roleSince(){return roleSince;}
    /** The body this telepath holds or looks out of, if this client has it. */
    public static Entity body(){Minecraft mc=Minecraft.getInstance();return (role()==2||role()==4)&&mc.level!=null?mc.level.getEntity(state.entity()):null;}
    public static void update(MindStatePayload p){
        Minecraft mc=Minecraft.getInstance();
        if(p.role()==5||p.role()==6){mc.setScreen(new Choice(p.role()==6));return;}
        previousRole=role();state=p;seen=mc.level==null?0:mc.level.getGameTime();
        if(p.role()!=previousRole)roleSince=seen;
        if(p.role()!=3)typing="";
        // Looking out of another body is a moved view (PuppetCamera), never Minecraft.setCameraEntity: your own player keeps reporting.
        if(previousRole==2&&p.role()!=2)PuppetClient.release();
        if((previousRole==2||previousRole==4)&&p.role()!=2&&p.role()!=4)com.jayptucker.heroesevolved.client.effects.PuppetCamera.leave();
        if(p.role()==0 && previousRole!=0){mc.setScreen(null);ClientMomentum.clear();ClientResonance.clear();ClientStrain.clear();ClientDensity.clear();ClientRegenerationState.clear();}
        if((p.role()==2||p.role()==4)&&mc.player!=null&&mc.level!=null){
            Entity target=mc.level.getEntity(p.entity());
            if(target!=null&&!com.jayptucker.heroesevolved.client.effects.PuppetCamera.looksThrough(target))com.jayptucker.heroesevolved.client.effects.PuppetCamera.enter(target,p.role()==2);
            if(target!=null&&p.role()==2)PuppetClient.take(target);
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Pre e){
        Minecraft mc=Minecraft.getInstance();if(mc.player==null||mc.level==null){state=new MindStatePayload(0,-1,0,0,0,0,0,0);return;}
        if(immobilized()&&mc.level.getGameTime()-seen>40){update(new MindStatePayload(0,-1,0,0,0,0,0,0));return;}
        if(role()==1||role()==2||role()==4)mc.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        if(role()==2){
            // The body itself is walked by PuppetClient, which also sends the keys.
            Entity body=mc.level.getEntity(state.entity());
            // A possessed player watches their own chat box fill with words they did not type.
            String line=body instanceof net.minecraft.world.entity.player.Player&&mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen chat?chatLine(chat):"";
            if(!line.equals(sentTyping)){sentTyping=line;PacketDistributor.sendToServer(new MindTypingPayload(line));}
        }else sentTyping="";
    }
    private static String chatLine(Screen chat){
        String line=chat.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance).map(box->((net.minecraft.client.gui.components.EditBox)box).getValue()).findFirst().orElse("");
        return line.length()>MindTypingPayload.MAX_LENGTH?line.substring(0,MindTypingPayload.MAX_LENGTH):line;
    }
    @SubscribeEvent public static void movement(MovementInputUpdateEvent e){if(immobilized()){e.getInput().forwardImpulse=0;e.getInput().leftImpulse=0;e.getInput().jumping=false;e.getInput().shiftKeyDown=false;}}
    @SubscribeEvent public static void key(InputEvent.Key e){
        if(e.getAction()!=GLFW.GLFW_PRESS)return;
        if(role()==3){int cue=switch(e.getKey()){case GLFW.GLFW_KEY_UP->0;case GLFW.GLFW_KEY_RIGHT->1;case GLFW.GLFW_KEY_DOWN->2;case GLFW.GLFW_KEY_LEFT->3;default->-1;};if(cue>=0)PacketDistributor.sendToServer(new MindInputPayload(1,cue,state.nonce(),0,0,0,0,false,false));}
        else if((role()==1||role()==2||role()==4)&&e.getKey()==GLFW.GLFW_KEY_ESCAPE)PacketDistributor.sendToServer(new MindInputPayload(2,0,0,0,0,0,0,false,false));
    }
    @SubscribeEvent public static void attack(InputEvent.InteractionKeyMappingTriggered e){
        Minecraft mc=Minecraft.getInstance();
        if(role()==2&&mc.level!=null&&mc.level.getEntity(state.entity()) instanceof net.minecraft.world.entity.Mob){
            // A mob's body has no hands to use: the buttons do its tricks (com.jayptucker.heroesevolved.telepathy.PuppetBodies).
            e.setCanceled(true);e.setSwingHand(false);
            if(e.isAttack()||e.isUseItem())PacketDistributor.sendToServer(new MindInputPayload(e.isAttack()?6:7,0,0,0,0,mc.player.getYRot(),mc.player.getXRot(),false,false));
        }
        if(role()==1||role()==4||role()==3&&state.focus()==1){e.setCanceled(true);e.setSwingHand(false);}
    }
    public static void render(GuiGraphics g,net.minecraft.client.DeltaTracker delta){
        Minecraft mc=Minecraft.getInstance();if(mc.player==null)return;
        int w=g.guiWidth(),h=g.guiHeight(),cx=w/2;
        if(role()>=1&&role()<=4){
            // The violet edges close in as the hold begins, rather than appearing at once.
            float in=mc.level==null?1:Math.clamp((mc.level.getGameTime()-roleSince+delta.getGameTimeDeltaPartialTick(true))/10f,0,1);
            for(int i=0;i<12;i++){int c=((int)((30-i*2)*in)<<24)|0x642591;g.fill(i*3,0,i*3+3,h,c);g.fill(w-i*3-3,0,w-i*3,h,c);}
            if(role()==2){puppet(g,mc,w,h,in);return;}
            String title=role()==3?(state.focus()==1?"YOUR MIND IS BEING CONTROLLED":"SOMEONE IS ENTERING YOUR MIND"):role()==1?"ENTERING THEIR MIND":"SHARED SIGHT";
            int titleY=role()==3?h/2-40:32;
            g.drawCenteredString(mc.font,title,cx,titleY,0xEDCBFF);
            // The windup's countdown, shared sight's, or (held) how long the telepath's stamina can pay for the hold.
            if(state.ticks()>=0)g.drawCenteredString(mc.font,String.format(java.util.Locale.ROOT,"%.1f seconds",state.ticks()/20f),cx,titleY+14,0xC4ABD8);
            if(role()==3){
                String[] names={"UP ↑","RIGHT →","DOWN ↓","LEFT ←"};
                g.fill(cx-100,h/2+18,cx+100,h/2+83,0xD0181028);
                g.drawCenteredString(mc.font,"PRESS "+names[Math.clamp(state.cue(),0,3)]+" TO FIGHT BACK",cx,h/2+29,0xFFFFFF);
                com.jayptucker.heroesevolved.gui.HudGauges.at(g,cx-com.jayptucker.heroesevolved.gui.HudGauges.SIZE/2,h/2+42,
                        com.jayptucker.heroesevolved.gui.HudGauges.Gauge.ring(state.resistance()/100F,0xFFDBB4FF).middle(state.resistance()+"%").label("BREAK FREE"));
            }else g.drawCenteredString(mc.font,"Esc · return to yourself",cx,60,0xB59CCB);
            if(role()==3&&!typing.isEmpty()){
                // Where their own chat box would be; above it when they have it open themselves.
                int y=h-(mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen?26:12);
                String shown=mc.font.plainSubstrByWidth(typing,w-16,true)+(net.minecraft.Util.getMillis()/400%2==0?"_":"");
                g.fill(2,y-2,Math.min(w-2,mc.font.width(shown)+8),y+10,0x90180C28);
                g.drawString(mc.font,shown,4,y,0xEDCBFF);
            }
        }
    }

    /**
     * Puppet's screen: whose body it is and how long is left at the top, and above the hotbar what each button does for
     * this body (PuppetBodies), how to let go, and that you speak from its mouth. Strain and the body's health are
     * rings ({@link #gauges}); near the top of Strain a warning pulses.
     */
    private static void puppet(GuiGraphics g,Minecraft mc,int w,int h,float in){
        int cx=w/2,alpha=(int)(255*in)<<24;
        if(alpha==0)return;
        Entity body=body();
        String name=body==null?"":body.getName().getString();
        // A creeper's swell is felt, not seen, from inside it: the view flashes white, faster and brighter to the end.
        if(body instanceof net.minecraft.world.entity.monster.Creeper creeper){
            float swell=creeper.getSwelling(mc.getTimer().getGameTimeDeltaPartialTick(false));
            if(swell>0){
                boolean flash=(int)(swell*10)%2==0;
                int a=(int)(in*255*Math.min(.55F,swell*(flash?.55F:.3F)));
                g.fill(net.minecraft.client.renderer.RenderType.guiOverlay(),0,0,w,h,a<<24|0xFFFFFF);
            }
        }
        // No clock here: the stamina bar shows the drain and how long it lasts (EnergyHudOverlay).
        String head="PUPPET"+(name.isEmpty()?"":" · "+name);
        String hands;
        if(body instanceof net.minecraft.world.entity.player.Player)hands="Their hands, their hotbar, their powers";
        else{
            var attack=com.jayptucker.heroesevolved.telepathy.PuppetBodies.attack(body);var use=com.jayptucker.heroesevolved.telepathy.PuppetBodies.use(body);
            hands=attack.label.isEmpty()?"":mc.options.keyAttack.getTranslatedKeyMessage().getString()+" · "+attack.label;
            if(!use.label.isEmpty())hands+=(hands.isEmpty()?"":"    ")+mc.options.keyUse.getTranslatedKeyMessage().getString()+" · "+use.label;
            if(body instanceof net.minecraft.world.entity.LivingEntity l&&com.jayptucker.heroesevolved.telepathy.PuppetBodies.steersInThreeD(l))
                hands+=(hands.isEmpty()?"":"    ")+"it goes where you look";
        }
        String rest="Esc · let go    ·    your voice speaks from its mouth";
        // One box above the stamina bar and the action bar's line (h - 68), leaving the top centre to Jade, which names
        // what the body looks at (compat/jade/JadeClient). After four seconds its last line fades and the box shrinks,
        // so it covers less of the body in third person.
        float held=mc.level==null?0:mc.level.getGameTime()-roleSince()+mc.getTimer().getGameTimeDeltaPartialTick(false);
        float tail=Math.clamp(1-(held-80)/20F,0,1);
        int headWidth=mc.font.width(head);
        int y=h-106+Math.round(11*(1-tail)),width=Math.max(headWidth,Math.max(mc.font.width(hands),tail>0?mc.font.width(rest):0))+16;
        g.fill(cx-width/2,y-4,cx+width/2,y+22+Math.round(11*tail),((int)(0x90*in)<<24)|0x180C28);
        g.drawString(mc.font,head,cx-headWidth/2,y,alpha|0xF4E2FF);
        g.drawCenteredString(mc.font,hands,cx,y+12,alpha|0xEDCBFF);
        int restAlpha=(int)(255*in*tail);
        if(restAlpha>4)g.drawCenteredString(mc.font,rest,cx,y+23,restAlpha<<24|0xB59CCB);
        // state.ticks() is how long the bar can pay for the hold (PossessionService.left); -1 when unlimited.
        if(state.ticks()>=0&&state.ticks()<60&&com.jayptucker.heroesevolved.gui.HudGauges.flash())
            g.drawCenteredString(mc.font,"Your stamina is running out",cx,y-16,alpha|0xFF9AB8);
    }

    /** A telepath's strongest Mind Thread (its Focus) and their Mental Strain, while either is up; Puppet shows the body's health instead. */
    public static void gauges(java.util.List<com.jayptucker.heroesevolved.gui.HudGauges.Gauge> gauges){
        if(Minecraft.getInstance().player==null||role()==1||role()==3||role()==4)return;
        if(role()==2){
            if(body() instanceof net.minecraft.world.entity.Mob mob&&mob.getMaxHealth()>0)
                gauges.add(com.jayptucker.heroesevolved.gui.HudGauges.Gauge.ring(Math.clamp(mob.getHealth()/mob.getMaxHealth(),0,1),0xFFF08AA0)
                        .middle(Integer.toString(Math.round(mob.getHealth()))).label("BODY"));
            // Puppet is paid in stamina (the bar shows it), not Strain.
            return;
        }
        if(state.focus()>0)gauges.add(com.jayptucker.heroesevolved.gui.HudGauges.Gauge.ring(Math.clamp(state.focus(),0,100)/100F,0xFFDCBDEF)
                .middle(Integer.toString(state.focus())).label("THREAD"));
        if(state.strain()>0){
            int strain=Math.clamp(state.strain(),0,100);
            int color=strain>=80?(com.jayptucker.heroesevolved.gui.HudGauges.flash()?0xFFFF7A9A:0xFFFFC0D0):strain>=50?0xFFF2A0D8:0xFFC9A0F0;
            gauges.add(com.jayptucker.heroesevolved.gui.HudGauges.Gauge.ring(strain/100F,color).middle(Integer.toString(strain)).label("STRAIN").notches(0.5F,0.8F));
        }
    }
    private static final class Choice extends Screen {
        final boolean illusion;
        Choice(boolean i){super(Component.literal(i?"Plant an Illusion":"Plant a Suggestion"));illusion=i;}
        protected void init(){String[] choices=illusion?new String[]{"Dream Double · a copy of you","Approaching Zombie","Approaching Creeper","False Chest","False Shelter"}:new String[]{"Look There","Come Here","Leave","Forget Me","Defend Me"};for(int i=0;i<choices.length;i++){final int choice=i;addRenderableWidget(Button.builder(Component.literal(choices[i]),b->{PacketDistributor.sendToServer(new MindInputPayload(illusion?5:3,choice,0,0,0,0,0,false,false));onClose();}).bounds(width/2-110,height/2-65+i*25,220,20).build());}}
        public void render(GuiGraphics g,int x,int y,float pt){renderBackground(g,x,y,pt);g.drawCenteredString(font,title,width/2,height/2-88,0xDCBDEF);super.render(g,x,y,pt);}
        public boolean isPauseScreen(){return false;}
    }
    @EventBusSubscriber(modid=HeroesEvolved.MOD_ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
    public static final class Hud {
        @SubscribeEvent public static void register(RegisterGuiLayersEvent e){e.registerAboveAll(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID,"mind"),TelepathyClient::render);}
    }
}
