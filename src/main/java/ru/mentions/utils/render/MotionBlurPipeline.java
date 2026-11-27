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
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10789;
import net.minecraft.class_12137;
import net.minecraft.class_290;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public class MotionBlurPipeline {
   private static final class_2960 PIPELINE_ID = class_2960.method_60655("client", "pipeline/motion_blur");
   private static final class_2960 VERTEX_SHADER = class_2960.method_60655("client", "core/motion_blur");
   private static final class_2960 FRAGMENT_SHADER = class_2960.method_60655("client", "core/motion_blur");
   private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final RenderPipeline PIPELINE = RenderPipelineHelper.invokeMethod67887(
      RenderPipeline.builder(new Snippet[]{RenderPipelineHelper.getField60125()})
         .withLocation(PIPELINE_ID)
         .withVertexShader(VERTEX_SHADER)
         .withFragmentShader(FRAGMENT_SHADER)
         .withVertexFormat(class_290.field_60033, class_5596.field_27379)
         .withUniform("MotionBlurData", class_10789.field_60031)
         .withSampler("Sampler0")
         .withSampler("Sampler1")
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private GpuBuffer uniformBuffer;
   private GpuBuffer dummyVertexBuffer;
   private GpuTexture sceneTexture;
   private GpuTexture historyTexture;
   private GpuTextureView sceneTextureView;
   private GpuTextureView historyTextureView;
   private ByteBuffer dataBuffer;
   private int lastWidth;
   private int lastHeight;
   private boolean hasHistory;
   private boolean initialized;

   private void ensureInitialized() {
      if (!this.initialized) {
         this.dataBuffer = MemoryUtil.memAlloc(16);
         ByteBuffer dummyData = MemoryUtil.memAlloc(4);
         dummyData.putInt(0);
         dummyData.flip();
         this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:motion_blur_dummy_vertex", 32, dummyData);
         MemoryUtil.memFree(dummyData);
         this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:motion_blur_uniform", com.mojang.blaze3d.buffers.GpuBuffer.USAGE_UNIFORM | com.mojang.blaze3d.buffers.GpuBuffer.USAGE_COPY_DST, 16L);
         this.initialized = true;
      }
   }

   private void ensureTextures(int width, int height) {
      if (this.sceneTexture == null || width != this.lastWidth || height != this.lastHeight) {
         if (this.sceneTextureView != null) {
            this.sceneTextureView.close();
            this.sceneTextureView = null;
         }

         if (this.historyTextureView != null) {
            this.historyTextureView.close();
            this.historyTextureView = null;
         }

         if (this.sceneTexture != null) {
            this.sceneTexture.close();
            this.sceneTexture = null;
         }

         if (this.historyTexture != null) {
            this.historyTexture.close();
            this.historyTexture = null;
         }

         this.sceneTexture = RenderSystem.getDevice().createTexture(() -> "client:motion_blur_scene", 7, TextureFormat.RGBA8, width, height, 1, 1);
         this.sceneTextureView = RenderSystem.getDevice().createTextureView(this.sceneTexture);
         this.historyTexture = RenderSystem.getDevice().createTexture(() -> "client:motion_blur_history", 5, TextureFormat.RGBA8, width, height, 1, 1);
         this.historyTextureView = RenderSystem.getDevice().createTextureView(this.historyTexture);
         this.lastWidth = width;
         this.lastHeight = height;
         this.hasHistory = false;
      }
   }

   public void draw(float mix) {
      mix = Math.clamp(mix, 0.0F, 0.9F);
      if (mix <= 0.001F) {
         return;
      }

      class_310 client = class_310.method_1551();
      if (client != null && client.method_1522() != null && client.method_1522().method_30277() != null) {
         this.ensureInitialized();
         int width = client.method_1522().field_1482;
         int height = client.method_1522().field_1481;
         if (width > 0 && height > 0) {
            this.ensureTextures(width, height);
            DrawBatcher.flushPending();
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.copyTextureToTexture(client.method_1522().method_30277(), this.sceneTexture, 0, 0, 0, 0, 0, width, height);
            if (!this.hasHistory) {
               encoder.copyTextureToTexture(this.sceneTexture, this.historyTexture, 0, 0, 0, 0, 0, width, height);
               this.hasHistory = true;
            }

            this.dataBuffer.clear();
            this.dataBuffer.putFloat(mix);
            this.dataBuffer.putFloat(0.0F);
            this.dataBuffer.putFloat(0.0F);
            this.dataBuffer.putFloat(0.0F);
            this.dataBuffer.flip();
            encoder.writeToBuffer(this.uniformBuffer.slice(), this.dataBuffer);
            GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
               .method_71106(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
            class_12137 sampler = RenderSystem.getSamplerCache().method_75294(FilterMode.LINEAR);
            RenderPass renderPass = encoder.createRenderPass(
               () -> "client:motion_blur_pass",
               client.method_1522().method_71639(),
               OptionalInt.empty(),
               client.method_1522().method_71640(),
               OptionalDouble.empty()
            );

            try {
               renderPass.setPipeline(PIPELINE);
               renderPass.setVertexBuffer(0, this.dummyVertexBuffer);
               renderPass.bindTexture("Sampler0", this.sceneTextureView, sampler);
               renderPass.bindTexture("Sampler1", this.historyTextureView, sampler);
               RenderSystem.bindDefaultUniforms(renderPass);
               renderPass.setUniform("DynamicTransforms", dynamicTransforms);
               renderPass.setUniform("MotionBlurData", this.uniformBuffer);
               renderPass.draw(0, 6);
            } catch (Throwable var17) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable var16) {
                     var17.addSuppressed(var16);
                  }
               }

               throw var17;
            }

            if (renderPass != null) {
               renderPass.close();
            }

            encoder.copyTextureToTexture(client.method_1522().method_30277(), this.historyTexture, 0, 0, 0, 0, 0, width, height);
         }
      }
   }

   public void close() {
      if (this.sceneTextureView != null) {
         this.sceneTextureView.close();
         this.sceneTextureView = null;
      }

      if (this.historyTextureView != null) {
         this.historyTextureView.close();
         this.historyTextureView = null;
      }

      if (this.sceneTexture != null) {
         this.sceneTexture.close();
         this.sceneTexture = null;
      }

      if (this.historyTexture != null) {
         this.historyTexture.close();
         this.historyTexture = null;
      }

      if (this.uniformBuffer != null) {
         this.uniformBuffer.close();
         this.uniformBuffer = null;
      }

      if (this.dummyVertexBuffer != null) {
         this.dummyVertexBuffer.close();
         this.dummyVertexBuffer = null;
      }

      if (this.dataBuffer != null) {
         MemoryUtil.memFree(this.dataBuffer);
         this.dataBuffer = null;
      }

      this.lastWidth = 0;
      this.lastHeight = 0;
      this.hasHistory = false;
      this.initialized = false;
   }
}
