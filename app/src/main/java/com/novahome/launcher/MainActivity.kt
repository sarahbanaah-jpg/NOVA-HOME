package com.novahome.launcher

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class HomeApp(val label: String, val packageName: String, val activityName: String, val icon: Drawable)

class MainActivity : ComponentActivity() {
    private fun installedApps(): List<HomeApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { info ->
                try { HomeApp(info.loadLabel(packageManager).toString(), info.activityInfo.packageName, info.activityInfo.name, info.loadIcon(packageManager)) }
                catch (_: Exception) { null }
            }
            .distinctBy { it.packageName + "/" + it.activityName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.decorView.systemUiVisibility = 0
        val apps = installedApps()
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF17153F)) {
                    NovaHomeScreen(
                        apps = apps,
                        onLaunch = { app ->
                            val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                                .setClassName(app.packageName, app.activityName)
                            try { startActivity(launch) } catch (_: Exception) { }
                        },
                        onLegacyRoute = { route ->
                            startActivity(Intent(this, LauncherActivity::class.java).putExtra("nova_route", route))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NovaHomeScreen(apps: List<HomeApp>, onLaunch: (HomeApp) -> Unit, onLegacyRoute: (String) -> Unit) {
    var drawerOpen by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = LocalTime.now(); delay(1000) } }
    val filtered = apps.filter { it.label.contains(search, ignoreCase = true) }
    val wallpaper = Brush.linearGradient(
        0f to Color(0xFF11144E), .36f to Color(0xFF542A99), .68f to Color(0xFF9B3E76), 1f to Color(0xFFFF8848)
    )

    Box(Modifier.fillMaxSize().background(wallpaper).pointerInput(drawerOpen) {
        detectVerticalDragGestures { _, delta ->
            if (delta < -18f) drawerOpen = true
            if (delta > 18f) drawerOpen = false
        }
    }) {
        // Abstract luminous ribbons give the wallpaper depth without relying on a static mockup.
        Box(Modifier.align(Alignment.TopEnd).offset(x = 95.dp, y = 110.dp).size(290.dp)
            .clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFFFFA04D).copy(alpha=.92f), Color(0xFFB33B82).copy(alpha=.35f), Color.Transparent))))
        Box(Modifier.align(Alignment.CenterStart).offset(x = (-155).dp, y = 170.dp).size(340.dp)
            .clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFFB88CFF).copy(alpha=.72f), Color(0xFF5835C7).copy(alpha=.25f), Color.Transparent))))

        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("NOVA HOME", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Spacer(Modifier.weight(1f))
                Text("☼  27°", color = Color.White.copy(alpha=.9f), fontSize = 14.sp,
                    modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha=.16f)).clickable { onLegacyRoute("settings") }.padding(horizontal=14.dp, vertical=8.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(now.format(DateTimeFormatter.ofPattern("h:mm")), color = Color.White, fontSize = 76.sp, fontWeight = FontWeight.Light, letterSpacing = (-3).sp)
                    Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), color = Color.White.copy(alpha=.92f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text("A fresh start. Make it yours.", color = Color.White.copy(alpha=.78f), fontSize = 12.sp, modifier = Modifier.padding(top=8.dp))
                }
                Column(Modifier.width(116.dp).clip(RoundedCornerShape(25.dp)).background(Color.White.copy(alpha=.19f)).padding(14.dp)) {
                    Text("☀", color = Color(0xFFFFD66B), fontSize = 29.sp)
                    Text("Weather", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Open forecast", color = Color.White.copy(alpha=.76f), fontSize = 11.sp)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top=18.dp).height(49.dp).clip(RoundedCornerShape(26.dp))
                .background(Color.White.copy(alpha=.23f)).padding(horizontal=15.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, contentDescription="Search", tint=Color.White)
                Spacer(Modifier.width(10.dp))
                BasicTextField(search, { search=it; if(it.isNotEmpty()) drawerOpen=true }, singleLine=true,
                    textStyle=TextStyle(color=Color.White,fontSize=14.sp), modifier=Modifier.weight(1f),
                    decorationBox={ inner -> Box { if(search.isEmpty()) Text("Search your apps…",color=Color.White.copy(alpha=.78f),fontSize=14.sp); inner() } })
                Text("⌕", color=Color.White, fontSize=23.sp, modifier=Modifier.clickable { drawerOpen=true })
            }
            Text("FAVOURITES", color=Color.White.copy(alpha=.92f), fontSize=10.sp, fontWeight=FontWeight.Bold, letterSpacing=1.8.sp,
                modifier=Modifier.padding(top=19.dp,bottom=10.dp))
            val preferred = listOf("phone", "camera", "message", "chrome", "gallery", "settings", "youtube", "whatsapp", "music", "play store", "clock", "contacts")
            val homeApps = preferred.mapNotNull { term -> apps.firstOrNull { it.packageName != "com.novahome.launcher" && (it.label.contains(term, true) || it.packageName.contains(term.replace(" ", ""), true)) } }
                .distinctBy { it.packageName + "/" + it.activityName }.take(12)
                .ifEmpty { apps.filter { it.packageName != "com.novahome.launcher" }.take(12) }
            LazyVerticalGrid(columns=GridCells.Fixed(4), modifier=Modifier.weight(1f, fill=false).heightIn(max=300.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp), horizontalArrangement=Arrangement.spacedBy(5.dp),
                userScrollEnabled=false) {
                items(homeApps, key={it.packageName+"/"+it.activityName}) { app -> AppTile(app) { onLaunch(app) } }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().height(94.dp).clip(RoundedCornerShape(25.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xAA7045F4),Color(0xAAE16B9B),Color(0xAAFF9A55))))
                .clickable { drawerOpen=true }.padding(horizontal=17.dp), verticalAlignment=Alignment.CenterVertically) {
                Text("⌂", color=Color.White, fontSize=42.sp, modifier=Modifier.padding(end=14.dp))
                Column(Modifier.weight(1f)) {
                    Text("NOVA HOME", color=Color.White, fontSize=17.sp,fontWeight=FontWeight.Bold)
                    Text("A beautiful home for everything", color=Color.White.copy(alpha=.88f),fontSize=11.sp)
                    Text("Swipe up to open your app library  ›", color=Color.White,fontSize=10.sp,modifier=Modifier.padding(top=5.dp))
                }
                Text("✦", color=Color.White.copy(alpha=.95f),fontSize=31.sp)
            }
            Spacer(Modifier.height(13.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Color.White.copy(alpha=.22f))
                .padding(horizontal=7.dp, vertical=10.dp), horizontalArrangement=Arrangement.SpaceEvenly, verticalAlignment=Alignment.CenterVertically) {
                DockItem("☎","Phone") { launchByLabel(apps,"phone",onLaunch) }
                DockItem("●","Messages") { launchByLabel(apps,"message",onLaunch) }
                DockItem("⠿","All apps") { drawerOpen=true }
                DockItem("◉","Browser") { launchByLabel(apps,"chrome",onLaunch) }
                DockItem("◎","Camera") { launchByLabel(apps,"camera",onLaunch) }
            }
            Spacer(Modifier.height(8.dp))
        }

        AnimatedVisibility(visible=drawerOpen) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.60f)).clickable { drawerOpen=false })
                Column(Modifier.fillMaxSize().padding(top=48.dp).clip(RoundedCornerShape(topStart=30.dp,topEnd=30.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xF21D2043),Color(0xF5101425)))).navigationBarsPadding()) {
                    Box(Modifier.align(Alignment.CenterHorizontally).padding(top=12.dp,bottom=12.dp).size(42.dp,4.dp).clip(CircleShape).background(Color.White.copy(alpha=.45f)))
                    Text("All apps",color=Color.White,fontSize=24.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(horizontal=20.dp,vertical=8.dp))
                    GlassSearch(search,{search=it},{})
                    LazyVerticalGrid(columns=GridCells.Fixed(4),contentPadding=PaddingValues(16.dp),
                        verticalArrangement=Arrangement.spacedBy(18.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        items(filtered,key={it.packageName+"/"+it.activityName}) { app -> AppTile(app) { onLaunch(app); drawerOpen=false } }
                    }
                }
            }
        }
    }
}

