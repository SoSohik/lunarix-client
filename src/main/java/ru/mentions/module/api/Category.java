package ru.mentions.module.api;

import java.util.Locale;
import java.util.Set;
import lombok.Generated;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.lang.Lang;
import ru.mentions.utils.animation.satoshi.Animation;
import ru.mentions.utils.animation.satoshi.EaseInOutQuad;

@Environment(EnvType.CLIENT)
public enum Category {
   COMBAT("Combat", "B"),
   MOVEMENT("Movement", "H"),
   PLAYER("Player", "N"),
   OTHER("Misc", "L"),
   RENDER("Render", "Q"),
   PASTED("Pasted", "P"),
   SCRIPTS("Scripts", "JS"),
   MACROS("Macros", "L"),
   THEMES("Themes", "E"),
   SETTINGS("Settings", "G");

   private final String name;
   private final String icon;
   public Animation alphaS = new EaseInOutQuad(300, 1.0);
   public Animation alphaS2 = new EaseInOutQuad(300, 1.0);
   public ru.mentions.utils.animation.Animation animation = new ru.mentions.utils.animation.Animation();

   @Generated
   public String getName() {
      return this.name;
   }

   public String getDisplayName() {
      switch (this) {
         case COMBAT:
            return Lang.pick("Бій", "Бой", "Combat");
         case MOVEMENT:
            return Lang.pick("Рух", "Движение", "Movement");
         case PLAYER:
            return Lang.pick("Гравець", "Игрок", "Player");
         case OTHER:
            return Lang.pick("Інше", "Другое", "Misc");
         case RENDER:
            return Lang.pick("Рендер", "Рендер", "Render");
         case PASTED:
            return "Pasted";
         case SCRIPTS:
            return Lang.pick("Скрипти", "Скрипты", "Scripts");
         case MACROS:
            return Lang.pick("Макроси", "Макросы", "Macros");
         case THEMES:
            return Lang.pick("Теми", "Темы", "Themes");
         case SETTINGS:
            return Lang.pick("Налаштування", "Настройки", "Settings");
         default:
            return this.name;
      }
   }

   @Generated
   public String getIcon() {
      return this.icon;
   }

   @Generated
   public Animation getAlphaS() {
      return this.alphaS;
   }

   @Generated
   public Animation getAlphaS2() {
      return this.alphaS2;
   }

   @Generated
   public ru.mentions.utils.animation.Animation getAnimation() {
      return this.animation;
   }

   @Generated
   private Category(String name, String icon) {
      this.name = name;
      this.icon = icon;
   }

   private static final Set<String> COMBAT_RAGE = Set.of(
      "AttackAura", "CrystalAura", "AutoTrap", "Surround", "Criticals", "CriticalsPlus",
      "AutoCart", "TargetStrafe", "HitBoxes", "MaceHelper", "SpearSwap", "StunSlam",
      "Backtrack", "ProjectileAim"
   );
   private static final Set<String> COMBAT_LEGIT = Set.of(
      "AimBot", "TriggerBot", "ShiftTap", "NoEntityTrace", "NoFriendDamage",
      "NoSlotChange", "AntiBot", "CombatTargeting", "UseTracker"
   );
   private static final Set<String> COMBAT_DEFENSE = Set.of(
      "AutoTotem", "AutoArmor", "AutoGapple", "AutoSoup", "AutoSwap", "AutoDodge",
      "AutoPearlCatch", "ClickPearlModule", "TargetPearl", "PotionHelper",
      "TotemPopNotifier", "UHCHelper"
   );

   private static final Set<String> RENDER_ESP = Set.of(
      "Esp", "EntityEsp", "BlockEsp", "ItemEsp", "GlowEsp", "ShaderEsp", "NameTag",
      "TargetEsp", "LightningTargetESP", "Tracers", "Waypoints", "Minimap",
      "ScanWorld", "Structures", "TntTimer", "ReachIndicator", "ShulkerPreview"
   );
   private static final Set<String> RENDER_WORLD = Set.of(
      "Atmosphere", "AspectRatio", "ColorGrade", "FogBlur", "Gamma", "GlassBlock",
      "FrameGen", "Grybochki", "MotionBlur", "NoRender", "Prism", "ShaderSky", "WetWorld",
      "WorldCubes", "WorldTweaks", "ChatAnimator", "HotbarAnimator", "ItemPhysics",
      "ItemReplacer", "Focus", "Globals", "KineticLyrics"
   );

