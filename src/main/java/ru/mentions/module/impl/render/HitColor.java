package ru.mentions.module.impl.render;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.other.Instance;

@ModuleInfo(
   name = "HitColor",
   desc = "Кастомный цвет удара: заливка, неоновая обводка с кривизной или оба режима",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class HitColor extends Module {
   public final ModeSetting mode = new ModeSetting(this, "Режим", "Оба", "Заливка", "Неон обводка", "Оба");
   public final ColorSetting fillColor = new ColorSetting(this, "Цвет заливки", new Color(255, 60, 110, 120).getRGB())
      .setVisible(() -> !this.mode.is("Неон обводка"));
   public final ColorSetting outlineColor = new ColorSetting(this, "Цвет неона", new Color(0, 255, 220, 255).getRGB())
      .setVisible(() -> !this.mode.is("Заливка"));
   public final SliderSetting neonJitter = new SliderSetting(this, "Кривизна неона", 0.35F, 0.0F, 1.0F, 0.05F)
      .setVisible(() -> !this.mode.is("Заливка"));
   public final SliderSetting outlineWidth = new SliderSetting(this, "Толщина неона", 2.0F, 1.0F, 4.0F, 0.25F)
      .setVisible(() -> !this.mode.is("Заливка"));
   public final SliderSetting duration = new SliderSetting(this, "Длительность (мс)", 350.0F, 100.0F, 1000.0F, 50.0F);

   public static HitColor get() {
      return Instance.get(HitColor.class);
   }

   public boolean useFill() {
      return this.isEnabled() && !this.mode.is("Неон обводка");
   }

   public boolean useNeonOutline() {
      return this.isEnabled() && !this.mode.is("Заливка");
   }
}
