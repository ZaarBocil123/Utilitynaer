package com.utilitynaer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.utilitynaer.mixin.KeyBindingAccessor;
import com.utilitynaer.mixin.MinecraftClientAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.block.entity.TrappedChestBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class UtilityNaerClient implements ClientModInitializer {
    // ---- state ----
    public static boolean freecam = false;
    public static boolean chestEsp = false;
    public static boolean fastCrystal = false;
    public static boolean zooming = false;
    public static double zoomFactor = 4.0;

    public static double fx, fy, fz, pfx, pfy, pfz;
    public static float fyaw, fpitch;

    private record Target(BlockPos pos, int color) {}
    private static final List<Target> targets = new ArrayList<>();
    private static int scanTimer = 0;

    private static KeyBinding zoomKey, freecamKey, espKey, crystalKey;

    @Override
    public void onInitializeClient() {
        String cat = "category.utilitynaer";
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.utilitynaer.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, cat));
        freecamKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.utilitynaer.freecam", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, cat));
        espKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.utilitynaer.chestesp", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, cat));
        crystalKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.utilitynaer.fastcrystal", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, cat));

        ClientTickEvents.END_CLIENT_TICK.register(UtilityNaerClient::tick);
        WorldRenderEvents.LAST.register(ctx -> renderEsp(ctx.matrixStack(), ctx.camera().getPos()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            freecam = false;
            zooming = false;
            targets.clear();
        });
    }

    // ---- tick ----
    private static void tick(MinecraftClient c) {
        if (c.player == null || c.world == null) {
            freecam = false;
            zooming = false;
            return;
        }

        while (freecamKey.wasPressed()) {
            freecam = !freecam;
            if (freecam) {
                Vec3d p = c.gameRenderer.getCamera().getPos();
                fx = pfx = p.x;
                fy = pfy = p.y;
                fz = pfz = p.z;
                fyaw = c.player.getYaw();
                fpitch = c.player.getPitch();
            }
            msg(c, "Freecam", freecam);
        }
        while (espKey.wasPressed()) {
            chestEsp = !chestEsp;
            targets.clear();
            scanTimer = 0;
            msg(c, "Chest ESP", chestEsp);
        }
        while (crystalKey.wasPressed()) {
            fastCrystal = !fastCrystal;
            msg(c, "Fast Crystal", fastCrystal);
        }

        zooming = zoomKey.isPressed();

        if (freecam) moveFreecam(c);
        if (chestEsp && --scanTimer <= 0) {
            scanTimer = 10;
            scan(c);
        }
        if (fastCrystal) fastCrystalTick(c);
    }

    private static void msg(MinecraftClient c, String name, boolean on) {
        c.player.sendMessage(Text.literal("[UtilityNaer] " + name + ": " + (on ? "ON" : "OFF")), true);
    }

    // ---- freecam ----
    private static boolean down(MinecraftClient c, KeyBinding k) {
        InputUtil.Key key = ((KeyBindingAccessor) k).utilitynaer$getBoundKey();
        long window = c.getWindow().getHandle();
        if (key.getCategory() == InputUtil.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getCode()) == GLFW.GLFW_PRESS;
        }
        if (key.getCategory() == InputUtil.Type.KEYSYM) {
            return InputUtil.isKeyPressed(window, key.getCode());
        }
        return false;
    }

    private static void moveFreecam(MinecraftClient c) {
        GameOptions o = c.options;
        pfx = fx;
        pfy = fy;
        pfz = fz;

        double yaw = Math.toRadians(fyaw);
        double pitch = Math.toRadians(fpitch);
        double fwdX = -Math.sin(yaw) * Math.cos(pitch);
        double fwdY = -Math.sin(pitch);
        double fwdZ = Math.cos(yaw) * Math.cos(pitch);
        double leftX = Math.cos(yaw);
        double leftZ = Math.sin(yaw);

        double dx = 0, dy = 0, dz = 0;
        if (down(c, o.forwardKey)) { dx += fwdX; dy += fwdY; dz += fwdZ; }
        if (down(c, o.backKey))    { dx -= fwdX; dy -= fwdY; dz -= fwdZ; }
        if (down(c, o.leftKey))    { dx += leftX; dz += leftZ; }
        if (down(c, o.rightKey))   { dx -= leftX; dz -= leftZ; }
        if (down(c, o.jumpKey))    { dy += 1; }
        if (down(c, o.sneakKey))   { dy -= 1; }

        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len > 0) {
            double speed = down(c, o.sprintKey) ? 1.0 : 0.5;
            fx += dx / len * speed;
            fy += dy / len * speed;
            fz += dz / len * speed;
        }
    }

    // ---- fast crystal ----
    private static void fastCrystalTick(MinecraftClient c) {
        MinecraftClientAccessor acc = (MinecraftClientAccessor) c;
        if (c.player.getMainHandStack().isOf(Items.END_CRYSTAL)) {
            acc.utilitynaer$setItemUseCooldown(0);
        }
        HitResult hit = c.crosshairTarget;
        if (hit instanceof EntityHitResult ehr && ehr.getEntity() instanceof EndCrystalEntity) {
            acc.utilitynaer$setAttackCooldown(0);
        }
    }

    // ---- chest esp ----
    private static void scan(MinecraftClient c) {
        targets.clear();
        int r = Math.min(c.options.getViewDistance().getValue(), 12);
        ChunkPos pc = c.player.getChunkPos();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                Chunk ch = c.world.getChunk(pc.x + dx, pc.z + dz, ChunkStatus.FULL, false);
                if (ch == null) continue;
                for (BlockEntity be : new ArrayList<>(ch.getBlockEntities().values())) {
                    int color;
                    if (be instanceof TrappedChestBlockEntity) color = 0xFF3333;
                    else if (be instanceof ChestBlockEntity) color = 0xFFAA00;
                    else if (be instanceof EnderChestBlockEntity) color = 0xAA55FF;
                    else if (be instanceof BarrelBlockEntity) color = 0xC08040;
                    else if (be instanceof ShulkerBoxBlockEntity) color = 0xFF77FF;
                    else continue;
                    targets.add(new Target(be.getPos(), color));
                }
            }
        }
    }

    private static void renderEsp(MatrixStack ms, Vec3d cam) {
        if (!chestEsp || targets.isEmpty() || ms == null) return;
        Matrix4f mat = ms.peek().getPositionMatrix();

        BufferBuilder buf = Tessellator.getInstance().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        for (Target t : targets) {
            float x1 = (float) (t.pos().getX() - cam.x);
            float y1 = (float) (t.pos().getY() - cam.y);
            float z1 = (float) (t.pos().getZ() - cam.z);
            box(buf, mat, x1, y1, z1, x1 + 1, y1 + 1, z1 + 1, t.color());
        }

        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.lineWidth(2.0f);
        BufferRenderer.drawWithGlobalProgram(buf.end());
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static void line(BufferBuilder b, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, int r, int g, int bl) {
        b.vertex(m, x1, y1, z1).color(r, g, bl, 255);
        b.vertex(m, x2, y2, z2).color(r, g, bl, 255);
    }

    private static void box(BufferBuilder b, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, int rgb) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, bl = rgb & 255;
        // bottom
        line(b, m, x1, y1, z1, x2, y1, z1, r, g, bl);
        line(b, m, x2, y1, z1, x2, y1, z2, r, g, bl);
        line(b, m, x2, y1, z2, x1, y1, z2, r, g, bl);
        line(b, m, x1, y1, z2, x1, y1, z1, r, g, bl);
        // top
        line(b, m, x1, y2, z1, x2, y2, z1, r, g, bl);
        line(b, m, x2, y2, z1, x2, y2, z2, r, g, bl);
        line(b, m, x2, y2, z2, x1, y2, z2, r, g, bl);
        line(b, m, x1, y2, z2, x1, y2, z1, r, g, bl);
        // pillars
        line(b, m, x1, y1, z1, x1, y2, z1, r, g, bl);
        line(b, m, x2, y1, z1, x2, y2, z1, r, g, bl);
        line(b, m, x2, y1, z2, x2, y2, z2, r, g, bl);
        line(b, m, x1, y1, z2, x1, y2, z2, r, g, bl);
    }
}
