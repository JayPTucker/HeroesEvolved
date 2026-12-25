package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.time.TimeCrack;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sylar's end needs whoever has Space-Time, and they may have crashed or lost their connection in the middle of the fight
 * (the user, December 24, 2026: "use their player model and an NPC just in case"). So how they look is kept as they fight
 * ({@link Look}), and if they are gone as it comes to it, or go while it plays, this plays their part in it: their name, their
 * skin and what they wore, for as long as his last cut lasts, until the hole has them. It is nobody: it has nothing
 * that can be lost, is never written down, and what is theirs of it (the shards) goes to the player it stands in for.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Understudy extends FakePlayer {
    /** How somebody looks: who they are with their skin, which outer parts of it they show, the hand they use, and what they have on. */
    public record Look(GameProfile profile, byte parts, boolean left, Map<EquipmentSlot, ItemStack> worn) {
        public static Look of(ServerPlayer p) {
            Map<EquipmentSlot, ItemStack> worn = new EnumMap<>(EquipmentSlot.class);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                // (Hiro's sword is one of a kind: they are only shown with it.)
                ItemStack stack = p.getItemBySlot(slot);
                if (!stack.isEmpty() && !stack.is(ModItems.HIRO_SWORD.get())) worn.put(slot, stack.copy());
            }
            return new Look(p.getGameProfile(), p.getEntityData().get(DATA_PLAYER_MODE_CUSTOMISATION), p.getMainArm() == HumanoidArm.LEFT, worn);
        }

        CompoundTag save(HolderLookup.Provider access) {
            CompoundTag tag = new CompoundTag(), on = new CompoundTag();
            tag.putUUID("id", profile.getId());
            tag.putString("name", profile.getName());
            tag.putByte("parts", parts);
            tag.putBoolean("left", left);
            ListTag skin = new ListTag();
            for (Property p : profile.getProperties().get("textures")) {
                CompoundTag one = new CompoundTag();
                one.putString("value", p.value());
                if (p.signature() != null) one.putString("signature", p.signature());
                skin.add(one);
            }
            tag.put("skin", skin);
            worn.forEach((slot, stack) -> on.put(slot.getName(), stack.save(access)));
            tag.put("worn", on);
            return tag;
        }
        static @Nullable Look load(CompoundTag tag, HolderLookup.Provider access) {
            if (!tag.hasUUID("id")) return null;
            GameProfile profile = new GameProfile(tag.getUUID("id"), tag.getString("name"));
            for (Tag raw : tag.getList("skin", Tag.TAG_COMPOUND)) {
                CompoundTag one = (CompoundTag) raw;
                profile.getProperties().put("textures", new Property("textures", one.getString("value"), one.contains("signature") ? one.getString("signature") : null));
            }
            Map<EquipmentSlot, ItemStack> worn = new EnumMap<>(EquipmentSlot.class);
            for (EquipmentSlot slot : EquipmentSlot.values())
                if (tag.getCompound("worn").contains(slot.getName())) ItemStack.parse(access, tag.getCompound("worn").getCompound(slot.getName())).ifPresent(s -> worn.put(slot, s));
            return new Look(profile, tag.getByte("parts"), tag.getBoolean("left"), worn);
        }

        /** Somebody else with the same name and skin. (Someone with no skin of their own has one of the game's, by their id: the same one.) */
        private GameProfile another() {
            UUID id = UUID.randomUUID();
            while (Math.floorMod(id.hashCode(), SKINS) != Math.floorMod(profile.getId().hashCode(), SKINS)) id = UUID.randomUUID();
            GameProfile out = new GameProfile(id, profile.getName());
            out.getProperties().putAll(profile.getProperties());
            return out;
        }
    }

    /** How many skins the game has for whoever has none (DefaultPlayerSkin, which only a client has). */
    private static final int SKINS = 18;
    /** Whoever plays the part now, or null. */
    private static @Nullable Understudy on;

    /** Whom it stands in for. */
    final UUID who;

    private Understudy(ServerLevel level, Look look) {
        super(level, look.another());
        who = look.profile.getId();
        getEntityData().set(DATA_PLAYER_MODE_CUSTOMISATION, look.parts);
        setMainArm(look.left ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
        look.worn.forEach((slot, stack) -> setItemSlot(slot, stack.copy()));
        setGameMode(GameType.SURVIVAL);
        setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
    }

    // ------------------------------------------------------------------ on and off

    /** Whoever plays the part now, or null with nobody needed. */
    public static @Nullable Understudy now() { return on; }

    /** Whether his end has nobody among {@code here} for that part, and somebody to show it to. */
    static boolean needed(Collection<ServerPlayer> here) {
        return !here.isEmpty() && here.stream().noneMatch(p -> p.isAlive() && !p.isSpectator() && SpaceTimeService.awakened(p));
    }

    /** Somebody who looks like {@code look} is standing at {@code at}. */
    static Understudy enter(ServerLevel level, Look look, Vec3 at, float yaw) {
        if (on != null) on.exit();
        Understudy u = new Understudy(level, look);
        u.moveTo(at.x, at.y, at.z, yaw, 0);
        u.setYHeadRot(yaw);
        on = u;
        // (No game shows a player it hasn't been told of. It is not in the list of who is playing: they aren't.)
        everyone(level, u.introduction());
        level.addNewPlayer(u);
        HeroesEvolved.LOGGER.info("{} isn't here for Sylar's end: somebody plays their part", look.profile.getName());
        return u;
    }

    private ClientboundPlayerInfoUpdatePacket introduction() {
        return new ClientboundPlayerInfoUpdatePacket(EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER,
                ClientboundPlayerInfoUpdatePacket.Action.UPDATE_GAME_MODE, ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LATENCY), List.of(this));
    }

    private static void everyone(ServerLevel level, Packet<?> packet) { level.getServer().getPlayerList().broadcastAll(packet); }

    /** The part is over: nobody was ever there. */
    void exit() {
        if (on == this) on = null;
        LastCut.leave(getUUID());
        BladeWounds.over(this);
        var talk = Dialogue.of(this);
        if (talk != null) Dialogue.end(talk);
        BlackHole.whole(getUUID());
        if (!isRemoved()) serverLevel().removePlayerImmediately(this, RemovalReason.DISCARDED);
        everyone(serverLevel(), new ClientboundPlayerInfoRemovePacket(List.of(getUUID())));
    }

    @SubscribeEvent public static void over(ServerTickEvent.Post event) { if (on != null && (!LastCut.watching(on) || on.isRemoved())) on.exit(); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { if (on != null) on.exit(); }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (on != null && event.getEntity() instanceof ServerPlayer p && p.connection != null) p.connection.send(on.introduction());
    }

    // ------------------------------------------------------------------ their body

    /** What everyone sees in the hand they strike with: Hiro's sword until it bursts in it, and then what is left of it. */
    void holds(boolean sword) {
        ItemStack stack = sword ? new ItemStack(ModItems.HIRO_SWORD.get()) : TimeCrack.shards();
        setItemSlot(EquipmentSlot.MAINHAND, stack);
        if (level() instanceof ServerLevel level) level.getChunkSource().broadcast(this, new ClientboundSetEquipmentPacket(getId(), List.of(Pair.of(EquipmentSlot.MAINHAND, stack.copy()))));
    }

    /** What throws or drags a player is carried out by their own game: nobody's does it for this one. */
    @Override public void tick() {
        Vec3 v = getDeltaMovement();
        move(MoverType.SELF, v.add(0, -.08, 0));
        setDeltaMovement(onGround() ? v.multiply(.55, 0, .55) : v.add(0, -.08, 0).multiply(.91, .98, .91));
    }
    @Override public boolean shouldBeSaved() { return false; }
}
