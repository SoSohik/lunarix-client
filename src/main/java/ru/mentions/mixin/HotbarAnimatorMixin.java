package ru.mentions.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_2960;
import net.minecraft.class_329;
import net.minecraft.class_332;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ru.mentions.module.impl.render.HotbarAnimator;

@Environment(EnvType.CLIENT)
@Mixin({class_329.class})
public class HotbarAnimatorMixin {
   @Redirect(
      method = {"method_1766"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_332;->method_52706(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/class_2960;IIII)V"
      )}
   )
   private void hotbarAnimator$slide(class_332 context, RenderPipeline pipeline, class_2960 texture, int x, int y, int width, int height) {
      if (HotbarAnimator.isHotbarAnim() && texture != null && texture.toString().contains("hotbar_selection")) {
         HotbarAnimator.tickVisualSlot();
         float offset = HotbarAnimator.getSelectionOffsetX();
         if (offset != 0.0F) {
            x += Math.round(offset);
         }
      }

      context.method_52706(pipeline, texture, x, y, width, height);
   }
}
