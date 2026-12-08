#!/usr/bin/env python3
"""SpinBot regressions: Python stdlib + JDK (java/javac on PATH).

Run: python3 -m unittest discover -s tests -v
Compiles the real SpinBot and player-renderer mixin against tiny dependency
stubs, then invokes the real private render-state callback. This is NOT a
Fabric/Minecraft build or proof of runtime mixin application. The yaw-composition
check models vanilla 1.21.11's upright setupRotations: 180 - bodyRot.
"""
import json
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / 'src/main/java'
MIXINS = JAVA / 'ru/mentions/mixin'

STUBS = {
    'net/fabricmc/api/EnvType.java': 'package net.fabricmc.api; public enum EnvType { CLIENT }',
    'net/fabricmc/api/Environment.java': 'package net.fabricmc.api; public @interface Environment { EnvType value(); }',
    'org/spongepowered/asm/mixin/Mixin.java': 'package org.spongepowered.asm.mixin; public @interface Mixin { Class<?>[] value(); }',
    'org/spongepowered/asm/mixin/injection/At.java': 'package org.spongepowered.asm.mixin.injection; public @interface At { String value(); }',
    'org/spongepowered/asm/mixin/injection/Inject.java': 'package org.spongepowered.asm.mixin.injection; public @interface Inject { String[] method(); At[] at(); }',
    'org/spongepowered/asm/mixin/injection/callback/CallbackInfo.java': 'package org.spongepowered.asm.mixin.injection.callback; public class CallbackInfo {}',
    'ru/mentions/module/api/Category.java': 'package ru.mentions.module.api; public enum Category { RENDER }',
    'ru/mentions/module/api/ModuleInfo.java': 'package ru.mentions.module.api; public @interface ModuleInfo {String name(); String desc(); Category category();}',
    'ru/mentions/module/api/Module.java': 'package ru.mentions.module.api; public class Module {public boolean enabled; public boolean isEnabled(){return enabled;} public void onEnable(){} public void onDisable(){}}',
    'ru/mentions/module/api/settings/impl/BooleanSetting.java': 'package ru.mentions.module.api.settings.impl; public class BooleanSetting {public boolean value; public BooleanSetting(Object m,String s,boolean v){value=v;} public boolean getValue(){return value;}}',
    'ru/mentions/module/api/settings/impl/SliderSetting.java': 'package ru.mentions.module.api.settings.impl; public class SliderSetting {public float value; public SliderSetting(Object m,String s,float v,float a,float b,float step){value=v;} public float getValue(){return value;}}',
    'net/minecraft/class_10055.java': 'package net.minecraft; public class class_10055 {public float field_53446=37, field_53447=11; public Object field_53525=new Object(), field_53337=new Object();}',
    'net/minecraft/class_11890.java': 'package net.minecraft; public class class_11890 {public float yaw=23, pitch=7;}',
    'net/minecraft/class_1657.java': 'package net.minecraft; public class class_1657 extends class_11890 {}',
    'net/minecraft/class_1007.java': 'package net.minecraft; public class class_1007 {}',
    'net/minecraft/class_5617.java': 'package net.minecraft; public class class_5617 {public static class class_5618 {}}',
    'net/minecraft/class_310.java': '''package net.minecraft;
public class class_310 {
 public static final class_310 INSTANCE=new class_310();
 public class_1657 field_1724=new class_1657(); public Options field_1690=new Options();
 public float cameraYaw=19, cameraPitch=3;
 public static class_310 method_1551(){return INSTANCE;}
 public static class Options { public Perspective perspective=new Perspective(); public Perspective method_31044(){return perspective;} }
 public static class Perspective { public boolean firstPerson; public boolean method_31034(){return firstPerson;} }
}''',
    'ru/mentions/window/DualWindowService.java': 'package ru.mentions.window; public class DualWindowService {public static boolean clean; public static boolean isCleanPass(){return clean;}}',
    'ru/mentions/module/impl/render/NameTag.java': '''package ru.mentions.module.impl.render;
import ru.mentions.module.api.settings.impl.BooleanSetting;
public class NameTag {
 public static final NameTag INSTANCE=new NameTag(); public boolean enabled;
 public BooleanSetting player=new BooleanSetting(this,"",true), ignoreNaked=new BooleanSetting(this,"",false);
 public static NameTag get(){return INSTANCE;} public boolean isEnabled(){return enabled;}
 public static boolean hasArmor(net.minecraft.class_1657 p){return true;}
}''',
    'ru/mentions/utils/render/ChinaHatFeatureRenderer.java': 'package ru.mentions.utils.render; public class ChinaHatFeatureRenderer { public ChinaHatFeatureRenderer(Object r){} }',
    'ru/mentions/mixin/LivingEntityRendererAccessor.java': 'package ru.mentions.mixin; public interface LivingEntityRendererAccessor {void mentions$addFeature(Object f);}',
}

