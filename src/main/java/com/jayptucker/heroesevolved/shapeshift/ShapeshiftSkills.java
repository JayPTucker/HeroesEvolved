package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Shapeshifting's skill tree: three branches, each open from the start. <b>Beast</b>, parts that fight; <b>Mask</b>, being somebody else;
 * <b>Naturalist</b>, who they've met. Ids are the older trees' wherever a skill is still what it was. Every passive changes a move where
 * the move already decides something: the core asks the questions at the bottom of this class.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ShapeshiftSkills {
    // Beast
    public static final String AMBUSH = "shapeshifting_ambush", FERAL_HAND = "shapeshifting_feral_hand", NATURAL_WEAPONS = "shapeshifting_1_0", TWO_LEFT = "shapeshifting_two_left_arms", LONG_ARM = "shapeshifting_long_arm",
            EIGHT = "shapeshifting_eight_of_them", GIDDY_UP = "shapeshifting_giddy_up", APEX_FORM = "shapeshifting_apex_form", HEDGEHOG = "shapeshifting_hedgehog", ROOM_FOR_TWO = "shapeshifting_room_for_two",
            CHIMERA = "shapeshifting_chimera", PACK_LEADER = "shapeshifting_pack_leader";
    // Mask
    public static final String BLEND_IN = "shapeshifting_0_0", SHED = "shapeshifting_shed", BORROWED_FACE = "shapeshifting_2_1", GLANCE = "shapeshifting_at_a_glance", MIXED_COMPANY = "shapeshifting_mixed_company",
            PERFECT_COPY = "shapeshifting_2_0", DOPPELGANGER = "shapeshifting_doppelganger", SOCIAL = "shapeshifting_social_engineering", FACELESS = "shapeshifting_faceless";
    // Naturalist
    public static final String FIELD_NOTES = "shapeshifting_field_notes", LEND_A_PAW = "shapeshifting_lend_a_paw", SECOND_SKIN = "shapeshifting_0_2", ACQUIRED_TASTE = "shapeshifting_acquired_taste",
            PECKING_ORDER = "shapeshifting_pecking_order", TWO_HEADS = "shapeshifting_two_heads", LOUD_MOUTH = "shapeshifting_loud_mouth", FEATHER = "shapeshifting_birds_of_a_feather", TROPHY_ROOM = "shapeshifting_trophy_room";

    public static final int APEX_TICKS = 240, BORROW_TICKS = 160;
    public static final double APEX_SCALE = 2.5, FACELESS_CROWD = 8, FACELESS_REACH = 4;
    private static final ResourceLocation APEX_SIZE = id("shapeshift_apex_size"), APEX_HEALTH = id("shapeshift_apex_health"), APEX_ATTACK = id("shapeshift_apex_attack");
    private static final Map<UUID, Long> APEXES = new HashMap<>(), ATE = new HashMap<>();

    private ShapeshiftSkills() {}
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path); }
    static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }
    private static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }

    /** A node's own key, by what it's called. */
    public static AbilityAction action(SkillCatalog.Node node) {
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> canUse(c.player(), node.id()))
                .activate(c -> {
                    boolean done = activate(c.player(), node.id(), c.abilityLevel());
                    if (done) MasteryService.markPowerUse(c.player(), ModAbilities.SHAPESHIFTING_ID);
                    return done;
                })
                // Feral Hand's horn and jaw: free presses within two seconds of the strike before.
                .followUp(c -> node.id().equals(FERAL_HAND) && FeralHand.next(c.player(), c.abilityLevel())).build();
    }
    /** Whether a skill can be used now. Each says why not, so a refused press costs nothing. */
    static boolean canUse(ServerPlayer p, String what) {
        if (!ShapeMoves.mine(p) || Parts.PARTS.spent(p)) return false;
        return switch (what) {
            case APEX_FORM -> !apex(p) && room(p);
            case LEND_A_PAW -> friend(p) != null || ShapeMoves.refuse(p, "nobody_to_lend");
            default -> true;
        };
    }
    static boolean activate(ServerPlayer p, String what, int tier) {
        return switch (what) {
            case SHED -> shed(p);
            case APEX_FORM -> apexForm(p);
            case BORROWED_FACE -> ShapeshiftTricks.borrowFace(p);
            case DOPPELGANGER -> ShapeshiftTricks.doppelganger(p);
            case FERAL_HAND -> FeralHand.start(p, tier);
            case PECKING_ORDER -> PeckingOrder.cast(p);
            case LEND_A_PAW -> lend(p);
            default -> false;
        };
    }

    // ---- Beast
    private static boolean room(ServerPlayer p) {
        var big = net.minecraft.world.entity.player.Player.STANDING_DIMENSIONS.scale((float) APEX_SCALE);
        return p.level().noCollision(p, big.makeBoundingBox(p.position()).deflate(1e-4)) || ShapeMoves.refuse(p, "apex_room");
    }
    /** Apex Form: two and a half times the size, for twelve seconds, and all four of their parts at once, the ones on their keys. */
    static boolean apexForm(ServerPlayer p) {
        if (ShapeshiftService.morphed(p) && !ShapeshiftService.revert(p) || !room(p)) return false;
        float fraction = p.getHealth() / p.getMaxHealth();
        Parts.PARTS.everything(p, APEX_TICKS);
        modifier(p, Attributes.SCALE, APEX_SIZE, APEX_SCALE - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        float target = Math.min(ShapeshiftForms.healthCap(5, true), p.getMaxHealth() * (float) APEX_SCALE);
        modifier(p, Attributes.MAX_HEALTH, APEX_HEALTH, target - p.getMaxHealth(), AttributeModifier.Operation.ADD_VALUE);
        modifier(p, Attributes.ATTACK_DAMAGE, APEX_ATTACK, 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        p.setHealth(Math.max(1, fraction * p.getMaxHealth()));
        p.refreshDimensions();
        APEXES.put(p.getUUID(), now(p) + APEX_TICKS);
        ShapeMoves.show(p, Piece.SHIFT_HERD, p.position(), p.position(), 6, p);
        ShapeMoves.pose(p, ArmPose.SHIFT_APEX, 24);
        ShapeMoves.sound(p, p.position(), SoundEvents.RAVAGER_ROAR, 1.4F, .6F);
        CameraShakePayload.sendAround(p.serverLevel(), p.position(), 24, .6F, 12);
        return true;
    }
    public static boolean apex(ServerPlayer p) { return APEXES.containsKey(p.getUUID()); }
    static void endApex(ServerPlayer p) {
        if (APEXES.remove(p.getUUID()) == null) return;
        Parts.PARTS.everything(p, 0);
        float fraction = p.getMaxHealth() <= 0 ? 1 : p.getHealth() / p.getMaxHealth();
        for (var a : List.of(Attributes.SCALE, Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE)) {
            var instance = p.getAttribute(a);
            if (instance != null) for (ResourceLocation id : List.of(APEX_SIZE, APEX_HEALTH, APEX_ATTACK)) instance.removeModifier(id);
        }
        if (p.isAlive()) p.setHealth(Math.max(.5F, fraction * p.getMaxHealth()));
        p.refreshDimensions();
    }
    private static void modifier(ServerPlayer p, Holder<Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation op) {
        var instance = p.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(id);
        instance.addTransientModifier(new AttributeModifier(id, amount, op));
    }

    // ---- Mask
    /** Back into whatever they were before this (or their own body) without breaking stride, and whoever was after them isn't. */
    static boolean quickChange(ServerPlayer p) {
        ShapeshiftForm previous = ShapeshiftService.previous(p);
        boolean morphed = ShapeshiftService.morphed(p);
        if (previous == null && !morphed) { ShapeshiftService.say(p, "no_previous"); return false; }
        List<Mob> hunters = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(ShapeshiftService.HUNTER_SCAN), mob -> mob.isAlive() && ShapeshiftService.targets(mob, p));
        boolean done = previous == null ? ShapeshiftService.revert(p) : ShapeshiftService.morph(p, previous);
        if (!done) return false;
        ShapeshiftService.Morph morph = ShapeshiftService.wearing(p);
        for (Mob mob : hunters) {
            if (morph != null) morph.hunters.remove(mob.getUUID());
            ShapeshiftService.lose(mob, p);
        }
        return true;
    }
    /** Out of a grab, a web or a hold: they've got the empty skin, and the shifter's three blocks back. */
    static boolean shed(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        ShapeshiftTricks.decoy(p);
        if (p.isPassenger()) p.stopRiding();
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        ShapeshiftInstinct.release(p);
        BlockPos.betweenClosedStream(p.getBoundingBox().inflate(.3)).forEach(pos -> { if (level.getBlockState(pos).is(Blocks.COBWEB)) level.destroyBlock(pos, false); });
        Vec3 to = SpeedService.swept(p, ShapeMoves.forward(p).scale(-3));
        p.teleportTo(level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
        p.absMoveTo(to.x, to.y, to.z);
        p.fallDistance = 0;
        ShapeshiftService.say(p, "shed_free");
        return true;
    }
    /** Among three or more of the worn shape's kind: no Suspicion rises, and far shots miss. */
    public static boolean crowded(ServerPlayer p) {
        if (!has(p, FACELESS)) return false;
        String kin = ShapeshiftService.kin(p);
        if (kin == null || kin.startsWith("player:")) return false;
        return p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(FACELESS_CROWD), mob -> mob.isAlive() && kin.equals(ShapeshiftForms.kin(mob))).size() >= 3;
    }
    /** Mixed Company: whoever's beside them is one as well, for twenty seconds. */
    static void company(ServerPlayer p, ShapeshiftForm form) {
        if (!has(p, MIXED_COMPANY) || form.person()) return;
        for (ServerPlayer f : ShapeMoves.friends(p, PartGeometry.BESIDE)) ShapeshiftService.lend(f, form, PartGeometry.MIXED);
    }

    // ---- Naturalist
    /** Field Notes: somebody they've never been before. It does them good, and they know where to look next. */
    static void met(ServerPlayer p, ShapeshiftForm form) {
        if (!Bestiary.meet(p, form) || !has(p, FIELD_NOTES)) return;
        p.heal(PartGeometry.NOTES_HEAL);
        Mob next = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(PartGeometry.NOTES, 40, PartGeometry.NOTES), m -> m.isAlive() && !(m instanceof ShapeDecoy) && !Bestiary.knows(p, m.getType()) && ShapeshiftService.refusal(p, m) == null)
                .stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(p))).orElse(null);
        if (next == null) { ShapeMoves.say(p, "shapeshift.heroesevolved.notes_none"); return; }
        Vec3 d = next.position().subtract(p.position());
        String way = List.of("south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east").get(Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-d.x, d.z)) / 45), 8));
        p.displayClientMessage(Component.translatable("shapeshift.heroesevolved.notes", next.getType().getDescription(), (int) Math.round(d.horizontalDistance()), Component.translatable("shapeshift.heroesevolved.way." + way)), false);
        com.jayptucker.heroesevolved.effects.PrivateGlow.glow(p, next, 200);
    }
    private static @Nullable ServerPlayer friend(ServerPlayer p) {
        LivingEntity seen = Targeting.livingEntityInSight(p, PartGeometry.LEND, e -> e instanceof ServerPlayer f && ShapeMoves.friends(p, PartGeometry.LEND).contains(f));
        return seen instanceof ServerPlayer f ? f : ShapeMoves.friends(p, 5).stream().min(Comparator.comparingDouble(f -> f.distanceToSqr(p))).orElse(null);
    }
    /** Lend a Paw: whichever part they grew last, or the arm on their key, on a friend. */
    static boolean lend(ServerPlayer p) {
        ServerPlayer f = friend(p);
        if (f == null) return false;
        Parts.Worn w = Parts.PARTS.all(p).stream().filter(x -> !x.lent).max(Comparator.comparingLong(x -> x.since)).orElse(null);
        ShapeshiftForm form = w != null ? w.form : Bestiary.chosen(p, Slot.ARM);
        PartKind kind = w != null ? w.kind : Bestiary.part(p, form, Slot.ARM);
        if (kind == null) return false;
        Parts.PARTS.lend(f, form, kind, PartGeometry.LENT);
        ShapeMoves.pose(p, ArmPose.SHIFT_LEND, 14);
        ShapeMoves.show(p, Piece.SHIFT_LEND, ShapeMoves.hand(p), ShapeMoves.middle(f), 8, f, kind.ordinal());
        ShapeMoves.sound(p, f.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, 1.2F);
        ShapeMoves.say(f, "shapeshift.heroesevolved.lent_" + kind.key(), PartGeometry.LENT / 20);
        return true;
    }
    /** Acquired Taste: with its head on, they can eat what it eats. */
    static boolean eats(ServerPlayer p, ItemStack stack) {
        Parts.Worn head = Parts.PARTS.worn(p, Slot.HEAD);
        ShapeshiftForm form = head != null ? head.form : ShapeshiftService.worn(p);
        if (form == null || !form.creature() || stack.isEmpty()) return false;
        LivingEntity e = ShapeshiftForms.example(p.serverLevel(), form.type());
        boolean jaws = PartKind.of(e, Slot.HEAD) == PartKind.JAWS;
        if (e instanceof Animal a && a.isFood(stack)) return true;
        return jaws ? stack.is(Items.BONE) || stack.is(net.minecraft.tags.ItemTags.MEAT) || stack.is(net.minecraft.tags.ItemTags.FISHES) || stack.is(Items.ROTTEN_FLESH)
                : stack.is(Items.SHORT_GRASS) || stack.is(Items.TALL_GRASS) || stack.is(Items.FERN) || stack.is(net.minecraft.tags.ItemTags.LEAVES) || stack.is(net.minecraft.tags.ItemTags.SMALL_FLOWERS) || stack.is(Items.HAY_BLOCK) || stack.is(Items.WHEAT);
    }
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void eat(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !has(p, ACQUIRED_TASTE) || !ShapeMoves.mine(p) || !eats(p, e.getItemStack())) return;
        if (now(p) - ATE.getOrDefault(p.getUUID(), -1000L) >= PartGeometry.TASTE_AGAIN && (p.getHealth() < p.getMaxHealth() || p.getFoodData().needsFood())) {
            ATE.put(p.getUUID(), now(p));
            e.getItemStack().consume(1, p);
            p.heal(2);
            p.getFoodData().eat(3, .5F);
            p.swing(InteractionHand.MAIN_HAND, true);
            ShapeMoves.sound(p, p.position(), SoundEvents.GENERIC_EAT, 1, .8F);
        }
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }
    /** Birds of a Feather: they know three things that fly, so they've got the idea by now. */
    static boolean feathered(ServerPlayer p) {
        if (!has(p, FEATHER)) return false;
        return Bestiary.met(p).stream().map(f -> ShapeshiftForms.example(p.serverLevel(), f.type())).filter(e -> e != null && (ShapeshiftTraits.of(e).contains(ShapeshiftTraits.Trait.FLIGHT) || ShapeshiftTraits.of(e).contains(ShapeshiftTraits.Trait.FLUTTER) || e instanceof net.minecraft.world.entity.animal.FlyingAnimal || e instanceof net.minecraft.world.entity.FlyingMob || e instanceof net.minecraft.world.entity.animal.Chicken || e instanceof net.minecraft.world.entity.ambient.Bat)).count() >= 3;
    }

    // ---- Questions the core asks
    /** Suspicion gained, after Blend In and Faceless. */
    static float suspicionGain(ServerPlayer p, float amount, boolean person) { return crowded(p) ? 0 : has(p, BLEND_IN) ? amount * 2 / 3F : amount; }
    static float decay(ServerPlayer p, boolean person) { return has(p, BLEND_IN) ? 2 : 1; }
    static int loseSight(ServerPlayer p) { return has(p, BLEND_IN) ? ShapeshiftService.LOSE_SIGHT_TICKS / 2 : ShapeshiftService.LOSE_SIGHT_TICKS; }
    /** The share of the form's health a single blow must take to break it (Second Skin: half). */
    static float heavyBlow(ServerPlayer p) { return has(p, SECOND_SKIN) ? .5F : ShapeshiftSuspicion.HEAVY_BLOW; }
    /** Instinct's damage factor: half as much again for the first one within a second of a change, or two with Ambush Shift. */
    static float ambush(ServerPlayer p) {
        long changed = ShapeshiftService.lastChange(p);
        if (changed < 0 || now(p) - changed > (has(p, AMBUSH) ? PartGeometry.AMBUSH : PartGeometry.FRESH)) return 1;
        ShapeshiftService.spendChange(p);
        return (float) PartGeometry.FRESH_HITS;
    }
    /** At a Glance: no waiting. */
    static boolean glance(ServerPlayer p) { return has(p, GLANCE); }
    static double studyReach(ServerPlayer p) { return glance(p) ? PartGeometry.GLANCE : ShapeshiftService.STUDY_REACH; }
    static int familiarTicks(ServerPlayer p) { return has(p, SOCIAL) ? 600 : 200; }
    static boolean social(ServerPlayer p) { return has(p, SOCIAL); }
    public static boolean perfectCopy(ServerPlayer p) { return has(p, PERFECT_COPY); }

    /** Ends everything this class holds on a player (death, logout, respec, losing the power). */
    public static void forget(ServerPlayer p) { endApex(p); FeralHand.forget(p); ATE.remove(p.getUUID()); }
    static void clear() { APEXES.clear(); ATE.clear(); }

    // ---- Events
    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) {
        // Walked over copies: ending a form takes entries off this map.
        for (var e : List.copyOf(APEXES.entrySet())) {
            ServerPlayer p = event.getServer().getPlayerList().getPlayer(e.getKey());
            if (p == null) { APEXES.remove(e.getKey()); continue; }
            if (now(p) >= e.getValue()) endApex(p);
        }
    }
    /** Faceless: far shots miss. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void guard(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var source = event.getSource();
        if (source.getDirectEntity() instanceof Projectile && source.getEntity() != null && source.getEntity().distanceTo(p) > FACELESS_REACH && crowded(p)) event.setCanceled(true);
    }
    /** Pack Leader, all of something: its own kind join in on whoever they strike; as a raider, raiders do; and wolves always will. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void pack(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || !has(p, PACK_LEADER)) return;
        ShapeshiftForm worn = ShapeshiftService.worn(p);
        LivingEntity victim = event.getEntity();
        if (worn == null || !worn.creature() || victim == p) return;
        String kin = ShapeshiftService.kin(p), theirs = ShapeshiftForms.kin(victim);
        for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(PartGeometry.HERD), m -> m != victim && m.isAlive() && !(m instanceof ShapeDecoy)
                && (m instanceof Wolf w && !w.isOwnedBy(victim) || "raider".equals(kin) && m instanceof Raider || ShapeshiftForms.kin(m).equals(kin) && !theirs.equals(kin)))) mob.setTarget(victim);
    }
}
