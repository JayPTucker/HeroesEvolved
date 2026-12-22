package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.Fight;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.wayback.WayBackHold;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import static com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry.*;

/**
 * Sylar's guard in the frozen city (the strip under his bar): the second thing to wear down, as in a Souls-like. Every blow
 * that lands wears it by its damage past his caps, more for a charged hit and more in the breath after his strings; so does
 * dodging through his blade and turning it with a shield raised at the last moment. Leave him alone and it comes back. Full,
 * it breaks: he goes down on one knee, open to everything, and the holder gets some of their bar back. Each time he learns,
 * and it takes a little more.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
final class FrozenCityStance {
    private FrozenCityStance() {}

    /** Damage it takes to break him from whole. */
    static float whole(Fight f) { return f.sylar.getMaxHealth() * STANCE_SHARE * (float) Math.min(STANCE_MOST, Math.pow(STANCE_LEARNS, f.breaks)); }

    /** A blow of {@code dealt} landed on him. */
    static void struck(Fight f, float dealt, boolean charged) {
        add(f, dealt / whole(f) * (charged ? 1.5F : 1) * (f.recover > 0 || f.spent > 0 ? 1.5F : 1));
    }

    /** Wears his guard by {@code share} of the whole. */
    static void add(Fight f, float share) {
        if (share <= 0 || f.broken > 0 || f.transition > 0 || f.beatenAt >= 0) return;
        f.stance = Math.min(1, f.stance + share);
        f.stanceAt = f.ticks;
        if (f.stance >= 1) breakOpen(f);
        else f.sylar.stance(f.stance);
    }

    static void tick(Fight f) {
        if (f.broken > 0) {
            if (--f.broken == 0) { f.stance = 0; f.sylar.stance(0); f.rest = 12; }
            return;
        }
        if (f.stance <= 0 || f.ticks - f.stanceAt < STANCE_KEEPS) return;
        f.stance = Math.max(0, f.stance - STANCE_BACK);
        f.sylar.stance(f.stance);
    }

    /** His guard goes. */
    static void breakOpen(Fight f) {
        if (f.broken > 0 || f.transition > 0 || f.beatenAt >= 0) return;
        FrozenCityMoves.cancel(f);
        f.stance = 1;
        f.sylar.stance(1);
        f.breaks++;
        // Up on a roof, it brings him down instead: he crashes in the street.
        if (f.perch != null) { f.stance = 0; f.sylar.stance(0); FrozenCityMoves.bringDown(f); return; }
        f.broken = BROKEN_TICKS;
        f.stagger = f.recover = f.crash = f.spent = 0;
        f.sylar.getNavigation().stop();
        WayBackHold.refund(f.level.getServer());
        Vec3 chest = f.sylar.position().add(0, 1.25, 0);
        SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_CLASH, chest, chest.add(f.sylar.getLookAngle()), 1.3F, f.sylar, 0, 2);
        CameraShakePayload.sendAround(f.level, chest, 28, 0.55F, 10);
        f.sound(chest, SoundEvents.SHIELD_BREAK, 1.4F, 0.6F);
        f.sound(chest, SoundEvents.ANVIL_LAND, 0.7F, 0.8F);
        f.sound(chest, SoundEvents.BELL_RESONATE, 1.2F, 0.7F);
        for (ServerPlayer p : f.party) {
            SylarVoice.warn(p, "story.heroesevolved.sylar.city.warn.broken");
            if (f.breaks == 1) SylarVoice.say(p, "story.heroesevolved.sylar.city.broken");
        }
    }

    // ------------------------------------------------------------------
    // Answers to the sword
    // ------------------------------------------------------------------

    /** Whether {@code p}'s shield is up against something at {@code from}. */
    static boolean guarding(ServerPlayer p, Vec3 from) {
        if (!p.isBlocking()) return false;
        Vec3 to = from.subtract(p.position());
        Vec3 flat = new Vec3(to.x, 0, to.z);
        return flat.lengthSqr() < 0.04 || SylarEntity.flat(p.getLookAngle()).dot(flat.normalize()) > 0;
    }

    /** A shield raised in the last {@link FrozenCityGeometry#GUARD_WINDOW} ticks turns the blade: no harm, and it jars him. */
    static boolean turned(Fight f, ServerPlayer p, Vec3 from) {
        if (p.getTicksUsingItem() > GUARD_WINDOW) return false;
        Vec3 at = p.getEyePosition().add(0, -0.3, 0).add(SylarEntity.flat(from.subtract(p.position())).scale(0.7));
        SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_CLASH, at, at.add(SylarEntity.flat(from.subtract(p.position()))), 1, p, 0, 0);
        CameraShakePayload.sendAround(f.level, at, 6, 0.3F, 5);
        f.sound(at, SoundEvents.SHIELD_BLOCK, 1.2F, 1.4F);
        f.sound(at, SoundEvents.ANVIL_PLACE, 0.5F, 1.8F);
        if (!f.toldGuard) { f.toldGuard = true; for (ServerPlayer q : f.party) SylarVoice.say(q, "story.heroesevolved.sylar.city.turned"); }
        add(f, GUARD_WEARS);
        return true;
    }

    /** A dodge that lets one of his blows by (combat/StyleMotion cancelled it): it wears him, once a blow. */
    @SubscribeEvent(priority = EventPriority.LOW, receiveCanceled = true)
    public static void slipped(LivingIncomingDamageEvent event) {
        Fight f = FrozenCityFight.state();
        if (f == null || !event.isCanceled() || event.getSource().getEntity() != f.sylar
                || !(event.getEntity() instanceof ServerPlayer p) || !StyleMotion.evading(p)) return;
        if (f.ticks - f.slipped.getOrDefault(p.getUUID(), -1000) < 6) return;
        f.slipped.put(p.getUUID(), f.ticks);
        Vec3 at = p.getBoundingBox().getCenter();
        SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_CLASH, at, f.sylar.getBoundingBox().getCenter(), 1, p, 0, 1);
        f.sound(at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.6F);
        add(f, DODGE_WEARS);
    }
}
