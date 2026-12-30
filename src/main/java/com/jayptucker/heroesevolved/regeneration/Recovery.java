package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.regeneration.Growth.Part;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Going down and getting up: how long for, what they get up made of, and who went down instead. {@link BodyService} is the lying there. */
final class Recovery {
    private Recovery() {}

    /** One fight: until nothing's hurt them for this long. */
    private static final int FIGHT = 600;
    private static final class Last { long hurt = -10_000, second = -1_000_000, byPlayer = -1_000_000, martyr = -1_000_000, grab = -1000; boolean used; Growth kind; float fell; }
    private static final Map<UUID, Last> LAST = new HashMap<>();
    private static Last last(ServerPlayer p) { return LAST.computeIfAbsent(p.getUUID(), id -> new Last()); }

    /** Something hurt them: a new fight, if the last one's been over for a while. */
    static void hurt(ServerPlayer p) {
        Last l = last(p);
        long now = Reserve.now(p);
        if (now - l.hurt > FIGHT) l.used = false;
        l.hurt = now;
    }
    /** How long they'd be down for now, by the skills they have. */
    static int time(ServerPlayer p, int tier) {
        int ticks = BodyService.recoveryTicks(tier);
        if (RegenMoves.has(p, RegenSkills.SECOND_WIND) && !last(p).used) return RegenGeometry.SECOND_WIND;
        return RegenMoves.has(p, RegenSkills.QUICK_RECOVERY) ? ticks * 2 / 3 : ticks;
    }
    /** They're going down: for how long, and what for. Put down twice in five minutes by other players, it's the whole time. */
    static int goingDown(ServerPlayer p, int tier, DamageSource source) {
        Last l = last(p);
        long now = Reserve.now(p);
        RegenerationService.Taking taken = RegenerationService.taking();
        l.kind = taken != null ? taken.kind() : Growth.of(source);
        l.fell = source.is(net.minecraft.tags.DamageTypeTags.IS_FALL) ? RegenSkills.fell(p) : 0;
        boolean player = source.getEntity() instanceof Player && source.getEntity() != p, again = player && now - l.byPlayer < RegenGeometry.AGAIN_IN_PVP;
        if (player) l.byPlayer = now;
        l.second = -1;
        if (again) return BodyService.recoveryTicks(tier);
        int ticks = time(p, tier);
        if (RegenMoves.has(p, RegenSkills.SECOND_WIND) && !l.used) { l.used = true; l.second = now; }
        return ticks;
    }
    /** On their feet again, by themselves: made of what put them down, on every part there's room for. */
    static void stoodUp(ServerPlayer p) {
        Last l = last(p);
        if (l.kind != null && Growths.GROWTHS.authorized(p)) {
            int room = (int) Growths.GROWTHS.capacity(p);
            for (Part part : new Part[]{Part.BODY, Part.RIGHT_ARM, Part.LEFT_ARM, Part.RIGHT_LEG, Part.LEFT_LEG}) if (room-- > 0) Growths.GROWTHS.grow(p, part, l.kind);
            Growths.GROWTHS.sync(p, true);
            Growths.GROWTHS.told(p);
        }
        l.kind = null;
        if (l.second >= 0) {
            p.setHealth(p.getMaxHealth());
            for (MobEffectInstance e : java.util.List.copyOf(p.getActiveEffects())) if (!e.getEffect().value().isBeneficial()) p.removeEffect(e.getEffect());
            l.second = -1;
        }
        if (l.fell >= 60) RegenHidden.find(p, "geronimo");
        l.fell = 0;
        if (RegenMoves.has(p, RegenSkills.QUICK_RECOVERY))
            CooldownService.startCooldown(p, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, RegenMoves.Move.MEND.key), 0);
        RegenMoves.pose(p, ArmPose.REGEN_RISE, 14);
        if (!RegenMoves.has(p, RegenSkills.BACK_ON_YOUR_FEET)) return;
        for (LivingEntity t : RegenMoves.foes(p, RegenMoves.middle(p), RegenGeometry.THUMP)) StyleHits.shove(t, RegenMoves.away(p.position(), t.position(), RegenMoves.forward(p)).scale(1.2).add(0, .45, 0));
        RegenMoves.show(p, Piece.REGEN_THUMP, p.position(), p.position(), RegenGeometry.THUMP, null);
    }

    /** Not Dead Yet: they drag themselves along, and take whoever steps too close by the ankle. */
    static void lying(ServerPlayer p, long now) {
        if (!RegenMoves.has(p, RegenSkills.NOT_DEAD_YET)) return;
        Last l = last(p);
        if (now - l.grab < 80 || now % 5 != 0) return;
        LivingEntity t = RegenMoves.foes(p, p.position().add(0, .5, 0), 1.8).stream().filter(f -> !Captives.bound(f)).findFirst().orElse(null);
        if (t == null) return;
        l.grab = now;
        Captives.hold(p, t, Captives.How.ROOTED, 40);
        StyleHits.shove(t, new net.minecraft.world.phys.Vec3(0, -.4, 0));
        RegenMoves.leave(p, t, Growth.BONE, .4, RegenMoves.away(t.position(), p.position(), RegenMoves.forward(p)));
        RegenMoves.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .6F);
    }

    /** Martyr: somebody within eight blocks is about to be killed, and somebody else is instead. */
    static boolean martyr(LivingEntity t, DamageSource source) {
        if (!(t.level() instanceof net.minecraft.server.level.ServerLevel level) || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, t.getBoundingBox().inflate(RegenGeometry.MARTYR), m -> m != t && m.isAlive() && m.distanceToSqr(t) <= RegenGeometry.MARTYR * RegenGeometry.MARTYR)) {
            if (!RegenMoves.mine(p) || !RegenMoves.has(p, RegenSkills.MARTYR) || BodyService.isDowned(p) || p.getAbilities().invulnerable || source.getEntity() == p
                    || !(Allies.allied(p, t) || t instanceof net.minecraft.world.entity.npc.AbstractVillager)) continue;
            Last l = last(p);
            long now = Reserve.now(p);
            if (now - l.martyr < RegenGeometry.MARTYR_AGAIN || BodyService.trulyKills(p, source)) continue;
            l.martyr = now;
            t.setHealth(Math.min(t.getMaxHealth(), 6));
            t.invulnerableTime = 40;
            RegenMoves.show(p, Piece.REGEN_STREAM, RegenMoves.middle(t), RegenMoves.middle(p), 5, p);
            BodyService.lay(p, RegenGeometry.MARTYR_DOWN);
            l.kind = Growth.of(source);
            l.second = -1;
            RegenMoves.say(p, "regen.heroesevolved.martyr", t.getDisplayName());
            com.jayptucker.heroesevolved.progression.MasteryService.awardRescue(p, 20);
            return true;
        }
        return false;
    }
    static int tier(ServerPlayer p) { return PlayerProgressionService.getLevel(p); }
    static void forget(ServerPlayer p) { LAST.remove(p.getUUID()); }
    static void clear() { LAST.clear(); }
}
