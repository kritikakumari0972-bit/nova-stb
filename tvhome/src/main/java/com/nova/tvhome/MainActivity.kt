package com.nova.tvhome

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private const val PREFERENCES_NAME = "nova_home_preferences"
private const val KEY_THEME = "theme"
private const val KEY_MOTION = "motion"
private const val KEY_WALLPAPER = "wallpaper"

data class TvLaunchApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: Bitmap,
    val category: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF85E7D6),
                    secondary = Color(0xFF9DAAFF),
                    background = Color(0xFF10152D),
                    surface = Color(0xFF202B45),
                    onPrimary = Color(0xFF0B1726),
                    onBackground = Color(0xFFF5F7FF),
                    onSurface = Color(0xFFF5F7FF)
                )
            ) {
                NovaHomeScreen()
            }
        }
    }
}

@Composable
private fun NovaHomeScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val preferences = remember {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }
    var selectedTheme by remember {
        mutableStateOf(HomeTheme.from(preferences.getString(KEY_THEME, HomeTheme.AURORA.name)))
    }
    var motionEnabled by remember { mutableStateOf(preferences.getBoolean(KEY_MOTION, true)) }
    var wallpaperUri by remember { mutableStateOf(preferences.getString(KEY_WALLPAPER, null)) }
    var showPersonalize by remember { mutableStateOf(false) }

    val apps = remember {
        loadTvApps(context.packageManager, context.packageName)
    }

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            wallpaperUri = uri.toString()
            preferences.edit().putString(KEY_WALLPAPER, wallpaperUri).apply()
        }
    }

    val wallpaperBitmap by produceState<Bitmap?>(initialValue = null, key1 = wallpaperUri) {
        value = withContext(Dispatchers.IO) {
            wallpaperUri?.let { uriText ->
                runCatching { decodeWallpaper(context, Uri.parse(uriText)) }.getOrNull()
            }
        }
    }

    val ambientTransition = rememberInfiniteTransition(label = "nova-home-ambient")
    val ambientOffset by ambientTransition.animateFloat(
        initialValue = -24f,
        targetValue = 42f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient-offset"
    )
    val motionOffset = if (motionEnabled) ambientOffset else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(selectedTheme.backgroundStart),
                        Color(selectedTheme.backgroundMiddle),
                        Color(selectedTheme.backgroundEnd)
                    )
                )
            )
    ) {
        if (wallpaperBitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = wallpaperBitmap!!.asImageBitmap(),
                contentDescription = "Custom Nova Home wallpaper",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.46f
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x72081220))
        )
        Box(
            modifier = Modifier
                .offset(x = motionOffset.dp, y = (-95).dp)
                .size(420.dp)
                .blur(85.dp)
                .background(Color(selectedTheme.accent).copy(alpha = 0.18f), CircleShape)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-80).dp, y = 95.dp)
                .size(370.dp)
                .blur(80.dp)
                .background(Color(selectedTheme.backgroundEnd).copy(alpha = 0.7f), CircleShape)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 44.dp, vertical = 30.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        "NOVA HOME",
                        color = Color(selectedTheme.accent),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp
                    )
                    Text(
                        "Your TV. Your style.",
                        color = Color.White,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        apps.size.toString() + " launchable apps  •  " + selectedTheme.title + " theme",
                        color = Color(0xFFC2CBE0),
                        fontSize = 13.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { wallpaperPicker.launch(arrayOf("image/*")) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text("Wallpaper")
                    }
                    Button(
                        onClick = { showPersonalize = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(selectedTheme.accent),
                            contentColor = Color(0xFF0A1826)
                        )
                    ) {
                        Text("Personalize", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "YOUR APPS",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.18f))
                )
                Text(
                    "Select an app to open",
                    color = Color(0xFFAEBBD2),
                    fontSize = 12.sp
                )
            }

            if (apps.isEmpty()) {
                Surface(
                    color = Color(0x55202B45),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        "No TV-ready apps were found. Install compatible apps, then restart Nova Home.",
                        color = Color.White,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                apps.chunked(5).forEach { rowApps ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        rowApps.forEach { app ->
                            TvAppTile(
                                app = app,
                                accent = Color(selectedTheme.accent),
                                modifier = Modifier.weight(1f)
                            ) {
                                launchTvApp(context, app)
                            }
                        }
                        repeat(5 - rowApps.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "NOVA HOME  •  Made for the big screen",
                    color = Color(0xFF9EABC4),
                    fontSize = 11.sp,
                    letterSpacing = 1.sp
                )
                Text(
                    "Press Back to return to your previous screen",
                    color = Color(0xFF9EABC4),
                    fontSize = 11.sp
                )
            }
        }
    }

    if (showPersonalize) {
        AlertDialog(
            onDismissRequest = { showPersonalize = false },
            title = {
                Text("Make it yours", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Choose a color world", color = Color(0xFFB9C5DB), fontSize = 13.sp)
                    HomeTheme.entries.chunked(3).forEach { themeRow ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            themeRow.forEach { theme ->
                                Button(
                                    onClick = {
                                        selectedTheme = theme
                                        preferences.edit().putString(KEY_THEME, theme.name).apply()
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(theme.backgroundMiddle),
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text(
                                        if (selectedTheme == theme) "✓ " + theme.title else theme.title,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            repeat(3 - themeRow.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = motionEnabled,
                            onCheckedChange = {
                                motionEnabled = it
                                preferences.edit().putBoolean(KEY_MOTION, it).apply()
                            }
                        )
                        Column {
                            Text("Ambient motion", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("Slow background movement and focus animations", color = Color(0xFFB9C5DB), fontSize = 11.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            wallpaperPicker.launch(arrayOf("image/*"))
                            showPersonalize = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Choose a photo wallpaper")
                    }
                    if (wallpaperUri != null) {
                        TextButton(
                            onClick = {
                                wallpaperUri = null
                                preferences.edit().remove(KEY_WALLPAPER).apply()
                            }
                        ) {
                            Text("Remove custom wallpaper")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPersonalize = false }) {
                    Text("Done")
                }
            },
            containerColor = Color(0xFF18243A),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        )
    }
}

@Composable
private fun TvAppTile(
    app: TvLaunchApp,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember(app.packageName) { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.055f else 1f,
        animationSpec = tween(durationMillis = 170),
        label = "tile-focus-scale"
    )

    Card(
        onClick = onClick,
        modifier = modifier
            .padding(vertical = 6.dp)
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .focusable(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (focused) Color(0xFF354665) else Color(0xAA202B45)
        ),
        border = if (focused) androidx.compose.foundation.BorderStroke(2.dp, accent) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = if (focused) 12.dp else 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            androidx.compose.foundation.Image(
                bitmap = app.icon.asImageBitmap(),
                contentDescription = app.label,
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Fit
            )
            Text(
                app.label,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun launchTvApp(context: Context, app: TvLaunchApp) {
    val intent = Intent(Intent.ACTION_MAIN)
        .addCategory(app.category)
        .setClassName(app.packageName, app.activityName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure {
            Toast.makeText(context, "This app could not be opened on this TV.", Toast.LENGTH_SHORT).show()
        }
}

private fun loadTvApps(packageManager: PackageManager, ownPackage: String): List<TvLaunchApp> {
    val categories = listOf(
        Intent.CATEGORY_LEANBACK_LAUNCHER,
        Intent.CATEGORY_LAUNCHER
    )
    val found = linkedMapOf<String, TvLaunchApp>()

    categories.forEach { category ->
        val query = Intent(Intent.ACTION_MAIN).addCategory(category)
        queryLaunchActivities(packageManager, query).forEach { resolveInfo ->
            val activity = resolveInfo.activityInfo ?: return@forEach
            val packageName = activity.packageName
            if (packageName == ownPackage || packageName in found) return@forEach

            runCatching {
                val label = resolveInfo.loadLabel(packageManager)?.toString()
                    ?.takeIf { it.isNotBlank() } ?: packageName
                val icon = resolveInfo.loadIcon(packageManager).toIconBitmap()
                found[packageName] = TvLaunchApp(
                    packageName = packageName,
                    activityName = activity.name,
                    label = label,
                    icon = icon,
                    category = category
                )
            }
        }
    }

    return found.values.sortedBy { it.label.lowercase(Locale.ROOT) }
}

@Suppress("DEPRECATION")
private fun queryLaunchActivities(
    packageManager: PackageManager,
    intent: Intent
): List<ResolveInfo> {
    return if (Build.VERSION.SDK_INT >= 33) {
        packageManager.queryIntentActivities(
            intent,
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
        )
    } else {
        packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
    }
}

private fun Drawable.toIconBitmap(): Bitmap {
    val width = intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(192) ?: 96
    val height = intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(192) ?: 96
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val source = mutate()
    source.setBounds(0, 0, width, height)
    source.draw(canvas)
    return bitmap
}

private fun decodeWallpaper(context: Context, uri: Uri): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

    val targetWidth = 1920
    val targetHeight = 1080
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > targetWidth * 2 ||
        bounds.outHeight / sampleSize > targetHeight * 2
    ) {
        sampleSize *= 2
    }

    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}
