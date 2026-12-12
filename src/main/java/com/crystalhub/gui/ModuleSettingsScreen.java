package com.crystalhub.gui;

import com.crystalhub.CrystalHubClient;
import com.crystalhub.config.ConfigManager;
import com.crystalhub.core.ClientModule;
import com.crystalhub.core.KeybindManager;
import com.crystalhub.core.ModuleManager;
import com.crystalhub.core.setting.BooleanSetting;
import com.crystalhub.core.setting.ModeSetting;
import com.crystalhub.core.setting.NumberSetting;
import com.crystalhub.core.setting.Setting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Ocean-themed (deep blue / cyan / aqua / turquoise) settings screen for a single module: rounded panel, animated toggle switches,
 * sliders and dropdown menus. Rows are generated from the module's own settings, so it stays in sync
 * with the module and with the saved config automatically.
 */
public class ModuleSettingsScreen extends Screen {
    private static final int PANEL_W = 260;
    private static final int HEADER_H = 44;
    private static final int FOOTER_H = 24;
    private static final int PAD = 8;
    private static final int GAP = 3;
    private static final int ITEM_H = 16;

    private final ClientModule module;
    private final ModuleManager moduleManager;
    private final ConfigManager config;
    private final Screen parent;
    private final List<Row> rows = new ArrayList<>();

    private long lastNanos = System.nanoTime();
    private float dt;
    private float openAnim;
    private float enableAnim;
    private float scrollAnim;
    private int scrollTarget;

    private boolean listeningKey;
    private NumberSetting draggingSlider;
    private int sliderX, sliderW;

    private ModeRow dropRow;
    private boolean dropOpen;
    private float dropAnim;

    private String notice;
    private long noticeUntil;

    // layout of the current frame
    private int px, py, ph, contentTop, contentBottom, contentH;

    public ModuleSettingsScreen(ClientModule module, ModuleManager moduleManager, ConfigManager config, Screen parent) {
        super(Text.literal(module.getName()));
        this.module = module;
        this.moduleManager = moduleManager;
        this.config = config;
        this.parent = parent;
        this.enableAnim = module.isEnabled() ? 1f : 0f;

        rows.add(new KeybindRow());
        for (Setting<?> s : module.getSettings()) {
            if (s instanceof BooleanSetting b) rows.add(new ToggleRow(b));
            else if (s instanceof NumberSetting n) rows.add(new SliderRow(n));
            else if (s instanceof ModeSetting m) rows.add(new ModeRow(m));
        }
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }

    @Override
    public void removed() {
        draggingSlider = null;
        listeningKey = false;
        config.save();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // custom background is drawn in render()
    }

    // ------------------------------------------------------------------ layout

    private void layout() {
        contentH = PAD;
        for (Row r : rows) contentH += r.height() + GAP;
        contentH += PAD - GAP;
        int maxPanel = Math.max(120, height - 16);
        ph = Math.min(HEADER_H + contentH + FOOTER_H, maxPanel);
        px = (width - PANEL_W) / 2;
        py = (height - ph) / 2 + Math.round((1f - openAnim) * 14f);
        contentTop = py + HEADER_H;
        contentBottom = py + ph - FOOTER_H;
        int maxScroll = maxScroll();
        scrollTarget = MathHelper.clamp(scrollTarget, 0, maxScroll);
    }

    private int maxScroll() { return Math.max(0, contentH - (contentBottom - contentTop)); }

    // ------------------------------------------------------------------ rendering

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        long now = System.nanoTime();
        dt = Math.min((now - lastNanos) / 1_000_000_000f, 0.1f);
        lastNanos = now;
        openAnim = Animation.approach(openAnim, 1f, dt, 12f);
        enableAnim = Animation.approach(enableAnim, module.isEnabled() ? 1f : 0f, dt, 12f);
        scrollAnim = Animation.approach(scrollAnim, scrollTarget, dt, 18f);
        dropAnim = Animation.approach(dropAnim, dropOpen ? 1f : 0f, dt, 18f);
        if (!dropOpen && dropAnim <= 0f) dropRow = null;
        float a = openAnim;

        layout();

        ctx.fillGradient(0, 0, width, height, Theme.alpha(Theme.BACKDROP_TOP, a), Theme.alpha(Theme.BACKDROP_BOTTOM, a));

