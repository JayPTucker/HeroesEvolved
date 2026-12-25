package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.duplication.One.Job;
import com.jayptucker.heroesevolved.flare.FlareGeometry;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.NoteBlockEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/** Where the game asks: what they strike, what strikes them, what they use, and what the world has to say about it. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class DuplicationEvents {
    record Dug(BlockPos pos, BlockState was, long at) {}
    private static final Map<UUID, Dug> DUG = new HashMap<>();
    /** Music that is playing: where, since when, and until when it counts. A note block's is one beat. */
    private record Music(ServerLevel level, Vec3 at, long from, long until, boolean plays) {}
    private static final List<Music> MUSIC = new ArrayList<>();
    private static final double HEARS = 20;
    private static final int BEAT = 10;
    private static final Map<UUID, Integer> SWUNG = new HashMap<>();

    private DuplicationEvents() {}

    static Dug dug(ServerPlayer p) { return DUG.get(p.getUUID()); }

    // ---- Blows

    /** One of their own swings has landed: everyone copying them is in it. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void swings(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getAmount() <= 0) return;
        DamageSource harm = event.getSource();
        if (harm.getDirectEntity() instanceof ServerPlayer p && harm.getEntity() == p && !StyleHits.dealing() && !Hands.working && wields(p) && Casts.foe(p, victim) && harm.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)) event.setAmount(Hands.swung(p, victim, event.getAmount()));
        // As One: it goes through armour, and through a shield that is up.
        if (harm.getEntity() instanceof ServerPlayer p && Hands.AsOne.is(p, victim)) event.addReductionModifier(net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction.ARMOR, (container, armour) -> 0F);
        // Two of them round one shield: it can only face one.
        if (victim instanceof ServerPlayer p && FullHouse.HOUSE.spent(p) && wields(p) && !harm.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setAmount(event.getAmount() * 2);
    }
    @SubscribeEvent public static void shields(net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent event) {
        if (event.getDamageSource().getEntity() instanceof ServerPlayer p && wields(p) && (Hands.AsOne.is(p, event.getEntity()) || Hands.joined(p, event.getEntity()).size() > 0)) event.setBlocked(false);
    }

    /** Before anything else is worked out: is there somebody else in the way of it? */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void struck(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getAmount() <= 0 || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        DamageSource harm = event.getSource();
        if (harm.getEntity() == victim) return;
        if (DuplicationNodes.walled(victim, harm)) { event.setCanceled(true); return; }
        One taker = harm.getEntity() == null || Selves.whose(victim) != null ? null : DuplicationNodes.taker(victim);
        if (taker != null && taker.p != victim) { event.setCanceled(true); taker.face(harm.getEntity().position()); taker.body.hurt(harm, event.getAmount()); return; }
        if (!(victim instanceof ServerPlayer p) || !wields(p)) return;
        if (harm.getDirectEntity() instanceof LivingEntity by && HiddenSelves.outOfReach(p, by)) { event.setCanceled(true); return; }
        if (harm.getDirectEntity() != null && FullHouse.takes(p, harm)) { event.setCanceled(true); return; }
        Selves s = Selves.known(p);
        if (s == null) return;
        if (harm.getEntity() instanceof LivingEntity by) for (One o : s.ones()) if (o.at().distanceToSqr(by.position()) < 256) o.saw.add(by.getUUID());
        event.setAmount((float) (event.getAmount() * s.learns(harm)));
    }
    /** What has got through is what the body they are in has to take, and no more than it has. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void takes(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer p && wields(p) && Selves.known(p) != null) event.setNewDamage(Selves.of(p).most(event.getNewDamage(), event.getSource()));
    }
    @SubscribeEvent public static void taken(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && Selves.known(p) != null) Selves.of(p).after();
    }
    /** The body they were in has gone. They are the next one; and if there is no next one, there may be somebody at home. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void dies(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.isCanceled() || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !wields(p)) return;
        Selves s = Selves.of(p);
        One left = s.nearest(p.position(), false);
        if (left != null) {
            double had = s.whole() ? 0 : left.hearts;
            event.setCanceled(true);
            p.setHealth((float) Math.max(1, had));
            if (s.whole()) { s.gone(left); p.setHealth(2); } else if (!s.next()) p.setHealth(1);
            return;
        }
        if (Homebody.saves(p)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void heals(LivingHealEvent event) { if (event.getEntity() instanceof ServerPlayer p && Selves.known(p) != null) Selves.of(p).healed(event.getAmount()); else if (Selves.whose(event.getEntity()) != null) { Selves.whose(event.getEntity()).p.heal(event.getAmount()); event.setCanceled(true); } }

    // ---- Being hunted

    @SubscribeEvent public static void looks(LivingChangeTargetEvent event) {
        LivingEntity at = event.getNewAboutToBeSetTarget(), by = event.getEntity();
        if (at == null || by.level().isClientSide) return;
        if (Selves.Lost.is(by, at)) { event.setCanceled(true); return; }
        One o = Selves.whose(at);
        // One sitting quite still is nothing to anybody until it moves, or bleeds.
        if (o != null && (o.job == Job.SIT || o.job == Job.FOLDED) && o.now() - o.struckAt > 100) event.setCanceled(true);
        if (at instanceof ServerPlayer p && FullHouse.HOUSE.surging(p) && has(p, "lost_in_the_crowd") && !Casts.boss(by)) event.setCanceled(true);
    }

    // ---- Hands

    /** Their arm has gone out, at something or nothing. */
    private static void swung(ServerPlayer p, Selves s) {
        int was = SWUNG.getOrDefault(p.getUUID(), 0), now = p.swinging ? p.swingTime + 1 : 0;
        SWUNG.put(p.getUUID(), now);
        if (p.swinging && (was == 0 || now < was) && p.swingingArm == InteractionHand.MAIN_HAND && s.count() > 1) Hands.swing(s);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void shoots(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk()) return;
        if (event.getEntity() instanceof Projectile shot && shot.getOwner() instanceof ServerPlayer p && wields(p) && !Hands.working && shot.tickCount == 0) after(p, 1, () -> { if (!shot.isRemoved()) Hands.shot(p, shot); });
        // Every clap knocks them out of step for a second.
        if (event.getEntity() instanceof LightningBolt) for (Selves s : Selves.everyone()) if (s.count() > 1 && s.p.level() == event.getLevel() && s.p.distanceToSqr(event.getEntity()) < 128 * 128) { s.jolted = s.now() + 20; say(s.p, "duplication.heroesevolved.out_of_step"); }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void clicks(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.isCanceled() || !wields(p)) return;
        if (!p.isShiftKeyDown()) DuplicationNodes.opened(p, event.getPos());
        Hands.used(p, event.getPos());
    }
    @SubscribeEvent public static void touches(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof ShapeDecoy) || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        One o = Selves.whose((LivingEntity) event.getTarget());
        if (o == null || o.p != p || !HiddenSelves.touched(p, o)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void digs(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || event.isCanceled() || !wields(p) || Hands.working || !(p.level() instanceof ServerLevel)) return;
        BlockPos pos = event.getPos().immutable();
        BlockState was = event.getState();
        // Asked again once it is really gone: other things post this only to ask.
        after(p, 1, () -> { if (p.level().getBlockState(pos).getBlock() == was.getBlock()) return; DUG.put(p.getUUID(), new Dug(pos, was, p.getServer().overworld().getGameTime())); Hands.dug(p, pos, was); });
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void places(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.isCanceled() || !wields(p) || Hands.working) return;
        BlockPos pos = event.getPos().immutable();
        BlockState now = event.getPlacedBlock();
        after(p, 1, () -> { if (p.level().getBlockState(pos).getBlock() == now.getBlock()) Hands.placed(p, pos, now); });
    }
    @SubscribeEvent public static void fishes(ItemFishedEvent event) { if (event.getEntity() instanceof ServerPlayer p && wields(p)) Hands.fished(p, event.getHookEntity().position()); }
    /** Second Helping: a meal mends each of them as if it had eaten alone. */
    @SubscribeEvent public static void eats(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !wields(p) || !has(p, "second_helping")) return;
        var food = event.getItem().get(DataComponents.FOOD);
        int n = Selves.of(p).count();
        if (food != null && n > 1) p.heal(Math.min(12, food.nutrition() * .25F * n));
    }

    // ---- Getting about

    @SubscribeEvent public static void jumps(LivingEvent.LivingJumpEvent event) { if (event.getEntity() instanceof ServerPlayer p && wields(p)) GettingAround.jumped(p); }
    @SubscribeEvent public static void lands(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownEnderpearl pearl) || !(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof ShapeDecoy body) || pearl.getPersistentData().getBoolean("heroesevolved_good_catch")) return;
        One o = Selves.whose(body);
        if (o != null && pearl.getOwner() == o.p && HiddenSelves.caught(o.p, o, pearl)) event.setCanceled(true);
    }
    /** All of them go with it. */
    @SubscribeEvent public static void pearls(EntityTeleportEvent.EnderPearl event) {
        ServerPlayer p = event.getPlayer();
        Selves s = event.getPearlEntity().getPersistentData().getBoolean("heroesevolved_good_catch") ? Selves.known(p) : null;
        if (s == null) return;
        after(p, 2, () -> { int k = 0; for (One o : s.ones()) if (o.job == Job.FOLLOW) { Vec3 at = s.room(DupGeometry.beside(p.position(), StyleHits.level(p), k++)); if (at != null) { show(p, com.jayptucker.heroesevolved.styles.Piece.DUP_HOME, o.at(), at, .5, p, 0); o.put(at); } } });
    }

    // ---- What the world has to say

    @SubscribeEvent public static void notes(NoteBlockEvent.Play event) {
        if (event.getLevel() instanceof ServerLevel level) MUSIC.add(new Music(level, Vec3.atCenterOf(event.getPos()), level.getGameTime(), level.getGameTime() + 100, false));
    }
    @SubscribeEvent public static void plays(VanillaGameEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || MUSIC.size() > 200) return;
        if (event.getVanillaEvent().is(GameEvent.JUKEBOX_PLAY)) MUSIC.add(new Music(level, event.getEventPosition(), level.getGameTime(), level.getGameTime() + 6000, true));
        else if (event.getVanillaEvent().is(GameEvent.JUKEBOX_STOP_PLAY)) MUSIC.removeIf(m -> m.plays && m.level == level && m.at.distanceToSqr(event.getEventPosition()) < 1);
        else if (event.getVanillaEvent().is(GameEvent.BLOCK_CHANGE) && level.getBlockState(BlockPos.containing(event.getEventPosition())).is(net.minecraft.world.level.block.Blocks.BELL)) MUSIC.add(new Music(level, event.getEventPosition(), level.getGameTime(), level.getGameTime() + 100, false));
    }
    /** Whether there is anything playing near them. */
    static boolean music(ServerPlayer p) { return MUSIC.stream().anyMatch(m -> m.level == p.level() && m.level.getGameTime() < m.until && m.at.distanceToSqr(p.position()) < HEARS * HEARS); }
    /** Whether now is on the beat of it: a note just struck, or twice a second of a record. */
    static boolean onBeat(ServerPlayer p) {
        for (Music m : MUSIC) {
            if (m.level != p.level() || m.at.distanceToSqr(p.position()) > HEARS * HEARS) continue;
            long t = m.level.getGameTime() - m.from;
            if (m.plays ? t % BEAT <= 2 || t % BEAT == BEAT - 1 : t <= 3) return true;
        }
        return false;
    }

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now % 40 == 0) MUSIC.removeIf(m -> m.level.getGameTime() > m.until);
        for (Selves s : Selves.everyone()) {
            swung(s.p, s);
            if (now % 5 == 0) for (One o : s.ones()) if (o.here()) for (var item : s.p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, o.body.getBoundingBox().inflate(1, .5, 1))) if (o.at().distanceToSqr(s.p.position()) < DupGeometry.LEASH * DupGeometry.LEASH) item.playerTouch(s.p);
            // The flare's last days: now and then one of them steps out without being asked.
            if (now % 1200 == 0 && s.p.getRandom().nextInt(4) == 0 && s.folded() > 0 && com.jayptucker.heroesevolved.flare.FlareSky.over(s.p.serverLevel()).progress() >= FlareGeometry.CLOSE && s.wont() == null) { s.stepOut(null, Job.FOLLOW, false); say(s.p, "duplication.heroesevolved.unasked"); }
        }
    }

    @SubscribeEvent public static void joins(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) Homebody.weigh(p); }
    @SubscribeEvent public static void again(PlayerEvent.PlayerRespawnEvent event) { if (event.getEntity() instanceof ServerPlayer p) Homebody.weigh(p); }

    static void forget(ServerPlayer p) { DUG.remove(p.getUUID()); SWUNG.remove(p.getUUID()); }
    static void clear() { DUG.clear(); SWUNG.clear(); MUSIC.clear(); }
}
