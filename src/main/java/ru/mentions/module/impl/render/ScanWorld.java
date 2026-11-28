package ru.mentions.module.impl.render;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_243;
import net.minecraft.class_2663;
import ru.mentions.manager.event_impl.AttackEvent;
import ru.mentions.manager.event_impl.EventPacket;
import ru.mentions.manager.event_impl.EventRender3D;
import ru.mentions.manager.event_impl.EventTick;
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
import ru.mentions.utils.render.WorldRenderBatcher;
import ru.mentions.utils.render.shader.ScanWorldRenderer;

@ModuleInfo(
   name = "Scan World",
   category = Category.RENDER,
   desc = "Сканирующая волна по миру"
)
@Environment(EnvType.CLIENT)
public class ScanWorld extends Module {
   public ModeSetting typeColor = new ModeSetting(this, "Режим цвета", "Тема", "Свой");
   public ColorSetting tintColor = new ColorSetting(this, "Цвет", -11477761).setVisible(() -> this.typeColor.is("Свой"));
   public BooleanSetting periodic = new BooleanSetting(this, "Периодически", true);
   public SliderSetting interval = new SliderSetting(this, "Интервал", 3.0F, 1.0F, 15.0F, 0.5F).setVisible(() -> this.periodic.getValue());
   public BooleanSetting onTotem = new BooleanSetting(this, "При тотеме", true);
   public BooleanSetting onKill = new BooleanSetting(this, "При убийстве", true);
   public SliderSetting duration = new SliderSetting(this, "Длительность", 2.5F, 0.5F, 8.0F, 0.1F);
   public SliderSetting ringRadius = new SliderSetting(this, "Радіус кільця", 1.3F, 0.4F, 6.0F, 0.1F);
   public SliderSetting thickness = new SliderSetting(this, "Товщина", 3.0F, 1.0F, 12.0F, 1.0F);
   public SliderSetting glowStrength = new SliderSetting(this, "Сила світіння", 3.0F, 0.0F, 10.0F, 0.5F);
   public SliderSetting waveAmp = new SliderSetting(this, "Рух вгору-вниз", 0.9F, 0.0F, 3.0F, 0.1F);
   private static final byte DEATH_STATUS = 3;
   private static final byte TOTEM_STATUS = 35;
   private static final long KILL_WINDOW_MS = 6500L;
   private long lastTriggerTime;
   private int lastTargetId = -1;
   private long lastAttackTime;

   public int getColor() {
      return this.typeColor.is("Тема") ? ColorUtil.getClientColor1(1) : this.tintColor.getValue();
   }

   @Override
   protected void onEnable() {
      this.lastTargetId = -1;
      if (mc.field_1724 != null) {
         this.lastTriggerTime = System.currentTimeMillis();
         ScanWorldRenderer.getInstance().startScan(mc.field_1724.method_73189());
      }
   }

   @Override
   protected void onDisable() {
      ScanWorldRenderer.getInstance().stopScan();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent e) {
      this.lastTargetId = -1;
      ScanWorldRenderer.getInstance().stopScan();
   }

   @EventHandler
   public void onTick(EventTick e) {
      if (mc.field_1724 != null && mc.field_1687 != null) {
         if (this.periodic.getValue()) {
            long now = System.currentTimeMillis();
            if (now - this.lastTriggerTime >= (long)(this.interval.getValue() * 1000.0F)) {
               class_243 center = mc.field_1724.method_73189();
               ScanWorldRenderer.getInstance().startScan(center);
               this.lastTriggerTime = now;
            }
         }
      }
   }

   @EventHandler
   public void onAttack(AttackEvent e) {
      class_1297 class_12972 = e.getTarget();
      class_1309 living;
      if (class_12972 instanceof class_1309 && (living = (class_1309)class_12972) != mc.field_1724) {
         this.lastTargetId = living.method_5628();
         this.lastAttackTime = System.currentTimeMillis();
      }
   }

   @EventHandler
   public void onPacket(EventPacket e) {
      if (e.getPacket() instanceof class_2663 packet) {
         if (mc.field_1687 != null) {
            if (packet.method_11470() == 35 && this.onTotem.getValue()) {
               class_1297 entity = packet.method_11469(mc.field_1687);
               if (entity == null) {
                  return;
               }

               ScanWorldRenderer.getInstance().startScan(entity.method_73189());
            } else if (packet.method_11470() == 3 && this.onKill.getValue()) {
               if (!(packet.method_11469(mc.field_1687) instanceof class_1309 living)) {
                  return;
               }

               if (living.method_5628() != this.lastTargetId) {
                  return;
               }

               if (System.currentTimeMillis() - this.lastAttackTime > 6500L) {
                  return;
               }

               this.lastTargetId = -1;
               ScanWorldRenderer.getInstance().startScan(living.method_73189());
            }
         }
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D e) {
      if (mc.field_1724 == null || mc.field_1687 == null) {
         return;
      }

      ScanWorldRenderer renderer = ScanWorldRenderer.getInstance();
      java.util.List<ScanWorldRenderer.Scan> scans = renderer.getActiveScans();
      if (scans.isEmpty()) {
         return;
      }

      WorldRenderBatcher.begin(e.getMatrixStack());
      try {
         long now = System.currentTimeMillis();
         float time = (float)now / 1000.0F;
         int rgb = this.getColor();
         int thick = Math.max(1, this.thickness.getValue().intValue());
         int glow = Math.max(0, Math.round(this.glowStrength.getValue()));
         float radius = this.ringRadius.getValue();
         float amp = this.waveAmp.getValue();

         for (ScanWorldRenderer.Scan scan : scans) {
            float alpha = renderer.getScanAlpha(scan, now);
            if (alpha <= 0.01F) {
               continue;
            }

            double cx = scan.center().field_1352;
            double cz = scan.center().field_1350;
            double baseY = scan.center().field_1351 + 0.1;
            float phase = (float)(scan.startTime() % 100000L) * 0.01F;
            double y = baseY + Math.sin((double)(time * 2.2F) + (double)phase) * (double)amp;
            double breathe = 1.0 + 0.06 * Math.sin((double)(time * 3.7F) + (double)phase);
            double r = (double)radius * breathe;

            for (int i = 0; i < thick; i++) {
               double rr = r + (double)i * 0.045;
               int a = Math.max(0, Math.min(255, Math.round(255.0F * alpha * (1.0F - 0.55F * (float)i / (float)thick))));
               this.drawRing(cx, y, cz, rr, (a << 24) | (rgb & 0xFFFFFF));
            }

            for (int j = 0; j < glow; j++) {
               double rr = r + (double)thick * 0.045 + (double)(j + 1) * 0.14;
               float fall = 1.0F - (float)j / Math.max(1, glow);
               int a = Math.max(0, Math.min(255, Math.round(255.0F * alpha * fall * 0.30F)));
               this.drawRing(cx, y, cz, rr, (a << 24) | (rgb & 0xFFFFFF));
            }
         }
      } finally {
         WorldRenderBatcher.end();
      }
   }

   private void drawRing(double cx, double y, double cz, double radius, int color) {
      int segments = 72;
      double prevX = cx + radius;
      double prevZ = cz;
      for (int i = 1; i <= segments; i++) {
         double ang = (double)i / (double)segments * Math.PI * 2.0;
         double nx = cx + Math.cos(ang) * radius;
         double nz = cz + Math.sin(ang) * radius;
         WorldRenderBatcher.drawLineNoDepth(new class_243(prevX, y, prevZ), new class_243(nx, y, nz), color, 1.0F);
         prevX = nx;
         prevZ = nz;
      }
   }
}
