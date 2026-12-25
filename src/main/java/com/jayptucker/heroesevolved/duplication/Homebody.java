package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/**
 * Someone at Home: one of them left somewhere for good, with two hearts of theirs. It is a record and not a body until
 * somebody is near enough to see it, and holds no chunks. However far off they are, they can be that one; and if every
 * other one of them falls, they are.
 */
public final class Homebody extends SavedData {
    public static final int LEVEL = 20;
    private static final String NAME = "heroesevolved_someone_at_home";
    private static final ResourceLocation AWAY = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "duplication_someone_at_home");

    public record Home(ResourceKey<Level> dimension, Vec3 at, float yaw, float hearts) {}
    private final Map<UUID, Home> homes = new HashMap<>();
    /** The body standing in for each, while its place is loaded and they are playing. */
    private static final Map<UUID, ShapeDecoy> BODIES = new HashMap<>();

    static Homebody get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Homebody::new, Homebody::load), NAME); }
    static Home of(ServerPlayer p) { return get(p.getServer()).homes.get(p.getUUID()); }
    public static boolean has(ServerPlayer p) { return of(p) != null; }

    /** Somewhere anybody could walk to: never the past, or a story's own room. */
    private static boolean plain(ResourceKey<Level> dimension) { return NewWorld.old(dimension) || NewWorld.is(dimension); }

    /** {@code one} (already sitting here), or another of them, stays for good. */
    static boolean leave(ServerPlayer p, One one) {
        if (!plain(p.level().dimension()) || p.getHealth() <= DupGeometry.HOME_HEARTS + 4) { say(p, plain(p.level().dimension()) ? "duplication.heroesevolved.too_thin" : "duplication.heroesevolved.not_here"); return false; }
        Selves s = Selves.of(p);
        Vec3 at = one != null && one.here() ? one.at() : s.room(p.position().add(com.jayptucker.heroesevolved.combat.StyleHits.level(p).scale(.9)));
        if (at == null) { s.refuse("no_room"); return false; }
        float yaw = one != null && one.here() ? one.body.getYRot() : p.getYRot() + 180;
        if (one != null && one.here()) s.gone(one);
        Homebody data = get(p.getServer());
        if (data.homes.containsKey(p.getUUID())) forget(p, true);
        data.homes.put(p.getUUID(), new Home(p.level().dimension(), at, yaw, DupGeometry.HOME_HEARTS));
        data.setDirty();
        p.setHealth(p.getHealth() - DupGeometry.HOME_HEARTS);
        weigh(p);
        body(p);
        mine(p, ArmPose.DUP_LEAVE, 20);
        sound(p, at, SoundEvents.BOOK_PUT, 1.4F, .8F);
        p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("duplication.heroesevolved.at_home").withStyle(net.minecraft.ChatFormatting.GOLD));
        s.tell();
        return true;
    }

    /** They are that one now, and everybody else has folded in behind them. */
    static boolean go(ServerPlayer p) {
        Home home = of(p);
        if (home == null) { say(p, "duplication.heroesevolved.nobody_home"); return false; }
        ServerLevel level = reach(p, home);
        if (level == null) { say(p, "duplication.heroesevolved.too_far_home"); return false; }
        Selves.of(p).foldAll(false);
        Told.screen(p);
        show(p, Piece.DUP_FALL, p.position(), p.position().add(p.getLookAngle()), 1, p, 0);
        sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 1.4F, .8F);
        arrive(p, home, level);
        p.heal(home.hearts);
        return true;
    }
    /** The two worlds are two worlds: nobody goes home across the sky. */
    private static ServerLevel reach(ServerPlayer p, Home home) {
        return NewWorld.is(p.level()) == NewWorld.is(home.dimension) && plain(p.level().dimension()) ? p.getServer().getLevel(home.dimension) : null;
    }
    private static void arrive(ServerPlayer p, Home home, ServerLevel level) {
        forget(p, false);
        Vec3 at = home.at;
        level.getChunkAt(BlockPos.containing(at));
        p.teleportTo(level, at.x, at.y, at.z, home.yaw, 0);
        if (p.position().distanceToSqr(at) > .01) p.setPos(at);
        // Somebody has built where it stood.
        for (int i = 0; i < 8 && !SpeedService.safe(p, p.position()) && !level.noCollision(p); i++) { Vec3 up = p.position().add(0, 1, 0); p.teleportTo(level, up.x, up.y, up.z, home.yaw, 0); p.setPos(up); }
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        mine(p, ArmPose.DUP_CHANGE, 14);
    }

    /** The last of them has fallen, and there was one more. What they carried stays where they fell, unless a death here would keep it (the rule, or a mission: {@code mission/KeptBelongings}). */
    static boolean saves(ServerPlayer p) {
        Home home = wields(p) ? of(p) : null;
        ServerLevel level = home == null ? null : reach(p, home);
        if (level == null) return false;
        show(p, Piece.DUP_FALL, p.position(), p.position().add(p.getLookAngle()), 1, p, 0);
        sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 1.6F, .5F);
        boolean kept = p.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        if (!kept) p.getInventory().dropAll();
        p.setHealth(1);
        for (MobEffectInstance e : List.copyOf(p.getActiveEffects())) if (!e.getEffect().value().isBeneficial()) p.removeEffect(e.getEffect());
        p.clearFire();
        Told.screen(p);
        arrive(p, home, level);
        p.setHealth(home.hearts);
        StyleMotion.evade(p, 20);
        p.invulnerableTime = 40;
        p.sendSystemMessage(net.minecraft.network.chat.Component.translatable(kept ? "duplication.heroesevolved.woke_at_home_kept" : "duplication.heroesevolved.woke_at_home").withStyle(net.minecraft.ChatFormatting.GOLD));
        return true;
    }

    /** The two hearts that aren't with them. */
    static void weigh(ServerPlayer p) {
        var most = p.getAttribute(Attributes.MAX_HEALTH);
        if (most == null) return;
        boolean out = has(p) && wields(p);
        if (!out) most.removeModifier(AWAY);
        else if (!most.hasModifier(AWAY)) most.addTransientModifier(new AttributeModifier(AWAY, -DupGeometry.HOME_HEARTS, AttributeModifier.Operation.ADD_VALUE));
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    /** Nobody is there any more. {@code home}: it came back, and brought its hearts. */
    static void forget(ServerPlayer p, boolean home) {
        Homebody data = get(p.getServer());
        Home was = data.homes.remove(p.getUUID());
        ShapeDecoy body = BODIES.remove(p.getUUID());
        if (body != null && !body.isRemoved()) body.discard();
        if (was == null) return;
        data.setDirty();
        weigh(p);
        if (home) p.heal(was.hearts);
    }

    private static void body(ServerPlayer p) {
        Home home = of(p);
        ServerLevel level = home == null ? null : p.getServer().getLevel(home.dimension);
        ShapeDecoy was = BODIES.get(p.getUUID());
        if (was != null && was.isRemoved()) { BODIES.remove(p.getUUID()); was = null; }
        if (level == null || was != null || !level.hasChunkAt(BlockPos.containing(home.at)) || !level.isPositionEntityTicking(BlockPos.containing(home.at))) return;
        ShapeDecoy body = ModEntities.SHAPE_DECOY.get().create(level);
        if (body == null) return;
        body.moveTo(home.at.x, home.at.y, home.at.z, home.yaw, 0);
        body.setupCopy(p, (source, amount) -> struck(p, amount), 1000);
        body.face(home.yaw);
        level.addFreshEntity(body);
        BODIES.put(p.getUUID(), body);
    }
    private static boolean struck(ServerPlayer p, float amount) {
        Home home = of(p);
        if (home == null || amount <= 0) return false;
        Homebody data = get(p.getServer());
        ShapeDecoy body = BODIES.get(p.getUUID());
        if (body != null) { body.hurtTime = 10; body.level().broadcastDamageEvent(body, body.damageSources().generic()); }
        if (home.hearts > amount) { data.homes.put(p.getUUID(), new Home(home.dimension, home.at, home.yaw, home.hearts - amount)); data.setDirty(); return true; }
        if (body != null) com.jayptucker.heroesevolved.network.SetPiecePayload.sendSeeded((ServerLevel) body.level(), Piece.DUP_FALL, body.position(), body.position().add(body.getLookAngle()), 1, p, 0, 0);
        forget(p, false);
        p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("duplication.heroesevolved.home_fell").withStyle(net.minecraft.ChatFormatting.RED));
        return true;
    }

    static void tick(MinecraftServer server) {
        if (server.overworld().getGameTime() % 20 != 0) return;
        Homebody data = get(server);
        if (data.homes.isEmpty() && BODIES.isEmpty()) return;
        for (var pool : FullHouse.HOUSE.pools()) {
            ServerPlayer p = pool.player;
            if (!data.homes.containsKey(p.getUUID())) continue;
            weigh(p);
            body(p);
            ShapeDecoy body = BODIES.get(p.getUUID());
            if (body == null || body.isRemoved()) continue;
            // In a bed it lies as anybody would; anywhere else it sits.
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(body, new com.jayptucker.heroesevolved.network.ArmPosePayload(body.getId(), body.level().getBlockState(body.blockPosition()).is(BlockTags.BEDS) ? ArmPose.DUP_ASLEEP : ArmPose.DUP_SIT, 30));
        }
        BODIES.entrySet().removeIf(e -> {
            if (!e.getValue().isRemoved() && data.homes.containsKey(e.getKey()) && FullHouse.HOUSE.pools().stream().anyMatch(q -> q.player.getUUID().equals(e.getKey()))) return false;
            if (!e.getValue().isRemoved()) e.getValue().discard();
            return true;
        });
    }
    static void clear() { for (ShapeDecoy body : BODIES.values()) if (!body.isRemoved()) body.discard(); BODIES.clear(); }

    private static Homebody load(CompoundTag tag, HolderLookup.Provider registries) {
        Homebody data = new Homebody();
        for (String key : tag.getAllKeys()) {
            CompoundTag t = tag.getCompound(key);
            ResourceLocation dimension = ResourceLocation.tryParse(t.getString("dimension"));
            if (dimension == null) continue;
            try { data.homes.put(UUID.fromString(key), new Home(ResourceKey.create(Registries.DIMENSION, dimension), new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z")), t.getFloat("yaw"), t.getFloat("hearts"))); } catch (IllegalArgumentException ignored) { /* not a player */ }
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        homes.forEach((id, h) -> {
            CompoundTag t = new CompoundTag();
            t.putString("dimension", h.dimension.location().toString());
            t.putDouble("x", h.at.x); t.putDouble("y", h.at.y); t.putDouble("z", h.at.z); t.putFloat("yaw", h.yaw); t.putFloat("hearts", h.hearts);
            tag.put(id.toString(), t);
        });
        return tag;
    }
}
