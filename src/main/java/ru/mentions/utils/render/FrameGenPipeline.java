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
import net.minecraft.class_276;
import net.minecraft.class_290;
import net.minecraft.class_2960;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

/**
 * Rotation-only reprojection of the last real frame onto the main framebuffer.
 * Owns its GPU resources; {@link #close()} releases them and is safe to call repeatedly.
 */
@Environment(EnvType.CLIENT)
public class FrameGenPipeline {
   private static final int UNIFORM_BYTES = 32;
   private static final class_2960 PIPELINE_ID = class_2960.method_60655("client", "pipeline/frame_gen");
   private static final class_2960 SHADER = class_2960.method_60655("client", "core/frame_gen");
   private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final RenderPipeline PIPELINE = RenderPipelineHelper.invokeMethod67887(
      RenderPipeline.builder(new Snippet[]{RenderPipelineHelper.getField60125()})
         .withLocation(PIPELINE_ID)
         .withVertexShader(SHADER)
         .withFragmentShader(SHADER)
         .withVertexFormat(class_290.field_60033, class_5596.field_27379)
         .withUniform("FrameGenData", class_10789.field_60031)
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
   private GpuTextureView sceneTextureView;
   /** World-only snapshot (after world + hand, before HUD); used to keep the HUD static. */
   private GpuTexture worldTexture;
   private GpuTextureView worldTextureView;
   private boolean useWorld;
   private ByteBuffer dataBuffer;
   private int width;
   private int height;
   private boolean initialized;

   private void ensureInitialized() {
      if (this.initialized) {
         return;
      }

      this.dataBuffer = MemoryUtil.memAlloc(UNIFORM_BYTES);
      ByteBuffer dummy = MemoryUtil.memAlloc(4);
      dummy.putInt(0);
      dummy.flip();
      this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:frame_gen_dummy_vertex", 32, dummy);
      MemoryUtil.memFree(dummy);
      this.uniformBuffer = RenderSystem.getDevice()
         .createBuffer(() -> "client:frame_gen_uniform", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, (long)UNIFORM_BYTES);
      this.initialized = true;
   }

   private void ensureTexture(int w, int h) {
      if (this.sceneTexture != null && w == this.width && h == this.height) {
         return;
      }

      this.closeTexture();
      this.sceneTexture = RenderSystem.getDevice().createTexture(() -> "client:frame_gen_scene", 7, TextureFormat.RGBA8, w, h, 1, 1);
      this.sceneTextureView = RenderSystem.getDevice().createTextureView(this.sceneTexture);
      this.worldTexture = RenderSystem.getDevice().createTexture(() -> "client:frame_gen_world", 7, TextureFormat.RGBA8, w, h, 1, 1);
      this.worldTextureView = RenderSystem.getDevice().createTextureView(this.worldTexture);
      this.useWorld = false;
      this.width = w;
      this.height = h;
   }

   /**
    * Snapshots the world-only image (call at the end of renderWorld, before the HUD is drawn).
    * Must be followed by {@link #capture} in the same frame; the size is shared with the scene texture.
    */
   public void captureWorld(class_276 target) {
      this.ensureInitialized();
      this.ensureTexture(target.field_1482, target.field_1481);
      DrawBatcher.flushPending();
      RenderSystem.getDevice()
         .createCommandEncoder()
         .copyTextureToTexture(target.method_30277(), this.worldTexture, 0, 0, 0, 0, 0, this.width, this.height);
   }

   /** Whether the next {@link #warp} should use the world snapshot + HUD mask. */
   public void setUseWorld(boolean useWorld) {
      this.useWorld = useWorld && this.worldTextureView != null;
   }

   /** Snapshots the target's colour attachment; call once per real frame. */
   public void capture(class_276 target) {
      this.ensureInitialized();
      this.ensureTexture(target.field_1482, target.field_1481);
      DrawBatcher.flushPending();
      RenderSystem.getDevice()
         .createCommandEncoder()
         .copyTextureToTexture(target.method_30277(), this.sceneTexture, 0, 0, 0, 0, 0, this.width, this.height);
   }

   /**
    * Draws the snapshot into {@code target} as seen from a rotated camera.
    * Angles are radians in Minecraft convention; see frame_gen.fsh for how they combine.
    */
   public void warp(class_276 target, float tanHalfFov, float aspect, float yawDiff, float negNewPitch, float oldPitch) {
      if (this.sceneTexture == null) {
         throw new IllegalStateException("warp() called before capture()");
      }

      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
      this.dataBuffer.clear();
      this.dataBuffer.putFloat(tanHalfFov).putFloat(aspect).putFloat(yawDiff).putFloat(negNewPitch);
      // b.y = 1 -> keep pixels that differ between final and world snapshot (HUD) static; b.z = diff threshold
      this.dataBuffer.putFloat(oldPitch).putFloat(this.useWorld ? 1.0F : 0.0F).putFloat(3.0F / 255.0F).putFloat(0.0F);
      this.dataBuffer.flip();
      encoder.writeToBuffer(this.uniformBuffer.slice(), this.dataBuffer);
      GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
         .method_71106(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
      class_12137 sampler = RenderSystem.getSamplerCache().method_75294(FilterMode.LINEAR);
      try (RenderPass pass = encoder.createRenderPass(
         () -> "client:frame_gen_pass", target.method_71639(), OptionalInt.empty(), target.method_71640(), OptionalDouble.empty()
      )) {
         pass.setPipeline(PIPELINE);
         pass.setVertexBuffer(0, this.dummyVertexBuffer);
         pass.bindTexture("Sampler0", this.sceneTextureView, sampler);
         pass.bindTexture("Sampler1", this.useWorld ? this.worldTextureView : this.sceneTextureView, sampler);
         RenderSystem.bindDefaultUniforms(pass);
         pass.setUniform("DynamicTransforms", dynamicTransforms);
         pass.setUniform("FrameGenData", this.uniformBuffer);
         pass.draw(0, 6);
      }
   }

   private void closeTexture() {
      if (this.sceneTextureView != null) {
         this.sceneTextureView.close();
         this.sceneTextureView = null;
      }

      if (this.sceneTexture != null) {
         this.sceneTexture.close();
         this.sceneTexture = null;
      }

      if (this.worldTextureView != null) {
         this.worldTextureView.close();
         this.worldTextureView = null;
      }

      if (this.worldTexture != null) {
         this.worldTexture.close();
         this.worldTexture = null;
      }

      this.useWorld = false;

      this.width = 0;
      this.height = 0;
   }

   public void close() {
      this.closeTexture();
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

      this.initialized = false;
   }
}
