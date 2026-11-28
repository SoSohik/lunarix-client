package ru.mentions.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_742;
import net.minecraft.class_8685;
import net.minecraft.class_12079.class_10726;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.mentions.Client;
import ru.mentions.module.impl.render.Globals;
import ru.mentions.window.DualWindowService;

@Environment(EnvType.CLIENT)
@Mixin({class_742.class})
public abstract class PlayerListEntryMixin {
   @Unique
   private static final class_2960 LUNARIX_COSMIC_CAPE_ID = class_2960.method_60655("lunarix", "textures/capes/lunarix_cosmic.png");
   @Unique
   private static final class_10726 LUNARIX_CAPE_ASSET = new class_10726(LUNARIX_COSMIC_CAPE_ID);

   @Inject(
      method = {"method_52814"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void replaceCape(CallbackInfoReturnable<class_8685> cir) {
      // Default client cape removed
   }
}
