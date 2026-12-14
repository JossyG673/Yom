package com.yom.app

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yom.app.data.ExpenseEntity
import com.yom.app.data.TaskEntity
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Bg = Color(0xFF121212)
private val Surface = Color(0xFF1E1E1E)
private val PrimaryText = Color.White
private val SecondaryText = Color(0xFFA0A0A0)
private val Accent = Color(0xFF4FC3F7)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { YomTheme { Dashboard() } }
    }
}

@Composable
private fun YomTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, onPrimary = Bg, background = Bg, surface = Surface, onSurface = PrimaryText, secondary = SecondaryText), content = content)
}

@Composable
private fun Dashboard(vm: YomViewModel = viewModel()) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("yom_preferences", 0) }
    var displayName by remember { mutableStateOf(prefs.getString("name", "") ?: "") }
    var waterGoal by remember { mutableIntStateOf(prefs.getInt("water_goal", 8)) }
    var currency by remember { mutableStateOf(prefs.getString("currency", "ETB") ?: "ETB") }
    val tasks by vm.tasks.collectAsState()
    val expenses by vm.expenses.collectAsState()
    val water by vm.water.collectAsState()
    val weather by vm.weather.collectAsState()
    val weatherLoaded by vm.weatherLoaded.collectAsState()
    var rationale by remember { mutableStateOf(false) }
    var showWeatherPermission by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf("") }
    var clearDialog by remember { mutableStateOf(false) }
    var reminderHour by remember { mutableIntStateOf(prefs.getInt("reminder_hour", 7)) }
    var reminderMinute by remember { mutableIntStateOf(prefs.getInt("reminder_minute", 0)) }

    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        if (results.values.any { it }) vm.retryWeather() else vm.weatherUnavailable()
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) vm.loadWeather()
        else if (!prefs.getBoolean("location_prompted", false)) { prefs.edit().putBoolean("location_prompted", true).apply(); rationale = true }
        else vm.weatherUnavailable()
    }
    val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (currentHour) { in 0..4 -> "Good night"; in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; else -> "Good evening" }
    val day = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date())
    val date = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
    val monthTotal = expenses.filter { isThisMonth(it.createdAt) }.sumOf { it.amount }
    val monthExpenses = expenses.filter { isThisMonth(it.createdAt) }

    Box(Modifier.fillMaxSize().background(Bg)) {
        AnimatedVisibility(visible = true, enter = fadeIn(androidx.compose.animation.core.tween(200))) {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(if (displayName.isBlank()) greeting else "$greeting, ${displayName.trim()}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = PrimaryText)
                            Spacer(Modifier.height(5.dp))
                            Text("$day · $date", fontSize = 14.sp, color = SecondaryText)
                        }
                        IconButton(onClick = { sheet = "settings" }, modifier = Modifier.size(44.dp)) { Icon(Icons.Filled.Settings, "Settings", tint = SecondaryText) }
                    }
                }
                item { WeatherCard(weather?.temperature, weather?.city.orEmpty(), weather?.code, weatherLoaded, onRetry = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) vm.retryWeather() else showWeatherPermission = true
                }) }
                item { TasksCard(tasks, onCheck = { vm.updateTask(it.copy(done = !it.done)) }, onDelete = vm::deleteTask, onEdit = { task, text -> vm.updateTask(task.copy(text = text)) }, onAdd = { sheet = "task" }) }
                item { WaterCard(count = water, goal = waterGoal, onTap = vm::setWater) }
                item { SpendingCard(currency = currency.ifBlank { "ETB" }, total = monthTotal, entries = monthExpenses, onAdd = { sheet = "expense" }, onDelete = vm::deleteExpense) }
                item {
                    Text("A little progress, every day.", color = SecondaryText.copy(alpha = .7f), fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
    if (rationale) AlertDialog(onDismissRequest = { rationale = false }, title = { Text("Local weather", color = PrimaryText) }, text = { Text("Yom uses your approximate location to show the weather nearby. Your location stays on this device.", color = SecondaryText) }, confirmButton = { TextButton(onClick = { rationale = false; locationPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION)) }) { Text("Continue") } }, dismissButton = { TextButton(onClick = { rationale = false; vm.weatherUnavailable() }) { Text("Not now") } }, containerColor = Surface)
    if (showWeatherPermission) AlertDialog(onDismissRequest = { showWeatherPermission = false }, title = { Text("Location permission", color = PrimaryText) }, text = { Text("Allow approximate location to load local weather.", color = SecondaryText) }, confirmButton = { TextButton(onClick = { showWeatherPermission = false; locationPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION)) }) { Text("Allow") } }, dismissButton = { TextButton(onClick = { showWeatherPermission = false }) { Text("Cancel") } }, containerColor = Surface)
    if (clearDialog) AlertDialog(onDismissRequest = { clearDialog = false }, title = { Text("Clear all data?", color = PrimaryText) }, text = { Text("This permanently removes your tasks, water progress, and spending entries.", color = SecondaryText) }, confirmButton = { TextButton(onClick = { vm.clearAll(); clearDialog = false }) { Text("Clear", colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF8A80))) } }, dismissButton = { TextButton(onClick = { clearDialog = false }) { Text("Cancel") } }, containerColor = Surface)

    when (sheet) {
        "task" -> EntrySheet(title = "Add a task", button = "Done", onDismiss = { sheet = "" }) { text, _ -> vm.addTask(text); sheet = "" }
        "expense" -> EntrySheet(title = "Add an expense", button = "Save", expense = true, onDismiss = { sheet = "" }) { amount, label -> amount.toDoubleOrNull()?.let { vm.addExpense(it, label) }; sheet = "" }
        "settings" -> SettingsSheet(name = displayName, goal = waterGoal, currency = currency, hour = reminderHour, minute = reminderMinute, onDismiss = { sheet = "" }, onSave = { n, g, c, h, m ->
            displayName = n; waterGoal = g; currency = c.ifBlank { "ETB" }; reminderHour = h; reminderMinute = m
            prefs.edit().putString("name", n).putInt("water_goal", g).putString("currency", currency).putInt("reminder_hour", h).putInt("reminder_minute", m).apply()
            DailySchedule.schedule(context, h, m)
            if (android.os.Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            sheet = ""
        }, onClear = { sheet = ""; clearDialog = true })
    }
}

