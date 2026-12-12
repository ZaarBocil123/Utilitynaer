package com.crystalhub.hud;

import com.crystalhub.core.ClientModule;
import com.crystalhub.core.ModuleManager;
import com.crystalhub.event.EventManager;
import com.crystalhub.event.HudRenderEvent;
import com.crystalhub.gui.AccentTheme;
import com.crystalhub.gui.Animation;
import com.crystalhub.gui.Theme;
import com.crystalhub.modules.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HudRenderer {
    private final ModuleManager modules;
    private final MinecraftClient mc = MinecraftClient.getInstance();

    // FPS (measured here, no private game fields needed)
    private int frames;
    private long fpsWindowStart = System.currentTimeMillis();
    private int fps;

    // CPS
    private final Deque<Long> leftClicks = new ArrayDeque<>();
    private final Deque<Long> rightClicks = new ArrayDeque<>();
    private boolean lastLeft, lastRight;

    // Active-module list animation
    private final Map<ClientModule, Float> listAnim = new HashMap<>();
    private long lastNanos = System.nanoTime();

    public HudRenderer(EventManager events, ModuleManager modules) {
        this.modules = modules;
        events.subscribe(HudRenderEvent.class, this::render);
    }

    private void render(HudRenderEvent event) {
        long nowNanos = System.nanoTime();
        float dt = Math.min((nowNanos - lastNanos) / 1_000_000_000f, 0.1f);
        lastNanos = nowNanos;

        updateFps();
        pollClicks();

        HudModule hud = modules.get(HudModule.class);
        if (hud == null || !hud.isEnabled() || mc.options.hudHidden || mc.player == null) return;

        DrawContext ctx = event.context();
        TextRenderer tr = mc.textRenderer;
        int y = 4;

        if (hud.watermark.get()) {
            int w = tr.getWidth("Crystal Hub") + 12;
            ctx.fillGradient(4, y, 4 + w, y + 15, 0x900B3558, 0x90061A2E);
            AccentTheme.gradientBar(ctx, 4, y, w, 1, 1f);
            ctx.drawTextWithShadow(tr, "Crystal", 10, y + 4, Theme.WHITE);
            ctx.drawTextWithShadow(tr, "Hub", 10 + tr.getWidth("Crystal "), y + 4, Theme.CYAN);
            y += 18;
        }

        List<String[]> lines = new ArrayList<>();
        if (hud.fps.get()) lines.add(new String[]{"FPS", String.valueOf(fps)});
        if (hud.cps.get()) lines.add(new String[]{"CPS", countClicks(leftClicks) + " | " + countClicks(rightClicks)});
        if (hud.ping.get()) lines.add(new String[]{"Ping", pingText()});
        if (hud.coordinates.get()) {
            lines.add(new String[]{"XYZ", String.format(Locale.ROOT, "%.1f %.1f %.1f",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ())});
        }
        if (!lines.isEmpty()) {
            int maxW = 0;
            for (String[] l : lines) maxW = Math.max(maxW, tr.getWidth(l[0] + " " + l[1]));
            int boxH = lines.size() * 11 + 4;
            ctx.fillGradient(4, y, 4 + maxW + 12, y + boxH, 0x800A2540, 0x80061A2E);
            ctx.fillGradient(4, y, 5, y + boxH, Theme.CYAN, Theme.TURQUOISE);
            int ty = y + 3;
            for (String[] l : lines) {
                ctx.drawTextWithShadow(tr, l[0], 9, ty, Theme.AQUA);
                ctx.drawTextWithShadow(tr, l[1], 9 + tr.getWidth(l[0] + " "), ty, Theme.WHITE);
                ty += 11;
            }
        }

        if (hud.activeModules.get()) renderModuleList(ctx, tr, dt);
    }

    private void renderModuleList(DrawContext ctx, TextRenderer tr, float dt) {
        List<ClientModule> shown = new ArrayList<>();
        for (ClientModule m : modules.getAll()) {
            if (m instanceof HudModule) continue;
            float cur = listAnim.getOrDefault(m, 0f);
            cur = Animation.approach(cur, m.isEnabled() ? 1f : 0f, dt, 12f);
            listAnim.put(m, cur);
            if (cur > 0.01f) shown.add(m);
        }
        shown.sort(Comparator.comparingInt((ClientModule m) -> tr.getWidth(m.getName())).reversed());

        int screenW = mc.getWindow().getScaledWidth();
        int y = 4;
        for (ClientModule m : shown) {
            float p = listAnim.get(m);
            int w = tr.getWidth(m.getName()) + 10;
            int x = screenW - 4 - Math.round(w * p);
            ctx.fill(x, y, x + w, y + 12, Theme.alpha(0x90061A2E, p));
            ctx.fillGradient(x + w - 2, y, x + w, y + 12, Theme.alpha(Theme.CYAN, p), Theme.alpha(Theme.TURQUOISE, p));
            int color = Theme.alpha(Theme.AQUA, p);
            if ((color >>> 24) >= 8) ctx.drawTextWithShadow(tr, m.getName(), x + 4, y + 2, color);
            y += 13;
        }
    }

    private void updateFps() {
        frames++;
        long now = System.currentTimeMillis();
        if (now - fpsWindowStart >= 1000) {
            fps = (int) Math.round(frames * 1000.0 / (now - fpsWindowStart));
            frames = 0;
            fpsWindowStart = now;
        }
    }

    private void pollClicks() {
        if (mc.getWindow() == null) return;
        long handle = mc.getWindow().getHandle();
        long now = System.currentTimeMillis();
        boolean left = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean right = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        boolean inGame = mc.currentScreen == null;
        if (left && !lastLeft && inGame) leftClicks.addLast(now);
        if (right && !lastRight && inGame) rightClicks.addLast(now);
        lastLeft = left;
        lastRight = right;
        prune(leftClicks, now);
        prune(rightClicks, now);
    }

    private static void prune(Deque<Long> clicks, long now) {
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) clicks.removeFirst();
    }

    private static int countClicks(Deque<Long> clicks) { return clicks.size(); }

    private String pingText() {
        if (mc.isInSingleplayer()) return "Local";
        ClientPlayNetworkHandler handler = mc.getNetworkHandler();
        if (handler == null || mc.player == null) return "-";
        PlayerListEntry entry = handler.getPlayerListEntry(mc.player.getUuid());
        return entry == null ? "-" : entry.getLatency() + " ms";
    }
}
