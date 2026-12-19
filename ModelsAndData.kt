package com.retro.notebook2000s

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.Icons


data class AppThemePalette(val id: String, val name: String, val bgColor: Color, val accentColor: Color, val lineColor: Color, val textColor: Color)

val AppThemes = listOf(
    AppThemePalette("butter_denim", "Butter Yellow & Denim", Color(0xFFF6EACC), Color(0xFF5E83AE), Color(0xFFDCCBA4), Color(0xFF2D435E)),
    AppThemePalette("strawberry_masala", "Strawberry Mousse & Masala", Color(0xFFF0CDD2), Color(0xFF9B5555), Color(0xFFD9AAB1), Color(0xFF5C2B2B)),
    AppThemePalette("matcha_cherry", "Matcha & Cherry", Color(0xFFBAD797), Color(0xFF670626), Color(0xFFA0C27A), Color(0xFF3E0417)),
    AppThemePalette("honey_cocoa", "Honey & Cocoa", Color(0xFFF3D77B), Color(0xFF604238), Color(0xFFD9BA5B), Color(0xFF3D2821))
)

data class StickyColorOption(val id: String, val name: String, val bg: Color, val text: Color)

val StickyColors = listOf(
    StickyColorOption("matcha", "Матча", Color(0xFFBAD797), Color(0xFF2A3B16)),
    StickyColorOption("cherry", "Вишня", Color(0xFF670626), Color(0xFFFFE6EC)),
    StickyColorOption("honey", "Мёд", Color(0xFFF3D77B), Color(0xFF4A3128)),
    StickyColorOption("cocoa", "Какао", Color(0xFF604238), Color(0xFFFFF3E0))
)

val TapeColors = listOf(
    "Зелёный скотч" to Color(0x998BC34A),
    "Розовый скотч" to Color(0x99F48FB1),
    "Джинсовый скотч" to Color(0x995E83AE),
    "Медовый скотч" to Color(0x99FFD54F)
)

enum class RepeatType(val label: String) { ONCE("Один раз"), DAILY("Каждый день"), WEEKLY("По дням недели"), YEARLY("Раз в год") }

data class HabitItem(val id: Long, val title: String, val time: String, val dateKey: String, val repeat: RepeatType = RepeatType.ONCE, val stickyColorId: String = "matcha", val tapeIndex: Int = 0, val kaomoji: String = "(*'∀')", val isDone: Boolean = false)

enum class MoodType(val label: String, val color: Color, val phrases: List<String>) {
    JOY("Радость", Color(0xFFFFD54F), listOf("Ты сегодня сияешь ярче солнышка! ✨", "Отличный настрой! Запиши этот момент в дневник 💛", "Твоя энергия сегодня просто волшебная! (*^▽^*)", "Пусть эта радость продлится до самого вечера!")),
    CALM("Спокойствие", Color(0xFF81C784), listOf("Гармония и уют — идеальный ритм для сегодняшнего дня 🍃", "Тихое счастье и внутренний покой — это суперсила!", "Ты в балансе с собой, и это чувствуется (´• ω •`)")),
    LOVE("Восторг / Любовь", Color(0xFFF48FB1), listOf("Сердечко порхает от нежности! Какой чудесный день 💖", "Вдохновение и тепло переполняют тебя сегодня!", "Волшебное настроение, как в любимой сказке 2000-х ✨")),
    SAD("Грусть", Color(0xFF64B5F6), listOf("Ты сегодня немного грустишь — скушай вкусную шоколадку и порадуй себя 🍫", "Обнимаю тебя крепко-крепко! 💙", "Укутайся в тёлый плед и посмотри любимый мультик 🧸")),
    ANGER("Злость", Color(0xFFE57373), listOf("Сделай глубокий вдох и медленный выдох... Ты сильнее любых раздражителей ❤️", "Выпей стакан прохладной воды и выдохни!", "Твои эмоции важны — порадуй себя чем-то вкусным 🍓"))
}

data class MoodStar(val id: Long, val dateKey: String, val mood: MoodType, val note: String = "")
data class DiaryElement(val id: Long, val type: String, val content: String, val caption: String = "", val x: Float = 40f, val y: Float = 60f, val isPinned: Boolean = false)

object DailyContentBank {
    val quotes = listOf("Маленькие шаги каждый день приводят к большим чудесам ✨", "Ты уже делаешь достаточно — просто продолжай в своём темпе 🌸", "Твоя жизнь — это твой личный дневник, украшай его красиво 🎀", "Волшебство случается там, где есть любовь к мелочам ★", "Верь в себя так же сильно, как в любимую мечту ✨")
    val facts = listOf("Сердце ёжика бьётся со скоростью около 300 ударов в минуту 🦔", "Выдры держатся за лапки во сне, чтобы их не унесло течением 🦦", "Слово «петрикор» означает приятный запах земли после дождя 🌧️", "Мёд никогда не портится — его находили съедобным спустя тысячи лет 🍯", "Клубника — единственная ягода, у которой семечки находятся снаружи 🍓")
    val holidays = mapOf("01-01" to "Новый год 🎄", "02-14" to "День всех влюблённых 💖", "02-23" to "День защитника Отечества ⭐", "03-08" to "Международный женский день 🌷", "08-03" to "Всемирный день арбуза 🍉", "12-31" to "Канун Нового года ✨")
    private val extraHolidays = listOf("День тёплых объятий 🤗", "День хорошего настроения ☀️", "День вкусного чая и печенек 🍪", "День комика и весёлых шуток 🎭", "День пушистых котиков 🐱")
    fun getForDayOfYear(dayOfYear: Int, monthDay: String): Triple<String, String, String> = Triple(quotes[dayOfYear % quotes.size], facts[(dayOfYear * 3 + 1) % facts.size], holidays[monthDay] ?: extraHolidays[dayOfYear % extraHolidays.size])
}

fun getAppFontFamily(fontIndex: Int): FontFamily = when (fontIndex) { 1 -> FontFamily.Cursive; 2 -> FontFamily.SansSerif; else -> FontFamily.Rounded }
