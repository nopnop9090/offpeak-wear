package io.github.nopnop9090.offpeakwear

import android.content.SharedPreferences
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val TWO_PI_F = (PI * 2.0).toFloat()
private val HALF_PI_F = (PI / 2.0).toFloat()
private val TNUM = TextStyle(fontFeatureSettings = "tnum")

enum class Provider { DEEPSEEK, MINIMAX }

class SettingsActions(
    val onPalette: (Palette) -> Unit,
    val onTz: (TzView) -> Unit,
    val onKeepScreenOn: (Boolean) -> Unit,
    val onCheckUpdate: () -> Unit,
    val onDownloadUpdate: (ReleaseInfo) -> Unit,
    val onOpenInstaller: (ReleaseInfo, File) -> Unit
)

private const val PAGE_COUNT = 5

@Composable
fun OffPeakApp(prefs: SharedPreferences, window: Window) {
    var paletteId by remember { mutableStateOf(prefs.getString("palette", null) ?: Palettes.all.first().id) }
    var tzView by remember {
        mutableStateOf(
            runCatching { TzView.valueOf(prefs.getString("tz", null) ?: TzView.LOCAL.name) }
                .getOrDefault(TzView.LOCAL)
        )
    }
    var keepScreenOn by remember { mutableStateOf(prefs.getBoolean("keepScreenOn", true)) }
    val palette = Palettes.byId(paletteId)

    LaunchedEffect(keepScreenOn) {
        if (keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Ticking clock: only changes state once per second.
    var nowSec by remember { mutableStateOf(System.currentTimeMillis() / 1000L) }
    LaunchedEffect(Unit) {
        while (true) {
            val s = System.currentTimeMillis() / 1000L
            if (s != nowSec) nowSec = s
            delay(120L)
        }
    }
    val now = Instant.ofEpochSecond(nowSec)

    // ---- manual update flow ----
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }

    fun checkForUpdate() {
        val st = updateState
        if (st is UpdateState.Checking || st is UpdateState.Downloading) return
        updateState = UpdateState.Checking
        scope.launch {
            try {
                val rel = Updater.fetchLatestRelease()
                updateState = if (isNewerVersion(rel.version, BuildConfig.VERSION_NAME)) {
                    UpdateState.Available(rel)
                } else {
                    UpdateState.UpToDate(BuildConfig.VERSION_NAME, rel.version)
                }
            } catch (e: Updater.UpdateException) {
                updateState = UpdateState.Error(e.message ?: "Update-Check fehlgeschlagen")
            } catch (e: Exception) {
                updateState = UpdateState.Error("Update-Check fehlgeschlagen")
            }
        }
    }

    fun downloadUpdate(rel: ReleaseInfo) {
        updateState = UpdateState.Downloading(rel, null)
        scope.launch {
            try {
                val file = Updater.downloadApk(context, rel) { p ->
                    updateState = UpdateState.Downloading(rel, p)
                }
                updateState = UpdateState.Ready(rel, file)
            } catch (e: Updater.UpdateException) {
                updateState = UpdateState.Error(e.message ?: "Download fehlgeschlagen")
            } catch (e: Exception) {
                updateState = UpdateState.Error("Download fehlgeschlagen")
            }
        }
    }

    fun openInstaller(rel: ReleaseInfo, file: File) {
        when (val r = Updater.installApk(context, file)) {
            is Updater.InstallResult.NeedsPermission -> updateState = UpdateState.NeedsPermission(rel, file)
            is Updater.InstallResult.Failed -> updateState = UpdateState.Error(r.message)
            Updater.InstallResult.Launched -> Unit
        }
    }

    val actions = SettingsActions(
        onPalette = { p ->
            paletteId = p.id
            prefs.edit().putString("palette", p.id).apply()
        },
        onTz = { tz ->
            tzView = tz
            prefs.edit().putString("tz", tz.name).apply()
        },
        onKeepScreenOn = { on ->
            keepScreenOn = on
            prefs.edit().putBoolean("keepScreenOn", on).apply()
        },
        onCheckUpdate = { checkForUpdate() },
        onDownloadUpdate = { rel -> downloadUpdate(rel) },
        onOpenInstaller = { rel, file -> openInstaller(rel, file) }
    )

    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    Box(Modifier.fillMaxSize().background(palette.bg)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1
        ) { page ->
            when (page) {
                0 -> OverviewPage(now, tzView, palette)
                1 -> ProviderPage(Provider.DEEPSEEK, now, tzView, palette)
                2 -> ProviderPage(Provider.MINIMAX, now, tzView, palette)
                3 -> WeekPage(now, tzView, palette)
                else -> SettingsPage(now, tzView, palette, keepScreenOn, updateState, actions)
            }
        }
        PagerDots(
            current = pagerState.currentPage,
            count = PAGE_COUNT,
            palette = palette,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 9.dp)
        )
    }
}

