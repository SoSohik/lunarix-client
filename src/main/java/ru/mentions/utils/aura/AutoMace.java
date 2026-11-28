package ru.mentions.utils.aura;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1268;
import net.minecraft.class_1309;
import net.minecraft.class_1713;
import net.minecraft.class_1799;
import net.minecraft.class_1792;
import net.minecraft.class_1802;
import net.minecraft.class_243;
import net.minecraft.class_3532;
import ru.mentions.manager.rotation.Rotation;
import ru.mentions.manager.rotation.RotationProcess;
import ru.mentions.utils.annotation.IMinecraft;
import ru.mentions.utils.client.ClientInteractionAccess;

@Environment(EnvType.CLIENT)
public class AutoMace implements IMinecraft {
   public enum State {
      WAIT,
      SWAP_WIND,
      ROTATE,
      THROW,
      JUMP_WAIT,
      JUMP,
      SWAP_MACE,
      ATTACK;
   }

   private static final long SEQUENCE_TIMEOUT_MS = 6000L;
   private static final float MIN_SMASH_FALL = 1.5F;
   private static final int ROTATION_PRIORITY = 8;

   private State state = State.WAIT;
   private class_1309 target;
   private int jumpWaitTicks;
   private int rotateTicks;
   private long sequenceStartedAt;
   private boolean releaseJumpKey;
   private int savedSlot = -1;
   private boolean useWindCharge = true;

   public boolean isActive() {
      return this.state != State.WAIT;
   }

   public State getState() {
      return this.state;
   }

   public boolean shouldStopMovement() {
      return this.state == State.ROTATE
         || this.state == State.THROW
         || this.state == State.JUMP_WAIT
         || this.state == State.JUMP;
   }

   public void setUseWindCharge(boolean value) {
      this.useWindCharge = value;
   }

   public void reset() {
      this.releaseJump();
      this.restoreSlot();
      this.state = State.WAIT;
      this.target = null;
      this.jumpWaitTicks = 0;
      this.rotateTicks = 0;
      this.sequenceStartedAt = 0L;
      this.savedSlot = -1;
   }

   public void onDisable() {
      this.releaseJump();
      RotationProcess.releaseRotation();
      this.restoreSlot();
      this.state = State.WAIT;
      this.target = null;
      this.savedSlot = -1;
   }

   public void tick(class_1309 target, float triggerRange, float attackRange, int jumpDelayTicks) {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1761 == null) {
         this.reset();
         return;
      }

      if (this.releaseJumpKey) {
         this.releaseJump();
      }

      if (this.state == State.WAIT) {
         this.handleWait(target, triggerRange);
         return;
      }

      if (System.currentTimeMillis() - this.sequenceStartedAt >= 6000L) {
         this.reset();
         return;
      }

