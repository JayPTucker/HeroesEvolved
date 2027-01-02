package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.entity.client.FacePortrait;
import com.jayptucker.heroesevolved.network.DialogueGroupPayload;
import com.jayptucker.heroesevolved.network.DialogueLeadPayload;
import com.jayptucker.heroesevolved.network.DialoguePayload;
import com.jayptucker.heroesevolved.network.DialogueReplyPayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The dialogue box: a face-to-face conversation from story/dialogue/Dialogue, a page at a time. A wide parchment box
 * along the bottom of the screen; the line types itself out on the left ({@link DialogueTiming}, the server's own
 * pace) with a soft blip in the speaker's voice; on the right, their portrait (a live bust of them as they stand, or
 * their head, lit and turned toward the line, when they're kneeling, lying or sitting; a creature's face as its own
 * renderer frames it, {@link FacePortrait}) over a nameplate. When the line is typed a small arrow bobs: click, Space,
 * Enter or the inventory key goes on (or finishes the typing first). A question lists its replies under it: click one,
 * press its number, or move with the arrows and press Enter. Escape leaves the conversation. The game keeps running
 * behind it; it never pauses.
 * <p>
 * In a group conversation a row along the bottom of the box says who leads it: the leader alone goes on and picks the
 * replies, and sees everyone else's names there to hand the lead to with a click; the others see who leads and that
 * only they can go on, with the replies greyed out. Escape ends it for everyone if you lead, or leaves just you if you
 * don't. Who left or took the lead shows over the box for a few seconds (chat is hidden behind it).
 * <p>
 * A line said in passing (story/dialogue/Speech: a greeting on the road, a knock at the door, a warning) comes in the
 * same box, drawn over the HUD instead of as a screen ({@link #passing}): the player keeps moving and looking, nothing is
 * clicked, and the box goes on and shuts by itself, sitting above the hotbar. A conversation that starts takes over as
 * a screen.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class DialogueScreen extends Screen {
    /** The box: a dark frame round warm parchment, ink-brown text. */
    // The box is a little see-through (the world shows faintly behind the parchment); the words stay solid.
    private static final int FRAME = 0xE6201A16, BEVEL = 0xE07A6650, PAPER = 0xD2F1E8D4, PAPER_SHADE = 0xD2E4D7BC,
            INK = 0xFF2C241D, SHOUT = 0xFF8E1F1A, NARRATION = 0xFF5D5045, ACCENT = 0xFF9A5B26, WELL = 0xFFD8CAAD,
            WELL_TOP = 0xC8C9D6DA, PLATE = 0xD82A2320, HOVER = 0xFFE2D1AE, MUTED = 0xFF9C8F7E;
    private static final int LINE = 12, ROW = 14, PORTRAIT = 72, PAD = 10;
    /** Poses an actor stands upright in, for a bust; any other shows their face. */
    private static final Set<StoryActorEntity.Pose> UPRIGHT = EnumSet.of(StoryActorEntity.Pose.IDLE, StoryActorEntity.Pose.WAVE,
            StoryActorEntity.Pose.TALK, StoryActorEntity.Pose.STARTLE, StoryActorEntity.Pose.POINT, StoryActorEntity.Pose.PLEAD,
            StoryActorEntity.Pose.WATCH, StoryActorEntity.Pose.REACH, StoryActorEntity.Pose.SHOVE, StoryActorEntity.Pose.AIM,
            StoryActorEntity.Pose.GRIP, StoryActorEntity.Pose.HOVER, StoryActorEntity.Pose.WIND, StoryActorEntity.Pose.GIVES, StoryActorEntity.Pose.WAITS);
    /**
     * Speakers who exist only in a drawing (no entity in the level), by the negative id the server sends for them:
     * the Last Day's Sylar ({@code LastDayArt}).
     */
    public static final java.util.Map<Integer, java.util.function.Supplier<Entity>> STAND_INS = new java.util.HashMap<>();

    /** Who is in the group conversation and who leads it (the last the server sent), and what just happened in it. */
    private static DialogueGroupPayload party;
    /** The tally of the vote showing (the last the server sent), and the client tick it came. */
    private static com.jayptucker.heroesevolved.network.DialogueVotePayload tally;
    private static long tallyAt;
    private static Component notice = Component.empty();
    private static long noticeAt = -1;
    /** Which conversation the notice is about: a new one never shows an old one's. */
    private static int noticeTalk = -1;
    /** How long a notice stays over the box, and how long it takes to fade, in milliseconds. */
    private static final long NOTICE_MS = 5000, FADE_MS = 1000;
    /** The footer row's height in a group conversation. */
    private static final int FOOT = 16;

    /** The box of a line said in passing, drawn over the HUD (not a screen), or null. */
    private static DialogueScreen passing;
    /** How far a box said in passing sits above the bottom of the screen: clear of the hotbar, hearts and food. */
    private static final int ABOVE_HOTBAR = 58;
    /** Where its top was when it was last drawn. */
    private static int passingTop;

    private DialoguePayload page;
    private String text = "";
    /** Drawn over the HUD for a line said in passing: no input, no turning the view, no hints. */
    private boolean overlay;
    /** Ticks since the page arrived (fractions come from the frame's partial tick). */
    private int age;
    private boolean typedOut, waiting, closedByServer;
    private int selected, blips;
    private float shake;
    /** What was last drawn, for the mouse. */
    private int optionsX, optionsY, optionsW;
    /** Where each reply's row starts below {@link #optionsY}, and one past the last: a long reply wraps onto more lines. */
    private int[] optionTops = new int[0];
    /** The hand-over names last drawn: x, y, width, height, and whose. */
    private final List<int[]> chips = new ArrayList<>();
    private final List<java.util.UUID> chipIds = new ArrayList<>();
    private int hoveredChip = -1;

    private DialogueScreen(DialoguePayload page) {
        super(Component.translatable("dialogue.heroesevolved.title"));
        show(page);
    }

    /** A page (or the end) from the server. */
    public static void receive(DialoguePayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if ((payload.flags() & DialoguePayload.CLOSE) != 0) {
            if (party != null && party.talk() == payload.talk()) party = null;
            if (passing != null && passing.page.talk() == payload.talk()) passing = null;
            if (mc.screen instanceof DialogueScreen box && box.page.talk() == payload.talk()) {
                box.closedByServer = true;
                mc.setScreen(null);
            }
            return;
        }
        if (mc.screen instanceof DialogueScreen box && box.page.talk() == payload.talk()) { box.show(payload); return; }
        // Said in passing: over the HUD, and the player goes on moving.
        if ((payload.flags() & DialoguePayload.PASSING) != 0 && !(mc.screen instanceof DialogueScreen)) {
            if (passing != null && passing.page.talk() == payload.talk()) passing.show(payload);
            else {
                passing = new DialogueScreen(payload);
                passing.overlay = true;
                passing.minecraft = mc;
                passing.font = mc.font;
            }
            return;
        }
        if (passing != null && passing.page.talk() == payload.talk()) passing = null;
        if (mc.screen instanceof DialogueScreen box) box.closedByServer = true;
        mc.setScreen(new DialogueScreen(payload));
    }

    /** The box of a line said in passing types on with the game. */
    @net.neoforged.bus.api.SubscribeEvent
    public static void tickPassing(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        if (passing == null) return;
        if (Minecraft.getInstance().level == null) { passing = null; return; }
        passing.tick();
    }

    /** A name's colour, lifted until it reads on the dark plate: Sylar's dark red all but vanished there. */
    private static int onDark(int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        if (Math.max(r, Math.max(g, b)) >= 220) return rgb;
        return r + (255 - r) * 9 / 20 << 16 | g + (170 - Math.min(170, g)) * 9 / 20 << 8 | b + (160 - Math.min(160, b)) * 9 / 20;
    }

    /**
     * ...and is drawn over the HUD, above the hotbar. <b>Nothing else of ours may draw over the HUD at the usual priority</b>:
     * two listeners at the same one are called in the order their classes are found, which in a packed jar isn't the order of a
     * development game, and there the Dragon's film laid its black bars over this box (the user, December 28, 2026). A film's bars
     * are {@code HIGH}, under the box; what shuts everything out is {@code LOW} or {@code LOWEST}, over it ({@code tools/overlay-order.py}).
     */
    @net.neoforged.bus.api.SubscribeEvent
    public static void drawPassing(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) {
        DialogueScreen box = passing;
        Minecraft mc = Minecraft.getInstance();
        if (box == null || mc.level == null || mc.screen instanceof DialogueScreen) return;
        box.minecraft = mc;
        box.font = mc.font;
        box.width = event.getGuiGraphics().guiWidth();
        box.height = event.getGuiGraphics().guiHeight();
        box.render(event.getGuiGraphics(), -1, -1, event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    /** A vote's tally, from the server: the counts beside each reply, this player's pick and the time left. */
    public static void vote(com.jayptucker.heroesevolved.network.DialogueVotePayload payload) {
        tally = payload;
        tallyAt = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime();
    }

    /** The tally for the page showing, or null. */
    private com.jayptucker.heroesevolved.network.DialogueVotePayload tally() {
        return voting() && tally != null && tally.talk() == page.talk() && tally.page() == page.page() ? tally : null;
    }

    /** Whether the page showing is a vote: everyone picks, not only the leader. */
    private boolean voting() { return page != null && (page.flags() & DialoguePayload.VOTE) != 0; }

    /** Whether this player may pick a reply on the page showing. */
    private boolean picks() { return voting() || leading(); }

    /** Seconds left on the vote, counted down here between tallies. */
    private int secondsLeft() {
        var t = tally();
        if (t == null) return 0;
        long now = minecraft == null || minecraft.level == null ? tallyAt : minecraft.level.getGameTime();
        return (int) Math.ceil(Math.max(0, t.ticksLeft() - (now - tallyAt)) / 20.0);
    }

    /** Who is in a group conversation and who leads it, from the server: the box updates at once. */
    public static void group(DialogueGroupPayload payload) {
        party = payload;
        if (!payload.notice().getString().isEmpty()) {
            notice = payload.notice();
            noticeAt = net.minecraft.Util.getMillis();
            noticeTalk = payload.talk();
        }
    }

    /** The group this box's conversation is with, or null when it's one player's (or down to one). */
    private DialogueGroupPayload party() {
        return party != null && page != null && party.talk() == page.talk() && party.ids().size() > 1 ? party : null;
    }

    /** Whether this player may go on and answer: alone, always; together, only the leader. */
    private boolean leading() {
        DialogueGroupPayload g = party();
        return g == null || minecraft == null || minecraft.player == null || g.leader().equals(minecraft.player.getUUID());
    }

    /** Whether a conversation's box is up (the HUD and previews ask). */
    public static boolean open() { return Minecraft.getInstance().screen instanceof DialogueScreen; }

    /**
     * While the box is up, the other players in the scene aren't drawn: everyone listening stands on the same spot in front
     * of the speaker, and would otherwise stand in each other's way. A golden statue's figure is a player body too, and
     * stays: the mayor unveils it in this box. Not in a film that places its own shots (Sylar's death,
     * client/hole/LastCutFilm): everyone there is in them.
     */
    @net.neoforged.bus.api.SubscribeEvent
    public static void hidePlayers(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre event) {
        if (open() && event.getEntity() != Minecraft.getInstance().player && !com.jayptucker.heroesevolved.client.hole.LastCutFilm.playing() && !com.jayptucker.heroesevolved.client.hole.PlungeFilm.playing()
                && !com.jayptucker.heroesevolved.client.HeroStatueRenderer.figure(event.getEntity())) event.setCanceled(true);
    }

    /** Chat stays out of the way while the box is up. */
    @net.neoforged.bus.api.SubscribeEvent
    public static void hideChat(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CHAT) && open()) event.setCanceled(true);
    }

    private void show(DialoguePayload payload) {
        page = payload;
        text = payload.text().getString();
        age = 0;
        blips = 0;
        typedOut = text.isEmpty();
        waiting = false;
        selected = 0;
        if ((payload.flags() & DialoguePayload.SHAKE) != 0) shake = 1;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        age++;
        shake *= 0.82F;
        int shown = DialogueTiming.shown(text, age);
        if (!typedOut && shown >= text.length()) typedOut = true;
        // A blip every other letter, in the speaker's voice.
        if (page.voice() > 0 && minecraft != null) {
            int letters = 0;
            for (int i = 0; i < Math.min(shown, text.length()); i++) if (Character.isLetterOrDigit(text.charAt(i))) letters++;
            while (blips < letters / 2) {
                blips++;
                float pitch = page.voice() / 100F * (0.94F + (blips * 37 % 13) / 100F);
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), pitch,
                        (page.flags() & DialoguePayload.SHOUT) != 0 ? 0.2F : 0.12F));
            }
        }
    }

    /** How fast the view turns to the speaker, per second (about 30% a tick: half a second to get there). */
    private static final double FACE_RATE = 7;
    private long lastFace = -1;

    /**
     * Eyes on whoever is speaking: the view turns to their face (narration leaves it where it is). Eased every frame: a
     * local player's view reads its turn raw, so a turn set once a tick moved in visible steps (Trello #223).
     */
    private void face(float partial) {
        long now = System.nanoTime();
        double dt = lastFace < 0 ? 0 : Math.min(.1, (now - lastFace) / 1e9);
        lastFace = now;
        // Held by the throat, the grip already draws the eyes to him (DazeView.turn): two pulls would fight.
        if (com.jayptucker.heroesevolved.client.DazeView.held && com.jayptucker.heroesevolved.client.DazeView.lookAt != null) return;
        if (minecraft == null || minecraft.player == null || minecraft.level == null || (page.flags() & DialoguePayload.NARRATION) != 0) return;
        Entity speaker = page.speaker() < -1 ? standIn(page.speaker()) : minecraft.level.getEntity(page.speaker());
        if (speaker == null || speaker == minecraft.player) return;
        net.minecraft.world.phys.Vec3 look = speaker.getEyePosition(partial).subtract(minecraft.player.getEyePosition(partial));
        if (look.lengthSqr() < 0.01) return;
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
        // Turned smoothly, in about half a second: a speaker who calls them from behind (Peter over the stone) was once a
        // snap of the whole view, which read as a glitch.
        float k = (float) (1 - Math.exp(-FACE_RATE * dt));
        minecraft.player.setYRot(minecraft.player.getYRot() + net.minecraft.util.Mth.wrapDegrees(yaw - minecraft.player.getYRot()) * k);
        minecraft.player.setXRot(minecraft.player.getXRot() + (pitch - minecraft.player.getXRot()) * k);
        minecraft.player.setYHeadRot(minecraft.player.getYRot());
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    /** The main button: finish typing, else pick the highlighted reply, else go on (only the leader goes on). */
    private void act() {
        if (waiting) return;
        if (!typedOut) { finishTyping(); return; }
        if (!picks()) return;
        if (!page.options().isEmpty()) { choose(selected); return; }
        if ((page.flags() & DialoguePayload.HELD) != 0) return;
        send(Dialogue.CONTINUE);
    }

    private void finishTyping() {
        typedOut = true;
        age = DialogueTiming.ticks(text) + 1;
    }

    private void choose(int k) {
        if (waiting || !typedOut || !picks() || k < 0 || k >= page.options().size()) return;
        selected = k;
        send(k);
        // A vote can be changed until it is settled.
        if (voting()) waiting = false;
    }

    private void send(int choice) {
        waiting = true;
        PacketDistributor.sendToServer(new DialogueReplyPayload(page.talk(), page.page(), choice));
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        if (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER
                || minecraft != null && minecraft.options.keyInventory.matches(key, scan)) { act(); return true; }
        int n = page.options().size();
        if (n > 0 && typedOut && picks()) {
            if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_W) { selected = (selected + n - 1) % n; return true; }
            if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_S) { selected = (selected + 1) % n; return true; }
            if (key >= GLFW.GLFW_KEY_1 && key < GLFW.GLFW_KEY_1 + n) { choose(key - GLFW.GLFW_KEY_1); return true; }
        }
        return true;
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        int chip = chip(x, y);
        if (chip >= 0) { handOver(chipIds.get(chip)); return true; }
        int hovered = hovered(x, y);
        if (hovered >= 0) choose(hovered);
        else act();
        return true;
    }

    @Override public void mouseMoved(double x, double y) {
        hoveredChip = chip(x, y);
        int hovered = hovered(x, y);
        if (hovered >= 0) selected = hovered;
    }

    private int hovered(double x, double y) {
        if (!typedOut || !picks() || page.options().isEmpty() || x < optionsX || x >= optionsX + optionsW || y < optionsY) return -1;
        int dy = (int) (y - optionsY);
        for (int k = 0; k + 1 < optionTops.length && k < page.options().size(); k++)
            if (dy >= optionTops[k] && dy < optionTops[k + 1]) return k;
        return -1;
    }

    /** Which hand-over name is under the mouse, or -1. */
    private int chip(double x, double y) {
        for (int k = 0; k < chips.size(); k++) {
            int[] c = chips.get(k);
            if (x >= c[0] && x < c[0] + c[2] && y >= c[1] && y < c[1] + c[3]) return k;
        }
        return -1;
    }

    /** The leader hands the lead to {@code to}: the server says so to everyone, and every box changes. */
    private void handOver(java.util.UUID to) {
        if (leading() && party() != null) PacketDistributor.sendToServer(new DialogueLeadPayload(page.talk(), to));
    }

    /** Escape: leave the conversation (if you lead a group, it ends for everyone). */
    @Override public void onClose() {
        if (!closedByServer) PacketDistributor.sendToServer(new DialogueReplyPayload(page.talk(), page.page(), Dialogue.SKIP));
        closedByServer = true;
        super.onClose();
    }

    /** Replaced by another screen (death, a menu): the conversation is left. */
    @Override public void removed() {
        if (!closedByServer) PacketDistributor.sendToServer(new DialogueReplyPayload(page.talk(), page.page(), Dialogue.SKIP));
        closedByServer = true;
        super.removed();
    }

    // ------------------------------------------------------------------
    // Drawing
    // ------------------------------------------------------------------

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        // No blur and no dimming: the world goes on behind. Just a shadow along the bottom to seat the box.
        g.fillGradient(0, height - 150, width, height, 0x00000000, 0x55000000);
    }

    /** How far up the screen the player's hearts and armor stand: a box one line high would have its words under them. */
    private int hearts() {
        if (minecraft == null || minecraft.player == null) return 0;
        int rows = net.minecraft.util.Mth.ceil((minecraft.player.getMaxHealth() + minecraft.player.getAbsorptionAmount()) / 20);
        // (As vanilla stacks them: ten apart, and closer the more there are.)
        return Math.min(110, 39 + (rows - 1) * Math.max(3, 12 - rows) + 10 + (minecraft.player.getArmorValue() > 0 ? 10 : 0));
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (!overlay) {
            face(partial);
            renderBackground(g, mouseX, mouseY, partial);
        }
        boolean narration = (page.flags() & DialoguePayload.NARRATION) != 0;
        boolean shout = (page.flags() & DialoguePayload.SHOUT) != 0;
        Entity speaker = narration || minecraft == null || minecraft.level == null ? null
                : page.speaker() < -1 ? standIn(page.speaker()) : minecraft.level.getEntity(page.speaker());
        // Said in one of the moment's films, the speaker is on the screen already: only their name and the line, along the
        // bottom bar. The full box covered the whole of the butterfly effect, and Peter's hold on Claire at the End
        // (December 2026).
        boolean film = overlay && (com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.playing()
                || com.jayptucker.heroesevolved.client.hole.LastCutFilm.playing() || com.jayptucker.heroesevolved.client.hole.PlungeFilm.greeting());
        // The same mid-fight in the End, where he and every copy of him are on the screen, and so is what they do next.
        // And from the Signalman, who says each thing as he does it: the box stood in front of the second arm going on.
        boolean small = film || overlay && (speaker instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity him && him.inheritance()
                && com.jayptucker.heroesevolved.endgame.EndClientState.view().stage() == com.jayptucker.heroesevolved.endgame.EndBattle.SYLAR
                || page.name().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents said && said.getKey().equals("entity.heroesevolved.signalman"));
        boolean portrait = !narration && !small;
        int boxW = Math.min(width - 16, small ? 330 : 460);
        int panel = portrait ? PORTRAIT + 12 : 0;
        int textW = boxW - PAD * 2 - panel;
        Style style = Style.EMPTY.withBold(shout).withItalic(narration);
        List<String> lines = new ArrayList<>();
        for (FormattedText line : font.getSplitter().splitLines(text, textW, style)) lines.add(line.getString());
        List<Component> options = page.options();
        DialogueGroupPayload group = party();
        boolean leads = leading(), picks = picks();
        var votes = tally();
        // Each reply wraps to the text's width (less its number, and the count on a vote), and its row grows with it.
        int optionW = textW - 24 - (votes != null ? font.width("00") + 10 : 4);
        List<List<FormattedCharSequence>> wrapped = new ArrayList<>();
        optionTops = new int[options.size() + 1];
        for (int k = 0; k < options.size(); k++) {
            boolean mine = votes != null && votes.mine() == k;
            List<FormattedCharSequence> rows = font.split(mine ? Component.literal("\u2714 ").append(options.get(k)) : options.get(k), optionW);
            wrapped.add(rows);
            optionTops[k + 1] = optionTops[k] + ROW + Math.max(0, rows.size() - 1) * LINE;
        }
        int optionsH = typedOut && !options.isEmpty() ? 6 + optionTops[options.size()] : 0;
        int foot = group != null || votes != null ? FOOT : 0;
        int boxH = small ? PAD * 2 + lines.size() * LINE - 4 : Math.max(portrait ? PORTRAIT + 18 + 16 : 44, PAD + lines.size() * LINE + optionsH + 16 + foot);
        float jolt = shake * 5;
        int boxX = (width - boxW) / 2 + Math.round((float) Math.sin(age * 2.7) * jolt);
        int boxY = height - (film ? 5 : 8) - boxH - (film || !overlay ? 0 : small ? Math.max(ABOVE_HOTBAR, hearts()) : ABOVE_HOTBAR) + Math.round((float) Math.cos(age * 3.3) * jolt * .6F);
        if (overlay) passingTop = boxY;

        // The frame: a dark rim, a bevel, the parchment with a lighter top edge.
        // Each drawn as a ring round the next, so the see-through layers never stack into a solid block.
        ring(g, boxX - 3, boxY - 3, boxX + boxW + 3, boxY + boxH + 3, 2, FRAME);
        ring(g, boxX - 1, boxY - 1, boxX + boxW + 1, boxY + boxH + 1, 1, BEVEL);
        g.fill(boxX, boxY + 1, boxX + boxW, boxY + boxH - 3, PAPER);
        g.fill(boxX, boxY + boxH - 3, boxX + boxW, boxY + boxH, PAPER_SHADE);
        g.fill(boxX, boxY, boxX + boxW, boxY + 1, 0xE6FBF5E8);

        if (small && !narration) {
            int plate = font.width(page.name()) + 12;
            ring(g, boxX + 5, boxY - 15, boxX + 7 + plate, boxY - 1, 1, BEVEL);
            g.fill(boxX + 6, boxY - 14, boxX + 6 + plate, boxY - 2, PLATE);
            var ink = page.name().getStyle().getColor();
            g.drawString(font, page.name().getString(), boxX + 12, boxY - 12, 0xFF000000 | (ink == null ? 0xF1E8D4 : onDark(ink.getValue())), true);
        }

        // The line, typed out: whole words wrap from the start, so nothing jumps as it types.
        int shown = typedOut ? Integer.MAX_VALUE : DialogueTiming.shown(text, age + partial);
        int color = narration ? NARRATION : shout ? SHOUT : INK;
        int tx = boxX + PAD, ty = boxY + PAD;
        for (String line : lines) {
            if (shown <= 0) break;
            String part = line.length() <= shown ? line : line.substring(0, shown);
            g.drawString(font, Component.literal(part).withStyle(style), tx, ty, color, false);
            shown -= line.length();
            // The wrap swallowed the space between lines.
            if (shown > 0) shown -= 1;
            ty += LINE;
        }

        // The replies, once the question is typed.
        optionsX = tx;
        optionsW = textW;
        optionsY = boxY + PAD + lines.size() * LINE + 6;
        if (typedOut && !options.isEmpty()) {
            for (int k = 0; k < options.size(); k++) {
                int ry = optionsY + optionTops[k], rh = optionTops[k + 1] - optionTops[k];
                // Only the leader picks: everyone else sees the replies greyed out, with nothing to choose. On a vote everyone does.
                boolean on = picks && k == selected;
                if (on) g.fill(tx - 4, ry - 2, tx + textW, ry + rh - 3, HOVER);
                g.drawString(font, (k + 1) + ".", tx + 10, ry, on ? ACCENT : NARRATION, false);
                if (on) arrowRight(g, tx, ry + 1);
                boolean mine = votes != null && votes.mine() == k;
                List<FormattedCharSequence> rows = wrapped.get(k);
                for (int r = 0; r < rows.size(); r++)
                    g.drawString(font, rows.get(r), tx + 24, ry + r * LINE, mine ? ACCENT : picks ? INK : MUTED, false);
                if (votes != null && k < votes.counts().size()) {
                    String count = I18n("dialogue.heroesevolved.votes", votes.counts().get(k));
                    g.drawString(font, count, tx + textW - font.width(count) - 4, ry, NARRATION, false);
                }
            }
        } else if (typedOut && !waiting && leads && !overlay && (page.flags() & DialoguePayload.HELD) == 0) {
            // Go on: a small arrow bobbing in the corner.
            int bob = Math.round((float) Math.sin((age + partial) * 0.35) * 1.5F);
            arrowDown(g, boxX + boxW - panel - PAD - 8, boxY + boxH - 12 - foot + bob);
        }

        // Together: who leads, along the bottom of the text.
        chips.clear();
        chipIds.clear();
        if (votes != null && typedOut) {
            // A vote: the time left and who has voted, where the lead row would be.
            int fy = boxY + boxH - FOOT - 1;
            g.fill(tx - 2, fy - 3, tx + textW, fy - 2, PAPER_SHADE);
            g.drawString(font, I18n("dialogue.heroesevolved.vote_clock", secondsLeft(), votes.voted(), votes.voters()), tx, fy + 3, NARRATION, false);
        } else if (group != null) footer(g, group, leads, tx, boxY + boxH - FOOT - 1, textW, mouseX, mouseY);

        if (portrait) portrait(g, speaker, boxX + boxW - PAD - PORTRAIT, boxY + 9, partial);

        // How to use it, just above the box (nothing to use on a line said in passing).
        if (overlay) return;
        boolean choosing = !options.isEmpty() && typedOut;
        String help = voting() && choosing ? I18n("dialogue.heroesevolved.help_vote") : group == null ? I18n(choosing ? "dialogue.heroesevolved.help_choose" : "dialogue.heroesevolved.help")
                : leads ? I18n(choosing ? "dialogue.heroesevolved.help_lead_choose" : "dialogue.heroesevolved.help_lead")
                : I18n("dialogue.heroesevolved.help_follow");
        g.drawString(font, help, boxX + boxW - font.width(help), boxY - 14, 0xFFE9E0CF, true);

        // Who just left or took the lead, for a few seconds over the box: chat is hidden behind it.
        long since = net.minecraft.Util.getMillis() - noticeAt;
        if (noticeAt >= 0 && noticeTalk == page.talk() && since < NOTICE_MS && !notice.getString().isEmpty()) {
            int alpha = since < NOTICE_MS - FADE_MS ? 255 : (int) (255 * (NOTICE_MS - since) / FADE_MS);
            if (alpha > 8) g.drawString(font, Component.literal(notice.getString()).withStyle(Style.EMPTY.withItalic(true)), boxX, boxY - 26, (alpha << 24) | 0xE9E0CF, true);
        }
    }

    /**
     * The group row: "You're leading", then everyone else's name to hand the lead to with a click; or, for everyone
     * else, who is leading and that only they can go on.
     */
    private void footer(GuiGraphics g, DialogueGroupPayload group, boolean leads, int x, int y, int w, int mouseX, int mouseY) {
        g.fill(x - 2, y - 3, x + w, y - 2, PAPER_SHADE);
        g.fill(x - 2, y - 2, x + w, y - 1, 0xFFFBF5E8);
        int ty = y + 3;
        if (!leads) {
            crown(g, x, ty, NARRATION);
            g.drawString(font, Component.translatable("dialogue.heroesevolved.leads", group.leaderName()), x + 14, ty, NARRATION, false);
            return;
        }
        crown(g, x, ty, ACCENT);
        Component you = Component.translatable("dialogue.heroesevolved.you_lead").withStyle(Style.EMPTY.withBold(true));
        g.drawString(font, you, x + 14, ty, ACCENT, false);
        int cx = x + 14 + font.width(you) + 8;
        String hand = I18n("dialogue.heroesevolved.hand_over");
        g.drawString(font, hand, cx, ty, NARRATION, false);
        cx += font.width(hand) + 5;
        java.util.UUID me = minecraft != null && minecraft.player != null ? minecraft.player.getUUID() : null;
        for (int k = 0; k < group.ids().size() && k < group.names().size(); k++) {
            if (group.ids().get(k).equals(me)) continue;
            String name = group.names().get(k);
            int cw = font.width(name) + 8;
            if (cx + cw > x + w) break;
            boolean over = mouseX >= cx && mouseX < cx + cw && mouseY >= ty - 2 && mouseY < ty + 10;
            g.fill(cx, ty - 2, cx + cw, ty + 10, over ? ACCENT : BEVEL);
            g.fill(cx + 1, ty - 1, cx + cw - 1, ty + 9, over ? HOVER : WELL);
            g.drawString(font, name, cx + 4, ty, INK, false);
            chips.add(new int[] {cx, ty - 2, cw, 12});
            chipIds.add(group.ids().get(k));
            cx += cw + 4;
        }
    }

    /** A little crown: who leads. */
    private static void crown(GuiGraphics g, int x, int y, int color) {
        g.fill(x, y + 2, x + 1, y + 7, color);
        g.fill(x + 4, y, x + 5, y + 7, color);
        g.fill(x + 8, y + 2, x + 9, y + 7, color);
        g.fill(x, y + 5, x + 9, y + 8, color);
    }

    private static String I18n(String key) { return Component.translatable(key).getString(); }
    private static String I18n(String key, Object... args) { return Component.translatable(key, args).getString(); }

    private static Entity standIn(int id) {
        var source = STAND_INS.get(id);
        return source == null ? null : source.get();
    }

    /** A frame t pixels thick round x0..x1, y0..y1, its inside left empty. */
    private static void ring(GuiGraphics g, int x0, int y0, int x1, int y1, int t, int colour) {
        g.fill(x0, y0, x1, y0 + t, colour);
        g.fill(x0, y1 - t, x1, y1, colour);
        g.fill(x0, y0 + t, x0 + t, y1 - t, colour);
        g.fill(x1 - t, y0 + t, x1, y1 - t, colour);
    }

    /** The speaker's portrait, framed, with their nameplate under it. */
    private void portrait(GuiGraphics g, Entity speaker, int x, int y, float partial) {
        ring(g, x - 2, y - 2, x + PORTRAIT + 2, y + PORTRAIT + 2, 2, BEVEL);
        g.fillGradient(x, y, x + PORTRAIT, y + PORTRAIT, WELL_TOP, WELL & 0x00FFFFFF | 0xC8000000);
        if (speaker instanceof LivingEntity living) {
            var renderer = minecraft == null ? null : minecraft.getEntityRenderDispatcher().getRenderer(living);
            boolean upright = !(speaker instanceof StoryActorEntity actor) || UPRIGHT.contains(actor.pose()) && !actor.isPassenger();
            if (renderer instanceof FacePortrait<?> face) face(g, face, living, x, y, partial);
            else if (upright && living.getPose() == net.minecraft.world.entity.Pose.STANDING) {
                // A bust: framed on the shoulders and head, turned a little toward the box.
                Careful.layers(() -> InventoryScreen.renderEntityInInventoryFollowsMouse(g, x, y, x + PORTRAIT, y + PORTRAIT, 54, 0.52F,
                        x + PORTRAIT * 0.5F - 26, y + PORTRAIT * 0.32F, living));
            } else head(g, living, x, y, PORTRAIT, partial);
        } else if (speaker == null) voice(g, x, y, partial);
        // The nameplate.
        int py = y + PORTRAIT + 5;
        ring(g, x - 2, py - 1, x + PORTRAIT + 2, py + 14, 1, BEVEL);
        g.fill(x - 1, py, x + PORTRAIT + 1, py + 13, PLATE);
        Component name = page.name();
        int nameColor = name.getStyle().getColor() != null ? 0xFF000000 | name.getStyle().getColor().getValue() : 0xFFF1E8D4;
        // A name wider than the plate is drawn smaller, to fit it.
        int wide = font.width(name.getString());
        float fit = Math.min(1, (PORTRAIT - 4F) / wide);
        g.pose().pushPose();
        g.pose().translate(x + PORTRAIT / 2F, py + 3 + 4 * (1 - fit), 0);
        g.pose().scale(fit, fit, 1);
        g.drawString(font, name.getString(), -wide / 2, 0, nameColor, true);
        g.pose().popPose();
    }

    /** A voice with nobody to see (over a radio, through a door, from streets away): bars that move while it speaks and lie flat once it has. */
    private void voice(GuiGraphics g, int x, int y, float partial) {
        int bars = 9, left = x + (PORTRAIT - bars * 6 + 2) / 2, middle = y + PORTRAIT / 2;
        double t = age + partial;
        for (int i = 0; i < bars; i++) {
            double tall = 1 - Math.abs(i - (bars - 1) / 2.0) / bars, now = .25 + .75 * Math.abs(Math.sin(t * .55 + i * 1.7) * Math.sin(t * .23 + i * 2.9));
            int half = 1 + (typedOut ? 0 : (int) Math.round(22 * tall * now));
            g.fill(left + i * 6, middle - half, left + i * 6 + 4, middle + half, ACCENT);
        }
    }

    /** How far the head turns toward the line, and how far it is seen from above, in degrees. */
    private static final float HEAD_TURN = 18, HEAD_TILT = 12;
    /**
     * The portrait's two lights, in the screen's own space (x right, y down, z toward you): a key from the front, upper
     * left, on the face; a fill from the upper right on the crown and the far side. The inventory's lights come from
     * above and behind, which left a face turned to you in ambient light only, dull grey.
     */
    private static final org.joml.Vector3f KEY = new org.joml.Vector3f(-0.25F, -0.45F, 1F).normalize(),
            FILL = new org.joml.Vector3f(0.5F, -1F, 0.6F).normalize();

    /**
     * Their head in 3D, from their own model and skin with its outer layer, lit from the front, turned toward the line
     * and swaying a little: for when they're kneeling, lying, sitting or held, where a bust would frame the wrong part of
     * them. The first version blew their 8-pixel face up flat, and it read as a smear (Ted, December 2026). Light a
     * speaker gives off (Ted's glow layer) is left out: at this size it covered his eyes and blotched his face. A
     * speaker whose model has no head gets the flat face still.
     */
    private void head(GuiGraphics g, LivingEntity speaker, int x, int y, int size, float partial) {
        if (minecraft == null) return;
        var renderer = minecraft.getEntityRenderDispatcher().getRenderer(speaker);
        ResourceLocation skin = renderer.getTextureLocation(speaker);
        if (!(renderer instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?> living)
                || !(living.getModel() instanceof net.minecraft.client.model.HeadedModel headed)) {
            g.blit(skin, x + 8, y + 8, size - 16, size - 16, 8, 8, 8, 8, 64, 64);
            g.blit(skin, x + 8, y + 8, size - 16, size - 16, 40, 8, 8, 8, 64, 64);
            return;
        }
        net.minecraft.client.model.geom.ModelPart head = headed.getHead();
        net.minecraft.client.model.geom.ModelPart hat = living.getModel() instanceof net.minecraft.client.model.HumanoidModel<?> humanoid ? humanoid.hat : null;
        var headPose = head.storePose();
        var hatPose = hat == null ? null : hat.storePose();
        float hx = head.xScale, hy = head.yScale, hz = head.zScale;
        head.loadPose(net.minecraft.client.model.geom.PartPose.ZERO);
        head.xScale = head.yScale = head.zScale = 1;
        if (hat != null) hat.loadPose(net.minecraft.client.model.geom.PartPose.ZERO);

        float t = age + partial;
        // The head is half a block across; it fills a little over half the well, centred, a touch low for the neck.
        float scale = size * 1.12F;
        var pose = g.pose();
        g.enableScissor(x, y, x + size, y + size);
        pose.pushPose();
        pose.translate(x + size / 2F, y + size * 0.55F, 150);
        // Model space has y down, as the screen does; z is flipped so the face looks out of it, as an inventory figure's.
        pose.scale(scale, scale, -scale);
        // Positive pitch here tips the crown toward the viewer (seen from a little above, the cap's top showing).
        pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(HEAD_TILT + (float) Math.sin(t * 0.045) * 1.5F));
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(HEAD_TURN + (float) Math.sin(t * 0.03) * 3));
        pose.translate(0, 0.25, 0);
        com.mojang.blaze3d.systems.RenderSystem.setShaderLights(KEY, FILL);
        int light = net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        var buffer = g.bufferSource().getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucent(skin));
        head.render(pose, buffer, light, overlay);
        if (hat != null && hat.visible) hat.render(pose, buffer, light, overlay);
        g.flush();
        com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
        pose.popPose();
        g.disableScissor();

        head.loadPose(headPose);
        head.xScale = hx; head.yScale = hy; head.zScale = hz;
        if (hat != null) hat.loadPose(hatPose);
    }

    /** The face of a speaker who isn't built like a person, as its own renderer frames it ({@link FacePortrait}). */
    @SuppressWarnings("unchecked")
    private <T extends LivingEntity> void face(GuiGraphics g, FacePortrait<T> face, LivingEntity speaker, int x, int y, float partial) {
        float t = age + partial;
        var pose = g.pose();
        g.enableScissor(x, y, x + PORTRAIT, y + PORTRAIT);
        pose.pushPose();
        pose.translate(x + PORTRAIT / 2F, y + PORTRAIT / 2F, 150);
        // As the head above: z flipped so the face looks out of the screen, turned toward the line and swaying a little.
        pose.scale(PORTRAIT, PORTRAIT, -PORTRAIT);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(HEAD_TURN + (float) Math.sin(t * 0.03) * 3));
        com.mojang.blaze3d.systems.RenderSystem.setShaderLights(KEY, FILL);
        face.renderFace((T) speaker, t, pose, g.bufferSource());
        g.flush();
        com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
        pose.popPose();
        g.disableScissor();
    }

    private static void arrowDown(GuiGraphics g, int x, int y) {
        for (int r = 0; r < 4; r++) g.fill(x + r, y + r, x + 7 - r, y + r + 1, ACCENT);
    }

    private static void arrowRight(GuiGraphics g, int x, int y) {
        for (int r = 0; r < 4; r++) g.fill(x + r, y + r, x + r + 1, y + 7 - r, ACCENT);
    }

    /** For previews: the page showing (a screen's, else one said in passing), whether it's typed out, and a press of the main button. */
    public static String showing() {
        return Minecraft.getInstance().screen instanceof DialogueScreen box ? box.text : passing != null ? passing.text : null;
    }
    /** Whether a line said in passing is up over the HUD: the goals on the right make way for it. */
    public static boolean passingUp() { return passing != null; }
    /** Where the box of a line said in passing begins, down the screen; far below it with none up. What else is on the right of the screen keeps clear of it. */
    public static int passingTop() { return passing == null ? Integer.MAX_VALUE : passingTop; }
    public static boolean typed() { return Minecraft.getInstance().screen instanceof DialogueScreen box && box.typedOut; }
    public static void press() { if (Minecraft.getInstance().screen instanceof DialogueScreen box) box.act(); }
    public static void pick(int k) { if (Minecraft.getInstance().screen instanceof DialogueScreen box && box.typedOut) box.selected = k; }
    /** For previews: whether this player leads the conversation showing, and a click on the first name to hand it to. */
    public static boolean leads() { return Minecraft.getInstance().screen instanceof DialogueScreen box && box.leading(); }
    public static boolean handOverFirst() {
        if (!(Minecraft.getInstance().screen instanceof DialogueScreen box) || box.chipIds.isEmpty()) return false;
        box.handOver(box.chipIds.getFirst());
        return true;
    }
}