// ---------------------------------------------------------------------------
// Pages
// ---------------------------------------------------------------------------

@Composable
private fun OverviewPage(now: Instant, view: TzView, palette: Palette) {
    val zdt = now.atZone(view.zone())
    val timeText = "${pad2(zdt.hour)}:${pad2(zdt.minute)}"
    val dsStatus = if (deepseekPeak(now)) "PEAK" to palette.peak else "OFF-PEAK" to palette.off
    val mmStatus = if (minimaxOffPeak(now)) "OFF-PEAK" to palette.off else "STANDARD" to palette.std
    val pattern = typicalPattern(now, view)

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "OFF-PEAK TRACKER",
            color = palette.accent,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.3.sp,
            maxLines = 1
        )
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            DualRing(pattern, now, view, palette, Modifier.fillMaxSize())
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(108.dp)
            ) {
                Text(
                    text = timeText,
                    color = palette.text,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    style = TNUM
                )
                Text(
                    text = view.shortLabel(now),
                    color = palette.muted,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                StatusLine("DeepSeek", dsStatus.first, dsStatus.second)
                Spacer(Modifier.height(1.dp))
                StatusLine("MiniMax", mmStatus.first, mmStatus.second)
            }
        }
        Spacer(Modifier.height(26.dp))
    }
}

@Composable
private fun StatusLine(name: String, status: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(4.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(2.5.dp))
        Text(
            text = "$name $status",
            color = color,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun ProviderPage(provider: Provider, now: Instant, view: TzView, palette: Palette) {
    val expensive: (Instant) -> Boolean = when (provider) {
        Provider.DEEPSEEK -> ::deepseekPeak
        Provider.MINIMAX -> ::minimaxStandard
    }
    val isExpensive = expensive(now)
    val statusText: String
    val statusColor: Color
    val targetNext: String
    when (provider) {
        Provider.DEEPSEEK -> if (isExpensive) {
            statusText = "PEAK"; statusColor = palette.peak; targetNext = "OFF-PEAK"
        } else {
            statusText = "OFF-PEAK"; statusColor = palette.off; targetNext = "PEAK"
        }
        Provider.MINIMAX -> if (isExpensive) {
            statusText = "STANDARD"; statusColor = palette.std; targetNext = "OFF-PEAK"
        } else {
            statusText = "OFF-PEAK"; statusColor = palette.off; targetNext = "STANDARD"
        }
    }

    val sw = nextSwitch(now, expensive)
    val countdown = sw?.let { fmtCountdown(it.at.epochSecond - now.epochSecond) } ?: "—"
    val pattern = typicalPattern(now, view)
    val flags = if (provider == Provider.DEEPSEEK) pattern.dsPeak else pattern.mmOff
    val holiday = if (provider == Provider.DEEPSEEK) holidayAt(now) else null
    val title = when (provider) {
        Provider.DEEPSEEK -> if (holiday != null) "${holiday.cn} · FEIERTAG" else "DEEPSEEK FLASH"
        Provider.MINIMAX -> "MINIMAX LLM"
    }
    val nextEventText = if (sw != null) "→ $targetNext ab ${fmtViewEvent(sw.at, view)}" else "—"

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            color = if (holiday != null) palette.hol else palette.accent,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.3.sp,
            maxLines = 1
        )
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            SingleRing(flags, provider, now, view, palette, Modifier.fillMaxSize())
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(112.dp)
            ) {
                Text(
                    text = statusText,
                    color = statusColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    maxLines = 1
                )
                Text(
                    text = countdown,
                    color = palette.text,
                    fontSize = if (countdown.length > 8) 17.sp else 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    style = TNUM
                )
                Text(
                    text = view.shortLabel(now),
                    color = palette.muted,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
        Text(
            text = nextEventText,
            color = palette.muted,
            fontSize = 8.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 26.dp)
        )
    }
}