        // panel: soft cyan glow, ocean border, deep-blue vertical gradient
        AccentTheme.roundedRect(ctx, px + 2, py + 3, PANEL_W, ph, 9, Theme.alpha(0xFF000000, 0.35f * a));
        AccentTheme.glow(ctx, px, py, PANEL_W, ph, 8, Theme.CYAN, a * (0.75f + 0.25f * Animation.pulse(2f)), 4);
        AccentTheme.roundedRect(ctx, px, py, PANEL_W, ph, 8, Theme.alpha(AccentTheme.PANEL_BORDER, a));
        AccentTheme.roundedRectV(ctx, px + 1, py + 1, PANEL_W - 2, ph - 2, 7,
                Theme.alpha(AccentTheme.PANEL_TOP, a), Theme.alpha(AccentTheme.PANEL_BOTTOM, a));

        renderHeader(ctx, mx, my, a);

        // rows (clipped to the scrollable area)
        boolean blocked = dropRow != null && dropAnim > 0.05f;
        ctx.enableScissor(px, contentTop, px + PANEL_W, contentBottom);
        int rx = px + PAD, rw = PANEL_W - PAD * 2 - (maxScroll() > 0 ? 4 : 0);
        int y = contentTop + PAD - Math.round(scrollAnim);
        for (Row r : rows) {
            r.top = y;
            if (y + r.height() > contentTop && y < contentBottom) {
                boolean hov = !blocked && my >= Math.max(y, contentTop) && my < Math.min(y + r.height(), contentBottom)
                        && mx >= rx && mx < rx + rw;
                r.hover = Animation.approach(r.hover, hov ? 1f : 0f, dt, 16f);
                r.render(ctx, rx, y, rw, mx, my, a);
            }
            y += r.height() + GAP;
        }
        ctx.disableScissor();

        if (maxScroll() > 0) {
            int track = contentBottom - contentTop - 8;
            int th = Math.max(12, track * (contentBottom - contentTop) / contentH);
            int ty = contentTop + 4 + (track - th) * Math.round(scrollAnim) / Math.max(1, maxScroll());
            AccentTheme.roundedRect(ctx, px + PANEL_W - 6, ty, 3, th, 1, Theme.alpha(AccentTheme.CYAN, a * 0.8f));
        }

