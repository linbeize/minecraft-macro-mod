package de.linbei.macro.gui;

import com.mojang.blaze3d.platform.InputConstants;
import de.linbei.macro.ChEvents;
import de.linbei.macro.MacroEngine;
import de.linbei.macro.MacroManagerScreen;
import de.linbei.macro.MacroModClient;
import de.linbei.macro.MacroSettings;
import de.linbei.macro.MacroStatus;
import de.linbei.macro.SafeTextArea;
import de.linbei.macro.UpdateChecker;
import de.linbei.macro.compat.Compat;
import de.linbei.macro.feature.Feature;
import de.linbei.macro.feature.Features;
import de.linbei.macro.feature.Keys;
import de.linbei.macro.feature.MageBeam;
import de.linbei.macro.feature.Num;
import de.linbei.macro.online.Online;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/**
 * The main screen (/linbei or F6): pages on the left, the switches of the page on the right, and
 * a search box over all of them.
 */
public final class LinbeiScreen extends Screen {
    public enum Page {
        MACRO(Items.REPEATER), MINING(Items.DIAMOND_PICKAXE), SKYBLOCK(Items.NETHER_STAR), CHAT(Items.WRITABLE_BOOK),
        NOTICE(Items.BELL), HUD(Items.PAINTING), VIEW(Items.ENDER_EYE), SYSTEM(Items.COMPASS);

        private final Item icon;

        Page(Item icon) {
            this.icon = icon;
        }

        Component title() {
            return Component.translatable("macro_mod.page." + name().toLowerCase(Locale.ROOT));
        }
    }

    private static final int PAD = 10, HEAD_H = 34, NAV_TOP = 32;

    // Kept while the game runs, so the screen opens where it was closed.
    private static Page page = Page.MACRO;
    private static int scroll;

    private final List<Rows.Row> rows = new ArrayList<>();
    private String query = "";
    private AbstractWidget search;
    private Rows.Row pressed;
    private Rows.Key waiting;
    private float shownScroll = scroll;
    private long lastFrame;

    private int px, py, pw, ph, navW, navRow;

    public LinbeiScreen() {
        super(Component.literal("Linbei Mod"));
    }

    public LinbeiScreen(Page p) {
        this();
        if (page != p) scroll = 0;
        page = p;
        shownScroll = scroll;
    }

    // ================================================================== pages

    private static MacroSettings.Settings s() {
        return MacroModClient.settings();
    }

    private static net.minecraft.network.chat.MutableComponent tr(String key, Object... args) {
        return Component.translatable(key, args);
    }

    private static Rows.Toggle setting(String id, String descKey, java.util.function.BooleanSupplier get, java.util.function.Consumer<Boolean> set) {
        Rows.Toggle t = new Rows.Toggle(tr("macro_mod.option." + id), descKey == null ? null : tr(descKey), get, set);
        t.keywords = id;
        return t;
    }

    /** A plain field of the settings file. */
    private static java.util.function.Consumer<Boolean> saved(java.util.function.Consumer<Boolean> set) {
        return on -> {
            set.accept(on);
            MacroSettings.save(s());
        };
    }

    private static Rows.Toggle online(Online.Option o) {
        String id = o.name().toLowerCase(Locale.ROOT);
        Rows.Toggle t = setting(id, "macro_mod.online." + id + ".tooltip", () -> Online.get(o), on -> Online.set(o, on));
        if (o.needsIrc) t.under(() -> Online.get(Online.Option.IRC), tr("macro_mod.option.irc"));
        return t;
    }

    private void open(Screen next) {
        Compat.setScreen(this.minecraft, next);
    }

    private Rows.Row positions() {
        return new Rows.Action(tr("macro_mod.gui2.positions"), tr("macro_mod.gui2.positions.desc"),
                () -> tr("macro_mod.gui2.edit"), () -> open(new HudEditScreen(this)));
    }

