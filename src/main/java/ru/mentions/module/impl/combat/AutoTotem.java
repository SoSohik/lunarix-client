package ru.mentions.module.impl.combat;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1511;
import net.minecraft.class_1541;
import net.minecraft.class_1542;
import net.minecraft.class_1657;
import net.minecraft.class_1713;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_1839;
import net.minecraft.class_1844;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_243;
import net.minecraft.class_2663;
import net.minecraft.class_2815;
import net.minecraft.class_2960;
import net.minecraft.class_7923;
import net.minecraft.class_9334;
import net.minecraft.class_1293;
import net.minecraft.class_1294;
import ru.mentions.Client;
import ru.mentions.manager.event_impl.EventPacket;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.event_impl.InputEvent;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.MultiBooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.notification.NotificationManager;

@ModuleInfo(
   name = "Auto Totem",
   desc = "Берёт тотем в офхенд при опасности",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoTotem extends Module {
   private static volatile AutoTotem instance;
   private static long pauseUntil = 0L;

   public static void pause(long millis) {
      pauseUntil = Math.max(pauseUntil, System.currentTimeMillis() + millis);
   }

   public static boolean isPaused() {
      return System.currentTimeMillis() < pauseUntil;
   }

   // WexSide settings
   public final MultiBooleanSetting consider = new MultiBooleanSetting(
      this,
      "Учитывать",
      new BooleanSetting("Абсорбция", false),
      new BooleanSetting("Падение", false),
      new BooleanSetting("Кристаллы", false),
      new BooleanSetting("Якорь", false),
      new BooleanSetting("Булава", false)
   );

   public final SliderSetting health = new SliderSetting(this, "Здоровье", 4.0F, 1.0F, 20.0F, 1.0F);

   public final SliderSetting maceHealth = new SliderSetting(this, "Mace HP", 10.0F, 1.0F, 20.0F, 1.0F)
      .setVisible(() -> this.consider.getValue("булава"));

   public final BooleanSetting ignoreAutoswap = new BooleanSetting(this, "Ignore AutoSwap", true);

   public final BooleanSetting swapBack = new BooleanSetting(this, "Swap-Back", false);

   public final SliderSetting swapBackDelay = new SliderSetting(this, "Задержка возврата", 3.0F, 0.0F, 6.0F, 0.5F)
      .setVisible(() -> this.swapBack.getValue());

   public final BooleanSetting requireHeal = new BooleanSetting(this, "Требуемый дохил", true)
      .setVisible(() -> this.swapBack.getValue());

   public final SliderSetting healHp = new SliderSetting(this, "Количество дохила", 2.0F, 0.5F, 10.0F, 0.5F)
      .setVisible(() -> this.swapBack.getValue() && this.requireHeal.getValue());

   public final BooleanSetting ignoreWhenUsing = new BooleanSetting(this, "Игнор при использовании", false);

   public final BooleanSetting preserveEnchanted = new BooleanSetting(this, "Сохранять зачарованные тотемы", true);

   public final MultiBooleanSetting ignoreOnlyItems = new MultiBooleanSetting(
      this,
      "Только если:",
      new BooleanSetting("GApple", false),
      new BooleanSetting("Чарка", false),
      new BooleanSetting("Зелье Исцеления", false)
   ).setVisible(() -> this.ignoreWhenUsing.getValue());

   public final MultiBooleanSetting ignoreExceptThreats = new MultiBooleanSetting(
      this,
      "За исключением",
      new BooleanSetting("Падение", false),
      new BooleanSetting("Кристаллы", false),
      new BooleanSetting("Якорь", false),
      new BooleanSetting("Булава", false)
   ).setVisible(() -> this.ignoreWhenUsing.getValue());

   // Notifications
   public final BooleanSetting notif = new BooleanSetting(this, "Уведомление", true);
   public final ModeSetting soundMode = new ModeSetting(
      this,
      "Звук уведомления",
      "Pop", "Tone", "Notify", "Modern", "Bubble", "Bell", "ApplePay",
      "Celestial", "Zenith", "Classic", "Soft", "Cyber", "Skeet",
      "DingDong", "Laser", "WexSide", "Spek", "Metallic", "Crime",
      "По умолчанию", "Выкл"
   ).setVisible(() -> this.notif.getValue());

   // State tracking (matching WexSide AutoTotemModule)
   private int swapBackTicks = 0;
   private int pendingOffhandTicks = 0;
   private int totemPopTicks = 0;
   private int inventoryActionDelayTicks = 0;
   private long moveStopUntil = 0L; // мікро-стоп руху на 100 мс (без блокування камери)
   private class_1799 expectedOffhand = class_1799.field_8037;
   private class_1799 previousOffhand = class_1799.field_8037;
   private class_1799 pendingTotem = class_1799.field_8037;
   private boolean totemSwapPending = false;
   private int totemSwapTicks = 0;

   public AutoTotem() {
      instance = this;
   }

   public static AutoTotem getInstance() {
      return instance;
   }

   public boolean isHoldingTotemForDefense() {
      if (mc.field_1724 == null) return false;
      class_1799 offhand = mc.field_1724.method_6079();
      if (offhand.method_7909() != class_1802.field_8288) {
         return false;
      }
      return !this.canSwapBack(mc.field_1724);
   }

   public static boolean isCriticalDanger() {
      AutoTotem module = instance;
      if (module == null || !module.isEnabled()) {
         return false;
      }
      if (mc.field_1724 == null) {
         return false;
      }
      return module.needsTotem(mc.field_1724);
   }

   public static boolean isActive() {
      AutoTotem module = instance;
      if (module == null || !module.isEnabled() || !module.ignoreAutoswap.getValue()) {
         return false;
      }
      if (mc.field_1724 == null) {
         return false;
      }
      return module.needsTotem(mc.field_1724);
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.reset();
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.reset();
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (event != null && !event.isSend() && event.getPacket() instanceof class_2663) {
         class_2663 packet = (class_2663) event.getPacket();
         if (packet.method_11470() == 35 && mc.field_1687 != null && mc.field_1724 != null) {
            if (packet.method_11469(mc.field_1687) == mc.field_1724) {
               this.totemPopTicks = 20;
               this.swapBackTicks = 0;
               this.totemSwapPending = false;
               this.inventoryActionDelayTicks = 0;
               mc.execute(() -> {
                  if (this.isEnabled() && mc.field_1724 != null && this.needsTotem(mc.field_1724)) {
                     class_1799 off = mc.field_1724.method_6079();
                     this.equipTotem(off, off.method_7909() == class_1802.field_8288);
                  }
               });
            }
         }
      }
   }

   @EventHandler
   public void onInput(InputEvent event) {
      if (!this.isEnabled() || mc.field_1724 == null) return;
      // Якщо діє мікро-стоп (100 мс перед/під час свапу): блокуємо WASD та стрибок, залишаючи вільний рух мишкою/камерою
      if (System.currentTimeMillis() < this.moveStopUntil) {
         net.minecraft.class_10185 in = event.getInput();
         event.setInput(new net.minecraft.class_10185(false, false, false, false, false, in.comp_3164(), in.comp_3165()));
         mc.field_1724.method_5728(false); // зупиняємо спринт
      }
   }

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (!this.isEnabled()) {
         this.reset();
         return;
      }
      if (mc.field_1724 == null || mc.field_1687 == null) {
         this.reset();
         return;
      }

      this.tickPendingOffhand();

      if (this.totemPopTicks > 0) {
         this.totemPopTicks--;
      }

      if (this.inventoryActionDelayTicks > 0) {
         this.inventoryActionDelayTicks--;
      }

      if (this.shouldIgnoreWhileUsing()) {
         return;
      }

      AutoSwap autoSwap = AutoSwap.getInstance();
      if (autoSwap != null && autoSwap.isEnabled() && autoSwap.isBypassActive()) {
         return;
      }
      if (isPaused()) {
         return;
      }

      boolean needTotem = this.needsTotem(mc.field_1724);
      if (needTotem || !this.canSwapBack(mc.field_1724)) {
         this.swapBackTicks = this.swapBackDelayTicks();
      } else if (this.swapBackTicks > 0) {
         this.swapBackTicks--;
      }

      boolean totemPopLock = this.totemPopTicks > 0;
      if (totemPopLock) {
         this.swapBackTicks = 0;
      }

      if (this.inventoryActionDelayTicks > 0) {
         return;
      }

      class_1799 offhand = mc.field_1724.method_6079();
      boolean holdingTotem = offhand.method_7909() == class_1802.field_8288;

      if (needTotem) {
         if (!this.ignoreWhenUsing.getValue() && this.isEating()) {
            mc.field_1724.method_6104(mc.field_1724.method_6058());
         }
         this.equipTotem(offhand, holdingTotem);
         return;
      }

      if (!totemPopLock && this.isSwapPending()) {
         return;
      }

      if (this.canSwapBack(mc.field_1724) && this.swapBackTicks <= 0) {
         this.trySwapBack();
      }
   }

   private void equipTotem(class_1799 offhand, boolean holdingTotem) {
      if (mc.field_1724.method_7357().method_7904(new class_1799(class_1802.field_8288))) {
         this.clearTotemSwapPending();
         return;
      }

      int totemSlot = this.findTotemSlot();
      if (totemSlot == -1) {
         this.clearTotemSwapPending();
         return;
      }

      boolean foundGlint = hasGlint(mc.field_1724.method_31548().method_5438(totemSlot));
      boolean offhandGlint = holdingTotem && hasGlint(offhand);
      boolean needsSwap = !holdingTotem || (this.preserveEnchanted.getValue() && offhandGlint && !foundGlint);

      if (this.totemSwapPending) {
         if (!needsSwap || class_1799.method_31577(offhand, this.pendingTotem)) {
            this.clearTotemSwapPending();
            return;
         }
         if (++this.totemSwapTicks >= 2) {
            this.clearTotemSwapPending();
         } else {
            return;
         }
      }

      if (!needsSwap) {
         return;
      }

      if (!offhand.method_7960()) {
         this.previousOffhand = offhand.method_7972();
      }
      class_1799 totem = mc.field_1724.method_31548().method_5438(totemSlot).method_7972();
      int containerSlot = toContainerSlot(totemSlot);
      this.swapToOffhand(containerSlot);
      this.rememberSwap(totem);
      this.pendingTotem = totem;
      this.totemSwapPending = true;
      this.totemSwapTicks = 0;

      if (this.notif.getValue()) {
         int totemsLeft = this.countTotems();
         NotificationManager.send(
            "Взят тотем (Осталось: " + totemsLeft + ")",
            NotificationManager.Type.INFO,
            totem,
            3000L,
            this.soundMode.getValue()
         );
      }
   }

   private void trySwapBack() {
      if (!this.canSwapBack(mc.field_1724) || this.swapBackTicks > 0) {
         return;
      }

      int slot = this.findMatchingSlot(this.previousOffhand);
      if (slot != -1) {
         class_1799 restored = mc.field_1724.method_31548().method_5438(slot).method_7972();
         int containerSlot = toContainerSlot(slot);
         this.swapToOffhand(containerSlot);
         this.rememberSwap(restored);
         this.clearTotemSwapPending();
         this.previousOffhand = class_1799.field_8037;
      } else {
         this.previousOffhand = class_1799.field_8037;
      }
   }

   private void tickPendingOffhand() {
      if (this.pendingOffhandTicks <= 0) {
         return;
      }
      if (mc.field_1724 == null) {
         return;
      }
      if (class_1799.method_31577(mc.field_1724.method_6079(), this.expectedOffhand)) {
         this.pendingOffhandTicks = 0;
         this.expectedOffhand = class_1799.field_8037;
         return;
      }
      if (--this.pendingOffhandTicks <= 0) {
         this.expectedOffhand = class_1799.field_8037;
      }
   }

   private boolean shouldIgnoreWhileUsing() {
      if (!this.ignoreWhenUsing.getValue()) {
         return false;
      }
      if (!this.isUsingIgnoredItem()) {
         return false;
      }
      return !this.hasExceptThreat();
   }

   private boolean isEating() {
      if (mc.field_1724 == null || !mc.field_1724.method_6115()) {
         return false;
      }
      class_1799 active = mc.field_1724.method_6030();
      return !active.method_7960() && active.method_7976() == class_1839.field_8950;
   }

   private boolean isUsingIgnoredItem() {
      if (mc.field_1724 == null || !mc.field_1724.method_6115()) {
         return false;
      }

      boolean filterGApple = this.ignoreOnlyItems.getValue("gapple");
      boolean filterEnchanted = this.ignoreOnlyItems.getValue("чарка");
      boolean filterHealthPot = this.ignoreOnlyItems.getValue("зелье исцеления");

      if (!filterGApple && !filterEnchanted && !filterHealthPot) {
         return true;
      }

      class_1799 active = mc.field_1724.method_6030();
      if (active.method_7960()) {
         return false;
      }
      if (filterGApple && (active.method_31574(class_1802.field_8463) || active.method_31574(class_1802.field_8436))) {
         return true;
      }
      if (filterEnchanted && active.method_31574(class_1802.field_8367)) {
         return true;
      }
      return filterHealthPot && this.isHealingPotion(active);
   }

   private boolean isHealingPotion(class_1799 stack) {
      if (!stack.method_31574(class_1802.field_8574)) {
         return false;
      }
      class_1844 contents = (class_1844) stack.method_57381(class_9334.field_49651);
      if (contents == null) {
         return false;
      }
      for (class_1293 effect : contents.method_57397()) {
         if (effect.method_5579().equals(class_1294.field_5915)) {
            return true;
         }
      }
      return false;
   }

   private boolean hasExceptThreat() {
      if (mc.field_1724 == null) return false;
      if (this.ignoreExceptThreats.getValue("кристаллы") && this.isNearExplosive(mc.field_1724)) {
         return true;
      }
      if (this.ignoreExceptThreats.getValue("якорь") && this.isNearCobweb(mc.field_1724)) {
         return true;
      }
      if (this.ignoreExceptThreats.getValue("падение") && this.isFallingFar(mc.field_1724)) {
         return true;
      }
      return this.ignoreExceptThreats.getValue("булава") && this.isMaceThreat(mc.field_1724);
   }

   public float getEffectiveHealth(class_1657 player) {
      if (player == null) return 0.0F;
      float hp = player.method_6032();
      if (this.consider.getValue("абсорбція") || this.consider.getValue("абсорбция")) {
         hp += player.method_6067();
      }
      return hp;
   }

   public boolean canSwapBack(class_1657 player) {
      if (!this.swapBack.getValue() || this.previousOffhand.method_7960() || player == null) {
         return false;
      }
      if (this.hasConsideredThreat(player)) {
         return false;
      }
      if (player.method_6115()) {
         return false;
      }
      float currentHp = this.getEffectiveHealth(player);
      float reqHp = this.health.getValue();
      if (this.requireHeal.getValue()) {
         reqHp += this.healHp.getValue();
      }
      return currentHp >= reqHp;
   }

   private boolean needsTotem(class_1657 player) {
      if (this.hasConsideredThreat(player)) {
         return true;
      }
      return this.getEffectiveHealth(player) <= this.health.getValue();
   }

   private boolean hasConsideredThreat(class_1657 player) {
      if (this.consider.getValue("кристаллы") && this.isNearExplosive(player)) {
         return true;
      }
      if (this.consider.getValue("якорь") && this.isNearCobweb(player)) {
         return true;
      }
      if (this.consider.getValue("падение") && this.isFallingFar(player)) {
         return true;
      }
      return this.consider.getValue("булава") && this.isMaceThreat(player);
   }

   private boolean isNearExplosive(class_1657 player) {
      if (mc.field_1687 == null) {
         return false;
      }
      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (!this.isExplosive(entity)) continue;
         if ((double) player.method_5739(entity) <= 6.0) {
            return true;
         }
      }
      return false;
   }

   private boolean isExplosive(class_1297 entity) {
      return entity instanceof class_1511 || entity instanceof class_1542 || entity instanceof class_1541;
   }

   private boolean isNearCobweb(class_1657 player) {
      if (mc.field_1687 == null) {
         return false;
      }
      class_2338 origin = player.method_24515();
      class_2338.class_2339 cursor = new class_2338.class_2339();
      for (int x = -6; x <= 6; ++x) {
         for (int y = -6; y <= 6; ++y) {
            for (int z = -6; z <= 6; ++z) {
               cursor.method_10103(origin.method_10263() + x, origin.method_10264() + y, origin.method_10260() + z);
               if (mc.field_1687.method_8320(cursor).method_27852(class_2246.field_10343)) {
                  return true;
               }
            }
         }
      }
      return false;
   }

   private boolean isFallingFar(class_1657 player) {
      if (player.method_5799() || player.method_6101()) {
         return false;
      }
      return player.field_6017 > 10.0F;
   }

   private boolean isMaceThreat(class_1657 player) {
      if (player.method_6032() > this.maceHealth.getValue()) {
         return false;
      }
      if (mc.field_1687 == null) {
         return false;
      }
      for (class_1657 other : mc.field_1687.method_18456()) {
         if (this.isMaceAttacker(player, other)) {
            return true;
         }
      }
      return false;
   }

   private boolean isMaceAttacker(class_1657 player, class_1657 other) {
      if (other == player || !other.method_5805()) {
         return false;
      }
      if (!isMaceItem(other.method_6047())) {
         return false;
      }
      if (Client.get() != null && Client.get().friendManager() != null) {
         if (Client.get().friendManager().isFriend(other.method_5477().getString())) {
            return false;
         }
      }
      AntiBot antiBot = AntiBot.getInstance();
      if (antiBot != null && antiBot.isEnabled() && antiBot.isBot(other)) {
         return false;
      }
      if (other.method_24828()) {
         return false;
      }
      if (other.method_23318() - other.field_6036 > -0.15) {
         return false;
      }
      if (other.method_23318() - player.method_23318() < 2.0) {
         return false;
      }
      double dx = other.method_23317() - player.method_23317();
      double dz = other.method_23321() - player.method_23321();
      return dx * dx + dz * dz <= 25.0;
   }

   private static boolean isMaceItem(class_1799 stack) {
      if (stack == null || stack.method_7960()) {
         return false;
      }
      if (stack.method_31574(class_1802.field_49814)) {
         return true;
      }
      try {
         class_2960 id = class_7923.field_41178.method_10221(stack.method_7909());
         if (id != null && "mace".equals(id.method_12832())) {
            return true;
         }
      } catch (Throwable ignored) {
      }
      String name = stack.method_7909().toString().toLowerCase(Locale.ROOT);
      return name.contains("mace");
   }

   private int findTotemSlot() {
      if (mc.field_1724 == null) return -1;
      int enchanted = -1;
      for (int slot = 0; slot < 36; ++slot) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(slot);
         if (stack.method_7909() != class_1802.field_8288) continue;
         if (!this.preserveEnchanted.getValue() || !hasGlint(stack)) {
            return slot;
         }
         if (enchanted == -1) {
            enchanted = slot;
         }
      }
      return enchanted;
   }

   private int findMatchingSlot(class_1799 target) {
      if (mc.field_1724 == null) return -1;
      for (int slot = 0; slot < 36; ++slot) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(slot);
         if (class_1799.method_31577(stack, target)) {
            return slot;
         }
      }
      return -1;
   }

   private static boolean hasGlint(class_1799 stack) {
      if (stack == null || stack.method_7960()) return false;
      return stack.method_7942();
   }

   private int countTotems() {
      if (mc.field_1724 == null) return 0;
      int count = 0;
      for (int i = 0; i < 36; ++i) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (stack.method_7909() == class_1802.field_8288) {
            count += stack.method_7947();
         }
      }
      if (mc.field_1724.method_6079().method_7909() == class_1802.field_8288) {
         count += mc.field_1724.method_6079().method_7947();
      }
      return count;
   }

   private static int toContainerSlot(int slot) {
      return slot < 9 ? slot + 36 : slot;
   }

   private void swapToOffhand(int containerSlot) {
      if (mc.field_1724 == null || mc.field_1761 == null) return;

      // Якщо тотем у хотбарі (слоти 36..44) — миттєвий свап через F (без InventoryClick детекту!)
      if (containerSlot >= 36 && containerSlot <= 44 && mc.field_1724.field_3944 != null) {
         int hotbarSlot = containerSlot - 36;
         int prevSlot = mc.field_1724.method_31548().method_67532();
         if (hotbarSlot != prevSlot) {
            mc.field_1724.field_3944.method_52787(new net.minecraft.class_2868(hotbarSlot));
         }
         mc.field_1724.field_3944.method_52787(
            new net.minecraft.class_2846(
               net.minecraft.class_2846.class_2847.field_12969,
               class_2338.field_10980,
               net.minecraft.class_2350.field_11033
            )
         );
         if (hotbarSlot != prevSlot) {
            mc.field_1724.field_3944.method_52787(new net.minecraft.class_2868(prevSlot));
         }
         this.inventoryActionDelayTicks = 1;
         return;
      }

      // Для основного інвентаря: короткий стоп + STOP_SPRINTING + SWAP(40) + CloseHandledScreen
      this.moveStopUntil = System.currentTimeMillis() + 65L;
      if (mc.field_1724.method_5624() && mc.field_1724.field_3944 != null) {
         mc.field_1724.field_3944.method_52787(
            new net.minecraft.class_2848(mc.field_1724, net.minecraft.class_2848.class_2849.field_12985)
         );
      }
      mc.field_1724.method_5728(false);
      class_243 vel = mc.field_1724.method_18798();
      mc.field_1724.method_18800(vel.field_1352 * 0.1, Math.min(0.0, vel.field_1351), vel.field_1350 * 0.1);

      int syncId = mc.field_1724.field_7512 != null ? mc.field_1724.field_7512.field_7763 : mc.field_1724.field_7498.field_7763;
      mc.field_1761.method_2906(syncId, containerSlot, 40, class_1713.field_7791, mc.field_1724);
      if (mc.field_1724.field_3944 != null) {
         mc.field_1724.field_3944.method_52787(new class_2815(syncId));
      }
      this.inventoryActionDelayTicks = 1;
   }

   private void rememberSwap(class_1799 stack) {
      this.expectedOffhand = (stack == null || stack.method_7960()) ? class_1799.field_8037 : stack.method_7972();
      this.pendingOffhandTicks = 10;
      this.totemPopTicks = 0;
   }

   private void clearTotemSwapPending() {
      this.totemSwapPending = false;
      this.totemSwapTicks = 0;
      this.pendingTotem = class_1799.field_8037;
   }

   private int swapBackDelayTicks() {
      return Math.round(this.swapBackDelay.getValue() * 20.0f);
   }

   private boolean isSwapPending() {
      return this.pendingOffhandTicks > 0;
   }

   private void reset() {
      this.swapBackTicks = 0;
      this.pendingOffhandTicks = 0;
      this.totemPopTicks = 0;
      this.inventoryActionDelayTicks = 0;
      this.expectedOffhand = class_1799.field_8037;
      this.previousOffhand = class_1799.field_8037;
      this.clearTotemSwapPending();
   }
}
