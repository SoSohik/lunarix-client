package ru.mentions.mixin;

import java.lang.reflect.Method;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_303;
import net.minecraft.class_310;
import net.minecraft.class_338;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ru.mentions.module.impl.render.ChatAnimator;

@Environment(EnvType.CLIENT)
@Mixin({class_338.class})
public class ChatAnimatorMixin {
   @Unique
   private static Method chatAnimator$calculate;

   @Redirect(
      method = {"method_71990"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_338$class_12232;->method_75806(Lnet/minecraft/class_303$class_7590;)F"
      )}
   )
   private float chatAnimator$fadeIn(@org.spongepowered.asm.mixin.injection.Coerce Object rule, class_303.class_7590 line) {
      float alpha = chatAnimator$calculateAlpha(rule, line);
      if (!ChatAnimator.isAnimEnabled() || alpha <= 0.0F || line == null) {
         return alpha;
      }

      class_310 mc = class_310.method_1551();
      if (mc.field_1705 == null) {
         return alpha;
      }

      int age = mc.field_1705.method_1738() - line.comp_895();
      if (age < 0) {
         age = 0;
      }

      float progress = Math.min(age * ChatAnimator.getSpeed() / 200.0F, 1.0F);
      float eased = progress * progress * (3.0F - 2.0F * progress);
      return alpha * eased;
   }

   @Unique
   private static float chatAnimator$calculateAlpha(Object rule, class_303.class_7590 line) {
      try {
         if (chatAnimator$calculate == null) {
            chatAnimator$calculate = rule.getClass().getMethod("method_75806", class_303.class_7590.class);
         }
         return ((Float)chatAnimator$calculate.invoke(rule, line)).floatValue();
      } catch (Throwable var3) {
         return 1.0F;
      }
   }
}
