package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What Telepathy has always been able to do: hear what something is thinking, join minds with friends (and their voices with it), and
 * hear whatever has started hunting it. The five keys are {@link TelepathyMoves}'s, and what's in a head is {@link Minds}'s.
 */
public final class TelepathyService {
    private static final int TELEPATHY_COLOR_TINT = 0x40A070FF;

    private static final Map<UUID, Link> LINKS = new HashMap<>();
    private static final Map<UUID, Long> LAST_WARNING = new HashMap<>();

    private TelepathyService() {
    }

    // ------------------------------------------------------------------
    // Read Mind
    // ------------------------------------------------------------------

    public static LivingEntity mindInSight(ServerPlayer player, double range) {
        // A mind behind the Haitian's necklace can't be found at all.
        return Targeting.livingEntityInSight(player, range * com.jayptucker.heroesevolved.amplify.Amplification.reach(player),
                target -> !com.jayptucker.heroesevolved.item.HaitianNecklaceItem.worn(target));
    }

    /** A creature's surface thoughts, as Matt might hear them. */
    public static String thoughtsOf(LivingEntity target, ServerPlayer reader) {
        if (target instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity sylar) {
            return sylar.fighting() || sylar.frozenCity() ? sylar.mindLine()
                    : "A watchmaker counting heartbeats. He knows you are different. He wants to understand why.";
        }
        int health = Math.round(100.0F * target.getHealth() / target.getMaxHealth());
        String condition = health > 75 ? "" : health > 35
                ? " It hurts... (" + health + "%)" : " So much pain... (" + health + "%)";

        if (target instanceof Player other) {
            String held = other.getMainHandItem().isEmpty()
                    ? "nothing in particular"
                    : "their " + other.getMainHandItem().getHoverName().getString();
            return "\"...\" They're thinking about " + held + "." + condition;
        }
        if (target instanceof Mob mob) {
            LivingEntity prey = mob.getTarget();
            if (prey == reader) {
                return (target instanceof Creeper
                        ? "\"Closer... closer... ssss...\""
                        : "\"Kill " + reader.getName().getString() + ". Kill.\"") + condition;
            }
            if (prey != null) {
                return "\"" + prey.getName().getString() + "... must get "
                        + prey.getName().getString() + ".\"" + condition;
            }
            if (target instanceof Enemy) {
                return "\"Hungry. Waiting. Something will come.\"" + condition;
            }
            if (target instanceof Villager villager) {
                return "\"" + (villager.isBaby() ? "Play! Play!"
                        : "Work, trade, sleep. Hope the monsters stay away.") + "\"" + condition;
            }
            if (target instanceof Animal animal) {
                return "\"" + (animal.isBaby() ? "Mama? Food?"
                        : animal.isInLove() ? "Love is in the air."
                        : "Grass. Sun. Peace.") + "\"" + condition;
            }
        }
        return "\"...\" A quiet, simple mind." + condition;
    }

    /** True when a suggestion forbids this mob from targeting this entity. */
    public static boolean isForbiddenTarget(Mob mob, LivingEntity newTarget) {
        if(SuggestionService.forbidden(mob,newTarget))return true;
        return false;
    }

    // ------------------------------------------------------------------
    // Mind Link
    // ------------------------------------------------------------------

    /** Whether two of them are in the same link. */
    static boolean linkedWith(UUID a, UUID b) {
        for (Link link : LINKS.values()) if (link.members.contains(a) && link.members.contains(b)) return true;
        return false;
    }
    public static boolean hasLink(ServerPlayer player) {
        return LINKS.containsKey(player.getUUID());
    }

