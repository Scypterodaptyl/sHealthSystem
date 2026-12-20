package com.scypter.shealthsystem.client;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.systems.RenderSystem;
import com.scypter.shealthsystem.SHealthSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

public final class BodyShader {
    private static final Logger LOG = LoggerFactory.getLogger("shealthsystem/shader");
    private static final Identifier ID = SHealthSystem.id("body_fx");
    private static final String BLOCK = "BodyFx";
    private static final int SIZE = 80;

    private static final CrossFrameResourcePool POOL = new CrossFrameResourcePool(3);
    private static PostChain patched;
    private static GpuBuffer buffer;
    private static boolean broken;

    public static boolean apply(float[] fx) {
        if (broken) return false;
        Minecraft mc = Minecraft.getInstance();
        try {
            PostChain chain = mc.getShaderManager().getPostChain(ID, LevelTargetBundle.MAIN_TARGETS);
            if (chain == null) return false;
            if (chain != patched) patch(chain);
            try (MemoryStack stack = MemoryStack.stackPush()) {
                Std140Builder b = Std140Builder.onStack(stack, SIZE);
                for (int i = 0; i < 20; i += 4) b.putVec4(fx[i], fx[i + 1], fx[i + 2], fx[i + 3]);
                RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), b.get());
            }
            chain.process(mc.getMainRenderTarget(), POOL);
            POOL.endFrame();
            return true;
        } catch (Throwable e) {
            LOG.error("Body effects shader disabled, falling back to GUI overlays", e);
            broken = true;
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private static void patch(PostChain chain) throws ReflectiveOperationException {
        Field passesF = PostChain.class.getDeclaredField("passes");
        passesF.setAccessible(true);
        Field uniformsF = PostPass.class.getDeclaredField("customUniforms");
        uniformsF.setAccessible(true);
        if (buffer == null || buffer.isClosed())
            buffer = RenderSystem.getDevice().createBuffer(() -> "shealthsystem BodyFx", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SIZE);
        boolean found = false;
        for (PostPass pass : (List<PostPass>) passesF.get(chain)) {
            Map<String, GpuBuffer> map = (Map<String, GpuBuffer>) uniformsF.get(pass);
            GpuBuffer old = map.get(BLOCK);
            if (old != null && old != buffer) {
                map.put(BLOCK, buffer);
                old.close();
                found = true;
            }
        }
        if (!found) throw new IllegalStateException("BodyFx uniform block not found");
        patched = chain;
    }

    private BodyShader() {}
}