@Composable
private fun DashCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(12.dp)).background(Surface, RoundedCornerShape(12.dp)).padding(16.dp), content = content)
}

@Composable
private fun WeatherCard(temp: Int?, city: String, code: Int?, loaded: Boolean, onRetry: () -> Unit) {
    DashCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val type = weatherType(code)
            Icon(type.first, contentDescription = type.second, tint = Accent, modifier = Modifier.size(38.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(if (temp == null) "Weather unavailable" else "${temp}°C", color = if (temp == null) SecondaryText else PrimaryText, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(if (temp == null) "${type.second} · Check location or connection" else listOf(type.second, city).filter { it.isNotBlank() }.joinToString(" · "), color = SecondaryText, fontSize = 12.sp)
            }
            if (temp == null && loaded) IconButton(onClick = onRetry, modifier = Modifier.size(36.dp)) { Icon(Icons.Filled.Refresh, "Retry weather", tint = SecondaryText, modifier = Modifier.size(19.dp)) }
            else if (!loaded) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Accent)
        }
    }
}

@Composable
private fun weatherType(code: Int?): Pair<androidx.compose.ui.graphics.vector.ImageVector, String> = when (code) {
    null -> Icons.Filled.Cloud to "Weather unavailable"
    0 -> Icons.Filled.WbSunny to "Clear sky"
    1, 2 -> Icons.Filled.WbSunny to "Partly cloudy"
    3 -> Icons.Filled.Cloud to "Overcast"
    45, 48 -> Icons.Filled.BlurOn to "Fog"
    in 51..67, in 80..82 -> Icons.Filled.WaterDrop to "Rain"
    in 71..77, 85, 86 -> Icons.Filled.AcUnit to "Snow"
    else -> Icons.Filled.Cloud to "Cloudy"
}

