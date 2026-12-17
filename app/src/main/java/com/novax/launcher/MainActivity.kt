package com.novax.launcher

import android.content.Intent
import android.content.pm.ResolveInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF090A0C)
private val Gold = Color(0xFFD6B875)
private val Cream = Color(0xFFF4EBDD)
private val Muted = Color(0xFFAAA398)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovaXHome { packageName -> packageManager.getLaunchIntentForPackage(packageName)?.let(::startActivity) } }
    }
}

@Composable
private fun NovaXHome(onLaunch: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var query by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf(emptyList<ResolveInfo>()) }

    LaunchedEffect(Unit) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        apps = context.packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .sortedBy { it.loadLabel(context.packageManager).toString().lowercase(Locale.getDefault()) }
    }
    val filtered = apps.filter { it.loadLabel(context.packageManager).toString().contains(query, true) }
    val date = remember { SimpleDateFormat("EEEE، d MMMM", Locale("ar")).format(Date()) }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF171513), Ink, Color(0xFF101216))))) {
        Box(Modifier.align(Alignment.TopEnd).size(230.dp).offset(x = 95.dp, y = (-65).dp).background(Color(0x22D6B875), CircleShape))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("NOVAX", color = Gold, fontSize = 12.sp, letterSpacing = 4.sp, fontWeight = FontWeight.Bold)
                Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), color = Cream.copy(alpha = .85f), fontSize = 13.sp)
            }
            Spacer(Modifier.height(34.dp))
            Text("أهلاً بك", color = Muted, fontSize = 14.sp)
            Text("مساحتك. أسلوبك.", color = Cream, fontSize = 30.sp, fontWeight = FontWeight.Light)
            Text(date, color = Gold.copy(alpha = .9f), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(25.dp))
            GlassPanel(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("الوقت الآن", color = Muted, fontSize = 12.sp)
                        Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), color = Cream, fontSize = 43.sp, fontWeight = FontWeight.ExtraLight)
                        Text("تصميمك يبدأ من هنا", color = Gold, fontSize = 11.sp)
                    }
                    Box(Modifier.size(72.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0x44D6B875), Color(0x117F6740)))).border(1.dp, Gold.copy(alpha = .55f), CircleShape), contentAlignment = Alignment.Center) {
                        Text("NX", color = Gold, fontSize = 24.sp, fontWeight = FontWeight.Light, letterSpacing = 2.sp)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("ابحث عن تطبيق", color = Muted) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = Gold) }, singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Cream, unfocusedTextColor = Cream,
                    focusedBorderColor = Gold.copy(alpha = .65f), unfocusedBorderColor = Gold.copy(alpha = .22f),
                    cursorColor = Gold, focusedContainerColor = Color(0x331F2022), unfocusedContainerColor = Color(0x331F2022)
                )
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (showAll) "كل التطبيقات" else "تطبيقاتك", color = Cream, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(if (showAll) "الرئيسية" else "عرض الكل", color = Gold, fontSize = 12.sp, modifier = Modifier.clickable { showAll = !showAll })
            }
            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(columns = GridCells.Fixed(4), modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(if (showAll || query.isNotBlank()) filtered else filtered.take(8)) { app ->
                    val drawable = app.loadIcon(context.packageManager)
                    val bitmap = remember(app) {
                        val image = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
                        val canvas = android.graphics.Canvas(image)
                        drawable.setBounds(0, 0, 96, 96); drawable.draw(canvas); image
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onLaunch(app.activityInfo.packageName) }.padding(vertical = 3.dp)) {
                        Box(Modifier.size(53.dp).clip(RoundedCornerShape(19.dp)).background(Color(0x443F392C)).border(1.dp, Gold.copy(alpha = .24f), RoundedCornerShape(19.dp)), contentAlignment = Alignment.Center) {
                            androidx.compose.foundation.Image(bitmap.asImageBitmap(), null, Modifier.size(31.dp))
                        }
                        Text(app.loadLabel(context.packageManager).toString(), color = Cream.copy(alpha = .9f), fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
            GlassPanel(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    DockAction("التطبيقات", Icons.Default.Widgets) { showAll = true }
                    DockAction("التخصيص", Icons.Default.Settings) { showSettings = true }
                    DockAction("بحث", Icons.Default.Search) { query = "" }
                }
            }
        }
        if (showSettings) AlertDialog(
            onDismissRequest = { showSettings = false }, containerColor = Color(0xFF1A1917),
            titleContentColor = Cream, textContentColor = Muted, title = { Text("تخصيص NovaX") },
            text = { Text("مركز التخصيص المتقدم قيد التطوير. ستتمكن من تعديل الألوان والزجاج والأيقونات والخطوط ومواقع العناصر وحفظ تصاميمك.") },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("حسناً", color = Gold) } }
        )
    }
}

@Composable
private fun GlassPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(listOf(Color(0x553C3932), Color(0x2223262A), Color(0x44312B20))))
        .border(1.dp, Gold.copy(alpha = .28f), RoundedCornerShape(24.dp)).padding(17.dp), content = content)
}

@Composable
private fun DockAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 2.dp)) {
        Icon(icon, contentDescription = label, tint = Gold, modifier = Modifier.size(21.dp))
        Text(label, color = Cream.copy(alpha = .82f), fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
    }
}