package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.network.FieldActionPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** What a button of a generator's screen does, on the server, for whoever may press it. */
public final class FieldActions {
    private FieldActions() {}

    public static void press(ServerPlayer p, FieldActionPayload press) {
        if (!p.isAlive() || p.isSpectator() || !p.canInteractWithBlock(press.at(), 4) || !p.serverLevel().hasChunkAt(press.at())
                || !(p.serverLevel().getBlockEntity(press.at()) instanceof ForceFieldGeneratorBlockEntity g)) return;
        String said = "";
        if (press.what() != FieldActionPayload.What.LOOK) {
            if (!g.mayChange(p) || !p.serverLevel().mayInteract(p, press.at())) said = "yours";
            else switch (press.what()) {
                case REACH -> g.reach(press.value());
                case ON -> g.on(press.value() != 0);
                case ANYONE -> g.anyone(press.value() != 0);
                case UPGRADE -> said = g.upgrade(p);
                default -> {}
            }
        }
        PacketDistributor.sendToPlayer(p, g.screen(p, said));
    }

    /** The next level fitted by hand, and what to say of it. */
    static Component upgrade(ServerPlayer p, ForceFieldGeneratorBlockEntity g) {
        String said = !g.mayChange(p) ? "yours" : g.upgrade(p);
        return said(said, g.fieldLevel()).copy().withStyle(said.equals("done") ? ChatFormatting.AQUA : ChatFormatting.GRAY);
    }
    /** (The screen says the same things.) */
    public static Component said(String said, int level) {
        return switch (said) {
            case "done" -> Component.translatable("force_field.heroesevolved.said.done", level, FieldGeometry.radius(level), FieldGeometry.skins(level));
            case "coils" -> Component.translatable("force_field.heroesevolved.said.coils", level + 1, FieldGeometry.coils(level + 1));
            default -> Component.translatable("force_field.heroesevolved.said." + said);
        };
    }
}