@Composable
private fun TasksCard(tasks: List<TaskEntity>, onCheck: (TaskEntity) -> Unit, onDelete: (Long) -> Unit, onEdit: (TaskEntity, String) -> Unit, onAdd: () -> Unit) {
    var editing by remember { mutableStateOf<Long?>(null) }
    var editedText by remember { mutableStateOf("") }
    val done = tasks.count { it.done }
    DashCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Today's Tasks", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PrimaryText, modifier = Modifier.weight(1f))
            Text("$done of ${tasks.size} done", color = SecondaryText, fontSize = 12.sp, modifier = Modifier.background(Bg, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp))
        }
        Spacer(Modifier.height(8.dp))
        if (tasks.isEmpty()) Text("A clear list is a fresh start.", color = SecondaryText, fontSize = 14.sp, modifier = Modifier.padding(vertical = 8.dp))
        tasks.forEach { task ->
            SwipeDeleteRow(onDelete = { onDelete(task.id) }) {
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onCheck(task) }, modifier = Modifier.size(38.dp)) {
                        if (task.done) Icon(Icons.Filled.CheckCircle, "Mark incomplete", tint = Accent, modifier = Modifier.size(22.dp))
                        else Icon(Icons.Filled.RadioButtonUnchecked, "Mark complete", tint = SecondaryText, modifier = Modifier.size(22.dp))
                    }
                    if (editing == task.id) {
                        TextField(value = editedText, onValueChange = { editedText = it.take(50) }, modifier = Modifier.weight(1f), singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(color = PrimaryText, fontSize = 14.sp), colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedIndicatorColor = Accent, unfocusedIndicatorColor = SecondaryText.copy(alpha = .4f)))
                        IconButton(onClick = { if (editedText.isNotBlank()) onEdit(task, editedText.trim()); editing = null }, modifier = Modifier.size(36.dp)) { Icon(Icons.Filled.Check, "Save task", tint = Accent) }
                    } else {
                        Text(task.text, Modifier.weight(1f).clickable { editedText = task.text; editing = task.id }.padding(vertical = 9.dp), color = if (task.done) SecondaryText else PrimaryText, fontSize = 14.sp, textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None)
                    }
                }
            }
        }
        TextButton(onClick = onAdd, modifier = Modifier.align(Alignment.Start), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) { Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(3.dp)); Text("Add", fontSize = 14.sp) }
    }
}

@Composable
private fun SwipeDeleteRow(onDelete: () -> Unit, content: @Composable () -> Unit) {
    var drag by remember { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxWidth().pointerInput(Unit) { detectHorizontalDragGestures(onHorizontalDrag = { _, amount -> drag += amount }, onDragEnd = { if (drag < -90f) onDelete(); drag = 0f }) }) { content() }
}

@Composable
private fun WaterCard(count: Int, goal: Int, onTap: (Int) -> Unit) {
    DashCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.WaterDrop, null, tint = Accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp)); Text("Water", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PrimaryText)
            Spacer(Modifier.weight(1f)); Text("$count / $goal", color = SecondaryText, fontSize = 12.sp)
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(goal) { index ->
                IconButton(onClick = { onTap(if (index < count) index else index + 1) }, modifier = Modifier.size(34.dp)) {
                    Icon(if (index < count) Icons.Filled.WaterDrop else Icons.Outlined.WaterDrop, "Water glass ${index + 1}", tint = if (index < count) Accent else SecondaryText.copy(alpha = .7f), modifier = Modifier.size(23.dp))
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        LinearProgressIndicator(progress = { if (goal > 0) count.toFloat() / goal else 0f }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape), color = Accent, trackColor = Bg)
        Spacer(Modifier.height(7.dp))
        Text("${if (goal > 0) (count * 100 / goal) else 0}% of daily goal", fontSize = 12.sp, color = SecondaryText)
    }
}

