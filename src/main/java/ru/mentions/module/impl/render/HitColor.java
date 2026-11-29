package ru.mentions.module.impl.render;

import java.awt.Color;
import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1921;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_276;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_4597;
import net.minecraft.class_9799;
import org.joml.Matrix4f;
import ru.mentions.manager.event_impl.AttackEvent;
import ru.mentions.manager.event_impl.EventRender3D;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.event_impl.WorldLoadEvent;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.colors.ColorUtil;
import ru.mentions.utils.other.Instance;
import ru.mentions.utils.render.ShaderEspOutlinePipeline;
import ru.mentions.utils.render.ShaderEspRenderer;

@ModuleInfo(
   name = "HitColor",
   desc = "Подсветка и заливка скина игрока при ударе (силуэт модели)",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class HitColor extends Module {
   public final ModeSetting mode = new ModeSetting(this, "Режим", "Оба", "Заливка", "Неон обводка", "Олд");
   public final ModeSetting colorSource = new ModeSetting(this, "Цвет", "Тема", "Кастом");
   public final ColorSetting fillColor = new ColorSetting(this, "Цвет заливки", new Color(255, 60, 110, 140).getRGB())
      .setVisible(() -> !this.mode.is("Неон обводка") && this.colorSource.is("Кастом"));
   public final ColorSetting outlineColor = new ColorSetting(this, "Цвет неона", new Color(0, 255, 220, 255).getRGB())
      .setVisible(() -> !this.mode.is("Заливка") && this.colorSource.is("Кастом"));
   public final SliderSetting outlineWidth = new SliderSetting(this, "Толщина обводки", 2.0F, 1.0F, 16.0F, 1.0F)
      .setVisible(() -> !this.mode.is("Заливка"));
   public final SliderSetting neonJitter = new SliderSetting(this, "Кривизна", 0.5F, -1.0F, 1.0F, 0.05F)
      .setVisible(() -> !this.mode.is("Заливка"));
   public final SliderSetting animSpeed = new SliderSetting(this, "Швидкість анімації", 1.0F, 0.1F, 4.0F, 0.1F)
      .setVisible(() -> !this.mode.is("Заливка"));
   public final BooleanSetting neonGlow = new BooleanSetting(this, "Неон сяяння", true)
      .setVisible(() -> !this.mode.is("Заливка"));
   public final SliderSetting fillAlpha = new SliderSetting(this, "Плотность заливки", 0.45F, 0.05F, 1.0F, 0.05F)
      .setVisible(() -> !this.mode.is("Неон обводка"));
   public final BooleanSetting fillArmor = new BooleanSetting(this, "Заливать броню", false)
      .setVisible(() -> !this.mode.is("Неон обводка") && !this.mode.is("Олд"));
   public final SliderSetting duration = new SliderSetting(this, "Длительность (мс)", 350.0F, 100.0F, 1000.0F, 50.0F);

   private static final class_1921 BOX_FILL_LAYER;
   private static final class_1921 BOX_LINE_LAYER;

   static {
      class_1921 fill = null;
      class_1921 line = null;
      try {
         Field f1 = EntityEsp.class.getDeclaredField("BOX_FILL_LAYER");
         f1.setAccessible(true);
         fill = (class_1921)f1.get(null);
         Field f2 = EntityEsp.class.getDeclaredField("BOX_LINE_LAYER");
         f2.setAccessible(true);
         line = (class_1921)f2.get(null);
      } catch (Exception ignored) {
      }
      BOX_FILL_LAYER = fill;
      BOX_LINE_LAYER = line;
   }

   private final Map<Integer, Long> hitTimes = new ConcurrentHashMap<>();
   private final class_9799 allocator = new class_9799(65536);
   /** Random seed that changes on every attack — drives per-hit curvature shape */
   private volatile float hitSeed = 0.0F;

   public static HitColor get() {
      return Instance.get(HitColor.class);
   }

   public boolean useFill() {
      return this.isEnabled() && (this.mode.is("Заливка") || this.mode.is("Оба"));
   }

   public boolean useNeonOutline() {
      return this.isEnabled() && (this.mode.is("Неон обводка") || this.mode.is("Оба"));
   }

   public boolean useOldBox() {
      return this.isEnabled() && this.mode.is("Олд");
   }

   public boolean isHitTarget(class_1297 entity) {
      return this.getFade(entity) > 0.01F;
   }

   public float getFade(class_1297 entity) {
      if (!this.isEnabled() || entity == null || entity == mc.field_1724) {
         return 0.0F;
      }
      Long t = this.hitTimes.get(entity.method_5628());
      if (t == null) {
         return 0.0F;
      }
      long dur = Math.max(100L, this.duration.getValue().longValue());
      long elapsed = System.currentTimeMillis() - t;
      if (elapsed > dur) {
         return 0.0F;
      }
      return Math.max(0.0F, 1.0F - (float)elapsed / (float)dur);
   }

   public int getFillColorRgb() {
      return this.colorSource.is("Тема") ? ColorUtil.client() : this.fillColor.getValue();
   }

   public int getOutlineColorRgb() {
      return this.colorSource.is("Тема") ? ColorUtil.client() : this.outlineColor.getValue();
   }

   public boolean hasActiveTargets() {
      if (!this.isEnabled() || this.hitTimes.isEmpty()) {
         return false;
      }
      long now = System.currentTimeMillis();
      long dur = Math.max(100L, this.duration.getValue().longValue());
      for (Long t : this.hitTimes.values()) {
         if (now - t <= dur) {
            return true;
         }
      }
      return false;
   }

   @Override
   public void onEnable() {
      ShaderEspRenderer.getInstance().invalidate();
   }

   @Override
   public void onDisable() {
      this.hitTimes.clear();
      this.allocator.method_60809();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent e) {
      this.hitTimes.clear();
      if (this.isEnabled()) {
         ShaderEspRenderer.getInstance().invalidate();
      }
   }

   @EventHandler
   public void onAttack(AttackEvent e) {
      if (e.getTarget() != null && e.getTarget() != mc.field_1724) {
         this.hitTimes.put(e.getTarget().method_5628(), System.currentTimeMillis());
         // New random seed each attack — changes curvature shape so it looks different every hit
         this.hitSeed = (float)(Math.random());
      }
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1687 == null || mc.field_1724 == null) {
         return;
      }
      long now = System.currentTimeMillis();
      long dur = Math.max(100L, this.duration.getValue().longValue());

      for (class_1297 ent : mc.field_1687.method_18112()) {
         if (ent != mc.field_1724 && ent instanceof class_1309 living && living.field_6235 >= 9) {
            this.hitTimes.put(ent.method_5628(), now);
         }
      }

      Iterator<Map.Entry<Integer, Long>> it = this.hitTimes.entrySet().iterator();
      while (it.hasNext()) {
         if (now - it.next().getValue() > dur) {
            it.remove();
         }
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D e) {
      if (!this.useOldBox()
         || BOX_FILL_LAYER == null
         || BOX_LINE_LAYER == null
         || mc.field_1687 == null
         || mc.field_1724 == null
         || this.hitTimes.isEmpty()) {
         return;
      }

      long now = System.currentTimeMillis();
      long dur = Math.max(100L, this.duration.getValue().longValue());
      float partialTicks = e.getTickDelta();
      class_243 cam = mc.field_1773.method_19418().method_71156();
      class_4587 matrices = e.getMatrixStack();
      Matrix4f matrix = matrices.method_23760().method_23761();

      this.allocator.method_60809();
      class_4597.class_4598 immediate = class_4597.method_22991(this.allocator);

      int fillRgb = this.getFillColorRgb();
      int lineRgb = this.getOutlineColorRgb();
      float jitterAmt = Math.abs(this.neonJitter.getValue().floatValue());
      float jitterSign = Math.signum(this.neonJitter.getValue().floatValue());
      float speedMult = this.animSpeed.getValue().floatValue();
      int passes = Math.max(1, Math.round(this.outlineWidth.getValue().floatValue()));
      float fillDensity = this.fillAlpha.getValue().floatValue();
      // per-hit seed offset bakes into phase so each hit has a different curvature shape
      double seedPhase = (double)this.hitSeed * 100.0;

      boolean drewAny = false;
      for (Map.Entry<Integer, Long> entry : this.hitTimes.entrySet()) {
         long elapsed = now - entry.getValue();
         if (elapsed > dur) {
            continue;
         }
         class_1297 target = mc.field_1687.method_8469(entry.getKey());
         if (target == null || !target.method_5805()) {
            continue;
         }

         float fade = Math.max(0.0F, 1.0F - (float)elapsed / (float)dur);
         double x = target.field_6038 + (target.method_23317() - target.field_6038) * (double)partialTicks;
         double y = target.field_5971 + (target.method_23318() - target.field_5971) * (double)partialTicks;
         double z = target.field_5989 + (target.method_23321() - target.field_5989) * (double)partialTicks;
         class_238 bb = target.method_5829();
         double minX = bb.field_1323 - target.method_23317() + x - cam.field_1352 - 0.02;
         double minY = bb.field_1322 - target.method_23318() + y - cam.field_1351;
         double minZ = bb.field_1321 - target.method_23321() + z - cam.field_1350 - 0.02;
         double maxX = bb.field_1320 - target.method_23317() + x - cam.field_1352 + 0.02;
         double maxY = bb.field_1325 - target.method_23318() + y - cam.field_1351 + 0.02;
         double maxZ = bb.field_1324 - target.method_23321() + z - cam.field_1350 + 0.02;

         int[] cols = new int[]{fillRgb, fillRgb, fillRgb, fillRgb};
         int fillA = Math.max(8, Math.round(255.0F * fillDensity * fade));
         EntityEsp.drawBoxFill(immediate.method_73477(BOX_FILL_LAYER), matrix, minX, minY, minZ, maxX, maxY, maxZ, cols, fillA);
         drewAny = true;

         int lineCol = ColorUtil.replAlpha(lineRgb, Math.max(15, Math.round(255.0F * fade)));
         class_4588 lineBuf = immediate.method_73477(BOX_LINE_LAYER);
         for (int p = 0; p < passes; p++) {
            double expand = (double)p * 0.008;
            // phase bakes in hitSeed + animSpeed so each hit has unique curvature motion
            double phase = (double)now * 0.012 * (double)speedMult + seedPhase + (double)p * 1.3;
            drawNeonBox(
               lineBuf, matrix,
               minX - expand, minY - expand, minZ - expand,
               maxX + expand, maxY + expand, maxZ + expand,
               lineCol, jitterAmt * jitterSign, phase
            );
         }
         drewAny = true;
      }

      if (drewAny) {
         immediate.method_22993();
      }
   }

   private static void drawNeonBox(
      class_4588 buf, Matrix4f mat,
      double x0, double y0, double z0,
      double x1, double y1, double z1,
      int color, float jitter, double phase
   ) {
      drawNeonEdge(buf, mat, x0, y0, z0, x1, y0, z0, color, jitter, phase, 0);
      drawNeonEdge(buf, mat, x1, y0, z0, x1, y0, z1, color, jitter, phase, 1);
      drawNeonEdge(buf, mat, x1, y0, z1, x0, y0, z1, color, jitter, phase, 2);
      drawNeonEdge(buf, mat, x0, y0, z1, x0, y0, z0, color, jitter, phase, 3);

      drawNeonEdge(buf, mat, x0, y1, z0, x1, y1, z0, color, jitter, phase, 4);
      drawNeonEdge(buf, mat, x1, y1, z0, x1, y1, z1, color, jitter, phase, 5);
      drawNeonEdge(buf, mat, x1, y1, z1, x0, y1, z1, color, jitter, phase, 6);
      drawNeonEdge(buf, mat, x0, y1, z1, x0, y1, z0, color, jitter, phase, 7);

      drawNeonEdge(buf, mat, x0, y0, z0, x0, y1, z0, color, jitter, phase, 8);
      drawNeonEdge(buf, mat, x1, y0, z0, x1, y1, z0, color, jitter, phase, 9);
      drawNeonEdge(buf, mat, x1, y0, z1, x1, y1, z1, color, jitter, phase, 10);
      drawNeonEdge(buf, mat, x0, y0, z1, x0, y1, z1, color, jitter, phase, 11);
   }

   private static void drawNeonEdge(
      class_4588 buf, Matrix4f mat,
      double ax, double ay, double az,
      double bx, double by, double bz,
      int color, float jitter, double phase, int edgeId
   ) {
      float absJ = Math.abs(jitter);
      float signJ = Math.signum(jitter);
      int segs = absJ > 0.01F ? 6 : 1;  // more segments = smoother curve
      double px = ax;
      double py = ay;
      double pz = az;
      for (int i = 1; i <= segs; i++) {
         double t = (double)i / (double)segs;
         double nx = ax + (bx - ax) * t;
         double ny = ay + (by - ay) * t;
         double nz = az + (bz - az) * t;
         if (i < segs && absJ > 0.01F) {
            double amp = (double)absJ * 0.04;
            // primary oscillation — changes with phase (time + per-hit seed)
            double osc1 = Math.sin(phase + (double)(edgeId * 5 + i * 2));
            // secondary oscillation at a different frequency for organic feel
            double osc2 = Math.sin(phase * 1.618 + (double)(edgeId * 3 + i * 3) + 1.1);
            nx += signJ * osc1 * amp + osc2 * amp * 0.4;
            ny += Math.cos(phase * 1.1 + (double)(edgeId * 3 + i)) * amp * 0.5;
            nz += signJ * Math.cos(phase + (double)(edgeId * 7 + i * 2)) * amp + osc2 * amp * 0.3;
         }
         float dx = (float)(nx - px);
         float dy = (float)(ny - py);
         float dz = (float)(nz - pz);
         float len = Math.max(1.0E-4F, (float)Math.sqrt((double)(dx * dx + dy * dy + dz * dz)));
         buf.method_22918(mat, (float)px, (float)py, (float)pz).method_39415(color).method_22914(dx / len, dy / len, dz / len);
         buf.method_22918(mat, (float)nx, (float)ny, (float)nz).method_39415(color).method_22914(dx / len, dy / len, dz / len);
         px = nx;
         py = ny;
         pz = nz;
      }
   }

   public void onRender3D(class_276 outlineFbo) {
      if (!this.isEnabled() || mc.field_1687 == null || mc.field_1724 == null || this.hitTimes.isEmpty()) {
         return;
      }
      if (outlineFbo == null || outlineFbo.method_71639() == null) {
         return;
      }
      class_276 mainFbo = mc.method_1522();
      if (mainFbo == null) {
         return;
      }

      long now = System.currentTimeMillis();
      long dur = Math.max(100L, this.duration.getValue().longValue());
      float maxFade = 0.0F;
      for (Long t : this.hitTimes.values()) {
         long elapsed = now - t;
         if (elapsed <= dur) {
            float fade = Math.max(0.0F, 1.0F - (float)elapsed / (float)dur);
            if (fade > maxFade) {
               maxFade = fade;
            }
         }
      }
      if (maxFade <= 0.01F) {
         return;
      }

      boolean doOutline = this.useNeonOutline();
      if (!doOutline) {
         return;
      }
      int baseCol = this.getOutlineColorRgb();

      ShaderEspOutlinePipeline.Params p = ShaderEspRenderer.getInstance().params;
      p.glowEnabled = this.neonGlow.getValue();
      p.glowRadius = 0.55F;
      p.glowStrength = 3.0F;
      p.glowFalloff = 1.1F;
      p.outlineEnabled = true;
      p.outlineStrength = 2.8F;
      p.outlineWidth = Math.max(1, Math.round(this.outlineWidth.getValue().floatValue()));
      p.outlineMode = 0;
      p.outlineWhite = 0.4F;
      p.fillEnabled = false;
      p.fillOpacity = 0.0F;
      p.innerGlow = 0.0F;
      p.opacity = maxFade;
      p.saturation = 1.0F;
      p.pulseEnabled = false;
      p.shimmerEnabled = false;
      p.color = baseCol;
      p.friendEnabled = false;
      p.jitter = this.neonJitter.getValue().floatValue();
      p.hitSeed = this.hitSeed;
      p.animSpeed = this.animSpeed.getValue().floatValue();

      ShaderEspRenderer.getInstance().renderFromFbo(outlineFbo, mainFbo.field_1482, mainFbo.field_1481);
   }
}
