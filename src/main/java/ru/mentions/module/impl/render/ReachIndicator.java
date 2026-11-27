package ru.mentions.module.impl.render;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1309;
import ru.mentions.manager.event_impl.EventRender2D;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.module.impl.combat.AttackAura;
import ru.mentions.utils.render.Render2DUtil;

@ModuleInfo(
   name = "ReachIndicator",
   desc = "Показывает индикатор дистанции до цели (достаёте ли вы ударом)",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ReachIndicator extends Module {
   public final SliderSetting reachDistance = new SliderSetting(this, "Дистанция удара", 3.0F, 2.5F, 6.0F, 0.1F);

   @EventHandler
   public void onRender2D(EventRender2D e) {
      if (mc.field_1724 == null || e.getContext() == null) {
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
      Render2DUtil.drawRoundedRect(e.getContext(), cx - 22, cy - 2, 44, 13, 3.0F, new Color(15, 15, 20, 170).getRGB());
      e.getContext().method_51433(mc.field_1772, text, cx - mc.field_1772.method_1727(text) / 2, cy + 1, color, true);
   }
}
