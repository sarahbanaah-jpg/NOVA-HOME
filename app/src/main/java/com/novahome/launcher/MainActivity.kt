package com.novahome.launcher

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class HomeApp(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: Drawable
)

class MainActivity : ComponentActivity() {
    private val appsState = mutableStateOf<List<HomeApp>>(emptyList())

    private fun queryInstalledApps(): List<HomeApp> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return try {
            packageManager.queryIntentActivities(launcherIntent, 0)
                .mapNotNull { info ->
                    val activity = info.activityInfo ?: return@mapNotNull null
                    if (!activity.exported || activity.packageName == packageName) return@mapNotNull null
                    try {
                        HomeApp(
                            label = info.loadLabel(packageManager)?.toString()?.trim().orEmpty()
                                .ifEmpty { activity.packageName },
                            packageName = activity.packageName,
                            activityName = activity.name,
                            icon = info.loadIcon(packageManager)
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
                .distinctBy { it.packageName + "/" + it.activityName }
                .sortedBy { it.label.lowercase(Locale.getDefault()) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.decorView.systemUiVisibility = 0
        appsState.value = queryInstalledApps()

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF17153F)) {
                    NovaHomeScreen(
                        apps = appsState.value,
                        onRefreshApps = { appsState.value = queryInstalledApps() },
                        onLaunch = { app ->
                            val launchIntent = Intent(Intent.ACTION_MAIN)
                                .addCategory(Intent.CATEGORY_LAUNCHER)
                                .setClassName(app.packageName, app.activityName)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            try {
                                startActivity(launchIntent)
                            } catch (_: Exception) {
                                // A package may be removed between discovery and launch.
                                appsState.value = queryInstalledApps()
                            }
                        },
                        onLegacyRoute = { route ->
                            startActivity(
                                Intent(this, LauncherActivity::class.java)
                                    .putExtra("nova_route", route)
                            )
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        appsState.value = queryInstalledApps()
    }
}

@Composable
private fun NovaHomeScreen(
    apps: List<HomeApp>,
    onRefreshApps: () -> Unit,
    onLaunch: (HomeApp) -> Unit,
    onLegacyRoute: (String) -> Unit
) {
    var drawerOpen by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(1000L)
        }
    }
    BackHandler(enabled = drawerOpen) { drawerOpen = false }

    val wallpaper = Brush.linearGradient(
        0f to Color(0xFF10144B),
        0.34f to Color(0xFF542B9A),
        0.68f to Color(0xFF9A3E79),
        1f to Color(0xFFFF8B4D)
    )
    val filteredApps = remember(apps, search) {
        apps.filter { it.label.contains(search.trim(), ignoreCase = true) }
    }
    val preferredTerms = listOf(
        listOf("phone", "dialer", "contacts"),
        listOf("message", "sms"),
        listOf("camera"),
        listOf("chrome", "browser", "internet"),
        listOf("gallery", "photos"),
        listOf("settings"),
        listOf("youtube"),
        listOf("whatsapp"),
        listOf("music", "spotify"),
        listOf("play store", "app market"),
        listOf("clock"),
        listOf("files", "file manager")
    )
    val favourites = remember(apps) {
        val used = mutableSetOf<String>()
        val selected = preferredTerms.mapNotNull { aliases ->
            apps.firstOrNull { app ->
                app.packageName !in used &&
                    aliases.any { term ->
                        app.label.contains(term, true) ||
                            app.packageName.contains(term.replace(" ", ""), true)
                    }
            }?.also { used.add(it.packageName) }
        }
        (selected + apps.filter { it.packageName !in used }).take(12)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(wallpaper)
            .pointerInput(drawerOpen) {
                var dragDistance = 0f
                detectVerticalDragGestures(
                    onVerticalDrag = { change, amount ->
                        dragDistance += amount
                        if (dragDistance < -72f) drawerOpen = true
                        if (dragDistance > 72f) drawerOpen = false
                        change.consume()
                    },
                    onDragEnd = { dragDistance = 0f },
                    onDragCancel = { dragDistance = 0f }
                )
            }
    ) {
        // Soft radial highlights create depth while keeping the wallpaper lightweight.
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 105.dp, y = 105.dp)
                .size(300.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFFFFA34F).copy(alpha = 0.92f),
                            Color(0xFFB23B83).copy(alpha = 0.36f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-165).dp, y = 170.dp)
                .size(350.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFFB88CFF).copy(alpha = 0.72f),
                            Color(0xFF5835C7).copy(alpha = 0.24f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "NOVA HOME",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.35.sp
                )
                Spacer(Modifier.weight(1f))
                Box {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Launcher menu",
                        tint = Color.White,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable { menuOpen = true }
                            .padding(9.dp)
                    )
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Settings") },
                            onClick = { menuOpen = false; onLegacyRoute("settings") }
                        )
                        DropdownMenuItem(
                            text = { Text("Account") },
                            onClick = { menuOpen = false; onLegacyRoute("account") }
                        )
                        DropdownMenuItem(
                            text = { Text("Check for updates") },
                            onClick = { menuOpen = false; onLegacyRoute("updates") }
                        )
                        DropdownMenuItem(
                            text = { Text("Refresh apps") },
                            onClick = { menuOpen = false; onRefreshApps() }
                        )
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        now.format(DateTimeFormatter.ofPattern("h:mm", Locale.getDefault())),
                        color = Color.White,
                        fontSize = 76.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-3).sp,
                        maxLines = 1
                    )
                    Text(
                        LocalDate.now().format(
                            DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())
                        ),
                        color = Color.White.copy(alpha = 0.94f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "A fresh start. Make it yours.",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                Column(
                    Modifier
                        .width(112.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                        .padding(13.dp)
                ) {
                    Text("✦", color = Color(0xFFFFD66B), fontSize = 27.sp)
                    Text(
                        "Your space",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Personalise your home",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 10.sp
                    )
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 19.dp)
                    .height(50.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color.White.copy(alpha = 0.22f))
                    .padding(horizontal = 15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.White)
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    value = search,
                    onValueChange = {
                        search = it
                        if (it.isNotEmpty()) drawerOpen = true
                    },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box {
                            if (search.isEmpty()) {
                                Text(
                                    "Search your apps…",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 14.sp
                                )
                            }
                            inner()
                        }
                    }
                )
                Text(
                    "⌕",
                    color = Color.White,
                    fontSize = 23.sp,
                    modifier = Modifier.clickable { drawerOpen = true }
                )
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "FAVOURITES",
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "All apps  ›",
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 11.sp,
                    modifier = Modifier.clickable { drawerOpen = true }
                )
            }

            favourites.chunked(4).forEach { rowApps ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    rowApps.forEach { app ->
                        Box(Modifier.weight(1f)) {
                            AppTile(app) { onLaunch(app) }
                        }
                    }
                    repeat(4 - rowApps.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .height(88.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xAA7045F4),
                                Color(0xAAE16B9B),
                                Color(0xAAFF9A55)
                            )
                        )
                    )
                    .clickable { drawerOpen = true }
                    .padding(horizontal = 17.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("⌂", color = Color.White, fontSize = 40.sp)
                Column(Modifier.weight(1f).padding(start = 13.dp)) {
                    Text(
                        "NOVA HOME",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "A beautiful home for everything",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 11.sp
                    )
                    Text(
                        "Swipe up to open your app library  ›",
                        color = Color.White,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Text("✦", color = Color.White, fontSize = 29.sp)
            }

        }
            Row(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(Color.White.copy(alpha = 0.22f))
                    .padding(horizontal = 5.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockItem("☎", "Phone") { launchByLabel(apps, listOf("phone", "dialer"), onLaunch) }
                DockItem("●", "Messages") { launchByLabel(apps, listOf("message", "sms"), onLaunch) }
                DockItem("⠿", "All apps") { drawerOpen = true }
                DockItem("◉", "Browser") { launchByLabel(apps, listOf("chrome", "browser"), onLaunch) }
                DockItem("◎", "Camera") { launchByLabel(apps, listOf("camera"), onLaunch) }
            }
        }

        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xF20D1024))
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Your apps",
                            color = Color.White,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${filteredApps.size} applications",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        "Close  ×",
                        color = Color.White,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.13f))
                            .clickable { drawerOpen = false }
                            .padding(horizontal = 15.dp, vertical = 9.dp)
                    )
                }
                GlassSearch(search, { search = it })
                if (filteredApps.isEmpty()) {
                    Text(
                        if (apps.isEmpty()) "No launchable apps were found." else "No apps match your search.",
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.padding(24.dp)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = filteredApps,
                            key = { it.packageName + "/" + it.activityName }
                        ) { app ->
                            AppTile(app) {
                                onLaunch(app)
                                drawerOpen = false
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun launchByLabel(
    apps: List<HomeApp>,
    terms: List<String>,
    launch: (HomeApp) -> Unit
) {
    apps.firstOrNull { app ->
        terms.any { term ->
            app.label.contains(term, true) ||
                app.packageName.contains(term.replace(" ", ""), true)
        }
    }?.let(launch)
}

@Composable
private fun GlassSearch(value: String, onValue: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(49.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, contentDescription = "Search apps", tint = Color.White)
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onValue,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text("Search all apps", color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp)
                    }
                    inner()
                }
            }
        )
    }
}

@Composable
private fun DockItem(symbol: String, title: String, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(17.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(symbol, color = Color.White, fontSize = 23.sp)
        Text(title, color = Color.White.copy(alpha = 0.92f), fontSize = 9.sp)
    }
}

@Composable
private fun AppTile(app: HomeApp, onClick: () -> Unit) {
    val bitmap = remember(app.packageName, app.activityName) {
        try {
            app.icon.toBitmap(144, 144).asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .clickable { onClick() }
            .padding(horizontal = 2.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = app.label,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
            )
        } else {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.25f))
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            app.label,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}
