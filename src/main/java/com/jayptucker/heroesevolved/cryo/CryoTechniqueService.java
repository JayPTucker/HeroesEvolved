package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.*;

/** Rime Loom (a road of ice that grows where they look, and carries stills along it) and Stillheart Cocoon. */
public final class CryoTechniqueService {
    private static final class Loom {
        final ServerPlayer owner; final ServerLevel level; final int length, baseSurface;
        final long expires; final Set<BlockPos> cells = new LinkedHashSet<>(); final List<Vec3> road = new ArrayList<>();
        Vec3 cursor, direction, desired; int steps, surface; long next, guideAt; boolean rise;
        Loom(ServerPlayer p) {
            owner=p;level=p.serverLevel();length=has(p,"cryokinesis_suspension_stitch")?24:16;
            cursor=p.position();direction=desired=flat(p);surface=baseSurface=(int)Math.round(cursor.y*2);
            rise=has(p,"cryokinesis_suspension_stitch")&&p.getLookAngle().y>.25;
            next=level.getGameTime();expires=next+240+length*3L;
        }
    }
    private static final class Cocoon {
        final ServerPlayer owner; final LivingEntity target; final ServerLevel level; final Vec3 position;
        final long until; final float capacity, health; final boolean borrowed; float stored;
        Cocoon(ServerPlayer p,LivingEntity t,int tier) {
            owner=p;target=t;level=p.serverLevel();position=t.position();health=t.getHealth();until=level.getGameTime()+(t instanceof ServerPlayer?60:120);
            capacity=12+Math.clamp(tier,1,5)*2;
            borrowed=com.jayptucker.heroesevolved.mimicry.MimicryService.borrower(p)&&CryoMoves.authorized(p);
        }
    }
    private static final Map<UUID,Loom> LOOMS=new HashMap<>();
    private static final Map<UUID,Cocoon> COCOONS=new HashMap<>();
    private CryoTechniqueService() {}
    private static boolean has(ServerPlayer p,String id){return SkillTreeService.has(p,id);}
    private static boolean valid(ServerPlayer p,ServerLevel level){return p.level()==level&&!p.isRemoved()&&CryoMoves.authorized(p)&&PowerRules.canAct(p);}
    private static boolean visible(ServerLevel level,Vec3 from,LivingEntity target){return level.clip(new ClipContext(from,target.getBoundingBox().getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,target)).getType()==HitResult.Type.MISS;}
    private static Vec3 flat(ServerPlayer p){var v=p.getLookAngle().multiply(1,0,1);return v.lengthSqr()<.001?Vec3.directionFromRotation(0,p.getYRot()):v.normalize();}
    private static void message(ServerPlayer p,String value){p.displayClientMessage(Component.literal(value),true);}
    /** Aimed again while it grows, it bends that way. */
    static boolean guide(ServerPlayer p) {
        Loom loom=LOOMS.get(p.getUUID());
        if(loom==null||loom.steps>=loom.length||!valid(loom.owner,loom.level))return false;
        long now=loom.level.getGameTime();
        if(now-loom.guideAt>=4) {
            loom.desired=flat(p);loom.rise=has(p,"cryokinesis_suspension_stitch")&&p.getLookAngle().y>.25;
            loom.guideAt=now;ArmPosePayload.show(p,ArmPose.CRYO_LOOM,12);
        }
        return true;
    }
    static boolean startLoom(ServerPlayer p) {
        if(!valid(p,p.serverLevel())||p.isPassenger())return false;
        if(LOOMS.containsKey(p.getUUID())||LOOMS.size()>=32)return false;
        Loom loom=new Loom(p);
        if(!lay(loom))return false;
        LOOMS.put(p.getUUID(),loom);ArmPosePayload.show(p,ArmPose.CRYO_LOOM,30);
        message(p,"Rime Loom is growing. Aim and press again to bend the remaining weave.");return true;
    }
    private static boolean cell(Loom loom,BlockPos pos,int surface) {
        boolean temporary=TemporaryBlocks.isTemporary(loom.level,pos);
        if(!CryoBridge.lay(loom.owner,pos,surface,240))return false;
        if(!temporary&&TemporaryBlocks.isTemporary(loom.level,pos))loom.cells.add(pos.immutable());
        return true;
    }
    private static boolean lay(Loom loom) {
        int before=loom.cells.size();
        Vec3 prior=loom.cursor;
        double heading=Math.atan2(loom.direction.z,loom.direction.x),wanted=Math.atan2(loom.desired.z,loom.desired.x);
        double turn=Math.atan2(Math.sin(wanted-heading),Math.cos(wanted-heading));
        heading+=Math.clamp(turn,-Math.PI/6,Math.PI/6);loom.direction=new Vec3(Math.cos(heading),0,Math.sin(heading));
        Vec3 next=prior.add(loom.direction);
        BlockPos start=BlockPos.containing(prior).atY(0);
        if(BlockPos.containing(next).atY(0).equals(start))next=next.add(loom.direction.scale(.45));
        int surface=loom.surface;
        if(loom.rise&&loom.steps>0&&loom.steps%2==0&&surface<loom.baseSurface+12)surface++;
        for(BlockPos flat:CryoBridge.route(prior,next)) {
            if(flat.equals(start))continue;
            BlockPos center=CryoBridge.atHeight(flat,surface);
            var headroom=new AABB(center.getX()+.12,surface*.5+.01,center.getZ()+.12,
                    center.getX()+.88,surface*.5+1.82,center.getZ()+.88);
            if(!loom.level.noCollision(loom.owner,headroom)||!cell(loom,center,surface))return false;
        }
        loom.surface=surface;loom.cursor=new Vec3(next.x,surface*.5,next.z);loom.road.add(loom.cursor);
        if(loom.cells.size()>before) {
            Vec3 tip=loom.cursor.add(0,.12,0);
            float width=.7F;
            if(loom.steps==0)CryoCastEffects.burst(loom.owner,tip,width);
            else if(loom.steps%2==0||loom.steps+1==loom.length)CryoCastEffects.spray(loom.owner,tip,width);
        }
        loom.steps++;loom.next=loom.level.getGameTime()+3;
        return true;
    }
    static boolean startCocoon(ServerPlayer p,int tier,boolean self) {
        if(!valid(p,p.serverLevel())||p.isPassenger())return false;
        LivingEntity target=self?p:Targeting.livingEntityInSight(p,6,t->ExpansionSkills.friendly(p,t));
        if(target==null)target=p;
        if(COCOONS.containsKey(target.getUUID())||COCOONS.values().stream().anyMatch(s->s.owner==p)||COCOONS.size()>=16)return false;
        Cocoon cocoon=new Cocoon(p,target,tier);COCOONS.put(target.getUUID(),cocoon);
        if(target instanceof Mob mob){mob.getNavigation().stop();mob.setTarget(null);}
        target.clearFire();
        if(has(p,CryoNodes.SPRING))for(var effect:List.copyOf(target.getActiveEffects()))
            if(effect.getEffect().value().getCategory()==net.minecraft.world.effect.MobEffectCategory.HARMFUL)target.removeEffect(effect.getEffect());
        ArmPosePayload.show(p,ArmPose.CRYO_SHELTER,20);shell(cocoon);
        Vec3 frostTarget=target==p?CryoCastEffects.localFrost(p,.95,.83):target.getBoundingBox().getCenter();
        CryoCastEffects.burst(p,frostTarget,.86F);
        message(p,"Stillheart catches impacts in its shell. Press again to open it and release the stored cold.");return true;
    }
    private static boolean ownerOfCocoonValid(Cocoon c) {
        // A valid Echo was proven before preservation locked actions. Its release still requires the
        // same remembered power; borrowed-session revocation explicitly forgets the technique.
        boolean borrowed=c.borrowed
                &&com.jayptucker.heroesevolved.ability.registry.ModAbilities.CRYOKINESIS_ID.equals(
                        com.jayptucker.heroesevolved.mimicry.MimicryService.channel(c.owner));
        return c.owner.level()==c.level&&c.target.level()==c.level&&c.owner.isAlive()&&!c.owner.isRemoved()
                &&c.target.isAlive()&&!c.target.isRemoved()&&(CryoMoves.authorized(c.owner)||borrowed)
                &&PowerRules.canActWithoutPreservation(c.owner);
    }
    public static boolean canReleaseCocoon(ServerPlayer p) {
        Cocoon enclosing=COCOONS.get(p.getUUID());
        if(enclosing!=null&&enclosing.owner!=p)return false;
        return COCOONS.values().stream().anyMatch(c->c.owner==p&&ownerOfCocoonValid(c));
    }
    public static boolean releaseCocoon(ServerPlayer p) {
        if(!canReleaseCocoon(p))return false;
        Cocoon cocoon=COCOONS.values().stream().filter(c->c.owner==p&&ownerOfCocoonValid(c)).findFirst().orElse(null);
        if(cocoon==null)return false;open(cocoon,true);return true;
    }
    private static void shell(Cocoon c){AbilityEffects.send(c.level,Kind.CRYO_COCOON,c.position,c.position.add(0,c.target.getBbHeight(),0),c.stored/c.capacity);}
    private static void open(Cocoon c,boolean recover) {
        COCOONS.remove(c.target.getUUID());
        AbilityEffects.send(c.level,Kind.CRYO_COCOON,c.position,c.position.add(0,c.target.getBbHeight(),0),-1);
        if(!recover||!ownerOfCocoonValid(c))return;
        // Second Spring: it kept how they were, and three hearts besides.
        if(has(c.owner,CryoNodes.SPRING)){if(c.target.getHealth()<c.health)c.target.setHealth(c.health);c.target.heal(6);}
        else c.target.heal(2+Math.min(4,c.stored*.2F));
        int frost=20+(int)Math.min(60,c.stored*3);
        for(LivingEntity enemy:ExpansionSkills.enemies(c.owner,c.position,4))
            if(enemy!=c.target&&!ExpansionSkills.friendly(c.owner,enemy)&&visible(c.level,c.target.getEyePosition(),enemy))
                CryoService.chill(enemy,frost,c.owner);
        AbilityEffects.send(c.level,Kind.CRYO_FRACTURE,c.position,c.position.add(0,1,0),2+c.stored/c.capacity*2);
        ArmPosePayload.show(c.owner,ArmPose.CRYO_SHELTER,12);
    }
    /** Returns true when a protective cocoon handled the incoming damage. */
    public static boolean damage(LivingIncomingDamageEvent event) {
        if(event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))return false;
        Cocoon c=COCOONS.get(event.getEntity().getUUID());
        if(c!=null&&ownerOfCocoonValid(c)) {
            float caught=Math.min(Math.max(0,event.getAmount())*.8F,c.capacity-c.stored);
            c.stored+=caught;event.setAmount(event.getAmount()-caught);shell(c);
            if(c.stored>=c.capacity)open(c,true);return true;
        }
        return false;
    }
    public static void tick(MinecraftServer server) {
        for(Loom loom:List.copyOf(LOOMS.values())) {
            long now=loom.level.getGameTime();
            if(!valid(loom.owner,loom.level)||now>=loom.expires){remove(loom);continue;}
            if(loom.steps<loom.length&&now>=loom.next&&!lay(loom))loom.steps=loom.length;
            carry(loom);
        }
        for(Cocoon c:List.copyOf(COCOONS.values())) {
            if(!ownerOfCocoonValid(c)){open(c,false);continue;}
            if(c.level.getGameTime()>=c.until){open(c,true);continue;}
            if(c.target instanceof ServerPlayer p&&p.position().distanceToSqr(c.position)>.001)p.connection.teleport(c.position.x,c.position.y,c.position.z,p.getYRot(),p.getXRot());
            c.target.setPos(c.position);c.target.setDeltaMovement(Vec3.ZERO);
            if(c.target instanceof Mob mob){mob.getNavigation().stop();mob.setTarget(null);}
            if(c.level.getGameTime()%5==0)shell(c);
        }
    }
    /** A still that has been put on it slides along to the far end, corners and all. */
    private static void carry(Loom loom) {
        if(loom.road.size()<2)return;
        for(Still s:Stills.of(loom.owner)) {
            if(s.kind==Still.Kind.SPEED||s.kind==Still.Kind.FALL||s.wall!=null)continue;
            int near=-1;double best=1.3;
            for(int i=0;i<loom.road.size();i++){double d=loom.road.get(i).distanceTo(s.at());if(d<best){best=d;near=i;}}
            if(near<0||near>=loom.road.size()-1)continue;
            Vec3 way=loom.road.get(near+1).subtract(s.at());
            if(way.length()<.05)continue;
            Stills.put(s,s.at().add(way.normalize().scale(Math.min(.5,way.length()))));
            s.slide=Vec3.ZERO;Stills.turn(s,CryoMoves.flat(way,0));
        }
    }
    private static void remove(Loom loom){LOOMS.remove(loom.owner.getUUID());for(BlockPos pos:loom.cells)TemporaryBlocks.restore(loom.level,pos,loom.owner);}
    public static boolean preserved(Entity entity){if(COCOONS.isEmpty())return false;Cocoon c=COCOONS.get(entity.getUUID());return c!=null&&c.target==entity&&entity.isAlive()&&entity.level()==c.level;}
    public static int activeFields(){return LOOMS.size()+COCOONS.size();}
    public static boolean isWeaving(ServerPlayer p){Loom l=LOOMS.get(p.getUUID());return l!=null&&l.steps<l.length;}
    public static List<BlockPos> loomBlocks(ServerPlayer p){Loom l=LOOMS.get(p.getUUID());return l==null?List.of():List.copyOf(l.cells);}
    public static float cocoonPressure(LivingEntity target){Cocoon c=COCOONS.get(target.getUUID());return c==null?0:c.stored;}
    public static void forget(ServerPlayer p) {
        Loom loom=LOOMS.get(p.getUUID());if(loom!=null)remove(loom);
        for(Cocoon c:List.copyOf(COCOONS.values()))if(c.owner==p||c.target==p)open(c,false);
    }
    public static void clear(){for(Loom l:List.copyOf(LOOMS.values()))remove(l);for(Cocoon c:List.copyOf(COCOONS.values()))open(c,false);}
}
