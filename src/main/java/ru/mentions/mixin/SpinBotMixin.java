package ru.mentions.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10042;
import net.minecraft.class_10055;
import net.minecraft.class_310;
import net.minecraft.class_4587;
import net.minecraft.class_7833;
import net.minecraft.class_922;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.mentions.module.impl.render.SpinBot;

@Environment(EnvType.CLIENT)
@Mixin({class_922.class})
public class SpinBotMixin {
   @Inject(
      method = {"method_4058"},
      at = {@At("TAIL")}
   )
   private void spinbot$visualSpin(class_10042 state, class_4587 matrices, float bodyYaw, float baseHeight, CallbackInfo ci) {
      float offset = SpinBot.getVisualYawOffset();
      if (offset == 0.0F || !(state instanceof class_10055)) {
         return;
      }

      class_310 mc = class_310.method_1551();
      if (mc.field_1724 == null) {
         return;
      }

      if (Math.abs(state.field_53325 - mc.field_1724.method_23317()) > 0.01
         || Math.abs(state.field_53327 - mc.field_1724.method_23321()) > 0.01) {
         return;
      }

      matrices.method_22907(class_7833.field_40716.rotationDegrees(offset));
   }
}
