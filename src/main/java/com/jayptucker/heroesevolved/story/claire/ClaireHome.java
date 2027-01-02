package com.jayptucker.heroesevolved.story.claire;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Claire at home (docs/volume-one/way-back-plan.md, "Claire at home"): the same saved companion as Peter, with her role and the
 * clothes she was taken in, until she has slept at home ({@code CompanionEntity.changed}). Freed in the Ossuary, she lands beside whoever led her
 * talk once they are out of it ({@link #land}); one per world; Regeneration as a good gift, so a killing blow only puts
 * her down; and if she is somehow killed, she is back at home a few seconds later. The console's rows are here too.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ClaireHome {
    /** How long she stands where she landed, on her feet, before she follows. */
    public static final int LANDING_TICKS = 50;
    static final int BACK_TICKS = 100;
    private static int diedAt = -1000;
    /**
     * The players she is waiting to land beside, kept as players (not UUIDs) so a game test's or another mod's fake
     * player, which is never in the player list, is found too.
     */
    private static final List<ServerPlayer> WAITING = new ArrayList<>();

    private ClaireHome() {}

    /** She lands beside {@code leader} now if they stand somewhere she can (out of the Ossuary), or as soon as one of her savers does. */
    static void land(MinecraftServer server, @Nullable ServerPlayer leader) {
        ClaireData data = ClaireData.get(server);
        if (!data.freed() || !data.arriving()) { WAITING.clear(); return; }
        if (leader != null && !WAITING.contains(leader)) WAITING.add(leader);
        WAITING.removeIf(p -> p.hasDisconnected() || p.isRemoved() && p.getRemovalReason() != null && p.getRemovalReason().shouldDestroy()
                && server.getPlayerList().getPlayer(p.getUUID()) == null);
        ServerPlayer by = null;
        for (ServerPlayer p : WAITING) if (ClaireStory.standing(p) && !p.isRemoved()) { by = p; break; }
        if (by == null) for (UUID id : data.leader() == null ? List.<UUID>of() : List.of(data.leader())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && ClaireStory.standing(p)) by = p;
        }
        if (by == null) for (UUID id : data.savers()) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && ClaireStory.standing(p)) { by = p; break; }
        }
        if (by == null) return;
        CompanionEntity c = place(by.serverLevel(), by.position(), by, data.savers());
        if (c == null) return;
        WAITING.clear();
        // On her feet: she steps out of the dark and stands a moment, shading her eyes, before she follows.
        c.land(LANDING_TICKS, false);
        ScreenTintPayload.send(by, 0x60FFE2A0, 16, ScreenTintPayload.Style.FLASH);
        for (ServerPlayer p : by.serverLevel().players())
            if (p.distanceToSqr(by) < 48 * 48) {
                p.sendSystemMessage(Component.translatable("companion.heroesevolved.claire.landed", by.getDisplayName()).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
                // How to talk to her and give her a home: the Guide, written long before, no longer says.
                p.sendSystemMessage(Component.translatable("companion.heroesevolved.claire.talk_hint").withStyle(ChatFormatting.GRAY));
            }
    }

    private static @Nullable CompanionEntity place(ServerLevel level, Vec3 base, @Nullable ServerPlayer leader, List<UUID> savers) {
        return placeAt(level, beside(level, base), leader, savers);
    }

    private static @Nullable CompanionEntity placeAt(ServerLevel level, Vec3 at, @Nullable ServerPlayer leader, List<UUID> savers) {
        MinecraftServer server = level.getServer();
        Entity old = find(server);
        if (old != null) old.discard();
        // Turned to whoever she arrived beside: she lands to their side, so their own facing turned round (Peter's
        // rule, who lands in front) left her showing them her back (the multiplayer check's photograph).
        float yaw = 0;
        if (leader != null) {
            Vec3 look = leader.position().subtract(at);
            yaw = look.horizontalDistanceSqr() < 1e-4 ? leader.getYRot() + 180 : (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        }
        CompanionEntity c = CompanionEntity.make(level, CompanionEntity.Role.CLAIRE, at, yaw, savers, leader);
        if (c == null) return null;
        ClaireData data = ClaireData.get(server);
        // Called to someone (the console), she keeps the home and bed she had.
        if (data.claire() != null || data.crossed()) c.keepHome(data.homeWorld(), data.home(), data.hasBed());
        data.placed(c.getUUID());
        if (!level.addFreshEntity(c)) { data.died(); diedAt = server.getTickCount(); return null; }
        data.changed(c);
        return c;
    }

    private static Vec3 beside(ServerLevel level, Vec3 base) {
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * (i + .25) / 8;
            Vec3 at = base.add(Math.cos(angle) * 1.6, 0, Math.sin(angle) * 1.6);
            AABB box = AABB.ofSize(at.add(0, .9, 0), .6, 1.8, .6);
            if (level.hasChunkAt(BlockPos.containing(at)) && level.noCollision(box) && !level.noCollision(box.move(0, -.6, 0))) return at;
        }
        return base;
    }

    /** Her gift: Regeneration, good, her own name. */
    static void gift(CompanionEntity c) {
        if (Gift.read(c) != null) return;
        GiftedMobs.bestow(c, ModAbilities.REGENERATION_ID, Rarity.EPIC, false, Gift.Origin.GUARDIAN, null, c.role().display);
        c.setCustomName(Component.literal(c.role().display).withStyle(c.role().color));
    }

    // ------------------------------------------------------------------
    // One per world, never lost
    // ------------------------------------------------------------------

    /**
     * Whether {@code c} is the world's own Claire: not an old copy, one left by a reset, one a new body has replaced, or one
     * from before the black hole took her.
     */
    public static boolean own(CompanionEntity c) {
        ClaireData data = ClaireData.get(c.getServer());
        return data.freed() && !data.crossed() && (data.claire() == null || data.claire().equals(c.getUUID()));
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof CompanionEntity c) || c.role() != CompanionEntity.Role.CLAIRE) return;
        if (!own(c) || com.jayptucker.heroesevolved.story.companion.CompanionTravel.twice(c)) { event.setCanceled(true); return; }
        gift(c);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void died(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof CompanionEntity c) || c.level().isClientSide()
                || c.role() != CompanionEntity.Role.CLAIRE) return;
        ClaireData data = ClaireData.get(c.getServer());
        if (c.getUUID().equals(data.claire())) { data.killed(); diedAt = c.getServer().getTickCount(); }
    }

    @SubscribeEvent
    public static void stop(net.neoforged.neoforge.event.server.ServerStoppingEvent event) { WAITING.clear(); diedAt = -1000; }   // the next world's ticks start again from nothing

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) return;
        ClaireData data = ClaireData.get(server);
        if (!data.freed()) return;
        if (data.arriving()) { land(server, WAITING.isEmpty() ? null : WAITING.getFirst()); return; }
        // Not while an actor plays her in Sylar's death: she comes home if that is cut off, and not at all if the hole has her.
        if (data.dead() && server.getTickCount() - diedAt >= BACK_TICKS
                && !com.jayptucker.heroesevolved.endgame.Reckoning.holds(CompanionEntity.Role.CLAIRE)) respawn(server, data);
    }

    /** An actor plays her in Sylar's death (endgame/Reckoning): her own body leaves the world, marked as after a death (as PeterHome.inScene). */
    public static void inScene(CompanionEntity c) {
        ClaireData.get(c.getServer()).died();
        diedAt = c.getServer().getTickCount();
        c.discard();
    }

    /** The black hole took her: she is nowhere in this world. */
    public static void crossed(MinecraftServer server) {
        ClaireData data = ClaireData.get(server);
        if (data.freed()) data.cross();
    }

    /** The console put the black hole back as it was: if it had taken her, she is back at home shortly. */
    public static void comeBack(MinecraftServer server) {
        ClaireData data = ClaireData.get(server);
        if (!data.crossed()) return;
        data.back();
        diedAt = server.getTickCount();
    }

    private static void respawn(MinecraftServer server, ClaireData data) {
        ServerLevel level = server.getLevel(data.homeWorld());
        if (level == null) level = server.overworld();
        BlockPos home = data.home() != null ? data.home() : level.getSharedSpawnPos();
        level.getChunk(home.getX() >> 4, home.getZ() >> 4);
        Entity old = find(server);
        if (old != null) old.discard();
        CompanionEntity c = CompanionEntity.make(level, CompanionEntity.Role.CLAIRE, Vec3.atBottomCenterOf(data.hasBed() ? home.above() : home), 0, data.savers(), null);
        if (c == null) return;
        // Back in her bed: it is still hers (her spawn point).
        c.keepHome(level.dimension(), home, data.hasBed());
        // Lost, not killed: she goes on to whoever she followed.
        c.resume(data.order(), data.leader());
        data.placed(c.getUUID());
        if (!level.addFreshEntity(c)) { data.died(); diedAt = server.getTickCount(); return; }
        data.changed(c);
    }

    /** Freed, landed, alive and in the world: the travel code looks for her if she's unloaded (story/companion/CompanionTravel). */
    public static boolean present(MinecraftServer server) {
        ClaireData data = ClaireData.get(server);
        return data.freed() && !data.arriving() && !data.dead() && data.claire() != null;
    }

    /** Not found where she was last seen: back at home shortly, as after a death. */
    public static void lost(MinecraftServer server) {
        ClaireData data = ClaireData.get(server);
        if (!data.freed()) return;
        data.died();
        diedAt = server.getTickCount();
    }

    /** The world's Claire if she is loaded anywhere, or null. */
    public static @Nullable CompanionEntity find(MinecraftServer server) {
        UUID id = ClaireData.get(server).claire();
        if (id == null) return null;
        for (ServerLevel level : server.getAllLevels())
            if (level.getEntity(id) instanceof CompanionEntity c && !c.isRemoved()) return c;
        return null;
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    public static String status(MinecraftServer server) {
        ClaireData data = ClaireData.get(server);
        if (data.arriving()) return "landing beside her leader once they are out of the Ossuary";
        if (com.jayptucker.heroesevolved.endgame.Reckoning.holds(CompanionEntity.Role.CLAIRE)) return "in the End, in Sylar's last scene (the hole takes her after it)";
        if (data.crossed()) return "gone into the black hole with the party: Bring Claire here, or Reset the hole, brings her back";
        CompanionEntity c = find(server);
        BlockPos at = c != null ? c.blockPosition() : data.at();
        String where = at == null ? "somewhere" : at.getX() + " " + at.getY() + " " + at.getZ() + " in "
                + (c != null ? c.level().dimension() : data.world()).location().getPath();
        String doing = c != null ? com.jayptucker.heroesevolved.story.companion.PeterHome.doing(server, c, "her") : data.dead() ? "coming back home"
                : com.jayptucker.heroesevolved.story.companion.CompanionTravel.unloaded(server, CompanionEntity.Role.CLAIRE, "her", name(server, data.leader()));
        long catchIn = com.jayptucker.heroesevolved.story.companion.CompanionFight.catchIn(server);
        return "home: " + where + ", " + doing + "; " + (catchIn == 0 ? "ready to catch a friend's death" : "catches a death again in " + catchIn / 20 + " s");
    }

    private static String name(MinecraftServer server, @Nullable UUID id) {
        if (id == null) return "nobody";
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        return p != null ? p.getGameProfile().getName() : id.toString().substring(0, 8);
    }

    /** The console's Bring Claire here: a freed Claire beside {@code player}, following them. */
    public static String summon(ServerPlayer player) {
        MinecraftServer server = player.server;
        ClaireData data = ClaireData.get(server);
        if (!data.freed()) return "Claire isn't free yet (" + data.stage().name().toLowerCase(java.util.Locale.ROOT) + ").";
        List<UUID> savers = new ArrayList<>(data.savers());
        if (savers.isEmpty()) savers.add(player.getUUID());
        CompanionEntity c = place(player.serverLevel(), player.position(), player, savers);
        return c == null ? "Claire couldn't be placed here." : "Claire is here, following " + player.getGameProfile().getName() + ".";
    }

    /** A freed Claire standing at {@code at}, following {@code leader}, wherever she was (story/companion/EndArrival). */
    public static @Nullable CompanionEntity bring(ServerPlayer leader, Vec3 at) {
        ClaireData data = ClaireData.get(leader.getServer());
        if (!data.freed()) return null;
        return placeAt(leader.serverLevel(), at, leader, data.savers().isEmpty() ? List.of(leader.getUUID()) : data.savers());
    }

    /** The console's Send Claire home. */
    public static String sendHome(MinecraftServer server) {
        CompanionEntity c = find(server);
        if (c == null && ClaireData.get(server).crossed()) return "The black hole has Claire: Bring Claire here brings her back.";
        if (c == null) return ClaireData.get(server).freed() ? "Claire isn't loaded (she is at home or near it)." : "Claire isn't free yet.";
        c.sendHome();
        return "Claire is sent home.";
    }

    /** Her body goes (a reset or a re-cage), and her bed is free for villagers (and Peter) again. */
    static void remove(MinecraftServer server) {
        WAITING.clear();
        CompanionEntity c = find(server);
        ClaireData data = ClaireData.get(server);
        if (c != null) c.releaseBed();
        else if (data.hasBed() && data.home() != null && server.getLevel(data.homeWorld()) != null)
            CompanionEntity.releaseBed(server.getLevel(data.homeWorld()), data.home());
        if (c != null) c.discard();
        com.jayptucker.heroesevolved.story.companion.CompanionFight.readyCatch();
    }
}