@Composable
private fun WeekPage(now: Instant, view: TzView, palette: Palette) {
    var provider by remember { mutableStateOf(Provider.DEEPSEEK) }
    val zone = view.zone()
    val today = now.atZone(zone).toLocalDate()
    val hourNow = now.atZone(zone).hour
    val textMeasurer = rememberTextMeasurer()

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.Center) {
            ProviderChip("DeepSeek", provider == Provider.DEEPSEEK, palette) { provider = Provider.DEEPSEEK }
            Spacer(Modifier.width(5.dp))
            ProviderChip("MiniMax", provider == Provider.MINIMAX, palette) { provider = Provider.MINIMAX }
        }
        Spacer(Modifier.height(5.dp))
        Column(Modifier.width(158.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(34.dp))
                Canvas(Modifier.weight(1f).height(9.dp)) {
                    val style = TextStyle(color = palette.muted, fontSize = 7.sp, fontWeight = FontWeight.Medium)
                    listOf(0 to "00", 6 to "06", 12 to "12", 18 to "18").forEach { (h, label) ->
                        val x = ((h + 0.5f) / 24f) * size.width
                        val layout = textMeasurer.measure(AnnotatedString(label), style = style)
                        drawText(layout, topLeft = Offset(x - layout.size.width / 2f, (size.height - layout.size.height) / 2f))
                    }
                }
            }
            Spacer(Modifier.height(1.dp))
            for (d in 0 until 7) {
                val date = today.plusDays(d.toLong())
                val rowHoliday = provider == Provider.DEEPSEEK && (0 until 24).any { h ->
                    holidayAt(zonedHourInstant(date, h, zone).plusSeconds(1800)) != null
                }
                Row(
                    Modifier.fillMaxWidth().height(15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${weekdayShort(date)} ${pad2(date.dayOfMonth)}.${pad2(date.monthValue)}.",
                        color = when {
                            d == 0 -> palette.accent
                            rowHoliday -> palette.hol
                            else -> palette.muted
                        },
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.width(34.dp)
                    )
                    Canvas(Modifier.weight(1f).height(11.dp)) {
                        val cw = size.width / 24f
                        val gap = 1.1.dp.toPx()
                        val cr = CornerRadius(1.3.dp.toPx(), 1.3.dp.toPx())
                        val strokeW = 1.dp.toPx()
                        for (h in 0 until 24) {
                            val t = zonedHourInstant(date, h, zone).plusSeconds(1800)
                            val col = when (provider) {
                                Provider.DEEPSEEK -> if (deepseekPeak(t)) palette.peak else palette.off
                                Provider.MINIMAX -> if (minimaxOffPeak(t)) palette.off else palette.std
                            }
                            val x = h * cw + gap / 2f
                            val w = (cw - gap).coerceAtLeast(1f)
                            drawRoundRect(
                                color = col,
                                topLeft = Offset(x, 0f),
                                size = Size(w, size.height),
                                cornerRadius = cr
                            )
                            if (provider == Provider.DEEPSEEK && holidayAt(t) != null) {
                                drawRoundRect(
                                    color = palette.hol,
                                    topLeft = Offset(x, 0f),
                                    size = Size(w, size.height),
                                    cornerRadius = cr,
                                    style = Stroke(width = strokeW)
                                )
                            }
                            if (d == 0 && h == hourNow) {
                                drawRoundRect(
                                    color = palette.text,
                                    topLeft = Offset(x, 0f),
                                    size = Size(w, size.height),
                                    cornerRadius = cr,
                                    style = Stroke(width = 1.1.dp.toPx())
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun SettingsPage(
    now: Instant,
    view: TzView,
    palette: Palette,
    keepScreenOn: Boolean,
    updateState: UpdateState,
    actions: SettingsActions
) {
    val scroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(start = 28.dp, end = 28.dp, top = 42.dp, bottom = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SectionTitle("Farbschema", palette)
        Spacer(Modifier.height(4.dp))
        Palettes.all.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                row.forEachIndexed { idx, p ->
                    if (idx > 0) Spacer(Modifier.width(5.dp))
                    ThemeChip(p, selected = p.id == palette.id, current = palette) { actions.onPalette(p) }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        Spacer(Modifier.height(4.dp))
        SectionTitle("Zeitzone", palette)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            SelectChip("Lokal", view == TzView.LOCAL, palette) { actions.onTz(TzView.LOCAL) }
            Spacer(Modifier.width(5.dp))
            SelectChip("PST", view == TzView.PST, palette) { actions.onTz(TzView.PST) }
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            SelectChip("Beijing", view == TzView.BEIJING, palette) { actions.onTz(TzView.BEIJING) }
            Spacer(Modifier.width(5.dp))
            SelectChip("UTC", view == TzView.UTC, palette) { actions.onTz(TzView.UTC) }
        }

        Spacer(Modifier.height(10.dp))
        SectionTitle("Anzeige", palette)
        Spacer(Modifier.height(4.dp))
        SelectChip("Display an halten", keepScreenOn, palette) { actions.onKeepScreenOn(!keepScreenOn) }

        Spacer(Modifier.height(10.dp))
        SectionTitle("Update", palette)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Version ${BuildConfig.VERSION_NAME} · ${BuildConfig.UPDATE_REPO}",
            color = palette.muted,
            fontSize = 7.5.sp,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        UpdateSection(updateState, palette, actions)

        Spacer(Modifier.height(10.dp))
        SectionTitle("Nächste Feiertage (CN)", palette)
        Spacer(Modifier.height(3.dp))
        val today = beijingDate(now)
        val upcoming = CN_HOLIDAYS.filter { !it.to.isBefore(today) }.take(3)
        if (upcoming.isEmpty()) {
            Text("Keine Feiertage in der Liste ab heute.", color = palette.muted, fontSize = 8.sp)
        } else {
            upcoming.forEach { h ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${h.cn} · ${fmtHolidayRange(h)}",
                        color = palette.text,
                        fontSize = 8.sp,
                        maxLines = 1
                    )
                    Text(
                        text = holidayRelativeLabel(h, today),
                        color = palette.hol,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(2.dp))
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "DeepSeek Flash: Peak Mo–Fr 01–04 & 06–10 UTC, nicht an chinesischen Feiertagen. " +
                "MiniMax LLM: Off-Peak täglich 15–01 UTC.",
            color = palette.muted,
            fontSize = 7.5.sp,
            textAlign = TextAlign.Center,
            lineHeight = 11.sp
        )
    }
}

// ---------------------------------------------------------------------------
// Ring canvases
// ---------------------------------------------------------------------------

private fun DrawScope.drawSegment(
    cx: Float,
    cy: Float,
    r: Float,
    stroke: Float,
    hourIndex: Int,
    gapDeg: Float,
    color: Color
) {
    val start = hourIndex * 15f - 90f + gapDeg / 2f
    val sweep = 15f - gapDeg
    val topLeft = Offset(cx - r, cy - r)
    val arcSize = Size(r * 2f, r * 2f)
    // soft glow layer
    drawArc(
        color = color.copy(alpha = 0.16f),
        startAngle = start,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = stroke * 2.1f, cap = StrokeCap.Round)
    )
    drawArc(
        color = color,
        startAngle = start,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = stroke, cap = StrokeCap.Round)
    )
}

@Composable
private fun DualRing(pattern: Pattern, now: Instant, view: TzView, palette: Palette, modifier: Modifier) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier) {
        val half = size.minDimension / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rOuter = half * 0.82f
        val strokeOuter = half * 0.090f
        val rInner = half * 0.64f
        val strokeInner = half * 0.080f
        val gapDeg = 1.8f

        for (i in 0 until 24) {
            drawSegment(cx, cy, rOuter, strokeOuter, i, gapDeg, if (pattern.dsPeak[i]) palette.peak else palette.off)
        }
        for (i in 0 until 24) {
            drawSegment(cx, cy, rInner, strokeInner, i, gapDeg, if (pattern.mmOff[i]) palette.off else palette.std)
        }

        val labelR = rOuter + strokeOuter / 2f + 5.5.dp.toPx()
        val labelStyle = TextStyle(color = palette.muted, fontSize = 7.sp, fontWeight = FontWeight.Medium)
        listOf(0 to "00", 6 to "06", 12 to "12", 18 to "18").forEach { (h, label) ->
            val ang = (h / 24f) * TWO_PI_F - HALF_PI_F
            val px = cx + labelR * cos(ang)
            val py = cy + labelR * sin(ang)
            val layout = textMeasurer.measure(AnnotatedString(label), style = labelStyle)
            drawText(layout, topLeft = Offset(px - layout.size.width / 2f, py - layout.size.height / 2f))
        }

        val zdt = now.atZone(view.zone())
        val hNow = zdt.hour + zdt.minute / 60f + zdt.second / 3600f
        val angNow = (hNow / 24f) * TWO_PI_F - HALF_PI_F
        fun marker(r: Float, stroke: Float) {
            val mx = cx + r * cos(angNow)
            val my = cy + r * sin(angNow)
            drawCircle(color = palette.bg, radius = stroke * 0.78f, center = Offset(mx, my))
            drawCircle(color = palette.text, radius = stroke * 0.36f, center = Offset(mx, my))
        }
        marker(rOuter, strokeOuter)
        marker(rInner, strokeInner)
    }
}

@Composable
private fun SingleRing(
    flags: BooleanArray,
    provider: Provider,
    now: Instant,
    view: TzView,
    palette: Palette,
    modifier: Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier) {
        val half = size.minDimension / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = half * 0.77f
        val stroke = half * 0.115f
        val gapDeg = 1.8f

        for (i in 0 until 24) {
            val col = when (provider) {
                Provider.DEEPSEEK -> if (flags[i]) palette.peak else palette.off
                Provider.MINIMAX -> if (flags[i]) palette.off else palette.std
            }
            drawSegment(cx, cy, r, stroke, i, gapDeg, col)
        }

        val labelR = r + stroke / 2f + 6.5.dp.toPx()
        val labelStyle = TextStyle(color = palette.muted, fontSize = 8.sp, fontWeight = FontWeight.Medium)
        listOf(0 to "00", 6 to "06", 12 to "12", 18 to "18").forEach { (h, label) ->
            val ang = (h / 24f) * TWO_PI_F - HALF_PI_F
            val px = cx + labelR * cos(ang)
            val py = cy + labelR * sin(ang)
            val layout = textMeasurer.measure(AnnotatedString(label), style = labelStyle)
            drawText(layout, topLeft = Offset(px - layout.size.width / 2f, py - layout.size.height / 2f))
        }

        val zdt = now.atZone(view.zone())
        val hNow = zdt.hour + zdt.minute / 60f + zdt.second / 3600f
        val angNow = (hNow / 24f) * TWO_PI_F - HALF_PI_F
        val mx = cx + r * cos(angNow)
        val my = cy + r * sin(angNow)
        drawCircle(color = palette.bg, radius = stroke * 0.78f, center = Offset(mx, my))
        drawCircle(color = palette.text, radius = stroke * 0.36f, center = Offset(mx, my))
    }
}

// ---------------------------------------------------------------------------
// Small building blocks
// ---------------------------------------------------------------------------

@Composable
private fun PagerDots(current: Int, count: Int, palette: Palette, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { i ->
            val selected = i == current
            Box(
                Modifier
                    .size(width = if (selected) 11.dp else 4.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) palette.accent else palette.muted.copy(alpha = 0.45f))
            )
        }
    }
}

