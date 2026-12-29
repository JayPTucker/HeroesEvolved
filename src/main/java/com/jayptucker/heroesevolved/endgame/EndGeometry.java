package com.jayptucker.heroesevolved.endgame;

import net.minecraft.world.phys.Vec3;
import java.util.List;

/** The End encounter's island and its story beats, shared with their art and tests (the Dragon's numbers: SealGeometry; Sylar's: InheritanceGeometry). */
public final class EndGeometry {
    public static final int MIN_LEVEL=16, RUPTURE_TICK=72, CHECKPOINT=4;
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
     * lines come at {@link #REVEAL_AT}, what he watched of each of them at {@link #ARRIVAL_AT}, and what
     * comes after the reveal (their suits, his last words, and then the Inheritance: {@link Reveal}) from
     * {@link #CHANGE_TICKS}. A party that wiped against him comes back to {@link #RETURN_TICKS} of him waiting instead.
     * <p>
     * Each line's beat leaves the line before it its whole time in the dialogue box (typing plus
     * {@code Speech.LINGER}, from the English text): lines said sooner pile up and play late, his reveal into his fight
     * and his last words after the hole has swallowed him. {@code EndBattleGameTests.hisLinesHaveTimeToBeRead} checks
     * it, so a longer line moves its beats here.
     */
    public static final int SHELL_TICKS=140, RINGS_FROM=30, RINGS_TO=104, ARRIVAL_AT=570, CHANGE_TICKS=938, RETURN_LINE=20, RETURN_TICKS=142;
    /** The shell's size round the coiled Dragon (it shrinks to his, Sylar's own hitbox, through the change). */
    public static final float SHELL_WIDTH=9.5F, SHELL_HEIGHT=8.6F;
    /** The swap: the Dragon's body goes and Sylar stands in the shell. */
    public static final int SYLAR_AT=Math.round(com.jayptucker.heroesevolved.shapeshift.ShapeshiftGeometry.SWAP*SHELL_TICKS);
    public static final int[] REVEAL_AT={120,193,327,440,692,824};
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
    /**
     * The end of the reveal when anyone wears a charge (endgame/FreeEnergy), in ticks from where the fight would have
     * begun: he hears it and says so, a ring going out from him at {@link #FREE_SWEEP} blocks a tick; his hand goes out at
     * {@link #FREE_REACH}; the bolts stand from {@link #FREE_BOLT} until every suit is empty at {@link #FREE_DRY}; it bursts
     * out of him at {@link #FREE_BURST}; he tells them what they are at {@link #FREE_LINE}; and his last
     * words ({@link Reveal.Words}), and after them the fight, begin at {@link #FREE_TICKS}. His lines have their time in the box as the reveal's do (the same test).
     */
    public static final int FREE_REACH=46, FREE_BOLT=62, FREE_DRY=112, FREE_BURST=124, FREE_LINE=130, FREE_TICKS=226;
    public static final float FREE_SWEEP=3.2F;
    /** How much of what the suits held has gone into him {@code age} ticks into it, 0 to 1. */
    public static float freeTaken(float age){return Math.clamp((age-FREE_BOLT)/(FREE_DRY-FREE_BOLT),0,1);}
    /** The reveal line said {@code age} ticks into the change, or -1. */
    public static int reveal(int age){for(int i=0;i<REVEAL_AT.length;i++)if(REVEAL_AT[i]==age)return i;return -1;}
    /**
     * His death after his last words (docs/the-living-seal.md, "His death"), and none of it is his doing (the user, December 25,
     * 2026: "when sylar blasts them back, it's out of his control. More cracks come from his body"): still in Peter's grip if he came,
     * it gets away from him at {@link #WAVE}; he isn't healing, and says so at {@link #PANICS}; he has one more thing to tell Peter at
     * {@link #HAUNTS}; it takes him up into the sky ({@link GripGeometry}), and more of it goes with every one of {@link #WAVES};
     * from {@link #IMPLODES} all of it turns round, he goes into the middle of himself, and by {@link #HOLE_OPEN} that is the black hole,
     * which has him at once ({@link #SWALLOWED}). The win is paid at {@link #PAID}, and everyone in the End is pulled in after him.
     */
    public static final int STRIKE_LAND=12, WAVE=56, PANICS=100, HAUNTS=184, IMPLODES=324, HOLE_OPEN=340, SWALLOWED=342, PAID=406, END_TICKS=250;
    /** Every wave that goes out of him; and every time he splits further, the light standing wider in him after each. */
    public static final int[] WAVES={WAVE,258,282,304}, SPLITS={22,WAVE,96,146,236,258,282,304};
    /** How many of {@link #SPLITS} there have been {@code a} ticks on the victory's clock; and how long since the last of them (or below 0 before any). */
    public static int splits(float a){int n=0;for(int at:SPLITS)if(a>=at)n++;return n;}
    public static float sinceSplit(float a){int n=splits(a);return n==0?-1:a-SPLITS[n-1];}
    /**
     * His last words, before the dying strike (docs/the-living-seal.md, "His death and the black hole"): the victory's
     * clock starts this many ticks below zero, he kneels with light leaking through him, and his four lines come at these
     * ticks of it, each when the one before has had its time in the box (see {@link #CHANGE_TICKS}); the strike comes at
     * zero, and by {@link #PANICS} the box is free again.
     */
    public static final int WORDS_TICKS=480;
    public static final int[] WORD_AT={10,127,274,397};
    /** The line said {@code since} ticks into his last words, or -1. */
    public static int word(int since){for(int i=0;i<WORD_AT.length;i++)if(WORD_AT[i]==since)return i;return -1;}
    public static final double ARENA_RADIUS=120,FLIGHT_HEIGHT=96,FALLOFF_FULL=96,FALLOFF_NONE=160;
    /** Sylar's Inheritance (the Living Seal's own numbers are in SealGeometry). */
    public static final float SYLAR_HEALTH=1000,HIT_CAP=.06F,SECOND_CAP=.04F;
    /** Down to this much of his health, he doesn't fall: his end begins there (LastCut). */
    public static final float LAST_STRENGTH=.01F;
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
    public static final List<Vec3> ALTAR_OFFSETS=List.of(new Vec3(30,0,0),new Vec3(0,0,30),new Vec3(-30,0,0),new Vec3(0,0,-30));
    public static Vec3 center(double floor){return new Vec3(.5,floor,.5);}
    /** The top of the ground at a column. (A client is only ever sent {@code MOTION_BLOCKING}: the one without leaves reads as empty there.) */
    public static double waveHeight(net.minecraft.world.level.Level level,double x,double z,double fallback){
        var at=new net.minecraft.core.BlockPos((int)Math.floor(x),64,(int)Math.floor(z));if(!level.hasChunkAt(at))return fallback;
        int height=level.getHeight(level.isClientSide?net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING:net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,at.getX(),at.getZ());
        // Under a linked pillar's flat top (SpireGeometry) it is the island's own ground, a long way below.
        if(height>74&&height<=106)height=beneath(level,at.getX(),height,at.getZ());
        return height<40||height>100?fallback:height+.1;
    }
    /** The ground under a floor that hangs in the air at {@code top}, or {@code top} itself where it is solid stone all the way (a tower). */
    private static int beneath(net.minecraft.world.level.Level level,int x,int top,int z){
        var at=new net.minecraft.core.BlockPos.MutableBlockPos(x,top-1,z);
        while(at.getY()>top-14&&!level.getBlockState(at).getCollisionShape(level,at).isEmpty())at.move(0,-1,0);
        if(at.getY()<=top-14)return top;
        while(at.getY()>40&&level.getBlockState(at).getCollisionShape(level,at).isEmpty())at.move(0,-1,0);
        return at.getY()+1;
    }
    public static double segmentDistance(Vec3 a,Vec3 b,Vec3 p){
        Vec3 d=b.subtract(a);double t=Math.clamp(p.subtract(a).dot(d)/Math.max(1e-8,d.lengthSqr()),0,1);
        return p.distanceTo(a.add(d.scale(t)));
    }
    private EndGeometry(){}
}
