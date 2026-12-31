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
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

    val heroContainerColor by animateColorAsState(
        targetValue = when (phase) {
            EnginePhase.IDLE -> StatusIdleContainerLight
            EnginePhase.COLLECTING -> StatusCollectingContainerLight
            EnginePhase.EXECUTED -> StatusExecutedContainerLight
            EnginePhase.ERROR -> StatusErrorContainerLight
        },
        animationSpec = tween(durationMillis = 320),
        label = "heroContainerColor"
    )
    val heroContentColor by animateColorAsState(
        targetValue = when (phase) {
            EnginePhase.IDLE -> StatusIdleContentLight
            EnginePhase.COLLECTING -> StatusCollectingContentLight
            EnginePhase.EXECUTED -> StatusExecutedContentLight
            EnginePhase.ERROR -> StatusErrorContentLight
        },
        animationSpec = tween(durationMillis = 320),
        label = "heroContentColor"
    )
    val heroAccentColor by animateColorAsState(
        targetValue = when (phase) {
            EnginePhase.IDLE -> StatusIdleAccent
            EnginePhase.COLLECTING -> StatusCollectingAccent
            EnginePhase.EXECUTED -> StatusExecutedAccent
            EnginePhase.ERROR -> StatusErrorAccent
        },
        animationSpec = tween(durationMillis = 320),
        label = "heroAccentColor"
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Status & Result Hero Card (with unmistakable color shift per state)
            StatusHeroCard(
                uiState = uiState,
                containerColor = heroContainerColor,
                contentColor = heroContentColor,
                accentColor = heroAccentColor,
                onCancelCollecting = onCancelCollecting,
                onClearResult = onClearResult
            )

            // Optional status banner (e.g. timeout or rule activated)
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

            // 2. Collected Numbers Strip (visible when collecting or when operands exist)
            if (phase == EnginePhase.COLLECTING || uiState.engineState.collectedNumbers.isNotEmpty()) {
                CollectedNumbersCard(uiState = uiState)
            }

            // 3. Available Rules Quick Reference Strip
            if (uiState.rules.isNotEmpty() && phase != EnginePhase.COLLECTING) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "قوانین فعال برای شروع گفتار:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uiState.rules.forEach { rule ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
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
            }

            // 4. Microphone Permission & Live Transcript Card
            MicAndTranscriptCard(
                uiState = uiState,
                onRequestMicPermission = onRequestMicPermission,
                onOpenAppSettings = onOpenAppSettings,
                onToggleMic = onToggleMic,
                onToggleTts = onToggleTts,
                onToggleSoundFeedback = onToggleSoundFeedback
            )

            // 5. Manual Parser & Rule Tester Card
            ManualTesterCard(
                manualInput = uiState.manualTestInput,
                onManualInputChanged = onManualInputChanged,
                onSubmitManualInput = onSubmitManualInput,
                onQuickSampleClick = onQuickSampleClick
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun StatusHeroCard(
    uiState: CalculatorUiState,
    containerColor: Color,
    contentColor: Color,
    accentColor: Color,
    onCancelCollecting: () -> Unit,
    onClearResult: () -> Unit
) {
    val phase = uiState.engineState.phase
    val activeRule = uiState.engineState.activeRule
    val lastCalculation = uiState.engineState.lastCalculation

    val infiniteTransition = rememberInfiniteTransition(label = "micPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("status_hero_card"),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            containerColor,
                            containerColor.copy(alpha = 0.85f)
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .scale(if (phase == EnginePhase.COLLECTING) pulseScale else 1f)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.22f)),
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
                                modifier = Modifier.size(22.dp)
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
                                color = contentColor.copy(alpha = 0.8f)
                            )
                        }
                    }

                    if (phase == EnginePhase.COLLECTING) {
                        FilledTonalButton(
                            onClick = onCancelCollecting,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.White.copy(alpha = 0.16f),
                                contentColor = contentColor
                            ),
                            modifier = Modifier.testTag("cancel_collecting_button")
                        ) {
                            Text(stringResource(R.string.cancel_collecting))
                        }
                    } else if (lastCalculation != null) {
                        IconButton(
                            onClick = onClearResult,
                            modifier = Modifier.testTag("clear_result_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = stringResource(R.string.clear_session),
                                tint = contentColor.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                // Active rule badge & 15s timeout progress when COLLECTING
                if (phase == EnginePhase.COLLECTING && activeRule != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accentColor.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.active_rule_badge,
                                activeRule.startWord,
                                "${activeRule.operation.persianName} ${activeRule.operation.symbol}"
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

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
                                color = contentColor.copy(alpha = 0.85f)
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = accentColor,
                            trackColor = contentColor.copy(alpha = 0.2f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }
                }

                // Prominent Final Result Display
                if (phase != EnginePhase.COLLECTING && lastCalculation != null) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Black.copy(alpha = 0.22f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.final_result_label) +
                                    " (${lastCalculation.rule.operation.persianName})",
                                style = MaterialTheme.typography.labelLarge,
                                color = accentColor
                            )

                            if (lastCalculation.errorMessage != null) {
                                Text(
                                    text = lastCalculation.errorMessage,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = contentColor,
                                    fontWeight = FontWeight.Bold
                                )
                            } else if (lastCalculation.result != null) {
                                AnimatedContent(
                                    targetState = PersianNumberParser.formatNumber(lastCalculation.result),
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "finalResultNumber"
                                ) { formattedResult ->
                                    Text(
                                        text = formattedResult,
                                        style = TextStyle(
                                            fontFamily = MaterialTheme.typography.displayLarge.fontFamily,
                                            fontSize = 40.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = contentColor,
                                            textDirection = TextDirection.Ltr
                                        ),
                                        modifier = Modifier.testTag("final_result_text")
                                    )
                                }

                                if (lastCalculation.operands.isNotEmpty()) {
                                    val equation = lastCalculation.operands.joinToString(
                                        separator = " ${lastCalculation.rule.operation.symbol} "
                                    ) { PersianNumberParser.formatNumber(it) }
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = equation,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = contentColor.copy(alpha = 0.78f)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollectedNumbersCard(uiState: CalculatorUiState) {
    val numbers = uiState.engineState.collectedNumbers
    val opSymbol = uiState.engineState.activeRule?.operation?.symbol ?: "+"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("collected_numbers_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Calculate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.collected_numbers_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${numbers.size} عدد",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (numbers.isEmpty()) {
                Text(
                    text = stringResource(R.string.collected_numbers_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        numbers.forEachIndexed { idx, value ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = PersianNumberParser.formatNumber(value),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            textDirection = TextDirection.Ltr
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                if (idx < numbers.lastIndex) {
                                    Text(
                                        text = opSymbol,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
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

@Composable
private fun MicAndTranscriptCard(
    uiState: CalculatorUiState,
    onRequestMicPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleTts: () -> Unit,
    onToggleSoundFeedback: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!uiState.hasMicPermission) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MicOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.mic_permission_required),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.mic_permission_rationale),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.open_app_settings))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        val isListening = uiState.speechStatus.isListening
                        val micScale = if (isListening) 1f + (uiState.speechStatus.rmsLevel * 0.25f) else 1f
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .scale(micScale)
                                .clip(CircleShape)
                                .background(
                                    if (isListening) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                                contentDescription = null,
                                tint = if (isListening) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(
                                    if (uiState.isMicUserEnabled) R.string.mic_listening_on
                                    else R.string.mic_listening_off
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            uiState.speechStatus.statusNote?.let { note ->
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onToggleMic,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.isMicUserEnabled)
                                MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.primary,
                            contentColor = if (uiState.isMicUserEnabled)
                                MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("toggle_mic_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isMicUserEnabled) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            stringResource(
                                if (uiState.isMicUserEnabled) R.string.toggle_mic_stop
                                else R.string.toggle_mic_start
                            )
                        )
                    }
                }
            }

            // TTS & Sound feedback toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.isTtsEnabled,
                    onClick = onToggleTts,
                    leadingIcon = {
                        Icon(
                            imageVector = if (uiState.isTtsEnabled) Icons.AutoMirrored.Rounded.VolumeUp
                            else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text(stringResource(R.string.tts_toggle_label)) },
                    modifier = Modifier.testTag("toggle_tts_chip")
                )

                FilterChip(
                    selected = uiState.isSoundFeedbackEnabled,
                    onClick = onToggleSoundFeedback,
                    leadingIcon = {
                        Icon(
                            imageVector = if (uiState.isSoundFeedbackEnabled) Icons.Rounded.NotificationsActive
                            else Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text(stringResource(R.string.sound_feedback_label)) },
                    modifier = Modifier.testTag("toggle_sound_chip")
                )
            }

            // Live Transcript box
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.live_transcript_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val liveText = when {
                        uiState.speechStatus.partialTranscript.isNotBlank() ->
                            uiState.speechStatus.partialTranscript
                        uiState.lastFinalTranscript.isNotBlank() ->
                            uiState.lastFinalTranscript
                        else -> stringResource(R.string.live_transcript_empty)
                    }

                    Text(
                        text = liveText,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (uiState.speechStatus.partialTranscript.isNotBlank() ||
                            uiState.lastFinalTranscript.isNotBlank()
                        ) FontWeight.Medium else FontWeight.Normal,
                        color = if (uiState.speechStatus.partialTranscript.isNotBlank())
                            MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("live_transcript_text")
                    )

                    if (uiState.lastNormalizedTranscript.isNotBlank()) {
                        val parsedSummary = if (uiState.lastParsedNumbers.isNotEmpty()) {
                            " | اعداد استخراج‌شده: " + uiState.lastParsedNumbers.joinToString("، ") {
                                PersianNumberParser.formatNumber(it)
                            }
                        } else ""
                        Text(
                            text = "نرمال‌شده: ${uiState.lastNormalizedTranscript}$parsedSummary",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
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
                .padding(16.dp),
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
