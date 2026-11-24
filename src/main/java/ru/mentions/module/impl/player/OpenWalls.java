package ru.mentions.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Open Walls",
   desc = "Позволяет открывать сундуки, шалкеры и печи сквозь стены",
   category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class OpenWalls extends Module {
   public SliderSetting range = new SliderSetting(this, "Дистанция", 4.5F, 2.0F, 6.0F, 0.1F);
   public BooleanSetting chests = new BooleanSetting(this, "Сундуки", true);
   public BooleanSetting shulkers = new BooleanSetting(this, "Шалкеры", true);
   public BooleanSetting barrels = new BooleanSetting(this, "Бочки", true);

   private static OpenWalls INSTANCE;

   public OpenWalls() {
      INSTANCE = this;
   }

   public static boolean isModuleActive() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }
}
