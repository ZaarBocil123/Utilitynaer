package com.crystalhub.gui;

import com.crystalhub.config.ConfigManager;
import com.crystalhub.core.Category;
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
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Crystal Hub ClickGUI.
 * LMB module = toggle, RMB module = open its settings (incl. the Keybind row).
 * Typing filters modules (search). Keybinds exist only inside each module's settings.
 */
public class ClickGuiScreen extends Screen {
    private static final int PANEL_W = 120;
    private static final int HEADER_H = 20;
    private static final int MOD_H = 16;
    private static final int ROW_H = 14;

    private final ModuleManager moduleManager;
    private final ConfigManager config;
    private final List<Panel> panels = new ArrayList<>();

    private String search = "";
    private ClientModule bindingModule;
    private ClientModule hoveredModule;
    private String notice;
    private long noticeUntil;

    private long lastNanos = System.nanoTime();
    private float dt;
    private float openAnim;

    private Panel draggingPanel;
    private double dragOffX, dragOffY;
    private NumberSetting draggingSlider;
    private int sliderX, sliderW;

    public ClickGuiScreen(ModuleManager moduleManager, ConfigManager config) {
        super(Text.literal("Crystal Hub"));
        this.moduleManager = moduleManager;
        this.config = config;

        for (Category category : Category.values()) panels.add(new CategoryPanel(category));
        for (Panel p : panels) {
            int[] pos = config.getPanelPosition(p.id());
            if (pos != null) {
                p.x = pos[0];
                p.y = pos[1];
                p.placed = true;
            }
        }
    }

    public void resetAnimation() {
        openAnim = 0f;
        lastNanos = System.nanoTime();
        bindingModule = null;
        draggingPanel = null;
        draggingSlider = null;
    }

    @Override
    protected void init() {
        int x = 10, y = 34;
        for (Panel p : panels) {
            if (!p.placed) {
                if (x + PANEL_W > width - 6 && x > 10) {
                    x = 10;
                    y += 170;
                }
                p.x = x;
                p.y = y;
                p.placed = true;
                x += PANEL_W + 8;
            }
            p.x = MathHelper.clamp(p.x, 0, Math.max(0, width - PANEL_W));
            p.y = MathHelper.clamp(p.y, 0, Math.max(0, height - HEADER_H));
        }
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void removed() {
        draggingPanel = null;
        draggingSlider = null;
        bindingModule = null;
        saveLayout();
        config.save();
    }

    private void saveLayout() {
        for (Panel p : panels) config.setPanelPosition(p.id(), p.x, p.y);
    }

    // ------------------------------------------------------------------ rendering

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        dt = Math.min((now - lastNanos) / 1_000_000_000f, 0.1f);
        lastNanos = now;
        openAnim = Animation.approach(openAnim, 1f, dt, 12f);
        float a = openAnim;
        hoveredModule = null;

        ctx.fillGradient(0, 0, width, height, Theme.alpha(Theme.BACKDROP_TOP, a), Theme.alpha(Theme.BACKDROP_BOTTOM, a));

        renderSearchBar(ctx, a);
        for (Panel p : panels) p.render(ctx, mouseX, mouseY, a);
        renderFooter(ctx, a);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // custom background is drawn in render()
    }

    private void renderSearchBar(DrawContext ctx, float a) {
        int w = 190, h = 18;
        int sx = (width - w) / 2, sy = 8;
        AccentTheme.glow(ctx, sx, sy, w, h, 0, Theme.CYAN, a * (0.7f + 0.3f * Animation.pulse(2.5f)), 3);
        ctx.fillGradient(sx, sy, sx + w, sy + h, Theme.alpha(0xE00B3558, a), Theme.alpha(0xE0061E34, a));
        AccentTheme.gradientBar(ctx, sx, sy + h - 1, w, 1, a * 0.95f);
        boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
        if (search.isEmpty()) {
            text(ctx, "Search modules...", sx + 6, sy + 5, Theme.TEXT_DIM, a);
            if (blink) text(ctx, "|", sx + 4, sy + 5, Theme.AQUA, a);
        } else {
            text(ctx, search + (blink ? "_" : ""), sx + 6, sy + 5, Theme.WHITE, a);
        }
    }

