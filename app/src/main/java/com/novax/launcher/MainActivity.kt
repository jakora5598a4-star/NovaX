package com.novax.launcher

import android.content.Intent
import android.content.ComponentName
import android.content.pm.ResolveInfo
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import org.json.JSONObject
import androidx.compose.ui.viewinterop.AndroidView
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

private val Ink = Color(0xFF090A0C)
private val Cream = Color(0xFFF4EBDD)
private val Muted = Color(0xFFAAA398)
private val Accents = listOf(Color(0xFFD6B875), Color(0xFFB9A0E8), Color(0xFF76C7B7), Color(0xFF86AEEA), Color(0xFFE49B9B), Color(0xFFE5D6B8))

class MainActivity : ComponentActivity() {
    private lateinit var widgetHost: AppWidgetHost

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetHost = AppWidgetHost(this, 2048)
        val prefs = getSharedPreferences("novax_settings", 0)
        val legacyWidgetId = prefs.getInt("widget_id", -1)
        if (prefs.getString("widget_ids", null) == null && legacyWidgetId >= 0) {
            prefs.edit().putString("widget_ids", legacyWidgetId.toString()).remove("widget_id").apply()
        }
        val widgetIds = prefs.getString("widget_ids", "")!!.split(",").mapNotNull { it.toIntOrNull() }
        val wallpaperBitmap = prefs.getString("wallpaperUri", null)?.let { uri -> loadWallpaperBitmap(Uri.parse(uri)) }
        val widgetViews = widgetIds.mapNotNull { id -> runCatching {
            val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)
            if (info != null) id to widgetHost.createView(this, id, info).apply { setAppWidget(id, info) } else null
        }.getOrNull() }
        setContent {
            NovaXHome(
                launch = { pkg -> packageManager.getLaunchIntentForPackage(pkg)?.let(::startActivity) },
                addWidget = {
                    val id = widgetHost.allocateAppWidgetId()
                    startActivityForResult(Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id), 44)
                },
                widgetViews = widgetViews,
                wallpaperBitmap = wallpaperBitmap,
                chooseWallpaper = { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), 47) },
                clearWallpaper = { getSharedPreferences("novax_settings", 0).edit().remove("wallpaperUri").apply(); recreate() },
                exportSettings = { startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").putExtra(Intent.EXTRA_TITLE, "NovaX-settings.json").addCategory(Intent.CATEGORY_OPENABLE), 48) },
                importSettings = { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE), 49) },
                removeWidget = { id ->
                    widgetHost.deleteAppWidgetId(id)
                    val ids = getSharedPreferences("novax_settings", 0).getString("widget_ids", "")!!.split(",").mapNotNull { it.toIntOrNull() }.filterNot { it == id }
                    getSharedPreferences("novax_settings", 0).edit().putString("widget_ids", ids.joinToString(",")).apply()
                    recreate()
                }
            )
        }
    }

    private fun loadWallpaperBitmap(uri: Uri): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val sample = maxOf(1, maxOf(bounds.outWidth / 1600, bounds.outHeight / 2600))
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }.getOrNull()

    override fun onStart() { super.onStart(); runCatching { widgetHost.startListening() } }
    override fun onStop() { runCatching { widgetHost.stopListening() }; super.onStop() }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 48 || requestCode == 49) {
            if (resultCode == RESULT_OK) {
                val uri = data?.data
                if (uri != null) runCatching {
                    val prefs = getSharedPreferences("novax_settings", 0)
                    if (requestCode == 48) {
                        contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(JSONObject(prefs.all).toString(2)) }
                    } else {
                        val json = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Empty settings file")
                        val obj = JSONObject(json)
                        val editor = prefs.edit().clear()
                        val keys = obj.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            when (val value = obj.get(key)) {
                                is Boolean -> editor.putBoolean(key, value)
                                is Int -> editor.putInt(key, value)
                                is Long -> editor.putLong(key, value)
                                is Number -> editor.putFloat(key, value.toFloat())
                                is String -> editor.putString(key, value)
                            }
                        }
                        editor.apply()
                        recreate()
                    }
                }
            }
            return
        }
        if (requestCode == 47) {
            if (resultCode == RESULT_OK) {
                val uri = data?.data ?: return
                runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                getSharedPreferences("novax_settings", 0).edit().putString("wallpaperUri", uri.toString()).apply()
                recreate()
            }
            return
        }
        if (requestCode != 44 && requestCode != 45 && requestCode != 46) return
        val id = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
        if (id < 0) return
        if (resultCode != RESULT_OK) { widgetHost.deleteAppWidgetId(id); return }
        val manager = AppWidgetManager.getInstance(this)
        val provider = if (requestCode == 44) {
            @Suppress("DEPRECATION")
            (data?.getParcelableExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER) as? ComponentName)
        } else manager.getAppWidgetInfo(id)?.provider
        if (provider == null) { widgetHost.deleteAppWidgetId(id); return }
        if (requestCode == 44 && !manager.bindAppWidgetIdIfAllowed(id, provider)) {
            startActivityForResult(Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider), 45)
            return
        }
        val info = manager.getAppWidgetInfo(id)
        if (info == null) { widgetHost.deleteAppWidgetId(id); return }
        if (requestCode != 46 && info.configure != null) {
            startActivityForResult(Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                .setComponent(info.configure).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id), 46)
            return
        }
        val prefs = getSharedPreferences("novax_settings", 0)
        val ids = prefs.getString("widget_ids", "")!!.split(",").mapNotNull { it.toIntOrNull() }.toMutableList()
        if (id !in ids) ids.add(id)
        prefs.edit().putString("widget_ids", ids.joinToString(",")).apply()
        recreate()
    }
}

