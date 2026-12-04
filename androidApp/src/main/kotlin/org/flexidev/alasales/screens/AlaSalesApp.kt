package org.flexidev.alasales.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import org.flexidev.alasales.data.model.Customer
import org.flexidev.alasales.data.model.CustomerDocument
import org.flexidev.alasales.data.model.DuplicateCustomerConflict
import org.flexidev.alasales.data.model.HandlingRequestItem
import org.flexidev.alasales.data.model.SalesFollowUp
import org.flexidev.alasales.data.model.SalespersonDirectoryItem
import org.flexidev.alasales.data.model.Vehicle
import org.flexidev.alasales.data.model.VehicleCatalogueMaster
import org.flexidev.alasales.data.model.VehicleSaleRequest
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.flexidev.alasales.data.sync.SyncManager
import org.flexidev.alasales.data.sync.SyncState
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlaSalesApp() {
    val authViewModel: AuthViewModel = koinViewModel()
    val session by authViewModel.currentSession.collectAsState()

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF1E40AF),
            secondary = Color(0xFF0D9488),
            background = Color(0xFFF8FAFC)
        )
    ) {
        if (session == null) {
            AuthScreen(authViewModel = authViewModel)
        } else {
            MainDashboard(
                userId = session!!.user.id,
                userName = session!!.user.fullName,
                onLogout = { authViewModel.logout() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(authViewModel: AuthViewModel) {
    var isRegisterMode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isEmailVerified by remember { mutableStateOf(false) }

    val uiState by authViewModel.uiState.collectAsState()
    val verifiedInfo by authViewModel.verifiedEmailInfo.collectAsState()
    val isLoading = uiState is AuthUiState.Loading

    LaunchedEffect(uiState) {
        if (uiState is AuthUiState.EmailVerified) {
            isEmailVerified = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ALA Sales Mobile", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary, titleContentColor = Color.White)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (isRegisterMode) "Salesperson Self-Registration" else "Sign In to ALA Sales",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (!isRegisterMode) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; authViewModel.clearError() },
                    label = { Text("Username") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isLoading
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; authViewModel.clearError() },
                    label = { Text("Password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !isLoading
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { authViewModel.login(username, password) },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Sign In")
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(
                    onClick = {
                        isRegisterMode = true
                        isEmailVerified = false
                        authViewModel.resetRegistration()
                    },
                    enabled = !isLoading
                ) {
                    Text("New Sales Personnel? Register here")
                }
            } else {
                if (!isEmailVerified) {
                    Text("Enter your official company email to verify your sales personnel record:", fontSize = 13.sp, color = Color.Gray)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; authViewModel.clearError() },
                        label = { Text("Company Email") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isLoading
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { authViewModel.checkEmail(email) },
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Verify Email")
                        }
                    }
                } else {
                    verifiedInfo?.let { info ->
                        Surface(
                            color = Color(0xFFEFF6FF),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Verified: ${info.salespersonName ?: email.trim()}",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = Color(0xFF1E3A8A)
                                )
                                if (!info.branchName.isNullOrBlank()) {
                                    Text(
                                        text = "Branch: ${info.branchName}",
                                        fontSize = 12.sp,
                                        color = Color(0xFF475569)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it; authViewModel.clearError() },
                        label = { Text("Choose Username") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isLoading
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; authViewModel.clearError() },
                        label = { Text("Choose Password") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !isLoading
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { authViewModel.completeRegistration(email, username, password) },
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Complete Registration")
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = {
                            isEmailVerified = false
                            authViewModel.resetRegistration()
                        },
                        enabled = !isLoading
                    ) {
                        Text("Change Email", fontSize = 12.sp)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        isRegisterMode = false
                        isEmailVerified = false
                        authViewModel.resetRegistration()
                    },
                    enabled = !isLoading
                ) {
                    Text("Already registered? Sign In")
                }
            }

            if (uiState is AuthUiState.Error) {
                Spacer(modifier = Modifier.height(12.dp))
                Text((uiState as AuthUiState.Error).message, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))
            var showServerDialog by remember { mutableStateOf(false) }
            var serverUrlInput by remember { mutableStateOf(authViewModel.getServerUrl()) }
            TextButton(onClick = { showServerDialog = true }) {
                Text("Server: ${authViewModel.getServerUrl()}", fontSize = 11.sp, color = Color.Gray)
            }

            if (showServerDialog) {
                AlertDialog(
                    onDismissRequest = { showServerDialog = false },
                    title = { Text("Server API URL", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
                    text = {
                        Column {
                            Text("Default: https://alagroup-hub.appspot.com (or local dev: http://10.0.2.2:8080)", fontSize = 12.sp, color = Color.Gray)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = serverUrlInput,
                                onValueChange = { serverUrlInput = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            authViewModel.setServerUrl(serverUrlInput)
                            showServerDialog = false
                        }) {
                            Text("Save")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showServerDialog = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboard(userId: Long, userName: String, onLogout: () -> Unit) {
    var selectedTab by remember { mutableStateOf(0) }
    val syncManager: SyncManager = koinInject()
    val syncState by syncManager.syncState.collectAsState()
    val pendingOutbox by syncManager.outbox.collectAsState()
    val scope = rememberCoroutineScope()

    val isSyncing = syncState is SyncState.Syncing
    var showSuccessBanner by remember { mutableStateOf(false) }
    var bannerMessage by remember { mutableStateOf<String?>(null) }
    var bannerIsError by remember { mutableStateOf(false) }

    LaunchedEffect(userId) {
        showSuccessBanner = false
        syncManager.performFullSync()
    }

    LaunchedEffect(syncState) {
        when (val state = syncState) {
            is SyncState.Error -> {
                bannerIsError = true
                bannerMessage = state.error
            }
            is SyncState.Success -> {
                if (showSuccessBanner) {
                    bannerIsError = false
                    bannerMessage = state.message
                    showSuccessBanner = false
                }
            }
            else -> {}
        }
    }

    LaunchedEffect(bannerMessage, bannerIsError) {
        val msg = bannerMessage ?: return@LaunchedEffect
        delay(if (bannerIsError) 5000L else 2500L)
        if (bannerMessage == msg) {
            bannerMessage = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ALA Sales", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(userName, fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            showSuccessBanner = true
                            scope.launch {
                                syncManager.performFullSync()
                            }
                        },
                        enabled = !isSyncing
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else if (pendingOutbox.isNotEmpty()) {
                            BadgedBox(
                                badge = {
                                    Badge(
                                        containerColor = Color(0xFFF59E0B),
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = if (pendingOutbox.size > 99) "99+" else pendingOutbox.size.toString(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Sync Now", tint = Color.White)
                            }
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Sync Now", tint = Color.White)
                        }
                    }
                    IconButton(onClick = onLogout) {
                        Icon(Icons.Default.ExitToApp, contentDescription = "Logout", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary, titleContentColor = Color.White)
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Person, contentDescription = "Clients") },
                    label = { Text("Clients") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Done, contentDescription = "Approvals") },
                    label = { Text("Approvals") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.DateRange, contentDescription = "Follow-ups") },
                    label = { Text("Follow-ups") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.ShoppingCart, contentDescription = "Catalogue") },
                    label = { Text("Catalogue") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (selectedTab) {
                0 -> CustomersTab()
                1 -> ApprovalsTab()
                2 -> FollowUpsTab()
                3 -> CatalogueTab()
            }

            bannerMessage?.let { msg ->
                Surface(
                    color = (if (bannerIsError) Color(0xFFDC2626) else Color(0xFF0D9488)).copy(alpha = 0.96f),
                    shape = RoundedCornerShape(12.dp),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (bannerIsError) Icons.Default.Warning else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { bannerMessage = null },
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomersTab() {
    val customerViewModel: CustomerViewModel = koinViewModel()
    val customers by customerViewModel.customers.collectAsState()
    val selectedCustomer by customerViewModel.selectedCustomer.collectAsState()
    val duplicateConflict by customerViewModel.duplicateConflict.collectAsState()
    val myHandlingRequests by customerViewModel.myHandlingRequests.collectAsState()
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var universeTab by remember { mutableStateOf("ACTIVE") } // ACTIVE, HISTORICAL, REQUESTS
    var selectedFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    val activeUniverse = remember(customers) { customers.filterNot { it.isReadOnlyHistorical } }
    val historicalCustomers = remember(customers) { customers.filter { it.isReadOnlyHistorical } }
    val pendingRequestCount = remember(myHandlingRequests) {
        myHandlingRequests.count { it.status.equals("PENDING", ignoreCase = true) }
    }

    LaunchedEffect(Unit) {
        customerViewModel.loadMyHandlingRequests()
    }

    if (selectedCustomer != null) {
        CustomerDetailScreen(
            customer = selectedCustomer!!,
            customerViewModel = customerViewModel,
            onBack = { customerViewModel.clearSelectedCustomer() }
        )
    } else {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        when (universeTab) {
                            "HISTORICAL" -> "Past / Handed Over (${historicalCustomers.size})"
                            "REQUESTS" -> "Handling Requests (${myHandlingRequests.size})"
                            else -> "My Customer Universe (${activeUniverse.size})"
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        when (universeTab) {
                            "HISTORICAL" -> "Read-only historical transactions from handed-over accounts"
                            "REQUESTS" -> "Cross-account handling requests awaiting Web Admin approval"
                            else -> "Clients entered by you or endorsed to your account"
                        },
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
                Button(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Lead", fontSize = 13.sp, maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Universe Scope Switcher: My Universe / Handed Over / Requests
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tabs = listOf(
                    Triple("ACTIVE", "My Universe (${activeUniverse.size})", Color(0xFF1E40AF)),
                    Triple("HISTORICAL", "Handed Over (${historicalCustomers.size})", Color(0xFFB45309)),
                    Triple("REQUESTS", if (pendingRequestCount > 0) "Requests ($pendingRequestCount)" else "Requests", Color(0xFF0F766E))
                )
                tabs.forEach { (key, label, activeColor) ->
                    val selected = universeTab == key
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                universeTab = key
                                if (key == "REQUESTS") customerViewModel.loadMyHandlingRequests()
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) activeColor else Color(0xFFF1F5F9),
                        border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else Color(0xFF334155),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (universeTab == "REQUESTS") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Submitted Requests", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                    TextButton(onClick = { customerViewModel.loadMyHandlingRequests() }) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Refresh", fontSize = 12.sp)
                    }
                }
                if (myHandlingRequests.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(44.dp))
                            Text("No handling requests filed yet.", color = Color.Gray, fontSize = 13.sp)
                            Text("When you enter a phone number handled by another salesperson, you can submit a transfer request here.", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        }
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(myHandlingRequests) { req ->
                            val (statusBg, statusFg) = when (req.status.uppercase()) {
                                "APPROVED" -> Color(0xFFDCFCE7) to Color(0xFF15803D)
                                "REJECTED" -> Color(0xFFFEE2E2) to Color(0xFFB91C1C)
                                else -> Color(0xFFFEF3C7) to Color(0xFFB45309)
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(req.customerName ?: "Customer #${req.customerId}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF0F172A))
                                        Surface(color = statusBg, shape = RoundedCornerShape(4.dp)) {
                                            Text(req.status, color = statusFg, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                    if (!req.matchedPhone.isNullOrBlank()) {
                                        Text("📞 ${req.matchedPhone}", fontSize = 12.sp, color = Color(0xFF475569))
                                    }
                                    Text("Reason: ${req.reason}", fontSize = 12.sp, color = Color(0xFF334155))
                                    if (!req.reviewNotes.isNullOrBlank()) {
                                        Text("Admin Note: ${req.reviewNotes}", fontSize = 11.sp, color = Color(0xFF1E40AF), fontWeight = FontWeight.Medium)
                                    }
                                    req.createdAt?.takeIf { it.isNotBlank() }?.let { created ->
                                        Text("Filed: ${created.replace("T", " ").take(16)}", fontSize = 10.sp, color = Color(0xFF94A3B8))
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
            val baseList = if (universeTab == "HISTORICAL") historicalCustomers else activeUniverse

            // Search Bar for Clients
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search by name, phone, vehicle, address...", fontSize = 12.sp, color = Color(0xFF94A3B8)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = Color(0xFF64748B), modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color(0xFF64748B), modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF2563EB),
                    unfocusedBorderColor = Color(0xFFCBD5E1),
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 4-Stage Funnel Filter Chips (Active Universe only)
            if (universeTab == "ACTIVE") {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val filterItems = listOf(
                        "ALL" to "All (${baseList.size})",
                        "INQUIRY" to "1. Inquiry (${baseList.count { it.pipelineStage == "INQUIRY" }})",
                        "APPLICATION" to "2. Application (${baseList.count { it.pipelineStage == "APPLICATION" }})",
                        "OFFICE_REVIEW" to "3. Review (${baseList.count { it.pipelineStage == "OFFICE_REVIEW" }})",
                        "SALES_FINAL" to "4. Sales Final (${baseList.count { it.pipelineStage == "SALES_FINAL" }})"
                    )
                    items(filterItems) { (key, label) ->
                        val isSelected = selectedFilter == key
                        Surface(
                            modifier = Modifier.clickable { selectedFilter = key },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) Color(0xFF1E40AF) else Color(0xFFF1F5F9),
                            border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else Color(0xFF475569),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            val filteredCustomers = remember(baseList, universeTab, selectedFilter, searchQuery) {
                val stageFiltered = if (universeTab == "HISTORICAL") baseList else when (selectedFilter) {
                    "INQUIRY" -> baseList.filter { it.pipelineStage == "INQUIRY" }
                    "APPLICATION" -> baseList.filter { it.pipelineStage == "APPLICATION" }
                    "OFFICE_REVIEW" -> baseList.filter { it.pipelineStage == "OFFICE_REVIEW" }
                    "SALES_FINAL" -> baseList.filter { it.pipelineStage == "SALES_FINAL" }
                    else -> baseList
                }
                if (searchQuery.isBlank()) {
                    stageFiltered
                } else {
                    val q = searchQuery.trim().lowercase()
                    stageFiltered.filter { c ->
                        c.fullName.lowercase().contains(q) ||
                        (c.contactNumber?.lowercase()?.contains(q) == true) ||
                        (c.idCode?.lowercase()?.contains(q) == true) ||
                        (c.interestedVehicle?.lowercase()?.contains(q) == true) ||
                        (c.contactSource?.lowercase()?.contains(q) == true) ||
                        (c.address?.lowercase()?.contains(q) == true) ||
                        (c.city?.lowercase()?.contains(q) == true)
                    }
                }
            }

            if (filteredCustomers.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(48.dp))
                        Text(
                            when {
                                universeTab == "HISTORICAL" -> "No handed-over customers yet."
                                selectedFilter == "ALL" -> "No customers in your universe yet."
                                else -> "No clients currently in this stage."
                            },
                            color = Color.Gray,
                            fontSize = 13.sp
                        )
                        if (universeTab == "ACTIVE") {
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { showAddDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E40AF)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Record New Lead", fontSize = 13.sp)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filteredCustomers) { c ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { customerViewModel.selectCustomer(c) },
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = if (c.isReadOnlyHistorical) Color(0xFFFFFBEB) else Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(c.fullName, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF1E293B))
                                        if (c.isReadOnlyHistorical) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(4.dp)) {
                                                Text("Historical • Read-Only", color = Color(0xFFB45309), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                                            }
                                        } else if (!c.isSynced) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(4.dp)) {
                                                Text("Offline", color = Color(0xFFD97706), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    if (c.isReadOnlyHistorical) {
                                        Text(
                                            "Handed over to ${c.handedOverToName ?: c.ownerName ?: "another salesperson"}",
                                            fontSize = 11.sp,
                                            color = Color(0xFF92400E),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                    } else {
                                        // Pipeline Stage & Status Badge
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val (stageColor, stageText) = when (c.pipelineStage) {
                                                "INQUIRY" -> Color(0xFF2563EB) to "Stage 1: Inquiry"
                                                "APPLICATION" -> Color(0xFFD97706) to "Stage 2: Application"
                                                "OFFICE_REVIEW" -> Color(0xFF7C3AED) to "Stage 3: Office Review"
                                                "SALES_FINAL" -> Color(0xFF16A34A) to "Stage 4: Sales Final"
                                                else -> Color(0xFF475569) to c.pipelineStage
                                            }
                                            Surface(
                                                color = stageColor.copy(alpha = 0.12f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = stageText,
                                                    color = stageColor,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }

                                            if (c.pipelineStage == "OFFICE_REVIEW" || c.approvalStatus != "PENDING") {
                                                val (statusColor, statusText) = when (c.approvalStatus) {
                                                    "APPROVED" -> Color(0xFF16A34A) to "Approved"
                                                    "UNDER_REVIEW" -> Color(0xFFD97706) to "Under Review"
                                                    "ADDITIONAL_DOCS_NEEDED" -> Color(0xFFEA580C) to "Docs Needed"
                                                    "REJECTED" -> Color(0xFFDC2626) to "Declined"
                                                    else -> Color(0xFF64748B) to c.approvalStatus
                                                }
                                                Surface(
                                                    color = statusColor.copy(alpha = 0.12f),
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = statusText,
                                                        color = statusColor,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    if (!c.interestedVehicle.isNullOrBlank()) {
                                        Text("🚗 Interested: ${c.interestedVehicle}", fontSize = 12.sp, color = Color(0xFF1E40AF), fontWeight = FontWeight.SemiBold)
                                    }
                                    val srcTag = if (!c.contactSource.isNullOrBlank()) " • Via ${c.contactSource}" else ""
                                    Text("📞 ${c.contactNumber ?: "No contact"} • ${c.customerType}$srcTag", fontSize = 12.sp, color = Color.Gray)
                                    if (!c.address.isNullOrBlank()) {
                                        Text("📍 ${c.address}", fontSize = 12.sp, color = Color(0xFF64748B), maxLines = 1)
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        if (c.isReadOnlyHistorical) "View Historical Transactions ➔" else "Open Step-by-Step Workflow ➔",
                                        fontSize = 11.sp,
                                        color = if (c.isReadOnlyHistorical) Color(0xFFB45309) else Color(0xFF1E40AF),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Open", tint = Color.Gray)
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showAddDialog) {
        var firstName by remember { mutableStateOf("") }
        var lastName by remember { mutableStateOf("") }
        var contactNumber by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        var contactSource by remember { mutableStateOf("Walk-in") }
        var customContactSource by remember { mutableStateOf("") }

        val contactSourceOptions = listOf(
            "Walk-in",
            "Facebook",
            "Phone Call",
            "Referral",
            "Event / Mall Display",
            "Website / Online",
            "Repeat Client",
            "Others"
        )

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Record New Client Lead", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = firstName, onValueChange = { firstName = it }, label = { Text("First Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = lastName, onValueChange = { lastName = it }, label = { Text("Last Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = contactNumber, onValueChange = { contactNumber = it }, label = { Text("Contact Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Spacer(modifier = Modifier.height(2.dp))
                    Text("How was client contacted? (Diin na-contact) *", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E40AF))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(contactSourceOptions) { option ->
                            val isSelected = contactSource == option
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) Color(0xFF1E40AF) else Color(0xFFF1F5F9),
                                border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                modifier = Modifier.clickable { contactSource = option }
                            ) {
                                Text(
                                    text = option,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else Color(0xFF334155),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    if (contactSource == "Others") {
                        OutlinedTextField(
                            value = customContactSource,
                            onValueChange = { customContactSource = it },
                            label = { Text("Specify Contact Source") },
                            placeholder = { Text("e.g. Viber, Instagram, Bank Partner") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (firstName.isNotBlank() && lastName.isNotBlank()) {
                        val finalSource = if (contactSource == "Others" && customContactSource.isNotBlank()) {
                            customContactSource.trim()
                        } else {
                            contactSource
                        }
                        customerViewModel.saveCustomer(
                            customer = Customer(
                                firstName = firstName.trim(),
                                lastName = lastName.trim(),
                                contactNumber = contactNumber.trim().ifBlank { null },
                                address = address.trim().ifBlank { null },
                                contactSource = finalSource,
                                pipelineStage = "INQUIRY",
                                approvalStatus = "PENDING"
                            ),
                            onConflict = {
                                showAddDialog = false
                            },
                            onDone = {
                                Toast.makeText(context, "Client lead saved to your universe!", Toast.LENGTH_SHORT).show()
                                showAddDialog = false
                            }
                        )
                    }
                }) {
                    Text("Save Lead")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Duplicate Customer Warning & Request for Handling Dialog
    duplicateConflict?.let { conflict ->
        DuplicateCustomerWarningDialog(
            conflict = conflict,
            onDismiss = { customerViewModel.clearDuplicateConflict() },
            onSubmitRequest = { reason ->
                customerViewModel.submitHandlingRequest(
                    customerId = conflict.existingCustomerId,
                    reason = reason,
                    matchedPhone = conflict.matchedPhone
                ) { ok, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    if (ok) {
                        universeTab = "REQUESTS"
                    }
                }
            }
        )
    }
}

@Composable
fun ApprovalsTab() {
    val customerViewModel: CustomerViewModel = koinViewModel()
    val customers by customerViewModel.customers.collectAsState()
    val selectedCustomer by customerViewModel.selectedCustomer.collectAsState()
    val context = LocalContext.current

    var selectedFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var reviewingCustomer by remember { mutableStateOf<Customer?>(null) }

    // Applications are active-universe customers with an active financing application
    val applications = remember(customers) {
        customers.filter { c ->
            !c.isReadOnlyHistorical && (
                c.pipelineStage in listOf("APPLICATION", "OFFICE_REVIEW") ||
                c.approvalStatus in listOf("UNDER_REVIEW", "ADDITIONAL_DOCS_NEEDED", "APPROVED", "REJECTED") ||
                !c.interestedVehicle.isNullOrBlank()
            )
        }.sortedWith(compareBy<Customer> {
            when (it.approvalStatus) {
                "UNDER_REVIEW" -> 1
                "PENDING" -> 2
                "ADDITIONAL_DOCS_NEEDED" -> 3
                "APPROVED" -> 4
                else -> 5
            }
        }.thenByDescending { it.id ?: 0L })
    }

    if (selectedCustomer != null) {
        CustomerDetailScreen(
            customer = selectedCustomer!!,
            customerViewModel = customerViewModel,
            onBack = { customerViewModel.clearSelectedCustomer() }
        )
    } else {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Credit Approvals Queue (${applications.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                    Text("Dedicated queue for all new lead and existing client applications", fontSize = 11.sp, color = Color.Gray)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filter Chips
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val reviewCount = applications.count { it.approvalStatus == "UNDER_REVIEW" || (it.pipelineStage == "OFFICE_REVIEW" && it.approvalStatus == "PENDING") }
                val needsDocsCount = applications.count { it.approvalStatus == "ADDITIONAL_DOCS_NEEDED" }
                val approvedCount = applications.count { it.approvalStatus == "APPROVED" }
                val rejectedCount = applications.count { it.approvalStatus == "REJECTED" }

                val filters = listOf(
                    "ALL" to "All (${applications.size})",
                    "UNDER_REVIEW" to "Under Review ($reviewCount)",
                    "ADDITIONAL_DOCS_NEEDED" to "Needs Docs ($needsDocsCount)",
                    "APPROVED" to "Approved ($approvedCount)",
                    "REJECTED" to "Declined ($rejectedCount)"
                )

                items(filters) { (key, label) ->
                    val isSelected = selectedFilter == key
                    Surface(
                        modifier = Modifier.clickable { selectedFilter = key },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) Color(0xFF1E40AF) else Color(0xFFF1F5F9),
                        border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else Color(0xFF475569),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search applicant, vehicle, bank, ID...", fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )

            Spacer(modifier = Modifier.height(12.dp))

            val filteredList = applications.filter { c ->
                val matchesFilter = when (selectedFilter) {
                    "UNDER_REVIEW" -> c.approvalStatus == "UNDER_REVIEW" || (c.pipelineStage == "OFFICE_REVIEW" && c.approvalStatus == "PENDING")
                    "ADDITIONAL_DOCS_NEEDED" -> c.approvalStatus == "ADDITIONAL_DOCS_NEEDED"
                    "APPROVED" -> c.approvalStatus == "APPROVED"
                    "REJECTED" -> c.approvalStatus == "REJECTED"
                    else -> true
                }
                val matchesQuery = searchQuery.isBlank() || 
                    c.fullName.contains(searchQuery, ignoreCase = true) ||
                    (c.interestedVehicle ?: "").contains(searchQuery, ignoreCase = true) ||
                    (c.financingBank ?: "").contains(searchQuery, ignoreCase = true) ||
                    (c.idCode ?: "").contains(searchQuery, ignoreCase = true)

                matchesFilter && matchesQuery
            }

            if (filteredList.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(48.dp))
                        Text("No applications matching criteria.", color = Color.Gray, fontSize = 13.sp)
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filteredList) { app ->
                        val isExisting = app.vehicles.isNotEmpty()
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                // Header: Name + Existing Client / New Lead Badge
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Text(app.fullName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF0F172A))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (isExisting) Color(0xFFDCFCE7) else Color(0xFFEFF6FF)
                                        ) {
                                            Text(
                                                text = if (isExisting) "Existing Client (${app.vehicles.size})" else "New Lead",
                                                color = if (isExisting) Color(0xFF15803D) else Color(0xFF2563EB),
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    // Decision Status Badge
                                    val (statusBg, statusFg, statusLabel) = when (app.approvalStatus) {
                                        "APPROVED" -> Triple(Color(0xFFDCFCE7), Color(0xFF15803D), "Approved")
                                        "UNDER_REVIEW" -> Triple(Color(0xFFFEF3C7), Color(0xFFB45309), "Under Review")
                                        "ADDITIONAL_DOCS_NEEDED" -> Triple(Color(0xFFFFEDD5), Color(0xFFC2410C), "Needs Docs")
                                        "REJECTED" -> Triple(Color(0xFFFEE2E2), Color(0xFFB91C1C), "Declined")
                                        else -> Triple(Color(0xFFF1F5F9), Color(0xFF475569), app.approvalStatus)
                                    }
                                    Surface(shape = RoundedCornerShape(4.dp), color = statusBg) {
                                        Text(statusLabel, color = statusFg, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                // Vehicle & Bank details
                                if (!app.interestedVehicle.isNullOrBlank()) {
                                    Text("🚗 Model: ${app.interestedVehicle}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1E40AF))
                                }
                                if (!app.financingBank.isNullOrBlank()) {
                                    Text("🏦 Financing Bank: ${app.financingBank}", fontSize = 12.sp, color = Color(0xFF475569))
                                }
                                val appSrc = if (!app.contactSource.isNullOrBlank()) " • Via ${app.contactSource}" else ""
                                Text("📞 ${app.contactNumber ?: "No contact"} • ID: ${app.idCode ?: "CS-" + app.id}$appSrc", fontSize = 11.sp, color = Color.Gray)

                                if (!app.approvalNotes.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        color = Color(0xFFF8FAFC),
                                        shape = RoundedCornerShape(6.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Notes: ${app.approvalNotes}",
                                            fontSize = 11.sp,
                                            color = Color(0xFF334155),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Action Buttons
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { customerViewModel.selectCustomer(app) },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("Open Full Workflow ➔", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E40AF))
                                    }

                                    Button(
                                        onClick = { reviewingCustomer = app },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E40AF)),
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Done, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Review Decision", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Review Modal from Approvals Tab
    reviewingCustomer?.let { cust ->
        OfficeReviewDialog(
            customer = cust,
            customerViewModel = customerViewModel,
            onDismiss = { reviewingCustomer = null },
            onSuccess = { newDecision ->
                reviewingCustomer = null
                Toast.makeText(context, "Application decision updated: $newDecision", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
fun CustomerDetailScreen(
    customer: Customer,
    customerViewModel: CustomerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val selectedCustomerState by customerViewModel.selectedCustomer.collectAsState()
    val activeCustomer = selectedCustomerState ?: customer

    val vehicles by customerViewModel.customerVehicles.collectAsState()
    val documents by customerViewModel.customerDocuments.collectAsState()
    val isLoading by customerViewModel.isLoadingDetails.collectAsState()
    val catalogueModels by customerViewModel.catalogueMaster.collectAsState()
    val salespersonDirectory by customerViewModel.salespersonDirectory.collectAsState()
    val isReadOnly = activeCustomer.isReadOnlyHistorical

    LaunchedEffect(Unit) {
        if (catalogueModels.isEmpty()) {
            customerViewModel.loadCatalogueMaster()
        }
    }

    var activeStageTab by remember(activeCustomer.pipelineStage) { mutableStateOf(activeCustomer.pipelineStage) }

    var showSaleDialog by remember { mutableStateOf(false) }
    var showDocumentDialog by remember { mutableStateOf(false) }
    var uploadDocType by remember { mutableStateOf("GOV_ID") }
    var showFollowUpDialog by remember { mutableStateOf(false) }
    var followUpTypeToSet by remember { mutableStateOf("CALL") }
    var followUpDefaultNotes by remember { mutableStateOf("") }
    var editingInsuranceVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var showCataloguePicker by remember { mutableStateOf(false) }
    var showReviewDialog by remember { mutableStateOf(false) }
    var showEndorseDialog by remember { mutableStateOf(false) }

    LaunchedEffect(activeCustomer.localTempId) {
        val cid = activeCustomer.id
        if (!isReadOnly && (cid == null || cid <= 0L)) {
            customerViewModel.saveCustomer(activeCustomer)
        }
    }

    LaunchedEffect(activeCustomer.id) {
        val cid = activeCustomer.id
        if (cid != null && cid > 0L) {
            customerViewModel.loadCustomerDetails(activeCustomer)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC))) {
        // Customer Header Top Bar
        Surface(
            color = if (isReadOnly) Color(0xFFB45309) else Color(0xFF1E40AF),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activeCustomer.fullName, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        val headerSource = if (!activeCustomer.contactSource.isNullOrBlank()) " • Via ${activeCustomer.contactSource}" else ""
                        Text(
                            text = (activeCustomer.idCode ?: "Client Lead") + " • " + (activeCustomer.contactNumber ?: "No Phone") + headerSource,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp
                        )
                    }
                    val activeCustomerId = activeCustomer.id
                    if (!isReadOnly && activeCustomerId != null && activeCustomerId > 0L) {
                        OutlinedButton(
                            onClick = {
                                customerViewModel.loadSalespersonDirectory()
                                showEndorseDialog = true
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Endorse", modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Endorse", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (!activeCustomer.address.isNullOrBlank()) {
                    Text(
                        text = "📍 ${activeCustomer.address}",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 48.dp)
                    )
                }

                if (isReadOnly) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Read-Only Historical Record • Handed over to ${activeCustomer.handedOverToName ?: activeCustomer.ownerName ?: "another salesperson"}${activeCustomer.handedOverAt?.let { " on ${it.replace("T", " ").take(10)}" } ?: ""}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                } else {
                Spacer(modifier = Modifier.height(14.dp))

                // 4-STEP PROGRESSIVE PIPELINE STEPPER
                Surface(
                    color = Color.White.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val stages = listOf(
                            "INQUIRY" to "1. Inquiry",
                            "APPLICATION" to "2. Application",
                            "OFFICE_REVIEW" to "3. Review",
                            "SALES_FINAL" to "4. Final Sale"
                        )

                        stages.forEach { (stageKey, stageLabel) ->
                            val isSelectedTab = activeStageTab == stageKey
                            val isCurrentStage = activeCustomer.pipelineStage == stageKey

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { activeStageTab = stageKey },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelectedTab) Color.White else Color.Transparent
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = stageLabel,
                                        fontSize = 10.sp,
                                        fontWeight = if (isSelectedTab) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelectedTab) Color(0xFF1E40AF) else Color.White,
                                        maxLines = 1
                                    )
                                    if (isCurrentStage) {
                                        Surface(
                                            color = if (isSelectedTab) Color(0xFF1E40AF) else Color(0xFFFBBF24),
                                            shape = RoundedCornerShape(2.dp),
                                            modifier = Modifier.padding(top = 2.dp)
                                        ) {
                                            Text(
                                                text = "ACTIVE",
                                                color = if (isSelectedTab) Color.White else Color(0xFF1E293B),
                                                fontSize = 7.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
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

        if (isReadOnly) {
            // READ-ONLY HISTORICAL TRANSACTIONS VIEW FOR PREVIOUS OWNER
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFDE68A))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Historical Transactions Only", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF92400E))
                            Text(
                                "Active tracking for this customer has been transferred. Editing, follow-ups, and new sales are disabled, while your past transactions remain viewable below.",
                                fontSize = 12.sp,
                                color = Color(0xFF78350F)
                            )
                        }
                    }
                }

                if (isLoading) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = Color(0xFFB45309))
                        }
                    }
                }

                item {
                    Text("Your Historical Vehicle Sales (${vehicles.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                }
                if (vehicles.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Text("No historical vehicle sales recorded under your account.", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(14.dp))
                        }
                    }
                } else {
                    items(vehicles) { v ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${v.make} ${v.model}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF1E293B))
                                    if (!v.soldDate.isNullOrBlank()) {
                                        Surface(color = Color(0xFFDCFCE7), shape = RoundedCornerShape(4.dp)) {
                                            Text("Sold: ${v.soldDate}", color = Color(0xFF15803D), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                }
                                val plateOrCs = if (!v.plateNumber.isNullOrBlank()) "Plate: ${v.plateNumber}" else if (!v.conductionSticker.isNullOrBlank()) "CS: ${v.conductionSticker}" else "No CS / Plate"
                                Text("$plateOrCs • Color: ${v.color ?: "N/A"} • VSI: ${v.vsiNumber ?: "N/A"}", fontSize = 12.sp, color = Color(0xFF475569))
                                if (!v.bank.isNullOrBlank()) {
                                    Text("Financing Bank: ${v.bank}", fontSize = 12.sp, color = Color(0xFF475569))
                                }
                                if (!v.insurance.isNullOrBlank()) {
                                    Text("Insurance: ${v.insurance} (${v.insuranceDate ?: "—"} to ${v.insuranceExpiry ?: "—"})", fontSize = 11.sp, color = Color(0xFF0F766E))
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Your Historical Documents (${documents.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                }
                if (documents.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Text("No historical documents from your handling period.", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(14.dp))
                        }
                    }
                } else {
                    items(documents) { doc ->
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(doc.fileName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                                    Text("${doc.docType} • ${(doc.fileSize / 1024)} KB", fontSize = 11.sp, color = Color.Gray)
                                }
                            }
                        }
                    }
                }
            }
        } else {
        // STEP CONTENT (Active Owner Only)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (activeStageTab) {
                // =============================================================
                // STEP 1: INQUIRY (Vehicle Selection & Consultation)
                // =============================================================
                "INQUIRY" -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBFDBFE))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Step 1: Customer Inquiry & Showroom Selection", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF1E40AF))
                                Text("Select the vehicle model the client is interested in, simulate financing terms, and schedule consultations or test drives.", fontSize = 11.sp, color = Color(0xFF3B82F6))
                            }
                        }
                    }

                    // Contact Source / Lead Channel Card
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("How Client Was Contacted (Lead Source)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF0F172A))
                                Text("Current: ${activeCustomer.contactSource ?: "Walk-in"}", fontSize = 12.sp, color = Color(0xFF0D9488), fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(8.dp))

                                val leadSources = listOf(
                                    "Walk-in",
                                    "Facebook",
                                    "Phone Call",
                                    "Referral",
                                    "Event / Mall Display",
                                    "Website / Online",
                                    "Repeat Client",
                                    "Others"
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(leadSources) { src ->
                                        val currentSrc = activeCustomer.contactSource ?: "Walk-in"
                                        val isChosen = currentSrc.equals(src, true)
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (isChosen) Color(0xFF0D9488) else Color(0xFFF1F5F9),
                                            border = if (isChosen) null else androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                            modifier = Modifier.clickable {
                                                val updated = activeCustomer.copy(contactSource = src)
                                                customerViewModel.selectCustomer(updated)
                                                customerViewModel.saveCustomer(updated)
                                                val cid = activeCustomer.id
                                                if (cid != null && cid > 0) {
                                                    customerViewModel.updatePipeline(customerId = cid, contactSource = src) { ok, _ ->
                                                        if (ok) Toast.makeText(context, "Contact source set to $src", Toast.LENGTH_SHORT).show()
                                                    }
                                                } else {
                                                    Toast.makeText(context, "Contact source set to $src", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        ) {
                                            Text(
                                                text = src,
                                                fontSize = 11.sp,
                                                color = if (isChosen) Color.White else Color(0xFF334155),
                                                fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Vehicle of Interest Card
                    item {
                        Text("Vehicle of Interest", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                        Spacer(modifier = Modifier.height(4.dp))

                        val interestedVehicleName = activeCustomer.interestedVehicle
                        val allAvailableCatalogue = if (catalogueModels.isNotEmpty()) catalogueModels else org.flexidev.alasales.data.local.AlaSalesRepository.DEFAULT_SHOWROOM_CATALOGUE
                        val matchedCatalogue = allAvailableCatalogue.find {
                            it.model.equals(interestedVehicleName, true) ||
                            "${it.make} ${it.model}".equals(interestedVehicleName, true) ||
                            "${it.make} ${it.model} ${it.variant ?: ""}".trim().equals(interestedVehicleName, true)
                        }

                        if (!interestedVehicleName.isNullOrBlank()) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF2563EB))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = interestedVehicleName,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0F172A),
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        OutlinedButton(
                                            onClick = { showCataloguePicker = true },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1E40AF)),
                                            modifier = Modifier.wrapContentWidth()
                                        ) {
                                            Text("Change Model", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                    }

                                    matchedCatalogue?.let { cat ->
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(cat.formattedSrp, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0D9488))
                                            val stock = cat.availableStockUnits ?: 0
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (stock > 0) Color(0xFFDCFCE7) else Color(0xFFF1F5F9)
                                            ) {
                                                Text(
                                                    text = if (stock > 0) "$stock units available" else "Stock on indent",
                                                    fontSize = 10.sp,
                                                    color = if (stock > 0) Color(0xFF166534) else Color(0xFF64748B),
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        if (!cat.promoTag.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(4.dp)) {
                                                Text("🎁 Promo: ${cat.promoTag}", fontSize = 11.sp, color = Color(0xFF92400E), modifier = Modifier.padding(6.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showCataloguePicker = true },
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCBD5E1))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = Color(0xFF1E40AF), modifier = Modifier.size(32.dp))
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("No vehicle selected yet", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF1E293B))
                                        Text("Tap to browse catalogue & choose vehicle of interest", fontSize = 11.sp, color = Color.Gray)
                                    }
                                    Button(
                                        onClick = { showCataloguePicker = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text("Browse", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Test Drive & Activity Scheduler
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Inquiry Activities", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF0F172A))
                                Text("Schedule a phone consultation, showroom visit, or test drive with this client.", fontSize = 11.sp, color = Color.Gray)
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            followUpTypeToSet = "TEST_DRIVE"
                                            followUpDefaultNotes = "Test drive appointment for ${activeCustomer.interestedVehicle ?: "vehicle"}"
                                            showFollowUpDialog = true
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488)),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Test Drive", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }

                                    Button(
                                        onClick = {
                                            followUpTypeToSet = "CALL"
                                            followUpDefaultNotes = "Call to follow up inquiry on ${activeCustomer.interestedVehicle ?: "vehicle"}"
                                            showFollowUpDialog = true
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Call Follow-Up", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // Advance Button to Step 2
                    item {
                        Button(
                            onClick = {
                                customerViewModel.updatePipelineForCustomer(
                                    customer = activeCustomer,
                                    pipelineStage = "APPLICATION"
                                ) { ok, msg ->
                                    if (ok) {
                                        activeStageTab = "APPLICATION"
                                        Toast.makeText(context, "Advanced to Step 2: Financing Application!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, msg ?: "Failed to advance to Step 2", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E40AF)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Advance to Step 2: Financing Application ➔", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                // =============================================================
                // STEP 2: APPLICATION (Financing Requirements Checklist & Bank)
                // =============================================================
                "APPLICATION" -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFDE68A))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Step 2: Financing Application & Requirements", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF92400E))
                                Text("Collect and attach all mandatory financing documents before submitting to the office for credit evaluation.", fontSize = 11.sp, color = Color(0xFFB45309))
                            }
                        }
                    }

                    // Checklist Progress
                    item {
                        val hasGovId = documents.any { it.docType == "GOV_ID" }
                        val hasIncome = documents.any { it.docType == "PROOF_OF_INCOME" }
                        val hasBankApp = documents.any { it.docType == "BANK_APPLICATION" }
                        val completedCount = listOf(hasGovId, hasIncome, hasBankApp).count { it }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Mandatory Financing Checklist", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF0F172A))
                                    Text("$completedCount of 3 Complete", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (completedCount == 3) Color(0xFF16A34A) else Color(0xFFD97706))
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Item 1: Gov ID
                                RequirementItem(
                                    title = "Government-Issued Valid ID",
                                    subtitle = "Passport, Driver's License, or UMID",
                                    isUploaded = hasGovId,
                                    docFileName = documents.find { it.docType == "GOV_ID" }?.fileName,
                                    onUpload = {
                                        uploadDocType = "GOV_ID"
                                        showDocumentDialog = true
                                    }
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // Item 2: Proof of Income
                                RequirementItem(
                                    title = "Proof of Income / ITR",
                                    subtitle = "Latest 3 months payslips or BIR Form 2316",
                                    isUploaded = hasIncome,
                                    docFileName = documents.find { it.docType == "PROOF_OF_INCOME" }?.fileName,
                                    onUpload = {
                                        uploadDocType = "PROOF_OF_INCOME"
                                        showDocumentDialog = true
                                    }
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // Item 3: Bank Application Form
                                RequirementItem(
                                    title = "Bank Financing Application",
                                    subtitle = "Signed auto loan application form",
                                    isUploaded = hasBankApp,
                                    docFileName = documents.find { it.docType == "BANK_APPLICATION" }?.fileName,
                                    onUpload = {
                                        uploadDocType = "BANK_APPLICATION"
                                        showDocumentDialog = true
                                    }
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                TextButton(
                                    onClick = {
                                        uploadDocType = "OTHER"
                                        showDocumentDialog = true
                                    },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("+ Upload Supporting Documents (Proof of Billing, Co-Maker)", fontSize = 11.sp, color = Color(0xFF1E40AF), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Attached Client Documents in Stage 2
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Attached Documents (${documents.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF0F172A))
                                    TextButton(
                                        onClick = {
                                            uploadDocType = "OTHER"
                                            showDocumentDialog = true
                                        },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("+ Upload File", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E40AF))
                                    }
                                }

                                if (documents.isEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("No documents uploaded yet. Tap any requirement above to upload.", fontSize = 11.sp, color = Color.Gray)
                                } else {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        documents.forEach { doc ->
                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                color = Color(0xFFF8FAFC),
                                                shape = RoundedCornerShape(6.dp),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Column {
                                                            Text(doc.fileName, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color(0xFF1E293B), maxLines = 1)
                                                            Text(
                                                                text = "${doc.docType} • ${(doc.fileSize / 1024)} KB",
                                                                fontSize = 10.sp,
                                                                color = Color(0xFF64748B)
                                                            )
                                                        }
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = Color(0xFFDCFCE7)
                                                    ) {
                                                        Text("UPLOADED", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF15803D), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Financing Bank Selection
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Preferred Financing Bank", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF0F172A))
                                Text("Current: ${activeCustomer.financingBank ?: "No bank selected"}", fontSize = 12.sp, color = Color(0xFF1E40AF), fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(8.dp))

                                val banks = listOf("BDO Unibank", "BPI", "Metrobank", "Security Bank", "RCBC", "EastWest", "Cash/In-house")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(banks) { b ->
                                        val isChosen = activeCustomer.financingBank.equals(b, true)
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (isChosen) Color(0xFF1E40AF) else Color(0xFFF1F5F9),
                                            modifier = Modifier.clickable {
                                                val updated = activeCustomer.copy(financingBank = b)
                                                customerViewModel.selectCustomer(updated)
                                                customerViewModel.saveCustomer(updated)
                                                val cid = activeCustomer.id
                                                if (cid != null) {
                                                    customerViewModel.updatePipeline(customerId = cid, financingBank = b) { ok, _ ->
                                                        if (ok) Toast.makeText(context, "Bank set to $b", Toast.LENGTH_SHORT).show()
                                                    }
                                                } else {
                                                    Toast.makeText(context, "Bank set to $b", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        ) {
                                            Text(
                                                text = b,
                                                fontSize = 11.sp,
                                                color = if (isChosen) Color.White else Color(0xFF334155),
                                                fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Advance to Step 3
                    item {
                        Button(
                            onClick = {
                                customerViewModel.updatePipelineForCustomer(
                                    customer = activeCustomer,
                                    pipelineStage = "OFFICE_REVIEW",
                                    approvalStatus = "UNDER_REVIEW",
                                    approvalNotes = "Submitted for credit committee review"
                                ) { ok, msg ->
                                    if (ok) {
                                        activeStageTab = "OFFICE_REVIEW"
                                        Toast.makeText(context, "Submitted to Office for Review!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, msg ?: "Failed to submit for review", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Submit Application for Office Review ➔", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                // =============================================================
                // STEP 3: OFFICE REVIEW (Approval Status & Committee Decision)
                // =============================================================
                "OFFICE_REVIEW" -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF3E8FF)),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE9D5FF))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Step 3: Office Review & Approval", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF6B21A8))
                                Text("The branch credit committee reviews submitted KYC & financing requirements and decides on application approval.", fontSize = 11.sp, color = Color(0xFF7E22CE))
                            }
                        }
                    }

                    // Status Banner Card
                    item {
                        val isApproved = activeCustomer.approvalStatus == "APPROVED"
                        val (bannerBg, borderCol, titleColor, statusTitle, statusDesc) = when (activeCustomer.approvalStatus) {
                            "APPROVED" -> Tuple5(Color(0xFFDCFCE7), Color(0xFF86EFAC), Color(0xFF15803D), "APPLICATION APPROVED", "Credit committee has approved this application. You may now finalize vehicle assignment and release.")
                            "ADDITIONAL_DOCS_NEEDED" -> Tuple5(Color(0xFFFEF3C7), Color(0xFFFDE68A), Color(0xFFB45309), "ADDITIONAL DOCUMENTS NEEDED", "The office requested further documents or guarantor details before approval can be granted.")
                            "REJECTED" -> Tuple5(Color(0xFFFEE2E2), Color(0xFFFCA5A5), Color(0xFFB91C1C), "APPLICATION DECLINED", "The financing application was not approved by the credit committee.")
                            else -> Tuple5(Color(0xFFEFF6FF), Color(0xFFBFDBFE), Color(0xFF1D4ED8), "UNDER OFFICE REVIEW", "Financing documents are currently being evaluated by credit officers.")
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = bannerBg),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, borderCol)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(statusTitle, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = titleColor)
                                    Button(
                                        onClick = { showReviewDialog = true },
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = titleColor)
                                    ) {
                                        Text("Change Status", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(statusDesc, fontSize = 12.sp, color = Color(0xFF334155))
                            }
                        }
                    }

                    // Review Notes & Audit Log
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Office Review Notes & Instructions", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF0F172A))
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = Color(0xFFF8FAFC),
                                    shape = RoundedCornerShape(8.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (!activeCustomer.approvalNotes.isNullOrBlank()) activeCustomer.approvalNotes!! else "No review notes logged yet.",
                                        fontSize = 12.sp,
                                        color = if (!activeCustomer.approvalNotes.isNullOrBlank()) Color(0xFF1E293B) else Color.Gray,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Attached Requirements for Review
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Uploaded KYC & Financing Documents (${documents.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF0F172A))
                                Spacer(modifier = Modifier.height(8.dp))
                                if (documents.isEmpty()) {
                                    Text("No documents submitted by salesperson yet.", fontSize = 11.sp, color = Color.Gray)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        documents.forEach { doc ->
                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                color = Color(0xFFF8FAFC),
                                                shape = RoundedCornerShape(6.dp),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Column {
                                                            Text(doc.fileName, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color(0xFF1E293B), maxLines = 1)
                                                            Text("${doc.docType} • ${(doc.fileSize / 1024)} KB", fontSize = 10.sp, color = Color(0xFF64748B))
                                                        }
                                                    }
                                                    Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFFDCFCE7)) {
                                                        Text("VERIFIED", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF15803D), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Advance to Step 4
                    item {
                        val isApproved = activeCustomer.approvalStatus == "APPROVED"
                        Button(
                            onClick = {
                                val cid = activeCustomer.id
                                if (cid != null) {
                                    customerViewModel.updatePipeline(
                                        customerId = cid,
                                        pipelineStage = "SALES_FINAL"
                                    ) { ok, msg ->
                                        if (ok) {
                                            activeStageTab = "SALES_FINAL"
                                            Toast.makeText(context, "Proceeding to Step 4: Final Sale!", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                } else {
                                    val updated = activeCustomer.copy(pipelineStage = "SALES_FINAL")
                                    customerViewModel.selectCustomer(updated)
                                    customerViewModel.saveCustomer(updated)
                                    activeStageTab = "SALES_FINAL"
                                }
                            },
                            enabled = isApproved,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                if (isApproved) "Proceed to Step 4: Final Sale & Unit Release ➔" else "Approval Required to Proceed to Final Sale",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                // =============================================================
                // STEP 4: SALES FINAL (Unit Release, Sold Units & Insurance)
                // =============================================================
                "SALES_FINAL" -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFDCFCE7)),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF86EFAC))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Step 4: Sales Final & Vehicle Delivery", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF15803D))
                                Text("Release details, CS/Plate numbers, and comprehensive insurance policies for this client.", fontSize = 11.sp, color = Color(0xFF166534))
                            }
                        }
                    }

                    // Vehicles Owned / Sold
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Purchased Vehicles (${vehicles.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                            Button(
                                onClick = { showSaleDialog = true },
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488))
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Record Vehicle Sale", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (vehicles.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(36.dp))
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("No vehicle sale recorded yet for this client.", color = Color.Gray, fontSize = 13.sp)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = { showSaleDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488)),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Record Final Vehicle Sale")
                                    }
                                }
                            }
                        }
                    } else {
                        items(vehicles) { v ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${v.make} ${v.model}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF1E40AF))
                                        if (!v.soldDate.isNullOrBlank()) {
                                            Surface(color = Color(0xFFDCFCE7), shape = RoundedCornerShape(4.dp)) {
                                                Text("Sold: ${v.soldDate}", color = Color(0xFF15803D), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val plateOrCs = if (!v.plateNumber.isNullOrBlank()) "Plate: ${v.plateNumber}" else if (!v.conductionSticker.isNullOrBlank()) "CS: ${v.conductionSticker}" else "No CS / Plate"
                                    Text("$plateOrCs • Color: ${v.color ?: "N/A"} • VSI: ${v.vsiNumber ?: "Pending"}", fontSize = 12.sp, color = Color(0xFF475569))
                                    if (!v.bank.isNullOrBlank()) {
                                        Text("Financing Bank: ${v.bank}", fontSize = 12.sp, color = Color(0xFF475569))
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Insurance Box Container
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFF1F5F9),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF0D9488), modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = if (!v.insurance.isNullOrBlank()) "Insurance: ${v.insurance}" else "No Insurance Policy Recorded",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        color = Color(0xFF0F172A),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                TextButton(
                                                    onClick = { editingInsuranceVehicle = v },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text("Edit Policy", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E40AF), maxLines = 1)
                                                }
                                            }

                                            if (!v.insuranceDate.isNullOrBlank() || !v.insuranceExpiry.isNullOrBlank()) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "Coverage: ${v.insuranceDate ?: "—"} until ${v.insuranceExpiry ?: "—"}",
                                                    fontSize = 11.sp,
                                                    color = Color(0xFF475569)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Documents Vault
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Customer Documents Archive (${documents.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                            TextButton(
                                onClick = {
                                    uploadDocType = "OTHER"
                                    showDocumentDialog = true
                                },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("+ Upload File", color = Color(0xFF1E40AF), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }

                    items(documents) { doc ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFF2563EB), modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(doc.fileName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                                        Text("${doc.docType} • ${(doc.fileSize / 1024)} KB", fontSize = 11.sp, color = Color.Gray)
                                    }
                                }
                                Icon(Icons.Default.Check, contentDescription = "Uploaded", tint = Color(0xFF16A34A), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        }
    }

    // DIALOGS

    // 0. Endorse Customer Handover Dialog
    val endorseCustomerId = activeCustomer.id
    if (showEndorseDialog && endorseCustomerId != null) {
        EndorseCustomerDialog(
            customerName = activeCustomer.fullName,
            salespeople = salespersonDirectory,
            onDismiss = { showEndorseDialog = false },
            onConfirm = { targetSp, notes ->
                customerViewModel.endorseCustomer(
                    customerId = endorseCustomerId,
                    targetSalesperson = targetSp,
                    notes = notes
                ) { ok, msg ->
                    showEndorseDialog = false
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    // 1. Record Sale Dialog
    if (showSaleDialog) {
        val parts = (activeCustomer.interestedVehicle ?: "").split(" ", limit = 2)
        val defaultMake = if (parts.isNotEmpty() && parts[0].isNotBlank()) parts[0] else null
        val defaultModel = if (parts.size > 1) parts[1] else null

        RecordSaleDialog(
            customer = activeCustomer,
            customerViewModel = customerViewModel,
            preSelectedMake = defaultMake,
            preSelectedModel = defaultModel,
            preSelectedBank = activeCustomer.financingBank,
            onDismiss = { showSaleDialog = false },
            onSuccess = {
                showSaleDialog = false
                activeStageTab = "SALES_FINAL"
                Toast.makeText(context, "Sale recorded successfully!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 2. Office Review Dialog
    if (showReviewDialog) {
        OfficeReviewDialog(
            customer = activeCustomer,
            customerViewModel = customerViewModel,
            onDismiss = { showReviewDialog = false },
            onSuccess = { newStatus ->
                showReviewDialog = false
                Toast.makeText(context, "Office Review updated: $newStatus", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 3. Update Insurance Dialog
    editingInsuranceVehicle?.let { v ->
        UpdateInsuranceDialog(
            vehicle = v,
            customerViewModel = customerViewModel,
            onDismiss = { editingInsuranceVehicle = null },
            onSuccess = {
                editingInsuranceVehicle = null
                Toast.makeText(context, "Insurance details updated!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 4. Upload Document Dialog
    if (showDocumentDialog) {
        UploadDocumentDialog(
            customer = activeCustomer,
            customerViewModel = customerViewModel,
            initialDocType = uploadDocType,
            onDismiss = { showDocumentDialog = false },
            onSuccess = {
                showDocumentDialog = false
                customerViewModel.loadCustomerDetails(activeCustomer)
                Toast.makeText(context, "Document uploaded successfully!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 5. Schedule Follow-Up Dialog
    if (showFollowUpDialog) {
        ScheduleFollowUpDialog(
            customers = listOf(activeCustomer),
            preSelectedCustomerId = activeCustomer.id,
            preSelectedCustomerName = activeCustomer.fullName,
            initialFollowUpType = followUpTypeToSet,
            initialNotes = followUpDefaultNotes,
            onDismiss = { showFollowUpDialog = false },
            onSave = { fu ->
                customerViewModel.scheduleFollowUpForCustomer(
                    customer = activeCustomer,
                    scheduledDate = fu.scheduledDate,
                    followUpType = fu.followUpType,
                    notes = if (!fu.notes.isNullOrBlank()) fu.notes else followUpDefaultNotes
                ) { success, msg ->
                    if (success) {
                        showFollowUpDialog = false
                    }
                    Toast.makeText(
                        context,
                        msg ?: if (success) "Follow-up scheduled!" else "Failed to schedule follow-up",
                        if (success) Toast.LENGTH_SHORT else Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }

    // 6. Catalogue Picker Dialog
    if (showCataloguePicker) {
        val pickerList = if (catalogueModels.isNotEmpty()) catalogueModels else org.flexidev.alasales.data.local.AlaSalesRepository.DEFAULT_SHOWROOM_CATALOGUE
        CataloguePickerDialog(
            catalogueList = pickerList,
            onDismiss = { showCataloguePicker = false },
            onSelect = { selectedModel ->
                showCataloguePicker = false
                val fullName = "${selectedModel.make} ${selectedModel.model}${if (!selectedModel.variant.isNullOrBlank()) " ${selectedModel.variant}" else ""}".trim()
                
                // Immediately update in-memory state and local offline cache
                val updatedCustomer = activeCustomer.copy(interestedVehicle = fullName)
                customerViewModel.selectCustomer(updatedCustomer)
                customerViewModel.saveCustomer(updatedCustomer)

                val cid = activeCustomer.id
                if (cid != null) {
                    customerViewModel.updatePipeline(
                        customerId = cid,
                        interestedVehicle = fullName
                    ) { ok, msg ->
                        if (ok) Toast.makeText(context, "Interested model set to $fullName", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Interested model set to $fullName", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

@Composable
fun DuplicateCustomerWarningDialog(
    conflict: DuplicateCustomerConflict,
    onDismiss: () -> Unit,
    onSubmitRequest: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Customer Already Handled", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color(0xFF92400E))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = Color(0xFFFFFBEB),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFDE68A))
                ) {
                    Text(
                        text = conflict.message,
                        fontSize = 13.sp,
                        color = Color(0xFF78350F),
                        modifier = Modifier.padding(12.dp)
                    )
                }
                if (!conflict.matchedPhone.isNullOrBlank()) {
                    Text("Matched Phone: ${conflict.matchedPhone}", fontSize = 12.sp, color = Color(0xFF475569), fontWeight = FontWeight.SemiBold)
                }
                if (conflict.canRequestHandling && conflict.existingCustomerId > 0L) {
                    Text(
                        "Need to handle this customer (e.g., customer visited your branch)? File a Request for Handling for Web Admin authorization:",
                        fontSize = 12.sp,
                        color = Color(0xFF334155)
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason for Handling Request *") },
                        placeholder = { Text("e.g., Customer walked into Branch A requesting assistance") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (conflict.canRequestHandling && conflict.existingCustomerId > 0L) {
                Button(
                    enabled = reason.isNotBlank() && !isSubmitting,
                    onClick = {
                        isSubmitting = true
                        onSubmitRequest(reason.trim())
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706))
                ) {
                    Text("File Handling Request")
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("OK")
                }
            }
        },
        dismissButton = {
            if (conflict.canRequestHandling && conflict.existingCustomerId > 0L) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

@Composable
fun EndorseCustomerDialog(
    customerName: String,
    salespeople: List<SalespersonDirectoryItem>,
    onDismiss: () -> Unit,
    onConfirm: (SalespersonDirectoryItem, String?) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedSp by remember { mutableStateOf<SalespersonDirectoryItem?>(null) }
    var notes by remember { mutableStateOf("") }

    val filtered = remember(salespeople, search) {
        if (search.isBlank()) salespeople
        else salespeople.filter {
            it.fullName.contains(search, ignoreCase = true) ||
            (it.branchName?.contains(search, ignoreCase = true) == true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Endorse Customer Handover", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color(0xFF0F172A))
                Text(customerName, fontSize = 12.sp, color = Color(0xFF1E40AF), fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = Color(0xFFFFFBEB),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFDE68A))
                ) {
                    Text(
                        "Single-owner handover: Active tracking will move to the chosen salesperson. Your past transactions will remain viewable in Read-Only mode.",
                        fontSize = 11.sp,
                        color = Color(0xFF78350F),
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search salesperson or branch...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().height(90.dp), contentAlignment = Alignment.Center) {
                        Text("No other active salespeople found.", fontSize = 12.sp, color = Color.Gray)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered) { sp ->
                            val isSelected = selectedSp?.id == sp.id
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { selectedSp = sp },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) Color(0xFFDBEAFE) else Color(0xFFF8FAFC),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isSelected) Color(0xFF1E40AF) else Color(0xFFE2E8F0)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sp.fullName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF0F172A))
                                        Text(sp.branchName ?: "Branch", fontSize = 11.sp, color = Color(0xFF64748B))
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF1E40AF), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Handover Notes (Optional)") },
                    placeholder = { Text("e.g., Transferred per client request") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = selectedSp != null,
                onClick = { selectedSp?.let { onConfirm(it, notes.trim().ifBlank { null }) } }
            ) {
                Text("Confirm Handover")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun RequirementItem(
    title: String,
    subtitle: String,
    isUploaded: Boolean,
    docFileName: String?,
    onUpload: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = if (isUploaded) Color(0xFFF0FDF4) else Color(0xFFF8FAFC),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (isUploaded) Color(0xFF86EFAC) else Color(0xFFE2E8F0))
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isUploaded) Icons.Default.CheckCircle else Icons.Default.Info,
                    contentDescription = null,
                    tint = if (isUploaded) Color(0xFF16A34A) else Color(0xFF94A3B8),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (isUploaded) Color(0xFF15803D) else Color(0xFF1E293B))
                    Text(
                        text = if (isUploaded && docFileName != null) "Attached: $docFileName" else subtitle,
                        fontSize = 11.sp,
                        color = if (isUploaded) Color(0xFF166534) else Color.Gray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Button(
                onClick = onUpload,
                colors = ButtonDefaults.buttonColors(containerColor = if (isUploaded) Color(0xFF16A34A) else Color(0xFF1E40AF)),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(if (isUploaded) "Re-upload" else "Upload", fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)

@Composable
fun OfficeReviewDialog(
    customer: Customer,
    customerViewModel: CustomerViewModel,
    onDismiss: () -> Unit,
    onSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedStatus by remember { mutableStateOf(if (customer.approvalStatus == "PENDING" || customer.approvalStatus == "UNDER_REVIEW") "APPROVED" else customer.approvalStatus) }
    var reviewNotes by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    val statusOptions = listOf(
        Triple("APPROVED", "Approve Application", Color(0xFF15803D)),
        Triple("ADDITIONAL_DOCS_NEEDED", "Need More Requirements", Color(0xFFD97706)),
        Triple("REJECTED", "Decline Application", Color(0xFFDC2626))
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Office Application Review", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Client: ${customer.fullName}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E40AF))
                Text("Select credit evaluation decision & enter notes:", fontSize = 12.sp, color = Color.Gray)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    statusOptions.forEach { (statusCode, statusLabel, statusColor) ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedStatus = statusCode },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selectedStatus == statusCode) statusColor.copy(alpha = 0.12f) else Color(0xFFF8FAFC),
                            border = androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                if (selectedStatus == statusCode) statusColor else Color(0xFFE2E8F0)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedStatus == statusCode,
                                    onClick = { selectedStatus = statusCode }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = statusLabel,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (selectedStatus == statusCode) statusColor else Color(0xFF334155)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = reviewNotes,
                    onValueChange = { reviewNotes = it },
                    label = { Text("Review Notes / Approval Terms") },
                    placeholder = { Text("e.g. Approved via BDO with 20% downpayment") },
                    modifier = Modifier.fillMaxWidth().height(100.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cid = customer.id
                    isSubmitting = true
                    if (cid != null) {
                        customerViewModel.reviewApplication(cid, selectedStatus, reviewNotes.trim().ifBlank { null }) { ok, msg ->
                            isSubmitting = false
                            if (ok) {
                                onSuccess(selectedStatus)
                            } else {
                                Toast.makeText(context, msg ?: "Failed to submit review", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } else {
                        isSubmitting = false
                        val updated = customer.copy(approvalStatus = selectedStatus, approvalNotes = reviewNotes.trim().ifBlank { null })
                        customerViewModel.selectCustomer(updated)
                        customerViewModel.saveCustomer(updated)
                        onSuccess(selectedStatus)
                    }
                },
                enabled = !isSubmitting
            ) {
                Text(if (isSubmitting) "Saving..." else "Confirm Decision")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CataloguePickerDialog(
    catalogueList: List<VehicleCatalogueMaster>,
    onDismiss: () -> Unit,
    onSelect: (VehicleCatalogueMaster) -> Unit
) {
    val effectiveList = remember(catalogueList) {
        if (catalogueList.isNotEmpty()) catalogueList else org.flexidev.alasales.data.local.AlaSalesRepository.DEFAULT_SHOWROOM_CATALOGUE
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedBrand by remember { mutableStateOf("All") }

    val brands = remember(effectiveList) {
        listOf("All") + effectiveList.map { it.make.trim().uppercase() }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredList = remember(effectiveList, searchQuery, selectedBrand) {
        effectiveList.filter { item ->
            val matchBrand = selectedBrand == "All" || item.make.equals(selectedBrand, ignoreCase = true)
            val matchQuery = searchQuery.isBlank() ||
                    item.model.contains(searchQuery, ignoreCase = true) ||
                    (item.variant?.contains(searchQuery, ignoreCase = true) == true) ||
                    item.make.contains(searchQuery, ignoreCase = true) ||
                    (item.bodyType?.contains(searchQuery, ignoreCase = true) == true)
            matchBrand && matchQuery
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Select Vehicle from Catalogue", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color(0xFF0F172A))
                Text("Tap any model to populate vehicle record", fontSize = 12.sp, color = Color.Gray)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Search Input
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search model, variant, body type...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                // Brand filter chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(brands) { brand ->
                        val isSelected = selectedBrand.equals(brand, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) Color(0xFF1E40AF) else Color(0xFFE2E8F0),
                            modifier = Modifier.clickable { selectedBrand = brand }
                        ) {
                            Text(
                                text = brand,
                                color = if (isSelected) Color.White else Color(0xFF334155),
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 350.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Custom search model quick-select button if query is entered
                    if (searchQuery.isNotBlank()) {
                        item {
                            val cleanQuery = searchQuery.trim()
                            val parts = cleanQuery.split(" ", limit = 2)
                            val customMake = if (selectedBrand != "All") selectedBrand else if (parts.isNotEmpty()) parts[0].uppercase() else "VEHICLE"
                            val customModel = if (parts.size > 1 && selectedBrand == "All") parts[1] else cleanQuery
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelect(
                                            VehicleCatalogueMaster(
                                                make = customMake,
                                                model = customModel,
                                                bodyType = "Vehicle"
                                            )
                                        )
                                    },
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF2563EB))
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF1E40AF), modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Select custom: \"$cleanQuery\"", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1E40AF))
                                        Text("Use as vehicle of interest", fontSize = 11.sp, color = Color.Gray)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF1E40AF)
                                    ) {
                                        Text(
                                            text = "Select",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredList.isEmpty() && searchQuery.isBlank()) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(100.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No matching vehicles found", color = Color.Gray, fontSize = 13.sp)
                            }
                        }
                    } else {
                        items(filteredList) { item ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(item) },
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCBD5E1))
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color(0xFF1E40AF)
                                            ) {
                                                Text(
                                                    text = item.make.uppercase(),
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = item.model,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = Color(0xFF0F172A)
                                            )
                                        }

                                        val variantStr = item.variant
                                        if (!variantStr.isNullOrBlank()) {
                                            Text(
                                                text = variantStr,
                                                fontSize = 12.sp,
                                                color = Color(0xFF475569)
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(3.dp))

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = item.formattedSrp,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF0D9488)
                                            )
                                            val stock = item.availableStockUnits ?: 0
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (stock > 0) Color(0xFFDCFCE7) else Color(0xFFF1F5F9)
                                            ) {
                                                Text(
                                                    text = if (stock > 0) "$stock available" else "Showroom unit",
                                                    fontSize = 9.sp,
                                                    color = if (stock > 0) Color(0xFF166534) else Color(0xFF64748B),
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = { onSelect(item) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E40AF)),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "Select",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun RecordSaleDialog(
    customer: Customer,
    customerViewModel: CustomerViewModel,
    preSelectedMake: String? = null,
    preSelectedModel: String? = null,
    preSelectedBank: String? = null,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    val context = LocalContext.current
    val catalogueModels by customerViewModel.catalogueMaster.collectAsState()

    var showCataloguePicker by remember { mutableStateOf(false) }

    val allCatalogue = if (catalogueModels.isNotEmpty()) catalogueModels else org.flexidev.alasales.data.local.AlaSalesRepository.DEFAULT_SHOWROOM_CATALOGUE

    var selectedCatalogueItem by remember(catalogueModels, preSelectedMake, preSelectedModel) {
        mutableStateOf(
            if (preSelectedMake != null && preSelectedModel != null) {
                allCatalogue.find {
                    it.make.equals(preSelectedMake, true) &&
                    (it.model.equals(preSelectedModel, true) || "${it.model} ${it.variant ?: ""}".trim().equals(preSelectedModel, true))
                }
            } else null
        )
    }

    var isManualEntry by remember { mutableStateOf(false) }

    var make by remember { mutableStateOf(preSelectedMake ?: selectedCatalogueItem?.make ?: "CHERY") }
    var model by remember { mutableStateOf(preSelectedModel ?: selectedCatalogueItem?.let { if (it.variant.isNullOrBlank()) it.model else "${it.model} ${it.variant}".trim() } ?: "Tiggo 5X Pro") }
    var color by remember { mutableStateOf("White") }
    var conductionSticker by remember { mutableStateOf("") }
    var plateNumber by remember { mutableStateOf("") }
    var vsiNumber by remember { mutableStateOf("") }
    var bank by remember { mutableStateOf(preSelectedBank ?: customer.financingBank ?: "BDO Unibank") }
    var soldDate by remember { mutableStateOf("2026-11-06") }
    var insurance by remember { mutableStateOf("Standard Insurance") }
    var insuranceDate by remember { mutableStateOf("2026-11-06") }
    var insuranceExpiry by remember { mutableStateOf("2027-11-06") }
    var notes by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    val quickColors = listOf("White", "Black", "Silver", "Gray", "Red", "Blue")
    val quickBanks = listOf("BDO Unibank", "BPI", "Metrobank", "Security Bank", "RCBC", "EastWest", "Cash")
    val quickInsurers = listOf("Standard Insurance", "Malayan", "Pioneer", "Charter Ping An", "FPG Insurance")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Vehicle Sale", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 450.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text("Client: ${customer.fullName}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E40AF))
                    Spacer(modifier = Modifier.height(2.dp))
                }

                // VEHICLE SELECTION FROM CATALOGUE
                item {
                    if (selectedCatalogueItem != null) {
                        val item = selectedCatalogueItem!!
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF3B82F6))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color(0xFF1E40AF)
                                    ) {
                                        Text(
                                            text = item.make.uppercase(),
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }

                                    TextButton(
                                        onClick = { showCataloguePicker = true },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Text("Change Vehicle", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E40AF))
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = "${item.model} ${item.variant ?: ""}".trim(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = Color(0xFF0F172A)
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.formattedSrp,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF0D9488)
                                    )

                                    val stock = item.availableStockUnits ?: 0
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (stock > 0) Color(0xFFDCFCE7) else Color(0xFFF1F5F9)
                                    ) {
                                        Text(
                                            text = if (stock > 0) "$stock in stock" else "Showroom unit",
                                            fontSize = 10.sp,
                                            color = if (stock > 0) Color(0xFF166534) else Color(0xFF64748B),
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { isManualEntry = !isManualEntry },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    if (isManualEntry) "Hide custom text fields" else "Edit custom make/model",
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                        }
                    } else if (!isManualEntry) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCataloguePicker = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF2563EB))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFDBEAFE),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.ShoppingCart,
                                            contentDescription = null,
                                            tint = Color(0xFF1E40AF),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Select Vehicle from Catalogue *",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color(0xFF1E40AF)
                                    )
                                    Text(
                                        "Tap to choose model, variant & live stock",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFF1E40AF)
                                ) {
                                    Text(
                                        "Browse",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { isManualEntry = true },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) {
                                Text("or enter vehicle details manually", fontSize = 11.sp, color = Color.Gray)
                            }
                        }
                    }
                }

                if (isManualEntry || (selectedCatalogueItem == null && isManualEntry)) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Custom Vehicle Details", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                            TextButton(
                                onClick = {
                                    isManualEntry = false
                                    showCataloguePicker = true
                                },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("← Pick from Catalogue", fontSize = 11.sp, color = Color(0xFF1E40AF))
                            }
                        }
                        OutlinedTextField(
                            value = make,
                            onValueChange = { make = it },
                            label = { Text("Make / Brand *") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = model,
                            onValueChange = { model = it },
                            label = { Text("Model Name *") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = conductionSticker,
                        onValueChange = { conductionSticker = it },
                        label = { Text("Conduction Sticker (CS #)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = plateNumber,
                        onValueChange = { plateNumber = it },
                        label = { Text("Plate Number (if available)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Column {
                        OutlinedTextField(
                            value = color,
                            onValueChange = { color = it },
                            label = { Text("Color") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(quickColors) { c ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (color.equals(c, true)) Color(0xFF1E40AF) else Color(0xFFF1F5F9),
                                    modifier = Modifier.clickable { color = c }
                                ) {
                                    Text(
                                        text = c,
                                        fontSize = 10.sp,
                                        color = if (color.equals(c, true)) Color.White else Color(0xFF475569),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = vsiNumber,
                        onValueChange = { vsiNumber = it },
                        label = { Text("Vehicle Sales Invoice (VSI #)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Column {
                        OutlinedTextField(
                            value = bank,
                            onValueChange = { bank = it },
                            label = { Text("Financing Bank / Cash") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(quickBanks) { b ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (bank.equals(b, true)) Color(0xFF1E40AF) else Color(0xFFF1F5F9),
                                    modifier = Modifier.clickable { bank = b }
                                ) {
                                    Text(
                                        text = b,
                                        fontSize = 10.sp,
                                        color = if (bank.equals(b, true)) Color.White else Color(0xFF475569),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = soldDate,
                        onValueChange = { soldDate = it },
                        label = { Text("Sold Date (YYYY-MM-DD)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Insurance Information Section Header
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Insurance Policy Details", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0D9488))
                }

                item {
                    Column {
                        OutlinedTextField(
                            value = insurance,
                            onValueChange = { insurance = it },
                            label = { Text("Insurance Company / Provider") },
                            placeholder = { Text("e.g. Standard Insurance, Malayan, Pioneer") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(quickInsurers) { ins ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (insurance.equals(ins, true)) Color(0xFF0D9488) else Color(0xFFF1F5F9),
                                    modifier = Modifier.clickable { insurance = ins }
                                ) {
                                    Text(
                                        text = ins,
                                        fontSize = 10.sp,
                                        color = if (insurance.equals(ins, true)) Color.White else Color(0xFF475569),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = insuranceDate,
                        onValueChange = { insuranceDate = it },
                        label = { Text("Insurance Issue Date (YYYY-MM-DD)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = insuranceExpiry,
                        onValueChange = { insuranceExpiry = it },
                        label = { Text("Insurance Expiry Date (YYYY-MM-DD)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Sales / Freebies Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isSaving = true
                    val performRecord = { targetCid: Long ->
                        val req = VehicleSaleRequest(
                            customerId = targetCid,
                            make = make.trim(),
                            model = model.trim(),
                            color = color.trim().ifBlank { null },
                            conductionSticker = conductionSticker.trim().ifBlank { null },
                            plateNumber = plateNumber.trim().ifBlank { null },
                            vsiNumber = vsiNumber.trim().ifBlank { null },
                            bank = bank.trim().ifBlank { null },
                            soldDate = soldDate.trim().ifBlank { null },
                            insurance = insurance.trim().ifBlank { null },
                            insuranceDate = insuranceDate.trim().ifBlank { null },
                            insuranceExpiry = insuranceExpiry.trim().ifBlank { null },
                            notes = notes.trim().ifBlank { null }
                        )
                        customerViewModel.recordSale(req) { success, msg ->
                            isSaving = false
                            if (success) {
                                onSuccess()
                            } else {
                                Toast.makeText(context, msg ?: "Failed to record sale", Toast.LENGTH_LONG).show()
                            }
                        }
                    }

                    val cid = customer.id
                    if (cid != null && cid > 0) {
                        performRecord(cid)
                    } else {
                        customerViewModel.saveCustomer(customer) { saved ->
                            val newCid = saved.id
                            if (newCid != null && newCid > 0) {
                                performRecord(newCid)
                            } else {
                                isSaving = false
                                Toast.makeText(context, "Please connect to network to register client before recording sale", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                },
                enabled = !isSaving && make.isNotBlank() && model.isNotBlank()
            ) {
                Text(if (isSaving) "Saving..." else "Record Sale")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showCataloguePicker) {
        CataloguePickerDialog(
            catalogueList = catalogueModels,
            onDismiss = { showCataloguePicker = false },
            onSelect = { item ->
                selectedCatalogueItem = item
                make = item.make
                model = if (item.variant.isNullOrBlank()) item.model else "${item.model} ${item.variant}".trim()
                isManualEntry = false
                showCataloguePicker = false
            }
        )
    }
}

@Composable
fun UpdateInsuranceDialog(
    vehicle: Vehicle,
    customerViewModel: CustomerViewModel,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    var insurance by remember { mutableStateOf(vehicle.insurance ?: "Standard Insurance") }
    var insuranceDate by remember { mutableStateOf(vehicle.insuranceDate ?: "2026-11-05") }
    var insuranceExpiry by remember { mutableStateOf(vehicle.insuranceExpiry ?: "2027-11-05") }
    var isSaving by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Vehicle Insurance", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Vehicle: ${vehicle.make} ${vehicle.model}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1E40AF))
                Spacer(modifier = Modifier.height(2.dp))

                OutlinedTextField(
                    value = insurance,
                    onValueChange = { insurance = it },
                    label = { Text("Insurance Company / Provider *") },
                    placeholder = { Text("e.g. Standard Insurance, Malayan, GSIS") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = insuranceDate,
                    onValueChange = { insuranceDate = it },
                    label = { Text("Policy Start Date (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = insuranceExpiry,
                    onValueChange = { insuranceExpiry = it },
                    label = { Text("Policy Expiry Date (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val vid = vehicle.id ?: return@Button
                    isSaving = true
                    customerViewModel.updateInsurance(
                        vehicleId = vid,
                        insurance = insurance.trim(),
                        insuranceDate = insuranceDate.trim().ifBlank { null },
                        insuranceExpiry = insuranceExpiry.trim().ifBlank { null }
                    ) { success, _ ->
                        isSaving = false
                        if (success) onSuccess()
                    }
                },
                enabled = !isSaving && insurance.isNotBlank()
            ) {
                Text(if (isSaving) "Saving..." else "Save Insurance")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun UploadDocumentDialog(
    customer: Customer,
    customerViewModel: CustomerViewModel,
    initialDocType: String = "GOV_ID",
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    val context = LocalContext.current
    var docType by remember(initialDocType) { mutableStateOf(initialDocType) }
    var selectedFileName by remember { mutableStateOf<String?>(null) }
    var selectedFileBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isUploading by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            var name = "document.jpg"
            context.contentResolver.query(it, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    name = cursor.getString(nameIndex)
                }
            }
            try {
                val rawBytes = context.contentResolver.openInputStream(it)?.readBytes()
                if (rawBytes != null) {
                    val isImage = name.endsWith(".jpg", true) || name.endsWith(".jpeg", true) ||
                                  name.endsWith(".png", true) || name.endsWith(".webp", true) ||
                                  (context.contentResolver.getType(it)?.startsWith("image/") == true)
                    if (isImage) {
                        val bmp = android.graphics.BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                        if (bmp != null) {
                            val maxDim = 1920
                            val width = bmp.width
                            val height = bmp.height
                            val scaled = if (width > maxDim || height > maxDim) {
                                val scale = maxDim.toFloat() / maxOf(width, height)
                                android.graphics.Bitmap.createScaledBitmap(bmp, (width * scale).toInt(), (height * scale).toInt(), true)
                            } else bmp
                            val stream = java.io.ByteArrayOutputStream()
                            scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, stream)
                            selectedFileBytes = stream.toByteArray()
                            selectedFileName = if (name.contains(".")) name.substringBeforeLast(".") + ".jpg" else "$name.jpg"
                        } else {
                            selectedFileName = name
                            selectedFileBytes = rawBytes
                        }
                    } else {
                        selectedFileName = name
                        selectedFileBytes = rawBytes
                    }
                }
            } catch (_: Exception) {
                // Keep raw read if compression fails
            }
        }
    }

    val docTypes = listOf(
        "GOV_ID" to "Government ID (Passport / License / UMID)",
        "INSURANCE_POLICY" to "Vehicle Insurance Policy / Cover Note",
        "PROOF_OF_INCOME" to "Proof of Income (Payslip / ITR)",
        "BANK_APPLICATION" to "Bank Approval / Application Form",
        "OR_CR" to "Official Receipt & Certificate of Registration",
        "OTHER" to "Sales Contract / Reservation Agreement"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Upload Customer Document", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Client: ${customer.fullName}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1E40AF))

                Text("Document Classification *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

                // Doc Type Radio Selection
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    docTypes.forEach { (typeKey, typeLabel) ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { docType = typeKey },
                            shape = RoundedCornerShape(6.dp),
                            color = if (docType == typeKey) Color(0xFFEFF6FF) else Color.Transparent,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (docType == typeKey) Color(0xFF2563EB) else Color(0xFFE2E8F0)
                            )
                        ) {
                            Text(
                                text = typeLabel,
                                fontSize = 12.sp,
                                fontWeight = if (docType == typeKey) FontWeight.Bold else FontWeight.Normal,
                                color = if (docType == typeKey) Color(0xFF1E40AF) else Color(0xFF334155),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // File Attachment Trigger
                OutlinedButton(
                    onClick = { filePickerLauncher.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (selectedFileName != null) "Change Selected File" else "Choose Photo or File from Device")
                }

                selectedFileName?.let { name ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFFF0FDF4),
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBBF7D0))
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF15803D), maxLines = 1)
                                Text("${(selectedFileBytes?.size ?: 0) / 1024} KB ready to upload", fontSize = 10.sp, color = Color(0xFF15803D))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bytes = selectedFileBytes ?: return@Button
                    val name = selectedFileName ?: "document.jpg"
                    isUploading = true
                    customerViewModel.uploadDocumentForCustomer(
                        customer = customer,
                        vehicleId = null,
                        docType = docType,
                        fileName = name,
                        fileBytes = bytes
                    ) { success, msg ->
                        isUploading = false
                        if (success) {
                            onSuccess()
                        } else {
                            Toast.makeText(context, msg ?: "Upload failed", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                enabled = !isUploading && selectedFileBytes != null
            ) {
                Text(if (isUploading) "Uploading..." else "Upload Document")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun FollowUpsTab() {
    val followUpViewModel: FollowUpViewModel = koinViewModel()
    val followUps by followUpViewModel.followUps.collectAsState()
    val customers by followUpViewModel.customers.collectAsState()
    val context = LocalContext.current

    var showScheduleDialog by remember { mutableStateOf(false) }
    var completingFollowUp by remember { mutableStateOf<SalesFollowUp?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var dateFilter by remember { mutableStateOf("ALL") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Follow-Up Agenda (${followUps.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                Text("Scheduled calls, client visits & renewals", fontSize = 11.sp, color = Color.Gray)
            }
            Button(
                onClick = { showScheduleDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E40AF)),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Schedule", fontSize = 12.sp, maxLines = 1)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search Bar for Agenda
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search agenda by client, notes, date...", fontSize = 12.sp, color = Color(0xFF94A3B8)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = Color(0xFF64748B), modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color(0xFF64748B), modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF2563EB),
                unfocusedBorderColor = Color(0xFFCBD5E1),
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Date Filter Chips
        val todayStr = remember {
            try { java.time.LocalDate.now().toString() } catch (_: Exception) { "2026-11-10" }
        }
        val tomorrowStr = remember {
            try { java.time.LocalDate.now().plusDays(1).toString() } catch (_: Exception) { "2026-11-11" }
        }
        val nextWeekStr = remember {
            try { java.time.LocalDate.now().plusDays(7).toString() } catch (_: Exception) { "2026-11-17" }
        }

        val dateFilterChips = remember(followUps, todayStr, tomorrowStr, nextWeekStr) {
            listOf(
                "ALL" to "All (${followUps.size})",
                "TODAY" to "Today (${followUps.count { it.scheduledDate.startsWith(todayStr) }})",
                "TOMORROW" to "Tomorrow (${followUps.count { it.scheduledDate.startsWith(tomorrowStr) }})",
                "THIS_WEEK" to "This Week (${followUps.count {
                    val d = if (it.scheduledDate.length >= 10) it.scheduledDate.substring(0, 10) else it.scheduledDate
                    d >= todayStr && d <= nextWeekStr
                }})",
                "OVERDUE" to "Overdue (${followUps.count {
                    val d = if (it.scheduledDate.length >= 10) it.scheduledDate.substring(0, 10) else it.scheduledDate
                    d < todayStr && it.status.equals("PENDING", ignoreCase = true)
                }})",
                "COMPLETED" to "Completed (${followUps.count { it.status.equals("COMPLETED", ignoreCase = true) }})"
            )
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(dateFilterChips) { (key, label) ->
                val isSelected = dateFilter == key
                Surface(
                    modifier = Modifier.clickable { dateFilter = key },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) Color(0xFF1E40AF) else Color(0xFFF1F5F9),
                    border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else Color(0xFF475569),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val filteredFollowUps = remember(followUps, dateFilter, searchQuery, todayStr, tomorrowStr, nextWeekStr) {
            val byDate = when (dateFilter) {
                "TODAY" -> followUps.filter { it.scheduledDate.startsWith(todayStr) }
                "TOMORROW" -> followUps.filter { it.scheduledDate.startsWith(tomorrowStr) }
                "THIS_WEEK" -> followUps.filter {
                    val d = if (it.scheduledDate.length >= 10) it.scheduledDate.substring(0, 10) else it.scheduledDate
                    d >= todayStr && d <= nextWeekStr
                }
                "OVERDUE" -> followUps.filter {
                    val d = if (it.scheduledDate.length >= 10) it.scheduledDate.substring(0, 10) else it.scheduledDate
                    d < todayStr && it.status.equals("PENDING", ignoreCase = true)
                }
                "COMPLETED" -> followUps.filter { it.status.equals("COMPLETED", ignoreCase = true) }
                else -> followUps
            }

            if (searchQuery.isBlank()) {
                byDate
            } else {
                val q = searchQuery.trim().lowercase()
                byDate.filter { f ->
                    (f.customerName?.lowercase()?.contains(q) == true) ||
                    f.scheduledDate.lowercase().contains(q) ||
                    f.followUpType.lowercase().contains(q) ||
                    (f.notes?.lowercase()?.contains(q) == true) ||
                    (f.resultNotes?.lowercase()?.contains(q) == true)
                }
            }
        }

        if (filteredFollowUps.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.DateRange, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        if (followUps.isEmpty()) "No follow-up reminders scheduled yet." else "No agenda items match this date or search filter.",
                        color = Color.Gray,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (followUps.isNotEmpty()) {
                        OutlinedButton(onClick = {
                            dateFilter = "ALL"
                            searchQuery = ""
                        }) {
                            Text("Reset Filters")
                        }
                    } else {
                        Button(onClick = { showScheduleDialog = true }) {
                            Text("Schedule First Follow-up")
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filteredFollowUps) { f ->
                    val isCompleted = f.status.equals("COMPLETED", ignoreCase = true)
                    val isHandedOver = f.status.equals("HANDED_OVER", ignoreCase = true)
                    val isPending = !isCompleted && !isHandedOver
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        when (f.followUpType) {
                                            "CALL" -> Icons.Default.Phone
                                            "VISIT" -> Icons.Default.Place
                                            "TEST_DRIVE" -> Icons.Default.ShoppingCart
                                            "INSURANCE_RENEWAL" -> Icons.Default.CheckCircle
                                            else -> Icons.Default.DateRange
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            isCompleted -> Color(0xFF16A34A)
                                            isHandedOver -> Color(0xFFD97706)
                                            else -> Color(0xFF1E40AF)
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        f.customerName ?: "Client Follow-up",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = Color(0xFF1E293B),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Surface(
                                    color = when {
                                        isCompleted -> Color(0xFFDCFCE7)
                                        isHandedOver -> Color(0xFFFEF3C7)
                                        else -> Color(0xFFEFF6FF)
                                    },
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = when {
                                            isCompleted -> "COMPLETED"
                                            isHandedOver -> "HANDED OVER"
                                            else -> "PENDING"
                                        },
                                        color = when {
                                            isCompleted -> Color(0xFF15803D)
                                            isHandedOver -> Color(0xFFB45309)
                                            else -> Color(0xFF2563EB)
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            val typeLabel = when (f.followUpType) {
                                "CALL" -> "Phone Call"
                                "VISIT" -> "Showroom / Client Visit"
                                "TEST_DRIVE" -> "Test Drive"
                                "DOCUMENT_COLLECTION" -> "Document Collection"
                                "INSURANCE_RENEWAL" -> "Insurance Policy Renewal"
                                "PAYMENT_FOLLOW_UP" -> "Payment Follow-up"
                                else -> f.followUpType
                            }
                            Text("Type: $typeLabel • Scheduled: ${f.scheduledDate}", fontSize = 12.sp, color = Color(0xFF64748B))

                            if (!f.notes.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Agenda: ${f.notes}", fontSize = 12.sp, color = Color(0xFF334155))
                            }

                            if (!f.resultNotes.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = Color(0xFFF8FAFC),
                                    shape = RoundedCornerShape(6.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Outcome: ${f.resultNotes}",
                                        fontSize = 11.sp,
                                        color = Color(0xFF15803D),
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            if (isPending) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    OutlinedButton(
                                        onClick = { completingFollowUp = f },
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Mark as Completed", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showScheduleDialog) {
        ScheduleFollowUpDialog(
            customers = customers,
            onDismiss = { showScheduleDialog = false },
            onSave = { followUp ->
                followUpViewModel.scheduleFollowUp(followUp) { ok, msg ->
                    if (ok) {
                        showScheduleDialog = false
                    }
                    Toast.makeText(
                        context,
                        msg ?: if (ok) "Follow-up scheduled!" else "Failed to schedule follow-up",
                        if (ok) Toast.LENGTH_SHORT else Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }

    completingFollowUp?.let { f ->
        val fid = f.id
        if (fid != null) {
            CompleteFollowUpDialog(
                followUp = f,
                onDismiss = { completingFollowUp = null },
                onComplete = { resultNotes ->
                    followUpViewModel.completeFollowUpWithStatus(fid, resultNotes) { ok, msg ->
                        if (ok) {
                            completingFollowUp = null
                        }
                        Toast.makeText(
                            context,
                            msg ?: if (ok) "Follow-up completed!" else "Failed to complete follow-up",
                            if (ok) Toast.LENGTH_SHORT else Toast.LENGTH_LONG
                        ).show()
                    }
                }
            )
        }
    }
}

@Composable
fun ScheduleFollowUpDialog(
    customers: List<Customer>,
    preSelectedCustomerId: Long? = null,
    preSelectedCustomerName: String? = null,
    initialFollowUpType: String = "CALL",
    initialNotes: String? = null,
    onDismiss: () -> Unit,
    onSave: (SalesFollowUp) -> Unit
) {
    val activeCustomers = remember(customers) { customers.filterNot { it.isReadOnlyHistorical } }
    var clientSearch by remember { mutableStateOf("") }
    var selectedCustId by remember { mutableStateOf(preSelectedCustomerId ?: activeCustomers.firstOrNull()?.id ?: 0L) }
    var selectedCustLocalTempId by remember { mutableStateOf(activeCustomers.firstOrNull()?.takeIf { preSelectedCustomerId == null && it.id == null }?.localTempId) }
    var selectedCustName by remember { mutableStateOf(preSelectedCustomerName ?: activeCustomers.firstOrNull()?.fullName ?: "") }
    var scheduledDate by remember { mutableStateOf(try { java.time.LocalDate.now().plusDays(1).toString() } catch (_: Exception) { "2026-12-05" }) }
    var followUpType by remember(initialFollowUpType) { mutableStateOf(initialFollowUpType) }
    var notes by remember(initialNotes) { mutableStateOf(initialNotes ?: "") }

    LaunchedEffect(activeCustomers, preSelectedCustomerId, preSelectedCustomerName) {
        if (preSelectedCustomerId == null && selectedCustId == 0L && selectedCustLocalTempId == null && activeCustomers.isNotEmpty()) {
            val first = activeCustomers.first()
            selectedCustId = first.id ?: 0L
            selectedCustLocalTempId = if (first.id == null) first.localTempId else null
            selectedCustName = first.fullName
        }
    }

    val filteredActiveCustomers = remember(activeCustomers, clientSearch) {
        if (clientSearch.isBlank()) {
            activeCustomers
        } else {
            val q = clientSearch.trim().lowercase()
            activeCustomers.filter { c ->
                c.fullName.lowercase().contains(q) ||
                (c.contactNumber?.lowercase()?.contains(q) == true) ||
                (c.idCode?.lowercase()?.contains(q) == true)
            }
        }
    }

    val followUpTypes = listOf(
        "CALL" to "Phone Call",
        "VISIT" to "Showroom / Client Visit",
        "TEST_DRIVE" to "Test Drive Appointment",
        "DOCUMENT_COLLECTION" to "Document / KYC Collection",
        "INSURANCE_RENEWAL" to "Insurance Policy Renewal",
        "PAYMENT_FOLLOW_UP" to "Payment / Downpayment Reminder"
    )

    val hasValidClient = preSelectedCustomerId != null ||
        !preSelectedCustomerName.isNullOrBlank() ||
        selectedCustId > 0L ||
        !selectedCustLocalTempId.isNullOrBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Follow-Up", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (preSelectedCustomerId == null && preSelectedCustomerName.isNullOrBlank()) {
                    item {
                        Text("Select Active Client * (${activeCustomers.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        if (activeCustomers.isEmpty()) {
                            Surface(
                                color = Color(0xFFFEF3C7),
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B)),
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                            ) {
                                Text(
                                    text = "No active clients in your universe yet. Tap Sync or add a new lead in the Clients tab first.",
                                    fontSize = 11.sp,
                                    color = Color(0xFF92400E),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            if (activeCustomers.size > 4) {
                                OutlinedTextField(
                                    value = clientSearch,
                                    onValueChange = { clientSearch = it },
                                    placeholder = { Text("Search client name or phone...", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val visibleClients = filteredActiveCustomers.take(15)
                                if (visibleClients.isEmpty()) {
                                    Text("No matching active clients.", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(vertical = 4.dp))
                                } else {
                                    visibleClients.forEach { c ->
                                        val isChosen = (c.id != null && selectedCustId == c.id) ||
                                            (c.id == null && c.localTempId != null && selectedCustLocalTempId == c.localTempId)
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedCustId = c.id ?: 0L
                                                    selectedCustLocalTempId = if (c.id == null) c.localTempId else null
                                                    selectedCustName = c.fullName
                                                },
                                            color = if (isChosen) Color(0xFFEFF6FF) else Color(0xFFF8FAFC),
                                            shape = RoundedCornerShape(6.dp),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isChosen) Color(0xFF2563EB) else Color(0xFFE2E8F0)
                                            )
                                        ) {
                                            Text(
                                                text = c.fullName + " (${c.contactNumber ?: "No contact"})",
                                                fontSize = 12.sp,
                                                color = if (isChosen) Color(0xFF1E40AF) else Color(0xFF334155),
                                                fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal,
                                                modifier = Modifier.padding(8.dp)
                                            )
                                        }
                                    }
                                    if (filteredActiveCustomers.size > 15) {
                                        Text(
                                            "Showing 15 of ${filteredActiveCustomers.size} clients — use search above to narrow down.",
                                            fontSize = 10.sp,
                                            color = Color(0xFF64748B)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Text("Client: $selectedCustName", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1E40AF))
                    }
                }

                item {
                    Text("Follow-up Activity *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        followUpTypes.forEach { (typeKey, typeLabel) ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { followUpType = typeKey },
                                color = if (followUpType == typeKey) Color(0xFFEFF6FF) else Color.Transparent,
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (followUpType == typeKey) Color(0xFF2563EB) else Color(0xFFE2E8F0)
                                )
                            ) {
                                Text(
                                    text = typeLabel,
                                    fontSize = 12.sp,
                                    fontWeight = if (followUpType == typeKey) FontWeight.Bold else FontWeight.Normal,
                                    color = if (followUpType == typeKey) Color(0xFF1E40AF) else Color(0xFF334155),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = scheduledDate,
                        onValueChange = { scheduledDate = it },
                        label = { Text("Scheduled Date (YYYY-MM-DD) *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Agenda / Call Notes") },
                        placeholder = { Text("e.g. Call to discuss low DP promo on Tiggo 5X") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        SalesFollowUp(
                            customerId = selectedCustId,
                            customerLocalTempId = selectedCustLocalTempId,
                            customerName = selectedCustName,
                            scheduledDate = scheduledDate.trim(),
                            followUpType = followUpType,
                            notes = notes.trim().ifBlank { null }
                        )
                    )
                },
                enabled = hasValidClient && scheduledDate.isNotBlank()
            ) {
                Text("Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CompleteFollowUpDialog(
    followUp: SalesFollowUp,
    onDismiss: () -> Unit,
    onComplete: (String) -> Unit
) {
    var resultNotes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Complete Follow-Up", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Client: ${followUp.customerName ?: "Follow-up"}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1E40AF))
                Text("Scheduled: ${followUp.scheduledDate} • ${followUp.followUpType}", fontSize = 12.sp, color = Color.Gray)

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = resultNotes,
                    onValueChange = { resultNotes = it },
                    label = { Text("Outcome / Call Results *") },
                    placeholder = { Text("e.g. Client confirmed Saturday visit, interested in financing") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onComplete(resultNotes.trim()) },
                enabled = resultNotes.isNotBlank()
            ) {
                Text("Mark as Completed")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SelectCustomerForSaleDialog(
    customers: List<Customer>,
    vehicleTitle: String,
    onDismiss: () -> Unit,
    onSelectCustomer: (Customer) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val activeCustomers = remember(customers) { customers.filterNot { it.isReadOnlyHistorical } }
    val filtered = remember(activeCustomers, query) {
        if (query.isBlank()) activeCustomers
        else activeCustomers.filter {
            it.fullName.contains(query, ignoreCase = true) ||
            (it.email?.contains(query, ignoreCase = true) == true) ||
            (it.contactNumber?.contains(query, ignoreCase = true) == true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Select Customer for Sale", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color(0xFF0F172A))
                Text("Vehicle: $vehicleTitle", fontSize = 12.sp, color = Color(0xFF1E40AF), fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search customer name, phone...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No customers found", color = Color.Gray, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered) { c ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectCustomer(c) },
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCBD5E1))
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = Color(0xFFDBEAFE),
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Default.Person,
                                                contentDescription = null,
                                                tint = Color(0xFF1E40AF),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            c.fullName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = Color(0xFF0F172A)
                                        )
                                        c.contactNumber?.let {
                                            Text(it, fontSize = 11.sp, color = Color(0xFF64748B))
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF1E40AF)
                                    ) {
                                        Text(
                                            text = "Select",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CatalogueTab() {
    val catalogueViewModel: CatalogueViewModel = koinViewModel()
    val customerViewModel: CustomerViewModel = koinViewModel()
    val customers by customerViewModel.customers.collectAsState()
    val context = LocalContext.current

    val catalogueMaster by catalogueViewModel.catalogueMaster.collectAsState()
    val rawVehicles by catalogueViewModel.vehicles.collectAsState()
    val selectedMake by catalogueViewModel.selectedMake.collectAsState()
    val searchQuery by catalogueViewModel.searchQuery.collectAsState()
    val isLoading by catalogueViewModel.isLoading.collectAsState()

    var activeCalculatorVehicle by remember { mutableStateOf<VehicleCatalogueMaster?>(null) }
    var activeDetailVehicle by remember { mutableStateOf<VehicleCatalogueMaster?>(null) }

    // Direct sell from catalogue state
    var vehicleToSell by remember { mutableStateOf<VehicleCatalogueMaster?>(null) }
    var customerForSale by remember { mutableStateOf<Customer?>(null) }
    var showCustomerPickerForSale by remember { mutableStateOf(false) }
    var showDirectSaleDialog by remember { mutableStateOf(false) }

    val brands = listOf("All", "CHERY", "GAC", "FOTON", "JETOUR", "CHANGAN", "BAIC", "WULING")

    // Filter catalogue models
    val filteredModels = remember(catalogueMaster, selectedMake, searchQuery) {
        catalogueMaster.filter { item ->
            val matchMake = selectedMake == null || selectedMake == "All" || item.make.equals(selectedMake, ignoreCase = true)
            val matchQuery = searchQuery.isBlank() ||
                    item.model.contains(searchQuery, ignoreCase = true) ||
                    (item.variant?.contains(searchQuery, ignoreCase = true) == true) ||
                    item.make.contains(searchQuery, ignoreCase = true)
            matchMake && matchQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Showroom & Promos", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                Text("Official SRP, Financing & Inventory", fontSize = 12.sp, color = Color.Gray)
            }
            IconButton(onClick = { catalogueViewModel.loadCatalogue(if (selectedMake == "All") null else selectedMake) }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color(0xFF1E40AF))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { catalogueViewModel.setSearchQuery(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search model, variant, body type...", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Brand Filter Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(brands) { brand ->
                val isSelected = (brand == "All" && (selectedMake == null || selectedMake == "All")) ||
                        (selectedMake?.equals(brand, ignoreCase = true) == true)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) Color(0xFF1E40AF) else Color(0xFFE2E8F0),
                    modifier = Modifier.clickable {
                        catalogueViewModel.selectMake(if (brand == "All") null else brand)
                    }
                ) {
                    Text(
                        text = brand,
                        color = if (isSelected) Color.White else Color(0xFF334155),
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (isLoading && catalogueMaster.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1E40AF))
            }
        } else if (filteredModels.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No vehicles match the selected filter.", color = Color.Gray)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredModels) { item ->
                    VehicleShowroomCard(
                        item = item,
                        baseUrl = catalogueViewModel.getApiBaseUrl(),
                        onCalculateLoan = { activeCalculatorVehicle = item },
                        onViewDetails = { activeDetailVehicle = item },
                        onSellVehicle = {
                            vehicleToSell = item
                            showCustomerPickerForSale = true
                        }
                    )
                }
            }
        }
    }

    // Customer Picker for selling directly from catalogue
    if (showCustomerPickerForSale && vehicleToSell != null) {
        SelectCustomerForSaleDialog(
            customers = customers,
            vehicleTitle = vehicleToSell!!.displayTitle,
            onDismiss = {
                showCustomerPickerForSale = false
                vehicleToSell = null
            },
            onSelectCustomer = { c ->
                customerForSale = c
                showCustomerPickerForSale = false
                showDirectSaleDialog = true
            }
        )
    }

    // Direct Record Sale Dialog from Catalogue
    if (showDirectSaleDialog && customerForSale != null && vehicleToSell != null) {
        RecordSaleDialog(
            customer = customerForSale!!,
            customerViewModel = customerViewModel,
            preSelectedMake = vehicleToSell!!.make,
            preSelectedModel = "${vehicleToSell!!.model} ${vehicleToSell!!.variant ?: ""}".trim(),
            onDismiss = {
                showDirectSaleDialog = false
                customerForSale = null
                vehicleToSell = null
            },
            onSuccess = {
                showDirectSaleDialog = false
                customerForSale = null
                vehicleToSell = null
                Toast.makeText(context, "Sale recorded successfully!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Loan Calculator Dialog
    activeCalculatorVehicle?.let { vehicle ->
        LoanCalculatorDialog(
            vehicle = vehicle,
            catalogueViewModel = catalogueViewModel,
            onDismiss = { activeCalculatorVehicle = null }
        )
    }

    // Vehicle Details / Specs Dialog
    activeDetailVehicle?.let { vehicle ->
        VehicleDetailDialog(
            vehicle = vehicle,
            baseUrl = catalogueViewModel.getApiBaseUrl(),
            onDismiss = { activeDetailVehicle = null },
            onOpenCalculator = {
                activeDetailVehicle = null
                activeCalculatorVehicle = vehicle
            }
        )
    }
}

@Composable
fun VehicleShowroomCard(
    item: VehicleCatalogueMaster,
    baseUrl: String,
    onCalculateLoan: () -> Unit,
    onViewDetails: () -> Unit,
    onSellVehicle: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            // Promotional Photo Container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .background(Color(0xFF1E293B))
            ) {
                val rawHeroUrl = item.heroImageUrl
                val fullImageUrl = if (!rawHeroUrl.isNullOrBlank()) {
                    if (rawHeroUrl.startsWith("http")) rawHeroUrl else baseUrl + rawHeroUrl
                } else null

                if (fullImageUrl != null) {
                    AsyncImage(
                        model = fullImageUrl,
                        contentDescription = item.displayTitle,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(item.displayTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }

                // Overlay Promo Badge (Top Left)
                val promoTag = item.promoTag
                if (!promoTag.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.padding(10.dp).align(Alignment.TopStart),
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFD97706)
                    ) {
                        Text(
                            text = promoTag,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Overlay Body Type Pill (Top Right)
                Surface(
                    modifier = Modifier.padding(10.dp).align(Alignment.TopEnd),
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xCC000000)
                ) {
                    Text(
                        text = item.bodyType ?: "Vehicle",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Vehicle Specs & Pricing Info
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${item.make} ${item.model}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = Color(0xFF0F172A)
                        )
                        val variant = item.variant
                        if (!variant.isNullOrBlank()) {
                            Text(text = variant, fontSize = 13.sp, color = Color(0xFF475569))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Big SRP Display
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = item.formattedSrp,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = Color(0xFF1E40AF)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "SRP", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(bottom = 2.dp))
                }

                // Low DP & Monthly Promo Pill
                if (item.formattedLowDp != null || item.formattedMonthly != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFECFDF5)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item.formattedLowDp?.let {
                                Text(it, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                            }
                            if (item.formattedLowDp != null && item.formattedMonthly != null) {
                                Text(" • ", fontSize = 12.sp, color = Color.Gray)
                            }
                            item.formattedMonthly?.let {
                                Text(it, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF047857))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Specs Summary Badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item.engine?.let {
                        Text("⚙ $it", fontSize = 11.sp, color = Color(0xFF64748B), maxLines = 1)
                    }
                    item.transmission?.let {
                        Text("• $it", fontSize = 11.sp, color = Color(0xFF64748B), maxLines = 1)
                    }
                    Text("• ${item.seatingCapacity ?: 5} Seats", fontSize = 11.sp, color = Color(0xFF64748B))
                }

                // Inventory Stock Availability
                val stock = item.availableStockUnits ?: 0
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                color = if (stock > 0) Color(0xFF10B981) else Color(0xFFF59E0B),
                                shape = RoundedCornerShape(4.dp)
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (stock > 0) "$stock units in showroom inventory" else "Available for booking / indent order",
                        fontSize = 11.sp,
                        color = if (stock > 0) Color(0xFF059669) else Color(0xFFD97706),
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Actions: Calculate Loan / Specs & Features / Sell Unit
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onViewDetails,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Specs", fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onCalculateLoan,
                        modifier = Modifier.weight(1.1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Loan Calc", fontSize = 11.sp, maxLines = 1)
                    }
                    if (onSellVehicle != null) {
                        Button(
                            onClick = onSellVehicle,
                            modifier = Modifier.weight(1.2f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488))
                        ) {
                            Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(13.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Sell", fontSize = 11.sp, color = Color.White, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LoanCalculatorDialog(
    vehicle: VehicleCatalogueMaster,
    catalogueViewModel: CatalogueViewModel,
    onDismiss: () -> Unit
) {
    var dpPercent by remember { mutableStateOf(20.0) }
    var termMonths by remember { mutableStateOf(60) }
    var interestRate by remember { mutableStateOf(0.09) }

    val calc = remember(dpPercent, termMonths, interestRate, vehicle.srp) {
        catalogueViewModel.calculateLoan(vehicle.srp, dpPercent, termMonths, interestRate)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Auto Loan Calculator", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("${vehicle.make} ${vehicle.model}", fontSize = 13.sp, color = Color.Gray)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // SRP Header
                Row(
                    modifier = Modifier.fillMaxWidth().background(Color(0xFFF1F5F9), RoundedCornerShape(8.dp)).padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Vehicle SRP:", fontSize = 13.sp, color = Color.DarkGray)
                    Text(vehicle.formattedSrp, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF1E40AF))
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Downpayment Selector
                Text("Downpayment (%):", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15.0, 20.0, 30.0, 40.0).forEach { p ->
                        val isSelected = dpPercent == p
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSelected) Color(0xFF1E40AF) else Color(0xFFE2E8F0),
                            modifier = Modifier.clickable { dpPercent = p }
                        ) {
                            Text(
                                "${p.toInt()}%",
                                color = if (isSelected) Color.White else Color.Black,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Financing Term Selector
                Text("Financing Term (Months):", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(24, 36, 48, 60).forEach { t ->
                        val isSelected = termMonths == t
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSelected) Color(0xFF0D9488) else Color(0xFFE2E8F0),
                            modifier = Modifier.clickable { termMonths = t }
                        ) {
                            Text(
                                "${t} mos",
                                color = if (isSelected) Color.White else Color.Black,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Calculation Result Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Downpayment Cash Out:", fontSize = 12.sp, color = Color.DarkGray)
                            Text("₱ ${VehicleCatalogueMaster.formatNumber(calc.downPaymentAmount)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Amount Financed:", fontSize = 12.sp, color = Color.DarkGray)
                            Text("₱ ${VehicleCatalogueMaster.formatNumber(calc.amountFinanced)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        Divider(color = Color(0xFFBFDBFE))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Est. Monthly Amortization:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E3A8A))
                            Text(
                                "₱ ${VehicleCatalogueMaster.formatNumber(calc.monthlyAmortization)} / mo",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = Color(0xFF1D4ED8)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E40AF))) {
                Text("Close", color = Color.White)
            }
        }
    )
}

@Composable
fun VehicleDetailDialog(
    vehicle: VehicleCatalogueMaster,
    baseUrl: String,
    onDismiss: () -> Unit,
    onOpenCalculator: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("${vehicle.make} ${vehicle.model}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                vehicle.variant?.let { Text(it, fontSize = 13.sp, color = Color.Gray) }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Photo
                val rawVehicleHero = vehicle.heroImageUrl
                val fullImageUrl = if (!rawVehicleHero.isNullOrBlank()) {
                    if (rawVehicleHero.startsWith("http")) rawVehicleHero else baseUrl + rawVehicleHero
                } else null

                if (fullImageUrl != null) {
                    Card(modifier = Modifier.fillMaxWidth().height(160.dp), shape = RoundedCornerShape(8.dp)) {
                        AsyncImage(
                            model = fullImageUrl,
                            contentDescription = vehicle.displayTitle,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Specifications
                Text("Specifications", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF1E40AF))
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("• Body Type: ${vehicle.bodyType ?: "SUV"}", fontSize = 12.sp)
                    Text("• Engine: ${vehicle.engine ?: "Standard"}", fontSize = 12.sp)
                    Text("• Transmission: ${vehicle.transmission ?: "Automatic"}", fontSize = 12.sp)
                    Text("• Fuel Type: ${vehicle.fuelType ?: "Gasoline"}", fontSize = 12.sp)
                    Text("• Seating: ${vehicle.seatingCapacity ?: 5} Passengers", fontSize = 12.sp)
                    Text("• Official SRP: ${vehicle.formattedSrp}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Promo Tag
                if (!vehicle.promoTag.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFFEF3C7)) {
                        Text(
                            "Special Offer: ${vehicle.promoTag}",
                            color = Color(0xFFB45309),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onOpenCalculator, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E40AF))) {
                Text("Calculate Loan", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
