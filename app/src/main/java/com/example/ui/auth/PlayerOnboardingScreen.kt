package com.example.ui.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.ImageUtils
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun PlayerOnboardingScreen(
    isSaving: Boolean,
    errorMessage: String?,
    onSaveProfile: (
        fullName: String,
        username: String,
        mobileNumber: String,
        dateOfBirth: String,
        avatarKey: String,
        avatarData: String,
        gamingIds: Map<String, String>
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val currentUser = Firebase.auth.currentUser
    val defaultName = currentUser?.displayName ?: "Pro Challenger"
    val defaultHandle = (currentUser?.email?.substringBefore("@") ?: "player")
        .replace(Regex("[^a-zA-Z0-9_]"), "_")
        .take(20)

    var fullName by remember { mutableStateOf(defaultName) }
    var username by remember { mutableStateOf(defaultHandle) }
    var mobileNumber by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("2004-01-15") }
    var bgmiId by remember { mutableStateOf("") }
    var valorantId by remember { mutableStateOf("") }
    var freeFireId by remember { mutableStateOf("") }
    var avatarData by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            avatarData = ImageUtils.uriToCompressedBase64(context, uri, 360) ?: ""
        }
    }

    val decodedBitmap = remember(avatarData) { ImageUtils.decodeBase64ToImageBitmap(avatarData) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 560.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "PLAYER REGISTRATION",
                            style = MaterialTheme.typography.headlineLarge,
                            color = ElectricBlue
                        )
                        Text(
                            text = "Complete your FUTURES ESPORTS competitive profile",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onSignOut) {
                        Text("Switch Account")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Avatar Picker + Verified Email Badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianCard)
                        .padding(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .border(2.dp, ElectricBlue, CircleShape)
                            .clickable {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (decodedBitmap != null) {
                            Image(
                                bitmap = decodedBitmap,
                                contentDescription = "Selected avatar",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_avatar_cyber),
                                contentDescription = "Default cyber avatar",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(ElectricBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddAPhoto,
                                contentDescription = "Pick profile photo",
                                tint = ObsidianBlack,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentUser?.email ?: "Verified Account",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = LiveEmerald.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = LiveEmerald,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (currentUser?.isEmailVerified == true) "Email Verified" else "Google Authenticated",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LiveEmerald
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_fullname_input")
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Gamer Handle / Username * (3-30 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_username_input")
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = mobileNumber,
                        onValueChange = { mobileNumber = it },
                        label = { Text("Mobile Number") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dateOfBirth,
                        onValueChange = { dateOfBirth = it },
                        label = { Text("DOB (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "GAMING PROFILES (OPTIONAL NOW, EDITABLE LATER)",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricBlue
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = bgmiId,
                    onValueChange = { bgmiId = it },
                    label = { Text("BGMI Character ID / IGN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = freeFireId,
                    onValueChange = { freeFireId = it },
                    label = { Text("Free Fire Max UID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = valorantId,
                    onValueChange = { valorantId = it },
                    label = { Text("Valorant Riot ID (Name#TAG)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val displayError = localError ?: errorMessage
                if (displayError != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = {
                        val cleanName = fullName.trim()
                        val cleanUser = username.trim().replace(" ", "_")
                        if (cleanName.length < 2) {
                            localError = "Please enter your full name (min 2 characters)."
                            return@Button
                        }
                        if (cleanUser.length < 3) {
                            localError = "Username must be at least 3 characters."
                            return@Button
                        }
                        localError = null
                        val gameMap = buildMap {
                            if (bgmiId.isNotBlank()) put("BGMI", bgmiId.trim())
                            if (freeFireId.isNotBlank()) put("Free Fire Max", freeFireId.trim())
                            if (valorantId.isNotBlank()) put("Valorant", valorantId.trim())
                        }
                        onSaveProfile(
                            cleanName,
                            cleanUser,
                            mobileNumber.trim(),
                            dateOfBirth.trim(),
                            "avatar_cyber",
                            avatarData,
                            gameMap
                        )
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("complete_registration_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = ObsidianBlack,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = "ENTER FUTURES ESPORTS ARENA",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianBlack
                        )
                    }
                }
            }
        }
    }
}
