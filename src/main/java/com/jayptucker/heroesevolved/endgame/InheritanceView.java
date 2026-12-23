package com.jayptucker.heroesevolved.endgame;

import net.minecraft.world.phys.Vec3;

/**
 * What a client needs of Sylar's Inheritance beyond his body: his state, his guard and what is wearing on him, and the Dragon
 * behind him in the last phase. Common-side, like {@link SealView}; the bar, the renderer and the art read it.
 *
 * @param flags      {@link #ALOFT}, {@link #COCOONED}, {@link #GHOSTED}, {@link #RIBBED}, {@link #DOWN}, {@link #WINGED}, {@link #TORN}
 * @param wear       how near being dragged out of the sky, or his cocoon to breaking (0 to 1)
 * @param ribs       ticks since the ribs began to rise, or -1
 * @param ending     ticks into All the Endings, or -1
 * @param ghost      what the Dragon behind him does ({@link InheritanceGeometry.Ghost} ordinal), or -1
 * @param ghostAge   ticks into it
 * @param ghostAt    where it lands
 * @param ghostTo    where it ends (its way, for a claw and a tail)
 */
public record InheritanceView(int flags, float wear, int ribs, int ending, int ghost, int ghostAge, Vec3 ghostAt, Vec3 ghostTo) {
    public static final int ALOFT = 1, COCOONED = 2, GHOSTED = 4, RIBBED = 8, DOWN = 16, WINGED = 32, TORN = 64;
    public static final InheritanceView EMPTY = new InheritanceView(0, 0, -1, -1, -1, 0, Vec3.ZERO, Vec3.ZERO);
    public boolean has(int flag) { return (flags & flag) != 0; }
    public InheritanceGeometry.Ghost blow() { return InheritanceGeometry.Ghost.byId(ghost); }
}
