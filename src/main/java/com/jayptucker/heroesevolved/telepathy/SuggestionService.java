package com.jayptucker.heroesevolved.telepathy;
import com.jayptucker.heroesevolved.network.*;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
public final class SuggestionService {
    private record Pending(Mob mob,long until){}
    private record Order(ServerPlayer owner,Mob mob,int command,Vec3 point,long until){}
    private static final Map<UUID,Pending> PENDING=new HashMap<>();
    private static final Map<UUID,Order> ORDERS=new HashMap<>();
    public static boolean open(ServerPlayer p){
        LivingEntity t=TelepathyService.mindInSight(p,24);if(!(t instanceof Mob m))return false;
        PENDING.put(p.getUUID(),new Pending(m,p.serverLevel().getGameTime()+200));
        PacketDistributor.sendToPlayer(p,new MindStatePayload(5,m.getId(),0,0,0,0,0,0));return true;
    }
    public static void choose(ServerPlayer p,int command){
        Pending pending=PENDING.remove(p.getUUID());long now=p.serverLevel().getGameTime();
        if(pending==null||pending.until<now||command<0||command>4||!PowerRules.canAct(p))return;
        Mob m=pending.mob;if(!m.isAlive()||m.level()!=p.level()||m.distanceToSqr(p)>48*48||!p.hasLineOfSight(m))return;
        if(command==4&&Reads.depth(p,m)<Reads.DEEP){p.displayClientMessage(Component.translatable("telepathy.heroesevolved.not_deep"),true);return;}
        order(p,m,command);
    }
    /** The menu's commands, by the number it sends. */
    public static final int LOOK=0,COME=1,LEAVE=2,FORGET=3,DEFEND=4;
    /** Whether the menu is open for {@code p}, waiting for a choice. */
    public static boolean choosing(ServerPlayer p){return PENDING.containsKey(p.getUUID());}
    private static void order(ServerPlayer p,Mob m,int command){
        long now=p.serverLevel().getGameTime();
        Vec3 point=command==LOOK?p.pick(20,0,false).getLocation():command==LEAVE?m.position().add(m.position().subtract(p.position()).normalize().scale(12)):p.position();
        ORDERS.put(m.getUUID(),new Order(p,m,command,point,now+TelepathySkills.suggestionTicks(p,m,200)));m.setTarget(null);m.getNavigation().stop();
        // It goes in like any other thought, and which one says what they were told.
        ThoughtKind said=switch(command){case COME->ThoughtKind.WAIT_FOR_ME;case LEAVE->ThoughtKind.RUN;case DEFEND->ThoughtKind.GET_THEM;case FORGET->ThoughtKind.NOTHING;default->ThoughtKind.WAIT_HERE;};
        TelepathyMoves.show(p,com.jayptucker.heroesevolved.styles.Piece.MIND_GIVE,TelepathyGeometry.hand(p,1,.55),Minds.head(m),1+said.ordinal(),m);
    }
    // Clearing a target must remain possible: cancelling a null target preserves the old attacker.
    public static boolean forbidden(Mob m,LivingEntity target){if(target==null)return false;Order o=ORDERS.get(m.getUUID());return o!=null&&(o.command!=4||target==o.owner||target instanceof net.minecraft.world.entity.player.Player);}
    public static void tick(MinecraftServer server){
        long now=server.overworld().getGameTime();PENDING.entrySet().removeIf(e->e.getValue().until<now);
        for(Order o:List.copyOf(ORDERS.values())){
            if(!o.mob.isAlive()||!o.owner.isAlive()||o.owner.hasDisconnected()||o.mob.level()!=o.owner.level()||now>=o.until||!PowerRules.canAct(o.owner)){ORDERS.remove(o.mob.getUUID());o.mob.getNavigation().stop();continue;}
            if(now%5!=0)continue;
            if(o.command==4){LivingEntity threat=o.mob.level().getEntitiesOfClass(Mob.class,o.owner.getBoundingBox().inflate(16),m->m!=o.mob&&m.getTarget()==o.owner).stream().findFirst().orElse(null);o.mob.setTarget(threat);}
            else {o.mob.setTarget(null);if(o.command!=3){Vec3 pt=o.command==1?o.owner.position():o.point;o.mob.getNavigation().moveTo(pt.x,pt.y,pt.z,1.1);o.mob.getLookControl().setLookAt(pt.x,pt.y+1,pt.z);}}
        }
    }
    public static void forget(ServerPlayer p){PENDING.remove(p.getUUID());ORDERS.values().removeIf(o->{if(o.owner==p){o.mob.getNavigation().stop();return true;}return false;});}
    private SuggestionService(){}
}
