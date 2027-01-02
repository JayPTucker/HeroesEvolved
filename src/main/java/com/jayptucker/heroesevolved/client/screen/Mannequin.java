package com.jayptucker.heroesevolved.client.screen;

import com.jayptucker.heroesevolved.client.effects.Careful;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;

/**
 * A stand-in for the player on a screen, to try armour on: their skin and their arms, but nobody's body, in no world's list and with an
 * id of its own, so nothing a power draws on the real one is drawn on it. It stands far below the world, where no name tag shows.
 */
final class Mannequin extends RemotePlayer {
    private final AbstractClientPlayer of;

    Mannequin(ClientLevel level, AbstractClientPlayer of) {
        super(level, new GameProfile(UUID.randomUUID(), "Mannequin"));
        this.of = of;
        moveTo(0, -4096, 0);
        setOldPosAndRot();
    }

    @Override public PlayerSkin getSkin() { return of.getSkin(); }
    @Override public boolean isModelPartShown(PlayerModelPart part) { return part != PlayerModelPart.CAPE && of.isModelPartShown(part); }

    /** Draws it standing with its feet at {@code x}, {@code foot}, turned {@code yaw} degrees, {@code scale} pixels to a block. */
    void stand(GuiGraphics g, int x, int foot, float scale, float yaw) {
        tickCount = (int) (Minecraft.getInstance().level.getGameTime() % 24_000);
        yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = yaw;
        setYRot(yaw);
        yRotO = yaw;
        setXRot(0);
        xRotO = 0;
        Quaternionf upright = new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(-8));
        Careful.layers(() -> InventoryScreen.renderEntityInInventory(g, x, foot, scale, new Vector3f(), upright, null, this));
    }
}
