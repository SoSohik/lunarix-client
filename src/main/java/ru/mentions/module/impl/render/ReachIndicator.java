package ru.mentions.module.impl.render;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1309;
import ru.mentions.manager.event_impl.EventDisplay;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.module.impl.combat.AttackAura;

@ModuleInfo(
   name = "ReachIndicator",
   desc = "Показывает индикатор дистанции до цели (достаёте ли вы ударом)",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ReachIndicator extends Module {
   public final SliderSetting reachDistance = new SliderSetting(this, "Дистанция удара", 3.0F, 2.5F, 6.0F, 0.1F);

   @EventHandler
   public void onRender2D(EventDisplay e) {
      if (mc.field_1724 == null || e.getDrawContext() == null) {
         return;
      }

      class_1309 target = AttackAura.target;
      if (target == null || !target.method_5805()) {
         return;
      }

      double dist = mc.field_1724.method_5739(target);
      boolean inReach = dist <= this.reachDistance.getValue();
      int cx = mc.method_22683().method_4486() / 2;
      int cy = mc.method_22683().method_4502() / 2 + 18;
      String text = String.format("%.2fm", dist);
      int color = inReach ? new Color(80, 255, 120).getRGB() : new Color(255, 90, 90).getRGB();
      e.getDrawContext().method_25294((int)(cx - 22), (int)(cy - 2), (int)((cx - 22) + (44)), (int)((cy - 2) + (13)), new Color(15, 15, 20, 170).getRGB());
      e.getDrawContext().method_51433(mc.field_1772, text, cx - mc.field_1772.method_1727(text) / 2, cy + 1, color, true);
   }
}
