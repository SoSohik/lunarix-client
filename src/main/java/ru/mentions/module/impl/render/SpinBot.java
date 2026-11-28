package ru.mentions.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "SpinBot",
   desc = "Визуальное вращение персонажа от третьего лица",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class SpinBot extends Module {
   public SliderSetting speed = new SliderSetting(this, "Скорость", 12.0F, 1.0F, 40.0F, 1.0F);
   public BooleanSetting reverse = new BooleanSetting(this, "Обратно", false);

   private static SpinBot INSTANCE;
   private static long startNanos;

   public SpinBot() {
      INSTANCE = this;
   }

   @Override
   public void onEnable() {
      startNanos = System.nanoTime();
      super.onEnable();
   }

   @Override
   public void onDisable() {
      startNanos = 0L;
      super.onDisable();
   }

   public static boolean isSpinActive() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   public static float getSpinYaw() {
      if (INSTANCE == null || !INSTANCE.isEnabled()) {
         return 0.0F;
      }

      if (startNanos == 0L) {
         startNanos = System.nanoTime();
      }

      double elapsedSec = (double)(System.nanoTime() - startNanos) / 1.0E9;
      double degPerSec = INSTANCE.speed.getValue() * 30.0;
      float deg = (float)(elapsedSec * degPerSec);
      return INSTANCE.reverse.getValue() ? -deg : deg;
   }
}
