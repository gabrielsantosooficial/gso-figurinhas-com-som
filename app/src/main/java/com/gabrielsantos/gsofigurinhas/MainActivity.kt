package com.gabrielsantos.gsofigurinhas

import android.content.Intent
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Bundle
import android.os.Build
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

private val Ink=Color(0xFF101116)
private val Panel=Color(0xFF1B1D25)
private val Gold=Color(0xFFFFA33B)

class MainActivity:ComponentActivity() {
 private fun dir(packId:String)=File(filesDir,"packs/$packId").apply { mkdirs() }
 private fun refreshImages(packId:String)=dir(packId).listFiles()?.filter { it.extension=="webp" && it.name!="tray.webp" }?.sortedBy { it.name } ?: emptyList()
 private fun saveWebp(bitmap:Bitmap,file:File,maxBytes:Int):Boolean {
  var quality=90
  do {
   FileOutputStream(file).use { bitmap.compress(if(Build.VERSION.SDK_INT>=30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP,quality,it) }
   if(file.length()<=maxBytes) return true
   quality-=8
  } while(quality>=34)
  file.delete()
  return false
 }
 private fun createTray(source:Bitmap,packId:String) {
  val tray=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888)
  val canvas=Canvas(tray); canvas.drawColor(AndroidColor.TRANSPARENT)
  val scale=min(96f/source.width,96f/source.height)
  val w=source.width*scale; val h=source.height*scale
  val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  canvas.drawBitmap(source,null,android.graphics.RectF((96-w)/2,(96-h)/2,(96+w)/2,(96+h)/2),paint)
  saveWebp(tray,File(dir(packId),"tray.webp"),50*1024)
  tray.recycle()
 }
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent { GsoApp() }}
 @Composable private fun GsoApp() {
  var packId by remember { mutableStateOf(StickerContentProvider.PACK_ID) }\n  var items by remember { mutableStateOf(refreshImages(packId)) }
  var selectedName by remember { mutableStateOf(items.lastOrNull()?.name.orEmpty()) }\n  LaunchedEffect(packId) { items=refreshImages(packId); selectedName=items.lastOrNull()?.name.orEmpty() }
  var audioLabel by remember { mutableStateOf("Escolha uma figurinha e associe um áudio.") }
  val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){ uri ->
   if(uri!=null) try {
    if(items.size>=30) error("O pacote já tem 30 figurinhas. Remova uma antes de adicionar outra.")
    if(items.any { it.readBytes().toString(Charsets.ISO_8859_1).contains("ANMF") }) error("Este pacote já contém figurinhas animadas. Use um pacote separado para figurinhas estáticas.")
    val original=contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: error("Imagem inválida")
    val square=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(square); canvas.drawColor(AndroidColor.TRANSPARENT)
    val scale=min(512f/original.width,512f/original.height)
    val w=original.width*scale; val h=original.height*scale
    canvas.drawBitmap(original,null,android.graphics.RectF((512-w)/2,(512-h)/2,(512+w)/2,(512+h)/2),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    original.recycle()
    val out=File(dir(packId),"gso_${System.currentTimeMillis()}.webp")
    val ok=saveWebp(square,out,100*1024)
    createTray(square,packId); square.recycle()
    if(!ok) error("A imagem ficou acima de 100 KB. Tente uma imagem mais simples.")
    items=refreshImages(packId)
    selectedName=out.name
    Toast.makeText(this,"Figurinha pronta: 512 × 512 WebP",Toast.LENGTH_SHORT).show()
   } catch(e:Exception){Toast.makeText(this,e.message ?: "Falha ao importar",Toast.LENGTH_LONG).show()}
  }
  val animatedPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){ uri ->
   if(uri!=null) try {
    if(items.any { !it.readBytes().toString(Charsets.ISO_8859_1).contains("ANMF") }) error("Este pacote de vídeos só aceita WebP animado.")
    if(items.size>=30) error("O pacote já tem 30 figurinhas.")
    val input=contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Não foi possível ler o WebP.")
    val header=input.take(12).toByteArray().toString(Charsets.ISO_8859_1)
    val chunks=input.toString(Charsets.ISO_8859_1)
    if(!header.startsWith("RIFF") || !header.endsWith("WEBP") || !chunks.contains("ANIM") || !chunks.contains("ANMF")) error("O arquivo não parece ser um WebP animado válido.")
    if(input.size>500*1024) error("A figurinha animada precisa ter até 500 KB.")
    val out=File(dir(packId),"gso_anim_${System.currentTimeMillis()}.webp")
    out.writeBytes(input)
    val preview=BitmapFactory.decodeByteArray(input,0,input.size)
    if(preview!=null){createTray(preview,packId);preview.recycle()}
    items=refreshImages(packId);selectedName=out.name
    Toast.makeText(this,"WebP animado importado. Agora associe o áudio.",Toast.LENGTH_LONG).show()
   } catch(e:Exception){Toast.makeText(this,e.message ?: "Falha ao importar animação",Toast.LENGTH_LONG).show()}
  }
  val audioPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){ uri ->
   if(uri!=null) try {
    val last=refreshImages(packId).firstOrNull { it.name==selectedName } ?: error("Toque em uma figurinha da lista para selecioná-la antes de adicionar o áudio.")
    val mime=contentResolver.getType(uri).orEmpty().lowercase()
    val ext=when { mime.contains("ogg") || mime.contains("opus") -> "opus"; mime.contains("mp4") || mime.contains("m4a") -> "m4a"; else -> "" }
    if(ext.isEmpty()) error("Escolha um arquivo OPUS (Ogg) ou M4A (AAC). MP3/WAV precisam ser convertidos.")
    val target=File(dir(packId),last.nameWithoutExtension+"."+ext)
    contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } } ?: error("Não foi possível ler o áudio.")
    if(target.length()>256*1024){target.delete();error("O áudio ultrapassa 256 KB. Escolha um arquivo menor.")}
    val retriever=MediaMetadataRetriever()
    val duration=try { retriever.setDataSource(target.absolutePath); retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L } finally { retriever.release() }
    if(duration<=0 || duration>10_000){target.delete();error("O áudio precisa ter no máximo 10 segundos e ser válido.")}
    val extractor=MediaExtractor()
    val audioCodecs=try {
     extractor.setDataSource(target.absolutePath)
     (0 until extractor.trackCount).mapNotNull { i -> extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) }.filter { it.startsWith("audio/") }
    } finally { extractor.release() }
    val codecOk=if(ext=="opus") audioCodecs.any { it=="audio/opus" } else audioCodecs.any { it=="audio/mp4a-latm" }
    if(!codecOk){target.delete();error(if(ext=="opus") "O arquivo Ogg não contém áudio Opus válido." else "O arquivo M4A não contém áudio AAC compatível.")}
    File(dir(packId),last.nameWithoutExtension+(if(ext=="opus") ".m4a" else ".opus")).delete()
    audioLabel="Áudio associado a ${last.name}: ${target.name}"
    Toast.makeText(this,"Som associado à figurinha selecionada!",Toast.LENGTH_SHORT).show()
   }catch(e:Exception){Toast.makeText(this,e.message ?: "Falha ao importar áudio",Toast.LENGTH_LONG).show()}
  }
  MaterialTheme(colorScheme=darkColorScheme(primary=Gold,background=Ink,surface=Panel)) {
   Surface(Modifier.fillMaxSize(),color=Ink) {
    LazyColumn(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
     item {
      Text("GABRIEL SANTOS OFICIAL",color=Gold,style=MaterialTheme.typography.labelLarge)
      Text("GSO FIGURINHAS",color=Color.White,style=MaterialTheme.typography.headlineLarge)
      Text("Figurinhas com Som",color=Color.LightGray)
      Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
       FilterChip(selected=packId==StickerContentProvider.PACK_ID,onClick={packId=StickerContentProvider.PACK_ID},label={Text("Estáticas")})
       FilterChip(selected=packId==StickerContentProvider.ANIMATED_PACK_ID,onClick={packId=StickerContentProvider.ANIMATED_PACK_ID},label={Text("Vídeos com som")})
      }
      Spacer(Modifier.height(10.dp))
      OutlinedButton(onClick={
       try { startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://gso-figurinhas-gallery-git-main-gabriel-santosofcs-projects.vercel.app/media-studio.html"))) }
       catch(e:Exception) { Toast.makeText(this@MainActivity,"Não foi possível abrir o GSO Media Studio.",Toast.LENGTH_LONG).show() }
      },modifier=Modifier.fillMaxWidth()){
       Icon(Icons.Default.VideoLibrary,null);Spacer(Modifier.width(8.dp));Text("Abrir GSO Media Studio")
      }
     }
     item {
      Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(22.dp)) {
       Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("Seu estúdio de figurinhas",color=Color.White,style=MaterialTheme.typography.titleLarge)
        Text("Imagens são ajustadas para 512 × 512 e WebP, respeitando o limite de 100 KB.",color=Color.LightGray)
        if(packId==StickerContentProvider.ANIMATED_PACK_ID) OutlinedButton(onClick={animatedPicker.launch(arrayOf("image/webp"))},modifier=Modifier.fillMaxWidth()){
         Icon(Icons.Default.VideoLibrary,null);Spacer(Modifier.width(8.dp));Text("Importar WebP animado do Media Studio")
        }
        if(packId==StickerContentProvider.PACK_ID) Button(onClick={imagePicker.launch("image/*")},modifier=Modifier.fillMaxWidth()){
         Icon(Icons.Default.Image,null);Spacer(Modifier.width(8.dp));Text("Adicionar imagem")
        }
        OutlinedButton(onClick={audioPicker.launch(arrayOf("audio/ogg","audio/mp4"))},modifier=Modifier.fillMaxWidth()){
         Icon(Icons.Default.GraphicEq,null);Spacer(Modifier.width(8.dp));Text("Adicionar som à figurinha selecionada")
        }
        Text(audioLabel,color=Gold,style=MaterialTheme.typography.bodySmall)
       }
      }
     }
     item { Row(verticalAlignment=Alignment.CenterVertically){Text("Meu pacote",color=Color.White,style=MaterialTheme.typography.titleLarge);Spacer(Modifier.weight(1f));Text("${items.size}/30",color=Gold)} }
     items(items.size){i ->
      val f=items[i]
      val sound=File(dir(packId),f.nameWithoutExtension+".opus").exists() || File(dir(packId),f.nameWithoutExtension+".m4a").exists()
      Card(onClick={selectedName=f.name},colors=CardDefaults.cardColors(containerColor=if(selectedName==f.name) Color(0xFF34303A) else Panel),shape=RoundedCornerShape(16.dp)){Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(f.name,color=Color.White);Text(if(sound)"COM SOM" else "SEM SOM",color=Gold,style=MaterialTheme.typography.labelSmall);if(selectedName==f.name) Text("SELECIONADA",color=Gold,style=MaterialTheme.typography.labelSmall)};IconButton(onClick={f.delete();File(dir(packId),f.nameWithoutExtension+".opus").delete();File(dir(packId),f.nameWithoutExtension+".m4a").delete();items=refreshImages(packId);if(selectedName==f.name) selectedName=items.lastOrNull()?.name.orEmpty();Toast.makeText(this@MainActivity,"Figurinha removida.",Toast.LENGTH_SHORT).show()}){Icon(Icons.Default.Delete,contentDescription="Excluir figurinha",tint=Color.LightGray)}}}
     }
     item {
      Button(onClick={
       if(items.size !in 3..30) Toast.makeText(this@MainActivity,"Adicione de 3 a 30 figurinhas.",Toast.LENGTH_LONG).show()
       else {
        val intent=Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").apply {
         putExtra("sticker_pack_id",packId);putExtra("sticker_pack_authority",BuildConfig.CONTENT_PROVIDER_AUTHORITY);putExtra("sticker_pack_name",if(packId==StickerContentProvider.ANIMATED_PACK_ID) "GSO Vídeos com Som" else "Gabriel Santos Oficial")
        }
        try{startActivity(intent)}catch(e:Exception){Toast.makeText(this@MainActivity,"WhatsApp não encontrado.",Toast.LENGTH_LONG).show()}
       }
      },modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Send,null);Spacer(Modifier.width(8.dp));Text("Adicionar pacote ao WhatsApp")}
      Text("Pacote estático: 3 a 30 figurinhas. Áudios: OPUS/M4A, até 10 s e 256 KB. O WhatsApp precisa suportar Sticker Sounds.",color=Color.LightGray,style=MaterialTheme.typography.bodySmall)
     }
    }
   }
  }
 }
}
