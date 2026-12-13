package ru.mentions.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10219;
import net.minecraft.class_1041;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.mentions.module.impl.render.FrameGen;

@Environment(EnvType.CLIENT)
@Mixin({class_1041.class})
public class FrameGenWindowMixin {
   @Inject(method = {"method_15998"}, at = {@At("HEAD")})
   private void framegen$beforePresent(class_10219 tracer, CallbackInfo ci) {
      FrameGen.onBeforePresent();
   }

   @Inject(method = {"method_15998"}, at = {@At("TAIL")})
   private void framegen$afterPresent(class_10219 tracer, CallbackInfo ci) {
      FrameGen.onAfterPresent((class_1041)(Object)this, tracer);
   }
}