      switch (this.state) {
         case SWAP_WIND:
            this.handleSwapWind();
            break;
         case ROTATE:
            this.handleRotate();
            break;
         case THROW:
            this.handleThrow();
            break;
         case JUMP_WAIT:
            this.handleJumpWait(jumpDelayTicks);
            break;
         case JUMP:
            this.handleJump();
            break;
         case SWAP_MACE:
            this.handleSwapMace();
            break;
         case ATTACK:
            if (this.target != null && this.target.method_5805() && this.target != mc.field_1724) {
               this.handleAttack(this.target, attackRange);
            } else {
               this.reset();
            }
      }
   }

   private void handleWait(class_1309 candidate, float triggerRange) {
      if (candidate == null || candidate == mc.field_1724 || !candidate.method_5805()) {
         return;
      }

      if (!this.hasRequiredItems()) {
         return;
      }

      if (AuraUtil.getStrictDistance(candidate) > (double)triggerRange) {
         return;
      }

      this.target = candidate;
      this.sequenceStartedAt = System.currentTimeMillis();
      this.rotateTicks = 0;
      this.jumpWaitTicks = 0;
      this.state = this.useWindCharge && this.findItemSlot(class_1802.field_49098) >= 0
         ? State.SWAP_WIND
         : State.JUMP;
   }

   private void handleSwapWind() {
      if (this.switchToItem(class_1802.field_49098)) {
         this.state = State.ROTATE;
         this.rotateTicks = 0;
      } else {
         this.state = State.JUMP;
      }
   }

   private void handleRotate() {
      float throwYaw = this.getThrowYaw();
      RotationProcess.update(new Rotation(throwYaw, 90.0F), 360.0F, 360.0F, 1, ROTATION_PRIORITY);
      this.rotateTicks++;
      if ((mc.field_1724.method_36455() >= 80.0F && this.rotateTicks >= 2) || this.rotateTicks >= 6) {
         this.state = State.THROW;
      }
   }

   private void handleThrow() {
      class_1799 hand = mc.field_1724.method_6047();
      if (hand.method_31574(class_1802.field_49098)
         && !mc.field_1724.method_7357().method_7904(hand)) {
         mc.field_1761.method_2919(mc.field_1724, class_1268.field_5808);
         this.state = State.JUMP_WAIT;
         this.jumpWaitTicks = 0;
      } else {
         this.state = State.JUMP;
      }
   }

   private void handleJumpWait(int jumpDelayTicks) {
      this.jumpWaitTicks++;
      if (this.jumpWaitTicks > jumpDelayTicks) {
         this.state = State.JUMP;
      }
   }

   private void handleJump() {
      if (mc.field_1690 != null) {
         mc.field_1690.field_1903.method_23481(true);
         this.releaseJumpKey = true;
      }

      if (mc.field_1724.method_24828()) {
         mc.field_1724.method_6043();
      }

      this.state = State.SWAP_MACE;
   }

   private void handleSwapMace() {
      if (this.switchToItem(class_1802.field_49814)) {
         this.state = State.ATTACK;
      } else {
         this.reset();
      }
   }

   private void handleAttack(class_1309 target, float attackRange) {
      class_243 eye = mc.field_1724.method_33571();
      class_243 point = AuraUtil.getClosestVec(eye, target);
      double dx = point.field_1352 - eye.field_1352;
      double dy = point.field_1351 - eye.field_1351;
      double dz = point.field_1350 - eye.field_1350;
      float yaw = class_3532.method_15393((float)Math.toDegrees(Math.atan2(-dx, dz)));
      float pitch = (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
      RotationProcess.update(new Rotation(yaw, pitch), 360.0F, 360.0F, 1, ROTATION_PRIORITY);

      if (this.canSmashNow(target, attackRange)) {
         if (mc.field_1724.method_6039()) {
            mc.field_1761.method_2897(mc.field_1724);
         }

         UAttack.useEntity(target, null, null, class_1268.field_5808, false);
         this.reset();
      }
   }

   private boolean canSmashNow(class_1309 target, float attackRange) {
      if (mc.field_1724.method_24828()) {
         return false;
      }

      if (mc.field_1724.method_18798().field_1351 >= 0.0) {
         return false;
      }

      if (mc.field_1724.field_6017 < MIN_SMASH_FALL) {
         return false;
      }

      return AuraUtil.getStrictDistance(target) <= (double)attackRange;
   }

   private float getThrowYaw() {
      class_1309 t = this.target;
      if (t == null || mc.field_1724 == null) {
         return mc.field_1724 != null ? mc.field_1724.method_36454() : 0.0F;
      }

      class_243 eye = mc.field_1724.method_33571();
      class_243 point = AuraUtil.getClosestVec(eye, t);
      double dx = point.field_1352 - eye.field_1352;
      double dz = point.field_1350 - eye.field_1350;
      return class_3532.method_15393((float)Math.toDegrees(Math.atan2(-dx, dz)));
   }

   private boolean hasRequiredItems() {
      return this.findItemSlot(class_1802.field_49814) >= 0
         && (!this.useWindCharge || this.findItemSlot(class_1802.field_49098) >= 0);
   }

   private int findItemSlot(class_1792 item) {
      if (mc.field_1724 == null) {
         return -1;
      }

      for (int i = 0; i < 9; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (!stack.method_7960() && stack.method_31574(item)) {
            return i;
         }
      }

      for (int i = 9; i < 36; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (!stack.method_7960() && stack.method_31574(item)) {
            return i;
         }
      }

      return -1;
   }

   private boolean switchToItem(class_1792 item) {
      if (mc.field_1724 == null || mc.field_1761 == null) {
         return false;
      }

      if (mc.field_1724.method_6047().method_31574(item)) {
         return true;
      }

      int slot = this.findItemSlot(item);
      if (slot < 0) {
         return false;
      }

      int current = mc.field_1724.method_31548().method_67532();
      if (slot < 9) {
         if (slot == current) {
            return true;
         }

         if (this.savedSlot == -1) {
            this.savedSlot = current;
         }

         mc.field_1724.method_31548().method_61496(slot);
         ClientInteractionAccess.syncSelectedSlot(mc.field_1761);
         return true;
      }

      if (this.savedSlot == -1) {
         this.savedSlot = current;
      }

      int syncId = mc.field_1724.field_7512 != null ? mc.field_1724.field_7512.field_7763 : mc.field_1724.field_7498.field_7763;
      int containerSlot = slot;
      mc.field_1761.method_2906(syncId, containerSlot, current, class_1713.field_7791, mc.field_1724);
      ClientInteractionAccess.syncSelectedSlot(mc.field_1761);
      return true;
   }

   private void releaseJump() {
      if (mc.field_1690 != null) {
         mc.field_1690.field_1903.method_23481(false);
      }

      this.releaseJumpKey = false;
   }

   private void restoreSlot() {
      if (this.savedSlot != -1 && this.savedSlot < 9 && mc.field_1724 != null && mc.field_1761 != null) {
         int current = mc.field_1724.method_31548().method_67532();
         if (current != this.savedSlot) {
            mc.field_1724.method_31548().method_61496(this.savedSlot);
            ClientInteractionAccess.syncSelectedSlot(mc.field_1761);
         }
      }

      this.savedSlot = -1;
   }
}