private fun launchByLabel(apps: List<HomeApp>, term: String, launch: (HomeApp)->Unit) {
    apps.firstOrNull { it.label.contains(term,true) || it.packageName.contains(term,true) }?.let(launch)
}

@Composable
private fun GlassSearch(value:String,onValue:(String)->Unit,onOpen:()->Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha=.17f)).padding(horizontal=16.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Icon(Icons.Default.Search,contentDescription="Search apps",tint=Color.White,modifier=Modifier.clickable { onOpen() })
        Spacer(Modifier.width(10.dp))
        BasicTextField(value,onValue,singleLine=true,textStyle=TextStyle(color=Color.White,fontSize=14.sp),modifier=Modifier.weight(1f),
            decorationBox={inner->Box { if(value.isEmpty()) Text("Search apps",color=Color.White.copy(alpha=.72f),fontSize=14.sp);inner() }})
    }
}

@Composable
private fun DockItem(symbol:String,title:String,onClick:()->Unit) {
    Column(Modifier.clip(RoundedCornerShape(17.dp)).clickable { onClick() }.padding(horizontal=8.dp,vertical=2.dp),
        horizontalAlignment=Alignment.CenterHorizontally) {
        Text(symbol,color=Color.White,fontSize=23.sp)
        Text(title,color=Color.White.copy(alpha=.9f),fontSize=9.sp)
    }
}

@Composable
private fun AppTile(app:HomeApp,onClick:()->Unit) {
    val bitmap=remember(app.packageName,app.activityName) { try { app.icon.toBitmap(144,144).asImageBitmap() } catch (_:Exception) { null } }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).clickable { onClick() }.padding(2.dp),
        horizontalAlignment=Alignment.CenterHorizontally) {
        if(bitmap!=null) Image(bitmap,contentDescription=app.label,modifier=Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)))
        else Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha=.25f)))
        Spacer(Modifier.height(4.dp))
        Text(app.label,color=Color.White,fontSize=10.sp,fontWeight=FontWeight.Medium,maxLines=1,textAlign=TextAlign.Center)
    }
}