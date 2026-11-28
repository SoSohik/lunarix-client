package ru.mentions.utils.script;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class ScriptSetting {
   public String name = "";
   public String type = "toggle";
   public Object value;
   public double min;
   public double max = 10.0;
   public List<String> options = new ArrayList<>();

   public ScriptSetting() {
   }

   public ScriptSetting(String name, String type, Object value) {
      this.name = name;
      this.type = type == null ? "toggle" : type.toLowerCase();
      this.value = value;
   }

   public ScriptSetting(String name, String type, Object value, double min, double max) {
      this(name, type, value);
      this.min = min;
      this.max = max;
   }

   public ScriptSetting(String name, String type, Object value, List<String> options) {
      this(name, type, value);
      if (options != null) {
         this.options.addAll(options);
      }
   }

   public boolean isToggle() {
      return "toggle".equals(this.type) || "bool".equals(this.type) || "boolean".equals(this.type);
   }

   public boolean isSlider() {
      return "slider".equals(this.type) || "number".equals(this.type) || "range".equals(this.type);
   }

   public boolean isMode() {
      return "mode".equals(this.type) || "select".equals(this.type) || "list".equals(this.type);
   }

   public boolean boolValue() {
      return this.value instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(this.value));
   }

   public double numValue() {
      if (this.value instanceof Number n) {
         return n.doubleValue();
      }

      try {
         return Double.parseDouble(String.valueOf(this.value));
      } catch (NumberFormatException e) {
         return this.min;
      }
   }

   public String strValue() {
      return this.value == null ? "" : String.valueOf(this.value);
   }

   public void setValue(Object v) {
      if (this.isToggle()) {
         this.value = v instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(v));
      } else if (this.isSlider()) {
         try {
            double d = v instanceof Number n ? n.doubleValue() : Double.parseDouble(String.valueOf(v).replace(',', '.'));
            this.value = Math.max(this.min, Math.min(this.max, d));
         } catch (NumberFormatException ignored) {
         }
      } else {
         this.value = v == null ? "" : String.valueOf(v);
      }
   }

   public Object jsValue() {
      return this.value;
   }
}
