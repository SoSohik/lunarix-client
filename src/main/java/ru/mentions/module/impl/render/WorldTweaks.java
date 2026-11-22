package ru.mentions.module.impl.render;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_4063;
import ru.mentions.manager.event_impl.EventTick;
import ru.mentions.manager.event_impl.FogEvent;
import ru.mentions.manager.event_impl.WorldLoadEvent;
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
import ru.mentions.utils.render.ShaderSkyRenderer;

@ModuleInfo(
   name = "World Tweaks",
   desc = "Налаштування світу: час, туман, шейдерне небо та атмосфера",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class WorldTweaks extends Module {
   // --- Галочка: Налаштування світу (час) ---
   public BooleanSetting worldTweaksEnabled = new BooleanSetting(this, "World Tweaks", true);
   public BooleanSetting times = new BooleanSetting(this, "Менять время", true).setVisible(() -> this.worldTweaksEnabled.getValue());
   public SliderSetting time = new SliderSetting(this, "Время", 12.0F, 0.0F, 24.0F, 1.0F).setVisible(() -> this.worldTweaksEnabled.getValue() && this.times.getValue());

   // --- Галочка: Shader Sky ---
   public BooleanSetting shaderSkyEnabled = new BooleanSetting(this, "Shader Sky", false);
   public ModeSetting skyMode = new ModeSetting(this, "Режим неба", "Aurora", "Night", "Snow", "Sky", "Star", "Glow", "Nebula").setVisible(() -> this.shaderSkyEnabled.getValue());
   public SliderSetting skyIntensity = new SliderSetting(this, "Сила неба", 1.0F, 0.1F, 1.0F, 0.05F).setVisible(() -> this.shaderSkyEnabled.getValue());
   public SliderSetting skySpeed = new SliderSetting(this, "Скорость неба", 1.0F, 0.1F, 3.0F, 0.1F).setVisible(() -> this.shaderSkyEnabled.getValue());
   public SliderSetting skyScale = new SliderSetting(this, "Масштаб неба", 1.1F, 0.45F, 3.0F, 0.05F).setVisible(() -> this.shaderSkyEnabled.getValue());
   public SliderSetting skyStars = new SliderSetting(this, "Звёзды неба", 0.75F, 0.0F, 1.0F, 0.05F).setVisible(() -> this.shaderSkyEnabled.getValue());
   public ModeSetting skyTypeColor = new ModeSetting(this, "Режим цвета неба", "Тема", "Свой").setVisible(() -> this.shaderSkyEnabled.getValue());
   public ColorSetting skyColor1 = new ColorSetting(this, "Цвет неба 1", -8788225).setVisible(() -> this.shaderSkyEnabled.getValue() && this.skyTypeColor.is("Свой"));
   public ColorSetting skyColor2 = new ColorSetting(this, "Цвет неба 2", -34074).setVisible(() -> this.shaderSkyEnabled.getValue() && this.skyTypeColor.is("Свой"));
   public BooleanSetting skyVanilla = new BooleanSetting(this, "Ванильное небо", false).setVisible(() -> this.shaderSkyEnabled.getValue());
   public BooleanSetting skyAnchor = new BooleanSetting(this, "Привязка к миру", false).setVisible(() -> this.shaderSkyEnabled.getValue());

   // --- Галочка: Atmosphere (туман) ---
   public BooleanSetting atmosphereEnabled = new BooleanSetting(this, "Atmosphere", false);
   public ModeSetting atmoMode = new ModeSetting(this, "Режим тумана", "Custom", "Dawn", "Day", "Dusk", "Night", "Sunset", "Custom").setVisible(() -> this.atmosphereEnabled.getValue());
   public SliderSetting atmoDistance = new SliderSetting(this, "Дистанция тумана", 90.0F, 10.0F, 300.0F, 5.0F).setVisible(() -> this.atmosphereEnabled.getValue());
   public BooleanSetting atmoCustomColor = new BooleanSetting(this, "Кастомный цвет тумана", true).setVisible(() -> this.atmosphereEnabled.getValue());
   public ColorSetting atmoColor = new ColorSetting(this, "Цвет тумана", new Color(130, 160, 255).getRGB()).setVisible(() -> this.atmosphereEnabled.getValue() && this.atmoCustomColor.getValue() && this.atmoMode.is("Custom"));

   private static class_4063 cloudsBackup = null;

   public static WorldTweaks get() {
      return Instance.get(WorldTweaks.class);
   }

   public int getResolvedFogColor() {
      if (!this.atmoCustomColor.getValue()) {
         return ColorUtil.getClientColor1(1);
      }
      return switch (this.atmoMode.getValue()) {
         case "Dawn" -> new Color(255, 180, 140).getRGB();
         case "Day" -> new Color(160, 205, 255).getRGB();
         case "Dusk" -> new Color(175, 120, 210).getRGB();
         case "Night" -> new Color(30, 40, 75).getRGB();
         case "Sunset" -> new Color(255, 105, 95).getRGB();
         default -> this.atmoColor.getValue();
      };
   }

   @EventHandler(priority = 200)
   public void onFog(FogEvent e) {
      if (this.isEnabled() && this.atmosphereEnabled.getValue()) {
         e.setDistance(this.atmoDistance.getValue());
         e.setColor(this.getResolvedFogColor());
         e.cancel();
      }
   }

   @Override
   protected void onEnable() {
      super.onEnable();
      if (this.shaderSkyEnabled.getValue()) {
         this.hideVanillaClouds();
         ShaderSkyRenderer.getInstance().invalidate();
         ShaderSkyRenderer.getInstance().setEnabled(true);
      }
   }

   @Override
   protected void onDisable() {
      super.onDisable();
      this.restoreVanillaClouds();
      ShaderSkyRenderer.getInstance().setEnabled(false);
   }

   private void hideVanillaClouds() {
      try {
         if (mc.field_1690 == null || mc.field_1690.method_42528() == null) {
            return;
         }
         cloudsBackup = (class_4063)mc.field_1690.method_42528().method_41753();
         mc.field_1690.method_42528().method_41748(class_4063.field_18162);
      } catch (Throwable ignored) {
      }
   }

   private void restoreVanillaClouds() {
      try {
         if (cloudsBackup == null || mc.field_1690 == null || mc.field_1690.method_42528() == null) {
            return;
         }
         mc.field_1690.method_42528().method_41748(cloudsBackup);
         cloudsBackup = null;
      } catch (Throwable ignored) {
      }
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      if (this.isEnabled() && this.shaderSkyEnabled.getValue()) {
         ShaderSkyRenderer.getInstance().invalidate();
         ShaderSkyRenderer.getInstance().setEnabled(true);
      }
   }

   @EventHandler
   public void onSkyTick(EventTick event) {
      if (this.isEnabled() && this.shaderSkyEnabled.getValue()) {
         if (mc.field_1690 != null && mc.field_1690.method_42528() != null) {
            if (mc.field_1690.method_42528().method_41753() != class_4063.field_18162) {
               mc.field_1690.method_42528().method_41748(class_4063.field_18162);
            }
         }
      }
   }
}
