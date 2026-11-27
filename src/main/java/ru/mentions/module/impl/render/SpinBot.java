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

   public SpinBot() {
      INSTANCE = this;
   }

   public static boolean isSpinActive() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   public static float getSpinYaw() {
      if (INSTANCE == null) return 0.0F;
      float deg = (float)((System.currentTimeMillis() % 360000L) * 0.06 * INSTANCE.speed.getValue());
      return (INSTANCE.reverse.getValue() ? -deg : deg) % 360.0F;
   }
}