HARNESS = r'''
import java.lang.reflect.*;
import net.minecraft.*;
import ru.mentions.module.impl.render.*;
import ru.mentions.mixin.MixinPlayerEntityRenderer;
import ru.mentions.window.DualWindowService;
public class SpinBotRegression {
 static final class_310 MC=class_310.method_1551();
 static final MixinPlayerEntityRenderer RENDERER=new MixinPlayerEntityRenderer();
 static final SpinBot BOT=new SpinBot();
 static Method update; static Field start; static int checks;
 static void check(boolean ok,String msg){checks++; if(!ok)throw new AssertionError(msg);}
 static void near(float actual,float expected,String msg){check(Math.abs(actual-expected)<2f,msg+": "+actual+" vs "+expected);}
 static void elapsed(double seconds) throws Exception {start.setLong(null,System.nanoTime()-(long)(seconds*1e9));}
 static class_10055 render(class_11890 entity) throws Exception {
  class_10055 state=new class_10055(); update.invoke(RENDERER,entity,state,.5f,null); return state;
 }
 static void reset(){
  BOT.enabled=true; BOT.speed.value=12; BOT.reverse.value=false; BOT.onEnable();
  MC.field_1724=new class_1657(); MC.field_1690.perspective.firstPerson=false;
  DualWindowService.clean=false; NameTag.INSTANCE.enabled=false;
 }
 static void gates() throws Exception {
  for(int flags=0;flags<32;flags++){
   reset();
   boolean enabled=(flags&1)!=0, local=(flags&2)!=0, first=(flags&4)!=0;
   boolean clean=(flags&8)!=0, present=(flags&16)!=0;
   BOT.enabled=enabled; MC.field_1690.perspective.firstPerson=first; DualWindowService.clean=clean;
   class_11890 entity=local?MC.field_1724:new class_1657();
   if(!present) MC.field_1724=null;
   elapsed(.25); class_10055 state=render(entity);
   boolean active=enabled&&local&&!first&&!clean&&present;
   if(active){near(state.field_53446,90,"local third-person body");near(state.field_53447,0,"neutral head");}
   else {check(state.field_53446==37 && state.field_53447==11,"gate changed vanilla state: "+flags);}
   check(entity.yaw==23&&entity.pitch==7,"real aim changed");
   check(MC.cameraYaw==19&&MC.cameraPitch==3,"camera changed");
  }
  reset(); NameTag.INSTANCE.enabled=true;
  class_10055 state=render(MC.field_1724);
  check(state.field_53525==null&&state.field_53337==null,"NameTag callback regressed");
  System.out.println("PASS: all 32 gate combinations; camera/entity sentinels; NameTag preserved");
 }
 static void animation() throws Exception {
  reset();
  System.out.println("elapsed spinYaw vanillaModelYaw (single owner)");
  for(double t:new double[]{0,.125,.25,.375,.5}){
   elapsed(t); class_10055 state=render(MC.field_1724);
   float expected=(float)(t*360); near(state.field_53446,expected,"clock progression");
   float modelYaw=180-state.field_53446; near(modelYaw,180-expected,"upright vanilla composition");
   System.out.printf("%.3f %.3f %.3f%n",t,state.field_53446,modelYaw);
  }
  for(float speed:new float[]{1,12,40}) for(boolean reverse:new boolean[]{false,true}){
   BOT.speed.value=speed; BOT.reverse.value=reverse; elapsed(.25);
   near(render(MC.field_1724).field_53446,.25f*speed*30*(reverse?-1:1),"speed/reverse");
  }
  reset(); elapsed(.25); render(MC.field_1724);
  BOT.enabled=false;BOT.onDisable();
  check(!SpinBot.isSpinActive()&&SpinBot.getSpinYaw()==0,"disabled timer");
  check(render(MC.field_1724).field_53446==37,"disabled model");
  BOT.enabled=true;BOT.onEnable(); near(SpinBot.getSpinYaw(),0,"enable resets phase");
  // Config can enable before a world exists: production lazily starts its clock.
  start.setLong(null,0); near(SpinBot.getSpinYaw(),0,"lazy enable");
  // F5 back/front both share !firstPerson; switching back to first person is a no-op.
  for(boolean first:new boolean[]{false,false,true,false}){
   MC.field_1690.perspective.firstPerson=first;elapsed(.25);
   near(render(MC.field_1724).field_53446,first?37:90,"F5 state transition");
  }
  // Model yaw keeps spinning even when the entity turns; no entity writes.
  MC.field_1724.yaw=110;elapsed(.25);near(render(MC.field_1724).field_53446,90,"moving/turning model");
  check(MC.field_1724.yaw==110,"turning aim overwritten");
  System.out.println("PASS: time samples, min/default/max speed, reverse, toggles, lazy start, F5 transitions");
 }
 public static void main(String[] args)throws Exception{
  update=MixinPlayerEntityRenderer.class.getDeclaredMethod("onUpdateRenderState",class_11890.class,class_10055.class,float.class,org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);
  update.setAccessible(true); start=SpinBot.class.getDeclaredField("startNanos");start.setAccessible(true);
  if(args[0].equals("gates"))gates();else animation();
  System.out.println("Assertions: "+checks);
 }
}
'''


