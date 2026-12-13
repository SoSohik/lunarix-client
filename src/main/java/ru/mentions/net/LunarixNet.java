package ru.mentions.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_11890;
import net.minecraft.class_1657;
import net.minecraft.class_310;
import ru.mentions.cosmetics.CosmeticEntry;
import ru.mentions.cosmetics.CosmeticType;
import ru.mentions.cosmetics.CosmeticsManager;
import ru.mentions.module.impl.render.Globals;
import ru.mentions.utils.emote.EmoteLibrary;
import ru.mentions.utils.emote.EmoteMetadata;
import ru.mentions.utils.emote.EmotePlayback;
import ru.mentions.utils.math.ServerUtil;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

@Environment(EnvType.CLIENT)
public final class LunarixNet {
   public static final String SIGNATURE = "\u200b\u200c\u200d";
   public static final char DATA_MARKER = '\uFEFF';

   private static final String SUPABASE_URL = "https://bgbglvqfrfswopxukdga.supabase.co";
   private static final String SUPABASE_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImJnYmdsdnFmcmZzd29weHVrZGdhIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTQ2MDEzNjQsImV4cCI6MjExMDE3NzM2NH0.rbIiDPtOzyYtt8ytX2BGJJOX8-Ds1Yy-tEMTvF9SsEk";

   // Mapping player username (lowercase) to cosmetic map (type -> entry)
   private static final Map<String, Map<CosmeticType, CosmeticEntry>> playerCosmetics = new ConcurrentHashMap<>();