   private static final Set<String> MOVE_SPEED = Set.of(
      "Speed", "Strafe", "IceSpeed", "Sprint", "AutoSprintJump", "TimerModule"
   );

   private static final Set<String> PLAYER_AUTO = Set.of(
      "AutoAccept", "AutoAuth", "AutoLeave", "KtLeave", "AutoTool",
      "AutoPenisBuilder", "AuctionHelper", "ClickHelper", "ElytraHelper"
   );

   private static final Set<String> OTHER_FARM = Set.of(
      "AppleFarmer", "GlassFarmer", "PotionFarmer", "MoneyFarm", "AutoBuy",
      "AutoParser", "AutoResell", "AutoFish", "AutoEnd", "AutoWarden", "AutoDuel",
      "AutoClanUpgrade", "AutoInvest", "AutoPotion", "AutoStorage", "AuraCrafter",
      "BaseFinder", "DanjHelper", "WardenHelper"
   );
   private static final Set<String> OTHER_CLIENT = Set.of(
      "Actions", "ConfigAutoBackup", "DiscordRPC", "Optimization", "ProxyModule",
      "RenderOptionOverride", "Replay", "RPSpoofer", "SafeMode", "ScreenMirror",
      "StreamBypass", "UnHook"
   );

   public String[] getSubTabs() {
      String all = Lang.pick("Усі", "Все", "All");
      switch (this) {
         case COMBAT:
            return new String[]{
               all,
               Lang.pick("Рейдж", "Рейдж", "Rage"),
               Lang.pick("Легіт", "Легит", "Legit"),
               Lang.pick("Захист", "Защита", "Defense")
            };
         case RENDER:
            return new String[]{
               all,
               "ESP",
               Lang.pick("Візуали", "Визуалы", "Visuals"),
               Lang.pick("Світ", "Мир", "World")
            };
         case MOVEMENT:
            return new String[]{
               all,
               Lang.pick("Швидкість", "Скорость", "Speed"),
               Lang.pick("Обходи", "Обходы", "Bypass")
            };
         case PLAYER:
            return new String[]{
               all,
               Lang.pick("Авто", "Авто", "Auto"),
               Lang.pick("Утиліти", "Утилиты", "Utils")
            };
         case OTHER:
            return new String[]{
               all,
               Lang.pick("Фарм", "Фарм", "Farm"),
               Lang.pick("Утиліти", "Утилиты", "Utils"),
               Lang.pick("Клієнт", "Клиент", "Client")
            };
         case PASTED:
            return new String[]{all, "System DLC", "WexSide", "Wild"};
         default:
            return new String[0];
      }
   }

   public boolean matchesSubTab(Module m, int subTab) {
      if (subTab <= 0) {
         return true;
      }
      String cls = m.getClass().getSimpleName();
      switch (this) {
         case COMBAT:
            if (subTab == 1) return COMBAT_RAGE.contains(cls) || (!COMBAT_LEGIT.contains(cls) && !COMBAT_DEFENSE.contains(cls));
            if (subTab == 2) return COMBAT_LEGIT.contains(cls);
            if (subTab == 3) return COMBAT_DEFENSE.contains(cls);
            return true;
         case RENDER:
            if (subTab == 1) return RENDER_ESP.contains(cls);
            if (subTab == 2) return !RENDER_ESP.contains(cls) && !RENDER_WORLD.contains(cls);
            if (subTab == 3) return RENDER_WORLD.contains(cls);
            return true;
         case MOVEMENT:
            if (subTab == 1) return MOVE_SPEED.contains(cls);
            if (subTab == 2) return !MOVE_SPEED.contains(cls);
            return true;
         case PLAYER:
            if (subTab == 1) return PLAYER_AUTO.contains(cls);
            if (subTab == 2) return !PLAYER_AUTO.contains(cls);
            return true;
         case OTHER:
            if (subTab == 1) return OTHER_FARM.contains(cls);
            if (subTab == 2) return !OTHER_FARM.contains(cls) && !OTHER_CLIENT.contains(cls);
            if (subTab == 3) return OTHER_CLIENT.contains(cls);
            return true;
         case PASTED: {
            String desc = m.getDesc() == null ? "" : m.getDesc().toLowerCase(Locale.ROOT);
            if (subTab == 1) return desc.contains("systemdlc");
            if (subTab == 2) return desc.contains("wexside");
            if (subTab == 3) return desc.contains("wild");
            return true;
         }
         default:
            return true;
      }
   }
}
