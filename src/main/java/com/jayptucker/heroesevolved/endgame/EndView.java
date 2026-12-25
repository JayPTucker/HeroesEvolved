package com.jayptucker.heroesevolved.endgame;

import net.minecraft.world.phys.Vec3;
import java.util.List;

/** A small read-only snapshot; clients never infer combat geometry from particles or their current aim. */
public record EndView(int stage,int phase,int clock,int stageAge,int boss,int dragon,int altar,int broken,
                      int grounded,float charge,float floor,
                      Vec3 refuge,SpireView spires,List<Vec3> anchors,SealView seal,InheritanceView duel) {
    public static final EndView EMPTY=new EndView(0,1,0,0,-1,-1,-1,0,0,0,64,
            Vec3.ZERO,SpireView.EMPTY,List.of(),SealView.EMPTY,InheritanceView.EMPTY);
    /** Before the fight: the Dragon speaks to whoever was just spat out before it (Greeting). */
    public boolean greeting(){return stage==0&&dragon>=0;}
    /** The Dragon's body is the Living Seal's to pose: its greeting, its fight, its fall, and the change while the body lasts. */
    public boolean dragonFight(){return greeting()||stage==1||stage==2||stage==3&&dragon>=0;}
    public boolean inheritance(){return stage>=3&&stage<=5;}
    public boolean active(){return stage>=1&&stage<=5;}
    public Vec3 center(){return EndGeometry.center(floor);}
}
