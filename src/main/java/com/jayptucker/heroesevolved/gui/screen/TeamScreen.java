package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.client.ClientTeam;
import com.jayptucker.heroesevolved.gui.MenuTheme;
import com.jayptucker.heroesevolved.network.TeamActionPayload;
import com.jayptucker.heroesevolved.network.TeamStatePayload;
import com.jayptucker.heroesevolved.team.HeroTeams;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * The Team page: your team and its members on the left (the leader can remove, pass the lead, rename and recolour),
 * invitations to you and everyone online you could ask on the right, and what being allies does along the foot.
 * Every press is a {@link TeamActionPayload}; the server answers with a fresh {@link TeamStatePayload}.
 */
public final class TeamScreen extends HeroScreen {
    private static final int ROW = 18;
    private static final int ONLINE = 0xFF7ACB6A, OFFLINE = 0xFF5A4E46;

    private EditBox naming;
    private int playerScroll, memberScroll;

    public TeamScreen(Screen parent) { super(Component.translatable("team.heroesevolved.page"), parent); }

    @Override protected Tab tab() { return Tab.TEAM; }

    @Override protected void init() {
        super.init();
        // Fresh invitation clocks and members' online state each time the page opens.
        PacketDistributor.sendToServer(TeamActionPayload.of(TeamActionPayload.Op.REFRESH));
        naming = new EditBox(font, contentLeft() + 8, contentTop() + 22, 150, 14, Component.translatable("team.heroesevolved.rename"));
        naming.setMaxLength(HeroTeams.NAME_LENGTH);
        naming.setVisible(false);
        addRenderableWidget(naming);
    }

    // ------------------------------------------------------------------
    // Layout
    // ------------------------------------------------------------------

    private int split() { return contentLeft() + contentWidth() * 11 / 20; }
    /**
     * The foot is as tall as the rules need at this width, so none is cut short; on a screen too small for that, each
     * rule keeps one line (the Guide's Teams topic has them in full).
     */
    private int footTop() { return contentBottom() - 16 - 10 * (wrapRules() ? ruleLines(contentWidth() - 4) : 3); }

    private boolean wrapRules() { return contentBottom() - contentTop() - 16 - 10 * ruleLines(contentWidth() - 4) >= 150; }

    private int ruleLines(int width) {
        int lines = 0;
        for (int i = 1; i <= 3; i++) lines += font.split(rule(i), width).size();
        return lines;
    }

    private static Component rule(int i) {
        return Component.literal("• ").append(Component.translatable("team.heroesevolved.rule." + i));
    }

    @Override protected void renderPage(GuiGraphics g, int mx, int my, float partial) {
        int left = contentLeft(), top = contentTop(), mid = split(), right = contentRight(), foot = footTop();
        panel(g, left, top, mid - left - 4, foot - top - 4);
        panel(g, mid + 4, top, right - mid - 4, foot - top - 4);
        renderTeam(g, left, top, mid - left - 4, foot - top - 4, mx, my);
        renderOthers(g, mid + 4, top, right - mid - 4, foot - top - 4, mx, my);
        renderRules(g, left, foot, right - left);
    }

    // ------------------------------------------------------------------
    // Your team
    // ------------------------------------------------------------------

