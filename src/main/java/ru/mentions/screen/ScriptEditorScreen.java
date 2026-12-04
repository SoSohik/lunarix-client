package ru.mentions.screen;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_437;
import org.lwjgl.glfw.GLFW;
import ru.mentions.utils.colors.ColorUtil;
import ru.mentions.utils.render.RenderUtil;
import ru.mentions.utils.render.font.Fonts;
import ru.mentions.utils.script.ScriptManager;
import ru.mentions.utils.script.ScriptRuntime;

@Environment(EnvType.CLIENT)
public class ScriptEditorScreen extends class_437 {
   private static final float LINE_H = 11.5F;
   private static final float FONT_SIZE = 8.0F;
   private static final float TITLE_H = 26.0F;
   private static final float TAB_H = 22.0F;
   private static final float TOOL_H = 26.0F;
   private static final float STATUS_H = 22.0F;
   private static final float GUTTER_W = 40.0F;
   private static final float MIN_W = 560.0F;
   private static final float MIN_H = 380.0F;

   private static int savedWinX = -1;
   private static int savedWinY = -1;
   private static int savedWinW = -1;
   private static int savedWinH = -1;

   private final class_437 parent;
   private int winX;
   private int winY;
   private int winW;
   private int winH;
   private final List<ScriptEditorScreen.Tab> tabs = new ArrayList<>();
   private int activeTab;
   private final Deque<ScriptEditorScreen.ClosedDoc> closedDocs = new ArrayDeque<>();
   private final List<ScriptEditorScreen.Hit> hits = new ArrayList<>();
   private final AiAgentPanel aiPanel = new AiAgentPanel();
   private int scrollLine;
   private boolean selecting;
   private boolean dragging;
   private boolean resizing;
   private int dragOffX;
   private int dragOffY;
   private float lastMouseX;
   private float lastMouseY;
   private String status = "";
   private int statusColor = -10128756;
   private long statusUntil;

   public ScriptEditorScreen(class_437 parent) {
      this(parent, null);
   }

   public ScriptEditorScreen(class_437 parent, String openScript) {
      super(class_2561.method_43470("Lunarix Scripts"));
      this.parent = parent;
      if (openScript != null && !openScript.isBlank()) {
         this.openFileTab(openScript);
      }
   }

   @Override
   protected void method_25426() {
      if (savedWinW > 0 && savedWinH > 0) {
         this.winW = Math.min(savedWinW, this.field_22789 - 16);
         this.winH = Math.min(savedWinH, this.field_22790 - 16);
         this.winX = Math.max(8, Math.min(savedWinX, this.field_22789 - this.winW - 8));
         this.winY = Math.max(8, Math.min(savedWinY, this.field_22790 - this.winH - 8));
      } else {
         this.winW = Math.min(this.field_22789 - 24, 1060);
         this.winH = Math.min(this.field_22790 - 24, 700);
         this.winX = (this.field_22789 - this.winW) / 2;
         this.winY = Math.max(8, (this.field_22790 - this.winH) / 2 - 10);
      }

      if (this.tabs.isEmpty()) {
         this.newTab();
      }
   }

   public static void open(class_437 parent) {
      class_310.method_1551().method_1507(new ScriptEditorScreen(parent));
   }

   public static void openScript(class_437 parent, String name) {
      class_310.method_1551().method_1507(new ScriptEditorScreen(parent, name));
   }

   private ScriptEditorScreen.Tab tab() {
      return this.tabs.get(this.activeTab);
   }

   private void newTab() {
      String base = "script";
      int i = 1;
      while (this.findTab(base + i) != null) {
         i++;
      }

      ScriptEditorScreen.Tab t = new ScriptEditorScreen.Tab();
      t.name = base + i;
      t.content.append("// Lunarix script\n// lx.log('hello')\n// enable('Speed') / disable('Speed') / toggle('Speed')\n// onTick / onEnable / onDisable functions run automatically\n\n");
      t.refresh();
      this.tabs.add(t);
      this.activeTab = this.tabs.size() - 1;
      this.scrollLine = 0;
   }

   private ScriptEditorScreen.Tab findTab(String name) {
      for (ScriptEditorScreen.Tab t : this.tabs) {
         if (t.name.equalsIgnoreCase(name)) {
            return t;
         }
      }

      return null;
   }

   private void openFileTab(String name) {
      ScriptEditorScreen.Tab existing = this.findTab(name);
      if (existing != null) {
         this.activeTab = this.tabs.indexOf(existing);
         return;
      }

      ScriptEditorScreen.Tab t = new ScriptEditorScreen.Tab();
      t.name = name;
      t.file = ScriptManager.INSTANCE.dir() == null ? null : ScriptManager.INSTANCE.dir().resolve(name + ".js");
      t.content.append(ScriptManager.INSTANCE.readScript(name));
      t.refresh();
      this.tabs.add(t);
      this.activeTab = this.tabs.size() - 1;
   }

