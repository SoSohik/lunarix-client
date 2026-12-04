package ru.mentions.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.class_5596;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_12247;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1921;
import net.minecraft.class_243;
import net.minecraft.class_2663;
import net.minecraft.class_290;
import net.minecraft.class_2960;
import net.minecraft.class_3532;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_4597;
import net.minecraft.class_745;
import net.minecraft.class_9799;
import net.minecraft.class_4597.class_4598;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import ru.mentions.manager.event_impl.AttackEvent;
import ru.mentions.manager.event_impl.EventPacket;
import ru.mentions.manager.event_impl.EventRender3D;
import ru.mentions.manager.event_impl.EventTick;
import ru.mentions.manager.event_impl.WorldLoadEvent;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.preview.ModulePreview;
import ru.mentions.module.api.preview.PreviewContext;
import ru.mentions.module.api.preview.PreviewSettings;
import ru.mentions.module.api.settings.impl.ButtonSetting;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.colors.ColorUtil;
import ru.mentions.utils.render.RenderPipelineHelper;

@ModuleInfo(
   name = "Kill Effect",
   desc = "Soft beam on killed target",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class KillEffect extends Module implements ModulePreview {
   public ButtonSetting previewButton = PreviewSettings.button(this);
   public ModeSetting effect = new ModeSetting(
      this, "Effect", "Beam", "Lightning", "Shockwave", "Impact", "Inferno", "Spirit", "Vortex", "Shatter", "Burn", "Freeze", "Prison", "Shahed", "Singularity"
   );
   public ModeSetting typeColor = new ModeSetting(this, "Color mode", "Theme", "Custom");
   public ColorSetting tintColor = new ColorSetting(this, "Color", -16711681).setVisible(() -> this.typeColor.is("Custom"));
   public SliderSetting duration = new SliderSetting(this, "Duration", 2.2F, 1.0F, 5.0F, 0.1F);
   public SliderSetting beamHeight = new SliderSetting(this, "Beam height", 5.2F, 1.5F, 12.0F, 0.5F);
   public SliderSetting beamWidth = new SliderSetting(this, "Beam width", 0.42F, 0.08F, 1.2F, 0.02F);
   private final PreviewSettings previewSettings = PreviewSettings.of(this, 4.0F, 0.0F, 2.5F);
   private static final byte DEATH_STATUS = 3;
   private static final long KILL_WINDOW_MS = 6500L;
   private static final long DUPLICATE_WINDOW_MS = 750L;
   private static final String MODE_BEAM = "Beam";
   private static final String MODE_LIGHTNING = "Lightning";
   private static final String MODE_SHOCKWAVE = "Shockwave";
   private static final String MODE_IMPACT = "Impact";
   private static final String MODE_INFERNO = "Inferno";
   private static final String MODE_SPIRIT = "Spirit";
   private static final String MODE_VORTEX = "Vortex";
   private static final String MODE_SHATTER = "Shatter";
   private static final String MODE_BURN = "Burn";
   private static final String MODE_FREEZE = "Freeze";
   private static final String MODE_PRISON = "Prison";
   private static final String MODE_SHAHED = "Shahed";
   private static final String MODE_SINGULARITY = "Singularity";
   private final List<KillEffect.KillBeam> beams = new ArrayList<>();
   private final class_9799 allocator = new class_9799(32768);
   private class_1309 lastTarget;
   private KillEffect.KillPoint lastPoint;
   private int lastTargetId = -1;
   private long lastAttackTime;
   private int lastSpawnedId = -1;
   private long lastSpawnTime;
   private static final RenderPipeline BEAM_PIPELINE = RenderPipelineHelper.invokeMethod67887(
      RenderPipeline.builder(new Snippet[]{RenderPipelineHelper.getField56860()})
         .withLocation(class_2960.method_60655("client", "kill_effect_beam"))
         .withVertexFormat(class_290.field_1576, class_5596.field_27382)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final class_1921 BEAM_LAYER = RenderPipelineHelper.invokeMethod75940(
      "kill_effect_beam", class_12247.method_75927(BEAM_PIPELINE).method_75929(32768).method_75938()
   );
   private static final class_2960 KILL_VERTEX_SHADER = class_2960.method_60655("client", "core/kill_effect");
   private static final RenderPipeline SHATTER_PIPELINE = killPipeline("kill_shatter");
   private static final class_1921 SHATTER_LAYER = killLayer("kill_shatter", SHATTER_PIPELINE);

   private static RenderPipeline killPipeline(String name) {
      return RenderPipelineHelper.invokeMethod67887(
         RenderPipeline.builder(new Snippet[]{RenderPipelineHelper.getField60125()})
            .withLocation(class_2960.method_60655("client", "pipeline/" + name))
            .withVertexShader(KILL_VERTEX_SHADER)
            .withFragmentShader(class_2960.method_60655("client", "core/" + name))
            .withVertexFormat(class_290.field_1575, class_5596.field_27382)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
      );
   }

   private static class_1921 killLayer(String name, RenderPipeline pipeline) {
      return RenderPipelineHelper.invokeMethod75940(name, class_12247.method_75927(pipeline).method_75929(16384).method_75938());
   }

   public int getColor() {
      return this.typeColor.is("Theme") ? ColorUtil.getClientColor1(1) : this.tintColor.getValue();
   }

   @Override
   protected void onDisable() {
      this.clearState();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent e) {
      this.clearState();
   }

   @Override
   public PreviewSettings previewSettings() {
      return this.previewSettings;
   }

   @Override
   public boolean previewNeedsDummy() {
      return true;
   }

   @Override
   public void previewSpawn(PreviewContext ctx) {
      class_745 target = ctx.dummy();
      KillEffect.KillPoint point = target != null ? this.point(target) : new KillEffect.KillPoint(ctx.anchor(), 0.65F);
      this.beams.add(new KillEffect.KillBeam(point, this.effect.getValue()));
   }

   @Override
   public void previewStop() {
      this.clearState();
   }

   @EventHandler
   public void onAttack(AttackEvent e) {
      class_1297 class_12972 = e.getTarget();
      class_1309 living;
      if (class_12972 instanceof class_1309 && (living = (class_1309)class_12972) != mc.field_1724) {
         this.lastTarget = living;
         this.lastTargetId = living.method_5628();
         this.lastAttackTime = System.currentTimeMillis();
         this.lastPoint = this.point(living);
      }
   }

   @EventHandler
   public void onPacket(EventPacket e) {
      if (e.getPacket() instanceof class_2663 packet) {
         if (packet.method_11470() == 3 && mc.field_1687 != null) {
            if (packet.method_11469(mc.field_1687) instanceof class_1309 living) {
               this.trySpawn(living, false);
            }
         }
      }
   }

   @EventHandler
   public void onTick(EventTick e) {
      if (this.lastTarget != null) {
         if (System.currentTimeMillis() - this.lastAttackTime > 6500L) {
            this.lastTarget = null;
            this.lastPoint = null;
         } else {
            if (!this.lastTarget.method_5805() || this.lastTarget.method_31481() || this.lastTarget.method_6032() <= 0.0F) {
               this.trySpawn(this.lastTarget, true);
            }
         }
      }
   }

   private void trySpawn(class_1309 entity, boolean allowCachedPoint) {
      long now = System.currentTimeMillis();
      if (entity.method_5628() == this.lastTargetId && now - this.lastAttackTime <= 6500L) {
         if (this.lastSpawnedId != entity.method_5628() || now - this.lastSpawnTime >= 750L) {
            KillEffect.KillPoint p = allowCachedPoint && this.lastPoint != null ? this.lastPoint : this.point(entity);
            this.beams.add(new KillEffect.KillBeam(p, this.effect.getValue()));
            while (this.beams.size() > 8) {
               this.beams.remove(0);
            }

            this.lastSpawnedId = entity.method_5628();
            this.lastSpawnTime = now;
            this.lastTarget = null;
            this.lastPoint = null;
         }
      }
   }

   private KillEffect.KillPoint point(class_1309 entity) {
      return new KillEffect.KillPoint(entity.method_73189(), Math.max(0.65F, entity.method_17681()));
   }

   @EventHandler
   public void onRender3D(EventRender3D e) {
      if (!this.beams.isEmpty() && mc.field_1724 != null && mc.field_1687 != null) {
         long now = System.currentTimeMillis();
         long durMs = (long)(this.duration.getValue() * 1000.0F);
         int color = this.getColor();
         int cr = color >> 16 & 0xFF;
         int cg = color >> 8 & 0xFF;
         int cb = color & 0xFF;
         boolean anyShatter = false;
         Iterator<KillEffect.KillBeam> it = this.beams.iterator();

         while (it.hasNext()) {
            KillEffect.KillBeam beam = it.next();
            float progress = (float)(now - beam.start) / (float)durMs;
            if (progress >= 1.0F) {
               it.remove();
            } else {
               float fadeIn = class_3532.method_15363(progress * 5.5F, 0.0F, 1.0F);
               float fadeOut = progress > 0.5F ? 1.0F - (progress - 0.5F) / 0.5F : 1.0F;
               beam.alpha = smooth(fadeIn) * smooth(fadeOut);
               beam.progress = progress;
               if (MODE_SHATTER.equals(beam.mode)) {
                  anyShatter = true;
               }
            }
         }

         if (!this.beams.isEmpty()) {
            class_4587 matrices = e.getMatrixStack();
            Matrix4f mat = matrices.method_23760().method_23761();
            class_243 cam = mc.field_1773.method_19418().method_71156();
            float pulse = 0.9F + 0.1F * class_3532.method_15374((double)((float)(now % 1600L) / 1600.0F * (float) (Math.PI * 2)));
            class_4598 immediate = class_4597.method_22991(this.allocator);
            class_4588 buf = immediate.method_73477(BEAM_LAYER);
            class_4588 shatterBuf = anyShatter ? immediate.method_73477(SHATTER_LAYER) : null;

            for (KillEffect.KillBeam beam : this.beams) {
               switch (beam.mode) {
                  case MODE_BEAM:
                     this.drawBeam(buf, mat, cam, beam, cr, cg, cb, pulse);
                     break;
                  case MODE_LIGHTNING:
                     this.drawLightningFx(buf, matrices, cam, beam, cr, cg, cb);
                     break;
                  case MODE_SHOCKWAVE:
                     this.drawShockwaveFx(buf, matrices, cam, beam, cr, cg, cb);
                     break;
                  case MODE_IMPACT:
                     this.drawImpactFx(buf, matrices, cam, beam, cr, cg, cb);
                     break;
                  case MODE_INFERNO:
                     this.drawInfernoFx(buf, matrices, cam, beam, cr, cg, cb);
                     break;
                  case MODE_SPIRIT:
                     this.drawSpiritFx(buf, matrices, cam, beam, cr, cg, cb);
                     break;
                  case MODE_VORTEX:
                     this.drawVortexFx(buf, matrices, cam, beam, cr, cg, cb);
                     break;
                  case MODE_SHATTER:
                     this.drawShatter(matrices, cam, shatterBuf, beam, cr, cg, cb);
                     break;
                  case MODE_BURN:
                     this.drawBurnFx(buf, matrices, cam, beam, cr, cg, cb);
                     break;
                  case MODE_FREEZE:
                     this.drawFreezeFx(buf, matrices, cam, beam, cr, cg, cb);
                     break;
                  case MODE_PRISON:
                     this.drawPrisonFx(buf, matrices, cam, beam, cr, cg, cb);
                     break;
                  case MODE_SHAHED:
                     this.drawShahedFx(buf, matrices, cam, beam, cr, cg, cb);
                     break;
                  case MODE_SINGULARITY:
                     this.drawSingularityFx(buf, matrices, cam, beam, cr, cg, cb);
                     break;
               }
            }

            immediate.method_22993();
         }
      }
   }

   private Matrix4f camBillboard(class_4587 matrices, class_243 cam, double x, double y, double z) {
      matrices.method_22903();
      matrices.method_22904(x - cam.field_1352, y - cam.field_1351, z - cam.field_1350);
      matrices.method_22907(mc.field_1773.method_19418().method_23767());
      Matrix4f result = matrices.method_23760().method_23761();
      matrices.method_22909();
      return result;
   }

   private static Matrix4f groundMatrix(class_4587 matrices, class_243 cam, double x, double y, double z) {
      matrices.method_22903();
      matrices.method_22904(x - cam.field_1352, y - cam.field_1351, z - cam.field_1350);
      Matrix4f result = matrices.method_23760().method_23761();
      matrices.method_22909();
      return result;
   }

   private void drawBolt(class_4588 buf, Matrix4f m, KillEffect.KillBeam beam, float height, float segW, float widthMul, int alpha, int r, int g, int b) {
      if (alpha <= 2 || !(height > 0.01F)) {
         return;
      }

      for (int bolt = 0; bolt < 5; bolt++) {
         float lastX = (hash01(beam.start, bolt, 70) - 0.5F) * segW * 1.6F;
         float lastY = 0.0F;
         float lastHX = segW * 0.5F * widthMul;

         for (int s = 1; s <= 12; s++) {
            float f0 = (float)(s - 1) / 12.0F;
            float f1 = (float)s / 12.0F;
            float jx = (hash01(beam.start, bolt * 17 + s, 71) - 0.5F) * segW * 2.0F * (1.0F - f1 * 0.65F);
            float cx = lastX * 0.55F + jx;
            float cy = f1 * height;
            float h0 = lastHX * (1.0F - f0 * 0.55F);
            float h1 = segW * 0.5F * widthMul * (1.0F - f1 * 0.55F);
            buf.method_22918(m, lastX - h0, lastY, 0.0F).method_1336(r, g, b, alpha);
            buf.method_22918(m, lastX + h0, lastY, 0.0F).method_1336(r, g, b, alpha);
            buf.method_22918(m, cx + h1, cy, 0.0F).method_1336(r, g, b, alpha);
            buf.method_22918(m, cx - h1, cy, 0.0F).method_1336(r, g, b, alpha);
            lastX = cx;
            lastY = cy;
            lastHX = h1;
         }
      }
   }

   private void drawLightningFx(class_4588 buf, class_4587 matrices, class_243 cam, KillEffect.KillBeam beam, int r, int g, int b) {
      if (beam.alpha <= 0.01F) {
         return;
      }

      float height = Math.max(3.0F, this.beamHeight.getValue() + 5.0F);
      float segW = Math.max(0.3F, this.beamWidth.getValue() * 1.5F);
      Matrix4f bill = camBillboard(matrices, cam, beam.x, beam.y + 0.02, beam.z);
      this.drawBolt(buf, bill, beam, height, segW, 1.9F, (int)(60.0F * beam.alpha), r, g, b);
      this.drawBolt(buf, bill, beam, height * 0.96F, segW, 0.9F, (int)(210.0F * beam.alpha), 255, 255, 255);
      Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.05, beam.z);
      drawRing(buf, ground, 0.0F, 0.04F, 0.0F, 1.4F + beam.radius, 0.1F, r, g, b, (int)(90.0F * beam.alpha));
   }

   private void drawShockwaveFx(class_4588 buf, class_4587 matrices, class_243 cam, KillEffect.KillBeam beam, int r, int g, int b) {
      if (beam.alpha <= 0.01F) {
         return;
      }

      Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.05, beam.z);
      float maxR = 2.0F + beam.radius * 2.5F;

      for (int k = 0; k < 3; k++) {
         float p = beam.progress * 1.35F - k * 0.14F;
         if (p <= 0.0F || p >= 1.0F) {
            continue;
         }

         float e = 1.0F - (1.0F - p) * (1.0F - p);
         float rad = 0.4F + e * maxR;
         int a = (int)((1.0F - p) * 190.0F * beam.alpha);
         drawRing(buf, ground, 0.0F, 0.04F, 0.0F, rad, 0.09F + 0.08F * (1.0F - p), r, g, b, a);
      }

      drawSoftDisc(buf, ground, 0.0F, 0.03F, 0.0F, 0.5F + beam.progress * 1.2F, r, g, b, (int)((1.0F - beam.progress) * 120.0F * beam.alpha));
   }

   private void drawImpactFx(class_4588 buf, class_4587 matrices, class_243 cam, KillEffect.KillBeam beam, int r, int g, int b) {
      if (beam.alpha <= 0.01F) {
         return;
      }

      Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.05, beam.z);
      float p = beam.progress;
      drawSoftDisc(buf, ground, 0.0F, 0.04F, 0.0F, 0.3F + p * 2.4F, r, g, b, (int)((1.0F - p) * 200.0F * beam.alpha));

      for (int k = 0; k < 2; k++) {
         float pk = (p + k * 0.22F) % 1.0F;
         float rad = 0.3F + pk * 2.8F;
         int a = (int)((1.0F - pk) * 170.0F * beam.alpha * (k == 0 ? 1.0F : 0.6F));
         drawRing(buf, ground, 0.0F, 0.04F, 0.0F, rad, 0.08F, r, g, b, a);
      }
   }

   private void drawInfernoFx(class_4588 buf, class_4587 matrices, class_243 cam, KillEffect.KillBeam beam, int r, int g, int b) {
      if (beam.alpha <= 0.01F) {
         return;
      }

      Matrix4f bill = camBillboard(matrices, cam, beam.x, beam.y + 0.02, beam.z);
      float h = Math.max(2.5F, this.beamHeight.getValue() * 0.8F);
      float hw = Math.max(0.8F, this.beamWidth.getValue() * 3.0F);
      float spin = (float)(System.currentTimeMillis() - beam.start) / 1000.0F * 2.6F;
      drawVerticalPetals(buf, bill, 0.0F, 0.0F, 0.0F, h, hw, spin, 255, 110, 25, (int)(185.0F * beam.alpha), 7);
      drawVerticalPetals(buf, bill, 0.0F, 0.0F, 0.0F, h * 0.78F, hw * 0.5F, -spin * 1.5F, 255, 205, 80, (int)(140.0F * beam.alpha), 5);
      Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.04, beam.z);
      drawSoftDisc(buf, ground, 0.0F, 0.03F, 0.0F, hw * 1.7F, 255, 120, 30, (int)(70.0F * beam.alpha * (1.0F - beam.progress * 0.6F)));
   }

   private void drawSpiritFx(class_4588 buf, class_4587 matrices, class_243 cam, KillEffect.KillBeam beam, int r, int g, int b) {
      if (beam.alpha <= 0.01F) {
         return;
      }

      float rise = smooth(beam.progress) * 1.6F;
      Matrix4f bill = camBillboard(matrices, cam, beam.x, beam.y + 0.6F + rise, beam.z);
      float spin = (float)(System.currentTimeMillis() - beam.start) / 1000.0F * 1.2F;
      drawVerticalPetals(buf, bill, 0.0F, 0.0F, 0.0F, 2.2F, 0.5F, spin, 165, 215, 255, (int)(170.0F * beam.alpha * (1.0F - beam.progress * 0.5F)), 5);

      for (int m = 0; m < 3; m++) {
         float ang = beam.progress * 4.5F + (float)m * (float)(Math.PI * 2.0 / 3.0);
         double mx = Math.cos((double)ang) * 0.85;
         double mz = Math.sin((double)ang) * 0.85;
         float my = (float)(beam.y + 0.4 + (double)beam.progress * 1.4 + Math.sin((double)System.currentTimeMillis() * 0.004 + (double)m) * 0.15);
         Matrix4f moteBill = camBillboard(matrices, cam, beam.x + mx, my, beam.z + mz);
         drawVerticalPetals(buf, moteBill, 0.0F, 0.0F, 0.0F, 0.4F, 0.4F, 0.0F, 205, 235, 255, (int)(150.0F * beam.alpha * (1.0F - beam.progress * 0.6F)), 1);
      }
   }

   private void drawVortexFx(class_4588 buf, class_4587 matrices, class_243 cam, KillEffect.KillBeam beam, int r, int g, int b) {
      if (beam.alpha <= 0.01F) {
         return;
      }

      Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.04, beam.z);

      for (int arm = 0; arm < 3; arm++) {
         for (int s = 0; s <= 18; s++) {
            float frac = ((float)s / 18.0F + beam.progress * 0.85F + (float)arm / 3.0F) % 1.0F;
            float ang = frac * (float)Math.PI * 5.0F + (float)arm * (float)(Math.PI * 2.0 / 3.0);
            float rad = (0.25F + frac * 2.4F) * (1.0F - beam.progress * 0.3F);
            int a = (int)(beam.alpha * (1.0F - frac) * 150.0F);
            if (a <= 2) {
               continue;
            }

            drawSoftDisc(
               buf,
               ground,
               (float)Math.cos((double)ang) * rad,
               0.05F + frac * 0.45F,
               (float)Math.sin((double)ang) * rad,
               0.09F * (1.0F - frac * 0.6F) + 0.025F,
               r,
               g,
               b,
               a
            );
         }
      }

      drawSoftDisc(buf, ground, 0.0F, 0.06F, 0.0F, 0.55F * (1.0F - beam.progress * 0.4F) + 0.15F, r, g, b, (int)(80.0F * beam.alpha));
   }

   private void drawBurnFx(class_4588 buf, class_4587 matrices, class_243 cam, KillEffect.KillBeam beam, int r, int g, int b) {
      if (beam.alpha <= 0.01F) {
         return;
      }

      float h = Math.max(3.0F, this.beamHeight.getValue());
      float hw = Math.max(0.9F, this.beamWidth.getValue() * 3.2F) * beam.radius * 0.6F;
      float elapsed = (float)(System.currentTimeMillis() - beam.start) / 1000.0F;
      Matrix4f bill = camBillboard(matrices, cam, beam.x, beam.y + 0.02, beam.z);
      float spin = elapsed * 3.4F;
      float flick = 0.82F + 0.18F * class_3532.method_15374((double)((float)(System.currentTimeMillis() % 850L) / 850.0F * (float) (Math.PI * 2)));
      drawVerticalPetals(buf, bill, 0.0F, 0.0F, 0.0F, h, hw, spin, 255, 70, 5, (int)(210.0F * beam.alpha * flick), 9);
      drawVerticalPetals(buf, bill, 0.0F, 0.0F, 0.0F, h * 0.75F, hw * 0.55F, -spin * 1.6F, 255, 225, 110, (int)(190.0F * beam.alpha), 7);
      drawVerticalPetals(buf, bill, 0.0F, 0.0F, 0.0F, h * 0.45F, hw * 0.3F, spin * 2.2F, 255, 255, 200, (int)(150.0F * beam.alpha), 5);
      Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.04, beam.z);
      float fr = hw * (1.1F + beam.progress * 1.8F);
      drawSoftDisc(buf, ground, 0.0F, 0.03F, 0.0F, fr, 255, 110, 20, (int)((1.0F - beam.progress * 0.5F) * 130.0F * beam.alpha));
      drawRing(buf, ground, 0.0F, 0.05F, 0.0F, fr * 0.8F, 0.15F, 255, 140, 30, (int)((1.0F - beam.progress) * 120.0F * beam.alpha));

      for (int i = 0; i < 18; i++) {
         float ph = (beam.progress * 1.5F + hash01(beam.start, i, 21)) % 1.0F;
         float ang = hash01(beam.start, i, 22) * (float) (Math.PI * 2);
         float rr = (0.2F + hash01(beam.start, i, 23) * 1.0F) * hw * (1.0F - ph * 0.35F);
         double ex = beam.x + class_3532.method_15362((double)ang) * rr;
         double ez = beam.z + class_3532.method_15374((double)ang) * rr;
         double ey = beam.y + 0.25 + (double)ph * h * 1.15;
         Matrix4f eb = camBillboard(matrices, cam, ex, ey, ez);
         int ea = (int)((1.0F - ph) * (1.0F - ph) * 210.0F * beam.alpha);
         drawFaceDisc(buf, eb, 0.07F + hash01(beam.start, i, 24) * 0.09F, 255, 190, 80, ea);
      }
   }

   private void drawFreezeFx(class_4588 buf, class_4587 matrices, class_243 cam, KillEffect.KillBeam beam, int r, int g, int b) {
      if (beam.alpha <= 0.01F) {
         return;
      }

      Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.05, beam.z);
      float rad = beam.radius;
      drawSoftDisc(buf, ground, 0.0F, 0.03F, 0.0F, rad * (1.5F + beam.progress * 1.6F), 170, 220, 255, (int)(110.0F * beam.alpha * (1.0F - beam.progress * 0.4F)));
      drawRing(buf, ground, 0.0F, 0.05F, 0.0F, rad * (0.9F + beam.progress * 2.4F), 0.22F, 210, 240, 255, (int)((1.0F - beam.progress) * 190.0F * beam.alpha));

      int spikes = 20;

      for (int i = 0; i < spikes; i++) {
         float ang = (float)i / (float)spikes * (float) (Math.PI * 2) + hash01(beam.start, i, 40) * 0.5F;
         float dist = rad * (0.65F + hash01(beam.start, i, 41) * 0.65F);
         float grow = smooth(class_3532.method_15363(beam.progress * 1.8F - hash01(beam.start, i, 42) * 0.5F, 0.0F, 1.0F));
         if (grow <= 0.01F) {
            continue;
         }

         float hgt = (1.3F + hash01(beam.start, i, 43) * 2.2F) * grow * beam.radius * 0.55F + 0.6F * grow;
         float w = (0.16F + hash01(beam.start, i, 44) * 0.16F) * (0.6F + grow * 0.4F);
         float fade = beam.progress > 0.6F ? 1.0F - (beam.progress - 0.6F) / 0.4F : 1.0F;
         int sa = (int)(beam.alpha * 235.0F * grow * fade);
         if (sa <= 2) {
            continue;
         }

         int shade = 160 + (int)(hash01(beam.start, i, 45) * 95.0F);
         drawSpike(buf, ground, class_3532.method_15362((double)ang) * dist, class_3532.method_15374((double)ang) * dist, hgt, w, shade, 230, 255, sa);
      }

      drawSpike(buf, ground, 0.0F, 0.0F, 1.6F + beam.progress * 1.2F, 0.3F, 220, 245, 255, (int)(beam.alpha * 200.0F * (1.0F - beam.progress * 0.5F)));

      if (beam.progress > 0.55F) {
         float life = (beam.progress - 0.55F) / 0.45F;

         for (int i = 0; i < 20; i++) {
            float ang = hash01(beam.start, i, 50) * (float) (Math.PI * 2);
            float dist = rad * (0.7F + hash01(beam.start, i, 51) * 0.7F) * (0.4F + life * 1.6F);
            int ca = (int)((1.0F - life) * 150.0F * beam.alpha);
            if (ca <= 2) {
               continue;
            }

            drawSoftDisc(
               buf,
               ground,
               class_3532.method_15362((double)ang) * dist,
               0.1F + hash01(beam.start, i, 52) * 1.6F * life,
               class_3532.method_15374((double)ang) * dist,
               0.05F + hash01(beam.start, i, 53) * 0.05F,
               210,
               240,
               255,
               ca
            );
         }
      }
   }

   private void drawPrisonFx(class_4588 buf, class_4587 matrices, class_243 cam, KillEffect.KillBeam beam, int r, int g, int b) {
      if (beam.alpha <= 0.01F) {
         return;
      }

      Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.05, beam.z);
      float close = smooth(beam.progress * 1.4F);
      float rad = beam.radius * (1.8F - 0.6F * close);
      float hgt = Math.max(2.2F, beam.radius * 1.35F) * smooth(Math.min(beam.progress * 3.0F, 1.0F));
      int bars = 12;

      for (int i = 0; i < bars; i++) {
         float ang = (float)i / (float)bars * (float) (Math.PI * 2);
         int ba = (int)(beam.alpha * (190.0F + 65.0F * close));
         drawBar(buf, ground, ang, rad, -0.15F, hgt, 0.11F, r, g, b, ba);
      }

      for (int i = 0; i < 4; i++) {
         float ang = (float)i / 4.0F * (float) (Math.PI * 2) + (float) (Math.PI / 4.0);
         int ba = (int)(beam.alpha * 220.0F);
         drawBar(buf, ground, ang, rad * 0.55F, -0.15F, hgt * 0.9F, 0.09F, 255, 255, 255, ba);
      }

      drawRing(buf, ground, 0.0F, 0.02F, 0.0F, rad + 0.12F, 0.1F, r, g, b, (int)(beam.alpha * 200.0F));
      drawRing(buf, ground, 0.0F, hgt, 0.0F, rad + 0.12F, 0.12F, 255, 255, 255, (int)(beam.alpha * 230.0F));
      drawSoftDisc(buf, ground, 0.0F, 0.04F, 0.0F, rad * 0.95F, r, g, b, (int)(beam.alpha * 55.0F));
   }

   private void drawShahedFx(class_4588 buf, class_4587 matrices, class_243 cam, KillEffect.KillBeam beam, int r, int g, int b) {
      if (beam.alpha <= 0.01F) {
         return;
      }

      float p = beam.progress;
      float dq = Math.min(1.0F, p / 0.55F);

      if (dq < 1.0F) {
         float ease = 1.0F - (1.0F - dq) * (1.0F - dq);
         double ox = 0.55;
         double oz = 0.35;
         double px = beam.x + ox * (1.0F - ease) * 12.0;
         double py = beam.y + 1.0 + (1.0F - ease) * 8.0;
         double pz = beam.z + oz * (1.0F - ease) * 12.0;

         for (int t = 0; t < 8; t++) {
            float back = (float)t * 0.55F + 0.2F;
            double tx = px - ox * back;
            double ty = py - (1.0F - ease) * 1.1 - 0.4 * back;
            double tz = pz - oz * back;
            Matrix4f tb = camBillboard(matrices, cam, tx, ty, tz);
            int ta = (int)((1.0F - (float)t / 8.0F) * 170.0F * beam.alpha);
            drawFaceDisc(buf, tb, 0.14F - (float)t * 0.012F, 255, 120 + t * 15, 30, ta);
         }

         Matrix4f db = camBillboard(matrices, cam, px, py, pz);
         drawFaceQuad(buf, db, 0.85F, 0.16F, 255, 150, 40, (int)(230.0F * beam.alpha));
         drawFaceQuad(buf, db, 0.16F, 0.6F, 255, 200, 90, (int)(190.0F * beam.alpha));
         drawFaceQuad(buf, db, 1.1F, 0.05F, 120, 120, 130, (int)(140.0F * beam.alpha));
         float spin = (float)(System.currentTimeMillis() - beam.start) / 1000.0F * 30.0F;
         drawVerticalPetals(buf, db, 0.0F, 0.45F, 0.0F, 0.02F, 0.7F, spin, 210, 210, 220, (int)(120.0F * beam.alpha), 2);
      }

      if (p > 0.5F) {
         float q = (p - 0.5F) / 0.5F;
         Matrix4f bill = camBillboard(matrices, cam, beam.x, beam.y + 1.0, beam.z);
         drawFaceDisc(buf, bill, 0.6F + q * 3.0F, 255, 190, 90, (int)((1.0F - q) * 240.0F * beam.alpha));
         drawVerticalPetals(buf, bill, 0.0F, 0.0F, 0.0F, 2.0F * (1.0F - q * 0.5F), 0.7F, 0.0F, 255, 140, 40, (int)((1.0F - q) * 200.0F * beam.alpha), 7);
         Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.05, beam.z);
         float er = 0.5F + q * (3.2F + beam.radius * 2.0F);
         int ea = (int)((1.0F - q) * 210.0F * beam.alpha);
         drawRing(buf, ground, 0.0F, 0.05F, 0.0F, er, 0.16F + q * 0.2F, 255, 140, 40, ea);
         drawRing(buf, ground, 0.0F, 0.06F, 0.0F, er * 0.7F, 0.12F, r, g, b, (int)(ea * 0.7F));
         drawSoftDisc(buf, ground, 0.0F, 0.04F, 0.0F, er * 0.6F, 255, 160, 60, (int)(ea * 0.55F));
      }
   }

   private void drawSingularityFx(class_4588 buf, class_4587 matrices, class_243 cam, KillEffect.KillBeam beam, int r, int g, int b) {
      if (beam.alpha <= 0.01F) {
         return;
      }

      Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.06, beam.z);
      float p = beam.progress;
      drawSoftDisc(buf, ground, 0.0F, 0.05F, 0.0F, 0.7F + p * 0.5F, 255, 245, 220, (int)(beam.alpha * 190.0F * (1.0F - p * 0.5F)));
      float rad = Math.max(0.4F, beam.radius * (1.7F - p * 1.0F));
      drawRing(buf, ground, 0.0F, 0.08F, 0.0F, rad, 0.16F + p * 0.1F, 255, 230, 170, (int)(beam.alpha * (160.0F + p * 140.0F)));
      drawRing(buf, ground, 0.0F, 0.07F, 0.0F, rad * 0.7F, 0.1F, r, g, b, (int)(beam.alpha * 130.0F));
      drawRing(buf, ground, 0.0F, 0.09F, 0.0F, rad * 1.25F, 0.07F, 255, 200, 120, (int)(beam.alpha * 80.0F * (1.0F - p * 0.5F)));

      for (int arm = 0; arm < 3; arm++) {
         for (int s = 0; s <= 18; s++) {
            float frac = ((float)s / 18.0F + p * 0.8F + (float)arm / 3.0F) % 1.0F;
            float ang = frac * (float) (Math.PI * 3.0) + (float)arm * (float) (Math.PI * 2.0 / 3.0);
            float rr = (0.35F + frac * 2.8F) * (1.0F - p * 0.2F);
            int a = (int)(beam.alpha * (1.0F - frac) * 170.0F);
            if (a <= 2) {
               continue;
            }

            drawSoftDisc(buf, ground, class_3532.method_15362((double)ang) * rr, 0.06F + frac * 0.6F, class_3532.method_15374((double)ang) * rr, 0.1F * (1.0F - frac * 0.5F) + 0.03F, 255, 220, 160, a);
         }
      }

      for (int i = 0; i < 20; i++) {
         float life = (p * 1.6F + hash01(beam.start, i, 60)) % 1.0F;
         float ang = life * 5.0F + (float)i;
         float rr = beam.radius * 2.2F * (1.0F - life) + 0.25F;
         int a = (int)((1.0F - life) * 180.0F * beam.alpha);
         if (a <= 2) {
            continue;
         }

         drawSoftDisc(
            buf,
            ground,
            class_3532.method_15362((double)ang) * rr,
            0.4F + hash01(beam.start, i, 61) * 1.6F,
            class_3532.method_15374((double)ang) * rr,
            0.05F + life * 0.07F,
            255,
            235,
            200,
            a
         );
      }
   }

   private static void drawSpike(class_4588 buf, Matrix4f m, float bx, float bz, float h, float w, int r, int g, int b, int a) {
      if (a <= 0 || !(h > 0.01F)) {
         return;
      }

      float x0 = bx - w;
      float x1 = bx + w;
      float z0 = bz - w;
      float z1 = bz + w;
      spikeTri(buf, m, x0, 0.0F, z0, x1, 0.0F, z0, bx, h, bz, r, g, b, a);
      spikeTri(buf, m, x1, 0.0F, z0, x1, 0.0F, z1, bx, h, bz, r, g, b, a);
      spikeTri(buf, m, x1, 0.0F, z1, x0, 0.0F, z1, bx, h, bz, r, g, b, a);
      spikeTri(buf, m, x0, 0.0F, z1, x0, 0.0F, z0, bx, h, bz, r, g, b, a);
   }

   private static void spikeTri(
      class_4588 buf, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, int r, int g, int b, int a
   ) {
      buf.method_22918(m, x0, y0, z0).method_1336(r, g, b, a);
      buf.method_22918(m, x1, y1, z1).method_1336(r, g, b, a);
      buf.method_22918(m, x2, y2, z2).method_1336(r, g, b, a);
      buf.method_22918(m, x2, y2, z2).method_1336(r, g, b, a);
   }

   private static void drawBar(class_4588 buf, Matrix4f m, double ang, double rad, float y0, float y1, float halfW, int r, int g, int b, int a) {
      if (a <= 0 || !(y1 > y0)) {
         return;
      }

      double cx = class_3532.method_15362(ang) * rad;
      double cz = class_3532.method_15374(ang) * rad;
      double tx = -class_3532.method_15374(ang);
      double tz = class_3532.method_15362(ang);
      double rx = class_3532.method_15362(ang);
      double rz = class_3532.method_15374(ang);
      barQuad(buf, m, cx, cz, tx, tz, y0, y1, halfW, r, g, b, a);
      barQuad(buf, m, cx, cz, rx, rz, y0, y1, halfW, r, g, b, a);
   }

   private static void barQuad(
      class_4588 buf, Matrix4f m, double cx, double cz, double dx, double dz, float y0, float y1, float halfW, int r, int g, int b, int a
   ) {
      buf.method_22918(m, (float)(cx - dx * halfW), y0, (float)(cz - dz * halfW)).method_1336(r, g, b, a);
      buf.method_22918(m, (float)(cx + dx * halfW), y0, (float)(cz + dz * halfW)).method_1336(r, g, b, a);
      buf.method_22918(m, (float)(cx + dx * halfW), y1, (float)(cz + dz * halfW)).method_1336(r, g, b, a);
      buf.method_22918(m, (float)(cx - dx * halfW), y1, (float)(cz - dz * halfW)).method_1336(r, g, b, a);
   }

   private static void drawFaceDisc(class_4588 buf, Matrix4f m, float radius, int r, int g, int b, int alpha) {
      if (alpha <= 0 || !(radius > 0.01F)) {
         return;
      }

      int segments = 20;

      for (int i = 0; i < segments; i++) {
         float a0 = (float)i / (float)segments * (float) (Math.PI * 2);
         float a1 = (float)(i + 1) / (float)segments * (float) (Math.PI * 2);
         buf.method_22918(m, 0.0F, 0.0F, 0.0F).method_1336(r, g, b, alpha);
         buf.method_22918(m, class_3532.method_15362((double)a0) * radius, class_3532.method_15374((double)a0) * radius, 0.0F)
            .method_1336(r, g, b, 0);
         buf.method_22918(m, class_3532.method_15362((double)a1) * radius, class_3532.method_15374((double)a1) * radius, 0.0F)
            .method_1336(r, g, b, 0);
         buf.method_22918(m, 0.0F, 0.0F, 0.0F).method_1336(r, g, b, alpha);
      }
   }

   private static void drawFaceQuad(class_4588 buf, Matrix4f m, float halfW, float halfH, int r, int g, int b, int alpha) {
      if (alpha <= 0) {
         return;
      }

      buf.method_22918(m, -halfW, -halfH, 0.0F).method_1336(r, g, b, alpha);
      buf.method_22918(m, halfW, -halfH, 0.0F).method_1336(r, g, b, alpha);
      buf.method_22918(m, halfW, halfH, 0.0F).method_1336(r, g, b, alpha);
      buf.method_22918(m, -halfW, halfH, 0.0F).method_1336(r, g, b, alpha);
   }

   private void drawBeam(class_4588 buf, Matrix4f mat, class_243 cam, KillEffect.KillBeam beam, int r, int g, int b, float pulse) {
      if (!(beam.alpha <= 0.01F)) {
         float grow = smooth(Math.min(beam.progress * 3.5F, 1.0F));
         float h = this.beamHeight.getValue() * grow;
         float base = this.beamWidth.getValue() * beam.radius;
         float x = (float)(beam.x - cam.field_1352);
         float y = (float)(beam.y - cam.field_1351 + 0.035F);
         float z = (float)(beam.z - cam.field_1350);
         float spin = (float)(System.currentTimeMillis() - beam.start) / 1000.0F * 0.85F;
         float coreAlpha = 150.0F * beam.alpha * pulse;
         float softAlpha = 54.0F * beam.alpha;
         drawVerticalPetals(buf, mat, x, y, z, h, base * 0.72F, spin, r, g, b, (int)coreAlpha, 6);
         drawVerticalPetals(buf, mat, x, y, z, h * 0.82F, base * 1.28F, -spin * 0.55F, r, g, b, (int)softAlpha, 8);
         float bloom = 0.55F + 0.45F * grow;
         drawSoftDisc(buf, mat, x, y + 0.01F, z, base * 2.25F * bloom, r, g, b, (int)(42.0F * beam.alpha));
         drawSoftDisc(buf, mat, x, y + h * 0.98F, z, base * 0.92F * beam.alpha, r, g, b, (int)(28.0F * beam.alpha));

         for (int i = 0; i < 3; i++) {
            float wave = (beam.progress + (float)i * 0.22F) % 1.0F;
            float radius = base * (1.05F + wave * 2.25F);
            int alpha = (int)(52.0F * beam.alpha * (1.0F - wave));
            drawRing(buf, mat, x, y + (float)i * 0.025F, z, radius, 0.035F + wave * 0.045F, r, g, b, alpha);
         }
      }
   }

   private static void drawVerticalPetals(
      class_4588 buf, Matrix4f mat, float x, float y, float z, float h, float halfWidth, float spin, int r, int g, int b, int alpha, int petals
   ) {
      if (alpha > 0 && !(h <= 0.01F)) {
         for (int i = 0; i < petals; i++) {
            float ang = spin + (float)i / (float)petals * (float) (Math.PI * 2);
            float dx = class_3532.method_15362((double)ang) * halfWidth;
            float dz = class_3532.method_15374((double)ang) * halfWidth;
            int edgeAlpha = Math.max(0, alpha / 3);
            buf.method_22918(mat, x - dx, y, z - dz).method_1336(r, g, b, edgeAlpha);
            buf.method_22918(mat, x, y + h * 0.08F, z).method_1336(r, g, b, alpha);
            buf.method_22918(mat, x, y + h, z).method_1336(r, g, b, 0);
            buf.method_22918(mat, x + dx, y, z + dz).method_1336(r, g, b, edgeAlpha);
         }
      }
   }

   private static void drawSoftDisc(class_4588 buf, Matrix4f mat, float x, float y, float z, float radius, int r, int g, int b, int alpha) {
      if (alpha > 0 && !(radius <= 0.01F)) {
         int segments = 56;

         for (int i = 0; i < segments; i++) {
            float a0 = (float)i / (float)segments * (float) (Math.PI * 2);
            float a1 = (float)(i + 1) / (float)segments * (float) (Math.PI * 2);
            buf.method_22918(mat, x, y, z).method_1336(r, g, b, alpha);
            buf.method_22918(mat, x + class_3532.method_15362((double)a0) * radius, y, z + class_3532.method_15374((double)a0) * radius)
               .method_1336(r, g, b, 0);
            buf.method_22918(mat, x + class_3532.method_15362((double)a1) * radius, y, z + class_3532.method_15374((double)a1) * radius)
               .method_1336(r, g, b, 0);
            buf.method_22918(mat, x, y, z).method_1336(r, g, b, alpha);
         }
      }
   }

   private static void drawRing(class_4588 buf, Matrix4f mat, float x, float y, float z, float radius, float width, int r, int g, int b, int alpha) {
      if (alpha > 0 && !(radius <= width)) {
         int segments = 64;

         for (int i = 0; i < segments; i++) {
            float a0 = (float)i / (float)segments * (float) (Math.PI * 2);
            float a1 = (float)(i + 1) / (float)segments * (float) (Math.PI * 2);
            float x0 = class_3532.method_15362((double)a0);
            float z0 = class_3532.method_15374((double)a0);
            float x1 = class_3532.method_15362((double)a1);
            float z1 = class_3532.method_15374((double)a1);
            buf.method_22918(mat, x + x0 * (radius - width), y, z + z0 * (radius - width)).method_1336(r, g, b, 0);
            buf.method_22918(mat, x + x0 * radius, y, z + z0 * radius).method_1336(r, g, b, alpha);
            buf.method_22918(mat, x + x1 * radius, y, z + z1 * radius).method_1336(r, g, b, alpha);
            buf.method_22918(mat, x + x1 * (radius - width), y, z + z1 * (radius - width)).method_1336(r, g, b, 0);
         }
      }
   }

   private void drawShatter(class_4587 matrices, class_243 cam, class_4588 buf, KillEffect.KillBeam beam, int tr, int tg, int tb) {
      if (beam.alpha <= 0.01F) {
         return;
      }

      float t = class_3532.method_15363(beam.progress, 0.0F, 1.0F);
      float spread = t * t * (3.0F - 2.0F * t);
      float dt = spread * this.duration.getValue();
      int count = Math.max(40, Math.min(150, (int)(beam.radius * beam.radius * 55.0F) + 30));
      double halfW = beam.radius * 0.6;
      double height = beam.radius * 1.3;
      double cx = beam.x;
      double cy = beam.y + height * 0.5;
      double cz = beam.z;
      float themeR = tr / 255.0F;
      float themeG = tg / 255.0F;
      float themeB = tb / 255.0F;

      for (int i = 0; i < count; i++) {
         float life = 0.72F + hash01(beam.start, i, 12) * 0.28F;
         float lt = t / life;
         if (lt >= 1.0F) {
            continue;
         }

         double sx = cx + (hash01(beam.start, i, 0) * 2.0F - 1.0F) * halfW;
         double sy = beam.y + 0.08 + hash01(beam.start, i, 1) * (height - 0.12);
         double sz = cz + (hash01(beam.start, i, 2) * 2.0F - 1.0F) * halfW;

         float rx = (float)(sx - cx);
         float ry = (float)(sy - cy) * 0.7F + 0.9F;
         float rz = (float)(sz - cz);
         float rlen = (float)Math.sqrt(rx * rx + ry * ry + rz * rz);
         if (rlen < 1.0E-4F) {
            rlen = 1.0F;
         }

         float speed = 0.8F + hash01(beam.start, i, 5) * 1.5F;
         float jitter = 0.25F;
         double vx = rx / rlen * speed * 0.7 + (hash01(beam.start, i, 6) - 0.5F) * jitter;
         double vy = ry / rlen * speed * 0.5 + 1.3F + (hash01(beam.start, i, 7) - 0.5F) * jitter;
         double vz = rz / rlen * speed * 0.7 + (hash01(beam.start, i, 8) - 0.5F) * jitter;

         double px = sx + vx * dt;
         double py = sy + vy * dt - 0.9 * dt * dt;
         double pz = sz + vz * dt;

         float ax = hash01(beam.start, i, 3) * 2.0F - 1.0F;
         float ay = hash01(beam.start, i, 4) * 2.0F - 1.0F;
         float az = hash01(beam.start, i, 9) * 2.0F - 1.0F;
         float alen = (float)Math.sqrt(ax * ax + ay * ay + az * az);
         if (alen < 1.0E-4F) {
            ax = 0.0F;
            ay = 1.0F;
            az = 0.0F;
            alen = 1.0F;
         }

         float angle = (2.0F + hash01(beam.start, i, 10) * 7.0F) * dt * (hash01(beam.start, i, 11) < 0.5F ? -1.0F : 1.0F);
         Quaternionf rot = new Quaternionf(ax / alen, ay / alen, az / alen, angle);

         float shrink = (float)Math.pow(Math.max(0.0F, 1.0F - lt), 0.8);
         float half = (0.006F + hash01(beam.start, i, 13) * 0.016F) * shrink;
         if (half < 0.0015F) {
            continue;
         }

         float shade = 0.7F + hash01(beam.start, i, 14) * 0.55F;
         int rr = Math.min(255, (int)(themeR * shade * 255.0F));
         int gg = Math.min(255, (int)(themeG * shade * 255.0F));
         int bb = Math.min(255, (int)(themeB * shade * 255.0F));
         int alpha = (int)(beam.alpha * (1.0F - lt * 0.85F) * 255.0F);
         if (alpha <= 2) {
            continue;
         }

         matrices.method_22903();
         matrices.method_22904(px - cam.field_1352, py - cam.field_1351, pz - cam.field_1350);
         matrices.method_22907(rot);
         Matrix4f m = matrices.method_23760().method_23761();
         matrices.method_22909();
         drawShard(buf, m, half, rr, gg, bb, alpha);
      }
   }

   private static void drawShard(class_4588 buf, Matrix4f m, float h, int r, int g, int b, int a) {
      quad(buf, m, -h, h, -h, h, h, -h, h, h, h, -h, h, h, r, g, b, a, 1.0F);
      quad(buf, m, -h, -h, h, h, -h, h, h, -h, -h, -h, -h, h, r, g, b, a, 0.45F);
      quad(buf, m, h, -h, -h, h, h, -h, h, h, h, h, -h, h, r, g, b, a, 0.8F);
      quad(buf, m, -h, -h, h, -h, h, h, -h, h, -h, -h, -h, -h, r, g, b, a, 0.8F);
      quad(buf, m, -h, -h, h, h, -h, h, h, h, h, -h, h, h, r, g, b, a, 0.8F);
      quad(buf, m, h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, r, g, b, a, 0.65F);
   }

   private static void quad(
      class_4588 buf,
      Matrix4f m,
      float x0, float y0, float z0,
      float x1, float y1, float z1,
      float x2, float y2, float z2,
      float x3, float y3, float z3,
      int r, int g, int b, int a, float shade
   ) {
      int sr = Math.min(255, (int)(r * shade));
      int sg = Math.min(255, (int)(g * shade));
      int sb = Math.min(255, (int)(b * shade));
      buf.method_22918(m, x0, y0, z0).method_22913(0.0F, 0.0F).method_1336(sr, sg, sb, a);
      buf.method_22918(m, x1, y1, z1).method_22913(1.0F, 0.0F).method_1336(sr, sg, sb, a);
      buf.method_22918(m, x2, y2, z2).method_22913(1.0F, 1.0F).method_1336(sr, sg, sb, a);
      buf.method_22918(m, x3, y3, z3).method_22913(0.0F, 1.0F).method_1336(sr, sg, sb, a);
   }

   private static float hash01(long seed, int i, int k) {
      long z = seed * 0x9E3779B97F4A7C15L + (long)i * 0xBF58476D1CE4E5B9L + (long)k * 0x94D049BB133111EBL;
      z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
      z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
      z ^= z >>> 31;
      return (float)((z >>> 11) & 0xFFFFFFL) / (float)0x1000000L;
   }

   private static float smooth(float t) {
      t = class_3532.method_15363(t, 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private void clearState() {
      this.beams.clear();
      this.lastTarget = null;
      this.lastPoint = null;
      this.lastTargetId = -1;
      this.lastSpawnedId = -1;
   }

   @Environment(EnvType.CLIENT)
   private static class KillBeam {
      final double x;
      final double y;
      final double z;
      final float radius;
      final long start;
      final String mode;
      float alpha;
      float progress;

      KillBeam(KillEffect.KillPoint point, String mode) {
         this.x = point.pos.field_1352;
         this.y = point.pos.field_1351;
         this.z = point.pos.field_1350;
         this.radius = point.radius;
         this.start = System.currentTimeMillis();
         this.mode = mode;
      }
   }

   @Environment(EnvType.CLIENT)
   private static record KillPoint(class_243 pos, float radius) {
   }
}
