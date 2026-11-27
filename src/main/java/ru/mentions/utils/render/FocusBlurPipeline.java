package ru.mentions.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.class_5596;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10789;
import net.minecraft.class_10799;
import net.minecraft.class_12137;
import net.minecraft.class_276;
import net.minecraft.class_290;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public final class FocusBlurPipeline {
   private static final int UNIFORM_SIZE = 16;
   private static final RenderPipeline PIPELINE = RenderPipelineHelper.invokeMethod67887(
      RenderPipeline.builder(new Snippet[]{RenderPipelineHelper.getField60125()})
         .withLocation(class_2960.method_60655("client", "pipeline/focus_blur"))
         .withVertexShader(class_2960.method_60655("client", "core/focus_blur"))
         .withFragmentShader(class_2960.method_60655("client", "core/focus_blur"))
         .withVertexFormat(class_290.field_60033, class_5596.field_27379)
         .withUniform("FocusData", class_10789.field_60031)
         .withSampler("BlurTex")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );

   private static GpuBuffer dummyVertexBuffer;
   private static GpuBuffer uniformBuffer;
   private static ByteBuffer uniformData;

   private FocusBlurPipeline() {
   }

   public static void draw(float focusRadius, float blend, float strength) {
      if (blend <= 0.002F || strength <= 0.002F) {
         return;
      }

      ScreenBlur.markUsed();
      if (!ScreenBlur.isReady()) {
         return;
      }

      GpuTextureView blurredView = ScreenBlur.getBlurredView();
      class_310 mc = class_310.method_1551();
      if (blurredView == null || mc == null || mc.method_1522() == null) {
         return;
      }

      class_276 fb = mc.method_1522();
      if (fb.field_1482 <= 0 || fb.field_1481 <= 0 || fb.method_71639() == null || !ensureBuffers()) {
         return;
      }

      float aspect = (float)fb.field_1482 / (float)fb.field_1481;
      uniformData.clear();
      uniformData.putFloat(focusRadius).putFloat(blend).putFloat(aspect).putFloat(strength);
      uniformData.flip();

      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
      GpuBufferSlice slice = uniformBuffer.slice(0L, UNIFORM_SIZE);
      encoder.writeToBuffer(slice, uniformData);

      class_12137 sampler = RenderSystem.getSamplerCache().method_75294(FilterMode.LINEAR);
      try (RenderPass pass = encoder.createRenderPass(() -> "client:focus_blur", fb.method_71639(), OptionalInt.empty())) {
         pass.setPipeline(PIPELINE);
         pass.setVertexBuffer(0, dummyVertexBuffer);
         pass.bindTexture("BlurTex", blurredView, sampler);
         pass.setUniform("FocusData", slice);
         pass.draw(0, 6);
      } catch (Exception ignored) {
      }
   }

   private static boolean ensureBuffers() {
      if (dummyVertexBuffer != null && uniformBuffer != null && uniformData != null) {
         return true;
      }
      try {
         ByteBuffer dummy = MemoryUtil.memAlloc(4);
         dummy.putInt(0).flip();
         dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:focus_blur_dummy_vertex", 32, dummy);
         MemoryUtil.memFree(dummy);
         uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:focus_blur_uniform", 136, UNIFORM_SIZE);
         uniformData = MemoryUtil.memAlloc(UNIFORM_SIZE);
         return true;
      } catch (Exception e) {
         return false;
      }
   }

   public static void close() {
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
   }
}