@Composable
private fun ProviderChip(text: String, selected: Boolean, palette: Palette, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) palette.panel else Color.Transparent)
            .border(1.dp, if (selected) palette.accent else palette.border, shape)
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) palette.text else palette.muted,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun SectionTitle(text: String, palette: Palette) {
    Text(
        text = text.uppercase(Locale.GERMANY),
        color = palette.muted,
        fontSize = 7.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        maxLines = 1
    )
}

@Composable
private fun ThemeChip(p: Palette, selected: Boolean, current: Palette, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) current.panel else Color.Transparent)
            .border(1.dp, if (selected) current.accent else current.border, shape)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(11.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(p.off, p.accent, p.peak)))
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = p.name,
            color = if (selected) current.text else current.muted,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun SelectChip(text: String, selected: Boolean, palette: Palette, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) palette.panel else Color.Transparent)
            .border(1.dp, if (selected) palette.accent else palette.border, shape)
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) palette.text else palette.muted,
            fontSize = 9.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun PillButton(
    text: String,
    palette: Palette,
    filled: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    val bg = if (filled) {
        palette.accent.copy(alpha = if (enabled) 0.20f else 0.07f)
    } else {
        palette.panel.copy(alpha = if (enabled) 1f else 0.5f)
    }
    val borderColor = if (filled) palette.accent.copy(alpha = if (enabled) 0.85f else 0.3f) else palette.border
    val fg = when {
        !enabled -> palette.muted
        filled -> palette.text
        else -> palette.muted
    }
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ProgressBar(progress: Float?, palette: Palette) {
    Box(
        Modifier
            .width(130.dp)
            .height(5.dp)
            .clip(RoundedCornerShape(50))
            .background(palette.panel)
            .border(1.dp, palette.border, RoundedCornerShape(50))
    ) {
        Box(
            Modifier
                .fillMaxWidth((progress ?: 0f).coerceIn(0f, 1f))
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.accent)
        )
    }
}

