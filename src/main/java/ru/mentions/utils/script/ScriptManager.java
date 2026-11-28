package ru.mentions.utils.script;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.Client;
import ru.mentions.manager.event_impl.EventTick;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.utils.math.ChatUtils;

@Environment(EnvType.CLIENT)
public final class ScriptManager {
   public static final ScriptManager INSTANCE = new ScriptManager();
   private static final Gson GSON = new Gson();
   private final Map<String, ScriptRuntime.ScriptInstance> running = new LinkedHashMap<>();
   private final Set<String> enabledNames = new LinkedHashSet<>();
   private Path dir;
   private boolean initialized;

   private ScriptManager() {
   }

   public void init() {
      if (this.initialized) {
         return;
      }

      this.initialized = true;
      try {
         Path configDir = Client.get().configManager().getConfigDir();
         this.dir = configDir.getParent() == null ? configDir.resolve("scripts") : configDir.getParent().resolve("scripts");
         Files.createDirectories(this.dir);
         this.loadState();
      } catch (Throwable t) {
         this.dir = Path.of("scripts");
      }

      Client.eventHandler().subscribe(this);
   }

   @EventHandler
   public void onTick(EventTick e) {
      this.tick();
   }

   public Path dir() {
      return this.dir;
   }

   public List<String> listScripts() {
      List<String> names = new ArrayList<>();
      if (this.dir == null) {
         return names;
      }

      try (DirectoryStream<Path> stream = Files.newDirectoryStream(this.dir, "*.js")) {
         for (Path path : stream) {
            String fileName = path.getFileName().toString();
            names.add(fileName.substring(0, fileName.length() - 3));
         }
      } catch (IOException ignored) {
      }

      names.sort(String.CASE_INSENSITIVE_ORDER);
      return names;
   }

   public String readScript(String name) {
      try {
         return Files.readString(this.fileFor(name), StandardCharsets.UTF_8);
      } catch (IOException e) {
         return "";
      }
   }

   public boolean writeScript(String name, String content) {
      try {
         Files.createDirectories(this.dir);
         Files.writeString(this.fileFor(name), content, StandardCharsets.UTF_8);
         return true;
      } catch (IOException e) {
         ChatUtils.addChatMessage("§c[Script] Не вдалося зберегти: " + e.getMessage());
         return false;
      }
   }

   public boolean deleteScript(String name) {
      try {
         Files.deleteIfExists(this.fileFor(name));
         return true;
      } catch (IOException e) {
         return false;
      }
   }

   public boolean isRunning(String name) {
      return this.running.containsKey(name);
   }

   public boolean isEnabled(String name) {
      return this.enabledNames.contains(name);
   }

   public void enable(String name) {
      if (this.isRunning(name)) {
         return;
      }

      if (!ScriptRuntime.engineAvailable()) {
         ChatUtils.addChatMessage("§c[Script] JS-рушій недоступний у цій збірці.");
         return;
      }

      String code = this.readScript(name);
      if (code.trim().isEmpty()) {
         ChatUtils.addChatMessage("§c[Script §f" + name + "§c] Файл порожній.");
         return;
      }

      String error = ScriptRuntime.validate(code);
      if (error != null) {
         ChatUtils.addChatMessage("§c[Script §f" + name + "§c] Помилка: " + error);
         return;
      }

      try {
         ScriptRuntime.ScriptInstance instance = ScriptRuntime.create(name, code);
         instance.enable();
         this.running.put(name, instance);
         this.enabledNames.add(name);
         this.persistState();
         ChatUtils.addChatMessage("§a[Script §f" + name + "§a] Увімкнено");
      } catch (Throwable t) {
         String msg = t.getMessage();
         ChatUtils.addChatMessage("§c[Script §f" + name + "§c] " + (msg == null ? t : msg));
      }
   }

   public void disable(String name) {
      ScriptRuntime.ScriptInstance instance = this.running.remove(name);
      if (instance != null) {
         instance.disable();
      }

      this.enabledNames.remove(name);
      this.persistState();
   }

   public void toggle(String name) {
      if (this.isRunning(name)) {
         this.disable(name);
      } else {
         this.enable(name);
      }
   }

   public void stopAll() {
      for (ScriptRuntime.ScriptInstance instance : new ArrayList<>(this.running.values())) {
         instance.disable();
      }

      this.running.clear();
      this.enabledNames.clear();
   }

   public void reload(String name) {
      boolean shouldRun = this.isRunning(name) || this.enabledNames.contains(name);
      ScriptRuntime.ScriptInstance instance = this.running.remove(name);
      if (instance != null) {
         instance.disable();
      }

      this.enabledNames.remove(name);
      if (shouldRun) {
         this.enable(name);
      } else {
         this.persistState();
      }
   }

   private void tick() {
      if (this.running.isEmpty()) {
         return;
      }

      for (ScriptRuntime.ScriptInstance instance : new ArrayList<>(this.running.values())) {
         try {
            instance.tick();
         } catch (Throwable t) {
            String msg = t.getMessage();
            ChatUtils.addChatMessage("§c[Script §f" + instance.name() + "§c] Помилка в onTick: " + (msg == null ? t : msg));
            this.disable(instance.name());
         }
      }
   }

   private Path fileFor(String name) {
      String safe = name.replaceAll("[^\\w\\-\\.]", "_");
      if (!safe.toLowerCase().endsWith(".js")) {
         safe = safe + ".js";
      }

      return this.dir.resolve(safe);
   }

   private void loadState() {
      Path state = this.dir.resolve(".state.json");
      if (!Files.exists(state)) {
         return;
      }

      try {
         String json = Files.readString(state, StandardCharsets.UTF_8);
         List<String> names = GSON.fromJson(json, new TypeToken<List<String>>() {}.getType());
         if (names != null) {
            this.enabledNames.addAll(names);
            for (String name : new TreeSet<>(this.enabledNames)) {
               this.enable(name);
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private void persistState() {
      if (this.dir == null) {
         return;
      }

      try {
         Files.writeString(this.dir.resolve(".state.json"), GSON.toJson(new ArrayList<>(this.enabledNames)), StandardCharsets.UTF_8);
      } catch (IOException ignored) {
      }
   }
}
