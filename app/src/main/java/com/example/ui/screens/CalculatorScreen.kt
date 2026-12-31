package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.parser.PersianNumberParser
import com.example.domain.statemachine.EnginePhase
import com.example.ui.theme.StatusCollectingAccent
import com.example.ui.theme.StatusCollectingContainerLight
import com.example.ui.theme.StatusCollectingContentLight
import com.example.ui.theme.StatusErrorAccent
import com.example.ui.theme.StatusErrorContainerLight
import com.example.ui.theme.StatusErrorContentLight
import com.example.ui.theme.StatusExecutedAccent
import com.example.ui.theme.StatusExecutedContainerLight
import com.example.ui.theme.StatusExecutedContentLight
import com.example.ui.theme.StatusIdleAccent
import com.example.ui.theme.StatusIdleContainerLight
import com.example.ui.theme.StatusIdleContentLight
import com.example.ui.viewmodel.CalculatorUiState
import com.example.ui.viewmodel.CalculatorViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalculatorScreen(
    uiState: CalculatorUiState,
    onRequestMicPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleTts: () -> Unit,
    onToggleSoundFeedback: () -> Unit,
    onCancelCollecting: () -> Unit,
    onClearResult: () -> Unit,
    onManualInputChanged: (String) -> Unit,
    onSubmitManualInput: () -> Unit,
    onQuickSampleClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val phase = uiState.engineState.phase

    val bezelColor by animateColorAsState(
        targetValue = when (phase) {
            EnginePhase.IDLE -> StatusIdleContainerLight
            EnginePhase.COLLECTING -> StatusCollectingContainerLight
            EnginePhase.EXECUTED -> StatusExecutedContainerLight
            EnginePhase.ERROR -> StatusErrorContainerLight
        },
        animationSpec = tween(durationMillis = 320),
        label = "bezelColor"
    )
    val contentColor by animateColorAsState(
        targetValue = when (phase) {
            EnginePhase.IDLE -> StatusIdleContentLight
            EnginePhase.COLLECTING -> StatusCollectingContentLight
            EnginePhase.EXECUTED -> StatusExecutedContentLight
            EnginePhase.ERROR -> StatusErrorContentLight
        },
        animationSpec = tween(durationMillis = 320),
        label = "contentColor"
    )
    val accentColor by animateColorAsState(
        targetValue = when (phase) {
            EnginePhase.IDLE -> StatusIdleAccent
            EnginePhase.COLLECTING -> StatusCollectingAccent
            EnginePhase.EXECUTED -> StatusExecutedAccent
            EnginePhase.ERROR -> StatusErrorAccent
        },
        animationSpec = tween(durationMillis = 320),
        label = "accentColor"
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Real-Calculator Body: Display Screen + Vertical Arithmetic Tape + Microphone Deck
            RealCalculatorChassis(
                uiState = uiState,
                bezelColor = bezelColor,
                contentColor = contentColor,
                accentColor = accentColor,
                onRequestMicPermission = onRequestMicPermission,
                onOpenAppSettings = onOpenAppSettings,
                onToggleMic = onToggleMic,
                onToggleTts = onToggleTts,
                onToggleSoundFeedback = onToggleSoundFeedback,
                onCancelCollecting = onCancelCollecting,
                onClearResult = onClearResult
            )

            // Status banner for timeouts or quick feedback
            AnimatedVisibility(
                visible = uiState.statusBannerMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.statusBannerMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Active rules quick reference
            if (uiState.rules.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    uiState.rules.forEach { rule ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "«${rule.startWord}» ${rule.operation.symbol} «${rule.endWord}»",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Manual Parser & Rule Tester
            ManualTesterCard(
                manualInput = uiState.manualTestInput,
                onManualInputChanged = onManualInputChanged,
                onSubmitManualInput = onSubmitManualInput,
                onQuickSampleClick = onQuickSampleClick
            )

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun RealCalculatorChassis(
    uiState: CalculatorUiState,
    bezelColor: Color,
    contentColor: Color,
    accentColor: Color,
    onRequestMicPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleTts: () -> Unit,
    onToggleSoundFeedback: () -> Unit,
    onCancelCollecting: () -> Unit,
    onClearResult: () -> Unit
) {
    val phase = uiState.engineState.phase
    val activeRule = uiState.engineState.activeRule
    val lastCalculation = uiState.engineState.lastCalculation

    val displayedNumbers = when {
        phase == EnginePhase.COLLECTING -> uiState.engineState.collectedNumbers
        lastCalculation != null -> lastCalculation.operands
        else -> emptyList()
    }
    val operatorSymbol = when {
        phase == EnginePhase.COLLECTING -> activeRule?.operation?.symbol ?: "+"
        lastCalculation != null -> lastCalculation.rule.operation.symbol
        else -> "+"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("status_hero_card"),
        shape = RoundedCornerShape(30.dp),
        colors = CardDefaults.cardColors(containerColor = bezelColor),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            bezelColor,
                            Color(0xFF0B1220)
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Status Bezel Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (phase) {
                                EnginePhase.IDLE -> Icons.Rounded.Hearing
                                EnginePhase.COLLECTING -> Icons.Rounded.GraphicEq
                                EnginePhase.EXECUTED -> Icons.Rounded.CheckCircle
                                EnginePhase.ERROR -> Icons.Rounded.ErrorOutline
                            },
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column {
                        Text(
                            text = when (phase) {
                                EnginePhase.IDLE -> stringResource(R.string.state_idle_title)
                                EnginePhase.COLLECTING -> stringResource(R.string.state_collecting_title)
                                EnginePhase.EXECUTED -> stringResource(R.string.state_executed_title)
                                EnginePhase.ERROR -> "خطا در محاسبه"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = contentColor
                        )
                        Text(
                            text = when (phase) {
                                EnginePhase.IDLE -> stringResource(R.string.state_idle_subtitle)
                                EnginePhase.COLLECTING -> stringResource(
                                    R.string.state_collecting_subtitle,
                                    activeRule?.endWord.orEmpty()
                                )
                                EnginePhase.EXECUTED, EnginePhase.ERROR ->
                                    stringResource(R.string.state_executed_subtitle)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor.copy(alpha = 0.78f)
                        )
                    }
                }

                if (phase == EnginePhase.COLLECTING && activeRule != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accentColor.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = "${activeRule.operation.persianName} (${activeRule.operation.symbol})",
                            style = MaterialTheme.typography.labelLarge,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // 15s Timeout Bar while COLLECTING
            if (phase == EnginePhase.COLLECTING) {
                val progress by animateFloatAsState(
                    targetValue = (uiState.timeoutRemainingSeconds.toFloat() /
                        CalculatorViewModel.INACTIVITY_TIMEOUT_SECONDS.toFloat()).coerceIn(0f, 1f),
                    animationSpec = spring(),
                    label = "timeoutProgress"
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(
                                R.string.timeout_remaining,
                                uiState.timeoutRemainingSeconds
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = contentColor.copy(alpha = 0.8f)
                        )
                        Text(
                            text = "برای پایان بگویید: «${activeRule?.endWord.orEmpty()}»",
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        color = accentColor,
                        trackColor = contentColor.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }

            // REAL CALCULATOR OLED / PAPER-TAPE DISPLAY
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF070D17),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 190.dp)
                    .testTag("collected_numbers_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Vertical Arithmetic Column (Numbers stacked vertically with math sign between them)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (displayedNumbers.isEmpty() && lastCalculation == null) {
                                // Empty calculator display -> classic "0"
                                Text(
                                    text = "0",
                                    style = TextStyle(
                                        fontFamily = MaterialTheme.typography.displayLarge.fontFamily,
                                        fontSize = 48.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = contentColor.copy(alpha = 0.9f),
                                        textDirection = TextDirection.Ltr
                                    ),
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                displayedNumbers.forEachIndexed { index, value ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Operator column on left side of each operand after the first
                                        Text(
                                            text = if (index == 0) "" else operatorSymbol,
                                            style = TextStyle(
                                                fontFamily = MaterialTheme.typography.headlineMedium.fontFamily,
                                                fontSize = 26.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = accentColor
                                            ),
                                            modifier = Modifier.width(34.dp),
                                            textAlign = TextAlign.Center
                                        )

                                        Text(
                                            text = PersianNumberParser.formatNumber(value),
                                            style = TextStyle(
                                                fontFamily = MaterialTheme.typography.headlineMedium.fontFamily,
                                                fontSize = if (phase == EnginePhase.COLLECTING) 28.sp else 23.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (phase == EnginePhase.COLLECTING)
                                                    contentColor
                                                else contentColor.copy(alpha = 0.82f),
                                                textDirection = TextDirection.Ltr
                                            ),
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                // While collecting, show pending operator row for the next spoken number
                                if (phase == EnginePhase.COLLECTING && displayedNumbers.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = operatorSymbol,
                                            style = TextStyle(
                                                fontFamily = MaterialTheme.typography.headlineMedium.fontFamily,
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = accentColor.copy(alpha = 0.7f)
                                            ),
                                            modifier = Modifier.width(34.dp),
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "...",
                                            style = TextStyle(
                                                fontFamily = MaterialTheme.typography.headlineMedium.fontFamily,
                                                fontSize = 24.sp,
                                                color = contentColor.copy(alpha = 0.4f)
                                            ),
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                // Horizontal calculator sum line + final result when executed
                                if (phase != EnginePhase.COLLECTING && lastCalculation != null) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        thickness = 1.5.dp,
                                        color = accentColor.copy(alpha = 0.65f)
                                    )

                                    if (lastCalculation.errorMessage != null) {
                                        Text(
                                            text = lastCalculation.errorMessage,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = StatusErrorAccent,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else if (lastCalculation.result != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "=",
                                                style = TextStyle(
                                                    fontFamily = MaterialTheme.typography.displaySmall.fontFamily,
                                                    fontSize = 30.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accentColor
                                                ),
                                                modifier = Modifier.width(34.dp),
                                                textAlign = TextAlign.Center
                                            )

                                            AnimatedContent(
                                                targetState = PersianNumberParser.formatNumber(lastCalculation.result),
                                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                                label = "finalResultNumber",
                                                modifier = Modifier.weight(1f)
                                            ) { formattedResult ->
                                                Text(
                                                    text = formattedResult,
                                                    style = TextStyle(
                                                        fontFamily = MaterialTheme.typography.displayLarge.fontFamily,
                                                        fontSize = 38.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = accentColor,
                                                        textDirection = TextDirection.Ltr
                                                    ),
                                                    textAlign = TextAlign.End,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("final_result_text")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Live Speech Transcript ticker inside display footer
                    val liveText = when {
                        uiState.speechStatus.partialTranscript.isNotBlank() ->
                            uiState.speechStatus.partialTranscript
                        uiState.lastFinalTranscript.isNotBlank() ->
                            uiState.lastFinalTranscript
                        else -> stringResource(R.string.live_transcript_empty)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.06f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = if (uiState.speechStatus.partialTranscript.isNotBlank())
                                    accentColor else contentColor.copy(alpha = 0.55f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = liveText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (uiState.speechStatus.partialTranscript.isNotBlank())
                                    accentColor else contentColor.copy(alpha = 0.78f),
                                maxLines = 2,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("live_transcript_text")
                            )
                        }
                    }
                }
            }

            // CALCULATOR DECK: Permission prompt OR Big Tactile Microphone + Clear + Audio Toggles
            if (!uiState.hasMicPermission) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.mic_permission_rationale),
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor.copy(alpha = 0.9f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onRequestMicPermission,
                                modifier = Modifier.testTag("grant_mic_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.grant_mic_permission))
                            }
                            OutlinedButton(
                                onClick = onOpenAppSettings,
                                modifier = Modifier.testTag("open_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.open_app_settings),
                                    color = contentColor
                                )
                            }
                        }
                    }
                }
            } else {
                CalculatorDeckControls(
                    uiState = uiState,
                    accentColor = accentColor,
                    contentColor = contentColor,
                    onToggleMic = onToggleMic,
                    onToggleTts = onToggleTts,
                    onToggleSoundFeedback = onToggleSoundFeedback,
                    onCancelCollecting = onCancelCollecting,
                    onClearResult = onClearResult
                )
            }

            uiState.speechStatus.statusNote?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = accentColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun CalculatorDeckControls(
    uiState: CalculatorUiState,
    accentColor: Color,
    contentColor: Color,
    onToggleMic: () -> Unit,
    onToggleTts: () -> Unit,
    onToggleSoundFeedback: () -> Unit,
    onCancelCollecting: () -> Unit,
    onClearResult: () -> Unit
) {
    val phase = uiState.engineState.phase
    val isListening = uiState.speechStatus.isListening && uiState.isMicUserEnabled

    val infiniteTransition = rememberInfiniteTransition(label = "micDeckPulse")
    val idleBreath by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idleBreath"
    )
    val micScale = if (isListening) {
        (idleBreath + uiState.speechStatus.rmsLevel * 0.16f).coerceAtMost(1.24f)
    } else {
        1f
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left deck key: TTS toggle
        CalculatorRoundKey(
            icon = if (uiState.isTtsEnabled) Icons.AutoMirrored.Rounded.VolumeUp
            else Icons.AutoMirrored.Rounded.VolumeOff,
            label = "گوینده",
            active = uiState.isTtsEnabled,
            accentColor = accentColor,
            contentColor = contentColor,
            onClick = onToggleTts,
            modifier = Modifier.testTag("toggle_tts_chip")
        )

        // Sound beep key
        CalculatorRoundKey(
            icon = if (uiState.isSoundFeedbackEnabled) Icons.Rounded.NotificationsActive
            else Icons.Rounded.NotificationsOff,
            label = "بوق",
            active = uiState.isSoundFeedbackEnabled,
            accentColor = accentColor,
            contentColor = contentColor,
            onClick = onToggleSoundFeedback,
            modifier = Modifier.testTag("toggle_sound_chip")
        )

        // Center Hero Microphone Key
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center
            ) {
                if (isListening) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .scale(micScale)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.22f))
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (uiState.isMicUserEnabled) accentColor else Color(0xFF334155),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleMic)
                        .testTag("toggle_mic_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (uiState.isMicUserEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = stringResource(
                                if (uiState.isMicUserEnabled) R.string.toggle_mic_stop
                                else R.string.toggle_mic_start
                            ),
                            tint = if (uiState.isMicUserEnabled) Color(0xFF06121A) else Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }
            Text(
                text = if (uiState.isMicUserEnabled) "در حال شنیدن" else "میکروفون خاموش",
                style = MaterialTheme.typography.labelMedium,
                color = if (uiState.isMicUserEnabled) accentColor else contentColor.copy(alpha = 0.65f),
                fontWeight = FontWeight.SemiBold
            )
        }

        // Right deck key: Cancel or Clear ("C")
        val canClearOrCancel = phase == EnginePhase.COLLECTING || uiState.engineState.lastCalculation != null
        CalculatorRoundKey(
            icon = if (phase == EnginePhase.COLLECTING) Icons.Rounded.Close else Icons.Rounded.Backspace,
            label = if (phase == EnginePhase.COLLECTING) "لغو" else "پاک",
            active = canClearOrCancel,
            accentColor = StatusErrorAccent,
            contentColor = contentColor,
            enabled = canClearOrCancel,
            onClick = {
                if (phase == EnginePhase.COLLECTING) onCancelCollecting() else onClearResult()
            },
            modifier = Modifier.testTag(
                if (phase == EnginePhase.COLLECTING) "cancel_collecting_button" else "clear_result_button"
            )
        )
    }
}

@Composable
private fun CalculatorRoundKey(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    accentColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = if (active && enabled) accentColor.copy(alpha = 0.18f)
            else Color.White.copy(alpha = 0.08f),
            border = BorderStroke(
                width = 1.dp,
                color = if (active && enabled) accentColor.copy(alpha = 0.5f)
                else Color.White.copy(alpha = 0.14f)
            ),
            modifier = modifier
                .size(50.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled, onClick = onClick)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = when {
                        !enabled -> contentColor.copy(alpha = 0.3f)
                        active -> accentColor
                        else -> contentColor.copy(alpha = 0.68f)
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) contentColor.copy(alpha = 0.78f) else contentColor.copy(alpha = 0.35f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualTesterCard(
    manualInput: String,
    onManualInputChanged: (String) -> Unit,
    onSubmitManualInput: () -> Unit,
    onQuickSampleClick: (String) -> Unit
) {
    val quickSamples = listOf(
        "جمع",
        "۵۲۰ هزار",
        "پانصد و بیست هزار",
        "دو میلیون و سیصد هزار",
        "صد و پنجاه"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.manual_test_label),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = manualInput,
                    onValueChange = onManualInputChanged,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.manual_test_hint),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSubmitManualInput() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_test_input")
                )

                Button(
                    onClick = onSubmitManualInput,
                    enabled = manualInput.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("manual_test_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.manual_test_send),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickSamples.forEach { sample ->
                    AssistChip(
                        onClick = { onQuickSampleClick(sample) },
                        label = { Text(sample) },
                        modifier = Modifier.testTag("quick_sample_${sample.hashCode()}")
                    )
                }
            }
        }
    }
}