@Composable
private fun SpendingCard(currency: String, total: Double, entries: List<ExpenseEntity>, onAdd: () -> Unit, onDelete: (Long) -> Unit) {
    DashCard {
        Text("Spent This Month", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PrimaryText)
        Spacer(Modifier.height(8.dp))
        Text("${NumberFormat.getNumberInstance(Locale.getDefault()).format(total)} $currency", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = PrimaryText)
        Spacer(Modifier.height(8.dp))
        if (entries.isEmpty()) Text("No spending entries yet.", color = SecondaryText, fontSize = 13.sp, modifier = Modifier.padding(vertical = 7.dp))
        if (entries.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().heightIn(max = 132.dp).verticalScroll(rememberScrollState())) {
                entries.forEach { expense ->
                    SwipeDeleteRow(onDelete = { onDelete(expense.id) }) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 38.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(expense.label.ifBlank { "Expense" }, color = SecondaryText, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Text("${NumberFormat.getNumberInstance(Locale.getDefault()).format(expense.amount)} $currency", color = PrimaryText, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
        TextButton(onClick = onAdd, modifier = Modifier.align(Alignment.Start), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) { Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(3.dp)); Text("Add", fontSize = 14.sp) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntrySheet(title: String, button: String, expense: Boolean = false, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Surface, contentColor = PrimaryText) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(value = first, onValueChange = { first = if (expense) it.filter { c -> c.isDigit() || c == '.' }.take(12) else it.take(50) }, label = { Text(if (expense) "Amount" else "Task") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = if (expense) KeyboardType.Decimal else KeyboardType.Text), modifier = Modifier.fillMaxWidth(), colors = sheetFieldColors())
            if (expense) { Spacer(Modifier.height(10.dp)); OutlinedTextField(value = second, onValueChange = { second = it.take(30) }, label = { Text("Label (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = sheetFieldColors()) }
            Spacer(Modifier.height(18.dp))
            Button(onClick = { onSave(first, second) }, enabled = first.isNotBlank() && (!expense || (first.toDoubleOrNull() ?: 0.0) > 0), modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)) { Text(button, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun sheetFieldColors() = OutlinedTextFieldDefaults.colors(focusedTextColor = PrimaryText, unfocusedTextColor = PrimaryText, focusedBorderColor = Accent, unfocusedBorderColor = SecondaryText.copy(alpha = .5f), focusedLabelColor = Accent, unfocusedLabelColor = SecondaryText, cursorColor = Accent)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(name: String, goal: Int, currency: String, hour: Int, minute: Int, onDismiss: () -> Unit, onSave: (String, Int, String, Int, Int) -> Unit, onClear: () -> Unit) {
    val context = LocalContext.current
    var localName by remember(name) { mutableStateOf(name) }
    var localGoal by remember(goal) { mutableStateOf(goal.toString()) }
    var localCurrency by remember(currency) { mutableStateOf(currency) }
    var localHour by remember(hour) { mutableIntStateOf(hour) }
    var localMinute by remember(minute) { mutableIntStateOf(minute) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Surface, contentColor = PrimaryText) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(value = localName, onValueChange = { localName = it.take(32) }, label = { Text("Your name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = sheetFieldColors())
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Water goal", color = SecondaryText, fontSize = 12.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        IconButton(onClick = { localGoal = ((localGoal.toIntOrNull() ?: 8) - 1).coerceAtLeast(4).toString() }, modifier = Modifier.size(38.dp)) { Icon(Icons.Filled.Remove, "Decrease water goal", tint = Accent) }
                        Text("${localGoal.toIntOrNull()?.coerceIn(4, 16) ?: 8} glasses", color = PrimaryText, fontSize = 14.sp)
                        IconButton(onClick = { localGoal = ((localGoal.toIntOrNull() ?: 8) + 1).coerceAtMost(16).toString() }, modifier = Modifier.size(38.dp)) { Icon(Icons.Filled.Add, "Increase water goal", tint = Accent) }
                    }
                }
                OutlinedTextField(value = localCurrency, onValueChange = { localCurrency = it.take(8) }, label = { Text("Currency") }, singleLine = true, modifier = Modifier.weight(1f), colors = sheetFieldColors())
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Daily reminder", fontSize = 14.sp); Text("${String.format(Locale.getDefault(), "%02d:%02d", localHour, localMinute)} · Yom reminder", fontSize = 12.sp, color = SecondaryText) }
                TextButton(onClick = { TimePickerDialog(context, { _, h, m -> localHour = h; localMinute = m }, localHour, localMinute, false).show() }) { Text("Change time") }
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = { onSave(localName.trim(), (localGoal.toIntOrNull() ?: 8).coerceIn(4, 16), localCurrency.trim(), localHour, localMinute) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)) { Text("Save settings", fontWeight = FontWeight.SemiBold) }
            TextButton(onClick = onClear, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Clear all data", color = Color(0xFFFF8A80)) }
        }
    }
}

private fun isThisMonth(timestamp: Long): Boolean {
    val then = Calendar.getInstance().apply { timeInMillis = timestamp }
    val now = Calendar.getInstance()
    return then.get(Calendar.YEAR) == now.get(Calendar.YEAR) && then.get(Calendar.MONTH) == now.get(Calendar.MONTH)
}
