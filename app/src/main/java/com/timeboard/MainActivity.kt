package com.timeboard

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.alpha
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "refresh", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES).build())
        scheduleMinuteTick(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Color(0xFF0B0B0F), surface = Color(0xFF16161C),
                primary = Color(0xFFB8C7FF), onPrimary = Color(0xFF0B0B0F))) { App() }
        }
    }
}

@Composable
fun App() {
    var tab by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
        .statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Text("TimeBoard", fontSize = 26.sp, color = Color(0xFFEDEDF2))
        Spacer(Modifier.height(12.dp))
        TabRow(tab, containerColor = Color.Transparent) {
            Tab(tab == 0, { tab = 0 }, text = { Text("Timetable") })
            Tab(tab == 1, { tab = 1 }, text = { Text("Exams") })
        }
        Spacer(Modifier.height(16.dp))
        if (tab == 0) TimetableTab() else ExamsTab()
    }
}

@Composable
fun TimetableTab() {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var t by remember { mutableStateOf(Store.loadTable(ctx)) }
    var theme by remember { mutableStateOf(Store.loadTheme(ctx, "table_theme")) }
    fun update(n: Timetable) { t = n; Store.saveTable(ctx, n); scope.launch(Dispatchers.IO + NonCancellable) { refreshTable(ctx) } }
    fun updateTheme(w: WidgetTheme) { theme = w; Store.saveTheme(ctx, "table_theme", w); scope.launch(Dispatchers.IO + NonCancellable) { refreshTable(ctx) } }
    val surface = MaterialTheme.colorScheme.surface

    Column(Modifier.verticalScroll(rememberScrollState())) {
        ThemeSelector(theme, ::updateTheme)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Periods: ${t.periods}", Modifier.weight(1f), color = Color(0xFF8A8A96))
            TextButton({
                if (t.periods > 1) update(Timetable(t.periods - 1, t.cells.map { it.dropLast(1) }, t.slots.dropLast(1)))
            }) { Text("−") }
            TextButton({
                if (t.periods < 10) update(Timetable(t.periods + 1, t.cells.map { it + "" }, t.slots + PeriodSlot()))
            }) { Text("+") }
        }
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(40.dp))
            for (i in 1..t.periods) Text("$i", Modifier.weight(1f), textAlign = TextAlign.Center,
                color = Color(0xFF8A8A96), fontSize = 12.sp)
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Time", Modifier.width(40.dp), fontSize = 10.sp, color = Color(0xFF8A8A96))
            val is24h = DateFormat.is24HourFormat(ctx)
            fun fmtMin(m: Int): String {
                val h = m / 60; val min = m % 60
                return if (is24h) "%02d:%02d".format(h, min)
                else "%d:%02d%s".format(if (h % 12 == 0) 12 else h % 12, min, if (h < 12) "a" else "p")
            }
            for (p in 0 until t.periods) {
                val slot = t.slots.getOrElse(p) { PeriodSlot() }
                val label = if (slot.startMin >= 0 && slot.endMin > slot.startMin)
                    "${fmtMin(slot.startMin)}\n${fmtMin(slot.endMin)}"
                else "Set"
                Box(
                    Modifier.weight(1f).padding(horizontal = 2.dp)
                        .background(surface, RoundedCornerShape(8.dp))
                        .clickable {
                            val defStart = if (slot.startMin >= 0) slot.startMin else 9 * 60 + p * 60
                            val startDlg = TimePickerDialog(ctx, { _, sh, sm ->
                                val sMin = sh * 60 + sm
                                val defEnd = if (slot.endMin > sMin) slot.endMin else (sMin + 50).coerceAtMost(23 * 60 + 59)
                                val endDlg = TimePickerDialog(ctx, { _, eh, em ->
                                    val eMin = eh * 60 + em
                                    if (eMin > sMin) {
                                        update(t.copy(slots = t.slots.mapIndexed { idx, old ->
                                            if (idx == p) PeriodSlot(sMin, eMin) else old
                                        }))
                                    } else {
                                        Toast.makeText(ctx, "End time must be after start time", Toast.LENGTH_SHORT).show()
                                    }
                                }, defEnd / 60, defEnd % 60, is24h)
                                endDlg.setTitle("Period ${p + 1} end")
                                endDlg.show()
                            }, defStart / 60, defStart % 60, is24h)
                            startDlg.setTitle("Period ${p + 1} start")
                            startDlg.show()
                        }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, fontSize = 9.sp, lineHeight = 11.sp, textAlign = TextAlign.Center,
                        color = if (slot.startMin >= 0) MaterialTheme.colorScheme.primary else Color(0xFF8A8A96))
                }
            }
        }
        for (d in 0 until 5) {
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(DAYS[d], Modifier.width(40.dp), fontSize = 11.sp, color = Color(0xFF8A8A96))
                for (p in 0 until t.periods) {
                    BasicTextField(
                        value = t.cells[d][p],
                        onValueChange = { v ->
                            update(t.copy(cells = t.cells.mapIndexed { di, row ->
                                if (di == d) row.toMutableList().also { it[p] = v.take(5).uppercase() } else row }))
                        },
                        singleLine = true,
                        cursorBrush = SolidColor(Color.White),
                        textStyle = TextStyle(color = Color(0xFFEDEDF2), fontSize = 12.sp, textAlign = TextAlign.Center),
                        modifier = Modifier.weight(1f).padding(horizontal = 2.dp).height(44.dp)
                            .background(surface, RoundedCornerShape(10.dp)).wrapContentHeight(Alignment.CenterVertically))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Changes save automatically. Add the widgets from your home screen's widget picker.",
            fontSize = 12.sp, color = Color(0xFF8A8A96))
    }
}

