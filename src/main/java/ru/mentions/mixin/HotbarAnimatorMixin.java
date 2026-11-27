package ru.mentions.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_2960;
import net.minecraft.class_332;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.mentions.module.impl.render.HotbarAnimator;

@Environment(EnvType.CLIENT)
@Mixin({class_332.class})
public abstract class HotbarAnimatorMixin {
   @Unique
   private boolean hotbarAnimator$reentrant;

   @Shadow
   public abstract void method_52706(RenderPipeline pipeline, class_2960 texture, int x, int y, int width, int height);

   @Inject(
      method = {"method_52706(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/class_2960;IIII)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void hotbarAnimator$slide(RenderPipeline pipeline, class_2960 texture, int x, int y, int width, int height, CallbackInfo ci) {
      if (this.hotbarAnimator$reentrant) {
         return;
      }
      if (HotbarAnimator.isHotbarAnim() && texture != null && texture.toString().contains("hotbar_selection")) {
         HotbarAnimator.tickVisualSlot();
         float offset = HotbarAnimator.getSelectionOffsetX();
         int dx = Math.round(offset);
         if (dx != 0) {
            ci.cancel();
            this.hotbarAnimator$reentrant = true;
            try {
               this.method_52706(pipeline, texture, x + dx, y, width, height);
            } finally {
               this.hotbarAnimator$reentrant = false;
            }
         }
      }
   }
}
