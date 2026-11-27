package ru.mentions.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.utils.other.Instance;

@ModuleInfo(
   name = "ShulkerPreview",
   desc = "Показывает содержимое шалкера при наведении курсора",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ShulkerPreview extends Module {
   public final BooleanSetting compact = new BooleanSetting(this, "Компактный режим", true);

   public static ShulkerPreview get() {
      return Instance.get(ShulkerPreview.class);
   }

   public static boolean isCompact() {
      ShulkerPreview mod = get();
      return mod != null && mod.isEnabled() && mod.compact.getValue();
   }
}
