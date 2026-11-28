package ru.mentions.module.impl.render;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.manager.event_impl.EventScreenRender;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BindSetting;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.math.ChatUtils;

@ModuleInfo(
   name = "Waypoints",
   desc = "Улучшенные метки: быстрые (Fast), временные и постоянные с дистанцией",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Waypoints extends Module {
   public final BindSetting fastWaypointKey = new BindSetting(this, "Быстрая метка (Fast)", -1);
   public final BooleanSetting permanentMode = new BooleanSetting(this, "Постоянная метка", false);
   public final SliderSetting tempMinutes = new SliderSetting(this, "Время временной (мин)", 10.0F, 1.0F, 60.0F, 1.0F)
      .setVisible(() -> !this.permanentMode.getValue());

   private final List<WaypointEntry> waypoints = new ArrayList<>();
   private long keyTimer = 0L;

   public static final class WaypointEntry {
      public final String name;
      public final double x, y, z;
      public final long expiresAt;
      public final int color;

      public WaypointEntry(String name, double x, double y, double z, long expiresAt, int color) {
         this.name = name;
         this.x = x;
         this.y = y;
         this.z = z;
         this.expiresAt = expiresAt;
         this.color = color;
      }
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null) {
         return;
      }

      long now = System.currentTimeMillis();
      Iterator<WaypointEntry> it = this.waypoints.iterator();
      while (it.hasNext()) {
         WaypointEntry w = it.next();
         if (w.expiresAt > 0L && now > w.expiresAt) {
            it.remove();
         }
      }

      if ((this.fastWaypointKey.getValue() > 0 && org.lwjgl.glfw.GLFW.glfwGetKey(mc.method_22683().method_4490(), this.fastWaypointKey.getValue()) == 1) && (System.currentTimeMillis() - this.keyTimer >= 300L)) {
         long exp = this.permanentMode.getValue() ? 0L : now + (long)(this.tempMinutes.getValue() * 60_000.0F);
         String label = (this.permanentMode.getValue() ? "Base #" : "Fast #") + (this.waypoints.size() + 1);
         this.waypoints.add(new WaypointEntry(label, mc.field_1724.method_23317(), mc.field_1724.method_23318(), mc.field_1724.method_23321(), exp, new Color(110, 210, 255).getRGB()));
         ChatUtils.addChatMessage("§b[Waypoints] §fДобавлена метка §e" + label);
         this.keyTimer = System.currentTimeMillis();
      }
   }

   @EventHandler
   public void onRender2D(EventScreenRender e) {
      if (mc.field_1724 == null || e.getDrawContext() == null || this.waypoints.isEmpty()) {
         return;
      }

      int y = 40;
      for (WaypointEntry w : this.waypoints) {
         double dx = w.x - mc.field_1724.method_23317();
         double dy = w.y - mc.field_1724.method_23318();
         double dz = w.z - mc.field_1724.method_23321();
         double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
         String line = String.format("%s [%.0fm]", w.name, dist);
         int width = mc.field_1772.method_1727(line) + 10;
         e.getDrawContext().method_25294((int)(10), (int)(y), (int)((10) + (width)), (int)((y) + (14)), new Color(14, 14, 20, 175).getRGB());
         e.getDrawContext().method_51433(mc.field_1772, line, 15, y + 3, w.color, true);
         y += 17;
      }
   }
}
