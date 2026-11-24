package ru.mentions.manager.rotation;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.class_5596;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10799;
import net.minecraft.class_12247;
import net.minecraft.class_1309;
import net.minecraft.class_156;
import net.minecraft.class_1921;
import net.minecraft.class_243;
import net.minecraft.class_290;
import net.minecraft.class_2960;
import net.minecraft.class_3532;
import net.minecraft.class_4184;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_4597;
import net.minecraft.class_4608;
import net.minecraft.class_7833;
import net.minecraft.class_9799;
import net.minecraft.class_4597.class_4598;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.mentions.manager.event_impl.EventMoveInput;
import ru.mentions.manager.event_impl.EventRender3D;
import ru.mentions.manager.event_impl.EventTick;
import ru.mentions.manager.event_impl.WorldLoadEvent;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.impl.combat.AimBot;
import ru.mentions.module.impl.combat.AttackAura;
import ru.mentions.module.impl.render.LightningTargetESP;
import ru.mentions.module.impl.render.TargetEsp;
import ru.mentions.utils.animation.Animation;
import ru.mentions.utils.animation.Easings;
import ru.mentions.utils.aura.GCDUtil;
import ru.mentions.utils.colors.ColorUtil;
import ru.mentions.utils.math.MathUtil;
import ru.mentions.utils.math.ServerUtil;
import ru.mentions.utils.player.MoveUtil;