    private List<Rows.Row> build(Page p) {
        List<Rows.Row> r = new ArrayList<>();
        MacroEngine engine = MacroModClient.ENGINE;
        switch (p) {
            case MACRO -> {
                r.add(new Rows.Action(tr("macro_mod.gui2.scripts"), tr("macro_mod.gui2.scripts.desc"),
                        () -> tr("macro_mod.gui2.open"), () -> open(new MacroManagerScreen(this))));
                r.add(new Rows.Action(tr("macro_mod.gui2.run"), tr("macro_mod.gui.start.tooltip"), () -> switch (engine.state()) {
                    case STOPPED -> tr("macro_mod.gui.start");
                    case RUNNING -> tr("macro_mod.gui.pause");
                    case PAUSED -> tr("macro_mod.gui.resume");
                }, () -> {
                    MacroModClient.notify(MacroModClient.toggleRun(), true);
                    if (engine.isRunning()) open(null);
                }));
                r.add(new Rows.Action(tr("macro_mod.gui2.stop"), null, () -> tr("macro_mod.gui.stop"), MacroModClient::stop)
                        .needs(() -> !engine.isStopped(), tr("macro_mod.msg.not_running")));
                r.add(setting("repeat", "macro_mod.gui.repeat.tooltip", engine::isRepeat, MacroModClient::setRepeat));
                r.add(setting("aimlock", "macro_mod.gui.aimlock.tooltip", engine::isAimLock, MacroModClient::setAimLock));
                r.add(setting("stop_on_container", "macro_mod.option.stop_on_container.desc", () -> s().stopOnContainer, saved(on -> s().stopOnContainer = on)));
                r.add(setting("macro_hud", "macro_mod.gui.hud.tooltip", () -> s().showHud, MacroModClient::setShowHud));
                r.add(setting("ime", "macro_mod.gui.ime.tooltip", () -> s().imeEditor, on -> {
                    MacroModClient.setImeEditor(on);
                    rebuildWidgets();
                }));
                r.add(new Rows.Header("macro_mod.gui2.keys"));
                for (KeyMapping k : List.of(MacroModClient.toggleKey(), MacroModClient.stopKey(), MacroModClient.aimLockKey(), MacroModClient.guiKey())) {
                    r.add(Rows.key(k));
                }
            }
            case MINING -> {
                r.add(setting("events", "macro_mod.chevents.toggle.tooltip", () -> s().chEvents, MacroModClient::setChEvents));
                r.add(online(Online.Option.CORPSE));
                r.add(Rows.feature(Feature.PICKOBULUS));
                r.add(Rows.key(Keys.pickobulus));
                r.add(new Rows.Header("macro_mod.gui2.shaft"));
                r.add(online(Online.Option.SHAFT_RECEIVE));
                r.add(online(Online.Option.SHAFT_BROADCAST));
                r.add(online(Online.Option.SHAFT_AUTO_INVITE));
            }
            case SKYBLOCK -> {
                r.add(Rows.feature(Feature.SPEED_DIAL));
                r.add(Rows.feature(Feature.GOON_BLOCKER));
                r.add(new Rows.Header("macro_mod.gui2.beam"));
                r.add(Rows.feature(Feature.MAGE_BEAM));
                BooleanSupplier beam = Feature.MAGE_BEAM::on;
                Component beamName = tr(Feature.MAGE_BEAM.titleKey());
                BooleanSupplier ownColor = () -> Feature.MAGE_BEAM.on() && !Feature.MAGE_BEAM_RAINBOW.on();
                Rows.Row show = new Rows.Action(tr("macro_mod.gui2.beam_preview"), tr("macro_mod.gui2.beam_preview.desc"), () -> tr("macro_mod.gui2.show"), () -> {
                    open(null);
                    MageBeam.preview();
                }).needs(() -> this.minecraft.player != null, tr("macro_mod.gui2.in_world"));
                show.keywords = "mage_beam";
                r.add(show);
                r.add(Rows.feature(Feature.MAGE_BEAM_RAINBOW));
                Rows.Row swatch = new Rows.Swatch(tr("macro_mod.gui2.beam_color"), MageBeam::color).under(ownColor, tr("macro_mod.gui2.beam_own_color"));
                swatch.keywords = "mage_beam";
                r.add(swatch);
                for (Num n : List.of(Num.BEAM_RED, Num.BEAM_GREEN, Num.BEAM_BLUE)) {
                    r.add(Rows.number(n, "").under(ownColor, tr("macro_mod.gui2.beam_own_color")));
                }
                r.add(Rows.number(Num.BEAM_WIDTH, "").under(beam, beamName));
                r.add(Rows.number(Num.BEAM_DURATION, "t").under(beam, beamName));
                r.add(Rows.feature(Feature.MAGE_BEAM_FADE));
                r.add(Rows.feature(Feature.MAGE_BEAM_NO_PARTICLES));
                r.add(Rows.feature(Feature.MAGE_BEAM_NO_SHEEP));
                r.add(new Rows.Header("macro_mod.gui2.dial_keys"));
                for (KeyMapping k : List.of(Keys.dialRight, Keys.dialLeft, Keys.dialUp, Keys.dialDown, Keys.dialPageUp, Keys.dialPageDown, Keys.dialStar)) {
                    r.add(Rows.key(k));
                }
            }
            case CHAT -> {
                r.add(new Rows.Header("macro_mod.gui2.party"));
                r.add(online(Online.Option.PARTY_CMDS));
                r.add(online(Online.Option.PARTY_TRANSFER).under(() -> s().partyCommands, tr("macro_mod.option.party_cmds")));
                r.add(online(Online.Option.PARTY_DUNGEON).under(() -> s().partyCommands, tr("macro_mod.option.party_cmds")));
                r.add(online(Online.Option.PARTY_DM_INVITE));
                r.add(new Rows.Header("macro_mod.gui2.irc"));
                r.add(new Rows.Toggle(tr("macro_mod.option.irc"), tr("macro_mod.gui2.irc.desc", Online.statusText()),
                        () -> Online.get(Online.Option.IRC), on -> Online.set(Online.Option.IRC, on)));
                r.add(online(Online.Option.JOIN_TIP));
                r.add(new Rows.Header("macro_mod.gui2.game_chat"));
                r.add(online(Online.Option.CHAT_COPY));
                r.add(online(Online.Option.INFINITE_CHAT));
            }
            case NOTICE -> {
                for (Feature f : List.of(Feature.LIFE_SAVER, Feature.LIFE_SAVER_PARTY, Feature.SPIRIT_PET, Feature.AUTOPET, Feature.RAGNAROCK, Feature.RNG_DROP,
                        Feature.RNG_SOUND, Feature.SERVER_TPS, Feature.LOBBY_HISTORY, Feature.FORAGING)) {
                    r.add(Rows.feature(f));
                }
                r.add(Rows.number(Num.NOTICE_SCALE, "%"));
                r.add(positions());
            }
            case HUD -> {
                r.add(positions());
                r.add(Rows.feature(Feature.ACTIVE_LIST));
                r.add(Rows.feature(Feature.DAY_VIEWER));
                r.add(Rows.key(Keys.dayViewer).under(Feature.ACTIVE_LIST::on, tr(Feature.ACTIVE_LIST.titleKey())));
                r.add(Rows.number(Num.LIST_SCALE, "%").under(Feature.ACTIVE_LIST::on, tr(Feature.ACTIVE_LIST.titleKey())));
                r.add(new Rows.Header("macro_mod.hud.stats"));
                r.add(Rows.feature(Feature.HUD_TPS));
                r.add(Rows.feature(Feature.HUD_PING));
                r.add(Rows.number(Num.STATS_SCALE, "%").under(() -> Feature.HUD_TPS.on() || Feature.HUD_PING.on(), tr("macro_mod.hud.stats")));
                r.add(new Rows.Header("macro_mod.option.sprint"));
                r.add(setting("sprint", "macro_mod.sprint.toggle.tooltip", () -> s().sprintHud, MacroModClient::setSprintHud));
                List<Rows.Row> sub = List.of(
                        new Rows.Action(tr("macro_mod.option.sprint_style"), tr("macro_mod.sprint.style.tooltip"),
                                () -> tr("macro_mod.sprint.style." + new String[]{"full", "short", "icon"}[Math.floorMod(s().sprintStyle, 3)]),
                                () -> { s().sprintStyle = (s().sprintStyle + 1) % 3; MacroSettings.save(s()); }),
                        setting("sprint_sprint", null, () -> s().sprintShowSprint, saved(on -> s().sprintShowSprint = on)),
                        setting("sprint_sneak", null, () -> s().sprintShowSneak, saved(on -> s().sprintShowSneak = on)),
                        setting("sprint_swim", "macro_mod.sprint.show_swim.tooltip", () -> s().sprintShowSwim, saved(on -> s().sprintShowSwim = on)),
                        new Rows.Slider(tr("macro_mod.option.sprint_scale"), null, 50, 300, 10, "%",
                                () -> s().sprintScale, v -> s().sprintScale = v, () -> MacroSettings.save(s())));
                sub.forEach(x -> r.add(x.under(() -> s().sprintHud, tr("macro_mod.option.sprint"))));
            }
            case VIEW -> {
                r.add(online(Online.Option.OWN_NAME));
                r.add(Rows.feature(Feature.SPECTATOR_FOG));
                r.add(Rows.feature(Feature.NO_SUFFOCATION));
                r.add(Rows.feature(Feature.HIDE_ARMOR));
                r.add(Rows.feature(Feature.HIDE_ARMOR_HEAD_ONLY));
                r.add(Rows.feature(Feature.HIDE_ARMOR_OTHERS));
                r.add(Rows.feature(Feature.NO_COMMAND_CONFIRM));
                r.add(Rows.feature(Feature.GUI_BLUR));
                r.add(new Rows.Header("macro_mod.gui2.tooltip"));
                for (Feature f : List.of(Feature.TOOLTIP_SCROLL, Feature.TOOLTIP_SHIFT, Feature.TOOLTIP_RESET, Feature.TOOLTIP_TOP,
                        Feature.TOOLTIP_WASD, Feature.TOOLTIP_INVERT_X, Feature.TOOLTIP_INVERT_Y)) {
                    r.add(Rows.feature(f));
                }
                for (Num n : List.of(Num.TOOLTIP_WHEEL_STEP, Num.TOOLTIP_KEY_STEP, Num.TOOLTIP_SMOOTHNESS)) {
                    r.add(Rows.number(n, n == Num.TOOLTIP_SMOOTHNESS ? "%" : "").under(Feature.TOOLTIP_SCROLL::on, tr(Feature.TOOLTIP_SCROLL.titleKey())));
                }
                for (KeyMapping k : List.of(Keys.tooltipUp, Keys.tooltipDown, Keys.tooltipLeft, Keys.tooltipRight, Keys.tooltipReset)) {
                    r.add(Rows.key(k).under(Feature.TOOLTIP_SCROLL::on, tr(Feature.TOOLTIP_SCROLL.titleKey())));
                }
            }
            case SYSTEM -> {
                r.add(Rows.feature(Feature.FAST_IP_PING));
                r.add(online(Online.Option.PACK_CACHE));
                r.add(online(Online.Option.UPDATE_CHECK));
                r.add(new Rows.Action(tr("macro_mod.gui2.update"), tr("macro_mod.gui2.update.desc", version()), () -> tr("macro_mod.gui2.check"), () -> {
                    open(null); // the answer is printed in chat
                    UpdateChecker.checkNow();
                }).needs(() -> this.minecraft.player != null, tr("macro_mod.gui2.in_world")));
            }
        }
        return r;
    }

