package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_238;
import net.minecraft.class_243;
import ru.mentions.manager.event_impl.EventRender3D;
import ru.mentions.manager.event_impl.EventTick;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

import java.util.*;

@ModuleInfo(
   name = "Backtrack",
   desc = "Возвращает хитбоксы целей в прошлое для удара при задержке",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class Backtrack extends Module {
   public SliderSetting timeWindow = new SliderSetting(this, "Окно (мс)", 200.0F, 50.0F, 500.0F, 10.0F);
   public BooleanSetting showBox = new BooleanSetting(this, "Показывать боксы", true);
   public ColorSetting boxColor = new ColorSetting(this, "Цвет бокса", 0x403388FF);

   private static Backtrack INSTANCE;
   private final Map<UUID, List<HistoricalPosition>> history = new HashMap<>();

   public Backtrack() {
      INSTANCE = this;
   }

   public static boolean isBacktrackActive() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   public static record HistoricalPosition(class_243 pos, class_238 box, long timestamp) {}

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      long now = System.currentTimeMillis();
      long maxAge = (long) timeWindow.getValue().floatValue();

      for (class_1657 player : mc.field_1687.method_18456()) {
         if (player == mc.field_1724) continue;
         UUID id = player.method_5667();
         List<HistoricalPosition> list = history.computeIfAbsent(id, k -> new ArrayList<>());

         class_243 pPos = new class_243(player.method_23317(), player.method_23318(), player.method_23321());
         list.add(new HistoricalPosition(pPos, player.method_5829(), now));
         list.removeIf(p -> now - p.timestamp() > maxAge);
      }
   }

   public static class_238 getBacktrackedBox(class_1297 target) {
      if (INSTANCE == null || !INSTANCE.isEnabled() || !(target instanceof class_1657 player)) {
         return target.method_5829();
      }
      List<HistoricalPosition> list = INSTANCE.history.get(player.method_5667());
      if (list != null && !list.isEmpty()) {
         return list.get(0).box();
      }
      return target.method_5829();
   }

   @Override
   public void onDisable() {
      super.onDisable();
      history.clear();
   }
}
