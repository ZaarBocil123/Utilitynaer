package com.crystalhub.modules;

import com.crystalhub.core.Category;
import com.crystalhub.core.ClientModule;
import com.crystalhub.core.setting.BooleanSetting;
import com.crystalhub.core.setting.ModeSetting;
import com.crystalhub.core.setting.NumberSetting;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Block ESP: highlights the selected block types through walls within a configurable radius.
 * Scanning is throttled and uses chunk-section palette checks to skip empty sections, results are
 * cached in primitive arrays, so rendering is just one batched draw call per frame.
 */
public class BlockEspModule extends ClientModule {
    private static final int MAX_HITS = 3000;
    private static final int SCAN_INTERVAL_TICKS = 20;

    /** One selectable block group in the settings. */
    private record Group(String label, int color, boolean defaultOn, Block... blocks) {}

    private static final List<Group> GROUPS = List.of(
            new Group("Diamond", 0x33E0FF, true, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE),
            new Group("Emerald", 0x2BE35A, true, Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE),
            new Group("Gold", 0xFFD52E, true, Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.NETHER_GOLD_ORE),
            new Group("Iron", 0xE0B79A, false, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE),
            new Group("Coal", 0x4A4A4A, false, Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE),
            new Group("Copper", 0xE07B3C, false, Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE),
            new Group("Redstone", 0xFF2A2A, false, Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE),
            new Group("Lapis", 0x2F4FFF, false, Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE),
            new Group("Quartz", 0xF2EBDD, false, Blocks.NETHER_QUARTZ_ORE),
            new Group("Ancient Debris", 0x8C4A2F, true, Blocks.ANCIENT_DEBRIS),
            new Group("Spawner", 0xB02CFF, false, Blocks.SPAWNER),
            new Group("Chest", 0xFFA81F, false, Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL),
            new Group("Ender Chest", 0x8A2BE2, false, Blocks.ENDER_CHEST),
            new Group("Obsidian", 0x3B1E6B, false, Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN)
    );

    private final Map<Group, BooleanSetting> groupSettings = new HashMap<>();
    private final ModeSetting colorMode = add(new ModeSetting("Color Mode", "Custom", "Custom", "Per Block"));
    private final NumberSetting red = add(new NumberSetting("Red", 0, 0, 255, 1));
    private final NumberSetting green = add(new NumberSetting("Green", 255, 0, 255, 1));
    private final NumberSetting blue = add(new NumberSetting("Blue", 255, 0, 255, 1));
    private final NumberSetting fillAlpha = add(new NumberSetting("Fill Opacity", 0.25, 0.05, 1.0, 0.05));
    private final ModeSetting style = add(new ModeSetting("Style", "Both", "Outline", "Filled", "Both"));
    private final NumberSetting radius = add(new NumberSetting("Radius", 24, 4, 64, 1));

    /** Immutable result of one scan. */
    private record Snapshot(long[] pos, int[] color, int count) {}

    private static final Snapshot EMPTY = new Snapshot(new long[0], new int[0], 0);

    private volatile Map<Block, Integer> targets = Map.of();
    private volatile Snapshot snapshot = EMPTY;
    private int scanTimer;
    private volatile boolean dirty = true;

    public BlockEspModule() {
        super("Block ESP", "Highlights chosen blocks through walls.", Category.RENDER, -1);
        // Block selection toggles come first so they are the first thing in the settings menu.
        for (Group g : GROUPS) {
            BooleanSetting s = new BooleanSetting(g.label(), g.defaultOn());
            s.onChange(this::markDirty);
            groupSettings.put(g, add(s));
        }
        colorMode.onChange(this::markDirty);
        radius.onChange(this::markDirty);
        rebuildTargets();
    }

    private void markDirty() {
        dirty = true;
    }

    @Override
    protected boolean canEnable() { return mc.world != null && mc.player != null; }

    @Override
    protected void onEnable() {
        scanTimer = 0;
        dirty = true;
    }

    @Override
    protected void onDisable() {
        snapshot = EMPTY;
    }

    @Override
    public void onTick() {
        if (mc.world == null || mc.player == null) {
            setEnabled(false);
            return;
        }
        if (dirty) {
            dirty = false;
            rebuildTargets();
            scanTimer = 0;
        }
        if (scanTimer-- <= 0) {
            scanTimer = SCAN_INTERVAL_TICKS;
            scan();
        }
    }

