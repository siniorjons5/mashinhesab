package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.SaveRuleResult
import com.example.domain.model.RuleOperation
import com.example.domain.model.VoiceRule
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RuleEditorDialog(
    initialRule: VoiceRule?,
    onDismiss: () -> Unit,
    onSave: suspend (id: Long?, startWord: String, operation: RuleOperation, endWord: String) -> SaveRuleResult
) {
    var startWord by remember(initialRule) { mutableStateOf(initialRule?.startWord.orEmpty()) }
    var operation by remember(initialRule) { mutableStateOf(initialRule?.operation ?: RuleOperation.ADD) }
    var endWord by remember(initialRule) { mutableStateOf(initialRule?.endWord.orEmpty()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val emptyWordsError = stringResource(R.string.error_empty_words)
    val duplicateStartError = stringResource(R.string.error_duplicate_start_word)

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(
                    if (initialRule == null) R.string.add_rule else R.string.edit_rule
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = startWord,
                    onValueChange = {
                        startWord = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.rule_start_word)) },
                    placeholder = { Text(stringResource(R.string.rule_start_word_hint)) },
                    supportingText = { Text(stringResource(R.string.rule_multi_word_helper)) },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rule_start_word_input")
                )

                Column {
                    Text(
                        text = stringResource(R.string.rule_operation),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RuleOperation.entries.forEach { op ->
                            val selected = operation == op
                            FilterChip(
                                selected = selected,
                                onClick = { operation = op },
                                label = {
                                    Text("${op.persianName} (${op.symbol})")
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("rule_op_${op.name.lowercase()}")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = endWord,
                    onValueChange = {
                        endWord = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.rule_end_word)) },
                    placeholder = { Text(stringResource(R.string.rule_end_word_hint)) },
                    supportingText = { Text(stringResource(R.string.rule_multi_word_helper)) },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rule_end_word_input")
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = {
                    scope.launch {
                        isSaving = true
                        when (onSave(initialRule?.id, startWord, operation, endWord)) {
                            SaveRuleResult.Success -> onDismiss()
                            SaveRuleResult.EmptyWords -> errorMessage = emptyWordsError
                            SaveRuleResult.DuplicateStartWord -> errorMessage = duplicateStartError
                        }
                        isSaving = false
                    }
                },
                modifier = Modifier.testTag("save_rule_button")
            ) {
                Text(stringResource(R.string.save_rule))
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSaving,
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_rule_dialog_button")
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
