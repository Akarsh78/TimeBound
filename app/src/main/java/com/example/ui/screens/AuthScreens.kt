package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.data.model.UserRole
import com.example.data.security.SecurityUtils
import com.example.firebase.GoogleSignInButton
import com.example.firebase.attemptAutoSignIn
import com.example.ui.MainViewModel
import com.example.ui.components.FieldAuthenticityStatus
import com.example.ui.components.GstVerificationBadge
import com.example.ui.components.PasswordStrengthMeter
import com.example.ui.components.TimeboundLogo
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundAmberBg
import com.example.ui.theme.TimeboundBlue
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundSkyMid
import com.example.ui.theme.TimeboundSkyPill
import com.example.ui.theme.TimeboundSkyTop
import com.example.ui.theme.TimeboundTextPrimary
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(1250)
        onFinished()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(TimeboundSkyTop, TimeboundWhite, TimeboundWhite)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp)
        ) {
            TimeboundLogo(height = 68.dp)
            Spacer(modifier = Modifier.height(24.dp))
            CircularProgressIndicator(
                color = TimeboundBlue,
                strokeWidth = 3.dp,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Commercial Freight & Fleet Platform",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = TimeboundTextSecondary
                )
            )
        }
    }
}

@Composable
fun WelcomeRoleScreen(
    viewModel: MainViewModel,
    onAuthenticated: (String) -> Unit,
    onNavigateLogin: (String) -> Unit,
    onNavigateDriverOtp: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var loadingRole by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to TimeboundSkyTop,
                        0.32f to TimeboundSkyMid,
                        0.60f to TimeboundCanvas,
                        1.0f to TimeboundCanvas
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            TimeboundLogo(height = 50.dp)
            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Move freight across\n19,000+ PIN codes",
                style = MaterialTheme.typography.headlineLarge.copy(
                    color = TimeboundBlueDeep,
                    lineHeight = 33.sp
                ),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Choose how you want to continue on TIME BOUND",
                style = MaterialTheme.typography.bodyMedium.copy(color = TimeboundTextSecondary),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            RoleSelectionCard(
                icon = Icons.Rounded.Person,
                iconBg = TimeboundSkyPill,
                iconTint = TimeboundBlueDeep,
                title = "Customer / Shipper",
                subtitle = "Book full trucks, compare lane rates & manage trips",
                primaryButtonText = "Open Customer App",
                secondaryButtonText = "Login / Sign up",
                isLoading = loadingRole == UserRole.CUSTOMER,
                tagPrefix = "customer",
                onPrimaryClick = {
                    scope.launch {
                        if (!com.example.BuildConfig.DEBUG) {
                            onNavigateLogin(UserRole.CUSTOMER)
                            return@launch
                        }
                        loadingRole = UserRole.CUSTOMER
                        viewModel.repository.loginDemoRole(UserRole.CUSTOMER)
                            .onSuccess { onAuthenticated(UserRole.CUSTOMER) }
                            .onFailure { viewModel.showMessage(it.message ?: "Login error") }
                        loadingRole = null
                    }
                },
                onSecondaryClick = { onNavigateLogin(UserRole.CUSTOMER) }
            )

            Spacer(modifier = Modifier.height(14.dp))

            RoleSelectionCard(
                icon = Icons.Rounded.LocalShipping,
                iconBg = Color(0xFFE6F8F0),
                iconTint = TimeboundGreen,
                title = "Driver / Fleet Owner",
                subtitle = "Register vehicle, upload KYC documents & track approval",
                primaryButtonText = "Register with Mobile OTP",
                secondaryButtonText = "Driver Login",
                isLoading = loadingRole == UserRole.DRIVER,
                tagPrefix = "driver",
                onPrimaryClick = { onNavigateDriverOtp() },
                onSecondaryClick = {
                    scope.launch {
                        if (!com.example.BuildConfig.DEBUG) {
                            onNavigateLogin(UserRole.DRIVER)
                            return@launch
                        }
                        loadingRole = UserRole.DRIVER
                        viewModel.repository.loginDemoRole(UserRole.DRIVER)
                            .onSuccess { onAuthenticated(UserRole.DRIVER) }
                            .onFailure { viewModel.showMessage(it.message ?: "Login error") }
                        loadingRole = null
                    }
                }
            )

            Spacer(modifier = Modifier.height(14.dp))

            RoleSelectionCard(
                icon = Icons.Rounded.AdminPanelSettings,
                iconBg = Color(0xFFEEF2FF),
                iconTint = TimeboundNavy,
                title = "Admin Operations Panel",
                subtitle = "Manage cities, vehicle rates, goods rules & verify drivers",
                primaryButtonText = "Open Admin Console",
                secondaryButtonText = "Admin Login",
                isLoading = loadingRole == UserRole.SUPER_ADMIN,
                tagPrefix = "admin",
                onPrimaryClick = {
                    scope.launch {
                        if (!com.example.BuildConfig.DEBUG) {
                            onNavigateLogin(UserRole.SUPER_ADMIN)
                            return@launch
                        }
                        loadingRole = UserRole.SUPER_ADMIN
                        viewModel.repository.loginDemoRole(UserRole.SUPER_ADMIN)
                            .onSuccess { onAuthenticated(UserRole.SUPER_ADMIN) }
                            .onFailure { viewModel.showMessage(it.message ?: "Login error") }
                        loadingRole = null
                    }
                },
                onSecondaryClick = { onNavigateLogin(UserRole.SUPER_ADMIN) }
            )

            Spacer(modifier = Modifier.height(14.dp))

            RoleSelectionCard(
                icon = Icons.Rounded.AdminPanelSettings,
                iconBg = Color(0xFFFFF8E1),
                iconTint = Color(0xFFB45309),
                title = "Supply Team Desk",
                subtitle = "Review FTL leads, enter manual freight rates & share approved quotes",
                primaryButtonText = "Open Supply Desk",
                secondaryButtonText = "Supply Login",
                isLoading = loadingRole == UserRole.SUPPLY_TEAM,
                tagPrefix = "supply",
                onPrimaryClick = {
                    scope.launch {
                        if (!com.example.BuildConfig.DEBUG) {
                            onNavigateLogin(UserRole.SUPPLY_TEAM)
                            return@launch
                        }
                        loadingRole = UserRole.SUPPLY_TEAM
                        viewModel.repository.loginDemoRole(UserRole.SUPPLY_TEAM)
                            .onSuccess { onAuthenticated(UserRole.SUPPLY_TEAM) }
                            .onFailure { viewModel.showMessage(it.message ?: "Login error") }
                        loadingRole = null
                    }
                },
                onSecondaryClick = { onNavigateLogin(UserRole.SUPPLY_TEAM) }
            )

            Spacer(modifier = Modifier.height(14.dp))

            RoleSelectionCard(
                icon = Icons.Rounded.Person,
                iconBg = Color(0xFFEEF2FF),
                iconTint = Color(0xFF4338CA),
                title = "Seller Desk",
                subtitle = "Handle assigned FTL leads, coordinate with vendors & supply team",
                primaryButtonText = "Open Seller Desk",
                secondaryButtonText = "Seller Login",
                isLoading = loadingRole == UserRole.SELLER,
                tagPrefix = "seller",
                onPrimaryClick = {
                    scope.launch {
                        if (!com.example.BuildConfig.DEBUG) {
                            onNavigateLogin(UserRole.SELLER)
                            return@launch
                        }
                        loadingRole = UserRole.SELLER
                        viewModel.repository.loginDemoRole(UserRole.SELLER)
                            .onSuccess { onAuthenticated(UserRole.SELLER) }
                            .onFailure { viewModel.showMessage(it.message ?: "Login error") }
                        loadingRole = null
                    }
                },
                onSecondaryClick = { onNavigateLogin(UserRole.SELLER) }
            )

            Spacer(modifier = Modifier.height(20.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TimeboundWhite,
                border = BorderStroke(1.dp, TimeboundBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = TimeboundBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Dev build: OTP is 1234. All cities, truck rates, bookings, and driver approvals persist locally.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun RoleSelectionCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    primaryButtonText: String,
    secondaryButtonText: String,
    isLoading: Boolean,
    tagPrefix: String,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, TimeboundBorder),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TimeboundTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSecondaryClick,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, TimeboundBorder),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(48.dp)
                        .testTag("${tagPrefix}_secondary_btn")
                ) {
                    Text(
                        text = secondaryButtonText,
                        style = MaterialTheme.typography.labelLarge.copy(color = TimeboundNavy),
                        maxLines = 1
                    )
                }
                Button(
                    onClick = onPrimaryClick,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                        .testTag("${tagPrefix}_primary_btn")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = primaryButtonText,
                            style = MaterialTheme.typography.labelLarge.copy(color = Color.White),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LoginSignupScreen(
    role: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onSuccess: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var isSignup by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("") }
    var gstNumber by remember { mutableStateOf("") }
    var officialEmail by remember { mutableStateOf("") }
    var accountsEmail by remember { mutableStateOf("") }
    var mobileOrEmail by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    val roleLabel = when (role) {
        UserRole.DRIVER -> "Driver Partner"
        UserRole.SELLER -> "Seller Desk"
        UserRole.SUPPLY_TEAM -> "Supply Team"
        UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.OWNER -> "Admin Console"
        else -> "Customer"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("auth_back_btn")) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = TimeboundTextPrimary
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        TimeboundLogo(height = 40.dp)
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (isSignup) "Create $roleLabel Account" else "$roleLabel Login",
            style = MaterialTheme.typography.headlineMedium.copy(color = TimeboundTextPrimary)
        )
        Text(
            text = if (isSignup) "Enter your details to get started with TIME BOUND"
            else "Sign in with your mobile number or email",
            style = MaterialTheme.typography.bodyMedium.copy(color = TimeboundTextSecondary)
        )

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = TimeboundWhite,
            border = BorderStroke(1.dp, TimeboundBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedContent(targetState = isSignup, label = "auth_mode") { signupMode ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (signupMode) {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it; errorMsg = null },
                                label = { Text("Full Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signup_name_input"),
                                shape = RoundedCornerShape(14.dp)
                            )
                            if (role == UserRole.CUSTOMER) {
                                val companyErr = if (companyName.isNotEmpty()) SecurityUtils.validateCompanyName(companyName) else null
                                val gstCheck = SecurityUtils.verifyGstNumber(gstNumber)
                                val officialErr = if (officialEmail.isNotEmpty()) SecurityUtils.validateAuthenticEmail(officialEmail, "Official Mail ID") else null
                                val accountsErr = if (accountsEmail.isNotEmpty()) SecurityUtils.validateAuthenticEmail(accountsEmail, "Accounts Mail ID") else null

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = TimeboundSkyPill,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Info, contentDescription = null, tint = TimeboundBlueDeep, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "Enter genuine business details. Format & GSTIN checksum are verified automatically; final GSTN & email verification is completed on onboarding.",
                                            style = MaterialTheme.typography.labelSmall.copy(color = TimeboundBlueDeep)
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = companyName,
                                    onValueChange = { companyName = it; errorMsg = null },
                                    label = { Text("Company / Business Name") },
                                    isError = companyErr != null,
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                if (companyName.isNotEmpty()) {
                                    FieldAuthenticityStatus(
                                        error = companyErr,
                                        successText = if (companyErr == null) "Valid business name" else null
                                    )
                                }
                                OutlinedTextField(
                                    value = gstNumber,
                                    onValueChange = { gstNumber = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(15); errorMsg = null },
                                    label = { Text("GST Registration No. (15 chars)") },
                                    placeholder = { Text("e.g. 07AABCT1234F1ZS") },
                                    isError = gstNumber.length == 15 && !gstCheck.isValid,
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_gst_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                GstVerificationBadge(gstCheck)
                                OutlinedTextField(
                                    value = officialEmail,
                                    onValueChange = { officialEmail = it; errorMsg = null },
                                    label = { Text("Official Mail ID") },
                                    isError = officialErr != null,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_official_email_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                if (officialEmail.isNotEmpty()) {
                                    FieldAuthenticityStatus(
                                        error = officialErr,
                                        successText = if (officialErr == null) "Valid Official Mail ID format" else null
                                    )
                                }
                                OutlinedTextField(
                                    value = accountsEmail,
                                    onValueChange = { accountsEmail = it; errorMsg = null },
                                    label = { Text("Accounts Mail ID") },
                                    isError = accountsErr != null,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_accounts_email_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                if (accountsEmail.isNotEmpty()) {
                                    FieldAuthenticityStatus(
                                        error = accountsErr,
                                        successText = if (accountsErr == null) "Valid Accounts Mail ID format" else null
                                    )
                                }
                            }
                            val mobileErr = if (mobileOrEmail.isNotEmpty()) SecurityUtils.validateAuthenticMobile(mobileOrEmail) else null
                            val emailErr = if (email.isNotEmpty()) SecurityUtils.validateAuthenticEmail(email, "Email / User ID") else null
                            OutlinedTextField(
                                value = mobileOrEmail,
                                onValueChange = { mobileOrEmail = it.filter(Char::isDigit).take(10); errorMsg = null },
                                label = { Text("10-Digit Mobile Number") },
                                isError = mobileOrEmail.length == 10 && mobileErr != null,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signup_mobile_input"),
                                shape = RoundedCornerShape(14.dp)
                            )
                            if (mobileOrEmail.length == 10) {
                                FieldAuthenticityStatus(
                                    error = mobileErr,
                                    successText = if (mobileErr == null) "Valid Indian mobile number" else null
                                )
                            }
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it; errorMsg = null },
                                label = { Text("Email / User ID") },
                                isError = emailErr != null,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            )
                            if (email.isNotEmpty()) {
                                FieldAuthenticityStatus(
                                    error = emailErr,
                                    successText = if (emailErr == null) "Valid email format" else null
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = mobileOrEmail,
                                onValueChange = { mobileOrEmail = it; errorMsg = null },
                                label = { Text("Mobile Number or Email") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_identifier_input"),
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                    }
                }

                val signupPwStrength = if (isSignup) SecurityUtils.evaluatePasswordStrength(password) else null
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMsg = null },
                    label = { Text(if (isSignup) "Create Password (8+ chars)" else "Password") },
                    isError = isSignup && password.isNotEmpty() && signupPwStrength?.isValid == false,
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_password_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                if (signupPwStrength != null && password.isNotEmpty()) {
                    PasswordStrengthMeter(signupPwStrength)
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed)
                    )
                }

                Button(
                    onClick = {
                        scope.launch {
                            isBusy = true
                            errorMsg = null
                            val result = if (isSignup) {
                                viewModel.repository.registerUser(
                                    fullName = fullName,
                                    mobileNumber = mobileOrEmail,
                                    email = email,
                                    password = password,
                                    role = role,
                                    companyName = companyName,
                                    gstNumber = if (role == UserRole.CUSTOMER) gstNumber else "",
                                    officialEmail = if (role == UserRole.CUSTOMER) officialEmail else null,
                                    accountsEmail = if (role == UserRole.CUSTOMER) accountsEmail else null
                                )
                            } else {
                                viewModel.repository.login(mobileOrEmail, password)
                            }
                            result
                                .onSuccess { user -> onSuccess(user.role) }
                                .onFailure { errorMsg = it.message ?: "Authentication failed" }
                            isBusy = false
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("auth_submit_btn")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(
                            text = if (isSignup) "Create Account" else "Sign In",
                            style = MaterialTheme.typography.labelLarge.copy(color = Color.White)
                        )
                    }
                }

                if (role != UserRole.SUPER_ADMIN && role != UserRole.ADMIN) {
                    HorizontalDivider(color = TimeboundBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isSignup) "Already have an account?" else "New to TIME BOUND?",
                            style = MaterialTheme.typography.bodyMedium.copy(color = TimeboundTextSecondary)
                        )
                        TextButton(onClick = { isSignup = !isSignup; errorMsg = null }) {
                            Text(
                                text = if (isSignup) "Sign In" else "Create Account",
                                style = MaterialTheme.typography.labelLarge.copy(color = TimeboundBlueDeep)
                            )
                        }
                    }
                }
            }
        }

        if (!isSignup && BuildConfig.DEBUG) {
            Spacer(modifier = Modifier.height(16.dp))
            val demoHint = when (role) {
                UserRole.DRIVER -> "Demo Driver: 9811223344 / Driver@123"
                UserRole.SELLER -> "Demo Seller: seller1@timebound.in / Seller@123"
                UserRole.SUPPLY_TEAM -> "Demo Supply: supply@timebound.in / Supply@123"
                UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.OWNER -> "Demo Admin: admin@timebound.in / Admin@123"
                else -> "Demo Customer: 9876543210 / Timebound@123"
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TimeboundSkyPill,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = demoHint,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TimeboundBlueDeep,
                        fontFamily = JetBrainsMono
                    ),
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}

