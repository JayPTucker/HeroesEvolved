package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.LabWreck;
import com.jayptucker.heroesevolved.town.PictureHouse;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * What is left under Guynorman's lab (docs/volume-two-chapter-two.md, "Downstairs"), once the hammering has stopped and his door is open.
 * Nobody tells them any of it: whoever goes up to a thing and looks at it reads it, and so does whoever is with them. Peter is on the
 * radio for the two that matter, his nine clocks in rows on the floor and the drawing on the wall of the room with the chair. When both
 * have been seen and he has had his say, they know what the flare can be stopped with, and that Guynorman isn't there.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Underneath {
    /** From this near, with nothing in between, a thing can be read; and whoever is this near to them reads it too. */
    private static final double READS = 4.6, TOGETHER = 14;
    /** Peter hears about it from anybody this near to it, and answers all of them. */
    private static final double HEARS = 40;
    /** Between what is read and Peter's first word on it, in ticks. */
    private static final int BREATH = 50;

    /** Everything there is to find, by its place in the wreck's drawings ({@code tools/generate-town-buildings.py}) or the lab's own. */
    enum Find {
        PLACE("table_laid"), STEPS("downstairs_foot"),
        CLOCKS("downstairs_clocks", "Guy can't fix a clock. He pays me to wind them.", "In rows? How do you mean, in rows?", "...I knew somebody who laid them out like that."),
        DISH("downstairs_dish"), GLASS("downstairs_glass"), CHAIR("downstairs_chair"), HOLE("downstairs_hole"),
        PLAN("painting:plan_shield:west", "Two people, and a circle round them. No, hang on. That's not a circle, that's the world.",
                "He thinks you two could put a shield round the whole Earth. He's done all the sums.", "He can't draw hands, bless him. He's left a great big gap.");

        final String marker;
        /** What Peter says to it over the radio. */
        final List<String> peter;
        Find(String marker, String... peter) { this.marker = marker; this.peter = List.of(peter); }
        String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        /** The flag of {@link RebornData}: somebody has read it. */
        String flag() { return READ + id(); }
    }
    static final String READ = "below:read:";

    private static final Deque<String> SAYS = new ArrayDeque<>();
    private static long then;
    /** Everybody who has been down there while there was something left to read. */
    private static final Set<UUID> BEEN = new LinkedHashSet<>();

    private Underneath() {}

    /** Where {@code find} is, or null with no lab. */
    static @Nullable Vec3 at(ServerLevel world, Find find) {
        BlockPos at = null;
        for (LabWreck.Part part : LabWreck.Part.values()) if (at == null) at = LabWreck.marked(world, part, find.marker);
        if (at == null) at = FirstTown.marked(world, find.marker).stream().findFirst().orElse(null);
        return at == null ? null : Vec3.atBottomCenterOf(at).add(0, find == Find.CLOCKS || find == Find.CHAIR ? .1 : find == Find.STEPS ? 1 : .4, 0);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 5 != 1) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null || !Reborn.at(server, Beat.DOWN)) { if (!SAYS.isEmpty() || !BEEN.isEmpty()) { SAYS.clear(); BEEN.clear(); } return; }
        RebornData data = RebornData.get(server);
        if (!data.flag(Hammering.BELOW)) return;
        for (Find find : Find.values()) {
            if (data.flag(find.flag())) continue;
            Vec3 at = at(world, find);
            if (at == null || !world.isLoaded(BlockPos.containing(at))) continue;
            for (ServerPlayer p : world.players()) if (reads(world, p, at)) { read(world, find, at); break; }
        }
        radio(world);
        if (SAYS.isEmpty() && world.getGameTime() >= then && data.flag(Find.CLOCKS.flag()) && data.flag(Find.PLAN.flag())) done(world);
    }

    /** Whether {@code p} stands by it and has turned to it, with no wall between (what it stands on, or hangs on, is no wall). */
    private static boolean reads(ServerLevel world, ServerPlayer p, Vec3 at) {
        Vec3 eye = p.getEyePosition(), to = at.subtract(eye);
        if (!p.isAlive() || p.isSpectator() || Dialogue.of(p) != null || to.lengthSqr() > READS * READS || p.getLookAngle().dot(to.normalize()) < .72) return false;
        BlockHitResult hit = world.clip(new ClipContext(eye, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(at) < 1.1 * 1.1;
    }

    private static void read(ServerLevel world, Find find, Vec3 at) {
        MinecraftServer server = world.getServer();
        RebornData.get(server).flag(find.flag(), true);
        for (ServerPlayer p : Gathering.round(world, at, TOGETHER)) {
            p.sendSystemMessage(Component.translatable("reborn.heroesevolved.below." + find.id()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            BEEN.add(p.getUUID());
        }
        if (find.peter.isEmpty() || !OldPeter.here(server)) return;
        if (SAYS.isEmpty()) then = world.getGameTime() + BREATH;
        SAYS.addAll(find.peter);
    }

    /** Peter, line after line, to whoever is down there. If they have all come up again he waits. */
    private static void radio(ServerLevel world) {
        if (SAYS.isEmpty() || world.getGameTime() < then) return;
        Vec3 middle = at(world, Find.CLOCKS);
        if (middle == null) { SAYS.clear(); return; }
        List<ServerPlayer> hear = new ArrayList<>();
        for (ServerPlayer p : world.players()) if (p.isAlive() && !p.isSpectator() && p.position().closerThan(middle, HEARS) && Dialogue.of(p) == null) hear.add(p);
        if (hear.isEmpty()) return;
        String line = SAYS.poll();
        for (ServerPlayer p : hear) {
            Radios.crackle(p);
            Speech.voice(p, Component.translatable("reborn.heroesevolved.radio_peter").withStyle(Role.PETER_OLD.color), PETER, Component.literal(line), false);
        }
        then = world.getGameTime() + Speech.ticks(line) + (SAYS.isEmpty() ? 20 : 6);
    }
    /** His voice's blips ({@code StoryActorEntity.voice}). */
    private static final int PETER = 88;

    /** They have seen what there is to see. */
    private static void done(ServerLevel world) {
        MinecraftServer server = world.getServer();
        for (UUID id : BEEN) if (com.jayptucker.heroesevolved.worldwalking.Bearer.online(server, id) instanceof ServerPlayer p) Reborn.credit(p, Deed.BELOW);
        for (ServerPlayer p : world.players()) if (BEEN.contains(p.getUUID())) p.sendSystemMessage(Component.translatable("reborn.heroesevolved.below.gone").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        BEEN.clear();
        Reborn.go(server, Beat.PLAN);
    }

    /** What the tracker says to somebody in his house. */
    static String track(MinecraftServer server) {
        return RebornData.get(server).flag(Find.STEPS.flag()) ? "Look round under his kitchen" : "Look round his house";
    }
    /** Whether {@code p} is in the middle of it: at his table while supper is told, or in his house once it is open, or under it. */
    public static boolean in(ServerPlayer p) {
        ServerLevel world = p.serverLevel();
        if (world.dimension() != NewWorld.WORLD || !(Reborn.at(p.server, Beat.HOME) ? Supper.playing() : Reborn.at(p.server, Beat.DOWN))) return false;
        PictureHouse.Spot lab = TrackerScene.lab(world);
        // (The rooms under it are as deep as they are drawn, and no wider than the house over them, but for the hole he went out by.)
        return lab != null && (Hammering.inside(lab, p.position()) || Hammering.inside(lab, new Vec3(p.getX(), lab.at(0, 2, 0).y, p.getZ())) && p.getY() > lab.at(0, -20, 0).y && p.getY() < lab.at(0, 1, 0).y);
    }

    /** The console: they have been down there, and Peter has had his say. */
    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (world == null || !Reborn.at(server, Beat.DOWN)) return "His door isn't open yet: go to \"" + Beat.DOWN.says + "\" first.";
        for (Find f : Find.values()) RebornData.get(server).flag(f.flag(), true);
        SAYS.clear();
        Vec3 middle = at(world, Find.CLOCKS);
        if (middle != null) for (ServerPlayer p : world.players()) if (p.position().closerThan(middle, HEARS)) BEEN.add(p.getUUID());
        done(world);
        return "They have read what he left on the walls.";
    }
    static void stop(MinecraftServer server, Beat to) {
        SAYS.clear();
        BEEN.clear();
        then = 0;
        if (to.before(Beat.PLAN)) RebornData.get(server).unflag(READ);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { SAYS.clear(); BEEN.clear(); then = 0; }
}
