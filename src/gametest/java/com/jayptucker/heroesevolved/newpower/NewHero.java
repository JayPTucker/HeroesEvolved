package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.aurora.AuroraService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.redshift.RedshiftService;
import com.jayptucker.heroesevolved.shade.ShadeService;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.sunborn.SunbornService;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One hero with a power of the new world, for a game test: standing at (5, 2, 2) of {@code rewind_empty} facing +Z, on the
 * ground, with full stamina and a full reserve, pressing real action keys. Everything it adds is taken away again by
 * {@link #clean}, which every check that fails calls first ({@link #check}).
 */
public final class NewHero {
    public static final float FOE_HEALTH = 200;
    private static int IDS;
    public final GameTestHelper h;
    public final ServerPlayer p;
    private final List<Entity> added = new ArrayList<>();
    /** The last thing the game told them: why a move was refused, for a failure's message. */
    public String told = "nothing";

    public NewHero(GameTestHelper h, ResourceLocation power, int level, String... nodes) { this(h, power, level, false, nodes); }

    /** {@code real}: a player in the world, whom area searches find (a friend has to be one). */
    public NewHero(GameTestHelper h, ResourceLocation power, int level, boolean real, String... nodes) {
        this.h = h;
        GameProfile profile = new GameProfile(UUID.randomUUID(), "hero" + IDS++);
        try {
            if (real) {
                p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, net.minecraft.server.level.ClientInformation.createDefault()) {
                    @Override public void displayClientMessage(net.minecraft.network.chat.Component text, boolean bar) { told = text.getString(); super.displayClientMessage(text, bar); }
                };
                Connection connection = new Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
                new EmbeddedChannel(connection);
                p.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(p.getServer(), connection, p,
                        net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false)) {
                    @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { Wire.over(player, packet); }
                };
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            } else {
                p = new FakePlayer(h.getLevel(), profile) {
                    @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
                    @Override public void displayClientMessage(net.minecraft.network.chat.Component text, boolean bar) { told = text.getString(); }
                };
                Connection connection = p.connection.getConnection();
                Field channel = Connection.class.getDeclaredField("channel");
                channel.setAccessible(true);
                if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            }
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(at(5, 2, 2));
        p.setYRot(0); p.setXRot(0);
        p.setOnGround(true);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerProgressionService.setPowerLevel(p, level);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(power.toString(), new SkillTreeData.Build(level, Set.of(nodes), Map.of(), 0)));
        rest();
        if (real) h.getLevel().addNewPlayer(p);
    }

    public Vec3 at(double x, double y, double z) { return Vec3.atBottomCenterOf(h.absolutePos(BlockPos.ZERO)).add(x, y, z); }

    public void rest() { PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p)); }

    /** Puts two heroes on one team, for as long as this one lasts. */
    public void ally(NewHero other) {
        var board = h.getLevel().getScoreboard();
        team = board.addPlayerTeam("new" + p.getId());
        board.addPlayerToTeam(p.getScoreboardName(), team);
        board.addPlayerToTeam(other.p.getScoreboardName(), team);
    }
    private net.minecraft.world.scores.PlayerTeam team;

    /** Whether they have been told what the two of them do together ({@link Together#found}). */
    public boolean knows(String id) {
        ResourceLocation power = com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(p).assignedPower().orElseThrow().getKey();
        return p.getData(ModDataAttachments.POWER_JOURNEY).uses(power.getPath(), "together_" + id) > 0;
    }
    /** Both have been told about {@code id}: before either is cleaned away. */
    public void bothTold(NewHero other, String id) { ok(knows(id) && other.knows(id), "Both are told of " + id + ": " + knows(id) + ", " + other.knows(id)); }

    /** Turns the server's PvP on until {@link #clean}: with it off every other player is a friend. */
    public void pvp() {
        if (pvpBefore == null) pvpBefore = p.server.isPvpAllowed();
        p.server.setPvpAllowed(true);
    }
    private Boolean pvpBefore;

    /** Every move of the power off its cooldown, and the stamina back. */
    public void ready() {
        rest();
        com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
    }

    /** A sturdy, unarmed pillager {@code x} to the side and {@code z} ahead; {@code still} has no mind (and never moves). */
    public Pillager foe(double x, double z, boolean still) {
        Pillager foe = EntityType.PILLAGER.create(h.getLevel());
        foe.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        foe.setNoAi(still);
        foe.setPersistenceRequired();
        var health = foe.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(FOE_HEALTH);
        foe.setHealth(FOE_HEALTH);
        foe.moveTo(p.getX() + x, p.getY(), p.getZ() + z, 180, 0);
        foe.setOnGround(true);
        add(foe);
        return foe;
    }

    /** An arrow of {@code by}'s, {@code from} the hero and flying {@code v} a tick with no fall. */
    public Arrow arrow(LivingEntity by, Vec3 from, Vec3 v) {
        Arrow arrow = EntityType.ARROW.create(h.getLevel());
        arrow.setOwner(by);
        arrow.setNoGravity(true);
        arrow.setPos(p.position().add(from));
        arrow.setDeltaMovement(v);
        add(arrow);
        return arrow;
    }

    public <T extends Entity> T add(T e) { if (!h.getLevel().addFreshEntity(e)) throw new AssertionError("Fixture: " + e + " would not enter the world"); added.add(e); return e; }

    public static float hurt(LivingEntity foe) { return foe.getMaxHealth() - (foe.isAlive() ? foe.getHealth() : 0); }

    public AbilityUseResult press(String action) { return AbilityUseService.activateAction(p, key(action), false); }
    public void release(String action) { AbilityUseService.releaseAction(p, key(action)); }
    /** What the loadout calls an action: a core move by its slot, a learned skill by its id. */
    private String key(String action) {
        var power = com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(p).assignedPower().orElseThrow().getKey();
        return com.jayptucker.heroesevolved.skills.Loadout.available(p, power).stream().filter(e -> e.action().definition().id().getPath().equals(action))
                .map(com.jayptucker.heroesevolved.skills.Loadout.Entry::key).findFirst().orElse(action);
    }

    /** Up in the air over where it stood. */
    public void lift(double up) { p.setPos(p.position().add(0, up, 0)); p.setOnGround(false); }

    public void look(Vec3 target) { p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target); }

    /** Runs a check now; if it fails, tidies up first. */
    public void check(Runnable check) {
        try { check.run(); }
        catch (RuntimeException | AssertionError failure) { clean(); throw failure; }
    }
    public void after(int ticks, Runnable check) { h.runAfterDelay(ticks, () -> check(check)); }
    public void finish(int ticks, Runnable check) { h.runAfterDelay(ticks, () -> { check(check); clean(); h.succeed(); }); }

    public void ok(boolean fact, String what) { h.assertTrue(fact, what); }

    public void clean() {
        if (pvpBefore != null) { p.server.setPvpAllowed(pvpBefore); pvpBefore = null; }
        Casts.forget(p, null);
        Soaring.stop(p, false);
        Press.forget(p);
        com.jayptucker.heroesevolved.combat.Ultimates.stop(p);
        com.jayptucker.heroesevolved.combo.TrueBlue.stop(p);
        com.jayptucker.heroesevolved.combat.PowerCombos.resetCooldown(p);
        com.jayptucker.heroesevolved.electro.ElectroMoves.forget(p);
        com.jayptucker.heroesevolved.pyro.PyroService.forget(p);
        com.jayptucker.heroesevolved.hydro.HydroService.forget(p);
        com.jayptucker.heroesevolved.phasing.DensityService.forget(p);
        com.jayptucker.heroesevolved.flight.FlightService.stopForPowerRemoval(p); com.jayptucker.heroesevolved.flight.FlightMoves.forget(p);
        com.jayptucker.heroesevolved.radiation.RadiationService.stopAll(p);
        com.jayptucker.heroesevolved.invisibility.InvisibilityService.forget(p);
        com.jayptucker.heroesevolved.regeneration.RegenerationService.forget(p); com.jayptucker.heroesevolved.regeneration.BodyService.forget(p);
        com.jayptucker.heroesevolved.shapeshift.ShapeshiftService.forget(p);
        com.jayptucker.heroesevolved.mimicry.MimicEvents.stopAll(p); com.jayptucker.heroesevolved.mimicry.MimicryService.forget(p);
        com.jayptucker.heroesevolved.sonic.SonicService.forget(p);
        com.jayptucker.heroesevolved.vibe.VibeService.forget(p);
        com.jayptucker.heroesevolved.time.TimeFixtures.forget(p);
        AuroraService.forget(p);
        SunbornService.forget(p);
        WorldwalkingService.forget(p);
        com.jayptucker.heroesevolved.worldwalking.ShopDoor.shut(p);
        RedshiftService.forget(p);
        com.jayptucker.heroesevolved.heavyweight.HeavyweightService.forget(p);
        ShadeService.lost(p); ShadeService.forget(p);
        com.jayptucker.heroesevolved.overgrowth.OvergrowthService.forget(p);
        com.jayptucker.heroesevolved.entropy.EntropyService.forget(p);
        com.jayptucker.heroesevolved.duplication.DuplicationService.forget(p);
        com.jayptucker.heroesevolved.mirage.MirageService.forget(p); com.jayptucker.heroesevolved.mirage.MirageService.lost(p);
        for (Entity e : added) { if (e instanceof LivingEntity t) Captives.free(t); e.discard(); }
        added.clear();
        if (team != null) { h.getLevel().getScoreboard().removePlayerTeam(team); team = null; }
        if (h.getLevel().getEntity(p.getUUID()) == p) h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
    }

    /** What a power does to the whole world outlasts the test that did it (a storm goes on for a minute, a pulse stops machines): both are over now. */
    public static void fair(net.minecraft.server.level.ServerLevel level) {
        com.jayptucker.heroesevolved.grid.GridDisruption.clear();
        level.setWeatherParameters(6000, 0, false, false);
        level.setRainLevel(0); level.setThunderLevel(0);
    }
}
