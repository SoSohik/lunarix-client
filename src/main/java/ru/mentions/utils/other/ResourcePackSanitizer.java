package ru.mentions.utils.other;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public final class ResourcePackSanitizer {
   private static final Logger LOGGER = LoggerFactory.getLogger("Lunarix/RPSanitizer");
   private static final Set<String> VERIFIED = new HashSet<>();
   private static final byte[] DEFAULT_MCMETA =
      "{\"pack\":{\"min_format\":69,\"max_format\":75,\"description\":\"Lunarix Resource Pack\"}}\n".getBytes(StandardCharsets.UTF_8);

   private ResourcePackSanitizer() {
   }

   public static synchronized void sanitize(Path rpDir) {
      if (rpDir == null || !Files.isDirectory(rpDir)) {
         return;
      }
      try (DirectoryStream<Path> stream = Files.newDirectoryStream(rpDir)) {
         for (Path entry : stream) {
            try {
               String name = entry.getFileName().toString();
               if (Files.isDirectory(entry)) {
                  sanitizeFolder(rpDir, entry);
               } else if (name.toLowerCase().endsWith(".zip")) {
                  sanitizeZip(entry);
               } else if ("pack.mcmeta".equalsIgnoreCase(name)) {
                  moveToBackup(rpDir, entry);
               }
            } catch (Exception ex) {
               LOGGER.warn("Failed to sanitize resource pack entry {}: {}", entry.getFileName(), ex.getMessage());
            }
         }
      } catch (Exception ex) {
         LOGGER.warn("Failed to scan resourcepacks dir: {}", ex.getMessage());
      }
   }

   private static void sanitizeFolder(Path rpDir, Path folder) throws IOException {
      Path meta = folder.resolve("pack.mcmeta");
      if (!Files.exists(meta)) {
         // Check for double-nested folder: folder/inner/pack.mcmeta
         Path singleSub = findSingleSubdir(folder);
         if (singleSub != null && Files.exists(singleSub.resolve("pack.mcmeta"))) {
            promoteSubdir(folder, singleSub);
         } else if (Files.isDirectory(folder.resolve("assets"))) {
            Files.write(meta, DEFAULT_MCMETA);
            LOGGER.info("Created missing pack.mcmeta in folder {}", folder.getFileName());
         } else {
            // Loose non-pack folder (e.g. "resources") breaks vanilla scanner; move to backup
            moveToBackup(rpDir, folder);
            return;
         }
      }

      if (Files.exists(meta)) {
         byte[] raw = Files.readAllBytes(meta);
         byte[] fixed = fixMcmetaBytes(raw);
         if (fixed != null) {
            Files.write(meta, fixed);
            LOGGER.info("Fixed pack.mcmeta (BOM/JSON) in folder {}", folder.getFileName());
         }
      }
   }

   private static void sanitizeZip(Path zipPath) {
      try {
         long mtime = Files.getLastModifiedTime(zipPath).toMillis();
         long size = Files.size(zipPath);
         String cacheKey = zipPath.getFileName() + ":" + mtime + ":" + size;
         if (VERIFIED.contains(cacheKey)) {
            return;
         }

         boolean needsRewrite = false;
         String stripPrefix = null;
         byte[] replacementMeta = null;

         try (ZipFile zf = new ZipFile(zipPath.toFile(), StandardCharsets.UTF_8)) {
            ZipEntry metaEntry = zf.getEntry("pack.mcmeta");
            if (metaEntry != null) {
               byte[] raw = readEntry(zf, metaEntry);
               byte[] fixed = fixMcmetaBytes(raw);
               if (fixed != null) {
                  needsRewrite = true;
                  replacementMeta = fixed;
               }
            } else {
               // Check if pack.mcmeta is nested inside a single root folder
               String candidatePrefix = null;
               boolean hasAssetsAtRoot = false;
               Enumeration<? extends ZipEntry> entries = zf.entries();
               while (entries.hasMoreElements()) {
                  String n = entries.nextElement().getName();
                  if (n.startsWith("assets/")) {
                     hasAssetsAtRoot = true;
                  }
                  int slash = n.indexOf('/');
                  if (slash > 0 && n.substring(slash + 1).equals("pack.mcmeta")) {
                     candidatePrefix = n.substring(0, slash + 1);
                     break;
                  }
               }
               if (candidatePrefix != null) {
                  needsRewrite = true;
                  stripPrefix = candidatePrefix;
                  ZipEntry nestedMeta = zf.getEntry(candidatePrefix + "pack.mcmeta");
                  if (nestedMeta != null) {
                     byte[] raw = readEntry(zf, nestedMeta);
                     byte[] fixed = fixMcmetaBytes(raw);
                     replacementMeta = fixed != null ? fixed : raw;
                  }
               } else if (hasAssetsAtRoot) {
                  needsRewrite = true;
                  replacementMeta = DEFAULT_MCMETA;
               }
            }
         }

         if (needsRewrite) {
            rewriteZip(zipPath, stripPrefix, replacementMeta);
            mtime = Files.getLastModifiedTime(zipPath).toMillis();
            size = Files.size(zipPath);
            cacheKey = zipPath.getFileName() + ":" + mtime + ":" + size;
            LOGGER.info("Sanitized resource pack zip {}", zipPath.getFileName());
         }

         VERIFIED.add(cacheKey);
      } catch (Exception ex) {
         LOGGER.warn("Could not sanitize zip {}: {}", zipPath.getFileName(), ex.getMessage());
      }
   }

   private static void rewriteZip(Path zipPath, String stripPrefix, byte[] replacementMeta) throws IOException {
      Path tmp = zipPath.resolveSibling(zipPath.getFileName() + ".tmp");
      Set<String> seen = new HashSet<>();
      try (ZipFile zf = new ZipFile(zipPath.toFile(), StandardCharsets.UTF_8);
           ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(tmp), StandardCharsets.UTF_8)) {
         if (replacementMeta != null) {
            zos.putNextEntry(new ZipEntry("pack.mcmeta"));
            zos.write(replacementMeta);
            zos.closeEntry();
            seen.add("pack.mcmeta");
         }
         Enumeration<? extends ZipEntry> en = zf.entries();
         byte[] buf = new byte[8192];
         while (en.hasMoreElements()) {
            ZipEntry e = en.nextElement();
            String name = e.getName();
            if (stripPrefix != null && name.startsWith(stripPrefix)) {
               name = name.substring(stripPrefix.length());
            }
            if (name.isEmpty() || !seen.add(name)) {
               continue;
            }
            ZipEntry out = new ZipEntry(name);
            zos.putNextEntry(out);
            if (!e.isDirectory()) {
               try (InputStream is = zf.getInputStream(e)) {
                  int r;
                  while ((r = is.read(buf)) != -1) {
                     zos.write(buf, 0, r);
                  }
               }
            }
            zos.closeEntry();
         }
      }
      Files.move(tmp, zipPath, StandardCopyOption.REPLACE_EXISTING);
   }

   private static byte[] readEntry(ZipFile zf, ZipEntry e) throws IOException {
      try (InputStream is = zf.getInputStream(e); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
         byte[] buf = new byte[4096];
         int r;
         while ((r = is.read(buf)) != -1) {
            baos.write(buf, 0, r);
         }
         return baos.toByteArray();
      }
   }

   /**
    * Returns null if already valid UTF-8 without BOM and valid JSON; otherwise returns fixed bytes.
    */
   private static byte[] fixMcmetaBytes(byte[] raw) {
      boolean hadBom = raw.length >= 3 && (raw[0] & 0xFF) == 0xEF && (raw[1] & 0xFF) == 0xBB && (raw[2] & 0xFF) == 0xBF;
      String text = new String(raw, hadBom ? 3 : 0, raw.length - (hadBom ? 3 : 0), StandardCharsets.UTF_8);

      if (isValidJson(text)) {
         String normalized = normalizePackFormats(text);
         return hadBom || !normalized.equals(text) ? normalized.getBytes(StandardCharsets.UTF_8) : null;
      }

      // Try trimming trailing garbage after last '}' and escaping raw newlines inside strings
      String repaired = repairJson(text);
      if (isValidJson(repaired)) {
         return normalizePackFormats(repaired).getBytes(StandardCharsets.UTF_8);
      }

      return DEFAULT_MCMETA;
   }

   /**
    * Since MC 1.21.9 pack.mcmeta declares compatibility via min_format/max_format.
    * Packs carrying only a legacy pack_format (or supported_formats) are reported as
    * broken/incompatible and get stripped from options.txt on the next launch, so the
    * format fields are rewritten to the range this client supports.
    */
   private static String normalizePackFormats(String json) {
      try {
         JsonObject root = JsonParser.parseString(json).getAsJsonObject();
         JsonObject pack = root.getAsJsonObject("pack");
         if (pack == null) {
            return json;
         }
         if (pack.has("min_format") && pack.has("max_format")) {
            return json;
         }
         pack.remove("pack_format");
         pack.remove("supported_formats");
         pack.addProperty("min_format", 69);
         pack.addProperty("max_format", 75);
         return root.toString();
      } catch (Exception ex) {
         return json;
      }
   }

   private static boolean isValidJson(String s) {
      try {
         return JsonParser.parseString(s).isJsonObject();
      } catch (Exception ex) {
         return false;
      }
   }

   private static String repairJson(String s) {
      int lastBrace = s.lastIndexOf('}');
      if (lastBrace >= 0) {
         s = s.substring(0, lastBrace + 1);
      }
      StringBuilder out = new StringBuilder(s.length());
      boolean inStr = false;
      boolean esc = false;
      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (esc) {
            out.append(c);
            esc = false;
            continue;
         }
         if (c == '\\') {
            out.append(c);
            esc = true;
            continue;
         }
         if (c == '"') {
            inStr = !inStr;
            out.append(c);
            continue;
         }
         if (inStr && c == '\n') {
            out.append("\\n");
            continue;
         }
         if (inStr && c == '\r') {
            continue;
         }
         out.append(c);
      }
      return out.toString();
   }

   private static Path findSingleSubdir(Path folder) throws IOException {
      List<Path> children = new ArrayList<>();
      try (DirectoryStream<Path> ds = Files.newDirectoryStream(folder)) {
         for (Path p : ds) children.add(p);
      }
      return children.size() == 1 && Files.isDirectory(children.get(0)) ? children.get(0) : null;
   }

   private static void promoteSubdir(Path parent, Path sub) throws IOException {
      try (DirectoryStream<Path> ds = Files.newDirectoryStream(sub)) {
         for (Path p : ds) {
            Files.move(p, parent.resolve(p.getFileName()), StandardCopyOption.REPLACE_EXISTING);
         }
      }
      Files.deleteIfExists(sub);
      LOGGER.info("Flattened double-nested resource pack folder {}", parent.getFileName());
   }

   private static void moveToBackup(Path rpDir, Path entry) throws IOException {
      Path backupDir = rpDir.resolveSibling("resources_backup");
      Files.createDirectories(backupDir);
      Path target = backupDir.resolve(entry.getFileName());
      if (Files.exists(target)) {
         target = backupDir.resolve(entry.getFileName() + "_" + System.currentTimeMillis());
      }
      Files.move(entry, target);
      LOGGER.info("Moved invalid root entry {} out of resourcepacks/", entry.getFileName());
   }
}
