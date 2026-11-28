package ru.mentions.utils.script;

import java.util.ArrayList;
import java.util.List;
import javax.script.Bindings;
import javax.script.Compilable;
import javax.script.CompiledScript;
import javax.script.ScriptEngine;
import javax.script.ScriptException;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_310;
import org.openjdk.nashorn.api.scripting.NashornScriptEngineFactory;
import org.openjdk.nashorn.api.scripting.ScriptObjectMirror;
import ru.mentions.Client;
import ru.mentions.module.api.Module;
import ru.mentions.utils.math.ChatUtils;

@Environment(EnvType.CLIENT)
public final class ScriptRuntime {
   private ScriptRuntime() {
   }

   private static final String PRELUDE = """
      function print() { var s = ""; for (var i = 0; i < arguments.length; i++) { if (i > 0) s += " "; s += arguments[i]; } lx.log(s); }
      var console = { log: print };
      function enable(name) { lx.setModule(name, true); }
      function disable(name) { lx.setModule(name, false); }
      function toggle(name) { lx.toggleModule(name); }
      function moduleEnabled(name) { return lx.isModuleEnabled(name); }
      function setting(name) { return lx.getSetting(name); }
      """;

   public static boolean engineAvailable() {
      try {
         return new NashornScriptEngineFactory().getScriptEngine() != null;
      } catch (Throwable t) {
         return false;
      }
   }

   public static String validate(String code) {
      try {
         ScriptEngine engine = new NashornScriptEngineFactory().getScriptEngine();
         CompiledScript compiled = ((Compilable)engine).compile(PRELUDE + "\n" + code);
         return compiled == null ? "compile returned null" : null;
      } catch (Throwable t) {
         String msg = t.getMessage();
         return msg == null ? String.valueOf(t) : msg;
      }
   }

   public static ScriptInstance create(String name, String code) throws ScriptException {
      return new ScriptInstance(name, code);
   }

   @Environment(EnvType.CLIENT)
   public static final class ScriptInstance {
      private final String name;
      private final ScriptEngine engine;
      private final ScriptApi api;
      private ScriptObjectMirror onTick;
      private ScriptObjectMirror onEnable;
      private ScriptObjectMirror onDisable;
      private boolean enabled;
      private int tickErrors;

      ScriptInstance(String name, String code) throws ScriptException {
         this.name = name;
         this.engine = new NashornScriptEngineFactory().getScriptEngine();
         this.api = new ScriptApi(name);
         Bindings bindings = this.engine.createBindings();
         bindings.put("lx", this.api);
         ((Compilable)this.engine).compile(PRELUDE).eval(bindings);
         ((Compilable)this.engine).compile(code).eval(bindings);
         this.onTick = asFunction(bindings.get("onTick"));
         this.onEnable = asFunction(bindings.get("onEnable"));
         this.onDisable = asFunction(bindings.get("onDisable"));
      }

      private static ScriptObjectMirror asFunction(Object value) {
         return value instanceof ScriptObjectMirror mirror && mirror.isFunction() ? mirror : null;
      }

      public String name() {
         return this.name;
      }

      public boolean isEnabled() {
         return this.enabled;
      }

      public void enable() {
         this.enabled = true;
         this.call(this.onEnable);
      }

      public void disable() {
         this.enabled = false;
         this.call(this.onDisable);
      }

      public void tick() {
         if (!this.enabled) {
            return;
         }

         if (this.onTick != null) {
            try {
               this.onTick.call(new Object[0]);
               this.tickErrors = 0;
            } catch (Throwable t) {
               this.tickErrors++;
               String msg = t.getMessage();
               if (this.tickErrors <= 3 || this.tickErrors % 100 == 0) {
                  ChatUtils.addChatMessage("§c[Script §f" + this.name + "§c] onTick: " + (msg == null ? t : msg));
               }

               ScriptManager.INSTANCE.setLastError(this.name, "onTick: " + (msg == null ? String.valueOf(t) : msg));

               if (this.tickErrors >= 600) {
                  ChatUtils.addChatMessage("§c[Script §f" + this.name + "§c] Автовимкнено через помилки");
                  ScriptManager.INSTANCE.disable(this.name);
               }
            }
         }
      }

      private void call(ScriptObjectMirror fn) {
         if (fn != null) {
            try {
               fn.call(new Object[0]);
            } catch (Throwable t) {
               String msg = t.getMessage();
               ChatUtils.addChatMessage("§c[Script §f" + this.name + "§c] " + (msg == null ? t : msg));
            }
         }
      }
   }

   @Environment(EnvType.CLIENT)
   public static final class ScriptApi {
      private final String scriptName;

      ScriptApi(String scriptName) {
         this.scriptName = scriptName;
      }

      public String name() {
         return this.scriptName;
      }

      public void log(String message) {
         ChatUtils.addChatMessage("§7[§b" + this.scriptName + "§7] §f" + message);
      }

      public void message(String text) {
         ChatUtils.addChatMessage(text);
      }

      public List<String> modules() {
         List<String> out = new ArrayList<>();
         if (Client.get() != null && Client.get().moduleManager() != null) {
            for (Module module : Client.get().moduleManager().values()) {
               out.add(module.getName());
            }
         }

         return out;
      }

      public boolean setModule(String name, boolean enabled) {
         Module module = this.find(name);
         if (module == null) {
            return false;
         }

         module.setEnabled(enabled);
         return true;
      }

      public boolean toggleModule(String name) {
         Module module = this.find(name);
         if (module == null) {
            return false;
         }

         module.toggle();
         return true;
      }

      public boolean isModuleEnabled(String name) {
         Module module = this.find(name);
         return module != null && module.isEnabled();
      }

      public double[] playerPos() {
         class_310 mc = class_310.method_1551();
         if (mc.field_1724 == null) {
            return new double[]{0.0, 0.0, 0.0};
         }

         return new double[]{mc.field_1724.method_23317(), mc.field_1724.method_23318(), mc.field_1724.method_23321()};
      }

      public Object addSetting(String name, String type, Object def) {
         ScriptSetting s = new ScriptSetting(name, type, def);
         ScriptManager.INSTANCE.registerSetting(this.scriptName, s);
         return ScriptManager.INSTANCE.getSettingValue(this.scriptName, name);
      }

      public Object addSetting(String name, String type, Object def, String options) {
         List<String> opts = new ArrayList<>();
         if (options != null && !options.isBlank()) {
            for (String o : options.split("\\|")) {
               String t = o.trim();
               if (!t.isEmpty()) {
                  opts.add(t);
               }
            }
         }

         ScriptSetting s = new ScriptSetting(name, type, def, opts);
         ScriptManager.INSTANCE.registerSetting(this.scriptName, s);
         return ScriptManager.INSTANCE.getSettingValue(this.scriptName, name);
      }

      public Object addSetting(String name, String type, Object def, double min, double max) {
         ScriptSetting s = new ScriptSetting(name, type, def, min, max);
         ScriptManager.INSTANCE.registerSetting(this.scriptName, s);
         return ScriptManager.INSTANCE.getSettingValue(this.scriptName, name);
      }

      public Object getSetting(String name) {
         return ScriptManager.INSTANCE.getSettingValue(this.scriptName, name);
      }

      public boolean setSetting(String name, Object value) {
         return ScriptManager.INSTANCE.setScriptSetting(this.scriptName, name, value);
      }

      private Module find(String name) {
         return Client.get() != null && Client.get().moduleManager() != null && name != null ? Client.get().moduleManager().get(name) : null;
      }
   }
}
