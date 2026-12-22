package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.radio.BandChatter;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The salvage race (December 2026): a great meteor that comes down in the wild, on dry ground, draws a Company recovery
 * team. A minute after it lands ({@link #DELAY}) three agents and two drones come over the rise, walk to the crater and
 * dig its Helixite out ({@link #DIG_TICKS}, a bar for everyone near). Then one of them carries it away in his arms while
 * the others cover him.
 * <ul>
 *   <li><b>Get there first:</b> whatever Helixite is gone when they arrive, they can't take. They search, and go for
 *   anyone they see carrying it.</li>
 *   <li><b>Fight them off:</b> put every agent down and the crater is yours.</li>
 *   <li><b>Ambush the carrier on his way out:</b> he drops what he carries.</li>
 *   <li><b>Let them go:</b> the Company has the meteorite, and its next raid is one agent stronger
 *   ({@link CompanyAttention#salvaged}).</li>
 * </ul>
 * With nobody within {@link #WATCH} when they come, they take it unseen. An operation of the place, not of a player: its
 * subject is null. What the player sees: {@code docs/company-notices.md}, "The salvage race".
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Salvage extends CompanyOps.Op {
    /** The team arrives this long after it came down, and the band gives it away this long after that. */
    public static final int DELAY = 1200, LEAK = 200;
    /** How long they dig, and how long they search an emptied crater before they give up. */
    public static final int DIG_TICKS = 900, SEARCH_TICKS = 600;
    /** How long they have to walk out before the carrier is simply gone; how long to walk in. */
    public static final int LEAVE_TICKS = 900, COME_TICKS = 500;
    public static final int AGENTS = 3;
    /** They come from this far off; they arrive with someone this near to see it, or salvage it unseen. */
    public static final double FROM = 40, WATCH = 160;
    /** Anyone this near the crater while they come or dig is in their way; they see a carrier from this far. */
    public static final double GUARDING = 10, SEES = 24;
    /** The Helixite they take: meteorite in the crater within {@link #DIG_REACH} (and this far down), and pieces on the ground. */
    public static final int DIG_REACH = 6, DIG_DEPTH = 10, PICKUP = 10;
    /** Anyone who fought them, or walked off with the rock under their eyes, is noticed this much. */
    public static final float FOUGHT = 8, TOOK_IT = 6;

    public enum Stage { COMING, DIGGING, SEARCHING, LEAVING }

    private record Pending(ServerLevel level, Vec3 at, long due, String key) {}
    private static final List<Pending> PENDING = new ArrayList<>();
    private static int sequence;

    final Vec3 site;
    Vec3 from;
    Stage stage = Stage.COMING;
    int stageAge, dug;
    CompanyAgentEntity carrier;
    final List<ItemStack> haul = new ArrayList<>();
    final Set<UUID> fought = new HashSet<>(), sawTake = new HashSet<>();
    final ServerBossEvent bar = new ServerBossEvent(Component.literal("Company salvage"), BossEvent.BossBarColor.WHITE,
            BossEvent.BossBarOverlay.NOTCHED_10);
    boolean took;

    private Salvage(ServerLevel level, Vec3 site) {
        super(level, null);
        this.site = site;
    }

    @Override public CompanyOps.Kind kind() { return CompanyOps.Kind.SALVAGE; }
    public Stage stage() { return stage; }
    public Vec3 site() { return site; }
    public CompanyAgentEntity carrier() { return carrier; }
    public List<ItemStack> haul() { return List.copyOf(haul); }
    /** How far along the dig is, 0 to 1. */
    public float progress() { return Math.min(1, dug / (float) DIG_TICKS); }

    // ------------------------------------------------------------------
    // Coming
    // ------------------------------------------------------------------

    /**
     * A great meteor came down (or its heart fell) at {@code at} in the wild: a recovery team is on its way. In water, or
     * in a village, nobody comes (a village has its own story; the sea keeps what sinks).
     */
    public static void landed(ServerLevel level, Vec3 at) {
        if (level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) return;
        if (!com.jayptucker.heroesevolved.events.WorldEvent.COMPANY.on(level) || com.jayptucker.heroesevolved.meteor.Meteors.wet(level, at)) return;
        for (Pending p : PENDING) if (p.level == level && p.at.distanceToSqr(at) < 32 * 32) return;
        PENDING.add(new Pending(level, at, level.getGameTime() + DELAY, "salvage:" + (++sequence)));
    }

    /**
     * The crater of a team on its way within {@code reach} of {@code near}, taken off the wait so it can come now (admin);
     * null if none is.
     */
    public static Vec3 skipWait(ServerLevel level, Vec3 near, double reach) {
        for (Pending p : List.copyOf(PENDING))
            if (p.level == level && p.at.distanceToSqr(near) <= reach * reach) {
                PENDING.remove(p);
                VillageTickets.release(p.key);
                return p.at;
            }
        return null;
    }

    /** Recovery teams on their way (tests, admin). */
    public static int pending() { return PENDING.size(); }

    /** Every salvage under way. */
    public static List<Salvage> all() {
        List<Salvage> out = new ArrayList<>();
        for (CompanyOps.Op op : CompanyOps.all()) if (op instanceof Salvage s && !s.over()) out.add(s);
        return out;
    }

    /** Teams on the way are called back (admin, tests). Returns how many. */
    public static int clear() {
        int n = PENDING.size();
        for (Pending p : PENDING) VillageTickets.release(p.key);
        PENDING.clear();
        for (Salvage s : all()) { s.callOff(); n++; }
        return n;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        for (Pending p : List.copyOf(PENDING)) {
            if (p.level.getServer() != event.getServer()) continue;
            long now = p.level.getGameTime();
            if (now == p.due - DELAY + LEAK) leak(p.level, p.at);
            if (now < p.due) continue;
            BlockPos at = BlockPos.containing(p.at);
            if (!CompanyOps.ready(p.level, at)) {
                // Load the crater first; a team that can't get there within half a minute doesn't come.
                if (now > p.due + 600) { VillageTickets.release(p.key); PENDING.remove(p); }
                else VillageTickets.hold(p.level, at, p.key);
                continue;
            }
            PENDING.remove(p);
            boolean watched = p.level.players().stream()
                    .anyMatch(pl -> !pl.isSpectator() && pl.position().distanceToSqr(p.at) <= WATCH * WATCH);
            if (watched) start(p.level, p.at);
            else unseen(p.level, p.at);
            VillageTickets.release(p.key);
        }
    }

    /** The band gives the team away: everyone with a radio, and anyone near the crater. */
    private static void leak(ServerLevel level, Vec3 at) {
        List<ServerPlayer> near = level.players().stream().filter(p -> !p.isSpectator() && p.position().distanceToSqr(at) <= WATCH * WATCH).toList();
        Set<ServerPlayer> told = new java.util.LinkedHashSet<>(near);
        told.addAll(EmergencyBand.withRadio(level.players().stream().filter(p -> p.position().distanceToSqr(at) <= EmergencyBand.range() * (double) EmergencyBand.range()).toList()));
        Component c = Component.literal("On the emergency band, a calm voice that shouldn't be there: \"Recovery team to the impact site. "
                + "On the ground in fifty seconds.\" Then static.").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC);
        for (ServerPlayer p : told) p.sendSystemMessage(c);
        BandChatter.news(level, BlockPos.containing(at), "Something came down out past the hills, and now there are men in suits heading for it.", 12_000);
    }

    /** With nobody there to see, they dig it out and are gone. */
    private static void unseen(ServerLevel level, Vec3 at) {
        List<ItemStack> taken = take(level, at);
        if (taken.isEmpty()) return;
        CompanyAttention.salvaged(level.getServer());
        HeroesEvolved.LOGGER.info("The Company salvaged the meteorite at {} unseen", BlockPos.containing(at));
    }

    /** A recovery team at the crater at {@code site} now (the delay skipped: admin, tests); null if it can't come. */
    public static Salvage start(ServerLevel level, Vec3 site) {
        Salvage op = new Salvage(level, site);
        // From the side away from whoever is nearest, so they come over the rise rather than out of the crowd.
        ServerPlayer nearest = level.players().stream().filter(p -> !p.isSpectator())
                .min(java.util.Comparator.comparingDouble(p -> p.position().distanceToSqr(site))).orElse(null);
        double away = nearest == null ? level.random.nextDouble() * Math.PI * 2
                : Math.atan2(site.z - nearest.getZ(), site.x - nearest.getX());
        for (int i = 0; i < 8 && op.from == null; i++) {
            Vec3 at = CompanyOps.out(level, site, away + (i % 2 == 0 ? 1 : -1) * (i / 2) * Math.PI / 6, FROM);
            if (CompanyOps.ready(level, BlockPos.containing(at))) op.from = at;
        }
        if (op.from == null) op.from = CompanyOps.out(level, site, away, 12);
        op.keep(BlockPos.containing(site), "crater");
        op.keep(BlockPos.containing(op.from), "road");
        Vec3 side = new Vec3(-(site.z - op.from.z), 0, site.x - op.from.x).normalize();
        for (int i = 0; i < AGENTS; i++) {
            Vec3 at = CompanyOps.ground(level, op.from.x + side.x * (i - 1) * 2, op.from.z + side.z * (i - 1) * 2, op.from.y);
            op.spawn(CompanyAgentEntity.Role.GUARD, at, CompanyOps.yaw(at, site));
        }
        if (op.agents.isEmpty()) return null;
        op.carrier = op.agents.getFirst();
        for (int i = 0; i < 2; i++) {
            CompanyDrone d = op.launch(op.from.add(side.scale(i * 2 - 1)));
            if (d != null) {
                d.orbit(site, 9 + i * 3, 9);
                d.light(CompanyOps.dark(level));
            }
        }
        CompanyOps.add(op);
        op.tell(site, 96, "Three men in dark suits come over the rise toward the crater, drones ahead of them. A Company recovery team.");
        return op;
    }

    // ------------------------------------------------------------------
    // At work
    // ------------------------------------------------------------------

    @Override void tick() {
        stageAge++;
        if (age % 10 == 0) bar();
        List<CompanyAgentEntity> standing = standing();
        if (standing.isEmpty()) { beaten(); return; }
        if (carrier == null || CompanyOps.downed(carrier)) carrier(standing);
        if (age % 20 == 0) for (CompanyDrone d : drones()) d.light(CompanyOps.dark(level));
        switch (stage) {
            case COMING -> {
                if (age % 10 == 0) for (CompanyAgentEntity a : standing) if (a.getTarget() == null) a.walkTo(slot(a), 1.0);
                if (carrier != null && carrier.position().distanceToSqr(site) <= 25 || stageAge >= COME_TICKS)
                    to(remaining(level, site) > 0 ? Stage.DIGGING : Stage.SEARCHING);
            }
            case DIGGING -> dig(standing);
            case SEARCHING -> search(standing);
            case LEAVING -> leave(standing);
        }
    }

    private void to(Stage next) {
        stage = next;
        stageAge = 0;
        switch (next) {
            case DIGGING -> call(carrier, "This is it. Get it out of the ground, quickly.", 48);
            case SEARCHING -> {
                call(carrier, "Somebody got here first. Find them.", 48);
                for (CompanyDrone d : drones()) d.sweep(site, 24, 10);
            }
            case LEAVING -> {
                for (CompanyDrone d : drones()) d.orbit(carrier != null ? carrier.position() : site, 6, 8);
            }
            default -> { }
        }
    }

    /** The carrier digs while he isn't fighting; the others stand round him. At the end, the Helixite is in his arms. */
    private void dig(List<CompanyAgentEntity> standing) {
        if (age % 10 == 0) for (CompanyAgentEntity a : standing) if (a != carrier && a.getTarget() == null) a.walkTo(slot(a), 1.0);
        if (carrier == null) return;
        if (carrier.getTarget() == null && carrier.position().distanceToSqr(site) <= 36) {
            dug++;
            carrier.face(null);
            if (dug % 20 == 0) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.HELIXITE_METEORITE.get().defaultBlockState()),
                        site.x, site.y + 0.3, site.z, 12, 0.6, 0.2, 0.6, 0.1);
                level.playSound(null, site.x, site.y, site.z, SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 1, 0.7F);
                if (dug % 100 == 0) level.playSound(null, site.x, site.y, site.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.4F, 0.6F);
            }
        } else if (carrier.getTarget() == null && age % 10 == 0) carrier.walkTo(site, 1.0);
        if (dug < DIG_TICKS) return;
        haul.addAll(take(level, site));
        if (haul.isEmpty()) { to(Stage.SEARCHING); return; }
        took = true;
        call(carrier, "Got it. We're leaving.", 48);
        tell(site, 96, "The agent lifts the meteorite out of the crater in both arms. They're taking it.");
        to(Stage.LEAVING);
    }

    /** Nothing left in the crater: they look for whoever took it, and go for anyone they see carrying it. */
    private void search(List<CompanyAgentEntity> standing) {
        if (age % 20 == 0) {
            for (ServerPlayer p : level.players()) {
                if (p.isSpectator() || p.isCreative() || !carrying(p) || !seen(p)) continue;
                if (sawTake.add(p.getUUID())) {
                    CompanyAttention.raise(p, TOOK_IT, null, "walked off with the Company's meteorite");
                    CompanyAgentEntity a = standing.getFirst();
                    speak(a, "That rock is Company property. Put it down.", 32);
                }
            }
            for (CompanyAgentEntity a : standing)
                if (a.getTarget() == null) a.walkTo(CompanyOps.out(level, site, level.random.nextDouble() * Math.PI * 2, 6 + level.random.nextInt(10)), 0.9);
        }
        if (stageAge >= SEARCH_TICKS) {
            call(standing.getFirst(), "It's gone. Pack it up.", 48);
            for (CompanyAgentEntity a : agents) CompanyOps.leave(a);
            tell(site, 96, "The recovery team gives up and goes back the way it came, empty-handed.");
            finish(CompanyOps.AFTER_INVESTIGATION);
        }
    }

    /** The carrier runs for where they came from, the others covering him. Out, and the Company has it. */
    private void leave(List<CompanyAgentEntity> standing) {
        if (carrier == null) return;
        // He carries; he doesn't fight.
        carrier.setTarget(null);
        if (!haul.isEmpty() && !carrier.getMainHandItem().is(ModItems.HELIXITE_METEORITE.get()))
            carrier.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.HELIXITE_METEORITE.get()));
        if (age % 10 == 0) {
            carrier.walkTo(from, 1.15);
            for (CompanyAgentEntity a : standing) if (a != carrier && a.getTarget() == null) a.walkTo(carrier.position(), 1.1);
        }
        if (carrier.position().distanceToSqr(from) > 16 && stageAge < LEAVE_TICKS) return;
        // Out of reach: gone with it.
        for (CompanyAgentEntity a : agents) CompanyOps.leave(a);
        if (!haul.isEmpty()) {
            haul.clear();
            CompanyAttention.salvaged(level.getServer());
            tell(site, 128, "The recovery team is gone, and the meteorite with it. The Company will put it to use.");
            BandChatter.news(level, BlockPos.containing(site), "That rock that came down? The Company has it now. Nobody stopped them.", 24_000);
        }
        finish(CompanyOps.AFTER_INVESTIGATION);
    }

    /** Every agent down: the crater is the players'. Whoever fought is noticed for it. */
    private void beaten() {
        dropHaul(carrier != null ? carrier.position() : site);
        for (ServerPlayer p : level.players())
            if (fought.contains(p.getUUID())) CompanyAttention.raise(p, FOUGHT, null, "fought off a Company recovery team");
        tell(site, 96, "The recovery team is down. The crater is yours.");
        finish(CompanyOps.AFTER_INVESTIGATION);
    }

    /** A new carrier from those standing; whatever the last one carried falls where he fell. */
    private void carrier(List<CompanyAgentEntity> standing) {
        CompanyAgentEntity was = carrier;
        if (was != null && !haul.isEmpty()) {
            dropHaul(was.position());
            tell(was.position(), 64, "The meteorite rolls out of the agent's arms, and the rest of them fall back without it.");
        }
        carrier = standing.getFirst();
    }

    private void dropHaul(Vec3 at) {
        if (haul.isEmpty()) return;
        CompanyOps.drop(level, at, List.copyOf(haul));
        haul.clear();
    }

    @Override void down(CompanyAgentEntity agent, DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer p) fought.add(p.getUUID());
        if (agent == carrier && !haul.isEmpty()) {
            dropHaul(agent.position());
            tell(agent.position(), 64, "The meteorite rolls out of the agent's arms, and the rest of them fall back without it.");
        }
    }

    @Override void hurtBy(ServerPlayer p, CompanyAgentEntity agent) { fought.add(p.getUUID()); }

    @Override boolean stops(CompanyAgentEntity agent, ServerPlayer p) {
        if (p.isCreative() || p.isSpectator()) return false;
        if (fought.contains(p.getUUID()) || sawTake.contains(p.getUUID())) return true;
        if (stage == Stage.LEAVING) return agent != carrier && carrier != null && p.distanceToSqr(carrier) <= GUARDING * GUARDING;
        return (stage == Stage.COMING || stage == Stage.DIGGING) && p.position().distanceToSqr(site) <= GUARDING * GUARDING;
    }

    @Override void callOff() {
        dropHaul(carrier != null ? carrier.position() : site);
        super.callOff();
    }

    @Override void finish(long rest) {
        super.finish(rest);
        bar.removeAllPlayers();
    }

    /** Where agent {@code a} stands round the crater while the carrier digs. */
    private Vec3 slot(CompanyAgentEntity a) {
        int i = agents.indexOf(a);
        if (a == carrier) return site;
        double angle = Math.atan2(from.z - site.z, from.x - site.x) + (i % 2 == 0 ? 0.9 : -0.9);
        return CompanyOps.out(level, site, angle, 4.5);
    }

    private boolean seen(ServerPlayer p) {
        if (CompanyAttention.hidden(p)) return false;
        if (eyesOn(p) != null) return true;
        for (CompanyAgentEntity a : standing()) if (a.distanceTo(p) <= SEES && a.hasLineOfSight(p)) return true;
        return false;
    }

    /** Whether {@code p} has Helixite on them. */
    static boolean carrying(ServerPlayer p) {
        for (ItemStack s : p.getInventory().items) if (s.is(ModItems.HELIXITE_METEORITE.get())) return true;
        return p.getOffhandItem().is(ModItems.HELIXITE_METEORITE.get());
    }

    private void bar() {
        int left = standing().size();
        String doing = switch (stage) {
            case COMING -> "on their way";
            case DIGGING -> Math.round(progress() * 100) + "%";
            case SEARCHING -> "searching";
            case LEAVING -> haul.isEmpty() ? "leaving" : "carrying it off";
        };
        bar.setName(Component.literal("Company salvage  " + doing + "   Agents " + left + "/" + agents.size()));
        bar.setProgress(stage == Stage.DIGGING ? progress() : stage == Stage.LEAVING && !haul.isEmpty() ? 1 : 0);
        bar.setColor(stage == Stage.LEAVING && !haul.isEmpty() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.WHITE);
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (p.isRemoved() || p.position().distanceToSqr(site) > 96 * 96) bar.removePlayer(p);
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.position().distanceToSqr(site) <= 64 * 64) bar.addPlayer(p);
    }

    /** Skips the dig to its end (tests, previews, admin). */
    public void hurry() {
        if (stage == Stage.COMING) to(remaining(level, site) > 0 ? Stage.DIGGING : Stage.SEARCHING);
        if (stage == Stage.DIGGING) dug = DIG_TICKS;
        if (stage == Stage.SEARCHING) stageAge = SEARCH_TICKS;
        if (stage == Stage.LEAVING) stageAge = LEAVE_TICKS;
    }

    // ------------------------------------------------------------------
    // The crater
    // ------------------------------------------------------------------

    /** How much Helixite is still at the crater: meteorite in the ground, and pieces lying on it. */
    public static int remaining(ServerLevel level, Vec3 site) {
        int n = 0;
        BlockPos c = BlockPos.containing(site);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-DIG_REACH, -DIG_DEPTH, -DIG_REACH), c.offset(DIG_REACH, 3, DIG_REACH)))
            if (level.hasChunkAt(p) && level.getBlockState(p).is(ModBlocks.HELIXITE_METEORITE.get())) n++;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(site, site).inflate(PICKUP)))
            if (helixite(item.getItem())) n += item.getItem().getCount();
        return n;
    }

    /** Takes every piece of Helixite at the crater out of the world: what was taken. */
    static List<ItemStack> take(ServerLevel level, Vec3 site) {
        List<ItemStack> out = new ArrayList<>();
        BlockPos c = BlockPos.containing(site);
        int blocks = 0;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-DIG_REACH, -DIG_DEPTH, -DIG_REACH), c.offset(DIG_REACH, 3, DIG_REACH)))
            if (level.hasChunkAt(p) && level.getBlockState(p).is(ModBlocks.HELIXITE_METEORITE.get())) {
                level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                blocks++;
            }
        if (blocks > 0) out.add(new ItemStack(ModItems.HELIXITE_METEORITE.get(), blocks));
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(site, site).inflate(PICKUP)))
            if (helixite(item.getItem())) {
                out.add(item.getItem().copy());
                item.discard();
            }
        return out;
    }

    private static boolean helixite(ItemStack s) {
        return s.is(ModItems.HELIXITE_METEORITE.get()) || s.is(ModItems.HELIXITE_SHARD.get());
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { PENDING.clear(); }

    /** For the admin status. */
    public String describe() {
        return stage.name().toLowerCase() + (stage == Stage.DIGGING ? " " + Math.round(progress() * 100) + "%" : "")
                + ", " + standing().size() + "/" + agents.size() + " agents" + (haul.isEmpty() ? "" : ", carrying it");
    }
}
