package com.example.salesforce.core.ui.screens

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.salesforce.core.errors.AppError
import com.example.salesforce.core.location.LocationService
import com.example.salesforce.core.network.ApiException
import com.example.salesforce.core.network.AuthRepository
import com.example.salesforce.core.network.UserActivityResponse
import com.example.salesforce.core.network.UserResponse
import com.example.salesforce.core.ui.PakistanTime
import com.example.salesforce.core.ui.components.LoadingOverlay
import com.example.salesforce.core.ui.components.MonthYearPickerHeader
import com.example.salesforce.core.ui.notifications.LocalAppNotifier
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

private fun parseJoiningDate(dateStr: String?): Calendar? {
    if (dateStr.isNullOrBlank()) return null
    return try {
        val normalized = dateStr.trim().replace(" ", "T")
        val datePart = normalized.split("T")[0]
        val parts = datePart.split("-")
        if (parts.size >= 3) {
            val y = parts[0].toInt()
            val m = parts[1].toInt()
            val d = parts[2].toInt()
            Calendar.getInstance().apply {
                clear()
                set(y, m - 1, d)
            }
        } else null
    } catch (_: Exception) {
        null
    }
}

@Composable
fun AttendanceScreen(
    repository: AuthRepository,
    currentUser: UserResponse?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val notifier = LocalAppNotifier.current
    val locationService = remember { LocationService(context) }

    var activityResponse by remember { mutableStateOf<UserActivityResponse?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }
    var loadingMessage by remember { mutableStateOf("Verifying location...") }
    var popupCoordinatesText by remember { mutableStateOf<String?>(null) }
    var markedTodayLocally by remember(currentUser?.id) { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val pakistanTimeZone = remember { PakistanTime.timeZone }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (!granted) {
            notifier.error(
                screen = "AttendanceScreen",
                operation = "permission",
                error = AppError.BACKEND_ERROR,
                cause = Exception("Please enable location permission to continue."),
            )
        }
    }

    val currentCal = Calendar.getInstance(pakistanTimeZone)
    var selectedYear by remember { mutableStateOf(currentCal.get(Calendar.YEAR)) }
    var selectedMonth by remember { mutableStateOf(currentCal.get(Calendar.MONTH) + 1) }

    LaunchedEffect(currentUser) {
        if (currentUser != null) {
            try {
                activityResponse = repository.getUserActivity(currentUser.id)
            } catch (e: Exception) {
                notifier.error("AttendanceScreen", "getUserActivity", AppError.BACKEND_ERROR, e)
            } finally {
                isLoading = false
            }
        } else {
            isLoading = false
        }
    }

    val cal = Calendar.getInstance(pakistanTimeZone).apply {
        set(selectedYear, selectedMonth - 1, 1)
    }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) // Sunday = 1, Monday = 2, ..., Saturday = 7
    val startOffset = firstDayOfWeek - Calendar.SUNDAY // 0 for Sun, 1 for Mon, ..., 6 for Sat
    val totalGridCount = startOffset + daysInMonth

    val todayCal = Calendar.getInstance(pakistanTimeZone)
    val todayYear = todayCal.get(Calendar.YEAR)
    val todayMonth = todayCal.get(Calendar.MONTH) + 1
    val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)

    val joiningCal = parseJoiningDate(currentUser?.dateOfJoining)
    val joiningYear = joiningCal?.get(Calendar.YEAR) ?: 2023
    val joiningMonth = (joiningCal?.get(Calendar.MONTH) ?: 0) + 1
    val joiningDay = joiningCal?.get(Calendar.DAY_OF_MONTH) ?: 1

    val monthAttendanceList: List<Boolean?>? = activityResponse?.attendanceMonths
        ?.find { it.year == selectedYear && it.month == selectedMonth }
        ?.attendance

    val isAlreadyMarked = markedTodayLocally || activityResponse?.attendanceMonths
        ?.find { it.year == todayYear && it.month == todayMonth }
        ?.attendance
        ?.getOrNull(todayDay - 1) == true
    val isCurrentMonthAndYear = selectedYear == todayYear && selectedMonth == todayMonth

    val hasMonthData = monthAttendanceList != null

    val dayHeaders = listOf("S", "M", "T", "W", "T", "F", "S")

    LoadingOverlay(
        isLoading = isSubmitting,
        message = loadingMessage,
    ) {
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
                    text = "Attendance Records",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                MonthYearPickerHeader(
                    selectedYear = selectedYear,
                    selectedMonth = selectedMonth,
                    onYearMonthChanged = { y, m ->
                        selectedYear = y
                        selectedMonth = m
                    },
                )

                Spacer(modifier = Modifier.height(16.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Daily Breakdown",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(modifier = Modifier.size(10.dp).background(Color(0xFF10B981), CircleShape))
                                    Text("Present", style = MaterialTheme.typography.labelSmall)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(modifier = Modifier.size(10.dp).background(Color(0xFFEF4444), CircleShape))
                                    Text("Absent", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        if (!hasMonthData) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(300.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No data to display",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            // Days of Week Header Row (S, M, T, W, T, F, S)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceAround,
                            ) {
                                dayHeaders.forEach { header ->
                                    Box(
                                        modifier = Modifier.width(42.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = header,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(7),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.height(300.dp),
                            ) {
                                items(totalGridCount) { index ->
                                    if (index < startOffset) {
                                        // Empty Alignment Spacer for Days Before Month 1st
                                        Spacer(modifier = Modifier.size(42.dp))
                                    } else {
                                        val day = index - startOffset + 1
                                        val attendance = monthAttendanceList.getOrNull(day - 1)

                                        val dayCal = Calendar.getInstance(pakistanTimeZone).apply {
                                            clear()
                                            set(selectedYear, selectedMonth - 1, day)
                                        }
                                        val dayOfWeek = dayCal.get(Calendar.DAY_OF_WEEK)
                                        val isWeekend = dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY

                                        // Lower Bound: Before Employee Joining Date
                                        val isBeforeJoining = when {
                                            selectedYear < joiningYear -> true
                                            selectedYear == joiningYear && selectedMonth < joiningMonth -> true
                                            selectedYear == joiningYear && selectedMonth == joiningMonth && day < joiningDay -> true
                                            else -> false
                                        }

                                        // Upper Bound: Today or Future Day (Today is NOT over yet!)
                                        val isTodayOrFuture = when {
                                            selectedYear > todayYear -> true
                                            selectedYear == todayYear && selectedMonth > todayMonth -> true
                                            selectedYear == todayYear && selectedMonth == todayMonth && day >= todayDay -> true
                                            else -> false
                                        }

                                        val isPresent = attendance == true
                                        val isAbsent = !isPresent && !isWeekend && !isBeforeJoining && !isTodayOrFuture

                                        val bgColor = when {
                                            isPresent -> Color(0xFF10B981).copy(alpha = 0.2f)
                                            isAbsent -> Color(0xFFEF4444).copy(alpha = 0.2f)
                                            else -> Color.Transparent
                                        }
                                        val textColor = when {
                                            isPresent -> Color(0xFF065F46)
                                            isAbsent -> Color(0xFF991B1B)
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }

                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .background(bgColor, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = day.toString(),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = textColor,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isLoading) {
                Spacer(modifier = Modifier.weight(1f))

                Button(
                    onClick = {
                        if (!locationService.hasLocationPermission()) {
                            notifier.error(
                                screen = "AttendanceScreen",
                                operation = "locationPermission",
                                error = AppError.BACKEND_ERROR,
                                cause = Exception("Please enable location permission to continue."),
                            )
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                            return@Button
                        }

                        if (!locationService.isGpsEnabled()) {
                            notifier.error(
                                screen = "AttendanceScreen",
                                operation = "gpsEnabled",
                                error = AppError.BACKEND_ERROR,
                                cause = Exception("Please enable GPS / Location services to continue."),
                            )
                            try {
                                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            } catch (_: Exception) {}
                            return@Button
                        }

                        val userId = currentUser?.id ?: return@Button
                        coroutineScope.launch {
                            isSubmitting = true
                            loadingMessage = "Verifying location..."
                            try {
                                // 1. Retrieve Office Coordinates via GET /api/v1/offices/me
                                val office = try {
                                    repository.getMyOffice()
                                } catch (_: Exception) {
                                    null
                                }

                                // 2. Fetch User Current Location
                                val locationDetails = locationService.getCurrentLocation()
                                if (locationDetails == null) {
                                    notifier.error(
                                        screen = "AttendanceScreen",
                                        operation = "getCurrentLocation",
                                        error = AppError.BACKEND_ERROR,
                                        cause = Exception("Unable to retrieve current location. Please try again."),
                                    )
                                    return@launch
                                }

                                val officeLat = office?.latitude
                                val officeLng = office?.longitude
                                val allowedRadiusMeters = (office?.radius ?: 150.0).toFloat()

                                val distanceMeters = if (officeLat != null && officeLng != null) {
                                    locationService.calculateDistanceMeters(
                                        startLat = locationDetails.latitude,
                                        startLng = locationDetails.longitude,
                                        endLat = officeLat,
                                        endLng = officeLng,
                                    )
                                } else 0f

                                // Temporary coordinates popup content
                                val coordsMsg = "Office Location:\nLat: ${officeLat ?: "N/A"}, Lng: ${officeLng ?: "N/A"}\n\n" +
                                    "Current Location:\nLat: ${locationDetails.latitude}, Lng: ${locationDetails.longitude} (Accuracy: ${locationDetails.accuracy}m)\n\n" +
                                    "Distance: ${distanceMeters.toInt()}m (Allowed: ${allowedRadiusMeters.toInt()}m)"

                                popupCoordinatesText = coordsMsg
                                notifier.info(coordsMsg)

                                Log.i(
                                    "AttendanceGeofence",
                                    "User Lat=${locationDetails.latitude}, Lng=${locationDetails.longitude}, Office Lat=$officeLat, Lng=$officeLng, Distance=${distanceMeters}m, Radius=${allowedRadiusMeters}m",
                                )

                                if (officeLat != null && officeLng != null && distanceMeters > allowedRadiusMeters) {
                                    val distanceStr = if (distanceMeters >= 1000f) {
                                        String.format(Locale.US, "%.1f km", distanceMeters / 1000f)
                                    } else {
                                        "${distanceMeters.toInt()}m"
                                    }
                                    notifier.error(
                                        screen = "AttendanceScreen",
                                        operation = "geofenceValidation",
                                        error = AppError.BACKEND_ERROR,
                                        cause = Exception("You are $distanceStr away from the office. Please be within ${allowedRadiusMeters.toInt()}m to mark attendance."),
                                    )
                                    return@launch
                                }

                                // 3. Distance check passed -> Mark Attendance!
                                loadingMessage = "Marking attendance..."
                                repository.markAttendance()
                                markedTodayLocally = true
                                notifier.success("Attendance marked successfully")
                                try {
                                    activityResponse = repository.getUserActivity(userId)
                                } catch (e: Exception) {
                                    notifier.error("AttendanceScreen", "getUserActivity", AppError.BACKEND_ERROR, e)
                                }
                            } catch (e: ApiException) {
                                if (e.statusCode == 409) {
                                    markedTodayLocally = true
                                    notifier.info("Attendance has already been marked today")
                                    try {
                                        activityResponse = repository.getUserActivity(userId)
                                    } catch (refreshError: Exception) {
                                        notifier.error("AttendanceScreen", "getUserActivity", AppError.BACKEND_ERROR, refreshError)
                                    }
                                } else {
                                    notifier.error("AttendanceScreen", "markAttendance", AppError.BACKEND_ERROR, e)
                                }
                            } catch (e: Exception) {
                                notifier.error("AttendanceScreen", "markAttendance", AppError.BACKEND_ERROR, e)
                            } finally {
                                isSubmitting = false
                            }
                        }
                    },
                    enabled = currentUser != null && isCurrentMonthAndYear && !isAlreadyMarked && !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        disabledContainerColor = if (isAlreadyMarked) Color(0xFF10B981)
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                        disabledContentColor = if (isAlreadyMarked) Color.White
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                    ),
                ) {
                    if (isAlreadyMarked) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = when {
                            isAlreadyMarked -> "Attendance Marked"
                            isSubmitting -> loadingMessage
                            else -> "Mark Attendance"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }

    if (popupCoordinatesText != null) {
        AlertDialog(
            onDismissRequest = { popupCoordinatesText = null },
            title = { Text("Location Coordinates", fontWeight = FontWeight.Bold) },
            text = { Text(popupCoordinatesText!!) },
            confirmButton = {
                Button(onClick = { popupCoordinatesText = null }) {
                    Text("OK")
                }
            },
        )
    }
}
