package ru.mentions.module.impl.utils;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2586;
import net.minecraft.class_2595;
import net.minecraft.class_2601;
import net.minecraft.class_2609;
import net.minecraft.class_2611;
import net.minecraft.class_2614;
import net.minecraft.class_2626;
import net.minecraft.class_2627;
import net.minecraft.class_2637;
import net.minecraft.class_2672;
import net.minecraft.class_2680;
import net.minecraft.class_2818;
import net.minecraft.class_2826;
import net.minecraft.class_2960;
import net.minecraft.class_332;
import net.minecraft.class_3610;
import net.minecraft.class_3719;
import net.minecraft.class_638;
import net.minecraft.class_7923;
import net.minecraft.class_2338.class_2339;
import org.joml.Vector3fc;
import ru.mentions.manager.event_impl.EventDisplay;
import ru.mentions.manager.event_impl.EventKey;
import ru.mentions.manager.event_impl.EventPacket;
import ru.mentions.manager.event_impl.EventRender3D;
import ru.mentions.manager.event_impl.EventTick;
import ru.mentions.manager.event_impl.WorldLoadEvent;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BindSetting;
import ru.mentions.module.api.settings.impl.BlockListSetting;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.math.ChatUtils;
import ru.mentions.utils.render.WorldRenderBatcher;

/**
 * Ручной Base Finder: инструменты для оператора / AI-агента.
 * Модуль НЕ ищет базы сам: скан только по команде (.bf scan) или бинду, порциями по тикам;
 * результат — сырые факты (хиты, счётчики по чанкам), решения принимает человек/агент.
 * Никаких пакетов на сервер, автодвижения, автопометок.
 */