    private void renderTeam(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        TeamStatePayload state = ClientTeam.get();
        g.drawString(font, Component.translatable("team.heroesevolved.your_team").withStyle(ChatFormatting.BOLD), x + 8, y + 6, theme.accent(), false);
        if (!state.onTeam()) {
            naming.setVisible(false);
            paragraph(g, Component.translatable(ClientTeam.known() ? "team.heroesevolved.page_none" : "team.heroesevolved.page_waiting"),
                    x + 8, y + 22, w - 16, 8, theme.muted());
            return;
        }
        boolean leading = ClientTeam.leading();
        int color = colour(state.color());
        String count = state.members().size() + "/" + HeroTeams.MAX_MEMBERS;
        if (naming.isVisible()) {
            naming.setX(x + 8);
            naming.setY(y + 20);
            naming.setWidth(Math.max(60, w - 120));
            button(g, x + w - 108, y + 20, 48, 14, Component.translatable("team.heroesevolved.save"), true, true, mx, my, this::saveName);
            button(g, x + w - 56, y + 20, 48, 14, Component.translatable("team.heroesevolved.cancel"), true, false, mx, my, () -> naming.setVisible(false));
        } else {
            g.fill(x + 8, y + 22, x + 16, y + 30, color);
            fitted(g, state.name(), x + 20, y + 22, w - 28 - font.width(count) - (leading ? 104 : 0), color, true);
            if (leading) {
                button(g, x + w - 100 - font.width(count), y + 20, 46, 14, Component.translatable("team.heroesevolved.rename"), true, false, mx, my, () -> {
                    naming.setValue(state.name());
                    naming.setVisible(true);
                    setFocused(naming);
                });
                button(g, x + w - 50 - font.width(count), y + 20, 40, 14, Component.translatable("team.heroesevolved.colour"), true, false, mx, my,
                        () -> PacketDistributor.sendToServer(TeamActionPayload.of(TeamActionPayload.Op.COLOR,
                                Integer.toString((state.color() + 1) % HeroTeams.COLORS.size()))));
            }
            g.drawString(font, count, x + w - 6 - font.width(count), y + 23, theme.muted(), false);
        }

        UUID me = minecraft.player == null ? null : minecraft.player.getUUID();
        int row = y + 40, bottom = y + h - 26, visible = Math.max(1, (bottom - row) / ROW);
        List<TeamStatePayload.Member> members = state.members();
        memberScroll = Mth.clamp(memberScroll, 0, Math.max(0, members.size() - visible));
        for (TeamStatePayload.Member member : members.subList(memberScroll, members.size())) {
            if (row + ROW > bottom) break;
            boolean self = member.id().equals(me), over = mx >= x + 4 && mx < x + w - 4 && my >= row && my < row + ROW - 2;
            if (over) g.fill(x + 4, row, x + w - 4, row + ROW - 2, 0x22FFFFFF);
            g.fill(x + 9, row + 5, x + 14, row + 10, member.online() ? ONLINE : OFFLINE);
            String name = member.name() + (self ? " " + Component.translatable("team.heroesevolved.you").getString() : "");
            int buttons = leading && !self ? 92 : 0;
            int nameRoom = Math.max(40, (w - 30 - buttons) / 2);
            fitted(g, name, x + 19, row + 4, nameRoom, member.online() ? theme.text() : theme.dim(), false);
            int px = x + 19 + Math.min(nameRoom, font.width(name)) + 4;
            if (member.leader()) px += pill(g, px, row + 3, "★ " + Component.translatable("team.heroesevolved.leader").getString(), theme.accent()) + 4;
            String power = member.power().isEmpty() ? (member.online() ? Component.translatable("team.heroesevolved.no_power").getString()
                    : Component.translatable("team.heroesevolved.offline_short").getString())
                    : Component.translatable("ability.heroesevolved." + member.power()).getString();
            fitted(g, power, px, row + 4, Math.max(10, x + w - 8 - buttons - px), theme.muted(), false);
            if (buttons > 0) {
                button(g, x + w - 92, row, 40, 14, Component.translatable("team.heroesevolved.make_leader"), true, false, mx, my,
                        () -> PacketDistributor.sendToServer(TeamActionPayload.of(TeamActionPayload.Op.LEAD, member.id())));
                button(g, x + w - 48, row, 42, 14, Component.translatable("team.heroesevolved.remove"), true, false, mx, my,
                        () -> PacketDistributor.sendToServer(TeamActionPayload.of(TeamActionPayload.Op.REMOVE, member.id())));
            }
            row += ROW;
        }
        button(g, x + 8, y + h - 22, 80, 16, Component.translatable("team.heroesevolved.leave"), true, false, mx, my,
                () -> PacketDistributor.sendToServer(TeamActionPayload.of(TeamActionPayload.Op.LEAVE)));
        if (members.size() > visible)
            g.drawString(font, (memberScroll + 1) + "–" + Math.min(members.size(), memberScroll + visible) + " / " + members.size(),
                    x + 96, y + h - 18, theme.dim(), false);
        renderPvp(g, state, leading, x, y + h - 22, w, members.size() <= visible, mx, my);
    }

