package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Matter Assembly: put two together, and it's a third thing. There are five pieces ({@link BitKind}), one to a key ({@link AssemblyMoves}),
 * and ten machines, one for every two of them ({@link MachineKind}). {@link Works} keeps what's standing, {@link Loose} and
 * {@link Machines} say what it does, {@link Shards} are the blades in the air, {@link Builds} and {@link Bridges} what's made of blocks,
 * and {@link BigMachine} what all of it makes together. This is the clock they run on, the tree's keys, and what happens to the body of
 * whoever has it.
 *
 * <p>Nothing here ever breaks a block of anybody's but a tree's ({@link Machines}), leaves one behind, or goes where its owner couldn't
 * build: plates are leased ({@link AssemblyTerrain}), and everything else is a place and a drawing.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MatterAssemblyService {
    /** The valve's rest, how often a second foundation holds, and how long that shelter stands. */
    static final int VALVE = 40, FOUNDATION = 1200, STANDS = 160;
    private static final Map<UUID, Long> VALVES = new HashMap<>(), FOUNDATIONS = new HashMap<>();

    private MatterAssemblyService() {}

    public static boolean authorized(ServerPlayer p) {
        return PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getValue().isUnlocked() && e.getKey().equals(ModAbilities.MATTER_ASSEMBLY_ID)).isPresent() || MimicryService.isBorrowingMatterAssembly(p);
    }
    static boolean valid(ServerPlayer p, ServerLevel level) { return !p.isRemoved() && p.serverLevel() == level && PowerRules.canAct(p) && authorized(p); }

    // ---- The tree's keys
    private static String canonical(String mechanic) {
        return switch (mechanic) {
            // The node kept Faultline's id when it became Kaleidoscope.
            case "faultline", "matter_assembly_faultline" -> "kaleidoscope";
            default -> mechanic.startsWith("matter_assembly_") ? mechanic.substring(16) : mechanic;
        };
    }
    private static String node(String action) { return "matter_assembly_" + (action.equals("kaleidoscope") ? "faultline" : action); }

    public static boolean canUse(AbilityUseContext c, String mechanic) {
        ServerPlayer p = c.player();
        String action = canonical(mechanic);
        if (!valid(p, p.serverLevel()) || !c.abilityId().equals(ModAbilities.MATTER_ASSEMBLY_ID) || !AssemblySkills.has(p, node(action))) return false;
        if (BigMachine.of(p) != null || AssemblyMoves.busy(p)) return false;
        if (Chips.CHIPS.spent(p)) return AssemblyMoves.refuse(p, "assembly.heroesevolved.empty");
        return switch (action) {
            case "switchback", "shelter", "cradle" -> Builds.building(p) < 3 && !Builds.busy(p);
            case "drawbridge" -> Bridges.crossing(p) || !Builds.busy(p);
            case "scattershot" -> Shards.room(p, 5);
            case "kaleidoscope" -> Kaleidoscope.can(p);
            case "threshold" -> Bridges.canDoor(p);
            case "flat_pack" -> AssemblySkills.canPack(p);
            case "from_the_drawings" -> AssemblySkills.canDraw(p);
            // One wall falling, and one disc in the air, at a time (the disc's called home by pressing again: followUp).
            case "felled_span" -> !FelledSpan.running(p);
            case "round_trip" -> !RoundTrip.out(p);
            case "breakaway" -> true;
            default -> false;
        };
    }
    public static boolean activate(AbilityUseContext c, String mechanic) {
        ServerPlayer p = c.player();
        String action = canonical(mechanic);
        if (!AssemblySkills.has(p, node(action))) return false;
        return switch (action) {
            case "switchback" -> Bridges.stairs(p);
            case "drawbridge" -> Bridges.drawbridge(p);
            case "shelter" -> Bridges.hut(p);
            case "cradle" -> Bridges.cradle(p);
            case "threshold" -> Bridges.door(p);
            case "scattershot" -> AssemblySkills.scatter(p);
            case "kaleidoscope" -> Kaleidoscope.cast(p);
            case "flat_pack" -> AssemblySkills.pack(p);
            case "from_the_drawings" -> AssemblySkills.draw(p);
            case "felled_span" -> FelledSpan.cast(p, c.abilityLevel());
            case "round_trip" -> RoundTrip.cast(p, c.abilityLevel());
            case "breakaway" -> Breakaway.cast(p, c.abilityLevel());
            default -> false;
        };
    }
    /** A second press while a move is still out: Round Trip's disc turns, and flies home. Nothing's spent. */
    public static boolean followUp(AbilityUseContext c, String mechanic) { return canonical(mechanic).equals("round_trip") && RoundTrip.recall(c.player()); }

    // ---- Who
    static boolean canHarm(ServerPlayer p, LivingEntity target) {
        if (target == p || !target.isAlive() || target.isSpectator() || Allies.shielded(p, target)) return false;
        if (target instanceof Player other && (other.isCreative() || !p.server.isPvpAllowed() || !p.canHarmPlayer(other))) return false;
        return !(target instanceof TamableAnimal pet && pet.isOwnedBy(p));
    }
    public static List<BlockPos> cells(ServerPlayer p) { return AssemblyTerrain.get(p.serverLevel()).owned(p); }
    /** One free blade from {@code from} along {@code direction} (Monument's reward). */
    public static void launch(ServerPlayer p, Vec3 from, Vec3 direction, float damage) { Shards.throwOne(p, from, direction, damage); }

    /** Everything they've got out comes home. */
    public static boolean dismantle(ServerPlayer p) {
        if (!valid(p, p.serverLevel())) return false;
        List<BlockPos> cells = cells(p);
        boolean had = Works.takeApart(p) > 0 | !cells.isEmpty() | Builds.pending(p) > 0;
        // A wall still standing, a disc in the air and plates on a friend all come home too.
        had |= FelledSpan.cancel(p) | RoundTrip.callHome(p) | Breakaway.release(p);
        Builds.forget(p); Bridges.forget(p); Kaleidoscope.forget(p);
        Builds.collapse(p, p.serverLevel(), cells(p), true);
        if (had) AssemblyMoves.pose(p, ArmPose.MATTER_CALL, 10);
        return had;
    }

    /** The awakening's last beat: everything round them comes together at once, and a ring of it throws whoever's near back. */
    public static void awaken(ServerPlayer p) {
        Vec3 at = p.position().add(0, 1, 0);
        AssemblyMoves.show(p, Piece.MATTER_BOUNCE, p.position().add(0, .1, 0), p.position().add(0, 1, 0), 5, null);
        for (LivingEntity t : Shards.enemies(p, p.position(), 7)) if (Shards.visible(p, at, t)) StyleHits.away(t, p.position(), AssemblyMoves.forward(p), 1.4, .3);
        Matter.fill(p);
        AssemblyMoves.sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, 1.1F, .6F);
    }

    /** A course of the walls round a place, {@code y} up, for eight seconds: what the first one of them they ever make turns into. Free. */
    public static void room(ServerPlayer p, BlockPos middle, int y) {
        List<BlockPos> cells = new java.util.ArrayList<>();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (Math.max(Math.abs(x), Math.abs(z)) == 2) cells.add(middle.offset(x, y, z));
        Builds.emergency(p, cells, 160);
    }
    /** A floor under somebody who's falling, for twelve. Free. */
    public static void landing(ServerPlayer p, BlockPos under) {
        List<BlockPos> cells = new java.util.ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) cells.add(under.offset(x, 0, z));
        Builds.emergency(p, cells, 240);
    }

    // ---- The clock
    public static void tick(MinecraftServer server) {
        Chips.CHIPS.tick(server);
        Builds.tick(server);
        Works.tick(server);
        AssemblyPartners.tick();
        AssemblySkills.tick(server);
        BigMachine.tick();
        FelledSpan.tick(); RoundTrip.tick(); Breakaway.tick(); Bridges.tick(); Kaleidoscope.tick(); Throws.tick();
        Shards.tick();
        if (server.getTickCount() % 40 == 0) Throws.prune(server.overworld().getGameTime());
    }
    @SubscribeEvent public static void tickEvent(ServerTickEvent.Post event) { tick(event.getServer()); }
    @SubscribeEvent public static void chunkLoaded(net.neoforged.neoforge.event.level.ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk chunk) AssemblyTerrain.recoverChunk(level, chunk);
    }

    // ---- What happens to them
    /** A friend a spring threw lands softly, and with Load-Bearing so do they, on anything they've built. */
    @SubscribeEvent public static void fall(LivingFallEvent event) {
        LivingEntity who = event.getEntity();
        if (Throws.cushioned(who)) { event.setDistance(0); event.setDamageMultiplier(0); return; }
        if (!(who instanceof ServerPlayer p) || !valid(p, p.serverLevel()) || !AssemblySkills.has(p, AssemblySkills.LOAD_BEARING)) return;
        boolean built = AssemblyTerrain.get(p.serverLevel()).owned(p.serverLevel(), p.blockPosition().below(), p.getUUID()) || Works.of(p).stream().anyMatch(w -> w.level == p.level() && !w.folded && w.far(p.position()) < 1.3);
        if (built) { event.setDistance(0); event.setDamageMultiplier(0); }
    }
    @SubscribeEvent public static void defense(LivingIncomingDamageEvent event) {
        if (event.getAmount() <= 0) return;
        float harder = Throws.harder(event.getEntity());
        if (harder != 1) event.setAmount(event.getAmount() * harder);
        if (!(event.getEntity() instanceof ServerPlayer p) || !valid(p, p.serverLevel())) return;
        if (BigMachine.of(p) != null && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setAmount(event.getAmount() * (1 - BigMachine.SHELL));
        if (AssemblyMoves.Knows.blow(p, event.getSource().getEntity())) event.setAmount(event.getAmount() * .5F);
        long now = p.serverLevel().getGameTime();
        if (AssemblySkills.has(p, AssemblySkills.PRESSURE_VALVE) && event.getSource().getDirectEntity() instanceof LivingEntity by && canHarm(p, by) && by.distanceToSqr(p) < 16 && now >= VALVES.getOrDefault(p.getUUID(), -1000L)
                && (cells(p).stream().anyMatch(pos -> pos.distSqr(p.blockPosition()) <= 10) || Works.of(p).stream().anyMatch(w -> w.level == p.level() && !w.folded && !w.shoulder && w.at.distanceToSqr(p.position()) < 10))) {
            Vec3 away = by.position().subtract(p.position()).normalize();
            StyleHits.shove(by, by.getDeltaMovement().add(away.scale(1.3)).add(0, .2, 0));
            VALVES.put(p.getUUID(), now + VALVE);
            Vec3 face = p.getBoundingBox().getCenter().add(away.scale(.7));
            AssemblyMoves.show(p, Piece.MATTER_BOUNCE, face, face.add(away), 2, null);
        }
    }
    /** Armor and potion reductions are final here; absorption is applied immediately after this event. */
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void secondFoundation(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !valid(p, p.serverLevel())) return;
        long now = p.serverLevel().getGameTime();
        float healthDamage = Math.max(0, event.getNewDamage() - p.getAbsorptionAmount());
        if (healthDamage < p.getHealth() || !AssemblySkills.has(p, AssemblySkills.SECOND_FOUNDATION) || p.getHealth() <= 1 || now < FOUNDATIONS.getOrDefault(p.getUUID(), -1000L)) return;
        // It's free: it must never fail to save them for want of Matter.
        if (Builds.emergency(p, Bridges.shelter(p), STANDS).size() < 4) return;
        event.setNewDamage(Math.max(0, p.getHealth() + p.getAbsorptionAmount() - 1));
        FOUNDATIONS.put(p.getUUID(), now + FOUNDATION);
        AssemblyMoves.show(p, Piece.MATTER_BOUNCE, p.getBoundingBox().getCenter(), p.position().add(0, 3, 0), 3, null);
    }

    // ---- What happens to what they've built
    /** A hand on a plate, which is real blocks: its owner's knocks on it or takes it apart, and nobody has to mine their own. */
    @SubscribeEvent public static void knock(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !authorized(p)) return;
        Work w = Works.plateAt(p, event.getPos());
        if (w == null) return;
        if (Works.hand(p, w)) event.setCanceled(true);
    }
    @SubscribeEvent public static void blast(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) Works.blast(level, event.getExplosion().center(), event.getExplosion().radius() * 1.4);
    }

    public static void forget(ServerPlayer p) {
        Casts.forget(p, ModAbilities.MATTER_ASSEMBLY_ID);
        Works.forget(p); Builds.forget(p); Shards.forget(p); Bridges.forget(p); Kaleidoscope.forget(p); Throws.forget(p); AssemblyPartners.forget(p); AssemblySkills.forget(p);
        FelledSpan.forget(p); RoundTrip.forget(p); Breakaway.forget(p);
        VALVES.remove(p.getUUID());
        for (ServerLevel level : p.server.getAllLevels()) AssemblyTerrain.get(level).clearOwner(level, p.getUUID());
        Chips.CHIPS.forget(p);
        Wheels.quick(p, false);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void death(LivingDeathEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) {
        for (ServerPlayer p : List.copyOf(event.getServer().getPlayerList().getPlayers())) forget(p);
        VALVES.clear(); FOUNDATIONS.clear();
        Works.clear(); Builds.clear(); Shards.clear(); Bridges.clear(); Kaleidoscope.clear(); Throws.clear(); AssemblyPartners.clear(); AssemblySkills.clear(); Machines.clear(); Lift.clear(); BigMachine.clear();
        FelledSpan.clear(); RoundTrip.clear(); Breakaway.clear();
        Chips.CHIPS.clear();
    }
}
