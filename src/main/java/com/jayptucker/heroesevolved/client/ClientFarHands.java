package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.setpiece.FarHandShape;
import com.jayptucker.heroesevolved.network.FarHandsPayload;
import com.jayptucker.heroesevolved.telekinesis.FarHand.Doing;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every far hand this client has been told of ({@link FarHandsPayload}): whose it is, what's in it, and what it's doing.
 * {@code client/effects/setpiece/FarHandsArt} works out where that puts it, and draws it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientFarHands {
    /** How long one that's been told to go is still drawn, and how long they last that nothing more is heard of. */
    public static final int GOING = 6;
    private static final int LOST = 100;

    public static final class Shown {
        public final int slot;
        public Doing doing = Doing.WAITS;
        public int flags, on = -1, body = -1, lent = -1;
        public ItemStack stack = ItemStack.EMPTY;
        private long start;
        /** Where it's been told to be, now and a tick ago: a hand slides from one to the next. */
        private Vec3 to = Vec3.ZERO, was = Vec3.ZERO, told = Vec3.ZERO;
        /** What it looked like when it was last drawn (from its owner's feet), and when this began: it goes from that to whatever's next. */
        public FarHandShape.Pose drawn, from;
        private long changed = -1000;
        Shown(int slot) { this.slot = slot; }
        public boolean flag(int f) { return (flags & f) != 0; }
        public boolean empty() { return body < 0 && stack.isEmpty(); }
        /** Ticks it has been doing this, and ticks since it was doing something else. */
        public float age(float partial) { return now() - start + partial; }
        public float changed(float partial) { return now() - changed + partial; }
        public Vec3 to(float partial) { return was.lerp(to, partial); }
        private void step() { was = to; to = to.distanceToSqr(told) > 1600 ? told : to.lerp(told, .4); }
    }
    public static final class Hands {
        public final int owner;
        public int level;
        public boolean spent;
        public final List<Shown> all = new ArrayList<>();
        private long heard, goneAt = -1, spentAt = -1000;
        Hands(int owner) { this.owner = owner; }
        /** 1, and then nothing over a few ticks once they've gone. */
        public float there(float partial) { return goneAt < 0 ? 1 : Math.max(0, 1 - (now() - goneAt + partial) / GOING); }
        public float spent(float partial) { return now() - spentAt + partial; }
        /** How many of them have something on. */
        public int busy() { int n = 0; for (Shown h : all) if (!h.empty() || h.doing != Doing.WAITS || h.flag(FarHandsPayload.SECOND)) n++; return n; }
    }
    private static final Map<Integer, Hands> ALL = new HashMap<>();
    private ClientFarHands() {}
    private static long now() { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }

    public static void accept(FarHandsPayload p) {
        long now = now();
        Hands hands = ALL.get(p.owner());
        if (p.hands().isEmpty()) { if (hands != null && hands.goneAt < 0) hands.goneAt = now; return; }
        if (hands == null || hands.goneAt >= 0) ALL.put(p.owner(), hands = new Hands(p.owner()));
        if (p.spent() && !hands.spent) hands.spentAt = now;
        hands.level = p.level(); hands.spent = p.spent(); hands.heard = now;
        Hands them = hands;
        hands.all.removeIf(h -> p.hands().stream().noneMatch(n -> n.slot() == h.slot));
        for (FarHandsPayload.Hand n : p.hands()) {
            Shown h = them.all.stream().filter(o -> o.slot == n.slot()).findFirst().orElse(null);
            boolean fresh = h == null;
            if (fresh) them.all.add(h = new Shown(n.slot()));
            Doing doing = Doing.values()[Math.clamp(n.doing(), 0, Doing.values().length - 1)];
            long start = now - n.age();
            // The same thing again, only further on: it doesn't begin again for that.
            boolean goes = doing == h.doing && (doing == Doing.GOES || doing == Doing.GUARDS || doing == Doing.WAITS || doing == Doing.AWAY || Math.abs(start - h.start) <= 3);
            boolean other = n.body() != h.body || ItemStack.isSameItem(n.stack(), h.stack) == false || n.lent() != h.lent || (n.flags() ^ h.flags) != 0;
            if (fresh || !goes || other) { h.from = h.drawn; h.changed = now; h.start = start; }
            if (fresh || h.doing != doing) h.to = h.was = n.to();
            h.told = n.to();
            h.doing = doing; h.flags = n.flags(); h.on = n.on(); h.body = n.body(); h.lent = n.lent(); h.stack = n.stack();
        }
    }
    public static Collection<Hands> all() { return ALL.values(); }
    public static Hands of(Entity owner) { return owner == null ? null : ALL.get(owner.getId()); }
    public static boolean live() { return !ALL.isEmpty(); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (ALL.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { ALL.clear(); return; }
        if (mc.isPaused()) return;
        long now = now();
        ALL.values().removeIf(h -> h.goneAt >= 0 && now - h.goneAt > GOING || now - h.heard > LOST || !(mc.level.getEntity(h.owner) instanceof Player));
        for (Hands h : ALL.values()) for (Shown one : h.all) one.step();
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) ALL.clear(); }
}
