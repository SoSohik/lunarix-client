package ru.mentions.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10186;
import net.minecraft.class_10197;
import net.minecraft.class_1058;
import net.minecraft.class_11659;
import net.minecraft.class_11683;
import net.minecraft.class_1799;
import net.minecraft.class_1921;
import net.minecraft.class_2960;
import net.minecraft.class_3879;
import net.minecraft.class_4587;
import net.minecraft.class_5321;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.mentions.module.impl.render.HitColor;
import ru.mentions.utils.render.HitColorFades;
import ru.mentions.window.DualWindowService;

@Environment(EnvType.CLIENT)
@Mixin({class_10197.class})
public class ArmorTintMixin {
   @WrapOperation(
      method = {"method_64078"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_11785;method_73490(Lnet/minecraft/class_3879;Ljava/lang/Object;Lnet/minecraft/class_4587;Lnet/minecraft/class_1921;IIILnet/minecraft/class_1058;ILnet/minecraft/class_11683$class_11792;)V"
      )}
   )
   private void hitColor$armorTint(
      class_3879 model,
      Object renderState,
      class_4587 matrices,
      class_1921 layer,
      int light,
      int overlay,
      int color,
      class_1058 outline,
      int arg8,
      class_11683.class_11792 arg9,
      Operation<Void> original,
      class_10186.class_10190 layerType,
      class_5321 modelKey,
      class_3879 renderer,
      Object state,
      class_1799 stack,
      class_4587 matrices2,
      class_11659 queue,
      int light2,
      class_2960 textureOverride,
      int overlay2,
      int arg11
   ) {
      original.call(model, renderState, matrices, layer, light, overlay, this.hitColor$tintArmor(color, state), outline, arg8, arg9);
   }

   private int hitColor$tintArmor(int color, Object state) {
      HitColor hitColor = HitColor.get();
      if (hitColor == null
         || !hitColor.isEnabled()
         || !hitColor.fillArmor.getValue()
         || !hitColor.useFill()
         || DualWindowService.isCleanPass()) {
         return color;
      }
      float fade = HitColorFades.fadeForState(state);
      if (fade <= 0.01F) {
         return color;
      }
      float t = Math.min(1.0F, hitColor.fillAlpha.getValue().floatValue() * fade);
      int fill = hitColor.getFillColorRgb();
      int orig = (color == -1 ? 0xFFFFFF : color) & 0xFFFFFF;
      int tr = (fill >>> 16) & 0xFF;
      int tg = (fill >>> 8) & 0xFF;
      int tb = fill & 0xFF;
      int or = (orig >>> 16) & 0xFF;
      int og = (orig >>> 8) & 0xFF;
      int ob = orig & 0xFF;
      int r = Math.round(or + (tr - or) * t);
      int g = Math.round(og + (tg - og) * t);
      int b = Math.round(ob + (tb - ob) * t);
      int alpha = (color >>> 24) & 0xFF;
      if (alpha == 0) {
         alpha = 0xFF;
      }
      return (alpha << 24) | (r << 16) | (g << 8) | b;
   }
}
