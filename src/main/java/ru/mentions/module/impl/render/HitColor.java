package ru.mentions.module.impl.render;

import java.awt.Color;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_276;
import ru.mentions.manager.event_impl.AttackEvent;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.event_impl.WorldLoadEvent;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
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
   public final ModeSetting mode = new ModeSetting(this, "Режим", "Оба", "Заливка", "Неон обводка");
   public final ModeSetting colorSource = new ModeSetting(this, "Цвет", "Тема", "Кастом");
   public final ColorSetting fillColor = new ColorSetting(this, "Цвет заливки", new Color(255, 60, 110, 140).getRGB())
      .setVisible(() -> !this.mode.is("Неон обводка") && this.colorSource.is("Кастом"));
   public final ColorSetting outlineColor = new ColorSetting(this, "Цвет неона", new Color(0, 255, 220, 255).getRGB())
      .setVisible(() -> !this.mode.is("Заливка") && this.colorSource.is("Кастом"));
   public final SliderSetting outlineWidth = new SliderSetting(this, "Толщина обводки", 2.0F, 1.0F, 4.0F, 1.0F)
      .setVisible(() -> !this.mode.is("Заливка"));
   public final SliderSetting fillAlpha = new SliderSetting(this, "Плотность заливки", 0.45F, 0.05F, 1.0F, 0.05F)
      .setVisible(() -> !this.mode.is("Неон обводка"));
   public final SliderSetting duration = new SliderSetting(this, "Длительность (мс)", 350.0F, 100.0F, 1000.0F, 50.0F);

   private final Map<Integer, Long> hitTimes = new ConcurrentHashMap<>();

   public static HitColor get() {
      return Instance.get(HitColor.class);
   }

   public boolean useFill() {
      return this.isEnabled() && !this.mode.is("Неон обводка");
   }

   public boolean useNeonOutline() {
      return this.isEnabled() && !this.mode.is("Заливка");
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
      p.glowEnabled = true;
      p.glowRadius = 0.55F;
      p.glowStrength = 2.1F;
      p.glowFalloff = 1.15F;
      p.outlineEnabled = true;
      p.outlineStrength = 1.9F;
      p.outlineWidth = Math.max(1, Math.round(this.outlineWidth.getValue().floatValue()));
      p.outlineMode = 0;
      p.outlineWhite = 0.45F;
      p.fillEnabled = false;
      p.fillOpacity = 0.0F;
      p.innerGlow = 0.0F;
      p.opacity = maxFade;
      p.saturation = 1.0F;
      p.pulseEnabled = false;
      p.shimmerEnabled = false;
      p.color = baseCol;
      p.friendEnabled = false;

      ShaderEspRenderer.getInstance().renderFromFbo(outlineFbo, mainFbo.field_1482, mainFbo.field_1481);
   }
}
