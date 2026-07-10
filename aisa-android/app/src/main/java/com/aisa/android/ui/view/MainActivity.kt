package com.aisa.android.ui.view

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.aisa.android.data.repository.InterviewRepositoryImpl
import com.aisa.android.domain.usecase.SendVoiceQueryUseCase
import com.aisa.android.ui.theme.AisaTheme
import com.aisa.android.ui.theme.CosmicBgEnd
import com.aisa.android.ui.theme.CosmicBgStart
import com.aisa.android.ui.theme.CyberGreen
import com.aisa.android.ui.theme.CyberPurple
import com.aisa.android.ui.theme.CyberTeal
import com.aisa.android.ui.theme.GlassWhite
import com.aisa.android.ui.theme.GlassWhiteBorder
import com.aisa.android.ui.theme.TextMuted
import com.aisa.android.ui.theme.TextPrimary
import com.aisa.android.ui.theme.TextSecondary
import com.aisa.android.ui.viewmodel.InterviewViewModel
import com.aisa.android.ui.viewmodel.InterviewViewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: InterviewViewModel by viewModels {
        val repository = InterviewRepositoryImpl()
        val useCase = SendVoiceQueryUseCase(repository)
        InterviewViewModelFactory(useCase, applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AisaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: InterviewViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    
    // LazyColumn state for auto-scroll
    val logListState = rememberLazyListState()
    LaunchedEffect(uiState.logs.size) {
        if (uiState.logs.isNotEmpty()) {
            logListState.animateScrollToItem(uiState.logs.size - 1)
        }
    }

    // Permission launcher
    val permissionsToRequest = remember {
        val list = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        list.toTypedArray()
    }

    var permissionsGranted by remember {
        mutableStateOf(
            permissionsToRequest.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionsGranted = results.values.all { it }
        if (!permissionsGranted) {
            Toast.makeText(context, "Se necesitan permisos de Audio y Notificación para capturar en segundo plano.", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        if (!permissionsGranted) {
            launcher.launch(permissionsToRequest)
        }
    }

    // Pulsating animation for status dot
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(CosmicBgStart, CosmicBgEnd)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "AISA",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp
                        ),
                        color = CyberTeal
                    )
                    Text(
                        text = "Perimeter Ear client",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                // Status Indicator Badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(GlassWhite, RoundedCornerShape(12.dp))
                        .border(1.dp, GlassWhiteBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(if (uiState.isRecording) dotAlpha else 1.0f)
                            .clip(CircleShape)
                            .background(if (uiState.isRecording) CyberGreen else Color.Red)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (uiState.isRecording) "CAPTURING" else "STOPPED",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }
            }

            // Connection Setup Card
            Card(
                colors = CardDefaults.cardColors(containerColor = GlassWhite),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassWhiteBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Ajustes de Conexión",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )

                    OutlinedTextField(
                        value = uiState.hostUrl,
                        onValueChange = { viewModel.updateHostUrl(it) },
                        label = { Text("URL del Orquestador", color = TextSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberTeal,
                            unfocusedBorderColor = GlassWhiteBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = uiState.sessionId,
                        onValueChange = { viewModel.updateSessionId(it) },
                        label = { Text("ID de Sesión (Interview ID)", color = TextSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberTeal,
                            unfocusedBorderColor = GlassWhiteBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Audio Capture Controls Card
            Card(
                colors = CardDefaults.cardColors(containerColor = GlassWhite),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassWhiteBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Speech-To-Text Local",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )

                        Text(
                            text = uiState.sttStatus,
                            style = MaterialTheme.typography.bodyLarge.copy(color = CyberTeal)
                        )
                    }

                    // Progress indicators
                    if (uiState.isDownloading) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LinearProgressIndicator(
                                progress = uiState.downloadProgress,
                                modifier = Modifier.fillMaxWidth(),
                                color = CyberTeal,
                                trackColor = GlassWhiteBorder
                            )
                            Text(
                                text = "Descargando modelo acústico inglés (~40MB)...",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }

                    if (uiState.downloadProgress < 1.0f && !uiState.isDownloading) {
                        Button(
                            onClick = { viewModel.downloadModel() },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberPurple),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Descargar Modelo Acústico EN", color = TextPrimary)
                        }
                    } else {
                        // Action buttons
                        Button(
                            onClick = {
                                if (permissionsGranted) {
                                    viewModel.toggleRecording()
                                } else {
                                    launcher.launch(permissionsToRequest)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.isRecording) Color.Red else CyberTeal
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text(
                                text = if (uiState.isRecording) "Detener Captura" else "Comenzar Captura",
                                color = if (uiState.isRecording) Color.White else CosmicBgStart,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            // Real-Time Transcript & Suggested Responses
            Card(
                colors = CardDefaults.cardColors(containerColor = GlassWhite),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassWhiteBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Question text
                    item {
                        Column {
                            Text(
                                text = "PREGUNTA (Inglés)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = CyberTeal
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            
                            val displayQuestion = when {
                                uiState.partialQuestion.isNotEmpty() -> uiState.partialQuestion
                                uiState.finalQuestion.isNotEmpty() -> uiState.finalQuestion
                                else -> "Pregunta escuchada en inglés..."
                            }
                            
                            val isPlaceholder = uiState.partialQuestion.isEmpty() && uiState.finalQuestion.isEmpty()

                            Text(
                                text = displayQuestion,
                                fontSize = 18.sp,
                                fontWeight = if (isPlaceholder) FontWeight.Normal else FontWeight.Medium,
                                color = if (isPlaceholder) TextMuted else TextPrimary,
                                fontStyle = if (isPlaceholder || uiState.partialQuestion.isNotEmpty()) FontStyle.Italic else FontStyle.Normal
                            )
                        }
                    }

                    // Translation text
                    item {
                        Column {
                            Text(
                                text = "TRADUCCIÓN (Español)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = CyberPurple
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = uiState.translation.ifEmpty { "Traducción al español..." },
                                fontSize = 18.sp,
                                color = if (uiState.translation.isEmpty()) TextMuted else TextPrimary
                            )
                        }
                    }

                    // Suggested Response text
                    item {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "RESPUESTA SUGERIDA (Inglés)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CyberGreen
                                )
                                if (uiState.isStreaming) {
                                    Text(
                                        text = "Generando...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberGreen
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF06030A), RoundedCornerShape(8.dp))
                                    .border(1.dp, if (uiState.isStreaming) CyberGreen else GlassWhiteBorder, RoundedCornerShape(8.dp))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = uiState.suggestedAnswer.ifEmpty { "Suggested response tokens stream..." },
                                    fontSize = 15.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (uiState.suggestedAnswer.isEmpty()) TextMuted else TextPrimary,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            // Error Display
            AnimatedVisibility(visible = uiState.error != null) {
                uiState.error?.let { err ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0x33FF0000)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.Red),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.addLog("Error cerrado.") }
                    ) {
                        Text(
                            text = err,
                            color = Color.White,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }

            // Collapsable/Terminal Logs section
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF030105)),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassWhiteBorder),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(
                        text = "TERMINAL LOGS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyColumn(
                        state = logListState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(uiState.logs) { log ->
                            Text(
                                text = "> $log",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = CyberGreen,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}
