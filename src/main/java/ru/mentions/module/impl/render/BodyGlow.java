package ru.mentions.module.impl.render;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_4588;
import net.minecraft.class_4597;
import net.minecraft.class_9799;
import net.minecraft.class_4597.class_4598;
import org.joml.Matrix4f;
import ru.mentions.manager.event_impl.AttackEvent;
import ru.mentions.manager.event_impl.EventRender3D;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.colors.ColorUtil;

@ModuleInfo(
   name = "Body Glow",
   desc = "Неоновое свечение вокруг игрока при нанесении урона",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class BodyGlow extends Module {
   public ColorSetting glowColor = new ColorSetting(this, "Цвет свечения", 0xFF00E5FF);
   public SliderSetting glowRadius = new SliderSetting(this, "Радиус", 2.0F, 1.0F, 5.0F, 0.2F);

   private static BodyGlow INSTANCE;
   private static final class_9799 ALLOCATOR = new class_9799(65536);
   private final Map<Integer, Long> hitTargets = new ConcurrentHashMap<>();

   public BodyGlow() {
      INSTANCE = this;
   }

   public static boolean isGlowActive() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   public static int getGlow() {
      return INSTANCE != null ? INSTANCE.glowColor.getValue() : 0xFF00E5FF;
   }

   @Override
   protected void onDisable() {
      this.hitTargets.clear();
      super.onDisable();
   }

   @EventHandler
   public void onAttack(AttackEvent event) {
      class_1297 target = event.getTarget();
      if (target instanceof class_1309 living && living != mc.field_1724 && living.method_5805()) {
         this.hitTargets.put(living.method_5628(), System.currentTimeMillis());
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D e) {
      if (mc.field_1687 == null || mc.field_1773 == null || this.hitTargets.isEmpty()) {
         return;
      }

      long now = System.currentTimeMillis();
      long durationMs = 1100L;
      int baseColor = this.glowColor.getValue();
      float radiusScale = this.glowRadius.getValue() * 0.12F;

      class_243 cam = mc.field_1773.method_19418().method_71156();
      Matrix4f m = e.getMatrixStack().method_23760().method_23761();
      class_4598 immediate = class_4597.method_22991(ALLOCATOR);
      class_4588 line = immediate.method_73477(TargetEsp.RING_LINE_LAYER);

      Iterator<Map.Entry<Integer, Long>> it = this.hitTargets.entrySet().iterator();
      while (it.hasNext()) {
         Map.Entry<Integer, Long> entry = it.next();
         long elapsed = now - entry.getValue();
         if (elapsed > durationMs) {
            it.remove();
            continue;
         }

         class_1297 entity = mc.field_1687.method_8469(entry.getKey());
         if (!(entity instanceof class_1309 living) || !living.method_5805()) {
            it.remove();
            continue;
         }

         float alphaPc = 1.0F - (float)elapsed / (float)durationMs;
         int ringColor = ColorUtil.replAlpha(baseColor, (int)(235.0F * alphaPc));

         class_243 pos = living.method_30950(e.getTickDelta());
         class_238 box = living.method_5829();
         double halfW = Math.max(0.35, (box.field_1320 - box.field_1323) * 0.5) + radiusScale;
         double height = Math.max(1.0, box.field_1325 - box.field_1322);

         int rings = 5;
         int segments = 32;
         for (int r = 0; r < rings; r++) {
            float y = (float)(pos.field_1351 + (height / (rings + 1)) * (r + 1) - cam.field_1351);
            double expand = halfW + Math.sin((now * 0.008) + r) * 0.05;
            for (int i = 0; i < segments; i++) {
               double a0 = (double)i / segments * Math.PI * 2.0;
               double a1 = (double)(i + 1) / segments * Math.PI * 2.0;
               float x0 = (float)(pos.field_1352 + Math.cos(a0) * expand - cam.field_1352);
               float z0 = (float)(pos.field_1350 + Math.sin(a0) * expand - cam.field_1350);
               float x1 = (float)(pos.field_1352 + Math.cos(a1) * expand - cam.field_1352);
               float z1 = (float)(pos.field_1350 + Math.sin(a1) * expand - cam.field_1350);
               line.method_22918(m, x0, y, z0).method_39415(ringColor);
               line.method_22918(m, x1, y, z1).method_39415(ringColor);
            }
         }
      }

      immediate.method_22993();
   }
}
