package ru.mentions.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_3675;
import net.minecraft.class_3675.class_306;
import net.minecraft.class_3675.class_307;
import ru.mentions.Client;
import ru.mentions.manager.event_impl.EventKey;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class MacroManager implements IMinecraft {
   private static final Path DEFAULT_FILE = Path.of("C:/lunarix/client1_21_11/macros.json");

   private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
   private final List<Macro> macros = new ArrayList<>();
   private Path file;
   private boolean initialized;

   public synchronized void init() {
      this.init(DEFAULT_FILE);
   }

   public synchronized void init(Path filePath) {
      if (this.initialized) {
         return;
      }
      this.file = filePath;
      this.load();
      Client.eventHandler().subscribe(this);
      this.initialized = true;
   }

   public synchronized List<Macro> getMacros() {
      return List.copyOf(this.macros);
   }

   public synchronized void addMacro(String name, int keyCode, String text) {
      if (name == null || text == null) {
         return;
      }
      String trimmed = name.trim();
      if (trimmed.isEmpty() || text.isBlank()) {
         return;
      }
      this.macros.removeIf(macro -> macro.name().equalsIgnoreCase(trimmed));
      this.macros.add(new Macro(trimmed, keyCode, text));
      this.save();
   }

   public synchronized boolean removeMacro(String name) {
      if (name == null) {
         return false;
      }
      String trimmed = name.trim();
      boolean removed = this.macros.removeIf(macro -> macro.name().equalsIgnoreCase(trimmed));
      if (removed) {
         this.save();
      }
      return removed;
   }

   public synchronized void clear() {
      if (!this.macros.isEmpty()) {
         this.macros.clear();
         this.save();
      }
   }

   @EventHandler
   public void onKey(EventKey event) {
      if (mc.field_1724 == null || mc.field_1755 != null) {
         return;
      }
      int key = event.getKey();
      if (key <= 0) {
         return;
      }

      List<Macro> snapshot;
      synchronized (this) {
         snapshot = List.copyOf(this.macros);
      }

      for (Macro macro : snapshot) {
         if (macro.keyCode() == key) {
            this.executeMacro(macro);
         }
      }
   }

   private void executeMacro(Macro macro) {
      String text = macro.text();
      if (text == null || text.isBlank() || mc.field_1724 == null) {
         return;
      }

      if (Client.get().commandManager() != null && text.charAt(0) == Client.get().commandManager().getPrefix()) {
         Client.get().commandManager().handleMessage(text);
      } else if (mc.field_1724.field_3944 != null) {
         if (text.startsWith("/")) {
            mc.field_1724.field_3944.method_45730(text.substring(1));
         } else {
            mc.field_1724.field_3944.method_45729(text);
         }
      }
   }

   private void load() {
      if (this.file == null || !Files.isRegularFile(this.file)) {
         return;
      }
      try {
         JsonObject root = JsonParser.parseString(Files.readString(this.file)).getAsJsonObject();
         JsonElement element = root.get("macros");
         if (element == null || !element.isJsonArray()) {
            return;
         }
         this.macros.clear();
         for (JsonElement item : element.getAsJsonArray()) {
            if (!item.isJsonObject()) {
               continue;
            }
            JsonObject obj = item.getAsJsonObject();
            if (obj.has("name") && obj.has("key") && obj.has("cmd")) {
               try {
                  this.macros.add(new Macro(
                     obj.get("name").getAsString(),
                     obj.get("key").getAsInt(),
                     obj.get("cmd").getAsString()
                  ));
               } catch (Exception ignored) {
               }
            }
         }
      } catch (Exception ignored) {
      }
   }

   private void save() {
      if (this.file == null) {
         return;
      }
      try {
         Path parent = this.file.getParent();
         if (parent != null) {
            Files.createDirectories(parent);
         }
         JsonArray array = new JsonArray();
         for (Macro macro : this.macros) {
            JsonObject obj = new JsonObject();
            obj.addProperty("name", macro.name());
            obj.addProperty("key", macro.keyCode());
            obj.addProperty("cmd", macro.text());
            array.add(obj);
         }
         JsonObject root = new JsonObject();
         root.add("macros", array);
         Files.writeString(this.file, this.gson.toJson(root));
      } catch (Exception ignored) {
      }
   }

   public static int parseKey(String name) {
      if (name == null || name.isBlank()) {
         return -1;
      }
      String normalized = name.trim().toLowerCase(Locale.ROOT);
      if (normalized.equals("none") || normalized.equals("reset") || normalized.equals("-")) {
         return -1;
      }
      try {
         class_306 key = class_3675.method_15981("key.keyboard." + normalized);
         return key.method_1444();
      } catch (Exception ignored) {
         return -1;
      }
   }

   public static String keyName(int code) {
      if (code <= 0) {
         return "NONE";
      }
      try {
         return class_307.field_1668.method_1447(code).method_27445().getString().toUpperCase(Locale.ROOT);
      } catch (Exception ignored) {
         return "KEY_" + code;
      }
   }

   public record Macro(String name, int keyCode, String text) {
   }
}
