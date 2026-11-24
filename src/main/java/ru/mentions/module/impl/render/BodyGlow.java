package ru.mentions.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Body Glow",
   desc = "Эффект неонового свечения вокруг силуэта персонажа и игроков",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class BodyGlow extends Module {
   public ColorSetting glowColor = new ColorSetting(this, "Цвет свечения", 0xFF00E5FF);
   public SliderSetting glowRadius = new SliderSetting(this, "Радиус", 2.0F, 1.0F, 5.0F, 0.2F);

   private static BodyGlow INSTANCE;

   public BodyGlow() {
      INSTANCE = this;
   }

   public static boolean isGlowActive() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   public static int getGlow() {
      return INSTANCE != null ? INSTANCE.glowColor.getValue() : 0xFF00E5FF;
   }
}
