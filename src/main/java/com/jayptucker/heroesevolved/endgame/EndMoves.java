package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossRematch;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * How a blow of either of the End's bosses lands on a player, and what the island itself does for them. The Dragon's moves are
 * {@link SealFight}'s and Sylar's are {@link InheritanceMoves}'.
 */
public final class EndMoves {
    public static boolean seen(ServerLevel level,Vec3 from,Vec3 to){return level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,CollisionContext.empty())).getType()==HitResult.Type.MISS;}
    /**
     * One of the boss's own blows: it grows with the target's hearts, a heavy one also takes
     * {@link SealGeometry#HEAVY_SHARE} of them, and {@link SealGeometry#PIERCE} of it goes past armour as the Seal's
     * fracture or, from Sylar, what he took from others (combat/BossGear; until December 18, 2026 Sylar's blows here met
     * armour in full).
     */
    public static boolean hit(EndBattle.Encounter e,ServerPlayer p,float damage,boolean heavy){
        LivingEntity boss=e.boss();
        float total=damage*BossGear.hearts(p)+(heavy?p.getMaxHealth()*SealGeometry.HEAVY_SHARE:0);
        var pierce=e.stage==EndBattle.DRAGON&&e.seal!=null?e.seal.fracture():boss instanceof SylarEntity s?s.gift():null;
        return land(e,p,total,damage,boss.damageSources().mobAttack(boss),pierce);
    }
    private static boolean land(EndBattle.Encounter e,ServerPlayer p,float damage,float worth,DamageSource source,DamageSource pierce){
        if(e.stage!=EndBattle.DRAGON&&e.stage!=EndBattle.SYLAR||!e.fighters().contains(p)||EndBattle.sheltered(p))return false;
        // Inheritance Sylar comes back harder for a party that has beaten the End before (the Seal scales its own, SealFight.blows).
        if(e.stage==EndBattle.SYLAR)damage*=BossRematch.blows(e.rematch());
        float through=pierce==null?0:damage*SealGeometry.PIERCE;
        // Whatever they wear that runs on stored power pays as well, even where it swallowed the blow (SuitDrain).
        boolean paid=e.suits.blow(p,source,damage-through,pierce,through,worth);
        if(paid)EndChannel.cancel(p);
        return paid;
    }
    /** The altars' lift: whoever crouches beside one is carried up off the ground; and the linked pillars' own, up on to their tops. */
    public static void lift(EndBattle.Encounter e){
        if(e.stage==EndBattle.DRAGON&&e.seal!=null)for(ServerPlayer p:e.fighters())e.seal.spires.lift(p);
        for(int i=0;i<e.data.anchors.size();i++){
            Vec3 at=e.data.anchors.get(i).add(6,-2,0);
            for(ServerPlayer p:e.fighters())if(p.isShiftKeyDown()&&p.position().multiply(1,0,1).distanceToSqr(at.multiply(1,0,1))<9&&p.getY()<e.data.floor+60){Vec3 velocity=p.getDeltaMovement().multiply(.8,1,.8);p.setDeltaMovement(velocity.x,Math.min(1.2,velocity.y+.18),velocity.z);p.fallDistance=0;p.hurtMarked=true;}
        }
    }
    private EndMoves(){}
}
