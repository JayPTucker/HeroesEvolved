package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import com.jayptucker.heroesevolved.team.HeroTeams;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Somebody's own wall, round the generator that holds it up ({@link ForceFieldGeneratorBlockEntity}). It stops everything that
 * isn't its owner's: people they haven't let in, monsters, animals, shots.
 *
 * <p>The generators work from here, not from the level's own list of block entities: that skips whatever an EMP, stopped time or
 * a kill switch holds, and nothing but the beam takes a wall down.</p>
 */
public final class GeneratorField extends ForceField {
    /** Every generator in a loaded chunk, working or not. */
    private static final List<ForceFieldGeneratorBlockEntity> LOADED = new ArrayList<>();

    private final ForceFieldGeneratorBlockEntity generator;

    GeneratorField(ServerLevel level, ForceFieldGeneratorBlockEntity generator) {
        super(level, generator.shape());
        this.generator = generator;
    }

    static void loaded(ForceFieldGeneratorBlockEntity generator) { if (!LOADED.contains(generator)) LOADED.add(generator); }
    static void gone(ForceFieldGeneratorBlockEntity generator) { LOADED.remove(generator); }
    public static List<ForceFieldGeneratorBlockEntity> generators() { return List.copyOf(LOADED); }

    static void tick(MinecraftServer server) {
        for (ForceFieldGeneratorBlockEntity g : generators()) {
            if (g.isRemoved() || !(g.getLevel() instanceof ServerLevel level)) { LOADED.remove(g); continue; }
            // (Too far from anybody for its chunk to be running: its wall is where it was once somebody is near again.)
            if (level.getServer() == server && level.shouldTickBlocksAt(ChunkPos.asLong(g.getBlockPos()))) g.work(level); else g.sleeps();
        }
    }
    static void stopped() { LOADED.clear(); }

    BlockPos at() { return generator.getBlockPos(); }
    public ForceFieldGeneratorBlockEntity generator() { return generator; }

    @Override int skins() { return FieldGeometry.skins(generator.fieldLevel()); }
    @Override int colour() { return 0x6FE8D2; }
    @Override boolean stopsBodies() { return true; }

    /** Whether {@code p} is its owner, or on their team. */
    boolean owns(Player p) { return owns(p.getUUID()) || p instanceof ServerPlayer && allied(p); }
    private boolean owns(UUID who) {
        UUID owner = generator.owner();
        return owner == null || owner.equals(who) || HeroTeams.sameTeam(level.getServer(), owner, who);
    }
    /** (The world's own teams count too, while the owner is here to ask.) */
    private boolean allied(Player p) {
        ServerPlayer owner = generator.owner() == null ? null : level.getServer().getPlayerList().getPlayer(generator.owner());
        return owner != null && owner.isAlliedTo(p);
    }

    @Override boolean passes(Entity e) {
        if (e instanceof ServerPlayer p) return generator.anyone() || owns(p) || lives(p);
        return e instanceof OwnableEntity pet && pet.getOwnerUUID() != null && (generator.anyone() || owns(pet.getOwnerUUID()));
    }
    /** Whether {@code p}'s bed is inside: nobody can be walled out of their own home. */
    private boolean lives(ServerPlayer p) {
        return p.getRespawnPosition() != null && p.getRespawnDimension() == level.dimension() && shape().holds(Vec3.atCenterOf(p.getRespawnPosition()));
    }

    @Override void told(ServerPlayer p) {
        Component who = generator.ownerName().isEmpty() ? Component.translatable("force_field.heroesevolved.somebody") : Component.literal(generator.ownerName());
        p.displayClientMessage(Component.translatable("force_field.heroesevolved.wall", who).withStyle(ChatFormatting.AQUA), true);
    }
    @Override void broken(TrueBlue.Run by) { generator.broken(); }
}
