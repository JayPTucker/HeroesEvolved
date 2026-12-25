package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.turning.NoonFight;
import com.jayptucker.heroesevolved.turning.NoonGeometry;
import com.jayptucker.heroesevolved.turning.TurningData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * The way into Noonday (docs/volume-two-chapter-one.md, "The ending", 1): the Director comes out of his own front door into the
 * yard, and nobody gets to the locked room until he is beaten (the user, December 23, 2026: "The director fight should be before
 * this... we find lily at the end"). The fight itself is {@link NoonFight}, for {@link NoonFight.Why#STORY}: no masts, no dome
 * and nothing falling out of the sky yet. It takes the same two people the rest of Noonday does, and <b>nobody dies of it</b>:
 * whoever goes down is carried out through the gate and can walk back in, and only all of them down at once begins it again.
 *
 * <p>A world where he has been beaten already ({@link TurningData#beaten}), for the flare or otherwise, has an empty yard.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Yard {
    /** The flags of {@link RebornData}: somebody has been inside the fence while he stood in the way; it was the story (or the console) that beat him. */
    static final String MET = "noonday:met", BEATEN = "noonday:director";
    /** How near the middle of the yard somebody counts as in it, and how far out of the gate the carried are put. */
    private static final double REACH = 13, OUT = 8;
    /** Ticks after he has gone back in before he comes out again. */
    private static final int RESTS = 100;
    /** Where people who are brought stand: just inside the gate. */
    private static final double[][] SPOTS = {{19.5, 3.5}, {21.5, 3.5}, {17.5, 3.5}, {20.5, 5.5}, {18.5, 5.5}, {22.5, 5.5}, {15.5, 4.5}, {13.5, 4.5}};

    /** One of its spots in the yard, {@code i} counted round, in Noonday's own numbers. */
    static double[] spot(int i) { return SPOTS[i % SPOTS.length]; }

    private static int rests;

    private Yard() {}

    /** Whether he stands between them and the locked room. */
    static boolean bars(MinecraftServer server) {
        return Reborn.from(server, Beat.FAR) && Reborn.beat(server).before(Beat.HALL) && TurningData.get(server).beaten == 0 && !FlareWatch.turned(server);
    }

    /**
     * Whether nobody at Noonday stops {@code p} any more: he is beaten, and it is the locked room and the tower now. "The yard is empty", they are
     * told, and the guards at their posts shot one of them dead five seconds later (December 25, 2026). Once the chapter is over they mind their ground again.
     */
    public static boolean empty(Player p) {
        MinecraftServer server = p.getServer();
        if (server == null || !Reborn.from(server, Beat.HALL) || !Reborn.beat(server).before(Beat.AFTER) || p.level() != NewWorld.world(server)) return false;
        Site site = Noonday.site(server);
        return site != null && NoonTower.off(site, p.position()) < TowerGeometry.ROUND;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel world = NewWorld.world(server);
        if (world == null) return;
        if (NoonFight.story()) { carried(world); return; }
        if (server.getTickCount() % 10 != 7 || NoonFight.now() != null || world.players().isEmpty() || !bars(server)) return;
        Site site = Noonday.site(server);
        if (site == null || world.players().stream().noneMatch(p -> Reborn.waitsFor(server, p.getUUID()) && p.isAlive() && !p.isSpectator() && NoonTower.off(site, p.position()) < 1)) return;
        // (Whichever way they came over the fence. Down in the hall or up on the balcony, they are told he is out there.)
        Reborn.go(server, Beat.NOONDAY);
        RebornData d = RebornData.get(server);
        boolean first = d.flag(MET, true);
        if (first) Reborn.set(server, Reborn.beat(server));
        if (rests > server.getTickCount() && rests - server.getTickCount() <= RESTS) return;
        Vec3 middle = NoonGeometry.centre(site);
        List<BlockPos> spots = new ArrayList<>();
        for (double[] at : SPOTS) spots.add(BlockPos.containing(NoonGeometry.at(site, at)));
        if (!Gathering.here(world, "yard", Team.Quest.NOONDAY, middle, REACH, spots, Component.translatable("reborn.heroesevolved.yard.name"), 70,
                "Somebody has come out into Noonday's yard, and he isn't letting anyone past. Be there?")) return;
        List<ServerPlayer> round = Gathering.round(world, middle, REACH + 3);
        if (round.isEmpty() || round.stream().anyMatch(p -> Dialogue.of(p) != null) || !Team.may(server, round, Team.Quest.NOONDAY)) return;
        NoonFight.bar(world, site, round);
    }

    // ------------------------------------------------------------------
    // Nobody dies of it
    // ------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void dies(LivingDeathEvent event) {
        if (!NoonFight.story() || !(event.getEntity() instanceof ServerPlayer p) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) && p.getY() > p.level().getMinBuildHeight() || !NoonFight.carry(p)) return;
        event.setCanceled(true);
        p.setHealth(p.getMaxHealth() * .5F);
        p.clearFire();
        p.setTicksFrozen(0);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 4, false, false));
        out(p);
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 1, .7F);
        p.sendSystemMessage(Component.translatable("reborn.heroesevolved.yard.carried").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
    /** Out through the gate, on open ground, looking back at it. */
    private static void out(ServerPlayer p) {
        Site site = Noonday.site(p.server);
        if (site == null) return;
        Vec3 gate = TowerGeometry.at(site, new Vec3(20.5, 0, 0)), to = KeepOut.outside(p.serverLevel(), NoonTower.box(site), NoonGeometry.centre(site), gate, OUT), in = NoonGeometry.centre(site).subtract(to);
        KeepOut.put(p.serverLevel(), p, to, (float) Math.toDegrees(Math.atan2(-in.x, in.z)), Vec3.ZERO);
        NoonTower.rightly(p, to);
    }
    /** Whoever has just been carried out stays out until they have their breath back. */
    private static void carried(ServerLevel world) {
        Site site = Noonday.site(world.getServer());
        if (site == null) return;
        for (ServerPlayer p : List.copyOf(world.players())) {
            int left = NoonFight.breath(p);
            if (left < 0) continue;
            if (left > 0 && NoonTower.off(site, p.position()) < 2) out(p);
            if (left == 0 || left % 20 == 0) p.displayClientMessage((left == 0 ? Component.translatable("reborn.heroesevolved.yard.ready") : Component.translatable("reborn.heroesevolved.yard.breath", left / 20)).withStyle(ChatFormatting.GOLD), true);
        }
    }

    // ------------------------------------------------------------------
    // How it ends
    // ------------------------------------------------------------------

    /** He is beaten ({@link NoonFight}): the way down is theirs. */
    public static void won(ServerLevel world, Collection<ServerPlayer> winners) {
        MinecraftServer server = world.getServer();
        RebornData.get(server).flag(BEATEN, true);
        Reborn.go(server, Beat.HALL);
        Reborn.credit(server, Deed.YARD);
        for (ServerPlayer p : winners) p.sendSystemMessage(Component.translatable("reborn.heroesevolved.yard.won").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
    /** They are all down, or gone: he goes back in. */
    public static void lost(ServerLevel world, Collection<ServerPlayer> party) {
        rests = world.getServer().getTickCount() + RESTS;
        Gathering.stop();
        for (ServerPlayer p : party) p.sendSystemMessage(Component.translatable("reborn.heroesevolved.yard.lost").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** Guynorman, over the radio, to whoever carries one: he can only hear it. */
    public static void radio(Collection<ServerPlayer> all, String line) {
        List<ServerPlayer> hear = all.stream().filter(Radios::has).toList();
        hear.forEach(Radios::crackle);
        for (ServerPlayer p : hear) com.jayptucker.heroesevolved.story.dialogue.Speech.aside(p, Radios.name(), line);
    }

    /** The Journal's line while he stands in the way, or null. */
    static @org.jetbrains.annotations.Nullable String lead(MinecraftServer server) {
        return RebornData.get(server).flag(MET) && bars(server)
                ? "The Director of the survey people is out in Noonday's yard, and nobody gets in past him. Break the mirrors round it first: their light is what shields him." : null;
    }

    // ------------------------------------------------------------------ the console

    static String describe(MinecraftServer server) {
        return !bars(server) ? "" : NoonFight.story() ? " " + NoonFight.status() : " The Director bars the way in" + (RebornData.get(server).flag(MET) ? "." : ", and nobody has met him yet.");
    }
    /** The console puts the story at {@code beat}: past the yard he is beaten, and before it he isn't, if it was the story that beat him. */
    static void to(MinecraftServer server, Beat beat) {
        if (NoonFight.story()) NoonFight.stop();
        rests = 0;
        RebornData d = RebornData.get(server);
        TurningData turning = TurningData.get(server);
        if (beat.before(Beat.HALL)) {
            d.flag(MET, false);
            if (!d.flag(BEATEN)) return;
            d.flag(BEATEN, false);
            turning.beaten = 0;
        } else {
            if (turning.beaten > 0) return;
            d.flag(BEATEN, true);
            turning.beaten = 1;
        }
        turning.setDirty();
    }
    /** He is out of the way, however far it had got. */
    static String skip(MinecraftServer server) {
        to(server, Beat.HALL);
        Reborn.go(server, Beat.HALL);
        return "The Director is out of the way, and nobody was given his Glass. The locked room is next.";
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { rests = 0; }
}
