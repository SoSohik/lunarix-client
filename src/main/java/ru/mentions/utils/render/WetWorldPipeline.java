package ru.mentions.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.class_5596;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10789;
import net.minecraft.class_10799;
import net.minecraft.class_12137;
import net.minecraft.class_243;
import net.minecraft.class_276;
import net.minecraft.class_290;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_6367;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import ru.mentions.module.impl.render.WetWorld;
import ru.mentions.window.DualWindowService;

@Environment(EnvType.CLIENT)
public final class WetWorldPipeline {
   private static final int UNIFORM_SIZE = 320;
   private static final RenderPipeline PIPELINE = RenderPipelineHelper.invokeMethod67887(
      RenderPipeline.builder(new Snippet[]{RenderPipelineHelper.getField60125()})
         .withLocation(class_2960.method_60655("client", "pipeline/wet_world"))
         .withVertexShader(class_2960.method_60655("client", "core/wet_world"))
         .withFragmentShader(class_2960.method_60655("client", "core/wet_world"))
         .withVertexFormat(class_290.field_60033, class_5596.field_27379)
         .withUniform("WetWorldParams", class_10789.field_60031)
         .withSampler("SceneTex")
         .withSampler("DepthTex")
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );

   private static final Matrix4f capturedProj = new Matrix4f();
   private static final Matrix4f capturedInvProj = new Matrix4f();
   private static final Matrix4f capturedViewRot = new Matrix4f();
   private static final Matrix4f capturedInvViewRot = new Matrix4f();
   private static final Vector4f capturedFogColor = new Vector4f(0.5F, 0.65F, 0.85F, 1.0F);
   private static boolean capturedThisFrame = false;

   private static GpuBuffer dummyVertexBuffer;
   private static GpuBuffer uniformBuffer;
   private static ByteBuffer uniformData;
   private static GpuTexture colorCopy;
   private static GpuTextureView colorCopyView;
   private static class_6367 depthCopy;
   private static int lastWidth = -1;
   private static int lastHeight = -1;
   private static final long START_NANOS = System.nanoTime();

   private WetWorldPipeline() {
   }

   public static void capture(Matrix4f view, Matrix4f projection, Vector4f fogColor) {
      if (view != null && projection != null) {
         capturedProj.set(projection);
         capturedInvProj.set(projection).invert();

         capturedViewRot.set(view);
         capturedViewRot.m30(0.0F);
         capturedViewRot.m31(0.0F);
         capturedViewRot.m32(0.0F);
         capturedInvViewRot.set(capturedViewRot).invert();

         if (fogColor != null) {
            capturedFogColor.set(fogColor);
         }

         capturedThisFrame = true;
      }
   }

