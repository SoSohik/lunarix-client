package ru.mentions.module.impl.display.interfaceimpl;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1792;
import net.minecraft.class_1796;
import net.minecraft.class_1799;
import net.minecraft.class_2960;
import net.minecraft.class_408;
import net.minecraft.class_7923;
import ru.mentions.manager.event_impl.EventDisplay;
import ru.mentions.module.api.settings.impl.DragSetting;
import ru.mentions.module.impl.display.InterFace;
import ru.mentions.theme.ThemeColor;
import ru.mentions.utils.animation.satoshi.Animation;
import ru.mentions.utils.animation.satoshi.Direction;
import ru.mentions.utils.animation.satoshi.EaseInOutQuad;
import ru.mentions.utils.annotation.IMinecraft;
import ru.mentions.utils.colors.ColorUtil;
import ru.mentions.utils.render.Draw;
import ru.mentions.utils.render.ItemRender;
import ru.mentions.utils.render.RenderUtil;
import ru.mentions.utils.render.font.Font;
import ru.mentions.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class Cooldowns implements IMinecraft {
   private static float S = 1.0F;
   private static float H = 16.0F * S;
   private static float MIN_W = 58.0F * S;
   private static float RADIUS = 7.0F * S;
   private static float TITLE_TEXT = 7.0F * S;
   private static float TITLE_ICON = 5.0F * S;
   private static float ROW_TEXT = 6.5F * S;
   private static float ICON = 8.0F * S;
   private static float ROW_HEIGHT = 14.0F * S;
   private static float ROW_PADDING_X = 5.0F * S;
   private static float ROW_START_Y = 5.0F * S;
   private static float SEP_PADDING_X = 4.0F * S;
   private static float SEP_OFFSET_Y = 3.2F * S;

   private final Animation animation1 = new EaseInOutQuad(300, 1.0);
   private final Animation animation2 = new EaseInOutQuad(300, 1.0);

   private static Field entriesField;
   private static Field tickField;
   private static Field endTickField;

   public void onRender(DragSetting dragSetting, InterFace interFace, EventDisplay eventDisplay) {
      if (mc.field_1724 == null) return;

      S = InterFace.getInstance().sizeHud.getValue();
      H = 16.0F * S;
      MIN_W = 58.0F * S;
      RADIUS = 7.0F * S;
      TITLE_TEXT = 7.0F * S;
      TITLE_ICON = 5.0F * S;
      ROW_TEXT = 6.5F * S;
      ICON = 8.0F * S;
      ROW_HEIGHT = 14.0F * S;
      ROW_PADDING_X = 5.0F * S;
      ROW_START_Y = 5.0F * S;
      SEP_PADDING_X = 4.0F * S;
      SEP_OFFSET_Y = 3.2F * S;

      List<CooldownEntry> entries = collectCooldowns();
      entries.sort(Comparator.comparingInt(e -> e.remainingTicks));

      boolean isEmpty = entries.isEmpty();
      float x = dragSetting.position.x;
      float y = dragSetting.position.y;
      boolean closeCondition = isEmpty && !(mc.field_1755 instanceof class_408);
      this.animation1.setDirection(closeCondition ? Direction.BACKWARDS : Direction.FORWARDS);
      this.animation2.setDirection(mc.field_1755 instanceof class_408 && isEmpty ? Direction.FORWARDS : Direction.BACKWARDS);
      dragSetting.active = !closeCondition;
      float alpha = this.animation1.getOutput();
      if (closeCondition && alpha == 0.0F) {
         return;
      }

      float alpha2 = this.animation2.getOutput();
      Font font = Fonts.sf_regular;
      if (alpha2 > 0.01F) {
         Draw.glow(x, y, MIN_W, H, ColorUtil.replAlpha(ColorUtil.getColor(0), alpha2 * 0.1F), RADIUS, 12.0F, 1.0F);
         RenderUtil.Blur.blur(x, y, MIN_W, H, alpha2, RADIUS, ColorUtil.replAlpha(ColorUtil.background(), alpha2 * InterFace.getInstance().alphaHUD.getValue()));
         Draw.outline(x, y, MIN_W, H, 0.75F, ThemeColor.getOutlineColor(alpha2 * 0.08F), RADIUS);
         Fonts.mentions_2.draw("C", x + 5.0F * S, y + 5.5F * S, TITLE_ICON, ColorUtil.replAlpha(ColorUtil.client(), alpha2));
         font.draw("Кулдауны", x + 12.5F * S, y + 3.4F * S, TITLE_TEXT, ColorUtil.multAlpha(ColorUtil.getColor(240), alpha2));
      }

      if (isEmpty) {
         dragSetting.size.set(MIN_W, H);
         return;
      }

      float h = 4.0F * S + entries.size() * ROW_HEIGHT;
      float w = MIN_W;
      for (CooldownEntry entry : entries) {
         float rowW = ROW_PADDING_X * 2.0F + ICON + 4.0F * S + font.getWidth(entry.name, ROW_TEXT) + 10.0F * S + font.getWidth(entry.timeStr, ROW_TEXT);
         w = Math.max(w, rowW);
      }

      Draw.glow(x, y, w, h - 0.5F, ColorUtil.replAlpha(ColorUtil.getColor(0), alpha * 0.1F), RADIUS, 12.0F, 1.0F);
      RenderUtil.Blur.blur(x, y, w, h, alpha, RADIUS, ColorUtil.replAlpha(ColorUtil.background(), alpha * InterFace.getInstance().alphaHUD.getValue()));
      Draw.outline(x, y, w, h, 0.75F, ThemeColor.getOutlineColor(alpha * 0.08F), RADIUS);

      float offsetY = y + ROW_START_Y;
      boolean firstRow = true;
      for (CooldownEntry entry : entries) {
         int nameColor = ColorUtil.getColor(240, alpha);
         float secs = entry.remainingTicks / 20.0F;
         int timeColor;
         if (secs < 10.0F) {
            timeColor = ColorUtil.getColor(80, 235, 110, alpha); // зелений < 10с
         } else if (secs < 30.0F) {
            timeColor = ColorUtil.getColor(255, 220, 60, alpha); // жовтий < 30с
         } else {
            timeColor = ColorUtil.getColor(200, alpha); // звичайний > 30с
         }

         if (entry.stack != null && !entry.stack.method_7960()) {
            ItemRender.drawItemWithContext(eventDisplay.getDrawContext(), entry.stack, x + ROW_PADDING_X, offsetY - 0.5F, ICON / 16.0F, alpha);
         }
         font.draw(entry.name, x + ROW_PADDING_X + ICON + 4.0F * S, offsetY, ROW_TEXT, nameColor);
         float tw = font.getWidth(entry.timeStr, ROW_TEXT);
         font.draw(entry.timeStr, x + w - ROW_PADDING_X - tw, offsetY, ROW_TEXT, timeColor);

         if (!firstRow) {
            RenderUtil.Render2D.rect(
               x + SEP_PADDING_X, offsetY - SEP_OFFSET_Y, w - SEP_PADDING_X * 2.0F, 0.5F, ColorUtil.getColor(255, 0.05F * alpha), 1.0F
            );
         }
         firstRow = false;
         offsetY += ROW_HEIGHT;
      }

      dragSetting.size.set(w, h);
   }

   private static class_1799 findMatchingStack(class_1796 manager, class_2960 groupId) {
      if (mc.field_1724 != null && mc.field_1724.method_31548() != null) {
         for (int i = 0; i < mc.field_1724.method_31548().method_5439(); i++) {
            class_1799 stack = mc.field_1724.method_31548().method_5438(i);
            if (!stack.method_7960() && groupId.equals(class_7923.field_41178.method_10221(stack.method_7909()))) {
               return stack;
            }
         }
      }
      class_1792 item = class_7923.field_41178.method_63535(groupId);
      return item != null ? new class_1799(item) : class_1799.field_8037;
   }

   private static List<CooldownEntry> collectCooldowns() {
      List<CooldownEntry> list = new ArrayList<>();
      class_1796 manager = mc.field_1724.method_7357();
      if (manager == null) return list;

      Map<String, CooldownEntry> seen = new LinkedHashMap<>();
      try {
         if (entriesField == null) {
            for (Field f : class_1796.class.getDeclaredFields()) {
               f.setAccessible(true);
               if (Map.class.isAssignableFrom(f.getType())) {
                  entriesField = f;
               } else if (f.getType() == int.class) {
                  tickField = f;
               }
            }
         }

         if (entriesField != null && tickField != null) {
            int currentTick = tickField.getInt(manager);
            @SuppressWarnings("unchecked")
            Map<class_2960, Object> map = (Map<class_2960, Object>) entriesField.get(manager);
            if (map != null) {
               for (Map.Entry<class_2960, Object> e : map.entrySet()) {
                  Object entryObj = e.getValue();
                  if (endTickField == null) {
                     Field[] fs = entryObj.getClass().getDeclaredFields();
                     if (fs.length >= 2) {
                        fs[1].setAccessible(true);
                        endTickField = fs[1];
                     }
                  }
                  if (endTickField != null) {
                     int endTick = endTickField.getInt(entryObj);
                     int rem = endTick - currentTick;
                     if (rem > 0) {
                        class_2960 groupId = e.getKey();
                        class_1799 stack = findMatchingStack(manager, groupId);
                        String niceName = !stack.method_7960()
                           ? stack.method_7964().getString()
                           : formatItemName(groupId.method_12832());
                        seen.put(groupId.toString(), new CooldownEntry(stack, niceName, rem, formatTime(rem)));
                     }
                  }
               }
            }
         }
      } catch (Throwable ignored) {
      }

      list.addAll(seen.values());
      return list;
   }

   private static String formatItemName(String idPath) {
      String[] parts = idPath.split("_");
      StringBuilder sb = new StringBuilder();
      for (String p : parts) {
         if (p.isEmpty()) continue;
         if (sb.length() > 0) sb.append(' ');
         sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
      }
      return sb.toString();
   }

   private static String formatTime(int ticks) {
      float secs = ticks / 20.0F;
      if (secs >= 60.0F) {
         int m = (int)(secs / 60.0F);
         int s = (int)(secs % 60.0F);
         return String.format("%d:%02d", m, s);
      }
      return String.format("%.1fs", secs);
   }

   private static final class CooldownEntry {
      final class_1799 stack;
      final String name;
      final int remainingTicks;
      final String timeStr;

      CooldownEntry(class_1799 stack, String name, int remainingTicks, String timeStr) {
         this.stack = stack;
         this.name = name;
         this.remainingTicks = remainingTicks;
         this.timeStr = timeStr;
      }
   }
}
