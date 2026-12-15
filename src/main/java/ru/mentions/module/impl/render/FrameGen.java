package ru.mentions.module.impl.render;

import java.util.concurrent.locks.LockSupport;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10219;
import net.minecraft.class_1041;
import net.minecraft.class_276;
import net.minecraft.class_310;
import net.minecraft.class_746;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.utils.render.FrameGenPipeline;
import ru.mentions.utils.render.IrisCompat;
import ru.mentions.window.DualWindowService;

/**
 * EXPERIMENTAL. After each real frame is presented, shows N-1 extra frames made by rotating that
 * frame to the current camera orientation (rotation-only reprojection).
 *
 * <p>Limits: no depth or entity motion vectors, so moving entities, the HUD and hands are warped
 * along with the world; areas revealed by the rotation are edge-smeared; input latency is NOT
 * reduced (the game still simulates and renders once per real frame); runs on the render thread,
 * so the real frame rate can drop. Skipped while a screen is open, in third person, with
 * Iris shaders, or with the dual window. Any error disables the module.
 */
@ModuleInfo(
   name = "Frame Generation",
   desc = "Експериментально: проміжні кадри поворотом останнього кадру (без руху сутностей, затримка вводу не зменшується)",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class FrameGen extends Module {
   private static final Logger LOG = LoggerFactory.getLogger("FrameGen");
   private static final long SPIN_NANOS = 200_000L;
   private static final long MAX_GENERATED_WAIT_NANOS = 50_000_000L;

   private static FrameGen instance;
   private static boolean generating;
   private static boolean captured;
   private static boolean worldCaptured;
   private static float capturedYaw;
   private static float capturedPitch;
   private static long lastLoopEndNanos;
   private static long realFrameNanos;

   public final ModeSetting mode = new ModeSetting(this, "Режим", "2x", "3x", "4x", "5x", "6x");
   /** Keep the HUD/crosshair in place: only pixels identical to the world-only snapshot are rotated. */
   public final BooleanSetting staticHud = new BooleanSetting(this, "Статичний HUD", true);
   private final FrameGenPipeline pipeline = new FrameGenPipeline();

   public FrameGen() {
      instance = this;
   }

   /** "2x".."6x" to 2..6; anything unparsable falls back to 2 (the smallest, least risky factor). */
   public static int factorOf(String modeValue) {
      if (modeValue != null && modeValue.length() >= 2 && modeValue.charAt(modeValue.length() - 1) == 'x') {
         try {
            return Math.clamp(Integer.parseInt(modeValue.substring(0, modeValue.length() - 1)), 2, 6);
         } catch (NumberFormatException ignored) {
            // falls through to the default below
         }
      }

      return 2;
   }

   /** When generated frame {@code index} (1-based) should be shown, as an offset from the real present. */
   public static long slotOffsetNanos(long realFrameNanos, int factor, int index) {
      long span = Math.min(Math.max(realFrameNanos, 0L), MAX_GENERATED_WAIT_NANOS);
      return span * index / factor;
   }

   private static boolean canGenerate(class_310 mc) {
      class_746 player = mc.field_1724;
      return player != null
         && mc.field_1687 != null
         && mc.field_1755 == null
         && mc.field_1690.method_31044().method_31034()
         && mc.method_1522() != null
         && !DualWindowService.isOpen()
         && !DualWindowService.isCleanPass()
         && !IrisCompat.shadersActive();
   }

   /** Hook: end of {@code GameRenderer.renderWorld} (world + hand drawn, HUD not yet). */
   public static void onWorldRendered() {
      worldCaptured = false;
      FrameGen self = instance;
      if (self == null || generating || !self.isEnabled() || !self.staticHud.getValue()) {
         return;
      }

      class_310 mc = class_310.method_1551();
      if (!canGenerate(mc)) {
         return;
      }

      try {
         self.pipeline.captureWorld(mc.method_1522());
         worldCaptured = true;
      } catch (Throwable t) {
         self.failSafe(t);
      }
   }

   /** Hook: start of {@code Window.updateDisplay}, before the real frame is shown. */
   public static void onBeforePresent() {
      FrameGen self = instance;
      if (self == null || generating) {
         return;
      }

      long now = System.nanoTime();
      if (lastLoopEndNanos != 0L) {
         long measured = now - lastLoopEndNanos;
         realFrameNanos = realFrameNanos == 0L ? measured : (realFrameNanos * 3L + measured) / 4L;
      }

      captured = false;
      boolean haveWorld = worldCaptured;
      worldCaptured = false;
      if (!self.isEnabled()) {
         return;
      }

      class_310 mc = class_310.method_1551();
      if (!canGenerate(mc)) {
         return;
      }

      try {
         self.pipeline.capture(mc.method_1522());
         self.pipeline.setUseWorld(haveWorld && self.staticHud.getValue());
         capturedYaw = mc.field_1724.method_36454();
         capturedPitch = mc.field_1724.method_36455();
         captured = true;
      } catch (Throwable t) {
         self.failSafe(t);
      }
   }

   /** Hook: end of {@code Window.updateDisplay}; the real frame is on screen now. */
   public static void onAfterPresent(class_1041 window, class_10219 tracer) {
      FrameGen self = instance;
      if (self == null || generating || !captured) {
         return;
      }

      captured = false;
      class_310 mc = class_310.method_1551();
      int factor = factorOf(self.mode.getValue());
      long presentedAt = System.nanoTime();
      generating = true;
      try {
         for (int i = 1; i < factor; i++) {
            if (!self.isEnabled() || !canGenerate(mc) || window.method_65966()) {
               break;
            }

            waitUntil(presentedAt + slotOffsetNanos(realFrameNanos, factor, i));
            self.presentGenerated(mc, window, tracer);
         }
      } catch (Throwable t) {
         self.failSafe(t);
      } finally {
         generating = false;
         lastLoopEndNanos = System.nanoTime();
      }
   }

   private void presentGenerated(class_310 mc, class_1041 window, class_10219 tracer) {
      mc.field_1729.method_55793();
      class_746 player = mc.field_1724;
      class_276 target = mc.method_1522();
      float tanHalfFov = (float)Math.tan(Math.toRadians(mc.field_1690.method_41808().method_41753().doubleValue()) * 0.5);
      float aspect = (float)target.field_1482 / (float)target.field_1481;
      float yawDiff = (float)Math.toRadians(capturedYaw - player.method_36454());
      float newPitch = (float)Math.toRadians(player.method_36455());
      float oldPitch = (float)Math.toRadians(capturedPitch);
      this.pipeline.warp(target, tanHalfFov, aspect, yawDiff, -newPitch, oldPitch);
      target.method_1237();
      window.method_15998(tracer);
   }

   private static void waitUntil(long deadlineNanos) {
      long remaining;
      while ((remaining = deadlineNanos - System.nanoTime()) > 0L) {
         if (remaining > SPIN_NANOS) {
            LockSupport.parkNanos(remaining - SPIN_NANOS);
         } else {
            Thread.onSpinWait();
         }
      }
   }

   private void failSafe(Throwable t) {
      LOG.error("Frame Generation failed; disabling the module", t);
      captured = false;
      worldCaptured = false;
      this.pipeline.close();
      this.setEnabled(false, false);
   }

   @Override
   protected void onDisable() {
      captured = false;
      worldCaptured = false;
      lastLoopEndNanos = 0L;
      realFrameNanos = 0L;
      this.pipeline.close();
   }

   public static void closeRenderer() {
      if (instance != null) {
         instance.pipeline.close();
      }
   }
}