    /** Team PvP, beside Leave team: a switch for the leader, a plain label for everyone else. */
    private void renderPvp(GuiGraphics g, TeamStatePayload state, boolean leading, int x, int y, int w, boolean room, int mx, int my) {
        Component label = Component.translatable(state.friendlyFire() ? "team.heroesevolved.pvp_button_on" : "team.heroesevolved.pvp_button_off");
        int bw = Math.max(70, font.width(label) + 12), bx = x + w - 8 - bw;
        if (leading) button(g, bx, y, bw, 16, label, true, state.friendlyFire(), mx, my,
                () -> PacketDistributor.sendToServer(TeamActionPayload.of(TeamActionPayload.Op.PVP, state.friendlyFire() ? "off" : "on")));
        else g.drawString(font, label, bx + (bw - font.width(label)) / 2, y + 4, state.friendlyFire() ? 0xFFE06A5A : theme.muted(), false);
        if (room && state.friendlyFire() && !state.serverPvp())
            fitted(g, Component.translatable("team.heroesevolved.pvp_server_short").getString(), x + 96, y + 4, Math.max(10, bx - x - 100), theme.dim(), false);
    }

    private void saveName() {
        String name = naming.getValue();
        naming.setVisible(false);
        if (!name.isBlank()) PacketDistributor.sendToServer(TeamActionPayload.of(TeamActionPayload.Op.RENAME, name));
    }

    // ------------------------------------------------------------------
    // Invitations and everyone else
    // ------------------------------------------------------------------

    private void renderOthers(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        TeamStatePayload state = ClientTeam.get();
        int row = y + 6;
        List<TeamStatePayload.Invite> incoming = state.incoming().stream().filter(i -> ClientTeam.secondsLeft(i) > 0).toList();
        if (!incoming.isEmpty()) {
            g.drawString(font, Component.translatable("team.heroesevolved.invitations").withStyle(ChatFormatting.BOLD), x + 8, row, theme.accent(), false);
            row += 14;
            for (TeamStatePayload.Invite invite : incoming) {
                if (row + 26 > y + h / 2) break;
                Component team = invite.team().isEmpty() ? Component.translatable("team.heroesevolved.new_team")
                        : Component.literal(invite.team());
                fitted(g, Component.translatable("team.heroesevolved.invite_line", invite.name(), team).getString(), x + 8, row, w - 16, theme.text(), false);
                g.drawString(font, ClientTeam.secondsLeft(invite) + "s", x + 8, row + 12, theme.dim(), false);
                button(g, x + w - 112, row + 10, 52, 14, Component.translatable("team.heroesevolved.accept"), true, true, mx, my,
                        () -> PacketDistributor.sendToServer(TeamActionPayload.of(TeamActionPayload.Op.ACCEPT, invite.player())));
                button(g, x + w - 56, row + 10, 50, 14, Component.translatable("team.heroesevolved.decline"), true, false, mx, my,
                        () -> PacketDistributor.sendToServer(TeamActionPayload.of(TeamActionPayload.Op.DECLINE, invite.player())));
                row += 28;
            }
            row += 4;
        }
        g.drawString(font, Component.translatable("team.heroesevolved.players").withStyle(ChatFormatting.BOLD), x + 8, row, theme.accent(), false);
        row += 14;
        List<PlayerInfo> others = candidates();
        boolean full = state.members().size() >= HeroTeams.MAX_MEMBERS;
        if (others.isEmpty()) {
            paragraph(g, Component.translatable("team.heroesevolved.nobody"), x + 8, row, w - 16, 4, theme.dim());
            return;
        }
        int bottom = y + h - 4, visible = Math.max(1, (bottom - row) / ROW);
        playerScroll = Mth.clamp(playerScroll, 0, Math.max(0, others.size() - visible));
        for (int i = playerScroll; i < others.size() && row + ROW <= bottom; i++) {
            PlayerInfo info = others.get(i);
            UUID id = info.getProfile().getId();
            String name = info.getProfile().getName();
            Player near = minecraft.level == null ? null : minecraft.level.getPlayerByUUID(id);
            String where = near == null || minecraft.player == null ? "" : Math.round(near.distanceTo(minecraft.player)) + "m";
            fitted(g, name, x + 8, row + 4, w - 84 - font.width(where), theme.text(), false);
            if (!where.isEmpty()) g.drawString(font, where, x + w - 70 - font.width(where), row + 4, theme.dim(), false);
            if (ClientTeam.invited(id)) pill(g, x + w - 58, row + 3, Component.translatable("team.heroesevolved.asked").getString(), theme.muted());
            else button(g, x + w - 58, row, 52, 14, Component.translatable("team.heroesevolved.invite"), !full, false, mx, my,
                    () -> PacketDistributor.sendToServer(TeamActionPayload.of(TeamActionPayload.Op.INVITE, id)));
            row += ROW;
        }
        if (others.size() > visible)
            g.drawString(font, (playerScroll + 1) + "–" + Math.min(others.size(), playerScroll + visible) + " / " + others.size(),
                    x + 8, y + h - 12, theme.dim(), false);
    }

