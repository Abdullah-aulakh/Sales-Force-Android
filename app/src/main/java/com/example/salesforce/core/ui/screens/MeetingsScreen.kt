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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.salesforce.core.errors.AppError
import com.example.salesforce.core.location.LocationService
import com.example.salesforce.core.network.ApiException
import com.example.salesforce.core.network.AuthRepository
import com.example.salesforce.core.network.Customer
import com.example.salesforce.core.network.CustomerCreateRequest
import com.example.salesforce.core.network.Industry
import com.example.salesforce.core.network.Meeting
import com.example.salesforce.core.network.MeetingCreateRequest
import com.example.salesforce.core.network.OrderItemPayload
import com.example.salesforce.core.network.Product
import com.example.salesforce.core.network.UserResponse
import com.example.salesforce.core.ui.components.DatePickerHeader
import com.example.salesforce.core.ui.components.NativeDateTimePickerDialog
import com.example.salesforce.core.ui.components.formatOrdinalDate
import com.example.salesforce.core.ui.components.getTodayIsoDate
import com.example.salesforce.core.ui.notifications.LocalAppNotifier
import kotlinx.coroutines.launch

@Composable
fun MeetingsScreen(
    repository: AuthRepository,
    currentUser: UserResponse?,
    onBack: () -> Unit,
) {
    val notifier = LocalAppNotifier.current
    val scope = rememberCoroutineScope()

    var meetings by remember { mutableStateOf<List<Meeting>>(emptyList()) }
    var customers by remember { mutableStateOf<List<Customer>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var showCreateSubScreen by remember { mutableStateOf(false) }
    var meetingToEdit by remember { mutableStateOf<Meeting?>(null) }
    var historyCustomer by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf("ALL") }
    var selectedDateIso by remember { mutableStateOf(getTodayIsoDate()) }

    fun loadData(query: String? = null, dateIso: String = selectedDateIso) {
        scope.launch {
            isLoading = true
            try {
                val dateMeetings = repository.getMeetingsByDate(date = dateIso, executiveId = currentUser?.id)
                customers = repository.getCustomers()
                meetings = if (query.isNullOrBlank()) {
                    dateMeetings
                } else {
                    dateMeetings.filter { m ->
                        val customer = customers.find { c -> c.id == m.customerId }
                        customer?.name?.contains(query, ignoreCase = true) == true
                    }
                }
            } catch (e: Exception) {
                notifier.error("MeetingsScreen", "loadData", AppError.BACKEND_ERROR, e)
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(searchQuery, selectedDateIso) {
        loadData(searchQuery, selectedDateIso)
    }

    if (historyCustomer != null) {
        CustomerMeetingHistorySubScreen(
            customerId = historyCustomer!!.first,
            customerName = historyCustomer!!.second,
            repository = repository,
            onBack = { historyCustomer = null },
        )
    } else if (showCreateSubScreen) {
        CreateMeetingSubScreen(
            repository = repository,
            currentUser = currentUser,
            onBack = { showCreateSubScreen = false },
            onMeetingCreated = {
                showCreateSubScreen = false
                loadData(searchQuery, selectedDateIso)
            },
        )
    } else if (meetingToEdit != null) {
        val associatedCustomer = customers.find { it.id == meetingToEdit!!.customerId }
        EditMeetingSubScreen(
            meeting = meetingToEdit!!,
            customer = associatedCustomer,
            repository = repository,
            currentUser = currentUser,
            onBack = { meetingToEdit = null },
            onUpdated = {
                meetingToEdit = null
                loadData(searchQuery, selectedDateIso)
            },
        )
    } else {
        val statusFiltered = meetings.filter { meeting ->
            if (selectedStatusFilter == "ALL") true else meeting.status == selectedStatusFilter
        }
        val (followUpMeetings, otherMeetings) = statusFiltered.partition { it.status == "follow_up" }
        val latestFollowUpsPerCustomer = followUpMeetings
            .groupBy { it.customerId }
            .mapValues { (_, list) -> list.maxByOrNull { m -> m.id } }
            .values
            .filterNotNull()

        val filteredMeetings = (otherMeetings + latestFollowUpsPerCustomer).sortedByDescending { it.id }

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
                    text = "Meetings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                ) {
                    IconButton(onClick = { showCreateSubScreen = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Create Meeting",
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Filter by customer name...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )

                var filterMenuExpanded by remember { mutableStateOf(false) }
                Box {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selectedStatusFilter != "ALL") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(54.dp),
                    ) {
                        IconButton(onClick = { filterMenuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = "Filter Status",
                                tint = if (selectedStatusFilter != "ALL") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = filterMenuExpanded,
                        onDismissRequest = { filterMenuExpanded = false },
                    ) {
                        listOf("ALL", "successful", "follow_up", "rejected").forEach { statusOption ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (statusOption == "ALL") "All Statuses" else statusOption.replace("_", " ").uppercase(),
                                        fontWeight = if (selectedStatusFilter == statusOption) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                onClick = {
                                    selectedStatusFilter = statusOption
                                    filterMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            DatePickerHeader(
                selectedDateIso = selectedDateIso,
                onDateSelected = { newDate ->
                    selectedDateIso = newDate
                },
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (filteredMeetings.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No meetings found for ${formatOrdinalDate(selectedDateIso)}.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(filteredMeetings) { meeting ->
                        val customer = customers.find { it.id == meeting.customerId }
                        val customerName = customer?.name ?: "Customer #${meeting.customerId}"
                        val business = customer?.businessName ?: "N/A"
                        val formattedDate = formatHumanDateTime(meeting.createdAt)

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
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp),
                                    ) {
                                        Text(
                                            text = customerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Business: $business",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = when (meeting.status) {
                                            "successful" -> MaterialTheme.colorScheme.primaryContainer
                                            "follow_up" -> MaterialTheme.colorScheme.tertiaryContainer
                                            else -> MaterialTheme.colorScheme.errorContainer
                                        },
                                    ) {
                                        Text(
                                            text = meeting.status.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            color = when (meeting.status) {
                                                "successful" -> MaterialTheme.colorScheme.onPrimaryContainer
                                                "follow_up" -> MaterialTheme.colorScheme.onTertiaryContainer
                                                else -> MaterialTheme.colorScheme.onErrorContainer
                                            },
                                        )
                                    }
                                }

                                if (!meeting.feedback.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Feedback: ${meeting.feedback}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Created: $formattedDate",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                        if (customer != null) {
                                            IconButton(onClick = { meetingToEdit = meeting }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = "Edit Meeting",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp),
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
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CreateMeetingSubScreen(
    repository: AuthRepository,
    currentUser: UserResponse?,
    onBack: () -> Unit,
    onMeetingCreated: () -> Unit,
) {
    val context = LocalContext.current
    val notifier = LocalAppNotifier.current
    val scope = rememberCoroutineScope()
    val locationService = remember { LocationService(context) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ -> }

    var custName by remember { mutableStateOf("") }
    var custBusiness by remember { mutableStateOf("") }
    var custCell by remember { mutableStateOf("") }
    var custAddress by remember { mutableStateOf("") }
    var custCnic by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("successful") }
    var followUpTimeIso by remember { mutableStateOf("") }
    var followUpDisplayStr by remember { mutableStateOf("Select Date & Time...") }
    var showDateTimePicker by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf("") }
    var isCreating by remember { mutableStateOf(false) }
    val clientRequestId = remember { java.util.UUID.randomUUID().toString() }

    // Product single-select RadioButton state
    var industries by remember { mutableStateOf<List<Industry>>(emptyList()) }
    var selectedIndustry by remember { mutableStateOf<Industry?>(null) }
    var productSearchQuery by remember { mutableStateOf("") }
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }

    LaunchedEffect(Unit) {
        try {
            industries = repository.getIndustries()
        } catch (e: Exception) {
            notifier.error("CreateMeeting", "getIndustries", AppError.BACKEND_ERROR, e)
        }
    }

    LaunchedEffect(selectedIndustry, productSearchQuery) {
        if (selectedIndustry != null) {
            try {
                products = repository.getProducts(industryId = selectedIndustry!!.id, search = productSearchQuery.ifBlank { null })
            } catch (e: Exception) {
                notifier.error("CreateMeeting", "getProducts", AppError.BACKEND_ERROR, e)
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
                text = "Create Meeting & Order",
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
            Text("Customer Details:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

            OutlinedTextField(
                value = custName,
                onValueChange = { custName = it },
                label = { Text("Customer Name *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = custBusiness,
                onValueChange = { custBusiness = it },
                label = { Text("Business Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = custCell,
                onValueChange = { input -> custCell = input.filter { it.isDigit() } },
                label = { Text("Cell Number *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            OutlinedTextField(
                value = custAddress,
                onValueChange = { custAddress = it },
                label = { Text("Address") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text("Meeting Status:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("successful", "follow_up", "rejected").forEach { s ->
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
                        value = selectedProduct?.name ?: "Select Product...",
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

            // Amount field for ALL status cases
            OutlinedTextField(
                value = amountText,
                onValueChange = { input -> amountText = input.filter { it.isDigit() } },
                label = { Text("Amount (Rs.) *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )

            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = feedback,
                onValueChange = { feedback = it },
                label = { Text("Feedback / Notes") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (custName.isBlank() || custCell.isBlank()) {
                        notifier.error("CreateMeeting", "validation", AppError.BACKEND_ERROR, Exception("Customer name and cell number are required"))
                        return@Button
                    }
                    if (status == "successful" && custCnic.isBlank()) {
                        notifier.error("CreateMeeting", "validation", AppError.BACKEND_ERROR, Exception("CNIC is required for successful meetings"))
                        return@Button
                    }
                    if (selectedProduct == null) {
                        notifier.error("CreateMeeting", "validation", AppError.BACKEND_ERROR, Exception("Please select a product"))
                        return@Button
                    }
                    if (amountText.isBlank()) {
                        notifier.error("CreateMeeting", "validation", AppError.BACKEND_ERROR, Exception("Amount is required"))
                        return@Button
                    }
                    if (status == "follow_up" && followUpTimeIso.isBlank()) {
                        notifier.error("CreateMeeting", "validation", AppError.BACKEND_ERROR, Exception("Follow-up date and time are required"))
                        return@Button
                    }
                    if (currentUser == null) {
                        notifier.error("CreateMeeting", "validation", AppError.BACKEND_ERROR, Exception("User not authenticated"))
                        return@Button
                    }

                    // Enforce location capture
                    if (!locationService.hasLocationPermission()) {
                        notifier.error("CreateMeeting", "location", AppError.BACKEND_ERROR, Exception("Location permission required to save meeting."))
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                        return@Button
                    }

                    if (!locationService.isGpsEnabled()) {
                        notifier.error("CreateMeeting", "location", AppError.BACKEND_ERROR, Exception("GPS / Location services required to save meeting."))
                        try {
                            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        } catch (_: Exception) {}
                        return@Button
                    }

                    scope.launch {
                        isCreating = true
                        try {
                            val locationDetails = locationService.getCurrentLocation()
                            if (locationDetails == null) {
                                notifier.error("CreateMeeting", "location", AppError.BACKEND_ERROR, Exception("Unable to capture location. Please ensure GPS is active and try again."))
                                return@launch
                            }

                            val itemsPayload = listOf(OrderItemPayload(productId = selectedProduct!!.id))

                            repository.createMeeting(
                                MeetingCreateRequest(
                                    requestId = clientRequestId,
                                    name = custName,
                                    businessName = custBusiness.ifBlank { null },
                                    address = custAddress.ifBlank { null },
                                    cellNumber = custCell.ifBlank { null },
                                    cnic = custCnic.ifBlank { null },
                                    executiveId = currentUser.id,
                                    status = status,
                                    followUpTime = if (status == "follow_up") followUpTimeIso else null,
                                    feedback = feedback.ifBlank { null },
                                    product = selectedProduct!!.name,
                                    amount = amountText.toIntOrNull() ?: 0,
                                    latitude = locationDetails.latitude,
                                    longitude = locationDetails.longitude,
                                    items = itemsPayload,
                                ),
                            )
                            onMeetingCreated()
                        } catch (e: ApiException) {
                            if (e.statusCode == 409) {
                                notifier.info("Meeting already has been created")
                                onMeetingCreated()
                            } else {
                                notifier.error("CreateMeeting", "createMeeting", AppError.BACKEND_ERROR, e)
                            }
                        } catch (e: Exception) {
                            notifier.error("CreateMeeting", "createMeeting", AppError.BACKEND_ERROR, e)
                        } finally {
                            isCreating = false
                        }
                    }
                },
                enabled = !isCreating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                if (isCreating) {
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EditMeetingSubScreen(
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

    var custName by remember { mutableStateOf(customer?.name ?: "") }
    var custBusiness by remember { mutableStateOf(customer?.businessName ?: "") }
    var custCell by remember { mutableStateOf(customer?.cellNumber ?: "") }
    var custAddress by remember { mutableStateOf(customer?.address ?: "") }
    var custCnic by remember { mutableStateOf(customer?.cnic ?: "") }
    var amountText by remember { mutableStateOf(meeting.amount?.toString() ?: "") }

    val availableStatuses = remember(meeting.status) {
        listOf("successful", "follow_up", "rejected").filter { it != meeting.status }
    }
    var status by remember { mutableStateOf(availableStatuses.firstOrNull() ?: "follow_up") }

    var followUpTimeIso by remember { mutableStateOf(meeting.followUpTime ?: "") }
    var followUpDisplayStr by remember { mutableStateOf(if (!meeting.followUpTime.isNullOrBlank()) formatHumanDateTime(meeting.followUpTime) else "Select Date & Time...") }
    var showDateTimePicker by remember { mutableStateOf(false) }
    var feedbackText by remember { mutableStateOf(meeting.feedback ?: "") }
    var isSaving by remember { mutableStateOf(false) }

    var industries by remember { mutableStateOf<List<Industry>>(emptyList()) }
    var selectedIndustry by remember { mutableStateOf<Industry?>(null) }
    var productSearchQuery by remember { mutableStateOf("") }
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }

    LaunchedEffect(Unit) {
        try {
            industries = repository.getIndustries()
        } catch (e: Exception) {
            notifier.error("EditMeeting", "getIndustries", AppError.BACKEND_ERROR, e)
        }
    }

    LaunchedEffect(selectedIndustry, productSearchQuery) {
        if (selectedIndustry != null) {
            try {
                products = repository.getProducts(industryId = selectedIndustry!!.id, search = productSearchQuery.ifBlank { null })
            } catch (e: Exception) {
                notifier.error("EditMeeting", "getProducts", AppError.BACKEND_ERROR, e)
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
                text = "Edit Meeting #${meeting.id}",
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
            Text("Customer Details:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            OutlinedTextField(
                value = custName,
                onValueChange = { custName = it },
                label = { Text("Customer Name *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = custBusiness,
                onValueChange = { custBusiness = it },
                label = { Text("Business Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = custCell,
                onValueChange = { input -> custCell = input.filter { it.isDigit() } },
                label = { Text("Cell Number *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            OutlinedTextField(
                value = custAddress,
                onValueChange = { custAddress = it },
                label = { Text("Address") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text("Meeting Status (Current: ${meeting.status.uppercase()}):", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                availableStatuses.forEach { s ->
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
                value = amountText,
                onValueChange = { input -> amountText = input.filter { it.isDigit() } },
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
                    if (custName.isBlank() || custCell.isBlank()) {
                        notifier.error("EditMeeting", "validation", AppError.BACKEND_ERROR, Exception("Customer name and cell number are required"))
                        return@Button
                    }
                    if (status == "successful" && custCnic.isBlank()) {
                        notifier.error("EditMeeting", "validation", AppError.BACKEND_ERROR, Exception("CNIC is required for successful meetings"))
                        return@Button
                    }
                    if (status == "follow_up" && followUpTimeIso.isBlank()) {
                        notifier.error("EditMeeting", "validation", AppError.BACKEND_ERROR, Exception("Follow-up date and time are required"))
                        return@Button
                    }

                    // Enforce location capture
                    if (!locationService.hasLocationPermission()) {
                        notifier.error("EditMeeting", "location", AppError.BACKEND_ERROR, Exception("Location permission required to save meeting."))
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                        return@Button
                    }

                    if (!locationService.isGpsEnabled()) {
                        notifier.error("EditMeeting", "location", AppError.BACKEND_ERROR, Exception("GPS / Location services required to save meeting."))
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
                                notifier.error("EditMeeting", "location", AppError.BACKEND_ERROR, Exception("Unable to capture location. Please ensure GPS is active and try again."))
                                return@launch
                            }

                            if (customer != null) {
                                repository.updateCustomer(
                                    id = customer.id,
                                    request = CustomerCreateRequest(
                                        name = custName,
                                        businessName = custBusiness.ifBlank { null },
                                        cellNumber = custCell.ifBlank { null },
                                        address = custAddress.ifBlank { null },
                                        cnic = custCnic.ifBlank { null },
                                    ),
                                )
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
                                    amount = amountText.toIntOrNull() ?: 0,
                                    latitude = locationDetails.latitude,
                                    longitude = locationDetails.longitude,
                                    items = itemsPayload,
                                ),
                            )
                            onUpdated()
                        } catch (e: Exception) {
                            notifier.error("EditMeeting", "updateMeeting", AppError.BACKEND_ERROR, e)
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
