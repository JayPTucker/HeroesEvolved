package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.amplify.AmpService;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.nights.NightGround;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What a hostile gifted mob does about a blow (docs/volume-two-chapter-one.md, "Making them fight well"): one answer for each
 * of the old powers ({@link GuardGeometry#kind}). Not for renegades, whose ward is theirs ({@link RenegadeFight}).
 *
 * <p>How it is beaten is the same for all of them: <b>it answers one blow and then has to rest</b> ({@link #RESTS}), so a light
 * blow draws it out and the heavy one lands; it <b>can't answer while it casts, reels or is spent</b>; whatever it stands behind
 * <b>breaks</b>, and it reels when it does; and a dampened one has none. While it stands behind something it doesn't cast.</p>
 */
final class Guards {
    /** How long it rests between two answers, in ticks, for an Uncommon one (its rarity's cooldown shortens it). */
    static final int RESTS = 220;
    /** A blow under this isn't worth an answer (a tick of fire, a snowball). */
    static final float LEAST = 2;
    /** What a wall or a shield takes before it breaks: this share of its body's health, and never less than {@link #TOUGH_LEAST}. */
    static final float TOUGH = .25F, TOUGH_LEAST = 10;
    /** How long it reels when what it stood behind breaks. */
    static final int REELS = 40;
    /** Seen nowhere else: its own moves, which no mob picks. */
    static final String BURSTS = "guard_burst", RETURNS = "guard_return";

    private final GiftedMob g;
    private int readyAt = 40, upAt = -1000, until = -1000;
    private @Nullable GuardGeometry.Kind up;
    private float left, most = 1;
    /** A wall's foot, and the way it faces. */
    private Vec3 wall = Vec3.ZERO, faces = new Vec3(0, 0, 1);
    /** A wound that is closing: how much of it, and when. */
    private float closing;
    private int closesAt;
    private int landsSoftly;

    Guards(GiftedMob g) { this.g = g; }

    /** Whether it stands behind something now, and how much of it is left (0 to 100). */
    boolean up() { return up != null; }
    int percent() { return up == null ? 0 : Math.clamp(Math.round(100 * left / most), 1, 100); }
    /** Whether it is standing still behind it: it neither walks nor casts. */
    boolean stands() { return up != null; }
    /** How long since what it stands behind went up (tests). */
    int age() { return up == null ? -1 : g.now() - upAt; }
    /** The next answer may come at once (tests, previews). */
    void rested() { readyAt = 0; }

    private boolean ready() {
        Mob mob = g.mob;
        return g.now() >= readyAt && up == null && !g.casting() && !g.staggered() && !g.spentNow() && !g.directed && !Dampening.dampened(mob)
                && !com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(mob) && !com.jayptucker.heroesevolved.time.TimeStopService.isStopped(mob)
                && !(mob instanceof EndbornEntity e && e.act() != EndbornEntity.Act.NONE);
    }

    /** What of {@code amount} still reaches it: none of it, and the blow never landed. */
    float incoming(DamageSource source, float amount) {
        if (com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source) || !(source.getEntity() instanceof LivingEntity by) || by == g.mob) return amount;
        if (up != null) return behind(by, amount);
        // Struck again before the wound has closed: it stays open.
        if (closing > 0 && amount >= LEAST) closing = 0;
        GuardGeometry.Kind kind = GuardGeometry.kind(g.movePower());
        if (kind == null || amount < LEAST || !ready()) return amount;
        ServerLevel level = g.level();
        boolean done = switch (kind) {
            case WALL, SHIELD -> { raise(level, kind, by); yield true; }
            case ASIDE -> aside(level, by);
            case CATCH, BURST -> { counter(level, kind, by); yield true; }
            case HEAL -> { closing = amount * GuardGeometry.CLOSED; closesAt = g.now() + GuardGeometry.CLOSES; yield true; }
        };
        if (!done) return amount;
        readyAt = g.now() + Math.round(RESTS * g.gift.rarity().cooldown);
        return switch (kind) { case WALL, SHIELD -> behind(by, amount); case HEAL -> amount; case BURST -> amount * .5F; default -> 0; };
    }

    // ------------------------------------------------------------------ something to stand behind

    private void raise(ServerLevel level, GuardGeometry.Kind kind, LivingEntity by) {
        Mob mob = g.mob;
        int stands = kind == GuardGeometry.Kind.WALL ? GuardGeometry.WALL_STANDS : GuardGeometry.SHIELD_STANDS;
        faces = MobMoves.flat(by.position().subtract(mob.position()));
        double out = Math.min(GuardGeometry.WALL_OUT, Math.max(mob.getBbWidth() * .5 + .35, Math.sqrt(by.position().subtract(mob.position()).horizontalDistanceSqr()) - by.getBbWidth() * .5 - .1));
        wall = mob.position().add(faces.scale(out));
        up = kind;
        upAt = g.now();
        until = upAt + stands;
        most = left = Math.max(TOUGH_LEAST, mob.getMaxHealth() * TOUGH);
        g.standStill();
        Vec3 at = kind == GuardGeometry.Kind.WALL ? wall : mob.position();
        SetPiecePayload.sendSeeded(level, Piece.GUARD_UP, at, at.add(faces), colour(), mob, 0, stands | ground(level, mob) << 8);
        MobMoves.sound(level, at, rises(g.movePower()), 1.1F, .9F);
        g.sync();
    }
    /** What stops a blow from {@code by}: a wall only what comes through it. */
    private float behind(LivingEntity by, float amount) {
        Mob mob = g.mob;
        if (up == GuardGeometry.Kind.WALL && !GuardGeometry.between(wall, faces, by.getEyePosition(), MobMoves.chest(mob))) return amount;
        ServerLevel level = g.level();
        left -= amount;
        Vec3 from = by.getEyePosition(), to = MobMoves.chest(mob), way = to.subtract(from).normalize();
        Vec3 hit = up == GuardGeometry.Kind.WALL ? to.subtract(way.scale(Math.max(.4, to.subtract(wall).dot(faces.scale(-1)) / Math.max(.2, -way.dot(faces)))))
                : to.subtract(way.scale(GuardGeometry.shieldRadius(mob.getBbHeight())));
        if (left <= 0) { shatter(level); return 0; }
        SetPiecePayload.sendSeeded(level, Piece.GUARD_HIT, hit, hit.subtract(way), colour(), mob, 0, up.ordinal() | ground(level, mob) << 8);
        MobMoves.sound(level, hit, struck(g.movePower()), .9F, 1.1F - .3F * left / most);
        g.sync();
        return 0;
    }
    private void shatter(ServerLevel level) {
        Mob mob = g.mob;
        Vec3 at = up == GuardGeometry.Kind.WALL ? wall : mob.position();
        SetPiecePayload.sendSeeded(level, Piece.GUARD_BROKEN, at, at.add(faces), colour(), mob, 0, up.ordinal() | ground(level, mob) << 8);
        MobMoves.sound(level, at, breaks(g.movePower()), 1.3F, .8F);
        up = null;
        g.falter(REELS);
    }
    /** It is gone, and nobody broke it: its time was up, or its power went quiet. */
    void drop() {
        closing = 0;
        if (up == null) return;
        up = null;
        g.sync();
    }

    void tick(int now) {
        Mob mob = g.mob;
        if (landsSoftly > now) mob.resetFallDistance();
        if (closing > 0 && now >= closesAt) {
            mob.heal(closing);
            closing = 0;
            AbilityEffects.send(g.level(), Kind.REGEN_MEND, mob.position(), mob.getEyePosition(), 1);
            MobMoves.sound(g.level(), mob.position(), SoundEvents.WARDEN_HEARTBEAT, .8F, 1.2F);
        }
        if (up == null) return;
        if (now >= until) { drop(); g.readyAt = Math.max(g.readyAt, now + 5); return; }
        g.standStill();
        LivingEntity target = g.target();
        if (target != null) mob.getLookControl().setLookAt(target, 30, 30);
        if (up == GuardGeometry.Kind.WALL) holdOff();
    }
    /** Nobody walks through a wall: whoever leans into it is put back on the side they came from. */
    private void holdOff() {
        AABB round = new AABB(wall, wall).inflate(GuardGeometry.WALL_HALF + .5, 0, GuardGeometry.WALL_HALF + .5).expandTowards(0, GuardGeometry.WALL_HIGH, 0);
        for (LivingEntity e : g.level().getEntitiesOfClass(LivingEntity.class, round, e -> MobMoves.foe(g, e))) {
            Vec3 to = e.position().subtract(wall);
            double s = to.dot(faces), aside = Math.abs(to.x * -faces.z + to.z * faces.x);
            if (Math.abs(s) > GuardGeometry.WALL_THICK + e.getBbWidth() * .5 || aside > GuardGeometry.WALL_HALF) continue;
            MobMoves.push(e, faces.scale(s >= 0 ? .22 : -.22).add(0, Math.min(0, e.getDeltaMovement().y), 0));
        }
    }

    // ------------------------------------------------------------------ out of the way

    private boolean aside(ServerLevel level, LivingEntity by) {
        Mob mob = g.mob;
        ResourceLocation power = g.movePower();
        Vec3 from = mob.position(), toward = MobMoves.flat(by.position().subtract(from)), across = new Vec3(-toward.z, 0, toward.x).scale(mob.getRandom().nextBoolean() ? 1 : -1);
        if (ModAbilities.FLIGHT_ID.equals(power)) {
            // Up and away, and it comes down somewhere else.
            if (mob.level().noCollision(mob, mob.getBoundingBox().move(0, -.6, 0)) || !MobMoves.free(mob, from.add(0, 1.6, 0))) return false;
            MobMoves.push(mob, toward.scale(-.75).add(across.scale(.35)).add(0, .78, 0));
            landsSoftly = g.now() + 60;
            AbilityEffects.send(level, Kind.FLIGHT_PRESSURE_WAVE, from.add(0, .3, 0), from.add(0, -1.5, 0), .9);
            MobMoves.sound(level, from, SoundEvents.BREEZE_JUMP, 1, 1);
            return true;
        }
        Vec3 to = MobMoves.teleports(power) ? elsewhere(level, by) : stepped(across, ModAbilities.SUPERSPEED_ID.equals(power) ? 4.5 : 2.4);
        if (to == null || !Dungeons.mayReach(level, from, to)) return false;
        mob.teleportTo(to.x, to.y, to.z);
        mob.getNavigation().stop();
        if (ModAbilities.TIME_MANIPULATION_ID.equals(power)) {
            AbilityEffects.send(level, Kind.TIME_FOLD, from, to, 1);
            MobMoves.sound(level, to, ModSounds.SYLAR_WATCH.get(), 1, 1.6F);
        } else if (ModAbilities.VIBE_ID.equals(power)) {
            MobVibe.doors(level, mob, from, to, 0);
            com.jayptucker.heroesevolved.network.SnapBodyPayload.send(mob);
        } else if (ModAbilities.SUPERSPEED_ID.equals(power)) {
            AbilityEffects.send(level, Kind.SPEED_ZIP, from, to, 1);
            MobMoves.sound(level, to, SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.8F);
        } else {
            // It heard you decide to.
            AbilityEffects.send(level, Kind.MIND_PULSE, by.position(), by.getEyePosition(), .8);
            MobMoves.sound(level, to, SoundEvents.ILLUSIONER_MIRROR_MOVE, .8F, 1.5F);
        }
        g.face(by);
        return true;
    }
    /** A step to one side or the other, as far as there is room and ground; or null. */
    private @Nullable Vec3 stepped(Vec3 across, double far) {
        for (int i = 0; i < 2; i++) {
            Vec3 end = SpeedService.swept(g.mob, across.scale(i == 0 ? far : -far));
            if (end.distanceToSqr(g.mob.position()) >= 1.8 * 1.8 && stand(end) != null) return end;
        }
        return null;
    }
    /** For those who really go from one place to another: somewhere it can see, not next to them; or null. */
    private @Nullable Vec3 elsewhere(ServerLevel level, LivingEntity by) {
        Mob mob = g.mob;
        for (int i = 0; i < 14; i++) {
            double a = mob.getRandom().nextDouble() * Math.PI * 2, d = 4.5 + mob.getRandom().nextDouble() * 3;
            Vec3 to = stand(mob.position().add(Math.cos(a) * d, 0, Math.sin(a) * d));
            if (to == null || to.distanceToSqr(by.position()) < 9) continue;
            if (level.clip(new ClipContext(mob.getEyePosition(), to.add(0, 1.2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS) return to;
        }
        return null;
    }
    private @Nullable Vec3 stand(Vec3 at) { return stand(g.mob, at); }
    /** {@code at}, on the floor there, if {@code mob}'s body has room; or null. */
    static @Nullable Vec3 stand(Mob mob, Vec3 at) {
        if (!(mob.level() instanceof ServerLevel level)) return null;
        for (int dy = 1; dy >= -2; dy--) {
            BlockPos under = BlockPos.containing(at.x, at.y + dy - .99, at.z);
            double top = NightGround.top(level, under);
            if (top < 0) continue;
            Vec3 to = new Vec3(at.x, under.getY() + top, at.z);
            if (MobMoves.free(mob, to)) return to;
        }
        return null;
    }

    // ------------------------------------------------------------------ and what comes back

    /** Its own quick move, with the same ring and the same windup to break as any other: thrown off, or thrown back. */
    private void counter(ServerLevel level, GuardGeometry.Kind kind, LivingEntity by) {
        ResourceLocation power = g.movePower();
        if (kind == GuardGeometry.Kind.CATCH) {
            Vec3 at = MobMoves.hand(g.mob).add(MobMoves.flat(by.position().subtract(g.mob.position())).scale(.8));
            AbilityEffects.send(level, Kind.TK_GATHER, at, at.add(0, .2, 0), .8);
            MobMoves.sound(level, at, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1, 1.4F);
            g.start(new MobMoves.Move(RETURNS, power, GuardGeometry.RETURN_GATHERS, 0, 0, 24, true, false, MobMoves.Pose.POINT, (m, l, t, p) -> { },
                    (m, l, t, p) -> AbilityEffects.send(l, Kind.TK_GRIP, MobMoves.hand(m.mob), MobMoves.hand(m.mob).add(MobMoves.flat(t.position().subtract(m.mob.position())).scale(.8)), .5),
                    (m, l, t, p) -> {
                        AbilityEffects.send(l, Kind.TK_LAUNCH, MobMoves.hand(m.mob), MobMoves.chest(t), 1);
                        MobMoves.hurt(m, t, 4 * p);
                        MobMoves.push(t, MobMoves.flat(t.position().subtract(m.mob.position())).scale(.9).add(0, .35, 0));
                        MobMoves.sound(l, t.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .8F, 1);
                    }), by);
            return;
        }
        g.start(new MobMoves.Move(BURSTS, power, GuardGeometry.BURST_GATHERS, 0, 0, 24, false, false, MobMoves.Pose.CAST,
                (m, l, t, p) -> MobMoves.sound(l, m.mob.position(), gathers(power), .8F, 1.5F), (m, l, t, p) -> { }, (m, l, t, p) -> burst(m, l, power, p)), by);
    }
    private static void burst(GiftedMob g, ServerLevel l, ResourceLocation power, float p) {
        Vec3 at = g.mob.position();
        double r = GuardGeometry.BURST;
        SoundEvent sound;
        if (ModAbilities.ELECTROKINESIS_ID.equals(power)) {
            // Whoever it throws off is on its line now (MobCircuit).
            for (LivingEntity e : MobMoves.foes(g, at, r)) { ElectroGeometry.show(l, Piece.ELECTRO_ARC, MobMoves.chest(g.mob), MobMoves.chest(e), .9, null); MobCircuit.link(g, e); }
            ElectroGeometry.show(l, Piece.ELECTRO_PULSE, at, at, r, null);
            sound = ModSounds.ELECTRO_BOLT.get();
        } else if (ModAbilities.PYROKINESIS_ID.equals(power)) {
            // A backdraft of its own, and whoever it had dark near it goes with it (MobEmber).
            SetPiecePayload.send(l, Piece.PYRO_BACKDRAFT, at, at.add(0, 1, 0), (float) r, null);
            for (LivingEntity e : MobMoves.foes(g, at, r)) MobEmber.open(g, e);
            sound = SoundEvents.BLAZE_SHOOT;
        } else if (ModAbilities.QUAKE_ID.equals(power)) {
            AbilityEffects.send(l, Kind.QUAKE_IMPACT, at, at, r);
            sound = SoundEvents.MACE_SMASH_GROUND_HEAVY;
        } else if (ModAbilities.SONIC_RESONANCE_ID.equals(power)) {
            AbilityEffects.send(l, Kind.SONIC_BURST, at, at.add(0, 1, 0), r);
            sound = ModSounds.SONIC_CRY.get();
        } else {
            SetPiecePayload.send(l, Piece.AMP_BURST, at, at.add(0, 1, 0), (float) r, g.mob);
            sound = SoundEvents.LIGHTNING_BOLT_THUNDER;
        }
        MobMoves.sound(l, at, sound, .8F, 1.3F);
        for (LivingEntity e : MobMoves.foes(g, at, r)) {
            MobMoves.hurt(g, e, 3 * p);
            MobMoves.push(e, MobMoves.flat(e.position().subtract(at)).scale(1.15).add(0, .4, 0));
            if (ModAbilities.PYROKINESIS_ID.equals(power)) e.igniteForSeconds(4);
            else if (ModAbilities.SONIC_RESONANCE_ID.equals(power)) e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60, 0));
            else if (ModAbilities.AMPLIFICATION_ID.equals(power)) AmpService.stun(e, 10);
            else if (ModAbilities.ELECTROKINESIS_ID.equals(power)) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 2));
        }
    }

    // ------------------------------------------------------------------ what it is made of

    /** Its power, as pieces carry it in their scale. */
    private float colour() { return MimicColors.index(g.movePower().getPath()) + .5F; }
    /** The block under it, which a wall of earth is made of. */
    private static int ground(ServerLevel level, Mob mob) {
        BlockState under = level.getBlockState(mob.getOnPos());
        if (under.isAir() || !under.getFluidState().isEmpty()) under = Blocks.STONE.defaultBlockState();
        return BuiltInRegistries.BLOCK.getId(under.getBlock());
    }

    private static SoundEvent gathers(ResourceLocation power) {
        return ModAbilities.ELECTROKINESIS_ID.equals(power) || ModAbilities.AMPLIFICATION_ID.equals(power) ? SoundEvents.BEACON_ACTIVATE
                : ModAbilities.PYROKINESIS_ID.equals(power) ? SoundEvents.FIRECHARGE_USE : SoundEvents.WARDEN_SONIC_CHARGE;
    }
    private static SoundEvent rises(ResourceLocation power) {
        return ModAbilities.CRYOKINESIS_ID.equals(power) ? SoundEvents.PLAYER_HURT_FREEZE : ModAbilities.PHASING_ID.equals(power) ? SoundEvents.ROOTED_DIRT_BREAK
                : ModAbilities.MATTER_ASSEMBLY_ID.equals(power) ? SoundEvents.DEEPSLATE_PLACE : ModAbilities.INVISIBILITY_ID.equals(power) ? SoundEvents.AMETHYST_BLOCK_RESONATE
                : ModAbilities.HYDROKINESIS_ID.equals(power) ? SoundEvents.PLAYER_SPLASH_HIGH_SPEED : ModAbilities.RADIATION_ID.equals(power) ? SoundEvents.BEACON_POWER_SELECT : SoundEvents.ARMADILLO_ROLL;
    }
    private static SoundEvent struck(ResourceLocation power) {
        return ModAbilities.CRYOKINESIS_ID.equals(power) ? SoundEvents.GLASS_HIT : ModAbilities.PHASING_ID.equals(power) ? SoundEvents.STONE_HIT
                : ModAbilities.MATTER_ASSEMBLY_ID.equals(power) ? SoundEvents.DEEPSLATE_HIT : ModAbilities.INVISIBILITY_ID.equals(power) ? SoundEvents.AMETHYST_BLOCK_HIT
                : ModAbilities.HYDROKINESIS_ID.equals(power) ? SoundEvents.GENERIC_SPLASH : ModAbilities.RADIATION_ID.equals(power) ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.SHIELD_BLOCK;
    }
    private static SoundEvent breaks(ResourceLocation power) {
        return ModAbilities.CRYOKINESIS_ID.equals(power) ? SoundEvents.GLASS_BREAK : ModAbilities.PHASING_ID.equals(power) ? SoundEvents.STONE_BREAK
                : ModAbilities.MATTER_ASSEMBLY_ID.equals(power) ? SoundEvents.DEEPSLATE_BREAK : ModAbilities.INVISIBILITY_ID.equals(power) ? SoundEvents.AMETHYST_CLUSTER_BREAK
                : ModAbilities.HYDROKINESIS_ID.equals(power) ? SoundEvents.PLAYER_SPLASH_HIGH_SPEED : SoundEvents.SHIELD_BREAK;
    }
}