@Composable
private fun UpdateSection(state: UpdateState, palette: Palette, actions: SettingsActions) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        when (state) {
            is UpdateState.Idle -> {
                Text(
                    text = "Update-Check über GitHub Releases",
                    color = palette.muted,
                    fontSize = 8.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(5.dp))
                PillButton("Nach Update suchen", palette) { actions.onCheckUpdate() }
            }
            is UpdateState.Checking -> {
                Text(
                    text = "Suche nach Updates …",
                    color = palette.accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(5.dp))
                PillButton("Prüfe …", palette, enabled = false) {}
            }
            is UpdateState.UpToDate -> {
                Text(
                    text = "Alles aktuell · v${state.current}",
                    color = palette.off,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(5.dp))
                PillButton("Erneut prüfen", palette, filled = false) { actions.onCheckUpdate() }
            }
            is UpdateState.Available -> {
                val mb = if (state.release.size > 0) {
                    " · ${"%.1f".format(Locale.GERMANY, state.release.size / 1048576.0)} MB"
                } else {
                    ""
                }
                Text(
                    text = "Update ${state.release.tag} verfügbar$mb",
                    color = palette.accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(5.dp))
                PillButton("Laden & installieren", palette) { actions.onDownloadUpdate(state.release) }
            }
            is UpdateState.Downloading -> {
                val pct = state.progress
                Text(
                    text = if (pct != null) {
                        "Lade ${state.release.tag} … ${(pct * 100).toInt()} %"
                    } else {
                        "Lade ${state.release.tag} …"
                    },
                    color = palette.accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(5.dp))
                ProgressBar(pct, palette)
                Spacer(Modifier.height(5.dp))
                PillButton("Lade …", palette, enabled = false) {}
            }
            is UpdateState.Ready -> {
                Text(
                    text = "${state.release.tag} geladen",
                    color = palette.off,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(5.dp))
                PillButton("Installer öffnen", palette) { actions.onOpenInstaller(state.release, state.file) }
            }
            is UpdateState.NeedsPermission -> {
                Text(
                    text = "Unbekannte Quellen erlauben – dann erneut tippen",
                    color = palette.hol,
                    fontSize = 8.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 11.sp
                )
                Spacer(Modifier.height(5.dp))
                PillButton("Erneut installieren", palette) { actions.onOpenInstaller(state.release, state.file) }
            }
            is UpdateState.Error -> {
                Text(
                    text = state.message,
                    color = palette.peak,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    lineHeight = 11.sp
                )
                Spacer(Modifier.height(5.dp))
                PillButton("Erneut prüfen", palette) { actions.onCheckUpdate() }
            }
        }
    }
}