    /**
     * Join minds: with one friend, or with {@code everybody} who's willing. Linked minds see each other
     * through walls and feel it when one of them is hurt. Pressed again at one of them, it's their eyes for five seconds;
     * at anything else, everybody in the link is shown it.
     */
    public static boolean mindLink(ServerPlayer player, int powerLevel) { return mindLink(player, powerLevel, false); }
    public static boolean mindLink(ServerPlayer player, int powerLevel, boolean everybody) {
        LivingEntity viewed = mindInSight(player,24);
        if (!everybody && hasLink(player) && viewed instanceof ServerPlayer ally && LINKS.get(player.getUUID()).members.contains(ally.getUUID()))
            return PossessionService.start(player,ally,powerLevel,true);
        if(!everybody && hasLink(player)) {
            Vec3 point = viewed == null ? player.pick(32,0,false).getLocation() : viewed.getEyePosition();
            for(UUID id:LINKS.get(player.getUUID()).members){
                ServerPlayer member=player.server.getPlayerList().getPlayer(id);
                if(member==null||member.level()!=player.level())continue;
                if(viewed!=null)PrivateGlow.glow(member,viewed,100);
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(member,new com.jayptucker.heroesevolved.network.AbilityEffectPayload(Kind.MIND_LINK,member.getEyePosition(),point,.8f));
                member.displayClientMessage(Component.literal(player.getName().getString()+" shares a destination with your mind."),true);
            }
            return true;
        }
        List<UUID> members = new ArrayList<>();
        List<ServerPlayer> joined = new ArrayList<>();
        members.add(player.getUUID());
        // Aimed at one willing mind (a teammate, or someone crouching to say yes), the link is just the two of you;
        // otherwise it takes every willing mind nearby, a party.
        LivingEntity aimed = everybody ? null : Targeting.livingEntityInSight(player, 64, t -> t instanceof ServerPlayer);
        if (aimed instanceof ServerPlayer one && one != player && !one.isSpectator() && (player.isAlliedTo(one) || one.isShiftKeyDown())) {
            members.add(one.getUUID());
            joined.add(one);
        } else for (ServerPlayer other : player.serverLevel().players()) {
            if (other != player && !other.isSpectator()
                    && (player.isAlliedTo(other) || other.isShiftKeyDown())
                    && other.distanceToSqr(player) <= 32.0D * 32.0D) {
                members.add(other.getUUID());
                joined.add(other);
            }
        }
        if (members.size() < 2) {
            player.displayClientMessage(Component.literal(
                    "There are no willing minds to link with. A friend can crouch to say yes."), true);
            return false;
        }

        // Two minutes, three at tier 4, four at tier 5: long enough to talk across the world.
        long until = player.serverLevel().getGameTime() + 20L * (120 + 60 * Math.max(0, powerLevel - 3));
        LINKS.put(player.getUUID(), new Link(members, until));
        for (ServerPlayer other : joined) TelepathyGeometry.show(player.serverLevel(), com.jayptucker.heroesevolved.styles.Piece.MIND_JOINED, player.getEyePosition(), other.getEyePosition(), 1, other, player);
        for (UUID memberId : members) {
            ServerPlayer member = player.server.getPlayerList().getPlayer(memberId);
            if (member != null) {
                member.displayClientMessage(Component.literal(
                        "Your mind is linked with " + (members.size() - 1) + " other"
                                + (members.size() > 2 ? "s" : "") + (member == player
                                ? ". Talk and they hear you from anywhere. Hold Shift while you talk and only they hear you (Shift + Mind Link keeps it so)."
                                : ". Talk and you'll hear each other from anywhere. Hold Shift while you talk and only they hear you."))
                        .withStyle(ChatFormatting.LIGHT_PURPLE), true);
                ScreenTintPayload.send(member, TELEPATHY_COLOR_TINT, 20,
                        ScreenTintPayload.Style.VIGNETTE);
                whisper(member, 1.3F);
            }
        }
        return true;
    }

    /** Every Mind Link's members who are online: each group hears each other's voices from anywhere. */
    public static List<List<ServerPlayer>> linkGroups(MinecraftServer server) {
        List<List<ServerPlayer>> groups = new ArrayList<>();
        for (Link link : LINKS.values()) {
            List<ServerPlayer> online = new ArrayList<>();
            for (UUID id : link.members) {
                ServerPlayer member = server.getPlayerList().getPlayer(id);
                if (member != null) online.add(member);
            }
            if (online.size() > 1) groups.add(online);
        }
        return groups;
    }

    /** Whether the player is in any Mind Link, as its telepath or a member. */
    public static boolean linked(ServerPlayer player) {
        for (Link link : LINKS.values()) if (link.members.contains(player.getUUID())) return true;
        return false;
    }

    /** Warn the rest of a linked group when one of them is hurt. */
    public static void onLinkedMemberHurt(ServerPlayer victim, float damage) {
        MinecraftServer server = victim.server;
        for (Link link : LINKS.values()) {
            if (!link.members.contains(victim.getUUID())) {
                continue;
            }
            for (UUID memberId : link.members) {
                ServerPlayer member = server.getPlayerList().getPlayer(memberId);
                if (member == null || member == victim) {
                    continue;
                }
                member.displayClientMessage(Component.literal(
                        victim.getName().getString() + " is hurt! ("
                                + Math.round(victim.getHealth()) + " health left)")
                        .withStyle(ChatFormatting.RED), true);
                ScreenTintPayload.send(member, 0x40B01020, 8,
                        ScreenTintPayload.Style.VIGNETTE);
                PrivateGlow.glow(member, victim, 40);
            }
        }
    }

