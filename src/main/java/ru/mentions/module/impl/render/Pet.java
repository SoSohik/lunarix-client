package ru.mentions.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.class_5596;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10799;
import net.minecraft.class_12247;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1921;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_2398;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_290;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_3298;
import net.minecraft.class_3532;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_4597;
import net.minecraft.class_7833;
import net.minecraft.class_9799;
import net.minecraft.class_4597.class_4598;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mentions.cosmetics.anim.GeoAnimation;
import ru.mentions.cosmetics.anim.GeoAnimationParser;
import ru.mentions.cosmetics.geo.GeoBone;
import ru.mentions.cosmetics.geo.GeoCube;
import ru.mentions.cosmetics.geo.GeoModel;
import ru.mentions.cosmetics.geo.GeoModelParser;
import ru.mentions.cosmetics.geo.GeoQuad;
import ru.mentions.cosmetics.render.CosmeticRenderLayers;
import ru.mentions.cosmetics.render.GeoTransforms;
import ru.mentions.manager.event_impl.AttackEvent;
import ru.mentions.manager.event_impl.EventRender3D;
import ru.mentions.manager.event_impl.EventTick;
import ru.mentions.manager.event_impl.MousePressEvent;
import ru.mentions.manager.event_impl.WorldLoadEvent;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.render.RenderPipelineHelper;

