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
   private final Map<String, List<ScriptSetting>> scriptSettings = new LinkedHashMap<>();
   private final Map<String, String> lastErrors = new LinkedHashMap<>();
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
         this.loadSettings();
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
         this.lastErrors.put(name, "JS engine unavailable");
         return;
      }

      String code = this.readScript(name);
      if (code.trim().isEmpty()) {
         ChatUtils.addChatMessage("§c[Script §f" + name + "§c] Файл порожній.");
         this.lastErrors.put(name, "Empty file");
         return;
      }

      String error = ScriptRuntime.validate(code);
      if (error != null) {
         ChatUtils.addChatMessage("§c[Script §f" + name + "§c] Помилка: " + error);
         this.lastErrors.put(name, error);
         return;
      }

      try {
         ScriptRuntime.ScriptInstance instance = ScriptRuntime.create(name, code);
         instance.enable();
         this.running.put(name, instance);
         this.enabledNames.add(name);
         this.lastErrors.remove(name);
         this.persistState();
         this.persistSettings();
         ChatUtils.addChatMessage("§a[Script §f" + name + "§a] Увімкнено");
      } catch (Throwable t) {
         String msg = t.getMessage();
         ChatUtils.addChatMessage("§c[Script §f" + name + "§c] " + (msg == null ? t : msg));
         this.lastErrors.put(name, msg == null ? String.valueOf(t) : msg);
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
            this.lastErrors.put(instance.name(), "onTick: " + (msg == null ? String.valueOf(t) : msg));
            this.disable(instance.name());
         }
      }
   }

   public String getLastError(String name) {
      return this.lastErrors.get(name);
   }

   public void setLastError(String name, String error) {
      if (error == null || error.isBlank()) {
         this.lastErrors.remove(name);
      } else {
         this.lastErrors.put(name, error);
      }
   }

   public List<ScriptSetting> getScriptSettings(String name) {
      return this.scriptSettings.computeIfAbsent(name, k -> new ArrayList<>());
   }

   public List<ScriptSetting> getScriptSettingsSnapshot(String name) {
      List<ScriptSetting> list = this.scriptSettings.get(name);
      return list == null ? List.of() : List.copyOf(list);
   }

   public ScriptSetting findScriptSetting(String script, String settingName) {
      for (ScriptSetting s : this.getScriptSettings(script)) {
         if (s.name.equalsIgnoreCase(settingName)) {
            return s;
         }
      }

      return null;
   }

   public void registerSetting(String script, ScriptSetting setting) {
      if (script == null || setting == null || setting.name == null || setting.name.isBlank()) {
         return;
      }

      List<ScriptSetting> list = this.getScriptSettings(script);
      for (ScriptSetting existing : list) {
         if (existing.name.equalsIgnoreCase(setting.name)) {
            if (!existing.type.equals(setting.type)) {
               existing.type = setting.type;
            }

            if (existing.isSlider() && setting.isSlider()) {
               existing.min = setting.min;
               existing.max = setting.max;
            }

            if (existing.isMode() && !setting.options.isEmpty()) {
               existing.options.clear();
               existing.options.addAll(setting.options);
            }

            return;
         }
      }

      setting.name = setting.name.trim();
      list.add(setting);
      this.persistSettings();
   }

   public Object getSettingValue(String script, String settingName) {
      ScriptSetting s = this.findScriptSetting(script, settingName);
      return s == null ? null : s.jsValue();
   }

   public boolean setScriptSetting(String script, String settingName, Object value) {
      ScriptSetting s = this.findScriptSetting(script, settingName);
      if (s == null) {
         return false;
      }

      s.setValue(value);
      this.persistSettings();
      return true;
   }

   public boolean renameScript(String oldName, String newName) {
      String safe = newName.replaceAll("[^\\w\\-\\.]", "_");
      if (safe.toLowerCase().endsWith(".js")) {
         safe = safe.substring(0, safe.length() - 3);
      }

      if (safe.isBlank() || safe.equalsIgnoreCase(oldName) || this.listScripts().contains(safe)) {
         return false;
      }

      boolean wasRunning = this.isRunning(oldName);
      if (wasRunning) {
         this.disable(oldName);
      }

      String code = this.readScript(oldName);
      this.deleteScript(oldName);
      this.writeScript(safe, code);
      if (this.enabledNames.remove(oldName)) {
         this.enabledNames.add(safe);
         this.persistState();
      }

      List<ScriptSetting> ss = this.scriptSettings.remove(oldName);
      if (ss != null) {
         this.scriptSettings.put(safe, ss);
         this.persistSettings();
      }

      this.lastErrors.remove(oldName);
      if (wasRunning) {
         this.enable(safe);
      }

      return true;
   }

   public String uniqueScriptName(String base) {
      String safe = base.replaceAll("[^\\w\\-\\.]", "_");
      if (safe.toLowerCase().endsWith(".js")) {
         safe = safe.substring(0, safe.length() - 3);
      }

      if (safe.isBlank()) {
         safe = "script";
      }

      java.util.Set<String> used = new TreeSet<>(this.listScripts());
      if (!used.contains(safe)) {
         return safe;
      }

      int i = 2;
      while (used.contains(safe + i)) {
         i++;
      }

      return safe + i;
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

   private void loadSettings() {
      Path file = this.dir.resolve(".settings.json");
      if (!Files.exists(file)) {
         return;
      }

      try {
         String json = Files.readString(file, StandardCharsets.UTF_8);
         Map<String, List<ScriptSetting>> map = GSON.fromJson(json, new TypeToken<Map<String, List<ScriptSetting>>>() {}.getType());
         if (map != null) {
            for (Map.Entry<String, List<ScriptSetting>> e : map.entrySet()) {
               if (e.getValue() != null) {
                  this.scriptSettings.put(e.getKey(), new ArrayList<>(e.getValue()));
               }
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private void persistSettings() {
      if (this.dir == null) {
         return;
      }

      try {
         Files.writeString(this.dir.resolve(".settings.json"), GSON.toJson(this.scriptSettings), StandardCharsets.UTF_8);
      } catch (IOException ignored) {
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
