package com.example.myapplication2

import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.CalendarView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// --- DATA MODEL ---
data class CalendarEventModel(
    val id: String = "",
    val text: String = "",
    val isDone: Boolean = false,
    val category: String = "General",
    val time: String = "",
    val timestamp: Long = 0L,
    val dateString: String = ""
)

class CalendarActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE))
        setContent { DuoCalendarScreen(onBack = { finish() }) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuoCalendarScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val user = FirebaseAuth.getInstance().currentUser

    // State
    var selectedDate by remember { mutableStateOf(getTodayDateString()) }
    var currentMonthOffset by remember { mutableIntStateOf(0) }

    // Data Storage
    var allEventsMap by remember { mutableStateOf(mapOf<String, List<CalendarEventModel>>()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showAllEventsSheet by remember { mutableStateOf(false) }
    var eventToDelete by remember { mutableStateOf<Pair<String, CalendarEventModel>?>(null) }

    // Greeting Logic
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 0..11 -> "Good Morning"
        in 12..17 -> "Good Afternoon"
        else -> "Good Evening"
    }

    // --- FETCH ALL EVENTS ---
    LaunchedEffect(Unit) {
        if (user != null) {
            val db = FirebaseDatabase.getInstance().getReference("CalendarNotes").child(user.uid)
            db.addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val map = mutableMapOf<String, List<CalendarEventModel>>()
                    for (dateSnap in snapshot.children) {
                        val dateKey = dateSnap.key ?: continue
                        val eventsOnDate = mutableListOf<CalendarEventModel>()
                        for (eventSnap in dateSnap.children) {
                            try {
                                val item = eventSnap.getValue(CalendarEventModel::class.java)
                                if (item != null) eventsOnDate.add(item.copy(id = eventSnap.key ?: "", dateString = dateKey))
                            } catch (e: Exception) {}
                        }
                        if (eventsOnDate.isNotEmpty()) map[dateKey] = eventsOnDate
                    }
                    allEventsMap = map
                }
                override fun onCancelled(error: DatabaseError) {}
            })
        }
    }

    Scaffold(
        containerColor = Color(0xFFFAFAFA),
        modifier = Modifier.statusBarsPadding(),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(greeting, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.Gray)
                        Text("Professional Hub", fontWeight = FontWeight.Black, fontSize = 20.sp, color = DText)
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back", tint = DGrayShadow) } },
                actions = {
                    IconButton(onClick = { showAllEventsSheet = true }) {
                        Icon(Icons.Default.ListAlt, "All Events", tint = DBlue)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color(0xFFFAFAFA))
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = DBlue,
                contentColor = DWhite,
                shape = CircleShape,
                elevation = FloatingActionButtonDefaults.elevation(8.dp)
            ) {
                Icon(Icons.Default.Add, "Add Task")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp)) {

            // --- 1. CUSTOM CALENDAR ---
            CustomCalendarView(
                monthOffset = currentMonthOffset,
                selectedDate = selectedDate,
                eventsMap = allEventsMap,
                onDateSelected = { selectedDate = it },
                onMonthChange = { currentMonthOffset += it }
            )

            Spacer(modifier = Modifier.height(24.dp))

            // --- 2. DASHBOARD HEADER ---
            val selectedEvents = allEventsMap[selectedDate]?.sortedWith(compareBy({ it.isDone }, { it.category != "Urgent" }, { it.time })) ?: emptyList()
            val totalTasks = selectedEvents.size
            val doneTasks = selectedEvents.count { it.isDone }
            val progress = if (totalTasks > 0) doneTasks.toFloat() / totalTasks else 0f

            // Animated Progress
            val animatedProgress by animateFloatAsState(
                targetValue = progress,
                animationSpec = tween(durationMillis = 1000),
                label = "Progress"
            )

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TASKS FOR $selectedDate",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.Gray,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = if(totalTasks == 0) "No tasks yet" else "$doneTasks of $totalTasks Completed",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = DText
                    )
                }

                // CIRCULAR PROGRESS INDICATOR (The "Day Velocity" Ring)
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(50.dp)) {
                    CircularProgressIndicator(
                        progress = { 1f },
                        modifier = Modifier.fillMaxSize(),
                        color = DGray.copy(alpha = 0.3f),
                        strokeWidth = 4.dp,
                    )
                    CircularProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.fillMaxSize(),
                        color = DBlue,
                        strokeWidth = 4.dp,
                        strokeCap = StrokeCap.Round
                    )
                    Text(
                        text = "${(animatedProgress * 100).toInt()}%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = DBlue
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // --- 3. "PRIORITY ONE" CARD ---
            // Find the most important pending task (Urgent first, then General)
            val focusTask = selectedEvents.firstOrNull { !it.isDone }

            if (focusTask != null) {
                Text("PRIORITY ONE", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = DRed, letterSpacing = 0.5.sp)
                Spacer(modifier = Modifier.height(8.dp))
                FocusTaskCard(
                    event = focusTask,
                    onToggle = {
                        if (user != null) {
                            FirebaseDatabase.getInstance().getReference("CalendarNotes")
                                .child(user.uid).child(selectedDate).child(focusTask.id)
                                .child("isDone").setValue(true)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // --- 4. REMAINING LIST ---
            // Filter out the focus task so it doesn't appear twice (Optional logic, but looks cleaner)
            // For now, let's show all, but highlight the rest as "Up Next"

            Text("UP NEXT", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.Gray, letterSpacing = 0.5.sp)
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                if (selectedEvents.isEmpty()) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth().padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.CheckCircle, null, tint = DGreen.copy(0.5f), modifier = Modifier.size(64.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("All Clear!", color = Color.Gray, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Show list (excluding focus task if you want, but here we show all for clarity)
                items(selectedEvents) { event ->
                    // Don't show the focus task again if it's the very first one at the top?
                    // Let's just show standard cards here.
                    if (event.id != focusTask?.id || event.isDone) {
                        BeautifulEventCard(
                            event = event,
                            onToggle = {
                                if (user != null) {
                                    FirebaseDatabase.getInstance().getReference("CalendarNotes")
                                        .child(user.uid).child(selectedDate).child(event.id)
                                        .child("isDone").setValue(!event.isDone)
                                }
                            },
                            onLongPress = { eventToDelete = selectedDate to event },
                            onDoubleTap = {}
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }

    // --- DIALOGS ---
    if (showAddDialog) {
        DuoAddProEventDialog(
            date = selectedDate,
            onDismiss = { showAddDialog = false },
            onSave = { text, category, time ->
                if (text.isNotBlank() && user != null) {
                    val db = FirebaseDatabase.getInstance().getReference("CalendarNotes").child(user.uid).child(selectedDate)
                    val key = db.push().key
                    if (key != null) {
                        val newEvent = CalendarEventModel(key, text, false, category, time, System.currentTimeMillis(), selectedDate)
                        db.child(key).setValue(newEvent)
                    }
                    showAddDialog = false
                }
            }
        )
    }

    if (showAllEventsSheet) {
        AllEventsSheet(
            eventsMap = allEventsMap,
            onDismiss = { showAllEventsSheet = false },
            onEventDoubleTap = { dateStr ->
                selectedDate = dateStr
                try {
                    val clickedDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateStr)
                    val today = Calendar.getInstance()
                    val target = Calendar.getInstance().apply { time = clickedDate!! }
                    val diffYear = target.get(Calendar.YEAR) - today.get(Calendar.YEAR)
                    val diffMonth = diffYear * 12 + target.get(Calendar.MONTH) - today.get(Calendar.MONTH)
                    currentMonthOffset = diffMonth
                } catch (e: Exception) { currentMonthOffset = 0 }
                showAllEventsSheet = false
            }
        )
    }

    if (eventToDelete != null) {
        AlertDialog(
            onDismissRequest = { eventToDelete = null },
            title = { Text("Delete Task?", fontWeight = FontWeight.Bold) },
            text = { Text("Permanently delete '${eventToDelete!!.second.text}'?") },
            confirmButton = {
                Button(
                    onClick = {
                        if (user != null) {
                            FirebaseDatabase.getInstance().getReference("CalendarNotes")
                                .child(user.uid).child(eventToDelete!!.first).child(eventToDelete!!.second.id).removeValue()
                        }
                        eventToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DRed)
                ) { Text("DELETE", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { eventToDelete = null }) { Text("CANCEL", color = Color.Gray) } },
            containerColor = DWhite, shape = RoundedCornerShape(20.dp)
        )
    }
}

// --- NEW "PRIORITY ONE" FOCUS CARD ---
@Composable
fun FocusTaskCard(event: CalendarEventModel, onToggle: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2C3E50)), // Dark Professional Blue
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, tint = DYellow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(event.category.uppercase(), color = Color.White.copy(0.7f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(event.text, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                if(event.time.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Due at ${event.time}", color = DBlue.copy(alpha=0.8f), fontSize = 12.sp, fontWeight = FontWeight.Bold) // Light blue text
                }
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(0.1f))
                    .border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                // Empty circle implies "Click to Complete"
            }
        }
    }
}

// --- CUSTOM CALENDAR COMPONENT ---
@Composable
fun CustomCalendarView(
    monthOffset: Int,
    selectedDate: String,
    eventsMap: Map<String, List<CalendarEventModel>>,
    onDateSelected: (String) -> Unit,
    onMonthChange: (Int) -> Unit
) {
    val calendar = Calendar.getInstance()
    calendar.add(Calendar.MONTH, monthOffset)
    calendar.set(Calendar.DAY_OF_MONTH, 1)

    val currentMonthName = SimpleDateFormat("MMMM yyyy", Locale.US).format(calendar.time)
    val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)

    val year = calendar.get(Calendar.YEAR)
    val month = calendar.get(Calendar.MONTH) + 1

    Card(
        colors = CardDefaults.cardColors(containerColor = DWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onMonthChange(-1) }) { Icon(Icons.Default.ArrowBack, null) }
                Text(currentMonthName, fontWeight = FontWeight.Black, fontSize = 18.sp, color = DText)
                IconButton(onClick = { onMonthChange(1) }) { Icon(Icons.Default.ArrowForward, null) }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                    Text(it, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier.height(240.dp),
                userScrollEnabled = false
            ) {
                items(firstDayOfWeek - 1) { Spacer(modifier = Modifier.size(30.dp)) }

                items(daysInMonth) { i ->
                    val day = i + 1
                    val dateKey = String.format(Locale.US, "%d-%d-%d", year, month, day)
                    val isSelected = dateKey == selectedDate
                    val hasEvents = eventsMap.containsKey(dateKey)

                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) DBlue else Color.Transparent)
                            .clickable { onDateSelected(dateKey) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$day",
                                fontWeight = if(isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if(isSelected) DWhite else DText
                            )
                            if (hasEvents && !isSelected) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(DBlue))
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- STANDARD EVENT CARD ---
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BeautifulEventCard(
    event: CalendarEventModel,
    onToggle: () -> Unit,
    onLongPress: () -> Unit,
    onDoubleTap: () -> Unit
) {
    val (primaryColor, bgTint) = when(event.category) {
        "Urgent" -> DRed to Color(0xFFFFEBEE)
        "Work" -> DBlue to Color(0xFFE3F2FD)
        "Meeting" -> DYellow to Color(0xFFFFF8E1)
        "Personal" -> DGreen to Color(0xFFE8F5E9)
        else -> DGray to Color(0xFFF5F5F5)
    }

    val displayColor = if(event.isDone) Color.Gray else primaryColor
    val cardBg = if (event.isDone) Color(0xFFF0F0F0) else DWhite

    val interactionSource = remember { MutableInteractionSource() }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggle,
                onLongClick = onLongPress,
                onDoubleClick = onDoubleTap
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = if(event.isDone) 0.dp else 2.dp),
        border = if(event.isDone) BorderStroke(1.dp, Color.LightGray) else null
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(modifier = Modifier.fillMaxHeight().width(6.dp).background(displayColor))

            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (event.time.isNotEmpty()) {
                    Surface(color = if(event.isDone) Color.LightGray else bgTint, shape = RoundedCornerShape(6.dp)) {
                        Text(event.time, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if(event.isDone) DWhite else displayColor, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(event.category.uppercase(), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = displayColor)
                        if (event.dateString.isNotEmpty() && event.time.isEmpty()) Text(" • ${event.dateString}", fontSize = 9.sp, color = Color.Gray)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(event.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if(event.isDone) Color.Gray else DText, textDecoration = if(event.isDone) TextDecoration.LineThrough else null, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(if (event.isDone) Icons.Default.CheckCircle else Icons.Default.Circle, null, tint = if(event.isDone) DGreen else Color.LightGray.copy(alpha=0.5f), modifier = Modifier.size(22.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllEventsSheet(
    eventsMap: Map<String, List<CalendarEventModel>>,
    onDismiss: () -> Unit,
    onEventDoubleTap: (String) -> Unit
) {
    val allEvents = remember(eventsMap) {
        eventsMap.flatMap { it.value }.sortedWith(compareBy({ it.dateString }, { it.time }))
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = DWhite) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text("Upcoming Overview", fontSize = 20.sp, fontWeight = FontWeight.Black, color = DText)
            Text("Double tap any event to go to that date", fontSize = 12.sp, color = Color.Gray)
            Spacer(modifier = Modifier.height(16.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 40.dp)) {
                items(allEvents) { event ->
                    BeautifulEventCard(event = event, onToggle = {}, onLongPress = {}, onDoubleTap = { onEventDoubleTap(event.dateString) })
                }
                if (allEvents.isEmpty()) item { Text("No upcoming events found.", color = Color.Gray) }
            }
        }
    }
}

// --- ADD DIALOG (FIXED) ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuoAddProEventDialog(date: String, onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Work") }
    var selectedTime by remember { mutableStateOf("") }
    val categories = listOf("Work", "Urgent", "Meeting", "Personal")
    val calendar = Calendar.getInstance()
    val timePickerDialog = TimePickerDialog(context, { _, hourOfDay, minute ->
        val amPm = if (hourOfDay >= 12) "PM" else "AM"
        val hour = if (hourOfDay > 12) hourOfDay - 12 else if (hourOfDay == 0) 12 else hourOfDay
        selectedTime = String.format(Locale.US, "%02d:%02d %s", hour, minute, amPm)
    }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), false)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Task", fontWeight = FontWeight.Black, color = DText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Schedule for $date", color = Color.Gray, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                DuoTextField(value = text, onValueChange = { text = it }, placeholder = "What needs to be done?")
                Text("Category", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        val isSelected = selectedCategory == cat
                        val color = when(cat) { "Urgent"->DRed; "Work"->DBlue; "Meeting"->DYellow; else->DGreen }
                        FilterChip(
                            selected = isSelected, onClick = { selectedCategory = cat }, label = { Text(cat) }, enabled = true,
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = color.copy(alpha = 0.2f), selectedLabelColor = color),
                            border = FilterChipDefaults.filterChipBorder(enabled = true, selected = isSelected, borderColor = DGray, selectedBorderColor = color)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().border(1.dp, DGray, RoundedCornerShape(12.dp)).clickable { timePickerDialog.show() }.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if(selectedTime.isEmpty()) "Set Time" else selectedTime, fontWeight = FontWeight.Bold, color = if(selectedTime.isEmpty()) Color.Gray else DText)
                    Icon(Icons.Default.AccessTime, null, tint = DBlue)
                }
            }
        },
        confirmButton = { DuoButton(onClick = { onSave(text, selectedCategory, selectedTime) }, text = "ADD TASK", backgroundColor = DBlue, shadowColor = DBlueShadow, textColor = DWhite) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", fontWeight = FontWeight.Bold, color = Color.Gray) } },
        containerColor = DWhite, shape = RoundedCornerShape(20.dp)
    )
}

fun getTodayDateString(): String {
    val cal = Calendar.getInstance()
    val y = cal.get(Calendar.YEAR); val m = cal.get(Calendar.MONTH) + 1; val d = cal.get(Calendar.DAY_OF_MONTH)
    return String.format(Locale.US, "%d-%d-%d", y, m, d)
}