@ModuleInfo(
   name = "Pet",
   desc = "Клиентский питомец Вуглик с полной логикой анимаций, боем и взаимодействием",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Pet extends Module {
   private static final Logger LOGGER = LoggerFactory.getLogger("client/Pet");
   private static final class_2960 MODEL_ID = class_2960.method_60655("client", "models/vuglyk_geometry.json");
   private static final class_2960 ANIM_ID = class_2960.method_60655("client", "models/vuglyk_animations.json");
   private static final class_2960 TEXTURE_ID = class_2960.method_60655("client", "textures/vuglyk_slim.png");

   private static final class_1921 PET_LAYER = CosmeticRenderLayers.layer(TEXTURE_ID);

   // Настройки
   public SliderSetting followRadius = new SliderSetting(this, "Дистанция следования", 2.4F, 1.0F, 15.0F, 0.1F);
   public SliderSetting modelScale = new SliderSetting(this, "Масштаб", 1.0F, 0.2F, 3.0F, 0.05F);

   // Константы поведения
   private static final float DETECTION_RADIUS = 9999.0F; // Неограниченный поиск
   private static final float SCRATCH_COOLDOWN = 20.0F;
   private static final float BINKY_COOLDOWN = 12.0F;
   private static final float BASE_BINKY_CHANCE = 0.12F;
   private static final float BOOST_BINKY_CHANCE = 0.35F;
   private static final float PETTING_BOOST_DURATION = 8.0F;
   private static final int PVP_HIT_THRESHOLD = 10;
   private static final float PVP_WINDOW = 15.0F;
   private static final float POPCORN_DIST = 2.0F;
   private static final float POPCORN_DURATION = 12.0F;
   private static final double POPCORN_ARRIVE_SQ = 2.56; // ~1.6 блоку — пет сідає на диван
   private static final double SOFA_WATCH_DIST = 25.0;   // далі стільки блоків — диван біжить за гравцем
   private static final double SOFA_SIT_DIST = 5.0;      // сідає на ~5 блоках від гравця

   // Состояние модели и анимаций
   private GeoModel model;
   private Map<String, GeoAnimation> animations;
   private boolean loadAttempted;
   private final class_9799 allocator = new class_9799(1048576);
   private final float[] animScratch = new float[3];
   private final Random random = new Random();

   // Физика и позиция питомца
   private class_243 petPos;
   private float petYaw;
   private long lastFrameNanos;

   // Логика состояний
   private String currentAnim = "sit_idle";
   private long animStartTime = 0L;
   private float oneShotRemaining = 0.0F;

   // Игрок и покой
   private class_243 lastPlayerPos;
   private float playerStillSeconds = 0.0F;

   // Комбат и попкорн
   private int combatHits = 0;
   private long lastHitTime = 0L;
   private boolean inCombat = false;
   private boolean popcornModeActive = false;
   private float popcornTimeRemaining = 0.0F;
   private class_243 popcornTargetPos = null;
   private boolean sofaSeated = false;

   // Таймеры и шансы
   private float pettingBoostTimer = 0.0F;
   private float binkyCooldownTimer = 0.0F;
   private float scratchCooldownTimer = 0.0F;

   // Детекция застревания и прыжки
   private class_243 lastPosCheck = null;
   private float stuckTimer = 0.0F;
   private float jumpAnimTimer = 0.0F;

   // Детекція «бігу на місці»: якщо пет не наближається до цілі і не рухається
   private class_243 lastStallCheckPos = null;
   private double lastGoalDist = -1.0;
   private float stallTimer = 0.0F;

   // Гістерезис «arrived»: пет переходить у sit лише коли реально близько,
   // і виходить у run лише коли далеко — інакше на межі followRad
   // анімації run_hop/sit_idle/scratch_ear флікають щокадру.
   private boolean petArrived = false;

   @Override
   protected void onEnable() {
      super.onEnable();
      this.resetState();
   }

   @Override
   protected void onDisable() {
      super.onDisable();
      this.resetState();
   }

   private void resetState() {
      this.petPos = null;
      this.petYaw = 0.0F;
      this.lastPlayerPos = null;
      this.playerStillSeconds = 0.0F;
      this.combatHits = 0;
      this.lastHitTime = 0L;
      this.inCombat = false;
      this.popcornModeActive = false;
      this.popcornTimeRemaining = 0.0F;
      this.popcornTargetPos = null;
      this.sofaSeated = false;
      this.pettingBoostTimer = 0.0F;
      this.binkyCooldownTimer = 0.0F;
      this.scratchCooldownTimer = 0.0F;
      this.oneShotRemaining = 0.0F;
      this.lastPosCheck = null;
      this.stuckTimer = 0.0F;
      this.jumpAnimTimer = 0.0F;
      this.lastStallCheckPos = null;
      this.lastGoalDist = -1.0;
      this.stallTimer = 0.0F;
      this.petArrived = false;
      this.currentAnim = "sit_idle";
      this.animStartTime = System.currentTimeMillis();
      this.lastFrameNanos = 0L;
      this.loadAttempted = false;
      this.model = null;
      this.animations = null;
   }

   @EventHandler
   public void onAttack(AttackEvent event) {
      if (mc.field_1724 == null) return;
      class_1297 target = event.getTarget();
      if (target instanceof class_1657 && target != mc.field_1724) {
         this.combatHits++;
         this.lastHitTime = System.currentTimeMillis();
         this.inCombat = true;

         if (this.combatHits >= PVP_HIT_THRESHOLD && !this.popcornModeActive) {
            this.popcornModeActive = true;
            this.popcornTimeRemaining = POPCORN_DURATION;
            this.popcornTargetPos = null;
            this.sofaSeated = false;
            this.combatHits = 0;

            if (mc.field_1724 != null) {
               float playerYaw = mc.field_1724.method_36454();
               double angle = Math.toRadians((double)playerYaw + 135.0);
               double dist = (double)POPCORN_DIST;
               double cx = mc.field_1724.method_23317() - Math.sin(angle) * dist;
               double cz = mc.field_1724.method_23321() + Math.cos(angle) * dist;
               double cy = mc.field_1724.method_23318();
               this.popcornTargetPos = new class_243(cx, cy, cz);
            }
         }
      }
   }

   @EventHandler
   public void onMousePress(MousePressEvent event) {
      if (mc.field_1724 == null || this.petPos == null) return;
      if (event.getKey() == 1) { // ПКМ
         if (event.getScreen() != null) return;
         if (mc.field_1765 != null && mc.field_1765.method_17783() == net.minecraft.class_239.class_240.field_1331) {
            return;
         }

         class_243 eye = mc.field_1724.method_73189();
         class_243 look = mc.field_1724.method_30951(1.0F);
         class_243 reachEnd = eye.method_1019(look.method_1021(4.5));

         double halfSize = 0.65;
         class_238 petBox = new class_238(
            this.petPos.field_1352 - halfSize, this.petPos.field_1351, this.petPos.field_1350 - halfSize,
            this.petPos.field_1352 + halfSize, this.petPos.field_1351 + 1.2, this.petPos.field_1350 + halfSize
         );

         Optional<class_243> hit = petBox.method_992(eye, reachEnd);
         if (hit.isPresent()) {
            this.interactPet();
         }
      }
   }

   private void interactPet() {
      if (mc.field_1724 != null && mc.field_1687 != null && this.petPos != null) {
         for (int i = 0; i < 8; i++) {
            double ox = (this.random.nextDouble() - 0.5) * 1.0;
            double oz = (this.random.nextDouble() - 0.5) * 1.0;
            double oy = 0.3 + this.random.nextDouble() * 0.7;
            mc.field_1687.method_8406(
               class_2398.field_11201,
               this.petPos.field_1352 + ox,
               this.petPos.field_1351 + oy,
               this.petPos.field_1350 + oz,
               0.0, 0.08, 0.0
            );
         }
         mc.field_1724.method_6104(class_1268.field_5808);
      }

      this.pettingBoostTimer = PETTING_BOOST_DURATION;

      if (this.binkyCooldownTimer <= 0.0F && this.oneShotRemaining <= 0.0F && !this.popcornModeActive) {
         float chance = this.getCurrentBinkyChance();
         if (this.random.nextFloat() < chance) {
            this.playAnimation("binky_jump", 0.5F);
            this.binkyCooldownTimer = BINKY_COOLDOWN;
         }
      }
   }

   private float getCurrentBinkyChance() {
      float base = BASE_BINKY_CHANCE;
      float boost = BOOST_BINKY_CHANCE;
      float totalDur = PETTING_BOOST_DURATION;
      if (this.pettingBoostTimer > 0.0F && totalDur > 0.0F) {
         float factor = class_3532.method_15363(this.pettingBoostTimer / totalDur, 0.0F, 1.0F);
         return class_3532.method_16439(factor, base, boost);
      }
      return base;
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.petPos = null;
      this.lastPlayerPos = null;
      this.playerStillSeconds = 0.0F;
      this.combatHits = 0;
      this.inCombat = false;
      this.popcornModeActive = false;
      this.popcornTimeRemaining = 0.0F;
      this.popcornTargetPos = null;
      this.sofaSeated = false;
      this.oneShotRemaining = 0.0F;
      this.lastStallCheckPos = null;
      this.lastGoalDist = -1.0;
      this.stallTimer = 0.0F;
      this.petArrived = false;
      this.currentAnim = "sit_idle";
      this.animStartTime = System.currentTimeMillis();
      this.lastFrameNanos = 0L;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.field_1724 == null) return;

      float dt = 0.05F;

      if (this.pettingBoostTimer > 0.0F) {
         this.pettingBoostTimer = Math.max(0.0F, this.pettingBoostTimer - dt);
      }
      if (this.binkyCooldownTimer > 0.0F) {
         this.binkyCooldownTimer = Math.max(0.0F, this.binkyCooldownTimer - dt);
      }
      if (this.scratchCooldownTimer > 0.0F) {
         this.scratchCooldownTimer = Math.max(0.0F, this.scratchCooldownTimer - dt);
      }
      if (this.oneShotRemaining > 0.0F) {
         this.oneShotRemaining = Math.max(0.0F, this.oneShotRemaining - dt);
      }

      long now = System.currentTimeMillis();
      if (this.inCombat && (now - this.lastHitTime) > (long)(PVP_WINDOW * 1000.0F)) {
         this.inCombat = false;
         this.combatHits = 0;
         this.popcornModeActive = false;
         this.popcornTimeRemaining = 0.0F;
         this.popcornTargetPos = null;
         this.sofaSeated = false;
         if ("popcorn_chill".equals(this.currentAnim)) {
            this.setLoopAnimation("idle");
         }
      }

      if (this.popcornModeActive) {
         // Попкорн режим активний доти, доки гравець пехається і не вийшов час
         this.popcornTimeRemaining -= dt;
         if (!this.inCombat || this.popcornTimeRemaining <= 0.0F) {
            this.popcornModeActive = false;
            this.popcornTimeRemaining = 0.0F;
            this.popcornTargetPos = null;
         }
      }

      class_243 playerPos = new class_243(
         mc.field_1724.method_23317(),
         mc.field_1724.method_23318(),
         mc.field_1724.method_23321()
      );
      if (this.lastPlayerPos != null) {
         double dx = playerPos.field_1352 - this.lastPlayerPos.field_1352;
         double dz = playerPos.field_1350 - this.lastPlayerPos.field_1350;
         if (Math.sqrt(dx * dx + dz * dz) < 0.015) {
            this.playerStillSeconds += dt;
         } else {
            this.playerStillSeconds = 0.0F;
         }
      } else {
         this.playerStillSeconds = 0.0F;
      }
      this.lastPlayerPos = playerPos;
   }

   @EventHandler
   public void onRender3D(EventRender3D e) {
      if (mc.field_1724 == null || mc.field_1687 == null) return;

      GeoModel geo = this.getModel();
      Map<String, GeoAnimation> animMap = this.getAnimations();
      if (geo == null || animMap == null) return;

      long nanoNow = System.nanoTime();
      float frameDelta = this.lastFrameNanos == 0L ? 0.05F : class_3532.method_15363((float)(nanoNow - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.08F);
      this.lastFrameNanos = nanoNow;

      class_1657 player = mc.field_1724;
      class_243 playerPos = player.method_30950(e.getTickDelta());

      float detRad = DETECTION_RADIUS;
      float followRad = this.followRadius.getValue();

      // Спавн / респавн поруч з гравцем при першому запуску або якщо занадто далеко (телепорт/смерть)
      if (this.petPos == null || this.petPos.method_1022(playerPos) > 64.0) {
         float yaw = player.method_36454();
         double rad = Math.toRadians((double)yaw + 135.0);
         double fx = playerPos.field_1352 - Math.sin(rad) * 2.0;
         double fz = playerPos.field_1350 + Math.cos(rad) * 2.0;
         double fy = this.findGroundY(fx, playerPos.field_1351, fz);
         this.petPos = new class_243(fx, fy, fz);
         this.petYaw = yaw;
      }

      double distToPlayer = this.petPos.method_1022(playerPos);

      this.updateStateAndMovement(playerPos, distToPlayer, detRad, followRad, frameDelta);
      this.applyAnimationToModel(geo, animMap);

      class_4587 matrices = e.getMatrixStack();
      class_243 cam = mc.field_1773.method_19418().method_71156();
      class_243 renderPos = this.petPos.method_1020(cam);

      matrices.method_22903();
      matrices.method_22904(renderPos.field_1352, renderPos.field_1351, renderPos.field_1350);
      matrices.method_22907(class_7833.field_40716.rotationDegrees(180.0F - this.petYaw));

      float s = this.modelScale.getValue();
      matrices.method_22905(s, s, s);

      class_4598 immediate = class_4597.method_22991(this.allocator);
      class_4588 consumer = immediate.method_73477(PET_LAYER);
      int light = 15728880;

      for (GeoBone bone : geo.topLevel) {
         this.renderBone(bone, matrices, consumer, light);
      }

      immediate.method_22993();
      matrices.method_22909();
   }

   private void updateStateAndMovement(class_243 playerPos, double distToPlayer, float detRad, float followRad, float delta) {
      if (this.oneShotRemaining > 0.0F) {
         // Якщо пет має кудись бігти — перериваємо sit/idle/інші анімації і біжимо.
         // binky_jump (стрибок) не перериваємо — він короткий і є частиною бігу.
         if (!"binky_jump".equals(this.currentAnim) && this.petNeedsToMove(playerPos, followRad)) {
            this.oneShotRemaining = 0.0F;
         } else {
            if (!this.currentAnim.equals("binky_jump")) {
               this.rotateTowards(playerPos, delta * 8.0F);
            }
            return;
         }
      }

      if (this.popcornModeActive || "popcorn_chill".equals(this.currentAnim)) {
         class_1657 pl = mc.field_1724;
         double distToPl = this.petPos.method_1022(playerPos);

         // Коли пет вже сидить на стільці (popcorn_chill) — він НЕ бігає за гравцем!
         // Він сидить на місці, крутить головою за гравцем і їсть попкорн.
         // Тільки якщо гравець відійшов дуже далеко (наприклад > 60 блоків, squared > 3600.0) — пет телепортується, а не бігає.
         if (this.sofaSeated || "popcorn_chill".equals(this.currentAnim)) {
            if (distToPl > 3600.0) {
               // Якщо гравець надто далеко — завершуємо попкорн режим або телепортуємо
               this.popcornModeActive = false;
               this.sofaSeated = false;
            } else {
               this.sofaSeated = true;
               this.resetStall();
               this.setLoopAnimation("popcorn_chill");
               this.rotateTowards(playerPos, delta * 6.0F);
               return;
            }
         }

         if (this.popcornTargetPos == null && pl != null) {
            float pyaw = pl.method_36454();
            double ang = Math.toRadians((double)pyaw + 135.0);
            double tx = playerPos.field_1352 - Math.sin(ang) * (double)POPCORN_DIST;
            double tz = playerPos.field_1350 + Math.cos(ang) * (double)POPCORN_DIST;
            double ty = this.findGroundY(tx, playerPos.field_1351, tz);
            this.popcornTargetPos = new class_243(tx, ty, tz);
         }

         class_243 target = this.popcornTargetPos != null ? this.popcornTargetPos : playerPos;
         double distSq = this.petPos.method_1022(target);

         if (distSq > POPCORN_ARRIVE_SQ) {
            if (this.movementStalled(target, POPCORN_ARRIVE_SQ, (float)delta)) {
               this.sofaSeated = true;
               this.setLoopAnimation("popcorn_chill");
               this.rotateTowards(playerPos, delta * 6.0F);
            } else {
               boolean moved = this.moveTo(target, 6.5 * (double)delta);
               if (moved) {
                  this.sofaSeated = false;
                  this.setLoopAnimation("run_hop");
               } else {
                  this.sofaSeated = true;
                  this.setLoopAnimation("popcorn_chill");
                  this.rotateTowards(playerPos, delta * 6.0F);
               }
            }
         } else {
            this.sofaSeated = true;
            this.resetStall();
            this.setLoopAnimation("popcorn_chill");
            this.rotateTowards(playerPos, delta * 6.0F);
         }
         return;
      }

      // Розрахунок швидкості та цільової позиції:
      // Якщо гравець біжить, кріль деколи випереджає його (забігає наперед на 1.5 - 2.5 блоки)
      class_1657 player = mc.field_1724;
      class_243 moveTarget = playerPos;
      double speed = 5.0;

      if (player != null) {
         class_243 velocity = player.method_18798();
         double horizVel = Math.sqrt(velocity.field_1352 * velocity.field_1352 + velocity.field_1350 * velocity.field_1350);
         boolean isPlayerRunning = horizVel > 0.08 || player.method_5624();

         if (isPlayerRunning) {
            // Гравець рухається: обчислюємо напрямок руху гравця
            float yawRad = (float)Math.toRadians((double)player.method_36454());
            double forwardX = -Math.sin((double)yawRad);
            double forwardZ = Math.cos((double)yawRad);

            // Періодично (кожні кілька секунд) кріль намагається бігти на випередження попереду гравця
            long timeSec = System.currentTimeMillis() / 1000L;
            boolean sprintAhead = (timeSec % 7L) < 3L; // 3 секунди з 7 забігає наперед

            if (sprintAhead) {
               // Ціль попереду гравця на 2.2 блоки і трохи збоку (+/- 0.8)
               double sideOffset = Math.sin((double)timeSec * 0.8) * 0.9;
               double perpX = -forwardZ * sideOffset;
               double perpZ = forwardX * sideOffset;
               moveTarget = new class_243(
                  playerPos.field_1352 + forwardX * 2.4 + perpX,
                  playerPos.field_1351,
                  playerPos.field_1350 + forwardZ * 2.4 + perpZ
               );
               speed = 8.5; // Спринт на випередження!
            } else {
               // Звичайне слідування: якщо відстає — прискорюється пропорційно дистанції
               if (distToPlayer > (double)followRad * 2.0) {
                  speed = 8.0 + Math.min(10.0, (distToPlayer - (double)followRad) * 1.5);
               } else if (distToPlayer > (double)followRad * 1.3) {
                  speed = 6.5;
               }
            }
         } else {
            // Гравець стоїть: якщо кріль далеко, він швидко доганяє
            if (distToPlayer > (double)followRad * 2.0) {
               speed = 7.5 + Math.min(8.0, distToPlayer * 1.2);
            }
         }
      }

      double distToTarget = this.petPos.method_1022(moveTarget);

      if (this.inCombat) {
         if (distToPlayer > (double)followRad) {
            if (this.movementStalled(playerPos, (double)followRad, (float)delta)) {
               this.setLoopAnimation("pvp_alert");
               this.rotateTowards(playerPos, delta * 8.0F);
            } else {
               double combatSpeed = Math.max(6.5, speed);
               boolean moved = this.moveTo(playerPos, combatSpeed * (double)delta);
               if (moved) {
                  this.setLoopAnimation("run_hop");
               } else {
                  this.setLoopAnimation("pvp_alert");
                  this.rotateTowards(playerPos, delta * 8.0F);
               }
            }
            this.checkBinkyTrigger();
         } else {
            this.resetStall();
            this.setLoopAnimation("pvp_alert");
            this.rotateTowards(playerPos, delta * 8.0F);
            this.checkBinkyTrigger();
         }
         return;
      }

      // Гістерезис: у «arrived» переходимо лише коли пет реально близько до цілі
      // (0.75 * followRad), а назад у біг — коли відстань перевищує followRad.
      // Це прибирає флікання run_hop ↔ sit_idle на межі дистанції.
      boolean wantsMove = this.petArrived ? distToTarget > (double)followRad : distToTarget > (double)followRad * 0.75;
      this.petArrived = !wantsMove;

      if (wantsMove) {
         if (this.movementStalled(moveTarget, (double)followRad, (float)delta)) {
            // Не може дістатись цілі — сідає і чекає, а не бігає на місці
            this.setLoopAnimation("sit_idle");
            this.rotateTowards(playerPos, delta * 6.0F);
         } else {
            boolean moved = this.moveTo(moveTarget, speed * (double)delta);
            if (moved) {
               this.setLoopAnimation("run_hop");
               this.checkBinkyTrigger();
            } else {
               // Не зміг фізично зрушити — сідає, а не бігає на місці
               this.setLoopAnimation("sit_idle");
               this.rotateTowards(playerPos, delta * 6.0F);
            }
         }
         return;
      }

      // Прийшов до цілі і зупинився - сідає на стільчик
      this.resetStall();
      this.setLoopAnimation("sit_idle");
      this.rotateTowards(playerPos, delta * 6.0F);

      if (this.scratchCooldownTimer <= 0.0F && !this.popcornModeActive && !"popcorn_chill".equals(this.currentAnim)) {
         if (this.random.nextFloat() < 0.015F) {
            this.playAnimation("scratch_ear", 1.1F);
            this.scratchCooldownTimer = SCRATCH_COOLDOWN;
         }
      }
   }

   private void checkBinkyTrigger() {
      if (this.binkyCooldownTimer <= 0.0F && this.oneShotRemaining <= 0.0F && !this.popcornModeActive && !"popcorn_chill".equals(this.currentAnim)) {
         float chance = this.getCurrentBinkyChance();
         if (this.random.nextFloat() < (chance * 0.04F)) {
            // Моментальний запуск бінкі без затримок
            this.playAnimation("binky_jump", 0.5F);
            this.binkyCooldownTimer = BINKY_COOLDOWN;
         }
      }
   }

   // Повертає true, якщо пет реально змістився цього кадру.
   // Якщо ціль строго над/під петом (горизонтальна дистанція ~0), підтягує висоту —
   // інакше анімація бігу грала б на місці.
   private boolean moveTo(class_243 target, double step) {
      class_243 diff = target.method_1020(this.petPos);
      double horizDist = Math.sqrt(diff.field_1352 * diff.field_1352 + diff.field_1350 * diff.field_1350);
      boolean moved = false;
      if (horizDist <= 0.01) {
         double gy = this.findGroundY(this.petPos.field_1352, this.petPos.field_1351, this.petPos.field_1350);
         double dy = gy - this.petPos.field_1351;
         if (Math.abs(dy) > 0.05) {
            double ny = this.petPos.field_1351 + Math.signum(dy) * Math.min(Math.abs(dy), step * 2.5);
            this.petPos = new class_243(this.petPos.field_1352, ny, this.petPos.field_1350);
            moved = true;
         }
         return moved;
      }
      if (horizDist > 0.01) {
         double moveStep = Math.min(horizDist, step);
         double nx = diff.field_1352 / horizDist;
         double nz = diff.field_1350 / horizDist;

         double nextX = this.petPos.field_1352 + nx * moveStep;
         double nextZ = this.petPos.field_1350 + nz * moveStep;
         double targetGroundY = this.findGroundY(nextX, this.petPos.field_1351, nextZ);

         // Детекція перешкод спереду: чи є блок перед носом кролика?
         double stepUp = targetGroundY - this.petPos.field_1351;
         if (stepUp > 0.35 && stepUp <= 1.25) {
            // Перешкода в 1 блок - перестрибуємо стрибком!
            if (this.jumpAnimTimer <= 0.0F && this.oneShotRemaining <= 0.0F) {
               this.playAnimation("binky_jump", 0.45F);
               this.jumpAnimTimer = 0.5F;
            }
         }

         // Плавна зміна висоти до рівня землі або підйом
         double curY = this.petPos.field_1351;
         double diffY = targetGroundY - curY;
         double ySpeed = diffY < 0 ? step * 3.5 : (diffY > 0.5 ? step * 2.8 : step * 1.5);
         double newY = Math.abs(diffY) > 0.05 ? curY + Math.signum(diffY) * Math.min(Math.abs(diffY), ySpeed) : targetGroundY;

         // Перевірка на застрягання на одному місці:
         if (this.lastPosCheck != null) {
            double movedDist = this.lastPosCheck.method_1022(this.petPos);
            if (movedDist < 0.04) {
               this.stuckTimer += (float)(step / Math.max(step, 1.0) * 0.05);
               if (this.stuckTimer > 0.65F) {
                  // Кролик застряг! Перекидуємо на блок далі у напрямку цілі / вперед
                  double shiftDist = 1.05;
                  double shiftedX = this.petPos.field_1352 + nx * shiftDist;
                  double shiftedZ = this.petPos.field_1350 + nz * shiftDist;
                  double shiftedGroundY = this.findGroundY(shiftedX, this.petPos.field_1351, shiftedZ);

                  // Якщо на блок далі є перешкода, додатково піднімаємо на блок вище
                  if (shiftedGroundY >= curY + 0.8) {
                     shiftedGroundY = Math.max(shiftedGroundY, curY + 1.05);
                  }

                  nextX = shiftedX;
                  nextZ = shiftedZ;
                  newY = shiftedGroundY;
                  this.stuckTimer = 0.0F;

                  if (this.jumpAnimTimer <= 0.0F) {
                     this.playAnimation("binky_jump", 0.4F);
                     this.jumpAnimTimer = 0.5F;
                  }
               }
            } else {
               this.stuckTimer = Math.max(0.0F, this.stuckTimer - 0.08F);
            }
         }
         this.lastPosCheck = new class_243(this.petPos.field_1352, this.petPos.field_1351, this.petPos.field_1350);

         if (this.jumpAnimTimer > 0.0F) {
            this.jumpAnimTimer -= (float)(step * 0.1);
         }

         this.petPos = new class_243(nextX, newY, nextZ);
         moved = true;

         // Лицем дивиться строго вперед по руху без бокового зміщення
         float targetYaw = (float)Math.toDegrees(Math.atan2(-diff.field_1352, diff.field_1350));
         this.petYaw = lerpAngle(this.petYaw, targetYaw, 0.45F);
      }
      return moved;
   }

   // Повертає true, якщо пет ~4 секунди не може наблизитись до цілі
   // (або стоїть на місці, або бігає, але дистанція не зменшується)
   private boolean movementStalled(class_243 goal, double arriveDist, float delta) {
      double dist = this.petPos.method_1022(goal);
      boolean moved = this.lastStallCheckPos != null && this.petPos.method_1022(this.lastStallCheckPos) > 0.03;
      boolean progress = this.lastGoalDist >= 0.0 && dist < this.lastGoalDist - 0.02;
      this.lastStallCheckPos = this.petPos;
      this.lastGoalDist = dist;

      if (dist <= arriveDist || (moved && progress)) {
         this.stallTimer = 0.0F;
         return false;
      }

      this.stallTimer += delta;
      if (this.stallTimer > 20.0F) {
         // Періодично перепробовує дістатись цілі
         this.stallTimer = 0.0F;
         return false;
      }
      return this.stallTimer > 4.0F;
   }

   private void resetStall() {
      this.lastStallCheckPos = null;
      this.lastGoalDist = -1.0;
      this.stallTimer = 0.0F;
   }

   // Чи потребує пет рухатись зараз — використовується, щоб переривати
   // одноразові анімації (scratch_ear тощо), коли гравець пішов.
   private boolean petNeedsToMove(class_243 playerPos, float followRad) {
      if (this.popcornModeActive) {
         if (this.popcornTargetPos != null) {
            return this.petPos.method_1022(this.popcornTargetPos) > POPCORN_ARRIVE_SQ;
         }
         return this.petPos.method_1022(playerPos) > SOFA_WATCH_DIST;
      }
      return this.petPos.method_1022(playerPos) > (double)followRad;
   }

   private double findGroundY(double x, double startY, double z) {
      if (mc.field_1687 == null) return startY;
      int bx = (int)Math.floor(x);
      int bz = (int)Math.floor(z);
      int by = (int)Math.floor(startY + 0.5);

      for (int y = by + 2; y >= by - 6; y--) {
         class_2338 pos = new class_2338(bx, y, bz);
         class_2680 state = mc.field_1687.method_8320(pos);
         if (state != null && !state.method_26215()) {
            class_2248 block = state.method_26204();
            if (block != class_2246.field_10124 && block != class_2246.field_10340 && block != class_2246.field_10600) {
               return (double)(y + 1);
            }
         }
      }
      return startY;
   }

   private void rotateTowards(class_243 target, float speed) {
      class_243 diff = target.method_1020(this.petPos);
      float targetYaw = (float)Math.toDegrees(Math.atan2(-diff.field_1352, diff.field_1350));
      this.petYaw = lerpAngle(this.petYaw, targetYaw, Math.min(speed, 1.0F));
   }

   private void playAnimation(String animName, float duration) {
      this.currentAnim = animName;
      this.animStartTime = System.currentTimeMillis();
      this.oneShotRemaining = duration;
   }

   private void setLoopAnimation(String animName) {
      if (!this.currentAnim.equals(animName)) {
         this.currentAnim = animName;
         this.animStartTime = System.currentTimeMillis();
      }
   }

   private void applyAnimationToModel(GeoModel geo, Map<String, GeoAnimation> animMap) {
      geo.resetPose();

      // Сховати предмети стільця та попкорну, якщо ми не в режимі popcorn_chill
      boolean isPopcorn = "popcorn_chill".equals(this.currentAnim);
      GeoBone chairBone = geo.byName.get("chair_group");
      if (chairBone != null) {
         chairBone.hidden = !isPopcorn;
      }
      GeoBone popcornGroup = geo.byName.get("popcorn_group");
      if (popcornGroup != null) {
         popcornGroup.hidden = !isPopcorn;
      }
      GeoBone popcornBone = geo.byName.get("popcorn_bone");
      if (popcornBone != null) {
         popcornBone.hidden = !isPopcorn;
      }

      GeoAnimation anim = animMap.get(this.currentAnim);
      if (anim == null) {
         anim = animMap.get("idle");
      }
      if (anim == null) return;

      long now = System.currentTimeMillis();
      float elapsed = (float)(now - this.animStartTime) / 1000.0F;
      // Для бігу run_hop природні стрибки
      if ("run_hop".equals(this.currentAnim)) {
         elapsed *= 0.85F;
      } else if ("binky_jump".equals(this.currentAnim)) {
         // Моментальний динамічний стрибок бінкі
         elapsed *= 0.95F;
      }
      float time = anim.loop && anim.length > 0.0F ? elapsed % anim.length : Math.min(elapsed, anim.length);

      for (Map.Entry<String, GeoAnimation.BoneTrack> trackEntry : anim.bones.entrySet()) {
         GeoBone bone = geo.byName.get(trackEntry.getKey());
         if (bone != null) {
            GeoAnimation.BoneTrack track = trackEntry.getValue();
            if (track.rotation != null) {
               track.rotation.sample(time, this.animScratch);
               bone.rotX = bone.restRotX + (float)Math.toRadians((double)(-this.animScratch[0]));
               bone.rotY = bone.restRotY + (float)Math.toRadians((double)(-this.animScratch[1]));
               bone.rotZ = bone.restRotZ + (float)Math.toRadians((double)this.animScratch[2]);
            }
            if (track.position != null) {
               track.position.sample(time, this.animScratch);
               bone.posX = bone.restPosX + this.animScratch[0];
               bone.posY = bone.restPosY + this.animScratch[1];
               bone.posZ = bone.restPosZ + this.animScratch[2];
            }
            if (track.scale != null) {
               track.scale.sample(time, this.animScratch);
               bone.scaleX = bone.restScaleX * this.animScratch[0];
               bone.scaleY = bone.restScaleY * this.animScratch[1];
               bone.scaleZ = bone.restScaleZ * this.animScratch[2];
            }
         }
      }
   }

   private void renderBone(GeoBone bone, class_4587 stack, class_4588 consumer, int light) {
      if (!GeoTransforms.visible(bone)) return;
      if (!"popcorn_chill".equals(this.currentAnim)) {
         if ("chair_group".equals(bone.name) || "popcorn_group".equals(bone.name) || "popcorn_bone".equals(bone.name)) {
            return;
         }
      }
      stack.method_22903();
      try {
         stack.method_34425(GeoTransforms.bone(new Matrix4f(), bone));
         for (GeoCube cube : bone.cubes) {
            this.renderCube(cube, stack, consumer, light);
         }
         for (GeoBone child : bone.children) {
            this.renderBone(child, stack, consumer, light);
         }
      } finally {
         stack.method_22909();
      }
   }

   private static final org.joml.Vector3f NORMAL = new org.joml.Vector3f();
   private static final org.joml.Vector3f POSITION = new org.joml.Vector3f();

   private void renderCube(GeoCube cube, class_4587 stack, class_4588 consumer, int light) {
      stack.method_22903();
      try {
         stack.method_34425(GeoTransforms.cube(new Matrix4f(), cube));
         net.minecraft.class_4587.class_4665 current = stack.method_23760();
         Matrix4f matrix = current.method_23761();

         for (GeoQuad quad : cube.quads) {
            if (quad != null) {
               NORMAL.set(quad.nx, quad.ny, quad.nz);
               current.method_56821(NORMAL, NORMAL);

               for (int i = 0; i < 4; i++) {
                  int p = i * 3;
                  int u = i * 2;
                  POSITION.set(quad.positions[p], quad.positions[p + 1], quad.positions[p + 2]);
                  matrix.transformPosition(POSITION);
                  consumer.method_23919(
                     POSITION.x,
                     POSITION.y,
                     POSITION.z,
                     -1,
                     quad.uvs[u],
                     quad.uvs[u + 1],
                     655360,
                     light,
                     NORMAL.x,
                     NORMAL.y,
                     NORMAL.z
                  );
               }
            }
         }
      } finally {
         stack.method_22909();
      }
   }

   private static float lerpAngle(float from, float to, float delta) {
      float diff = class_3532.method_15393(to - from);
      return from + diff * delta;
   }

   private GeoModel getModel() {
      if (this.model == null && !this.loadAttempted) {
         this.loadResources();
      }
      return this.model;
   }

   private Map<String, GeoAnimation> getAnimations() {
      if (this.animations == null && !this.loadAttempted) {
         this.loadResources();
      }
      return this.animations;
   }

   private void loadResources() {
      this.loadAttempted = true;
      try {
         String geoJson = null;
         try (InputStream in = Pet.class.getResourceAsStream("/assets/client/models/vuglyk_geometry.json")) {
            if (in != null) {
               geoJson = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
         } catch (Throwable ignored) {}

         String animJson = null;
         try (InputStream in = Pet.class.getResourceAsStream("/assets/client/models/vuglyk_animations.json")) {
            if (in != null) {
               animJson = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
         } catch (Throwable ignored) {}

         class_310 client = class_310.method_1551();
         if (geoJson == null && client != null && client.method_1478() != null) {
            Optional<class_3298> modelRes = client.method_1478().method_14486(MODEL_ID);
            if (modelRes.isPresent()) {
               try (InputStream in = modelRes.get().method_14482()) {
                  geoJson = new String(in.readAllBytes(), StandardCharsets.UTF_8);
               }
            }
         }

         if (animJson == null && client != null && client.method_1478() != null) {
            Optional<class_3298> animRes = client.method_1478().method_14486(ANIM_ID);
            if (animRes.isPresent()) {
               try (InputStream in = animRes.get().method_14482()) {
                  animJson = new String(in.readAllBytes(), StandardCharsets.UTF_8);
               }
            }
         }

         if (geoJson != null) {
            this.model = GeoModelParser.parse(geoJson);
            LOGGER.info("[Pet] Модель успішно завантажена (кісток: {})", this.model != null ? this.model.topLevel.size() : 0);
         } else {
            LOGGER.error("[Pet] Не вдалося знайти vuglyk_geometry.json");
            this.loadAttempted = false;
         }

         if (animJson != null) {
            this.animations = GeoAnimationParser.parse(animJson);
            LOGGER.info("[Pet] Анімації успішно завантажені ({})", this.animations != null ? this.animations.keySet() : "null");
         } else {
            LOGGER.error("[Pet] Не вдалося знайти vuglyk_animations.json");
            this.loadAttempted = false;
         }
      } catch (Exception ex) {
         LOGGER.error("[Pet] Помилка завантаження ресурсів", ex);
         this.loadAttempted = false;
      }
   }
}
