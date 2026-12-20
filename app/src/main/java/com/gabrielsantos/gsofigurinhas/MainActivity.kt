package com.gabrielsantos.gsofigurinhas

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.FileOutputStream

private val Ink=Color(0xFF101116)
private val Panel=Color(0xFF1B1D25)
private val Gold=Color(0xFFFFA33B)

class MainActivity:ComponentActivity() {
 private val packId=StickerContentProvider.PACK_ID
 private fun dir()=File(filesDir,"packs/$packId").apply { mkdirs() }
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent { GsoApp() }}
 @Composable private fun GsoApp() {
  var items by remember { mutableStateOf(dir().listFiles()?.filter { it.extension=="webp" } ?: emptyList()) }
  var audioLabel by remember { mutableStateOf("Nenhum áudio selecionado") }
  val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){ uri ->
   if(uri!=null) try {
    val bmp=contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: error("Imagem inválida")
    val out=File(dir(),"gso_${System.currentTimeMillis()}.webp")
    FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.WEBP_LOSSY,85,it) }; bmp.recycle()
    items=dir().listFiles()?.filter { it.extension=="webp" } ?: emptyList()
    Toast.makeText(this,"Figurinha adicionada",Toast.LENGTH_SHORT).show()
   } catch(e:Exception){Toast.makeText(this,e.message ?: "Falha ao importar",Toast.LENGTH_LONG).show()}
  }
  val audioPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){ uri ->
   if(uri!=null) try {
    val mime=contentResolver.getType(uri).orEmpty()
    val ext=if(mime.contains("ogg")) "opus" else if(mime.contains("mp4") || mime.contains("audio")) "m4a" else ""
    if(ext.isEmpty()) Toast.makeText(this,"Escolha áudio OPUS ou M4A",Toast.LENGTH_LONG).show()
    else {
     val target=File(dir(),"som_${System.currentTimeMillis()}.$ext")
     contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } }
     audioLabel=target.name
     Toast.makeText(this,"Áudio importado. Associação individual será habilitada na próxima etapa.",Toast.LENGTH_LONG).show()
    }
   }catch(e:Exception){Toast.makeText(this,"Não foi possível importar o áudio.",Toast.LENGTH_LONG).show()}
  }
  MaterialTheme(colorScheme=darkColorScheme(primary=Gold,background=Ink,surface=Panel)) {
   Surface(Modifier.fillMaxSize(),color=Ink) {
    LazyColumn(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
     item {
      Text("GABRIEL SANTOS OFICIAL",color=Gold,style=MaterialTheme.typography.labelLarge)
      Text("GSO FIGURINHAS",color=Color.White,style=MaterialTheme.typography.headlineLarge)
      Text("Figurinhas com Som",color=Color.LightGray)
     }
     item {
      Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(22.dp)) {
       Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("Seu estúdio de figurinhas",color=Color.White,style=MaterialTheme.typography.titleLarge)
        Text("Adicione imagens e prepare seu pacote para o WhatsApp.",color=Color.LightGray)
        Button(onClick={imagePicker.launch("image/*")},modifier=Modifier.fillMaxWidth()){
         Icon(Icons.Default.Image,null);Spacer(Modifier.width(8.dp));Text("Adicionar imagem")
        }
        OutlinedButton(onClick={audioPicker.launch(arrayOf("audio/ogg","audio/mp4","audio/*"))},modifier=Modifier.fillMaxWidth()){
         Icon(Icons.Default.GraphicEq,null);Spacer(Modifier.width(8.dp));Text("Escolher áudio")
        }
        Text(audioLabel,color=Gold,style=MaterialTheme.typography.bodySmall)
       }
      }
     }
     item { Row(verticalAlignment=Alignment.CenterVertically){Text("Meu pacote",color=Color.White,style=MaterialTheme.typography.titleLarge);Spacer(Modifier.weight(1f));Text("${items.size}/30",color=Gold)} }
     items(items.size){i -> Card(colors=CardDefaults.cardColors(containerColor=Panel)){Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically){Text(items[i].name,color=Color.White,modifier=Modifier.weight(1f));Text("WEBP",color=Gold)}}}
     item {
      Button(onClick={
       if(items.size !in 3..30) Toast.makeText(this@MainActivity,"Adicione de 3 a 30 figurinhas.",Toast.LENGTH_LONG).show()
       else {
        val intent=Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").apply {
         putExtra("sticker_pack_id",packId);putExtra("sticker_pack_authority",BuildConfig.CONTENT_PROVIDER_AUTHORITY);putExtra("sticker_pack_name","Gabriel Santos Oficial")
        }
        try{startActivity(intent)}catch(e:Exception){Toast.makeText(this@MainActivity,"WhatsApp não encontrado.",Toast.LENGTH_LONG).show()}
       }
      },modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Send,null);Spacer(Modifier.width(8.dp));Text("Adicionar pacote ao WhatsApp")}
      Text("O pacote exige de 3 a 30 figurinhas. A compatibilidade de áudio depende da versão do WhatsApp.",color=Color.LightGray,style=MaterialTheme.typography.bodySmall)
     }
    }
   }
  }
 }
}
