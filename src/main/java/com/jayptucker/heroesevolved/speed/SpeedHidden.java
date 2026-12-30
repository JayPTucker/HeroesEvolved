package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What isn't written down: the seven things found by trying. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SpeedHidden {
    /** Doors to knock on, and how long nobody minds; ticks of rain; blocks of wool; how long nobody notices the floor's gone; how long there's no road for. */
    static final int DOORS = 6, KNOCKS = 200, RAIN = 160, UNNOTICED = 60, NO_ROAD = 60, TURNS = 100;
    static final double WOOL = 100;
    static final ResourceLocation FLOATS = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "speed_out_of_road");
    private static final class Finds {
        final Map<BlockPos, Long> doors = new HashMap<>(); final Map<UUID, Long> traded = new HashMap<>();
        int rain; double wool, turned; boolean charged, grounded = true; long floats = -1000, round = -1000; Vec3 last, way = Vec3.ZERO;
    }
    private static final Map<UUID, Finds> ALL = new HashMap<>();
    /** Who hasn't noticed yet, and until when. */
    private static final Map<UUID, Long> UNAWARE = new HashMap<>();
    private record Splash(ServerLevel level, Vec3 at, long when) {}
    private static final List<Splash> SPLASHES = new ArrayList<>();
    private SpeedHidden() {}
    static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.SUPERSPEED_ID, technique); }
    static boolean found(ServerPlayer p, String technique) { return Techniques.found(p, ModAbilities.SUPERSPEED_ID, technique); }
    private static Finds of(ServerPlayer p) { return ALL.computeIfAbsent(p.getUUID(), id -> new Finds()); }

    // ---- Skimming Stones
    static boolean skims(ServerPlayer p) { return found(p, "skimming_stones"); }
    /** They've stopped, with somebody in the wake, and it's water all the way. */
    static void stopped(ServerPlayer p, List<Wake.Caught> gone, Vec3 way) {
        if (skims(p) || gone.stream().noneMatch(c -> c.e instanceof LivingEntity)) return;
        int wet = 0;
        for (int i = 2; i <= 7; i++) {
            BlockPos at = BlockPos.containing(p.position().add(way.scale(i)).subtract(0, .4, 0));
            for (int d = 0; d < 3; d++) if (p.level().getFluidState(at.below(d)).is(FluidTags.WATER) && p.level().getFluidState(at.below(d + 1)).is(FluidTags.WATER)) { wet++; break; }
        }
        if (wet >= 4) find(p, "skimming_stones");
    }
    static void took(ServerPlayer p, LivingEntity t) {}

    // ---- As they run
    static void tick(ServerPlayer p, long now) {
        Finds f = of(p);
        Wake w = Wake.of(p);
        Vec3 at = p.position(), was = f.last == null ? at : f.last;
        double step = at.subtract(was).horizontalDistance();
        f.last = at;
        road(p, f, w, now, step);
        tail(p, f, w, now, step);
        rain(p, f);
        // Wool
        if (step > .1 && step < 9 && p.onGround()) {
            BlockState on = p.level().getBlockState(p.blockPosition()), under = p.level().getBlockState(BlockPos.containing(at.x, at.y - .3, at.z));
            if (on.is(BlockTags.WOOL_CARPETS) || under.is(BlockTags.WOOL) || under.is(BlockTags.WOOL_CARPETS)) {
                f.wool += step;
                if (!f.charged && f.wool >= WOOL * (found(p, "carpet_shock") ? .25 : 1) && find(p, "carpet_shock")) { f.charged = true; SpeedMoves.say(p, "speed.heroesevolved.full_of_static"); }
                if (f.charged && now % 6 == 0) p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, at.x, at.y + .9, at.z, 2, .3, .5, .3, .05);
            } else f.wool = 0;
        }
        if (found(p, "paper_round") && step > .5 && now % 2 == 0) trade(p, f, now);
    }
    /** Out of Road: off the top of something tall, flat out, looking behind them. */
    private static void road(ServerPlayer p, Finds f, Wake w, long now, double step) {
        var gravity = p.getAttribute(Attributes.GRAVITY);
        boolean floating = now - f.floats < NO_ROAD;
        if (floating && (p.getXRot() > 55 || p.onGround() || p.isShiftKeyDown() || p.isInWater())) { f.floats = -1000; floating = false; if (p.getXRot() > 55) SpeedMoves.say(p, "speed.heroesevolved.looked_down"); }
        if (gravity != null && !floating && gravity.hasModifier(FLOATS)) { gravity.removeModifier(FLOATS); StyleMotion.cushion(p, 80); }
        boolean known = found(p, "out_of_road");
        if (f.grounded && !p.onGround() && p.getDeltaMovement().y <= .1 && w.pace > 1 && (known || SpeedMoves.forward(p).dot(w.way) < -.3 || Vec3.directionFromRotation(0, p.getYHeadRot()).dot(w.way) < -.3)
                && p.level().noCollision(p, p.getBoundingBox().expandTowards(0, -7, 0)) && p.getXRot() <= 55 && find(p, "out_of_road")) {
            f.floats = now;
            if (gravity != null) gravity.addOrUpdateTransientModifier(new AttributeModifier(FLOATS, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            Vec3 v = p.getDeltaMovement();
            StyleMotion.push(p, w.way.scale(Math.min(1.4, w.pace)).add(0, v.y < 0 ? 0 : v.y * .2, 0));
        }
        f.grounded = p.onGround();
    }
    /** Chasing Your Tail: so tight a circle that they catch the end of their own wake. */
    private static void tail(ServerPlayer p, Finds f, Wake w, long now, double step) {
        if (step < .3) { f.turned *= .8; return; }
        double cross = f.way.x * w.way.z - f.way.z * w.way.x, dot = f.way.dot(w.way);
        double turn = Math.atan2(cross, dot);
        f.way = w.way;
        f.turned = Math.signum(turn) == Math.signum(f.turned) || Math.abs(turn) < .02 ? f.turned + turn : turn;
        if (Math.abs(f.turned) < Math.PI * 1.95 || now - f.round < TURNS + 40 || w.in.stream().noneMatch(c -> !c.willing)) return;
        Vec3 end = w.trail.at(Math.min(w.trail.length(), Math.PI * 2 * 5));
        if (end == null || end.distanceTo(p.position()) > 4.5 || !find(p, "chasing_your_tail")) return;
        f.round = now; f.turned = 0;
        // Halfway back round is across the ring from here.
        Vec3 across = w.trail.at(Math.min(w.trail.length(), Math.PI * 5) / 1.0);
        Vec3 centre = p.position().add(across == null ? w.way.yRot((float) (Math.signum(turn) * -Math.PI / 2)).scale(3.5) : across.subtract(p.position()).scale(.5));
        SpeedMoves.go(new Carousel(p, centre, Math.clamp(p.position().distanceTo(centre), 2.5, 5), cross >= 0 ? 1 : -1, w.empty().stream().filter(c -> c.e instanceof LivingEntity).map(c -> (LivingEntity) c.e).toList()));
    }
    /** The ring goes on turning by itself, with everybody in it. */
    static final class Carousel extends SpeedMoves.Out {
        final Vec3 at; final double wide; final int way; final List<LivingEntity> in;
        Carousel(ServerPlayer p, Vec3 at, double wide, int way, List<LivingEntity> in) { super(p); this.at = at; this.wide = wide; this.way = way; this.in = in; }
        @Override protected boolean tick() {
            if (age % 5 == 1) SpeedMoves.show(p, Piece.WAKE_RING, at, at.add(1, 0, 0), wide, null);
            if (age % 16 == 1) SpeedMoves.sound(p, at, SoundEvents.BREEZE_IDLE_AIR, .8F, 1.2F);
            for (LivingEntity t : in) {
                if (!t.isAlive() || t.level() != level) continue;
                Vec3 r = t.position().subtract(at).multiply(1, 0, 1), out = r.lengthSqr() < 1e-3 ? new Vec3(1, 0, 0) : r.normalize();
                StyleHits.shove(t, new Vec3(-out.z, 0, out.x).scale(.75 * way).add(out.scale((wide - r.length()) * .3)).add(0, t.getY() < at.y + .6 ? .12 : 0, 0));
                if (age % 20 == 0) StyleHits.hurt(p, t, 2);
            }
            return age < TURNS;
        }
    }
    /** Between the Drops. */
    private static void rain(ServerPlayer p, Finds f) {
        if (!AdvancedTechniques.perceiving(p) || !p.level().isRainingAt(p.blockPosition().above())) { f.rain = 0; return; }
        if (++f.rain == RAIN) find(p, "between_the_drops");
    }
    /** Whether rain goes round them. */
    public static boolean dry(Entity e) { return e instanceof ServerPlayer p && found(p, "between_the_drops"); }
    @SubscribeEvent public static void splash(ProjectileImpactEvent event) {
        if (event.getProjectile() instanceof ThrownPotion && event.getProjectile().level() instanceof ServerLevel level) {
            SPLASHES.removeIf(s -> s.when < level.getGameTime());
            SPLASHES.add(new Splash(level, event.getProjectile().position(), level.getGameTime()));
        }
    }
    @SubscribeEvent public static void drops(MobEffectEvent.Applicable event) {
        if (SPLASHES.isEmpty() || !(event.getEntity() instanceof ServerPlayer p) || event.getEffectInstance() == null || event.getEffectInstance().getEffect().value().getCategory() != MobEffectCategory.HARMFUL) return;
        long now = p.level().getGameTime();
        if (dry(p) && SPLASHES.stream().anyMatch(s -> s.when == now && s.level == p.level() && s.at.distanceToSqr(p.position()) < 36)) event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    // ---- Paper Round
    @SubscribeEvent public static void knock(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        shock(p, event.getPos());
        BlockState s = p.level().getBlockState(event.getPos());
        if (!SpeedService.active(p) || !(s.getBlock() instanceof DoorBlock) || found(p, "paper_round")) return;
        long now = Wake.now(p);
        BlockPos door = s.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? event.getPos().below() : event.getPos();
        Finds f = of(p);
        f.doors.values().removeIf(at -> now - at > KNOCKS);
        f.doors.put(door.immutable(), now);
        SpeedMoves.sound(p, door.getCenter(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .3F, 1.8F);
        if (f.doors.size() >= DOORS && Villages.inVillage(p.serverLevel(), door)) find(p, "paper_round");
    }
    /** With what somebody wants held out in their hand, they've traded as they went by. */
    private static void trade(ServerPlayer p, Finds f, long now) {
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty()) return;
        for (Villager v : p.serverLevel().getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(3), v -> v.isAlive() && !v.isBaby() && !v.isTrading() && !v.isSleeping())) {
            if (now - f.traded.getOrDefault(v.getUUID(), -1000L) < 40) continue;
            for (MerchantOffer offer : v.getOffers()) {
                if (offer.isOutOfStock() || !offer.satisfiedBy(held, ItemStack.EMPTY)) continue;
                f.traded.put(v.getUUID(), now);
                ItemStack paid = held.copyWithCount(held.getCount());
                if (!offer.take(paid, ItemStack.EMPTY)) break;
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, paid);
                ItemStack got = offer.assemble();
                v.setTradingPlayer(p);
                v.notifyTrade(offer);
                v.setTradingPlayer(null);
                if (!p.getInventory().add(got)) p.drop(got, false);
                SpeedMoves.say(p, "speed.heroesevolved.paper_round", got.getHoverName());
                SpeedMoves.sound(p, v.position(), SoundEvents.VILLAGER_YES, 1, 1.3F);
                return;
            }
        }
    }

    // ---- Tablecloth
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void pull(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || event.isCanceled() || !SpeedService.active(p)) return;
        boolean carpet = event.getState().is(BlockTags.WOOL_CARPETS), known = found(p, "tablecloth");
        if (!carpet && !known) return;
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(event.getPos()).expandTowards(0, .8, 0), t -> t != p && t.isAlive() && Casts.foe(p, t) && !Casts.boss(t))) {
            if (!find(p, "tablecloth")) return;
            UNAWARE.put(t.getUUID(), Wake.now(p) + UNNOTICED);
            if (t instanceof net.minecraft.world.entity.Mob m) { m.setTarget(null); m.getNavigation().stop(); }
            // Whatever they were standing on's gone. They haven't looked yet.
            if (!carpet) Captives.hold(p, t, Captives.How.HUNG, UNNOTICED);
            SpeedMoves.sound(p, t.position(), SoundEvents.WOOL_BREAK, 1, 1.5F);
        }
    }
    @SubscribeEvent public static void notices(LivingChangeTargetEvent event) {
        if (UNAWARE.isEmpty() || event.getNewAboutToBeSetTarget() == null) return;
        Long until = UNAWARE.get(event.getEntity().getUUID());
        if (until == null || event.getEntity().getServer() == null) return;
        if (event.getEntity().getServer().overworld().getGameTime() < until) event.setCanceled(true); else UNAWARE.remove(event.getEntity().getUUID());
    }

    // ---- Carpet Shock
    @SubscribeEvent public static void touch(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getTarget() instanceof LivingEntity t) || !spend(p)) return;
        if (Casts.foe(p, t)) StyleHits.hurt(p, t, 4);
        // Creepers were asleep, for all you know.
        if (t instanceof Creeper c && !c.isPowered()) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(p.serverLevel());
            if (bolt != null) { bolt.setVisualOnly(true); c.thunderHit(p.serverLevel(), bolt); c.clearFire(); }
        }
        zap(p, SpeedMoves.middle(t));
    }
    @SubscribeEvent public static void press(PlayerInteractEvent.RightClickBlock event) { if (event.getEntity() instanceof ServerPlayer p) shock(p, event.getPos()); }
    private static void shock(ServerPlayer p, BlockPos at) {
        BlockState s = p.level().getBlockState(at);
        if (!(s.getBlock() instanceof CopperBulbBlock) || !p.serverLevel().mayInteract(p, at) || !spend(p)) return;
        p.level().setBlock(at, s.cycle(CopperBulbBlock.LIT), 3);
        zap(p, at.getCenter());
    }
    private static boolean spend(ServerPlayer p) {
        Finds f = ALL.get(p.getUUID());
        if (f == null || !f.charged) return false;
        f.charged = false; f.wool = 0;
        return true;
    }
    private static void zap(ServerPlayer p, Vec3 at) {
        p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 14, .25, .25, .25, .2);
        SpeedMoves.sound(p, at, SoundEvents.FIREWORK_ROCKET_TWINKLE, .7F, 2);
    }

    static void forget(ServerPlayer p) {
        ALL.remove(p.getUUID());
        var gravity = p.getAttribute(Attributes.GRAVITY);
        if (gravity != null) gravity.removeModifier(FLOATS);
    }
    static void clear() { ALL.clear(); UNAWARE.clear(); SPLASHES.clear(); }
}