   private void closeTab(int index) {
      if (index < 0 || index >= this.tabs.size()) {
         return;
      }

      ScriptEditorScreen.Tab t = this.tabs.remove(index);
      this.closedDocs.push(new ScriptEditorScreen.ClosedDoc(t.name, t.file, t.content.toString()));
      if (t.file != null) {
         ScriptManager.INSTANCE.deleteScript(t.name);
         if (ScriptManager.INSTANCE.isRunning(t.name)) {
            ScriptManager.INSTANCE.disable(t.name);
         }
      }

      if (this.tabs.isEmpty()) {
         this.newTab();
      } else {
         this.activeTab = Math.min(index, this.tabs.size() - 1);
      }
   }

   private void undoClosed() {
      ScriptEditorScreen.ClosedDoc doc = this.closedDocs.poll();
      if (doc == null) {
         this.setStatus("No closed tabs to restore", -10128756);
         return;
      }

      ScriptEditorScreen.Tab t = new ScriptEditorScreen.Tab();
      t.name = doc.name;
      t.file = doc.file;
      t.content.append(doc.content);
      t.refresh();
      if (doc.file != null) {
         ScriptManager.INSTANCE.writeScript(doc.name, doc.content);
         t.dirty = false;
      } else {
         t.dirty = true;
      }

      this.tabs.add(t);
      this.activeTab = this.tabs.size() - 1;
      this.setStatus("Restored tab: " + doc.name, -10128756);
   }

   private void saveActive() {
      ScriptEditorScreen.Tab t = this.tab();
      String safe = t.name.replaceAll("[^\\w\\-\\.]", "_");
      if (!safe.toLowerCase().endsWith(".js")) {
         safe = safe + ".js";
      }

      String base = safe.substring(0, safe.length() - 3);
      if (ScriptManager.INSTANCE.writeScript(base, t.content.toString())) {
         t.name = base;
         t.file = ScriptManager.INSTANCE.dir() == null ? null : ScriptManager.INSTANCE.dir().resolve(safe);
         t.dirty = false;
         this.setStatus("Saved: " + safe, -16733936);
      }
   }

   private void checkActive() {
      ScriptEditorScreen.Tab t = this.tab();
      String error = ScriptRuntime.validate(t.content.toString());
      if (error == null) {
         this.setStatus("OK - script is valid (onTick/onEnable/onDisable will run)", -16733936);
      } else {
         this.setStatus("Error: " + error, -5636096);
      }
   }

