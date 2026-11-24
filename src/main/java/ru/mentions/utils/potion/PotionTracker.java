package ru.mentions.utils.potion;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_1686;
import net.minecraft.class_1799;
import net.minecraft.class_310;
import ru.mentions.module.impl.display.InterFace;

@Environment(EnvType.CLIENT)
public final class PotionTracker {
   private static final long MAX_AGE_MILLIS = 6000L;
   private static final long ATTRIBUTION_TTL_MILLIS = 12000L;
   private static final double SPLASH_RADIUS_SQ = 30.25;
   private static final int MAX_IMPACTS = 128;
   private static final List<PotionTracker.Impact> IMPACTS = new CopyOnWriteArrayList<>();
   private static final Map<String, PotionTracker.Attribution> ATTRIBUTIONS = new ConcurrentHashMap<>();

   private PotionTracker() {
   }

   public record Impact(double x, double y, double z, long timeMillis, String label, String buffId, String throwerName, int throwerId) {
   }

   public record Attribution(String buffId, String label, String throwerName, long expiryMillis, boolean notified) {
   }

   public static void onPotionCollision(class_1686 potion) {
      try {
         class_310 mc = class_310.method_1551();
         if (mc.field_1687 == null || mc.field_1724 == null) {
            return;
         }

         class_1799 stack = potion.method_7495();
         CustomBuffs.CustomBuff buff = CustomBuffs.findByItemStack(stack);
         String label;
         String buffId;
         if (buff != null) {
            label = buff.getLocalizedName();
            buffId = buff.getId();
         } else {
            label = cleanStackName(stack);
            buffId = null;
         }

         class_1297 owner = potion.method_24921();
         String throwerName = null;
         int throwerId = -1;
         if (owner instanceof class_1657 thrower) {
            throwerName = thrower.method_5477().getString();
            throwerId = thrower.method_5628();
         }

         double x = potion.method_23317();
         double y = potion.method_23318();
         double z = potion.method_23321();
         long now = System.currentTimeMillis();
         IMPACTS.removeIf(impact -> now - impact.timeMillis() > MAX_AGE_MILLIS);
         IMPACTS.add(new PotionTracker.Impact(x, y, z, now, label, buffId, throwerName, throwerId));
         if (IMPACTS.size() > MAX_IMPACTS) {
            IMPACTS.remove(0);
         }

         ATTRIBUTIONS.values().removeIf(a -> now > a.expiryMillis());

         if (buff != null) {
            boolean notifyEnabled = InterFace.getInstance() == null
               || InterFace.getInstance().notifyPlayerBuffs == null
               || InterFace.getInstance().notifyPlayerBuffs.getValue();

            for (class_1657 victim : mc.field_1687.method_18456()) {
               if (!victim.method_5805()) {
                  continue;
               }

               double dx = x - victim.method_23317();
               double dy = y - (victim.method_23318() + 1.0);
               double dz = z - victim.method_23321();
               if (dx * dx + dy * dy + dz * dz <= SPLASH_RADIUS_SQ) {
                  String victimName = victim.method_5477().getString();
                  if (notifyEnabled) {
                     ATTRIBUTIONS.put(victimName, new PotionTracker.Attribution(buffId, label, throwerName, now + ATTRIBUTION_TTL_MILLIS, true));
                     CustomBuffs.broadcastBuffUsage(victim, buff, throwerName, true);
                  } else {
                     ATTRIBUTIONS.put(victimName, new PotionTracker.Attribution(buffId, label, throwerName, now + ATTRIBUTION_TTL_MILLIS, false));
                  }
               }
            }
         }
      } catch (Throwable var15) {
      }
   }

   public static PotionTracker.Attribution findAttribution(String playerName, String buffId) {
      if (playerName == null) {
         return null;
      } else {
         PotionTracker.Attribution attr = ATTRIBUTIONS.get(playerName);
         if (attr == null) {
            return null;
         } else if (System.currentTimeMillis() > attr.expiryMillis()) {
            ATTRIBUTIONS.remove(playerName);
            return null;
         } else {
            return buffId != null && buffId.equals(attr.buffId()) ? attr : null;
         }
      }
   }

   public static PotionTracker.Impact findRecentImpact(class_1297 player, String buffId) {
      if (player == null) {
         return null;
      } else {
         long now = System.currentTimeMillis();
         double px = player.method_23317();
         double py = player.method_23318() + 1.0;
         double pz = player.method_23321();
         PotionTracker.Impact bestAny = null;
         double bestAnyDist = Double.MAX_VALUE;
         PotionTracker.Impact bestBuff = null;
         double bestBuffDist = Double.MAX_VALUE;

         for (PotionTracker.Impact impact : IMPACTS) {
            if (now - impact.timeMillis() <= MAX_AGE_MILLIS) {
               double dx = impact.x() - px;
               double dy = impact.y() - py;
               double dz = impact.z() - pz;
               double distSq = dx * dx + dy * dy + dz * dz;
               if (distSq <= SPLASH_RADIUS_SQ) {
                  if (buffId != null && buffId.equals(impact.buffId())) {
                     if (distSq < bestBuffDist) {
                        bestBuffDist = distSq;
                        bestBuff = impact;
                     }
                  } else if (distSq < bestAnyDist) {
                     bestAnyDist = distSq;
                     bestAny = impact;
                  }
               }
            }
         }

         return bestBuff != null ? bestBuff : bestAny;
      }
   }

   public static void clear() {
      IMPACTS.clear();
      ATTRIBUTIONS.clear();
   }

   private static String cleanStackName(class_1799 stack) {
      if (stack == null || stack.method_7960()) {
         return "";
      } else {
         String name = stack.method_7964().getString();
         if (name == null) {
            return "";
         } else {
            String clean = name.replaceAll("§.", "").trim();
            return clean.isEmpty() ? "" : clean;
         }
      }
   }
}
