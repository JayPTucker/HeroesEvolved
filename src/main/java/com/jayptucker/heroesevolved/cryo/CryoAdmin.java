package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.gifted.MobStill;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** The console's Cryokinesis row: what is in the ice, and what an admin can hand somebody to try it with. */
public final class CryoAdmin {
    public static final String[] STARTS = {"Selected: as many stills as they're allowed", "Selected: their speed in a block", "Selected: Dead Calm now"};

    private CryoAdmin() {}

    public static boolean active() { return !Stills.all().isEmpty() || MobStill.count() > 0; }
    public static String status() {
        var all = Stills.all();
        long foes = all.stream().filter(s -> s.kind == Still.Kind.FOE).count();
        int mobs = MobStill.count();
        return (all.isEmpty() ? "Nothing in the ice" : all.size() + (all.size() == 1 ? " still" : " stills") + (foes == 0 ? "" : ", " + foes + " of them foes")) + (mobs == 0 ? "." : ", and " + mobs + " of gifted mobs'.");
    }

    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.CRYOKINESIS_ID)) return name + " hasn't got Cryokinesis: give it to them first.";
        switch (variant) {
            case 0 -> {
                int most = CryoGeometry.allowed(CryoMoves.level(target));
                for (int i = Stills.count(target); i < most; i++) {
                    double a = i * Math.PI * 2 / most;
                    Vec3 at = target.position().add(Math.sin(a) * 3, 1.4, Math.cos(a) * 3);
                    Arrow arrow = new Arrow(target.serverLevel(), at.x, at.y, at.z, new ItemStack(Items.ARROW), null);
                    arrow.setDeltaMovement(target.getEyePosition().subtract(at).normalize().scale(1.6));
                    target.serverLevel().addFreshEntity(arrow);
                    Stills.thing(target, arrow);
                }
                return name + " has " + Stills.count(target) + " of " + most + " stills: arrows, pointing at them. Ice Blast and Crystal Prison at once is Dead Calm.";
            }
            case 1 -> { Stills.speed(target, CryoMoves.forward(target), 1.6); return name + "'s speed is in a block behind them, for a minute."; }
            default -> { return Bands.BANDS.surge(target, true) ? "It's gone dead calm round " + name + "." : name + " already has it calm, or their hands are still numb."; }
        }
    }

    /** All of it melted. Whatever was in there does nothing. */
    public static String reset() {
        int n = Stills.all().size() + MobStill.dropAll();
        Stills.clear();
        return "Melted " + n + (n == 1 ? " still" : " stills") + ". Nobody was hurt.";
    }
}
