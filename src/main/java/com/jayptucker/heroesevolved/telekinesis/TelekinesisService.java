package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Telekinesis: they've two more hands, and whatever one's holding, it can use. {@link FarHands} keeps the hands and what's in them, {@link Uses}
 * is what each thing's good for and {@link Wields} does it; {@link KineticMoves} is the five keys, {@link Flung} whatever has been let go of,
 * and {@link KineticTravel} how they get about. This is the clock all of it runs on, what happens to whoever has it, and the few things
 * the whole power asks: what a hand could move, and how it's moved.
 *
 * <p>Nothing here ever makes a thing, or picks up anything that's fixed down.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TelekinesisService {
    /** On anything that's only up there because a hand has it: if the world stops meanwhile, it comes down when it's next loaded. */
    private static final String FLOATS = "heroesevolved_far_hand";
    private TelekinesisService() {}

    public static boolean authorized(ServerPlayer p) {
        return PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getValue().isUnlocked() && e.getKey().equals(ModAbilities.TELEKINESIS_ID)).isPresent() || MimicryService.isBorrowing(p, ModAbilities.TELEKINESIS_ID);
    }

    // ---- What a hand could move
    /** Things it could pick up that aren't anybody. */
    public static boolean loose(Entity e) {
        return e instanceof ItemEntity || e instanceof PrimedTnt || e instanceof AbstractMinecart || e instanceof Boat || e instanceof FallingBlockEntity;
    }
    /** Somebody has it already: in a hand, against a wall, in the air with five others, or on its way up. */
    public static boolean isHeld(Entity e) { return FarHands.on(e) != null || KineticSkills.holds(e) || Juggling.has(e); }
    /** Whoever's holding this lets go of it: it has torn itself loose. */
    public static boolean slip(Entity e) { return FarHands.slip(e); }
    /** Has whatever they're looking at, if they've a hand free (for the tests, the previews and other powers). */
    public static boolean grip(ServerPlayer p) { return KineticMoves.takes(p); }
    static List<FarHand> everyHand() { List<FarHand> out = new ArrayList<>(); for (ServerPlayer p : FarHands.owners()) out.addAll(FarHands.of(p)); return out; }

    // ---- How it's moved
    /** Let down, and nothing's broken. */
    static void gently(ServerPlayer p, Entity e) {
        setVelocity(e, Vec3.ZERO);
        e.resetFallDistance();
        if (e instanceof LivingEntity t && Allies.allied(p, t)) t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false));
    }
    static Vec3 safeVelocity(Entity e, Vec3 wanted) { return SpeedService.swept(e, wanted).subtract(e.position()); }
    /** Whoever's moved leaves whatever they were riding, or it would hold them where they were. */
    private static void unseat(Entity e) { if (e instanceof LivingEntity && e.isPassenger() && !EntityCarryService.isBeingCarried(e)) e.stopRiding(); }
    static void teleport(Entity e, Vec3 at) {
        unseat(e);
        if (e instanceof ServerPlayer p) p.teleportTo(p.serverLevel(), at.x, at.y, at.z, p.getYRot(), p.getXRot());
        else e.teleportTo(at.x, at.y, at.z);
    }
    public static void setVelocity(Entity e, Vec3 velocity) {
        unseat(e);
        boolean changed = e.getDeltaMovement().distanceToSqr(velocity) > .0001;
        e.setDeltaMovement(velocity);
        e.hurtMarked = true;
        if (e instanceof ServerPlayer p && (changed || velocity.lengthSqr() > .0001 || p.tickCount % 5 == 0)) p.connection.send(new ClientboundSetEntityMotionPacket(p));
        else if (!(e instanceof LivingEntity) && e.level() instanceof ServerLevel level && changed) level.getChunkSource().broadcastAndSend(e, new ClientboundSetEntityMotionPacket(e));
        if (e instanceof Mob) e.setOnGround(false);
    }
    /** Up there because a hand's under it, or not any more. */
    static void floats(Entity e, boolean on) {
        e.setNoGravity(on);
        if (on) e.getPersistentData().putBoolean(FLOATS, true); else e.getPersistentData().remove(FLOATS);
    }
    /** The middle of whoever's under the crosshair, or else where their look meets something: a hand's off to one side, so it can't just go straight on. */
    static Vec3 aimAt(ServerPlayer p, double range, Entity except) {
        LivingEntity t = Targeting.livingEntityInRange(p, range, ClipContext.Fluid.NONE, o -> o != except && Casts.foe(p, o) && FarHands.on(o) == null);
        return t != null ? Casts.centre(t) : StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), range);
    }
    static Vec3 aim(ServerPlayer p, double range) { return aimAt(p, range, null); }
    /** {@code caster} is whose visible hand the drawing sets off from, or -1. */
    static void show(ServerLevel level, Piece piece, Vec3 from, Vec3 to, float scale, Entity on, int caster) { SetPiecePayload.sendSeeded(level, piece, from, to, scale, on, 0, caster); }

    /** The awakening's last beat: an open palm, and everything in front of them goes. */
    public static void awaken(ServerPlayer p) {
        KineticMoves.palm(p, 3);
        KineticMoves.sound(p, p.position(), SoundEvents.WIND_CHARGE_BURST.value(), 1.1F, .55F);
    }

    // ---- The clock
    public static void tick(MinecraftServer server) {
        List<ServerPlayer> about = server.getPlayerList().getPlayers();
        for (ServerPlayer p : about) if (authorized(p) && !p.isSpectator()) { FarHands.pair(p); KineticSkills.looks(p); }
        for (ServerPlayer p : FarHands.owners()) if (KineticMoves.mine(p)) { Caught.stillAir(p); if (Caught.up(p)) KineticHidden.fives(p, about); }
        Fingers.FINGERS.tick(server);
        FarHands.tick();
        Flung.tick();
        KineticTravel.tick();
    }
    @SubscribeEvent public static void tickEvent(ServerTickEvent.Post event) { tick(event.getServer()); }

    // ---- What happens to them
    @SubscribeEvent public static void fall(LivingFallEvent event) {
        LivingEntity who = event.getEntity();
        // What a hand drove into the ground has had all of that already.
        if (Flung.driven(who)) { event.setDamageMultiplier(0); return; }
        if (event.getDamageMultiplier() <= 0 || event.getDistance() < KineticGeometry.CATCH_FALL || !(who.level() instanceof ServerLevel level)) return;
        if (KineticTravel.catchFall(who, event.getDistance(), level.getEntitiesOfClass(ServerPlayer.class, who.getBoundingBox().inflate(KineticGeometry.CATCH_REACH)))) event.setDamageMultiplier(0);
    }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void defense(LivingIncomingDamageEvent event) {
        // Nobody hits anybody with both hands in the air.
        if (event.getSource().isDirect() && KineticSkills.raised(event.getSource().getEntity()) && event.getSource().getEntity() != event.getEntity()) { event.setCanceled(true); return; }
        if (Wields.blocks(event.getEntity(), event.getSource(), event.getAmount())) event.setCanceled(true);
    }
    @SubscribeEvent public static void struck(LivingDamageEvent.Post event) { if (event.getEntity() instanceof ServerPlayer p && authorized(p)) FarHands.struck(p, event.getNewDamage()); }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void broke(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer p && authorized(p)) BusyHands.broke(p, event.getPos(), event.getState());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void tilled(BlockEvent.BlockToolModificationEvent event) {
        if (!event.isSimulated() && event.getItemAbility() == ItemAbilities.HOE_TILL && event.getPlayer() instanceof ServerPlayer p && authorized(p) && event.getFinalState() != event.getState()) BusyHands.tilled(p, event.getPos(), event.getFinalState());
    }
    @SubscribeEvent public static void joined(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.loadedFromDisk() && event.getEntity().getPersistentData().contains(FLOATS)) floats(event.getEntity(), false);
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        FarHands.giveBack(p);
        if (p.getAbilities().getFlyingSpeed() == KineticGeometry.LEVITATE_SPEED) { p.getAbilities().setFlyingSpeed(.05F); p.onUpdateAbilities(); }
    }

    /** They let go of everything, and everybody, at once. */
    public static void stopAll(ServerPlayer p) {
        Casts.forget(p, ModAbilities.TELEKINESIS_ID);
        Flung.forget(p); Claps.forget(p); KineticTravel.forget(p); KineticSkills.forget(p); KineticHidden.forget(p);
        Fingers.FINGERS.forget(p);
        FarHands.forget(p);
        ArmPosePayload.clear(p);
    }
    private static void gone(net.minecraft.world.entity.player.Player who) { if (who instanceof ServerPlayer p && (authorized(p) || !FarHands.of(p).isEmpty())) stopAll(p); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { gone(event.getEntity()); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { gone(event.getEntity()); }
    @SubscribeEvent public static void death(LivingDeathEvent event) { if (event.getEntity() instanceof ServerPlayer p) gone(p); }
    public static void clear() {
        for (ServerPlayer p : FarHands.owners()) stopAll(p);
        FarHands.clear(); Flung.clear(); Claps.clear(); KineticTravel.clear(); KineticTravel.clearCatches(); KineticSkills.clear(); KineticHidden.clear();
        Fingers.FINGERS.clear();
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { clear(); }
}
