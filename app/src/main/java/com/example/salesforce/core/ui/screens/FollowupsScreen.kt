package com.example.salesforce.core.ui.screens

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.salesforce.core.errors.AppError
import com.example.salesforce.core.location.LocationService
import com.example.salesforce.core.network.AuthRepository
import com.example.salesforce.core.network.Customer
import com.example.salesforce.core.network.Industry
import com.example.salesforce.core.network.Meeting
import com.example.salesforce.core.network.MeetingCreateRequest
import com.example.salesforce.core.network.OrderItemPayload
import com.example.salesforce.core.network.Product
import com.example.salesforce.core.network.UserResponse
import com.example.salesforce.core.ui.PakistanTime
import com.example.salesforce.core.ui.components.NativeDateTimePickerDialog
import com.example.salesforce.core.ui.notifications.LocalAppNotifier
import kotlinx.coroutines.launch

@Composable
fun FollowupsScreen(
    repository: AuthRepository,
    currentUser: UserResponse?,
    onBack: () -> Unit,
) {
    val notifier = LocalAppNotifier.current
    val scope = rememberCoroutineScope()

    var meetings by remember { mutableStateOf<List<Meeting>>(emptyList()) }
    var customers by remember { mutableStateOf<List<Customer>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Upcoming, 1: Expired
    var meetingToEdit by remember { mutableStateOf<Meeting?>(null) }
    var historyCustomer by remember { mutableStateOf<Pair<Int, String>?>(null) }

    fun loadData() {
        scope.launch {
            isLoading = true
            try {
                val allMeetings = repository.getMeetings(executiveId = currentUser?.id)
                meetings = allMeetings
                    .filter { !it.followUpTime.isNullOrBlank() && it.isFollowedUp != true }
                    .sortedByDescending { it.id }
                customers = repository.getCustomers()
            } catch (e: Exception) {
                notifier.error("FollowupsScreen", "loadData", AppError.BACKEND_ERROR, e)
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadData()
    }

    val upcomingFollowups = remember(meetings) {
        meetings.filter { !PakistanTime.isExpired(it.followUpTime) }
    }
    val expiredFollowups = remember(meetings) {
        meetings.filter { PakistanTime.isExpired(it.followUpTime) }
    }

    val displayList = if (selectedTab == 0) upcomingFollowups else expiredFollowups

    if (historyCustomer != null) {
        CustomerMeetingHistorySubScreen(
            customerId = historyCustomer!!.first,
            customerName = historyCustomer!!.second,
            repository = repository,
            onBack = { historyCustomer = null },
        )
    } else if (meetingToEdit != null) {
        val associatedCustomer = customers.find { it.id == meetingToEdit!!.customerId }
        EditFollowupSubScreen(
            meeting = meetingToEdit!!,
            customer = associatedCustomer,
            repository = repository,
            currentUser = currentUser,
            onBack = { meetingToEdit = null },
            onUpdated = {
                meetingToEdit = null
                loadData()
            },
        )
    } else {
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
                    text = "Follow-ups",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Upcoming (${upcomingFollowups.size})", fontWeight = FontWeight.SemiBold) },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Expired (${expiredFollowups.size})", fontWeight = FontWeight.SemiBold) },
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (displayList.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (selectedTab == 0) "No upcoming follow-ups scheduled." else "No expired follow-ups.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(displayList) { meeting ->
                        val customer = customers.find { it.id == meeting.customerId }
                        val customerName = customer?.name ?: "Customer #${meeting.customerId}"
                        val businessName = customer?.businessName ?: "N/A"
                        val cellNumber = customer?.cellNumber ?: "N/A"
                        val timeStr = meeting.followUpTime.orEmpty()
                        val formattedTime = formatHumanDateTime(timeStr)

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = customerName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(onClick = { historyCustomer = Pair(meeting.customerId, customerName) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.History,
                                                contentDescription = "Customer History",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        IconButton(onClick = { meetingToEdit = meeting }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit Follow-up",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Business: $businessName",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Phone: $cellNumber",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                if (!meeting.product.isNullOrBlank()) {
                                    Text(
                                        text = "Product: ${meeting.product}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }

                                if ((meeting.amount ?: 0) > 0) {
                                    Text(
                                        text = "Amount: Rs. ${meeting.amount}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }

                                if (!meeting.feedback.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Notes: ${meeting.feedback}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selectedTab == 1) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = if (selectedTab == 1) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                        Text(
                                            text = "Due: $formattedTime",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selectedTab == 1) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EditFollowupSubScreen(
    meeting: Meeting,
    customer: Customer?,
    repository: AuthRepository,
    currentUser: UserResponse?,
    onBack: () -> Unit,
    onUpdated: () -> Unit,
) {
    val context = LocalContext.current
    val notifier = LocalAppNotifier.current
    val scope = rememberCoroutineScope()
    val locationService = remember { LocationService(context) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ -> }

    var status by remember { mutableStateOf(meeting.status) }
    var followUpTimeIso by remember { mutableStateOf(meeting.followUpTime ?: "") }
    var followUpDisplayStr by remember { mutableStateOf(if (!meeting.followUpTime.isNullOrBlank()) formatHumanDateTime(meeting.followUpTime) else "Select Date & Time...") }
    var showDateTimePicker by remember { mutableStateOf(false) }
    var feedbackText by remember { mutableStateOf(meeting.feedback ?: "") }
    var isSaving by remember { mutableStateOf(false) }

    var requiredAmount by remember { mutableStateOf(meeting.amount?.toString() ?: "") }
    var custCnic by remember { mutableStateOf(customer?.cnic ?: "") }

    var industries by remember { mutableStateOf<List<Industry>>(emptyList()) }
    var selectedIndustry by remember { mutableStateOf<Industry?>(null) }
    var productSearchQuery by remember { mutableStateOf("") }
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }

    LaunchedEffect(Unit) {
        try {
            industries = repository.getIndustries()
        } catch (e: Exception) {
            notifier.error("EditFollowup", "getIndustries", AppError.BACKEND_ERROR, e)
        }
    }

    LaunchedEffect(selectedIndustry, productSearchQuery) {
        if (selectedIndustry != null) {
            try {
                products = repository.getProducts(industryId = selectedIndustry!!.id, search = productSearchQuery.ifBlank { null })
            } catch (e: Exception) {
                notifier.error("EditFollowup", "getProducts", AppError.BACKEND_ERROR, e)
            }
        } else {
            products = emptyList()
            selectedProduct = null
        }
    }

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
                text = "Edit Follow-up #${meeting.id}",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Meeting Status:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("follow_up", "successful", "rejected").forEach { s ->
                    FilterChip(
                        selected = status == s,
                        onClick = { status = s },
                        label = { Text(s.replace("_", " ").uppercase()) },
                    )
                }
            }

            if (status == "successful") {
                OutlinedTextField(
                    value = custCnic,
                    onValueChange = { input -> if (input.length <= 13 && input.all { it.isDigit() }) custCnic = input },
                    label = { Text("Customer CNIC * (13 digits)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }

            if (status == "follow_up") {
                OutlinedButton(
                    onClick = { showDateTimePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Follow-up: $followUpDisplayStr")
                }
            }

            // Single-select RadioButton Product Selection
            Spacer(modifier = Modifier.height(4.dp))
            Text("Product Selection:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

            var industryExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = industryExpanded,
                onExpandedChange = { industryExpanded = !industryExpanded },
            ) {
                OutlinedTextField(
                    value = selectedIndustry?.name ?: "Select Industry...",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Industry *") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = industryExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                )
                ExposedDropdownMenu(
                    expanded = industryExpanded,
                    onDismissRequest = { industryExpanded = false },
                ) {
                    industries.forEach { ind ->
                        DropdownMenuItem(
                            text = { Text(ind.name) },
                            onClick = {
                                selectedIndustry = ind
                                selectedProduct = null
                                industryExpanded = false
                            },
                        )
                    }
                }
            }

            if (selectedIndustry != null) {
                var productDropdownExpanded by remember { mutableStateOf(false) }

                ExposedDropdownMenuBox(
                    expanded = productDropdownExpanded,
                    onExpandedChange = { productDropdownExpanded = !productDropdownExpanded },
                ) {
                    OutlinedTextField(
                        value = selectedProduct?.name ?: meeting.product ?: "Select Product...",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Product (${selectedIndustry?.name}) *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productDropdownExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                    )

                    ExposedDropdownMenu(
                        expanded = productDropdownExpanded,
                        onDismissRequest = { productDropdownExpanded = false },
                    ) {
                        if (products.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("No products available for this industry") },
                                onClick = { productDropdownExpanded = false },
                            )
                        } else {
                            products.forEach { prod ->
                                val isSelected = selectedProduct == prod
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            RadioButton(
                                                selected = isSelected,
                                                onClick = null,
                                            )
                                            Column {
                                                Text(prod.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                if (!prod.description.isNullOrBlank()) {
                                                    Text(prod.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        }
                                    },
                                    onClick = {
                                        selectedProduct = prod
                                        productDropdownExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = requiredAmount,
                onValueChange = { input -> requiredAmount = input.filter { it.isDigit() } },
                label = { Text("Amount (Rs.) *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )

            OutlinedTextField(
                value = feedbackText,
                onValueChange = { feedbackText = it },
                label = { Text("Feedback / Notes") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (status == "successful" && custCnic.isBlank()) {
                        notifier.error("EditFollowup", "validation", AppError.BACKEND_ERROR, Exception("CNIC is required for successful meetings"))
                        return@Button
                    }
                    if (status == "follow_up" && followUpTimeIso.isBlank()) {
                        notifier.error("EditFollowup", "validation", AppError.BACKEND_ERROR, Exception("Follow-up date and time are required"))
                        return@Button
                    }

                    // Enforce location capture
                    if (!locationService.hasLocationPermission()) {
                        notifier.error("EditFollowup", "location", AppError.BACKEND_ERROR, Exception("Location permission required to save meeting."))
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                        return@Button
                    }

                    if (!locationService.isGpsEnabled()) {
                        notifier.error("EditFollowup", "location", AppError.BACKEND_ERROR, Exception("GPS / Location services required to save meeting."))
                        try {
                            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        } catch (_: Exception) {}
                        return@Button
                    }

                    val execId = currentUser?.id ?: meeting.executiveId

                    scope.launch {
                        isSaving = true
                        try {
                            val locationDetails = locationService.getCurrentLocation()
                            if (locationDetails == null) {
                                notifier.error("EditFollowup", "location", AppError.BACKEND_ERROR, Exception("Unable to capture location. Please ensure GPS is active and try again."))
                                return@launch
                            }

                            val itemsPayload = if (selectedProduct != null) listOf(OrderItemPayload(productId = selectedProduct!!.id)) else null
                            val prodName = selectedProduct?.name ?: meeting.product

                            repository.updateMeeting(
                                id = meeting.id,
                                request = MeetingCreateRequest(
                                    customerId = meeting.customerId,
                                    executiveId = execId,
                                    status = status,
                                    cnic = custCnic.ifBlank { null },
                                    followUpTime = if (status == "follow_up") followUpTimeIso else null,
                                    feedback = feedbackText.ifBlank { null },
                                    product = prodName,
                                    amount = requiredAmount.toIntOrNull() ?: 0,
                                    latitude = locationDetails.latitude,
                                    longitude = locationDetails.longitude,
                                    items = itemsPayload,
                                ),
                            )
                            onUpdated()
                        } catch (e: Exception) {
                            notifier.error("EditFollowup", "updateMeeting", AppError.BACKEND_ERROR, e)
                        } finally {
                            isSaving = false
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                } else {
                    Text(
                        text = if (status == "successful") "Save Meeting & Order" else "Save Meeting",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showDateTimePicker) {
        NativeDateTimePickerDialog(
            onDateTimeSelected = { isoStr ->
                followUpTimeIso = isoStr
                followUpDisplayStr = formatHumanDateTime(isoStr)
                showDateTimePicker = false
            },
            onDismiss = { showDateTimePicker = false },
        )
    }
}

private fun formatHumanDateTime(isoString: String): String {
    return try {
        val normalized = isoString.trim().replace(" ", "T")
        if (normalized.contains("T")) {
            val parts = normalized.split("T")
            val dateComps = parts[0].split("-")
            val timeComps = if (parts.size > 1) parts[1].take(8).split(":") else emptyList()

            if (dateComps.size == 3) {
                val year = dateComps[0].toIntOrNull() ?: 2026
                val month = (dateComps[1].toIntOrNull() ?: 1) - 1
                val day = dateComps[2].toIntOrNull() ?: 1
                val hour = if (timeComps.size >= 1) timeComps[0].toIntOrNull() ?: 0 else 0
                val minute = if (timeComps.size >= 2) timeComps[1].toIntOrNull() ?: 0 else 0

                val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                val mStr = monthNames.getOrElse(month) { "Jan" }
                val amPm = if (hour >= 12) "PM" else "AM"
                val hour12 = when {
                    hour == 0 -> 12
                    hour > 12 -> hour - 12
                    else -> hour
                }
                val minStr = if (minute < 10) "0$minute" else "$minute"

                "$mStr $day, $year • $hour12:$minStr $amPm"
            } else {
                isoString
            }
        } else {
            isoString
        }
    } catch (_: Exception) {
        isoString
    }
}
