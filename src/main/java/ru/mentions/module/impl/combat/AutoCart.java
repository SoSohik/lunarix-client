package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Auto Cart",
   desc = "Автоматический подрыв вагонеток с динамитом под целью",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoCart extends Module {
   public SliderSetting aimSpeed = new SliderSetting(this, "Скорость доводки", 2.0F, 0.5F, 5.0F, 0.1F);
   public BooleanSetting autoDisable = new BooleanSetting(this, "Авто-выключение", true);

   private static AutoCart INSTANCE;

   public AutoCart() {
      INSTANCE = this;
   }

   public static boolean isCartActive() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }
}