    private static String version() {
        return FabricLoader.getInstance().getModContainer(MacroModClient.MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString().split("\\+")[0]).orElse("?");
    }

    private void rebuildRows() {
        waiting = null;
        pressed = null;
        rows.clear();
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            rows.addAll(build(page));
            return;
        }
        for (Page p : Page.values()) {
            boolean first = true;
            for (Rows.Row r : build(p)) {
                if (r instanceof Rows.Header || !matches(r, q)) continue;
                if (first) rows.add(new Rows.Header("macro_mod.page." + p.name().toLowerCase(Locale.ROOT)));
                first = false;
                rows.add(r);
            }
        }
    }

    private static boolean matches(Rows.Row r, String q) {
        String all = (r.title.getString() + " " + (r.desc == null ? "" : r.desc.getString()) + " " + r.keywords + " "
                + r.keywords.replace('_', ' ')).toLowerCase(Locale.ROOT);
        for (String word : q.split("\\s+")) {
            if (!all.contains(word)) return false;
        }
        return true;
    }

    // ================================================================== layout

    @Override
    protected void init() {
        pw = Math.min(this.width - 12, 460);
        ph = Math.min(this.height - 12, 290);
        px = (this.width - pw) / 2;
        py = (this.height - ph) / 2;
        navW = pw < 360 ? 84 : 104;
        navRow = Math.min(24, (ph - NAV_TOP - 16) / Page.values().length);

        int sw = Math.min(130, (pw - navW) / 2 - 10);
        int sx = px + pw - PAD - sw, sy = py + 9;
        Component hint = tr("macro_mod.gui2.search");
        if (s().imeEditor) {
            EditBox box = new EditBox(this.font, sx + 6, sy + 4, sw - 12, 12, hint);
            box.setBordered(false);
            box.setHint(hint);
            box.setValue(query);
            box.setResponder(this::onSearch);
            search = box;
        } else {
            SafeTextArea box = new SafeTextArea(this.font, sx, sy, sw, 16, hint, false);
            box.setFrameless(true);
            box.setMaxChars(40);
            box.setPlaceholder(hint);
            box.setValue(query);
            box.setValueListener(this::onSearch);
            search = box;
        }
        addRenderableWidget(search);
        rebuildRows();
        ChEvents.refreshSoon();
    }

    private void onSearch(String text) {
        query = text;
        scroll = 0;
        rebuildRows();
    }

    private void select(Page p) {
        page = p;
        scroll = 0;
        shownScroll = 0;
        if (!query.isEmpty()) {
            query = "";
            rebuildWidgets();
        } else {
            rebuildRows();
        }
    }

    private int listX() { return px + navW + PAD; }
    private int listW() { return pw - navW - 2 * PAD; }
    private int listTop() { return py + HEAD_H; }
    private int listH() { return ph - HEAD_H - 8; }

    private int contentH() {
        return rows.stream().mapToInt(Rows.Row::height).sum();
    }

    private int maxScroll() {
        return Math.max(0, contentH() - listH());
    }

    private int controlRight() {
        return listX() + listW() - 8;
    }

    private Rows.Row rowAt(double mx, double my) {
        if (mx < listX() || mx >= listX() + listW() || my < listTop() || my >= listTop() + listH()) return null;
        double y = listTop() - shownScroll;
        for (Rows.Row r : rows) {
            if (my >= y && my < y + r.height()) return r instanceof Rows.Header ? null : r;
            y += r.height();
        }
        return null;
    }

    private Page pageAt(double mx, double my) {
        if (mx < px + 4 || mx >= px + navW - 4 || my < py + NAV_TOP) return null;
        int i = (int) (my - py - NAV_TOP) / navRow;
        return i < Page.values().length ? Page.values()[i] : null;
    }

    // ================================================================== input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (waiting != null) {
            waiting.waiting = false;
            waiting = null;
        }
        if (super.mouseClicked(event, doubleClick)) return true;
        setFocused(null);
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        Page p = pageAt(event.x(), event.y());
        if (p != null) {
            click();
            select(p);
            return true;
        }
        Rows.Row r = rowAt(event.x(), event.y());
        if (r == null || !r.enabled.getAsBoolean()) return false;
        double fromRight = controlRight() - event.x();
        // A slider only reacts on the slider itself; the others on the whole line.
        if (r instanceof Rows.Slider && (fromRight < -4 || fromRight > 74)) return false;
        click();
        pressed = r;
        r.click(fromRight);
        if (r instanceof Rows.Key k) waiting = k;
        return true;
    }

    private void click() {
        AbstractWidget.playButtonClickSound(this.minecraft.getSoundManager());
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (pressed == null) return super.mouseDragged(event, dx, dy);
        pressed.drag(controlRight() - event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (pressed != null) {
            pressed.release();
            pressed = null;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.round(scrollY * 30)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (waiting != null) {
            waiting.press(event);
            waiting = null;
            return true;
        }
        if (event.hasControlDown() && event.key() == InputConstants.KEY_F) {
            setFocused(search);
            return true;
        }
        return super.keyPressed(event);
    }

    // ================================================================== rendering

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (this.minecraft.level == null) {
            super.extractBackground(g, mouseX, mouseY, delta);
        } else {
            if (Feature.GUI_BLUR.on()) extractBlurredBackground(g);
            g.fill(0, 0, this.width, this.height, 0x60000000);
        }
        Draw.round(g, px, py, pw, ph, 12, 0xF2161B22);
        Draw.round(g, px, py, navW, ph, 12, 0xFF10151B);
        g.fill(px + navW - 12, py, px + navW, py + ph, 0xFF10151B); // square off the inner corners

        g.text(this.font, this.title, px + 12, py + 13, Draw.ACCENT, false);
        for (Page p : Page.values()) {
            int y = py + NAV_TOP + p.ordinal() * navRow;
            boolean on = p == page && query.isEmpty();
            boolean hover = pageAt(mouseX, mouseY) == p;
            if (on || hover) Draw.round(g, px + 6, y, navW - 12, navRow - 2, 6, on ? 0x4053BCF5 : 0x18FFFFFF);
            int ty = y + (navRow - 2 - 8) / 2;
            g.pose().pushMatrix();
            g.pose().translate(px + 11, ty - 2);
            g.pose().scale(0.75f);
            g.fakeItem(new ItemStack(p.icon), 0, 0);
            g.pose().popMatrix();
            g.text(this.font, Draw.fit(this.font, p.title(), navW - 38), px + 27, ty, on ? 0xFFFFFFFF : hover ? Draw.TEXT : 0xFFB4BFCB, false);
        }
        String v = "v" + version();
        g.text(this.font, v, px + 12, py + ph - 14, Draw.FAINT, false);

        // page title and search box
        Component heading = query.isEmpty() ? page.title() : tr("macro_mod.gui2.results");
        g.text(this.font, heading, listX() + 2, py + 13, 0xFFFFFFFF, false);
        if (page == Page.MACRO && query.isEmpty()) {
            int x = listX() + 10 + this.font.width(heading), max = px + pw - PAD - 136 - x;
            g.text(this.font, Draw.fit(this.font, MacroStatus.stateLabel(MacroModClient.ENGINE), max), x, py + 13, MacroStatus.color(MacroModClient.ENGINE), false);
        }
        int sw = Math.min(130, (pw - navW) / 2 - 10);
        Draw.round(g, px + pw - PAD - sw, py + 9, sw, 16, 6, search.isFocused() ? 0xFF2E3946 : 0xFF222A33);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        scroll = Math.max(0, Math.min(maxScroll(), scroll));
        shownScroll += (scroll - shownScroll) * (1 - (float) Math.exp(-20 * dt));
        if (Math.abs(scroll - shownScroll) < 0.5f) shownScroll = scroll;

        int x = listX(), w = listW(), top = listTop(), bottom = top + listH();
        Rows.Row hovered = pressed != null ? pressed : rowAt(mouseX, mouseY);
        g.enableScissor(x - 2, top, x + w + 2, bottom);
        int y = top - Math.round(shownScroll);
        for (Rows.Row r : rows) {
            int h = r.height();
            if (y + h > top && y < bottom) drawRow(g, r, x, y, w, h, r == hovered);
            y += h;
        }
        g.disableScissor();
        if (rows.isEmpty()) Draw.centered(g, this.font, tr("macro_mod.gui2.nothing"), x + w / 2, top + 30, Draw.DIM);

        if (maxScroll() > 0) {
            float barH = Math.max(16, listH() * (float) listH() / contentH());
            float by = top + (listH() - barH) * shownScroll / maxScroll();
            Draw.round(g, px + pw - 6, by, 3, barH, 1.5f, 0x60FFFFFF);
        }
        if (hovered != null && pressed == null) tooltip(g, hovered, mouseX, mouseY);
    }

    private void drawRow(GuiGraphicsExtractor g, Rows.Row r, int x, int y, int w, int h, boolean hovered) {
        if (r instanceof Rows.Header) {
            g.text(this.font, r.title, x + 2, y + 8, Draw.ACCENT, false);
            return;
        }
        boolean usable = r.enabled.getAsBoolean();
        if (hovered) Draw.round(g, x, y + 1, w, h - 2, 6, 0x14FFFFFF);
        int tx = x + 8 + r.indent * 12;
        int right = controlRight();
        int textW = right - r.controlWidth(this.font) - 10 - tx;
        int ty = r.desc == null ? y + (h - 8) / 2 : y + 6;
        String title = Draw.fit(this.font, r.title, textW);
        g.text(this.font, title, tx, ty, usable ? Draw.TEXT : Draw.FAINT, false);
        if (r.desc != null) g.text(this.font, Draw.fit(this.font, r.desc, textW), tx, ty + 11, usable ? Draw.DIM : Draw.FAINT, false);
        r.control(g, this.font, right, y + h / 2, hovered && usable);
    }

    /** What does not fit in the line: the whole description, why it is greyed out. */
    private void tooltip(GuiGraphicsExtractor g, Rows.Row r, int mouseX, int mouseY) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        int wrap = Math.min(240, this.width - 30);
        int textW = controlRight() - r.controlWidth(this.font) - 10 - (listX() + 8 + r.indent * 12);
        if (r.desc != null && this.font.width(r.desc) > textW) lines.addAll(this.font.split(r.desc, wrap));
        if (!r.enabled.getAsBoolean() && r.needs != null) {
            lines.addAll(this.font.split(tr("macro_mod.gui2.needs", r.needs).withColor(Draw.DIM & 0xFFFFFF), wrap));
        }
        if (r instanceof Rows.Key k) {
            if (k.waiting) lines.addAll(this.font.split(tr("macro_mod.gui2.press_key.desc"), wrap));
            else if (k.conflict() != null) lines.addAll(this.font.split(tr("macro_mod.gui2.conflict", tr(k.conflict().getName())), wrap));
        }
        // Below the pointer, so it does not cover the line it belongs to.
        if (!lines.isEmpty()) g.setTooltipForNextFrame(lines, mouseX, mouseY + 26);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        if (pressed != null) pressed.release(); // closed while dragging a slider
        super.removed();
    }
}
