package ru.mentions.module.impl.combat;

import java.util.Locale;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1308;
import net.minecraft.class_1309;
import net.minecraft.class_1531;
import net.minecraft.class_1657;
import net.minecraft.class_1799;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_2960;
import net.minecraft.class_3532;
import net.minecraft.class_746;
import net.minecraft.class_7923;
import ru.mentions.Client;
import ru.mentions.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class CombatTargeting implements IMinecraft {
   private CombatTargeting() {
   }

   public static class_1309 getTarget(float range, boolean players, boolean mobs, boolean friends, boolean throughWalls, boolean nakedPlayers) {
      if (mc.field_1724 == null || mc.field_1687 == null) {
         return null;
      }

      class_1309 preferred = AttackAura.target;
      if (isValidTarget(preferred, range, players, mobs, friends, throughWalls, nakedPlayers)) {
         return preferred;
      }

      class_1309 aim = AimBot.target;
      if (isValidTarget(aim, range, players, mobs, friends, throughWalls, nakedPlayers)) {
         return aim;
      }

      class_1309 trigger = TriggerBot.targets;
      if (isValidTarget(trigger, range, players, mobs, friends, throughWalls, nakedPlayers)) {
         return trigger;
      }

      class_243 eye = mc.field_1724.method_33571();
      class_243 look = mc.field_1724.method_5828(1.0F).method_1029();
      class_1309 best = null;
      double bestAngle = Double.MAX_VALUE;

      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (entity instanceof class_1309 living && isValidTarget(living, range, players, mobs, friends, throughWalls, nakedPlayers)) {
            class_243 aimPos = getAimPosition(living, "Ближайшая");
            class_243 to = aimPos.method_1020(eye).method_1029();
            double dot = class_3532.method_15350(look.method_1026(to), -1.0, 1.0);
            double angle = Math.toDegrees(Math.acos(dot));
            if (angle < bestAngle) {
               bestAngle = angle;
               best = living;
            }
         }
      }

      return best;
   }

   public static boolean isValidTarget(class_1309 entity, float range, boolean players, boolean mobs, boolean friends, boolean throughWalls, boolean nakedPlayers) {
      if (entity == null || entity == mc.field_1724 || entity instanceof class_746 || !entity.method_5805() || entity.method_5655() || entity instanceof class_1531) {
         return false;
      }

      if (mc.field_1724.method_5739(entity) > range) {
         return false;
      }

      if (!throughWalls && !mc.field_1724.method_6057(entity)) {
         return false;
      }

      if (entity instanceof class_1657 player) {
         if (!players) {
            return false;
         }

         if (player.method_68878() || player.method_7325()) {
            return false;
         }

         if (player.method_18396() <= 0.0F && !nakedPlayers) {
            return false;
         }

         String name = player.method_5477().getString();
         if (Client.get().friendManager().isFriend(name)) {
            return friends;
         }

         return !AntiBot.getInstance().isBot(player);
      }

      return entity instanceof class_1308 && mobs;
   }

   public static class_243 getAimPosition(class_1309 target, String point) {
      double height = (double)target.method_17682();
      if ("Голова".equals(point)) {
         return target.method_73189().method_1031(0.0, height * 0.88, 0.0);
      } else if ("Тело".equals(point)) {
         return target.method_73189().method_1031(0.0, height * 0.55, 0.0);
      } else if ("Центр".equals(point)) {
         return target.method_73189().method_1031(0.0, height * 0.5, 0.0);
      } else {
         class_243 eyePos = mc.field_1724.method_33571();
         class_238 box = target.method_5829();
         double minX = box.field_1323 + 0.05;
         double maxX = box.field_1320 - 0.05;
         double minY = box.field_1322 + 0.15;
         double maxY = box.field_1325 - 0.15;
         double minZ = box.field_1321 + 0.05;
         double maxZ = box.field_1324 - 0.05;
         double x = class_3532.method_15350(eyePos.field_1352, Math.min(minX, maxX), Math.max(minX, maxX));
         double y = class_3532.method_15350(eyePos.field_1351, Math.min(minY, maxY), Math.max(minY, maxY));
         double z = class_3532.method_15350(eyePos.field_1350, Math.min(minZ, maxZ), Math.max(minZ, maxZ));
         return new class_243(x, y, z);
      }
   }

   public static class_243 predictedPosition(class_1309 target, double ticks) {
      class_243 pos = target.method_73189();
      class_243 vel = target.method_18798();
      return pos.method_1020(vel.method_1021(ticks));
   }

   public static String itemPath(class_1799 stack) {
      if (stack == null || stack.method_7960()) {
         return "";
      }

      try {
         class_2960 id = class_7923.field_41178.method_10221(stack.method_7909());
         if (id != null) {
            return id.method_12832();
         }
      } catch (Throwable ignored) {
      }

      return stack.method_7909().toString().toLowerCase(Locale.ROOT);
   }

   public static boolean isProjectileItem(class_1799 stack) {
      String path = itemPath(stack);
      if (path.isEmpty()) {
         return false;
      }

      return path.contains("bow")
         || path.contains("crossbow")
         || path.contains("trident")
         || path.contains("snowball")
         || path.contains("egg")
         || path.contains("ender_pearl")
         || path.contains("splash_potion")
         || path.contains("lingering_potion")
         || path.contains("fire_charge")
         || path.contains("wind_charge")
         || path.contains("experience_bottle")
         || path.contains("spear");
   }

   public static boolean isSpearItem(class_1799 stack) {
      if (stack == null || stack.method_7960()) {
         return false;
      }

      String path = itemPath(stack);
      String name = stack.method_7909().toString().toLowerCase(Locale.ROOT);
      return path.contains("spear") || path.contains("trident") || name.contains("spear") || name.contains("trident");
   }

   public static int findHotbar(Predicate<class_1799> predicate) {
      if (mc.field_1724 == null) {
         return -1;
      }

      for (int i = 0; i < 9; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (!stack.method_7960() && predicate.test(stack)) {
            return i;
         }
      }

      return -1;
   }

   public static int findInventory(Predicate<class_1799> predicate) {
      if (mc.field_1724 == null) {
         return -1;
      }

      for (int i = 0; i < 36; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (!stack.method_7960() && predicate.test(stack)) {
            return i;
         }
      }

      return -1;
   }
}
