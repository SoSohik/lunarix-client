package ru.mentions.utils.funtime;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_124;
import net.minecraft.class_2596;
import net.minecraft.class_310;
import net.minecraft.class_7439;
import ru.mentions.manager.event_impl.EventPacket;
import ru.mentions.manager.event_impl.WorldLoadEvent;
import ru.mentions.manager.events.orbit.EventHandler;

@Environment(EnvType.CLIENT)
public final class AutoEventsService {
   public static final AutoEventsService INSTANCE = new AutoEventsService();

   private static final Pattern FT_NEXT = Pattern.compile("до следующего ивента:\\s*(?:(\\d+)\\s*мин)?\\s*(?:(\\d+)\\s*сек)?");
   private static final Pattern FT_TITLE = Pattern.compile("\\|{3}\\s*\\[(.+?)]\\s*\\|{3}");
   private static final Pattern FT_COORDS = Pattern.compile("(?:на\\s+)?координатах\\s*(?:\\[)?(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+)(?:\\])?");
   private static final Pattern TIME_PATTERN = Pattern.compile(
      "(?:до активации|до открытия|до закрытия|до извержения|до аварии|на подходе|до конца|открытие через|закрытие через|начнётся через|начнется через|осталось):?\\s*(?:(\\d+)\\s*ч\\s*)?(?:(\\d+)\\s*мин\\s*)?(?:(\\d+)\\s*сек)?"
   );
   private static final Pattern GENERIC_COORDS = Pattern.compile("(-?\\d{2,5})\\s+(-?\\d{1,3})\\s+(-?\\d{2,5})");

   private static final List<DetectedEvent> EVENTS = new CopyOnWriteArrayList<>();
   private static volatile String lastBroadcastTitle = null;
   private static volatile long lastBroadcastMs = 0L;
   private static volatile String lastStatus = "Авто-пошук активний";

   private AutoEventsService() {
   }

   public static String detectServerName() {
      class_310 mc = class_310.method_1551();
      if (mc != null && mc.method_1562() != null && mc.method_1562().method_45734() != null) {
         String addr = mc.method_1562().method_45734().field_3761;
         if (addr != null) {
            String low = addr.toLowerCase(Locale.ROOT);
            if (low.contains("funtime")) return "FunTime";
            if (low.contains("holyworld")) return "HolyWorld";
            if (low.contains("spookytime")) return "SpookyTime";
            if (low.contains("fillcube")) return "FillCube";
            return addr;
         }
      }
      return "Офлайн / Локальний";
   }

   public static String getLastStatus() {
      return lastStatus;
   }

   public static List<DetectedEvent> getEvents() {
      long now = System.currentTimeMillis();
      EVENTS.removeIf(e -> e.expiresAt > 0L && now > e.expiresAt);
      return new ArrayList<>(EVENTS);
   }

