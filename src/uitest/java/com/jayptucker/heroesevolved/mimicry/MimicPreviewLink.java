package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.mimicry.MimicMoves.Move;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** What Empathic Mimicry's scenes need from inside its package. */
public final class MimicPreviewLink {
    private MimicPreviewLink() {}
    /** Nothing seen, nobody remembered, and themselves. */
    public static void reset(ServerPlayer p) {
        MimicryService.forget(p);
        p.setData(ModDataAttachments.MIMIC_MEMORY, MimicryService.Memory.empty());
        MimicMoves.letGo(p);
        Glimpses.forget(p); Threads.forget(p); MimicTravel.forget(p); MimicHidden.forget(p); Feels.forget(p); Likewise.forget(p); Copies.forget(p); InStep.forget(p); MimicSkills.forget(p); MetEveryone.MET.forget(p);
        MetEveryone.MET.sync(p, true);
    }
    public static void remembers(ServerPlayer p, ResourceLocation... powers) {
        for (ResourceLocation power : powers) MimicryService.remember(p, power, 5);
        MimicryService.beYourself(p);
        MetEveryone.MET.sync(p, true);
    }
    /** Turns into whoever's in that place, 0 on. */
    public static void be(ServerPlayer p, int slot) { MimicryService.choose(p, slot); MetEveryone.MET.sync(p, true); }
    public static boolean press(ServerPlayer p, Move move, Press how) { Press.down(p, move.key); return MimicMoves.press(p, move, how); }
    public static void release(ServerPlayer p, Move move) { MimicMoves.release(p, move); }
    public static void did(Entity who, Seen what) { Glimpses.did(who, what); }
    /** As far as anybody can see, they've just done one of their power's five. */
    public static void did(ServerPlayer who, ResourceLocation power, int slot) { Glimpses.did(who, power, AbilityRegistry.ABILITIES.get(power).actions().get(AbilitySlot.values()[slot]), Press.TAP); }
    public static String id(ResourceLocation power, int slot) { return AbilityRegistry.ABILITIES.get(power).actions().get(AbilitySlot.values()[slot]).definition().id().getPath(); }
    public static void guarded(LivingEntity who, ResourceLocation power) { Likewise.guarded(who, power); }
    public static void tie(ServerPlayer p, LivingEntity to) { Threads.tie(p, to); }
    public static void surge(ServerPlayer p, boolean on) { if (on) MetEveryone.MET.surge(p, true); else MetEveryone.MET.endSurge(p); }
    /** I Remember You, with these to choose from. */
    public static void remembers(ServerPlayer p) { MimicSkills.remember(p); }
    public static void feet(ServerPlayer p, MimicTravel.Way way) {
        MimicTravel.feet(p, way, 600);
        for (var from : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(9)))
            { MimicMoves.show(p, com.jayptucker.heroesevolved.styles.Piece.MIMIC_FEET, from.position(), p.position(), way.ordinal(), p, from.getId()); return; }
    }
    public static boolean yawn(ServerPlayer p) { return MimicHidden.yawn(p); }
}
