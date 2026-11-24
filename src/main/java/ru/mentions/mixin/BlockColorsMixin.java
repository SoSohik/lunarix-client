package ru.mentions.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1920;
import net.minecraft.class_2338;
import net.minecraft.class_2680;
import net.minecraft.class_324;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.mentions.module.impl.render.WorldTweaks;

@Environment(EnvType.CLIENT)
@Mixin({class_324.class})
public abstract class BlockColorsMixin {
   @Inject(
      method = {"method_1697"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void lunarix$applyWorldColor(class_2680 state, class_1920 world, class_2338 pos, int tintIndex, CallbackInfoReturnable<Integer> cir) {
      if (WorldTweaks.isWorldColorEnabled()) {
         int color = cir.getReturnValue();
         if (color != 0) {
            int tint = WorldTweaks.getWorldColor();
            int alpha = color >>> 24;
            int r = Math.min(255, ((color >> 16 & 0xFF) * (tint >> 16 & 0xFF)) / 255);
            int g = Math.min(255, ((color >> 8 & 0xFF) * (tint >> 8 & 0xFF)) / 255);
            int b = Math.min(255, ((color & 0xFF) * (tint & 0xFF)) / 255);
            cir.setReturnValue(alpha << 24 | r << 16 | g << 8 | b);
         }
      }
   }
}
