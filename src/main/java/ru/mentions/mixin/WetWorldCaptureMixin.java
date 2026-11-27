package ru.mentions.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_4184;
import net.minecraft.class_761;
import net.minecraft.class_9779;
import net.minecraft.class_9922;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.mentions.utils.render.WetWorldPipeline;

@Environment(EnvType.CLIENT)
@Mixin({class_761.class})
public abstract class WetWorldCaptureMixin {
   @Inject(
      method = {"method_22710"},
      at = {@At("HEAD")},
      require = 0
   )
   private void lunarix$captureWet(
      class_9922 allocator,
      class_9779 tickCounter,
      boolean outline,
      class_4184 camera,
      Matrix4f view,
      Matrix4f projection,
      Matrix4f cull,
      GpuBufferSlice fog,
      Vector4f fogColor,
      boolean sky,
      CallbackInfo ci
   ) {
      WetWorldPipeline.capture(view, projection, fogColor);
   }

   @Inject(
      method = {"close"},
      at = {@At("HEAD")},
      require = 0
   )
   private void lunarix$closeWet(CallbackInfo ci) {
      WetWorldPipeline.close();
   }
}
