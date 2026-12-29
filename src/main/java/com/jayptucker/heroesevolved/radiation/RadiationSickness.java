package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.hazard.Suits;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A dose, one to five deep. Once a second it burns whoever has it for half a heart and goes down by one, and anybody of theirs within two
 * blocks catches it, one less than they had. Nobody catches the same one twice, and it stops at {@link #CROWD}. Whoever dies with some
 * left passes it on at once. Water washes two of it off and milk takes the lot; a sealed suit, or having the power, keeps it off
 * altogether. The undead aren't spared.
 *
 * <p>It is one effect with no stages: how deep it is, is how many seconds are left of it ({@link #depth}). What it remembers besides
 * (whose it is, and who's had it) is its {@link Strain}, shared by everyone it went on to.
 */
public final class RadiationSickness extends MobEffect {
    public static final int DEEPEST = 5, SECOND = 20, CROWD = 12;
    /** How near is near enough to catch it. */
    public static final double NEAR = 2;
    /** Ticks from a dose to its first burn. */
    private static final int WAIT = 9;

    private static final class Strain {
        final UUID source;
        final Set<UUID> seen = new HashSet<>();
        Strain(UUID source) { this.source = source; }
    }
    private static final Map<UUID, Strain> STRAINS = new HashMap<>();
    /** Whoever's been pointed at, and until when: it doesn't get any less in them. */
    private static final Map<UUID, Long> CARRIERS = new HashMap<>();
    /** A burn is landing: it isn't a blow. */
    private static boolean burning;

    public RadiationSickness() {
        super(MobEffectCategory.HARMFUL, 0x9FCE2C);
        addAttributeModifier(Attributes.ATTACK_DAMAGE, ResourceLocation.fromNamespaceAndPath("heroesevolved", "radiation_sickness"),
                -0.75D, AttributeModifier.Operation.ADD_VALUE);
    }

    @Override public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return duration % SECOND == 0; }

    /** One second of it; false once that was the last. */
    @Override public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (!(entity.level() instanceof ServerLevel level)) return true;
        if (immune(entity)) return false;
        int depth = depth(entity);
        Strain strain = STRAINS.get(entity.getUUID());
        ServerPlayer source = source(level, strain);
        float shield = Suits.radiation(entity);
        if (shield > 0) Suits.wear(entity, shield);
        RadiationDeaths.mark(entity);
        // It burns through whatever they're wearing, and doesn't use up the moment's grace after somebody else's blow.
        int grace = entity.invulnerableTime;
        entity.invulnerableTime = 0;
        burning = true;
        try { entity.hurt(source != null ? PowerDamage.of(source) : level.damageSources().magic(), 1 - shield); }
        finally { burning = false; entity.invulnerableTime = grace; }
        if (!entity.isAlive()) return true;
        boolean carrier = carrier(entity);
        if (depth >= 3 || carrier) {
            MeltdownField.flake(entity, .1F + .15F * depth);
            if (entity instanceof ServerPlayer p) com.jayptucker.heroesevolved.hazard.BodyBurn.raise(p, .02F * depth, .08F * depth);
        }
        pass(entity, source, strain, carrier ? depth : depth - 1, carrier ? NEAR + 1 : NEAR);
        show(entity, depth - 1);
        // Water takes two of it.
        int lost = entity.isInWaterOrBubble() ? 2 : 0;
        if (depth - 1 - lost < 1 && !carrier) { forget(entity); return false; }
        if (lost > 0 || carrier) later(entity, carrier ? depth : depth - 1 - lost);
        return true;
    }
    /** The effect is being walked while it burns, so changing it waits for the end of the tick. */
    private static final Map<LivingEntity, Integer> CHANGED = new HashMap<>();
    private static void later(LivingEntity entity, int depth) { CHANGED.put(entity, depth); }
    static void tick() {
        if (CHANGED.isEmpty()) return;
        Map<LivingEntity, Integer> now = Map.copyOf(CHANGED);
        CHANGED.clear();
        now.forEach((e, depth) -> { if (e.isAlive() && e.hasEffect(ModItems.RADIATION_SICKNESS)) { e.removeEffect(ModItems.RADIATION_SICKNESS); e.addEffect(new MobEffectInstance(ModItems.RADIATION_SICKNESS, depth * SECOND + SECOND - 1, 0, false, false, true)); } });
    }

    // ---- Who has how much
    /** Anyone with the power (it's theirs), and anyone sealed in a full suit. */
    public static boolean immune(LivingEntity entity) {
        return entity instanceof ServerPlayer player && PlayerAbilityService.getData(player).assignedPower()
                .filter(entry -> entry.getKey().equals(ModAbilities.RADIATION_ID)).isPresent()
                || Suits.sealed(entity);
    }
    /** How deep it is in them, 0 to 5. */
    public static int depth(LivingEntity entity) {
        MobEffectInstance sickness = entity.getEffect(ModItems.RADIATION_SICKNESS);
        return sickness == null ? 0 : Math.clamp(sickness.getDuration() / SECOND, 1, DEEPEST);
    }
    static boolean burning() { return burning; }
    static boolean carrier(LivingEntity entity) { return CARRIERS.getOrDefault(entity.getUUID(), -1000L) > entity.level().getGameTime(); }
    static void carry(LivingEntity entity, int ticks) { CARRIERS.put(entity.getUUID(), entity.level().getGameTime() + ticks); }

    /** Gives them one, {@code depth} deep, or tops up a shallower one they had. A new strain: it can go round everybody again. */
    public static boolean give(LivingEntity target, ServerPlayer source, int depth) {
        if (!target.isAlive() || immune(target) || depth <= 0) return false;
        if (target instanceof net.minecraft.world.entity.player.Player player && player.getAbilities().invulnerable) return false;
        Strain strain = new Strain(source == null ? null : source.getUUID());
        strain.seen.add(target.getUUID());
        return put(target, strain, depth);
    }
    /** A little more on top of whatever they had: what each blow of a hand leaves. */
    public static boolean add(LivingEntity target, ServerPlayer source, int depth) { return give(target, source, Math.min(DEEPEST, depth(target) + depth)); }

    private static boolean put(LivingEntity target, Strain strain, int depth) {
        depth = Math.min(DEEPEST, depth);
        int had = depth(target);
        if (depth >= had) {
            STRAINS.put(target.getUUID(), strain);
            // The next burn comes when it was going to.
            MobEffectInstance now = target.getEffect(ModItems.RADIATION_SICKNESS);
            if (depth > had) target.addEffect(new MobEffectInstance(ModItems.RADIATION_SICKNESS, depth * SECOND + (now == null ? WAIT : now.getDuration() % SECOND), 0, false, false, true));
        }
        show(target, Math.max(depth, had));
        return true;
    }
    /** What the older callers count in: stages, and how long to keep somebody sick. */
    public static boolean dose(LivingEntity target, ServerPlayer source, int stages, int ticks) {
        return give(target, source, Math.clamp((int) Math.ceil(ticks / 50.0) + stages - 1, 1, DEEPEST));
    }

    private static void show(LivingEntity e, int depth) {
        if (e.level() instanceof ServerLevel level) SetPiecePayload.send(level, Piece.RAD_SICK, e.position(), e.position().add(0, e.getBbHeight(), 0), Math.max(.05F, depth), e);
    }
    private static ServerPlayer source(ServerLevel level, Strain strain) {
        return strain == null || strain.source == null ? null : who(level.getServer(), strain.source);
    }
    /** Whoever it was, as they are now: whoever runs a core first, since a game test's players are never in the server's list. */
    static ServerPlayer who(net.minecraft.server.MinecraftServer server, UUID id) {
        for (var pool : Core.CORE.pools()) if (pool.player.getUUID().equals(id)) return pool.player;
        return server.getPlayerList().getPlayer(id);
    }

    // ---- It goes round
    /** Everyone near who hasn't had this one gets it, {@code depth} deep. It's only ever passed between somebody's foes. */
    private static int pass(LivingEntity from, ServerPlayer source, Strain strain, int depth, double near) {
        if (depth < 1 || source == null || strain == null || strain.seen.size() >= CROWD || !(from.level() instanceof ServerLevel level)) return 0;
        Vec3 at = from.position();
        int n = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(near, 1, near),
                e -> e != from && !strain.seen.contains(e.getUUID()) && RadiationService.hostile(source, e) && !immune(e))) {
            if (strain.seen.size() >= CROWD) break;
            strain.seen.add(e.getUUID());
            put(e, strain, depth);
            SetPiecePayload.send(level, Piece.RAD_PASS, at.add(0, from.getBbHeight() * .6, 0), e.getBoundingBox().getCenter(), depth, null);
            n++;
        }
        if (n > 0) level.playSound(null, at.x, at.y, at.z, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, .6F, 1.9F);
        return n;
    }
    /** Somebody has died of something, with some of it still in them. */
    public static void died(LivingEntity dead) {
        Strain strain = STRAINS.remove(dead.getUUID());
        if (strain == null || !(dead.level() instanceof ServerLevel level) || !dead.hasEffect(ModItems.RADIATION_SICKNESS)) return;
        int left = depth(dead);
        CARRIERS.remove(dead.getUUID());
        if (pass(dead, source(level, strain), strain, left, NEAR + .5) > 0)
            SetPiecePayload.send(level, Piece.RAD_PULSE, dead.getBoundingBox().getCenter(), dead.position(), 1.2F, null);
    }
    /** It goes off in them, now: everyone round them is burned, and has some. They've still got theirs. */
    static void burst(LivingEntity sick, ServerPlayer source, double damage) {
        int depth = depth(sick);
        if (depth < 1) return;
        Vec3 at = sick.getBoundingBox().getCenter();
        double r = NEAR + 1;
        for (LivingEntity e : sick.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r),
                e -> e != sick && RadiationService.hostile(source, e) && Targeting.reachSqr(e, at) <= r * r)) {
            Vents.hurt(source, e, damage);
            give(e, source, Math.max(1, depth - 1));
        }
        RadiationMoves.show(source, Piece.RAD_CHAIN, at, at.add(0, 1, 0), r, null);
        RadiationMoves.sound(source, at, SoundEvents.GENERIC_EXPLODE.value(), .5F, 1.6F);
    }
    /** Takes all of it off somebody; how deep it was. */
    public static int take(LivingEntity e) {
        int depth = depth(e);
        if (e.hasEffect(ModItems.RADIATION_SICKNESS)) e.removeEffect(ModItems.RADIATION_SICKNESS);
        forget(e);
        return depth;
    }
    /** The admin console's: nobody has got one any more. How many had. */
    static int cureAll() {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        int n = 0;
        if (server != null) for (UUID id : List.copyOf(STRAINS.keySet())) for (ServerLevel level : server.getAllLevels()) if (level.getEntity(id) instanceof LivingEntity e && take(e) > 0) n++;
        STRAINS.clear(); CARRIERS.clear();
        return n;
    }
    /** Everyone near who's got one of {@code p}'s, or anybody's. */
    static List<LivingEntity> sick(ServerPlayer p, double radius) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius), e -> e != p && depth(e) > 0 && e.distanceToSqr(p) <= radius * radius);
    }

    public static void forget(LivingEntity entity) { STRAINS.remove(entity.getUUID()); CARRIERS.remove(entity.getUUID()); CHANGED.remove(entity); }
    /** How many have got one, on the whole server. */
    static int strains() { return STRAINS.size(); }
    public static void clear() { STRAINS.clear(); CARRIERS.clear(); CHANGED.clear(); }

    /** For tests and debugging: the registry name. */
    public static ResourceLocation id() { return BuiltInRegistries.MOB_EFFECT.getKey(ModItems.RADIATION_SICKNESS.get()); }
}
