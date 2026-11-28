package ru.mentions.module.impl.render;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import ru.mentions.manager.event_impl.EventDisplay;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Minimap",
   desc = "Компактная мини-карта с игроками и мобами",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Minimap extends Module {
   public final SliderSetting size = new SliderSetting(this, "Размер", 84.0F, 50.0F, 140.0F, 4.0F);
   public final SliderSetting range = new SliderSetting(this, "Радиус", 48.0F, 16.0F, 128.0F, 8.0F);
   public final BooleanSetting showMobs = new BooleanSetting(this, "Показывать мобов", true);

   @EventHandler
   public void onRender2D(EventDisplay e) {
      if (mc.field_1724 == null || mc.field_1687 == null || e.getDrawContext() == null) {
         return;
      }

      int s = this.size.getValue().intValue();
      int x = mc.method_22683().method_4486() - s - 10;
      int y = 10;
      int cx = x + s / 2;
      int cy = y + s / 2;

      e.getDrawContext().method_25294((int)(x), (int)(y), (int)((x) + (s)), (int)((y) + (s)), new Color(12, 12, 18, 190).getRGB());
      e.getDrawContext().method_25294((int)(cx - 2), (int)(cy - 2), (int)((cx - 2) + (4)), (int)((cy - 2) + (4)), Color.WHITE.getRGB());

      double yawRad = Math.toRadians(mc.field_1724.method_36454());
      double cos = Math.cos(yawRad);
      double sin = Math.sin(yawRad);
      float r = this.range.getValue();

      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (entity == mc.field_1724) {
            continue;
         }
         boolean isPlayer = entity instanceof class_1657;
         if (!isPlayer && !this.showMobs.getValue()) {
            continue;
         }

         double dx = entity.method_23317() - mc.field_1724.method_23317();
         double dz = entity.method_23321() - mc.field_1724.method_23321();
         if (Math.abs(dx) > r || Math.abs(dz) > r) {
            continue;
         }

         double rx = (dx * cos + dz * sin) / r * (s * 0.45);
         double ry = (dz * cos - dx * sin) / r * (s * 0.45);
         int px = (int)(cx + rx);
         int py = (int)(cy + ry);
         int col = isPlayer ? new Color(255, 85, 85).getRGB() : new Color(255, 200, 90).getRGB();
         e.getDrawContext().method_25294((int)(px - 1), (int)(py - 1), (int)((px - 1) + (3)), (int)((py - 1) + (3)), col);
      }
   }
}
