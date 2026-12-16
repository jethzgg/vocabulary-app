package com.group10.vocabulary.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.group10.vocabulary.BuildConfig
import com.group10.vocabulary.time.DebugOffsetClockProvider
import java.time.LocalDate
import kotlinx.coroutines.launch

/**
 * Debug-only banner showing the effective simulated date and exposing the Demo Clock control.
 * Renders nothing in Release builds ([BuildConfig.DEBUG] == false).
 */
@Composable
fun DemoClockBanner(
    clock: DebugOffsetClockProvider,
    onOpenDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!BuildConfig.DEBUG || !clock.isDebug) return

    val dayKey by clock.observeDayKey().collectAsStateWithLifecycle(initialValue = clock.snapshot().epochDay)
    val offsetDays by clock.offsetDays.collectAsStateWithLifecycle()
    val effectiveDate = LocalDate.ofEpochDay(dayKey)
    val offsetLabel = if (offsetDays == 0) "Real date (+0d)" else "Simulated (+${offsetDays}d)"

    Card(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Effective date: $effectiveDate", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = offsetLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onOpenDialog) {
                Text("Demo Clock")
            }
        }
    }
}

/**
 * Debug-only dialog providing +1 day, +7 days, and Reset clock controls.
 * Renders nothing in Release builds ([BuildConfig.DEBUG] == false).
 */
@Composable
fun DemoClockDialog(
    clock: DebugOffsetClockProvider,
    onDismiss: () -> Unit,
) {
    if (!BuildConfig.DEBUG || !clock.isDebug) return

    val scope = rememberCoroutineScope()
    val dayKey by clock.observeDayKey().collectAsStateWithLifecycle(initialValue = clock.snapshot().epochDay)
    val offsetDays by clock.offsetDays.collectAsStateWithLifecycle()
    val effectiveDate = LocalDate.ofEpochDay(dayKey)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Demo Clock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Effective date: $effectiveDate (+${offsetDays}d)",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Advance the simulated day to test Leitner due queues offline. Reset clock returns to the real date without deleting saved lists, schedules, or history.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { scope.launch { clock.advanceDays(1L) } },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("+1 day")
                    }
                    Button(
                        onClick = { scope.launch { clock.advanceDays(7L) } },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("+7 days")
                    }
                }
                OutlinedButton(
                    onClick = { scope.launch { clock.resetOffset() } },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Reset clock")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
    )
}
