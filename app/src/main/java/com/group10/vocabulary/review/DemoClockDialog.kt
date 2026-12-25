package com.group10.vocabulary.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.group10.vocabulary.BuildConfig
import com.group10.vocabulary.time.DebugOffsetClockProvider
import com.group10.vocabulary.ui.theme.BrutalButton
import com.group10.vocabulary.ui.theme.BrutalCard
import com.group10.vocabulary.ui.theme.BrutalCardShape
import com.group10.vocabulary.ui.theme.BrutalPalette
import com.group10.vocabulary.ui.theme.BrutalWrapButton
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

    BrutalCard(
        containerColor = BrutalPalette.Sky,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Effective date: $effectiveDate", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = offsetLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = BrutalPalette.InkMuted,
                )
            }
            BrutalWrapButton(
                onClick = onOpenDialog,
                containerColor = BrutalPalette.White,
                contentColor = BrutalPalette.Ink,
                shadowOffset = 2.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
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
        containerColor = BrutalPalette.White,
        shape = BrutalCardShape,
        title = { Text("Demo Clock", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Effective date: $effectiveDate (+${offsetDays}d)",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Advance the simulated day to test Leitner due queues offline. Reset clock returns to the real date without deleting saved lists, schedules, or history.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrutalPalette.InkMuted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BrutalButton(
                        onClick = { scope.launch { clock.advanceDays(1L) } },
                        containerColor = BrutalPalette.Orange,
                        contentColor = BrutalPalette.Ink,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("+1 day")
                    }
                    BrutalButton(
                        onClick = { scope.launch { clock.advanceDays(7L) } },
                        containerColor = BrutalPalette.Indigo,
                        contentColor = BrutalPalette.White,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("+7 days")
                    }
                }
                BrutalButton(
                    onClick = { scope.launch { clock.resetOffset() } },
                    containerColor = BrutalPalette.Cream,
                    contentColor = BrutalPalette.Ink,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Reset clock")
                }
            }
        },
        confirmButton = {
            BrutalWrapButton(
                onClick = onDismiss,
                containerColor = BrutalPalette.White,
                contentColor = BrutalPalette.Ink,
                shadowOffset = 2.dp,
            ) {
                Text("Done")
            }
        },
    )
}
