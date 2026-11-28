package ru.mentions.mixin;

import java.nio.file.Paths;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_310;
import net.minecraft.class_3283;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.mentions.utils.other.ResourcePackSanitizer;

@Environment(EnvType.CLIENT)
@Mixin({class_3283.class})
public class ResourcePackManagerMixin {
   @Inject(
      method = {"method_14445"},
      at = {@At("HEAD")}
   )
   private void lunarix$sanitizePacksBeforeScan(CallbackInfo ci) {
      try {
         class_310 mc = class_310.method_1551();
         if (mc != null && mc.field_1697 != null) {
            ResourcePackSanitizer.sanitize(mc.field_1697.toPath().resolve("resourcepacks"));
         } else {
            ResourcePackSanitizer.sanitize(Paths.get("resourcepacks"));
         }
      } catch (Throwable ignored) {
      }
   }
}
