package com.retro.notebook2000s

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }
        setContent { NotebookAppRoot() }
    }
}

@Composable
fun NotebookAppRoot() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("notebook_prefs", Context.MODE_PRIVATE) }
    val gson = remember { Gson() }
    var themeIndex by remember { mutableIntStateOf(prefs.getInt("theme_idx", 0)) }
    var fontIndex by remember { mutableIntStateOf(prefs.getInt("font_idx", 0)) }
    var currentTab by remember { mutableIntStateOf(0) }
    var showTutorial by remember { mutableStateOf(prefs.getBoolean("first_launch", true)) }
    var tutorialStep by remember { mutableIntStateOf(0) }

    val habits = remember {
        mutableStateListOf<HabitItem>().apply {
            val saved = prefs.getString("habits_json", null)
            if (saved != null) {
                addAll(gson.fromJson(saved, object : TypeToken<List<HabitItem>>() {}.type) ?: emptyList())
            } else {
                val today = LocalDate.now().toString()
                add(HabitItem(1L, "Выпить водичку", "08:30", today, RepeatType.DAILY, "matcha", 0, "(*'∀')"))
                add(HabitItem(2L, "Зарядка и растяжка", "18:30", today, RepeatType.ONCE, "honey", 1, "(^3^)"))
            }
        }
    }
    val moodStars = remember {
        mutableStateListOf<MoodStar>().apply {
            val saved = prefs.getString("moods_json", null)
            if (saved != null) addAll(gson.fromJson(saved, object : TypeToken<List<MoodStar>>() {}.type) ?: emptyList())
            else add(MoodStar(1L, LocalDate.now().toString(), MoodType.JOY, "Хорошее утро!"))
        }
    }
    val diaryItems = remember {
        mutableStateListOf<DiaryElement>().apply {
            val saved = prefs.getString("diary_json", null)
            if (saved != null) addAll(gson.fromJson(saved, object : TypeToken<List<DiaryElement>>() {}.type) ?: emptyList())
            else add(DiaryElement(1L, "text", "Мой дневничок 2000-х ✨\nНажми на ⋮ справа, чтобы добавить фото или наклейку!", "", 30f, 30f))
        }
    }

    fun saveAll() {
        prefs.edit().putInt("theme_idx", themeIndex).putInt("font_idx", fontIndex)
            .putString("habits_json", gson.toJson(habits.toList()))
            .putString("moods_json", gson.toJson(moodStars.toList()))
            .putString("diary_json", gson.toJson(diaryItems.toList())).apply()
        AlarmHelper.updateLockScreenNotification(context, habits)
        NotebookWidgetProvider.refreshWidgets(context)
    }

    val theme = AppThemes[themeIndex.coerceIn(0, AppThemes.lastIndex)]
    val appFont = getAppFontFamily(fontIndex)
    MaterialTheme(
        typography = Typography(
            bodyLarge = TextStyle(fontFamily = appFont, fontSize = 15.sp),
            bodyMedium = TextStyle(fontFamily = appFont, fontSize = 14.sp),
            titleLarge = TextStyle(fontFamily = appFont, fontWeight = FontWeight.Bold, fontSize = 20.sp),
            titleMedium = TextStyle(fontFamily = appFont, fontWeight = FontWeight.Bold, fontSize = 16.sp),
            labelSmall = TextStyle(fontFamily = appFont, fontSize = 11.sp)
        )
    ) {
        Scaffold(bottomBar = {
            NavigationBar(containerColor = theme.bgColor, contentColor = theme.accentColor) {
                listOf("Главная" to Icons.Default.Home, "Дела" to Icons.Default.DateRange, "Настроение" to Icons.Default.Star, "Дневник" to Icons.Default.Edit, "Настройки" to Icons.Default.Settings)
                    .forEachIndexed { idx, (label, icon) ->
                        NavigationBarItem(
                            selected = currentTab == idx, onClick = { currentTab = idx },
                            icon = { Icon(icon, contentDescription = label) }, label = { Text(label, maxLines = 1, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = theme.bgColor, indicatorColor = theme.accentColor, unselectedIconColor = theme.accentColor, unselectedTextColor = theme.textColor)
                        )
                    }
            }
        }) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding).background(theme.bgColor)) {
                NotebookPaperBackground(theme)
                when (currentTab) {
                    0 -> HomeScreen(theme, habits, moodStars) { habit ->
                        val idx = habits.indexOfFirst { it.id == habit.id }
                        if (idx >= 0) { habits[idx] = habit.copy(isDone = !habit.isDone); saveAll() }
                    }
                    1 -> CalendarTasksScreen(theme, habits, onAddOrUpdate = { item ->
                        val idx = habits.indexOfFirst { it.id == item.id }
                        if (idx >= 0) habits[idx] = item else habits.add(item)
                        AlarmHelper.scheduleHabitAlarm(context, item); saveAll()
                    }, onDelete = { item -> habits.removeAll { it.id == item.id }; AlarmHelper.cancelHabitAlarm(context, item.id); saveAll() })
                    2 -> MoodJarScreen(theme, moodStars) { star -> moodStars.add(star); saveAll() }
                    3 -> DiaryScrapbookScreen(theme, diaryItems) { saveAll() }
                    4 -> SettingsScreen(theme, themeIndex, fontIndex, { themeIndex = it; saveAll() }, { fontIndex = it; saveAll() }) { tutorialStep = 0; showTutorial = true }
                }
                if (showTutorial) {
                    KittenTutorialOverlay(theme, tutorialStep, onStepChange = { s ->
                        tutorialStep = s; currentTab = when (s) { 0 -> 0; 1 -> 1; 2 -> 2; 3, 4 -> 3; else -> 4 }
                    }, onFinish = { showTutorial = false; prefs.edit().putBoolean("first_launch", false).apply() })
                }
            }
        }
    }
}
@Composable
fun NotebookPaperBackground(theme: AppThemePalette) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val step = 28.dp.toPx()
        var y = step
        while (y < size.height) {
            drawLine(theme.lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            y += step
        }
        val swirlColor = theme.accentColor.copy(alpha = 0.45f)
        val topLeft = Path().apply {
            moveTo(16f, 90f)
            cubicTo(16f, 25f, 70f, 16f, 110f, 35f)
            cubicTo(130f, 45f, 115f, 75f, 90f, 65f)
        }
        drawPath(topLeft, swirlColor, style = Stroke(width = 2.dp.toPx()))
        val bottomRight = Path().apply {
            moveTo(size.width - 16f, size.height - 90f)
            cubicTo(size.width - 16f, size.height - 25f, size.width - 70f, size.height - 16f, size.width - 110f, size.height - 35f)
            cubicTo(size.width - 130f, size.height - 45f, size.width - 115f, size.height - 75f, size.width - 90f, size.height - 65f)
        }
        drawPath(bottomRight, swirlColor, style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
fun HomeScreen(theme: AppThemePalette, habits: List<HabitItem>, moodStars: List<MoodStar>, onToggleDone: (HabitItem) -> Unit) {
    val today = LocalDate.now()
    val tomorrow = today.plusDays(1)
    val formatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("ru"))
    val dateHeader = today.format(formatter).replaceFirstChar { it.uppercase() }
    val todayKey = today.toString()
    val tomorrowKey = tomorrow.toString()
    val todayMD = today.format(DateTimeFormatter.ofPattern("MM-dd"))
    val tomorrowMD = tomorrow.format(DateTimeFormatter.ofPattern("MM-dd"))
    val todayHabits = habits.filter { it.dateKey == todayKey || it.repeat == RepeatType.DAILY || (it.repeat == RepeatType.YEARLY && it.dateKey.endsWith(todayMD)) }.sortedBy { it.time }
    val tomorrowHabits = habits.filter { it.dateKey == tomorrowKey || it.repeat == RepeatType.DAILY || (it.repeat == RepeatType.YEARLY && it.dateKey.endsWith(tomorrowMD)) }.sortedBy { it.time }
    val (quote, fact, holiday) = DailyContentBank.getForDayOfYear(today.dayOfYear, todayMD)
    val todayMoods = moodStars.filter { it.dateKey == todayKey }
    val dominantMood = todayMoods.groupBy { it.mood }.maxByOrNull { it.value.size }?.key
    val moodPhrase = dominantMood?.let { it.phrases[(today.dayOfYear + todayMoods.size) % it.phrases.size] } ?: "Добавь звёздочку в баночку настроения ✨"

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 18.dp)) {
        Text(text = "✿ $dateHeader ✿", color = theme.accentColor, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Сегодня:", color = theme.accentColor, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(6.dp))
                if (todayHabits.isEmpty()) Text("Дел пока нет (´• ω •`)", color = theme.textColor.copy(alpha = 0.7f), fontSize = 13.sp)
                else todayHabits.forEach { h ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onToggleDone(h) }.padding(vertical = 4.dp)) {
                        Text(if (h.isDone) "★" else "☆", color = theme.accentColor, fontSize = 16.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(text = "${h.time} ${h.title}", color = theme.textColor, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Завтра:", color = theme.accentColor, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(6.dp))
                if (tomorrowHabits.isEmpty()) Text("Свободный день ✨", color = theme.textColor.copy(alpha = 0.7f), fontSize = 13.sp)
                else tomorrowHabits.forEach { h -> Text(text = "• ${h.time} ${h.title}", color = theme.textColor, fontSize = 13.sp, modifier = Modifier.padding(vertical = 3.dp)) }
                Spacer(Modifier.height(16.dp))
                Column(modifier = Modifier.fillMaxWidth().background(Color(0xCCF0CDD2), RoundedCornerShape(14.dp)).border(1.dp, Color(0x889B5555), RoundedCornerShape(14.dp)).padding(10.dp)) {
                    Text(text = dominantMood?.let { "Настроение: ${it.label}" } ?: "Настроение дня", color = Color(0xFF7A3E3E), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(moodPhrase, color = Color(0xFF5C2B2B), fontSize = 12.sp)
                }
            }
            Box(modifier = Modifier.width(1.dp).height(420.dp).background(theme.accentColor.copy(alpha = 0.45f)))
            Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                InfoBoxCard("✨ Фраза дня", quote, theme.bgColor.copy(alpha = 0.75f), theme.accentColor, theme.textColor)
                Spacer(Modifier.height(10.dp))
                InfoBoxCard("💡 Фан-факт", fact, theme.bgColor.copy(alpha = 0.75f), theme.accentColor, theme.textColor)
                Spacer(Modifier.height(10.dp))
                InfoBoxCard("🎉 Праздник сегодня", holiday, Color(0xFFBAD797).copy(alpha = 0.75f), Color(0xFF670626), Color(0xFF2A3B16))
            }
        }
    }
}

