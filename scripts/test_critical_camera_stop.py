#!/usr/bin/env python3
"""Exercise the production camera hold with minimal client fixtures, without a GPU."""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile

repo = Path(__file__).resolve().parents[1]
java_home = os.environ.get('JAVA_HOME', '/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home')
javac = str(Path(java_home) / 'bin/javac') if Path(java_home).exists() else shutil.which('javac')
java = str(Path(java_home) / 'bin/java') if Path(java_home).exists() else shutil.which('java')
files = {
'net/minecraft/world/entity/Entity.java': 'package net.minecraft.world.entity; public class Entity {}',
'net/minecraft/client/player/AbstractClientPlayer.java': 'package net.minecraft.client.player; public class AbstractClientPlayer extends net.minecraft.world.entity.Entity {}',
'net/minecraft/world/phys/Vec3.java': 'package net.minecraft.world.phys; public record Vec3(double x, double y, double z) {}',
'net/minecraft/client/Minecraft.java': '''package net.minecraft.client;
public class Minecraft {
 public static final Minecraft INSTANCE = new Minecraft();
 public net.minecraft.client.player.AbstractClientPlayer player = new net.minecraft.client.player.AbstractClientPlayer();
 public Object level = new Object();
 public net.minecraft.world.entity.Entity camera = player;
 public Options options = new Options();
 public static Minecraft getInstance() { return INSTANCE; }
 public net.minecraft.world.entity.Entity getCameraEntity() { return camera; }
 public static class Options { public Object type = new Object(); public Object getCameraType() { return type; } }
}''',
'com/vividmove/fabric/VividMoveClientConfig.java': '''package com.vividmove.fabric;
public class VividMoveClientConfig {
 public static boolean enabled = true;
 public static boolean criticalFreeze() { return enabled; }
 public static int criticalFreezeTicks() { return 2; }
}''',
'com/vividmove/fabric/CameraStopTest.java': '''package com.vividmove.fabric;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
public class CameraStopTest {
 static int checks;
 static void check(boolean ok, String message) { checks++; if (!ok) throw new AssertionError(message); }
 public static void main(String[] args) {
  var client = Minecraft.getInstance(); var player = client.player;
  var origin = new Vec3(1, 2, 3); var moved = new Vec3(4, 6, 8);
  check(CriticalHitCameraStop.position(player, origin).equals(origin), "ordinary camera follows body");
  CriticalHitCameraStop.start(player);
  check(CriticalHitCameraStop.position(player, moved).equals(origin), "impact holds last displayed world position");
  CriticalHitCameraStop.tick();
  check(CriticalHitCameraStop.position(player, moved).equals(origin), "hold survives first tick");
  CriticalHitCameraStop.start(player);
  CriticalHitCameraStop.tick();
  check(CriticalHitCameraStop.position(player, moved).equals(origin), "repeat impact extends same anchor");
  CriticalHitCameraStop.tick();
  check(CriticalHitCameraStop.position(player, moved).equals(moved), "duration expires and camera follows current body");
  CriticalHitCameraStop.start(new net.minecraft.client.player.AbstractClientPlayer());
  check(CriticalHitCameraStop.position(player, origin).equals(origin), "remote attack cannot stop local camera");
  CriticalHitCameraStop.start(player); client.options.type = new Object();
  check(CriticalHitCameraStop.position(player, moved).equals(moved), "perspective switch clears hold");
  CriticalHitCameraStop.start(player); client.level = new Object();
  check(CriticalHitCameraStop.position(player, origin).equals(origin), "dimension transition clears hold");
  CriticalHitCameraStop.start(player); VividMoveClientConfig.enabled = false;
  check(CriticalHitCameraStop.position(player, moved).equals(moved), "disabling effect releases hold");
  VividMoveClientConfig.enabled = true;
  CriticalHitCameraStop.start(player); client.camera = new net.minecraft.world.entity.Entity();
  check(CriticalHitCameraStop.position(client.camera, origin).equals(origin), "spectator target clears hold");
  client.camera = player; CriticalHitCameraStop.reset(); CriticalHitCameraStop.start(player);
  check(CriticalHitCameraStop.position(player, origin).equals(origin), "first-frame stop captures available position");
  check(CriticalHitCameraStop.position(player, moved).equals(origin), "first-frame anchor is retained");
  CriticalHitCameraStop.reset();
  check(CriticalHitCameraStop.position(player, moved).equals(moved), "disconnect reset releases hold");
  System.out.println("PASS: " + checks + " critical camera stop assertions");
 }
}'''
}
with tempfile.TemporaryDirectory(prefix='vivid-camera-stop-') as directory:
    root = Path(directory)
    sources = []
    for name, content in files.items():
        path = root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content)
        sources.append(str(path))
    sources.append(str(repo / 'common/src/client/java/com/vividmove/fabric/CriticalHitCameraStop.java'))
    subprocess.run([javac, '-d', str(root / 'classes'), *sources], check=True)
    subprocess.run([java, '-cp', str(root / 'classes'), 'com.vividmove.fabric.CameraStopTest'], check=True)