@Composable
private fun NovaXHome(launch: (String) -> Unit, addWidget: () -> Unit, widgetViews: List<Pair<Int, AppWidgetHostView>>, wallpaperBitmap: Bitmap?, chooseWallpaper: () -> Unit, clearWallpaper: () -> Unit, exportSettings: () -> Unit, importSettings: () -> Unit, removeWidget: (Int) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("novax_settings", 0) }
    var query by remember { mutableStateOf("") }
    var all by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf(emptyList<ResolveInfo>()) }
    var selectedApp by remember { mutableStateOf<ResolveInfo?>(null) }
    var pinnedPackage by remember { mutableStateOf(prefs.getString("pinnedPackage", "") ?: "") }
    val savedOrder = remember { prefs.getString("appOrder", "")?.split("|")?.filter { it.isNotBlank() } ?: emptyList() }
    val appOrder = remember { mutableStateListOf<String>().apply { addAll(savedOrder) } }
    var draggingPackage by remember { mutableStateOf<String?>(null) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    val gridState = rememberLazyGridState()
    var accentIndex by remember { mutableIntStateOf(prefs.getInt("accent", 0).coerceIn(0, 5)) }
    var columns by remember { mutableIntStateOf(prefs.getInt("columns", 4).coerceIn(3, 6)) }
    var glass by remember { mutableFloatStateOf(prefs.getFloat("glass", .34f).coerceIn(.12f, .72f)) }
    var iconSize by remember { mutableFloatStateOf(prefs.getFloat("iconSize", 52f).coerceIn(40f, 72f)) }
    var showLabels by remember { mutableStateOf(prefs.getBoolean("showLabels", true)) }
    var backgroundStyle by remember { mutableIntStateOf(prefs.getInt("backgroundStyle", 0).coerceIn(0, 3)) }
    var compactMode by remember { mutableStateOf(prefs.getBoolean("compactMode", false)) }
    var iconShape by remember { mutableIntStateOf(prefs.getInt("iconShape", 1).coerceIn(0, 2)) }
    var fontStyle by remember { mutableIntStateOf(prefs.getInt("fontStyle", 0).coerceIn(0, 2)) }
    var glow by remember { mutableFloatStateOf(prefs.getFloat("glow", 22f).coerceIn(0f, 48f)) }
    var wallpaperAlpha by remember { mutableFloatStateOf(prefs.getFloat("wallpaperAlpha", .32f).coerceIn(.05f, .85f)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val accent = Accents[accentIndex]
    val systemDark = isSystemInDarkTheme()
    val textColor = if (systemDark) Cream else Color(0xFF28251F)
    val secondaryText = if (systemDark) Muted else Color(0xFF70695E)
    val iconShapes = listOf(RoundedCornerShape(0.dp), RoundedCornerShape(18.dp), CircleShape)
    val appFont = listOf(FontFamily.Default, FontFamily.Serif, FontFamily.Monospace)[fontStyle]
    val clock = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)) }
    val date = remember(now) { SimpleDateFormat("EEEE، d MMMM", Locale("ar")).format(Date(now)) }

    fun refresh() {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        apps = ctx.packageManager.queryIntentActivities(i, 0)
            .filter { it.activityInfo.packageName != ctx.packageName }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(ctx.packageManager).toString().lowercase(Locale.getDefault()) }
    }
    LaunchedEffect(Unit) { refresh(); while (true) { now = System.currentTimeMillis(); delay(30_000) } }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(apps) {
        val installed = apps.map { it.activityInfo.packageName }
        appOrder.removeAll { it !in installed }
        installed.filterNot { it in appOrder }.forEach { appOrder.add(it) }
        prefs.edit().putString("appOrder", appOrder.joinToString("|")).apply()
    }
    val orderedApps = apps.sortedWith(compareBy<ResolveInfo> {
        val index = appOrder.indexOf(it.activityInfo.packageName)
        if (it.activityInfo.packageName == pinnedPackage) -2 else if (index >= 0) index else Int.MAX_VALUE
    }.thenBy { it.loadLabel(ctx.packageManager).toString().lowercase(Locale.getDefault()) })
    val matches = orderedApps.filter { it.loadLabel(ctx.packageManager).toString().contains(query.trim(), true) || it.activityInfo.packageName.contains(query.trim(), true) }
    val shown = if (all || query.isNotBlank()) matches else matches.take(8)

    val backgrounds = listOf(listOf(Color(0xFF171513), Ink, Color(0xFF101216)), listOf(Color(0xFF182522), Color(0xFF080F10), Color(0xFF101A19)), listOf(Color(0xFF211A2A), Color(0xFF0B0A10), Color(0xFF17111D)), listOf(Color(0xFF252016), Color(0xFF090A0C), Color(0xFF17140F)))
    CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = appFont)) {
    val lightBackgrounds = listOf(
        listOf(Color(0xFFF4F0E8), Color(0xFFE7E0D4), Color(0xFFF7F4ED)),
        listOf(Color(0xFFEAF3EF), Color(0xFFD9E9E1), Color(0xFFF5FAF7)),
        listOf(Color(0xFFF1ECF7), Color(0xFFE3D9F0), Color(0xFFFAF7FD)),
        listOf(Color(0xFFF7F0E1), Color(0xFFEDE0C6), Color(0xFFFFFAF0))
    )
    val activeBackground = if (systemDark) backgrounds[backgroundStyle] else lightBackgrounds[backgroundStyle]
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(activeBackground)).pointerInput(all) {
        var distance = 0f
        detectHorizontalDragGestures(
            onHorizontalDrag = { change, amount -> distance += amount; change.consume() },
            onDragEnd = { if (distance < -55f) all = true else if (distance > 55f) all = false; distance = 0f }
        )
    }) {
        if (wallpaperBitmap != null) {
            androidx.compose.foundation.Image(wallpaperBitmap.asImageBitmap(), null, Modifier.fillMaxSize().blur(glow.dp), contentScale = androidx.compose.ui.layout.ContentScale.Crop, alpha = wallpaperAlpha)
        }
        Box(Modifier.align(Alignment.TopEnd).size(240.dp).offset(x = 100.dp, y = (-70).dp).background(accent.copy(alpha = .10f), CircleShape).blur(glow.dp))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("NOVAX", color = accent, fontSize = 12.sp, letterSpacing = 4.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(clock, color = textColor, fontSize = 14.sp)
                    Spacer(Modifier.width(12.dp))
                    Icon(Icons.Default.Refresh, "تحديث", tint = accent, modifier = Modifier.size(19.dp).clickable { refresh() })
                }
            }
            Spacer(Modifier.height(25.dp))
            Column(Modifier.fillMaxWidth().heightIn(min = 100.dp).pointerInput(all) {
                var dragDistance = 0f
                detectVerticalDragGestures(
                    onVerticalDrag = { change, amount ->
                        dragDistance += amount
                        change.consume()
                    },
                    onDragEnd = {
                        if (dragDistance > 55f) all = true
                        else if (dragDistance < -55f) all = false
                    },
                    onDragCancel = { dragDistance = 0f }
                )
            }) {
                Text("أهلاً بك", color = secondaryText, fontSize = 14.sp)
                Text("مساحتك. أسلوبك.", color = textColor, fontSize = 29.sp, fontWeight = FontWeight.Light)
                Text(date, color = accent, fontSize = 13.sp, modifier = Modifier.padding(top = 7.dp))
            }
            Spacer(Modifier.height(20.dp))
            widgetViews.forEach { widgetEntry ->
                val (widgetId, widget) = widgetEntry
                Panel(accent, glass, Modifier.fillMaxWidth(), systemDark) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { removeWidget(widgetId) }) { Text("إزالة الأداة", color = accent) }
                    }
                    AndroidView(factory = { widget }, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp))
                }
                Spacer(Modifier.height(10.dp))
            }
            Panel(accent, glass, Modifier.fillMaxWidth(), systemDark) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("الوقت الآن", color = secondaryText, fontSize = 12.sp)
                        Text(clock, color = textColor, fontSize = 42.sp, fontWeight = FontWeight.ExtraLight)
                        Text("كل شيء في مكانه", color = accent, fontSize = 11.sp)
                    }
                    Box(Modifier.size(70.dp).clip(CircleShape).background(accent.copy(alpha = .18f)).border(1.dp, accent.copy(alpha = .6f), CircleShape), contentAlignment = Alignment.Center) {
                        Text("NX", color = accent, fontSize = 23.sp, letterSpacing = 2.sp)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("ابحث عن تطبيق", color = secondaryText) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = accent) },
                trailingIcon = { if (query.isNotEmpty()) Text("مسح", color = accent, modifier = Modifier.clickable { query = "" }.padding(8.dp)) },
                singleLine = true, shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = textColor, unfocusedTextColor = textColor, focusedBorderColor = accent, unfocusedBorderColor = accent.copy(alpha = .25f), cursorColor = accent, focusedContainerColor = if (systemDark) Color(0x331F2022) else Color.White.copy(alpha = .42f), unfocusedContainerColor = if (systemDark) Color(0x331F2022) else Color.White.copy(alpha = .42f))
            )
            Spacer(Modifier.height(15.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (query.isNotBlank()) "نتائج البحث" else if (all) "كل التطبيقات" else "تطبيقاتك", color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(if (all) "الرئيسية" else "عرض الكل", color = accent, fontSize = 12.sp, modifier = Modifier.clickable { all = !all })
            }
            Spacer(Modifier.height(10.dp))
            if (shown.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(if (apps.isEmpty()) "جارٍ تحميل التطبيقات..." else "لا توجد تطبيقات مطابقة", color = secondaryText)
                }
            } else {
                LazyVerticalGrid(state = gridState, columns = GridCells.Fixed(columns), modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(if (compactMode) 7.dp else 15.dp)) {
                    items(shown, key = { it.activityInfo.packageName }) { app ->
                        val packageName = app.activityInfo.packageName
                        val dragModifier = Modifier.pointerInput(packageName) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { draggingPackage = packageName; dragDelta = Offset.Zero },
                                onDragEnd = {
                                    draggingPackage = null
                                    prefs.edit().putString("appOrder", appOrder.joinToString("|")).apply()
                                },
                                onDragCancel = { draggingPackage = null; dragDelta = Offset.Zero },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragDelta += amount
                                    val current = gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == draggingPackage }
                                    if (current != null) {
                                        val cx = current.offset.x + current.size.width / 2 + dragDelta.x
                                        val cy = current.offset.y + current.size.height / 2 + dragDelta.y
                                        val target = gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                            cx >= item.offset.x && cx <= item.offset.x + item.size.width &&
                                            cy >= item.offset.y && cy <= item.offset.y + item.size.height
                                        }
                                        val from = appOrder.indexOf(packageName)
                                        val targetKey = target?.key as? String
                                        val to = if (targetKey != null) appOrder.indexOf(targetKey) else -1
                                        if (from >= 0 && to >= 0 && from != to) {
                                            val moved = appOrder.removeAt(from)
                                            appOrder.add(to.coerceIn(0, appOrder.size), moved)
                                            dragDelta = Offset.Zero
                                        } else if (from < 0) {
                                            appOrder.add(packageName)
                                        }
                                    }
                                }
                            )
                        }
                        val icon = app.loadIcon(ctx.packageManager)
                        val bmp = remember(app) {
                            val b = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
                            icon.setBounds(0, 0, 96, 96); icon.draw(android.graphics.Canvas(b)); b
                        }
                        Column(Modifier.fillMaxWidth().then(dragModifier).clickable { launch(app.activityInfo.packageName) }.padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(iconSize.dp).clip(iconShapes[iconShape]).background(Color(0x443F392C)).border(1.dp, accent.copy(alpha = .25f), iconShapes[iconShape]), contentAlignment = Alignment.Center) {
                                androidx.compose.foundation.Image(bmp.asImageBitmap(), null, Modifier.size(34.dp))
                                Icon(Icons.Default.MoreVert, "خيارات التطبيق", tint = accent, modifier = Modifier.align(Alignment.TopEnd).size(19.dp).clickable { selectedApp = app })
                            }
                            if (showLabels) Text(app.loadLabel(ctx.packageManager).toString(), color = textColor, fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
            Panel(accent, glass, Modifier.fillMaxWidth().padding(bottom = 10.dp), systemDark) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    Dock("التطبيقات", Icons.Default.Apps, accent, textColor) { all = true; query = "" }
                    Dock("التخصيص", Icons.Default.Settings, accent, textColor) { settings = true }
                    Dock("بحث", Icons.Default.Search, accent, textColor) { all = true; query = "" }
                    Dock("أداة", Icons.Default.Widgets, accent, textColor) { addWidget() }
                }
            }
        }
        if (selectedApp != null) AlertDialog(
            onDismissRequest = { selectedApp = null }, containerColor = if (systemDark) Color(0xFF1A1917) else Color(0xFFF7F3EA),
            title = { Text(selectedApp!!.loadLabel(ctx.packageManager).toString(), color = textColor) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("اختر الإجراء المطلوب لهذا التطبيق.", color = secondaryText)
                    TextButton(onClick = {
                        val pkg = selectedApp!!.activityInfo.packageName
                        selectedApp = null
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }) { Text("معلومات التطبيق", color = accent) }
                    TextButton(onClick = {
                        val pkg = selectedApp!!.activityInfo.packageName
                        selectedApp = null
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }) { Text("إلغاء تثبيت التطبيق", color = Color(0xFFE49B9B)) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pinnedPackage = if (pinnedPackage == selectedApp!!.activityInfo.packageName) "" else selectedApp!!.activityInfo.packageName
                    prefs.edit().putString("pinnedPackage", pinnedPackage).apply()
                    selectedApp = null
                }) { Text(if (pinnedPackage == selectedApp!!.activityInfo.packageName) "إزالة من البداية" else "نقل إلى البداية", color = accent) }
            },
            dismissButton = { TextButton(onClick = { selectedApp = null }) { Text("إلغاء", color = secondaryText) } }
        )
        if (settings) AlertDialog(
            onDismissRequest = { settings = false }, containerColor = if (systemDark) Color(0xFF1A1917) else Color(0xFFF7F3EA),
            title = { Text("تخصيص NovaX", color = textColor) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("لون الواجهة", color = textColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Accents.forEachIndexed { n, c ->
                            Box(Modifier.size(31.dp).clip(CircleShape).background(c).border(if (accentIndex == n) 3.dp else 1.dp, if (accentIndex == n) Cream else c, CircleShape).clickable {
                                accentIndex = n; prefs.edit().putInt("accent", n).apply()
                            })
                        }
                    }
                    Text("أعمدة التطبيقات: $columns", color = textColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        (3..6).forEach { n -> FilterChip(selected = columns == n, onClick = { columns = n; prefs.edit().putInt("columns", n).apply() }, label = { Text("$n") }) }
                    }
                    Text("حجم الأيقونات: ${iconSize.toInt()}", color = textColor)
                    Slider(value = iconSize, onValueChange = { iconSize = it; prefs.edit().putFloat("iconSize", it).apply() }, valueRange = 40f..72f, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("إظهار أسماء التطبيقات", color = textColor)
                        Switch(checked = showLabels, onCheckedChange = { showLabels = it; prefs.edit().putBoolean("showLabels", it).apply() })
                    }
                    Text("شكل أيقونات التطبيقات", color = textColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("مربع", "مستدير", "دائري").forEachIndexed { n, name ->
                            FilterChip(selected = iconShape == n, onClick = { iconShape = n; prefs.edit().putInt("iconShape", n).apply() }, label = { Text(name) })
                        }
                    }
                    Text("صورة خلفية مخصصة", color = textColor)
                    Text("وضوح صورة الخلفية: ${(wallpaperAlpha * 100).toInt()}%", color = textColor)
                    Slider(value = wallpaperAlpha, onValueChange = { wallpaperAlpha = it; prefs.edit().putFloat("wallpaperAlpha", it).apply() }, valueRange = .05f.. .85f, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = chooseWallpaper) { Text("اختيار صورة", color = accent) }
                        TextButton(onClick = clearWallpaper) { Text("إزالة الصورة", color = accent) }
                    }
                    Text("نسخ احتياطي واستعادة", color = textColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = exportSettings) { Text("تصدير الإعدادات", color = accent) }
                        TextButton(onClick = importSettings) { Text("استيراد الإعدادات", color = accent) }
                    }
                    Text("نوع الخط", color = textColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("افتراضي", "كلاسيكي", "تقني").forEachIndexed { n, name ->
                            FilterChip(selected = fontStyle == n, onClick = { fontStyle = n; prefs.edit().putInt("fontStyle", n).apply() }, label = { Text(name) })
                        }
                    }
                    Text("خلفية الواجهة", color = textColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("أسود", "زمردي", "بنفسجي", "ذهبي").forEachIndexed { n, name ->
                            FilterChip(selected = backgroundStyle == n, onClick = { backgroundStyle = n; prefs.edit().putInt("backgroundStyle", n).apply() }, label = { Text(name) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("تخطيط مضغوط", color = textColor)
                        Switch(checked = compactMode, onCheckedChange = { compactMode = it; prefs.edit().putBoolean("compactMode", it).apply() })
                    }
                    Text("شفافية الزجاج: "+(glass * 100).toInt()+"%", color = textColor)
                    Slider(value = glass, onValueChange = { glass = it; prefs.edit().putFloat("glass", it).apply() }, valueRange = .12f.. .72f, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
                    Text("توهج الواجهة: ${glow.toInt()}", color = textColor)
                    Slider(value = glow, onValueChange = { glow = it; prefs.edit().putFloat("glow", it).apply() }, valueRange = 0f..48f, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
                    Text("اسحب أفقياً للتبديل بين الرئيسية ودرج التطبيقات، واسحب رأس الصفحة للأسفل لفتح التطبيقات.", color = secondaryText, fontSize = 12.sp)
                    Text("يتم حفظ اختياراتك تلقائياً على هذا الهاتف.", color = secondaryText, fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { settings = false }) { Text("تم", color = accent) } }
        )
    }
    }
}

@Composable
private fun Panel(accent: Color, opacity: Float, modifier: Modifier = Modifier, dark: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(if (dark) listOf(Color(0xFF3C3932).copy(alpha = opacity), Color(0xFF23262A).copy(alpha = opacity * .65f), Color(0xFF312B20).copy(alpha = opacity)) else listOf(Color.White.copy(alpha = opacity.coerceIn(.12f, .82f)), Color(0xFFE8E1D5).copy(alpha = (opacity * .82f).coerceIn(.10f, .75f)), Color.White.copy(alpha = (opacity + .12f).coerceIn(.18f, .90f)))))
        .border(1.dp, accent.copy(alpha = .30f), RoundedCornerShape(24.dp)).padding(16.dp), content = content)
}

@Composable
private fun Dock(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Color, textColor: Color, click: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = click).padding(horizontal = 12.dp, vertical = 2.dp)) {
        Icon(icon, label, tint = accent, modifier = Modifier.size(21.dp))
        Text(label, color = textColor.copy(alpha = .86f), fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
