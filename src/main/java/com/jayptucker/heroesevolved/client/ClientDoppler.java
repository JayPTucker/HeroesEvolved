package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.redshift.RedshiftGeometry;
import com.jayptucker.heroesevolved.redshift.RedshiftService;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Doppler, for the Redshift who asked for it alone: everything that moves near them is outlined through walls, teal while
 * it comes nearer and red while it goes ({@code ForcedGlowMixin}, {@code GlowColourMixin}). Read off how far away each is
 * from one tick to the next, so their own running counts as well: run at a wall of people and it is all teal.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientDoppler {
    public static final int COMING = 0x1FE6CF, GOING = 0xFF3B2B;
    /** Blocks a tick: slower than this is standing still. Half a second later it is let go of. */
    private static final double MOVES = .025;
    private static final int KEEPS = 10;

    private static final class Seen { double way; long moved = -1000; Vec3 at; }
    private static final Map<Integer, Seen> SEEN = new HashMap<>();
    private static long now;

    private ClientDoppler() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientReserves.Held held = mc.player == null || mc.level == null ? null : ClientReserves.get(mc.player.getId(), "redshift");
        if (held == null || !held.flag(RedshiftService.SEEING)) { if (!SEEN.isEmpty()) SEEN.clear(); return; }
        if (mc.isPaused()) return;
        now++;
        Vec3 me = mc.player.position(), step = me.subtract(mc.player.xOld, mc.player.yOld, mc.player.zOld);
        double far = RedshiftGeometry.DOPPLER;
        java.util.Set<Integer> near = new java.util.HashSet<>();
        for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(far), e -> (e instanceof LivingEntity || e instanceof Projectile) && !e.isSpectator() && !e.isInvisible() && e.distanceToSqr(me) < far * far)) {
            near.add(e.getId());
            Seen s = SEEN.computeIfAbsent(e.getId(), i -> new Seen());
            Vec3 at = e.position(), went = s.at == null ? Vec3.ZERO : at.subtract(s.at), to = at.subtract(me);
            s.at = at;
            // Whoever stands still isn't told apart from the walls, however fast the one looking runs.
            if (went.length() > MOVES) s.moved = now;
            if (to.lengthSqr() > .01) s.way += (went.subtract(step).dot(to.normalize()) - s.way) * .35;
        }
        SEEN.keySet().retainAll(near);
    }

    /** Whether this player sees it move, through whatever is between. */
    public static boolean sees(Entity e) {
        if (SEEN.isEmpty()) return false;
        Seen s = SEEN.get(e.getId());
        return s != null && now - s.moved < KEEPS;
    }
    public static int colour(Entity e) {
        Seen s = SEEN.get(e.getId());
        return s == null || s.way <= 0 ? COMING : GOING;
    }
}