        renderFooter(ctx, mx, my, a);
        if (dropRow != null && dropAnim > 0.01f) renderDropdown(ctx, mx, my, a);
    }

    private void renderHeader(DrawContext ctx, int mx, int my, float a) {
        Text title = Text.literal(module.getName()).formatted(Formatting.BOLD);
        ctx.drawTextWithShadow(textRenderer, title, px + 12, py + 9, Theme.alpha(AccentTheme.TEXT, a));
        String desc = textRenderer.trimToWidth(module.getDescription(), PANEL_W - 24 - 50);
        text(ctx, desc, px + 12, py + 23, AccentTheme.TEXT_DIM, a);

        int sw = 34, sh = 16;
        int sx = px + PANEL_W - 12 - sw, sy = py + 14;
        drawSwitch(ctx, sx, sy, sw, sh, enableAnim, a);

        // accent line under the header
        AccentTheme.gradientBar(ctx, px + 12, py + HEADER_H - 2, PANEL_W - 24, 1, a * (0.35f + 0.5f * enableAnim));
    }

    private void drawSwitch(DrawContext ctx, int x, int y, int w, int h, float t, float a) {
        float e = Animation.smooth(t);
        if (e > 0.01f) {
            AccentTheme.glow(ctx, x, y, w, h, h / 2, Theme.CYAN, a * e * (0.8f + 0.2f * Animation.pulse(3f)), 3);
        }
        int track = Theme.lerp(AccentTheme.OFF, Theme.lerp(Theme.OCEAN_LIGHT, Theme.CYAN, 0.5f), e);
        AccentTheme.roundedRect(ctx, x, y, w, h, h / 2, Theme.alpha(track, a));
        int knob = h - 4;
        int kx = x + 2 + Math.round((w - knob - 4) * e);
        AccentTheme.roundedRect(ctx, kx, y + 2, knob, knob, knob / 2,
                Theme.alpha(Theme.lerp(Theme.KNOB_OFF, 0xFFFFFFFF, e), a));
    }

    private void renderFooter(DrawContext ctx, int mx, int my, float a) {
        int fy = py + ph - FOOTER_H;
        int by = fy + 4, bh = 15;

        boolean backHov = hit(mx, my, px + 10, by, 46, bh);
        AccentTheme.roundedRect(ctx, px + 10, by, 46, bh, 5,
                Theme.alpha(backHov ? AccentTheme.ROW_HOVER : AccentTheme.ROW, a),
                Theme.alpha(backHov ? Theme.CYAN : AccentTheme.PANEL_BORDER, a));
        text(ctx, "< Back", px + 10 + (46 - textRenderer.getWidth("< Back")) / 2, by + 4, AccentTheme.TEXT, a);

        boolean resetHov = hit(mx, my, px + PANEL_W - 56, by, 46, bh);
        AccentTheme.roundedRect(ctx, px + PANEL_W - 56, by, 46, bh, 5,
                Theme.alpha(resetHov ? AccentTheme.ROW_HOVER : AccentTheme.ROW, a),
                Theme.alpha(resetHov ? Theme.CYAN : AccentTheme.PANEL_BORDER, a));
        text(ctx, "Reset", px + PANEL_W - 56 + (46 - textRenderer.getWidth("Reset")) / 2, by + 4, AccentTheme.TURQUOISE, a);

        String msg;
        if (listeningKey) msg = "Press a key (ESC cancel, BACKSPACE clear)";
        else if (notice != null && System.currentTimeMillis() < noticeUntil) msg = notice;
        else msg = "ESC back";
        msg = textRenderer.trimToWidth(msg, PANEL_W - 130);
        text(ctx, msg, px + (PANEL_W - textRenderer.getWidth(msg)) / 2, by + 4, AccentTheme.TEXT_DIM, a);
    }

    private void renderDropdown(DrawContext ctx, int mx, int my, float a) {
        ModeRow row = dropRow;
        List<String> modes = row.setting.getModes();
        int widest = 0;
        for (String m : modes) widest = Math.max(widest, textRenderer.getWidth(m));
        int ow = Math.max(row.pillW, widest + 20);
        int oh = modes.size() * ITEM_H + 6;
        int ox = row.pillX + row.pillW - ow;
        int oy = row.pillY + 17;
        if (oy + oh > height - 4) oy = row.pillY - oh - 3;

        int visible = Math.max(1, Math.round(oh * dropAnim));
        ctx.enableScissor(ox - 2, oy - 2, ox + ow + 3, oy + visible + 1);
        AccentTheme.roundedRect(ctx, ox + 1, oy + 2, ow, oh, 6, Theme.alpha(0xFF000000, 0.4f * a));
        AccentTheme.glow(ctx, ox, oy, ow, oh, 6, Theme.CYAN, a * 0.8f, 2);
        AccentTheme.roundedRect(ctx, ox, oy, ow, oh, 6, Theme.alpha(0xFF0A2540, a), Theme.alpha(Theme.CYAN, a * 0.8f));
        for (int i = 0; i < modes.size(); i++) {
            String m = modes.get(i);
            int iy = oy + 3 + i * ITEM_H;
            boolean hov = hit(mx, my, ox + 3, iy, ow - 6, ITEM_H);
            boolean sel = m.equals(row.setting.get());
            if (hov) AccentTheme.roundedRect(ctx, ox + 3, iy, ow - 6, ITEM_H, 4, Theme.alpha(AccentTheme.ROW_HOVER, a));
            if (sel) AccentTheme.roundedRect(ctx, ox + 6, iy + 5, 2, ITEM_H - 10, 1, Theme.alpha(AccentTheme.CYAN, a));
            text(ctx, m, ox + 12, iy + 4, sel ? AccentTheme.CYAN : (hov ? AccentTheme.TEXT : AccentTheme.TEXT_DIM), a);
        }
        ctx.disableScissor();
    }

    private void text(DrawContext ctx, String s, int x, int y, int color, float a) {
        int c = Theme.alpha(color, a);
        if ((c >>> 24) < 8) return; // vanilla treats very low alpha text as opaque
        ctx.drawTextWithShadow(textRenderer, s, x, y, c);
    }

    private static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void showNotice(String msg) {
        notice = msg;
        noticeUntil = System.currentTimeMillis() + 2500;
    }

    // ------------------------------------------------------------------ rows

    private abstract class Row {
        int top;
        float hover;

        abstract int height();
        abstract void render(DrawContext ctx, int x, int y, int w, int mx, int my, float a);
        abstract void click(double mx, double my, int button, int x, int w);

        void background(DrawContext ctx, int x, int y, int w, float a) {
            float h = Animation.smooth(hover);
            int bg = Theme.lerp(AccentTheme.ROW, AccentTheme.ROW_HOVER, h);
            AccentTheme.roundedRect(ctx, x, y, w, height(), 5, Theme.alpha(bg, a));
            if (h > 0.01f) {
                AccentTheme.roundedRect(ctx, x + 1, y + 5, 2, height() - 10, 1, Theme.alpha(Theme.CYAN, a * h * 0.9f));
            }
        }

        int textY(int y) { return y + (height() - 8) / 2; }
    }

    private final class KeybindRow extends Row {
        @Override int height() { return 22; }

        @Override
        void render(DrawContext ctx, int x, int y, int w, int mx, int my, float a) {
            background(ctx, x, y, w, a);
            text(ctx, "Keybind", x + 8, textY(y), AccentTheme.TEXT, a);
            String label = listeningKey ? "Press key..." : "[" + KeybindManager.keyName(module.getKey()) + "]";
            int pw = textRenderer.getWidth(label) + 14;
            int pxr = x + w - 8 - pw;
            AccentTheme.roundedRect(ctx, pxr, y + 4, pw, 14, 5,
                    Theme.alpha(listeningKey ? AccentTheme.PRIMARY : AccentTheme.TRACK, a));
            text(ctx, label, pxr + 7, y + 7, listeningKey ? 0xFFFFFFFF : AccentTheme.CYAN, a);
        }

        @Override
        void click(double mx, double my, int button, int x, int w) {
            if (button == 0) listeningKey = true;
            else if (button == 1) {
                moduleManager.bind(module, -1);
                config.save();
            }
        }
    }

    private final class ToggleRow extends Row {
        private final BooleanSetting setting;
        private float t;

        ToggleRow(BooleanSetting setting) {
            this.setting = setting;
            this.t = setting.get() ? 1f : 0f;
        }

        @Override int height() { return 22; }

        @Override
        void render(DrawContext ctx, int x, int y, int w, int mx, int my, float a) {
            t = Animation.approach(t, setting.get() ? 1f : 0f, dt, 16f);
            background(ctx, x, y, w, a);
            text(ctx, setting.getName(), x + 8, textY(y), Theme.lerp(AccentTheme.TEXT_DIM, AccentTheme.TEXT, Math.max(t, hover)), a);
            drawSwitch(ctx, x + w - 8 - 26, y + 5, 26, 12, t, a);
        }

        @Override
        void click(double mx, double my, int button, int x, int w) {
            if (button == 0) setting.toggle();
        }
    }

    private final class SliderRow extends Row {
        private final NumberSetting setting;
        private float shown;

        SliderRow(NumberSetting setting) {
            this.setting = setting;
            this.shown = fraction();
        }

        private float fraction() {
            double range = setting.getMax() - setting.getMin();
            return range <= 0 ? 0f : (float) ((setting.get() - setting.getMin()) / range);
        }

        @Override int height() { return 30; }

        @Override
        void render(DrawContext ctx, int x, int y, int w, int mx, int my, float a) {
            shown = Animation.approach(shown, fraction(), dt, 20f);
            background(ctx, x, y, w, a);
            text(ctx, setting.getName(), x + 8, y + 5, AccentTheme.TEXT, a);
            String value = format();
            text(ctx, value, x + w - 8 - textRenderer.getWidth(value), y + 5, AccentTheme.CYAN, a);

            int tx = x + 8, tw = w - 16, ty = y + 20;
            AccentTheme.roundedRect(ctx, tx, ty, tw, 4, 2, Theme.alpha(AccentTheme.TRACK, a));
            int fill = Math.round(tw * shown);
            AccentTheme.gradientBar(ctx, tx, ty, fill, 4, a);
            int kx = MathHelper.clamp(tx + fill - 4, tx - 2, tx + tw - 6);
            AccentTheme.glow(ctx, kx, ty - 2, 8, 8, 4, Theme.AQUA, a, 2);
            AccentTheme.roundedRect(ctx, kx, ty - 2, 8, 8, 4, Theme.alpha(0xFFFFFFFF, a));
        }

        private String format() {
            double step = setting.getStep();
            String fmt = step >= 1.0 ? "%.0f" : (step >= 0.1 ? "%.1f" : "%.2f");
            return String.format(Locale.ROOT, fmt, setting.get());
        }

        @Override
        void click(double mx, double my, int button, int x, int w) {
            if (button != 0) return;
            draggingSlider = setting;
            sliderX = x + 8;
            sliderW = w - 16;
            updateSlider(mx);
        }
    }

    private final class ModeRow extends Row {
        private final ModeSetting setting;
        int pillX, pillY, pillW;

        ModeRow(ModeSetting setting) { this.setting = setting; }

        @Override int height() { return 22; }

        @Override
        void render(DrawContext ctx, int x, int y, int w, int mx, int my, float a) {
            background(ctx, x, y, w, a);
            text(ctx, setting.getName(), x + 8, textY(y), AccentTheme.TEXT, a);

            boolean open = dropRow == this && dropOpen;
            String value = setting.get();
            pillW = textRenderer.getWidth(value) + 26;
            pillX = x + w - 8 - pillW;
            pillY = y + 4;
            AccentTheme.roundedRect(ctx, pillX, pillY, pillW, 14, 5,
                    Theme.alpha(open ? AccentTheme.PRIMARY : AccentTheme.TRACK, a));
            text(ctx, value, pillX + 7, pillY + 3, open ? 0xFFFFFFFF : AccentTheme.CYAN, a);
            text(ctx, open ? "^" : "v", pillX + pillW - 11, pillY + 3, open ? 0xFFFFFFFF : AccentTheme.TEXT_DIM, a);
        }

        @Override
        void click(double mx, double my, int button, int x, int w) {
            if (button != 0) return;
            if (dropRow == this && dropOpen) {
                dropOpen = false;
            } else {
                dropRow = this;
                dropOpen = true;
            }
        }
    }

    // ------------------------------------------------------------------ input

    private void updateSlider(double mx) {
        if (draggingSlider == null || sliderW <= 0) return;
        double f = MathHelper.clamp((mx - sliderX) / sliderW, 0.0, 1.0);
        draggingSlider.set(draggingSlider.getMin() + f * (draggingSlider.getMax() - draggingSlider.getMin()));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (listeningKey) {
            listeningKey = false;
            return true;
        }

        if (dropRow != null && dropOpen) {
            handleDropdownClick(mx, my);
            return true;
        }

        if (!hit(mx, my, px, py, PANEL_W, ph)) {
            close();
            return true;
        }

        // header switch
        if (button == 0 && hit(mx, my, px + PANEL_W - 12 - 34, py + 14, 34, 16)) {
            module.toggle();
            return true;
        }

        // footer buttons
        int by = py + ph - FOOTER_H + 4;
        if (button == 0 && hit(mx, my, px + 10, by, 46, 15)) {
            close();
            return true;
        }
        if (button == 0 && hit(mx, my, px + PANEL_W - 56, by, 46, 15)) {
            for (Setting<?> s : module.getSettings()) s.reset();
            config.save();
            showNotice("Settings reset to defaults");
            return true;
        }

        // rows
        if (my >= contentTop && my < contentBottom) {
            int rx = px + PAD, rw = PANEL_W - PAD * 2 - (maxScroll() > 0 ? 4 : 0);
            for (Row r : rows) {
                if (hit(mx, my, rx, r.top, rw, r.height())) {
                    r.click(mx, my, button, rx, rw);
                    return true;
                }
            }
        }
        return true;
    }

    private void handleDropdownClick(double mx, double my) {
        ModeRow row = dropRow;
        List<String> modes = row.setting.getModes();
        int widest = 0;
        for (String m : modes) widest = Math.max(widest, textRenderer.getWidth(m));
        int ow = Math.max(row.pillW, widest + 20);
        int oh = modes.size() * ITEM_H + 6;
        int ox = row.pillX + row.pillW - ow;
        int oy = row.pillY + 17;
        if (oy + oh > height - 4) oy = row.pillY - oh - 3;

        if (dropAnim > 0.5f) {
            for (int i = 0; i < modes.size(); i++) {
                if (hit(mx, my, ox + 3, oy + 3 + i * ITEM_H, ow - 6, ITEM_H)) {
                    row.setting.set(modes.get(i));
                    break;
                }
            }
        }
        dropOpen = false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (draggingSlider != null && button == 0) {
            updateSlider(mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0) draggingSlider = null;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (maxScroll() > 0 && hit(mx, my, px, contentTop, PANEL_W, contentBottom - contentTop)) {
            dropOpen = false;
            scrollTarget = MathHelper.clamp(scrollTarget - (int) Math.signum(vertical) * 22, 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (listeningKey) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
                moduleManager.bind(module, -1);
            } else if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
                if (keyCode == CrystalHubClient.OPEN_GUI_KEY) {
                    showNotice("F9 opens the GUI - choose another");
                    return true;
                }
                ClientModule previous = moduleManager.owner(keyCode);
                moduleManager.bind(module, keyCode);
                if (previous != null && previous != module) {
                    showNotice("Key moved from " + previous.getName());
                }
            }
            listeningKey = false;
            config.save();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (dropOpen) dropOpen = false;
            else close();
            return true;
        }
        if (keyCode == CrystalHubClient.OPEN_GUI_KEY) {
            if (client != null) client.setScreen(null);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
