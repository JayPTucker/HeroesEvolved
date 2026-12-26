package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.flight.FlightSkillService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

/**
 * Pyrokinesis, inspired by Meredith and Flint Gordon. Fire needs air: breathe in and
 * a burning foe goes dark ({@link Embers}), breathe out and it bursts. The keys are {@link PyroMoves}; this is
 * whose power it is, what a hit of fire does, and real fire in the world.
 *
 * <p>World fire is real vanilla fire placed through {@link WorldMutationPolicy},
 * so protection, build permission and doFireTick all apply. Crouching while
 * casting contains the flames: creatures still burn, but no blocks catch.
 * Every search and placement has a fixed bound.</p>
 */
public final class PyroService {
    private static int powerDamageDepth;
    /**
     * Pyrokinesis's own damage (Trello #285). Not vanilla fire ({@code minecraft:is_fire}), because everything that stops
     * fire stopped every Pyro hit: Fire Resistance, the {@code fireDamage} game rule servers often turn off, other mods'
     * fire-proof gear and origins, and another pyrokinetic's immunity to fire. Armor still counts.
     */
    public static final ResourceKey<net.minecraft.world.damagesource.DamageType> PYROKINESIS = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "pyrokinesis"));
    /** Vanilla fire and Pyrokinesis's own: what this mod's fire rules ask (a cryokinetic's weakness, Phoenix, a fire-proof form). */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.damagesource.DamageType> FIERY = net.minecraft.tags.TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "fiery"));
    /** Set while a burn's hurt runs: whether the incoming-damage event reached the end cancelled ({@code PyroEvents.lastWord}). */
    public static boolean burnCancelled;
    /** Each reason a hit did nothing is logged once per kind of target, so a modpack conflict shows in the log. */
    private static final java.util.Set<String> UNLANDED = new java.util.HashSet<>();

    private PyroService() {}

    /** Whether {@code source} is fire to this mod's own rules: vanilla fire or a pyrokinetic's. */
    public static boolean fiery(DamageSource source) {
        return source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) || source.is(PYROKINESIS) || source.is(FIERY);
    }

    // ------------------------------------------------------------------
    // Ownership and shared helpers
    // ------------------------------------------------------------------

    public static boolean isPyrokinetic(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(entry -> entry.getKey().equals(ModAbilities.PYROKINESIS_ID) && entry.getValue().isUnlocked())
                .isPresent() && !EclipseService.arePowersSuppressed(player);
    }

    /** Whether they have the power, their own or borrowed. */
    private static boolean canSustainFire(ServerPlayer player) {
        return isPyrokinetic(player) || com.jayptucker.heroesevolved.mimicry.MimicryService.isBorrowingPyrokinesis(player);
    }

    /** True while one of this power's own hits is landing, so passives do not stack on top. */
    public static boolean isDealingPowerDamage() { return powerDamageDepth > 0; }

    /** Blue is air getting in: everything they burn is, in Runaway. */
    public static boolean isBlue(ServerPlayer player) {
        return Breaths.BREATHS.surging(player) || com.jayptucker.heroesevolved.amplify.Amplification.surged(player);
    }

    /** Frost puts out every flame they have, and every fire they were holding dark; returns how many those were. */
    public static int freezeFlames(ServerPlayer player) {
        if (!canSustainFire(player)) return 0;
        int held = Embers.breaths(player);
        Casts.forget(player, ModAbilities.PYROKINESIS_ID);
        Embers.forget(player);
        PhoenixService.forget(player);
        PyroFlightService.stop(player, true);
        Breaths.BREATHS.sync(player, true);
        return held;
    }

    static float scaled(ServerPlayer player, float damage) {
        return (float) (damage * Breaths.BREATHS.strength(player)) * (com.jayptucker.heroesevolved.amplify.Amplification.overcharged(player) ? 1.5F : 1);
    }

    public static boolean friendly(ServerPlayer player, LivingEntity target) {
        return FlightSkillService.isFriend(player, target) || target instanceof net.minecraft.world.entity.npc.AbstractVillager;
    }

    public static boolean hostile(ServerPlayer player, LivingEntity target) {
        return !friendly(player, target) && FlightSkillService.hostile(player, target);
    }

    /** Creatures made of fire, which shrug off a pyrokinetic's flames: {@code #heroesevolved:fireborn}. */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> FIREBORN = net.minecraft.tags.TagKey.create(
            Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "fireborn"));

    /**
     * Is {@code target} made of fire (a blaze, a magma cube, a strider, or what a datapack adds to
     * {@code #heroesevolved:fireborn})? The one place Pyrokinesis asks. Never vanilla's {@code fireImmune()}: that also
     * covers the Warden, wither skeletons, ghasts, zombified piglins, shulkers, vexes and many modded bosses, and once
     * made every one of them take nothing from Pyrokinesis (December 2026). Never a player.
     */
    public static boolean fireborn(LivingEntity target) {
        return !(target instanceof net.minecraft.world.entity.player.Player) && target.getType().is(FIREBORN);
    }

    /**
     * The source of a pyrokinetic hit on {@code target}: Pyrokinesis's own (armor applies). A creature made of fire
     * ({@link #fireborn}) still shrugs it off as vanilla fire. Falls back to vanilla fire if a datapack removed our type.
     */
    static DamageSource fire(ServerPlayer player, LivingEntity target) {
        var types = player.serverLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        boolean fireborn = fireborn(target);
        var own = fireborn ? java.util.Optional.<net.minecraft.core.Holder.Reference<net.minecraft.world.damagesource.DamageType>>empty() : types.getHolder(PYROKINESIS);
        return new DamageSource(own.isPresent() ? own.get() : types.getHolderOrThrow(DamageTypes.IN_FIRE), player);
    }

    /**
     * Their fire touches a foe. Whoever they put out opens instead of burning again ({@link Embers}); in Runaway nothing waits,
     * so whoever it lights goes dark at once and bursts by itself. Rain halves it.
     */
    public static void burn(ServerPlayer player, LivingEntity target, float damage, int fireSeconds) {
        if (!hostile(player, target)) return;
        if (Embers.dark(player, target)) {
            strike(player, target, damage, 0);
            Embers.open(player, target);
            return;
        }
        strike(player, target, damage, fireSeconds);
        if (target.isAlive() && target.isOnFire() && Embers.dark(target) == null) {
            Embers.lit(player, target);
            if (Breaths.BREATHS.surging(player)) Embers.runaway(player, target);
        }
    }

    /** One blow of fire on several at once: whoever was dark opens in one chain. */
    static void burn(ServerPlayer player, List<LivingEntity> targets, float damage, int fireSeconds) {
        List<LivingEntity> dark = new ArrayList<>();
        for (LivingEntity target : targets) {
            if (!Embers.dark(player, target)) { burn(player, target, damage, fireSeconds); continue; }
            strike(player, target, damage, 0);
            dark.add(target);
        }
        Embers.open(player, dark);
    }

    /** One pyrokinetic hit and nothing else: a thermal-shock check, attributed fire damage, then ignition. It opens nobody. */
    static void strike(ServerPlayer player, LivingEntity target, float damage, int fireSeconds) {
        if (!hostile(player, target)) return;
        if (com.jayptucker.heroesevolved.ability.service.Elements.doused(target) || com.jayptucker.heroesevolved.ability.service.Elements.doused(player)) damage *= .5F;
        if (steamed(player, target)) {
            damage *= .6F;
            fireSeconds = 0;
        }
        powerDamageDepth++;
        try {
            com.jayptucker.heroesevolved.expansion.PowerReactions.thermal(player, target);
            target.invulnerableTime = 0;
            DamageSource source = fire(player, target);
            float before = target.getHealth() + target.getAbsorptionAmount();
            burnCancelled = false;
            boolean landed = target.hurt(source, damage);
            if (damage > 0 && (!landed || target.getHealth() + target.getAbsorptionAmount() >= before)) unlanded(target, source, landed);
        } finally {
            powerDamageDepth--;
        }
        if (fireSeconds > 0 && target.isAlive()) target.igniteForSeconds(fireSeconds);
    }

    /**
     * A hit on a foe that took nothing: logged once per kind of target and reason, so a server owner can see which mod
     * or defence stopped it. Legitimate answers (a raised shield, creative mode, a creature made of fire) stay quiet.
     */
    private static void unlanded(LivingEntity target, DamageSource source, boolean landed) {
        if (target.isBlocking() || target instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator())
                || !target.isAlive() || source.is(DamageTypes.IN_FIRE)) return;
        String reason = target.isInvulnerableTo(source) ? "it is invulnerable to it"
                : burnCancelled ? "the damage event was cancelled (another mod, or a defence such as Phoenix, Perfect Adaptation or a fire-proof form)"
                : !landed ? "it refused the hit before any damage was worked out (PvP, teams, spawn protection, or another mod)"
                : "it was reduced to nothing (armor, Resistance, or another mod)";
        String kind = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()) + ": " + reason;
        if (UNLANDED.size() < 256 && UNLANDED.add(kind))
            HeroesEvolved.LOGGER.info("Pyrokinesis hit on {} did no damage because {}", target.getType().getDescription().getString(), reason);
    }

    /** Sets a foe burning without a hit of its own (a Flame Edge blow carries the damage): soaked foes steam instead. */
    public static void kindle(ServerPlayer player, LivingEntity target, int fireSeconds) {
        if (!hostile(player, target) || !target.isAlive()) return;
        if (Embers.dark(player, target)) { Embers.open(player, target); return; }
        if (Embers.dark(target) != null || steamed(player, target)) return;
        target.igniteForSeconds(fireSeconds);
        Embers.lit(player, target);
        if (Breaths.BREATHS.surging(player)) Embers.runaway(player, target);
    }

    /** Fire went along this line: whatever of theirs is waiting for some goes up. */
    static void lightAlong(ServerPlayer player, Vec3 from, Vec3 to) {
        Mines.along(player, from, to);
        Jets.catches(player, from, to, .8);
    }

    /**
     * A hydrokinetic's soaking boils off as steam: the burn is blunted and it can't catch, this time (an Overcharge burns
     * through). Returns whether it steamed. The one place every pyrokinetic burn asks.
     */
    private static boolean steamed(ServerPlayer player, LivingEntity target) {
        if (!com.jayptucker.heroesevolved.hydro.HydroService.soaked(target) || com.jayptucker.heroesevolved.amplify.Amplification.overcharged(player))
            return false;
        target.removeEffect(com.jayptucker.heroesevolved.registry.ModItems.SOAKED);
        if (target.level() instanceof ServerLevel level) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, target.getX(), target.getY() + target.getBbHeight() * .6,
                    target.getZ(), 6, .25, .3, .25, .02);
            level.playSound(null, target.blockPosition(), SoundEvents.FIRE_EXTINGUISH, net.minecraft.sounds.SoundSource.PLAYERS, .6F, 1.4F);
        }
        return true;
    }

    static List<LivingEntity> enemies(ServerPlayer player, Vec3 center, double radius) {
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                        target -> hostile(player, target) && Targeting.reachSqr(target, center) <= radius * radius)
                .stream().limit(32).toList();
    }

    static boolean visibleFrom(ServerLevel level, Vec3 center, LivingEntity target) {
        return level.clip(new ClipContext(center.add(0, 0.5, 0), target.getBoundingBox().getCenter(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target)).getType() == HitResult.Type.MISS;
    }

    static boolean exposed(ServerPlayer owner, Vec3 from, Vec3 to) {
        return owner.serverLevel().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.ANY, owner)).getType() == HitResult.Type.MISS;
    }

    private static boolean hostileShot(ServerPlayer owner, Projectile shot) {
        return shot.getOwner() != owner && (!(shot.getOwner() instanceof LivingEntity shooter) || hostile(owner, shooter));
    }

    /** Nothing else has hold of the body, and there is breath and dry air to do it with. */
    public static boolean canStartCast(ServerPlayer player) { return PyroMoves.free(player); }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    static void push(LivingEntity target, Vec3 velocity) {
        target.setDeltaMovement(velocity);
        target.hurtMarked = true;
        if (target instanceof ServerPlayer other) other.connection.send(new ClientboundSetEntityMotionPacket(other));
    }

    // ------------------------------------------------------------------
    // Real fire
    // ------------------------------------------------------------------

    /** Fire is never placed in story dimensions, which have their own mission-owned terrain. */
    public static boolean worldFireAllowed(ServerPlayer player, ServerLevel level) {
        return COMMON.pyroWorldFire.get() && !PyroFlightService.isContainingFire(player) && !TimeIntroService.isCity(level);
    }

    /** Lights the open space at or above {@code pos}. Returns true if a fire block was placed. */
    public static boolean ignite(ServerPlayer player, ServerLevel level, BlockPos pos, boolean blue) {
        if (!worldFireAllowed(player, level)) return false;
        for (BlockPos candidate : new BlockPos[] {pos, pos.above()}) {
            if (!level.hasChunkAt(candidate) || !level.getBlockState(candidate).isAir()) continue;
            BlockState naturalFire = BaseFireBlock.getState(level, candidate);
            if (!naturalFire.canSurvive(level, candidate)) continue;
            if (!WorldMutationPolicy.place(player, level, candidate, naturalFire)) return false;
            Soot.set(player, level, candidate);
            return true;
        }
        return false;
    }

    /** The first open block above solid ground near a column, within two blocks up or down. */
    private static BlockPos surface(ServerLevel level, BlockPos around) {
        for (int dy = 2; dy >= -2; dy--) {
            BlockPos pos = around.offset(0, dy, 0);
            if (level.getBlockState(pos).isAir() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP))
                return pos;
        }
        return null;
    }

    static int igniteCircle(ServerPlayer player, Vec3 center, double radius, int points, boolean blue) {
        if (!worldFireAllowed(player, player.serverLevel())) return 0;
        int lit = 0;
        for (int i = 0; i < points; i++) {
            double angle = i * Math.PI * 2 / points;
            BlockPos pos = surface(player.serverLevel(), BlockPos.containing(center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius)));
            if (pos != null && ignite(player, player.serverLevel(), pos, blue)) lit++;
        }
        return lit;
    }

    // ------------------------------------------------------------------
    // The awakening, and what the world does back
    // ------------------------------------------------------------------

    /** First awakening: the flames escape all at once in a ring of real fire. */
    public static void awaken(ServerPlayer player) {
        awaken(player, player.position());
    }

    /** What the awakening's ring of fire does to each foe it throws back (December 2026: "a lot of damage"). */
    public static final float AWAKEN_BURN = 14;

    /** The awakening's ring of fire, raised round {@code center}: the owner, or an ally they woke to save. */
    public static void awaken(ServerPlayer player, Vec3 center) {
        for (LivingEntity target : enemies(player, center, 8)) {
            burn(player, target, AWAKEN_BURN, 5);
            Vec3 out = target.position().subtract(center).multiply(1, 0, 1);
            push(target, (out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize()).scale(1.5).add(0, 0.45, 0));
        }
        boolean blue = isBlue(player);
        igniteCircle(player, center, 5, 20, blue);
        igniteCircle(player, center, 8, 28, blue);
        PyroGeometry.show(player.serverLevel(), Piece.PYRO_BURST, center, center, 8, blue, null);
        sound(player, SoundEvents.BLAZE_SHOOT, 2, 0.6F);
        sound(player, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 1.1F);
    }

    /** Overexertion: the heat turns inward. */
    public static void overheat(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120));
        player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 1));
        player.causeFoodExhaustion(6);
        Embers.forget(player);
        Breaths.BREATHS.sync(player, true);
    }

    /** Water, ice and snow turn fire into steam instead of catching. */
    static boolean quenching(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.getFluidState().isEmpty() || state.is(BlockTags.ICE) || state.is(BlockTags.SNOW);
    }

    /** Fire meeting water or ice becomes a short blinding steam cloud. */
    public static void steam(ServerPlayer player, ServerLevel level, Vec3 at) {
        com.jayptucker.heroesevolved.expansion.PowerReactions.steamVeil(player, level, at);
    }

    static boolean canMaintain(ServerPlayer owner, ServerLevel level) {
        return owner.level() == level && owner.isAlive() && !owner.isRemoved() && PowerRules.canAct(owner) && canSustainFire(owner);
    }

    static int eatProjectiles(ServerPlayer owner, Vec3 center, double radius, boolean spherical) {
        ServerLevel level = owner.serverLevel();
        int burned = 0;
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class,
                new AABB(center, center).inflate(radius, spherical ? radius : 2, radius), shot -> hostileShot(owner, shot))) {
            Vec3 delta = shot.position().subtract(center);
            if ((spherical ? delta.lengthSqr() : delta.horizontalDistanceSqr()) > radius * radius
                    || !exposed(owner, center, shot.position())) continue;
            if (++burned <= 4) PyroGeometry.show(level, Piece.PYRO_FORGE, shot.position(), shot.position(), .12, isBlue(owner), null);
            shot.discard();
            if (burned == 16) break;
        }
        return burned;
    }

    public static void tick(MinecraftServer server) { PyroMoves.tick(server); }

    public static void forget(ServerPlayer player) {
        Casts.forget(player, ModAbilities.PYROKINESIS_ID);
        PyroFlightService.stop(player, false);
        PyroCombat.forget(player);
        PyroMoves.forget(player);
    }

    public static void clear() {
        PyroFlightService.clear();
        PyroCombat.clear();
        PyroMoves.clear();
        powerDamageDepth = 0;
        UNLANDED.clear();
    }
}
