package ru.mentions.module.impl.render;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import ru.mentions.manager.event_impl.EventDisplay;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "DamageIndicators",
   desc = "Всплывающие цифры урона при атаке сущностей",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class DamageIndicators extends Module {
   public final SliderSetting duration = new SliderSetting(this, "Время показа (мс)", 900.0F, 300.0F, 2000.0F, 100.0F);

   private final Map<Integer, Float> lastHealth = new HashMap<>();
   private final List<DamagePopup> popups = new ArrayList<>();

   private static final class DamagePopup {
      final String text;
      final long createdAt;
      final int color;

      DamagePopup(String text, long createdAt, int color) {
         this.text = text;
         this.createdAt = createdAt;
         this.color = color;
      }
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1687 == null || mc.field_1724 == null) {
         return;
      }

      long now = System.currentTimeMillis();
      long maxAge = this.duration.getValue().longValue();
      Iterator<DamagePopup> it = this.popups.iterator();
      while (it.hasNext()) {
         if (now - it.next().createdAt > maxAge) {
            it.remove();
         }
      }

      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (entity instanceof class_1309 living && entity != mc.field_1724) {
            float hp = living.method_6032() + living.method_6067();
            Float prev = this.lastHealth.put(entity.method_5628(), hp);
            if (prev != null && prev - hp > 0.1F && mc.field_1724.method_5739(living) < 12.0F) {
               float dmg = prev - hp;
               int col = dmg >= 6.0F ? new Color(255, 70, 70).getRGB() : new Color(255, 215, 90).getRGB();
               this.popups.add(new DamagePopup(String.format("-%.1f HP", dmg), now, col));
            }
         }
      }
   }

   @EventHandler
   public void onRender2D(EventDisplay e) {
      if (mc.field_1724 == null || e.getDrawContext() == null || this.popups.isEmpty()) {
         return;
      }

      int cx = mc.method_22683().method_4486() / 2 + 24;
      int cy = mc.method_22683().method_4502() / 2 - 10;
      long now = System.currentTimeMillis();
      for (int i = 0; i < this.popups.size(); i++) {
         DamagePopup p = this.popups.get(i);
         float offset = (now - p.createdAt) / 45.0F;
         e.getDrawContext().method_51433(mc.field_1772, p.text, cx, (int)(cy - offset - i * 11), p.color, true);
      }
   }
}
