package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.town.FirstTown;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Hugh and what he has to give away ({@link RedLamp}), a point of it at a time, for {@code dungeon/TunnelPreview}'s pictures. */
public final class RedLampStage {
    private RedLampStage() {}

    public static BlockPos bell(ServerLevel world) { return FirstTown.bell(world); }
    /** The nine are home, and nobody has asked him yet; with {@code flags}, whatever has happened since. */
    public static void counted(MinecraftServer server, String... flags) {
        RedLamp.forget(server);
        RebornData.get(server).beat = Beat.COUNTED;
        for (String f : flags) RebornData.get(server).flag(f, true);
    }
    public static void told(MinecraftServer server) { counted(server, RedLamp.TOLD); }
    public static void in(MinecraftServer server) { counted(server, RedLamp.TOLD, RedLamp.IN); }
    public static void home(MinecraftServer server) { counted(server, RedLamp.TOLD, RedLamp.IN, RedLamp.HOME); }
    public static StoryActorEntity hugh() { return RedLamp.actor(StoryActorEntity.Role.HUGH); }
    public static StoryActorEntity nell() { return RedLamp.actor(StoryActorEntity.Role.NELL); }
    public static int others() { return RedLamp.others().size(); }
    public static int handing() { return RedLamp.handing(); }
    public static void redshift(ServerPlayer p) { p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(NewPowers.REDSHIFT)); }
    public static void asks(ServerPlayer p, StoryActorEntity who) { RedLamp.interact(new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, who)); }
    public static void quiet(ServerPlayer p) { if (Dialogue.of(p) != null) Dialogue.end(Dialogue.of(p)); }
    /** {@code p} is told of "Nine-fifteen" as it goes on, and what is said in it, though they aren't in it. */
    @SuppressWarnings("unchecked")
    public static void watches(ServerPlayer p) {
        try {
            var scene = NineFifteen.class.getDeclaredField("scene");
            scene.setAccessible(true);
            Object now = scene.get(null);
            if (now == null) return;
            var watching = now.getClass().getDeclaredField("watching");
            watching.setAccessible(true);
            ((java.util.Map<java.util.UUID, ServerPlayer>) watching.get(now)).put(p.getUUID(), p);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    /** {@code out} in front of {@code who}'s face, {@code aside} to their left. */
    public static Vec3 before(StoryActorEntity who, double out, double aside, double up) { return who.position().add(new Vec3(-aside, up, out).yRot((float) Math.toRadians(-who.getYRot()))); }
}
