package ru.mentions.utils.render;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10042;

@Environment(EnvType.CLIENT)
public final class HitColorFades {
   private static final Map<class_10042, Float> FADES = Collections.synchronizedMap(new WeakHashMap<>());

   private HitColorFades() {
   }

   public static void put(class_10042 state, float fade) {
      FADES.put(state, fade);
   }

   public static void remove(class_10042 state) {
      FADES.remove(state);
   }

   public static Float get(class_10042 state) {
      return FADES.get(state);
   }

   public static float fadeForState(Object state) {
      if (!(state instanceof class_10042 s)) {
         return 0.0F;
      }
      Float fade = FADES.get(s);
      return fade == null ? 0.0F : fade;
   }
}
