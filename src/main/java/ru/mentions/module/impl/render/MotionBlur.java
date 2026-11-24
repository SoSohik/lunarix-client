package ru.mentions.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.render.MotionBlurPipeline;

@ModuleInfo(
   name = "Motion Blur",
   desc = "Размытие движения камеры и объектов",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class MotionBlur extends Module {
   public SliderSetting blurAmount = new SliderSetting(this, "Сила размытия", 3.0F, 1.0F, 10.0F, 0.5F);

   private static MotionBlur INSTANCE;
   private final MotionBlurPipeline pipeline = new MotionBlurPipeline();

   public MotionBlur() {
      INSTANCE = this;
   }

   public static boolean isMotionBlurEnabled() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   public static float getBlurValue() {
      return INSTANCE != null ? INSTANCE.blurAmount.getValue().floatValue() : 0.0F;
   }

   public static void renderScene() {
      MotionBlur module = INSTANCE;
      if (module != null) {
         if (module.isEnabled() && mc.field_1724 != null && mc.field_1687 != null) {
            module.pipeline.draw(module.blurAmount.getValue() / 12.0F);
         } else {
            module.pipeline.close();
         }
      }
   }

   public static void closeRenderer() {
      if (INSTANCE != null) {
         INSTANCE.pipeline.close();
      }
   }

   @Override
   protected void onDisable() {
      this.pipeline.close();
   }
}