    /** Everyone online who is not you and not on your team: nearest first, then by name. */
    private List<PlayerInfo> candidates() {
        List<PlayerInfo> out = new ArrayList<>();
        if (minecraft.getConnection() == null) return out;
        for (PlayerInfo info : minecraft.getConnection().getOnlinePlayers())
            if (!ClientTeam.ally(info.getProfile().getId())) out.add(info);
        out.sort(Comparator.comparingDouble((PlayerInfo info) -> {
            Player near = minecraft.level == null ? null : minecraft.level.getPlayerByUUID(info.getProfile().getId());
            return near == null || minecraft.player == null ? Double.MAX_VALUE : near.distanceToSqr(minecraft.player);
        }).thenComparing(info -> info.getProfile().getName(), String.CASE_INSENSITIVE_ORDER));
        return out;
    }

    // ------------------------------------------------------------------
    // What allies get
    // ------------------------------------------------------------------

    private void renderRules(GuiGraphics g, int x, int y, int w) {
        g.drawString(font, Component.translatable("team.heroesevolved.rules").withStyle(ChatFormatting.BOLD), x + 2, y + 2, theme.accent(), false);
        int line = y + 14;
        for (int i = 1; i <= 3; i++) {
            line = paragraph(g, rule(i), x + 2, line, w - 4, wrapRules() ? 4 : 1, theme.muted());
        }
    }

    private static int colour(int index) {
        if (index < 0) return MenuTheme.CLASSIC.accent();
        Integer rgb = HeroTeams.COLORS.get(Math.floorMod(index, HeroTeams.COLORS.size())).getColor();
        return rgb == null ? MenuTheme.CLASSIC.accent() : 0xFF000000 | rgb;
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (y < footTop()) {
            if (x >= split()) playerScroll -= (int) Math.signum(vertical);
            else memberScroll -= (int) Math.signum(vertical);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (naming != null && naming.isVisible() && naming.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { saveName(); return true; }
            if (key == GLFW.GLFW_KEY_ESCAPE) { naming.setVisible(false); return true; }
            return naming.keyPressed(key, scan, modifiers) || naming.canConsumeInput() || super.keyPressed(key, scan, modifiers);
        }
        return super.keyPressed(key, scan, modifiers);
    }
}
