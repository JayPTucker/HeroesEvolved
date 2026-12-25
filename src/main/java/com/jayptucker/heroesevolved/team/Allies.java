package com.jayptucker.heroesevolved.team;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/**
 * The one question of who is on whose side, for every power and every skill.
 *
 * <ul>
 *     <li>{@link #allied}: the same team (one of ours, or the server's own scoreboard team), with a pet standing in for
 *     its owner. Your own pets are on your side; so are your allies' pets.</li>
 *     <li>{@link #shielded}: whether a blow must pass a creature by. The same as {@link #allied}, except between two
 *     players on one hero team with team PvP on (sparring): they may hurt each other. Pets stay shielded.</li>
 *     <li>{@link #spares}: whether a power must pass a creature by: an ally, or a player the caster may not hurt (PvP
 *     off, or the scoreboard's friendly fire). Area effects that otherwise reach everything near (a blizzard, a quake,
 *     a shove, a pull) ask this before they push, freeze, hold or curse anyone. Damage itself is also refused by
 *     vanilla ({@code ServerPlayer.hurt} asks {@code canHarmPlayer}), but a push, a freeze or a slow is not damage.</li>
 *     <li>{@link #foe}: whether a harmful power may strike a creature at all: alive, not spared, not an armour stand,
 *     not in someone's arms. Every power's own foe test starts from it (and may narrow it: Pyrokinesis spares villagers).</li>
 * </ul>
 *
 * <p>Support (heals, shields, carries, shared jumps, boosts) asks the friend questions that already exist
 * ({@code StyleOps.isFriend}, {@code FlightSkillService.isFriend}); they ask {@code isAlliedTo}, which a team's
 * scoreboard mirror answers, and {@link #allied} for pets.</p>
 */
public final class Allies {
    private Allies() {}

    /** Whether {@code a} and {@code b} are on the same side. */
    public static boolean allied(Entity a, Entity b) {
        if (a == null || b == null) return false;
        if (a == b) return true;
        UUID sideA = side(a), sideB = side(b);
        if (sideA.equals(sideB)) return true;
        MinecraftServer server = a.getServer();
        if (server != null && !a.level().isClientSide && HeroTeams.sameTeam(server, sideA, sideB)) return true;
        Entity ownerA = owner(a), ownerB = owner(b);
        return ownerA.isAlliedTo(ownerB) || ownerB.isAlliedTo(ownerA) || a.isAlliedTo(b) || b.isAlliedTo(a);
    }

    /**
     * Whether {@code a}'s blows, shots and harmful powers must pass {@code b} by: allies, unless both are players on a hero
     * team whose PvP is on. Help (heals, shields, carries) asks {@link #allied} and still reaches a sparring teammate.
     */
    public static boolean shielded(Entity a, Entity b) {
        return allied(a, b) && !sparring(a, b);
    }

    /** Two different players on the same hero team with team PvP on. */
    public static boolean sparring(Entity a, Entity b) {
        if (!(a instanceof Player) || !(b instanceof Player) || a == b) return false;
        MinecraftServer server = a.getServer();
        return server != null && !a.level().isClientSide && HeroTeams.sparring(server, a.getUUID(), b.getUUID());
    }

    /**
     * Whether a power cast by {@code caster} must leave {@code target} alone: their allies (and allies' pets), and players
     * they may not harm. The caster themself is not spared here; each move decides about its own caster.
     */
    public static boolean spares(ServerPlayer caster, Entity target) {
        if (target == null || target == caster) return false;
        if (shielded(caster, target)) return true;
        return target instanceof Player other && (caster.getServer() != null && !caster.getServer().isPvpAllowed() || !caster.canHarmPlayer(other));
    }

    /**
     * Whether a harmful power cast by {@code caster} may strike {@code target}: the one foe question. Not the caster, alive
     * and not watching, not {@link #spares spared}, not an armour stand (a stand is furniture: a blast once knocked over
     * the armour on display), and not a body someone is carrying (it is in their arms). About twenty powers each kept their
     * own copy, and they disagreed on stands, carried bodies and PvP (December 2026); ask this, then narrow it.
     */
    public static boolean foe(ServerPlayer caster, LivingEntity target) {
        return target != null && target != caster && target.isAlive() && !target.isSpectator()
                && !(target instanceof ArmorStand)
                && !com.jayptucker.heroesevolved.entity.EntityCarryService.isBeingCarried(target)
                // On a Heavyweight's shoulder anyone else can still hit it, but its holder's own blows go past it.
                && !com.jayptucker.heroesevolved.heavyweight.Load.holds(caster, target)
                // Nor is anybody on the other side of a force field: what a power does besides harm (a shove, a hold) has no other question to stop it.
                && !com.jayptucker.heroesevolved.forcefield.Fields.parts(target.level(), caster.position(), target.position())
                && !spares(caster, target);
    }

    private static final String TAKEN = "heroesevolved_side";
    /** Brings a wild creature over to {@code owner}'s side for good (Electrokinesis's Bad Idea): every power's friend question follows. */
    public static void take(Entity creature, ServerPlayer owner) { creature.getPersistentData().putUUID(TAKEN, owner.getUUID()); }
    public static boolean taken(Entity creature) { return creature.getPersistentData().hasUUID(TAKEN); }

    /** Whose side a creature is on: its owner's, if it has one, otherwise its own. */
    static UUID side(Entity entity) {
        if (entity instanceof net.minecraft.world.entity.Mob && taken(entity)) return entity.getPersistentData().getUUID(TAKEN);
        if (entity instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return pet.getOwnerUUID();
        return entity.getUUID();
    }

    private static Entity owner(Entity entity) {
        if (entity instanceof OwnableEntity pet && pet.getOwner() != null) return pet.getOwner();
        return entity;
    }
}
