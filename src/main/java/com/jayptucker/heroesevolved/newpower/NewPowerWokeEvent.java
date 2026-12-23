package com.jayptucker.heroesevolved.newpower;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/**
 * This player's new power has just woken for the first time, and its scene is over: they are on their feet with it, in
 * the new world. Posted on NeoForge's game bus, on the server, once for each player ever, by {@link Sleepers}: whichever
 * of the powers it was (Worldwalking too), however it woke (danger, the first dawn, a console). If they leave during the
 * scene or the server stops, it is posted when they are next back.
 *
 * <p>This is the one place the story of the new world starts from ({@code docs/2.0-plan.md}, Chapter One). Listen with
 * {@code @SubscribeEvent}; don't look for the moment anywhere else.
 */
public final class NewPowerWokeEvent extends Event {
    private final ServerPlayer player;
    private final ResourceLocation power;

    public NewPowerWokeEvent(ServerPlayer player, ResourceLocation power) { this.player = player; this.power = power; }

    public ServerPlayer player() { return player; }
    public ResourceLocation power() { return power; }
}
