#!/usr/bin/env python3
"""Exercise production visual motion and optional pose compatibility with small Minecraft fixtures.

Requires a JDK and the JOML/Mixin/Gson dependencies cached by a Fabric Gradle build.
These are isolated logic tests; they do not replace an in-game rendering check.
"""
from pathlib import Path
import json
import os
import shutil
import subprocess
import tempfile
import struct
import zlib

workspace = tempfile.TemporaryDirectory(prefix='vivid-move-visual-tests-')
root = Path(workspace.name)
repo = Path(__file__).resolve().parents[1]

# The user-supplied trail sprite is stretched left-to-right over lifetime. Its
# alpha is binary, so the material clips pixels and never blends fragments.
sprite_path = repo/'common/src/main/resources/assets/vivid_move/textures/effect/trail.png'
png = sprite_path.read_bytes()
assert png[:8] == b'\x89PNG\r\n\x1a\n'
offset, payload = 8, bytearray()
while offset < len(png):
    length = struct.unpack('>I', png[offset:offset+4])[0]
    kind, data = png[offset+4:offset+8], png[offset+8:offset+8+length]
    offset += 12 + length
    if kind == b'IHDR': width, height, depth, color_type, *_ = struct.unpack('>IIBBBBB', data)
    if kind == b'IDAT': payload += data
