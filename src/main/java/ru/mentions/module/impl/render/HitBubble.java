package ru.mentions.module.impl.render;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1921;
import net.minecraft.class_239.class_240;
import net.minecraft.class_243;
import net.minecraft.class_2960;
import net.minecraft.class_3959;
import net.minecraft.class_3959.class_242;
import net.minecraft.class_3959.class_3960;
import net.minecraft.class_3965;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_4597;
import net.minecraft.class_4597.class_4598;
import net.minecraft.class_9799;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import ru.mentions.manager.event_impl.AttackEvent;
import ru.mentions.manager.event_impl.EventRender3D;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.colors.ColorUtil;

@ModuleInfo(
   name = "Hit Bubble",
   desc = "Показывает анимированные пузыри при атаке (Pulse)",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class HitBubble extends Module {
   public SliderSetting lifeTime = new SliderSetting(this, "Время жизни", 40.0F, 10.0F, 150.0F, 5.0F);
   public ModeSetting textureMode = new ModeSetting(this, "Текстура", "Пузырь 1", "Пузырь 2");
   public BooleanSetting clientColor = new BooleanSetting(this, "Цвет клиента", true);
   public ColorSetting customColor = new ColorSetting(this, "Кастомный цвет", 0xFFFFFFFF).setVisible(() -> !this.clientColor.getValue());

   private static final class_2960 BUBBLE_1 = class_2960.method_60655("client", "textures/visuals/bubble_1.png");
   private static final class_2960 BUBBLE_2 = class_2960.method_60655("client", "textures/visuals/bubble_2.png");
   private static final class_9799 ALLOCATOR = new class_9799(65536);

   private static HitBubble INSTANCE;
   private final List<BubbleEntry> bubbles = new ArrayList<>();
   private final Quaternionf rot = new Quaternionf();

   public HitBubble() {
      INSTANCE = this;
   }

   public static boolean isBubbleEnabled() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   @EventHandler
   public void onAttack(AttackEvent event) {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      class_1297 target = event.getTarget();
      if (target != mc.field_1724 && target instanceof class_1309) {
         class_243 pos = this.raycastHitPos(target);
         if (pos != null) {
            float tickDelta = mc.method_61966().method_60637(false);
            float yaw = mc.field_1724.method_5705(tickDelta);
            float pitch = mc.field_1724.method_5695(tickDelta);
            this.bubbles.add(new BubbleEntry((float)pos.field_1352, (float)pos.field_1351, (float)pos.field_1350, -yaw, pitch, System.currentTimeMillis()));
         }
      }
   }

   private class_243 raycastHitPos(class_1297 target) {
      if (mc.field_1724 != null && mc.field_1687 != null) {
         float tickDelta = mc.method_61966().method_60637(false);
         class_243 eye = mc.field_1724.method_5836(tickDelta);
         class_243 look = mc.field_1724.method_5828(tickDelta);
         class_243 end = eye.method_1019(look.method_1021(1.0));
         class_3965 hit = mc.field_1687.method_17742(new class_3959(eye, end, class_3960.field_17558, class_242.field_1348, mc.field_1724));
         return hit != null && hit.method_17783() != class_240.field_1333 ? hit.method_17784() : end;
      }
      return target.method_73189();
   }

   @EventHandler
   public void onRender3D(EventRender3D e) {
      if (this.bubbles.isEmpty() || mc.field_1773 == null) return;

      class_243 cam = mc.field_1773.method_19418().method_71156();
      long now = System.currentTimeMillis();
      long maxLife = (long)(this.lifeTime.getValue() * 50.0F);
      class_2960 tex = this.textureMode.is("Пузырь 2") ? BUBBLE_2 : BUBBLE_1;
      class_1921 layer = TargetEsp.ROMB_ESP.apply(tex);
      class_4598 immediate = class_4597.method_22991(ALLOCATOR);
      class_4588 buf = immediate.method_73477(layer);

      int col = this.clientColor.getValue() ? ColorUtil.getClientColor(1) : this.customColor.getValue();
      int r = (col >> 16) & 0xFF;
      int g = (col >> 8) & 0xFF;
      int b = col & 0xFF;

      class_4587 stack = e.getMatrixStack();
      stack.method_22903();
      for (BubbleEntry bubble : this.bubbles) {
         long age = now - bubble.time;
         if (age < maxLife) {
            stack.method_22903();
            stack.method_22904(bubble.x - cam.field_1352, bubble.y - cam.field_1351, bubble.z - cam.field_1350);
            stack.method_22907(this.rot.rotationY((float)Math.toRadians(bubble.yaw)));
            stack.method_22907(this.rot.rotationX((float)Math.toRadians(bubble.pitch)));
            float spin = -((float)age) / 4.0F;
            float progress = (float)age / 1500.0F;
            float size = progress * 2.0F;
            float alpha = Math.max(0.0F, (1.0F - progress) * 0.85F);
            if (alpha > 0.01F) {
               stack.method_22903();
               stack.method_22907(this.rot.rotationZ((float)Math.toRadians(spin)));
               Matrix4f m = stack.method_23760().method_23761();
               int a = Math.min(255, (int)(alpha * 255.0F));
               int c = (a << 24) | (r << 16) | (g << 8) | b;
               float h = size * 0.5F;
               buf.method_22918(m, -h, -h, 0.0F).method_22913(0.0F, 1.0F).method_39415(c);
               buf.method_22918(m, h, -h, 0.0F).method_22913(1.0F, 1.0F).method_39415(c);
               buf.method_22918(m, h, h, 0.0F).method_22913(1.0F, 0.0F).method_39415(c);
               buf.method_22918(m, -h, h, 0.0F).method_22913(0.0F, 0.0F).method_39415(c);
               stack.method_22909();
            }
            stack.method_22909();
         }
      }
      stack.method_22909();
      immediate.method_22993();
      this.bubbles.removeIf(entry -> now - entry.time >= maxLife);
   }

   @Override
   protected void onDisable() {
      this.bubbles.clear();
   }

   private static final class BubbleEntry {
      final float x, y, z, yaw, pitch;
      final long time;

      BubbleEntry(float x, float y, float z, float yaw, float pitch, long time) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.yaw = yaw;
         this.pitch = pitch;
         this.time = time;
      }
   }
}