   private static final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "LunarixNet-Worker");
      t.setDaemon(true);
      return t;
   });

   private static ScheduledFuture<?> presenceTask = null;
   private static ScheduledFuture<?> pollTask = null;

   private LunarixNet() {
   }

   public static void onConnect() {
      playerCosmetics.clear();

      // Broadcast immediately, then periodically
      if (presenceTask != null) presenceTask.cancel(false);
      presenceTask = scheduler.scheduleAtFixedRate(LunarixNet::sendPresenceHeartbeat, 1, 15, TimeUnit.SECONDS);

      // Periodically poll presence from Supabase (fills Globals & cosmetics from players in other servers or outside chat)
      if (pollTask != null) pollTask.cancel(false);
      pollTask = scheduler.scheduleAtFixedRate(LunarixNet::pollSupabasePresence, 2, 20, TimeUnit.SECONDS);
   }

   public static void onDisconnect() {
      playerCosmetics.clear();

      if (presenceTask != null) {
         presenceTask.cancel(false);
         presenceTask = null;
      }
      if (pollTask != null) {
         pollTask.cancel(false);
         pollTask = null;
      }

      // Mark offline on Supabase
      scheduler.submit(() -> updateSupabasePresence("offline", "Офлайн", ""));
   }

   public static String getMyUsername() {
      class_310 client = class_310.method_1551();
      if (client != null && client.field_1724 != null) {
         return client.field_1724.method_5477().getString();
      }
      String sysUser = System.getProperty("lunarix.username");
      return sysUser != null && !sysUser.isBlank() ? sysUser.trim() : "Player";
   }

   public static void sendPresenceHeartbeat() {
      try {
         class_310 client = class_310.method_1551();
         if (client == null || client.field_1724 == null) return;

         String username = getMyUsername();
         String srv = ServerUtil.server != null ? ServerUtil.server : "";

         // 1. Send via Supabase
         updateSupabasePresence("in_game", "У грі (Lunarix Client)", srv);

         // 2. Broadcast via Chat P2P (if in multiplayer server)
         if (client.method_1562() != null && client.method_1542()) {
            sendChatPresence(username);
         }
      } catch (Throwable ignored) {}
   }

   private static void sendChatPresence(String username) {
      try {
         class_310 client = class_310.method_1551();
         if (client == null || client.field_1724 == null) return;

         CosmeticsManager mgr = CosmeticsManager.get();
         mgr.load();

         JsonObject cMap = new JsonObject();
         for (CosmeticType type : CosmeticType.values()) {
            CosmeticEntry worn = mgr.worn(type);
            if (worn != null) {
               cMap.addProperty(type.name(), worn.index);
            }
         }

         JsonObject root = new JsonObject();
         root.addProperty("t", "p");
         root.addProperty("u", username);
         root.add("c", cMap);

         String payload = SIGNATURE + DATA_MARKER + root.toString();
         sendClientChatPayload(payload);
      } catch (Throwable ignored) {}
   }

   // Відправка чат-пакета строго на клієнтському потоці —
   // network handler не розрахований на виклики з інших потоків
   private static void sendClientChatPayload(String payload) {
      try {
         class_310 client = class_310.method_1551();
         if (client == null) return;
         client.execute(() -> {
            try {
               if (payload.length() <= 256 && client.field_1724 != null && client.field_1724.field_3944 != null) {
                  client.field_1724.field_3944.method_45729(payload);
               }
            } catch (Throwable ignored) {}
         });
      } catch (Throwable ignored) {}
   }

   public static void broadcastEmotion(String emotionId) {
      scheduler.submit(() -> {
         try {
            JsonObject root = new JsonObject();
            root.addProperty("t", "e");
            root.addProperty("u", getMyUsername());
            root.addProperty("id", emotionId);

            String payload = SIGNATURE + DATA_MARKER + root.toString();
            sendClientChatPayload(payload);
         } catch (Throwable ignored) {}
      });
   }

   public static boolean handleIncomingChatMessage(String rawMsg) {
      if (rawMsg == null) return false;

      int sigIdx = rawMsg.indexOf(SIGNATURE);
      if (sigIdx < 0) {
         return false;
      }

      int markerIdx = rawMsg.indexOf(DATA_MARKER, sigIdx);
      if (markerIdx < 0) {
         return false;
      }

      String jsonText = rawMsg.substring(markerIdx + 1).trim();
      if (jsonText.isEmpty()) return true;

      try {
         JsonObject json = JsonParser.parseString(jsonText).getAsJsonObject();
         String type = json.has("t") ? json.get("t").getAsString() : "";
         String sender = json.has("u") ? json.get("u").getAsString() : "";

         if (sender.isEmpty()) return true;

         // Register in Globals as active Lunarix user
         Globals.addSoftUser(sender);

         if ("p".equals(type) && json.has("c")) {
            JsonObject cosmetics = json.getAsJsonObject("c");
            applyCosmeticsMap(sender, cosmetics);
         } else if ("e".equals(type) && json.has("id")) {
            String emoteId = json.get("id").getAsString();
            playRemotePlayerEmote(sender, emoteId);
         }
      } catch (Throwable ignored) {}

      // Return true to cancel rendering this packet to chat window
      return true;
   }

   private static void applyCosmeticsMap(String username, JsonObject cosmetics) {
      CosmeticsManager mgr = CosmeticsManager.get();
      mgr.load();

      Map<CosmeticType, CosmeticEntry> worn = new EnumMap<>(CosmeticType.class);
      for (CosmeticType type : CosmeticType.values()) {
         if (cosmetics.has(type.name())) {
            int index = cosmetics.get(type.name()).getAsInt();
            for (CosmeticEntry e : mgr.entries()) {
               if (e.index == index) {
                  worn.put(type, e);
                  break;
               }
            }
         }
      }

      playerCosmetics.put(username.toLowerCase(Locale.ROOT), worn);
   }

   private static void playRemotePlayerEmote(String username, String emoteId) {
      playRemotePlayerEmote(username, emoteId, 24);
   }

   // Якщо гравець ще не підвантажився у світ — повторюємо до ~6 секунд,
   // інакше емоція губилась мовчки
   private static void playRemotePlayerEmote(String username, String emoteId, int attemptsLeft) {
      class_310 client = class_310.method_1551();
      if (client == null || client.field_1687 == null) return;

      client.execute(() -> {
         try {
            class_1657 targetPlayer = null;
            for (class_1657 p : client.field_1687.method_18456()) {
               if (p.method_5477().getString().equalsIgnoreCase(username)) {
                  targetPlayer = p;
                  break;
               }
            }

            if (targetPlayer instanceof class_11890 animPlayer) {
               EmotePlayback.playFor(animPlayer, emoteId);
            } else if (attemptsLeft > 0 && client.field_1687 != null) {
               scheduler.schedule(() -> playRemotePlayerEmote(username, emoteId, attemptsLeft - 1), 250, TimeUnit.MILLISECONDS);
            }
         } catch (Throwable ignored) {}
      });
   }

   public static CosmeticEntry getPlayerCosmetic(String playerName, CosmeticType type) {
      if (playerName == null) return null;
      Map<CosmeticType, CosmeticEntry> map = playerCosmetics.get(playerName.toLowerCase(Locale.ROOT));
      return map != null ? map.get(type) : null;
   }

   /** Per-player lookup done once per frame by the renderer instead of one lowercase+hash per cosmetic type. */
   public static Map<CosmeticType, CosmeticEntry> getPlayerCosmetics(String playerName) {
      return playerName == null ? null : playerCosmetics.get(playerName.toLowerCase(Locale.ROOT));
   }

   public static boolean hasPlayerCosmetics(String playerName) {
      if (playerName == null) return false;
      return playerCosmetics.containsKey(playerName.toLowerCase(Locale.ROOT));
   }

   // ══════════════════════════════════════════════════════════════════════════
   //  Supabase REST Sync
   // ══════════════════════════════════════════════════════════════════════════

   private static void updateSupabasePresence(String status, String activity, String server) {
      String cleanU = getMyUsername();
      if (cleanU.isEmpty()) return;

      try {
         CosmeticsManager mgr = CosmeticsManager.get();
         mgr.load();
         JsonObject cosJson = new JsonObject();
         for (CosmeticType type : CosmeticType.values()) {
            CosmeticEntry w = mgr.worn(type);
            if (w != null) cosJson.addProperty(type.name(), w.index);
         }

         JsonObject content = new JsonObject();
         content.addProperty("status", status);
         content.addProperty("activity", activity);
         content.addProperty("server", server);
         content.addProperty("last_seen", System.currentTimeMillis() / 1000L);
         content.add("cosmetics", cosJson);

         JsonObject payload = new JsonObject();
         payload.addProperty("id", "STATUS_" + cleanU.toUpperCase(Locale.ROOT));
         payload.addProperty("name", "player_status");
         payload.addProperty("author", cleanU);
         payload.addProperty("description", status);
         payload.add("content", content);
         payload.addProperty("downloads", 0);

         byte[] body = payload.toString().getBytes(StandardCharsets.UTF_8);

         URL url = URI.create(SUPABASE_URL + "/rest/v1/cloud_configs").toURL();
         HttpURLConnection conn = (HttpURLConnection) url.openConnection();
         conn.setRequestMethod("POST");
         conn.setConnectTimeout(6000);
         conn.setReadTimeout(6000);
         conn.setDoOutput(true);
         conn.setRequestProperty("apikey", SUPABASE_KEY);
         conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_KEY);
         conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
         conn.setRequestProperty("Prefer", "resolution=merge-duplicates");

         try (OutputStream os = conn.getOutputStream()) {
            os.write(body);
         }
         conn.getResponseCode();
      } catch (Throwable ignored) {}
   }

   /** Saves the worn cosmetics to this player's own cloud_configs row (COSMETICS_<NICK>), shared with the site and launcher. */
   public static void pushLoadout() {
      scheduler.submit(() -> {
         try {
            String name = getMyUsername();
            if (!name.matches("[A-Za-z0-9_]{2,32}") || "Player".equals(name)) return;

            CosmeticsManager mgr = CosmeticsManager.get();
            JsonObject content = new JsonObject();
            for (CosmeticType type : CosmeticType.values()) {
               CosmeticEntry w = mgr.worn(type);
               if (w != null) content.addProperty(type.name(), w.index);
            }
            content.addProperty("updated_at", System.currentTimeMillis() / 1000L);

            JsonObject payload = new JsonObject();
            payload.addProperty("id", "COSMETICS_" + name.toUpperCase(Locale.ROOT));
            payload.addProperty("name", "cosmetic_loadout");
            payload.addProperty("author", name);
            payload.addProperty("description", "cosmetic_loadout");
            payload.add("content", content);
            payload.addProperty("downloads", 0);

            byte[] body = payload.toString().getBytes(StandardCharsets.UTF_8);
            URL url = URI.create(SUPABASE_URL + "/rest/v1/cloud_configs").toURL();
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setDoOutput(true);
            conn.setRequestProperty("apikey", SUPABASE_KEY);
            conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_KEY);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Prefer", "resolution=merge-duplicates");
            try (OutputStream os = conn.getOutputStream()) {
               os.write(body);
            }
            conn.getResponseCode();
         } catch (Throwable ignored) {}
      });
   }

   private static void pollSupabasePresence() {
      try {
         URL url = URI.create(SUPABASE_URL + "/rest/v1/cloud_configs?name=eq.player_status&select=*").toURL();
         HttpURLConnection conn = (HttpURLConnection) url.openConnection();
         conn.setRequestMethod("GET");
         conn.setConnectTimeout(6000);
         conn.setReadTimeout(6000);
         conn.setRequestProperty("apikey", SUPABASE_KEY);
         conn.setRequestProperty("Authorization", "Bearer " + SUPABASE_KEY);

         if (conn.getResponseCode() == 200) {
            try (InputStream in = conn.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
               StringBuilder sb = new StringBuilder();
               String line;
               while ((line = reader.readLine()) != null) sb.append(line);

               JsonElement el = JsonParser.parseString(sb.toString());
               if (el.isJsonArray()) {
                  JsonArray arr = el.getAsJsonArray();
                  long now = System.currentTimeMillis() / 1000L;
                  for (JsonElement item : arr) {
                     if (!item.isJsonObject()) continue;
                     JsonObject obj = item.getAsJsonObject();
                     String author = obj.has("author") ? obj.get("author").getAsString() : "";
                     if (author.isEmpty()) continue;

                     JsonObject content = obj.has("content") && obj.get("content").isJsonObject()
                        ? obj.getAsJsonObject("content") : null;
                     if (content == null) continue;

                     long lastSeen = content.has("last_seen") ? content.get("last_seen").getAsLong() : 0L;
                     String stat = content.has("status") ? content.get("status").getAsString() : "offline";

                     boolean isOnline = (now - lastSeen < 130) && !"offline".equalsIgnoreCase(stat);
                     if (isOnline) {
                        Globals.addSoftUser(author);
                        if (content.has("cosmetics") && content.get("cosmetics").isJsonObject()) {
                           applyCosmeticsMap(author, content.getAsJsonObject("cosmetics"));
                        }
                     }
                  }
               }
            }
         }
      } catch (Throwable ignored) {}
   }
}
