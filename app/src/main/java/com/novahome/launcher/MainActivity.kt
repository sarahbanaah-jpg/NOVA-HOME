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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
        val apps = installedApps()
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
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
    val wallpaper = Brush.linearGradient(listOf(Color(0xFF302C55), Color(0xFF171D35), Color(0xFF101725), Color(0xFF3A263F)))

    Box(Modifier.fillMaxSize().background(wallpaper).pointerInput(drawerOpen) {
        detectVerticalDragGestures { _, delta ->
            if (delta < -18f) drawerOpen = true
            if (delta > 18f) drawerOpen = false
        }
    }) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("nova", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                GlassPill("•••", Modifier.clickable { onLegacyRoute("settings") })
            }
            Spacer(Modifier.height(32.dp))
            Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), color = Color.White, fontSize = 68.sp, fontWeight = FontWeight.Light, letterSpacing = (-2).sp)
            Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), color = Color.White.copy(alpha = .78f), fontSize = 14.sp)
            Spacer(Modifier.height(25.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = .13f)).padding(horizontal = 17.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("A little space for everything", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Your apps, right where you need them", color = Color.White.copy(alpha = .68f), fontSize = 12.sp)
                }
                Text("✦", color = Color(0xFFC9D9FF), fontSize = 25.sp)
            }
            Spacer(Modifier.height(18.dp))
            GlassSearch(search, { search = it }, { drawerOpen = true })
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color.White.copy(alpha = .17f)).padding(horizontal = 5.dp, vertical = 11.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                DockItem("⚙", "Settings") { onLegacyRoute("settings") }
                DockItem("◎", "Account") { onLegacyRoute("account") }
                DockItem("↻", "Updates") { onLegacyRoute("updates") }
                DockItem("▦", "Apps") { drawerOpen = true }
            }
            Spacer(Modifier.height(14.dp))
        }

        AnimatedVisibility(visible = drawerOpen) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .58f)).clickable { drawerOpen = false })
                Column(Modifier.fillMaxSize().padding(top = 58.dp).clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xF21C2438), Color(0xF5101421))))
                    .navigationBarsPadding()) {
                    Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp, bottom = 12.dp).size(42.dp, 4.dp).clip(CircleShape).background(Color.White.copy(alpha = .42f)))
                    Text("All apps", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                    GlassSearch(search, { search = it }, {})
                    LazyVerticalGrid(columns = GridCells.Fixed(4), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filtered, key = { it.packageName + it.activityName }) { app ->
                            AppTile(app) { onLaunch(app); drawerOpen = false }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassPill(text: String, modifier: Modifier = Modifier) {
    Box(modifier.clip(CircleShape).background(Color.White.copy(alpha = .17f)).padding(horizontal = 16.dp, vertical = 9.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, fontSize = 17.sp)
    }
}

@Composable
private fun GlassSearch(value: String, onValue: (String) -> Unit, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(26.dp)).background(Color.White.copy(alpha = .18f)).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Search, contentDescription = "Search apps", tint = Color.White.copy(alpha = .9f), modifier = Modifier.clickable { onOpen() })
        Spacer(Modifier.width(10.dp))
        BasicTextField(value, onValue, singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 15.sp), modifier = Modifier.weight(1f), decorationBox = { inner ->
            Box { if (value.isEmpty()) Text("Search apps", color = Color.White.copy(alpha = .72f), fontSize = 15.sp); inner() }
        })
    }
}

@Composable
private fun DockItem(symbol: String, title: String, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(17.dp)).clickable { onClick() }.padding(horizontal = 11.dp, vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(symbol, color = Color.White, fontSize = 21.sp)
        Text(title, color = Color.White.copy(alpha = .86f), fontSize = 10.sp)
    }
}

@Composable
private fun AppTile(app: HomeApp, onClick: () -> Unit) {
    val bitmap = remember(app.packageName, app.activityName) { try { app.icon.toBitmap(144, 144).asImageBitmap() } catch (_: Exception) { null } }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onClick() }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (bitmap != null) Image(bitmap, contentDescription = app.label, modifier = Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)))
        else Box(Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(Color.Gray))
        Spacer(Modifier.height(6.dp))
        Text(app.label, color = Color.White, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center)
    }
}