private val fmt = SimpleDateFormat("EEE, d MMM yyyy · h:mm a", Locale.getDefault())

@Composable
fun ExamsTab() {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var exams by remember { mutableStateOf(Store.loadExams(ctx)) }
    var theme by remember { mutableStateOf(Store.loadTheme(ctx, "exam_theme")) }
    var adding by remember { mutableStateOf(false) }
    fun save(l: List<Exam>) { exams = l.sortedBy { it.at }; Store.saveExams(ctx, exams); scope.launch(Dispatchers.IO + NonCancellable) { refreshExam(ctx) } }
    fun updateTheme(w: WidgetTheme) { theme = w; Store.saveTheme(ctx, "exam_theme", w); scope.launch(Dispatchers.IO + NonCancellable) { refreshExam(ctx) } }
    val now = System.currentTimeMillis()

    Column(Modifier.verticalScroll(rememberScrollState())) {
        ThemeSelector(theme, ::updateTheme)
        Spacer(Modifier.height(10.dp))
        Button({ adding = true }, shape = RoundedCornerShape(12.dp)) { Text("+ Add exam") }
        Spacer(Modifier.height(12.dp))
        if (exams.isEmpty()) Text("No exams yet.", color = Color(0xFF8A8A96))
        exams.forEach { e ->
            val over = e.at <= now
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(14.dp)
                .alpha(if (over || e.cancelled) 0.45f else 1f), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.name, fontSize = 16.sp, color = Color(0xFFEDEDF2))
                    Text(fmt.format(e.at) + if (over) "  · done" else if (e.cancelled) "  · cancelled" else "",
                        fontSize = 12.sp, color = Color(0xFF8A8A96))
                }
                Switch(!e.cancelled, { on -> save(exams.map { if (it.id == e.id) it.copy(cancelled = !on) else it }) })
                TextButton({ save(exams.filter { it.id != e.id }) }) { Text("✕") }
            }
        }
    }
    if (adding) AddDialog({ adding = false }) { save(exams + it); adding = false }
}

@Composable
fun ThemeSelector(selected: WidgetTheme, onSelect: (WidgetTheme) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text("Widget theme", fontSize = 12.sp, color = Color(0xFF8A8A96))
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WidgetTheme.entries.forEach { t ->
                val active = t == selected
                FilterChip(
                    selected = active,
                    onClick = { onSelect(t) },
                    label = { Text(t.label, fontSize = 11.sp, maxLines = 1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun AddDialog(onDismiss: () -> Unit, onSave: (Exam) -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf("") }
    var cal by remember { mutableStateOf(Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 1); set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }) }
    var tick by remember { mutableIntStateOf(0) } // forces redraw after pickers
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("New exam") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                key(tick) { Text(fmt.format(cal.time), color = Color(0xFF8A8A96)) }
                Row {
                    TextButton({ DatePickerDialog(ctx, { _, y, m, d -> cal.set(y, m, d); tick++ },
                        cal[Calendar.YEAR], cal[Calendar.MONTH], cal[Calendar.DAY_OF_MONTH]).show() }) { Text("Date") }
                    TextButton({ TimePickerDialog(ctx, { _, h, mi -> cal.set(Calendar.HOUR_OF_DAY, h); cal.set(Calendar.MINUTE, mi); tick++ },
                        cal[Calendar.HOUR_OF_DAY], cal[Calendar.MINUTE], false).show() }) { Text("Time") }
                }
            }
        },
        confirmButton = { TextButton({ if (name.isNotBlank())
            onSave(Exam(System.currentTimeMillis(), name.trim(), cal.timeInMillis)) }) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } })
}
