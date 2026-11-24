package ru.mentions.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.BindSetting;

@ModuleInfo(
   name = "Stream Bypass",
   desc = "Скрывает HUD/водяной знак клиента для стримов и скриншотов",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class StreamBypass extends Module {
   public static boolean hiding;
   public BindSetting hideKey = new BindSetting(this, "Клавиша скрытия", -1);
   public BooleanSetting hideHud = new BooleanSetting(this, "Скрывать HUD", true);
   public BooleanSetting hideWatermark = new BooleanSetting(this, "Скрывать водяной знак", true);

   public static boolean isHiding() {
      return hiding;
   }

   public static boolean isHudHidden() {
      StreamBypass module = ru.mentions.utils.other.Instance.get(StreamBypass.class);
      return hiding && module != null && module.hideHud.getValue();
   }

   public static boolean isWatermarkHidden() {
      StreamBypass module = ru.mentions.utils.other.Instance.get(StreamBypass.class);
      return hiding && module != null && module.hideWatermark.getValue();
   }

   @Override
   protected void onEnable() {
      hiding = true;
   }

   @Override
   protected void onDisable() {
      hiding = false;
   }
}
