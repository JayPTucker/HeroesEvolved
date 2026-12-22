package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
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
 * Peter in the present: he lands with the party when they take him (time/wayback/WayBackPeter), one per world
 * ({@link PeterData}); a second copy (an old save, a console summon) goes; he carries Empathic Mimicry as a good gift
 * (gifted/GiftedMobs); and if he is ever killed (only /kill and its like can) he is back at home a few seconds later.
 * The console's controls live here too ({@link #status}, {@link #summon}, {@link #sendHome}, {@link #reset}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PeterHome {
    /** How long he lies where he landed before he gets up (the short fade). */
    public static final int LANDING_TICKS = 60;
    /** How long after he is killed he is back at home. */
    static final int BACK_TICKS = 100;

    private PeterHome() {}

    // ------------------------------------------------------------------
    // The way back's endings
    // ------------------------------------------------------------------

    /** Left on the street, as he asked. */
    public static void left(@Nullable MinecraftServer server, List<ServerPlayer> heard) {
        if (server != null) PeterData.get(server).left();
    }

    /**
     * Taken: everyone is home, and Peter lands beside the Space-Time owner ({@code owner}, who held him through the jump and
     * leads him first). He goes down as they land, and after a short fade he is on his feet. {@code savers} are everyone
     * who was there: they and their allies give him orders.
     */
    public static @Nullable CompanionEntity arrive(MinecraftServer server, @Nullable ServerPlayer owner, List<UUID> savers) {
        ServerLevel level = owner != null && owner.level() instanceof ServerLevel l ? l : server.overworld();
        Vec3 base = owner != null ? owner.position() : Vec3.atBottomCenterOf(level.getSharedSpawnPos());
        CompanionEntity c = place(level, base, owner, savers);
        if (c == null) return null;
        c.land(LANDING_TICKS);
        for (UUID id : savers) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null && owner != null && owner.getUUID().equals(id)) p = owner;
            if (p == null) continue;
            ScreenTintPayload.send(p, 0xC0000000, LANDING_TICKS, ScreenTintPayload.Style.FLASH);
            p.sendSystemMessage(Component.translatable("companion.heroesevolved.peter.landed").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
            // How to talk to him and give him a home: the Guide, written long before, no longer says.
            p.sendSystemMessage(Component.translatable("companion.heroesevolved.peter.talk_hint").withStyle(ChatFormatting.GRAY));
        }
        return c;
    }

    /** A new Peter beside {@code base} (any old one goes: there is one per world), led by {@code leader}. */
    private static @Nullable CompanionEntity place(ServerLevel level, Vec3 base, @Nullable ServerPlayer leader, List<UUID> savers) {
        return placeAt(level, beside(level, base), leader, savers);
    }

    private static @Nullable CompanionEntity placeAt(ServerLevel level, Vec3 at, @Nullable ServerPlayer leader, List<UUID> savers) {
        MinecraftServer server = level.getServer();
        Entity old = find(server);
        if (old != null) old.discard();
        float yaw = leader == null ? 0 : leader.getYRot() + 180;
        CompanionEntity c = CompanionEntity.make(level, CompanionEntity.Role.PETER, at, yaw, savers, leader);
        if (c == null) return null;
        PeterData data = PeterData.get(server);
        // Called to someone (the console), he keeps the home and bed he had.
        if (data.fate() == PeterData.Fate.TAKEN) c.keepHome(data.homeWorld(), data.home(), data.hasBed());
        data.taken(savers, c.getUUID());
        if (!level.addFreshEntity(c)) {
            // Turned away (another mod, a full world): he isn't lost, he is back at home shortly, as after a death.
            gone(server, data);
            return null;
        }
        data.changed(c);
        return c;
    }

    /** An open spot to stand a block and a half from {@code base}, or {@code base} itself. */
    private static Vec3 beside(ServerLevel level, Vec3 base) {
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * (i + .5) / 8;
            Vec3 at = base.add(Math.cos(angle) * 1.6, 0, Math.sin(angle) * 1.6);
            var box = net.minecraft.world.phys.AABB.ofSize(at.add(0, .9, 0), .6, 1.8, .6);
            if (level.hasChunkAt(BlockPos.containing(at)) && level.noCollision(box)
                    && !level.noCollision(box.move(0, -.6, 0))) return at;
        }
        return base;
    }

    /** His gift: Empathic Mimicry, good, his own name. */
    static void gift(CompanionEntity c) {
        if (Gift.read(c) != null) return;
        GiftedMobs.bestow(c, ModAbilities.MIMICRY_ID, Rarity.EPIC, false, Gift.Origin.GUARDIAN, null, c.role().display);
        // The gift names him in its rarity's colour; he keeps his own.
        c.setCustomName(Component.literal(c.role().display).withStyle(c.role().color));
    }

    // ------------------------------------------------------------------
    // One per world, never lost
    // ------------------------------------------------------------------

    /**
     * Whether {@code c} is the world's own Peter: not an old copy, one left by a reset, one a new body has replaced, or one
     * from before the black hole took him.
     */
    static boolean own(CompanionEntity c) {
        PeterData data = PeterData.get(c.getServer());
        return data.fate() == PeterData.Fate.TAKEN && !data.crossed() && (data.peter() == null || data.peter().equals(c.getUUID()));
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof CompanionEntity c) || c.role() != CompanionEntity.Role.PETER) return;
        if (!own(c) || CompanionTravel.twice(c)) { event.setCanceled(true); return; }
        gift(c);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void died(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof CompanionEntity c) || c.level().isClientSide()) return;
        PeterData data = PeterData.get(c.getServer());
        if (c.getUUID().equals(data.peter())) { data.killed(); diedAt = c.getServer().getTickCount(); }
    }

    private static int diedAt = -1000;

    /** A world opened next in singleplayer counts its ticks from nothing again: marked dead, he is due back at once there. */
    @SubscribeEvent
    public static void stop(net.neoforged.neoforge.event.server.ServerStoppingEvent event) { diedAt = -1000; }

    /** A taken Peter who couldn't be added to the world: brought back at home after {@link #BACK_TICKS}, as after a death. */
    private static void gone(MinecraftServer server, PeterData data) {
        data.died();
        diedAt = server.getTickCount();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) return;
        PeterData data = PeterData.get(server);
        if (data.fate() != PeterData.Fate.TAKEN || !data.dead() || server.getTickCount() - diedAt < BACK_TICKS) return;
        // An actor is playing him in Sylar's death: he comes home if that is cut off, and not at all if the hole has him.
        if (com.jayptucker.heroesevolved.endgame.Reckoning.holds(CompanionEntity.Role.PETER)) return;
        respawn(server, data);
    }

    /**
     * An actor plays him in Sylar's death (endgame/Reckoning): his own body leaves the world, marked as after a death, so a
     * scene that never ends (the server stopped under it) still finds him back at home.
     */
    public static void inScene(CompanionEntity c) {
        gone(c.getServer(), PeterData.get(c.getServer()));
        c.discard();
    }

    /** The black hole took him (docs/2.0-plan.md: Claire and Peter are pulled through too): he is nowhere in this world. */
    public static void crossed(MinecraftServer server) {
        PeterData data = PeterData.get(server);
        if (data.fate() == PeterData.Fate.TAKEN) data.cross();
    }

    /** The console put the black hole back as it was: if it had taken him, he is back at home shortly. */
    public static void comeBack(MinecraftServer server) {
        PeterData data = PeterData.get(server);
        if (!data.crossed()) return;
        data.back();
        diedAt = server.getTickCount();
    }

    /** Back at home, a new body with the same savers: killed, he stays there; lost, he goes on to whoever he followed. */
    private static @Nullable CompanionEntity respawn(MinecraftServer server, PeterData data) {
        ServerLevel level = server.getLevel(data.homeWorld());
        if (level == null) level = server.overworld();
        BlockPos home = data.home() != null ? data.home() : level.getSharedSpawnPos();
        level.getChunk(home.getX() >> 4, home.getZ() >> 4);
        Entity old = find(server);
        if (old != null) old.discard();
        CompanionEntity c = CompanionEntity.make(level, CompanionEntity.Role.PETER, Vec3.atBottomCenterOf(data.hasBed() ? home.above() : home), 0, data.savers(), null);
        if (c == null) return null;
        // Back in his bed: it is still his (his spawn point).
        c.keepHome(level.dimension(), home, data.hasBed());
        c.resume(data.order(), data.leader());
        data.respawned(c.getUUID());
        if (!level.addFreshEntity(c)) { gone(server, data); return null; }
        data.changed(c);
        return c;
    }

    /** Taken, alive and in the world (not coming back after a death): the travel code looks for him if he's unloaded. */
    public static boolean present(MinecraftServer server) {
        PeterData data = PeterData.get(server);
        return data.fate() == PeterData.Fate.TAKEN && !data.dead() && data.peter() != null;
    }

    /** Not found where he was last seen (story/companion/CompanionTravel): back at home shortly, as after a death. */
    public static void lost(MinecraftServer server) {
        PeterData data = PeterData.get(server);
        if (data.fate() == PeterData.Fate.TAKEN) gone(server, data);
    }

    // ------------------------------------------------------------------
    // Finding him
    // ------------------------------------------------------------------

    /** The world's Peter if he is loaded anywhere, or null. */
    public static @Nullable CompanionEntity find(MinecraftServer server) {
        UUID id = PeterData.get(server).peter();
        if (id == null) return null;
        for (ServerLevel level : server.getAllLevels())
            if (level.getEntity(id) instanceof CompanionEntity c && !c.isRemoved()) return c;
        return null;
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    public static String status(MinecraftServer server) {
        PeterData data = PeterData.get(server);
        return switch (data.fate()) {
            case NONE -> "Not met yet: the way back hasn't reached him";
            case LEFT -> "Left on the street, as he asked";
            case TAKEN -> {
                if (com.jayptucker.heroesevolved.endgame.Reckoning.holds(CompanionEntity.Role.PETER)) yield "In the End, in Sylar's last scene (the hole takes him after it)";
                if (data.crossed()) yield "Gone into the black hole with the party: Bring Peter here, or Reset the hole, brings him back";
                CompanionEntity c = find(server);
                BlockPos at = c != null ? c.blockPosition() : data.at();
                String where = at == null ? "somewhere" : at.getX() + " " + at.getY() + " " + at.getZ() + " in "
                        + (c != null ? c.level().dimension() : data.world()).location().getPath();
                if (c == null && data.peter() == null && !data.dead())
                    yield "Taken home (remembered, by " + name(server, data.savers().isEmpty() ? null : data.savers().getFirst())
                            + "), no Peter placed yet: Bring Peter here places him";
                String doing = c != null ? doing(server, c, "his") : data.dead() ? "coming back home"
                        : CompanionTravel.unloaded(server, CompanionEntity.Role.PETER, "his", name(server, data.leader()));
                yield "Taken home: " + where + ", " + doing;
            }
        };
    }

    /** What a loaded companion is doing, for the console: down, asleep, guarding, following, waiting or at home. */
    public static String doing(MinecraftServer server, CompanionEntity c, String their) {
        if (com.jayptucker.heroesevolved.gifted.GuardianDown.down(c))
            return "down and mending" + (c.isSleeping() ? " asleep in " + their + " bed" : "") + " (" + com.jayptucker.heroesevolved.gifted.GuardianDown.left(c) / 20 + " s)";
        String apart = c.order() == CompanionEntity.Order.FOLLOW ? CompanionTravel.apart(c.level().dimension(), c.leaderPlayer()) : null;
        String waitingFor = apart == null ? "" : "for " + name(server, c.leader()) + ", who is " + apart;
        if (c.isSleeping()) return "asleep in " + their + " bed" + (apart == null ? "" : ", waiting " + waitingFor);
        String home = c.bed() != null ? " (" + their + " bed)" : " (where " + (their.equals("his") ? "he" : "she") + " landed, no bed yet" + (c.bedLost() ? ": it was broken" : "") + ")";
        // Peter's pick (PeterPick): the power he holds now and whose it is, shown while he fights.
        var gift = com.jayptucker.heroesevolved.gifted.GiftedMobs.of(c);
        String whose = c.copyingFrom().isEmpty() ? "his own " : c.copyingFrom() + "'s ";
        String fighting = c.getTarget() == null ? "" : ", fighting" + (c.role() == CompanionEntity.Role.PETER && gift != null
                ? " with " + whose + gift.power().getPath().replace('_', ' ') : "");
        return switch (c.order()) {
            case FOLLOW -> {
                yield (apart != null ? "waiting " + (c.keepsHome() ? "at home " : "") + waitingFor
                        : "following " + name(server, c.leader()) + (c.leaderPlayer().level() != c.level() ? " into " + c.leaderPlayer().level().dimension().location().getPath() : "")) + fighting;
            }
            case WAIT -> "waiting where " + (their.equals("his") ? "he" : "she") + " was told" + fighting;
            case HOME -> (c.getTarget() != null ? "guarding home" : "at home") + home;
        };
    }

    private static String name(MinecraftServer server, @Nullable UUID id) {
        if (id == null) return "nobody";
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        return p != null ? p.getGameProfile().getName() : id.toString().substring(0, 8);
    }

    /** The console's Bring Peter here: a taken Peter beside {@code player}, following them (taken by them if nobody did). */
    public static String summon(ServerPlayer player) {
        MinecraftServer server = player.server;
        PeterData data = PeterData.get(server);
        List<UUID> savers = new ArrayList<>(data.fate() == PeterData.Fate.TAKEN ? data.savers() : List.of());
        if (!savers.contains(player.getUUID()) && savers.isEmpty()) savers.add(player.getUUID());
        CompanionEntity c = place((ServerLevel) player.level(), player.position(), player, savers);
        return c == null ? "Peter couldn't be placed here." : "Peter is here, following " + player.getGameProfile().getName() + ".";
    }

    /** A taken Peter standing at {@code at}, following {@code leader}, wherever he was (EndArrival: his body isn't loaded). */
    static @Nullable CompanionEntity bring(ServerPlayer leader, Vec3 at) {
        List<UUID> savers = PeterData.get(leader.getServer()).savers();
        return placeAt(leader.serverLevel(), at, leader, savers.isEmpty() ? List.of(leader.getUUID()) : savers);
    }

    /**
     * The console's Remember taken / Remember left: what the world remembers of the way back, for its outcomes (the Last
     * Day's film for anyone who plays it after, Claire's note and her log, Sylar's line at the End), without a trip.
     * Taken by {@code player}, with no Peter placed (an existing one stays); left, any Peter is reset first.
     */
    public static String remember(MinecraftServer server, @Nullable ServerPlayer player, boolean taken) {
        PeterData data = PeterData.get(server);
        if (taken) {
            String done = remember(server, player == null ? List.of() : List.of(player.getUUID()));
            return done != null ? done + (player == null ? "" : " by " + player.getGameProfile().getName()) + "."
                    : "The world already remembers Peter taken home.";
        }
        reset(server);
        data.left();
        return "The world remembers Peter left on the street, as he asked.";
    }

    /**
     * Remember taken, by {@code savers} (the film's strangers, in their own skins): null if Peter is already taken home.
     * Also how a preview stages a world that took him.
     */
    public static @Nullable String remember(MinecraftServer server, List<UUID> savers) {
        PeterData data = PeterData.get(server);
        if (data.fate() == PeterData.Fate.TAKEN) return null;
        data.remembered(savers);
        return "The world remembers Peter taken home";
    }

    /** The console's Send Peter home. */
    public static String sendHome(MinecraftServer server) {
        CompanionEntity c = find(server);
        if (c == null && PeterData.get(server).crossed()) return "The black hole has Peter: Bring Peter here brings him back.";
        if (c == null) return PeterData.get(server).fate() == PeterData.Fate.TAKEN ? "Peter isn't loaded (he is at home or near it)." : "There is no Peter at home.";
        c.sendHome();
        return "Peter is sent home.";
    }

    /** The console's Reset Peter: no Peter in the present, and the way back can reach him again. */
    public static String reset(MinecraftServer server) {
        CompanionEntity c = find(server);
        PeterData data = PeterData.get(server);
        // His bed is free for villagers (and Claire) again.
        if (c != null) c.releaseBed();
        else if (data.hasBed() && data.home() != null && server.getLevel(data.homeWorld()) != null)
            CompanionEntity.releaseBed(server.getLevel(data.homeWorld()), data.home());
        if (c != null) c.discard();
        PeterData.get(server).reset();
        return "Peter is reset: nobody has met him on the way back.";
    }
}