    private void rebuildTargets() {
        Map<Block, Integer> map = new HashMap<>();
        for (Group g : GROUPS) {
            if (!groupSettings.get(g).get()) continue;
            for (Block b : g.blocks()) map.put(b, g.color());
        }
        targets = Map.copyOf(map);
    }

    private int customColor() {
        return (red.getInt() << 16) | (green.getInt() << 8) | blue.getInt();
    }

    private void scan() {
        Map<Block, Integer> wanted = targets;
        if (wanted.isEmpty() || mc.world == null || mc.player == null) {
            snapshot = EMPTY;
            return;
        }
        boolean perBlock = colorMode.is("Per Block");
        int custom = customColor();
        int r = radius.getInt();
        long r2 = (long) r * r;
        BlockPos center = mc.player.getBlockPos();
        int cxp = center.getX(), cyp = center.getY(), czp = center.getZ();
        int minY = Math.max(mc.world.getBottomY(), cyp - r);
        int maxY = Math.min(mc.world.getBottomY() + mc.world.getHeight() - 1, cyp + r);

        Predicate<BlockState> pred = s -> wanted.containsKey(s.getBlock());
        List<Long> positions = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();

        int minCX = (cxp - r) >> 4, maxCX = (cxp + r) >> 4;
        int minCZ = (czp - r) >> 4, maxCZ = (czp + r) >> 4;

        outer:
        for (int cx = minCX; cx <= maxCX; cx++) {
            for (int cz = minCZ; cz <= maxCZ; cz++) {
                Chunk chunk = mc.world.getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                ChunkSection[] sections = chunk.getSectionArray();
                for (int i = 0; i < sections.length; i++) {
                    ChunkSection section = sections[i];
                    if (section == null || section.isEmpty() || !section.hasAny(pred)) continue;
                    int baseY = (chunk.getBottomSectionCoord() + i) << 4;
                    if (baseY + 15 < minY || baseY > maxY) continue;
                    for (int ly = 0; ly < 16; ly++) {
                        int wy = baseY + ly;
                        if (wy < minY || wy > maxY) continue;
                        for (int lz = 0; lz < 16; lz++) {
                            for (int lx = 0; lx < 16; lx++) {
                                BlockState state = section.getBlockState(lx, ly, lz);
                                Integer col = wanted.get(state.getBlock());
                                if (col == null) continue;
                                int wx = (cx << 4) + lx, wz = (cz << 4) + lz;
                                long dx = wx - cxp, dy = wy - cyp, dz = wz - czp;
                                if (dx * dx + dy * dy + dz * dz > r2) continue;
                                positions.add(BlockPos.asLong(wx, wy, wz));
                                colors.add(perBlock ? col : custom);
                                if (positions.size() >= MAX_HITS) break outer;
                            }
                        }
                    }
                }
            }
        }

        int n = positions.size();
        long[] p = new long[n];
        int[] c = new int[n];
        for (int i = 0; i < n; i++) {
            p[i] = positions.get(i);
            c[i] = colors.get(i);
        }
        snapshot = new Snapshot(p, c, n);
    }

    /** Called from WorldRenderEvents.AFTER_TRANSLUCENT. */
    public void render(WorldRenderContext context) {
        Snapshot snap = snapshot;
        if (snap.count() == 0) return;
        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d cam = context.camera().getPos();

        boolean filled = !style.is("Outline");
        boolean outline = !style.is("Filled");
        int fillA = Math.round(fillAlpha.getFloat() * 255f);

        matrices.push();
        matrices.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = matrices.peek().getPositionMatrix();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        Tessellator tess = Tessellator.getInstance();
        if (filled) {
            BufferBuilder buf = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            for (int i = 0; i < snap.count(); i++) {
                BlockPos pos = BlockPos.fromLong(snap.pos()[i]);
                int col = snap.color()[i];
                addFilledBox(buf, m, pos.getX(), pos.getY(), pos.getZ(),
                        (col >> 16) & 255, (col >> 8) & 255, col & 255, fillA);
            }
            BufferRenderer.drawWithGlobalProgram(buf.end());
        }
        if (outline) {
            BufferBuilder buf = tess.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
            for (int i = 0; i < snap.count(); i++) {
                BlockPos pos = BlockPos.fromLong(snap.pos()[i]);
                int col = snap.color()[i];
                addOutline(buf, m, pos.getX(), pos.getY(), pos.getZ(),
                        (col >> 16) & 255, (col >> 8) & 255, col & 255, 255);
            }
            BufferRenderer.drawWithGlobalProgram(buf.end());
        }

        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        matrices.pop();
    }

