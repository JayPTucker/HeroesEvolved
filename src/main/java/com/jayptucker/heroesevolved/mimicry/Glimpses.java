package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.Ability;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What every mimic has just seen done. When anybody near does something, a gold outline of them doing it stays there for three seconds; the
 * last one's the bright one, and Copy That does it. Photographic keeps three of them for ten seconds, and crouching keeps one for a minute.
 */
public final class Glimpses {
    /** How near it has to be done, how long it stays, and how long one that's been kept does. */
    public static final double RANGE = 24;
    public static final int STAYS = 60, PHOTOGRAPHIC = 200, KEPT = 1200;

    static final class Seeing {
        final Glimpse what;
        long until;
        boolean kept;
        /** How many times they can do it. */
        int times = 1;
        Seeing(Glimpse what, long until) { this.what = what; this.until = until; }
    }
    private static final Map<UUID, List<Seeing>> EYES = new HashMap<>();
    /** The last thing anybody at all did, for whoever does it back to them. */
    private static final Map<Integer, Glimpse> LAST = new HashMap<>();

    private Glimpses() {}
    static long now(Entity e) { return e.level().getServer().overworld().getGameTime(); }

    // ---- What can be copied
    /**
     * Any of a power's five moves, and any skill that has a key. Nobody's Super, no signature, nothing of a mimic's own, and nothing of
     * Space-Time's: for that they have to have learned it from somebody.
     */
    public static boolean copyable(ResourceLocation power, AbilityAction action) {
        if (power == null || action == null || power.equals(ModAbilities.MIMICRY_ID) || power.equals(ModAbilities.TIME_MANIPULATION_ID)) return false;
        Ability ability = AbilityRegistry.ABILITIES.get(power);
        if (ability == null) return false;
        String id = action.definition().id().getPath();
        for (AbilityAction core : ability.actions().values()) if (core.definition().id().getPath().equals(id)) return true;
        return SkillCatalog.find(power.getPath(), id).filter(n -> n.active() && !n.innate() && !n.style() && !n.signature()).isPresent();
    }

    // ---- Where every move is written down
    /** {@code p} has just made a move: called once for each press that went off (ability/service/AbilityUseService). */
    public static void did(ServerPlayer p, ResourceLocation power, AbilityAction action, Press how) {
        String id = action.definition().id().getPath();
        // Copy That writes down what it copied, as it does it.
        if (power.equals(ModAbilities.MIMICRY_ID) || id.startsWith("mimicry_echo_")) {
            ResourceLocation being = MimicryService.channel(p);
            AbilitySlot slot = MimicryService.echoSlot(action);
            if (being == null || slot == null) return;
            power = being;
            action = AbilityRegistry.ABILITIES.get(being).actions().get(slot);
        }
        did(p, power, action, how, false);
    }
    static Glimpse did(ServerPlayer p, ResourceLocation power, AbilityAction action, Press how, boolean copied) {
        if (!copyable(power, action)) return null;
        ArmPosePayload.Playing doing = ArmPosePayload.gesture(p);
        Glimpse g = new Glimpse(p, power, action, MimicryService.waysOf(p, power), how, doing == null ? null : doing.pose(), 1, copied);
        LAST.put(p.getId(), g);
        InStep.did(p, g.key());
        seen(g);
        return g;
    }
    /** They've let go of it. */
    public static void let(ServerPlayer p, AbilityAction action) {
        Glimpse g = LAST.get(p.getId());
        if (g == null || !g.holding) return;
        AbilitySlot echo = MimicryService.echoSlot(action);
        String id = echo == null ? action.definition().id().getPath() : null;
        if (id == null || id.equals(g.key()) || id.equals(MimicMoves.Move.COPY.key)) { g.held = g.age(); g.holding = false; }
    }
    /** Something with a power that isn't a player has done something with it ({@code slot}: whichever of the five it's most like). */
    public static void did(LivingEntity who, ResourceLocation power, AbilitySlot slot) {
        Ability ability = AbilityRegistry.ABILITIES.get(power);
        AbilityAction action = ability == null ? null : ability.actions().get(slot);
        if (who.level().isClientSide || !copyable(power, action)) return;
        Glimpse g = new Glimpse(who, power, action, List.of(), Press.TAP, null, Casts.boss(who) ? 1 / 3.0 : 1, false);
        g.holding = false;
        LAST.put(who.getId(), g);
        seen(g);
    }
    /** Which of a power's five keys each thing a gifted mob does is most like. What stops time isn't there: nobody can copy that off a glimpse. */
    private static final Map<String, AbilitySlot> LIKE = new HashMap<>();
    static {
        String[] keys = {
                "tk_pin chain_lightning ice_lance fire_bolt radiant_heat ground_pound scream vanish matter_shield blood_mend water_whip vibe_blast apex_form",
                "tk_throw cold_snap fire_stream rock_throw blitz skyburst mind_spike assembled_crossfire shard_storm breach_step",
                "storm_surge firestorm meltdown_pulse embed sonic_burst dive force_push reckless_lunge sever drench beast_lunge",
                "gamma_lance pillar_ambush whirlwind dominate force_bubble",
                "tk_storm thunderstrike blizzard fault_line lightning_throw crescendo gale mind_crush geyser frequency_lock terrify"};
        for (int i = 0; i < keys.length; i++) for (String id : keys[i].split(" ")) LIKE.put(id, AbilitySlot.values()[i]);
    }
    public static void did(net.minecraft.world.entity.Mob mob, com.jayptucker.heroesevolved.gifted.MobMoves.Move move) {
        AbilitySlot slot = LIKE.get(move.id());
        if (slot != null) did(mob, move.power(), slot);
    }
    /** A creature has done what its sort do. */
    static void did(Entity who, Seen what) {
        if (who.level().isClientSide || who.level().getServer() == null) return;
        Glimpse before = LAST.get(who.getId());
        // A blaze throws three: that's one move.
        if (before != null && before.seen == what && before.age() < 12) return;
        Glimpse g = new Glimpse(who, what, who instanceof LivingEntity l && Casts.boss(l) ? 1 / 3.0 : 1);
        LAST.put(who.getId(), g);
        seen(g);
    }
    /** The last thing {@code who} did, if it was within {@code ticks}. */
    static Glimpse last(Entity who, int ticks) {
        Glimpse g = LAST.get(who.getId());
        return g != null && g.who == who && g.age() <= ticks ? g : null;
    }

