package ru.mentions.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.class_5596;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_12247;
import net.minecraft.class_1921;
import net.minecraft.class_290;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_4597;
import net.minecraft.class_9799;
import net.minecraft.class_4597.class_4598;
import org.joml.Matrix4f;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.colors.ColorUtil;

@ModuleInfo(
   name = "Hand Aura",
   desc = "Красивое свечение и энергетическая аура вокруг рук от первого лица",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class HandAura extends Module {
   public ColorSetting color = new ColorSetting(this, "Цвет", 0xFF6A0DAD);
   public SliderSetting intensity = new SliderSetting(this, "Интенсивность", 1.5F, 0.5F, 3.0F, 0.1F);
   public BooleanSetting pulse = new BooleanSetting(this, "Пульсация", true);
   public SliderSetting count = new SliderSetting(this, "Частицы", 24.0F, 8.0F, 48.0F, 1.0F);
   public SliderSetting size = new SliderSetting(this, "Размер", 0.035F, 0.01F, 0.12F, 0.005F);
   public SliderSetting orbitRadius = new SliderSetting(this, "Радиус орбиты", 0.16F, 0.05F, 0.4F, 0.01F);
   public SliderSetting speed = new SliderSetting(this, "Скорость", 2.0F, 0.2F, 6.0F, 0.1F);

   private static HandAura INSTANCE;
   private static final class_9799 ALLOCATOR = new class_9799(65536);
   private static final RenderPipeline AURA_PIPELINE = ru.mentions.utils.render.RenderPipelineHelper.invokeMethod67887(
      RenderPipeline.builder(new RenderPipeline.Snippet[]{ru.mentions.utils.render.RenderPipelineHelper.getField56860()})
         .withLocation(class_2960.method_60655("client", "hand_aura"))
         .withVertexFormat(class_290.field_1576, class_5596.field_27382)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final class_1921 AURA_LAYER = ru.mentions.utils.render.RenderPipelineHelper.invokeMethod75940(
      "hand_aura", class_12247.method_75927(AURA_PIPELINE).method_75929(131072).method_75938()
   );

   public HandAura() {
      INSTANCE = this;
   }

   public static boolean isEnabledStatic() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   public static int getAuraColor() {
      return INSTANCE != null ? INSTANCE.color.getValue() : 0xFFFFFFFF;
   }

   public static void renderHandsAura(class_4587 matrices) {
      HandAura inst = INSTANCE;
      class_310 mc = class_310.method_1551();
      if (inst == null || !inst.isEnabled() || mc.field_1724 == null || mc.field_1687 == null || mc.field_1755 != null) {
         return;
      }

      Matrix4f matrix = matrices.method_23760().method_23761();
      class_4598 immediate = class_4597.method_22991(ALLOCATOR);
      class_4588 buffer = immediate.method_73477(AURA_LAYER);
      float time = (float)(System.currentTimeMillis() / 1000.0);
      float speed = inst.speed.getValue();
      float radius = inst.orbitRadius.getValue();
      float particleSize = inst.size.getValue();
      int baseColor = inst.color.getValue();
      int count = Math.round(inst.count.getValue());
      float pulseWave = inst.pulse.getValue() ? 0.65F + 0.35F * (float)Math.sin(time * 3.0) : 1.0F;
      float intensity = inst.intensity.getValue();

      // main hand (правая) и off hand (левая) в view-space камеры
      renderHandAura(buffer, matrix, 0.30F, -0.42F, -0.72F, time, speed, radius, particleSize, baseColor, count, pulseWave, intensity);
      renderHandAura(buffer, matrix, -0.30F, -0.42F, -0.72F, time, speed, radius, particleSize, baseColor, count, pulseWave, intensity);
      immediate.method_22993();
   }

   private static void renderHandAura(
      class_4588 buffer,
      Matrix4f matrix,
      float cx,
      float cy,
      float cz,
      float time,
      float speed,
      float radius,
      float particleSize,
      int baseColor,
      int count,
      float pulseWave,
      float intensity
   ) {
      float golden = 2.399963F;

      for (int i = 0; i < count; i++) {
         float fi = (float)i / (float)count;
         float angle = time * speed + fi * (float)Math.PI * 2.0F;
         float tilt = (fi - 0.5F) * 1.8F + (float)Math.sin(time * speed * 0.7F + fi * 6.28F) * 0.5F;
         float ox = (float)Math.cos(angle) * radius;
         float oy = (float)Math.sin(angle) * radius * 0.55F + (float)Math.sin(tilt) * radius * 0.35F;
         float oz = cz + (float)Math.sin(angle * 0.5F + fi * 3.0F) * radius * 0.4F;
         float fade = 0.35F + 0.65F * (float)Math.sin(fi * Math.PI);
         int alpha = (int)((baseColor >>> 24) * fade * pulseWave);
         if (alpha <= 2) {
            continue;
         }

         int color = (alpha << 24) | (baseColor & 0x00FFFFFF);
         float s = particleSize * intensity * (0.7F + 0.3F * (float)Math.sin(time * 5.0 + fi * 9.0));
         float x = cx + ox;
         float y = cy + oy;
         drawQuad(buffer, matrix, oz, x - s, y - s, x + s, y - s, x + s, y + s, x - s, y + s, color);
      }
   }

   private static void drawQuad(class_4588 buffer, Matrix4f matrix, float z, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int color) {
      buffer.method_22918(matrix, x0, y0, z).method_39415(color);
      buffer.method_22918(matrix, x1, y1, z).method_39415(color);
      buffer.method_22918(matrix, x2, y2, z).method_39415(color);
      buffer.method_22918(matrix, x3, y3, z).method_39415(color);
   }
}
