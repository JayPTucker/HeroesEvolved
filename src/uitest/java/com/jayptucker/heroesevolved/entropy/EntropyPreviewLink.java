package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** What the photographs of Entropy (uitest/NewPowersPreview) set up by hand, from inside its own package. */
public final class EntropyPreviewLink {
    private EntropyPreviewLink() {}

    public static void reset(ServerPlayer p) { EntropyAdmin.reset(p.getServer()); com.jayptucker.heroesevolved.cryo.TemporaryBlocks.meltAll(); Grey.GREY.clear(); Grey.GREY.fill(p); Grey.GREY.sync(p, true); }
    /** Old in all four places, now. */
    public static void old(ServerPlayer p, LivingEntity t) { Places.wither(p, t); }
    /** An edge laid at {@code place} (0 what it holds, 1 head, 2 chest, 3 legs). */
    public static void print(ServerPlayer p, LivingEntity t, int place) { Handprint.print(p, t, Place.ALL[place], Casts.centre(t).add(p.getEyePosition().subtract(Casts.centre(t)).normalize().scale(.35)), Places.How.TOUCH); }
    /** Every old place on it breaks. */
    public static void break_(ServerPlayer p, LivingEntity t) { GiveWay.knock(p, t, null); }
    public static void ash(ServerPlayer p, LivingEntity t) { Places.ash(p, t); }
    public static void wear(ServerPlayer p) { Places.wear(p, 200); Grey.GREY.pool(p).amount = 0; Grey.GREY.sync(p, true); }
    public static void streaks(ServerPlayer p, double n) { Grey.GREY.pool(p).amount = n; Grey.GREY.sync(p, true); }
    public static void still(ServerPlayer p) { Dust.hurry(p); }
    /** Two blows' worth of things already broken, for what is made of them. */
    public static void spoils(ServerPlayer p, LivingEntity from) { Places.wither(p, from); GiveWay.knock(p, from, null); }
    public static void blow(ServerPlayer p, LivingEntity foe) { p.hurt(p.damageSources().mobAttack(foe), 4); }
    public static Vec3 centre(LivingEntity t) { return Casts.centre(t); }
    /** Something with a fuse, thrown at them. */
    public static void shot(ServerPlayer p, Projectile shot, Vec3 at, Vec3 v) { shot.moveTo(at); shot.setDeltaMovement(v); p.serverLevel().addFreshEntity(shot); }
    /** These blocks have been old for a while. */
    public static void patch(ServerPlayer p, java.util.List<net.minecraft.core.BlockPos> cells) { var at = new java.util.HashMap<net.minecraft.core.BlockPos, Integer>(); for (var c : cells) at.put(c, 0); Surfaces.lay(p, p.position(), at, 600); }
}
