package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.time.TemporalMobTime;
import com.jayptucker.heroesevolved.worldwalking.Heartbeat;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Other mods' items and Sylar (the user, December 24, 2026: "the only thing that can trap Sylar is our powers such as when a
 * super is used"). Nothing here names a mod: it asks who is asking ({@link #asker}), so a cage nobody has heard of yet is
 * refused like the ones we tried. What he does about it is {@link Unbound}'s.
 *
 * <ul>
 * <li>Taken away (caught in an item, sent to another place, thrown out of the world), made to ride, put on a lead, switched
 * off or slowed: {@code SylarEntity} asks at the door, and only this mod's own code and the game's get in.</li>
 * <li>Stopped by an event another mod cancels: given back ({@link #ticks}). Used on him: it never runs ({@link #used}).</li>
 * <li>Walled in, or held some way nobody thought of: {@link Unbound} notices that he can't move, whatever did it.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Meddling {
    /** Who a call comes from: this mod; the game itself (a command, a potion, a boat); another mod. */
    enum Asker { OURS, GAME, MOD }

    /** Whose frames say nothing about who is asking: the game, its loader and the libraries under them. */
    private static final String[] GAME = {"net.minecraft.", "net.neoforged.", "java.", "javax.", "jdk.", "sun.", "com.mojang.", "com.llamalad7.",
            "org.spongepowered.", "cpw.mods.", "it.unimi.", "com.google.", "org.apache.", "io.netty."};
    private static final StackWalker WALKER = StackWalker.getInstance();

    /** What someone last had in their hand and used, and when: whoever is behind something that has just got hold of him. */
    private record Use(ServerPlayer by, long at) {}
    private static final Map<UUID, Use> USES = new HashMap<>();
    /** Every Sylar on the server. */
    private static final List<SylarEntity> LIVE = new ArrayList<>();
    static List<SylarEntity> live() { return List.copyOf(LIVE); }

    private Meddling() {}

    // ------------------------------------------------------------------
    // Who is asking
    // ------------------------------------------------------------------

    /** Who called the method of {@code SylarEntity} this is asked in. Slow (it reads the stack): only at the doors it guards. */
    static Asker asker() {
        return WALKER.walk(frames -> {
            boolean door = true;
            Asker found = null;
            for (var frame : (Iterable<StackWalker.StackFrame>) frames::iterator) {
                String name = frame.getClassName();
                if (name.equals(Meddling.class.getName()) || name.equals(Unbound.class.getName())) continue;
                // The door itself: his own methods, asking.
                if (door && name.equals(SylarEntity.class.getName())) continue;
                door = false;
                if (name.startsWith("com.mojang.brigadier.")) return Asker.GAME; // whatever ran it, somebody typed it
                if (found != null || game(name)) continue;
                if (name.startsWith("com.jayptucker.")) return Asker.OURS;
                found = Asker.MOD;
            }
            return found == null ? Asker.GAME : found;
        });
    }
    private static boolean game(String name) {
        for (String prefix : GAME) if (name.startsWith(prefix)) return true;
        return false;
    }

    /** Whether {@code id} belongs to neither the game nor this mod. */
    static boolean foreign(@Nullable ResourceLocation id) {
        return id != null && !id.getNamespace().equals("minecraft") && !id.getNamespace().equals("neoforge") && !id.getNamespace().equals(HeroesEvolved.MOD_ID);
    }
    static boolean ours(@Nullable ResourceLocation id) { return id != null && id.getNamespace().equals(HeroesEvolved.MOD_ID); }

    // ------------------------------------------------------------------
    // Effects and attributes
    // ------------------------------------------------------------------

    /** The attributes that keep a body where it is (or make it something else's size). */
    private static final Set<net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute>> FEET =
            Set.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED, Attributes.JUMP_STRENGTH, Attributes.STEP_HEIGHT, Attributes.MOVEMENT_EFFICIENCY);
    private static final Set<net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute>> BODY = Set.of(Attributes.GRAVITY, Attributes.SCALE);
    /** What other mods call an effect that holds without touching an attribute. Only read off a harmful effect of theirs. */
    private static final Pattern HOLDS = Pattern.compile("stun|root|freez|frozen|paraly|petrif|stasis|sleep|web|snare|entangl|bind|bound|immobil|slow|chain|shackle|trap|gravit|stagger|anchor|cage|imprison|halt");

    /** Whether {@code effect} would hold a body back at all, and whether it would as good as stop it. */
    static boolean slows(MobEffectInstance effect) {
        if (effect.is(MobEffects.LEVITATION) || pull(effect) < 0) return true;
        var id = BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value());
        return foreign(id) && effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && HOLDS.matcher(id.getPath()).find();
    }
    static boolean stops(MobEffectInstance effect) { return effect.is(MobEffects.LEVITATION) || pull(effect) <= -0.6 || pull(effect) == 0; }
    private static double pull(MobEffectInstance effect) {
        double[] sum = {0};
        effect.getEffect().value().createModifiers(effect.getAmplifier(), (attribute, modifier) -> { if (FEET.contains(attribute)) sum[0] += modifier.amount(); });
        return sum[0];
    }

    /** Takes off him whatever another mod has put on his speed, his weight or his size, and what shortens how far he sees a way to walk. */
    static void strip(SylarEntity s) {
        var eyes = s.getAttribute(Attributes.FOLLOW_RANGE);
        // (Another mod may hang its own on one of the game's effects, under the game's name: Apothic Attributes does on Blindness.)
        if (eyes != null && !eyes.getModifiers().isEmpty()) for (AttributeModifier modifier : List.copyOf(eyes.getModifiers()))
            if (!ours(modifier.id()) && modifier.amount() < 0) eyes.removeModifier(modifier.id());
        for (var attribute : FEET) strip(s, attribute, false);
        for (var attribute : BODY) strip(s, attribute, true);
    }
    private static void strip(SylarEntity s, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, boolean any) {
        var on = s.getAttribute(attribute);
        if (on == null || on.getModifiers().isEmpty()) return;
        for (AttributeModifier modifier : List.copyOf(on.getModifiers()))
            if (foreign(modifier.id()) && (any || modifier.amount() < 0)) on.removeModifier(modifier.id());
    }

    // ------------------------------------------------------------------
    // Whose hold is ours
    // ------------------------------------------------------------------

    /** Whether one of this mod's powers has {@code mob}'s time now: slowed, stopped, frozen in ice, or preserved. */
    static boolean held(Mob mob) {
        return TemporalMobTime.interval(mob) != 1 || CryoService.shouldPauseMob(mob) || ExpansionSkills.preserved(mob) || Heartbeat.frozen(mob);
    }

    /** Asked last, after everyone who might cancel his tick: only a power of ours may. The Dragon's too, while it is his. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void ticks(EntityTickEvent.Pre event) {
        if (!event.isCanceled() || event.getEntity().level().isClientSide || !(event.getEntity() instanceof Mob mob) || !guarded(mob) || held(mob)) return;
        event.setCanceled(false);
        if (mob instanceof SylarEntity s) s.unbound().attempt(null);
    }

    /** Sylar, or the Dragon he is wearing. */
    private static boolean guarded(Entity e) { return e instanceof SylarEntity || e instanceof EnderDragon dragon && EndBattle.nativeDragon(dragon); }

    // ------------------------------------------------------------------
    // Items
    // ------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void used(PlayerInteractEvent.EntityInteract event) {
        if (stops(event.getEntity(), event.getTarget(), event.getItemStack())) { event.setCancellationResult(InteractionResult.PASS); event.setCanceled(true); }
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void usedAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (stops(event.getEntity(), event.getTarget(), event.getItemStack())) { event.setCancellationResult(InteractionResult.PASS); event.setCanceled(true); }
    }

    /** Another mod's item, used on him: it never runs, so nothing of it is spent. If it does something to whatever it is used on, he saw. */
    private static boolean stops(Player player, Entity target, ItemStack stack) {
        if (stack.isEmpty() || !(player instanceof ServerPlayer p)) return false;
        noted(p, stack);
        Entity body = target instanceof EnderDragonPart part ? part.parentMob : target;
        if (!guarded(body) || !foreign(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return false;
        if (!(body instanceof SylarEntity s)) return true;
        if (s.ring() == null) return false;
        if (acts(stack)) s.unbound().attempt(p);
        return true;
    }

    private static final Map<Class<?>, Boolean> ACTS = new HashMap<>();
    /** Whether {@code stack}'s item is made to be used on a creature. */
    private static boolean acts(ItemStack stack) {
        return ACTS.computeIfAbsent(stack.getItem().getClass(), type -> {
            try {
                return !type.getMethod("interactLivingEntity", ItemStack.class, Player.class, LivingEntity.class, net.minecraft.world.InteractionHand.class)
                        .getDeclaringClass().getName().startsWith("net.minecraft.");
            } catch (ReflectiveOperationException | LinkageError e) { return false; }
        });
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void item(PlayerInteractEvent.RightClickItem event) { if (event.getEntity() instanceof ServerPlayer p) noted(p, event.getItemStack()); }
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void block(PlayerInteractEvent.RightClickBlock event) { if (event.getEntity() instanceof ServerPlayer p) noted(p, event.getItemStack()); }

    private static void noted(ServerPlayer p, ItemStack stack) {
        if (LIVE.isEmpty() || stack.isEmpty() || ours(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return;
        USES.put(p.getUUID(), new Use(p, p.serverLevel().getGameTime()));
    }

    /** Whoever within {@code reach} of {@code s} used something last, in the last {@code ticks}; null if nobody did. */
    static @Nullable ServerPlayer behind(SylarEntity s, double reach, int ticks) {
        long now = s.level().getGameTime();
        Use last = null;
        for (Use use : USES.values())
            if (now - use.at <= ticks && now >= use.at && (last == null || use.at > last.at) && use.by.isAlive() && !use.by.isRemoved() && use.by.level() == s.level()
                    && use.by.distanceTo(s) <= reach) last = use;
        return last == null ? null : last.by;
    }

    /** A block put down near him: if he turns out to be walled in, it was them. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (LIVE.isEmpty() || !(event.getEntity() instanceof ServerPlayer p)) return;
        for (SylarEntity s : LIVE)
            if (s.level() == p.level() && event.getPos().distToCenterSqr(s.position()) < 64) s.unbound().walled(p);
    }

    // ------------------------------------------------------------------
    // Every Sylar there is
    // ------------------------------------------------------------------

    /** Only this mod brings him into a world: a copy let out of somebody's jar is nobody. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void joins(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof SylarEntity s)) return;
        if (event.loadedFromDisk() || asker() != Asker.OURS) { event.setCanceled(true); return; }
        LIVE.add(s);
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (LIVE.isEmpty()) return;
        LIVE.removeIf(Entity::isRemoved);
        for (SylarEntity s : List.copyOf(LIVE)) if (event.getServer() == s.getServer()) s.unbound().tick();
        if (LIVE.isEmpty()) USES.clear();
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { LIVE.clear(); USES.clear(); }
}
