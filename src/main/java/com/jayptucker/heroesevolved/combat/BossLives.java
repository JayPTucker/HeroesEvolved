package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.network.BossLivesPayload;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.wither.WitherArena;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Lives in the two great fights (Trello #257). Every player has {@link #MAX} lives against the Wither, counted across every
 * attempt they ever make, and {@link #MAX} in each attempt at the End's finale (the Dragon and Sylar's Inheritance). Dying in
 * the fight costs one; leaving by the return breach or the refuge costs nothing. Dying on the last one doesn't kill them.
 * Against the Wither their power goes off in one last light ({@link #lastLight}), a blast that wounds the boss (within its
 * own caps) and supercharges every ally near, and they wake in the Asylum ({@code asylum/Asylum}). In the End they go down
 * on one knee and stay there ({@code endgame/Spent}).
 *
 * <p>The HUD draws the lives as the player's own head under the ability tiles while they are in either fight, cracked and
 * grey for each one lost ({@code gui/BossLivesHud}, from {@link BossLivesPayload}).</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BossLives {
    /** Lives against the Wither, ever; and in each attempt at the End. */
    public static final int MAX = 3;
    /** How far the last light reaches: allies inside it are supercharged, and the boss is struck if it is inside. */
    public static final double REACH = 48;
    /** The supercharge it leaves on allies: a Surge, twice the usual 15 s. */
    public static final int SURGE_TICKS = 600;
    /** What it takes off the boss before the boss's own per-hit cap: a share of its health. */
    public static final float BOSS_SHARE = .15F;
    /** The blow the last light deals the boss: the fallen player's own, so the boss counts it as a fighter's. */
    public static final ResourceKey<DamageType> LAST_LIGHT = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "last_light"));

    /** The two fights that count lives. */
    public enum Fight {
        WITHER, FINALE;

        public Component title() { return Component.translatable("lives.heroesevolved.fight." + name().toLowerCase(java.util.Locale.ROOT)); }
    }

    /** Lives lost in each fight, kept on the player through death. */
    public record Lost(int wither, int finale) {
        public static final Lost NONE = new Lost(0, 0);
        public static final Codec<Lost> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("wither", 0).forGetter(Lost::wither),
                Codec.INT.optionalFieldOf("finale", 0).forGetter(Lost::finale)).apply(i, Lost::new));

        public int of(Fight fight) { return fight == Fight.WITHER ? wither : finale; }

        public Lost with(Fight fight, int lost) {
            lost = Math.clamp(lost, 0, MAX);
            return fight == Fight.WITHER ? new Lost(lost, finale) : new Lost(wither, lost);
        }
    }

    /** When {@link #died} last counted a death that goes on (a life lost, not the last): the game time, by player. */
    private static final Map<UUID, Long> COUNTED = new HashMap<>();

    /** What each player's HUD was last told: the fight they're in (-1 none) and lives lost in it. */
    private static final Map<UUID, Integer> SENT = new HashMap<>();

    private BossLives() {}

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    public static Lost lost(ServerPlayer p) { return p.getData(ModDataAttachments.BOSS_LIVES); }

    public static int lost(ServerPlayer p, Fight fight) { return lost(p).of(fight); }

    public static int left(ServerPlayer p, Fight fight) { return MAX - lost(p, fight); }

    public static void set(ServerPlayer p, Fight fight, int lost) {
        p.setData(ModDataAttachments.BOSS_LIVES, lost(p).with(fight, lost));
        sync(p, true);
    }

    /**
     * A rewind has put {@code p} back to a moment when they had spent {@code witherThen} and {@code finaleThen} lives: a
     * death it undid gives back the life it cost (December 2026, the user: "Give it back"). It only ever gives back, never
     * takes away lives restored since, and never touches a last light (that one is no death, and is spent for good).
     */
    public static void rewound(ServerPlayer p, int witherThen, int finaleThen) {
        if (com.jayptucker.heroesevolved.asylum.Asylum.inside(p) || com.jayptucker.heroesevolved.asylum.Asylum.held(p)) return;
        for (Fight fight : Fight.values()) {
            int now = lost(p, fight), then = Math.max(0, fight == Fight.WITHER ? witherThen : finaleThen);
            if (now >= MAX || then >= now) continue;
            set(p, fight, then);
            p.sendSystemMessage(Component.translatable("lives.heroesevolved.given_back" + (fight == Fight.FINALE ? ".end" : ""), MAX - then, fight.title()).withStyle(ChatFormatting.AQUA));
        }
    }

    /** Every life back, in both fights (the admin's Restore, and a return from the Asylum). */
    public static void restore(ServerPlayer p) {
        p.setData(ModDataAttachments.BOSS_LIVES, Lost.NONE);
        sync(p, true);
    }

    /**
     * The fight {@code p} is in now, or null: inside the Wither's cage while it lives (not once its star is going off),
     * or one of the End's party in its arena while the finale runs.
     */
    public static @Nullable Fight fight(ServerPlayer p) {
        if (WitherArena.inside(p)) {
            var boss = WitherArena.boss();
            return boss != null && boss.isAlive() && !boss.dying() ? Fight.WITHER : null;
        }
        if (EndBattle.active() && EndBattle.inArena(p) && EndBattle.current().party.containsKey(p.getUUID())) return Fight.FINALE;
        return null;
    }

    /** The boss of {@code fight} now: the Wither, or the finale's Sylar once he has risen, otherwise its Dragon. */
    public static @Nullable LivingEntity boss(Fight fight) {
        if (fight == Fight.WITHER) return WitherArena.boss();
        var e = EndBattle.current();
        if (e == null) return null;
        return e.sylar != null && e.sylar.isAlive() ? e.sylar : e.dragon;
    }

    // ------------------------------------------------------------------
    // Falling
    // ------------------------------------------------------------------

    /**
     * After everything that can save a life has had its turn (a totem, the Anchor of Return, Regeneration's last stand):
     * a death in a fight costs a life, and the last one is no death: the last light, or down on one knee in the End.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void died(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || p.isSpectator()) return;
        // Already gone in a last light, waiting a tick to wake in the Asylum, or a /kill inside it: nothing is taken.
        // (Only those two: a stay-holder who dies anywhere else dies as anyone would; see Asylum.fell.)
        if (com.jayptucker.heroesevolved.asylum.Asylum.fell(p)) {
            event.setCanceled(true);
            return;
        }
        Fight fight = fight(p);
        if (fight == null) return;
        if (fall(p, fight)) event.setCanceled(true);
        else {
            COUNTED.put(p.getUUID(), p.level().getGameTime());
            if (fight == Fight.FINALE) com.jayptucker.heroesevolved.endgame.FallenFighter.fell(p);
        }
    }

    /**
     * Will this death not happen, because {@link #died} turns it into the last light or a knee on the ground, or the Asylum holds it off? The
     * rewind's death listener asks before offering to undo a death (time/TimeRewindService): it runs at LOWEST too, in
     * either order. Offered for a last light, a "death" that never happened, the rewind carried them out of the Asylum
     * and back into the fight. Once {@link #died} has counted this death as one that goes on, the answer is no.
     */
    public static boolean spares(ServerPlayer p) {
        if (p.isSpectator() || COUNTED.getOrDefault(p.getUUID(), -1L) == p.level().getGameTime()) return false;
        if (com.jayptucker.heroesevolved.asylum.Asylum.held(p)) return true;
        Fight fight = fight(p);
        return fight != null && lost(p, fight) + 1 >= MAX;
    }

    /**
     * {@code p} has died in {@code fight}: a life is gone. Returns true if it was the last, when the death doesn't happen:
     * the last light goes off instead, or, in the End, they go down on one knee ({@code endgame/Spent}).
     */
    public static boolean fall(ServerPlayer p, Fight fight) {
        int lost = lost(p, fight) + 1;
        set(p, fight, lost);
        if (lost < MAX) {
            int left = MAX - lost;
            p.sendSystemMessage(Component.translatable((left == 1 ? "lives.heroesevolved.one_left" : "lives.heroesevolved.left") + (fight == Fight.FINALE ? ".end" : ""),
                    left, fight.title()).withStyle(ChatFormatting.RED));
            return false;
        }
        if (fight == Fight.FINALE) com.jayptucker.heroesevolved.endgame.Spent.fall(p);
        else lastLight(p, fight);
        return true;
    }

    /**
     * The last life: their power goes off in them. A white blast as big as an Eclipse's, that wounds the boss (its own
     * caps still hold) and supercharges every ally within {@link #REACH}, and then they're gone from the fight, into the
     * Asylum. It is nobody's death: their belongings stay on them.
     */
    public static void lastLight(ServerPlayer p, Fight fight) {
        ServerLevel level = p.serverLevel();
        Vec3 at = p.position();
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        p.removeAllEffects();
        com.jayptucker.heroesevolved.network.SetPiecePayload.send(level, com.jayptucker.heroesevolved.styles.Piece.LAST_LIGHT,
                at, at.add(0, 1, 0), 12, null);
        level.playSound(null, at.x, at.y, at.z, com.jayptucker.heroesevolved.sounds.ModSounds.NUCLEAR_BLAST.get(), SoundSource.PLAYERS, 4F, 1.25F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 3F, .5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 3F, .5F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(level, at, 160, 2.5F, 50);
        com.jayptucker.heroesevolved.network.ScreenTintPayload.sendAround(level, at, 96, 0xE0FFFFFF, 14,
                com.jayptucker.heroesevolved.network.ScreenTintPayload.Style.FLASH);
        LivingEntity boss = boss(fight);
        if (boss != null && boss.isAlive() && boss.level() == level && boss.distanceToSqr(p) <= REACH * REACH) {
            DamageSource blow = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(LAST_LIGHT), p, p);
            boss.invulnerableTime = 0;
            boss.hurt(blow, boss.getMaxHealth() * BOSS_SHARE);
        }
        int lit = 0;
        for (ServerPlayer ally : level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(REACH)))
            if (ally != p && ally.isAlive() && !ally.isSpectator() && Allies.allied(p, ally)) {
                com.jayptucker.heroesevolved.amplify.Amplification.lastLight(ally, SURGE_TICKS);
                ally.sendSystemMessage(Component.translatable("lives.heroesevolved.ally_lit", p.getDisplayName()).withStyle(ChatFormatting.GOLD));
                lit++;
            }
        HeroesEvolved.LOGGER.info("{} spent their last life against the {} ({} allies lit)", p.getName().getString(), fight, lit);
        p.sendSystemMessage(Component.translatable("lives.heroesevolved.last_light", fight.title()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
        for (ServerPlayer witness : level.players())
            if (witness != p && witness.distanceToSqr(p) <= 128 * 128)
                witness.sendSystemMessage(Component.translatable("lives.heroesevolved.seen", p.getDisplayName()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        com.jayptucker.heroesevolved.asylum.Asylum.admit(p, fight);
    }

    // ------------------------------------------------------------------
    // The HUD
    // ------------------------------------------------------------------

    /** Tells {@code p}'s HUD which fight they're in and how many lives they've lost there, when that changes. */
    public static void sync(ServerPlayer p, boolean force) {
        Fight fight = fight(p);
        int code = fight == null ? -1 : fight.ordinal() * 8 + lost(p, fight);
        Integer sent = SENT.get(p.getUUID());
        if (!force && sent != null && sent == code) return;
        SENT.put(p.getUUID(), code);
        BossLivesPayload.send(p, fight == null ? -1 : fight.ordinal(), fight == null ? 0 : lost(p, fight));
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 != 0) return;
        for (ServerPlayer p : List.copyOf(event.getServer().getPlayerList().getPlayers())) sync(p, false);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { SENT.remove(event.getEntity().getUUID()); COUNTED.remove(event.getEntity().getUUID()); }

    // ------------------------------------------------------------------
    // Admin
    // ------------------------------------------------------------------

    public static String describe(ServerPlayer p) {
        Lost l = lost(p);
        Fight now = fight(p);
        return p.getName().getString() + ": " + (MAX - l.wither()) + "/" + MAX + " against the Wither, " + (MAX - l.finale()) + "/" + MAX
                + " in the finale" + (now == null ? "" : "; fighting the " + now.name().toLowerCase(java.util.Locale.ROOT) + " now")
                + (com.jayptucker.heroesevolved.asylum.Asylum.inside(p) ? "; in the Asylum" : "") + ".";
    }
}