    private void renderFooter(DrawContext ctx, float a) {
        String msg;
        if (bindingModule != null) {
            msg = "Press a key for " + bindingModule.getName() + "  (ESC cancel, BACKSPACE clear)";
        } else if (notice != null && System.currentTimeMillis() < noticeUntil) {
            msg = notice;
        } else if (hoveredModule != null) {
            msg = hoveredModule.getName() + ": " + hoveredModule.getDescription();
        } else {
            msg = "LMB toggle  |  RMB settings & keybind  |  scroll long panels  |  type to search  |  F9 / ESC close";
        }
        int w = textRenderer.getWidth(msg);
        text(ctx, msg, (width - w) / 2, height - 14, Theme.SOFT, a);
    }

    private void text(DrawContext ctx, String s, int x, int y, int color, float a) {
        int c = Theme.alpha(color, a);
        if ((c >>> 24) < 8) return; // vanilla treats very low alpha text as opaque
        ctx.drawTextWithShadow(textRenderer, s, x, y, c);
    }

    private void textRight(DrawContext ctx, String s, int rightX, int y, int color, float a) {
        text(ctx, s, rightX - textRenderer.getWidth(s), y, color, a);
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (bindingModule != null) {
            bindingModule = null;
            return true;
        }
        for (int i = panels.size() - 1; i >= 0; i--) {
            Panel p = panels.get(i);
            if (p.mouseClicked(mx, my, button)) {
                panels.remove(i);
                panels.add(p);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (draggingPanel != null && button == 0) {
            draggingPanel.x = MathHelper.clamp((int) (mx - dragOffX), 0, Math.max(0, width - PANEL_W));
            draggingPanel.y = MathHelper.clamp((int) (my - dragOffY), 0, Math.max(0, height - HEADER_H));
            return true;
        }
        if (draggingSlider != null && button == 0) {
            updateSlider(mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0) {
            if (draggingPanel != null) saveLayout();
            draggingPanel = null;
            draggingSlider = null;
        }
        return super.mouseReleased(mx, my, button);
    }

    private void updateSlider(double mx) {
        if (draggingSlider == null || sliderW <= 0) return;
        double f = MathHelper.clamp((mx - sliderX) / sliderW, 0.0, 1.0);
        draggingSlider.set(draggingSlider.getMin() + f * (draggingSlider.getMax() - draggingSlider.getMin()));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (bindingModule != null) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
                moduleManager.bind(bindingModule, -1);
            } else if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
                if (keyCode == com.crystalhub.CrystalHubClient.OPEN_GUI_KEY) {
                    showNotice("F9 opens the GUI - choose another");
                } else {
                    ClientModule previous = moduleManager.owner(keyCode);
                    moduleManager.bind(bindingModule, keyCode);
                    if (previous != null && previous != bindingModule) {
                        showNotice("Key moved from " + previous.getName() + " to " + bindingModule.getName());
                    }
                }
            }
            bindingModule = null;
            config.save();
            return true;
        }
        if (keyCode == com.crystalhub.CrystalHubClient.OPEN_GUI_KEY) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (!search.isEmpty()) {
                search = "";
            } else {
                close();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (!search.isEmpty()) search = search.substring(0, search.length() - 1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (bindingModule != null) return true;
        if (chr >= 32 && chr != 127 && search.length() < 24) {
            search += chr;
            return true;
        }
        return false;
    }

    private void openAdvanced(ClientModule module) {
        if (client != null) client.setScreen(new ModuleSettingsScreen(module, moduleManager, config, this));
    }

    private void showNotice(String msg) {
        notice = msg;
        noticeUntil = System.currentTimeMillis() + 2500;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        for (int i = panels.size() - 1; i >= 0; i--) {
            Panel p = panels.get(i);
            if (p.contains(mx, my) && p.maxScroll() > 0) {
                p.scroll = MathHelper.clamp(p.scroll - (int) Math.signum(vertical) * 16, 0, p.maxScroll());
                return true;
            }
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    private boolean matches(ClientModule module) {
        if (search.isEmpty()) return true;
        String q = search.toLowerCase(Locale.ROOT);
        return module.getName().toLowerCase(Locale.ROOT).contains(q)
                || module.getDescription().toLowerCase(Locale.ROOT).contains(q);
    }

    // ------------------------------------------------------------------ panels

    private abstract class Panel {
        int x, y;
        int scroll;
        boolean placed;

        abstract String id();
        abstract String title();
        abstract int contentHeight();
        abstract boolean hasContent();
        abstract void renderContent(DrawContext ctx, int mx, int my, float a);
        abstract void clickContent(double mx, double my, int button);

        /** Content area is capped to the screen so long module lists (Block ESP) scroll instead of overflowing. */
        int visibleContentHeight() {
            int cap = Math.max(60, height - y - HEADER_H - 22);
            return Math.min(contentHeight(), cap);
        }

        int maxScroll() { return Math.max(0, contentHeight() - visibleContentHeight()); }

        int height() { return HEADER_H + visibleContentHeight(); }

        boolean contains(double mx, double my) {
            return mx >= x && mx < x + PANEL_W && my >= y && my < y + height();
        }

        void render(DrawContext ctx, int mx, int my, float a) {
            float pa = hasContent() ? a : a * 0.4f;
            ctx.fillGradient(x, y, x + PANEL_W, y + HEADER_H,
                    Theme.alpha(Theme.PANEL_HEADER_TOP, pa), Theme.alpha(Theme.PANEL_HEADER_BOTTOM, pa));
            AccentTheme.gradientBar(ctx, x, y + HEADER_H - 1, PANEL_W, 1, pa * 0.95f);
            text(ctx, title().toUpperCase(Locale.ROOT), x + 7, y + 6, Theme.WHITE, pa);
            if (hasContent()) {
                scroll = MathHelper.clamp(scroll, 0, maxScroll());
                int top = y + HEADER_H;
                ctx.enableScissor(x, top, x + PANEL_W, top + visibleContentHeight());
                boolean inside = mx >= x && mx < x + PANEL_W && my >= top && my < top + visibleContentHeight();
                renderContent(ctx, inside ? mx : -10000, inside ? my : -10000, a);
                ctx.disableScissor();
                if (maxScroll() > 0) {
                    int th = Math.max(8, visibleContentHeight() * visibleContentHeight() / contentHeight());
                    int ty = top + (visibleContentHeight() - th) * scroll / maxScroll();
                    ctx.fill(x + PANEL_W - 2, ty, x + PANEL_W, ty + th, Theme.alpha(Theme.CYAN, a * 0.75f));
                }
            }
        }

        boolean mouseClicked(double mx, double my, int button) {
            if (!contains(mx, my)) return false;
            if (my < y + HEADER_H) {
                if (button == 0) {
                    draggingPanel = this;
                    dragOffX = mx - x;
                    dragOffY = my - y;
                }
                return true;
            }
            clickContent(mx, my, button);
            return true;
        }
    }

    private final class CategoryPanel extends Panel {
        private final Category category;
        private final List<ModuleButton> buttons = new ArrayList<>();

        CategoryPanel(Category category) {
            this.category = category;
            for (ClientModule m : moduleManager.getByCategory(category)) buttons.add(new ModuleButton(m));
        }

        @Override String id() { return category.name(); }
        @Override String title() { return category.getDisplayName(); }

        private List<ModuleButton> visible() {
            List<ModuleButton> list = new ArrayList<>();
            for (ModuleButton b : buttons) if (matches(b.module)) list.add(b);
            return list;
        }

        @Override boolean hasContent() { return !visible().isEmpty(); }

        @Override
        int contentHeight() {
            int h = 0;
            for (ModuleButton b : visible()) h += b.height();
            return h;
        }

        @Override
        void renderContent(DrawContext ctx, int mx, int my, float a) {
            int cy = y + HEADER_H - scroll;
            for (ModuleButton b : visible()) {
                b.render(ctx, x, cy, PANEL_W, mx, my, a);
                cy += b.height();
            }
        }

        @Override
        void clickContent(double mx, double my, int button) {
            for (ModuleButton b : visible()) {
                if (b.mouseClicked(mx, my, button)) return;
            }
        }
    }

    // ------------------------------------------------------------------ module button

    private final class ModuleButton {
        final ClientModule module;
        boolean expanded;
        float hover, on, expand;
        final Map<Setting<?>, Float> sliderAnim = new HashMap<>();
        int rx, ry, rw;

        ModuleButton(ClientModule module) { this.module = module; }

        int settingsHeight() { return 2 + (module.getSettings().size() + 1 + (module.hasAdvancedScreen() ? 1 : 0)) * ROW_H; }

        int height() { return MOD_H + Math.round(settingsHeight() * expand); }

        void render(DrawContext ctx, int x, int y, int w, int mx, int my, float a) {
            rx = x;
            ry = y;
            rw = w;
            boolean hov = mx >= x && mx < x + w && my >= y && my < y + MOD_H;
            if (hov) hoveredModule = module;
            hover = Animation.approach(hover, hov ? 1f : 0f, dt, 16f);
            on = Animation.approach(on, module.isEnabled() ? 1f : 0f, dt, 12f);
            expand = Animation.approach(expand, expanded ? 1f : 0f, dt, 14f);

            float onE = Animation.smooth(on);
            float hovE = Animation.smooth(hover);
            int bg = Theme.lerp(Theme.MODULE_BG, Theme.MODULE_HOVER, hovE);
            bg = Theme.lerp(bg, Theme.MODULE_ON, onE * 0.85f);
            ctx.fill(x, y, x + w, y + MOD_H, Theme.alpha(bg, a));
            if (onE > 0.01f) {
                // soft cyan wash fading to the right + glowing accent edge
                AccentTheme.hFade(ctx, x, y, w, MOD_H, Theme.CYAN, a * onE * 0.20f);
                ctx.fill(x + 2, y, x + 4, y + MOD_H, Theme.alpha(Theme.CYAN, a * onE * 0.25f));
                ctx.fill(x, y, x + 2, y + MOD_H, Theme.alpha(Theme.CYAN, a * onE));
            }

            int tc = Theme.lerp(Theme.TEXT_DIM, Theme.WHITE, Math.max(onE, hovE * 0.6f));
            text(ctx, module.getName(), x + 7, y + 4, tc, a);

            // ON/OFF switch (cyan glow while enabled)
            int sx = x + w - 22, sy = y + 4;
            if (onE > 0.01f) {
                AccentTheme.glow(ctx, sx, sy, 16, 8, 0, Theme.CYAN, a * onE * (0.8f + 0.2f * Animation.pulse(3f)), 2);
            }
            ctx.fill(sx, sy, sx + 16, sy + 8, Theme.alpha(Theme.lerp(Theme.SWITCH_OFF, Theme.CYAN, onE), a));
            int kx = sx + 1 + Math.round(8 * onE);
            ctx.fill(kx, sy + 1, kx + 6, sy + 7, Theme.alpha(Theme.lerp(Theme.KNOB_OFF, Theme.KNOB_ON, onE), a));
            textRight(ctx, expanded ? "-" : "+", sx - 4, y + 4, Theme.TEXT_DIM, a);

            int full = settingsHeight();
            int visibleH = Math.round(full * expand);
            if (visibleH > 0) {
                int top = y + MOD_H;
                ctx.enableScissor(x, top, x + w, top + visibleH);
                ctx.fill(x, top, x + w, top + full, Theme.alpha(Theme.SETTING_BG, a));
                int rowY = top + 1;
                renderBindRow(ctx, x, rowY, w, mx, my, a);
                rowY += ROW_H;
                for (Setting<?> s : module.getSettings()) {
                    renderSettingRow(ctx, s, x, rowY, w, mx, my, a);
                    rowY += ROW_H;
                }
                if (module.hasAdvancedScreen()) renderAdvancedRow(ctx, x, rowY, w, mx, my, a);
                ctx.disableScissor();
            }
        }

        private void renderBindRow(DrawContext ctx, int x, int y, int w, int mx, int my, float a) {
            if (hit(mx, my, x, y, w)) ctx.fill(x, y, x + w, y + ROW_H, Theme.alpha(0x3022D3EE, a));
            text(ctx, "Keybind", x + 6, y + 3, Theme.TEXT, a);
            boolean listening = bindingModule == module;
            String label = listening ? "Press key..." : "[" + KeybindManager.keyName(module.getKey()) + "]";
            textRight(ctx, label, x + w - 5, y + 3, listening ? Theme.TURQUOISE : Theme.SOFT, a);
        }

        private void renderAdvancedRow(DrawContext ctx, int x, int y, int w, int mx, int my, float a) {
            if (hit(mx, my, x, y, w)) ctx.fill(x, y, x + w, y + ROW_H, Theme.alpha(0x2022D3EE, a));
            text(ctx, "Advanced GUI", x + 6, y + 3, Theme.TURQUOISE, a);
            textRight(ctx, ">", x + w - 5, y + 3, Theme.CYAN, a);
        }

        private void renderSettingRow(DrawContext ctx, Setting<?> s, int x, int y, int w, int mx, int my, float a) {
            if (hit(mx, my, x, y, w)) ctx.fill(x, y, x + w, y + ROW_H, Theme.alpha(0x2022D3EE, a));
            if (s instanceof BooleanSetting b) {
                text(ctx, b.getName(), x + 6, y + 3, Theme.TEXT, a);
                textRight(ctx, b.get() ? "ON" : "OFF", x + w - 5, y + 3, b.get() ? Theme.CYAN : Theme.TEXT_DIM, a);
            } else if (s instanceof NumberSetting n) {
                double range = n.getMax() - n.getMin();
                float target = range <= 0 ? 0f : (float) ((n.get() - n.getMin()) / range);
                float shown = Animation.approach(sliderAnim.getOrDefault(n, target), target, dt, 20f);
                sliderAnim.put(n, shown);
                int bx = x + 3, bw = w - 6;
                ctx.fill(bx, y + 1, bx + bw, y + ROW_H - 1, Theme.alpha(0xFF071A2C, a));
                AccentTheme.gradientBar(ctx, bx, y + 1, Math.round(bw * shown), ROW_H - 2, a * 0.85f,
                        Theme.OCEAN_MID, Theme.OCEAN_LIGHT);
                if (shown > 0.01f) {
                    ctx.fill(bx + Math.round(bw * shown) - 1, y + 1, bx + Math.round(bw * shown), y + ROW_H - 1,
                            Theme.alpha(Theme.AQUA, a * 0.9f));
                }
                text(ctx, n.getName(), x + 6, y + 3, Theme.WHITE, a);
                textRight(ctx, formatNumber(n), x + w - 5, y + 3, Theme.WHITE, a);
            } else if (s instanceof ModeSetting m) {
                text(ctx, m.getName(), x + 6, y + 3, Theme.TEXT, a);
                textRight(ctx, m.get(), x + w - 5, y + 3, Theme.AQUA, a);
            }
        }

        private String formatNumber(NumberSetting n) {
            double step = n.getStep();
            String fmt = step >= 1.0 ? "%.0f" : (step >= 0.1 ? "%.1f" : "%.2f");
            return String.format(Locale.ROOT, fmt, n.get());
        }

        private boolean hit(int mx, int my, int x, int y, int w) {
            return mx >= x && mx < x + w && my >= y && my < y + ROW_H;
        }

        boolean mouseClicked(double mx, double my, int button) {
            if (mx < rx || mx >= rx + rw) return false;
            if (my >= ry && my < ry + MOD_H) {
                if (button == 0) module.toggle();
                else if (button == 1) expanded = !expanded;
                return true;
            }
            if (expand > 0.6f && my >= ry + MOD_H && my < ry + height()) {
                int index = (int) ((my - (ry + MOD_H + 1)) / ROW_H);
                if (index == 0) {
                    if (button == 0) bindingModule = module;
                    else if (button == 1) { moduleManager.bind(module, -1); config.save(); }
                    return true;
                }
                int si = index - 1;
                List<Setting<?>> list = module.getSettings();
                if (si == list.size() && module.hasAdvancedScreen()) {
                    if (button == 0) openAdvanced(module);
                    return true;
                }
                if (si >= 0 && si < list.size()) {
                    Setting<?> s = list.get(si);
                    if (s instanceof BooleanSetting b && button == 0) {
                        b.toggle();
                    } else if (s instanceof NumberSetting n && button == 0) {
                        draggingSlider = n;
                        sliderX = rx + 3;
                        sliderW = rw - 6;
                        updateSlider(mx);
                    } else if (s instanceof ModeSetting m) {
                        if (button == 0) m.cycle(true);
                        else if (button == 1) m.cycle(false);
                    }
                }
                return true;
            }
            return false;
        }
    }
}
