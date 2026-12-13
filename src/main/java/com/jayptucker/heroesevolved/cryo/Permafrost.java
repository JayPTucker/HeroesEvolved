package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Permafrost (Cryokinesis, Winterbinder, December 2026): a palm on the ground sends frost racing to the spot aimed at
 * (up to {@link #RANGE} blocks), where a ring of rime {@link #RADIUS} blocks across closes over {@link #CLOSE} ticks. The
 * spot is fixed on the press and the ring shows it the whole time, so a foe can step out. Every foe still standing in it
 * when it closes takes {@link #DAMAGE}, gains {@link #CHILL} of Frost and is frozen to the ground by the feet: it can't
 * walk or jump for {@link #BIND} ticks ({@link #BIND_PLAYER} for a player) but can still strike what it reaches. A boss
 * is only chilled.
 *
 * <p>The feet are held by native, synced attributes (movement speed, jump strength and flying speed multiplied by
 * nothing, as {@code DensityService}'s pin does), so a rooted player's own client stops them too and nothing
 * rubber-bands. The modifiers are transient (never saved), and come off at the end, on death, on unloading and when
 * the server stops.
 */
public final class Permafrost {
    public static final double RANGE = 20, RADIUS = 3;
    /** The ring closes this many ticks after the press: the art closes on the same tick. */
    public static final int CLOSE = 14;
    /** How long the feet stay frozen to the ground, for a mob and for a player, and the Frost the closing adds. */
    public static final int BIND = 60, BIND_PLAYER = 40, CHILL = 40;
    public static final float DAMAGE = 3;
    private static final ResourceLocation ROOT = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "permafrost_root");
    private static final List<Holder<Attribute>> HELD = List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH, Attributes.FLYING_SPEED);
    private static final int MAX_CASTS = 64, MAX_FOES = 16;

    private record Cast(ServerPlayer owner, ServerLevel level, Vec3 centre, long closesAt) {}
    private static final class Bind {
        final LivingEntity target; final ServerPlayer owner; final ServerLevel level; long until;
        Bind(LivingEntity target, ServerPlayer owner, long until) {
            this.target = target; this.owner = owner; level = (ServerLevel) target.level(); this.until = until;
        }
    }
    private static final Map<UUID, Cast> CASTS = new HashMap<>();
    private static final Map<UUID, Bind> BINDS = new HashMap<>();

    private Permafrost() {}

    public static boolean canUse(ServerPlayer p) {
        return !CASTS.containsKey(p.getUUID()) && CASTS.size() < MAX_CASTS && spot(p) != null;
    }

    /** Whether a foe's feet are frozen to the ground now. */
    public static boolean bound(LivingEntity target) {
        Bind b = BINDS.get(target.getUUID());
        return b != null && b.target == target;
    }

    /** Where the ring would close: on the ground under the foe aimed at, or under the block aimed at; null if neither. */
    static Vec3 spot(ServerPlayer p) {
        LivingEntity aimed = Targeting.livingEntityInSight(p, RANGE, t -> ExpansionSkills.hostile(p, t));
        Vec3 at;
        if (aimed != null) at = aimed.position();
        else {
            Vec3 eye = p.getEyePosition();
            BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(RANGE)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.BLOCK) return null;
            // Just off the face that was struck: above a floor, in front of a wall (then down to its foot).
            at = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.05));
        }
        return ground(p.serverLevel(), at);
    }

    /** The top of the first solid ground at or below {@code at}, at most six blocks down. */
    private static Vec3 ground(ServerLevel level, Vec3 at) {
        BlockPos start = BlockPos.containing(at.x, at.y + .5, at.z);
        for (int down = 0; down <= 6; down++) {
            BlockPos pos = start.below(down);
            if (!level.hasChunkAt(pos)) return null;
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (!shape.isEmpty()) {
                double top = pos.getY() + shape.max(Direction.Axis.Y);
                if (top <= at.y + .55) return new Vec3(at.x, top, at.z);
            }
        }
        return null;
    }

    static boolean start(ServerPlayer p) {
        Vec3 centre = spot(p);
        if (centre == null || CASTS.containsKey(p.getUUID())) return false;
        ServerLevel level = p.serverLevel();
        CASTS.put(p.getUUID(), new Cast(p, level, centre, level.getGameTime() + CLOSE));
        // Origin the ring's centre, target the caster's feet (where the frost sets out from).
        SetPiecePayload.send(level, Piece.CRYO_PERMAFROST, centre, p.position(), (float) RADIUS, p);
        ArmPosePayload.show(p, ArmPose.CRYO_GROUND, 16);
        level.playSound(null, p.blockPosition(), SoundEvents.POWDER_SNOW_PLACE, SoundSource.PLAYERS, 1.2F, .6F);
        level.playSound(null, BlockPos.containing(centre), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, .9F, .5F);
        return true;
    }

    static void tick(MinecraftServer server) {
        if (CASTS.isEmpty() && BINDS.isEmpty()) return;
        for (Cast cast : List.copyOf(CASTS.values())) {
            if (cast.level.getServer() != server || CASTS.get(cast.owner.getUUID()) != cast) continue;
            ServerPlayer owner = cast.owner;
            if (owner.isRemoved() || !owner.isAlive() || owner.level() != cast.level || !CryoKitService.authorized(owner)) {
                CASTS.remove(owner.getUUID(), cast);
                continue;
            }
            if (cast.level.getGameTime() >= cast.closesAt) close(cast);
        }
        for (Map.Entry<UUID, Bind> entry : List.copyOf(BINDS.entrySet())) {
            Bind b = entry.getValue();
            if (b.level.getServer() != server || BINDS.get(entry.getKey()) != b) continue;
            LivingEntity t = b.target;
            if (t.isRemoved() || !t.isAlive() || t.level() != b.level || b.level.getGameTime() >= b.until) { release(entry.getKey(), b); continue; }
            if (t instanceof Mob mob) mob.getNavigation().stop();
        }
    }

    /** The ring closes: everyone still standing in it is struck, chilled and (bosses aside) frozen to the ground. */
    private static void close(Cast cast) {
        CASTS.remove(cast.owner.getUUID(), cast);
        ServerPlayer owner = cast.owner;
        Vec3 c = cast.centre;
        AABB area = new AABB(c, c).inflate(RADIUS, 2, RADIUS);
        for (LivingEntity foe : cast.level.getEntitiesOfClass(LivingEntity.class, area, t -> t != owner && t.isAlive()
                        && ExpansionSkills.hostile(owner, t) && t.position().subtract(c).horizontalDistance() <= RADIUS
                        && t.getY() >= c.y - 1 && t.getY() <= c.y + 1.25 && !(t instanceof Player pl && pl.getAbilities().flying))
                .stream().limit(MAX_FOES).toList()) {
            foe.invulnerableTime = 0;
            CryoService.coldHit(owner, foe, DAMAGE);
            CryoService.chill(foe, CHILL, owner);
            if (!foe.isAlive() || Signatures.boss(foe)) continue;
            bind(owner, foe, foe instanceof Player ? BIND_PLAYER : BIND);
        }
        cast.level.playSound(null, BlockPos.containing(c), SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 1.3F, .55F);
        cast.level.playSound(null, BlockPos.containing(c), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1, .7F);
    }

    private static void bind(ServerPlayer owner, LivingEntity foe, int ticks) {
        long until = foe.level().getGameTime() + ticks;
        Bind b = BINDS.get(foe.getUUID());
        if (b != null && b.target == foe) b.until = Math.max(b.until, until);
        else {
            BINDS.put(foe.getUUID(), new Bind(foe, owner, until));
            hold(foe, true);
        }
        if (foe instanceof Mob mob) mob.getNavigation().stop();
        // Whatever way it was going, it stops there (a fall carries on).
        StyleMotion.push(foe, new Vec3(0, Math.min(0, foe.getDeltaMovement().y), 0));
        SetPiecePayload.send((ServerLevel) foe.level(), Piece.CRYO_FETTER, foe.position(), foe.position().add(0, foe.getBbHeight(), 0), ticks, foe);
    }

    private static void hold(LivingEntity target, boolean on) {
        for (Holder<Attribute> attribute : HELD) {
            AttributeInstance instance = target.getAttribute(attribute);
            if (instance == null) continue;
            instance.removeModifier(ROOT);
            if (on) instance.addTransientModifier(new AttributeModifier(ROOT, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void release(UUID id, Bind b) {
        BINDS.remove(id, b);
        hold(b.target, false);
    }

    /** The caster's pending ring goes, and so do the fetters they made. A rooted body that leaves is let go too. */
    static void forget(ServerPlayer p) {
        CASTS.remove(p.getUUID());
        for (Map.Entry<UUID, Bind> entry : List.copyOf(BINDS.entrySet()))
            if (entry.getValue().owner == p || entry.getValue().target == p) release(entry.getKey(), entry.getValue());
    }

    static void clear() {
        CASTS.clear();
        for (Map.Entry<UUID, Bind> entry : List.copyOf(BINDS.entrySet())) release(entry.getKey(), entry.getValue());
    }
}
