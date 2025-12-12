package com.example.myapplication2

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NotificationActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE))
        setContent { DuoNotificationScreen(onBack = { finish() }) }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DuoNotificationScreen(onBack: () -> Unit) {
    val currentUser = FirebaseAuth.getInstance().currentUser
    var notifications by remember { mutableStateOf(listOf<NotificationModel>()) }
    var selectedFilter by remember { mutableStateOf("All") } // All, Work, Announcement, Chat

    // FETCH NOTIFICATIONS
    LaunchedEffect(currentUser) {
        if (currentUser != null) {
            val db = FirebaseDatabase.getInstance().getReference("UserNotifications").child(currentUser.uid)
            val query = db.orderByChild("timestamp").limitToLast(100)

            query.addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val list = mutableListOf<NotificationModel>()
                    for (snap in snapshot.children) {
                        // Use existing model, ensuring ID is captured
                        val item = snap.getValue(NotificationModel::class.java)
                        if (item != null) {
                            // Ensure we capture the key if the model doesn't have it set from DB
                            val finalItem = if (item.id.isEmpty()) item.copy(id = snap.key ?: "") else item
                            list.add(finalItem)
                        }
                    }
                    notifications = list.reversed() // Newest first
                }
                override fun onCancelled(error: DatabaseError) {}
            })
        }
    }

    // FILTERING LOGIC
    val filteredNotifications = remember(notifications, selectedFilter) {
        if (selectedFilter == "All") notifications
        else notifications.filter { it.type.equals(selectedFilter, ignoreCase = true) }
    }

    // GROUPING LOGIC (New vs Earlier)
    val unreadItems = filteredNotifications.filter { !it.read }
    val readItems = filteredNotifications.filter { it.read }
    val unreadCount = unreadItems.size

    Scaffold(
        containerColor = Color(0xFFFAFAFA),
        modifier = Modifier.statusBarsPadding(),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Inbox", fontWeight = FontWeight.Black, fontSize = 20.sp, color = DText)
                        if (unreadCount > 0) {
                            Text("$unreadCount Unread", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DBlue)
                        } else {
                            Text("All caught up", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color.Gray)
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back", tint = DGrayShadow) } },
                actions = {
                    // "Mark All Read" Button
                    if (unreadCount > 0) {
                        IconButton(onClick = {
                            if (currentUser != null) {
                                val db = FirebaseDatabase.getInstance().getReference("UserNotifications").child(currentUser.uid)
                                unreadItems.forEach { db.child(it.id).child("read").setValue(true) }
                            }
                        }) {
                            Icon(Icons.Default.DoneAll, "Mark all read", tint = DBlue)
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color(0xFFFAFAFA))
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {

            // --- 1. FILTER CHIPS ---
            val filters = listOf("All", "work" to "Assignments", "announcement" to "Alerts", "chat" to "Messages")
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filters) { filter ->
                    val (key, label) = if (filter is Pair<*, *>) filter else filter to filter.toString()
                    val isSelected = selectedFilter == key

                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedFilter = key.toString() },
                        label = { Text(label.toString()) },
                        leadingIcon = if (isSelected) { { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) } } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DBlue.copy(alpha = 0.1f),
                            selectedLabelColor = DBlue
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = DGray,
                            selectedBorderColor = DBlue
                        )
                    )
                }
            }

            // --- 2. NOTIFICATION LIST ---
            if (filteredNotifications.isEmpty()) {
                // Empty State
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.NotificationsOff, null, tint = DGray, modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("No notifications here", fontWeight = FontWeight.Bold, color = Color.Gray)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 40.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Section: NEW
                    if (unreadItems.isNotEmpty()) {
                        stickyHeader {
                            SectionHeader("New")
                        }
                        items(unreadItems, key = { it.id }) { item ->
                            DuoNotificationCardReal(
                                item = item,
                                onClick = {
                                    if (currentUser != null) {
                                        FirebaseDatabase.getInstance().getReference("UserNotifications")
                                            .child(currentUser.uid).child(item.id).child("read").setValue(true)
                                    }
                                },
                                onDelete = {
                                    if (currentUser != null) {
                                        FirebaseDatabase.getInstance().getReference("UserNotifications")
                                            .child(currentUser.uid).child(item.id).removeValue()
                                    }
                                }
                            )
                        }
                    }

                    // Section: EARLIER
                    if (readItems.isNotEmpty()) {
                        stickyHeader {
                            SectionHeader("Earlier")
                        }
                        items(readItems, key = { it.id }) { item ->
                            DuoNotificationCardReal(
                                item = item,
                                onClick = {}, // Already read
                                onDelete = {
                                    if (currentUser != null) {
                                        FirebaseDatabase.getInstance().getReference("UserNotifications")
                                            .child(currentUser.uid).child(item.id).removeValue()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(title: String) {
    Surface(
        color = Color(0xFFFAFAFA),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Gray,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun DuoNotificationCardReal(
    item: NotificationModel,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    // Styling based on Read/Unread
    val containerColor = if (item.read) Color.White else Color(0xFFE3F2FD).copy(alpha = 0.3f) // Very light blue for unread
    val textColor = if (item.read) DText else Color.Black
    val fontWeight = if (item.read) FontWeight.Normal else FontWeight.Bold

    // Icon Logic
    val (iconColor, icon) = when (item.type.lowercase()) {
        "work" -> DRed to Icons.Default.Warning
        "announcement" -> DBlue to Icons.Default.Campaign
        "file" -> DGreen to Icons.Default.Folder
        "chat" -> DYellow to Icons.Default.Chat
        else -> DGray to Icons.Default.Notifications
    }

    val timeString = try {
        SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()).format(Date(item.timestamp))
    } catch (e: Exception) { "" }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if(item.read) 0.dp else 2.dp),
        border = if(item.read) BorderStroke(1.dp, Color(0xFFEEEEEE)) else null, // Subtle border for read items
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Icon Bubble
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(iconColor.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconColor, modifier = Modifier.size(24.dp))
            }

            Spacer(modifier = Modifier.width(16.dp))

            // 2. Content
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.title,
                        fontWeight = fontWeight,
                        fontSize = 15.sp,
                        color = textColor
                    )
                    // Unread Dot
                    if (!item.read) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(DBlue))
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = item.body,
                    fontSize = 13.sp,
                    color = Color.Gray,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "${item.subjectCode} • $timeString",
                    fontSize = 11.sp,
                    color = iconColor.copy(alpha = 0.8f),
                    fontWeight = FontWeight.SemiBold
                )
            }

            // 3. Delete Button
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, "Delete", tint = Color.LightGray, modifier = Modifier.size(20.dp))
            }
        }
    }
}