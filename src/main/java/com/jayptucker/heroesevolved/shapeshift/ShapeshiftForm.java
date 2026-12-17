package com.jayptucker.heroesevolved.shapeshift;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * One shape a shapeshifter can wear: a creature's type; for a person, {@link EntityType#PLAYER} with their profile
 * (id, name and skin); or for a block, {@link EntityType#FALLING_BLOCK} (a block-sized body) with the block's state.
 * A creature of a kind whose every one looks different (Minecraft Comes Alive's people) also keeps the {@link Look} of
 * the one it was taken from, and one that differs from its kind's default (a brown wolf, a tabby cat) keeps its
 * {@link Look#shared} variant. Two forms are the same when their {@link #key()}s match: the type id for a creature,
 * {@code <type>@<uuid>} for one with a look of its own, {@code player:<uuid>} for a person and {@code block:<id>} for a
 * block, so copying two people (or two blocks) gives two forms.
 */
public record ShapeshiftForm(EntityType<?> type, Optional<GameProfile> profile, Optional<Look> look, Optional<BlockState> block) {
    /**
     * How one creature looked: who it was, their name, and the other mod's own saved data for their face, skin, clothes
     * and hair ({@code village/Villagers.look}). A stand-in is dressed in it ({@code Villagers.dress}).
     */
    public record Look(UUID source, String name, CompoundTag data) {
        static final StreamCodec<RegistryFriendlyByteBuf, Look> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Look::source, ByteBufCodecs.stringUtf8(256), Look::name, ByteBufCodecs.COMPOUND_TAG, Look::data,
                Look::new);

        /**
         * A look others of the kind share (a wolf's coat, {@code ShapeshiftForms.look}): unnamed, and its source is an id
         * made from the look itself, so the same coat copied twice is one form.
         */
        public static Look shared(EntityType<?> type, CompoundTag data) {
            return new Look(UUID.nameUUIDFromBytes((ShapeshiftForms.id(type) + data.toString()).getBytes(java.nio.charset.StandardCharsets.UTF_8)), "", data);
        }
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, ShapeshiftForm> STREAM_CODEC = StreamCodec.of(
            (b, f) -> {
                b.writeUtf(ShapeshiftForms.id(f.type).toString());
                ByteBufCodecs.optional(ByteBufCodecs.GAME_PROFILE).encode(b, f.profile);
                ByteBufCodecs.optional(Look.STREAM_CODEC).encode(b, f.look);
                b.writeVarInt(f.block.map(Block::getId).orElse(-1));
            },
            b -> {
                EntityType<?> type = ShapeshiftForms.type(b.readUtf());
                Optional<GameProfile> profile = ByteBufCodecs.optional(ByteBufCodecs.GAME_PROFILE).decode(b);
                Optional<Look> look = ByteBufCodecs.optional(Look.STREAM_CODEC).decode(b);
                int state = b.readVarInt();
                Optional<BlockState> block = state < 0 ? Optional.empty() : Optional.of(Block.stateById(state));
                return new ShapeshiftForm(type == null ? EntityType.PIG : type, profile, look, block);
            });

    public ShapeshiftForm(EntityType<?> type, Optional<GameProfile> profile) { this(type, profile, Optional.empty(), Optional.empty()); }

    /** A creature's form that keeps how this one of them looks. */
    public static ShapeshiftForm of(EntityType<?> type, Look look) {
        return new ShapeshiftForm(type, Optional.empty(), Optional.of(look), Optional.empty());
    }

    public static ShapeshiftForm of(EntityType<?> type) { return new ShapeshiftForm(type, Optional.empty()); }

    /** A block's form: a block-sized body that, held still, is drawn as the block itself (see {@code ShapeshiftBlocks}). */
    public static ShapeshiftForm of(BlockState state) {
        return new ShapeshiftForm(EntityType.FALLING_BLOCK, Optional.empty(), Optional.empty(), Optional.of(state));
    }

    /** Whether this is a block's form. */
    public boolean isBlock() { return block.isPresent(); }

    /** A creature's form: neither a person's nor a block's. */
    public boolean creature() { return profile.isEmpty() && block.isEmpty(); }

    public @Nullable BlockState blockOrNull() { return block.orElse(null); }

    /** A person's form: a copy of their profile, keeping only what a body needs (id, name, skin). */
    public static ShapeshiftForm of(GameProfile person) {
        GameProfile copy = new GameProfile(person.getId(), person.getName());
        for (Property texture : person.getProperties().get("textures")) copy.getProperties().put("textures", texture);
        return new ShapeshiftForm(EntityType.PLAYER, Optional.of(copy));
    }

    public boolean person() { return profile.isPresent(); }

    public @Nullable GameProfile personOrNull() { return profile.orElse(null); }

    /** What makes two forms the same shape. */
    public String key() {
        if (block.isPresent()) return "block:" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block.get().getBlock());
        if (profile.isPresent()) return "player:" + profile.get().getId();
        return look.map(l -> ShapeshiftForms.id(type) + "@" + l.source()).orElseGet(() -> ShapeshiftForms.id(type).toString());
    }

    /** The name to show for this form: the person's name, the creature's (or this one's own) or the block's. */
    public String name() { return description().getString(); }

    public net.minecraft.network.chat.Component description() {
        if (block.isPresent()) return block.get().getBlock().getName();
        if (profile.isPresent()) return net.minecraft.network.chat.Component.literal(profile.get().getName());
        return look.filter(l -> !l.name().isEmpty())
                .<net.minecraft.network.chat.Component>map(l -> net.minecraft.network.chat.Component.literal(l.name()))
                .orElseGet(type::getDescription);
    }

    // ---- Saving ----

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", ShapeshiftForms.id(type).toString());
        block.ifPresent(state -> tag.put("block", net.minecraft.nbt.NbtUtils.writeBlockState(state)));
        profile.ifPresent(p -> {
            tag.putUUID("id", p.getId());
            tag.putString("name", p.getName());
            for (Property texture : p.getProperties().get("textures")) {
                tag.putString("skin", texture.value());
                if (texture.signature() != null) tag.putString("signature", texture.signature());
            }
        });
        look.ifPresent(l -> {
            tag.putUUID("lookOf", l.source());
            tag.putString("lookName", l.name());
            tag.put("look", l.data().copy());
        });
        return tag;
    }

    public static @Nullable ShapeshiftForm load(CompoundTag tag) {
        EntityType<?> type = ShapeshiftForms.type(tag.getString("type"));
        if (type == null) return null;
        if (tag.contains("block", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            BlockState state = net.minecraft.nbt.NbtUtils.readBlockState(
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("block"));
            return state.isAir() ? null : of(state);
        }
        if (type == EntityType.FALLING_BLOCK) return null;
        if (!tag.hasUUID("id")) {
            if (type == EntityType.PLAYER) return null;
            return tag.hasUUID("lookOf") && tag.contains("look", net.minecraft.nbt.Tag.TAG_COMPOUND)
                    ? of(type, new Look(tag.getUUID("lookOf"), tag.getString("lookName"), tag.getCompound("look"))) : of(type);
        }
        GameProfile profile = new GameProfile(tag.getUUID("id"), tag.getString("name"));
        if (tag.contains("skin"))
            profile.getProperties().put("textures", new Property("textures", tag.getString("skin"),
                    tag.contains("signature") ? tag.getString("signature") : null));
        return new ShapeshiftForm(EntityType.PLAYER, Optional.of(profile));
    }

    /** True if this is {@code player}'s own shape. */
    public boolean isOf(Player player) { return profile.map(p -> p.getId().equals(player.getUUID())).orElse(false); }

    public @Nullable UUID personId() { return profile.map(GameProfile::getId).orElse(null); }
}
