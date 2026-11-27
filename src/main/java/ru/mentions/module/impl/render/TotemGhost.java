package ru.mentions.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.class_5596;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10799;
import net.minecraft.class_12247;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1921;
import net.minecraft.class_2350;
import net.minecraft.class_243;
import net.minecraft.class_2663;
import net.minecraft.class_290;
import net.minecraft.class_2960;
import net.minecraft.class_3532;
import net.minecraft.class_3959;
import net.minecraft.class_3965;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_4597;
import net.minecraft.class_4608;
import net.minecraft.class_7833;
import net.minecraft.class_9799;
import net.minecraft.class_239.class_240;
import net.minecraft.class_3959.class_242;
import net.minecraft.class_3959.class_3960;
import net.minecraft.class_4597.class_4598;
import org.joml.Matrix4f;
import ru.mentions.manager.event_impl.EventPacket;
import ru.mentions.manager.event_impl.EventRender3D;
import ru.mentions.manager.event_impl.WorldLoadEvent;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.preview.ModulePreview;
import ru.mentions.module.api.preview.PreviewContext;
import ru.mentions.module.api.preview.PreviewSettings;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ButtonSetting;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.colors.ColorUtil;
import ru.mentions.utils.render.RenderPipelineHelper;

@ModuleInfo(
   name = "Totem Ghost",
   desc = "Призрак модельки при лопании тотема",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class TotemGhost extends Module implements ModulePreview {
   public ButtonSetting previewButton = PreviewSettings.button(this);
   public ModeSetting mode = new ModeSetting(this, "Режим", "Ghost", "Thunder Shatter");
   public ModeSetting typeColor = new ModeSetting(this, "Режим цвета", "Тема", "Свой");
   public ColorSetting tintColor = new ColorSetting(this, "Цвет", -16711681).setVisible(() -> this.typeColor.is("Свой"));
   public SliderSetting rise = new SliderSetting(this, "Высота подъёма", 2.0F, 0.5F, 4.0F, 0.1F).setVisible(() -> this.mode.is("Ghost"));
   public SliderSetting duration = new SliderSetting(this, "Длительность", 2.0F, 0.8F, 4.0F, 0.1F);
   public SliderSetting shards = new SliderSetting(this, "Осколки", 14.0F, 6.0F, 26.0F, 1.0F).setVisible(() -> this.mode.is("Thunder Shatter"));
   public SliderSetting burstPower = new SliderSetting(this, "Сила взрыва", 1.0F, 0.5F, 1.7F, 0.1F).setVisible(() -> this.mode.is("Thunder Shatter"));
   public BooleanSetting flash = new BooleanSetting(this, "Вспышка", true).setVisible(() -> this.mode.is("Thunder Shatter"));
   public BooleanSetting shockwaves = new BooleanSetting(this, "Ударные волны", true).setVisible(() -> this.mode.is("Thunder Shatter"));
   public BooleanSetting glassTrails = new BooleanSetting(this, "Шлейфы осколков", true).setVisible(() -> this.mode.is("Thunder Shatter"));
   public BooleanSetting groundScatter = new BooleanSetting(this, "Искры на земле", true).setVisible(() -> this.mode.is("Thunder Shatter"));
   private final PreviewSettings previewSettings = PreviewSettings.of(this, 4.0F, 0.0F, 3.0F);
   private static final float[][] PARTS = new float[][]{
      {-0.25F, 1.5F, -0.25F, 0.25F, 2.0F, 0.25F},
      {-0.25F, 0.75F, -0.125F, 0.25F, 1.5F, 0.125F},
      {0.25F, 0.75F, -0.125F, 0.5F, 1.5F, 0.125F},
      {-0.5F, 0.75F, -0.125F, -0.25F, 1.5F, 0.125F},
      {0.0F, 0.0F, -0.125F, 0.25F, 0.75F, 0.125F},
      {-0.25F, 0.0F, -0.125F, 0.0F, 0.75F, 0.125F}
   };
   private static final float[][] PIVOTS = new float[][]{
      {0.0F, 1.5F, 0.0F}, {0.0F, 0.75F, 0.0F}, {0.375F, 1.4F, 0.0F}, {-0.375F, 1.4F, 0.0F}, {0.125F, 0.75F, 0.0F}, {-0.125F, 0.75F, 0.0F}
   };
   private static final int PART_COUNT = PARTS.length;
   private static final int[][] FACES = new int[][]{{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
   private static final int[][] EDGES = new int[][]{{0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
   private final List<TotemGhost.Ghost> ghosts = new ArrayList<>();
   private final List<TotemGhost.ThunderBurst> bursts = new ArrayList<>();
   private static final double SHATTER_GRAVITY = 9.3;
   private static final int MAX_BURSTS = 4;
   private final class_9799 allocator = new class_9799(16384);
   private static final class_2960 GLOW_TEXTURE_BIG = class_2960.method_60655("client", "textures/visuals/particles_1.png");
   private static final class_2960 GLOW_TEXTURE_SMALL = class_2960.method_60655("client", "textures/visuals/particles_2.png");
   private static final RenderPipeline FILL_PIPELINE = RenderPipelineHelper.invokeMethod67887(
      RenderPipeline.builder(new Snippet[]{RenderPipelineHelper.getField56860()})
         .withLocation(class_2960.method_60655("client", "totem_ghost_fill"))
         .withVertexFormat(class_290.field_1576, class_5596.field_27382)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final class_1921 FILL_LAYER = RenderPipelineHelper.invokeMethod75940(
      "totem_ghost_fill", class_12247.method_75927(FILL_PIPELINE).method_75937().method_75929(4096).method_75938()
   );
   private static final RenderPipeline LINE_PIPELINE = RenderPipelineHelper.invokeMethod67887(
      RenderPipeline.builder(new Snippet[]{RenderPipelineHelper.getField56860()})
         .withLocation(class_2960.method_60655("client", "totem_ghost_lines"))
         .withVertexFormat(class_290.field_1576, class_5596.field_29344)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final class_1921 LINE_LAYER = RenderPipelineHelper.invokeMethod75940(
      "totem_ghost_lines", class_12247.method_75927(LINE_PIPELINE).method_75929(4096).method_75938()
   );
   private static final RenderPipeline GLOW_PIPELINE = RenderPipelineHelper.invokeMethod67887(
      RenderPipeline.builder(new Snippet[]{RenderPipelineHelper.getField56864()})
         .withLocation(class_2960.method_60655("client", "totem_ghost_glow"))
         .withVertexFormat(class_290.field_1575, class_5596.field_27382)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final class_1921 GLOW_LAYER_BIG = RenderPipelineHelper.invokeMethod75940(
      "totem_ghost_glow_big",
      class_12247.method_75927(GLOW_PIPELINE).method_75934("Sampler0", GLOW_TEXTURE_BIG).method_75937().method_75929(1024).method_75938()
   );
   private static final class_1921 GLOW_LAYER_SMALL = RenderPipelineHelper.invokeMethod75940(
      "totem_ghost_glow_small",
      class_12247.method_75927(GLOW_PIPELINE).method_75934("Sampler0", GLOW_TEXTURE_SMALL).method_75937().method_75929(1024).method_75938()
   );

   public int getColor() {
      return this.typeColor.is("Тема") ? ColorUtil.getClientColor1(1) : this.tintColor.getValue();
   }

   @Override
   public void toggle() {
      super.toggle();
      this.ghosts.clear();
      this.bursts.clear();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent e) {
      this.ghosts.clear();
      this.bursts.clear();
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
      this.spawnGhost(ctx.dummy());
   }

   @Override
   public void previewStop() {
      this.ghosts.clear();
      this.bursts.clear();
   }

   @EventHandler
   public void onPacket(EventPacket e) {
      if (e.getPacket() instanceof class_2663 packet) {
         if (packet.method_11470() == 35) {
            if (mc.field_1687 != null) {
               class_1297 entity = packet.method_11469(mc.field_1687);
               if (entity != null) {
                  this.spawnGhost(entity);
               }
            }
         }
      }
   }

   public void spawnGhost(class_1297 entity) {
      if (this.isEnabled() && entity != null) {
         if (this.mode.is("Thunder Shatter")) {
            this.spawnThunderShatter(entity);
         } else {
            TotemGhost.Ghost g = new TotemGhost.Ghost(entity.method_73189(), entity.method_36454());
            if (entity instanceof class_1309 le) {
               g.bodyYaw = le.method_73188();
               g.headYawDeg = class_3532.method_15363(class_3532.method_15393(le.method_5791() - le.method_73188()), -75.0F, 75.0F);
               float limbAngle = le.field_42108.method_48569();
               float limbDist = Math.min(le.field_42108.method_48566(), 1.0F);
               g.partPitchDeg[0] = le.method_36455();
               g.partPitchDeg[2] = (float)Math.toDegrees(
                  (double)(class_3532.method_15362((double)(limbAngle * 0.6662F + (float) Math.PI)) * 2.0F * limbDist * 0.5F)
               );
               g.partPitchDeg[3] = (float)Math.toDegrees((double)(class_3532.method_15362((double)(limbAngle * 0.6662F)) * 2.0F * limbDist * 0.5F));
               g.partPitchDeg[4] = (float)Math.toDegrees((double)(class_3532.method_15362((double)(limbAngle * 0.6662F)) * 1.4F * limbDist));
               g.partPitchDeg[5] = (float)Math.toDegrees((double)(class_3532.method_15362((double)(limbAngle * 0.6662F + (float) Math.PI)) * 1.4F * limbDist));
            } else {
               g.bodyYaw = entity.method_36454();
            }

            this.ghosts.add(g);
         }
      }
   }

   private void spawnThunderShatter(class_1297 entity) {
      if (mc.field_1724 != null && !(entity.method_5858(mc.field_1724) > 4096.0)) {
         long nowNanos = System.nanoTime();
         long seedBits = entity instanceof class_1657 p ? p.method_5667().getLeastSignificantBits() : (long)entity.method_5628();
         Random random = new Random(nowNanos ^ seedBits);
         class_243 center = entity.method_73189().method_1031(0.0, (double)entity.method_17682() * 0.53, 0.0);
         int count = this.shards.getValue().intValue();
         float power = this.burstPower.getValue();
         List<TotemGhost.Shard> shardList = new ArrayList<>(count);

         for (int i = 0; i < count; i++) {
            double angle = ((double)i + random.nextDouble() * 0.38) * (Math.PI * 2.0) / (double)count;
            class_243 dir = new class_243(Math.cos(angle), 0.0, Math.sin(angle));
            class_243 vel = dir.method_1021((0.7 + random.nextDouble() * 0.65) * (double)power)
               .method_1031(0.0, (0.35 + random.nextDouble() * 0.78) * (double)power, 0.0);
            shardList.add(
               new TotemGhost.Shard(
                  center.method_1019(dir.method_1021(0.1 + random.nextDouble() * 0.11)),
                  vel,
                  angle,
                  0.043 + random.nextDouble() * 0.035,
                  3.0 + random.nextDouble() * 5.0
               )
            );
         }

         if (this.bursts.size() >= MAX_BURSTS) {
            this.bursts.remove(0);
         }

         this.bursts.add(new TotemGhost.ThunderBurst(entity, center, nowNanos, shardList, new ArrayList<>(), random));
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D e) {
      if (mc.field_1724 != null && mc.field_1687 != null) {
         if (!this.bursts.isEmpty()) {
            this.renderThunderShatter(e);
         }

         if (!this.ghosts.isEmpty()) {
         long now = System.currentTimeMillis();
         long durMs = (long)(this.duration.getValue() * 1000.0F);
         float riseH = this.rise.getValue();
         int baseColor = this.getColor();
         int cr = baseColor >> 16 & 0xFF;
         int cg = baseColor >> 8 & 0xFF;
         int cb = baseColor & 0xFF;
         class_4587 matrices = e.getMatrixStack();
         class_243 cam = mc.field_1773.method_19418().method_71156();
         Iterator<TotemGhost.Ghost> it = this.ghosts.iterator();

         while (it.hasNext()) {
            TotemGhost.Ghost g = it.next();
            float t = (float)(now - g.start) / (float)durMs;
            if (t >= 1.0F) {
               it.remove();
            } else {
               float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
               float fadeIn = Math.min(t * 8.0F, 1.0F);
               float fadeOut = t > 0.55F ? 1.0F - (t - 0.55F) / 0.45F : 1.0F;
               g.alphaValue = fadeIn * fadeOut;
               double gx = g.x - cam.field_1352;
               double gy = g.y - cam.field_1351 + (double)(ease * riseH);
               double gz = g.z - cam.field_1350;
               matrices.method_22903();
               matrices.method_22904(gx, gy, gz);
               matrices.method_22907(class_7833.field_40716.rotationDegrees(-g.bodyYaw + t * 40.0F));

               for (int i = 0; i < PART_COUNT; i++) {
                  float pitch = g.partPitchDeg[i];
                  float yawOff = i == 0 ? g.headYawDeg : 0.0F;
                  if (pitch == 0.0F && yawOff == 0.0F) {
                     g.partMatrices[i].set(matrices.method_23760().method_23761());
                  } else {
                     float[] pv = PIVOTS[i];
                     matrices.method_22903();
                     matrices.method_46416(pv[0], pv[1], pv[2]);
                     if (yawOff != 0.0F) {
                        matrices.method_22907(class_7833.field_40716.rotationDegrees(-yawOff));
                     }

                     if (pitch != 0.0F) {
                        matrices.method_22907(class_7833.field_40714.rotationDegrees(pitch));
                     }

                     matrices.method_46416(-pv[0], -pv[1], -pv[2]);
                     g.partMatrices[i].set(matrices.method_23760().method_23761());
                     matrices.method_22909();
                  }
               }

               matrices.method_22909();
               matrices.method_22903();
               matrices.method_22904(gx, gy + 1.1, gz);
               matrices.method_22907(mc.field_1773.method_19418().method_23767());
               g.glowMatrix.set(matrices.method_23760().method_23761());
               matrices.method_22909();
            }
         }

         if (!this.ghosts.isEmpty()) {
            class_4598 immediate = class_4597.method_22991(this.allocator);
            class_4588 buf = immediate.method_73477(FILL_LAYER);

            for (TotemGhost.Ghost g : this.ghosts) {
               int alpha = (int)(g.alphaValue * 0.25F * 255.0F);
               if (alpha > 0) {
                  for (int ix = 0; ix < PART_COUNT; ix++) {
                     drawBoxFill(buf, g.partMatrices[ix], PARTS[ix], cr, cg, cb, alpha);
                  }
               }
            }

            buf = immediate.method_73477(LINE_LAYER);

            for (TotemGhost.Ghost gx : this.ghosts) {
               int alpha = (int)(gx.alphaValue * 0.45F * 255.0F);
               if (alpha > 0) {
                  for (int ix = 0; ix < PART_COUNT; ix++) {
                     drawBoxLines(buf, gx.partMatrices[ix], PARTS[ix], cr, cg, cb, alpha);
                  }
               }
            }

            buf = immediate.method_73477(GLOW_LAYER_BIG);

            for (TotemGhost.Ghost gxx : this.ghosts) {
               drawGlow(buf, gxx.glowMatrix, cr, cg, cb, (int)(110.0F * gxx.alphaValue), 1.5F);
            }

            buf = immediate.method_73477(GLOW_LAYER_SMALL);

            for (TotemGhost.Ghost gxx : this.ghosts) {
               drawGlow(buf, gxx.glowMatrix, cr, cg, cb, (int)(160.0F * gxx.alphaValue), 0.7F);
            }

            immediate.method_22993();
         }
         }
      }
   }

   private void renderThunderShatter(EventRender3D e) {
      long nowNanos = System.nanoTime();
      double durNanos = (double)this.duration.getValue() * 1.0E9;
      int baseColor = this.getColor();
      int accentColor = -1307;
      class_243 cam = mc.field_1773.method_19418().method_71156();
      Matrix4f mat = e.getMatrixStack().method_23760().method_23761();
      class_4598 immediate = class_4597.method_22991(this.allocator);
      class_4588 fillBuf = immediate.method_73477(FILL_LAYER);

      for (int idx = this.bursts.size() - 1; idx >= 0; idx--) {
         TotemGhost.ThunderBurst burst = this.bursts.get(idx);
         double progress = (double)(nowNanos - burst.started) / durNanos;
         if (progress >= 1.0) {
            this.bursts.remove(idx);
         } else if (!(burst.center.method_1025(mc.field_1724.method_73189()) > 4900.0)) {
            double dt = Math.max(0.0, Math.min(0.05, (double)(nowNanos - burst.lastFrame) / 1.0E9));
            burst.lastFrame = nowNanos;
            this.advanceBurst(burst, dt, nowNanos);
            this.drawThunderBurst(fillBuf, fillBuf, mat, cam, burst, progress, nowNanos, baseColor, accentColor);
            if (this.shockwaves.getValue()) {
               this.drawBodyLightning(fillBuf, fillBuf, mat, cam, burst, (double)(nowNanos - burst.started) / 1.0E9, e.getTickDelta(), baseColor, accentColor);
            }
         }
      }

      immediate.method_22993();
   }

   private void advanceBurst(TotemGhost.ThunderBurst burst, double dt, long nowNanos) {
      for (TotemGhost.Shard shard : burst.shards) {
         if (shard.landedAt == 0L) {
            class_243 nextVel = shard.velocity.method_1031(0.0, -SHATTER_GRAVITY * dt, 0.0);
            class_243 nextPos = shard.position.method_1019(nextVel.method_1021(dt));
            if (nextVel.field_1351 < 0.0) {
               class_3965 hit = mc.field_1687
                  .method_17742(new class_3959(shard.position, nextPos.method_1031(0.0, -0.025, 0.0), class_3960.field_17558, class_242.field_1348, mc.field_1724));
               if (hit.method_17783() == class_240.field_1332 && hit.method_17780() == class_2350.field_11036) {
                  shard.position = hit.method_17784().method_1031(0.0, 0.014, 0.0);
                  shard.velocity = class_243.field_1353;
                  shard.landedAt = nowNanos;
                  if (this.groundScatter.getValue() && burst.dust.size() < 100) {
                     for (int i = 0; i < 3; i++) {
                        double a = shard.angle + (double)(i - 1) * 1.5 + burst.random.nextDouble() * 0.5;
                        class_243 dustVel = new class_243(Math.cos(a) * 0.35, 0.22 + burst.random.nextDouble() * 0.4, Math.sin(a) * 0.35);
                        burst.dust.add(new TotemGhost.Dust(shard.position, dustVel, nowNanos, 0.34 + burst.random.nextDouble() * 0.24));
                     }
                  }
                  continue;
               }
            }

            shard.position = nextPos;
            shard.velocity = nextVel.method_1021(0.997);
            shard.angle += shard.spin * dt;
         }
      }

      for (TotemGhost.Dust dust : burst.dust) {
         if ((double)(nowNanos - dust.started) <= dust.life * 1.0E9) {
            class_243 nextVel = dust.velocity.method_1031(0.0, -6.696 * dt, 0.0);
            class_243 nextPos = dust.position.method_1019(nextVel.method_1021(dt));
            if (nextVel.field_1351 < 0.0) {
               class_3965 hit = mc.field_1687
                  .method_17742(new class_3959(dust.position, nextPos.method_1031(0.0, -0.015, 0.0), class_3960.field_17558, class_242.field_1348, mc.field_1724));
               if (hit.method_17783() == class_240.field_1332 && hit.method_17780() == class_2350.field_11036) {
                  nextPos = hit.method_17784().method_1031(0.0, 0.009, 0.0);
                  nextVel = new class_243(nextVel.field_1352 * 0.58, -nextVel.field_1351 * 0.13, nextVel.field_1350 * 0.58);
               }
            }

            dust.position = nextPos;
            dust.velocity = nextVel;
         }
      }

      burst.dust.removeIf(d -> (double)(nowNanos - d.started) > d.life * 1.0E9);
   }

   private void drawThunderBurst(
      class_4588 fillBuf,
      class_4588 lineBuf,
      Matrix4f mat,
      class_243 cam,
      TotemGhost.ThunderBurst burst,
      double progress,
      long nowNanos,
      int baseColor,
      int accentColor
   ) {
      double power = (double)this.burstPower.getValue();
      float boltAlpha = (float)Math.max(0.0, 1.0 - smooth(progress / 0.46));

      if (this.flash.getValue() && progress < 0.18) {
         float flashAlpha = (float)(Math.sin(Math.PI * progress / 0.18) * 0.88);
         double radius = (0.18 + easeOut(progress / 0.18) * 0.83) * power;

         for (int i = 0; i < 8; i++) {
            double a = (double)i / 8.0 * (Math.PI * 2.0) + 0.13;
            class_243 target = burst.center.method_1031(Math.cos(a) * radius, Math.sin(a * 2.0) * radius * 0.3, Math.sin(a) * radius);
            drawBolt(lineBuf, mat, cam, burst.center, target, 0.11, burst.seed + (double)i * 11.7, flashAlpha, i % 3 == 0 ? accentColor : baseColor);
         }

         double sine = Math.sin(Math.PI * progress / 0.18);
         for (int i = 0; i < 5; i++) {
            double a = (double)i * (Math.PI * 2.0) / 5.0;
            class_243 p2 = new class_243(Math.cos(a) * radius * 0.42, 0.0, Math.sin(a) * radius * 0.42);
            drawFacet(
               fillBuf,
               mat,
               cam,
               burst.center.method_1031(0.0, radius * 0.45, 0.0),
               burst.center.method_1019(p2),
               burst.center.method_1019(p2.method_1021(0.5)).method_1031(0.0, -radius * 0.25, 0.0),
               accentColor,
               (float)(0.16 * sine)
            );
         }
      }

      if (progress < 0.43) {
         for (int i = 0; i < burst.shards.size(); i++) {
            TotemGhost.Shard shard = burst.shards.get(i);
            if (shard.landedAt == 0L) {
               if ((i & 1) == 0) {
                  drawBolt(lineBuf, mat, cam, burst.center, shard.position, 0.072, shard.seed * 31.0 + burst.seed, boltAlpha * 0.66F, baseColor);
               }
               if (i % 3 == 0 && i + 1 < burst.shards.size()) {
                  TotemGhost.Shard next = burst.shards.get(i + 1);
                  if (next.landedAt == 0L) {
                     drawBolt(lineBuf, mat, cam, shard.position, next.position, 0.052, shard.seed * 17.0, boltAlpha * 0.43F, accentColor);
                  }
               }
            }
         }
      }

      for (TotemGhost.Shard shard : burst.shards) {
         double landedAge = shard.landedAt == 0L ? 0.0 : (double)(nowNanos - shard.landedAt) / 1.0E9;
         double alpha = shard.landedAt == 0L
            ? smooth(progress / 0.08) * (1.0 - smooth((progress - 0.62) / 0.38))
            : 1.0 - smooth(landedAge / 0.24);
         if (alpha > 0.001) {
            class_243 forward = shard.landedAt == 0L && shard.velocity.method_1027() > 0.01
               ? shard.velocity.method_1029()
               : new class_243(Math.cos(shard.angle), 0.15, Math.sin(shard.angle)).method_1029();
            class_243 side = new class_243(-Math.sin(shard.angle), 0.0, Math.cos(shard.angle));
            class_243 tip = shard.position.method_1019(forward.method_1021(shard.size * 1.9));
            class_243 left = shard.position.method_1019(side.method_1021(shard.size * 0.45));
            class_243 right = shard.position.method_1020(side.method_1021(shard.size * 0.45));
            drawGlassShard(fillBuf, lineBuf, mat, cam, tip, left, right, baseColor, (float)alpha);

            if (this.glassTrails.getValue() && shard.landedAt == 0L) {
               drawBolt(
                  lineBuf,
                  mat,
                  cam,
                  shard.position,
                  shard.position.method_1020(forward.method_1021(shard.size * 1.5)),
                  0.024,
                  shard.seed * 23.3,
                  (float)(alpha * 0.52),
                  baseColor
               );
            }

            if (this.groundScatter.getValue() && shard.landedAt != 0L && landedAge < 0.18) {
               float sparkAlpha = (float)((1.0 - smooth(landedAge / 0.18)) * 0.78);
               for (int j = 0; j < 3; j++) {
                  double a = shard.angle + (double)j * (Math.PI * 2.0) / 3.0;
                  class_243 end = shard.position.method_1031(Math.cos(a) * 0.16, 0.025 + (double)j * 0.016, Math.sin(a) * 0.16);
                  drawBolt(lineBuf, mat, cam, shard.position.method_1031(0.0, 0.018, 0.0), end, 0.044, shard.seed * 40.0 + (double)(j * 9), sparkAlpha, j == 0 ? accentColor : baseColor);
               }
            }
         }
      }

      if (this.groundScatter.getValue()) {
         for (TotemGhost.Dust dust : burst.dust) {
            double age = (double)(nowNanos - dust.started) / (dust.life * 1.0E9);
            double fade = 1.0 - smooth(age);
            double h = 0.009 + 0.017 * (1.0 - age);
            drawSparkBeam(fillBuf, mat, cam, dust.position, h, 0.004, baseColor, (float)(0.62 * fade));
         }
      }
   }

   private void drawBodyLightning(
      class_4588 fillBuf,
      class_4588 lineBuf,
      Matrix4f mat,
      class_243 cam,
      TotemGhost.ThunderBurst burst,
      double elapsedSec,
      float tickDelta,
      int baseColor,
      int accentColor
   ) {
      if (elapsedSec >= 0.0 && elapsedSec < 1.0 && !burst.owner.method_31481() && burst.owner.method_5805() && mc.field_1687 != null && mc.field_1687.method_8469(burst.owner.method_5628()) == burst.owner) {
         if (burst.owner != mc.field_1724 || !mc.field_1690.method_31044().method_31034()) {
            double fadeIn = smooth(elapsedSec / 0.085);
            double fadeOut = 1.0 - smooth((elapsedSec - 0.72) / 0.28);
            float alpha = (float)(fadeIn * fadeOut);
            if (alpha >= 0.005F) {
               class_1297 owner = burst.owner;
               class_243 pos = owner.method_73189();
               double yawRad = Math.toRadians((double)owner.method_36454());
               double height = Math.max(0.52, (double)owner.method_17682());
               double width = Math.max(0.25, (double)owner.method_17681() * 0.57 + 0.065);
               double baseAngle = elapsedSec * Math.PI * 3.75 + yawRad;

               for (int strand = 0; strand < 3; strand++) {
                  double strandOff = (double)strand * (Math.PI * 2.0) / 3.0;
                  class_243 prev = null;

                  for (int step = 0; step <= 23; step++) {
                     double t = (double)step / 23.0;
                     double ang = baseAngle + strandOff + t * Math.PI * 3.25 + 0.095 * Math.sin(elapsedSec * 26.0 + t * 13.0 + (double)strand);
                     double rad = width + 0.028 * Math.sin(t * 24.0 - elapsedSec * 19.0 + (double)(strand * 2));
                     double y = 0.16 + (height - 0.3) * t + 0.027 * Math.sin(ang * 2.0 + elapsedSec * 13.0);
                     class_243 cur = pos.method_1031(Math.cos(ang) * rad, y, Math.sin(ang) * rad);
                     if (prev != null) {
                        float segFade = (float)(smooth(t / 0.13) * (1.0 - smooth((t - 0.86) / 0.14)));
                        float segAlpha = alpha * segFade * (strand == 0 ? 0.95F : 0.73F);
                        drawBolt(
                           lineBuf,
                           mat,
                           cam,
                           prev,
                           cur,
                           strand == 0 ? 0.082 : 0.069,
                           burst.seed + (double)strand * 43.7 + (double)step * 1.79,
                           segAlpha,
                           strand == 1 && step % 4 == 0 ? accentColor : baseColor
                        );
                        if (step > 3 && step < 20 && (step + strand * 3) % 7 == 0) {
                           class_243 branch = cur.method_1031(Math.cos(ang) * 0.115, 0.09 + 0.035 * Math.sin(elapsedSec * 20.0 + (double)step), Math.sin(ang) * 0.115);
                           drawBolt(lineBuf, mat, cam, cur, branch, 0.045, burst.seed + 207.0 + (double)(step * 12 + strand), segAlpha * 0.52F, accentColor);
                        }
                     }
                     prev = cur;
                  }
               }
            }
         }
      }
   }

   private static void drawBolt(
      class_4588 lineBuf, Matrix4f mat, class_243 cam, class_243 start, class_243 end, double jitter, double seed, float alpha, int color
   ) {
      int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
      if (a > 2) {
         int r = color >> 16 & 0xFF;
         int g = color >> 8 & 0xFF;
         int b = color & 0xFF;
         int segments = 5;
         class_243 prev = start;

         for (int i = 1; i <= segments; i++) {
            double t = (double)i / (double)segments;
            class_243 p = start.method_35590(end, t);
            if (i < segments) {
               double jx = Math.sin(seed + (double)i * 19.37) * jitter;
               double jy = Math.cos(seed * 1.7 + (double)i * 13.11) * jitter;
               double jz = Math.sin(seed * 2.3 + (double)i * 29.73) * jitter;
               p = p.method_1031(jx, jy, jz);
            }

            drawQuadLine(lineBuf, mat, cam, prev, p, 0.012, r, g, b, a);
            prev = p;
         }
      }
   }

   private static void drawQuadLine(class_4588 fillBuf, Matrix4f mat, class_243 cam, class_243 a, class_243 b, double halfWidth, int r, int g, int bl, int alpha) {
      float ax = (float)(a.field_1352 - cam.field_1352);
      float ay = (float)(a.field_1351 - cam.field_1351);
      float az = (float)(a.field_1350 - cam.field_1350);
      float bx = (float)(b.field_1352 - cam.field_1352);
      float by = (float)(b.field_1351 - cam.field_1351);
      float bz = (float)(b.field_1350 - cam.field_1350);
      float hw = (float)halfWidth;
      fillBuf.method_22918(mat, ax - hw, ay - hw, az).method_1336(r, g, bl, alpha);
      fillBuf.method_22918(mat, ax + hw, ay + hw, az).method_1336(r, g, bl, alpha);
      fillBuf.method_22918(mat, bx + hw, by + hw, bz).method_1336(r, g, bl, alpha);
      fillBuf.method_22918(mat, bx - hw, by - hw, bz).method_1336(r, g, bl, alpha);
   }

   private static void drawGlassShard(
      class_4588 fillBuf, class_4588 lineBuf, Matrix4f mat, class_243 cam, class_243 p1, class_243 p2, class_243 p3, int color, float alpha
   ) {
      int r = color >> 16 & 0xFF;
      int g = color >> 8 & 0xFF;
      int b = color & 0xFF;
      int fillA = Math.max(0, Math.min(255, Math.round(alpha * 0.55F * 255.0F)));
      int edgeA = Math.max(0, Math.min(255, Math.round(alpha * 0.95F * 255.0F)));
      float x1 = (float)(p1.field_1352 - cam.field_1352), y1 = (float)(p1.field_1351 - cam.field_1351), z1 = (float)(p1.field_1350 - cam.field_1350);
      float x2 = (float)(p2.field_1352 - cam.field_1352), y2 = (float)(p2.field_1351 - cam.field_1351), z2 = (float)(p2.field_1350 - cam.field_1350);
      float x3 = (float)(p3.field_1352 - cam.field_1352), y3 = (float)(p3.field_1351 - cam.field_1351), z3 = (float)(p3.field_1350 - cam.field_1350);

      if (fillA > 2) {
         fillBuf.method_22918(mat, x1, y1, z1).method_1336(r, g, b, fillA);
         fillBuf.method_22918(mat, x2, y2, z2).method_1336(r, g, b, fillA);
         fillBuf.method_22918(mat, x3, y3, z3).method_1336(r, g, b, fillA);
         fillBuf.method_22918(mat, x3, y3, z3).method_1336(r, g, b, fillA);
      }

      if (edgeA > 2) {
         drawQuadLine(fillBuf, mat, cam, p1, p2, 0.006, r, g, b, edgeA);
         drawQuadLine(fillBuf, mat, cam, p2, p3, 0.006, r, g, b, edgeA);
         drawQuadLine(fillBuf, mat, cam, p3, p1, 0.006, r, g, b, edgeA);
      }
   }

   private static void drawFacet(class_4588 fillBuf, Matrix4f mat, class_243 cam, class_243 p1, class_243 p2, class_243 p3, int color, float alpha) {
      int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
      if (a > 2) {
         int r = color >> 16 & 0xFF;
         int g = color >> 8 & 0xFF;
         int b = color & 0xFF;
         fillBuf.method_22918(mat, (float)(p1.field_1352 - cam.field_1352), (float)(p1.field_1351 - cam.field_1351), (float)(p1.field_1350 - cam.field_1350)).method_1336(r, g, b, a);
         fillBuf.method_22918(mat, (float)(p2.field_1352 - cam.field_1352), (float)(p2.field_1351 - cam.field_1351), (float)(p2.field_1350 - cam.field_1350)).method_1336(r, g, b, a);
         fillBuf.method_22918(mat, (float)(p3.field_1352 - cam.field_1352), (float)(p3.field_1351 - cam.field_1351), (float)(p3.field_1350 - cam.field_1350)).method_1336(r, g, b, a);
         fillBuf.method_22918(mat, (float)(p3.field_1352 - cam.field_1352), (float)(p3.field_1351 - cam.field_1351), (float)(p3.field_1350 - cam.field_1350)).method_1336(r, g, b, a);
      }
   }

   private static void drawSparkBeam(class_4588 fillBuf, Matrix4f mat, class_243 cam, class_243 pos, double halfH, double halfW, int color, float alpha) {
      int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
      if (a > 2) {
         int r = color >> 16 & 0xFF;
         int g = color >> 8 & 0xFF;
         int b = color & 0xFF;
         float x = (float)(pos.field_1352 - cam.field_1352);
         float y = (float)(pos.field_1351 - cam.field_1351);
         float z = (float)(pos.field_1350 - cam.field_1350);
         float w = (float)halfW;
         float h = (float)halfH;
         fillBuf.method_22918(mat, x - w, y - h, z).method_1336(r, g, b, a);
         fillBuf.method_22918(mat, x + w, y - h, z).method_1336(r, g, b, a);
         fillBuf.method_22918(mat, x + w, y + h, z).method_1336(r, g, b, a);
         fillBuf.method_22918(mat, x - w, y + h, z).method_1336(r, g, b, a);
      }
   }

   private static double smooth(double value) {
      value = Math.max(0.0, Math.min(1.0, value));
      return value * value * (3.0 - 2.0 * value);
   }

   private static double easeOut(double progress) {
      progress = Math.max(0.0, Math.min(1.0, progress));
      return 1.0 - Math.pow(1.0 - progress, 3.0);
   }

   private static float corner(float[] p, int bit, int axis) {
      return (bit >> axis & 1) == 0 ? p[axis] : p[axis + 3];
   }

   private static void drawBoxFill(class_4588 buf, Matrix4f m, float[] p, int r, int g, int b, int alpha) {
      int[][] nArray = FACES;
      int n = nArray.length;

      for (int i = 0; i < n; i++) {
         int[] face;
         for (int idx : face = nArray[i]) {
            buf.method_22918(m, corner(p, idx, 0), corner(p, idx, 1), corner(p, idx, 2)).method_1336(r, g, b, alpha);
         }
      }
   }

   private static void drawBoxLines(class_4588 buf, Matrix4f m, float[] p, int r, int g, int b, int alpha) {
      for (int[] edge : EDGES) {
         buf.method_22918(m, corner(p, edge[0], 0), corner(p, edge[0], 1), corner(p, edge[0], 2)).method_1336(r, g, b, alpha);
         buf.method_22918(m, corner(p, edge[1], 0), corner(p, edge[1], 1), corner(p, edge[1], 2)).method_1336(r, g, b, alpha);
      }
   }

   private static void drawGlow(class_4588 buf, Matrix4f m, int r, int g, int b, int alpha, float s) {
      if (alpha > 0) {
         buf.method_22918(m, -s, -s, 0.0F)
            .method_1336(r, g, b, alpha)
            .method_22913(0.0F, 1.0F)
            .method_22922(class_4608.field_21444)
            .method_60803(15728880)
            .method_22914(0.0F, 0.0F, 1.0F);
         buf.method_22918(m, s, -s, 0.0F)
            .method_1336(r, g, b, alpha)
            .method_22913(1.0F, 1.0F)
            .method_22922(class_4608.field_21444)
            .method_60803(15728880)
            .method_22914(0.0F, 0.0F, 1.0F);
         buf.method_22918(m, s, s, 0.0F)
            .method_1336(r, g, b, alpha)
            .method_22913(1.0F, 0.0F)
            .method_22922(class_4608.field_21444)
            .method_60803(15728880)
            .method_22914(0.0F, 0.0F, 1.0F);
         buf.method_22918(m, -s, s, 0.0F)
            .method_1336(r, g, b, alpha)
            .method_22913(0.0F, 0.0F)
            .method_22922(class_4608.field_21444)
            .method_60803(15728880)
            .method_22914(0.0F, 0.0F, 1.0F);
      }
   }

   @Environment(EnvType.CLIENT)
   private static class Ghost {
      final double x;
      final double y;
      final double z;
      final long start;
      float bodyYaw;
      float headYawDeg;
      final float[] partPitchDeg = new float[TotemGhost.PART_COUNT];
      float alphaValue;
      final Matrix4f[] partMatrices = new Matrix4f[TotemGhost.PART_COUNT];
      final Matrix4f glowMatrix = new Matrix4f();

      Ghost(class_243 pos, float yaw) {
         this.x = pos.field_1352;
         this.y = pos.field_1351;
         this.z = pos.field_1350;
         this.bodyYaw = yaw;
         this.start = System.currentTimeMillis();

         for (int i = 0; i < TotemGhost.PART_COUNT; i++) {
            this.partMatrices[i] = new Matrix4f();
         }
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class ThunderBurst {
      final class_1297 owner;
      final class_243 center;
      final long started;
      long lastFrame;
      final List<TotemGhost.Shard> shards;
      final List<TotemGhost.Dust> dust;
      final Random random;
      final double seed;

      ThunderBurst(
         class_1297 owner, class_243 center, long started, List<TotemGhost.Shard> shards, List<TotemGhost.Dust> dust, Random random
      ) {
         this.owner = owner;
         this.center = center;
         this.started = started;
         this.lastFrame = started;
         this.shards = shards;
         this.dust = dust;
         this.random = random;
         this.seed = random.nextDouble() * 1000.0;
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class Dust {
      final double life;
      class_243 position;
      final long started;
      class_243 velocity;

      Dust(class_243 position, class_243 velocity, long started, double life) {
         this.position = position;
         this.velocity = velocity;
         this.started = started;
         this.life = life;
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class Shard {
      double angle;
      class_243 position;
      class_243 velocity;
      final double size;
      final float seed;
      long landedAt;
      final double spin;

      Shard(class_243 position, class_243 velocity, double angle, double size, double spin) {
         this.position = position;
         this.velocity = velocity;
         this.angle = angle;
         this.size = size;
         this.spin = spin;
         this.seed = (float)(angle * 1.319 + size * 23.47);
      }
   }
}