raw = zlib.decompress(payload)
assert (width, height, depth, color_type) == (16, 16, 8, 6)
rows, previous, position = [], [0] * (width * 4), 0
for _ in range(height):
    filter_type, position = raw[position], position + 1
    source = list(raw[position:position + width * 4]); position += width * 4
    row = []
    for i, value in enumerate(source):
        left = row[i - 4] if i >= 4 else 0
        above = previous[i]
        upper_left = previous[i - 4] if i >= 4 else 0
        estimate = left + above - upper_left
        distances = (abs(estimate - left), abs(estimate - above), abs(estimate - upper_left))
        paeth = left if distances[0] <= distances[1] and distances[0] <= distances[2] else above if distances[1] <= distances[2] else upper_left
        predictor = (0, left, above, (left + above) // 2, paeth)[filter_type]
        row.append((value + predictor) & 255)
    rows.append(row); previous = row
alphas = [[rows[y][x*4+3] for y in range(height)] for x in range(width)]
assert all(a in (0, 255) for column in alphas for a in column), 'Trail sprite must use binary alpha only'
counts = [sum(a == 255 for a in column) for column in alphas]
assert counts == sorted(counts, reverse=True) and counts[0] > counts[-1], 'Sprite must taper from left to right'
print('PASS: supplied 16x16 trail sprite alpha-clips and tapers left-to-right over lifetime')

# PAL loads animation names across files: stale torch.json copies would collide
# with torch_hold.json, and a mapped rowing clip must actually exist and loop.
assets = repo/'common/src/main/resources/resourcepacks/vivid_move_default/assets/vivid_move'
clips = {}
aliases = json.loads((assets/'animation_rules.json').read_text())['animations']
rigid_loops = ['ladder', 'crawl', 'mine_tool', 'mine_hand']
jumps = [key for key in aliases if key == 'jump' or key.startswith('jump_')]
attacks = [key for key in aliases if key.startswith(('attack_tool_', 'attack_pickaxe_', 'attack_shovel_',
                                                   'attack_hoe_', 'attack_sword_', 'attack_hand'))]
for direction in ('slash_1', 'slash_2', 'upper', 'smash', 'thrust'):
    tools = [aliases[f'attack_{tool}_{direction}'] for tool in ('tool', 'pickaxe', 'shovel', 'hoe')]
    assert len(set(tools)) == 4, f'Tools share a {direction} clip'
aimed = ['bow', 'bow_release', 'bow_quick_release', 'block_press', 'block_pull', 'block_open', 'place']
watched_aliases = ['boat', 'boat_roll', 'torch_hold'] + rigid_loops + attacks + jumps + aimed
watched_names = {aliases[alias].split(':', 1)[1] for alias in watched_aliases}
for path in (assets/'player_animations').glob('*.json'):
    for name, clip in json.loads(path.read_text()).get('animations', {}).items():
        if name not in watched_names:
            continue
        assert name not in clips, f'Duplicate animation {name}: {clips[name][0]} and {path.name}'
        clips[name] = (path.name, clip)
for alias in watched_aliases:
    namespace, name = aliases[alias].split(':', 1)
    assert namespace == 'vivid_move' and name in clips, f'Missing animation: {alias}'
    clip = clips[name][1]
    if alias in aimed:
        assert set(clip['bones']) <= {'leftArm', 'rightArm', 'item'}, f'{alias} changes the stride'
        assert bool(clip.get('loop')) == alias.startswith('bow'), f'Wrong hold mode for {alias}'
    else:
        assert bool(clip.get('loop')) == (alias not in attacks and alias != 'jump'), f'Wrong loop mode for {alias}'
    if alias in attacks:
        assert not {'leftLeg', 'rightLeg'} & clip['bones'].keys(), f'Attack replaces the stride: {alias}'
    if alias in rigid_loops or alias in attacks or alias in jumps or alias in aimed:
        for bone, channels in clip['bones'].items():
            assert set(channels) <= {'rotation', 'position'}, f'Non-rigid transform on {alias}/{bone}'
            if alias in rigid_loops:
                for keys in channels.values():
                    assert keys['0.0'] == keys[str(clip['animation_length'])], f'Open loop on {alias}/{bone}'
        if alias in ('ladder', 'crawl'):
            assert {'leftLeg', 'rightLeg', 'leftArm', 'rightArm'} <= clip['bones'].keys()
        if alias in ('mine_tool', 'mine_hand'):
            assert '0.15' in clip['bones']['rightArm']['rotation'], f'Missing third-tick contact on {alias}'
for arm in ('rightArm', 'leftArm'):
    for channel, keys in clips['bow'][1]['bones'][arm].items():
        release = clips[aliases['bow_release'].split(':')[1]][1]['bones'][arm][channel]
        assert keys['1.0'] == release['0.0'], f'Bow release snaps on {arm}/{channel}'
assert clips['torch_hold'][0] == 'torch_hold.json', 'Load the renamed torch hold asset'
assert {'rightArm', 'leftArm'} <= clips['boat_roll'][1]['bones'].keys(), 'Rowing must animate both arms'
print('PASS: motion clips resolve uniquely, loop as intended and keep limbs rigid')
cache = Path(os.environ.get('GRADLE_USER_HOME', Path.home()/'.gradle'))/'caches/modules-2/files-2.1'
java_home = os.environ.get('JAVA_HOME')
javac = str(Path(java_home)/'bin/javac') if java_home else shutil.which('javac')
java = str(Path(java_home)/'bin/java') if java_home else shutil.which('java')
if not javac or not java:
    raise SystemExit('A JDK is required to run these tests.')
def cached_jar(group, artifact):
    jars = sorted((cache/group/artifact).glob('*/*/*.jar'))
    jars = [p for p in jars if not p.name.endswith(('-sources.jar', '-javadoc.jar'))]
    if not jars:
        raise SystemExit(f'Missing cached {artifact}; run a Fabric Gradle build first.')
    return jars[-1]

joml = cached_jar('org.joml', 'joml')
mixin = cached_jar('net.fabricmc', 'sponge-mixin')
gson_jars = [p for p in (cache/'com.google.code.gson'/'gson').glob('*/*/gson-[0-9]*.jar')
             if not p.name.endswith(('-sources.jar', '-javadoc.jar'))]
if not gson_jars:
    raise SystemExit('Missing cached Gson; run a Fabric Gradle build first.')
gson = max(gson_jars, key=lambda p: tuple(int(n) for n in p.parent.parent.name.split('.')))
files = {
'com/vividmove/fabric/VividMoveClientConfig.java': '''package com.vividmove.fabric;
public class VividMoveClientConfig {
 public static boolean death = true, projectile = true;
 public static boolean directionalDeathTilt() { return death; }
 public static boolean projectileRenderDelay() { return projectile; }
}''',
'com/mojang/math/Axis.java': '''package com.mojang.math;
import org.joml.Quaternionf;
public interface Axis {
 Axis ZP = angle -> new Quaternionf().rotationZ((float)Math.toRadians(angle));
 Quaternionf rotationDegrees(float angle);
}''',
'net/minecraft/world/phys/Vec3.java': '''package net.minecraft.world.phys;
public class Vec3 {
 public static final Vec3 ZERO = new Vec3(0,0,0);
 public final double x,y,z;
 public Vec3(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
 public Vec3 scale(double n){return new Vec3(x*n,y*n,z*n);}
 public Vec3 subtract(Vec3 v){return new Vec3(x-v.x,y-v.y,z-v.z);}
}''',
'net/minecraft/world/entity/Entity.java': '''package net.minecraft.world.entity;
public class Entity {
 public int tickCount; public Entity vehicle;
 public Entity getVehicle(){return vehicle;}
}''',
'net/minecraft/world/entity/vehicle/Boat.java': '''package net.minecraft.world.entity.vehicle;
import net.minecraft.world.entity.*;
public class Boat extends Entity {
 public static final int PADDLE_LEFT=0, PADDLE_RIGHT=1;
 public LivingEntity driver; public boolean left, right;
 public LivingEntity getControllingPassenger(){return driver;}
 public boolean getPaddleState(int paddle){return paddle==PADDLE_LEFT?left:right;}
}''',
'net/minecraft/client/player/AbstractClientPlayer.java': '''package net.minecraft.client.player;
public class AbstractClientPlayer extends net.minecraft.world.entity.LivingEntity {
 public boolean animationReady=true;
 public final java.util.Map<net.minecraft.resources.ResourceLocation,
   com.zigythebird.playeranimcore.animation.layered.IAnimation> layers=new java.util.HashMap<>();
}''',
'net/minecraft/client/player/LocalPlayer.java': '''package net.minecraft.client.player;
public class LocalPlayer extends AbstractClientPlayer {
 public final Input input=new Input();
 public static class Input { public boolean up, down, left, right; }
}''',
'net/minecraft/resources/ResourceLocation.java': '''package net.minecraft.resources;
public record ResourceLocation(String namespace,String path) {
 public static ResourceLocation fromNamespaceAndPath(String namespace,String path){
  return new ResourceLocation(namespace,path);
 }
}''',
'com/zigythebird/playeranimcore/animation/layered/IAnimation.java': '''package com.zigythebird.playeranimcore.animation.layered;
public interface IAnimation { boolean isActive(); }''',
'com/zigythebird/playeranim/api/PlayerAnimationAccess.java': '''package com.zigythebird.playeranim.api;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import com.zigythebird.playeranimcore.animation.layered.IAnimation;
public class PlayerAnimationAccess {
 public static IAnimation getPlayerAnimationLayer(AbstractClientPlayer player,ResourceLocation id){
  if(!player.animationReady)throw new IllegalArgumentException("player not initialized");
  return player.layers.get(id);
 }
}''',
'com/vividmove/fabric/TakeASeatCompatTest.java': '''package com.vividmove.fabric;
import net.minecraft.client.player.*;
import net.minecraft.resources.ResourceLocation;
import com.zigythebird.playeranimcore.animation.layered.IAnimation;
public class TakeASeatCompatTest {
 static int checks;
 static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
 static class SitLayer implements IAnimation {
  boolean active;
  public boolean isActive(){return active;}
 }
 public static void main(String[]args){
  var local=new LocalPlayer();var remote=new AbstractClientPlayer();
  var sitId=ResourceLocation.fromNamespaceAndPath("takeaseat","sit");
  check(!TakeASeatCompat.isSitting(local),"TAS absent leaves local animations enabled");
  check(!TakeASeatCompat.isSitting(remote),"TAS absent leaves remote animations enabled");
  local.layers.put(ResourceLocation.fromNamespaceAndPath("othermod","sit"),()->true);
  check(!TakeASeatCompat.isSitting(local),"unrelated active layer does not count as TAS");
  var localSit=new SitLayer();var remoteSit=new SitLayer();
  local.layers.put(sitId,localSit);remote.layers.put(sitId,remoteSit);
  check(!TakeASeatCompat.isSitting(local),"installed but inactive TAS does not suppress animations");
  for(boolean localActive:new boolean[]{true,false,true,false}){
   for(boolean remoteActive:new boolean[]{false,true,false}){
    localSit.active=localActive;remoteSit.active=remoteActive;
    check(TakeASeatCompat.isSitting(local)==localActive,"local sit/stand reflected immediately");
    check(TakeASeatCompat.isSitting(remote)==remoteActive,"remote sit/stand independent of local");
   }
  }
  localSit.active=true;
  var nextPose=new SitLayer();nextPose.active=true;local.layers.put(sitId,nextPose);
  check(TakeASeatCompat.isSitting(local),"cycling sitting poses keeps Vivid Move suppressed");
  nextPose.active=false;
  check(!TakeASeatCompat.isSitting(local),"stand up resumes without waiting for another tick");
  local.layers.remove(sitId);
  check(!TakeASeatCompat.isSitting(local),"removed layer leaves no stale sitting state");
  check(!TakeASeatCompat.isSitting(new LocalPlayer()),"replacement player does not inherit a seat");
  local.layers.put(sitId,localSit);local.animationReady=false;
  check(!TakeASeatCompat.isSitting(local),"uninitialized PAL player is safe");
  local.animationReady=true;
  check(TakeASeatCompat.isSitting(local),"PAL initialization is retried, not permanently cached");
  System.out.println("PASS: "+checks+" Take a Seat compatibility assertions");
 }
}''',
'net/minecraft/world/entity/LivingEntity.java': '''package net.minecraft.world.entity;
import net.minecraft.world.phys.Vec3;
public class LivingEntity extends Entity {
 public int deathTime; public boolean dying; public Vec3 velocity=Vec3.ZERO, position=Vec3.ZERO;
 public boolean inWater, underwater, swimming, grounded, fallFlying;
 public DamageSource source;
 public boolean isPassenger(){return vehicle!=null;}
 public boolean isFallFlying(){return fallFlying;}
 public boolean isInWater(){return inWater;}
 public boolean isUnderWater(){return underwater;}
 public boolean isSwimming(){return swimming;}
 public boolean onGround(){return grounded;}
 public boolean isDeadOrDying(){return dying;}
 public Vec3 getDeltaMovement(){return velocity;}
 public Vec3 position(){return position;}
 public DamageSource getLastDamageSource(){return source;}
 public record DamageSource(Vec3 getSourcePosition){}
}''',
'net/minecraft/world/entity/projectile/Projectile.java': '''package net.minecraft.world.entity.projectile;
public class Projectile extends net.minecraft.world.entity.Entity {}''',
'net/minecraft/client/renderer/entity/EntityRenderDispatcher.java': '''package net.minecraft.client.renderer.entity;
public class EntityRenderDispatcher {}''',
'net/minecraft/client/renderer/culling/Frustum.java': '''package net.minecraft.client.renderer.culling;
public class Frustum {}''',
'com/vividmove/fabric/mixin/VisualMotionTest.java': '''package com.vividmove.fabric.mixin;
import com.vividmove.fabric.*;
import com.mojang.math.Axis;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
public class VisualMotionTest extends ProjectileRenderDelayMixin {
 static int checks;
 static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
 static void fall(LivingEntity e, Vec3 direction, float yaw) {
  Vector3f actual=DeathTiltClient.rotation(e,yaw,90,Axis.ZP).transform(new Vector3f(0,1,0));
  actual.rotateY((float)Math.toRadians(180-yaw));
  double length=Math.hypot(direction.x,direction.z);
  check(Math.abs(actual.x-direction.x/length)<1e-5 && Math.abs(actual.z-direction.z/length)<1e-5
    && Math.abs(actual.y)<1e-5,"fall direction yaw="+yaw+" actual="+actual);
 }
 static void vanilla(LivingEntity e){
  check(DeathTiltClient.rotation(e,0,60,Axis.ZP).equals(Axis.ZP.rotationDegrees(60),1e-6f),"vanilla fallback");
 }
 static LivingEntity dying(Vec3 velocity){
  LivingEntity e=new LivingEntity();e.dying=true;e.deathTime=1;e.tickCount=10;e.velocity=velocity;return e;
 }
 public static void main(String[]args)throws Exception{
  var falling=new GroundAirTransition();
  check(!falling.delay(false,0,false),"grounded locomotion has no falling delay");
  for(int i=0;i<5;i++)check(falling.delay(true,-i*.08,false),"walk-off keeps locomotion for exactly five ticks, including a zero-velocity start");
  check(!falling.delay(true,-.4,false),"walk-off enters air at 0.25 seconds");
  check(falling.passiveDescent(),"held walk-off is identified for the longer step-down pose blend");
  check(!falling.delay(true,-.5,false),"falling never restarts the hold until grounded");
  falling.delay(false,0,false);check(!falling.passiveDescent(),"landing clears passive step-down state");
  check(!falling.delay(true,.001,false),"any upward velocity bypasses the walk-off hold");
  check(!falling.delay(true,0,false)&&!falling.delay(true,-.1,false),"jump apex and descent do not restart a hold");
  falling.delay(false,0,false);check(falling.delay(true,0,false),"landing rearms the next walk-off");
  check(!falling.delay(true,.05,false),"upward impulse during the hold immediately cancels it");
  falling.delay(false,0,false);check(!falling.delay(true,-.05,true),"flight and surface-water air bypass the hold");
  for(Vec3 v:new Vec3[]{new Vec3(1,0,0),new Vec3(-1,0,0),new Vec3(0,0,1),new Vec3(0,0,-1),new Vec3(2,5,-3)}){
   for(float yaw:new float[]{0,90,180,-90,37}){
    LivingEntity e=dying(v);DeathTiltClient.observe(e,Vec3.ZERO,true);fall(e,v,yaw);
   }
  }
  LivingEntity e=dying(new Vec3(0.4,0.1,0));DeathTiltClient.observe(e,Vec3.ZERO,true);
  e.tickCount++;e.deathTime=2;e.velocity=new Vec3(0.2,0,0);
  DeathTiltClient.observe(e,new Vec3(0.4,0.1,0),false);fall(e,new Vec3(1,0,0),0);
  e.deathTime=4;e.tickCount+=2;e.velocity=new Vec3(0,0,1);
  DeathTiltClient.observe(e,Vec3.ZERO,false);fall(e,new Vec3(1,0,0),0);
  LivingEntity late=dying(Vec3.ZERO);DeathTiltClient.observe(late,Vec3.ZERO,true);vanilla(late);
  late.tickCount++;late.deathTime=2;late.velocity=new Vec3(0,0,-0.4);
  DeathTiltClient.observe(late,Vec3.ZERO,false);fall(late,new Vec3(0,0,-1),90);
  LivingEntity noHurt=dying(Vec3.ZERO);DeathTiltClient.observe(noHurt,Vec3.ZERO,false);
  noHurt.deathTime=2;noHurt.tickCount++;noHurt.velocity=new Vec3(-0.4,0,0);
  DeathTiltClient.observe(noHurt,Vec3.ZERO,false);fall(noHurt,new Vec3(-1,0,0),90);
  LivingEntity source=dying(Vec3.ZERO);source.source=new LivingEntity.DamageSource(new Vec3(0,0,-2));
  DeathTiltClient.observe(source,Vec3.ZERO,true);fall(source,new Vec3(0,0,1),37);
  LivingEntity vertical=dying(new Vec3(0,0.5,0));DeathTiltClient.observe(vertical,Vec3.ZERO,true);vanilla(vertical);
  LivingEntity living=new LivingEntity();living.velocity=new Vec3(1,0,0);DeathTiltClient.observe(living,Vec3.ZERO,true);vanilla(living);
  VividMoveClientConfig.death=false;vanilla(e);VividMoveClientConfig.death=true;
  DeathTiltClient.clear();vanilla(e);
  var method=ProjectileRenderDelayMixin.class.getDeclaredMethod("vividMove$hideFirstProjectileTick",Entity.class,
    net.minecraft.client.renderer.culling.Frustum.class,double.class,double.class,double.class,CallbackInfoReturnable.class);
  method.setAccessible(true);VisualMotionTest target=new VisualMotionTest();
  for(boolean enabled:new boolean[]{true,false})for(boolean projectile:new boolean[]{true,false})for(int age:new int[]{0,1,2,200}){
   VividMoveClientConfig.projectile=enabled;Entity entity=projectile?new Projectile():new Entity();entity.tickCount=age;
   CallbackInfoReturnable<Boolean> callback=new CallbackInfoReturnable<>("shouldRender",true,true);
   method.invoke(target,entity,null,0d,0d,0d,callback);
   check(callback.isCancelled()==(enabled&&projectile&&age<=1),"projectile gate: "+enabled+" "+projectile+" "+age);
   if(callback.isCancelled())check(Boolean.FALSE.equals(callback.getReturnValue()),"hidden result");
  }
  VividMoveClientConfig.projectile=true;
  for(int initialAge:new int[]{0,1}){
   Projectile arrow=new Projectile();arrow.tickCount=initialAge;
   for(int frame=0;frame<5;frame++)check(ProjectileRenderDelayClient.shouldHide(arrow),"all frames in first drawable tick hidden");
   arrow.tickCount++;
   for(int frame=0;frame<5;frame++)check(!ProjectileRenderDelayClient.shouldHide(arrow),"visible after exactly one tick");
   VividMoveClientConfig.projectile=false;check(!ProjectileRenderDelayClient.shouldHide(arrow),"toggle off");
   VividMoveClientConfig.projectile=true;check(!ProjectileRenderDelayClient.shouldHide(arrow),"toggle cannot rehide old projectile");
  }
  Projectile offscreen=new Projectile();
  CallbackInfoReturnable<Boolean> culled=new CallbackInfoReturnable<>("shouldRender",true,false);
  method.invoke(target,offscreen,null,0d,0d,0d,culled);
  check(!culled.isCancelled(),"frustum rejection does not start delay");
  offscreen.tickCount=1;
  check(ProjectileRenderDelayClient.shouldHide(offscreen),"first visible frame after spawn tick still hidden");

  net.minecraft.world.entity.vehicle.Boat boat=new net.minecraft.world.entity.vehicle.Boat();
  LivingEntity driver=new LivingEntity(), passenger=new LivingEntity();
  driver.vehicle=boat;passenger.vehicle=boat;boat.driver=driver;
  for(boolean left:new boolean[]{false,true})for(boolean right:new boolean[]{false,true}){
   boat.left=left;boat.right=right;
   check(BoatRowingAnimation.isRowing(driver)==(left||right),"driver rows with either paddle, including turns in place");
   check(!BoatRowingAnimation.isRowing(passenger),"second passenger stays seated while driver rows");
  }
  boat.left=false;boat.right=false;
  check(!BoatRowingAnimation.isRowing(driver),"coasting without paddle input returns to sitting");
  boat.left=true;boat.right=true;driver.vehicle=null;
  check(!BoatRowingAnimation.isRowing(driver),"dismount stops rowing despite old paddle state");
  boat.driver=passenger;
  check(BoatRowingAnimation.isRowing(passenger),"new controlling passenger starts rowing");
  passenger.vehicle=new Entity();
  check(!BoatRowingAnimation.isRowing(passenger),"other vehicles do not row");
  net.minecraft.world.entity.vehicle.Boat chestBoat=new net.minecraft.world.entity.vehicle.Boat(){};
  passenger.vehicle=chestBoat;chestBoat.driver=passenger;chestBoat.right=true;
  check(BoatRowingAnimation.isRowing(passenger),"boat subclasses share rowing behavior");
  chestBoat.driver=null;
  check(!BoatRowingAnimation.isRowing(passenger),"uncontrolled boat does not row");
  net.minecraft.client.player.LocalPlayer localDriver=new net.minecraft.client.player.LocalPlayer();
  localDriver.vehicle=boat;boat.driver=localDriver;boat.left=false;boat.right=false;
  for(int controls=0;controls<16;controls++){
   localDriver.input.up=(controls&1)!=0;localDriver.input.down=(controls&2)!=0;
   localDriver.input.left=(controls&4)!=0;localDriver.input.right=(controls&8)!=0;
   check(BoatRowingAnimation.isRowing(localDriver)==(controls!=0),"local controls include reversing without paddle flags");
  }
  boat.driver=driver;
  check(!BoatRowingAnimation.isRowing(localDriver),"local second passenger cannot trigger rowing with movement keys");

  LivingEntity waterPlayer=new LivingEntity();
  check(WaterMovementState.resolve(waterPlayer)==WaterMovementState.NONE,"dry airborne player keeps normal air classification");
  waterPlayer.inWater=true;
  check(WaterMovementState.resolve(waterPlayer)==WaterMovementState.SURFACE_AIR,
    "partly submerged without bottom support uses air animation");
  waterPlayer.grounded=true;
  check(WaterMovementState.resolve(waterPlayer)==WaterMovementState.NONE,"shallow grounded wading keeps land animation");
  waterPlayer.underwater=true;
  check(WaterMovementState.resolve(waterPlayer)==WaterMovementState.SWIMMING,"fully submerged at seabed still swims");
  check(!WaterMovementState.resolve(waterPlayer).usesVanillaBodyYaw(false),
    "non-sprint underwater strafing uses authored facing even on the seabed");
  waterPlayer.grounded=false;
  check(WaterMovementState.resolve(waterPlayer)==WaterMovementState.SWIMMING,"diving below the surface restores swimming");
  check(!WaterMovementState.resolve(waterPlayer).usesVanillaBodyYaw(false),
    "left/right underwater swim clips cannot stack with vanilla movement-facing yaw");
  check(WaterMovementState.resolve(waterPlayer).usesVanillaBodyYaw(true),
    "sprint swimming retains vanilla facing");
  waterPlayer.underwater=false;
  check(WaterMovementState.resolve(waterPlayer)==WaterMovementState.SURFACE_AIR,"rising upright to surface restores air animation");
  waterPlayer.swimming=true;
  check(WaterMovementState.resolve(waterPlayer)==WaterMovementState.SWIMMING,"active surface swimming keeps swim animation");
  check(!WaterMovementState.resolve(waterPlayer).usesVanillaBodyYaw(false),
    "stopping sprint restores authored facing even while vanilla swimming pose lingers");
  check(WaterMovementState.resolve(waterPlayer).usesVanillaBodyYaw(true),
    "surface sprint swimming retains its existing facing");
  waterPlayer.vehicle=boat;
  check(WaterMovementState.resolve(waterPlayer)==WaterMovementState.NONE,"riding animation takes precedence over water flags");
  waterPlayer.vehicle=null;waterPlayer.fallFlying=true;
  check(WaterMovementState.resolve(waterPlayer)==WaterMovementState.NONE,"elytra animation takes precedence over water flags");
  waterPlayer.fallFlying=false;waterPlayer.swimming=false;waterPlayer.inWater=false;waterPlayer.grounded=true;
  check(WaterMovementState.resolve(waterPlayer)==WaterMovementState.NONE,"leaving water restores land classification");
  for(boolean sprinting:new boolean[]{false,true}) {
   check(!WaterMovementState.NONE.usesVanillaBodyYaw(sprinting),"land body ownership stays authored");
   check(!WaterMovementState.SURFACE_AIR.usesVanillaBodyYaw(sprinting),"surface-air body ownership stays authored");
  }

  // Authored draws retain their exact overlay; only generic switches use Bezier timing.
  check(Math.abs(ItemSwitchAnimation.scale(0)-.30f)<1e-6,"larger initial item scale change");
  check(ItemSwitchAnimation.rotation(0)==160f,"larger initial item rotation");
  for(int sample=0;sample<=120;sample++){
   float progress=sample/120f;
   float x=progress-1;
   float originalScale=.56f+.44f*(1+2.70158f*x*x*x+1.70158f*x*x);
   float originalRotation=(1-progress)*(1-progress)*100;
   check(Math.abs((ItemSwitchAnimation.scale(progress,true)-1)/.70f-(originalScale-1)/.44f)<1e-6,
     "authored draw scale overlay remains unchanged");
   check(Math.abs(ItemSwitchAnimation.rotation(progress,true)/160-originalRotation/100)<1e-6,
     "authored draw rotation overlay remains unchanged");
   float bezier=progress*progress*(3-2*progress);
   check(Math.abs(ItemSwitchAnimation.scale(progress)-ItemSwitchAnimation.scale(bezier,true))<1e-6,
     "generic scale follows cubic Bezier timing and retains its overshoot");
   check(Math.abs(ItemSwitchAnimation.rotation(progress)-ItemSwitchAnimation.rotation(bezier,true))<1e-6,
     "generic rotation follows the same Bezier curve");
   check(ItemSwitchAnimation.scale(progress)>=.29999f && ItemSwitchAnimation.scale(progress)<1.08f,
     "Bezier easing preserves the scale excursion without excessive overshoot");
  }
  check(ItemSwitchAnimation.rotation(.25f)==113.90625f && ItemSwitchAnimation.rotation(.75f)==3.90625f,
    "Bezier easing changes the generic switch before and after its midpoint");
  check(Math.abs(ItemSwitchAnimation.scale(.001f)-ItemSwitchAnimation.scale(0))<.00002f
    && Math.abs(ItemSwitchAnimation.rotation(.001f)-160)<.001f,
    "generic switch starts with a nearly stationary pose");
  check(ItemSwitchAnimation.scale(.5f)>1 && ItemSwitchAnimation.rotation(.5f)==40,
    "item transform is still active after three of six ticks");
  for(float progress:new float[]{1f,1.5f}){
   check(Math.abs(ItemSwitchAnimation.scale(progress)-1)<1e-6
    && ItemSwitchAnimation.rotation(progress)==0,"item transform settles at original six-tick duration");
  }
  check(ItemSwitchAnimation.scale(-.5f)==ItemSwitchAnimation.scale(0)
    && ItemSwitchAnimation.rotation(-.5f)==160,"negative frame interpolation stays at the initial pose");
  // Every new selection evaluates from zero: no retained pose, queue or replay.
  for(float interruptedProgress:new float[]{.05f,.2f,.4f,.8f}){
   ItemSwitchAnimation.scale(interruptedProgress);ItemSwitchAnimation.rotation(interruptedProgress);
   check(Math.abs(ItemSwitchAnimation.scale(0)-.30f)<1e-6 && ItemSwitchAnimation.rotation(0)==160,
     "each selection immediately restarts larger item effect");
  }
  for(boolean run:new boolean[]{true,false})for(boolean walk:new boolean[]{true,false}){
   float water=MovementInertia.targetWeight(run,walk,.4f,.3f,false,false,true);
   check(Math.abs(water-(walk?.30f:0))<1e-6,"underwater idle/vertical movement respects walking toggle");
   float sprintWater=MovementInertia.targetWeight(run,walk,.4f,.3f,true,false,true);
   check(Math.abs(sprintWater-(run?1f:walk?.3f:0))<1e-6,"sprint swimming respects both toggles");
  }
  check(Math.abs(MovementInertia.targetWeight(true,true,.4f,.3f,false,true,false)-.21f)<1e-6,"land walking inertia increased without changing saved strength");
  check(Math.abs(MovementInertia.targetWeight(true,true,.4f,.3f,true,false,false)-.4f)<1e-6,"land running unchanged");
  check(MovementInertia.targetWeight(true,true,.4f,.3f,false,false,false)==0,"land idle inactive");
  check(MovementInertia.targetWeight(true,true,0,.3f,true,false,true)==0,"zero strength disables water response");
  float spike=MovementInertia.springVelocity(0,0,20,.24f,.72f,MovementInertia.MAX_HORIZONTAL_STEP);
  check(spike>0&&spike<=MovementInertia.MAX_HORIZONTAL_STEP*.25f,"single acceleration spike is bounded instead of jumping a pose frame");
  float next=MovementInertia.springVelocity(spike,spike,0,.24f,.72f,MovementInertia.MAX_HORIZONTAL_STEP);
  check(next>0&&next<=MovementInertia.MAX_HORIZONTAL_STEP,"bounded inertia continues smoothly on the following tick");
  float displacement=0,velocity=0;
  for(int tick=0;tick<200;tick++) {
   float oldVelocity=velocity;
   velocity=MovementInertia.springVelocity(displacement,velocity,tick%2==0?20:-20,.24f,.72f,MovementInertia.MAX_HORIZONTAL_STEP);
   displacement+=velocity;
   check(Math.abs(velocity-oldVelocity)<=MovementInertia.MAX_HORIZONTAL_STEP*.5f+1e-6,"rapid reversals bound velocity changes");
   check(Float.isFinite(displacement)&&Math.abs(displacement)<2.4f,"rapid reversal spring remains bounded");
  }
  for(int tick=0;tick<200;tick++) {
   velocity=MovementInertia.springVelocity(displacement,velocity,0,.24f,.72f,MovementInertia.MAX_HORIZONTAL_STEP);
   displacement+=velocity;
  }
  check(Math.abs(displacement)<.001f&&Math.abs(velocity)<.001f,"inertia settles after rapid reversals stop");
  double phase0=IdleTurnAnimation.phase(1.0,1.5,0),phaseHalf=IdleTurnAnimation.phase(1.0,1.5,.5f),phase1=IdleTurnAnimation.phase(1.0,1.5,1);
  check(phase0<phaseHalf&&phaseHalf<phase1,"idle turn leg cycle interpolates on render frames between game ticks");
  float reversal=IdleTurnAnimation.direction(1,-1,.5f);
  check(reversal==0&&IdleTurnAnimation.movement(phaseHalf,1,reversal)==0,"idle turn direction reversal eases through neutral without swapping raised legs");
  System.out.println("PASS: "+checks+" visual motion assertions");
 }
}'''}
files['com/vividmove/fabric/SwordTrailHistoryTest.java'] = '''package com.vividmove.fabric;
import org.joml.*;
import com.google.gson.JsonParser;
public class SwordTrailHistoryTest {
 static int checks;
 static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
 static int alpha(SwordTrailHistory.Vertex v){return v.color()>>>24;}
 static float life(SwordTrailHistory.Vertex v){return v.life();}
 static SwordTrailStyle patch(String json){return SwordTrailStyle.DEFAULT.override(JsonParser.parseString(json).getAsJsonObject());}
 public static void main(String[]args){
  var style=SwordTrailStyle.DEFAULT;
  var h=new SwordTrailHistory();var origin=new Vector3d(29999990,64,-29999990);
  var first=new Matrix4f().translate(0,1,0).rotateZ(.4f).scale(.85f);
  var second=new Matrix4f(first).translate(.3f,0,0);
  h.sample(first,origin,10,style,0x80327BA8);check(h.mesh(10,1,origin,style).isEmpty(),"first frame has no invented sweep");
  h.sample(second,origin,10.25,style,0x80327BA8);var mesh=h.mesh(10.25,1,origin,style);
  check(mesh.size()==8,"one stretched sprite patch emits two culled windings per history interval");
  var expected=second.transformPosition(new Vector3f(15f/16,15f/16,.5f));
  var tip=mesh.get(2);
  check(new Vector3f(tip.x(),tip.y(),tip.z()).equals(expected,1e-5f),"actual model matrix anchors the blade at the world border");
  check(mesh.stream().allMatch(v->(v.color()&0xFFFFFF)==0x327BA8&&alpha(v)==255),"exact edge RGB with opaque output vertices");
  h.sample(second,origin,10.25,style,0);check(h.size()==2,"paused/duplicate frames are not sampled again");
  check(h.mesh(13,1,origin,style).stream().allMatch(v->alpha(v)==255&&life(v)>0&&life(v)<1),"age moves through sprite U without fractional vertex alpha");
  for(int i=0;i<4;i++)check(mesh.get(i).equals(mesh.get(7-i)),"front and back have identical position/color/lifetime UV");
  var fade=patch("{\\"fade\\":true}");
  var faded=h.mesh(13,1,origin,fade);
  float fadedMin=faded.stream().map(SwordTrailHistoryTest::life).min(Float::compare).orElseThrow();
  float fadedMax=faded.stream().map(SwordTrailHistoryTest::life).max(Float::compare).orElseThrow();
  check(fadedMin<fadedMax&&fadedMax<1,"older samples map farther right across the lifetime sprite");
  check(h.mesh(13,2,origin,fade).stream().map(SwordTrailHistoryTest::life).max(Float::compare).orElseThrow()<fadedMax,"strength extends duration and therefore advances more slowly through the sprite");
  check(h.mesh(10.25,.5f,origin,style).stream().anyMatch(v->life(v)==0),"newest edge always begins at the sprite's left side");
  check((mesh.get(0).color()&0xFFFFFF)==0x327BA8&&alpha(mesh.get(2))==255,"submitted snapshot stays unchanged");
  check(h.mesh(19,2,origin,style).isEmpty()&&h.isEmpty(),"old samples expire entirely at the scaled lifetime");
  for(int fps:new int[]{30,60,144}){
   h.clear();for(int i=0;i<=fps;i++){double t=i*20.0/fps;h.sample(new Matrix4f().translate((float)(t*.04),0,0),origin,t,style,0xFF327BA8);h.mesh(t,1,origin,style);}
   check(!h.mesh(22,1,origin,style).isEmpty(),"tail lasts in game time at every frame rate");
   check(h.mesh(24,1,origin,style).isEmpty(),"expiry is independent of frame rate");
  }
  h.clear();for(int i=0;i<500;i++)h.sample(new Matrix4f().translate(i*.001f,0,0),origin,i*.001,style,0xFF327BA8);
  check(h.size()==SwordTrailHistory.MAX_SAMPLES,"high FPS history remains bounded");
  check(h.mesh(1,0,origin,style).isEmpty()&&h.isEmpty(),"zero strength clears immediately");
  h.sample(first,origin,10,style,0);h.sample(second,origin,13,style,0);check(h.size()==1,"offscreen gaps cannot reconnect old blade poses");
  h.sample(second,origin,2,style,0);check(h.size()==1,"clock reset discards old samples");
  h.sample(new Matrix4f().translate(99,0,0),origin,2.25,style,0);check(h.size()==1,"teleports cannot bridge distant poses");
  h.sample(new Matrix4f().scale(0),origin,3,style,0);check(h.isEmpty(),"hidden scale keyframe clears history");
  h.sample(new Matrix4f().scale(Float.NaN),origin,4,style,0);check(h.isEmpty(),"invalid transforms never reach GPU vertices");
  var root=new Matrix4f().rotateY(1.1f).translate(3,2,-4);
  var finalPose=new Matrix4f(root).mul(second);
  var relative=new Matrix4f(root).invert().mul(finalPose);
  h.sample(first,origin,0,style,0);h.sample(relative,origin,.25,style,0);
  var traceMesh=h.mesh(.25,1,origin,style);
  var relativeTip=relative.transformPosition(new Vector3f(15f/16,15f/16,.5f));
  var traced=traceMesh.stream().min(java.util.Comparator.comparingDouble(v->new Vector3f(v.x(),v.y(),v.z()).distanceSquared(relativeTip))).orElseThrow();
  var drawn=root.transformPosition(new Vector3f(traced.x(),traced.y(),traced.z()));
  check(drawn.equals(finalPose.transformPosition(new Vector3f(15f/16,15f/16,.5f)),1e-5f),"ribbon ends at the sword with camera/root rotations");
  var custom=patch("{\\"base\\":[0,0,0],\\"tip\\":[0,2,0],\\"alpha\\":0.25,\\"lifetime_ticks\\":8}");
  h.clear();h.sample(new Matrix4f(),origin,0,custom,0xFF112233);h.sample(new Matrix4f().translate(1,0,0),origin,.5,custom,0xFF445566);
  var customMesh=h.mesh(.5,1,origin,custom);
  check(customMesh.stream().anyMatch(v->v.x()==1&&v.y()==2),"resource pack blade anchors reach custom geometry");
  check(customMesh.stream().allMatch(v->alpha(v)==255&&life(v)>=0&&life(v)<=1),
    "legacy pack alpha remains accepted while sprite clipping keeps output opaque");
  check(customMesh.stream().anyMatch(v->(v.color()&0xFFFFFF)==0x112233)&&customMesh.stream().anyMatch(v->(v.color()&0xFFFFFF)==0x445566),"history keeps each frame's own texture color");
  check(!h.mesh(7,1,origin,custom).isEmpty()&&h.mesh(9,1,origin,custom).isEmpty(),"pack duration governs expiry");
  h.clear();h.sample(first,origin,0,style,0xFF327BA8);h.sample(second,origin,.25,style,0xFF327BA8);
  check(h.mesh(2,1,origin,style).stream().allMatch(v->alpha(v)==255&&life(v)>=0&&life(v)<=.5f),"first half stretches over the sprite's left half");
  check(h.mesh(3,1,origin,style).stream().allMatch(v->alpha(v)==255)&&h.mesh(3,1,origin,style).stream().anyMatch(v->life(v)>.5f),
    "tail reaches the tapered right half without alpha blending before expiry");
  check(SwordTrailHistory.lifetimeTicks(style,.5f)==2&&SwordTrailHistory.lifetimeTicks(style,1)==4
    &&SwordTrailHistory.lifetimeTicks(style,2)==8,"strength directly scales lifetime around the 100% baseline");
  check(SwordTrailRenderData.lifeU(0,4,true)==0&&SwordTrailRenderData.lifeU(2,4,true)==.5f
    &&SwordTrailRenderData.lifeU(4,4,true)==1,"sprite U maps lifetime continuously from left to right");
  check(SwordTrailRenderData.lifeU(3,4,false)==0,"fade=false keeps sampling the full left edge until expiry");
  check(SwordTrailRenderData.light(0xA00040,false)==0xA00040
    &&SwordTrailRenderData.light(0xA00040,true)==SwordTrailRenderData.FULL_BRIGHT,"emissive switch changes only submitted light");
  var originA=new Vector3d(10,20,30);var originB=new Vector3d(11,20,30);var still=new Matrix4f();
  var world=new SwordTrailHistory();world.sample(still,originA,0,style,0,true);world.sample(still,originB,.25,style,0,true);
  var worldMesh=world.mesh(.25,1,originB,style,true);
  var playerSpace=new SwordTrailHistory();playerSpace.sample(still,originA,0,style,0,false);playerSpace.sample(still,originB,.25,style,0,false);
  var playerMesh=playerSpace.mesh(.25,1,originB,style,false);
  float worldMin=worldMesh.stream().map(SwordTrailHistory.Vertex::x).min(Float::compare).orElseThrow();
  float playerMin=playerMesh.stream().map(SwordTrailHistory.Vertex::x).min(Float::compare).orElseThrow();
  check(java.lang.Math.abs((playerMin-worldMin)-1)<1e-5,"world-space history stays behind while player-space history follows the moving player root");
  check(!playerSpace.isEmpty()&&playerSpace.mesh(.25,1,originB,style,true).isEmpty()&&playerSpace.isEmpty(),
    "changing trail coordinate space clears incompatible history instead of connecting coordinate systems");
  testSettings();testPixels();testWeaponProfiles();
  System.out.println("PASS: "+checks+" sword trail pack/color/pose/history assertions");
 }
 static void testWeaponProfiles(){
  var settings=new SwordTrailSettings();
  for(String material:new String[]{"wooden","stone","copper","iron","golden","diamond","netherite"}){
   for(String kind:new String[]{"sword","axe","pickaxe","shovel","hoe","spear"}){
    var profile=WeaponTrailProfile.forItemId("minecraft:"+material+"_"+kind);
    check(profile!=WeaponTrailProfile.NONE,"every weapon/tool material gets a trail profile");
    check(WeaponTrailProfile.forItemId("mod:"+material+"_"+kind)==profile,"modded standard weapon names use the same working edge");
   }
  }
  check(WeaponTrailProfile.forItemId("minecraft:apple")==WeaponTrailProfile.NONE,"ordinary items never acquire trails");
  check(WeaponTrailProfile.forItemId("minecraft:mace")==WeaponTrailProfile.MACE,"mace head has its own profile");
  check(WeaponTrailProfile.forItemId("minecraft:trident")==WeaponTrailProfile.TRIDENT,"trident uses special-model coordinates");
  var spear=settings.style("minecraft:iron_spear");
  check(spear.base().x()<.25f&&spear.tip().x()<.25f&&spear.base().y()>.75f&&spear.tip().y()>.75f,
    "spear ribbon stays on the top-left tip, never across the shaft");
  for(var profile:WeaponTrailProfile.values()){
   for(boolean using:new boolean[]{true,false})for(boolean hand:new boolean[]{true,false})
    check(profile.emitsDuringUse(using,hand)==(profile==WeaponTrailProfile.SPEAR&&using&&hand),
      "only a spear used in the rendered hand emits while right-click is held");
  }
  for(var profile:new WeaponTrailProfile[]{WeaponTrailProfile.AXE,WeaponTrailProfile.PICKAXE,WeaponTrailProfile.MACE}){
   var style=profile.style();
   check(style.base().y()>=.5f&&style.tip().y()>=.5f,"head-only trails exclude the lower handle");
   check(!style.base().equals(SwordTrailStyle.DEFAULT.base()),"tool head cannot inherit the sword guard anchor");
  }
  var tagged=settings.style("mod:excavator",WeaponTrailProfile.PICKAXE);
  check(tagged.equals(WeaponTrailProfile.PICKAXE.style()),"tag-classified modded tools retain the right region");
  for(var profile:new WeaponTrailProfile[]{WeaponTrailProfile.AXE,WeaponTrailProfile.PICKAXE,WeaponTrailProfile.SPEAR,WeaponTrailProfile.MACE,WeaponTrailProfile.TRIDENT}){
   int[] pixels=new int[32*32];
   for(int y=16;y<32;y++)for(int x=12;x<20;x++)pixels[y*32+x]=0xFF885522;
   int cx=java.lang.Math.round(profile.style().sampleUV().u()*31),cy=java.lang.Math.round(profile.style().sampleUV().v()*31);
   for(int y=java.lang.Math.max(0,cy-1);y<=java.lang.Math.min(31,cy+1);y++)for(int x=java.lang.Math.max(0,cx-1);x<=java.lang.Math.min(31,cx+1);x++)pixels[y*32+x]=0x8032AABB;
   check(SwordEdgeColor.sample(32,32,(x,y)->pixels[y*32+x],profile.style().sampleUV())==0xFF32AABB,
     "working-edge sampling uses the colored head/tip instead of the wooden handle");
  }
 }
 static void testSettings(){
  var empty=new SwordTrailSettings();
  check(empty.style("mod:unknown_sword").equals(SwordTrailStyle.DEFAULT),"all swords default to opaque edge color");
  var low=empty.withLayer("{\\"defaults\\":{\\"lifetime_ticks\\":6},\\"items\\":{\\"minecraft:diamond_sword\\":{\\"color\\":\\"#00ff80\\",\\"alpha\\":0.5}}}");
  var high=low.withLayer("{\\"defaults\\":{\\"alpha\\":0.8},\\"items\\":{\\"minecraft:diamond_sword\\":{\\"fade\\":true},\\"minecraft:wooden_sword\\":{\\"enabled\\":false}}}");
  var diamond=high.style("minecraft:diamond_sword");
  check(diamond.color()==0x00ff80&&diamond.alpha()==.5f&&diamond.fade()&&diamond.lifetimeTicks()==6,"higher packs patch per-item fields without losing lower settings");
  check(high.style("mod:unknown_sword").alpha()==.8f,"global pack defaults apply to unlisted swords");
  check(!high.style("minecraft:wooden_sword").enabled(),"pack can disable a specific sword");
  check(!high.withLayer("{\\"defaults\\":{\\"enabled\\":false}}").style("mod:unknown_sword").enabled(),"pack can disable trails globally");
  check(high.withLayer("{\\"items\\":{\\"minecraft:diamond_sword\\":{\\"color\\":\\"edge\\"}}}").style("minecraft:diamond_sword").color()==null,"higher pack can restore automatic edge color");
  check(low.style("mod:unknown_sword").alpha()==1&&empty.style("minecraft:diamond_sword").color()==null,"pack merge does not mutate earlier snapshots");
  for(String invalid:new String[]{"{\\"defaults\\":{\\"alpha\\":2}}","{\\"defaults\\":{\\"color\\":\\"#bad\\"}}","{\\"defaults\\":{\\"alpha\\":\\"NaN\\"}}","{\\"defaults\\":{\\"sample_uv\\":[-1,0]}}","{\\"items\\":{\\"INVALID\\":{}}}"}){
   boolean rejected=false;try{high.withLayer(invalid);}catch(RuntimeException expected){rejected=true;}
   check(rejected&&high.style("minecraft:diamond_sword").equals(diamond),"malformed pack layer is rejected atomically");
  }
 }
 static void testPixels(){
  for(int size:new int[]{16,32,64}){
   int[] pixels=new int[size*size];java.util.Arrays.fill(pixels,0x00FF00FF);
   for(int y=0;y<size*3/4;y++)for(int x=size/4;x<size*7/8;x++)pixels[y*size+x]=0xFF993311;
   for(int y=0;y<size*3/4;y++)pixels[y*size+size*7/8-1]=0x40327BA8;
   int color=SwordEdgeColor.sample(size,size,(x,y)->pixels[y*size+x],SwordTrailStyle.DEFAULT.sampleUV());
   check(color==0xFF327BA8,"sample actual edge pixel, ignoring interior/transparent RGB and forcing full alpha at any resolution");
   check(SwordEdgeColor.sample(size,size,(x,y)->0x00112233,SwordTrailStyle.DEFAULT.sampleUV())==0xFFFFFFFF,"fully transparent sprites have a safe opaque fallback");
  }
 }
}'''
files['com/vividmove/fabric/FootSupportTest.java'] = '''package com.vividmove.fabric;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;
public class FootSupportTest {
 static int checks;
 static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
 static void close(double a,double b,String why){check(Math.abs(a-b)<1e-8,why);}
 public static void main(String[] args){
  var block=new FootSupport.Surface(0,0,1,1,1);
  var lower=new FootSupport.Surface(1,0,2,1,.5);
  check(FootSupport.lowerFloor(lower,.8,.2,1.4,.8,1),"half-block floor under the feet suppresses ledge placement");
  check(!FootSupport.lowerFloor(lower,.2,.2,.8,.8,1),"a lower floor outside the player footprint is unrelated");
  check(!FootSupport.lowerFloor(lower,.8,.2,1.4,.8,1.01),"drops greater than half a block remain exposed ledges");
  check(!FootSupport.lowerFloor(block,.8,.2,1.4,.8,1),"same-height support is not a lower floor");
  check(FootSupport.movingOffEdge(List.of(block),.8,.5,.19,0),"3.8 metres per second toward the edge disables the effect");
  check(!FootSupport.movingOffEdge(List.of(block),.8,.5,.189,0),"slower approach retains ledge placement");
  check(!FootSupport.movingOffEdge(List.of(block),1.1,.5,-.2,0),"fast movement back toward support retains placement");
  check(!FootSupport.movingOffEdge(List.of(block),.5,.5,0,.19),"fast travel on supported ground is not an edge approach");
  check(FootSupport.movingOffEdge(List.of(block),.9,.9,.14,.14),"diagonal threshold uses total horizontal speed");
  check(FootSupport.supports(block,.8,.8,1.4,1.4,1),"corner contact supports the player");
  check(!FootSupport.supports(block,1.01,0,1.6,1,1),"nearby non-supporting block excluded");
  check(!FootSupport.supports(block,0,0,1,1,1.5),"lower block cannot attract feet off a slab");
  check(!FootSupport.supports(block,0,0,1,1,.5),"higher wall cannot attract feet");
  var supported=FootSupport.nearest(List.of(block),.5,.5);
  check(supported.equals(FootSupport.Offset.ZERO),"supported foot keeps authored position");
  var corner=FootSupport.nearest(List.of(block),1.2,1.1);
  close(corner.x(),-.225,"corner foot moves to actual nearest block edge");
  close(corner.z(),-.125,"corner correction resolves both axes");
  for(double height:new double[]{.5,1,1.5}){
   var surface=new FootSupport.Surface(0,0,1,1,height);
   check(FootSupport.supports(surface,.8,0,1.4,1,height),"slab and stair collision tops use identical support rules");
   check(FootSupport.nearest(List.of(surface),1.2,1.1).equals(corner),"height does not change horizontal edge targeting");
  }
  var split=List.of(new FootSupport.Surface(0,0,.4,1,1),new FootSupport.Surface(.6,0,1,1,1));
  check(Math.abs(FootSupport.nearest(split,.5,.5).x())>.1,"multipart collision gaps are not filled by a bounding box");
  check(FootSupport.nearest(List.of(block),4,4).equals(FootSupport.Offset.ZERO),"never reach across distant gaps");
  check(FootSupport.nearest(List.of(),1,1).equals(FootSupport.Offset.ZERO),"disabled or missing support releases correction");
  check(FootSupport.bodyAssist(new FootSupport.Offset(.08,0)).equals(FootSupport.Offset.ZERO),"ordinary edge placement uses legs alone");
  close(FootSupport.bodyAssist(new FootSupport.Offset(-.15,0)).x(),-.05,"body only assists beyond the comfortable margin");
  var body=FootSupport.bodyAssist(new FootSupport.Offset(-.4,-.3));
  close(Math.hypot(body.x(),body.z()),.125,"diagonal body shift is capped at two pixels in total");
  close(body.x()/body.z(),4.0/3,"body shifts toward actual support");
  check(FootSupport.bodyAssist(FootSupport.Offset.ZERO).equals(FootSupport.Offset.ZERO),"no body shift without support correction");
  for(float scale:new float[]{.5F,1F,1.8F}){
   var authored=new Quaternionf().rotateZYX(.1F,.35F,.2F);
   var endpoint=new Vector3f(0,.75F*scale,0).rotate(authored);
   var snapshot=new Vector3f(endpoint);
   var swing=FootSupport.rotationToSupport(endpoint,-.12,.08);
   var rotated=new Vector3f(0,.75F*scale,0).rotate(new Quaternionf(swing).mul(authored));
   check(Math.abs(rotated.x-(endpoint.x-.12))<1e-5,"hip rotation reaches the target sideways");
   check(Math.abs(rotated.z-(endpoint.z+.08))<1e-5,"hip rotation reaches the target forward/backward");
   check(Math.abs(rotated.length()-endpoint.length())<1e-5,"rotation never stretches the scaled leg");
   check(endpoint.equals(snapshot),"solver does not mutate the authored endpoint");
   check(FootSupport.rotationToSupport(endpoint,0,0).equals(new Quaternionf()),"supported foot retains its exact rotation");
  }
  var shortLeg=new Vector3f(0,.2F,0);
  var clamped=new Vector3f(shortLeg).rotate(FootSupport.rotationToSupport(shortLeg,2,1));
  check(Float.isFinite(clamped.x)&&Math.abs(clamped.length()-.2)<1e-5&&clamped.y>=-1e-5,"unreachable target stays within fixed leg reach");
  check(FootSupport.rotationToSupport(new Vector3f(),.2,.1).equals(new Quaternionf()),"hidden zero-scale legs do not produce invalid rotations");
  var inverted=new Vector3f(0,-.75F,0);
  check(new Vector3f(inverted).rotate(FootSupport.rotationToSupport(inverted,.2,0)).y<0,"authored inverted leg is not flipped");
  double expected=corner.x()*(1-Math.exp(-.45*6));
  for(int fps:new int[]{30,60,144}){
   var smooth=new FootSupport.Smoother();
   check(smooth.update(corner,0).equals(FootSupport.Offset.ZERO),"new correction never snaps");
   double previous=0;
   for(int frame=1;frame<=fps*3/10;frame++){
    double time=frame*20.0/fps;var value=smooth.update(corner,time);
    check(value.x()<=previous&&value.x()>corner.x(),"smooth monotonic convergence without overshoot");previous=value.x();
    var endpoint=new Vector3f(0,.75F,0);
    var rotated=new Vector3f(endpoint).rotate(FootSupport.rotationToSupport(endpoint,value.x(),value.z()));
    check(Math.abs(rotated.x-value.x())<1e-5&&Math.abs(rotated.z-value.z())<1e-5,"smoothed target produces a smooth fixed-length foot arc");
    check(smooth.update(corner,time).equals(value),"duplicate render passes cannot advance correction");
   }
   var value=smooth.update(corner,6);close(value.x(),expected,"same settling at every frame rate");
   var released=smooth.update(FootSupport.Offset.ZERO,6.5);
   check(released.x()>value.x()&&released.x()<0,"turning off blends back instead of snapping");
   double lastRelease=released.x();
   for(int frame=1;frame<=fps/2;frame++){
    var airborne=smooth.update(FootSupport.Offset.ZERO,6.5+frame*20.0/fps);
    check(airborne.x()>=lastRelease&&airborne.x()<=0,"airborne release converges continuously without reacquiring support");
    lastRelease=airborne.x();
   }
   var landed=smooth.update(corner,17);
   check(landed.x()<lastRelease&&landed.x()>corner.x(),"landing retargets from the current correction without a reset snap");
   smooth.reset();check(smooth.update(corner,7).equals(FootSupport.Offset.ZERO),"jump/world reset clears history");
  }
  var left=new FootSupport.Smoother();var right=new FootSupport.Smoother();left.update(corner,0);left.update(corner,1);
  check(right.update(corner,1).equals(FootSupport.Offset.ZERO),"feet and players cannot share correction history");
  System.out.println("PASS: "+checks+" foot support, rotation, body assist and smoothing assertions");
 }
}'''
for name, text in files.items():
 p=root/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(text)
sources=[str(root/name) for name in files]
sources += [str(repo/'common/src/client/java/com/vividmove/fabric'/name) for name in ['GroundAirTransition.java','FootSupport.java', 'SwordTrailHistory.java', 'SwordTrailRenderData.java', 'SwordTrailStyle.java', 'WeaponTrailProfile.java', 'SwordTrailSettings.java', 'SwordEdgeColor.java', 'TakeASeatCompat.java', 'WaterMovementState.java', 'BoatRowingAnimation.java', 'DeathTiltClient.java', 'ProjectileRenderDelayClient.java', 'ItemSwitchAnimation.java', 'MovementInertia.java', 'IdleTurnAnimation.java', 'mixin/ProjectileRenderDelayMixin.java']]
classpath=f'{joml}:{mixin}:{gson}'
subprocess.run([javac,'-proc:none','-cp',classpath,'-d',str(root/'classes'),*sources],check=True)
subprocess.run([java,'-cp',f'{root}/classes:{classpath}','com.vividmove.fabric.mixin.VisualMotionTest'],check=True)
subprocess.run([java,'-cp',f'{root}/classes:{classpath}','com.vividmove.fabric.TakeASeatCompatTest'],check=True)

subprocess.run([java,'-cp',f'{root}/classes:{classpath}','com.vividmove.fabric.SwordTrailHistoryTest'],check=True)

subprocess.run([java,'-cp',f'{root}/classes:{classpath}','com.vividmove.fabric.FootSupportTest'],check=True)
workspace.cleanup()