@Composable
fun InfoBoxCard(title: String, body: String, bg: Color, borderCol: Color, textCol: Color) {
    Column(modifier = Modifier.fillMaxWidth().background(bg, RoundedCornerShape(14.dp)).border(1.5.dp, borderCol, RoundedCornerShape(14.dp)).padding(10.dp)) {
        Text(title, color = borderCol, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        Text(body, color = textCol, fontSize = 12.sp)
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalendarTasksScreen(theme: AppThemePalette, habits: List<HabitItem>, onAddOrUpdate: (HabitItem) -> Unit, onDelete: (HabitItem) -> Unit) {
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var editingHabit by remember { mutableStateOf<HabitItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var menuHabit by remember { mutableStateOf<HabitItem?>(null) }
    var confirmDeleteHabit by remember { mutableStateOf<HabitItem?>(null) }
    val weekDays = remember(selectedDate) { val start = selectedDate.minusDays(selectedDate.dayOfWeek.value.toLong() - 1); (0..6).map { start.plusDays(it.toLong()) } }
    val dayNames = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    val selKey = selectedDate.toString()
    val selMD = selectedDate.format(DateTimeFormatter.ofPattern("MM-dd"))
    val dayHabits = habits.filter { it.dateKey == selKey || it.repeat == RepeatType.DAILY || (it.repeat == RepeatType.YEARLY && it.dateKey.endsWith(selMD)) }.sortedBy { it.time }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("✿ Дела и будильники", color = theme.accentColor, style = MaterialTheme.typography.titleLarge)
            Button(onClick = { editingHabit = null; showEditor = true }, colors = ButtonDefaults.buttonColors(containerColor = theme.accentColor)) { Text("+ Стикер", color = theme.bgColor) }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            weekDays.forEachIndexed { idx, date ->
                val isSelected = date == selectedDate
                val dKey = date.toString()
                val dMD = date.format(DateTimeFormatter.ofPattern("MM-dd"))
                val hasTasks = habits.any { it.dateKey == dKey || it.repeat == RepeatType.DAILY || (it.repeat == RepeatType.YEARLY && it.dateKey.endsWith(dMD)) }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).padding(horizontal = 2.dp).background(if (isSelected) theme.accentColor else Color.Transparent, RoundedCornerShape(12.dp)).border(1.5.dp, theme.accentColor, RoundedCornerShape(12.dp)).clickable { selectedDate = date }.padding(vertical = 6.dp)) {
                    Text(dayNames[idx], color = if (isSelected) theme.bgColor else theme.textColor, fontSize = 11.sp)
                    Text("${date.dayOfMonth}", color = if (isSelected) theme.bgColor else theme.textColor, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(if (hasTasks) (if (isSelected) theme.bgColor else theme.accentColor) else Color.Transparent))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(dayHabits, key = { it.id }) { habit ->
                val stickyCol = StickyColors.find { it.id == habit.stickyColorId } ?: StickyColors.first()
                val tapeCol = TapeColors.getOrElse(habit.tapeIndex) { TapeColors.first() }.second
                val tilt = if (habit.id % 2L == 0L) -2.5f else 2.5f
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
                    Text(text = habit.time, color = theme.accentColor, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.width(56.dp).padding(top = 12.dp))
                    Box(modifier = Modifier.size(165.dp).rotate(tilt).combinedClickable(onClick = {}, onLongClick = { menuHabit = habit })) {
                        Column(modifier = Modifier.fillMaxSize().padding(top = 8.dp).background(stickyCol.bg, RoundedCornerShape(8.dp)).border(1.5.dp, stickyCol.text.copy(alpha = 0.4f), RoundedCornerShape(8.dp)).padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Text(habit.kaomoji, color = stickyCol.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(habit.title, color = stickyCol.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(habit.repeat.label, color = stickyCol.text.copy(alpha = 0.8f), fontSize = 11.sp)
                        }
                        Box(modifier = Modifier.align(Alignment.TopCenter).width(54.dp).height(16.dp).background(tapeCol, RoundedCornerShape(3.dp)))
                    }
                }
            }
        }
    }
    menuHabit?.let { target ->
        AlertDialog(onDismissRequest = { menuHabit = null }, title = { Text(target.title) }, text = {
            Column {
                TextButton(onClick = { editingHabit = target; menuHabit = null; showEditor = true }) { Text("✏️ Редактировать") }
                TextButton(onClick = { val nextRep = RepeatType.values()[(target.repeat.ordinal + 1) % RepeatType.values().size]; onAddOrUpdate(target.copy(repeat = nextRep)); menuHabit = null }) { Text("🔁 Периодичность: ${target.repeat.label}") }
                TextButton(onClick = { confirmDeleteHabit = target; menuHabit = null }) { Text("🗑️ Удалить", color = Color.Red) }
            }
        }, confirmButton = { TextButton(onClick = { menuHabit = null }) { Text("Закрыть") } })
    }
    confirmDeleteHabit?.let { target ->
        AlertDialog(onDismissRequest = { confirmDeleteHabit = null }, title = { Text("Удалить задачу?") }, text = { Text("Точно удалить «${target.title}»?") },
            confirmButton = { TextButton(onClick = { onDelete(target); confirmDeleteHabit = null }) { Text("Да", color = Color.Red) } },
            dismissButton = { TextButton(onClick = { confirmDeleteHabit = null }) { Text("Нет") } })
    }
    if (showEditor) HabitEditorDialog(editingHabit, selectedDate.toString(), { showEditor = false }) { onAddOrUpdate(it); showEditor = false }
}

@Composable
fun HabitEditorDialog(initial: HabitItem?, dateKey: String, onDismiss: () -> Unit, onSave: (HabitItem) -> Unit) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var time by remember { mutableStateOf(initial?.time ?: "09:00") }
    var repeat by remember { mutableStateOf(initial?.repeat ?: RepeatType.ONCE) }
    var colorId by remember { mutableStateOf(initial?.stickyColorId ?: "matcha") }
    var tapeIdx by remember { mutableIntStateOf(initial?.tapeIndex ?: 0) }
    var kaomoji by remember { mutableStateOf(initial?.kaomoji ?: "(*'∀')") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (initial == null) "Новый стикер-будильник" else "Редактировать стикер") }, text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название дела") })
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Время (ЧЧ:ММ)") })
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) { RepeatType.values().forEach { r -> FilterChip(selected = repeat == r, onClick = { repeat = r }, label = { Text(r.label, fontSize = 11.sp) }, modifier = Modifier.padding(end = 4.dp)) } }
            Spacer(Modifier.height(8.dp))
            Row { StickyColors.forEach { sc -> Box(modifier = Modifier.size(32.dp).padding(end = 6.dp).clip(CircleShape).background(sc.bg).border(if (colorId == sc.id) 3.dp else 1.dp, Color.Black, CircleShape).clickable { colorId = sc.id }) } }
            Spacer(Modifier.height(8.dp))
            Row { TapeColors.forEachIndexed { idx, (_, col) -> Box(modifier = Modifier.width(38.dp).height(18.dp).padding(end = 6.dp).background(col, RoundedCornerShape(4.dp)).border(if (tapeIdx == idx) 2.dp else 0.dp, Color.Black, RoundedCornerShape(4.dp)).clickable { tapeIdx = idx }) } }
            Spacer(Modifier.height(8.dp))
            Row { listOf("(*'∀')", "(^3^)", "(´• ω •`)", "★", "♡").forEach { k -> FilterChip(selected = kaomoji == k, onClick = { kaomoji = k }, label = { Text(k) }, modifier = Modifier.padding(end = 4.dp)) } }
        }
    }, confirmButton = { Button(onClick = { if (title.isNotBlank()) onSave(HabitItem(initial?.id ?: System.currentTimeMillis(), title.trim(), time.trim(), initial?.dateKey ?: dateKey, repeat, colorId, tapeIdx, kaomoji)) }) { Text("Сохранить") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}
@Composable
fun MoodJarScreen(theme: AppThemePalette, stars: List<MoodStar>, onAddStar: (MoodStar) -> Unit) {
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    val today = LocalDate.now()
    val weekDays = remember { val start = today.minusDays(today.dayOfWeek.value.toLong() - 1); (0..6).map { start.plusDays(it.toLong()) } }
    val dayNames = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    val filteredStars = if (selectedDate == null) stars else stars.filter { it.dateKey == selectedDate.toString() }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("✿ Баночка звёзд", color = theme.accentColor, style = MaterialTheme.typography.titleLarge)
            FilterChip(selected = selectedDate == null, onClick = { selectedDate = null }, label = { Text("Все дни") })
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            weekDays.forEachIndexed { idx, date ->
                val isSelected = selectedDate == date
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).padding(horizontal = 2.dp).background(if (isSelected) theme.accentColor else Color.Transparent, RoundedCornerShape(12.dp)).border(1.5.dp, theme.accentColor, RoundedCornerShape(12.dp)).clickable { selectedDate = if (isSelected) null else date }.padding(vertical = 6.dp)) {
                    Text(dayNames[idx], color = if (isSelected) theme.bgColor else theme.textColor, fontSize = 11.sp)
                    Text("${date.dayOfMonth}", color = if (isSelected) theme.bgColor else theme.textColor, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(modifier = Modifier.width(200.dp).height(230.dp).background(Color.White.copy(alpha = 0.35f), RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp, topStart = 12.dp, topEnd = 12.dp)).border(2.5.dp, theme.accentColor, RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp, topStart = 12.dp, topEnd = 12.dp)).padding(12.dp), contentAlignment = Alignment.BottomCenter) {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                filteredStars.forEach { star -> Text("★", color = star.mood.color, fontSize = 22.sp) }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (filteredStars.isNotEmpty()) {
            val total = filteredStars.size.toFloat()
            Column(modifier = Modifier.fillMaxWidth().background(theme.bgColor.copy(alpha = 0.7f), RoundedCornerShape(14.dp)).border(1.dp, theme.accentColor, RoundedCornerShape(14.dp)).padding(10.dp)) {
                Text("Процентное соотношение:", fontWeight = FontWeight.Bold, color = theme.accentColor, fontSize = 13.sp)
                MoodType.values().forEach { m ->
                    val cnt = filteredStars.count { it.mood == m }
                    val pct = ((cnt / total) * 100).roundToInt()
                    if (cnt > 0) Text("★ ${m.label}: $pct% ($cnt шт.)", color = theme.textColor, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Кинуть звёздочку в баночку:", color = theme.accentColor, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MoodType.values().forEach { mood ->
                Button(onClick = { onAddStar(MoodStar(System.currentTimeMillis(), (selectedDate ?: today).toString(), mood)) }, colors = ButtonDefaults.buttonColors(containerColor = mood.color)) {
                    Text("★ ${mood.label}", color = Color.Black, fontSize = 12.sp)
                }
            }
        }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DiaryScrapbookScreen(theme: AppThemePalette, items: MutableList<DiaryElement>, onSave: () -> Unit) {
    var sheetHeightDp by remember { mutableFloatStateOf(460f) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showStickerPicker by remember { mutableStateOf(false) }
    var showTextDialog by remember { mutableStateOf(false) }
    var newText by remember { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<DiaryElement?>(null) }
    var captionEditTarget by remember { mutableStateOf<DiaryElement?>(null) }
    var captionInput by remember { mutableStateOf("") }
    var confirmDeleteItem by remember { mutableStateOf<DiaryElement?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) { items.add(DiaryElement(System.currentTimeMillis(), "photo", uri.toString(), "Мой момент ✨", 40f, 80f)); onSave() }
    }
    val minAllowedHeight = max(360f, (items.maxOfOrNull { it.y + 170f } ?: 360f))

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
            Text("✿ Личный ежедневничек", color = theme.accentColor, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth().height(sheetHeightDp.dp).background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp)).border(1.5.dp, theme.accentColor.copy(alpha = 0.5f), RoundedCornerShape(16.dp))) {
                items.forEach { el ->
                    var offsetX by remember(el.id) { mutableFloatStateOf(el.x) }
                    var offsetY by remember(el.id) { mutableFloatStateOf(el.y) }
                    Box(modifier = Modifier.offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }.pointerInput(el.id, el.isPinned) {
                        if (!el.isPinned) detectDragGestures(onDragEnd = {
                            val idx = items.indexOfFirst { it.id == el.id }
                            if (idx >= 0) { items[idx] = items[idx].copy(x = offsetX, y = offsetY); onSave() }
                        }) { change, dragAmount ->
                            change.consume(); offsetX = max(0f, offsetX + dragAmount.x); offsetY = max(0f, offsetY + dragAmount.y)
                            if (offsetY + 180f > sheetHeightDp) sheetHeightDp = offsetY + 180f
                        }
                    }.combinedClickable(onClick = {}, onLongClick = { actionTarget = el })) {
                        when (el.type) {
                            "text" -> Text(el.content, color = theme.textColor, modifier = Modifier.widthIn(max = 220.dp).background(theme.bgColor.copy(alpha = 0.85f), RoundedCornerShape(10.dp)).border(1.dp, theme.accentColor, RoundedCornerShape(10.dp)).padding(10.dp))
                            "sticker" -> Text(el.content, fontSize = 42.sp)
                            "photo" -> Column(modifier = Modifier.widthIn(max = 175.dp).background(Color.White, RoundedCornerShape(6.dp)).border(1.dp, Color.LightGray, RoundedCornerShape(6.dp)).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                AsyncImage(model = el.content, contentDescription = "Фото", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
                                if (el.caption.isNotBlank()) { Spacer(Modifier.height(4.dp)); Text(el.caption, color = Color(0xFF604238), fontSize = 11.sp, textAlign = TextAlign.Center) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                OutlinedButton(onClick = { sheetHeightDp += 120f }) { Text("+ Продлить лист", color = theme.accentColor) }
                OutlinedButton(enabled = sheetHeightDp > minAllowedHeight + 5f, onClick = { sheetHeightDp = max(minAllowedHeight, sheetHeightDp - 120f) }) { Text("− Уменьшить лист", color = theme.accentColor) }
            }
        }
        Box(modifier = Modifier.align(Alignment.TopEnd).padding(14.dp)) {
            IconButton(onClick = { menuExpanded = !menuExpanded }, modifier = Modifier.background(theme.accentColor, CircleShape)) { Icon(Icons.Default.MoreVert, contentDescription = "Меню", tint = theme.bgColor) }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(text = { Text("📷 Добавить фото") }, onClick = { menuExpanded = false; photoPicker.launch("image/*") })
                DropdownMenuItem(text = { Text("✨ Выбрать стикер") }, onClick = { menuExpanded = false; showStickerPicker = true })
                DropdownMenuItem(text = { Text("✏️ Добавить запись") }, onClick = { menuExpanded = false; newText = ""; showTextDialog = true })
            }
        }
    }
    if (showStickerPicker) AlertDialog(onDismissRequest = { showStickerPicker = false }, title = { Text("Выбери наклейку") }, text = {
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { listOf("🍎", "🍒", "⭐", "🎀", "🐰", "💡", "☁️", "🌸", "🍓", "🧸").forEach { st -> Text(st, fontSize = 32.sp, modifier = Modifier.clickable { items.add(DiaryElement(System.currentTimeMillis(), "sticker", st, "", 90f, 120f)); onSave(); showStickerPicker = false }) } }
    }, confirmButton = { TextButton(onClick = { showStickerPicker = false }) { Text("Закрыть") } })
    if (showTextDialog) AlertDialog(onDismissRequest = { showTextDialog = false }, title = { Text("Новая запись") }, text = { OutlinedTextField(value = newText, onValueChange = { newText = it }) },
        confirmButton = { Button(onClick = { if (newText.isNotBlank()) { items.add(DiaryElement(System.currentTimeMillis(), "text", newText.trim(), "", 50f, 100f)); onSave() }; showTextDialog = false }) { Text("Приклеить") } },
        dismissButton = { TextButton(onClick = { showTextDialog = false }) { Text("Отмена") } })
    actionTarget?.let { target ->
        AlertDialog(onDismissRequest = { actionTarget = null }, title = { Text("Действие") }, text = {
            Column {
                TextButton(onClick = { val idx = items.indexOfFirst { it.id == target.id }; if (idx >= 0) { items[idx] = items[idx].copy(isPinned = !target.isPinned); onSave() }; actionTarget = null }) { Text(if (target.isPinned) "Открепить" else "Закрепить на листе") }
                if (target.type != "sticker") TextButton(onClick = { captionEditTarget = target; captionInput = if (target.type == "photo") target.caption else target.content; actionTarget = null }) { Text(if (target.type == "photo") "✏️ Подпись к фото" else "✏️ Редактировать") }
                TextButton(onClick = { confirmDeleteItem = target; actionTarget = null }) { Text("🗑️ Удалить", color = Color.Red) }
            }
        }, confirmButton = { TextButton(onClick = { actionTarget = null }) { Text("Закрыть") } })
    }
    captionEditTarget?.let { target ->
        AlertDialog(onDismissRequest = { captionEditTarget = null }, title = { Text("Изменить текст") }, text = { OutlinedTextField(value = captionInput, onValueChange = { captionInput = it }) },
            confirmButton = { Button(onClick = { val idx = items.indexOfFirst { it.id == target.id }; if (idx >= 0) { items[idx] = if (target.type == "photo") items[idx].copy(caption = captionInput) else items[idx].copy(content = captionInput); onSave() }; captionEditTarget = null }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { captionEditTarget = null }) { Text("Отмена") } })
    }
    confirmDeleteItem?.let { target ->
        AlertDialog(onDismissRequest = { confirmDeleteItem = null }, title = { Text("Удалить элемент?") }, text = { Text("Точно убрать с листа?") },
            confirmButton = { TextButton(onClick = { items.removeAll { it.id == target.id }; onSave(); confirmDeleteItem = null }) { Text("Да", color = Color.Red) } },
            dismissButton = { TextButton(onClick = { confirmDeleteItem = null }) { Text("Нет") } })
    }
}
@Composable
fun SettingsScreen(theme: AppThemePalette, themeIndex: Int, fontIndex: Int, onThemeChange: (Int) -> Unit, onFontChange: (Int) -> Unit, onOpenTutorial: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("notebook_prefs", Context.MODE_PRIVATE) }
    var alarmName by remember { mutableStateOf(prefs.getString("alarm_name", "Стандартный будильник") ?: "Стандартный будильник") }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            prefs.edit().putString("alarm_uri", uri.toString()).putString("alarm_name", "Своя мелодия 🎵").apply()
            alarmName = "Своя мелодия 🎵"
        }
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("✿ Настройки", color = theme.accentColor, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.size(48.dp).background(Color.White.copy(alpha = 0.6f), CircleShape).border(1.5.dp, theme.accentColor, CircleShape).clickable { onOpenTutorial() }.padding(4.dp)) { CuteTabbyKittenCanvas(pose = 0) }
        }
        Spacer(Modifier.height(16.dp))
        Text("Цветовая тема блокнота:", fontWeight = FontWeight.Bold, color = theme.accentColor)
        Spacer(Modifier.height(8.dp))
        AppThemes.forEachIndexed { idx, t ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).background(t.bgColor, RoundedCornerShape(12.dp)).border(if (themeIndex == idx) 3.dp else 1.dp, t.accentColor, RoundedCornerShape(12.dp)).clickable { onThemeChange(idx) }.padding(12.dp)) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(t.accentColor))
                Spacer(Modifier.width(10.dp))
                Text(t.name, color = t.textColor, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Шрифт блокнота:", fontWeight = FontWeight.Bold, color = theme.accentColor)
        Spacer(Modifier.height(8.dp))
        listOf("Округлый ретро", "Рукописный с завитками", "Обычный читаемый").forEachIndexed { idx, fname ->
            FilterChip(selected = fontIndex == idx, onClick = { onFontChange(idx) }, label = { Text(fname) }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("Мелодия будильника:", fontWeight = FontWeight.Bold, color = theme.accentColor)
        Text("Выбрано: $alarmName", color = theme.textColor, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Button(onClick = { audioPicker.launch(arrayOf("audio/*")) }, colors = ButtonDefaults.buttonColors(containerColor = theme.accentColor)) { Text("Выбрать свою музыку с телефона 🎵", color = theme.bgColor) }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)) }) { Text("Разрешить точные будильники и экран блокировки ⏰", color = theme.accentColor) }
    }
}

