package ru.mentions.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.class_5596;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10799;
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
import net.minecraft.class_7833;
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
      this, "Effect", "Beam", "Lightning", "Shockwave", "Impact", "Inferno", "Spirit", "Vortex", "Shatter"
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
   private static final RenderPipeline LIGHTNING_PIPELINE = killPipeline("kill_lightning");
   private static final class_1921 LIGHTNING_LAYER = killLayer("kill_lightning", LIGHTNING_PIPELINE);
   private static final RenderPipeline IMPACT_PIPELINE = killPipeline("kill_impact");
   private static final class_1921 IMPACT_LAYER = killLayer("kill_impact", IMPACT_PIPELINE);
   private static final RenderPipeline SHOCKWAVE_PIPELINE = killPipeline("kill_shockwave");
   private static final class_1921 SHOCKWAVE_LAYER = killLayer("kill_shockwave", SHOCKWAVE_PIPELINE);
   private static final RenderPipeline INFERNO_PIPELINE = killPipeline("kill_inferno");
   private static final class_1921 INFERNO_LAYER = killLayer("kill_inferno", INFERNO_PIPELINE);
   private static final RenderPipeline SPIRIT_PIPELINE = killPipeline("kill_spirit");
   private static final class_1921 SPIRIT_LAYER = killLayer("kill_spirit", SPIRIT_PIPELINE);
   private static final RenderPipeline VORTEX_PIPELINE = killPipeline("kill_vortex");
   private static final class_1921 VORTEX_LAYER = killLayer("kill_vortex", VORTEX_PIPELINE);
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
         boolean anyBeam = false;
         boolean anyLightning = false;
         boolean anyImpact = false;
         boolean anyShockwave = false;
         boolean anyInferno = false;
         boolean anySpirit = false;
         boolean anyVortex = false;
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
               switch (beam.mode) {
                  case MODE_LIGHTNING:
                     anyLightning = true;
                     anyImpact = true;
                     break;
                  case MODE_SHOCKWAVE:
                     anyShockwave = true;
                     break;
                  case MODE_IMPACT:
                     anyImpact = true;
                     break;
                  case MODE_INFERNO:
                     anyInferno = true;
                     break;
                  case MODE_SPIRIT:
                     anySpirit = true;
                     break;
                  case MODE_VORTEX:
                     anyVortex = true;
                     break;
                  case MODE_SHATTER:
                     anyShatter = true;
                     break;
                  default:
                     anyBeam = true;
               }
            }
         }

         if (!this.beams.isEmpty()) {
            class_4587 matrices = e.getMatrixStack();
            Matrix4f mat = matrices.method_23760().method_23761();
            class_243 cam = mc.field_1773.method_19418().method_71156();
            float yaw = mc.field_1773.method_19418().method_19330();
            float pulse = 0.9F + 0.1F * class_3532.method_15374((double)((float)(now % 1600L) / 1600.0F * (float) (Math.PI * 2)));
            class_4598 immediate = class_4597.method_22991(this.allocator);

            if (anyBeam) {
               class_4588 buf = immediate.method_73477(BEAM_LAYER);

               for (KillEffect.KillBeam beam : this.beams) {
                  if (MODE_BEAM.equals(beam.mode)) {
                     this.drawBeam(buf, mat, cam, beam, cr, cg, cb, pulse);
                  }
               }
            }

            if (anyLightning) {
               class_4588 lightning = immediate.method_73477(LIGHTNING_LAYER);
               class_4588 impact = immediate.method_73477(IMPACT_LAYER);

               for (KillEffect.KillBeam beam : this.beams) {
                  if (MODE_LIGHTNING.equals(beam.mode)) {
                     Matrix4f billboard = billboardMatrix(matrices, cam, beam.x, beam.y + 0.02, beam.z, yaw);
                     float height = this.beamHeight.getValue() + 6.0F;
                     float halfWidth = Math.max(0.5F, this.beamWidth.getValue() * 2.0F);
                     drawVertical(lightning, billboard, halfWidth, height, beam, cr, cg, cb);
                     Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.05, beam.z);
                     drawGround(impact, ground, 2.0F, beam, cr, cg, cb);
                  }
               }
            }

            if (anyShockwave) {
               class_4588 shockwave = immediate.method_73477(SHOCKWAVE_LAYER);

               for (KillEffect.KillBeam beam : this.beams) {
                  if (MODE_SHOCKWAVE.equals(beam.mode)) {
                     Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.05, beam.z);
                     drawGround(shockwave, ground, 5.0F, beam, cr, cg, cb);
                  }
               }
            }

            if (anyImpact) {
               class_4588 impact = immediate.method_73477(IMPACT_LAYER);

               for (KillEffect.KillBeam beam : this.beams) {
                  if (MODE_IMPACT.equals(beam.mode)) {
                     Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.05, beam.z);
                     drawGround(impact, ground, 3.0F, beam, cr, cg, cb);
                  }
               }
            }

            if (anyInferno) {
               class_4588 inferno = immediate.method_73477(INFERNO_LAYER);

               for (KillEffect.KillBeam beam : this.beams) {
                  if (MODE_INFERNO.equals(beam.mode)) {
                     Matrix4f billboard = billboardMatrix(matrices, cam, beam.x, beam.y + 0.02, beam.z, yaw);
                     float height = Math.max(2.5F, this.beamHeight.getValue() * 0.8F);
                     float halfWidth = Math.max(0.8F, this.beamWidth.getValue() * 3.0F);
                     drawVertical(inferno, billboard, halfWidth, height, beam, cr, cg, cb);
                  }
               }
            }

            if (anySpirit) {
               class_4588 spirit = immediate.method_73477(SPIRIT_LAYER);

               for (KillEffect.KillBeam beam : this.beams) {
                  if (MODE_SPIRIT.equals(beam.mode)) {
                     float rise = smooth(beam.progress) * 1.6F;
                     Matrix4f billboard = billboardMatrix(matrices, cam, beam.x, beam.y + 0.6 + rise, beam.z, yaw);
                     drawVertical(spirit, billboard, 1.1F, 2.4F, beam, cr, cg, cb);
                  }
               }
            }

            if (anyVortex) {
               class_4588 vortex = immediate.method_73477(VORTEX_LAYER);

               for (KillEffect.KillBeam beam : this.beams) {
                  if (MODE_VORTEX.equals(beam.mode)) {
                     Matrix4f ground = groundMatrix(matrices, cam, beam.x, beam.y + 0.05, beam.z);
                     drawGround(vortex, ground, 4.0F, beam, cr, cg, cb);
                  }
               }
            }

            if (anyShatter) {
               class_4588 shatter = immediate.method_73477(SHATTER_LAYER);

               for (KillEffect.KillBeam beam : this.beams) {
                  if (MODE_SHATTER.equals(beam.mode)) {
                     this.drawShatter(matrices, cam, shatter, beam, cr, cg, cb);
                  }
               }
            }

            immediate.method_22993();
         }
      }
   }

   private static Matrix4f billboardMatrix(class_4587 matrices, class_243 cam, double x, double y, double z, float yaw) {
      matrices.method_22903();
      matrices.method_22904(x - cam.field_1352, y - cam.field_1351, z - cam.field_1350);
      matrices.method_22907(class_7833.field_40716.rotationDegrees(-yaw + 180.0F));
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

   private static void drawVertical(class_4588 buf, Matrix4f m, float halfWidth, float height, KillEffect.KillBeam beam, int r, int g, int b) {
      if (!(beam.alpha <= 0.01F) && !(height <= 0.01F) && !(halfWidth <= 0.01F)) {
         int time = (int)(class_3532.method_15363(beam.progress, 0.0F, 1.0F) * 255.0F);
         buf.method_22918(m, -halfWidth, 0.0F, 0.0F).method_22913(0.0F, 1.0F).method_1336(r, g, b, time);
         buf.method_22918(m, halfWidth, 0.0F, 0.0F).method_22913(1.0F, 1.0F).method_1336(r, g, b, time);
         buf.method_22918(m, halfWidth, height, 0.0F).method_22913(1.0F, 0.0F).method_1336(r, g, b, time);
         buf.method_22918(m, -halfWidth, height, 0.0F).method_22913(0.0F, 0.0F).method_1336(r, g, b, time);
      }
   }

   private static void drawGround(class_4588 buf, Matrix4f m, float halfSize, KillEffect.KillBeam beam, int r, int g, int b) {
      if (!(beam.alpha <= 0.01F) && !(halfSize <= 0.01F)) {
         int time = (int)(class_3532.method_15363(beam.progress, 0.0F, 1.0F) * 255.0F);
         buf.method_22918(m, -halfSize, 0.0F, -halfSize).method_22913(0.0F, 0.0F).method_1336(r, g, b, time);
         buf.method_22918(m, -halfSize, 0.0F, halfSize).method_22913(0.0F, 1.0F).method_1336(r, g, b, time);
         buf.method_22918(m, halfSize, 0.0F, halfSize).method_22913(1.0F, 1.0F).method_1336(r, g, b, time);
         buf.method_22918(m, halfSize, 0.0F, -halfSize).method_22913(1.0F, 0.0F).method_1336(r, g, b, time);
      }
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
      int count = Math.max(30, Math.min(110, (int)(beam.radius * beam.radius * 38.0F) + 20));
      double halfW = beam.radius * 0.6;
      double height = beam.radius * 1.3;
      double cx = beam.x;
      double cy = beam.y + height * 0.5;
      double cz = beam.z;
      float themeR = tr / 255.0F;
      float themeG = tg / 255.0F;
      float themeB = tb / 255.0F;
      float colorMix = smooth(class_3532.method_15363(t * 1.5F, 0.0F, 1.0F));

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
         float half = (0.03F + hash01(beam.start, i, 13) * 0.08F) * shrink;
         if (half < 0.004F) {
            continue;
         }

         int sc = Color.HSBtoRGB(hash01(beam.start, i, 14), 0.65F + hash01(beam.start, i, 15) * 0.3F, 1.0F);
         float sr = (sc >> 16 & 0xFF) / 255.0F;
         float sg = (sc >> 8 & 0xFF) / 255.0F;
         float sb = (sc & 0xFF) / 255.0F;
         int rr = (int)((sr + (themeR - sr) * colorMix) * 255.0F);
         int gg = (int)((sg + (themeG - sg) * colorMix) * 255.0F);
         int bb = (int)((sb + (themeB - sb) * colorMix) * 255.0F);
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
