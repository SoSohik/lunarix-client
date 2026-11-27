package ru.mentions.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.render.WetWorldPipeline;

@ModuleInfo(
   name = "Wet World",
   desc = "Ефект вологих поверхонь, калюж і відблисків у світі",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class WetWorld extends Module {
   private static WetWorld instance;
   public final ModeSetting mode = new ModeSetting(this, "Режим", "Завжди", "Під час дощу");
   public final SliderSetting wetness = new SliderSetting(this, "Інтенсивність", 0.85F, 0.0F, 1.0F, 0.05F);
   public final SliderSetting puddles = new SliderSetting(this, "Калюжі", 0.0F, 0.0F, 1.0F, 0.05F);
   public final SliderSetting reflectionStrength = new SliderSetting(this, "Сила відблисків", 1.05F, 0.0F, 1.5F, 0.05F);
   public final BooleanSetting ripples = new BooleanSetting(this, "Брижі дощу", false);

   public WetWorld() {
      instance = this;
   }

   public static WetWorld getInstance() {
      return instance;
   }

   @Override
   protected void onDisable() {
      WetWorldPipeline.close();
   }
}