@Composable
fun KittenTutorialOverlay(theme: AppThemePalette, step: Int, onStepChange: (Int) -> Unit, onFinish: () -> Unit) {
    val steps = listOf(
        "Мяу! Я твой пушистый гид 🐾 На «Главной» слева живут дела на Сегодня и Завтра, а справа — фраза дня, факт и праздник!" to Alignment.BottomCenter,
        "Во вкладке «Дела» нажми «+ Стикер», чтобы поставить будильник! А если зажать стикер пальцем, его можно изменить, задать повтор или удалить." to Alignment.BottomCenter,
        "В «Баночке звёзд» кидай звёздочки своего настроения! Нажимай на дни недели сверху, чтобы смотреть проценты эмоций." to Alignment.BottomCenter,
        "В «Дневнике» нажми на три точки «⋮» в правом верхнем углу, чтобы загрузить фотокарточку, наклейку или запись!" to Alignment.BottomCenter,
        "Фото и наклейки можно двигать по листу, а если зажать фото — можно добавить подпись или тихо закрепить его, чтобы не сдвинуть!" to Alignment.TopCenter,
        "В «Настройках» выбери одну из 4 тем, шрифт и свою музыку для будильника! А если забудешь подсказки — просто нажми на меня вверху 🐱" to Alignment.BottomCenter
    )
    val (message, boxAlign) = steps[step.coerceIn(0, steps.lastIndex)]
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).padding(16.dp), contentAlignment = boxAlign) {
        Row(modifier = Modifier.fillMaxWidth().background(theme.bgColor, RoundedCornerShape(20.dp)).border(2.dp, theme.accentColor, RoundedCornerShape(20.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(84.dp)) { CuteTabbyKittenCanvas(pose = step) }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(message, color = theme.textColor, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    if (step > 0) TextButton(onClick = { onStepChange(step - 1) }) { Text("Назад") }
                    Button(onClick = { if (step < steps.lastIndex) onStepChange(step + 1) else onFinish() }, colors = ButtonDefaults.buttonColors(containerColor = theme.accentColor)) {
                        Text(if (step < steps.lastIndex) "Дальше →" else "Понятно, мяу!", color = theme.bgColor, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun CuteTabbyKittenCanvas(pose: Int) {
    val headTilt = if (pose % 2 == 1) 8f else -2f
    val pawLift = if (pose % 3 == 2) -8f else 0f
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height; val furBase = Color(0xFFB59E84); val furDark = Color(0xFF5D4B3B); val irisCol = Color(0xFF8EA64B)
        drawLine(furBase, Offset(w * 0.25f, h * 0.65f), Offset(w * 0.18f, h * 0.22f), strokeWidth = w * 0.11f)
        drawLine(furDark, Offset(w * 0.16f, h * 0.35f), Offset(w * 0.25f, h * 0.35f), strokeWidth = 3f)
        drawLine(furDark, Offset(w * 0.18f, h * 0.48f), Offset(w * 0.27f, h * 0.48f), strokeWidth = 3f)
        drawOval(furBase, topLeft = Offset(w * 0.22f, h * 0.50f), size = Size(w * 0.48f, h * 0.32f))
        drawRoundRect(furBase, topLeft = Offset(w * 0.26f, h * 0.72f), size = Size(w * 0.11f, h * 0.22f), cornerRadius = CornerRadius(10f, 10f))
        drawRoundRect(furBase, topLeft = Offset(w * 0.56f, h * 0.70f + pawLift), size = Size(w * 0.08f, h * 0.23f), cornerRadius = CornerRadius(8f, 8f))
        val cx = w * 0.66f; val cy = h * 0.44f + (headTilt * 0.3f); val r = w * 0.23f
        val rightEar = Path().apply { moveTo(cx + r * 0.2f, cy - r * 0.6f); lineTo(cx + r * 0.85f, cy - r * 1.35f); lineTo(cx + r * 0.9f, cy - r * 0.2f); close() }
        drawPath(rightEar, furBase)
        val leftEar = Path().apply { moveTo(cx - r * 0.85f, cy - r * 0.3f); lineTo(cx - r * 1.15f, cy - r * 0.85f); lineTo(cx - r * 0.35f, cy - r * 0.75f); close() }
        drawPath(leftEar, furBase)
        drawCircle(furBase, radius = r, center = Offset(cx, cy))
        listOf(Offset(cx - r * 0.36f, cy - r * 0.05f), Offset(cx + r * 0.36f, cy - r * 0.05f)).forEach { eo ->
            drawCircle(irisCol, radius = r * 0.26f, center = eo); drawCircle(Color(0xFF1A1412), radius = r * 0.19f, center = eo); drawCircle(Color.White, radius = r * 0.05f, center = Offset(eo.x - r * 0.07f, eo.y - r * 0.07f))
        }
        drawCircle(Color(0xFFE5989B), radius = r * 0.10f, center = Offset(cx, cy + r * 0.25f))
    }
}

