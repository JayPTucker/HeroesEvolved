package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.reborn.QuestWalls;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Where a generator's wall may stand. Never where it would shut anybody out of something that isn't its owner's: a quest place,
 * a dungeon, one of the Bureau's stations, the first town and its barn, a village's bell, somebody else's wall. And only in the
 * new world, because nobody anywhere else has what it takes to break it.
 */
final class FieldGround {
    /** Clear ground there has to be between it and a quest place, for people to come up to that from any side. */
    private static final double CLEAR = 60, NEAR = 12;

    private FieldGround() {}

    /** Why it can't, as the end of a language key ({@code force_field.heroesevolved.refused.<why>}), or null if it can. */
    static @Nullable String refuses(ServerLevel level, Shape shape, @Nullable UUID owner, ForceField self) {
        if (!NewWorld.is(level)) return "elsewhere";
        for (AABB place : Dungeons.places(level)) if (shape.touches(place.inflate(CLEAR))) return "quest";
        for (AABB place : QuestWalls.places(level)) if (shape.touches(place.inflate(CLEAR))) return "quest";
        if (level.dimension() == NewWorld.WORLD) {
            BlockPos middle = BlockPos.containing(shape.centre());
            if (FirstTown.near(level, middle, (int) Math.ceil(shape.r()) + 4)) return "town";
            BlockPos bell = Villages.nearestBell(level, middle, (int) Math.ceil(shape.r()) + 2).orElse(null);
            if (bell != null && shape.holds(Vec3.atCenterOf(bell))) return "village";
            if (station(level, shape)) return "station";
        }
        for (ForceField other : Fields.all())
            if (other != self && other.level() == level && other instanceof GeneratorField g && g.standing() && g.shape().touches(shape) && !friends(level, owner, g)) return "other";
        return null;
    }
    private static boolean friends(ServerLevel level, @Nullable UUID owner, GeneratorField other) {
        UUID theirs = other.generator().owner();
        return owner == null || theirs == null || owner.equals(theirs) || com.jayptucker.heroesevolved.team.HeroTeams.sameTeam(level.getServer(), owner, theirs);
    }

    /** Whether it would reach one of the Bureau's relay stations: the chunks it covers know which structures cross them. */
    private static boolean station(ServerLevel level, Shape shape) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(OutpostStructure.RELAY);
        if (structure == null) return false;
        AABB box = shape.box().inflate(NEAR);
        for (int x = (int) Math.floor(box.minX) >> 4; x <= (int) Math.floor(box.maxX) >> 4; x++) for (int z = (int) Math.floor(box.minZ) >> 4; z <= (int) Math.floor(box.maxZ) >> 4; z++) {
            if (!level.hasChunk(x, z)) continue;
            for (StructureStart start : level.structureManager().startsForStructure(new net.minecraft.world.level.ChunkPos(x, z), s -> s == structure))
                if (start.isValid() && shape.touches(AABB.of(start.getBoundingBox()).inflate(NEAR))) return true;
        }
        return false;
    }
}