@ModuleInfo(
   name = "BaseFinder",
   desc = "Ручной поиск баз: скан по команде .bf, факты, метки",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class BaseFinder extends Module {
   private static BaseFinder instance;

   // ---- скан
   public final SliderSetting radius = new SliderSetting(this, "Радиус чанков", 8.0F, 1.0F, 32.0F, 1.0F);
   public final SliderSetting minY = new SliderSetting(this, "Min Y", -64.0F, -64.0F, 320.0F, 1.0F);
   public final SliderSetting maxY = new SliderSetting(this, "Max Y", 320.0F, -64.0F, 320.0F, 1.0F);
   public final BooleanSetting scanStorage = new BooleanSetting(this, "Сканировать хранилища", true);
   public final BooleanSetting scanSpawners = new BooleanSetting(this, "Сканировать спавнеры", true);
   public final BooleanSetting scanRedstone = new BooleanSetting(this, "Сканировать редстоун", true);
   public final SliderSetting minStorage = new SliderSetting(this, "Мин. хранилищ в чанке", 4.0F, 1.0F, 64.0F, 1.0F);
   public final SliderSetting minSpawnDistance = new SliderSetting(this, "Мин. дистанция от спавна", 0.0F, 0.0F, 10000.0F, 100.0F);
   public final BlockListSetting supportBlacklist = new BlockListSetting(this, "Blacklist опорных блоков");
   public final SliderSetting scanHitLimit = new SliderSetting(this, "Лимит хитов за скан", 2000.0F, 100.0F, 10000.0F, 100.0F);
   public final SliderSetting budgetMs = new SliderSetting(this, "Бюджет мс/тик", 1.5F, 0.5F, 8.0F, 0.5F);
   public final SliderSetting chunksPerTick = new SliderSetting(this, "Чанков за тик", 4.0F, 1.0F, 8.0F, 1.0F);
   public final BindSetting scanBind = new BindSetting(this, "Бинд скана");
   // ---- пассивные источники
   public final BooleanSetting passive = new BooleanSetting(this, "Пассивные обновления", false);
   public final BooleanSetting pureBlockUpdate = new BooleanSetting(this, "Pure Block Update", false);
   public final SliderSetting activityMaxY = new SliderSetting(this, "Max Y активности", 320.0F, -64.0F, 320.0F, 1.0F);
   public final BooleanSetting newChunks = new BooleanSetting(this, "Новые чанки (эксп.)", false);
   // ---- рендер
   public final BooleanSetting overlay = new BooleanSetting(this, "Оверлей", true);
   public final BooleanSetting showBlocks = new BooleanSetting(this, "Показывать блоки", true);
   public final BooleanSetting showChunks = new BooleanSetting(this, "Показывать чанки", true);
   public final BooleanSetting showActivity = new BooleanSetting(this, "Показывать активность", true);
   public final BooleanSetting hudMarks = new BooleanSetting(this, "HUD меток", true);
   public final BooleanSetting tracer = new BooleanSetting(this, "Трейсер", false);
   public final SliderSetting renderDistance = new SliderSetting(this, "Render Distance", 256.0F, 16.0F, 1024.0F, 16.0F);
   public final SliderSetting renderLimit = new SliderSetting(this, "Лимит объектов", 500.0F, 50.0F, 2000.0F, 50.0F);
   public final ColorSetting colorStorage = new ColorSetting(this, "Цвет хранилищ", 0xFFFFC800);
   public final ColorSetting colorRedstone = new ColorSetting(this, "Цвет редстоуна", 0xFFFF3030);
   public final ColorSetting colorSpawner = new ColorSetting(this, "Цвет спавнеров", 0xFFB040FF);
   public final ColorSetting colorActivity = new ColorSetting(this, "Цвет активности", 0xFF3080FF);
   public final ColorSetting colorMark = new ColorSetting(this, "Цвет меток", 0xFF30FF60);
   public final ColorSetting colorNewChunk = new ColorSetting(this, "Цвет новых чанков", 0xFF30E0E0);
   // ---- данные
   public final BooleanSetting autoSave = new BooleanSetting(this, "Сохранять", true);
   public final SliderSetting hitLimit = new SliderSetting(this, "Лимит хитов", 100000.0F, 1000.0F, 100000.0F, 1000.0F);
   public final SliderSetting chunkLimit = new SliderSetting(this, "Лимит чанков", 5000.0F, 100.0F, 5000.0F, 100.0F);

   public static final int MARK_LIMIT = 1000;
   private static final long ACTIVITY_KEEP_MS = 30L * 60L * 1000L;
   private static final int MAX_PENDING_UPDATES = 5000;
   private static final int MAX_PENDING_CHUNKS = 4096;
   private static final int K_CHEST = 0;
   private static final int K_BARREL = 1;
   private static final int K_SHULKER = 2;
   private static final int K_ENDER = 3;
   private static final int K_FURNACE = 4;
   private static final int K_HOPPER = 5;
   private static final int K_DISPENSER = 6;
   private static final String[] REDSTONE_IDS = new String[]{
      "minecraft:redstone_wire", "minecraft:redstone_block", "minecraft:redstone_torch", "minecraft:redstone_wall_torch",
      "minecraft:redstone_lamp", "minecraft:repeater", "minecraft:comparator", "minecraft:piston", "minecraft:sticky_piston",
      "minecraft:observer", "minecraft:lever", "minecraft:note_block", "minecraft:tnt", "minecraft:respawn_anchor",
      "minecraft:beacon", "minecraft:enchanting_table", "minecraft:anvil", "minecraft:chipped_anvil", "minecraft:damaged_anvil",
      "minecraft:daylight_detector", "minecraft:target", "minecraft:tripwire_hook", "minecraft:crafter"
   };
   private static final String[] NOISE_IDS = new String[]{
      "minecraft:fire", "minecraft:soul_fire", "minecraft:grass_block", "minecraft:dirt", "minecraft:farmland", "minecraft:snow",
      "minecraft:ice", "minecraft:frosted_ice", "minecraft:water", "minecraft:lava", "minecraft:bubble_column", "minecraft:kelp",
      "minecraft:kelp_plant", "minecraft:seagrass", "minecraft:tall_seagrass", "minecraft:sugar_cane", "minecraft:cactus",
      "minecraft:bamboo", "minecraft:vine", "minecraft:cave_vines", "minecraft:cave_vines_plant", "minecraft:wheat",
      "minecraft:carrots", "minecraft:potatoes", "minecraft:beetroots", "minecraft:sweet_berry_bush", "minecraft:cocoa",
      "minecraft:melon_stem", "minecraft:pumpkin_stem", "minecraft:nether_wart", "minecraft:mycelium", "minecraft:short_grass",
      "minecraft:tall_grass", "minecraft:sculk_sensor", "minecraft:calibrated_sculk_sensor", "minecraft:sculk",
      "minecraft:pointed_dripstone", "minecraft:turtle_egg", "minecraft:sniffer_egg", "minecraft:frogspawn",
      "minecraft:weeping_vines", "minecraft:weeping_vines_plant", "minecraft:twisting_vines", "minecraft:twisting_vines_plant",
      "minecraft:chorus_flower", "minecraft:chorus_plant", "minecraft:small_amethyst_bud", "minecraft:medium_amethyst_bud",
      "minecraft:large_amethyst_bud", "minecraft:amethyst_cluster", "minecraft:powder_snow"
   };
   private static final String[] MODERN_OVERWORLD_IDS = new String[]{
      "minecraft:copper_ore", "minecraft:glow_lichen", "minecraft:dripstone_block", "minecraft:pointed_dripstone",
      "minecraft:amethyst_block", "minecraft:budding_amethyst", "minecraft:calcite", "minecraft:tuff", "minecraft:smooth_basalt"
   };
   private static final String[] MODERN_NETHER_IDS = new String[]{
      "minecraft:basalt", "minecraft:blackstone", "minecraft:crimson_nylium", "minecraft:warped_nylium", "minecraft:soul_soil",
      "minecraft:ancient_debris", "minecraft:nether_gold_ore", "minecraft:crimson_stem", "minecraft:warped_stem", "minecraft:shroomlight"
   };
   private static final String[] DEFAULT_BLACKLIST = new String[]{
      "minecraft:oxidized_copper", "minecraft:waxed_oxidized_copper", "minecraft:copper_block", "minecraft:waxed_copper_block",
      "minecraft:oxidized_cut_copper", "minecraft:waxed_oxidized_cut_copper", "minecraft:waxed_cut_copper",
      "minecraft:tuff_bricks", "minecraft:chiseled_tuff", "minecraft:chiseled_tuff_bricks", "minecraft:polished_tuff", "minecraft:barrel"
   };
   private static Set<class_2248> redstoneBlocks;
   private static Set<class_2248> noiseBlocks;
   private static Set<class_2248> modernOverworld;
   private static Set<class_2248> modernNether;
   private static class_2248 spawnerBlock;
   private static class_2248 trialSpawnerBlock;
   private static final Predicate<class_2680> REDSTONE_PRED = st -> st != null && redstoneBlocks.contains(st.method_26204());

   private final BaseFinderStore store = BaseFinderStore.get();
   private final ConcurrentLinkedQueue<PendingUpdate> pendingUpdates = new ConcurrentLinkedQueue<>();
   private final AtomicInteger pendingUpdateCount = new AtomicInteger();
   private final ConcurrentLinkedQueue<PendingChunk> pendingChunks = new ConcurrentLinkedQueue<>();
   private final AtomicInteger pendingChunkCount = new AtomicInteger();
   private final Long2LongOpenHashMap chunkLoadTimes = new Long2LongOpenHashMap();
   private volatile List<RenderBox> renderCache = Collections.emptyList();
   private volatile List<String> hudLines = Collections.emptyList();
   private ScanJob job;
   private Set<class_2248> blacklistCache = Collections.emptySet();
   private int tickCounter;
   private int lastVisitedCx = Integer.MIN_VALUE;
   private int lastVisitedCz = Integer.MIN_VALUE;
   private long lastBindPress;
   private long lastErrorReport;
   private int targetMarkId = -1;

   public BaseFinder() {
      instance = this;

      try {
         List<String> ids = this.supportBlacklist.getValue();
         if (ids != null && ids.isEmpty()) {
            Collections.addAll(ids, DEFAULT_BLACKLIST);
         }
      } catch (Throwable var2) {
      }
   }

   public static BaseFinder getInstance() {
      return instance;
   }

   public BaseFinderStore store() {
      return this.store;
   }

   // =====================================================================================
   // lifecycle
   // =====================================================================================

   @Override
   protected void onEnable() {
      super.onEnable();

      try {
         if (mc.field_1687 != null) {
            this.store.syncContext(mc);
         }
      } catch (Throwable t) {
         this.reportError(t);
      }
   }

   @Override
   protected void onDisable() {
      super.onDisable();
      if (this.job != null) {
         this.job = null;
         ChatUtils.addChatMessage("§7BaseFinder: scan stopped (module disabled)");
      }

      this.pendingUpdates.clear();
      this.pendingUpdateCount.set(0);
      this.pendingChunks.clear();
      this.pendingChunkCount.set(0);
      this.renderCache = Collections.emptyList();
      this.hudLines = Collections.emptyList();
      if (this.store.isDirty()) {
         this.store.saveAsync();
      }
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.job = null;
      this.pendingUpdates.clear();
      this.pendingUpdateCount.set(0);
      this.pendingChunks.clear();
      this.pendingChunkCount.set(0);
      this.chunkLoadTimes.clear();
      this.lastVisitedCx = Integer.MIN_VALUE;

      try {
         if (mc.field_1687 != null) {
            this.store.syncContext(mc);
         }
      } catch (Throwable t) {
         this.reportError(t);
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      try {
         this.tickInternal();
      } catch (Throwable t) {
         this.job = null;
         this.reportError(t);
      }
   }

   private void tickInternal() {
      class_638 world = mc.field_1687;
      if (world != null && mc.field_1724 != null) {
         this.tickCounter++;
         if (this.tickCounter % 20 == 0 || !this.store.hasContext()) {
            if (this.store.syncContext(mc) && this.job != null) {
               this.job = null;
               ChatUtils.addChatMessage("§eBaseFinder: scan cancelled (server/dimension changed)");
            }
         }

         int pcx = mc.field_1724.method_31477() >> 4;
         int pcz = mc.field_1724.method_31479() >> 4;
         if (pcx != this.lastVisitedCx || pcz != this.lastVisitedCz) {
            this.lastVisitedCx = pcx;
            this.lastVisitedCz = pcz;
            this.store.addVisited(pcx, pcz);
         }

         ensureBlockSets();
         this.drainUpdates(world);
         this.drainChunks(world);
         if (this.job != null) {
            this.stepScan(world);
         }

         if (this.tickCounter % 10 == 0) {
            this.rebuildRenderCache();
            this.rebuildHud();
         }

         if (this.tickCounter % 200 == 0) {
            this.store.pruneActivity(ACTIVITY_KEEP_MS);
            this.store.enforceLimits(mc.field_1724.method_31477(), mc.field_1724.method_31479(),
               this.hitLimit.getValue().intValue(), this.chunkLimit.getValue().intValue(), MARK_LIMIT);
            this.pruneChunkLoadTimes();
         }

         if (this.autoSave.getValue()) {
            this.store.tickSave();
         }
      } else {
         if (this.job != null) {
            this.job = null;
         }

         this.pendingUpdates.clear();
         this.pendingUpdateCount.set(0);
         this.pendingChunks.clear();
         this.pendingChunkCount.set(0);
         this.renderCache = Collections.emptyList();
         this.hudLines = Collections.emptyList();
         this.store.unloadContext();
      }
   }

   private void reportError(Throwable t) {
      long now = System.currentTimeMillis();
      if (now - this.lastErrorReport > 10000L) {
         this.lastErrorReport = now;
         ChatUtils.addChatMessage("§cBaseFinder error: §7" + t.getClass().getSimpleName() + (t.getMessage() != null ? ": " + t.getMessage() : ""));
      }
   }

   /** Пометить данные изменёнными; если модуль выключен (нет тиков) — сохранить сразу. */
   public void persistSoon() {
      this.store.markDirty();
      if (!this.isEnabled() || !this.autoSave.getValue()) {
         if (this.autoSave.getValue()) {
            this.store.saveAsync();
         }
      }
   }

   // =====================================================================================
   // block sets
   // =====================================================================================

   public static void ensureBlockSets() {
      if (redstoneBlocks == null) {
         Set<class_2248> rs = new HashSet<>();

         for (String id : REDSTONE_IDS) {
            addBlock(rs, id);
         }

         Set<class_2248> noise = new HashSet<>();

         for (String id : NOISE_IDS) {
            addBlock(noise, id);
         }

         for (class_2960 id : class_7923.field_41175.method_10235()) {
            String path = id.method_12832();
            if (path.endsWith("_door") || path.endsWith("_trapdoor") || path.endsWith("_button") || path.endsWith("_pressure_plate")) {
               addBlock(rs, id.toString());
            }

            if (path.endsWith("_leaves") || path.endsWith("_sapling")) {
               addBlock(noise, id.toString());
            }
         }

         Set<class_2248> ow = new HashSet<>();

         for (String id : MODERN_OVERWORLD_IDS) {
            addBlock(ow, id);
         }

         Set<class_2248> ne = new HashSet<>();

         for (String id : MODERN_NETHER_IDS) {
            addBlock(ne, id);
         }

         spawnerBlock = lookupBlock("minecraft:spawner");
         trialSpawnerBlock = lookupBlock("minecraft:trial_spawner");
         noiseBlocks = noise;
         modernOverworld = ow;
         modernNether = ne;
         redstoneBlocks = rs;
      }
   }

   private static void addBlock(Set<class_2248> set, String id) {
      class_2248 b = lookupBlock(id);
      if (b != null) {
         set.add(b);
      }
   }

   private static class_2248 lookupBlock(String id) {
      try {
         class_2960 ident = class_2960.method_12829(id);
         return ident == null ? null : class_7923.field_41175.method_17966(ident).orElse(null);
      } catch (Throwable var2) {
         return null;
      }
   }

   public static String blockId(class_2248 block) {
      try {
         return block == null ? "unknown" : class_7923.field_41175.method_10221(block).toString();
      } catch (Throwable var2) {
         return "unknown";
      }
   }

   public static boolean isRedstoneBlock(class_2248 b) {
      ensureBlockSets();
      return b != null && redstoneBlocks.contains(b);
   }

   public static boolean isSpawnerBlock(class_2248 b) {
      ensureBlockSets();
      return b != null && (b == spawnerBlock || b == trialSpawnerBlock);
   }

   private void refreshBlacklist() {
      try {
         Set<class_2248> set = this.supportBlacklist.resolveBlocks();
         this.blacklistCache = set == null ? Collections.emptySet() : set;
      } catch (Throwable var2) {
         this.blacklistCache = Collections.emptySet();
      }
   }

   /** Тип хранилища по block entity или -1. */
   public static int storageKind(class_2586 be) {
      if (be instanceof class_2627) {
         return K_SHULKER;
      } else if (be instanceof class_2595) {
         return K_CHEST;
      } else if (be instanceof class_3719) {
         return K_BARREL;
      } else if (be instanceof class_2611) {
         return K_ENDER;
      } else if (be instanceof class_2609) {
         return K_FURNACE;
      } else if (be instanceof class_2614) {
         return K_HOPPER;
      } else {
         return be instanceof class_2601 ? K_DISPENSER : -1;
      }
   }

   public static String storageKindName(int kind) {
      switch (kind) {
         case K_CHEST:
            return "chest";
         case K_BARREL:
            return "barrel";
         case K_SHULKER:
            return "shulker";
         case K_ENDER:
            return "ender_chest";
         case K_FURNACE:
            return "furnace";
         case K_HOPPER:
            return "hopper";
         case K_DISPENSER:
            return "dispenser";
         default:
            return "none";
      }
   }

   // =====================================================================================
   // scan (only on command / bind)
   // =====================================================================================

   public boolean isScanning() {
      return this.job != null;
   }

   public int queuedChunks() {
      return this.job == null ? 0 : this.job.order.length - this.job.index;
   }

   public String scanProgress() {
      ScanJob j = this.job;
      return j == null ? "idle" : "chunks " + j.index + "/" + j.order.length + " hits " + j.counter.hits;
   }

   /**
    * Запускает разовый скан вокруг игрока. null-аргументы = значения из настроек.
    * @return null при успехе или текст ошибки
    */
   public String startScan(Integer radiusArg, Integer minYArg, Integer maxYArg) {
      if (!this.isEnabled()) {
         return "модуль BaseFinder выключен (включите его или .bf enable)";
      } else if (mc.field_1687 != null && mc.field_1724 != null) {
         if (this.job != null) {
            return "скан уже идёт (" + this.scanProgress() + "), .bf scan stop";
         } else {
            this.store.syncContext(mc);
            ensureBlockSets();
            this.refreshBlacklist();
            int r = clamp(radiusArg != null ? radiusArg : this.radius.getValue().intValue(), 1, 32);
            int y0 = minYArg != null ? minYArg : this.minY.getValue().intValue();
            int y1 = maxYArg != null ? maxYArg : this.maxY.getValue().intValue();
            if (y0 > y1) {
               int t = y0;
               y0 = y1;
               y1 = t;
            }

            int cx = mc.field_1724.method_31477() >> 4;
            int cz = mc.field_1724.method_31479() >> 4;
            boolean st = this.scanStorage.getValue();
            boolean sp = this.scanSpawners.getValue();
            boolean rs = this.scanRedstone.getValue();
            if (!st && !sp && !rs) {
               return "все категории скана выключены в настройках";
            } else {
               ScanJob j = new ScanJob(spiral(cx, cz, r), r, y0, y1, st, sp, rs, cx, cz, this.scanHitLimit.getValue().intValue());
               this.job = j;
               ChatUtils.addChatMessage(
                  "§bBaseFinder §7scan started §8| §7center chunk §f" + cx + "," + cz + " §7radius §f" + r + " §7(" + j.order.length + " chunks) §7Y §f"
                     + y0 + ".." + y1 + " §7layers §f" + (st ? "storage " : "") + (sp ? "spawner " : "") + (rs ? "redstone" : "")
               );
               return null;
            }
         }
      } else {
         return "нет мира/игрока";
      }
   }

   public boolean stopScan() {
      if (this.job == null) {
         return false;
      } else {
         ScanJob j = this.job;
         this.job = null;
         ChatUtils.addChatMessage("§eBaseFinder: scan stopped §7at " + j.index + "/" + j.order.length + " chunks, hits " + j.counter.hits);
         this.persistSoon();
         return true;
      }
   }

   private static int clamp(int v, int lo, int hi) {
      return Math.max(lo, Math.min(hi, v));
   }

   private static long[] spiral(int cx, int cz, int r) {
      List<int[]> cells = new ArrayList<>((2 * r + 1) * (2 * r + 1));

      for (int dx = -r; dx <= r; dx++) {
         for (int dz = -r; dz <= r; dz++) {
            cells.add(new int[]{dx, dz});
         }
      }

      cells.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));
      long[] out = new long[cells.size()];

      for (int i = 0; i < out.length; i++) {
         out[i] = BaseFinderStore.chunkKey(cx + cells.get(i)[0], cz + cells.get(i)[1]);
      }

      return out;
   }

   private void stepScan(class_638 world) {
      ScanJob j = this.job;
      long deadline = System.nanoTime() + (long)(this.budgetMs.getValue() * 1000000.0F);
      int maxPerTick = clamp(this.chunksPerTick.getValue().intValue(), 1, 8);
      int done = 0;

      while (j.index < j.order.length && done < maxPerTick) {
         long key = j.order[j.index++];
         int cx = BaseFinderStore.keyChunkX(key);
         int cz = BaseFinderStore.keyChunkZ(key);
         int minDist = this.minSpawnDistance.getValue().intValue();
         if (minDist > 0 && BaseFinderStore.distSq((cx << 4) + 8, (cz << 4) + 8, 0, 0) < (long)minDist * (long)minDist) {
            j.skippedSpawn++;
         } else {
            BaseFinderStore.ChunkSummary s = this.scanChunk(world, cx, cz, j.minY, j.maxY, j.storage, j.spawners, j.redstone, j.counter, null);
            if (s == null) {
               j.unloaded++;
            } else {
               j.scanned++;
               if (s.storage() >= this.minStorage.getValue().intValue()) {
                  j.storageChunks++;
               }
            }
         }

         done++;
         if (System.nanoTime() > deadline) {
            break;
         }
      }

      if (j.counter.limitReached && !j.limitReported) {
         j.limitReported = true;
         ChatUtils.addChatMessage("§eBaseFinder: hit limit reached (" + j.counter.limit + ") §7— individual hits capped, chunk counters continue");
      }

      long now = System.currentTimeMillis();
      if (j.index >= j.order.length) {
         this.job = null;
         ChatUtils.addChatMessage(
            "§aBaseFinder §7scan done §8| §7chunks §f" + j.scanned + "§7/§f" + j.order.length + " §7(unloaded " + j.unloaded + ", near spawn "
               + j.skippedSpawn + ") §7hits §f" + j.counter.hits + " §7ignored(blacklist) §f" + j.counter.ignored + " §7chunks storage≥"
               + this.minStorage.getValue().intValue() + " §f" + j.storageChunks + " §7time §f" + (now - j.started) + "ms §8| §7.bf list / .bf list json"
         );
         if (mc.field_1724 != null) {
            this.store.enforceLimits(mc.field_1724.method_31477(), mc.field_1724.method_31479(),
               this.hitLimit.getValue().intValue(), this.chunkLimit.getValue().intValue(), MARK_LIMIT);
         }

         this.rebuildRenderCache();
         this.persistSoon();
      } else if (now - j.lastReport >= 2000L) {
         j.lastReport = now;
         ChatUtils.addChatMessage("§7BaseFinder chunks §f" + j.index + "/" + j.order.length + " §7hits §f" + j.counter.hits);
      }
   }

   /**
    * Сканирует один загруженный чанк: block entities (дёшево) + палитры секций для редстоуна.
    * @param blockCounts если не null — сюда пишутся счётчики block id (для .bf chunk)
    * @return сводка чанка или null, если чанк не загружен
    */
   public BaseFinderStore.ChunkSummary scanChunk(
      class_638 world, int cx, int cz, int minYv, int maxYv, boolean st, boolean sp, boolean rs, ScanCounter counter, Map<String, Integer> blockCounts
   ) {
      if (world != null && world.method_8393(cx, cz)) {
         class_2818 chunk = world.method_8497(cx, cz);
         if (chunk == null) {
            return null;
         } else {
            ensureBlockSets();
            if (this.blacklistCache.isEmpty()) {
               this.refreshBlacklist();
            }

            this.store.removeHitsInChunk(cx, cz);
            BaseFinderStore.ChunkSummary s = this.store.chunk(cx, cz);
            s.resetCounts();
            class_2339 m = new class_2339();
            if (st || sp) {
               for (class_2586 be : new ArrayList<>(chunk.method_12214().values())) {
                  if (be != null) {
                     class_2338 pos = be.method_11016();
                     if (pos != null) {
                        int x = pos.method_10263();
                        int y = pos.method_10264();
                        int z = pos.method_10260();
                        if (y >= minYv && y <= maxYv) {
                           class_2680 bs = be.method_11010();
                           class_2248 block = bs == null ? null : bs.method_26204();
                           if (sp && block != null && (block == spawnerBlock || block == trialSpawnerBlock)) {
                              s.spawners++;
                              this.addHit(counter, x, y, z, BaseFinderStore.HitType.SPAWNER, blockId(block), 1, blockCounts);
                           } else if (st) {
                              int kind = storageKind(be);
                              if (kind >= 0) {
                                 if (!this.blacklistCache.isEmpty()) {
                                    class_2680 below = world.method_8320(m.method_10103(x, y - 1, z));
                                    if (below != null && this.blacklistCache.contains(below.method_26204())) {
                                       s.ignored++;
                                       counter.ignored++;
                                       continue;
                                    }
                                 }

                                 switch (kind) {
                                    case K_CHEST:
                                       s.chests++;
                                       break;
                                    case K_BARREL:
                                       s.barrels++;
                                       break;
                                    case K_SHULKER:
                                       s.shulkers++;
                                       break;
                                    case K_ENDER:
                                       s.enderChests++;
                                       break;
                                    case K_FURNACE:
                                       s.furnaces++;
                                       break;
                                    case K_HOPPER:
                                       s.hoppers++;
                                       break;
                                    default:
                                       s.dispensers++;
                                 }

                                 this.addHit(counter, x, y, z, BaseFinderStore.HitType.STORAGE, blockId(block), kind == K_SHULKER ? 3 : 1, blockCounts);
                              }
                           }
                        }
                     }
                  }
               }
            }

            if (rs) {
               class_2826[] sections = chunk.method_12006();
               int bottomSection = world.method_32891();
               int baseX = cx << 4;
               int baseZ = cz << 4;

               for (int i = 0; i < sections.length; i++) {
                  class_2826 sec = sections[i];
                  if (sec != null && !sec.method_38292()) {
                     int baseY = bottomSection + i << 4;
                     if (baseY + 15 >= minYv && baseY <= maxYv && sec.method_19523(REDSTONE_PRED)) {
                        for (int ly = 0; ly < 16; ly++) {
                           int y = baseY + ly;
                           if (y >= minYv && y <= maxYv) {
                              for (int lz = 0; lz < 16; lz++) {
                                 for (int lx = 0; lx < 16; lx++) {
                                    class_2680 state = sec.method_12254(lx, ly, lz);
                                    if (state != null) {
                                       class_2248 b = state.method_26204();
                                       if (redstoneBlocks.contains(b)) {
                                          s.redstone++;
                                          this.addHit(counter, baseX + lx, y, baseZ + lz, BaseFinderStore.HitType.REDSTONE, blockId(b), 1, blockCounts);
                                       }
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }

            if (this.newChunks.getValue() && s.age != BaseFinderStore.ChunkAge.NEW) {
               String reason = this.oldGenReason(world, chunk);
               if (reason != null) {
                  s.age = BaseFinderStore.ChunkAge.OLD;
                  s.ageReason = reason;
               }
            }

            s.recomputeScore();
            s.lastScan = System.currentTimeMillis();
            this.store.addScanned(cx, cz);
            if (s.isEmpty() && s.ignored == 0) {
               this.store.removeChunk(cx, cz);
            }

            this.store.markDirty();
            return s;
         }
      } else {
         return null;
      }
   }

   private void addHit(ScanCounter counter, int x, int y, int z, BaseFinderStore.HitType type, String id, int weight, Map<String, Integer> blockCounts) {
      if (blockCounts != null) {
         blockCounts.merge(id, 1, Integer::sum);
      }

      if (counter.hits >= counter.limit) {
         counter.limitReached = true;
      } else {
         this.store.putHit(x, y, z, type, id, weight);
         counter.hits++;
      }
   }

   /**
    * Эвристика "старой генерации" по палитрам секций (подсказка для глаз, не вывод):
    * overworld — в секциях Y 0..127 нет блоков генерации 1.17+ (медная руда, туф, дрипстоун, кальцит...);
    * nether — нет блоков генерации 1.16+ (базальт, блэкстоун, нилий, древние обломки...).
    * @return причина или null, если признаков старой генерации нет / измерение не поддерживается
    */
   public String oldGenReason(class_638 world, class_2818 chunk) {
      ensureBlockSets();
      String dim = this.store.dimension() == null ? "" : this.store.dimension();
      final Set<class_2248> modern;
      if (dim.contains("overworld")) {
         modern = modernOverworld;
      } else {
         if (!dim.contains("nether")) {
            return null;
         }

         modern = modernNether;
      }

      class_2826[] sections = chunk.method_12006();
      int bottomSection = world.method_32891();
      int nonEmpty = 0;
      Predicate<class_2680> pred = stx -> stx != null && modern.contains(stx.method_26204());

      for (int i = 0; i < sections.length; i++) {
         class_2826 sec = sections[i];
         if (sec != null && !sec.method_38292()) {
            int baseY = bottomSection + i << 4;
            if (baseY >= 0 && baseY <= 112) {
               nonEmpty++;
               if (sec.method_19523(pred)) {
                  return null;
               }
            }
         }
      }

      return nonEmpty >= 3 ? (dim.contains("nether") ? "no 1.16+ nether blocks in palettes" : "no 1.17+ blocks in palettes y0..127") : null;
   }

   // =====================================================================================
   // passive sources (packets) — only buffering, processing in tick
   // =====================================================================================

   @EventHandler
   public void onPacket(EventPacket event) {
      if (event != null && !event.isSend()) {
         try {
            boolean updates = this.passive.getValue() || this.newChunks.getValue();
            Object packet = event.getPacket();
            if (updates && packet instanceof class_2626 bu) {
               class_2338 pos = bu.method_11309();
               if (pos != null) {
                  this.enqueueUpdate(pos.method_10263(), pos.method_10264(), pos.method_10260(), bu.method_11308());
               }
            } else if (updates && packet instanceof class_2637 du) {
               du.method_30621((pos, state) -> {
                  if (pos != null) {
                     this.enqueueUpdate(pos.method_10263(), pos.method_10264(), pos.method_10260(), state);
                  }
               });
            } else if (packet instanceof class_2672 cd && this.newChunks.getValue() && this.pendingChunkCount.get() < MAX_PENDING_CHUNKS) {
               this.pendingChunks.add(new PendingChunk(BaseFinderStore.chunkKey(cd.method_11523(), cd.method_11524())));
               this.pendingChunkCount.incrementAndGet();
            }
         } catch (Throwable var6) {
         }
      }
   }

   private void enqueueUpdate(int x, int y, int z, class_2680 state) {
      if (this.pendingUpdateCount.get() < MAX_PENDING_UPDATES) {
         this.pendingUpdates.add(new PendingUpdate(x, y, z, state, System.currentTimeMillis()));
         this.pendingUpdateCount.incrementAndGet();
      }
   }

   private void drainUpdates(class_638 world) {
      boolean passiveOn = this.passive.getValue();
      boolean newOn = this.newChunks.getValue();
      boolean pure = this.pureBlockUpdate.getValue();
      int yLimit = this.activityMaxY.getValue().intValue();
      long now = System.currentTimeMillis();
      int processed = 0;

      PendingUpdate u;
      while (processed++ < 2000 && (u = this.pendingUpdates.poll()) != null) {
         this.pendingUpdateCount.decrementAndGet();
         class_2680 state = u.state;
         if (state != null) {
            class_3610 fluid = state.method_26227();
            boolean hasFluid = fluid != null && !fluid.method_15769();
            if (newOn && hasFluid && !fluid.method_15771()) {
               long ck = BaseFinderStore.chunkKey(u.x >> 4, u.z >> 4);
               long loadedAt = this.chunkLoadTimes.get(ck);
               if (loadedAt > 0L && now - loadedAt < 10000L) {
                  BaseFinderStore.ChunkSummary s = this.store.chunk(u.x >> 4, u.z >> 4);
                  if (s.age != BaseFinderStore.ChunkAge.NEW) {
                     s.age = BaseFinderStore.ChunkAge.NEW;
                     s.ageReason = "flowing fluid right after chunk load";
                     this.store.markDirty();
                  }
               }
            }

            if (passiveOn && u.y <= yLimit && (pure || !hasFluid && !noiseBlocks.contains(state.method_26204()))) {
               this.store.addActivity(new BaseFinderStore.Activity(u.x, u.y, u.z, blockId(state.method_26204()), u.time));
            }
         }
      }
   }

   private void drainChunks(class_638 world) {
      long now = System.currentTimeMillis();
      int budget = 8;

      for (int i = 0; i < budget; i++) {
         PendingChunk pc = this.pendingChunks.poll();
         if (pc == null) {
            break;
         }

         this.pendingChunkCount.decrementAndGet();
         int cx = BaseFinderStore.keyChunkX(pc.key);
         int cz = BaseFinderStore.keyChunkZ(pc.key);
         if (!world.method_8393(cx, cz)) {
            if (++pc.attempts < 20) {
               this.pendingChunks.add(pc);
               this.pendingChunkCount.incrementAndGet();
            }
         } else {
            if (!this.chunkLoadTimes.containsKey(pc.key)) {
               this.chunkLoadTimes.put(pc.key, now);
            }

            class_2818 chunk = world.method_8497(cx, cz);
            if (chunk != null) {
               String reason = this.oldGenReason(world, chunk);
               if (reason != null) {
                  BaseFinderStore.ChunkSummary s = this.store.chunk(cx, cz);
                  if (s.age != BaseFinderStore.ChunkAge.NEW && s.age != BaseFinderStore.ChunkAge.OLD) {
                     s.age = BaseFinderStore.ChunkAge.OLD;
                     s.ageReason = reason;
                     this.store.markDirty();
                  }
               }
            }
         }
      }
   }

   private void pruneChunkLoadTimes() {
      long border = System.currentTimeMillis() - 30000L;
      this.chunkLoadTimes.long2LongEntrySet().removeIf(e -> e.getLongValue() < border);
   }

   // =====================================================================================
   // marks / target
   // =====================================================================================

   public void setTarget(int markId) {
      this.targetMarkId = markId;
   }

   public int getTarget() {
      return this.targetMarkId;
   }

   // =====================================================================================
   // render (only shows what is already known)
   // =====================================================================================

   private void rebuildRenderCache() {
      if (this.overlay.getValue() && mc.field_1724 != null && this.store.hasContext()) {
         double px = mc.field_1724.method_23317();
         double py = mc.field_1724.method_23318();
         double pz = mc.field_1724.method_23321();
         int rd = this.renderDistance.getValue().intValue();
         double rdSq = (double)rd * (double)rd;
         int limit = this.renderLimit.getValue().intValue();
         int yMax = this.maxY.getValue().intValue();
         List<RenderBox> out = new ArrayList<>();

         for (BaseFinderStore.Mark mk : this.store.marks()) {
            if (out.size() >= limit) {
               break;
            }

            if (sq(mk.x + 0.5 - px) + sq(mk.z + 0.5 - pz) <= rdSq) {
               out.add(new RenderBox(new class_238(mk.x - 0.05, mk.y - 0.05, mk.z - 0.05, mk.x + 1.05, mk.y + 1.05, mk.z + 1.05), this.colorMark.getValue()));
               out.add(new RenderBox(new class_238(mk.x + 0.45, mk.y + 1.05, mk.z + 0.45, mk.x + 0.55, mk.y + 4.0, mk.z + 0.55), this.colorMark.getValue()));
            }
         }

         int pcx = (int)Math.floor(px) >> 4;
         int pcz = (int)Math.floor(pz) >> 4;
         int cr = rd / 16 + 1;
         if (this.showBlocks.getValue()) {
            label:
            for (int cx = pcx - cr; cx <= pcx + cr; cx++) {
               for (int cz = pcz - cr; cz <= pcz + cr; cz++) {
                  Iterator<BaseFinderStore.Hit> it = this.store.hitsInChunk(cx, cz);

                  while (it.hasNext()) {
                     BaseFinderStore.Hit h = it.next();
                     if (h.y <= yMax && sq(h.x + 0.5 - px) + sq(h.z + 0.5 - pz) <= rdSq) {
                        if (out.size() >= limit) {
                           break label;
                        }

                        out.add(new RenderBox(new class_238(h.x + 0.2, h.y + 0.2, h.z + 0.2, h.x + 0.8, h.y + 0.8, h.z + 0.8), this.colorFor(h.type)));
                     }
                  }
               }
            }
         }

         if (this.showActivity.getValue() && this.passive.getValue()) {
            long border = System.currentTimeMillis() - 60000L;

            for (BaseFinderStore.Activity a : this.store.activity()) {
               if (out.size() >= limit) {
                  break;
               }

               if (a.time >= border && a.y <= yMax && sq(a.x + 0.5 - px) + sq(a.z + 0.5 - pz) <= rdSq) {
                  out.add(new RenderBox(new class_238(a.x + 0.3, a.y + 0.3, a.z + 0.3, a.x + 0.7, a.y + 0.7, a.z + 0.7), this.colorActivity.getValue()));
               }
            }
         }

         if (this.showChunks.getValue()) {
            int need = this.minStorage.getValue().intValue();
            double fy = Math.floor(py);

            for (BaseFinderStore.ChunkSummary s : this.store.chunks()) {
               if (out.size() >= limit) {
                  break;
               }

               int color;
               if (s.storage() >= need) {
                  color = this.colorStorage.getValue();
               } else if (s.age == BaseFinderStore.ChunkAge.NEW) {
                  color = this.colorNewChunk.getValue();
               } else {
                  if (s.spawners <= 0) {
                     continue;
                  }

                  color = this.colorSpawner.getValue();
               }

               double x0 = s.chunkX << 4;
               double z0 = s.chunkZ << 4;
               if (sq(x0 + 8.0 - px) + sq(z0 + 8.0 - pz) <= rdSq) {
                  out.add(new RenderBox(new class_238(x0, fy, z0, x0 + 16.0, fy + 0.05, z0 + 16.0), color));
               }
            }
         }

         this.renderCache = out;
      } else {
         this.renderCache = Collections.emptyList();
      }
   }

   private int colorFor(BaseFinderStore.HitType type) {
      if (type == null) {
         return this.colorStorage.getValue();
      } else {
         switch (type) {
            case REDSTONE:
               return this.colorRedstone.getValue();
            case SPAWNER:
               return this.colorSpawner.getValue();
            case ACTIVITY:
               return this.colorActivity.getValue();
            case NEW_CHUNK:
               return this.colorNewChunk.getValue();
            case MARK:
               return this.colorMark.getValue();
            default:
               return this.colorStorage.getValue();
         }
      }
   }

   private static double sq(double v) {
      return v * v;
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (this.overlay.getValue() && mc.field_1687 != null && mc.field_1724 != null && event != null && event.getMatrixStack() != null) {
         List<RenderBox> list = this.renderCache;
         BaseFinderStore.Mark target = this.tracer.getValue() && this.targetMarkId >= 0 ? this.store.findMark(String.valueOf(this.targetMarkId)) : null;
         if (!list.isEmpty() || target != null) {
            WorldRenderBatcher.begin(event.getMatrixStack());

            try {
               for (RenderBox b : list) {
                  WorldRenderBatcher.drawBox(b.box, b.color, 1.0F);
               }

               if (target != null && mc.field_1773 != null && mc.field_1773.method_19418() != null) {
                  class_243 cam = mc.field_1773.method_19418().method_71156();
                  Vector3fc fwd = mc.field_1773.method_19418().method_19335();
                  if (cam != null && fwd != null) {
                     class_243 from = cam.method_1031((double)fwd.x(), (double)fwd.y(), (double)fwd.z());
                     class_243 to = new class_243(target.x + 0.5, target.y + 0.5, target.z + 0.5);
                     WorldRenderBatcher.drawLineNoDepth(from, to, this.colorMark.getValue(), 1.5F);
                  }
               }
            } catch (Throwable var10) {
            } finally {
               WorldRenderBatcher.end();
            }
         }
      }
   }

   private void rebuildHud() {
      if (this.overlay.getValue() && this.hudMarks.getValue() && mc.field_1724 != null) {
         List<String> lines = new ArrayList<>();
         ScanJob j = this.job;
         if (j != null) {
            lines.add("§bBaseFinder §7scan §f" + j.index + "/" + j.order.length + " §7hits §f" + j.counter.hits);
         }

         double px = mc.field_1724.method_23317();
         double pz = mc.field_1724.method_23321();
         List<BaseFinderStore.Mark> marks = new ArrayList<>(this.store.marks());
         marks.sort((a, b) -> Double.compare(sq(a.x - px) + sq(a.z - pz), sq(b.x - px) + sq(b.z - pz)));

         for (int i = 0; i < Math.min(5, marks.size()); i++) {
            BaseFinderStore.Mark mk = marks.get(i);
            int dist = (int)Math.sqrt(sq(mk.x + 0.5 - px) + sq(mk.z + 0.5 - pz));
            String note = mk.note == null || mk.note.isEmpty() ? "" : " §8" + (mk.note.length() > 32 ? mk.note.substring(0, 32) + "…" : mk.note);
            lines.add((mk.id == this.targetMarkId ? "§a» " : "§a") + "#" + mk.id + " " + mk.name + " §7" + dist + "m " + direction(mk.x - px, mk.z - pz) + note);
         }

         this.hudLines = lines;
      } else {
         this.hudLines = Collections.emptyList();
      }
   }

   public static String direction(double dx, double dz) {
      double deg = Math.toDegrees(Math.atan2(dx, -dz));
      if (deg < 0.0) {
         deg += 360.0;
      }

      String[] names = new String[]{"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
      return names[(int)Math.round(deg / 45.0) % 8];
   }

   @EventHandler
   public void onDisplay(EventDisplay event) {
      List<String> lines = this.hudLines;
      if (!lines.isEmpty() && event != null && mc.field_1772 != null && mc.field_1755 == null) {
         try {
            class_332 ctx = event.getDrawContext();
            if (ctx != null) {
               int y = mc.method_22683().method_4502() / 3;

               for (String line : lines) {
                  ctx.method_25303(mc.field_1772, line, 4, y, -1);
                  y += 10;
               }
            }
         } catch (Throwable var6) {
         }
      }
   }

   @EventHandler
   public void onKey(EventKey event) {
      if (event != null) {
         int bind = this.scanBind.getValue();
         if (bind != -1 && event.getKey() == bind && mc.field_1755 == null) {
            long now = System.currentTimeMillis();
            if (now - this.lastBindPress >= 400L) {
               this.lastBindPress = now;
               String err = this.startScan(null, null, null);
               if (err != null) {
                  ChatUtils.addChatMessage("§cBaseFinder: " + err);
               }
            }
         }
      }
   }

   // =====================================================================================
   // types
   // =====================================================================================

   @Environment(EnvType.CLIENT)
   public static final class ScanCounter {
      public int hits;
      public final int limit;
      public boolean limitReached;
      public int ignored;

      public ScanCounter(int limit) {
         this.limit = Math.max(1, limit);
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class ScanJob {
      final long[] order;
      final int radius;
      final int minY;
      final int maxY;
      final boolean storage;
      final boolean spawners;
      final boolean redstone;
      final int centerCx;
      final int centerCz;
      final long started = System.currentTimeMillis();
      final ScanCounter counter;
      int index;
      int scanned;
      int unloaded;
      int skippedSpawn;
      int storageChunks;
      long lastReport = System.currentTimeMillis();
      boolean limitReported;

      ScanJob(long[] order, int radius, int minY, int maxY, boolean storage, boolean spawners, boolean redstone, int centerCx, int centerCz, int hitLimit) {
         this.order = order;
         this.radius = radius;
         this.minY = minY;
         this.maxY = maxY;
         this.storage = storage;
         this.spawners = spawners;
         this.redstone = redstone;
         this.centerCx = centerCx;
         this.centerCz = centerCz;
         this.counter = new ScanCounter(hitLimit);
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class PendingUpdate {
      final int x;
      final int y;
      final int z;
      final class_2680 state;
      final long time;

      PendingUpdate(int x, int y, int z, class_2680 state, long time) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.state = state;
         this.time = time;
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class PendingChunk {
      final long key;
      int attempts;

      PendingChunk(long key) {
         this.key = key;
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class RenderBox {
      final class_238 box;
      final int color;

      RenderBox(class_238 box, int color) {
         this.box = box;
         this.color = color;
      }
   }
}