    // ---- Who saw
    private static void seen(Glimpse g) {
        for (ServerPlayer p : g.who.level().getEntitiesOfClass(ServerPlayer.class, g.who.getBoundingBox().inflate(RANGE), q -> q != g.who && MimicMoves.mine(q))) {
            if (!MimicMoves.sees(p, g.who)) continue;
            see(p, g);
        }
    }
    static void see(ServerPlayer p, Glimpse g) {
        List<Seeing> all = EYES.computeIfAbsent(p.getUUID(), id -> new ArrayList<>());
        boolean photographic = SkillTreeService.has(p, MimicSkills.PHOTOGRAPHIC);
        int most = photographic ? 3 : 1, stays = photographic ? PHOTOGRAPHIC : STAYS;
        all.add(new Seeing(g, now(p) + stays));
        List<Seeing> fresh = all.stream().filter(s -> !s.kept).toList();
        for (int i = 0; i < fresh.size() - most; i++) { all.remove(fresh.get(i)); gone(p, fresh.get(i).what); }
        if (MimicryService.themselves(p)) MimicMoves.privately(p, Piece.MIMIC_GLIMPSE, g.at, g.at.add(g.aim), stays / 20.0, g.who, g.id);
        MimicryService.syncSoon(p);
        Alongside.saw(p, g);
        MetEveryone.saw(p, g);
        Chorus.saw(p, g);
    }
    private static void gone(ServerPlayer p, Glimpse g) { MimicMoves.privately(p, Piece.MIMIC_GONE, g.at, g.at, 1, null, g.id); }

    // ---- What they've got to copy
    private static List<Seeing> of(ServerPlayer p) {
        List<Seeing> all = EYES.get(p.getUUID());
        if (all == null) return List.of();
        long now = now(p);
        all.removeIf(s -> now > s.until || s.what.who.level() != p.level() && !s.kept);
        return all;
    }
    /** The bright one: the last thing they saw, or whatever they've kept when there's nothing fresher. */
    public static Glimpse bright(ServerPlayer p) { Seeing s = brightest(p); return s == null ? null : s.what; }
    private static Seeing brightest(ServerPlayer p) {
        List<Seeing> all = of(p);
        for (int i = all.size() - 1; i >= 0; i--) if (!all.get(i).kept && Copies.wait(p, all.get(i).what) <= 0) return all.get(i);
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).kept && Copies.wait(p, all.get(i).what) <= 0) return all.get(i);
        return all.isEmpty() ? null : all.getLast();
    }
    /** How many they have waiting. */
    public static int count(ServerPlayer p) { return of(p).size(); }
    static boolean kept(ServerPlayer p, Glimpse g) { return of(p).stream().anyMatch(s -> s.what == g && s.kept); }
    /** It has stepped into them. */
    static void used(ServerPlayer p, Glimpse g) {
        List<Seeing> all = EYES.get(p.getUUID());
        if (all != null) all.removeIf(s -> s.what == g && --s.times <= 0);
        MimicryService.syncSoon(p);
    }
    /** It's theirs for a minute, to do once. */
    static boolean keep(ServerPlayer p) {
        Seeing s = of(p).stream().filter(x -> !x.kept).reduce((a, b) -> b).orElse(null);
        if (s == null) return false;
        for (Seeing old : List.copyOf(of(p))) if (old.kept) { EYES.get(p.getUUID()).remove(old); gone(p, old.what); }
        s.kept = true;
        s.until = now(p) + KEPT;
        MimicMoves.privately(p, Piece.MIMIC_KEPT, s.what.at, p.position(), KEPT / 20.0, p, s.what.id);
        MimicryService.syncSoon(p);
        return true;
    }

    /** One that's given to them, to do {@code times} over. */
    static void gives(ServerPlayer p, Glimpse g, int times) {
        see(p, g);
        for (Seeing s : of(p)) if (s.what == g) { s.kept = true; s.until = now(p) + KEPT; s.times = times; }
        MimicMoves.privately(p, Piece.MIMIC_KEPT, g.at, p.position(), KEPT / 20.0, p, g.id);
    }

    static void tick(long now) {
        if (now % 20 != 0) return;
        LAST.values().removeIf(g -> g.age() > 200 || g.who.isRemoved());
        for (UUID id : List.copyOf(EYES.keySet())) {
            List<Seeing> all = EYES.get(id);
            all.removeIf(s -> now > s.until);
            if (all.isEmpty()) EYES.remove(id);
        }
    }
    static void forget(ServerPlayer p) { EYES.remove(p.getUUID()); LAST.remove(p.getId()); }
    static void clear() { EYES.clear(); LAST.clear(); }
    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path); }
}
