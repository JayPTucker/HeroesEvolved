package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sylar's last cut, on the server (docs/the-living-seal.md, "His death and the black hole"; the beats and places are
 * {@link LastCutGeometry}'s). With his last strength he pulls everyone here to the island's heart, so it always plays on
 * open, level ground, wherever the fight ended. Whoever lands his last hit, the one who finishes him is shown as the Space-Time owner:
 * how it would have ended is seen first ({@link Undone}), and then they blink in before him and run him through face to face
 * with Hiro's sword. With no Space-Time owner here, whoever
 * struck last does it with the best sword they carry (or, with none, whoever here has one). He takes hold of the blade;
 * it glows and bursts off the hilt, throwing them back with its shards in them (Hiro's sword is left a hilt; any other
 * sword is gone). Everyone else here runs to them, sees to them and gets them up ({@link #runs}), and he cracks. Everyone here watches it as a film ({@link LastCutPayload}); nothing hurts them and no
 * power answers them while it plays, through his last words and his hole, until the hole has them
 * ({@link #leave}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LastCut {
    /** Everyone watching the film now, in the order the hole will sweep them in, as the players they are. */
    private static final Map<UUID, ServerPlayer> SCENE = new LinkedHashMap<>();

    final ServerLevel level;
    final SylarEntity sylar;
    /** Who runs him through, or null with nobody here carrying a sword (he cracks on his own). */
    @Nullable ServerPlayer stabber;
    /** They blink in (a Space-Time owner); anyone else rushes in. */
    final boolean blink;
    /** The blade is Hiro's sword (left a hilt), not one of their own (gone). */
    final boolean hiro;
    /** The blade as it is drawn going in. */
    final ItemStack blade;
    /** Where he stands for it, at the island's heart, and the way from him to the stabber (flat). */
    final Vec3 ground, facing;
    /** Where the hole will hang, over where he stands for it. */
    final Vec3 core;
    /** Where the stabber was as they blinked, and how far the burst throws them. */
    Vec3 left;
    final double thrown;
    /** Level ground the burst throws the stabber to, where they slide to a stop, or null with no stabber. */
    @Nullable Vec3 land;
    /** Where on the way they hit the ground: {@link #land} itself where there is no level ground to slide on. */
    private @Nullable Vec3 down;
    /** Everyone else here, running to the stabber once they are down, or empty with nobody who can. */
    List<LastCutGeometry.Run> runs = List.of();
    /** The game tick of his last hit: the film's start. */
    long start;
    /** Peter and Claire, if they came: they face him after this, before his last words. Null with neither. */
    @Nullable Reckoning reckoning;
    private boolean burst;
    /** Who here can stop time, and tries to in the hole's pull ({@link HaltGeometry}): the stabber if they can; or null. */
    private @Nullable ServerPlayer holder;
    /** How it would have ended, first ({@link UndoneGeometry}): null with nobody here who can stop time, or with that scene switched off. */
    @Nullable Undone undone;
    /** The console's showing (DeathRehearsal): seen and heard the same, with no sword lost and time left whole. */
    private boolean show;

    private LastCut(ServerLevel level, SylarEntity sylar, @Nullable ServerPlayer stabber, boolean blink, ItemStack blade,
                    Vec3 ground, Vec3 facing, double thrown, double floor) {
        this.level = level;
        this.sylar = sylar;
        this.stabber = stabber;
        this.blink = blink;
        this.blade = blade;
        this.hiro = blade.is(ModItems.HIRO_SWORD.get());
        this.ground = ground;
        this.facing = facing;
        this.core = com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.spot(ground, floor);
        this.thrown = thrown;
        this.left = stabber == null ? ground : stabber.position();
        this.start = level.getGameTime();
    }

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    /**
     * Whether {@code p} is in his death's scene (the cut, his last words, the hole) and not yet taken. True with its film
     * switched off too, for the moments the hole needs: this is what keeps them unhurt and out of the End's exit while
     * it drags them, and the order it takes them in. Never empty it because no film plays ({@link #send} asks that).
     */
    public static boolean watching(ServerPlayer p) { return SCENE.containsKey(p.getUUID()); }

    /** Everyone watching, in the order the hole sweeps them in. */
    public static List<ServerPlayer> scene() { return List.copyOf(SCENE.values()); }

    /** The film's scene now, for whoever the hole takes: null with none. */
    private static @Nullable LastCut last;

    /** Who tries to stop time in the hole's pull, still here to; or null. */
    public static @Nullable ServerPlayer holder() {
        return last == null || last.holder == null || !watching(last.holder) || last.holder.isSpectator() ? null : last.holder;
    }

    /** What the hole needs to know of them as it turns on everyone (endgame/hole/Inrush). */
    public static com.jayptucker.heroesevolved.endgame.hole.Inrush.Cues cues() {
        ServerPlayer holder = holder(), wounded = last == null ? null : last.stabber;
        return new com.jayptucker.heroesevolved.endgame.hole.Inrush.Cues(Reckoning.pairing(), HaltGeometry.at(Reckoning.casting()),
                holder == null ? null : holder.getUUID(), wounded == null ? null : wounded.getUUID());
    }

    /** {@code id} is out of the film: taken by the hole, gone from the End, or logged out. */
    public static void leave(UUID id) { SCENE.remove(id); }

    /** Nobody is watching any more: the fight called off in it (EndBattle's clean-up), the console's resets, and tests. */
    public static void forget() { SCENE.clear(); last = null; }

    // ------------------------------------------------------------------
    // Beginning it
    // ------------------------------------------------------------------

    /**
     * He is down to the last of his strength, or ({@code spent}) they are all out of lives: who runs him through, where, and
     * the film for {@code watching} (everyone here). With {@code killer} the one who struck last.
     */
    static LastCut begin(ServerLevel level, SylarEntity sylar, List<ServerPlayer> watching, @Nullable Entity killer, double floor, boolean spent) {
        return begin(level, sylar, watching, killer, floor, spent, false,
                Cutscenes.on(Cutscene.UNDONE) && Cutscenes.on(Cutscene.DEATH));
    }

    /** The console showing it to {@code p} (DeathRehearsal), who runs him through with Hiro's sword, carried or not. */
    static LastCut show(ServerLevel level, SylarEntity sylar, ServerPlayer p, double floor, boolean undone) {
        return begin(level, sylar, List.of(p), p, floor, false, true, undone);
    }

    private static LastCut begin(ServerLevel level, SylarEntity sylar, List<ServerPlayer> watching, @Nullable Entity killer, double floor, boolean spent, boolean show, boolean undone) {
        Vec3 fell = sylar.position();
        Vec3 heart = heart(level, fell, floor);
        Vec3 ground = heart == null ? ground(level, fell, floor) : heart;
        ServerPlayer stabber = show ? watching.getFirst() : choose(watching, killer, fell);
        for (ServerPlayer p : watching) letGo(p);
        boolean blink = show || stabber != null && SpaceTimeService.awakened(stabber);
        ItemStack blade = ItemStack.EMPTY;
        Vec3 facing = new Vec3(0, 0, 1);
        double thrown = LastCutGeometry.THROWN;
        if (stabber != null) {
            int slot = show ? -1 : swordSlot(stabber);
            // (A sword of their own stays where it is for Hiro's.)
            if (blink && slot >= 0 && !stabber.getInventory().getItem(slot).is(ModItems.HIRO_SWORD.get())) slot = -1;
            Inventory inv = stabber.getInventory();
            // In the hand it strikes with.
            if (slot >= 0 && slot != inv.selected) {
                ItemStack sword = inv.getItem(slot), held = inv.getItem(inv.selected);
                inv.setItem(inv.selected, sword);
                inv.setItem(slot, held);
                stabber.inventoryMenu.broadcastChanges();
            }
            // Whoever can stop time does it with Hiro's sword, whoever is carrying that.
            blade = blink && !inv.getSelected().is(ModItems.HIRO_SWORD.get()) ? new ItemStack(ModItems.HIRO_SWORD.get()) : inv.getSelected().copyWithCount(1);
            // Thrown outward, away from the portal's pillar.
            Vec3[] place = front(level, ground, LastCutGeometry.facing(EndGeometry.center(floor), ground, stabber.getLookAngle().reverse()));
            facing = place[0];
            thrown = place[1].x;
        }
        LastCut cut = new LastCut(level, sylar, stabber, blink, blade, ground, facing, thrown, floor);
        cut.show = show;
        cut.holder = blink ? stabber : watching.stream().filter(p -> p.isAlive() && !p.isSpectator() && SpaceTimeService.awakened(p)).findFirst().orElse(null);
        last = cut;
        SCENE.clear();
        // The hole sweeps them in in this order, the wounded stabber last; but whoever can stop time before anyone (Inrush.begin).
        for (ServerPlayer p : watching) if (p != stabber) SCENE.put(p.getUUID(), p);
        if (stabber != null) SCENE.put(stabber.getUUID(), stabber);
        // Only whoever can stop time sees how it would have ended; with nobody here who can, it is the last cut at once.
        undone &= blink;
        sylar.inheritancePose(sylar.phase(), SylarEntity.Pose.STAGGER, false, false);
        sylar.setDeltaMovement(Vec3.ZERO);
        sylar.setPos(undone ? ground : LastCutGeometry.arriving(ground, 0));
        cut.reckoning = Reckoning.begin(level, sylar, ground, facing, floor, show);
        cut.gather(undone, spent);
        if (undone) cut.start += UndoneGeometry.LEAD;
        cut.face(-cut.lead());
        cut.lend(true);
        cut.send();
        HeroesEvolved.LOGGER.info("Sylar's last cut{}{}: {} {} with {}", undone ? " (and how it would have ended first)" : "", spent ? " (everyone is out of lives)" : "", stabber == null ? "nobody" : stabber.getGameProfile().getName(),
                blink ? "blinks in" : "rushes in", blade.isEmpty() ? "nothing" : blade.getHoverName().getString());
        return cut;
    }

    /**
     * Who runs him through: a Space-Time owner here, one carrying Hiro's sword before any other (it is Hiro's sword they do it
     * with whether they carry it or not); else whoever struck last if they carry a sword, else whoever here carrying one is
     * nearest him; null with none of those.
     */
    static @Nullable ServerPlayer choose(List<ServerPlayer> here, @Nullable Entity killer, Vec3 at) {
        List<ServerPlayer> able = here.stream().filter(p -> p.isAlive() && !p.isSpectator() && swordSlot(p) >= 0).toList();
        for (ServerPlayer p : able) if (SpaceTimeService.awakened(p) && p.getInventory().getItem(swordSlot(p)).is(ModItems.HIRO_SWORD.get())) return p;
        for (ServerPlayer p : here) if (p.isAlive() && !p.isSpectator() && SpaceTimeService.awakened(p)) return p;
        if (killer instanceof ServerPlayer p && able.contains(p)) return p;
        return able.stream().min(Comparator.comparingDouble(p -> p.position().distanceToSqr(at))).orElse(null);
    }

    /** Whether {@code stack} is a sword. */
    static boolean sword(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(ItemTags.SWORDS) || stack.getItem() instanceof SwordItem);
    }

    /** The pack slot of the sword {@code p} would strike with (Hiro's first, then the hardest hitting), or -1. */
    static int swordSlot(ServerPlayer p) {
        Inventory inv = p.getInventory();
        int best = -1;
        double most = -1;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (i >= Inventory.INVENTORY_SIZE && i != Inventory.SLOT_OFFHAND) continue;
            ItemStack stack = inv.getItem(i);
            if (!sword(stack)) continue;
            if (stack.is(ModItems.HIRO_SWORD.get())) return i;
            double hits = damage(stack) + (i == inv.selected ? .01 : 0);
            if (hits > most) { most = hits; best = i; }
        }
        return best;
    }

    private static double damage(ItemStack stack) {
        double[] sum = {0};
        stack.getAttributeModifiers().forEach(EquipmentSlotGroup.MAINHAND, (attribute, modifier) -> {
            if (attribute.value() == Attributes.ATTACK_DAMAGE.value()) sum[0] += modifier.amount();
        });
        return sum[0];
    }

    /**
     * Where he brings everyone: beside the exit portal at the island's heart, where the ground is most nearly level for
     * the whole scene (the throw, the watching, Peter and Claire), on the side he fell if it is all the same. Null with
     * no ground there at all.
     */
    static @Nullable Vec3 heart(ServerLevel level, Vec3 fell, double floor) {
        Vec3 centre = EndGeometry.center(floor), toward = LastCutGeometry.facing(centre, fell, new Vec3(0, 0, 1)), best = null;
        for (int x = -2; x < 2; x++) for (int z = -2; z < 2; z++) level.getChunk(x, z);
        double least = Double.MAX_VALUE;
        for (double out : LastCutGeometry.HEART) for (int turn = 0; turn < 24; turn++) {
            Vec3 f = toward.yRot((float) (turn * Math.PI / 12)), at = centre.add(f.scale(out));
            Double top = top(level, at, floor + 6, floor - 12);
            if (top == null) continue;
            at = new Vec3(at.x, top, at.z);
            if (!stands(level, at)) continue;
            Vec3 beside = new Vec3(0, 1, 0).cross(f);
            double off = .02 * out + .2 * (1 - f.dot(toward));
            for (double d = -2; d <= LastCutGeometry.FRONT + LastCutGeometry.THROWN + 1 && off < least; d += 1) off += uneven(level, at, at.add(f.scale(d)));
            for (double d = -1; d <= 8 && off < least; d += 3) for (double b : new double[]{-8, -5, -2.5, 2.5, 5, 8})
                off += .4 * uneven(level, at, at.add(f.scale(d)).add(beside.scale(b)));
            if (off < least) { least = off; best = at; }
        }
        return best;
    }

    /** How far the ground at {@code at} is from level with {@code mark}; far worse with none, or no room to stand. */
    private static double uneven(ServerLevel level, Vec3 mark, Vec3 at) {
        Double top = top(level, at, mark.y + 4, mark.y - 4);
        return top == null || !stands(level, new Vec3(at.x, top, at.z)) ? 6 : Math.abs(top - mark.y);
    }

    /** Everything that holds {@code p} up, or that they are holding, ends: they stand on the ground through the film. */
    static void letGo(ServerPlayer p) {
        com.jayptucker.heroesevolved.time.intro.TimeIntroService.suspendPowers(p);
        com.jayptucker.heroesevolved.pyro.PyroFlightService.stop(p, false);
        com.jayptucker.heroesevolved.cryo.CryoRideService.stop(p, false);
        down(p);
    }

    /** {@code p} isn't flying, gliding or floating, by a power, a potion or their game mode. Every tick of the film. */
    public static void down(ServerPlayer p) {
        if (p.isSpectator()) return;
        if (com.jayptucker.heroesevolved.flight.FlightService.hasActiveSession(p)) com.jayptucker.heroesevolved.flight.FlightService.stopForPowerRemoval(p);
        if (p.getAbilities().flying) {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }
        if (p.isFallFlying()) p.stopFallFlying();
        if (p.isNoGravity()) p.setNoGravity(false);
        if (p.hasEffect(MobEffects.LEVITATION)) p.removeEffect(MobEffects.LEVITATION);
        if (p.hasEffect(MobEffects.SLOW_FALLING)) p.removeEffect(MobEffects.SLOW_FALLING);
    }

    /** The side of the scene Peter and Claire are on, and the others run in from: the lens keeps to the other. */
    private Vec3 to() { return reckoning == null ? new Vec3(0, 1, 0).cross(facing).normalize() : reckoning.to; }

    /** Everyone watching is set down round him, facing him, and the stabber's landing is chosen. */
    private void gather(boolean undoing, boolean spent) {
        Vec3 to = to();
        List<Undone.Body> bodies = new ArrayList<>();
        int slot = 0;
        // The stabber nearest: they are the last in the scene's order.
        List<ServerPlayer> all = new ArrayList<>(SCENE.values());
        java.util.Collections.reverse(all);
        for (ServerPlayer p : all) {
            if (p.level() != level || !p.isAlive()) continue;
            Vec3 at = null;
            for (int tries = 0; tries < 60 && at == null; tries++) {
                Vec3 mark = undoing ? UndoneGeometry.mark(slot++, ground, facing, to) : LastCutGeometry.gathered(slot++, ground, facing, to);
                Double top = top(level, mark, ground.y + 4, ground.y - 6);
                if (top != null && stands(level, new Vec3(mark.x, top, mark.z))) at = new Vec3(mark.x, top, mark.z);
            }
            // Nowhere to stand out there (an island blown to pieces): beside him.
            if (at == null) at = ground;
            EndBattle.place(p, level, at, LastCutGeometry.yaw(LastCutGeometry.facing(at, ground, facing.reverse())), 4);
            if (!p.isSpectator()) bodies.add(new Undone.Body(p.getId(), at));
        }
        if (undoing) {
            List<Undone.Body> two = reckoning == null ? List.of() : reckoning.bodies();
            bodies.addAll(two);
            undone = new Undone(this, bodies, two.size(), spent);
        }
        if (stabber != null) {
            left = stabber.position();
            land = land();
            down = down();
            // (The scene's own order: whoever stands nearest is first to them.)
            all.remove(stabber);
            runs = runs(all, to);
        }
        if (!undoing) level.playSound(null, ground.x, ground.y + 1, ground.z, com.jayptucker.heroesevolved.sounds.ModSounds.TIME_BLINK.get(), SoundSource.HOSTILE, 2.4F, .6F);
    }

    /** Level ground for a whole body where the burst throws the stabber, or the nearest to it back along the way. */
    private Vec3 land() {
        Vec3 spot = LastCutGeometry.front(ground, facing), beside = new Vec3(0, 1, 0).cross(facing).normalize();
        for (double d = thrown; d >= 1.5; d -= .5) for (double b : new double[]{0, .5, -.5, 1, -1}) {
            Vec3 at = spot.add(facing.scale(d)).add(beside.scale(b));
            Double top = top(level, at, ground.y + 4, ground.y - 6);
            if (top == null) continue;
            at = new Vec3(at.x, top, at.z);
            if (stands(level, at) && rests(level, at)) return at;
        }
        return spot;
    }

    /** Where they hit the ground on the way to {@link #land}: as far short of it as the ground runs level with it. */
    private Vec3 down() {
        Vec3 from = LastCutGeometry.front(ground, facing), back = LastCutGeometry.facing(land, from, facing.reverse());
        double most = Math.min(LastCutGeometry.SKID, land.subtract(from).horizontalDistance() - 2.5), slide = 0;
        for (double d = .5; d <= most; d += .5) {
            Vec3 at = land.add(back.scale(d));
            Double top = top(level, at, land.y + 2, land.y - 2);
            if (top == null || Math.abs(top - land.y) > .1 || !stands(level, new Vec3(at.x, top, at.z))) break;
            slide = d;
        }
        return land.add(back.scale(slide));
    }

    /** Who runs to the one the burst throws, and to where: each to the next place round them there is ground at. */
    private List<LastCutGeometry.Run> runs(List<ServerPlayer> others, Vec3 to) {
        // (Thrown nowhere, on an island blown to pieces: there is nobody to run to.)
        if (land.subtract(LastCutGeometry.front(ground, facing)).horizontalDistance() < 1.5) return List.of();
        List<LastCutGeometry.Run> out = new ArrayList<>();
        int slot = 0;
        for (ServerPlayer p : others) {
            if (p.level() != level || !p.isAlive() || p.isSpectator()) continue;
            for (int tries = 0; tries < 30; tries++) {
                int place = slot++;
                Vec3 mark = LastCutGeometry.beside(place, land, facing, to);
                Double top = top(level, mark, land.y + 3, land.y - 3);
                // A hand on them only from ground level with them.
                if (top == null || Math.abs(top - land.y) > (LastCutGeometry.kneels(place) ? .3 : 1.6)) continue;
                mark = new Vec3(mark.x, top, mark.z);
                if (!stands(level, mark)) continue;
                out.add(LastCutGeometry.run(p.getId(), place, p.position(), mark, facing, to));
                break;
            }
        }
        return List.copyOf(out);
    }

    /** Whether a body at {@code at} has ground under all of it, not only under a corner (it is drawn kneeling on it). */
    static boolean rests(ServerLevel level, Vec3 at) {
        for (double[] c : new double[][]{{0, 0}, {.28, .28}, {.28, -.28}, {-.28, .28}, {-.28, -.28}}) {
            Double top = top(level, at.add(c[0], 0, c[1]), at.y + 1, at.y - 2);
            if (top == null || Math.abs(top - at.y) > .15) return false;
        }
        return true;
    }

    /**
     * Nobody floats: no one watching flies, and from when they lie still until the hole pulls at them the wounded
     * one is on the ground, put back on it if they came down off it or never came down. (Flight left on, they hung in
     * the air through the wounded pose.)
     */
    void keep() {
        for (ServerPlayer p : SCENE.values()) if (p.level() == level) down(p);
        if (stabber == null || !burst || land == null || !watching(stabber) || stabber.level() != level || !stabber.isAlive()) return;
        if (!rests(level, stabber.position())) EndBattle.place(stabber, level, land, LastCutGeometry.yaw(facing.reverse()), 4);
    }

    /** The ground under where he fell (or, over the void, the nearest ground toward the island's heart). */
    static Vec3 ground(ServerLevel level, Vec3 at, double floor) {
        Vec3 centre = EndGeometry.center(floor);
        Vec3 toward = new Vec3(centre.x - at.x, 0, centre.z - at.z);
        double far = toward.length();
        Vec3 step = far < 1e-3 ? Vec3.ZERO : toward.scale(1 / far);
        for (double d = 0; d <= far + 1; d += 1) {
            Vec3 here = at.add(step.scale(d));
            Double top = top(level, here, Math.max(at.y, floor + 2) + 1, floor - 12);
            if (top != null) return new Vec3(here.x, top, here.z);
        }
        return new Vec3(centre.x, floor + 1, centre.z);
    }

    /** The top of the ground in the column at {@code at}, searched from {@code high} down to {@code low}, if any. */
    public static @Nullable Double top(net.minecraft.world.level.Level level, Vec3 at, double high, double low) {
        for (int y = (int) Math.floor(high); y >= low; y--) {
            BlockPos pos = BlockPos.containing(at.x, y, at.z);
            if (!level.hasChunkAt(pos)) return null;
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                    && level.getBlockState(pos.above(2)).getCollisionShape(level, pos.above(2)).isEmpty())
                return pos.getY() + level.getBlockState(pos).getCollisionShape(level, pos).max(net.minecraft.core.Direction.Axis.Y);
        }
        return null;
    }

    /**
     * The way the stabber faces him from (turned from {@code wanted} as little as gives room to stand before him and
     * the whole throw behind them, else the way with the most room) and, as {@code [1].x}, how far back the burst may
     * throw them before the ground ends (the exit portal's pillar at the island's heart stops it short).
     */
    static Vec3[] front(ServerLevel level, Vec3 ground, Vec3 wanted) {
        Vec3[] best = null;
        for (int turn = 0; turn < 12; turn++) {
            double angle = (turn + 1) / 2 * (Math.PI / 6) * (turn % 2 == 0 ? 1 : -1);
            Vec3 f = wanted.yRot((float) angle);
            Vec3 spot = LastCutGeometry.front(ground, f);
            if (!stands(level, spot)) continue;
            // How far back the ground runs (a step up or down on the way is fine: the throw's arc clears it).
            double room = 0, y = 0;
            for (double d = 1; d <= LastCutGeometry.THROWN; d += 1) {
                Double step = null;
                for (double dy : new double[]{y, y + 1, y - 1, y - 2})
                    if (Math.abs(dy) <= 2 && stands(level, spot.add(f.scale(d)).add(0, dy, 0))) { step = dy; break; }
                if (step == null) break;
                y = step;
                room = d;
            }
            if (room >= LastCutGeometry.THROWN) return new Vec3[]{f, new Vec3(room, 0, 0)};
            if (best == null || room > best[1].x) best = new Vec3[]{f, new Vec3(room, 0, 0)};
        }
        if (best == null) return new Vec3[]{wanted, new Vec3(3, 0, 0)};
        return new Vec3[]{best[0], new Vec3(Math.max(2.5, best[1].x), 0, 0)};
    }

    /** Room for a body standing at {@code at}, on ground within half a block of it. */
    private static boolean stands(ServerLevel level, Vec3 at) {
        if (!level.hasChunkAt(BlockPos.containing(at))) return false;
        AABB body = new AABB(at.x - .3, at.y + .05, at.z - .3, at.x + .3, at.y + 1.8, at.z + .3);
        if (!level.noCollision(body)) return false;
        BlockPos under = BlockPos.containing(at.x, at.y - .5, at.z);
        return !level.getBlockState(under).getCollisionShape(level, under).isEmpty();
    }

    // ------------------------------------------------------------------
    // Its beats
    // ------------------------------------------------------------------

    /** How long Peter and Claire face him between the cut and his last words: 0 with neither here. */
    int talk() { return ReckoningGeometry.talk(reckoning == null ? ReckoningGeometry.Cast.NONE : reckoning.cast); }

    /** How long the others see to the one the burst threw, in the middle of the cut: 0 with nobody else here. */
    int tend() { return runs.isEmpty() ? 0 : LastCutGeometry.TEND; }

    /** How long whoever ran him through from behind is still here for, after that ({@link PartingGeometry}): 0 without the ending that is undone. */
    int parting() { return undone == null ? 0 : PartingGeometry.TICKS; }
    /** How long the cut's own clock stands still for the two of them. */
    int held() { return tend() + parting(); }

    /** From his last hit until his last words are over: the cut, what they say to him, his last words. */
    int before() { return LastCutGeometry.CUT_TICKS + held() + talk() + EndGeometry.WORDS_TICKS; }

    /** How long the ending that is undone lasts, before this film's clock starts: 0 without it. */
    int lead() { return undone == null ? 0 : UndoneGeometry.LEAD; }

    /** The film on now, or null with none. */
    static @Nullable LastCut now() { return last; }

    /** What he was saying is cut off. */
    void hush() {
        for (ServerPlayer p : SCENE.values()) {
            var talk = com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p);
            if (talk != null && talk.passing() && talk.speaker == sylar) com.jayptucker.heroesevolved.story.dialogue.Dialogue.end(talk);
        }
    }

    /** How long a gesture begun {@code t} ticks after his last hit lasts to be held until the hole pulls at them. */
    private int held(int t) { return before() - t + EndGeometry.HOLE_OPEN + com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.INRUSH_FROM + 40; }

    /** The film's place and timing, to everyone in it (again after the console moves its clock); nothing if it is switched off. */
    void send() {
        if (!show && !Cutscenes.on(Cutscene.DEATH)) return;
        LastCutPayload payload = new LastCutPayload(start, sylar.getId(), stabber == null ? -1 : stabber.getId(), holder == null ? -1 : holder.getId(), blink, blade,
                ground, facing, down == null ? ground : down, land == null ? ground : land, left,
                reckoning == null ? LastCutPayload.Company.NOBODY : reckoning.company(), runs, undone == null ? UndoneGeometry.Scene.NONE : undone.scene);
        for (ServerPlayer p : SCENE.values()) PacketDistributor.sendToPlayer(p, payload);
    }

    /** Whether the sword everyone sees in the stabber's hand is only seen there. */
    private boolean lent;

    /**
     * Hiro's sword in the hand of whoever runs him through, on every screen here, if it isn't really there (somebody else has
     * it, or nobody); and what they really hold again. Nobody is given anything.
     */
    private void lend(boolean on) {
        if (stabber instanceof Understudy u) { u.holds(on); return; }
        if (stabber == null || on == lent || on && (blade.isEmpty() || ItemStack.isSameItemSameComponents(stabber.getMainHandItem(), blade))) return;
        lent = on;
        ItemStack held = on ? blade.copy() : stabber.getMainHandItem().copy();
        var seen = new net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket(stabber.getId(), List.of(com.mojang.datafixers.util.Pair.of(net.minecraft.world.entity.EquipmentSlot.MAINHAND, held)));
        for (ServerPlayer p : SCENE.values()) if (p.connection != null) p.connection.send(p == stabber
                ? new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(-2, 0, stabber.getInventory().selected, held) : seen);
    }

    /** The console moved the victory's clock to {@code t} ticks after his last hit: the film follows. */
    void moveTo(int t) {
        start = level.getGameTime() - t;
        send();
    }

    /** One tick of it, {@code t} ticks after his last hit. */
    void tick(int t) {
        // The cut's own beats, from when the others see to them on (the same as t with nobody else here and nobody to part from).
        int c = LastCutGeometry.cut(t, held()), into = t - LastCutGeometry.TEND_AT - tend();
        // Down out of the air onto his feet as he arrives, then held there, facing his killer; caught as he starts at them
        // again, and lifted, if Peter came.
        sylar.setPos(undone != null && t < LastCutGeometry.BLAST ? ground : t < LastCutGeometry.DOWN ? LastCutGeometry.arriving(ground, t) : GripGeometry.caught(cast(), ground, facing, c));
        sylar.setDeltaMovement(Vec3.ZERO);
        face(t);
        if (undone != null && t < 0) undone.tick(t);
        // (The two of them look at the one he threw until everyone has looked round at them, then back at him.)
        if (reckoning != null && t < 0) reckoning.cut(0, ground);
        else if (reckoning != null) {
            Vec3 look = land == null ? ground : ground.lerp(land, LastCutGeometry.minding(t, tend()));
            // (And at whoever came back, for as long as they are here.)
            if (undone != null) look = look.lerp(PartingGeometry.stands(ground, undone.behind(), facing, to(), t + UndoneGeometry.LEAD, into), PartingGeometry.minded(into));
            if (into > 0 && into < parting()) reckoning.parting(into, look); else reckoning.cut(c, look);
        }
        if (undone != null) undone.parting(into);
        for (ServerPlayer p : SCENE.values()) if (p.level() == level && !p.isSpectator()) {
            down(p);
            if (p != stabber) p.fallDistance = 0;
        }
        if (t < 0) return;
        if (stabber == null) {
            // His dying strike, from his chest at whoever carries Hiro's sword, lands as he bursts.
            if (t == LastCutGeometry.BLAST - EndGeometry.STRIKE_LAND) {
                EndBattle.Encounter e = EndBattle.current();
                if (e != null) e.strike();
            }
            if (t == LastCutGeometry.BLAST) burst();
            if (c == LastCutGeometry.CRACK) crack();
            if (c == LastCutGeometry.KNELT) knelt();
            return;
        }
        Vec3 spot = LastCutGeometry.front(ground, facing);
        if (t == LastCutGeometry.BLINK_OUT) {
            left = stabber.position();
            level.playSound(null, left.x, left.y + 1, left.z, blink ? com.jayptucker.heroesevolved.sounds.ModSounds.TIME_BLINK.get() : SoundEvents.BREEZE_JUMP,
                    SoundSource.PLAYERS, 1.4F, blink ? .8F : .7F);
            send();
        }
        // Out of sight while they cross (the film hides them from BLINK_OUT), then there, facing him.
        if (t == LastCutGeometry.BLINK_OUT + 2 && stabber.level() == level)
            EndBattle.place(stabber, level, spot, LastCutGeometry.yaw(facing.reverse()), 4);
        if (t == LastCutGeometry.BLINK_IN) {
            level.playSound(null, spot.x, spot.y + 1, spot.z, blink ? com.jayptucker.heroesevolved.sounds.ModSounds.TIME_BLINK.get() : SoundEvents.BREEZE_LAND,
                    SoundSource.PLAYERS, 1.4F, blink ? 1.1F : .8F);
            ArmPosePayload.show(stabber, ArmPose.END_STAB, LastCutGeometry.BLAST - LastCutGeometry.BLINK_IN + 2);
        }
        // Kept where they struck from until the burst.
        if (t > LastCutGeometry.BLINK_OUT + 2 && t < LastCutGeometry.BLAST && stabber.position().distanceToSqr(spot) > .04 && stabber.level() == level)
            EndBattle.place(stabber, level, spot, LastCutGeometry.yaw(facing.reverse()), 4);
        if (t == LastCutGeometry.THRUST) {
            Vec3 at = LastCutGeometry.snap(ground, facing);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.6F, .6F);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.4F, .5F);
            sylar.inheritancePose(sylar.phase(), SylarEntity.Pose.IMPALED, false, false);
            CameraShakePayload.sendAround(level, at, 40, .25F, 8);
            // MUSIC HOOK (the user's own cue): the blade goes in.
        }
        if (t == LastCutGeometry.GRAB) {
            Vec3 at = LastCutGeometry.snap(ground, facing);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 1.2F, .6F);
            sylar.inheritancePose(sylar.phase(), SylarEntity.Pose.GRAB, false, false);
        }
        if (t >= LastCutGeometry.HEAT && t < LastCutGeometry.BLAST && (t - LastCutGeometry.HEAT) % 8 == 0) {
            Vec3 at = LastCutGeometry.snap(ground, facing);
            float k = (t - LastCutGeometry.HEAT) / (float) (LastCutGeometry.BLAST - LastCutGeometry.HEAT);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, .5F + k, .5F + .9F * k);
            if (k > .5F) level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, k, .5F + k);
        }
        if (t == LastCutGeometry.BLAST) burst();
        // Their own game carries them back in slow motion (client/hole/LastCutFilm); nothing of it is a fall.
        if (t >= LastCutGeometry.BLAST && t <= LastCutGeometry.STOPPED + 2) stabber.fallDistance = 0;
        if (t == LastCutGeometry.BLAST + LastCutGeometry.SLOW_HOLD)
            level.playSound(null, ground.x, ground.y + 1, ground.z, com.jayptucker.heroesevolved.sounds.ModSounds.TIME_SLOW_END.get(), SoundSource.HOSTILE, 1.2F, 1);
        if (t == LastCutGeometry.LANDED && down != null) {
            // On their back, hard, and sliding.
            level.playSound(null, down.x, down.y, down.z, SoundEvents.PLAYER_BIG_FALL, SoundSource.PLAYERS, 1.6F, .7F);
            level.playSound(null, down.x, down.y, down.z, SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1, .85F);
            CameraShakePayload.sendAround(level, down, 40, .3F, 6);
        }
        if (t > LastCutGeometry.LANDED && t < LastCutGeometry.STOPPED - 3 && (t - LastCutGeometry.LANDED) % 3 == 0 && down != null && down.distanceToSqr(land) > .2)
            level.playSound(null, land.x, land.y, land.z, SoundEvents.GRAVEL_STEP, SoundSource.PLAYERS, .9F, .6F);
        // Where the burst throws them, if their game has them anywhere else.
        if (t == LastCutGeometry.STOPPED + 2 && land != null && stabber.level() == level && stabber.isAlive() && stabber.position().distanceToSqr(land) > .8 * .8)
            EndBattle.place(stabber, level, land, LastCutGeometry.yaw(facing.reverse()), 4);
        if (t > LastCutGeometry.STOPPED + 2) keep();
        for (LastCutGeometry.Run run : runs) tend(run, t);
        int rises = LastCutGeometry.rises(tend(), parting());
        // (Shown a moment longer than each lasts, so a slow game never drops them flat between the two.)
        if (t == rises) ArmPosePayload.show(stabber, ArmPose.END_RISE, LastCutGeometry.RISEN + 4);
        if (t == rises + LastCutGeometry.RISEN) ArmPosePayload.show(stabber, ArmPose.END_WOUNDED, held(t));
        if (c == LastCutGeometry.CRACK) crack();
        if (c == LastCutGeometry.KNELT) knelt();
    }

    /** Down on his knee, cracked through (with Peter's hand on him, he never gets that far). */
    private void knelt() { sylar.inheritancePose(sylar.phase(), cast().peter() ? SylarEntity.Pose.SEIZED : SylarEntity.Pose.KNEEL, false, false); }

    /** The hole opens: he is where it is, however little of the way there was shown (the console's skip, the film switched off). */
    void open() { sylar.setPos(GripGeometry.opens(cast(), ground, core)); }

    private ReckoningGeometry.Cast cast() { return reckoning == null ? ReckoningGeometry.Cast.NONE : reckoning.cast; }

    /**
     * One tick once his last words are over, {@code a} ticks on the victory's clock, until the hole opens ({@link EndGeometry#WAVE} on): it
     * goes in him, and then out of him, and throws Peter and Claire down; what he has to say about it; and it takes him up, wave after wave, until he
     * goes into the middle of himself. With neither of them here it is the same, with nobody to throw.
     */
    void after(int a) {
        sylar.setPos(GripGeometry.rising(cast(), ground, core, a));
        sylar.setDeltaMovement(Vec3.ZERO);
        Vec3 at = sylar.position().add(0, 1.2, 0);
        if (a == GripGeometry.GATHER) {
            sylar.inheritancePose(sylar.phase(), SylarEntity.Pose.GATHER, false, false);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 3, .8F);
        }
        if (a > GripGeometry.GATHER && a < EndGeometry.WAVE && (a - GripGeometry.GATHER) % 7 == 0) {
            float k = (a - GripGeometry.GATHER) / (float) (EndGeometry.WAVE - GripGeometry.GATHER);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 1 + k, .5F + .9F * k);
            CameraShakePayload.sendAround(level, at, 40, .05F + .12F * k, 7);
        }
        // Every time he splits further.
        for (int i = 0; i < EndGeometry.SPLITS.length; i++) if (a == EndGeometry.SPLITS[i]) {
            float worse = i / (EndGeometry.SPLITS.length - 1F);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 2.5F + 2 * worse, .55F - .15F * worse);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.6F + 2 * worse, .6F - .15F * worse);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1.6F + worse, .5F);
            if (a != EndGeometry.WAVE) CameraShakePayload.sendAround(level, at, 60, .16F + .1F * worse, 7);
        }
        if (a == EndGeometry.WAVE) {
            // MUSIC HOOK (the user's own cue): the wave.
            sylar.inheritancePose(sylar.phase(), SylarEntity.Pose.CRACKING, false, false);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 5, .55F);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4, .6F);
            CameraShakePayload.sendAround(level, at, 90, .75F, 16);
            HeroesEvolved.LOGGER.info("It gets away from Sylar");
            // What he said has been read: nothing over the bottom of the picture for what happens on the ground.
            hush();
        }
        if (a == EndGeometry.WAVE + GripGeometry.DROPPED) level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.PLAYER_BIG_FALL, SoundSource.HOSTILE, 1.4F, .7F);
        for (int step : new int[]{15, 25}) if (a == EndGeometry.WAVE + step) level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.GRAVEL_STEP, SoundSource.HOSTILE, 1.2F, .6F);
        if (a == EndGeometry.PANICS) says("endgame.heroesevolved.hole.healing", true);
        if (a == EndGeometry.HAUNTS) says("endgame.heroesevolved.hole.haunt", false);
        // The front reaches whoever is still on their feet out there: an arm up against it.
        for (int wave : EndGeometry.WAVES) if (a > wave) for (ServerPlayer p : SCENE.values()) {
            if (p == stabber || p.level() != level || p.isSpectator() || runs.stream().anyMatch(run -> run.who() == p.getId() && LastCutGeometry.kneels(run.slot()))) continue;
            if (a == wave + Math.max(1, (int) GripGeometry.reaches(p.position().distanceTo(sylar.position())))) ArmPosePayload.show(p, ArmPose.END_FLINCH, 20);
        }
        if (a == GripGeometry.RISE_FROM) {
            sylar.inheritancePose(sylar.phase(), SylarEntity.Pose.RISING, false, false);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_INHALE, SoundSource.HOSTILE, 3, .4F);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3, .5F);
        }
        for (int i = 1; i < EndGeometry.WAVES.length; i++) if (a == EndGeometry.WAVES[i]) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 5, .5F + .08F * i);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3, .5F + .06F * i);
            CameraShakePayload.sendAround(level, at, 120, .38F + .1F * i, 12);
        }
        if (a == EndGeometry.IMPLODES) {
            // MUSIC HOOK (the user's own cue): all of it turns round.
            level.playSound(null, core.x, core.y, core.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 6, 1.4F);
            level.playSound(null, core.x, core.y, core.z, SoundEvents.BREEZE_INHALE, SoundSource.HOSTILE, 5, .3F);
            CameraShakePayload.sendAround(level, core, 120, .3F, EndGeometry.HOLE_OPEN - EndGeometry.IMPLODES);
            HeroesEvolved.LOGGER.info("Sylar goes into the middle of himself");
        }
        if (reckoning != null) reckoning.after(a);
    }

    /** What he says, once his last words are over. */
    private void says(String key, boolean shout) {
        for (ServerPlayer p : SCENE.values()) Speech.say(p, sylar, SylarVoice.NAME, SylarVoice.VOICE, Component.translatable(key), shout, EndGeometry.ARENA_RADIUS * 2);
    }

    /** Whose run it is, while they are still here to make it. */
    private @Nullable ServerPlayer runner(LastCutGeometry.Run run) {
        for (ServerPlayer p : SCENE.values()) if (p.getId() == run.who()) return p.isAlive() && p.level() == level ? p : null;
        return null;
    }

    /**
     * One tick of somebody running to the one the burst threw, seeing to them and getting them up: their own game moves
     * them along {@code run} (client/hole/LastCutFilm), and here are its gestures, its sounds, and putting them right.
     */
    private void tend(LastCutGeometry.Run run, int t) {
        ServerPlayer p = t < LastCutGeometry.RUN ? null : runner(run);
        if (p == null) return;
        boolean kneels = LastCutGeometry.kneels(run.slot());
        if (t == LastCutGeometry.RUN) ArmPosePayload.show(p, ArmPose.END_RUSH, run.arrive() - t + 4);
        if (t < run.arrive()) {
            if ((t - LastCutGeometry.RUN) % 4 == run.slot() % 4) {
                Vec3 at = LastCutGeometry.running(run, land, facing, to(), t);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.STONE_STEP, SoundSource.PLAYERS, .6F, .9F + .05F * (run.slot() % 3));
            }
            return;
        }
        if (t == run.arrive()) {
            // (Whoever stands over them straightens up as they look round at Peter and Claire.)
            ArmPosePayload.show(p, kneels ? ArmPose.END_TEND : ArmPose.END_STAND_BY, kneels ? held(t) : LastCutGeometry.looks(run.slot()) - t);
            if (kneels) level.playSound(null, run.to().x, run.to().y, run.to().z, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1, .7F);
        }
        if (t == run.arrive() + 3 && p.position().distanceToSqr(run.to()) > .8 * .8)
            EndBattle.place(p, level, run.to(), LastCutGeometry.yaw(LastCutGeometry.facing(run.to(), land, facing)), 20);
        if (t == LastCutGeometry.TEND_AT + LastCutGeometry.RAISE && kneels) ArmPosePayload.show(p, ArmPose.END_STEADY, held(t));
    }

    /** He faces the one who runs him through (or ahead, with nobody); before that, whoever has his mind. */
    private void face(int t) {
        float yaw = undone != null && t < 0 ? UndoneGeometry.yaw(undone.scene, ground, facing, t + UndoneGeometry.LEAD) : LastCutGeometry.yaw(facing);
        sylar.setYRot(yaw);
        sylar.setYHeadRot(yaw);
        sylar.yBodyRot = yaw;
    }

    /**
     * The blade bursts off the hilt in his hands: the stabber thrown back with its shards in them, Hiro's sword left a
     * hilt (and time cracked, everywhere it is), any other sword gone. With nobody to run him through, his dying strike
     * cracks it instead.
     */
    void burst() {
        if (burst) return;
        burst = true;
        sylar.inheritancePose(sylar.phase(), SylarEntity.Pose.CRACKING, false, false);
        Vec3 at = stabber == null ? sylar.position().add(0, 1.3, 0) : LastCutGeometry.snap(ground, facing);
        // (Low and long: it is in slow motion.)
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3, .5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.5F, .5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.2F, .5F);
        level.playSound(null, at.x, at.y, at.z, com.jayptucker.heroesevolved.sounds.ModSounds.TIME_SLOW_START.get(), SoundSource.HOSTILE, 1.2F, 1);
        CameraShakePayload.sendAround(level, at, 120, .7F, 10);
        // MUSIC HOOK (the user's own cue): the blade bursts.
        if (stabber == null) {
            com.jayptucker.heroesevolved.worldwalking.Bearer.decide(level.getServer(), null, false, com.jayptucker.heroesevolved.time.TimeCrack.crack(level.getServer(), scene()));
            // His dying strike drove them into whoever carried it.
            for (ServerPlayer p : SCENE.values()) if (com.jayptucker.heroesevolved.worldwalking.Bearer.is(p)) BladeWounds.burst(p, show);
            return;
        }
        lend(false);
        if (!show) {
            Inventory inv = stabber.getInventory();
            if (!hiro) {
                // Their own sword is gone in the burst.
                for (int i = 0; i < inv.getContainerSize(); i++)
                    if (ItemStack.isSameItemSameComponents(inv.getItem(i), blade)) { inv.setItem(i, ItemStack.EMPTY); break; }
            }
            // Time cracks: Hiro's sword is left a hilt wherever it is, this one in their hand.
            // Its pieces are in them from here on: whoever this is carries them for good (Worldwalking). Never from a showing.
            // (Someone plays the part of a player who isn't here: they are that player's, wherever they are.)
            com.jayptucker.heroesevolved.worldwalking.Bearer.decide(level.getServer(), stabber instanceof Understudy ? null : stabber, hiro, com.jayptucker.heroesevolved.time.TimeCrack.crack(level.getServer(), scene(), stabber));
            stabber.inventoryMenu.broadcastChanges();
        }
        BladeWounds.burst(stabber, show || stabber instanceof Understudy);
        if (stabber.level() == level && stabber.isAlive()) {
            stabber.fallDistance = 0;
            // (Until they get up, however far a slow game is behind.)
            ArmPosePayload.show(stabber, ArmPose.END_THROWN, LastCutGeometry.rises(tend(), parting()) - LastCutGeometry.BLAST + 4);
        }
        for (ServerPlayer p : SCENE.values())
            if (p != stabber && p.level() == level && p.distanceToSqr(at) < 48 * 48) ArmPosePayload.show(p, ArmPose.END_FLINCH, 20);
    }

    /** He cracks: the light breaks through him (his renderer's cracks, on the film's clock). */
    private void crack() {
        Vec3 at = sylar.position().add(0, 1.2, 0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 2, .4F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 2, .4F);
    }

    /** The console skips it: everything it would have done is done now. */
    void finish() {
        if (!burst) burst();
        if (stabber != null && stabber.level() == level) {
            int held = held(before() - EndGeometry.WORDS_TICKS);
            if (land != null) EndBattle.place(stabber, level, land, LastCutGeometry.yaw(facing.reverse()), 4);
            ArmPosePayload.show(stabber, ArmPose.END_WOUNDED, held);
            // And the others are by them already.
            for (LastCutGeometry.Run run : runs) {
                ServerPlayer p = runner(run);
                if (p == null) continue;
                EndBattle.place(p, level, run.to(), LastCutGeometry.yaw(LastCutGeometry.facing(run.to(), land, facing)), 20);
                if (LastCutGeometry.kneels(run.slot())) ArmPosePayload.show(p, ArmPose.END_STEADY, held);
            }
        }
        sylar.setPos(GripGeometry.hung(cast(), ground, 0));
        knelt();
    }

    // ------------------------------------------------------------------
    // Nothing hurts the watching; they leave it as they leave the End
    // ------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && watching(p)) event.setCanceled(true);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && last != null && last.goesOn(p)) return;
        leave(event.getEntity().getUUID());
    }

    /**
     * {@code gone} has just crashed or lost their connection. If it is whoever can stop time, somebody plays the rest of
     * their part ({@link Understudy}), from where they are, until the hole opens. False: nobody needs to, or it is too late to.
     */
    boolean goesOn(ServerPlayer gone) {
        if (show || gone instanceof Understudy || gone != holder || !watching(gone) || SCENE.size() < 2 || com.jayptucker.heroesevolved.endgame.hole.BlackHole.open(level.getServer())) return false;
        Understudy u = Understudy.enter(level, Understudy.Look.of(gone), gone.position(), gone.getYRot());
        if (undone != null) undone.recast(gone.getId(), u.getId());
        List<ServerPlayer> all = List.copyOf(SCENE.values());
        SCENE.clear();
        for (ServerPlayer p : all) SCENE.put((p == gone ? u : p).getUUID(), p == gone ? u : p);
        holder = u;
        if (stabber == gone) {
            stabber = u;
            u.holds(!burst);
            if (burst) BladeWounds.burst(u, true);
            // What they were in the middle of.
            int t = (int) (level.getGameTime() - start), rises = LastCutGeometry.rises(tend(), parting());
            if (t >= LastCutGeometry.BLINK_IN && t < LastCutGeometry.BLAST) ArmPosePayload.show(u, ArmPose.END_STAB, LastCutGeometry.BLAST - t + 2);
            else if (t >= LastCutGeometry.BLAST && t < rises) ArmPosePayload.show(u, ArmPose.END_THROWN, rises - t + 4);
            else if (t >= rises) ArmPosePayload.show(u, ArmPose.END_WOUNDED, held(t));
        }
        send();
        return true;
    }

    @SubscribeEvent public static void moved(PlayerEvent.PlayerChangedDimensionEvent event) { leave(event.getEntity().getUUID()); }

    /**
     * Nobody in the film leaves by a portal: the End's exit opens under his hole as he dies, and the inrush drags them
     * toward it (a player who fell in was out of the scene, and the hole lost them to the credits).
     */
    @SubscribeEvent
    public static void travel(net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && watching(p) && !p.isSpectator()) event.setCanceled(true);
    }

    /** The stabber's place in {@link #scene()}: for tests. */
    @Nullable ServerPlayer stabber() { return stabber; }

    /** For tests: the watchers, in order. */
    static List<UUID> order() { return new ArrayList<>(SCENE.keySet()); }
}
