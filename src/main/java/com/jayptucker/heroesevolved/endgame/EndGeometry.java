package com.jayptucker.heroesevolved.endgame;

import net.minecraft.world.phys.Vec3;
import java.util.List;

/** The End encounter's island and Sylar's Inheritance, shared with their art and tests (the Dragon's numbers: SealGeometry). */
public final class EndGeometry {
    public static final int MIN_LEVEL=16, DEATH_TICKS=160, RUPTURE_TICK=72, CHECKPOINT=4;
    public static final double RELEASE_WAVE_SPEED=3.8;
    public static double releaseRadius(double age){return Math.max(0,age-RUPTURE_TICK)*RELEASE_WAVE_SPEED;}
    /**
     * The fall (docs/the-living-seal.md, "The fall and the change"): at zero health the Dragon crashes onto the island and
     * lies still. The victory chord starts as it lands and breaks off at {@link #CHORD_BREAK}; the italic line comes at
     * {@link #LAUGH_AT} and the body shakes with the laugh until the change begins at {@link #FALL_TICKS}.
     */
    public static final int FALL_TICKS=170, CHORD_BREAK=38, LAUGH_AT=58, LAUGH_LINE_TICKS=FALL_TICKS-LAUGH_AT+30;
    /** Each laugh after {@link #LAUGH_AT}: a chuckle, then it builds, rolls on and trails off. The sound and the heaving chest share them. */
    public static final int[] LAUGH={0,12,20,27,33,48,53,58,63,68,73,78,96,104};
    /** Whether a laugh starts {@code since} ticks after {@link #LAUGH_AT}. */
    public static boolean laughs(int since){return laughIndex(since)>=0;}
    public static int laughIndex(int since){for(int i=0;i<LAUGH.length;i++)if(LAUGH[i]==since)return i;return -1;}
    /** How hard the chest heaves {@code since} ticks after {@link #LAUGH_AT}, 0 to 1: a quick lift on each laugh, falling away. */
    public static float laugh(float since){
        float v=0;for(int t:LAUGH){float x=since-t;if(x<0)continue;v=Math.max(v,x<2?x/2:(float)Math.exp(-(x-2)/4));}return Math.min(1,v);
    }
    /**
     * The change: Shapeshifting's change (client/effects/setpiece/ShapeArt), scaled up to the Dragon. Its plates close
     * over the coiled body from the feet up ({@link #shell}, the same fractions as a Shapeshifter's change:
     * shapeshift/ShapeshiftGeometry), the shell shrinks to a man's size with the Dragon folding inside it, and at
     * {@link #SYLAR_AT} (the change's swap) the Dragon's body is gone and Sylar stands inside; then the plates shed from
     * the feet up. The Seal's three rings close on him between {@link #RINGS_FROM} and {@link #RINGS_TO}; his reveal
     * lines come at {@link #REVEAL_AT}, what he watched of each of them at {@link #ARRIVAL_AT}, and the Inheritance
     * begins at {@link #CHANGE_TICKS}. A party that wiped against
     * him comes back to {@link #RETURN_TICKS} of him waiting instead.
     * <p>
     * Each line's beat leaves the line before it its whole time in the dialogue box (typing plus
     * {@code Speech.LINGER}, from the English text): lines said sooner pile up and play late, his reveal into his fight
     * and his last words after the hole has swallowed him. {@code EndBattleGameTests.hisLinesHaveTimeToBeRead} checks
     * it, so a longer line moves its beats here.
     */
    public static final int SHELL_TICKS=140, RINGS_FROM=30, RINGS_TO=104, ARRIVAL_AT=574, CHANGE_TICKS=648, RETURN_LINE=20, RETURN_TICKS=90;
    /** The shell's size round the coiled Dragon (it shrinks to his, Sylar's own hitbox, through the change). */
    public static final float SHELL_WIDTH=12, SHELL_HEIGHT=7;
    /** The swap: the Dragon's body goes and Sylar stands in the shell. */
    public static final int SYLAR_AT=Math.round(com.jayptucker.heroesevolved.shapeshift.ShapeshiftGeometry.SWAP*SHELL_TICKS);
    public static final int[] REVEAL_AT={120,194,334,479};
    /** The change's shell from 0 to 1 over {@link #SHELL_TICKS} (ShapeshiftGeometry's COVERED, SWAP and SHED are fractions of it). */
    public static float shell(float age){return Math.clamp(age/SHELL_TICKS,0,1);}
    /** How far the Dragon has coiled (wings in, neck and tail wrapped round it) {@code age} ticks into the change, 0 to 1. */
    public static float fold(float age){float k=Math.clamp(age/(com.jayptucker.heroesevolved.shapeshift.ShapeshiftGeometry.COVERED*SHELL_TICKS),0,1);return k*k*(3-2*k);}
    /** The Dragon's size inside the closing shell: a little smaller as it coils, then pulling in to nothing by the swap. */
    public static float foldScale(float age){
        float u=shell(age),covered=com.jayptucker.heroesevolved.shapeshift.ShapeshiftGeometry.COVERED,swap=com.jayptucker.heroesevolved.shapeshift.ShapeshiftGeometry.SWAP;
        float k=Math.clamp((u-covered)/(swap-covered),0,1);return Math.max(0,1-.25F*fold(age)-.75F*k*k*(3-2*k));
    }
    /** How far the Seal's rings have closed on him, 0 round the Dragon's chest to 1 round his. */
    public static float ringsClosed(float age){float k=Math.clamp((age-RINGS_FROM)/(float)(RINGS_TO-RINGS_FROM),0,1);return k*k*(3-2*k);}
    /** The reveal line said {@code age} ticks into the change, or -1. */
    public static int reveal(int age){for(int i=0;i<REVEAL_AT.length;i++)if(REVEAL_AT[i]==age)return i;return -1;}
    /**
     * His death after his last words (docs/the-living-seal.md, "His death"): the dying strike at 0, the line as he opens
     * the hole at {@link #HOLE_LINE}, the hole tearing open over him at {@link #HOLE_OPEN}, and the hole taking him at
     * {@link #SWALLOWED}; the win is paid as he goes ({@link #PAID}), and everyone in the End is pulled in after him.
     */
    public static final int STRIKE_LAND=12, HOLE_LINE=26, HOLE_OPEN=58, SWALLOWED=120, PAID=124, END_TICKS=150;
    /**
     * His last words, before the dying strike (docs/the-living-seal.md, "His death and the black hole"): the victory's
     * clock starts this many ticks below zero, he kneels with light leaking through him, and his four lines come at these
     * ticks of it, each when the one before has had its time in the box (see {@link #CHANGE_TICKS}); the strike comes at
     * zero, and {@link #HOLE_LINE} after it the box is free for his last line.
     */
    public static final int WORDS_TICKS=480;
    public static final int[] WORD_AT={10,127,274,397};
    /** The line said {@code since} ticks into his last words, or -1. */
    public static int word(int since){for(int i=0;i<WORD_AT.length;i++)if(WORD_AT[i]==since)return i;return -1;}
    public static final double ARENA_RADIUS=120,FLIGHT_HEIGHT=96,FALLOFF_FULL=96,FALLOFF_NONE=160;
    /** Sylar's Inheritance (the Living Seal's own numbers are in SealGeometry). */
    public static final float SYLAR_HEALTH=800,HIT_CAP=.06F,SECOND_CAP=.04F;
    public static final float LANE_RADIUS=2.4F,TETHER_RADIUS=1.4F,IMPACT_RADIUS=5,BOLT_RADIUS=3.2F,
            SYLAR_CHARGE_RADIUS=2.1F,NOVA_RADIUS=240,SAFE_HALF_ANGLE=.4F,WAVE_HEIGHT=.8F;
    public static final int GROUND_TICKS=240,STAGGER_TICKS=60,TRANSITION_TICKS=40;
    /** The Dragon's forward direction for a yaw, as vanilla flies it. */
    public static Vec3 forward(float yaw){double r=Math.toRadians(yaw);return new Vec3(Math.sin(r),0,-Math.cos(r));}
    public static float yaw(Vec3 direction){return (float)Math.toDegrees(Math.atan2(direction.x,-direction.z));}
    /** Inside a flat sector on the ground: within {@code radius} of {@code center} and {@code half} radians of {@code direction}. */
    public static boolean inSector(Vec3 center,Vec3 direction,double radius,double half,Vec3 point){
        Vec3 d=point.subtract(center).multiply(1,0,1);if(d.lengthSqr()>radius*radius)return false;if(d.lengthSqr()<1)return true;
        Vec3 f=direction.multiply(1,0,1).normalize();return Math.acos(Math.clamp(d.normalize().dot(f),-1,1))<=half;
    }
    /** Horizontal distance from a point to a ground strip's centre line. */
    public static double stripDistance(Vec3 a,Vec3 b,Vec3 p){return segmentDistance(a.multiply(1,0,1),b.multiply(1,0,1),p.multiply(1,0,1));}
    public static final int CHARGE_TICKS=24,ECHO_GAP=10;
    public static final double CHARGE_REACH=72,SAFE_ORBIT_RADIUS=3.5,SAFE_ORBIT_OFFSET=7;
    public static final double WAVE_SPEED=1.35;
    public static final List<Vec3> ALTAR_OFFSETS=List.of(new Vec3(30,0,0),new Vec3(0,0,30),new Vec3(-30,0,0),new Vec3(0,0,-30));
    public static Vec3 center(double floor){return new Vec3(.5,floor,.5);}
    public static double waveHeight(net.minecraft.world.level.Level level,double x,double z,double fallback){
        var at=new net.minecraft.core.BlockPos((int)Math.floor(x),64,(int)Math.floor(z));if(!level.hasChunkAt(at))return fallback;
        int height=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,at.getX(),at.getZ());
        return height<40||height>100?fallback:height+.1;
    }
    public static double segmentDistance(Vec3 a,Vec3 b,Vec3 p){
        Vec3 d=b.subtract(a);double t=Math.clamp(p.subtract(a).dot(d)/Math.max(1e-8,d.lengthSqr()),0,1);
        return p.distanceTo(a.add(d.scale(t)));
    }
    public static double angleDistance(double a,double b){return Math.abs(Math.atan2(Math.sin(a-b),Math.cos(a-b)));}
    public static boolean safeSector(Vec3 center,Vec3 point,float angle){
        Vec3 delta=point.subtract(center);return angleDistance(Math.atan2(delta.z,delta.x),angle)<SAFE_HALF_ANGLE;
    }
    /** Sylar's moves in his Inheritance (the Dragon's are SealGeometry.Move). */
    public enum Move {
        NEEDLE(28,40),STONE(36,50),REVERSAL(30,40),READ(40,45),PATTERN(36,48),WORLDLINE_STEP(36,70),EVENTIDE(40,60),ENDINGS(70,100);
        public final int windup,rest;
        Move(int windup,int rest){this.windup=windup;this.rest=rest;}
        public static Move byId(int id){return id<0||id>=values().length?null:values()[id];}
    }
    private EndGeometry(){}
}
