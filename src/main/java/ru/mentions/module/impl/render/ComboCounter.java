package ru.mentions.module.impl.render;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.manager.event_impl.EventRender2D;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.render.Render2DUtil;

@ModuleInfo(
   name = "ComboCounter",
   desc = "Счётчик непрерывных ударов (комбо) в HUD",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ComboCounter extends Module {
   public final SliderSetting posX = new SliderSetting(this, "Позиция X", 12.0F, 0.0F, 1000.0F, 2.0F);
   public final SliderSetting posY = new SliderSetting(this, "Позиция Y", 120.0F, 0.0F, 800.0F, 2.0F);

   private int combo = 0;
   private long lastHitTime = 0L;
   private int lastHurtTime = 0;

   public void registerHit() {
      this.combo++;
      this.lastHitTime = System.currentTimeMillis();
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null) {
         return;
      }

      if (mc.field_1724.field_6235 > this.lastHurtTime) {
         this.combo = 0;
      }
      this.lastHurtTime = mc.field_1724.field_6235;

      if (this.combo > 0 && System.currentTimeMillis() - this.lastHitTime > 4000L) {
         this.combo = 0;
      }
   }

   @EventHandler
   public void onRender2D(EventRender2D e) {
      if (mc.field_1724 == null || e.getContext() == null) {
         return;
      }

      float x = this.posX.getValue();
      float y = this.posY.getValue();
      String text = "Combo: " + this.combo;
      int w = mc.field_1772.method_1727(text) + 12;
      Render2DUtil.drawRoundedRect(e.getContext(), x, y, w, 16, 4.0F, new Color(18, 18, 24, 185).getRGB());
      e.getContext().method_51433(mc.field_1772, text, (int)x + 6, (int)y + 4, new Color(255, 210, 90).getRGB(), true);
   }
}
