package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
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
 * {@link LastCutGeometry}'s). Whoever lands his last hit, the one who finishes him is shown as the Space-Time owner:
 * they blink in before him and run him through face to face with Hiro's sword. With no Space-Time owner here, whoever
 * struck last does it with the best sword they carry (or, with none, whoever here has one). He takes hold of the blade;
 * it glows and bursts off the hilt, throwing them back with its shards in them (Hiro's sword is left a hilt; any other
 * sword is gone), and he cracks. Everyone here watches it as a film ({@link LastCutPayload}); nothing hurts them and no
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
    final @Nullable ServerPlayer stabber;
    /** They blink in (a Space-Time owner); anyone else rushes in. */
    final boolean blink;
    /** The blade is Hiro's sword (left a hilt), not one of their own (gone). */
    final boolean hiro;
    /** The blade as it is drawn going in. */
    final ItemStack blade;
    /** Where he was when he fell, where he stands for it, and the way from him to the stabber (flat). */
    final Vec3 from, ground, facing;
    /** Where the stabber was as they blinked, and how far the burst throws them. */
    Vec3 left;
    final double thrown;
    /** The game tick of his last hit: the film's start. */
    long start;
    private boolean burst;

    private LastCut(ServerLevel level, SylarEntity sylar, @Nullable ServerPlayer stabber, boolean blink, ItemStack blade,
                    Vec3 from, Vec3 ground, Vec3 facing, double thrown) {
        this.level = level;
        this.sylar = sylar;
        this.stabber = stabber;
        this.blink = blink;
        this.blade = blade;
        this.hiro = blade.is(ModItems.HIRO_SWORD.get());
        this.from = from;
        this.ground = ground;
        this.facing = facing;
        this.thrown = thrown;
        this.left = stabber == null ? ground : stabber.position();
        this.start = level.getGameTime();
    }

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    /** Whether {@code p} is watching his death's film (the cut, his last words, the hole) and not yet taken. */
    public static boolean watching(ServerPlayer p) { return SCENE.containsKey(p.getUUID()); }

    /** Everyone watching, in the order the hole sweeps them in. */
    public static List<ServerPlayer> scene() { return List.copyOf(SCENE.values()); }

    /** {@code id} is out of the film: taken by the hole, gone from the End, or logged out. */
    public static void leave(UUID id) { SCENE.remove(id); }

    /** The console's resets, and tests. */
    public static void forget() { SCENE.clear(); }

    // ------------------------------------------------------------------
    // Beginning it
    // ------------------------------------------------------------------

    /**
     * His last hit has landed: who runs him through, where, and the film for {@code watching} (everyone here). With
     * {@code killer} the one who struck last.
     */
    static LastCut begin(ServerLevel level, SylarEntity sylar, List<ServerPlayer> watching, @Nullable Entity killer, double floor) {
        Vec3 from = sylar.position();
        Vec3 ground = ground(level, from, floor);
        ServerPlayer stabber = choose(watching, killer, from);
        boolean blink = stabber != null && SpaceTimeService.awakened(stabber);
        ItemStack blade = ItemStack.EMPTY;
        Vec3 facing = new Vec3(0, 0, 1);
        double thrown = LastCutGeometry.THROWN;
        if (stabber != null) {
            int slot = swordSlot(stabber);
            Inventory inv = stabber.getInventory();
            // In the hand it strikes with.
            if (slot != inv.selected) {
                ItemStack sword = inv.getItem(slot), held = inv.getItem(inv.selected);
                inv.setItem(inv.selected, sword);
                inv.setItem(slot, held);
                stabber.inventoryMenu.broadcastChanges();
            }
            blade = inv.getSelected().copyWithCount(1);
            Vec3[] place = front(level, ground, LastCutGeometry.facing(ground, stabber.position(), stabber.getLookAngle().reverse()));
            facing = place[0];
            thrown = place[1].x;
        }
        LastCut cut = new LastCut(level, sylar, stabber, blink, blade, from, ground, facing, thrown);
        SCENE.clear();
        // The hole sweeps them in in this order: the wounded stabber last of all.
        for (ServerPlayer p : watching) if (p != stabber) SCENE.put(p.getUUID(), p);
        if (stabber != null) SCENE.put(stabber.getUUID(), stabber);
        sylar.inheritancePose(sylar.phase(), SylarEntity.Pose.STAGGER, false, false);
        sylar.setDeltaMovement(Vec3.ZERO);
        cut.face();
        cut.send();
        HeroesEvolved.LOGGER.info("Sylar's last cut: {} {} with {}", stabber == null ? "nobody" : stabber.getGameProfile().getName(),
                blink ? "blinks in" : "rushes in", blade.isEmpty() ? "nothing" : blade.getHoverName().getString());
        return cut;
    }

    /**
     * Who runs him through: a Space-Time owner here carrying Hiro's sword, else one carrying any sword, else whoever
     * struck last if they carry one, else whoever here carrying one is nearest him; null with no sword here.
     */
    static @Nullable ServerPlayer choose(List<ServerPlayer> here, @Nullable Entity killer, Vec3 at) {
        List<ServerPlayer> able = here.stream().filter(p -> p.isAlive() && !p.isSpectator() && swordSlot(p) >= 0).toList();
        for (ServerPlayer p : able) if (SpaceTimeService.awakened(p) && p.getInventory().getItem(swordSlot(p)).is(ModItems.HIRO_SWORD.get())) return p;
        for (ServerPlayer p : able) if (SpaceTimeService.awakened(p)) return p;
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
    private static @Nullable Double top(ServerLevel level, Vec3 at, double high, double low) {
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

    /** The film's place and timing, to everyone in it (again after the console moves its clock). */
    void send() {
        LastCutPayload payload = new LastCutPayload(start, sylar.getId(), stabber == null ? -1 : stabber.getId(), blink, blade,
                ground, facing, thrown, left);
        for (ServerPlayer p : SCENE.values()) PacketDistributor.sendToPlayer(p, payload);
    }

    /** The console moved the victory's clock to {@code t} ticks after his last hit: the film follows. */
    void moveTo(int t) {
        start = level.getGameTime() - t;
        send();
    }

    /** One tick of it, {@code t} ticks after his last hit. */
    void tick(int t) {
        // Down out of the air onto his feet as he falls, then held there, facing his killer.
        if (t <= 12 && from.y - ground.y > .3) {
            float k = t / 12F;
            sylar.setPos(from.lerp(ground, k * k));
        } else sylar.setPos(ground);
        sylar.setDeltaMovement(Vec3.ZERO);
        face();
        for (ServerPlayer p : SCENE.values()) if (p != stabber && p.level() == level && !p.isSpectator()) p.fallDistance = 0;
        if (stabber == null) {
            // His dying strike, from his chest at whoever carries Hiro's sword, lands as he bursts.
            if (t == LastCutGeometry.BLAST - EndGeometry.STRIKE_LAND) {
                EndBattle.Encounter e = EndBattle.current();
                if (e != null) e.strike();
            }
            if (t == LastCutGeometry.BLAST) burst();
            if (t == LastCutGeometry.CRACK) crack();
            if (t == LastCutGeometry.KNELT) sylar.inheritancePose(sylar.phase(), SylarEntity.Pose.KNEEL, false, false);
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
        if (t == LastCutGeometry.WOUNDED)
            ArmPosePayload.show(stabber, ArmPose.END_WOUNDED, LastCutGeometry.CUT_TICKS - LastCutGeometry.WOUNDED + EndGeometry.WORDS_TICKS
                    + EndGeometry.HOLE_OPEN + com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.INRUSH_FROM + 40);
        if (t == LastCutGeometry.CRACK) crack();
        if (t == LastCutGeometry.KNELT) sylar.inheritancePose(sylar.phase(), SylarEntity.Pose.KNEEL, false, false);
    }

    /** He faces the one who runs him through (or ahead, with nobody). */
    private void face() {
        float yaw = LastCutGeometry.yaw(facing);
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
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3, .7F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.5F, .5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.2F, .5F);
        CameraShakePayload.sendAround(level, at, 120, .7F, 26);
        // MUSIC HOOK (the user's own cue): the blade bursts.
        if (stabber == null) {
            com.jayptucker.heroesevolved.time.TimeCrack.crack(level.getServer(), scene());
            return;
        }
        Inventory inv = stabber.getInventory();
        if (!hiro) {
            // Their own sword is gone in the burst.
            for (int i = 0; i < inv.getContainerSize(); i++)
                if (ItemStack.isSameItemSameComponents(inv.getItem(i), blade)) { inv.setItem(i, ItemStack.EMPTY); break; }
        }
        // Time cracks: Hiro's sword is left a hilt wherever it is, this one in their hand.
        com.jayptucker.heroesevolved.time.TimeCrack.crack(level.getServer(), scene(), stabber);
        stabber.inventoryMenu.broadcastChanges();
        if (stabber.level() == level && stabber.isAlive()) {
            stabber.setDeltaMovement(LastCutGeometry.thrown(facing, thrown));
            stabber.hurtMarked = true;
            stabber.fallDistance = 0;
            ArmPosePayload.show(stabber, ArmPose.END_THROWN, LastCutGeometry.WOUNDED - LastCutGeometry.BLAST + 1);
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
            ArmPosePayload.show(stabber, ArmPose.END_WOUNDED, EndGeometry.WORDS_TICKS + EndGeometry.HOLE_OPEN
                    + com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.INRUSH_FROM + 40);
        }
        sylar.setPos(ground);
        sylar.inheritancePose(sylar.phase(), SylarEntity.Pose.KNEEL, false, false);
    }

    // ------------------------------------------------------------------
    // Nothing hurts the watching; they leave it as they leave the End
    // ------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && watching(p)) event.setCanceled(true);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { leave(event.getEntity().getUUID()); }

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
