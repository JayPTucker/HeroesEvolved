package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import net.minecraft.server.level.ServerPlayer;

/**
 * An assembler's Matter, as the chips going round them that everybody can count, and their overcharge. The rest of the mod spends it
 * through {@link Matter}. What fills the glow is their machines going off, and what it's for is {@link BigMachine}.
 */
public final class Chips extends Reserve {
    public static final Chips CHIPS = new Chips();
    /** What the drawing on their own body wants to know. */
    public static final int HANDS = 0, RIDING = 1, WALKING = 2;
    /** How many times a machine has to go off to fill it. */
    private static final double FILLS = 14;

    private Chips() { super(ModAbilities.MATTER_ASSEMBLY_ID); }

    @Override public boolean authorized(ServerPlayer p) { return MatterAssemblyService.authorized(p); }
    @Override protected boolean refills() { return true; }
    @Override public double capacity(ServerPlayer p) { return capacity(NewPowers.level(p, ModAbilities.MATTER_ASSEMBLY_ID)); }
    public static int capacity(int level) { return level >= 20 ? 40 : level >= 10 ? 32 : 24; }
    @Override protected int pause() { return Matter.REGROW_PAUSE; }
    /** What's lying about waiting to be picked up doesn't grow back meanwhile. */
    @Override protected double income(ServerPlayer p, Pool pool) { return BigMachine.scattered(p) ? 0 : 1.0 / Matter.REGROW_TICKS; }
    @Override protected int flags(ServerPlayer p) {
        return (AssemblyMoves.busy(p) ? 1 << HANDS : 0) | (Wheels.riding(p) ? 1 << RIDING : 0) | (BigMachine.of(p) != null ? 1 << WALKING : 0);
    }
    static void went(ServerPlayer p) { CHIPS.glow(p, 1 / FILLS); CHIPS.sync(p, false); }

    @Override protected int safeTicks(ServerPlayer p) { return BigMachine.LASTS; }
    /** Two seconds with nothing, and another for each they stayed in it past eight. */
    @Override protected int spentTicks(ServerPlayer p, int held) { return BigMachine.EMPTY + Math.max(0, held - BigMachine.LASTS); }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) { BigMachine.build(p); }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) { if (BigMachine.of(p) == null || over >= BigMachine.MOST - BigMachine.LASTS) endSurge(p); }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) { BigMachine.falls(p, held); }
    @Override public void forget(ServerPlayer p) { BigMachine.forget(p); super.forget(p); }
}