   private void openFolder() {
      Path dir = ScriptManager.INSTANCE.dir();
      if (dir == null) {
         return;
      }

      try {
         Files.createDirectories(dir);
         if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().open(dir.toFile());
         } else {
            new ProcessBuilder("explorer", dir.toString()).start();
         }
      } catch (IOException ignored) {
      }
   }

   private void setStatus(String text, int color) {
      this.status = text;
      this.statusColor = color;
      this.statusUntil = System.currentTimeMillis() + 5000L;
   }

   private int editorX() {
      return this.winX + (int)GUTTER_W + 8;
   }

   private int editorY() {
      return this.winY + (int)TITLE_H + (int)TAB_H + (int)TOOL_H + 10;
   }

   private int editorW() {
      return this.winW - (int)GUTTER_W - 16;
   }

   private int editorH() {
      return this.winH - (int)TITLE_H - (int)TAB_H - (int)TOOL_H - (int)STATUS_H - 22;
   }

   private int visibleLines() {
      return Math.max(1, this.editorH() / (int)LINE_H);
   }

   private void ensureCursorVisible(ScriptEditorScreen.Tab t) {
      int[] lc = t.lineCol(t.cursor);
      if (lc[0] < this.scrollLine) {
         this.scrollLine = lc[0];
      }

      if (lc[0] >= this.scrollLine + this.visibleLines()) {
         this.scrollLine = lc[0] - this.visibleLines() + 1;
      }

      this.scrollLine = Math.max(0, Math.min(this.scrollLine, Math.max(0, t.lines.length - 1)));
   }

   private void pushUndo(ScriptEditorScreen.Tab t) {
      t.undo.push(new ScriptEditorScreen.Snap(t.content.toString(), t.cursor, t.anchor));
      if (t.undo.size() > 200) {
         t.undo.removeLast();
      }

      t.redo.clear();
   }

   private void undoText(ScriptEditorScreen.Tab t) {
      ScriptEditorScreen.Snap snap = t.undo.poll();
      if (snap == null) {
         return;
      }

      t.redo.push(new ScriptEditorScreen.Snap(t.content.toString(), t.cursor, t.anchor));
      t.content.setLength(0);
      t.content.append(snap.content);
      t.cursor = Math.min(snap.cursor, t.content.length());
      t.anchor = snap.anchor;
      t.refresh();
      t.dirty = true;
   }

   private void redoText(ScriptEditorScreen.Tab t) {
      ScriptEditorScreen.Snap snap = t.redo.poll();
      if (snap == null) {
         return;
      }

      t.undo.push(new ScriptEditorScreen.Snap(t.content.toString(), t.cursor, t.anchor));
      t.content.setLength(0);
      t.content.append(snap.content);
      t.cursor = Math.min(snap.cursor, t.content.length());
      t.anchor = snap.anchor;
      t.refresh();
      t.dirty = true;
   }

   private void deleteSelection(ScriptEditorScreen.Tab t) {
      if (!t.hasSelection()) {
         return;
      }

      int from = Math.min(t.cursor, t.anchor);
      int to = Math.max(t.cursor, t.anchor);
      t.content.delete(from, to);
      t.cursor = from;
      t.anchor = -1;
      t.refresh();
      t.dirty = true;
   }

   private void insertText(String text) {
      ScriptEditorScreen.Tab t = this.tab();
      this.pushUndo(t);
      if (t.hasSelection()) {
         this.deleteSelection(t);
      }

      t.content.insert(t.cursor, text);
      t.cursor += text.length();
      t.anchor = -1;
      t.refresh();
      t.dirty = true;
      this.ensureCursorVisible(t);
   }

   private void insertNewline() {
      ScriptEditorScreen.Tab t = this.tab();
      int[] lc = t.lineCol(t.cursor);
      String line = t.lines[Math.min(lc[0], t.lines.length - 1)];
      String indent = line.substring(0, Math.min(lc[1], line.length())).replaceAll("[^ \\t].*$", "");
      this.insertText("\n" + indent);
   }

   private void backspace() {
      ScriptEditorScreen.Tab t = this.tab();
      this.pushUndo(t);
      if (t.hasSelection()) {
         this.deleteSelection(t);
      } else if (t.cursor > 0) {
         int from = t.content.offsetByCodePoints(t.cursor, -1);
         t.content.delete(from, t.cursor);
         t.cursor = from;
         t.refresh();
         t.dirty = true;
      }
   }

   private void deleteForward() {
      ScriptEditorScreen.Tab t = this.tab();
      this.pushUndo(t);
      if (t.hasSelection()) {
         this.deleteSelection(t);
      } else if (t.cursor < t.content.length()) {
         int to = t.content.offsetByCodePoints(t.cursor, 1);
         t.content.delete(t.cursor, to);
         t.refresh();
         t.dirty = true;
      }
   }

   private void moveCursor(int key, boolean shift) {
      ScriptEditorScreen.Tab t = this.tab();
      if (shift && t.anchor < 0) {
         t.anchor = t.cursor;
      } else if (!shift) {
         t.anchor = -1;
      }

      int[] lc = t.lineCol(t.cursor);
      switch (key) {
         case 263 -> t.cursor = t.offset(lc[0], Math.max(0, lc[1] - 1));
         case 262 -> t.cursor = t.offset(lc[0], Math.min(t.lines[lc[0]].length(), lc[1] + 1));
         case 268 -> t.cursor = t.offset(lc[0], 0);
         case 269 -> t.cursor = t.offset(lc[0], t.lines[lc[0]].length());
         case 264 -> t.cursor = t.offset(Math.min(t.lines.length - 1, lc[0] + 1), lc[1]);
         case 265 -> t.cursor = t.offset(Math.max(0, lc[0] - 1), lc[1]);
         case 266 -> t.cursor = t.offset(Math.max(0, lc[0] - this.visibleLines()), lc[1]);
         case 267 -> t.cursor = t.offset(Math.min(t.lines.length - 1, lc[0] + this.visibleLines()), lc[1]);
         default -> {
         }
      }

      t.cursor = Math.max(0, Math.min(t.cursor, t.content.length()));
      this.ensureCursorVisible(t);
   }

   private void selectAll() {
      ScriptEditorScreen.Tab t = this.tab();
      t.anchor = 0;
      t.cursor = t.content.length();
      this.ensureCursorVisible(t);
   }

   private String selectedText() {
      ScriptEditorScreen.Tab t = this.tab();
      if (!t.hasSelection()) {
         return "";
      }

      return t.content.substring(Math.min(t.cursor, t.anchor), Math.max(t.cursor, t.anchor));
   }

   private void copySelection() {
      String text = this.selectedText();
      if (!text.isEmpty()) {
         GLFW.glfwSetClipboardString(class_310.method_1551().method_22683().method_4490(), text);
      }
   }

   private void cutSelection() {
      String text = this.selectedText();
      if (!text.isEmpty()) {
         GLFW.glfwSetClipboardString(class_310.method_1551().method_22683().method_4490(), text);
         ScriptEditorScreen.Tab t = this.tab();
         this.pushUndo(t);
         this.deleteSelection(t);
         t.dirty = true;
      }
   }

   private void pasteClipboard() {
      String clip = GLFW.glfwGetClipboardString(class_310.method_1551().method_22683().method_4490());
      if (clip != null && !clip.isEmpty()) {
         this.insertText(clip);
      }
   }

   private boolean ctrlDown() {
      long window = class_310.method_1551().method_22683().method_4490();
      return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
   }

   private boolean resizeHotspot(float mx, float my) {
      return mx >= this.winX + this.winW - 18 && mx <= this.winX + this.winW && my >= this.winY + this.winH - 18 && my <= this.winY + this.winH;
   }

   @Override
   public boolean method_25402(class_11909 click, boolean doubled) {
      float mx = (float)click.comp_4798();
      float my = (float)click.comp_4799();
      if (this.aiPanel.mouseClicked(mx, my, click.method_74245(), 1.0F)) {
         return true;
      }
      if (click.method_74245() == 0) {
         for (int hi = this.hits.size() - 1; hi >= 0; hi--) {
            ScriptEditorScreen.Hit hit = this.hits.get(hi);
            if (hit.contains(mx, my)) {
               hit.action.run();
               return true;
            }
         }

         if (this.resizeHotspot(mx, my)) {
            this.resizing = true;
            return true;
         }

         if (mx >= this.winX && mx <= this.winX + this.winW && my >= this.winY && my <= this.winY + TITLE_H) {
            this.dragging = true;
            this.dragOffX = (int)mx - this.winX;
            this.dragOffY = (int)my - this.winY;
            return true;
         }

         if (mx >= this.winX && mx <= this.winX + this.winW && my >= this.editorY() && my <= this.editorY() + this.editorH()) {
            ScriptEditorScreen.Tab t = this.tab();
            int line = this.scrollLine + Math.max(0, (int)((my - this.editorY()) / LINE_H));
            line = Math.min(line, t.lines.length - 1);
            int col = this.colAt(t.lines[line], mx - this.editorX());
            t.cursor = t.offset(line, col);
            t.anchor = t.cursor;
            this.selecting = true;
            this.ensureCursorVisible(t);
            return true;
         }

         if (mx >= this.winX && mx <= this.winX + this.winW && my >= this.winY && my <= this.winY + this.winH) {
            return true;
         }
      } else if (click.method_74245() == 1 && mx >= this.editorX() && mx <= this.editorX() + this.editorW() && my >= this.editorY() && my <= this.editorY() + this.editorH()) {
         this.pasteClipboard();
         return true;
      }

      return super.method_25402(click, doubled);
   }

   @Override
   public boolean method_25403(class_11909 click, double deltaX, double deltaY) {
      float mx = (float)click.comp_4798();
      float my = (float)click.comp_4799();
      if (this.aiPanel.mouseDragged(mx, my, 1.0F, this.field_22789, this.field_22790)) {
         return true;
      }
      if (this.resizing) {
         int maxW = this.field_22789 - this.winX - 8;
         int maxH = this.field_22790 - this.winY - 8;
         this.winW = Math.max((int)MIN_W, Math.min((int)mx - this.winX, maxW));
         this.winH = Math.max((int)MIN_H, Math.min((int)my - this.winY, maxH));
         return true;
      }

      if (this.dragging) {
         this.winX = Math.max(4, Math.min(this.field_22789 - this.winW - 4, (int)mx - this.dragOffX));
         this.winY = Math.max(4, Math.min(this.field_22790 - this.winH - 4, (int)my - this.dragOffY));
         return true;
      }

      if (this.selecting) {
         ScriptEditorScreen.Tab t = this.tab();
         int line = this.scrollLine + Math.max(0, (int)((my - this.editorY()) / LINE_H));
         line = Math.min(line, t.lines.length - 1);
         int col = this.colAt(t.lines[line], mx - this.editorX());
         t.cursor = t.offset(line, col);
         this.ensureCursorVisible(t);
         return true;
      }

      return super.method_25403(click, deltaX, deltaY);
   }

   @Override
   public boolean method_25406(class_11909 click) {
      this.aiPanel.mouseReleased();
      this.selecting = false;
      this.dragging = false;
      this.resizing = false;
      return super.method_25406(click);
   }

   @Override
   public boolean method_25401(double mouseXRaw, double mouseYRaw, double horizontalAmount, double verticalAmount) {
      if (this.aiPanel.mouseScrolled((float)mouseXRaw, (float)mouseYRaw, verticalAmount, 1.0F)) {
         return true;
      }
      if (mouseXRaw >= this.winX && mouseXRaw <= this.winX + this.winW && mouseYRaw >= this.editorY() && mouseYRaw <= this.editorY() + this.editorH()) {
         this.scrollLine -= (int)Math.signum(verticalAmount) * 3;
         ScriptEditorScreen.Tab t = this.tab();
         this.scrollLine = Math.max(0, Math.min(this.scrollLine, Math.max(0, t.lines.length - 1)));
         return true;
      }

      return super.method_25401(mouseXRaw, mouseYRaw, horizontalAmount, verticalAmount);
   }

   @Override
   public boolean method_25404(class_11908 input) {
      if (this.aiPanel.keyPressed(input)) {
         return true;
      }
      int key = input.comp_4795();
      boolean ctrl = this.ctrlDown();
      if (key == 256) {
         class_310.method_1551().method_1507(this.parent);
         return true;
      }

      if (ctrl) {
         switch (key) {
            case 83 -> {
               this.saveActive();
               return true;
            }
            case 90 -> {
               this.undoText(this.tab());
               return true;
            }
            case 89 -> {
               this.redoText(this.tab());
               return true;
            }
            case 65 -> {
               this.selectAll();
               return true;
            }
            case 67 -> {
               this.copySelection();
               return true;
            }
            case 88 -> {
               this.cutSelection();
               return true;
            }
            case 86 -> {
               this.pasteClipboard();
               return true;
            }
            default -> {
            }
         }
      }

      switch (key) {
         case 257 -> {
            this.insertNewline();
            return true;
         }
         case 258 -> {
            this.insertText("  ");
            return true;
         }
         case 259 -> {
            this.backspace();
            return true;
         }
         case 261 -> {
            this.deleteForward();
            return true;
         }
         case 263, 262, 264, 265, 266, 267, 268, 269 -> {
            boolean shift = GLFW.glfwGetKey(class_310.method_1551().method_22683().method_4490(), GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
               || GLFW.glfwGetKey(class_310.method_1551().method_22683().method_4490(), GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
            this.moveCursor(key, shift);
            return true;
         }
         default -> {
         }
      }

      return super.method_25404(input);
   }

   @Override
   public boolean method_25400(class_11905 input) {
      if (this.aiPanel.charTyped(input)) {
         return true;
      }
      if (input.method_74227()) {
         String text = input.method_74226();
         if (text != null && !text.isEmpty()) {
            this.insertText(text);
            return true;
         }
      }

      return super.method_25400(input);
   }

   private int colAt(String line, float x) {
      if (x <= 0.0F) {
         return 0;
      }

      float prev = 0.0F;
      for (int i = 0; i < line.length(); i++) {
         float w = Fonts.sf_regular.getWidth(line.substring(0, i + 1), FONT_SIZE);
         if (w - prev > 0.0F && x < prev + (w - prev) / 2.0F) {
            return i;
         }

         prev = w;
      }

      return line.length();
   }

   private boolean mouseIn(float x, float y, float w, float h) {
      return this.lastMouseX >= x && this.lastMouseX <= x + w && this.lastMouseY >= y && this.lastMouseY <= y + h;
   }

   private void button(float x, float y, float w, float h, String label, boolean enabled, Runnable action) {
      boolean hov = enabled && this.mouseIn(x, y, w, h);
      int accent = ColorUtil.client();
      RenderUtil.Render2D.rect(x, y, w, h, ColorUtil.getColor(enabled ? (hov ? 48 : 30) : 18, 1.0F), 6.0F);
      RenderUtil.Render2D.outline(x, y, w, h, 0.6F, ColorUtil.replAlpha(accent, enabled ? (hov ? 0.85F : 0.35F) : 0.12F), 6.0F);
      Fonts.sf_medium.drawCentered(label, x + w / 2.0F, y + (h - 7.0F) / 2.0F, 6.5F, ColorUtil.getColor(enabled ? (hov ? 255 : 215) : 90, 1.0F));
      if (enabled) {
         this.hits.add(new ScriptEditorScreen.Hit(x, y, w, h, action));
      }
   }

   private void toolbar() {
      float by = this.winY + TITLE_H + TAB_H + 4;
      float avail = this.winW - 16;
      String[][] specs = {
         {"+ New", "new"},
         {"Save", "save"},
         {"Check", "check"},
         {"Undo", "undo"},
         {"Dir", "dir"},
         {"Close", "close"},
         {"AI Agent", "ai"}
      };
      boolean[] enabled = {true, true, true, !this.closedDocs.isEmpty(), true, this.tabs.size() > 1, true};
      int n = specs.length;
      int gap = 6;
      float totalText = 0.0F;
      float[] widths = new float[n];
      for (int i = 0; i < n; i++) {
         widths[i] = Fonts.sf_medium.getWidth(specs[i][0], 6.5F) + 18.0F;
         totalText += widths[i];
      }

      float scale = Math.min(1.0F, (avail - gap * (n - 1)) / Math.max(1.0F, totalText));
      float x = this.winX + 8;
      for (int i = 0; i < n; i++) {
         float w = Math.max(34.0F, widths[i] * scale);
         Runnable action = switch (specs[i][1]) {
            case "new" -> this::newTab;
            case "save" -> this::saveActive;
            case "check" -> this::checkActive;
            case "undo" -> this::undoClosed;
            case "dir" -> this::openFolder;
            case "ai" -> () -> this.aiPanel.toggle(this.winX + this.winW - 220.0F, this.winY + TITLE_H + TAB_H + TOOL_H + 4.0F, 200.0F, 1.0F, this.field_22789);
            default -> () -> this.closeTab(this.activeTab);
         };
         this.button(x, by, w, TOOL_H - 8, specs[i][0], enabled[i], action);
         x += w + gap;
      }

      String hint = "Ctrl+S save  Ctrl+Z undo  Ctrl+Y redo";
      float hw = Fonts.sf_regular.getWidth(hint, 6.0F);
      if (x + hw + 12 < this.winX + this.winW - 8) {
         Fonts.sf_regular.draw(hint, this.winX + this.winW - hw - 12, by + 5, 6.0F, ColorUtil.getColor(110, 1.0F));
      }
   }

   private void drawTabs(float mouseX, float mouseY) {
      float ty = this.winY + TITLE_H + 2;
      float th = TAB_H - 6;
      float tx = this.winX + 8;
      float maxX = this.winX + this.winW - 40;
      for (int i = 0; i < this.tabs.size(); i++) {
         ScriptEditorScreen.Tab t = this.tabs.get(i);
         boolean active = i == this.activeTab;
         String label = (t.dirty ? "* " : "") + t.name + ".js";
         float tw = Fonts.sf_medium.getWidth(label, 7.0F) + 30.0F;
         if (tx + tw > maxX && i > 0) {
            break;
         }

         tw = Math.min(tw, maxX - tx);
         boolean hov = mouseX >= tx && mouseX <= tx + tw && mouseY >= ty && mouseY <= ty + th;
         if (active) {
            RenderUtil.Render2D.rect(tx, ty, tw, th, ColorUtil.getColor(44, 48, 62, 255), 6.0F);
            RenderUtil.Render2D.rect(tx + 4, ty + th - 2, tw - 8, 2.0F, ColorUtil.replAlpha(ColorUtil.client(), 0.9F), 1.0F);
         } else {
            RenderUtil.Render2D.rect(tx, ty, tw, th, ColorUtil.getColor(hov ? 34 : 22, 1.0F), 6.0F);
         }

         RenderUtil.Render2D.outline(tx, ty, tw, th, 0.6F, ColorUtil.replAlpha(ColorUtil.client(), active ? 0.55F : (hov ? 0.35F : 0.14F)), 6.0F);
         Fonts.sf_medium.draw(label, tx + 8, ty + (th - 7.0F) / 2.0F, 7.0F, ColorUtil.getColor(active ? 255 : 185, 1.0F));
         float closeX = tx + tw - 17;
         boolean closeHov = mouseX >= closeX && mouseX <= closeX + 12 && mouseY >= ty + 2 && mouseY <= ty + th - 2;
         Fonts.sf_medium.draw("x", closeX + 4, ty + (th - 7.0F) / 2.0F, 7.0F, ColorUtil.getColor(closeHov ? 255 : 125, 1.0F));
         final int idx = i;
         this.hits.add(new ScriptEditorScreen.Hit(tx, ty, tw, th, () -> this.activeTab = idx));
         this.hits.add(new ScriptEditorScreen.Hit(closeX, ty + 1, 14, th - 2, () -> this.closeTab(idx)));
         tx += tw + 4;
      }

      float plusX = this.winX + this.winW - 34;
      boolean plusHov = mouseX >= plusX && mouseX <= plusX + 26 && mouseY >= ty && mouseY <= ty + th;
      RenderUtil.Render2D.rect(plusX, ty, 26, th, ColorUtil.getColor(plusHov ? 44 : 26, 1.0F), 6.0F);
      RenderUtil.Render2D.outline(plusX, ty, 26, th, 0.6F, ColorUtil.replAlpha(ColorUtil.client(), plusHov ? 0.7F : 0.25F), 6.0F);
      Fonts.sf_bold.drawCentered("+", plusX + 13, ty + (th - 8.0F) / 2.0F, 8.0F, ColorUtil.getColor(230, 1.0F));
      this.hits.add(new ScriptEditorScreen.Hit(plusX, ty, 26, th, this::newTab));
   }

   @Override
   public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
      this.lastMouseX = mouseX;
      this.lastMouseY = mouseY;
      savedWinX = this.winX;
      savedWinY = this.winY;
      savedWinW = this.winW;
      savedWinH = this.winH;
      this.hits.clear();
      int accent = ColorUtil.client();
      int bg = ColorUtil.multDark(ColorUtil.background(), 0.85F);

      RenderUtil.Render2D.glow(this.winX, this.winY, this.winW, this.winH, ColorUtil.replAlpha(accent, 0.13F), 14.0F, 14.0F, 1.0F);
      RenderUtil.Blur.blur(this.winX, this.winY, this.winW, this.winH, 0.85F, 12.0F, ColorUtil.replAlpha(bg, 0.95F));
      RenderUtil.Render2D.rect(this.winX, this.winY, this.winW, this.winH, ColorUtil.replAlpha(bg, 0.9F), 10.0F);
      RenderUtil.Render2D.outline(this.winX, this.winY, this.winW, this.winH, 1.0F, ColorUtil.replAlpha(accent, 0.4F), 10.0F);

      // Title bar
      Fonts.sf_bold.draw("</>", this.winX + 12, this.winY + 9, 9.0F, ColorUtil.replAlpha(accent, 0.95F));
      Fonts.sf_bold.draw("JS Scripts", this.winX + 30, this.winY + 9, 9.0F, ColorUtil.getColor(240, 1.0F));
      String sub = this.tabs.size() + " tab" + (this.tabs.size() == 1 ? "" : "s") + "  •  drag title to move, corner to resize";
      Fonts.sf_regular.draw(sub, this.winX + 30 + Fonts.sf_bold.getWidth("JS Scripts", 9.0F) + 8, this.winY + 11, 6.5F, ColorUtil.getColor(120, 1.0F));
      Path dir = ScriptManager.INSTANCE.dir();
      if (dir != null) {
         String dirText = dir.getFileName() + "/";
         float dw = Fonts.sf_regular.getWidth(dirText, 6.5F);
         Fonts.sf_regular.draw(dirText, this.winX + this.winW - dw - 12, this.winY + 11, 6.5F, ColorUtil.getColor(140, 1.0F));
      }

      RenderUtil.Render2D.rect(this.winX + 8, this.winY + TITLE_H - 1, this.winW - 16, 0.8F, ColorUtil.replAlpha(accent, 0.14F), 0.0F);

      this.drawTabs(mouseX, mouseY);
      this.toolbar();

      int ex = this.editorX();
      int ey = this.editorY();
      int ew = this.editorW();
      int eh = this.editorH();
      RenderUtil.Render2D.rect(this.winX + GUTTER_W - 6, ey - 6, ew + 14, eh + 12, new java.awt.Color(9, 11, 16, 240).getRGB(), 6.0F);
      RenderUtil.Render2D.rect(this.winX + GUTTER_W - 6, ey - 6, 1.4F, eh + 12, ColorUtil.replAlpha(accent, 0.25F), 0.0F);
      RenderUtil.Render2D.outline(this.winX + GUTTER_W - 6, ey - 6, ew + 14, eh + 12, 0.6F, ColorUtil.replAlpha(accent, 0.16F), 6.0F);

      ScriptEditorScreen.Tab t = this.tab();
      int startLine = Math.max(0, this.scrollLine);
      int endLine = Math.min(t.lines.length, startLine + this.visibleLines() + 1);
      boolean cursorVisible = System.currentTimeMillis() / 450L % 2L == 0L;
      int[] cursorLC = t.lineCol(t.cursor);

      // current line highlight
      if (cursorLC[0] >= startLine && cursorLC[0] < endLine) {
         float ly = ey + (cursorLC[0] - startLine) * LINE_H;
         RenderUtil.Render2D.rect(this.winX + GUTTER_W - 4, ly, ew + 12, LINE_H, ColorUtil.replAlpha(accent, 0.05F), 0.0F);
      }

      for (int i = startLine; i < endLine; i++) {
         float ly = ey + (i - startLine) * LINE_H;
         if (ly + LINE_H < ey || ly > ey + eh) {
            continue;
         }

         String num = String.valueOf(i + 1);
         float nw = Fonts.sf_regular.getWidth(num, 6.5F);
         Fonts.sf_regular.draw(num, this.winX + GUTTER_W - 12 - nw, ly + 1.5F, 6.5F, ColorUtil.getColor(i == cursorLC[0] ? 160 : 70, 1.0F));

         String line = t.lines[i];
         if (t.hasSelection()) {
            int selFrom = Math.min(t.cursor, t.anchor);
            int selTo = Math.max(t.cursor, t.anchor);
            int lineStart = t.offset(i, 0);
            int lineEnd = t.offset(i, line.length());
            if (selFrom < lineEnd && selTo > lineStart) {
               int c0 = Math.max(0, selFrom - lineStart);
               int c1 = Math.min(line.length(), selTo - lineStart);
               float hx0 = ex + (c0 == 0 ? 0.0F : Fonts.sf_regular.getWidth(line.substring(0, c0), FONT_SIZE));
               float hx1 = ex + Fonts.sf_regular.getWidth(line.substring(0, c1), FONT_SIZE);
               RenderUtil.Render2D.rect(hx0, ly, hx1 - hx0, LINE_H, ColorUtil.replAlpha(accent, 0.2F), 0.0F);
            }
         }

         this.drawCodeLine(line, ex, ly);

         if (i == cursorLC[0] && cursorVisible && !t.hasSelection()) {
            float cx = ex + (cursorLC[1] == 0 ? 0.0F : Fonts.sf_regular.getWidth(line.substring(0, Math.min(cursorLC[1], line.length())), FONT_SIZE));
            RenderUtil.Render2D.rect(cx, ly + 1.5F, 1.4F, LINE_H - 2.5F, ColorUtil.replAlpha(accent, 0.95F), 0.0F);
         }
      }

      if (t.lines.length == 0 || (t.lines.length == 1 && t.lines[0].isEmpty())) {
         Fonts.sf_regular.draw("Empty - start typing", ex, ey, FONT_SIZE, ColorUtil.getColor(90, 1.0F));
      }

      int sy = this.winY + this.winH - (int)STATUS_H + 6;
      RenderUtil.Render2D.rect(this.winX + 8, sy - 4, this.winW - 16, 0.8F, ColorUtil.replAlpha(accent, 0.12F), 0.0F);
      int[] lc = t.lineCol(t.cursor);
      String pos = "Ln " + (lc[0] + 1) + "  Col " + (lc[1] + 1) + (t.dirty ? "   * unsaved" : "");
      Fonts.sf_regular.draw(pos, this.winX + 12, sy, 6.5F, ColorUtil.getColor(150, 1.0F));
      if (!this.status.isEmpty() && System.currentTimeMillis() < this.statusUntil) {
         Fonts.sf_medium.drawCentered(this.status, this.winX + this.winW / 2.0F, sy, 7.0F, this.statusColor);
      }

      // resize grip
      boolean gripHov = this.mouseIn(this.winX + this.winW - 18, this.winY + this.winH - 18, 18, 18);
      for (int g = 0; g < 3; g++) {
         RenderUtil.Render2D.rect(this.winX + this.winW - 8 - g * 4, this.winY + this.winH - 6 - g * 4, 3.0F, 3.0F, ColorUtil.replAlpha(accent, gripHov ? 0.9F : 0.4F), 1.0F);
      }

      this.aiPanel.render(1.0F, 1.0F, mouseX, mouseY, Fonts.sf_medium, Fonts.sf_regular);
      super.method_25394(context, mouseX, mouseY, delta);
   }

   private void drawCodeLine(String line, float x, float y) {
      int commentIdx = line.indexOf("//");
      String code = commentIdx >= 0 ? line.substring(0, commentIdx) : line;
      Fonts.sf_regular.draw(code, x, y, FONT_SIZE, ColorUtil.getColor(225, 1.0F));
      if (commentIdx >= 0) {
         float cx = x + Fonts.sf_regular.getWidth(code, FONT_SIZE);
         Fonts.sf_regular.draw(line.substring(commentIdx), cx, y, FONT_SIZE, ColorUtil.getColor(95, 1.0F));
      }
   }

   private static final class Tab {
      String name = "script";
      Path file;
      final StringBuilder content = new StringBuilder();
      String[] lines = new String[]{""};
      int cursor;
      int anchor = -1;
      boolean dirty;
      final Deque<ScriptEditorScreen.Snap> undo = new ArrayDeque<>();
      final Deque<ScriptEditorScreen.Snap> redo = new ArrayDeque<>();

      void refresh() {
         this.lines = this.content.toString().split("\n", -1);
      }

      boolean hasSelection() {
         return this.anchor >= 0 && this.anchor != this.cursor;
      }

      int[] lineCol(int offset) {
         offset = Math.max(0, Math.min(offset, this.content.length()));
         int line = 0;
         int col = 0;
         for (int i = 0; i < offset; i++) {
            if (this.content.charAt(i) == '\n') {
               line++;
               col = 0;
            } else {
               col++;
            }
         }

         return new int[]{line, col};
      }

      int offset(int line, int col) {
         line = Math.max(0, Math.min(line, this.lines.length - 1));
         String text = this.lines[line];
         col = Math.max(0, Math.min(col, text.length()));
         int off = 0;
         for (int i = 0; i < line; i++) {
            off += this.lines[i].length() + 1;
         }

         return Math.min(off + col, this.content.length());
      }
   }

   private record Snap(String content, int cursor, int anchor) {
   }

   private record ClosedDoc(String name, Path file, String content) {
   }

   private record Hit(float x, float y, float w, float h, Runnable action) {
      boolean contains(float mx, float my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }
}
