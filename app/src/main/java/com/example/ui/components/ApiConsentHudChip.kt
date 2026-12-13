package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ApiConsentDecision
import com.example.model.PendingApiConsentPrompt
import com.example.ui.theme.MonoFontFamily

/**
 * Non-blocking floating consent HUD chip surfaced in the browser viewport when Experimental #12
 * (Consent-Aware API Degradation) detects a site probing a Gated or High-Risk capability.
 * Never modal-locks page rendering; offers one-tap Allow, Keep Stubbed, and Always actions.
 */
@Composable
fun ApiConsentHudChip(
    prompt: PendingApiConsentPrompt,
    onDecision: (ApiConsentDecision) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (prompt.isHardPrompt) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.secondary
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .testTag("api_consent_hud_chip")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (prompt.isHardPrompt) Icons.Default.GppMaybe else Icons.Default.Shield,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "${prompt.domain} wants ${prompt.capability.label}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (prompt.isHardPrompt) {
                                "High-Risk API • Hard prompt (no silent stub)"
                            } else if (prompt.autoEscalated) {
                                "Escalated after ${prompt.probeCount} probe(s) • Stub: ${prompt.coherentStubSummary}"
                            } else {
                                "Served coherent stub • ${prompt.coherentStubSummary}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("api_consent_dismiss_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss consent chip", modifier = Modifier.size(16.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalButton(
                    onClick = { onDecision(ApiConsentDecision.ALLOW_ONCE) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("api_consent_allow_button")
                ) {
                    Text("Allow", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onDecision(
                            if (prompt.isHardPrompt) ApiConsentDecision.BLOCKED
                            else ApiConsentDecision.STUBBED
                        )
                    },
                    modifier = Modifier
                        .weight(1.25f)
                        .heightIn(min = 48.dp)
                        .testTag("api_consent_stub_button")
                ) {
                    Text(if (prompt.isHardPrompt) "Deny" else "Keep Stubbed", maxLines = 1)
                }
                Button(
                    onClick = { onDecision(ApiConsentDecision.ALWAYS_ALLOW) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("api_consent_always_button")
                ) {
                    Text("Always", maxLines = 1)
                }
            }
        }
    }
}
