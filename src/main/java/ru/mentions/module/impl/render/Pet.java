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

   // Настройки согласно ТЗ
   public SliderSetting detectionRadius = new SliderSetting(this, "Радиус поиска", 16.0F, 3.0F, 30.0F, 0.5F);
   public SliderSetting followRadius = new SliderSetting(this, "Дистанция следования", 2.4F, 1.0F, 8.0F, 0.1F);
   public SliderSetting playerStandStillSeconds = new SliderSetting(this, "Ожидание покоя", 10.0F, 1.0F, 30.0F, 0.5F);
   public SliderSetting pvpHitThreshold = new SliderSetting(this, "Ударов для попкорна", 10.0F, 1.0F, 30.0F, 1.0F);
   public SliderSetting pvpHitWindowSeconds = new SliderSetting(this, "Окно комбата (сек)", 15.0F, 3.0F, 60.0F, 1.0F);
   public SliderSetting popcornChillDistance = new SliderSetting(this, "Дистанция попкорна", 4.5F, 1.5F, 10.0F, 0.5F);
   public SliderSetting popcornChillDurationSeconds = new SliderSetting(this, "Время попкорна (сек)", 12.0F, 3.0F, 60.0F, 1.0F);
   public SliderSetting binkyCooldownSeconds = new SliderSetting(this, "Кулдаун бинки (сек)", 6.0F, 1.0F, 30.0F, 0.5F);
   public SliderSetting baseBinkyChance = new SliderSetting(this, "Базовый шанс бинки", 0.25F, 0.0F, 1.0F, 0.05F);
   public SliderSetting pettingBinkyBoostChance = new SliderSetting(this, "Буст шанс бинки", 0.75F, 0.0F, 1.0F, 0.05F);
   public SliderSetting pettingBoostDurationSeconds = new SliderSetting(this, "Длительность буста", 8.0F, 1.0F, 20.0F, 0.5F);
   public SliderSetting scratchCooldownSeconds = new SliderSetting(this, "Кулдаун чухания (сек)", 12.0F, 2.0F, 60.0F, 1.0F);
   public SliderSetting modelScale = new SliderSetting(this, "Масштаб", 1.0F, 0.2F, 3.0F, 0.05F);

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
   private String currentAnim = "idle";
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

   // Таймеры и шансы
   private float pettingBoostTimer = 0.0F;
   private float binkyCooldownTimer = 0.0F;
   private float scratchCooldownTimer = 0.0F;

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
      this.pettingBoostTimer = 0.0F;
      this.binkyCooldownTimer = 0.0F;
      this.scratchCooldownTimer = 0.0F;
      this.oneShotRemaining = 0.0F;
      this.currentAnim = "idle";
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

         if (this.combatHits >= this.pvpHitThreshold.getValue().intValue() && !this.popcornModeActive) {
            this.popcornModeActive = true;
            this.popcornTimeRemaining = this.popcornChillDurationSeconds.getValue();
            this.combatHits = 0;

            if (mc.field_1724 != null) {
               float playerYaw = mc.field_1724.method_36454();
               double angle = Math.toRadians((double)playerYaw + 135.0);
               double dist = (double)this.popcornChillDistance.getValue();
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

      this.pettingBoostTimer = this.pettingBoostDurationSeconds.getValue();

      if (this.binkyCooldownTimer <= 0.0F && this.oneShotRemaining <= 0.0F && !this.popcornModeActive) {
         float chance = this.getCurrentBinkyChance();
         if (this.random.nextFloat() < chance) {
            this.playAnimation("binky_jump", 0.75F);
            this.binkyCooldownTimer = this.binkyCooldownSeconds.getValue();
         }
      }
   }

   private float getCurrentBinkyChance() {
      float base = this.baseBinkyChance.getValue();
      float boost = this.pettingBinkyBoostChance.getValue();
      float totalDur = this.pettingBoostDurationSeconds.getValue();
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
      this.oneShotRemaining = 0.0F;
      this.currentAnim = "idle";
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
      if (this.inCombat && (now - this.lastHitTime) > (long)(this.pvpHitWindowSeconds.getValue() * 1000.0F)) {
         this.inCombat = false;
         this.combatHits = 0;
      }

      if (this.popcornModeActive) {
         // Попкорн режим активний доти, поки гравець пехається (!inCombat завершує режим)
         if (!this.inCombat) {
            this.popcornModeActive = false;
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

      float detRad = this.detectionRadius.getValue();
      float followRad = this.followRadius.getValue();

      // Спавн / респавн поруч з гравцем при першому запуску або якщо занадто далеко (телепорт/смерть)
      if (this.petPos == null || this.petPos.method_1022(playerPos) > (double)(detRad * 1.5F)) {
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
         if (!this.currentAnim.equals("binky_jump")) {
            this.rotateTowards(playerPos, delta * 8.0F);
         }
         return;
      }

      if (this.popcornModeActive) {
         class_243 target = this.popcornTargetPos != null ? this.popcornTargetPos : playerPos;
         double distToTarget = this.petPos.method_1022(target);
         if (distToTarget > 0.45) {
            this.moveTo(target, 5.5 * (double)delta);
            this.setLoopAnimation("run_hop");
         } else {
            // Кріль сидить на диванчику, дивиться бій і спокійно їсть попкорн без зміщення
            this.setLoopAnimation("popcorn_chill");
         }
         return;
      }

      if (this.inCombat) {
         if (distToPlayer > (double)followRad && distToPlayer <= (double)(detRad * 1.5F)) {
            this.moveTo(playerPos, 6.0 * (double)delta);
            this.setLoopAnimation("run_hop");
            this.checkBinkyTrigger();
         } else {
            this.setLoopAnimation("pvp_alert");
            this.rotateTowards(playerPos, delta * 8.0F);
            this.checkBinkyTrigger();
         }
         return;
      }

      if (distToPlayer <= (double)detRad) {
         boolean playerMoving = this.playerStillSeconds < this.playerStandStillSeconds.getValue();
         if (playerMoving && distToPlayer > (double)followRad) {
            this.moveTo(playerPos, 5.0 * (double)delta);
            this.setLoopAnimation("run_hop");
            this.checkBinkyTrigger();
         } else {
            this.setLoopAnimation("idle");
            this.rotateTowards(playerPos, delta * 6.0F);

            if (this.scratchCooldownTimer <= 0.0F && distToPlayer <= (double)followRad) {
               this.playAnimation("scratch_ear", 1.8F);
               this.scratchCooldownTimer = this.scratchCooldownSeconds.getValue();
            }
         }
         return;
      }

      this.setLoopAnimation("idle");
      if (this.scratchCooldownTimer <= 0.0F) {
         this.playAnimation("scratch_ear", 1.8F);
         this.scratchCooldownTimer = this.scratchCooldownSeconds.getValue();
      }
   }

   private void checkBinkyTrigger() {
      if (this.binkyCooldownTimer <= 0.0F && this.oneShotRemaining <= 0.0F) {
         float chance = this.getCurrentBinkyChance();
         if (this.random.nextFloat() < (chance * 0.06F)) {
            this.playAnimation("binky_jump", 0.75F);
            this.binkyCooldownTimer = this.binkyCooldownSeconds.getValue();
         }
      }
   }

   private void moveTo(class_243 target, double step) {
      class_243 diff = target.method_1020(this.petPos);
      double horizDist = Math.sqrt(diff.field_1352 * diff.field_1352 + diff.field_1350 * diff.field_1350);
      if (horizDist > 0.01) {
         double moveStep = Math.min(horizDist, step);
         double nx = diff.field_1352 / horizDist;
         double nz = diff.field_1350 / horizDist;
         double nextX = this.petPos.field_1352 + nx * moveStep;
         double nextZ = this.petPos.field_1350 + nz * moveStep;
         double targetGroundY = this.findGroundY(nextX, target.field_1351, nextZ);

         // Плавна зміна висоти до рівня землі: опускаємось швидше, щоб не зависати в повітрі
         double curY = this.petPos.field_1351;
         double diffY = targetGroundY - curY;
         double ySpeed = diffY < 0 ? step * 3.5 : step * 1.5;
         double newY = Math.abs(diffY) > 0.05 ? curY + Math.signum(diffY) * Math.min(Math.abs(diffY), ySpeed) : targetGroundY;

         this.petPos = new class_243(nextX, newY, nextZ);

         // Лицем дивиться строго вперед по руху без бокового зміщення
         float targetYaw = (float)Math.toDegrees(Math.atan2(-diff.field_1352, diff.field_1350));
         this.petYaw = lerpAngle(this.petYaw, targetYaw, 0.45F);
      }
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
      // Для бігу run_hop трохи сповільнюємо швидкість анімації, щоб стрибки були природними та не смиканими
      if ("run_hop".equals(this.currentAnim)) {
         elapsed *= 0.65F;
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