   public static void requestRefresh() {
      class_310 mc = class_310.method_1551();
      if (mc != null && mc.field_1724 != null && mc.field_1724.field_3944 != null) {
         String srv = detectServerName().toLowerCase(Locale.ROOT);
         if (srv.contains("funtime") || srv.contains("holyworld") || srv.contains("spookytime") || srv.contains("fillcube")) {
            mc.field_1724.field_3944.method_45730("event");
            lastStatus = "Запитано /event на " + detectServerName();
         } else {
            lastStatus = "Авто-прослуховування чату на " + detectServerName();
         }
      } else {
         lastStatus = "Увійдіть на сервер";
      }
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      EVENTS.clear();
      lastBroadcastTitle = null;
      lastStatus = "Авто-пошук (" + detectServerName() + ")";
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      class_2596<?> packet = event.getPacket();
      if (!(packet instanceof class_7439 chatPacket)) {
         return;
      }

      String raw = chatPacket.comp_763().getString();
      if (raw == null || raw.isEmpty()) return;
      String clean = class_124.method_539(raw);
      if (clean == null) clean = raw;
      String low = clean.toLowerCase(Locale.ROOT);
      long now = System.currentTimeMillis();

      // 1. FunTime title banner: ||| [Название] |||
      Matcher titleM = FT_TITLE.matcher(clean);
      if (titleM.find()) {
         lastBroadcastTitle = titleM.group(1).trim();
         lastBroadcastMs = now;
         return;
      }

      // 2. Next event timer
      Matcher nextM = FT_NEXT.matcher(low);
      if (nextM.find()) {
         int mins = nextM.group(1) != null ? parseIntSafe(nextM.group(1)) : 0;
         int secs = nextM.group(2) != null ? parseIntSafe(nextM.group(2)) : 0;
         long totalMs = (mins * 60L + secs) * 1000L;
         if (totalMs > 0L) {
            upsertEvent("Наступний івент", detectServerName(), 0, 0, 0, false, now + totalMs, "Очікування");
            lastStatus = "Оновлено з чату (" + detectServerName() + ")";
         }
         return;
      }

      // 3. Coordinates in event messages
      Matcher ftCoords = FT_COORDS.matcher(low);
      Matcher genCoords = GENERIC_COORDS.matcher(clean);
      boolean hasCoords = false;
      int x = 0, y = 0, z = 0;
      if (ftCoords.find()) {
         hasCoords = true;
         x = parseIntSafe(ftCoords.group(1));
         y = parseIntSafe(ftCoords.group(2));
         z = parseIntSafe(ftCoords.group(3));
      } else if (isEventMessage(low) && genCoords.find()) {
         hasCoords = true;
         x = parseIntSafe(genCoords.group(1));
         y = parseIntSafe(genCoords.group(2));
         z = parseIntSafe(genCoords.group(3));
      }

      if (hasCoords || isEventMessage(low)) {
         String name = (lastBroadcastTitle != null && now - lastBroadcastMs < 5000L)
            ? lastBroadcastTitle
            : extractEventName(clean, low);
         long durMs = 600000L;
         Matcher tm = TIME_PATTERN.matcher(low);
         if (tm.find()) {
            int h = tm.group(1) != null ? parseIntSafe(tm.group(1)) : 0;
            int m = tm.group(2) != null ? parseIntSafe(tm.group(2)) : 0;
            int s = tm.group(3) != null ? parseIntSafe(tm.group(3)) : 0;
            long parsed = (h * 3600L + m * 60L + s) * 1000L;
            if (parsed > 0L) durMs = parsed;
         }
         if (hasCoords) {
            upsertEvent(name, detectServerName(), x, y, z, true, now + durMs, "Активний");
            lastStatus = "Знайдено івент: " + name;
         }
      }
   }

   private static boolean isEventMessage(String low) {
      return low.contains("ивент") || low.contains("івент")
         || low.contains("маяк") || low.contains("сундук")
         || low.contains("метеорит") || low.contains("вулкан")
         || low.contains("алтарь") || low.contains("аирдроп")
         || low.contains("груз") || low.contains("корабль")
         || low.contains("▶");
   }

   private static String extractEventName(String clean, String low) {
      if (low.contains("маяк убийца")) return "Маяк убийца";
      if (low.contains("загадочный маяк")) return "Загадочный маяк";
      if (low.contains("мистический сундук")) return "Мистический сундук";
      if (low.contains("метеорит")) return "Метеоритний дощ";
      if (low.contains("вулкан")) return "Вулкан";
      if (low.contains("алтарь")) return "Алтарь";
      if (low.contains("аирдроп")) return "Аирдроп";
      if (low.contains("груз")) return "Цінний вантаж";
      if (low.contains("корабль")) return "Таємничий корабель";
      return "Івент";
   }

   private static void upsertEvent(String name, String server, int x, int y, int z, boolean hasCoords, long expiresAt, String status) {
      EVENTS.removeIf(e -> e.name.equalsIgnoreCase(name));
      EVENTS.add(0, new DetectedEvent(name, server, x, y, z, hasCoords, expiresAt, status));
   }

   private static int parseIntSafe(String s) {
      try {
         return Integer.parseInt(s.trim());
      } catch (NumberFormatException e) {
         return 0;
      }
   }

   public static final class DetectedEvent {
      public final String name;
      public final String server;
      public final int x, y, z;
      public final boolean hasCoords;
      public final long expiresAt;
      public final String status;

      public DetectedEvent(String name, String server, int x, int y, int z, boolean hasCoords, long expiresAt, String status) {
         this.name = name;
         this.server = server;
         this.x = x;
         this.y = y;
         this.z = z;
         this.hasCoords = hasCoords;
         this.expiresAt = expiresAt;
         this.status = status;
      }

      public String remainingText() {
         long rem = Math.max(0L, (this.expiresAt - System.currentTimeMillis()) / 1000L);
         long m = rem / 60L;
         long s = rem % 60L;
         return String.format("%d:%02d", m, s);
      }
   }
}