@Environment(EnvType.CLIENT)
public class RotationProcess extends Component {
   public static RotationProcess.RotationTask currentTask = RotationProcess.RotationTask.IDLE;
   public static float currentYawSpeed;
   public static float currentPitchSpeed;
   public static float currentYawReturnSpeed;
   public static float currentPitchReturnSpeed;
   public static int currentPriority;
   public static int currentTimeout;
   public static int idleTicks;
   public static Rotation targetRotation;
   public static final RenderPipeline ROMB_ESP_PIPELINE = ru.mentions.utils.render.RenderPipelineHelper.invokeMethod67887(
      RenderPipeline.builder(new Snippet[]{ru.mentions.utils.render.RenderPipelineHelper.getField60125()})
         .withLocation("pipeline/wtex")
         .withVertexShader("core/position_tex_color")
         .withFragmentShader("core/position_tex_color")
         .withSampler("Sampler0")
         .withBlend(BlendFunction.LIGHTNING)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(class_290.field_1575, class_5596.field_27382)
         .build()
   );
   public static final Function<class_2960, class_1921> ROMB_ESP = class_156.method_34866(texture -> {
      class_12247 setup = class_12247.method_75927(ROMB_ESP_PIPELINE).method_75934("Sampler0", texture).method_75937().method_75929(1536).method_75938();
      return ru.mentions.utils.render.RenderPipelineHelper.invokeMethod75940("wtex", setup);
   });
   private final RotationProcess.JitterPreset[] jitterPresets = new RotationProcess.JitterPreset[]{new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)((Math.sin((double)t / 80.0) + Math.cos((double)t / 35.0) * 0.35) * 13.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.cos((double)t / 95.0) + Math.sin((double)t / 42.0) * 0.4) * 11.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)(Math.sin((double)t / 55.0 + Math.sin((double)t / 350.0)) * 15.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)(Math.cos((double)t / 65.0 + Math.cos((double)t / 280.0)) * 14.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)((Math.cos((double)t / 42.0) * 0.7 + Math.sin((double)t / 120.0)) * 17.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.sin((double)t / 58.0) * 0.5 + Math.cos((double)t / 140.0)) * 12.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)(Math.sin((double)t / 25.0) * (9.0 + Math.sin((double)t / 300.0) * 4.0));
      }

      @Override
      public float getPitch(long t) {
         return (float)(Math.cos((double)t / 48.0) * (13.0 + Math.cos((double)t / 250.0) * 3.0));
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)((Math.sin((double)t / 70.0) + Math.sin((double)t / 17.0) * 0.25) * 16.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.cos((double)t / 90.0) + Math.cos((double)t / 23.0) * 0.2) * 13.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)((Math.cos((double)t / 110.0) * 0.8 + Math.sin((double)t / 38.0) * 0.6) * 12.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.sin((double)t / 100.0) * 0.7 + Math.cos((double)t / 29.0) * 0.4) * 15.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)(Math.sin((double)t / 170.0 + 1.2) * 21.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.cos((double)t / 52.0) + Math.sin((double)t / 240.0)) * 10.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)((Math.cos((double)t / 36.0) * 0.45 + Math.sin((double)t / 145.0)) * 18.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.sin((double)t / 44.0) * 0.35 + Math.cos((double)t / 180.0)) * 14.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)(Math.sin((double)t / 60.0 + Math.cos((double)t / 180.0)) * 14.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)(Math.cos((double)t / 73.0 + Math.sin((double)t / 210.0)) * 17.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)((Math.sin((double)t / 48.0) * 0.9 + Math.cos((double)t / 140.0) * 0.5) * 15.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.cos((double)t / 84.0) * 0.8 + Math.sin((double)t / 32.0) * 0.3) * 12.0);
      }
   }};
   private final RotationProcess.SpeedPreset[] speedPresets = new RotationProcess.SpeedPreset[]{new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 40.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 12.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 55.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 15.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 30.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 10.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 48.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 18.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 60.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 14.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 35.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 16.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 50.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 13.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 44.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 17.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 58.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 11.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 32.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 19.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 46.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 12.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 53.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 15.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 37.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 18.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 42.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 13.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 57.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 16.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 34.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 11.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 49.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 20.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 62.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 14.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 39.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 17.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 52.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 12.0F;
      }
   }};
   private float currentSpeedYaw = 0.0F;
   private float currentSpeedPitch = 0.0F;
   float jitterIntensity = 0.0F;
   private long jitterSwitchTime = ThreadLocalRandom.current().nextLong(1000L, 2001L);
   private long nextJitterSwitch = System.currentTimeMillis() + this.jitterSwitchTime;
   private int currentJitterPreset = 0;
   private int nextJitterPreset = 1;
   private long speedSwitchTime = ThreadLocalRandom.current().nextLong(2000L, 4001L);
   private long nextSpeedSwitch = System.currentTimeMillis() + this.speedSwitchTime;
   private int currentSpeedPreset = 0;
   private int nextSpeedPreset = 1;
   private static final long JITTER_SWITCH_TIME = 1000L;
   private float lastYawJitter;
   private float lastPitchJitter;
   private static final long SPEED_SWITCH_TIME = 2500L;
   private float lastYawSpeed;
   private float lastPitchSpeed;
   int tick;

   public static boolean isRotating() {
      return !currentTask.equals(RotationProcess.RotationTask.IDLE);
   }

   private void resetRotation() {
      Rotation targetRotation = new Rotation(FreeLookUtil.freeYaw, FreeLookUtil.freePitch);
      if (ServerUtil.isHolyWorld()) {
         this.stopRotation();
      } else if (updateRotation(targetRotation, currentYawReturnSpeed, currentPitchReturnSpeed)) {
         this.stopRotation();
      }
   }

   public static void resetParentTimeout() {
      currentTimeout = 0;
      currentTask = RotationProcess.RotationTask.IDLE;
      currentPriority = 0;
      FreeLookUtil.setActive(false);
   }

   @EventHandler
   public void onEventMovement(EventMoveInput eventMoveInput) {
      if (currentTask.equals(RotationProcess.RotationTask.RESET)) {
         MoveUtil.fixMovement(eventMoveInput, mc.field_1724.method_36454(), mc.field_1773.method_19418().method_19330());
      }
   }

   @EventHandler
   public void onEvent(EventTick event) {
      if (currentTask.equals(RotationProcess.RotationTask.AIM) && idleTicks > currentTimeout) {
         currentTask = RotationProcess.RotationTask.RESET;
      }

      if (currentTask.equals(RotationProcess.RotationTask.RESET)) {
         if (!ServerUtil.isHolyWorld() && !ServerUtil.isCopyTime()) {
            this.resetRotation();
         } else {
            this.stopRotation();
         }
      }

      idleTicks++;
   }

   public static void update(
      Rotation target, float yawSpeed, float pitchSpeed, float yawReturnSpeed, float pitchReturnSpeed, int timeout, int priority, boolean clientRotation
   ) {
      if (currentPriority <= priority) {
         if (currentTask.equals(RotationProcess.RotationTask.IDLE) && !clientRotation) {
            FreeLookUtil.active = true;
         }

         currentYawSpeed = yawSpeed;
         currentPitchSpeed = pitchSpeed;
         currentYawReturnSpeed = yawReturnSpeed;
         currentPitchReturnSpeed = pitchReturnSpeed;
         currentTimeout = timeout;
         currentPriority = priority;
         currentTask = RotationProcess.RotationTask.AIM;
         targetRotation = target;
         updateRotation(target, yawSpeed, pitchSpeed);
      }
   }

   public static void update(Rotation targetRotation, float turnSpeed, float returnSpeed, int timeout, int priority) {
      update(targetRotation, turnSpeed, turnSpeed, returnSpeed, returnSpeed, timeout, priority, false);
   }

   static boolean updateRotation(Rotation targetRotation, float yawSpeed, float pitchSpeed) {
      if (mc.field_1724 == null) {
         return false;
      } else {
         Rotation currentRotation = new Rotation(mc.field_1724);
         float pitchDelta = targetRotation.pitch - currentRotation.pitch;
         float yawDelta = class_3532.method_15393(targetRotation.yaw - currentRotation.yaw);
         float clampedYaw = Math.min(Math.abs(yawDelta), yawSpeed);
         float clampedPitch = Math.min(Math.abs(pitchDelta), pitchSpeed);
         mc.field_1724
            .method_36456(
               mc.field_1724.field_6241 = mc.field_1724.field_6241 + GCDUtil.getSensitivity(class_3532.method_15363(yawDelta, -clampedYaw, clampedYaw))
            );
         mc.field_1724
            .method_36457(
               class_3532.method_15363(
                  mc.field_1724.method_36455() + GCDUtil.getSensitivity(class_3532.method_15363(pitchDelta, -clampedPitch, clampedPitch)), -90.0F, 90.0F
               )
            );
         idleTicks = 0;
         return new Rotation(mc.field_1724).getDelta(targetRotation) < 1.0F;
      }
   }

   public void stopRotation() {
      currentTask = RotationProcess.RotationTask.IDLE;
      currentPriority = 0;
      FreeLookUtil.setActive(false);
   }

   public static void releaseRotation() {
      if (!isRotating() && !FreeLookUtil.active) {
         return;
      }

      if (mc.field_1724 != null && FreeLookUtil.active) {
         mc.field_1724.method_36456(mc.field_1724.field_6241 = FreeLookUtil.freeYaw);
         mc.field_1724.method_36457(FreeLookUtil.freePitch);
      }

      currentTask = RotationProcess.RotationTask.IDLE;
      currentPriority = 0;
      idleTicks = 0;
      FreeLookUtil.setActive(false);
   }


   @Environment(EnvType.CLIENT)
   private interface JitterPreset {
      float getYaw(long var1);

      float getPitch(long var1);
   }

   @Environment(EnvType.CLIENT)
   public static enum RotationTask {
      AIM,
      RESET,
      IDLE;
   }

   @Environment(EnvType.CLIENT)
   private interface SpeedPreset {
      float getYawSpeed();

      float getPitchSpeed();
   }
}
