package ru.mentions.module.impl.render;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1921;
import net.minecraft.class_238;
import net.minecraft.class_2394;
import net.minecraft.class_2398;
import net.minecraft.class_243;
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
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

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

   // Настройки согласно ТЗ
   public BooleanSetting petEnabled = new BooleanSetting(this, "Включить", true);
   public SliderSetting detectionRadius = new SliderSetting(this, "Радиус поиска", 12.0F, 3.0F, 30.0F, 0.5F);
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
   public SliderSetting modelScale = new SliderSetting(this, "Масштаб", 0.65F, 0.2F, 2.0F, 0.05F);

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
      this.petPos = null;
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
   }

   @EventHandler
   public void onAttack(AttackEvent event) {
      if (!this.petEnabled.getValue()) return;
      class_1297 target = event.getTarget();
      if (target instanceof class_1309) {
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
      if (!this.petEnabled.getValue() || mc.field_1724 == null || this.petPos == null) return;
      if (event.getKey() == 1) { // ПКМ (Right Click)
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
         // Спавн 8 сердечек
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
            this.playAnimation("binky_jump", 1.05F);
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
   public void onTick(EventTick event) {
      if (!this.petEnabled.getValue() || mc.field_1724 == null) return;

      float dt = 0.05F; // 1 тик = 0.05 сек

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

      // Окно комбата
      long now = System.currentTimeMillis();
      if (this.inCombat && (now - this.lastHitTime) > (long)(this.pvpHitWindowSeconds.getValue() * 1000.0F)) {
         this.inCombat = false;
         this.combatHits = 0;
      }

      // Режим попкорна
      if (this.popcornModeActive) {
         this.popcornTimeRemaining -= dt;
         if (this.popcornTimeRemaining <= 0.0F) {
            this.popcornModeActive = false;
            this.popcornTargetPos = null;
         }
      }

      // Проверка движения игрока
      class_243 playerPos = mc.field_1724.method_18798();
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
      if (!this.petEnabled.getValue() || mc.field_1724 == null || mc.field_1687 == null) return;

      GeoModel geo = this.getModel();
      Map<String, GeoAnimation> animMap = this.getAnimations();
      if (geo == null || animMap == null) return;

      long nanoNow = System.nanoTime();
      float frameDelta = this.lastFrameNanos == 0L ? 0.05F : class_3532.method_15363((float)(nanoNow - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.08F);
      this.lastFrameNanos = nanoNow;

      class_1657 player = mc.field_1724;
      class_243 playerPos = player.method_30950(e.getTickDelta());

      if (this.petPos == null) {
         float yaw = player.method_36454();
         double rad = Math.toRadians((double)yaw + 135.0);
         double fx = playerPos.field_1352 - Math.sin(rad) * 2.0;
         double fz = playerPos.field_1350 + Math.cos(rad) * 2.0;
         this.petPos = new class_243(fx, playerPos.field_1351, fz);
         this.petYaw = yaw;
      }

      double distToPlayer = this.petPos.method_1022(playerPos);
      float detRad = this.detectionRadius.getValue();
      float followRad = this.followRadius.getValue();

      // Обновление состояния и анимаций по ТЗ (Раздел 5)
      this.updateStateAndMovement(playerPos, distToPlayer, detRad, followRad, frameDelta);

      // Применение текущей анимации к костям
      this.applyAnimationToModel(geo, animMap);

      // Рендеринг 3D модели
      class_4587 matrices = e.getMatrixStack();
      class_243 cam = mc.field_1773.method_19418().method_71156();
      class_243 renderPos = this.petPos.method_1020(cam);

      matrices.method_22903();
      matrices.method_22904(renderPos.field_1352, renderPos.field_1351, renderPos.field_1350);
      matrices.method_22907(class_7833.field_40716.rotationDegrees(180.0F - this.petYaw));

      float s = this.modelScale.getValue() * 0.0625F; // приведение к масштабу блоков (bbmodel 16 units = 1 block)
      matrices.method_22905(s, s, s);

      class_4598 immediate = class_4597.method_22991(this.allocator);
      class_1921 renderLayer = CosmeticRenderLayers.layer(TEXTURE_ID);
      class_4588 consumer = immediate.method_73477(renderLayer);

      int light = 15728880; // Fullbright чистый рендер
      int tint = -1;

      for (GeoBone bone : geo.topLevel) {
         this.renderBone(bone, matrices, consumer, light, tint);
      }

      immediate.method_22993();
      matrices.method_22909();
   }

   private void updateStateAndMovement(class_243 playerPos, double distToPlayer, float detRad, float followRad, float delta) {
      // 1. Одноразовая анимация (binky_jump или scratch_ear)
      if (this.oneShotRemaining > 0.0F) {
         // Сохраняем ориентацию на игрока во время idle/scratch
         if (!this.currentAnim.equals("binky_jump")) {
            this.rotateTowards(playerPos, delta * 4.0F);
         }
         return;
      }

      // 2. Режим попкорна
      if (this.popcornModeActive) {
         class_243 target = this.popcornTargetPos != null ? this.popcornTargetPos : playerPos;
         double distToTarget = this.petPos.method_1022(target);
         if (distToTarget > 0.45) {
            this.moveTo(target, 4.8 * (double)delta);
            this.setLoopAnimation("run_hop");
         } else {
            this.setLoopAnimation("popcorn_chill");
            this.rotateTowards(playerPos, delta * 3.0F);
         }
         return;
      }

      // 3. Бой / PvP (combatHits < pvpHitThreshold)
      if (this.inCombat) {
         if (distToPlayer > (double)followRad && distToPlayer <= (double)detRad) {
            this.moveTo(playerPos, 5.2 * (double)delta);
            this.setLoopAnimation("run_hop");
            this.checkBinkyTrigger();
         } else {
            this.setLoopAnimation("pvp_alert");
            this.rotateTowards(playerPos, delta * 5.0F);
            this.checkBinkyTrigger();
         }
         return;
      }

      // 4. Обычный режим в пределах detectionRadius
      if (distToPlayer <= (double)detRad) {
         boolean playerMoving = this.playerStillSeconds < this.playerStandStillSeconds.getValue();
         if (playerMoving && distToPlayer > (double)followRad) {
            this.moveTo(playerPos, 4.4 * (double)delta);
            this.setLoopAnimation("run_hop");
            this.checkBinkyTrigger();
         } else {
            // Игрок стоит или кролик уже близко
            this.setLoopAnimation("idle");
            this.rotateTowards(playerPos, delta * 3.5F);

            if (this.scratchCooldownTimer <= 0.0F && distToPlayer <= (double)followRad) {
               this.playAnimation("scratch_ear", 2.1F);
               this.scratchCooldownTimer = this.scratchCooldownSeconds.getValue();
            }
         }
         return;
      }

      // 5. Игрок вне detectionRadius
      this.setLoopAnimation("idle");
      if (this.scratchCooldownTimer <= 0.0F) {
         this.playAnimation("scratch_ear", 2.1F);
         this.scratchCooldownTimer = this.scratchCooldownSeconds.getValue();
      }
   }

   private void checkBinkyTrigger() {
      if (this.binkyCooldownTimer <= 0.0F && this.oneShotRemaining <= 0.0F) {
         float chance = this.getCurrentBinkyChance();
         if (this.random.nextFloat() < (chance * 0.04F)) { // частота проверки в кадрах
            this.playAnimation("binky_jump", 1.05F);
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
         this.petPos = this.petPos.method_1019(new class_243(nx * moveStep, 0.0, nz * moveStep));
         this.petPos = new class_243(this.petPos.field_1352, target.field_1351, this.petPos.field_1350);

         float targetYaw = (float)Math.toDegrees(Math.atan2(diff.field_1352, diff.field_1350));
         this.petYaw = lerpAngle(this.petYaw, targetYaw, 0.25F);
      }
   }

   private void rotateTowards(class_243 target, float speed) {
      class_243 diff = target.method_1020(this.petPos);
      float targetYaw = (float)Math.toDegrees(Math.atan2(diff.field_1352, diff.field_1350));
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
      GeoAnimation anim = animMap.get(this.currentAnim);
      if (anim == null) {
         anim = animMap.get("idle");
      }
      if (anim == null) return;

      long now = System.currentTimeMillis();
      float elapsed = (float)(now - this.animStartTime) / 1000.0F;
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

   private void renderBone(GeoBone bone, class_4587 stack, class_4588 consumer, int light, int tint) {
      if (!GeoTransforms.visible(bone)) return;
      stack.method_22903();
      try {
         stack.method_34425(GeoTransforms.bone(new Matrix4f(), bone));
         for (GeoCube cube : bone.cubes) {
            this.renderCube(cube, stack, consumer, light, tint);
         }
         for (GeoBone child : bone.children) {
            this.renderBone(child, stack, consumer, light, tint);
         }
      } finally {
         stack.method_22909();
      }
   }

   private static final org.joml.Vector3f NORMAL = new org.joml.Vector3f();
   private static final org.joml.Vector3f POSITION = new org.joml.Vector3f();

   private void renderCube(GeoCube cube, class_4587 stack, class_4588 consumer, int light, int tint) {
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
                     tint,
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
         Optional<class_3298> modelRes = class_310.method_1551().method_1478().method_14486(MODEL_ID);
         if (modelRes.isPresent()) {
            try (InputStream in = modelRes.get().method_14482()) {
               String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
               this.model = GeoModelParser.parse(json);
            }
         }

         Optional<class_3298> animRes = class_310.method_1551().method_1478().method_14486(ANIM_ID);
         if (animRes.isPresent()) {
            try (InputStream in = animRes.get().method_14482()) {
               String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
               this.animations = GeoAnimationParser.parse(json);
            }
         }
      } catch (Exception ex) {
         LOGGER.error("Failed to load Pet resources", ex);
      }
   }
}
