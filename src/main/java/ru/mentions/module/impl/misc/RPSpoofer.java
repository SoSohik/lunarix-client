package ru.mentions.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;

@ModuleInfo(
   name = "RP Spoofer",
   desc = "Обманывает сервер, отправляя статус об успешной загрузке ресурс-пака",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class RPSpoofer extends Module {
   public BooleanSetting autoAccept = new BooleanSetting(this, "Авто-принятие", true);

   private static RPSpoofer INSTANCE;

   public RPSpoofer() {
      INSTANCE = this;
   }

   public static boolean isSpoofing() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }
}