    // ------------------------------------------------------------------
    // Puppet
    // ------------------------------------------------------------------


    // ------------------------------------------------------------------
    // Passive, awakening, overexertion
    // ------------------------------------------------------------------

    /**
     * Hostile thoughts: when something out of sight starts hunting the
     * telepath, they hear it and roughly where it is.
     */
    public static void hearHostileThoughts(ServerPlayer telepath, Mob hunter) {
        long gameTime = telepath.serverLevel().getGameTime();
        Long last = LAST_WARNING.get(telepath.getUUID());
        if ((last != null && gameTime - last < 60) || telepath.hasLineOfSight(hunter)) {
            return;
        }
        LAST_WARNING.put(telepath.getUUID(), gameTime);

        telepath.displayClientMessage(Component.literal(
                "You hear hostile thoughts... a " + hunter.getName().getString()
                        + " is hunting you, " + direction(telepath, hunter) + ".")
                .withStyle(ChatFormatting.DARK_PURPLE), true);
        whisper(telepath, 0.7F);
        PrivateGlow.glow(telepath, hunter, 40);
    }

    /** Overexertion: every voice at once, all of them too loud. */
    public static void overload(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0));
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
        for (int voice = 0; voice < 4; voice++) {
            whisper(player, 0.6F + voice * 0.2F);
        }
        ScreenTintPayload.send(player, 0x80402060, 60, ScreenTintPayload.Style.PULSE);
        player.sendSystemMessage(Component.literal(
                "Too many voices at once!").withStyle(ChatFormatting.DARK_RED));
    }

    public static void stopAll(ServerPlayer player) {
        PossessionService.forget(player);
        Minds.forget(player);
        Reads.forget(player);
        Thoughts.THOUGHTS.forget(player);
        TelepathyHidden.forget(player);
        SuggestionService.forget(player);
        TelepathySkills.forget(player);
        LINKS.remove(player.getUUID());
        LAST_WARNING.remove(player.getUUID());
        PrivateGlow.clearFor(player);
    }

    // ------------------------------------------------------------------
    // Ticking
    // ------------------------------------------------------------------

    public static void tick(MinecraftServer server) {
        long gameTime = server.overworld().getGameTime();

        tickLinks(server, gameTime);
        Thoughts.THOUGHTS.tick(server);
        PossessionService.tick(server);
        Minds.tick(server);
        Reads.tick(server);
        SuggestionService.tick(server);
        TelepathySkills.tick(server);
        TelepathyHidden.tick(server);
    }

    private static void tickLinks(MinecraftServer server, long gameTime) {
        Iterator<Map.Entry<UUID, Link>> iterator = LINKS.entrySet().iterator();
        while (iterator.hasNext()) {
            Link link = iterator.next().getValue();
            if (gameTime >= link.until) {
                iterator.remove();
                continue;
            }
            if (gameTime % 20 != 0) {
                continue;
            }
            // Every linked mind sees every other, through anything.
            for (UUID viewerId : link.members) {
                ServerPlayer viewer = server.getPlayerList().getPlayer(viewerId);
                if (viewer == null) {
                    continue;
                }
                for (UUID memberId : link.members) {
                    ServerPlayer member = server.getPlayerList().getPlayer(memberId);
                    if (member != null && member != viewer && member.level() == viewer.level()) {
                        PrivateGlow.glow(viewer, member, 30);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------

    /** A private whisper only this player hears. */
    public static void whisper(ServerPlayer player, float pitch) {
        SoundEvent sound = player.getRandom().nextBoolean()
                ? SoundEvents.ILLUSIONER_CAST_SPELL : SoundEvents.VEX_AMBIENT;
        player.playNotifySound(sound, SoundSource.PLAYERS, 0.35F, pitch);
    }

    /** Where the other entity is, relative to where the player faces. */
    private static String direction(ServerPlayer player, LivingEntity other) {
        Vec3 offset = other.position().subtract(player.position());
        float bearing = (float) Math.toDegrees(Math.atan2(-offset.x, offset.z));
        float relative = Mth.wrapDegrees(bearing - player.getYRot());
        if (Math.abs(relative) <= 45.0F) {
            return "ahead of you";
        }
        if (Math.abs(relative) >= 135.0F) {
            return "behind you";
        }
        // Minecraft yaw grows clockwise, so a positive bearing is rightward.
        return relative > 0 ? "to your right" : "to your left";
    }

    private record Link(List<UUID> members, long until) {
    }
}
