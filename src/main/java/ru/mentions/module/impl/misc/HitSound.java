package ru.mentions.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_3414;
import net.minecraft.class_3417;
import ru.mentions.manager.event_impl.AttackEvent;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Hit Sound",
   desc = "Воспроизводит кастомный звук при успешном ударе по сущности",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class HitSound extends Module {
   public ModeSetting sound = new ModeSetting(this, "Звук", "Колокольчик", "Колокольчик", "Пузырек", "Скейт", "Орк");
   public SliderSetting volume = new SliderSetting(this, "Громкость", 1.0F, 0.1F, 2.0F, 0.1F);
   public SliderSetting pitch = new SliderSetting(this, "Питч", 1.0F, 0.5F, 2.0F, 0.05F);

   @EventHandler
   public void onAttack(AttackEvent event) {
      if (mc.field_1724 == null) return;
      class_3414 soundEvent = class_3417.field_14627;
      mc.field_1724.method_5783(soundEvent, volume.getValue().floatValue(), pitch.getValue().floatValue());
   }
}
