package ru.mentions.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.settings.Setting;
import ru.mentions.utils.animation.satoshi.Animation;
import ru.mentions.utils.animation.satoshi.EaseInOutQuad;

@Environment(EnvType.CLIENT)
public class GroupSetting extends Setting<Boolean> {
   private Boolean cachedValue;
   public Animation animation = new EaseInOutQuad(300, 1.0);
   public Animation animation2 = new EaseInOutQuad(300, 1.0);
   public Animation animation3 = new EaseInOutQuad(300, 1.0);
   private boolean expanded;
   private final Animation expandAnimation = new EaseInOutQuad(300, 1.0);

   public GroupSetting(Module parent, String name) {
      this(parent, name, false);
   }

   public GroupSetting(Module parent, String name, Boolean value) {
      super(parent, name, value);
      this.cachedValue = value;
   }

   public GroupSetting(String name, Boolean value) {
      super(name, value);
      this.cachedValue = value;
   }

   public GroupSetting setVisible(Supplier<Boolean> value) {
      return (GroupSetting)super.setVisible(value);
   }

   public GroupSetting set(Boolean value) {
      GroupSetting set = (GroupSetting)super.set(value);
      this.cachedValue = (Boolean)super.getValue() && this.getVisible().get();
      return set;
   }

   public GroupSetting onAction(Runnable action) {
      return (GroupSetting)super.onAction(() -> {
         action.run();
         this.cachedValue = (Boolean)super.getValue() && this.getVisible().get();
      });
   }

   public GroupSetting onSetVisible(Runnable action) {
      return (GroupSetting)super.onSetVisible(action);
   }

   public Boolean getValue() {
      if (this.cachedValue == null) {
         this.cachedValue = (Boolean)super.getValue();
      }

      return this.cachedValue && this.getVisible().get();
   }

   public boolean isExpanded() {
      return this.expanded;
   }

   public void setExpanded(boolean expanded) {
      this.expanded = expanded;
   }

   public Animation getExpandAnimation() {
      return this.expandAnimation;
   }
}
