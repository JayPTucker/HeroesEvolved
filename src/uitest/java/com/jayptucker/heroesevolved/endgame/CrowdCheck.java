package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * For {@code uitest/MultiplayerCheckServer}'s {@code -PcheckOnly=crowd} (four players or more, each a real game): the End fight as a
 * crowd meets it. The Dragon's shackles, then a minute of it fighting them while they all run about and hit it; its fall and Sylar's
 * new lines on every screen; his copies, One Finger and the Hunger; two minutes of him in his three phases; and one of them dying in
 * the middle of it. What the clients saw they say themselves ({@link CrowdCheckClient}); here it is timed (how long the server's
 * ticks take) and nobody may be thrown out.
 */
public final class CrowdCheck {
    private CrowdCheck() {}

    /** Before an order to the clients, sent over the hotbar and taken off again there. */
    static final String ORDER = "CROWD_ORDER ";
    private static final ResourceLocation[] POWERS = {ModAbilities.TIME_MANIPULATION_ID, ModAbilities.PHASING_ID, ModAbilities.PYROKINESIS_ID, ModAbilities.CRYOKINESIS_ID, ModAbilities.ELECTROKINESIS_ID, ModAbilities.SUPERSPEED_ID};

    private static int t, over = -1;
    private static final TreeMap<Integer, List<Runnable>> PLAN = new TreeMap<>();
    private static final Map<UUID, Float> LEAST = new HashMap<>();
    private static List<ServerPlayer> all;
    private static Consumer<String> say, fail;
    private static String timing;
    private static long slowest, total, last;
    private static int timed;

    static void tell(ServerPlayer p, String order) { p.sendSystemMessage(Component.literal(ORDER + order), true); }
    private static void everyone(String order) { for (ServerPlayer p : all) tell(p, order); }
    private static void at(int tick, Runnable what) { PLAN.computeIfAbsent(tick, k -> new ArrayList<>()).add(what); }
    private static void check(boolean ok, String what) { if (ok) say.accept("PASS " + what); else fail.accept(what); }
    private static String name(ServerPlayer p) { return p.getGameProfile().getName(); }
    private static String number(double n) { return String.format(Locale.ROOT, "%.1f", n); }

    /** One tick of it; true once it is over. */
    public static boolean tick(ServerPlayer lead, List<ServerPlayer> others, Consumer<String> line, Consumer<String> failed) {
        if (all == null) {
            say = line;
            fail = failed;
            all = new ArrayList<>(List.of(lead));
            all.addAll(others);
            if (all.size() < 4) { fail.accept("the crowd's step needs four players (-PcheckPlayers=4), and there are " + all.size()); return true; }
            plan(lead);
        }
        // How long the server's own ticks take while they fight.
        long ns = lead.server.getTickTimesNanos()[(lead.server.getTickCount() + 99) % 100];
        if (timing != null) { total += ns; slowest = Math.max(slowest, ns); timed++; }
        for (ServerPlayer p : all) if (p.isAlive()) LEAST.merge(p.getUUID(), p.getHealth(), Math::min);
        List<Runnable> now = PLAN.remove(t++);
        if (now != null) for (Runnable r : now) try { r.run(); } catch (RuntimeException | AssertionError e) { fail.accept("at " + t + ": " + e); e.printStackTrace(); }
        return over >= 0 && t > over;
    }
    private static void time(String what) {
        if (timing != null && timed > 0) say.accept("server ticks, " + timing + ": " + number(total / 1e6 / timed) + " ms on average, " + number(slowest / 1e6) + " ms at most, over " + timed);
        timing = what;
        total = slowest = 0;
        timed = 0;
    }

