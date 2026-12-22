package com.gabrielsantos.gsofigurinhas

import android.content.ContentProvider
import android.content.ContentValues
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

class StickerContentProvider : ContentProvider() {
 companion object {
  const val PACK_ID = "gso_meu_pacote"
  const val ANIMATED_PACK_ID = "gso_videos_com_som"
  private val PACK_IDS = setOf(PACK_ID, ANIMATED_PACK_ID)
  private const val META = "metadata"
  private const val STICKERS = "stickers"
  private const val ASSET = "stickers_asset"
  private const val SOUND = "sticker_sound_file_name"
  private val META_COLUMNS = arrayOf("sticker_pack_identifier","sticker_pack_name","sticker_pack_publisher","sticker_pack_icon","android_play_store_link","ios_app_download_link","image_data_version","avoid_cache","animated_sticker_pack")
  private val STICKER_COLUMNS = arrayOf("sticker_file_name","sticker_emoji","sticker_accessibility_text",SOUND)
 }
 override fun onCreate() = true
 private fun dir(packId:String) = File(requireNotNull(context).filesDir,"packs/$packId")
 private fun images(packId:String) = dir(packId).listFiles()?.filter { it.extension=="webp" && it.name!="tray.webp" }?.sortedBy { it.name } ?: emptyList()
 private fun version(packId:String):String = (dir(packId).listFiles()?.maxOfOrNull { it.lastModified() } ?: 1L).toString()
 private fun isAnimated(file:File):Boolean = try { val bytes=file.readBytes().toString(Charsets.ISO_8859_1); bytes.contains("ANIM") && bytes.contains("ANMF") } catch (_:Exception) { false }
 override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
  val p=uri.pathSegments
  if(p.firstOrNull()==META) {
   val cols=projection?.map { it }?.toTypedArray() ?: META_COLUMNS
   val c=MatrixCursor(cols)
   val packId=p.getOrNull(1)?.takeIf { it in PACK_IDS } ?: if(p.size==1) PACK_ID else null
   if(packId!=null) {
    val animated=packId==ANIMATED_PACK_ID
    val vals=mapOf("sticker_pack_identifier" to packId,"sticker_pack_name" to if(animated) "GSO Vídeos com Som" else "Gabriel Santos Oficial","sticker_pack_publisher" to "Gabriel Santos Oficial","sticker_pack_icon" to "tray.webp","android_play_store_link" to "https://play.google.com/store/apps/details?id=com.gabrielsantos.gsofigurinhas","ios_app_download_link" to "","image_data_version" to version(packId),"avoid_cache" to 0,"animated_sticker_pack" to if(animated) 1 else 0)
    c.addRow(cols.map { vals[it] }.toTypedArray())
   }
   return c
  }
  if(p.firstOrNull()==STICKERS && p.getOrNull(1)?.let { it in PACK_IDS } == true) {
   val packId=p[1]
   val cols=projection?.map { it }?.toTypedArray() ?: STICKER_COLUMNS
   val c=MatrixCursor(cols)
   images(packId).forEach { img ->
    val sound=File(dir(packId),img.nameWithoutExtension+".opus").takeIf { it.exists() } ?: File(dir(packId),img.nameWithoutExtension+".m4a").takeIf { it.exists() }
    val vals=mapOf("sticker_file_name" to img.name,"sticker_emoji" to "😀","sticker_accessibility_text" to "Figurinha de Gabriel Santos Oficial",SOUND to sound?.name)
    c.addRow(cols.map { vals[it] }.toTypedArray())
   }
   return c
  }
  return MatrixCursor(projection ?: emptyArray())
 }
 override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor {
  val p=uri.pathSegments
  if(p.size>=3 && p[0]==ASSET && p.getOrNull(1)?.let { it in PACK_IDS } == true) {
   val packId=p.getOrNull(1)?.takeIf { it in PACK_IDS } ?: throw FileNotFoundException(uri.toString())
   val root=dir(packId).canonicalFile
   val f=File(root,p.drop(2).joinToString("/")).canonicalFile
   if(f.parentFile!=root || !f.exists()) throw FileNotFoundException(uri.toString())
   return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY)
  }
  throw FileNotFoundException(uri.toString())
 }
 override fun openAssetFile(uri:Uri,mode:String):AssetFileDescriptor =
  AssetFileDescriptor(openFile(uri,mode),0,AssetFileDescriptor.UNKNOWN_LENGTH)
 override fun getType(uri:Uri)=when(uri.pathSegments.firstOrNull()){META,STICKERS->"vnd.android.cursor.dir/vnd.gso.sticker";ASSET->if(uri.lastPathSegment?.endsWith(".opus")==true)"audio/ogg" else if(uri.lastPathSegment?.endsWith(".m4a")==true)"audio/mp4" else "image/webp";else->null}
 override fun insert(uri:Uri,values:ContentValues?)=null
 override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?)=0
 override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?)=0
}