    private static void v(BufferBuilder b, Matrix4f m, float x, float y, float z, int r, int g, int bl, int a) {
        b.vertex(m, x, y, z).color(r, g, bl, a);
    }

    private static void addFilledBox(BufferBuilder b, Matrix4f m, int bx, int by, int bz, int r, int g, int bl, int a) {
        float x0 = bx, y0 = by, z0 = bz, x1 = bx + 1f, y1 = by + 1f, z1 = bz + 1f;
        // bottom
        v(b, m, x0, y0, z0, r, g, bl, a); v(b, m, x1, y0, z0, r, g, bl, a);
        v(b, m, x1, y0, z1, r, g, bl, a); v(b, m, x0, y0, z1, r, g, bl, a);
        // top
        v(b, m, x0, y1, z0, r, g, bl, a); v(b, m, x0, y1, z1, r, g, bl, a);
        v(b, m, x1, y1, z1, r, g, bl, a); v(b, m, x1, y1, z0, r, g, bl, a);
        // north
        v(b, m, x0, y0, z0, r, g, bl, a); v(b, m, x0, y1, z0, r, g, bl, a);
        v(b, m, x1, y1, z0, r, g, bl, a); v(b, m, x1, y0, z0, r, g, bl, a);
        // south
        v(b, m, x0, y0, z1, r, g, bl, a); v(b, m, x1, y0, z1, r, g, bl, a);
        v(b, m, x1, y1, z1, r, g, bl, a); v(b, m, x0, y1, z1, r, g, bl, a);
        // west
        v(b, m, x0, y0, z0, r, g, bl, a); v(b, m, x0, y0, z1, r, g, bl, a);
        v(b, m, x0, y1, z1, r, g, bl, a); v(b, m, x0, y1, z0, r, g, bl, a);
        // east
        v(b, m, x1, y0, z0, r, g, bl, a); v(b, m, x1, y1, z0, r, g, bl, a);
        v(b, m, x1, y1, z1, r, g, bl, a); v(b, m, x1, y0, z1, r, g, bl, a);
    }

    private static void line(BufferBuilder b, Matrix4f m, float x0, float y0, float z0,
                             float x1, float y1, float z1, int r, int g, int bl, int a) {
        v(b, m, x0, y0, z0, r, g, bl, a);
        v(b, m, x1, y1, z1, r, g, bl, a);
    }

    private static void addOutline(BufferBuilder b, Matrix4f m, int bx, int by, int bz, int r, int g, int bl, int a) {
        float x0 = bx, y0 = by, z0 = bz, x1 = bx + 1f, y1 = by + 1f, z1 = bz + 1f;
        line(b, m, x0, y0, z0, x1, y0, z0, r, g, bl, a); line(b, m, x1, y0, z0, x1, y0, z1, r, g, bl, a);
        line(b, m, x1, y0, z1, x0, y0, z1, r, g, bl, a); line(b, m, x0, y0, z1, x0, y0, z0, r, g, bl, a);
        line(b, m, x0, y1, z0, x1, y1, z0, r, g, bl, a); line(b, m, x1, y1, z0, x1, y1, z1, r, g, bl, a);
        line(b, m, x1, y1, z1, x0, y1, z1, r, g, bl, a); line(b, m, x0, y1, z1, x0, y1, z0, r, g, bl, a);
        line(b, m, x0, y0, z0, x0, y1, z0, r, g, bl, a); line(b, m, x1, y0, z0, x1, y1, z0, r, g, bl, a);
        line(b, m, x1, y0, z1, x1, y1, z1, r, g, bl, a); line(b, m, x0, y0, z1, x0, y1, z1, r, g, bl, a);
    }
}
