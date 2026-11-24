package ru.mentions.module.impl.render;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_2398;
import net.minecraft.class_243;
import ru.mentions.manager.event_impl.AttackEvent;
import ru.mentions.manager.event_impl.EventRender3D;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.colors.ColorUtil;
import ru.mentions.utils.render.WorldRenderBatcher;

@ModuleInfo(
   name = "Hit Bubble",
   desc = "Эффект расходящихся энергетических колец и пузырей при ударе по существу",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class HitBubble extends Module {
   public ColorSetting bubbleColor = new ColorSetting(this, "Цвет колец", 0xFF00FFCC);
   public SliderSetting expandSpeed = new SliderSetting(this, "Скорость расширения", 2.0F, 0.5F, 5.0F, 0.1F);
   public SliderSetting radius = new SliderSetting(this, "Радиус", 1.6F, 0.5F, 4.0F, 0.1F);
   public SliderSetting duration = new SliderSetting(this, "Длительность", 1.2F, 0.4F, 3.0F, 0.1F);

   private static HitBubble INSTANCE;
   private final List<HitBubble.Bubble> bubbles = new ArrayList<>();

   public HitBubble() {
      INSTANCE = this;
   }

   public static boolean isBubbleEnabled() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   public static void onHit(class_1297 target) {
      if (isBubbleEnabled() && INSTANCE.mc.field_1687 != null && target != null) {
         double x = target.method_23317();
         double y = target.method_23318() + target.method_17682() / 2.0;
         double z = target.method_23321();
         INSTANCE.bubbles.add(new HitBubble.Bubble(new class_243(x, y, z), System.currentTimeMillis()));
         for (int i = 0; i < 6; i++) {
            double vx = (Math.random() - 0.5) * 0.3;
            double vy = Math.random() * 0.4 + 0.1;
            double vz = (Math.random() - 0.5) * 0.3;
            INSTANCE.mc.field_1687.method_8406(
               class_2398.field_11247,
               x, y, z,
               vx, vy, vz
            );
         }

         for (int i = 0; i < 3; i++) {
            INSTANCE.mc.field_1687.method_8406(
               class_2398.field_11241,
               x + (Math.random() - 0.5) * 0.6,
               y + (Math.random() - 0.5) * 0.6,
               z + (Math.random() - 0.5) * 0.6,
               0.0, 0.05, 0.0
            );
         }
      }
   }

   @EventHandler
   public void onAttack(AttackEvent event) {
      class_1297 target = event.getTarget();
      if (target instanceof class_1309 && target.method_5805()) {
         onHit(target);
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D e) {
      if (this.bubbles.isEmpty()) {
         return;
      }

      long now = System.currentTimeMillis();
      float maxDur = this.duration.getValue() * 1000.0F;
      this.bubbles.removeIf(b -> now - b.time > (long)maxDur);
      if (this.bubbles.isEmpty()) {
         return;
      }

      int baseColor = this.bubbleColor.getValue();
      WorldRenderBatcher.begin(e.getMatrixStack());
      try {
         for (HitBubble.Bubble bubble : this.bubbles) {
            float age = (float)(now - bubble.time) / 1000.0F;
            float dur = this.duration.getValue();
            float progress = Math.min(age / dur, 1.0F);
            float alphaPC = 1.0F - progress;
            int color = ColorUtil.replAlpha(baseColor, (int)(alphaPC * alphaPC * 220.0F));
            float maxR = this.radius.getValue();
            float speed = this.expandSpeed.getValue();

            // основное горизонтальное кольцо
            this.drawRing(bubble.pos, maxR * progress * (0.6F + speed * 0.25F), color, age);
            // вертикальное кольцо (пузырь)
            this.drawRingVertical(bubble.pos, maxR * 0.7F * progress * speed * 0.3F, ColorUtil.replAlpha(baseColor, (int)(alphaPC * 140.0F)));
         }
      } finally {
         WorldRenderBatcher.end();
      }
   }

   private void drawRing(class_243 center, float radius, int color, float age) {
      if (radius <= 0.01F) {
         return;
      }

      int segments = 40;
      class_243 prev = null;
      for (int i = 0; i <= segments; i++) {
         double angle = (double)i / (double)segments * Math.PI * 2.0;
         class_243 point = new class_243(
            center.field_1352 + Math.cos(angle) * (double)radius,
            center.field_1351 + Math.sin(age * 3.0) * 0.15,
            center.field_1350 + Math.sin(angle) * (double)radius
         );
         if (prev != null) {
            WorldRenderBatcher.drawLineNoDepth(prev, point, color, 2.0F);
         }

         prev = point;
      }
   }

   private void drawRingVertical(class_243 center, float radius, int color) {
      if (radius <= 0.01F) {
         return;
      }

      int segments = 32;
      class_243 prev = null;
      for (int i = 0; i <= segments; i++) {
         double angle = (double)i / (double)segments * Math.PI * 2.0;
         class_243 point = new class_243(
            center.field_1352 + Math.cos(angle) * (double)radius,
            center.field_1351 + Math.sin(angle) * (double)radius,
            center.field_1350
         );
         if (prev != null) {
            WorldRenderBatcher.drawLineNoDepth(prev, point, color, 1.5F);
         }

         prev = point;
      }
   }

   @Override
   protected void onDisable() {
      this.bubbles.clear();
   }

   private static final class Bubble {
      private final class_243 pos;
      private final long time;

      private Bubble(class_243 pos, long time) {
         this.pos = pos;
         this.time = time;
      }
   }
}
