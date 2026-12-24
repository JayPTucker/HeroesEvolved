package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.capture.Downed;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.jayptucker.heroesevolved.helix.EclipseArmour;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.Burning;
import com.jayptucker.heroesevolved.regeneration.BodyService;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.electro.ElectroGeometry.*;

/** The tree: the actives that aren't classes of their own, and the passives that wait for something to happen. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ElectroNodes {
    /** Lightning Rod: how long it stands, and how far off it takes a shot from. */
    static final int ROD_STAYS = 160;
    static final double ROD_REACH = 16, SUBSTATION = 200;
    private static final int LIT = 200, SPARE_FUSE_WAIT = 6000, HEART_STOPS = 40;
    private static final ResourceLocation SPARE_FUSE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "electrokinesis_spare_fuse");
    private static final String BATTERY = "heroesevolved_substation";

    private record Rod(ServerPlayer owner, ServerLevel level, Vec3 foot, long until) { Vec3 tip() { return foot.add(0, 2.1, 0); } }
    /** A friend a closed circuit lit up: the next blow they land carries a spark, and {@code owner}'s line runs on to it. */
    private record Lit(ServerPlayer owner, LivingEntity body, long until) {}
    private record Stopped(ServerPlayer p, long starts) {}

    private static final List<Rod> RODS = new ArrayList<>();
    private static final Map<UUID, Lit> LIGHTS = new HashMap<>();
    private static final List<Stopped> HEARTS = new ArrayList<>();

    private ElectroNodes() {}

    private static BlockHitResult aimed(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition();
        return p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(reach)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
    }

    static boolean canUse(ServerPlayer p, String id) {
        if (p.isSpectator() || !ElectroMoves.free(p)) return false;
        return switch (id) {
            case "opposites_attract" -> OppositesAttract.canUse(p);
            case "circuit_breaker" -> CircuitBreaker.canUse(p);
            case "blackout" -> true;
            case "kill_switch" -> {
                BlockHitResult at = aimed(p, 24);
                if (at.getType() == HitResult.Type.BLOCK && GridDisruption.isMachine(p.level(), at.getBlockPos())) yield true;
                ElectroMoves.say(p, "electro.heroesevolved.no_machine"); yield false;
            }
            case "jump_start" -> { if (dead(p) != null || machine(p) != null) yield true; ElectroMoves.say(p, "electro.heroesevolved.nothing_dead"); yield false; }
            default -> true;
        };
    }

    static boolean activate(ServerPlayer p, String id) {
        int tier = Math.max(1, com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(p, ModAbilities.ELECTROKINESIS_ID));
        return switch (id) {
            case "opposites_attract" -> OppositesAttract.start(p, tier);
            case "circuit_breaker" -> CircuitBreaker.close(p, tier);
            case "blackout" -> BlackoutService.activate(p, tier);
            case "kill_switch" -> kill(p);
            case "lightning_rod" -> rod(p);
            case "jump_start" -> jump(p);
            default -> false;
        };
    }

    // ---- Grid

    private static boolean kill(ServerPlayer p) {
        BlockHitResult at = aimed(p, 24);
        if (at.getType() != HitResult.Type.BLOCK || !ElectroMachines.kill(p, at.getBlockPos())) return false;
        ElectroMoves.pose(p, ArmPose.ELECTRO_POINT, 12);
        ElectroMoves.show(p, Piece.ELECTRO_ARC, ElectroMoves.hand(p), at.getLocation(), .8, p);
        return true;
    }

    /** Whoever is down, or has a blown fuse, under their hands. */
    private static LivingEntity dead(ServerPlayer p) {
        for (LivingEntity t : Casts.friends(p, p.position(), 4, false)) if (t instanceof ServerPlayer friend && Casts.centre(friend).subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()) > .5
                && (BodyService.isDowned(friend) || Downed.downed(friend) && !FrozenCityFight.kneeling(friend) || Rungs.RUNGS.spent(friend))) return friend;
        return null;
    }
    private static BlockPos machine(ServerPlayer p) {
        BlockHitResult at = aimed(p, 5);
        return at.getType() == HitResult.Type.BLOCK && GridDisruption.isMachine(p.level(), at.getBlockPos()) ? at.getBlockPos() : null;
    }

    /** Gets a friend who is down back on their feet; false when they weren't down. */
    static boolean raise(ServerPlayer p, ServerPlayer other) {
        boolean up = BodyService.revive(other);
        if (Downed.downed(other) && !FrozenCityFight.kneeling(other)) { Downed.revive(other, p); up = true; }
        return up;
    }

    /** Both hands on them, a breath, and the jolt. */
    private static boolean jump(ServerPlayer p) {
        ElectroMoves.pose(p, ArmPose.ELECTRO_JUMP, 20);
        ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_POWER_UP.get(), .8F, 1.3F);
        LivingEntity friend = dead(p);
        BlockPos block = friend == null ? machine(p) : null;
        ElectroMoves.later(p, 9, () -> {
            Vec3 hand = ElectroMoves.hand(p);
            if (friend instanceof ServerPlayer other && other.isAlive() && other.level() == p.level() && other.distanceToSqr(p) < 36) {
                Vec3 c = Casts.centre(other);
                ElectroMoves.show(p, Piece.ELECTRO_ARC, hand, c, 1.4, null);
                ElectroMoves.show(p, Piece.ELECTRO_JUMP, other.position(), c, 1, other);
                if (raise(p, other)) StyleOps.heal(other, 6);
                Rungs.RUNGS.jumpStart(other);
                other.setDeltaMovement(other.getDeltaMovement().add(0, .32, 0)); other.hurtMarked = true;
                ElectroMoves.sound(p, c, ModSounds.ELECTRO_BOLT.get(), .9F, 1.1F);
            } else if (block != null && p.serverLevel().hasChunkAt(block)) {
                GridDisruption.wake(p, p.serverLevel(), block);
                GridDisruption.charge(p, p.serverLevel(), block, RF_MOST / 2);
                ElectroMoves.show(p, Piece.ELECTRO_ARC, hand, Vec3.atCenterOf(block), 1.4, null);
                ElectroMoves.show(p, Piece.ELECTRO_DEVICE, Vec3.atCenterOf(block), Vec3.atCenterOf(block), 1, null);
                ElectroMoves.sound(p, Vec3.atCenterOf(block), ModSounds.ELECTRO_POWER_UP.get(), .9F, 1);
            }
        });
        return true;
    }

    /** A block on the line was worked by the circuit closing: what switches, switches. */
    static void work(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return;
        BlockState state = level.getBlockState(pos);
        if (ElectroMachines.isControl(state) || ElectroMoves.has(p, "remote_hand") && Conduction.conductive(state)) ElectroMachines.toggle(p, level, pos, Vec3.atCenterOf(pos).add(0, .53, 0));
        if (!WorldMutationPolicy.mayAffect(p, level, pos)) return;
        if (state.getBlock() instanceof LightningRodBlock rod) rod.onLightningStrike(state, level, pos);
        else if (state.getBlock() instanceof RedstoneLampBlock) level.setBlock(pos, state.cycle(RedstoneLampBlock.LIT), 2);
        else if (state.getBlock() instanceof PoweredRailBlock) level.setBlock(pos, state.cycle(PoweredRailBlock.POWERED), 2);
        ElectroMoves.show(p, Piece.ELECTRO_DEVICE, Vec3.atCenterOf(pos), Vec3.atCenterOf(pos), 1, null);
    }

    /** They have put a hand on something: a battery is remembered, for Substation. */
    static void touched(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof LightningRodBlock || GridDisruption.storages(level, pos, state, level.getBlockEntity(pos)).stream().noneMatch(IEnergyStorage::canExtract)) return;
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG), at = new CompoundTag();
        at.putLong("at", pos.asLong()); at.putString("in", level.dimension().location().toString());
        kept.put(BATTERY, at);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        if (ElectroMoves.has(p, "substation")) ElectroMoves.say(p, "electro.heroesevolved.substation");
    }
    /** The battery that is always on the line, wherever they stand within {@link #SUBSTATION} blocks of it; or null. */
    static BlockPos substation(ServerPlayer p) {
        if (!ElectroMoves.has(p, "substation")) return null;
        CompoundTag at = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(BATTERY);
        if (!at.contains("at") || !at.getString("in").equals(p.level().dimension().location().toString())) return null;
        BlockPos pos = BlockPos.of(at.getLong("at"));
        if (pos.distSqr(p.blockPosition()) > SUBSTATION * SUBSTATION) return null;
        p.serverLevel().getChunk(pos);
        return pos;
    }

    // ---- What people wear

    private static List<ItemStack> worn(LivingEntity t, boolean hands) {
        List<ItemStack> out = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) if (hands || slot.isArmor()) { ItemStack stack = t.getItemBySlot(slot); if (!stack.isEmpty()) out.add(stack); }
        return out;
    }
    /** Drink It: whatever armour of {@code t}'s runs on a charge goes flat (never harmed). Returns the stamina in it. */
    static double emptySuit(ServerPlayer p, LivingEntity t) {
        double got = 0;
        for (ItemStack stack : worn(t, false)) try {
            if (EclipseArmour.is(stack)) { got += 8.0 * EclipseArmour.charge(stack) / Math.max(1, EclipseArmour.capacity(stack)); EclipseArmour.set(stack, 0); continue; }
            IEnergyStorage energy = stack.getCapability(Capabilities.EnergyStorage.ITEM);
            if (energy == null || energy.getEnergyStored() <= 0) continue;
            got += Math.min(8, energy.getEnergyStored() / 25_000.0);
            Burning.discharge(stack, 0);
        } catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("Couldn't drink the charge out of {}", stack, broken); }
        if (got > 0) ElectroGeometry.show(p.serverLevel(), Piece.ELECTRO_SIPHON, Casts.centre(t), chest(p.position()), 1, p);
        return Math.min(16, got);
    }
    /** Puts {@code share} of what it can hold into everything {@code t} wears or holds that runs on a charge. Whether any took it. */
    static boolean fillSuit(LivingEntity t, double share) {
        boolean took = false;
        for (ItemStack stack : worn(t, true)) try {
            if (EclipseArmour.is(stack)) {
                int now = EclipseArmour.charge(stack), full = EclipseArmour.capacity(stack);
                if (now < full) { EclipseArmour.set(stack, Math.min(full, now + Math.max(1, (int) (full * share)))); took = true; }
                continue;
            }
            IEnergyStorage energy = stack.getCapability(Capabilities.EnergyStorage.ITEM);
            if (energy != null && energy.canReceive()) took |= energy.receiveEnergy(Math.max(1, (int) Math.min(200_000, energy.getMaxEnergyStored() * share)), false) > 0;
        } catch (RuntimeException broken) { HeroesEvolved.LOGGER.debug("Couldn't charge {}", stack, broken); }
        return took;
    }

    // ---- Groundkeeper

    private static boolean rod(ServerPlayer p) {
        BlockHitResult hit = aimed(p, ROD_REACH);
        Vec3 at = ElectroService.ground(p.serverLevel(), hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.3)) : hit.getLocation(), .5, 12);
        ElectroMoves.pose(p, ArmPose.ELECTRO_CAST, 12);
        ElectroMoves.show(p, Piece.ELECTRO_ROD, at, ElectroMoves.hand(p), 1, null);
        ElectroMoves.sound(p, at, SoundEvents.TRIDENT_THROW.value(), .8F, 1.2F);
        ElectroMoves.after(p, 8, () -> {
            RODS.removeIf(r -> r.owner == p);
            RODS.add(new Rod(p, p.serverLevel(), at, p.serverLevel().getGameTime() + ROD_STAYS));
            ElectroMoves.sound(p, at, SoundEvents.TRIDENT_HIT_GROUND, 1, .8F);
        });
        return true;
    }
    static int rods(ServerPlayer p) { return (int) RODS.stream().filter(r -> r.owner == p).count(); }

    /** Every shot in reach of a rod goes to the rod, whoever loosed it. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void shot(EntityTickEvent.Pre event) {
        if (RODS.isEmpty() || !(event.getEntity() instanceof Projectile shot) || !(shot.level() instanceof ServerLevel level) || shot.isRemoved()) return;
        Vec3 v = shot.getDeltaMovement();
        if (v.lengthSqr() < .01) return;
        for (Rod rod : RODS) {
            Vec3 to = rod.tip().subtract(shot.position());
            double far = to.length();
            if (rod.level != level || far > ROD_REACH || !ElectroService.visible(rod.owner, shot.position(), rod.tip())) continue;
            if (far < Math.max(1, v.length())) {
                ElectroMoves.show(rod.owner, Piece.ELECTRO_ARC, shot.position(), rod.tip(), .7, null);
                ElectroMoves.show(rod.owner, Piece.ELECTRO_PULSE, rod.tip(), rod.tip(), .7, null);
                ElectroMoves.sound(rod.owner, rod.tip(), ModSounds.ELECTRO_ZAP.get(), .8F, 1.2F);
                shot.discard();
                event.setCanceled(true);
                return;
            }
            shot.setDeltaMovement(v.normalize().scale(.35).add(to.scale(1 / far)).normalize().scale(v.length()));
            shot.hurtMarked = true;
            return;
        }
    }
    /** A bolt out of the sky, too. */
    @SubscribeEvent
    public static void lightning(EntityJoinLevelEvent event) {
        if (RODS.isEmpty() || !(event.getEntity() instanceof LightningBolt bolt)) return;
        for (Rod rod : RODS) if (rod.level == event.getLevel() && rod.foot.distanceToSqr(bolt.position()) < 48 * 48) { bolt.moveTo(rod.foot); bolt.setVisualOnly(true); return; }
    }

    /** Spare Fuse: what would have killed them blows the fuse. Everything goes dark, and two seconds on the heart starts again. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void spareFuse(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !NewPowers.wields(p, ModAbilities.ELECTROKINESIS_ID) || !ElectroMoves.has(p, "spare_fuse") || CooldownService.isOnCooldown(p, SPARE_FUSE)) return;
        event.setCanceled(true);
        CooldownService.startCooldown(p, SPARE_FUSE, SPARE_FUSE_WAIT);
        p.setHealth(1);
        p.clearFire();
        Rungs.RUNGS.blow(p, HEART_STOPS);
        HEARTS.add(new Stopped(p, p.serverLevel().getGameTime() + HEART_STOPS));
        for (var effect : List.of(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, HEART_STOPS, 4, false, false), new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, HEART_STOPS, 6, false, false))) p.addEffect(effect);
        ElectroMoves.pose(p, ArmPose.ELECTRO_KEEP, HEART_STOPS);
        ElectroMoves.show(p, Piece.ELECTRO_FUSE, p.position(), p.position().add(0, 1, 0), 1.4, p);
        ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_POWER_DOWN.get(), 1.4F, .75F);
        GridDisruption.brownout(p.serverLevel(), p.blockPosition(), 8, HEART_STOPS);
        ScreenTintPayload.send(p, 0xE0000008, HEART_STOPS, ScreenTintPayload.Style.VIGNETTE);
        ElectroMoves.say(p, "electro.heroesevolved.spare_fuse");
    }

    // ---- Friends on the line

    /** A friend on a line that closed: the next blow they land carries a spark, and brings whoever it lands on on to it. */
    static void light(ServerPlayer owner, LivingEntity friend) {
        if (!friend.isAlive()) return;
        LIGHTS.put(friend.getUUID(), new Lit(owner, friend, owner.serverLevel().getGameTime() + LIT));
        ElectroMoves.show(owner, Piece.ELECTRO_JUMP, friend.position(), Casts.centre(friend), .7, friend);
    }
    public static boolean lit(LivingEntity friend) { return LIGHTS.containsKey(friend.getUUID()); }

    @SubscribeEvent
    public static void friendStrikes(LivingIncomingDamageEvent event) {
        if (LIGHTS.isEmpty() || event.getAmount() <= 0 || !(event.getSource().getEntity() instanceof LivingEntity friend) || friend == event.getEntity()) return;
        Lit lit = LIGHTS.get(friend.getUUID());
        if (lit == null || !StyleHits.hostile(lit.owner, event.getEntity()) || lit.owner.level() != friend.level()) return;
        LIGHTS.remove(friend.getUUID());
        event.setAmount(event.getAmount() + ElectroMoves.damage(lit.owner, BOLT));
        ElectroMoves.show(lit.owner, Piece.ELECTRO_ARC, Casts.centre(friend), Casts.centre(event.getEntity()), 1.2, null);
        ElectroMoves.sound(lit.owner, event.getEntity().position(), ModSounds.ELECTRO_ZAP.get(), .9F, 1);
        Circuit.link(lit.owner, event.getEntity(), 1, false);
    }

    // ---- The world ticking

    static void tick(MinecraftServer server) {
        RODS.removeIf(r -> r.level.getGameTime() > r.until || !r.owner.isAlive() || r.owner.level() != r.level);
        LIGHTS.values().removeIf(l -> !l.body.isAlive() || l.owner.serverLevel().getGameTime() > l.until);
        long now = server.overworld().getGameTime();
        for (Stopped heart : List.copyOf(HEARTS)) {
            ServerPlayer p = heart.p;
            if (p.isAlive() && p.serverLevel().getGameTime() < heart.starts) continue;
            HEARTS.remove(heart);
            if (!p.isAlive()) continue;
            p.setHealth(Math.max(p.getHealth(), p.getMaxHealth() * .4F));
            Rungs.RUNGS.jumpStart(p);
            ElectroMoves.show(p, Piece.ELECTRO_JUMP, p.position(), p.position().add(0, 1, 0), 1.3, p);
            ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_BOLT.get(), 1, 1);
            ElectroMoves.pose(p, ArmPose.ELECTRO_RELEASE, 14);
        }
        if (now % 20 != 0) return;
        for (var pool : Rungs.RUNGS.pools()) {
            ServerPlayer p = pool.player;
            // Trickle Charge: while a line is open, whatever friends near wear fills a hundredth at a time.
            if (Circuit.open(p) && ElectroMoves.has(p, "trickle_charge")) for (LivingEntity friend : Casts.friends(p, p.position(), 8, true))
                if (fillSuit(friend, .01) && now % 60 == 0) ElectroMoves.show(p, Piece.ELECTRO_ARC, ElectroMoves.hand(p), Casts.centre(friend), .4, null);
            RodToRod.remember(p);
        }
    }

    static void forget(ServerPlayer p) { RODS.removeIf(r -> r.owner == p); LIGHTS.values().removeIf(l -> l.owner == p); HEARTS.removeIf(h -> h.p == p); }
    static void clear() { RODS.clear(); LIGHTS.clear(); HEARTS.clear(); }
}
