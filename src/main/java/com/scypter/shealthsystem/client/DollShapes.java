package com.scypter.shealthsystem.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.body.BodyPart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

public final class DollShapes {
    public static final float UW = 120f, UH = 232f;

    static final float[][] BOX = new float[BodyPart.VALUES.length][];
    static {
        BOX[BodyPart.HEAD.ordinal()] = new float[]{45, 4, 75, 34};
        BOX[BodyPart.THORAX.ordinal()] = new float[]{36, 39, 84, 90};
        BOX[BodyPart.STOMACH.ordinal()] = new float[]{38, 95, 82, 122};
        BOX[BodyPart.RIGHT_ARM.ordinal()] = new float[]{11, 39, 32, 128};
        BOX[BodyPart.LEFT_ARM.ordinal()] = new float[]{88, 39, 109, 128};
        BOX[BodyPart.RIGHT_LEG.ordinal()] = new float[]{38, 127, 58, 231};
        BOX[BodyPart.LEFT_LEG.ordinal()] = new float[]{62, 127, 82, 231};
    }

    static float sdf(BodyPart p, float x, float y) {
        return switch (p) {
            case HEAD -> ellipse(x, y, 60, 19, 15, 15);
            case THORAX -> rbox(x, y, 36, 39, 84, 90, 5, 0);
            case STOMACH -> rbox(x, y, 38, 95, 82, 122, 4, 0);
            case RIGHT_ARM -> capsule(x, y, 24, 47, 19, 120, 7.5f, 7.5f);
            case LEFT_ARM -> capsule(x, y, 96, 47, 101, 120, 7.5f, 7.5f);
            case RIGHT_LEG -> rbox(x, y, 38, 127, 58, 231, 8, 0);
            case LEFT_LEG -> rbox(x, y, 62, 127, 82, 231, 8, 0);
        };
    }

    private static float ellipse(float x, float y, float cx, float cy, float rx, float ry) {
        return (float) (Math.hypot((x - cx) / rx, (y - cy) / ry) - 1) * Math.min(rx, ry);
    }

    private static float capsule(float x, float y, float ax, float ay, float bx, float by, float r0, float r1) {
        float dx = bx - ax, dy = by - ay;
        float t = Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy)));
        return (float) Math.hypot(x - ax - t * dx, y - ay - t * dy) - (r0 + (r1 - r0) * t);
    }

    private static float rbox(float x, float y, float x1, float y1, float x2, float y2, float r, float taper) {
        float t = Math.max(0, Math.min(1, (y - y1) / (y2 - y1)));
        float cx = (x1 + x2) / 2, hw = (x2 - x1) / 2 - taper * t - r, hh = (y2 - y1) / 2 - r;
        float qx = Math.abs(x - cx) - hw, qy = Math.abs(y - (y1 + y2) / 2) - hh;
        return (float) Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - r;
    }

    public record Baked(int pw, int ph, Identifier[] fill, Identifier[] outline) {}

    private static final Map<Long, Baked> CACHE = new HashMap<>();
    private static int counter;

    public static Baked get(int pw, int ph) {
        long key = ((long) pw << 32) | ph;
        Baked b = CACHE.get(key);
        if (b != null) return b;
        if (CACHE.size() > 6) clear();
        Identifier[] fill = new Identifier[BodyPart.VALUES.length], outline = new Identifier[BodyPart.VALUES.length];
        float upx = UW / pw;
        float ow = Math.max(1.0f, Math.min(2.2f, pw / 120f * 0.9f)) * upx;
        for (BodyPart p : BodyPart.VALUES) {
            NativeImage f = new NativeImage(pw, ph, true), o = new NativeImage(pw, ph, true);
            float[] box = BOX[p.ordinal()];
            int x0 = Math.max(0, (int) (box[0] / upx) - 2), x1 = Math.min(pw, (int) (box[2] / upx) + 3);
            int y0 = Math.max(0, (int) (box[1] / upx) - 2), y1 = Math.min(ph, (int) (box[3] / upx) + 3);
            for (int py = y0; py < y1; py++) {
                for (int px = x0; px < x1; px++) {
                    float cov = 0, ocov = 0, depth = 0;
                    for (int sy = 0; sy < 3; sy++)
                        for (int sx = 0; sx < 3; sx++) {
                            float ux = (px + (sx + 0.5f) / 3f) * upx, uy = (py + (sy + 0.5f) / 3f) * upx;
                            float d = sdf(p, ux, uy);
                            if (d <= 0) { cov++; depth += d; }
                            if (d <= 0 && d >= -ow) ocov++;
                        }
                    if (cov > 0) {
                        float avgDepth = -depth / cov;
                        float rim = Math.min(1f, avgDepth / 4f);
                        float vert = 1f - 0.12f * (py / (float) ph);
                        int shade = (int) (255 * vert * (0.80f + 0.20f * rim));
                        int a = Math.round(255 * cov / 9f);
                        f.setPixel(px, py, a << 24 | shade << 16 | shade << 8 | shade);
                    }
                    if (ocov > 0) o.setPixel(px, py, Math.round(255 * ocov / 9f) << 24 | 0xFFFFFF);
                }
            }
            fill[p.ordinal()] = register("doll_" + p.id, f);
            outline[p.ordinal()] = register("doll_" + p.id + "_o", o);
        }
        b = new Baked(pw, ph, fill, outline);
        CACHE.put(key, b);
        return b;
    }

    private static Identifier vignette;

    public static Identifier vignette() {
        if (vignette != null) return vignette;
        int n = 512;
        NativeImage img = new NativeImage(n, n, true);
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++) {
                float dx = (x + 0.5f) / n * 2 - 1, dy = (y + 0.5f) / n * 2 - 1;
                float r = (float) Math.sqrt(dx * dx + dy * dy);
                float t = Math.max(0, Math.min(1, (r - 0.30f) / 0.70f));
                float a = t * t * (3 - 2 * t);
                a = (float) Math.pow(a, 1.25);
                img.setPixel(x, y, Math.round(a * 255) << 24 | 0xFFFFFF);
            }
        Identifier id = SHealthSystem.id("dynamic/vignette");
        Minecraft.getInstance().getTextureManager().register(id, new LinearTexture(id::toString, img));
        vignette = id;
        return vignette;
    }

    private static Identifier register(String name, NativeImage img) {
        Identifier id = SHealthSystem.id("dynamic/" + name + "_" + (counter++));
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, img));
        return id;
    }

    public static void clear() {
        var tm = Minecraft.getInstance().getTextureManager();
        for (Baked b : CACHE.values()) {
            for (Identifier id : b.fill) tm.release(id);
            for (Identifier id : b.outline) tm.release(id);
        }
        CACHE.clear();
    }

    private DollShapes() {}
}