@Composable
fun DriverOtpVerificationScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onVerified: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var mobile by remember { mutableStateOf("") }
    var otpSent by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var resendSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(resendSeconds) {
        if (resendSeconds > 0) {
            delay(1000)
            resendSeconds--
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("otp_back_btn")) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = TimeboundTextPrimary
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        TimeboundLogo(height = 38.dp)
        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Step 1: Mobile Verification",
            style = MaterialTheme.typography.labelLarge.copy(color = TimeboundBlueDeep)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (otpSent) "Enter 4-digit OTP" else "Verify your driver mobile number",
            style = MaterialTheme.typography.headlineMedium.copy(color = TimeboundTextPrimary)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (otpSent) "Enter the verification code for +91 $mobile"
            else "We will verify this mobile number before owner & vehicle KYC.",
            style = MaterialTheme.typography.bodyMedium.copy(color = TimeboundTextSecondary)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = TimeboundAmberBg,
            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = Color(0xFFB45309),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Development Mode: Default OTP is 1234. SMS gateway is disabled until DLT approval.",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF92400E))
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = TimeboundWhite,
            border = BorderStroke(1.dp, TimeboundBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = mobile,
                    onValueChange = {
                        mobile = it.filter(Char::isDigit).take(10)
                        errorMsg = null
                    },
                    label = { Text("10-Digit Mobile Number") },
                    prefix = { Text("+91  ", fontWeight = FontWeight.SemiBold) },
                    enabled = !otpSent,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("driver_otp_mobile_input")
                )

                if (otpSent) {
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = {
                            otpCode = it.filter(Char::isDigit).take(4)
                            errorMsg = null
                        },
                        label = { Text("4-Digit OTP (Dev: 1234)") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = JetBrainsMono,
                            letterSpacing = 10.sp,
                            textAlign = TextAlign.Center
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("driver_otp_code_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { otpSent = false; otpCode = ""; errorMsg = null }) {
                            Text("Change Number")
                        }
                        TextButton(
                            enabled = resendSeconds == 0,
                            onClick = {
                                scope.launch {
                                    viewModel.repository.otpProvider.requestOtp(mobile)
                                        .onSuccess {
                                            resendSeconds = 30
                                            errorMsg = null
                                            viewModel.showMessage(it)
                                        }
                                }
                            }
                        ) {
                            Text(if (resendSeconds > 0) "Resend in ${resendSeconds}s" else "Resend OTP")
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed)
                    )
                }

                Button(
                    onClick = {
                        scope.launch {
                            if (!otpSent) {
                                viewModel.repository.otpProvider.requestOtp(mobile)
                                    .onSuccess {
                                        otpSent = true
                                        resendSeconds = 30
                                        errorMsg = null
                                    }
                                    .onFailure { errorMsg = it.message }
                            } else {
                                viewModel.repository.otpProvider.verifyOtp(mobile, otpCode)
                                    .onSuccess {
                                        viewModel.repository.ensureOrGetDriverAccount(mobile)
                                            .onSuccess {
                                                viewModel.updateDriverDraft {
                                                    it.copy(mobileNumber = mobile, isMobileVerified = true)
                                                }
                                                onVerified()
                                            }
                                            .onFailure { errorMsg = it.message }
                                    }
                                    .onFailure { errorMsg = it.message }
                            }
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("driver_otp_continue_btn")
                ) {
                    Text(
                        text = if (otpSent) "Verify & Continue" else "Continue to OTP",
                        style = MaterialTheme.typography.labelLarge.copy(color = Color.White)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun GoogleAuthGateScreen(
    onSignedIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isChecking by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isChecking = false
                onSignedIn()
            },
            onUnauthenticated = {
                isChecking = false
            },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to TimeboundSkyTop,
                        0.38f to TimeboundSkyMid,
                        0.72f to TimeboundCanvas,
                        1.0f to TimeboundCanvas
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TimeboundLogo(height = 60.dp)
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Sign in to TIME BOUND",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = TimeboundBlueDeep,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Sync your trips, AI freight copilot, document analyses, and compliance checks securely across devices.",
                style = MaterialTheme.typography.bodyMedium.copy(color = TimeboundTextSecondary),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(28.dp))

            if (isChecking) {
                CircularProgressIndicator(
                    color = TimeboundBlue,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Checking session…",
                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = TimeboundWhite,
                    border = BorderStroke(1.dp, TimeboundBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GoogleSignInButton(
                            onAuthSuccess = {
                                errorMsg = null
                                onSignedIn()
                            },
                            onAuthError = { msg -> errorMsg = msg }
                        )
                        if (!errorMsg.isNullOrBlank()) {
                            Text(
                                text = errorMsg!!,
                                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed),
                                textAlign = TextAlign.Center
                            )
                        }
                        Text(
                            text = "Access Customer booking, Driver KYC registration, and Admin Console after signing in.",
                            style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

/**
 * Unified first screen for TIME BOUND:
 * - Sign In with Username / User ID / Mobile / Email + Password
 * - Create Account (Sign Up) with role choice
 * - Mobile Number + OTP instant access (dev OTP: 1234)
 * - Optional one-tap Google Sign-In for cloud sync & AI Copilot
 */
@Composable
fun FirstAuthScreen(
    viewModel: MainViewModel,
    onAuthenticated: (String) -> Unit,
    onGoogleSignedIn: () -> Unit
) {
    val scope = rememberCoroutineScope()
    // 0 = Sign In, 1 = Create Account, 2 = Mobile OTP
    var authTab by remember { mutableIntStateOf(0) }
    var selectedRole by remember { mutableStateOf(UserRole.CUSTOMER) }

    // Sign In fields
    var identifier by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var showLoginPassword by remember { mutableStateOf(false) }

    // Sign Up fields
    var fullName by remember { mutableStateOf("") }
    var signupMobile by remember { mutableStateOf("") }
    var signupEmail by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("") }
    var gstNumber by remember { mutableStateOf("") }
    var officialEmail by remember { mutableStateOf("") }
    var accountsEmail by remember { mutableStateOf("") }
    var signupPassword by remember { mutableStateOf("") }
    var showSignupPassword by remember { mutableStateOf(false) }

    // Mobile OTP fields
    var otpMobile by remember { mutableStateOf("") }
    var otpSent by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var resendSeconds by remember { mutableIntStateOf(0) }

    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    LaunchedEffect(resendSeconds) {
        if (resendSeconds > 0) {
            delay(1000)
            resendSeconds--
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to TimeboundSkyTop,
                        0.32f to TimeboundSkyMid,
                        0.60f to TimeboundCanvas,
                        1.0f to TimeboundCanvas
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                // Exact original TIME BOUND logo — never recreated in text or distorted
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = TimeboundWhite,
                    shadowElevation = 1.dp,
                    border = BorderStroke(1.dp, TimeboundBorder)
                ) {
                    TimeboundLogo(
                        height = 54.dp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Welcome back",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = TimeboundBlueDeep,
                        fontWeight = FontWeight.Bold
                    ),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Sign in, create an account, or continue with mobile OTP",
                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Main Auth Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = TimeboundWhite,
                    border = BorderStroke(1.dp, TimeboundBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 3-Mode Segmented Switcher
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = TimeboundCanvas,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(4.dp)) {
                                listOf("Sign In", "Sign Up", "Mobile OTP").forEachIndexed { idx, label ->
                                    val selected = authTab == idx
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(if (selected) TimeboundWhite else Color.Transparent)
                                            .clickable {
                                                authTab = idx
                                                errorMsg = null
                                            }
                                            .testTag("auth_tab_${label.lowercase().replace(" ", "_")}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = if (selected) TimeboundNavy else TimeboundTextSecondary,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedContent(targetState = authTab, label = "first_auth_mode") { mode ->
                            when (mode) {
                                0 -> {
                                    // SIGN IN: Username / ID / Mobile / Email + Password
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        OutlinedTextField(
                                            value = identifier,
                                            onValueChange = { identifier = it; errorMsg = null },
                                            label = { Text("Username, User ID, Mobile or Email") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = TimeboundBlue,
                                                unfocusedBorderColor = TimeboundBorder
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("first_login_identifier")
                                        )

                                        OutlinedTextField(
                                            value = loginPassword,
                                            onValueChange = { loginPassword = it; errorMsg = null },
                                            label = { Text("Password") },
                                            singleLine = true,
                                            visualTransformation = if (showLoginPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                IconButton(onClick = { showLoginPassword = !showLoginPassword }) {
                                                    Icon(
                                                        imageVector = if (showLoginPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = "Toggle password"
                                                    )
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = TimeboundBlue,
                                                unfocusedBorderColor = TimeboundBorder
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("first_login_password")
                                        )

                                        if (errorMsg != null) {
                                            Text(errorMsg!!, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed))
                                        }

                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    isBusy = true
                                                    errorMsg = null
                                                    viewModel.repository.login(identifier, loginPassword)
                                                        .onSuccess { user -> onAuthenticated(user.role) }
                                                        .onFailure { errorMsg = it.message ?: "Sign in failed." }
                                                    isBusy = false
                                                }
                                            },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(999.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("first_login_submit_btn")
                                        ) {
                                            if (isBusy) {
                                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                            } else {
                                                Text("Sign In", color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        if (BuildConfig.DEBUG) {
                                            // Quick demo account autofill chips for debug/preview testing
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                listOf(
                                                    Triple("Customer", "9876543210", "Timebound@123"),
                                                    Triple("Driver", "9811223344", "Driver@123"),
                                                    Triple("Seller", "seller1@timebound.in", "Seller@123"),
                                                    Triple("Admin", "admin@timebound.in", "Admin@123")
                                                ).forEach { (label, id, pass) ->
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = TimeboundSkyPill,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .clickable {
                                                                identifier = id
                                                                loginPassword = pass
                                                                errorMsg = null
                                                            }
                                                            .testTag("demo_chip_${label.lowercase()}")
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Text(
                                                                label,
                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                    color = TimeboundBlueDeep,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Text(
                                                text = "Tap Customer, Driver, Seller, or Admin above to auto-fill credentials.",
                                                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary),
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }

                                1 -> {
                                    // CREATE ACCOUNT / SIGN UP
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(UserRole.CUSTOMER to "Customer", UserRole.DRIVER to "Driver").forEach { (r, label) ->
                                                val active = selectedRole == r
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (active) TimeboundSkyPill else TimeboundCanvas,
                                                    border = BorderStroke(1.dp, if (active) TimeboundBlue else TimeboundBorder),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(46.dp)
                                                        .clickable { selectedRole = r }
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            label,
                                                            style = MaterialTheme.typography.labelLarge.copy(
                                                                color = if (active) TimeboundBlueDeep else TimeboundTextSecondary,
                                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        val firstMobileErr = if (signupMobile.isNotEmpty()) SecurityUtils.validateAuthenticMobile(signupMobile) else null
                                        val firstEmailErr = if (signupEmail.isNotEmpty()) SecurityUtils.validateAuthenticEmail(signupEmail, "Email / User ID") else null
                                        val firstCompanyErr = if (companyName.isNotEmpty()) SecurityUtils.validateCompanyName(companyName) else null
                                        val firstGstCheck = SecurityUtils.verifyGstNumber(gstNumber)
                                        val firstOfficialErr = if (officialEmail.isNotEmpty()) SecurityUtils.validateAuthenticEmail(officialEmail, "Official Mail ID") else null
                                        val firstAccountsErr = if (accountsEmail.isNotEmpty()) SecurityUtils.validateAuthenticEmail(accountsEmail, "Accounts Mail ID") else null
                                        val firstPwStrength = SecurityUtils.evaluatePasswordStrength(signupPassword)

                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = TimeboundSkyPill,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Rounded.Info, contentDescription = null, tint = TimeboundBlueDeep, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    "All fields require genuine details. GSTIN checksum & format are verified immediately; final GSTN & contact verification happens during onboarding.",
                                                    style = MaterialTheme.typography.labelSmall.copy(color = TimeboundBlueDeep)
                                                )
                                            }
                                        }

                                        OutlinedTextField(
                                            value = fullName,
                                            onValueChange = { fullName = it; errorMsg = null },
                                            label = { Text("Full Name / Username") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().testTag("first_signup_name")
                                        )
                                        OutlinedTextField(
                                            value = signupMobile,
                                            onValueChange = { signupMobile = it.filter(Char::isDigit).take(10); errorMsg = null },
                                            label = { Text("10-Digit Mobile Number") },
                                            prefix = { Text("+91 ", fontWeight = FontWeight.SemiBold) },
                                            isError = signupMobile.length == 10 && firstMobileErr != null,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().testTag("first_signup_mobile")
                                        )
                                        if (signupMobile.length == 10) {
                                            FieldAuthenticityStatus(
                                                error = firstMobileErr,
                                                successText = if (firstMobileErr == null) "Valid Indian mobile number" else null
                                            )
                                        }
                                        OutlinedTextField(
                                            value = signupEmail,
                                            onValueChange = { signupEmail = it; errorMsg = null },
                                            label = { Text("Email / User ID") },
                                            isError = firstEmailErr != null,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (signupEmail.isNotEmpty()) {
                                            FieldAuthenticityStatus(
                                                error = firstEmailErr,
                                                successText = if (firstEmailErr == null) "Valid email format" else null
                                            )
                                        }
                                        if (selectedRole == UserRole.CUSTOMER) {
                                            OutlinedTextField(
                                                value = companyName,
                                                onValueChange = { companyName = it; errorMsg = null },
                                                label = { Text("Company Name") },
                                                isError = firstCompanyErr != null,
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            if (companyName.isNotEmpty()) {
                                                FieldAuthenticityStatus(
                                                    error = firstCompanyErr,
                                                    successText = if (firstCompanyErr == null) "Valid company name" else null
                                                )
                                            }
                                            OutlinedTextField(
                                                value = gstNumber,
                                                onValueChange = { gstNumber = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(15); errorMsg = null },
                                                label = { Text("GST Registration No. (15 chars)") },
                                                placeholder = { Text("e.g. 07AABCT1234F1ZS") },
                                                isError = gstNumber.length == 15 && !firstGstCheck.isValid,
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.fillMaxWidth().testTag("first_signup_gst")
                                            )
                                            GstVerificationBadge(firstGstCheck)
                                            OutlinedTextField(
                                                value = officialEmail,
                                                onValueChange = { officialEmail = it; errorMsg = null },
                                                label = { Text("Official Mail ID") },
                                                isError = firstOfficialErr != null,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.fillMaxWidth().testTag("first_signup_official_email")
                                            )
                                            if (officialEmail.isNotEmpty()) {
                                                FieldAuthenticityStatus(
                                                    error = firstOfficialErr,
                                                    successText = if (firstOfficialErr == null) "Valid Official Mail ID format" else null
                                                )
                                            }
                                            OutlinedTextField(
                                                value = accountsEmail,
                                                onValueChange = { accountsEmail = it; errorMsg = null },
                                                label = { Text("Accounts Mail ID") },
                                                isError = firstAccountsErr != null,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.fillMaxWidth().testTag("first_signup_accounts_email")
                                            )
                                            if (accountsEmail.isNotEmpty()) {
                                                FieldAuthenticityStatus(
                                                    error = firstAccountsErr,
                                                    successText = if (firstAccountsErr == null) "Valid Accounts Mail ID format" else null
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = signupPassword,
                                            onValueChange = { signupPassword = it; errorMsg = null },
                                            label = { Text("Create Password (8+ chars)") },
                                            isError = signupPassword.isNotEmpty() && !firstPwStrength.isValid,
                                            singleLine = true,
                                            visualTransformation = if (showSignupPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                IconButton(onClick = { showSignupPassword = !showSignupPassword }) {
                                                    Icon(
                                                        imageVector = if (showSignupPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = "Toggle password"
                                                    )
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().testTag("first_signup_password")
                                        )
                                        if (signupPassword.isNotEmpty()) {
                                            PasswordStrengthMeter(firstPwStrength)
                                        }

                                        if (errorMsg != null) {
                                            Text(errorMsg!!, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed))
                                        }

                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    isBusy = true
                                                    errorMsg = null
                                                    viewModel.repository.registerUser(
                                                        fullName = fullName,
                                                        mobileNumber = signupMobile,
                                                        email = signupEmail,
                                                        password = signupPassword,
                                                        role = selectedRole,
                                                        companyName = companyName,
                                                        gstNumber = if (selectedRole == UserRole.CUSTOMER) gstNumber else "",
                                                        officialEmail = if (selectedRole == UserRole.CUSTOMER) officialEmail else null,
                                                        accountsEmail = if (selectedRole == UserRole.CUSTOMER) accountsEmail else null
                                                    ).onSuccess { user -> onAuthenticated(user.role) }
                                                        .onFailure { errorMsg = it.message ?: "Could not create account." }
                                                    isBusy = false
                                                }
                                            },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(999.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("first_signup_submit_btn")
                                        ) {
                                            if (isBusy) {
                                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                            } else {
                                                Text("Create Account", color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                else -> {
                                    // MOBILE NUMBER + OTP ACCESS
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = TimeboundAmberBg,
                                            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.Info, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    if (BuildConfig.DEBUG)
                                                        "Development OTP is 1234. Enter any 10-digit mobile number for instant access."
                                                    else
                                                        "SMS OTP delivery requires backend DLT SMS gateway configuration.",
                                                    style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF92400E))
                                                )
                                            }
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(UserRole.CUSTOMER to "Customer", UserRole.DRIVER to "Driver").forEach { (r, label) ->
                                                val active = selectedRole == r
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (active) TimeboundSkyPill else TimeboundCanvas,
                                                    border = BorderStroke(1.dp, if (active) TimeboundBlue else TimeboundBorder),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(46.dp)
                                                        .clickable { selectedRole = r }
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            label,
                                                            style = MaterialTheme.typography.labelLarge.copy(
                                                                color = if (active) TimeboundBlueDeep else TimeboundTextSecondary,
                                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        OutlinedTextField(
                                            value = otpMobile,
                                            onValueChange = {
                                                otpMobile = it.filter(Char::isDigit).take(10)
                                                errorMsg = null
                                            },
                                            enabled = !otpSent,
                                            label = { Text("10-Digit Mobile Number") },
                                            prefix = { Text("+91 ", fontWeight = FontWeight.SemiBold) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().testTag("first_otp_mobile")
                                        )

                                        if (otpSent) {
                                            OutlinedTextField(
                                                value = otpCode,
                                                onValueChange = {
                                                    otpCode = it.filter(Char::isDigit).take(4)
                                                    errorMsg = null
                                                },
                                                label = { Text("4-Digit OTP (1234)") },
                                                textStyle = MaterialTheme.typography.headlineSmall.copy(
                                                    fontFamily = JetBrainsMono,
                                                    letterSpacing = 10.sp,
                                                    textAlign = TextAlign.Center
                                                ),
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.fillMaxWidth().testTag("first_otp_code")
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                TextButton(onClick = { otpSent = false; otpCode = ""; errorMsg = null }) {
                                                    Text("Change Number")
                                                }
                                                TextButton(
                                                    enabled = resendSeconds == 0,
                                                    onClick = {
                                                        scope.launch {
                                                            viewModel.repository.otpProvider.requestOtp(otpMobile)
                                                                .onSuccess {
                                                                    resendSeconds = 30
                                                                    viewModel.showMessage(it)
                                                                }
                                                        }
                                                    }
                                                ) {
                                                    Text(if (resendSeconds > 0) "Resend in ${resendSeconds}s" else "Resend OTP")
                                                }
                                            }
                                        }

                                        if (errorMsg != null) {
                                            Text(errorMsg!!, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed))
                                        }

                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    isBusy = true
                                                    errorMsg = null
                                                    if (!otpSent) {
                                                        viewModel.repository.otpProvider.requestOtp(otpMobile)
                                                            .onSuccess {
                                                                otpSent = true
                                                                resendSeconds = 30
                                                            }
                                                            .onFailure { errorMsg = it.message }
                                                    } else {
                                                        viewModel.repository.otpProvider.verifyOtp(otpMobile, otpCode)
                                                            .onSuccess {
                                                                viewModel.repository.loginOrCreateWithOtp(otpMobile, selectedRole)
                                                                    .onSuccess { user -> onAuthenticated(user.role) }
                                                                    .onFailure { errorMsg = it.message }
                                                            }
                                                            .onFailure { errorMsg = it.message }
                                                    }
                                                    isBusy = false
                                                }
                                            },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(999.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("first_otp_submit_btn")
                                        ) {
                                            Text(
                                                if (otpSent) "Verify OTP & Continue" else "Send OTP",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Divider + Optional Google Sign-In for cloud sync & AI Copilot
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = TimeboundBorder)
                            Text(
                                "  OR  ",
                                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary)
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f), color = TimeboundBorder)
                        }

                        GoogleSignInButton(
                            label = "Continue with Google",
                            onAuthSuccess = {
                                errorMsg = null
                                onGoogleSignedIn()
                            },
                            onAuthError = { msg -> errorMsg = msg }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "TIME BOUND • Delivering in record time",
                    style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary)
                )
            }
        }
    }
}


