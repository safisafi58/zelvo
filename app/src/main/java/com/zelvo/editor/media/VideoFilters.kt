package com.zelvo.editor.media

import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment

data class VideoFilterPreset(val name:String,val category:String,val hue:Float=0f,val saturation:Float=0f,val lightness:Float=0f,val red:Float=1f,val green:Float=1f,val blue:Float=1f)

object FilterPresets {
 val categories=listOf("Popular","Vivid","Cinematic","Vintage","Black & White","Cool","Warm")
 val all=listOf(
  VideoFilterPreset("Vivid","Vivid",0f,32f,3f,1f,1f,1f),
  VideoFilterPreset("Sunset","Warm",-8f,18f,5f,1.12f,1.02f,0.84f),
  VideoFilterPreset("Cinematic","Cinematic",0f,-12f,-3f,1.05f,1.02f,0.96f),
  VideoFilterPreset("Teal & Orange","Cinematic",12f,22f,0f,1.08f,1.02f,1.1f),
  VideoFilterPreset("Retro","Vintage",-10f,-18f,5f,1.1f,1.02f,0.88f),
  VideoFilterPreset("Film","Vintage",0f,-10f,-2f,1.04f,1.01f,0.94f),
  VideoFilterPreset("Faded","Vintage",0f,-22f,12f,1.04f,1.03f,1.02f),
  VideoFilterPreset("Noir","Black & White",0f,-100f,-7f,1f,1f,1f),
  VideoFilterPreset("Mono","Black & White",0f,-100f,2f,1f,1f,1f),
  VideoFilterPreset("Silver","Black & White",0f,-100f,12f,1f,1f,1.04f),
  VideoFilterPreset("Cool","Cool",7f,7f,0f,0.92f,1f,1.13f),
  VideoFilterPreset("Ice","Cool",3f,-8f,8f,0.88f,1.02f,1.16f),
  VideoFilterPreset("Warm","Warm",-4f,10f,0f,1.12f,1.04f,0.9f),
  VideoFilterPreset("Golden","Warm",-9f,16f,5f,1.16f,1.06f,0.82f),
  VideoFilterPreset("Rose","Warm",-16f,12f,6f,1.12f,0.96f,1.02f),
  VideoFilterPreset("Dreamy","Vintage",5f,-12f,14f,1.06f,1.02f,1.08f),
  VideoFilterPreset("Matte","Vintage",0f,-16f,9f,1.03f,1.02f,1f),
  VideoFilterPreset("Drama","Cinematic",0f,8f,-12f,1.05f,0.99f,0.96f),
  VideoFilterPreset("Fresh","Vivid",4f,22f,8f,0.98f,1.08f,1.02f),
  VideoFilterPreset("Pop","Vivid",0f,45f,2f,1f,1f,1f),
  VideoFilterPreset("Portrait","Popular",-3f,5f,7f,1.05f,1.01f,0.98f),
  VideoFilterPreset("Amber","Warm",-12f,15f,2f,1.14f,1.03f,0.86f),
  VideoFilterPreset("Pastel","Vintage",0f,-28f,16f,1.04f,1.03f,1.06f),
  VideoFilterPreset("Urban","Cinematic",8f,-8f,-5f,0.96f,1f,1.08f)
 )
 fun find(name:String)=all.firstOrNull{it.name==name}
 fun forCategory(category:String):List<VideoFilterPreset> = if(category=="Popular") listOf("Vivid","Cinematic","Film","Warm","Cool","Portrait","Pop").mapNotNull(::find) else all.filter{it.category==category}
 @OptIn(UnstableApi::class)
 fun effects(name:String,intensity:Float):List<Effect>{
  val p=find(name)?:return emptyList()
  val a=intensity.coerceIn(0f,100f)/100f
  val out=mutableListOf<Effect>()
  if(p.hue!=0f||p.saturation!=0f||p.lightness!=0f) out+=HslAdjustment.Builder().adjustHue(p.hue*a).adjustSaturation(p.saturation*a).adjustLightness(p.lightness*a).build()
  val r=1f+(p.red-1f)*a; val g=1f+(p.green-1f)*a; val b=1f+(p.blue-1f)*a
  if(r!=1f||g!=1f||b!=1f) out+=RgbAdjustment.Builder().setRedScale(r).setGreenScale(g).setBlueScale(b).build()
  return out
 }
}
