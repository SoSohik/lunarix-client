package ru.mentions.module.impl.render;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_4063;
import ru.mentions.manager.event_impl.EventKey;
import ru.mentions.manager.event_impl.EventTick;
import ru.mentions.manager.event_impl.FogEvent;
import ru.mentions.manager.event_impl.WorldLoadEvent;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BindSetting;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.GroupSetting;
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
   // --- Подфункция: Время ---
   public GroupSetting timeGroup = new GroupSetting(this, "Время", true);
   public BindSetting timeBind = new BindSetting(this, "Клавиша: Время", -1, true).setVisible(() -> this.timeGroup.isExpanded());
   public SliderSetting time = new SliderSetting(this, "Время суток", 12.0F, 0.0F, 24.0F, 1.0F).setGuiGate(() -> this.timeGroup.isExpanded());

   // --- Подфункция: Shader Sky ---
   public GroupSetting skyGroup = new GroupSetting(this, "Shader Sky");
   public BindSetting skyBind = new BindSetting(this, "Клавиша: Shader Sky", -1, true).setVisible(() -> this.skyGroup.isExpanded());
   public ModeSetting skyMode = new ModeSetting(this, "Режим неба", "Aurora", "Night", "Snow", "Sky", "Star", "Glow", "Nebula").setGuiGate(() -> this.skyGroup.isExpanded());
   public SliderSetting skyIntensity = new SliderSetting(this, "Сила неба", 1.0F, 0.1F, 1.0F, 0.05F).setGuiGate(() -> this.skyGroup.isExpanded());
   public SliderSetting skySpeed = new SliderSetting(this, "Скорость неба", 1.0F, 0.1F, 3.0F, 0.1F).setGuiGate(() -> this.skyGroup.isExpanded());
   public SliderSetting skyScale = new SliderSetting(this, "Масштаб неба", 1.1F, 0.45F, 3.0F, 0.05F).setGuiGate(() -> this.skyGroup.isExpanded());
   public SliderSetting skyStars = new SliderSetting(this, "Звёзды неба", 0.75F, 0.0F, 1.0F, 0.05F).setGuiGate(() -> this.skyGroup.isExpanded());
   public ModeSetting skyTypeColor = new ModeSetting(this, "Режим цвета неба", "Тема", "Свой").setGuiGate(() -> this.skyGroup.isExpanded());
   public ColorSetting skyColor1 = new ColorSetting(this, "Цвет неба 1", -8788225).setVisible(() -> this.skyTypeColor.is("Свой")).setGuiGate(() -> this.skyGroup.isExpanded());
   public ColorSetting skyColor2 = new ColorSetting(this, "Цвет неба 2", -34074).setVisible(() -> this.skyTypeColor.is("Свой")).setGuiGate(() -> this.skyGroup.isExpanded());
   public BooleanSetting skyVanilla = new BooleanSetting(this, "Ванильное небо", false).setGuiGate(() -> this.skyGroup.isExpanded());
   public BooleanSetting skyAnchor = new BooleanSetting(this, "Привязка к миру", false).setGuiGate(() -> this.skyGroup.isExpanded());

   // --- Подфункция: Atmosphere (туман та освітлення) ---
   public GroupSetting atmoGroup = new GroupSetting(this, "Atmosphere");
   public BindSetting atmoBind = new BindSetting(this, "Клавиша: Atmosphere", -1, true).setVisible(() -> this.atmoGroup.isExpanded());
   public ModeSetting atmoMode = new ModeSetting(this, "Режим атмосферы", "Custom", "Dawn", "Day", "Dusk", "Night", "Sunset").setGuiGate(() -> this.atmoGroup.isExpanded());
   public SliderSetting atmoDistance = new SliderSetting(this, "Дистанция тумана", 90.0F, 10.0F, 300.0F, 5.0F).setGuiGate(() -> this.atmoGroup.isExpanded());
   public BooleanSetting atmoSyncTime = new BooleanSetting(this, "Синхронизировать время мира", true).setVisible(() -> !this.atmoMode.is("Custom")).setGuiGate(() -> this.atmoGroup.isExpanded());
   public BooleanSetting atmoCustomColor = new BooleanSetting(this, "Кастомный цвет тумана", true).setGuiGate(() -> this.atmoGroup.isExpanded());
   public ColorSetting atmoColor = new ColorSetting(this, "Цвет тумана", new Color(130, 160, 255).getRGB()).setVisible(() -> this.atmoCustomColor.getValue() && this.atmoMode.is("Custom")).setGuiGate(() -> this.atmoGroup.isExpanded());

   // --- Подфункция: World Color ---
   public GroupSetting colorGroup = new GroupSetting(this, "World Color");
   public BindSetting colorBind = new BindSetting(this, "Клавиша: World Color", -1, true).setVisible(() -> this.colorGroup.isExpanded());
   public ColorSetting worldColor = new ColorSetting(this, "Цвет мира", 0xFF88AAFF).setGuiGate(() -> this.colorGroup.isExpanded());

   private static class_4063 cloudsBackup = null;

   public static WorldTweaks get() {
      return Instance.get(WorldTweaks.class);
   }

   public static boolean isWorldColorEnabled() {
      WorldTweaks wt = get();
      return wt != null && wt.isEnabled() && wt.colorGroup.getValue();
   }

   public static int getWorldColor() {
      WorldTweaks wt = get();
      return wt != null ? wt.worldColor.getValue() : 0;
   }

   public Long getAtmosphereTime() {
      if (!this.isEnabled() || !this.atmoGroup.getValue() || !this.atmoSyncTime.getValue() || this.atmoMode.is("Custom")) {
         return null;
      }
      return switch (this.atmoMode.getValue()) {
         case "Dawn" -> 23000L;    // Ранок / світанок
         case "Day" -> 6000L;       // Полудень / день
         case "Sunset" -> 12500L;   // Захід сонця
         case "Dusk" -> 13500L;     // Сутінки
         case "Night" -> 18000L;    // Ніч
         default -> null;
      };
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
      if (this.isEnabled() && this.atmoGroup.getValue()) {
         e.setDistance(this.atmoDistance.getValue());
         e.setColor(this.getResolvedFogColor());
         e.cancel();
      }
   }

   @EventHandler
   public void onKeyBind(EventKey e) {
      int key = e.getKey();
      if (key <= 0) {
         return;
      }

      this.toggleByBind(this.timeGroup, this.timeBind, key);
      this.toggleByBind(this.skyGroup, this.skyBind, key);
      this.toggleByBind(this.atmoGroup, this.atmoBind, key);
      this.toggleByBind(this.colorGroup, this.colorBind, key);
   }

   private void toggleByBind(GroupSetting group, BindSetting bind, int key) {
      Integer bound = bind.get();
      if (bound != null && bound == key) {
         group.set(!group.getValue());
      }
   }

   @Override
   protected void onEnable() {
      super.onEnable();
      if (this.skyGroup.getValue()) {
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
      if (this.isEnabled() && this.skyGroup.getValue()) {
         ShaderSkyRenderer.getInstance().invalidate();
         ShaderSkyRenderer.getInstance().setEnabled(true);
      }
   }

   @EventHandler
   public void onSkyTick(EventTick event) {
      if (this.isEnabled() && this.skyGroup.getValue()) {
         if (mc.field_1690 != null && mc.field_1690.method_42528() != null) {
            if (mc.field_1690.method_42528().method_41753() != class_4063.field_18162) {
               mc.field_1690.method_42528().method_41748(class_4063.field_18162);
            }
         }
      }
   }
}