class SpinBotRegression(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        for command in ('java', 'javac'):
            if not shutil.which(command):
                raise RuntimeError(f'{command} missing: install a JDK, then rerun the suite')
        cls.temp = tempfile.TemporaryDirectory(prefix='lunarix-spinbot-test-')
        cls.addClassCleanup(cls.temp.cleanup)
        cls.work = Path(cls.temp.name)
        for name, text in {**STUBS, 'SpinBotRegression.java': HARNESS}.items():
            path = cls.work / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text, encoding='utf-8')
        for name in ('ru/mentions/module/impl/render/SpinBot.java',
                     'ru/mentions/mixin/MixinPlayerEntityRenderer.java'):
            dest = cls.work / name
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(JAVA / name, dest)
        result = subprocess.run(
            ['javac', '-Xlint:all', '-Werror', '-d', str(cls.work / 'classes'),
             *map(str, cls.work.rglob('*.java'))], text=True, capture_output=True,
            timeout=60, check=False)
        if result.returncode:
            raise AssertionError('Production callback failed isolated compilation:\n' + result.stdout + result.stderr)

    def run_harness(self, mode):
        result = subprocess.run(
            ['java', '-cp', str(self.work / 'classes'), 'SpinBotRegression', mode],
            text=True, capture_output=True, timeout=30, check=False)
        print(result.stdout, end='')
        self.assertEqual(result.returncode, 0, result.stderr)

    def test_gate_truth_table(self):
        self.run_harness('gates')

    def test_time_speed_reverse_and_transitions(self):
        self.run_harness('animation')

    def test_no_competing_matrix_owner(self):
        # A second +S matrix rotation cancels vanilla's 180-S. Removing it also
        # avoids changing a caller's matrix before vanilla pushes its own frame.
        scale = (MIXINS / 'LivingEntityRendererScaleMixin.java').read_text(encoding='utf-8')
        self.assertNotIn('SpinBot', scale)
        self.assertNotIn('spinBot$', scale)
        callers = []
        for path in MIXINS.glob('*.java'):
            if 'SpinBot.getSpinYaw()' in path.read_text(encoding='utf-8'):
                callers.append(path.name)
        self.assertEqual(callers, ['MixinPlayerEntityRenderer.java'])

    def test_legacy_api_and_registrations_removed(self):
        self.assertFalse((MIXINS / 'SpinBotMixin.java').exists())
        for name in ('lunarix.mixins.json', 'mixin.json'):
            config = json.loads((JAVA / name).read_text(encoding='utf-8'))
            self.assertNotIn('SpinBotMixin', config['client'])
            self.assertEqual(config['client'].count('MixinPlayerEntityRenderer'), 1)
        for path in JAVA.rglob('*.java'):
            self.assertNotIn('getVisualYawOffset(', path.read_text(encoding='utf-8'), str(path))


if __name__ == '__main__':
    unittest.main(verbosity=2)
