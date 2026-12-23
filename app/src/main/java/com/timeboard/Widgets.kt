package com.timeboard

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class WidgetPalette(
    val bg: ColorProvider,
    val row: ColorProvider,
    val fg: ColorProvider,
    val muted: ColorProvider,
    val edge: ColorProvider,
    val accent: ColorProvider,
    val activeBg: ColorProvider
)

private fun paletteFor(theme: WidgetTheme): WidgetPalette = when (theme) {
    WidgetTheme.BLACK -> WidgetPalette(
        bg = ColorProvider(Color(0xFF000000)),
        row = ColorProvider(Color(0xFF1A1A24)),
        fg = ColorProvider(Color(0xFFEDEDF2)),
        muted = ColorProvider(Color(0xFF8A8A96)),
        edge = ColorProvider(Color(0xFF2C2C36)),
        accent = ColorProvider(Color(0xFF8FA8FF)),
        activeBg = ColorProvider(Color(0x338FA8FF))
    )
    WidgetTheme.WHITE -> WidgetPalette(
        bg = ColorProvider(Color(0xFFFFFFFF)),
        row = ColorProvider(Color(0xFFF0F2F8)),
        fg = ColorProvider(Color(0xFF111116)),
        muted = ColorProvider(Color(0xFF6E6E7A)),
        edge = ColorProvider(Color(0xFFDCDCE4)),
        accent = ColorProvider(Color(0xFF3B5BDB)),
        activeBg = ColorProvider(Color(0x263B5BDB))
    )
    WidgetTheme.TRANSPARENT -> WidgetPalette(
        bg = ColorProvider(Color(0x00000000)),
        row = ColorProvider(Color(0x26FFFFFF)),
        fg = ColorProvider(Color(0xFFFFFFFF)),
        muted = ColorProvider(Color(0xB3FFFFFF)),
        edge = ColorProvider(Color(0x4DFFFFFF)),
        accent = ColorProvider(Color(0xFF8FA8FF)),
        activeBg = ColorProvider(Color(0x408FA8FF))
    )
    WidgetTheme.TRANSLUCENT -> WidgetPalette(
        bg = ColorProvider(Color(0x8816161C)),
        row = ColorProvider(Color(0x2EFFFFFF)),
        fg = ColorProvider(Color(0xFFFFFFFF)),
        muted = ColorProvider(Color(0xB3EDEDF2)),
        edge = ColorProvider(Color(0x4DFFFFFF)),
        accent = ColorProvider(Color(0xFF8FA8FF)),
        activeBg = ColorProvider(Color(0x408FA8FF))
    )
}

suspend fun refreshTable(c: Context) { TableWidget().updateAll(c) }
suspend fun refreshExam(c: Context) { ExamWidget().updateAll(c) }
suspend fun refreshAll(c: Context) { refreshTable(c); refreshExam(c) }

class RefreshWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        refreshAll(applicationContext)
        scheduleMinuteTick(applicationContext)
        return Result.success()
    }
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        refreshAll(context)
        scheduleMinuteTick(context)
    }
}

class TableWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(200.dp, 50.dp), DpSize(200.dp, 110.dp), DpSize(200.dp, 180.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val t = Store.loadTable(context)
        val p = paletteFor(Store.loadTheme(context, "table_theme"))
        val cal = Calendar.getInstance()
        val today = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Mon = 0
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val activePeriod = if (today in 0..4) {
            t.slots.indexOfFirst { it.startMin >= 0 && it.endMin > it.startMin && nowMin in it.startMin until it.endMin }
        } else -1
        provideContent {
            val h = LocalSize.current.height
            val oneRow = h < 90.dp
            val twoRow = h < 150.dp
            val outerPad = if (oneRow) 5.dp else if (twoRow) 8.dp else 12.dp
            val widgetRadius = if (oneRow) 14.dp else if (twoRow) 20.dp else 24.dp
            val rowRadius = if (oneRow) 6.dp else if (twoRow) 9.dp else 12.dp
            val headerH = if (oneRow) 11.dp else if (twoRow) 14.dp else 18.dp
            val dayW = if (oneRow) 24.dp else if (twoRow) 30.dp else 36.dp
            val cellFont = if (oneRow) 8.sp else if (twoRow) 10.sp else 11.sp
            val labelFont = if (oneRow) 8.sp else if (twoRow) 9.sp else 10.sp

            Column(GlanceModifier.fillMaxSize().background(p.bg).cornerRadius(widgetRadius).padding(outerPad)
                .clickable(actionRunCallback<RefreshAction>())) {
                Row(GlanceModifier.fillMaxWidth().height(headerH)) {
                    Box(GlanceModifier.width(dayW)) {}
                    for (i in 1..t.periods) {
                        val isActive = (i - 1) == activePeriod
                        Box(GlanceModifier.defaultWeight().fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Text("$i", maxLines = 1, style = TextStyle(
                                color = if (isActive) p.accent else p.muted,
                                fontSize = labelFont,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                textAlign = TextAlign.Center
                            ))
                        }
                    }
                }
                for (d in 0 until 5) {
                    val isToday = d == today
                    val rowMod = GlanceModifier.fillMaxWidth().defaultWeight().cornerRadius(rowRadius)
                        .let { if (isToday) it.background(p.row) else it }
                    Row(rowMod, verticalAlignment = Alignment.CenterVertically) {
                        Box(GlanceModifier.width(dayW).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Text(DAYS[d], style = TextStyle(
                                color = if (isToday) p.accent else p.muted,
                                fontSize = labelFont,
                                fontWeight = FontWeight.Bold
                            ))
                        }
                        for (period in 0 until t.periods) {
                            val isActiveCell = isToday && period == activePeriod
                            val cellMod = GlanceModifier.defaultWeight().fillMaxHeight()
                                .let { if (isActiveCell) it.background(p.activeBg).cornerRadius(rowRadius) else it }
                            Box(cellMod, contentAlignment = Alignment.Center) {
                                Text(
                                    t.cells[d][period],
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = if (isActiveCell) p.accent else p.fg,
                                        fontSize = cellFont,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                        textAlign = TextAlign.Center
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class ExamWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(200.dp, 50.dp), DpSize(200.dp, 110.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val e = Store.nextExam(context)
        val p = paletteFor(Store.loadTheme(context, "exam_theme"))
        provideContent {
            val compact = LocalSize.current.height < 90.dp
            val pad = if (compact) 8.dp else 14.dp
            val radius = if (compact) 16.dp else 24.dp
            val numSize = if (compact) 24.sp else 38.sp
            val unitSize = if (compact) 12.sp else 16.sp

            Box(GlanceModifier.fillMaxSize().background(p.bg).cornerRadius(radius).padding(pad)
                .clickable(actionRunCallback<RefreshAction>()),
                contentAlignment = Alignment.Center) {
                if (e == null) {
                    Text("No upcoming exams", style = TextStyle(color = p.muted, fontSize = 15.sp))
                } else {
                    val diff = (e.at - System.currentTimeMillis()).coerceAtLeast(0)
                    val totalMin = (diff + 59_999) / 60_000
                    val d = totalMin / 1_440; val h = (totalMin / 60) % 24; val m = totalMin % 60
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Num("$d", p, numSize); Unit("d ", p, unitSize)
                            Num("$h", p, numSize); Unit("h ", p, unitSize)
                            Num("$m", p, numSize); Unit("m", p, unitSize)
                        }
                        Spacer(GlanceModifier.height(if (compact) 2.dp else 6.dp))
                        val whenTxt = SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(e.at)
                        Text("${e.name}  ·  $whenTxt", maxLines = 1,
                            style = TextStyle(color = p.muted, fontSize = if (compact) 10.sp else 12.sp))
                    }
                }
            }
        }
    }
}

@Composable private fun Num(s: String, p: WidgetPalette, size: androidx.compose.ui.unit.TextUnit) =
    Text(s, style = TextStyle(color = p.fg, fontSize = size, fontWeight = FontWeight.Medium))
@Composable private fun Unit(s: String, p: WidgetPalette, size: androidx.compose.ui.unit.TextUnit) =
    Text(s, style = TextStyle(color = p.accent, fontSize = size))

class TableReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = TableWidget()
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        scheduleMinuteTick(context)
    }
}

class ExamReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ExamWidget()
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        scheduleMinuteTick(context)
    }
}

class MinuteTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                refreshAll(context.applicationContext)
            } finally {
                scheduleMinuteTick(context.applicationContext)
                pending.finish()
            }
        }
    }
}

fun scheduleMinuteTick(context: Context) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
        context, 0, Intent(context, MinuteTickReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    var nextMin = (System.currentTimeMillis() / 60_000 + 1) * 60_000 + 250
    val cal = Calendar.getInstance().apply { timeInMillis = nextMin }
    if (cal.get(Calendar.HOUR_OF_DAY) < 6) {
        cal.set(Calendar.HOUR_OF_DAY, 6)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 250)
        nextMin = cal.timeInMillis
    }
    val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
    try {
        if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC, nextMin, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC, nextMin, pi)
    } catch (_: SecurityException) {
        am.setAndAllowWhileIdle(AlarmManager.RTC, nextMin, pi)
    }
}
