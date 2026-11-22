package ru.mentions.module.impl.render;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.manager.event_impl.FogEvent;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.colors.ColorUtil;
import ru.mentions.utils.other.Instance;

@ModuleInfo(
   name = "Atmosphere",
   desc = "Налаштування атмосфери: соковитий туман, серпанок і кольорова гама світу",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public final class Atmosphere extends Module {
   public ModeSetting mode = new ModeSetting(this, "Режим", "Custom", "Dawn", "Day", "Dusk", "Night", "Sunset", "Custom");
   public SliderSetting distance = new SliderSetting(this, "Дистанція туману", 90.0F, 10.0F, 300.0F, 5.0F);
   public SliderSetting fogStart = new SliderSetting(this, "Початок туману", 15.0F, 0.0F, 100.0F, 2.0F);
   public BooleanSetting customColor = new BooleanSetting(this, "Кастомний колір", true);
   public ColorSetting fogColor = new ColorSetting(this, "Колір туману", new Color(130, 160, 255).getRGB()).setVisible(() -> this.customColor.getValue() && this.mode.is("Custom"));
   public SliderSetting haze = new SliderSetting(this, "М'який серпанок", 0.5F, 0.0F, 1.0F, 0.05F);

   public static Atmosphere get() {
      return Instance.get(Atmosphere.class);
   }

   @Override
   public boolean isEnabled() {
      WorldTweaks wt = WorldTweaks.get();
      if (wt != null && wt.isEnabled()) {
         return wt.atmosphereEnabled.getValue();
      }
      return super.isEnabled();
   }

   public int getResolvedFogColor() {
      if (!this.customColor.getValue()) {
         return ColorUtil.getClientColor1(1);
      }
      return switch (this.mode.getValue()) {
         case "Dawn" -> new Color(255, 180, 140).getRGB();
         case "Day" -> new Color(160, 205, 255).getRGB();
         case "Dusk" -> new Color(175, 120, 210).getRGB();
         case "Night" -> new Color(30, 40, 75).getRGB();
         case "Sunset" -> new Color(255, 105, 95).getRGB();
         default -> this.fogColor.getValue();
      };
   }

   @EventHandler(priority = 200)
   public void onFog(FogEvent e) {
      if (this.isEnabled()) {
         e.setDistance(this.distance.getValue());
         e.setColor(this.getResolvedFogColor());
         e.cancel();
      }
   }
}
