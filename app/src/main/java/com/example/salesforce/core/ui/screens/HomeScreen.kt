package com.example.salesforce.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.salesforce.core.network.AuthRepository
import com.example.salesforce.core.network.UserResponse
import com.example.salesforce.core.ui.components.CircularPercentageIndicator
import com.example.salesforce.core.ui.screens.AttendanceScreen
import com.example.salesforce.core.ui.screens.FollowupsScreen
import com.example.salesforce.core.ui.screens.MeetingsScreen
import com.example.salesforce.core.ui.screens.OrdersScreen
import kotlinx.coroutines.launch

private enum class HomeSubScreen {
    None, Orders, Meetings, Attendance, Followups, Notifications
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: AuthRepository? = null,
    userResponse: UserResponse? = null,
    resetTrigger: Int = 0,
    onRefresh: suspend () -> Unit = {},
) {
    var isRefreshing by remember { mutableStateOf(false) }
    var isLoadingHome by remember { mutableStateOf(true) }
    var activeSubScreen by remember { mutableStateOf(HomeSubScreen.None) }
    var showPriorityBanner by remember { mutableStateOf(true) }

    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            activeSubScreen = HomeSubScreen.None
        }
    }

    // Always refetch Home data & show loading overlay whenever landing on Home screen or returning from sub-screen
    LaunchedEffect(Unit, activeSubScreen) {
        if (activeSubScreen == HomeSubScreen.None) {
            isLoadingHome = true
            try {
                onRefresh()
            } finally {
                isLoadingHome = false
            }
        }
    }

    if (activeSubScreen != HomeSubScreen.None && repository != null) {
        when (activeSubScreen) {
            HomeSubScreen.Orders -> OrdersScreen(
                repository = repository,
                currentUser = userResponse,
                onBack = { activeSubScreen = HomeSubScreen.None },
            )
            HomeSubScreen.Meetings -> MeetingsScreen(
                repository = repository,
                currentUser = userResponse,
                onBack = { activeSubScreen = HomeSubScreen.None },
            )
            HomeSubScreen.Attendance -> AttendanceScreen(
                repository = repository,
                currentUser = userResponse,
                onBack = { activeSubScreen = HomeSubScreen.None },
            )
            HomeSubScreen.Followups -> FollowupsScreen(
                repository = repository,
                currentUser = userResponse,
                onBack = { activeSubScreen = HomeSubScreen.None },
            )
            HomeSubScreen.Notifications -> NotificationsSubScreen(
                userResponse = userResponse,
                onNavigateToFollowups = { activeSubScreen = HomeSubScreen.Followups },
                onBack = { activeSubScreen = HomeSubScreen.None },
            )
            else -> {}
        }
    } else {
        if (isLoadingHome && userResponse == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Refreshing data...",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        } else {
            val userName = userResponse?.name ?: "User"
            val managerName = userResponse?.managerName
            val managerId = userResponse?.managerId

            val todaysFollowups = userResponse?.todaysFollowups ?: 0
            val expiredFollowups = userResponse?.expiredFollowups ?: 0
            val upcomingFollowups = userResponse?.upcomingFollowups ?: 0
            val totalFollowups = todaysFollowups + expiredFollowups + upcomingFollowups

            // Direct metrics from backend GET /api/v1/users/home
            val monthlyOrdersTarget = userResponse?.monthlyOrdersTarget ?: userResponse?.monthlyTargets ?: 100
            val dailyOrdersTarget = userResponse?.dailyOrdersTarget ?: userResponse?.dailyTargets ?: 10
            val monthlyMeetingsTarget = userResponse?.monthlyMeetingsTarget ?: userResponse?.monthlyTargets ?: 100
            val dailyMeetingsTarget = userResponse?.dailyMeetingsTarget ?: userResponse?.dailyTargets ?: 10

            val todayOrders = userResponse?.todayOrders ?: 0
            val todayMeetings = userResponse?.todayMeetings ?: 0
            val monthlyOrders = userResponse?.monthlyOrders ?: 0
            val monthlyMeetings = userResponse?.monthlyMeetings ?: 0
            val allTimeOrders = userResponse?.allTimeOrders ?: 0
            val allTimeMeetings = userResponse?.allTimeMeetings ?: 0

            // Computed percentages based directly on backend userResponse data
            val monthlyOrderPct = if (monthlyOrdersTarget > 0) ((monthlyOrders.toFloat() / monthlyOrdersTarget.toFloat()) * 100f).coerceIn(0f, 100f) else 0f
            val dailyOrderPct = if (dailyOrdersTarget > 0) ((todayOrders.toFloat() / dailyOrdersTarget.toFloat()) * 100f).coerceIn(0f, 100f) else 0f
            val monthlyMeetingPct = if (monthlyMeetingsTarget > 0) ((monthlyMeetings.toFloat() / monthlyMeetingsTarget.toFloat()) * 100f).coerceIn(0f, 100f) else 0f
            val dailyMeetingPct = if (dailyMeetingsTarget > 0) ((todayMeetings.toFloat() / dailyMeetingsTarget.toFloat()) * 100f).coerceIn(0f, 100f) else 0f

            val monthlySuccessRate = if (monthlyMeetings > 0) ((monthlyOrders.toFloat() / monthlyMeetings.toFloat()) * 100f).toInt().coerceIn(0, 100) else 0
            val allTimeSuccessRate = if (allTimeMeetings > 0) ((allTimeOrders.toFloat() / allTimeMeetings.toFloat()) * 100f).toInt().coerceIn(0, 100) else 0

            val priorityNotificationMessage = when {
                todaysFollowups > 0 -> "You have $todaysFollowups follow-up(s) scheduled for today."
                expiredFollowups > 0 -> "You have $expiredFollowups expired follow-up(s) pending."
                upcomingFollowups > 0 -> "You have $upcomingFollowups upcoming follow-up(s) scheduled."
                else -> null
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    coroutineScope.launch {
                        isRefreshing = true
                        try {
                            onRefresh()
                        } finally {
                            isRefreshing = false
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    // 1. Welcome Section Header + Notification Icon Bell with Red Dot
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Welcome back!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = userName,
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            ) {
                                val managerText = when {
                                    !managerName.isNullOrBlank() -> "Managed by $managerName"
                                    managerId != null -> "Manager ID: #$managerId"
                                    else -> "Director Managed"
                                }
                                Text(
                                    text = managerText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 0.dp, vertical = 5.dp),
                                )
                            }
                        }

                        // Notification Bell with Red Dot Badge
                        Box(contentAlignment = Alignment.TopEnd) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(48.dp),
                            ) {
                                IconButton(onClick = { activeSubScreen = HomeSubScreen.Notifications }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Notifications,
                                        contentDescription = "Notifications",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }

                            if (totalFollowups > 0) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 2.dp, end = 2.dp)
                                        .size(12.dp)
                                        .background(Color.Red, CircleShape),
                                )
                            }
                        }
                    }

                    // 2. Priority Startup Dropdown Notification Banner
                    if (showPriorityBanner && priorityNotificationMessage != null) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { activeSubScreen = HomeSubScreen.Followups },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Pending Follow-up Alert",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = priorityNotificationMessage,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                IconButton(
                                    onClick = { showPriorityBanner = false },
                                    modifier = Modifier.size(24.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }

                    // 3. Orders Target Progression Section
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeSubScreen = HomeSubScreen.Orders },
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Orders Target Progression",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Card(
                                modifier = Modifier.weight(1f),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                CircularPercentageIndicator(
                                    percentage = monthlyOrderPct,
                                    title = "Monthly Orders",
                                    subtitle = "$monthlyOrders of $monthlyOrdersTarget orders",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                )
                            }

                            Card(
                                modifier = Modifier.weight(1f),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                CircularPercentageIndicator(
                                    percentage = dailyOrderPct,
                                    title = "Daily Orders",
                                    subtitle = "$todayOrders of $dailyOrdersTarget orders",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                )
                            }
                        }
                    }

                    // 4. Meetings Target Progression Section
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeSubScreen = HomeSubScreen.Meetings },
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Meetings Target Progression",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Card(
                                modifier = Modifier.weight(1f),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                CircularPercentageIndicator(
                                    percentage = monthlyMeetingPct,
                                    title = "Monthly Meetings",
                                    subtitle = "$monthlyMeetings of $monthlyMeetingsTarget meetings",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                )
                            }

                            Card(
                                modifier = Modifier.weight(1f),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                CircularPercentageIndicator(
                                    percentage = dailyMeetingPct,
                                    title = "Daily Meetings",
                                    subtitle = "$todayMeetings of $dailyMeetingsTarget meetings",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                )
                            }
                        }
                    }

                    // 5. Performance Overview Section
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Performance Overview",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            PerformanceMetricCard(
                                modifier = Modifier.weight(1f),
                                label = "Success Rate",
                                targetValue = monthlySuccessRate,
                                suffix = "%",
                                trend = "Monthly conversion",
                                color = MaterialTheme.colorScheme.primary,
                            )
                            PerformanceMetricCard(
                                modifier = Modifier.weight(1f),
                                label = "Success Rate",
                                targetValue = allTimeSuccessRate,
                                suffix = "%",
                                trend = "All-time conversion",
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            ActivityOverviewCard(
                                modifier = Modifier.weight(1f),
                                title = "Meetings",
                                currentValue = monthlyMeetings,
                                totalValue = allTimeMeetings,
                                period = "Monthly / All-time",
                            )
                            ActivityOverviewCard(
                                modifier = Modifier.weight(1f),
                                title = "Orders",
                                currentValue = monthlyOrders,
                                totalValue = allTimeOrders,
                                period = "Monthly / All-time",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsSubScreen(
    userResponse: UserResponse?,
    onNavigateToFollowups: () -> Unit,
    onBack: () -> Unit,
) {
    val todaysFollowups = userResponse?.todaysFollowups ?: 0
    val expiredFollowups = userResponse?.expiredFollowups ?: 0
    val upcomingFollowups = userResponse?.upcomingFollowups ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(40.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = "Notifications",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Today's Follow-ups Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onBack()
                        onNavigateToFollowups()
                    },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Event,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Today's Follow-ups",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (todaysFollowups > 0) "$todaysFollowups pending today" else "No follow-ups due today",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "View →",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            // Expired Follow-ups Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onBack()
                        onNavigateToFollowups()
                    },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Expired Follow-ups",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (expiredFollowups > 0) "$expiredFollowups expired pending" else "No expired follow-ups",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "View →",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            // Upcoming Follow-ups Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onBack()
                        onNavigateToFollowups()
                    },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Upcoming Follow-ups",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (upcomingFollowups > 0) "$upcomingFollowups upcoming scheduled" else "No upcoming follow-ups",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "View →",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun PerformanceMetricCard(
    label: String,
    targetValue: Int,
    suffix: String,
    trend: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val animatable = remember { Animatable(0f) }

    LaunchedEffect(targetValue) {
        animatable.animateTo(
            targetValue = targetValue.toFloat(),
            animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
        )
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${animatable.value.toInt()}$suffix",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = color,
            )
            Text(
                text = trend,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun ActivityOverviewCard(
    title: String,
    currentValue: Int,
    totalValue: Int,
    period: String,
    modifier: Modifier = Modifier,
) {
    val currentAnimatable = remember { Animatable(0f) }
    val totalAnimatable = remember { Animatable(0f) }

    LaunchedEffect(currentValue, totalValue) {
        currentAnimatable.animateTo(
            targetValue = currentValue.toFloat(),
            animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
        )
        totalAnimatable.animateTo(
            targetValue = totalValue.toFloat(),
            animationSpec = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
        )
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${currentAnimatable.value.toInt()}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "/ ${totalAnimatable.value.toInt()}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            Text(
                text = period,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
