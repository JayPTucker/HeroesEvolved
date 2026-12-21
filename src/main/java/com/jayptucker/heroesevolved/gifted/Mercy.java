package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.village.Villages;
import com.jayptucker.heroesevolved.village.overload.Overloads;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Bringing someone back (December 2026). A gift that turned a person (a renegade, {@link Gift.Origin#RENEGADE}, or
 * someone the Company took and made its own, {@link Gift.Origin#ASSET}) still has the person inside. Below
 * {@link SiegeGeometry#MERCY_HEALTH} it falters once; while it is open (staggered, spent, switched off, frozen, stopped,
 * shut in a bubble or the ground, carried, or dazed with nobody giving it orders) whoever crouches beside it reaches the
 * person inside, and a telepath does from {@link SiegeGeometry#MIND_REACH} if they can see it. Reached all the way, the
 * crown breaks, gold climbs it ({@code Piece.GIFT_RETURN}), and under the flash it is a villager again: the same person,
 * trade and name, with the gift awake and good, guarding their village. What it was part of ends its own way
 * ({@code Renegades.broughtBack}, {@code company/Taken.broughtBack}).
 * <p>
 * Ticked from the server tick, not the mob's own tick, so a renegade held in stopped time can still be reached.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Mercy {
    /** On the mob, so it falters only once whatever unloads it. */
    static final String FALTERED = HeroesEvolved.MOD_ID + "_faltered";
    /** Players this near see it happen. */
    static final int WATCH = 112;

    private static final class State {
        final Mob mob;
        float reach;
        long returnAt = -1, dazedUntil = -1;
        ServerPlayer returner;
        State(Mob mob) { this.mob = mob; }
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private Mercy() {}

    /** Whether a gift has a person inside who can be reached. */
    public static boolean reachable(Gift gift) {
        return gift != null && gift.evil() && (gift.origin() == Gift.Origin.RENEGADE || gift.origin() == Gift.Origin.ASSET);
    }

    private static State state(Entity e) {
        State s = STATES.get(e.getUUID());
        return s != null && s.mob == e ? s : null;
    }

    private static State state(Mob mob) {
        State s = state((Entity) mob);
        if (s == null) STATES.put(mob.getUUID(), s = new State(mob));
        return s;
    }

    public static boolean faltered(Entity e) { return e.getPersistentData().getBoolean(FALTERED); }
    public static float reach(Entity e) { State s = state(e); return s == null ? 0 : s.reach; }
    /** Being brought back: nothing hurts it while the body changes ({@code GiftedMobs.incoming}). */
    public static boolean returning(Entity e) { State s = state(e); return s != null && s.returnAt >= 0; }
    public static boolean dazed(Entity e) { State s = state(e); return s != null && s.dazedUntil > e.level().getGameTime(); }

    /**
     * It stands lost for {@code ticks}, with nobody giving it orders (the Company raid it came with is beaten): it can be
     * reached whatever its health.
     */
    public static void daze(Mob mob, int ticks) {
        State s = state(mob);
        s.dazedUntil = mob.level().getGameTime() + ticks;
        GiftedMob g = GiftedMobs.of(mob);
        if (g != null) g.falter(ticks);
        mob.setTarget(null);
    }

    /**
     * Held still: switched off, frozen, stopped in time, shut in a bubble or the ground, carried, reeling, or in any power's
     * hold (December 2026, Trello #147: a telekinetic's Grip, a Geokinesis Earth Gauntlet pinning it to a wall, a
     * shapeshifter's grab, a taser's stun, Electrokinesis's Winchline reeling it in, Aurora's Ribbons). The one question for the Mark and the
     * reach; a new hold on creatures adds its branch here.
     */
    public static boolean held(Mob r) {
        GiftedMob g = GiftedMobs.of(r);
        return com.jayptucker.heroesevolved.dampener.Dampening.dampened(r)
                || com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(r)
                || com.jayptucker.heroesevolved.time.TimeStopService.isStopped(r)
                || com.jayptucker.heroesevolved.invisibility.ForceFieldService.contained(r)
                || com.jayptucker.heroesevolved.phasing.DensityService.embedded(r)
                || com.jayptucker.heroesevolved.phasing.Stones.pinned(r)
                || com.jayptucker.heroesevolved.entity.EntityCarryService.isBeingCarried(r)
                || com.jayptucker.heroesevolved.telekinesis.TelekinesisService.isHeld(r)
                || com.jayptucker.heroesevolved.shapeshift.ShapeshiftInstinct.held(r)
                || com.jayptucker.heroesevolved.weapons.Stun.held(r)
                || com.jayptucker.heroesevolved.electro.ElectroMachines.reeling(r)
                || com.jayptucker.heroesevolved.newpower.Captives.bound(r)
                || g != null && g.staggered();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (GiftedMob g : GiftedMobs.all()) {
            Mob mob = g.mob();
            if (mob.getServer() != event.getServer() || mob.isRemoved() || !mob.isAlive() || !reachable(g.gift())) continue;
            tick(g);
        }
        STATES.values().removeIf(s -> s.mob.isRemoved() || !s.mob.isAlive());
    }

    static void tick(GiftedMob g) {
        Mob mob = g.mob();
        ServerLevel level = g.level();
        long now = level.getGameTime();
        State s = STATES.get(mob.getUUID());
        if (s != null && s.returnAt >= 0) {
            if (now >= s.returnAt) swap(g, s);
            return;
        }
        boolean dazed = s != null && s.dazedUntil > now;
        boolean low = mob.getHealth() <= mob.getMaxHealth() * SiegeGeometry.MERCY_HEALTH;
        if (!low && !dazed) { slip(s); return; }
        if (low && !faltered(mob)) {
            mob.getPersistentData().putBoolean(FALTERED, true);
            g.falter(SiegeGeometry.FALTER_TICKS);
            level.playSound(null, mob.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.HOSTILE, 1.6F, .6F);
            for (ServerPlayer p : EmergencyBand.sawOrHeard(watchers(level, mob.position()), mob.position(), mob.position()))
                p.sendSystemMessage(Component.literal(g.gift().name() + " falters. Crouch beside them to reach the person inside, or end it: "
                        + "a full swing of a sword or an axe at the crimson line round its neck takes its head.")
                        .withStyle(ChatFormatting.GOLD));
        }
        if (!held(mob) && !g.spentNow()) { slip(s); return; }
        ResourceLocation power = g.gift().power();
        List<Float> rates = new ArrayList<>();
        ServerPlayer first = null;
        float firstRate = 0;
        double far = SiegeGeometry.MIND_REACH + 1;
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.isSpectator() || !p.isCrouching() || p.distanceToSqr(mob) > far * far) continue;
            double d = p.distanceTo(mob);
            boolean telepath = Overloads.holds(p, ModAbilities.TELEPATHY_ID);
            if (d > SiegeGeometry.MERCY_REACH && !(telepath && d <= SiegeGeometry.MIND_REACH && p.hasLineOfSight(mob))) continue;
            float rate = telepath || Overloads.holds(p, power) || Overloads.holds(p, ModAbilities.MIMICRY_ID) ? 2 : 1;
            rates.add(rate);
            if (rate > firstRate) { firstRate = rate; first = p; }
        }
        if (rates.isEmpty()) { slip(s); return; }
        s = state(mob);
        rates.sort(Comparator.reverseOrder());
        float total = 0;
        for (int i = 0; i < rates.size(); i++) total += i == 0 ? rates.get(i) : rates.get(i) * .5F;
        s.reach = Math.min(1, s.reach + total / SiegeGeometry.MERCY_TICKS);
        if (now % 10 == 0) {
            for (ServerPlayer p : level.players())
                if (p.isCrouching() && p.distanceToSqr(mob) <= far * far)
                    p.displayClientMessage(Component.literal("Reaching the person inside  " + Math.round(s.reach * 100) + "%")
                            .withStyle(ChatFormatting.YELLOW), true);
            if (level.getRandom().nextInt(3) == 0)
                level.playSound(null, mob.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.NEUTRAL, .8F, .6F + s.reach);
        }
        if (s.reach >= 1) bringBack(mob, first);
    }

    private static void slip(State s) {
        if (s != null && s.reach > 0) s.reach = Math.max(0, s.reach - SiegeGeometry.MERCY_SLIP / SiegeGeometry.MERCY_TICKS);
    }

    /**
     * Reached: the crown shatters, a ring of gold climbs it, and under the flash {@link SiegeGeometry#RETURN_TICKS}
     * later it is a villager again ({@link #swap}). Nothing hurts it meanwhile. Public for tests and previews.
     */
    public static void bringBack(Mob mob, ServerPlayer by) {
        if (!(mob.level() instanceof ServerLevel level) || returning(mob)) return;
        State s = state(mob);
        s.reach = 1;
        s.returner = by;
        s.returnAt = level.getGameTime() + SiegeGeometry.RETURN_TICKS;
        Renegades.reaching(mob);
        GiftedMob g = GiftedMobs.of(mob);
        if (g != null) g.falter(SiegeGeometry.RETURN_TICKS + 10);
        // Saving them is worth what ending it would have been (RenegadeLoot), never less.
        RenegadeLoot.award(g, by, true);
        mob.setTarget(null);
        Gift gift = Gift.read(mob);
        int colour = gift != null ? MimicColors.index(gift.power().getPath()) : 0;
        SetPiecePayload.send(level, Piece.GIFT_RETURN, mob.position(), mob.position().add(0, 1, 0), colour, null);
        level.playSound(null, mob.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.NEUTRAL, 1.4F, 1.1F);
        level.playSound(null, mob.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.NEUTRAL, 1.6F, 1.4F);
    }

    /**
     * Under the flash: the mob becomes the villager it was (their trade and kind kept on it, {@code Renegades.WAS}), keeps
     * the gift awake and good, and guards its village; what it was part of ends first, while its body can still be read.
     */
    private static Villager swap(GiftedMob g, State s) {
        Mob mob = g.mob();
        ServerLevel level = g.level();
        Gift gift = g.gift();
        BlockPos home = gift.home() != null ? gift.home() : Villages.bell(level, mob.blockPosition());
        List<ServerPlayer> watching = watchers(level, mob.position());
        STATES.remove(mob.getUUID());
        Villager v = EntityType.VILLAGER.create(level);
        if (v == null) return null;
        v.moveTo(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), 0);
        CompoundTag was = mob.getPersistentData().getCompound(Renegades.WAS);
        if (!was.isEmpty())
            net.minecraft.world.entity.npc.VillagerData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, was).result().ifPresent(v::setVillagerData);
        v.setPersistenceRequired();
        Renegades.broughtBack(mob, s.returner, watching);
        com.jayptucker.heroesevolved.company.Taken.broughtBack(level, mob, s.returner, watching);
        GiftedMobs.cleanse(mob);
        mob.discard();
        Villager back = com.jayptucker.heroesevolved.village.Villagers.enter(level, v);
        if (back == null) return null;
        GiftedVillagers.give(back, gift.power());
        Renegades.guard(back, gift.power(), home, gift.rarity(), gift.name(), false);
        back.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1, false, false));
        level.playSound(null, back.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.4F, 1);
        String person = gift.name().split(" ", 2)[0];
        String reached = s.returner != null ? s.returner.getName().getString() + " reached " + person + "." : person + " came back to themselves.";
        String village = level.hasChunkAt(home) ? com.jayptucker.heroesevolved.village.VillageMemory.name(level, home) : null;
        String after = gift.origin() == Gift.Origin.ASSET
                ? " They're going home" + (village != null ? " to " + village : "") + ", and their gift will guard it."
                : " The siege is over, and their gift will guard the village now.";
        for (ServerPlayer p : EmergencyBand.sawOrHeard(watching, back.position(), Vec3.atCenterOf(home)))
            p.sendSystemMessage(Component.literal(reached + after).withStyle(ChatFormatting.GREEN));
        return back;
    }

    static List<ServerPlayer> watchers(ServerLevel level, Vec3 at) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceToSqr(at) <= WATCH * WATCH) out.add(p);
        return out;
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { STATES.clear(); }
}
