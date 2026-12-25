package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.SnapBodyPayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.vibe.Drops;
import com.jayptucker.heroesevolved.vibe.VibeGeometry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Vibe for anyone who isn't a player: its blows tune whoever they hit, three times and they open ({@code vibe/Beats} is the
 * players' own); its doors show at both ends before anybody comes through; and Rift Fall drops a marked floor out of the sky.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MobVibe {
    /** Blows to open somebody, how long one is remembered, how much harder the one that opens lands, and how long it quiets a power. */
    public static final int BEATS = 3, REMEMBERED = 200, QUIET = 60;
    public static final float OPENED = 1.5F;
    /** A door is seen at both ends this long before anyone is through it, and the blow on the other side reaches this far. */
    public static final int DOOR = 10;
    public static final double REACH = 2.6;

    private record Tuned(int count, long at) {}
    private static final Map<UUID, Tuned> TUNED = new HashMap<>();

    private MobVibe() {}

    /** One blow with the tune in it. The third in a row opens them: it lands harder, and their own power goes quiet a moment. */
    static boolean strike(GiftedMob g, LivingEntity t, float damage, Vec3 way) {
        ServerLevel level = g.level();
        long now = level.getGameTime();
        Tuned was = TUNED.get(t.getUUID());
        int count = was == null || now - was.at > REMEMBERED ? 1 : was.count + 1;
        boolean opens = count >= BEATS;
        if (!MobMoves.hurt(g, t, opens ? damage * OPENED : damage)) return false;
        if (opens) TUNED.remove(t.getUUID()); else TUNED.put(t.getUUID(), new Tuned(count, now));
        Vec3 c = MobMoves.chest(t);
        if (!opens) { SetPiecePayload.send(level, Piece.VIBE_SHAKE, c, c.add(way.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : way), count, t); return true; }
        SetPiecePayload.send(level, Piece.VIBE_OPENED, c, c.add(0, 1, 0), t.getBbHeight(), t);
        MobMoves.sound(level, c, ModSounds.VIBE_COLLAPSE.get(), .9F, 1.2F);
        t.addEffect(new MobEffectInstance(ModItems.DAMPENED, QUIET, 0));
        if (t instanceof ServerPlayer p) p.displayClientMessage(Component.literal("Three in time: you're out of tune, and your power goes quiet.").withStyle(ChatFormatting.AQUA), true);
        return true;
    }

    /** How many of its beats somebody carries now. */
    public static int beats(LivingEntity t) {
        Tuned was = TUNED.get(t.getUUID());
        return was == null || t.level().getGameTime() - was.at > REMEMBERED ? 0 : was.count;
    }

    /** A ring thrown from the palm: it flies as fast as a player's, and strikes whoever is there when it gets to them. */
    static void blast(GiftedMob g, LivingEntity t, float damage) {
        ServerLevel level = g.level();
        Vec3 hand = MobMoves.hand(g.mob), aim = MobMoves.chest(t).subtract(hand), way = aim.normalize(), end = hand.add(way.scale(Math.min(22, aim.length() + 3)));
        SetPiecePayload.send(level, Piece.VIBE_WAVE, hand, end, .85F, g.mob);
        MobMoves.sound(level, hand, ModSounds.VIBE_PULSE.get(), .9F, 1.1F);
        double all = VibeGeometry.waveTravel(hand.distanceTo(end));
        int lands = Math.max(1, (int) Math.round(all * aim.length() / hand.distanceTo(end)));
        g.later(lands, () -> {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(hand, end).inflate(2), e -> MobMoves.foe(g, e))) {
                if (e.getBoundingBox().inflate(.7).clip(hand, end).isEmpty() || e != t && !g.mob.hasLineOfSight(e)) continue;
                if (!strike(g, e, damage, way)) continue;
                SetPiecePayload.send(level, Piece.VIBE_HIT, MobMoves.chest(e), MobMoves.chest(e).add(way), .9F, e);
                MobMoves.push(e, MobMoves.flat(way).scale(1.1).add(0, .3, 0));
            }
        });
    }

    /** A small door at each end: where it goes in and where it will come out. */
    static void doors(ServerLevel level, Mob mob, Vec3 from, Vec3 to, int wait) {
        Vec3 way = MobMoves.flat(to.subtract(from));
        double high = mob.getBbHeight() * .5, wide = Math.clamp(mob.getBbHeight() / 1.9, .7, 1.6);
        SetPiecePayload.send(level, Piece.VIBE_QUICK, from.add(0, high, 0).add(way.scale(.5)), from.add(0, high, 0).add(way.scale(-.5)), (float) wide, null, wait);
        SetPiecePayload.send(level, Piece.VIBE_QUICK, to.add(0, high, 0).subtract(way.scale(.5)), to.add(0, high, 0).add(way.scale(.5)), (float) wide, null, wait);
        MobMoves.sound(level, from, ModSounds.VIBE_BREACH.get(), .7F, 1.4F);
        MobMoves.sound(level, to, ModSounds.VIBE_BREACH.get(), .9F, 1.4F);
    }

    /** Through a door and out of the other, at once. False if there is no room there. */
    public static boolean step(GiftedMob g, Vec3 to) {
        if (!MobMoves.free(g.mob, to) || !com.jayptucker.heroesevolved.dungeon.Dungeons.mayReach(g.level(), g.mob.position(), to)) return false;
        doors(g.level(), g.mob, g.mob.position(), to, 0);
        out(g.mob, to);
        g.mob.getNavigation().stop();
        return true;
    }

    /** It is on the other side of a door now, for everybody watching as well: no slide across the ground between. */
    static void out(Mob mob, Vec3 to) {
        mob.teleportTo(to.x, to.y, to.z);
        SnapBodyPayload.send(mob);
    }

    /** Whoever still stands on the marked floor falls out of the sky; anyone a breach can't take is struck where they stand. */
    static void rift(GiftedMob g, Vec3 at, double radius, float damage) {
        ServerLevel level = g.level();
        Vec3 sky = at.add(0, Drops.high(level, at), 0);
        int index = 0;
        MobMoves.sound(level, at, ModSounds.VIBE_COLLAPSE.get(), .8F, .6F);
        List<LivingEntity> under = MobMoves.foes(g, at, radius + 1);
        for (LivingEntity e : under) {
            if (e.position().subtract(at).horizontalDistance() > radius + e.getBbWidth() * .5) continue;
            if (Drops.through(level, e, sky, index, t -> strike(g, t, damage, Vec3.ZERO))) index++;
            else strike(g, e, damage * .75F, Vec3.ZERO);
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { TUNED.clear(); }
}