    private static void command(MinecraftServer server, String text) { server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), text); }
    private static EndBattle.Encounter e() { return EndBattle.current(); }
    private static int move(String id) { return Inheritance.OPERATOR.indexOf(id); }
    /** Each on their own side of the middle, turned along it until nothing (a pillar, say) stands between them and it. */
    private static void round(Vec3 middle, double r) {
        var level = e().level;
        for (int i = 0; i < all.size(); i++) {
            Vec3 at = null;
            double share = Math.PI * 2 / all.size();
            for (int turn = 0; turn < 9; turn++) {
                double a = share * i + .4 + (turn + 1) / 2 * (turn % 2 == 0 ? .1 : -.1) * share, x = middle.x + Math.cos(a) * r, z = middle.z + Math.sin(a) * r;
                Vec3 spot = new Vec3(x, EndGeometry.waveHeight(level, x, z, 65), z);
                boolean open = EndMoves.seen(level, middle.add(0, 1.62, 0), spot.add(0, 1.62, 0)) && Math.abs(spot.y - middle.y) < 4;
                if (at == null || open) at = spot;
                if (open) break;
            }
            EndBattle.place(all.get(i), level, at, (float) Math.toDegrees(Math.atan2(at.x - middle.x, middle.z - at.z)), 0);
        }
    }
    /** What {@code p} carries and wears, slot by slot. */
    private static String carries(ServerPlayer p) {
        var out = new ArrayList<String>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (!p.getInventory().getItem(i).isEmpty()) out.add(i + " " + p.getInventory().getItem(i));
        return String.join(", ", out);
    }
    /** Nothing of his own going on, and one of him: the next thing he does is what the script asks for. */
    private static void waits() {
        Inheritance f = e().duel;
        f.cancel();
        InheritanceCopies.gone(f);
        f.rest = 400;
    }
    private static void well(boolean tough) {
        for (ServerPlayer p : all) {
            if (!p.isAlive()) continue;
            p.getAbilities().invulnerable = false;
            p.onUpdateAbilities();
            p.removeEffect(MobEffects.DAMAGE_RESISTANCE);
            if (tough) p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100_000, 3, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100_000, 3, false, false));
            p.setHealth(p.getMaxHealth());
            p.getFoodData().setFoodLevel(20);
            LEAST.put(p.getUUID(), p.getHealth());
        }
    }
    private static String hurt() { return String.join(", ", all.stream().map(p -> name(p) + " " + number(LEAST.getOrDefault(p.getUUID(), 0F)) + "/" + number(p.getMaxHealth())).toList()); }
    private static void here(String when) {
        for (ServerPlayer p : all) check(!p.hasDisconnected() && p.level().dimension() == Level.END && p.isAlive(), name(p) + " is in the End " + when + (p.isAlive() ? "" : " (dead)") + " (" + p.level().dimension().location() + ")");
    }

    private static void plan(ServerPlayer lead) {
        MinecraftServer server = lead.server;
        int n = all.size();
        at(1, () -> {
            for (int i = 0; i < n; i++) {
                ServerPlayer p = all.get(i);
                ResourceLocation id = POWERS[i % POWERS.length];
                p.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(id));
                command(server, "heroesevolved power replace " + name(p) + " " + id.getPath());
                command(server, "heroesevolved power level " + name(p) + " 20");
                p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
                p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
                p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
                p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
                p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(i == 0 ? ModItems.HIRO_SWORD.get() : Items.NETHERITE_SWORD));
            }
        });
        at(40, () -> {
            String refused = EndgameCheck.begin(lead);
            check(refused.isEmpty(), "the Dragon wakes over the lead" + (refused.isEmpty() ? "" : ": " + refused));
            for (int i = 1; i < n; i++) {
                ServerPlayer p = all.get(i);
                var end = server.getLevel(Level.END);
                Vec3 to = lead.position().add(i % 2 == 0 ? 3 : -3, 0, 1 + i);
                end.getChunk(net.minecraft.core.BlockPos.containing(to));
                EndBattle.place(p, end, to, lead.getYRot(), 0);
            }
        });
        at(200, () -> {
            here("as the Dragon wakes");
            check(e().seal.fighters().size() == n, "all " + n + " of them are in the Dragon's fight (" + e().seal.fighters().size() + "); its health is " + number(e().dragon.getMaxHealth() * e().damage.units(e().dragon)));
        });

        // The shackles.
        at(220, () -> {
            well(true);
            // Two and two, close together.
            for (int i = 0; i < n; i++) {
                double x = (i / 2 % 2 == 0 ? 12 : -12) + i % 2 * 4, z = i / 4 == 0 ? 14 : -14;
                EndBattle.place(all.get(i), e().level, new Vec3(x, EndGeometry.waveHeight(e().level, x, z, 65), z), 0, 0);
            }
        });
        at(250, () -> {
            int chains = e().seal.shackles.begin();
            check(chains == SealGeometry.shackles(n), "the Dragon chains " + n + " of them with " + chains + " chains (" + e().seal.shackles.status() + ")");
            for (var chain : e().seal.shackles.chains) { tell(chain.a, "shot shackles " + (SealGeometry.SHACKLE + 16) + " " + chain.b.getId()); tell(chain.b, "shot shackles " + (SealGeometry.SHACKLE + 16) + " " + chain.a.getId()); }
            everyone("saw END_SHACKLE " + (SealGeometry.SHACKLE + 10) + " " + chains);
        });
        // The first pair run opposite ways by themselves, as players do; the others stay.
        at(250 + SealGeometry.SHACKLE + 40, () -> {
            var chain = e().seal.shackles.chains.getFirst();
            Vec3 apart = chain.a.position().subtract(chain.b.position()).multiply(1, 0, 1).normalize();
            tell(chain.a, "walk " + number(Math.toDegrees(Math.atan2(-apart.x, apart.z))) + " 60");
            tell(chain.b, "walk " + number(Math.toDegrees(Math.atan2(apart.x, -apart.z))) + " 60");
            say.accept("the first pair, " + number(chain.a.distanceTo(chain.b)) + " blocks apart, run opposite ways");
        });
        at(250 + SealGeometry.SHACKLE + 110, () -> check(e().seal.shackles.chains.size() == SealGeometry.shackles(n) - 1, "running apart broke one chain and only that (" + e().seal.shackles.status() + ")"));
        at(250 + SealGeometry.SHACKLE + SealGeometry.SHACKLE_HOLDS + 10, () -> check(e().seal.shackles.chains.isEmpty() && LEAST.values().stream().anyMatch(least -> least < 20), "the others shut on them (least health: " + hurt() + ")"));

        // The Dragon fights them, and they run about and hit what they can reach.
        int fight = 500;
        at(fight, () -> { well(true); round(new Vec3(.5, 65, .5), 14); e().still(false); e().rest = 0; everyone("run 1"); time("the Dragon fighting " + n + " of them"); });
        for (int i = 1; i <= 4; i++) { int k = i; at(fight + i * 280, () -> everyone("shot dragon" + k + " 1 " + e().dragon.getId())); }
        int fall = fight + 1200;
        at(fall - 5, () -> { time(null); here("after a minute of the Dragon"); say.accept("least health against the Dragon: " + hurt()); everyone("run 0"); });

        // It falls, and he says who he is.
        at(fall, () -> { well(true); say.accept(EndBattle.operatorStart(lead, 4)); });
        int change = fall + EndGeometry.FALL_TICKS;
        for (int i = 0; i < 6; i++) { int k = i; at(change + 140 + i * 140, () -> everyone("shot reveal" + k + " 1")); }
        int sylar = change + EndGeometry.CHANGE_TICKS + 20;
        at(sylar, () -> {
            check(EndgameCheck.stage() == EndBattle.SYLAR && EndgameCheck.sylarStands(), "the change ends in Sylar's fight (stage " + EndgameCheck.stage() + ")");
            here("as his fight begins");
            everyone("lines");
            e().duel.ticks = 400;
            e().holdOff(100_000);
            waits();
            well(true);
        });

        // His copies.
        int copies = sylar + 40;
        at(copies, () -> { waits(); round(e().sylar.position(), 9); });
        at(copies + 20, () -> {
            say.accept(EndBattle.operatorMove(lead, move("copies")));
            everyone("shot flicker " + InheritanceGeometry.SPLIT / 2 + " " + e().sylar.getId());
            everyone("saw INHERIT_COPY 20 1");
        });
        at(copies + 20 + InheritanceGeometry.SPLIT + 30, () -> {
            int out = e().duel.copies.size();
            check(out > 0 && InheritanceCopies.whole(e().duel), "he is in " + (out + 1) + " places at once");
            everyone("bodies " + (out + 1));
            everyone("shot copies 1 " + e().sylar.getId());
        });
        at(copies + 20 + InheritanceGeometry.SPLIT + InheritanceGeometry.MOCKS + 20, () -> { everyone("run 1"); time("Sylar and his copies"); });
        at(copies + 380, () -> { time(null); everyone("run 0"); say.accept("least health against the copies: " + hurt() + "; " + e().duel.copies.size() + " copies left"); });

        // One Finger, standing still and then running.
        int finger = copies + 420;
        at(finger, () -> { waits(); well(true); round(e().sylar.position(), 11); });
        at(finger + 20, () -> {
            say.accept(EndBattle.operatorMove(lead, move("finger")));
            long seen = all.stream().filter(p -> EndMoves.seen(e().level, e().sylar.getEyePosition(), p.getEyePosition())).count();
            check(seen == n && e().duel.lines.size() == n, "a line for each of the " + n + " (" + e().duel.lines.size() + "; he sees " + seen + ")");
            everyone("saw INHERIT_FINGER 8 " + n);
            everyone("shot finger 14 " + e().sylar.getId());
        });
        at(finger + 20 + InheritanceGeometry.FINGER * 3 + 20, () -> check(all.stream().allMatch(p -> LEAST.get(p.getUUID()) < p.getMaxHealth()), "standing still, all of them were cut (" + hurt() + ")"));
        at(finger + 140, () -> { waits(); well(true); round(e().sylar.position(), 11); everyone("run 1"); });
        at(finger + 170, () -> say.accept("running: " + EndBattle.operatorMove(lead, move("finger"))));
        at(finger + 260, () -> { everyone("run 0"); say.accept("running all along, One Finger left them at " + hurt()); });

        // The Hunger, on the second of them: first left alone, then cut by the others' own blows.
        int hunger = finger + 300;
        ServerPlayer prey = all.get(1);
        at(hunger, () -> { waits(); well(true); round(e().sylar.position(), 6); });
        at(hunger + 20, () -> {
            say.accept(EndBattle.operatorMove(prey, move("hunger")));
            everyone("saw INHERIT_HUNGER 10 1");
            everyone("shot hunger " + (InheritanceGeometry.HUNGER + 40) + " " + e().sylar.getId());
        });
        at(hunger + 20 + InheritanceGeometry.HUNGER + InheritanceGeometry.HUNGER_TAKES + 5, () -> {
            check(EndBattle.interference(prey) && e().duel.robbed == prey, "left alone he takes " + name(prey) + "'s power");
            check(all.stream().filter(p -> p != prey).noneMatch(EndBattle::interference), "and nobody else's");
            tell(prey, "powerless 5");
        });
        at(hunger + 20 + InheritanceGeometry.HUNGER + InheritanceGeometry.HUNGER_TAKES + InheritanceGeometry.HUNGER_KEEPS + 30, () -> check(!EndBattle.interference(prey), "and " + name(prey) + " has it again after a while"));
        int cut = hunger + 440;
        at(cut, () -> { waits(); well(true); round(e().sylar.position(), 2.4); });
        at(cut + 10, () -> say.accept(EndBattle.operatorMove(prey, move("hunger"))));
        at(cut + 10 + InheritanceGeometry.HUNGER + 5, () -> {
            check(e().duel.prey == prey, "he draws on " + name(prey) + " again");
            for (ServerPlayer p : all) if (p != prey) tell(p, "strike 60");
        });
        at(cut + 10 + InheritanceGeometry.HUNGER + InheritanceGeometry.HUNGER_TAKES + 10, () -> { check(!EndBattle.interference(prey), "the others' own blows cut it (" + e().duel.status() + ")"); everyone("run 0"); });

        // Him as he is, in each of his phases.
        int free = cut + 200;
        for (int phase = 1; phase <= 3; phase++) {
            int k = phase, from = free + (phase - 1) * 800;
            at(from, () -> {
                time("Sylar's phase " + k + " against " + n);
                if (k > 1) say.accept(EndBattle.operatorStart(lead, 1));
                well(true);
                e().rest = 0;
                everyone("run 1");
            });
            for (int i = 1; i <= 2; i++) { int shot = i; at(from + i * 260, () -> everyone("shot phase" + k + "_" + shot + " 1 " + e().sylar.getId())); }
            at(from + 780, () -> { here("after his phase " + k); say.accept("least health in phase " + k + ": " + hurt()); });
        }

        // One of them dies in the middle of it.
        int death = free + 2420;
        ServerPlayer dies = all.getLast();
        String who = name(dies);
        String[] carried = {""};
        at(death, () -> {
            time("one of them dead");
            well(true);
            dies.removeAllEffects();
            // (Nearly gone already: a blow big enough to kill them outright would wear out all their armor as well.)
            dies.setHealth(.5F);
            dies.invulnerableTime = 0;
            carried[0] = carries(dies);
            say.accept(who + " dies: " + dies.hurt(e().sylar.damageSources().mobAttack(e().sylar), 60) + ", alive " + dies.isAlive() + ", fighters " + e().duel.fighters().size());
            tell(dies, "died");
        });
        at(death + 60, () -> everyone("shot onedead 1 " + e().sylar.getId()));
        at(death + 160, () -> {
            ServerPlayer back = server.getPlayerList().getPlayerByName(who);
            check(back != null && back.isAlive() && back.onGround() && EndBattle.sheltered(back), who + " woke at the refuge, on the ground (" + (back == null ? "gone" : back.blockPosition() + ", alive " + back.isAlive()) + ")");
            if (back != null) check(carries(back).equals(carried[0]) && carried[0].contains("chestplate"), "and still has what they carried, each thing in its place (" + carries(back) + "; before: " + carried[0] + ")");
            if (back != null) tell(back, "shot woke 1");
        });
        at(death + 400, () -> {
            time(null);
            ServerPlayer back = server.getPlayerList().getPlayerByName(who);
            check(back != null, who + " is still on the server after dying");
            if (back == null) return;
            all.set(n - 1, back);
            say.accept(who + " after dying: alive " + back.isAlive() + ", " + back.gameMode.getGameModeForPlayer() + ", in " + back.level().dimension().location() + " at " + back.blockPosition() + "; the fight has " + (e() == null ? "ended" : e().duel == null ? "no duel" : e().duel.fighters().size() + " fighters, " + e().duel.status()));
            tell(back, "shot afterdeath 1");
            check(e() != null && e().stage == EndBattle.SYLAR, "and the others' fight goes on");
        });
        at(death + 460, () -> {
            everyone("run 0");
            EndBattle.reset(server, false);
            for (ServerPlayer p : all) check(!p.hasDisconnected(), name(p) + " was never thrown out");
        });
        over = death + 560;
    }
}
