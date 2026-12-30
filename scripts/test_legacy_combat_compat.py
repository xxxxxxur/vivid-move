#!/usr/bin/env python3
"""Exercise optional legacy combat bridges against minimal public API fixtures."""
from pathlib import Path
import os
import subprocess
import tempfile

repo = Path(__file__).resolve().parents[1]
java_home = os.environ.get('JAVA_HOME')
java = str(Path(java_home)/'bin/java') if java_home else 'java'
javac = str(Path(java_home)/'bin/javac') if java_home else 'javac'
base = {
    'com/vividmove/VividMove.java': '''package com.vividmove;
public class VividMove { public static final Log LOGGER=new Log();
public static class Log {public void warn(String text,Throwable error) {}} }''',
    'net/minecraft/client/player/AbstractClientPlayer.java': '''package net.minecraft.client.player;
public class AbstractClientPlayer {}''',
}
optional = {
    'net/bettercombat/api/EntityPlayer_BetterCombat.java': '''package net.bettercombat.api;
public interface EntityPlayer_BetterCombat { Object getCurrentAttack(); }''',
    'dev/kosmx/playerAnim/api/layered/AnimationStack.java': '''package dev.kosmx.playerAnim.api.layered;
public class AnimationStack {public boolean active; public boolean isActive(){return active;} }''',
    'dev/kosmx/playerAnim/api/IPlayer.java': '''package dev.kosmx.playerAnim.api;
public interface IPlayer {dev.kosmx.playerAnim.api.layered.AnimationStack getAnimationStack();}''',
    'dev/kosmx/playerAnim/impl/IAnimatedPlayer.java': '''package dev.kosmx.playerAnim.impl;
public interface IAnimatedPlayer extends dev.kosmx.playerAnim.api.IPlayer {}''',
    'com/tacz/guns/api/item/IGun.java': '''package com.tacz.guns.api.item;
public interface IGun {}''',
}
main = '''package com.vividmove.fabric;
import net.minecraft.client.player.AbstractClientPlayer;
public class CompatibilityTest {
static void check(boolean ok) {if(!ok)throw new AssertionError();}
public static class Player extends AbstractClientPlayer implements net.bettercombat.api.EntityPlayer_BetterCombat,
 dev.kosmx.playerAnim.impl.IAnimatedPlayer {
 public Object attack; public final dev.kosmx.playerAnim.api.layered.AnimationStack stack=new dev.kosmx.playerAnim.api.layered.AnimationStack();
 public Object getCurrentAttack(){return attack;}
 public dev.kosmx.playerAnim.api.layered.AnimationStack getAnimationStack(){return stack;}
}
public static class Gun implements com.tacz.guns.api.item.IGun {}
public static class AddonGun extends Gun {}
public static void main(String[] args) {
 Player local=new Player(),remote=new Player();
 check(!BetterCombatCompat.controlsAttack(local));
 check(!BetterCombatCompat.isAnimationActive(local));
 local.attack=new Object();
 check(BetterCombatCompat.controlsAttack(local)); // eligible before windup
 check(!BetterCombatCompat.isAnimationActive(local)); // locomotion still allowed
 local.stack.active=true;
 check(BetterCombatCompat.isAnimationActive(local));
 check(!BetterCombatCompat.isAnimationActive(remote));
 remote.stack.active=true;
 check(BetterCombatCompat.isAnimationActive(remote));
 local.attack=null;
 check(!BetterCombatCompat.controlsAttack(local));
 check(BetterCombatCompat.isAnimationActive(local)); // fade survives weapon change
 local.stack.active=false;
 check(!BetterCombatCompat.isAnimationActive(local));
 check(!BetterCombatCompat.isAnimationActive(new AbstractClientPlayer()));
 check(TaczCompat.isGun(new Gun())&&TaczCompat.isGun(new AddonGun()));
 check(!TaczCompat.isGun(new Object())&&!TaczCompat.isGun(null));
 System.out.println("PASS: legacy combat eligibility, local/remote poses, fade-out, and TACZ gun types");
}}
'''
absent = '''package com.vividmove.fabric;
public class CompatibilityTest { public static void main(String[] args) {
var player=new net.minecraft.client.player.AbstractClientPlayer();
if(BetterCombatCompat.controlsAttack(player)||BetterCombatCompat.isAnimationActive(player)||TaczCompat.isGun(new Object()))throw new AssertionError();
System.out.println("PASS: optional mods absent or PAL-only Better Combat"); }}'''
for mode in ('present', 'absent', 'pal_only'):
    with tempfile.TemporaryDirectory(prefix='vivid-compat-') as temp:
        root=Path(temp)
        files=dict(base)
        if mode=='present': files.update(optional)
        if mode=='pal_only': files['net/bettercombat/api/EntityPlayer_BetterCombat.java']=optional['net/bettercombat/api/EntityPlayer_BetterCombat.java']
        for name in ('BetterCombatCompat','TaczCompat'):
            files[f'com/vividmove/fabric/{name}.java']=(repo/f'common/src/client/java/com/vividmove/fabric/{name}.java').read_text()
        files['com/vividmove/fabric/CompatibilityTest.java']=main if mode=='present' else absent
        for name,text in files.items():
            path=root/name;path.parent.mkdir(parents=True,exist_ok=True);path.write_text(text)
        subprocess.run([javac,'-d',str(root/'classes'),*[str(root/name) for name in files]],check=True)
        subprocess.run([java,'-cp',str(root/'classes'),'com.vividmove.fabric.CompatibilityTest'],check=True)
