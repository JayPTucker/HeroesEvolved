package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.sword.Katana;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Space-Time's hidden techniques ({@link Techniques}): what a second is good for when nobody tells you. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TimeTricks {
    /** Ten past ten, morning and night, by the sky's own clock (dawn is six and tick 0), and how long it stays that. */
    static final int TEN_PAST_TEN = 4167, MINUTES = 60;
    /** What a second does in a furnace. */
    static final int RUSH = 1200;
    /** Ten Paces: standing how long, how far off, how long before the other one moves, and how long the first cut has. */
    static final int STARE = 40, DRAWS = 60, FIRST = 30;
    static final double PACES = 16;
    /** Late Again: how much of the fall comes down there. */
    static final float LATE_MOST = 16;
    private static final ResourceLocation ROOTED = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "ten_paces");

    private static final Map<UUID, Long> RUNG = new HashMap<>();
    private static final class Stare { final ServerPlayer p; Vec3 at; int still; LivingEntity foe; long since = -1000, struck = -1000; LivingEntity first; Stare(ServerPlayer p) { this.p = p; at = p.position(); } }
    private static final Map<UUID, Stare> STARES = new HashMap<>();

    private TimeTricks() {}

    private static void found(ServerPlayer p, String technique) { Techniques.find(p, ModAbilities.TIME_MANIPULATION_ID, technique); }
    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (ServerPlayer p : TimeNodes.wielders()) {
            if (now % 10 == 0) twiceADay(p, now);
            paces(p, now);
        }
        STARES.values().removeIf(s -> { if (!s.p.isRemoved() && s.p.isAlive()) return false; end(s); return true; });
    }

    /** Twice a Day: even a stopped clock. */
    private static void twiceADay(ServerPlayer p, long now) {
        if (!p.getMainHandItem().is(Items.CLOCK) && !p.getOffhandItem().is(Items.CLOCK) || !p.level().dimensionType().natural()) return;
        long hour = Math.floorMod(p.level().getDayTime() - TEN_PAST_TEN, 12000L);
        if (hour >= MINUTES && hour < 12000 - 10 || now < RUNG.getOrDefault(p.getUUID(), -1000L)) return;
        RUNG.put(p.getUUID(), now + 400);
        found(p, "twice_a_day");
        Dial.DIAL.fill(p);
        TimeMoves.sound(p, p.position(), SoundEvents.BELL_BLOCK, .8F, 1.6F);
        TimeMoves.say(p, "time.heroesevolved.ten_past_ten");
    }

    /** Cut the Fuse: the second it took was the one it was going to go off in. */
    static void cutFuse(ServerPlayer p, Creeper creeper) {
        found(p, "cut_the_fuse");
        var swell = (com.jayptucker.heroesevolved.mixin.CreeperSwellAccess) creeper;
        creeper.setSwellDir(-1);
        swell.heroesEvolved$setSwell(0); swell.heroesEvolved$setOldSwell(0);
        creeper.getEntityData().set(com.jayptucker.heroesevolved.mixin.CreeperSwellAccess.heroesEvolved$ignited(), false);
        creeper.setTarget(null);
        TimeMoves.sound(p, creeper.position(), SoundEvents.FIRE_EXTINGUISH, .7F, 1.6F);
    }

    @SubscribeEvent
    public static void attack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getTarget() instanceof PrimedTnt tnt) || !tnt.isAlive() || !SpaceTimeService.wields(p) || !TimeMoves.free(p)) return;
        event.setCanceled(true);
        found(p, "cut_the_fuse");
        Vec3 at = tnt.position();
        tnt.discard();
        ItemEntity item = new ItemEntity(p.serverLevel(), at.x, at.y + .3, at.z, new ItemStack(tnt.getBlockState().getBlock()));
        item.setDefaultPickUpDelay();
        p.serverLevel().addFreshEntity(item);
        TimeMoves.pose(p, ArmPose.TIME_TAKE, 12);
        TimeMoves.sound(p, at, SoundEvents.FIRE_EXTINGUISH, .7F, 1.6F);
        Seconds.gain(p, at.add(0, .5, 0));
    }

    /** Rush Order: a second put into something that was only waiting for one. */
    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()
                || !SpaceTimeService.wields(p) || !TimeMoves.free(p) || Dial.DIAL.count(p) < 1 || !rush(p, event.getPos())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
    static boolean rush(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (!WorldMutationPolicy.mayUse(p, level, pos)) return false;
        Runnable work;
        if (level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity furnace) work = () -> {
            for (int i = 0; i < RUSH; i++) AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
        };
        else if (level.getBlockEntity(pos) instanceof BrewingStandBlockEntity stand) work = () -> {
            for (int i = 0; i < RUSH; i++) BrewingStandBlockEntity.serverTick(level, pos, level.getBlockState(pos), stand);
        };
        else if (state.getBlock() instanceof BonemealableBlock plant && !(state.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) && plant.isValidBonemealTarget(level, pos, state)
                && WorldMutationPolicy.canEdit(p, level, pos)) work = () -> plant.performBonemeal(level, level.random, pos, state);
        else return false;
        if (!Dial.DIAL.one(p)) return false;
        found(p, "rush_order");
        work.run();
        Vec3 at = Vec3.atCenterOf(pos);
        TimeMoves.pose(p, ArmPose.TIME_WIND, 14);
        TimeMoves.show(p, Piece.SECOND_GIVEN, p.position().add(0, 1.3, 0), at, 20, null);
        TimeMoves.sound(p, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.8F);
        return true;
    }

    /** Late Again: they stepped out of the fall at a walk, and the hole they left is what lands. */
    static void lateAgain(ServerPlayer p, Vec3 from, double fell) {
        ServerLevel level = p.serverLevel();
        var hit = level.clip(new ClipContext(from.add(0, .5, 0), from.add(0, -40, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        Vec3 at = hit.getLocation();
        found(p, "late_again");
        TimeMoves.after(p, 4, () -> {
            float damage = (float) Math.min(LATE_MOST, fell * .5);
            for (LivingEntity t : StyleHits.foes(p, at, Folds.LATE_RADIUS)) {
                StyleHits.hurt(p, t, damage);
                Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.6).add(0, .4, 0));
            }
            TimeMoves.show(p, Piece.TIME_SNAP, at, at.add(0, 1, 0), Folds.LATE_RADIUS, null);
            TimeMoves.sound(p, at, SoundEvents.MACE_SMASH_GROUND, 1, .8F);
        });
    }

    // ---- Ten Paces

    private static boolean armed(LivingEntity t) {
        ItemStack held = t.getMainHandItem();
        return held.is(ItemTags.SWORDS) || held.is(ItemTags.AXES) || Katana.is(held);
    }

    private static void paces(ServerPlayer p, long now) {
        Stare s = STARES.get(p.getUUID());
        boolean sheathed = HiroSword.carries(p) && !Katana.drawn(p), drawn = Katana.ready(p);
        if (s == null) { if (!sheathed) return; STARES.put(p.getUUID(), s = new Stare(p)); }
        boolean moved = p.position().distanceToSqr(s.at) > 1e-4 || !p.onGround();
        s.at = p.position();
        if (s.foe == null) {
            s.still = moved || p.swinging || !sheathed ? 0 : s.still + 1;
            if (s.first == null && !sheathed) { STARES.remove(p.getUUID()); return; }
            if (s.still < STARE) return;
            LivingEntity foe = Targeting.livingEntityInSight(p, PACES, t -> SpaceTimeSkills.hostileTo(p, t) && armed(t));
            if (foe == null || Signatures.boss(foe) || Seconds.could(p, foe, true) <= 0) return;
            s.foe = foe; s.since = now; s.still = 0;
            root(foe, true);
            found(p, "ten_paces");
            TimeMoves.pose(p, ArmPose.TIME_FACE_OFF, DRAWS + 10);
            TimeMoves.sound(p, p.position(), SoundEvents.BELL_RESONATE, .6F, .7F);
            return;
        }
        boolean gone = !s.foe.isAlive() || s.foe.level() != p.level() || s.foe.distanceToSqr(p) > (PACES + 4) * (PACES + 4);
        if (drawn) { won(s, now); return; }
        if (gone || moved || !sheathed) { end(s); return; }
        if (s.foe instanceof Mob mob) { mob.getNavigation().stop(); mob.getLookControl().setLookAt(p); }
        // It was quicker.
        if (now - s.since >= DRAWS && !(s.foe instanceof ServerPlayer) || s.foe.swinging) lost(s, now);
    }
    /** They drew first: the other's second is theirs, and the next cut lands twice as hard. */
    private static void won(Stare s, long now) {
        LivingEntity foe = s.foe;
        end(s);
        Seconds.take(s.p, foe, true);
        s.first = s.p; s.struck = now + FIRST; s.foe = null;
        STARES.put(s.p.getUUID(), s);
        TimeMoves.sound(s.p, s.p.position(), ModSounds.KATANA_DRAW.get(), 1, 1.2F);
    }
    private static void lost(Stare s, long now) {
        LivingEntity foe = s.foe;
        end(s);
        s.first = foe; s.struck = now + FIRST; s.foe = null;
        STARES.put(s.p.getUUID(), s);
        SpaceTimeSkills.holdFor(s.p, s.p, Seconds.HALF);
        TimeMoves.unpose(s.p);
        if (foe instanceof Mob mob) mob.getNavigation().moveTo(s.p, 1.6);
    }
    private static void end(Stare s) {
        if (s.foe != null) { root(s.foe, false); TimeMoves.unpose(s.p); }
        s.foe = null; s.still = 0;
        STARES.remove(s.p.getUUID(), s);
    }
    private static void root(LivingEntity t, boolean on) {
        var speed = t.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        if (on) speed.addOrUpdateTransientModifier(new AttributeModifier(ROOTED, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)); else speed.removeModifier(ROOTED);
    }
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hurt(LivingIncomingDamageEvent event) {
        if (STARES.isEmpty() || !(event.getSource().getDirectEntity() instanceof LivingEntity by) || by != event.getSource().getEntity()) return;
        for (Stare s : List.copyOf(STARES.values())) {
            if (s.first != by || by == event.getEntity() || by != s.p && event.getEntity() != s.p || now(s.p) > s.struck) continue;
            s.first = null;
            event.setAmount(event.getAmount() * 2);
        }
    }

    static void forget(ServerPlayer p) { RUNG.remove(p.getUUID()); Stare s = STARES.get(p.getUUID()); if (s != null) end(s); }
    static void clear() { STARES.values().forEach(s -> { if (s.foe != null) root(s.foe, false); }); STARES.clear(); RUNG.clear(); }
}
