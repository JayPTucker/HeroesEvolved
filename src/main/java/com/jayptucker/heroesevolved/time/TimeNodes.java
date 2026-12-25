package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Space-Time's tree as the code knows it: every node's id, the ones that go on a key ({@link #action}), who has which
 * ({@link #holders}), and Hold That Thought. The rest act by being learned, wherever the move they change is.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TimeNodes {
    private static final String PREFIX = "time_manipulation_";
    /** Hold That Thought: how far, for how long, and the share that is still felt when it is up. */
    static final double THOUGHT_REACH = 24;
    public static final int THOUGHT = 120;
    static final float FELT = .5F;

    /** Everybody seen using the power lately (a test's player is in no list), and who holds which node, worked out once a second. */
    private static final Map<UUID, ServerPlayer> SEEN = new HashMap<>();
    private static final Map<String, List<ServerPlayer>> HOLDERS = new HashMap<>();
    private static List<ServerPlayer> wielders = List.of();
    private static long asked = -1000;

    private static final class Thought {
        final ServerPlayer owner; final LivingEntity friend; final long until; float sum;
        Thought(ServerPlayer owner, LivingEntity friend, long until) { this.owner = owner; this.friend = friend; this.until = until; }
    }
    private static final Map<UUID, Thought> THOUGHTS = new HashMap<>();

    private TimeNodes() {}

    public static String id(String node) { return PREFIX + node; }

    // ---- The ones on a key

    /** The action of one of the tree's active nodes. */
    public static AbilityAction action(SkillCatalog.Node node) {
        String id = node.id().substring(PREFIX.length());
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> canUse(c, id)).activate(c -> activate(c, id))
                .followUp(c -> { Press.down(c.player(), node.id()); return followUp(c, id); })
                .release(c -> Press.up(c.player(), node.id())).build();
    }

    private static boolean canUse(AbilityUseContext c, String id) {
        ServerPlayer p = c.player();
        if (p.isPassenger() || !PowerRules.canAct(p) || !TimeMoves.free(p)) return false;
        return switch (id) {
            case "stopped_clock" -> StoppedClock.canUse(p);
            case "singularity" -> !SingularityService.active(p);
            case "shortcut" -> Shortcut.canUse(p);
            case "hold_that_thought" -> thoughtOf(p) != null;
            default -> true;
        };
    }
    private static boolean activate(AbilityUseContext c, String id) {
        ServerPlayer p = c.player();
        boolean done = switch (id) {
            case "stasis_seal" -> SpaceTimeSkills.seal(p);
            case "stopped_clock" -> StoppedClock.start(p);
            case "singularity" -> SingularityService.activate(p, c.abilityLevel());
            case "shortcut" -> Shortcut.start(p, c.abilityLevel());
            case "spatial_anchor" -> c.modifierHeld() ? SpaceTimeService.remember(p) : SpaceTimeService.recall(p);
            case "fast_forward" -> SpaceTimeSkills.fastForward(p);
            case "hold_that_thought" -> think(p, thoughtOf(p));
            default -> false;
        };
        if (done) TimeMoves.used(p, Press.TAP);
        return done;
    }
    private static boolean followUp(AbilityUseContext c, String id) {
        ServerPlayer p = c.player();
        return switch (id) {
            case "stasis_seal" -> SpaceTimeSkills.throwSeal(p);
            case "stopped_clock" -> StoppedClock.resume(p);
            case "shortcut" -> Shortcut.next(p, c.abilityLevel());
            default -> false;
        };
    }

    // ---- Who has what

    /** Somebody pressed one of its keys, or stood in a test. */
    static void seen(ServerPlayer p) { if (SEEN.put(p.getUUID(), p) != p) asked = -1000; }

    private static void look(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now - asked < 20 && now >= asked) return;
        asked = now;
        HOLDERS.clear();
        SEEN.values().removeIf(ServerPlayer::isRemoved);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (SpaceTimeService.wields(p)) SEEN.put(p.getUUID(), p);
        wielders = SEEN.values().stream().filter(SpaceTimeService::wields).toList();
    }
    /** Everyone who has the power now. */
    static List<ServerPlayer> wielders() { return wielders; }
    /** Everyone who has the power and this node: cheap enough to ask at every blow. */
    static List<ServerPlayer> holders(String node) {
        return wielders.isEmpty() ? List.of() : HOLDERS.computeIfAbsent(node, n -> wielders.stream().filter(p -> TimeMoves.has(p, n)).toList());
    }

    // ---- Hold That Thought

    private static LivingEntity thoughtOf(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, THOUGHT_REACH, t -> Allies.allied(p, t) && !THOUGHTS.containsKey(t.getUUID()));
    }

    /** Nothing that hits {@code friend} happens yet. */
    public static boolean think(ServerPlayer p, LivingEntity friend) {
        if (friend == null) return false;
        THOUGHTS.put(friend.getUUID(), new Thought(p, friend, p.getServer().overworld().getGameTime() + THOUGHT));
        TimeMoves.pose(p, ArmPose.TIME_THOUGHT, 16);
        TimeMoves.show(p, Piece.TIME_THOUGHT, friend.position(), friend.getEyePosition(), friend.getBbHeight(), friend);
        TimeMoves.sound(p, friend.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .8F);
        if (friend instanceof ServerPlayer other) TimeMoves.say(other, "time.heroesevolved.thought", p.getDisplayName());
        return true;
    }
    public static boolean waiting(LivingEntity friend) { return THOUGHTS.containsKey(friend.getUUID()); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hurt(LivingIncomingDamageEvent event) {
        Thought thought = THOUGHTS.isEmpty() ? null : THOUGHTS.get(event.getEntity().getUUID());
        if (thought == null || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || event.getAmount() <= 0) return;
        LivingEntity t = event.getEntity();
        float amount = event.getAmount();
        if (!event.getSource().is(DamageTypeTags.BYPASSES_ARMOR))
            amount = CombatRules.getDamageAfterAbsorb(t, amount, event.getSource(), t.getArmorValue(), (float) t.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        thought.sum += amount;
        event.setCanceled(true);
        t.level().playSound(null, t.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, net.minecraft.sounds.SoundSource.PLAYERS, .6F, .7F);
    }

    /** It is up: they feel half of it, and never enough to end them. */
    private static void over(Thought thought) {
        LivingEntity t = thought.friend;
        if (!t.isAlive() || t.isRemoved()) return;
        float felt = Math.min(thought.sum * FELT, t.getHealth() - 1);
        TimeMoves.show(thought.owner, Piece.SECOND_SPENT, t.getBoundingBox().getCenter(), t.getEyePosition(), 1.6, t);
        if (felt <= 0) return;
        t.invulnerableTime = 0;
        t.hurt(t.damageSources().magic(), felt);
    }

    static void tick(MinecraftServer server) {
        look(server);
        if (THOUGHTS.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (Thought thought : List.copyOf(THOUGHTS.values()))
            if (now >= thought.until || !thought.friend.isAlive() || thought.friend.isRemoved()) { THOUGHTS.remove(thought.friend.getUUID()); over(thought); }
    }
    static void forget(ServerPlayer p) {
        SEEN.remove(p.getUUID()); asked = -1000;
        THOUGHTS.values().removeIf(t -> t.owner == p || t.friend == p);
    }
    static void clear() { SEEN.clear(); HOLDERS.clear(); wielders = List.of(); asked = -1000; THOUGHTS.clear(); }
}
