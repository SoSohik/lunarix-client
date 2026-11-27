package ru.mentions.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.math.ChatUtils;
import ru.mentions.window.DualWindowService;

@ModuleInfo(
   name = "Screen Mirror",
   desc = "Открывает отдельное чистое окно трансляции без интерфейса софта (для Discord/OBS)",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class ScreenMirror extends Module {
   private static ScreenMirror instance;

   public final SliderSetting maxFps = new SliderSetting(this, "Макс. FPS", 20.0F, 5.0F, 60.0F, 1.0F);
   public final SliderSetting resolutionScale = new SliderSetting(this, "Масштаб (FPS)", 0.75F, 0.25F, 1.0F, 0.05F);
   public final BooleanSetting hideOnAltTab = new BooleanSetting(this, "Скрывать при Alt-Tab", true);
   public final BooleanSetting hideHud = new BooleanSetting(this, "Скрывать HUD", true);
   public final BooleanSetting hideWatermark = new BooleanSetting(this, "Скрывать водяной знак", true);
   public final BooleanSetting hideClickGui = new BooleanSetting(this, "Скрывать ClickGUI", true);
   public final BooleanSetting hideVisuals = new BooleanSetting(this, "Скрывать визуалы", true);

   public ScreenMirror() {
      instance = this;
   }

   public static ScreenMirror getInstance() {
      return instance;
   }

   public static int getMaxFps() {
      if (instance == null) {
         return 20;
      }
      return Math.max(5, Math.min(60, instance.maxFps.getValue().intValue()));
   }

   public static float getResolutionScale() {
      if (instance == null) {
         return 0.75F;
      }
      return Math.max(0.25F, Math.min(1.0F, instance.resolutionScale.getValue()));
   }

   public static boolean shouldHideOnAltTab() {
      return instance == null || instance.hideOnAltTab.getValue();
   }

   public static boolean shouldRunCleanPass() {
      return shouldHideHud() || shouldHideWatermark() || shouldHideClickGui() || shouldHideVisuals();
   }

   public static boolean shouldHideHud() {
      return instance == null || !instance.isEnabled() || instance.hideHud.getValue();
   }

   public static boolean shouldHideWatermark() {
      return instance == null || !instance.isEnabled() || instance.hideWatermark.getValue();
   }

   public static boolean shouldHideClickGui() {
      return instance == null || !instance.isEnabled() || instance.hideClickGui.getValue();
   }

   public static boolean shouldHideVisuals() {
      return instance == null || !instance.isEnabled() || instance.hideVisuals.getValue();
   }

   @Override
   public void onEnable() {
      DualWindowService.requestOpen();
      super.onEnable();
   }

   @Override
   public void onDisable() {
      DualWindowService.requestClose();
      super.onDisable();
   }

   @EventHandler
   public void onUpdate(EventUpdate event) {
      String err = DualWindowService.getLastError();
      if (err != null && !err.isBlank() && !DualWindowService.isOpen()) {
         ChatUtils.addChatMessage("§cScreenMirror ошибка: " + err);
         this.setEnabled(false);
      }
   }
}