   public static void apply() {
      if (!capturedThisFrame || DualWindowService.isCleanPass()) {
         return;
      }
      capturedThisFrame = false;

      WetWorld module = WetWorld.getInstance();
      if (module == null || !module.isEnabled()) {
         return;
      }

      class_310 mc = class_310.method_1551();
      if (mc == null || mc.field_1687 == null || mc.field_1724 == null) {
         return;
      }

      float rainGradient = mc.field_1687.method_8430(1.0F);
      float modeFactor = module.mode.is("Під час дощу") ? rainGradient : 1.0F;
      float wetness = module.wetness.getValue() * modeFactor;
      float puddles = module.puddles.getValue() * modeFactor;
      float reflStrength = module.reflectionStrength.getValue();
      if (wetness <= 0.001F && puddles <= 0.001F) {
         return;
      }

      class_276 fb = mc.method_1522();
      if (fb == null || fb.method_30277() == null || fb.method_30278() == null) {
         return;
      }

      int fbW = fb.field_1482;
      int fbH = fb.field_1481;
      if (fbW <= 0 || fbH <= 0 || !ensureBuffers()) {
         return;
      }

      ensureTextures(fbW, fbH);
      if (colorCopy == null || depthCopy == null || depthCopy.method_30278() == null) {
         return;
      }

      GpuTextureView depthView = depthCopy.method_71640();
      if (depthView == null) {
         return;
      }

      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
      encoder.copyTextureToTexture(fb.method_30277(), colorCopy, 0, 0, 0, 0, 0, fbW, fbH);
      encoder.copyTextureToTexture(fb.method_30278(), depthCopy.method_30278(), 0, 0, 0, 0, 0, fbW, fbH);

      class_243 camPos = mc.field_1773.method_19418().method_71156();
      float camX = (float)(camPos.field_1352 % 512.0);
      float camY = (float)camPos.field_1351;
      float camZ = (float)(camPos.field_1350 % 512.0);
      if (camX < 0.0F) camX += 512.0F;
      if (camZ < 0.0F) camZ += 512.0F;
      float timeSec = (float)((System.nanoTime() - START_NANOS) / 1.0E9);

      long dayTime = mc.field_1687.method_8532() % 24000L;
      float sunAngle = (float)dayTime / 24000.0F * (float)(Math.PI * 2.0);
      float sunX = (float)Math.cos(sunAngle);
      float sunY = (float)Math.sin(sunAngle);
      float daytime = Math.max(0.0F, Math.min(1.0F, sunY * 1.5F + 0.5F));

      float rippleAmount = module.ripples.getValue()
         ? (module.mode.is("Під час дощу") ? rainGradient : Math.max(rainGradient, 0.35F))
         : 0.0F;

      uniformData.clear();
      putMat4(uniformData, capturedInvProj);
      putMat4(uniformData, capturedProj);
      putMat4(uniformData, capturedViewRot);
      putMat4(uniformData, capturedInvViewRot);
      uniformData.putFloat(camX).putFloat(camY).putFloat(camZ).putFloat(timeSec);
      uniformData.putFloat(sunX).putFloat(Math.abs(sunY)).putFloat(0.2F).putFloat(daytime);
      uniformData.putFloat(capturedFogColor.x).putFloat(capturedFogColor.y).putFloat(capturedFogColor.z).putFloat(rippleAmount);
      uniformData.putFloat(wetness).putFloat(puddles).putFloat(reflStrength).putFloat(daytime);
      uniformData.flip();

      GpuBufferSlice slice = uniformBuffer.slice(0L, UNIFORM_SIZE);
      encoder.writeToBuffer(slice, uniformData);

      class_12137 linearSampler = RenderSystem.getSamplerCache().method_75294(FilterMode.LINEAR);
      class_12137 nearestSampler = RenderSystem.getSamplerCache().method_75294(FilterMode.NEAREST);

      try (RenderPass pass = encoder.createRenderPass(() -> "client:wet_world", fb.method_71639(), OptionalInt.empty())) {
         pass.setPipeline(PIPELINE);
         pass.setVertexBuffer(0, dummyVertexBuffer);
         pass.bindTexture("SceneTex", colorCopyView, linearSampler);
         pass.bindTexture("DepthTex", depthView, nearestSampler);
         pass.setUniform("WetWorldParams", slice);
         pass.draw(0, 6);
      } catch (Exception ignored) {
      }
   }

   private static void putMat4(ByteBuffer buf, Matrix4f m) {
      int pos = buf.position();
      m.get(pos, buf);
      buf.position(pos + 64);
   }

   private static boolean ensureBuffers() {
      if (dummyVertexBuffer != null && uniformBuffer != null && uniformData != null) {
         return true;
      }
      try {
         ByteBuffer dummy = MemoryUtil.memAlloc(4);
         dummy.putInt(0).flip();
         dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:wet_world_dummy_vertex", 32, dummy);
         MemoryUtil.memFree(dummy);
         uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:wet_world_uniform", 136, UNIFORM_SIZE);
         uniformData = MemoryUtil.memAlloc(UNIFORM_SIZE);
         return true;
      } catch (Exception e) {
         return false;
      }
   }

   private static void ensureTextures(int width, int height) {
      if (colorCopy == null || width != lastWidth || height != lastHeight) {
         if (colorCopyView != null) {
            colorCopyView.close();
            colorCopyView = null;
         }
         if (colorCopy != null) {
            colorCopy.close();
            colorCopy = null;
         }
         depthCopy = null;
         colorCopy = RenderSystem.getDevice().createTexture(() -> "client:wet_world_color", 5, TextureFormat.RGBA8, width, height, 1, 1);
         colorCopyView = RenderSystem.getDevice().createTextureView(colorCopy);
         depthCopy = new class_6367("client_wet_world_depth", width, height, true);
         lastWidth = width;
         lastHeight = height;
      }
   }

   public static void close() {
      capturedThisFrame = false;
      if (colorCopyView != null) {
         colorCopyView.close();
         colorCopyView = null;
      }
      if (colorCopy != null) {
         colorCopy.close();
         colorCopy = null;
      }
      depthCopy = null;
      if (uniformBuffer != null) {
         uniformBuffer.close();
         uniformBuffer = null;
      }
      if (dummyVertexBuffer != null) {
         dummyVertexBuffer.close();
         dummyVertexBuffer = null;
      }
      if (uniformData != null) {
         MemoryUtil.memFree(uniformData);
         uniformData = null;
      }
      lastWidth = -1;
      lastHeight = -1;
   }
}
