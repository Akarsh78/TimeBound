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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.security.GstVerificationResult
import com.example.data.security.PasswordStrengthResult
import com.example.ui.theme.TimeboundAmberBg
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundTextSecondary

@Composable
fun FieldAuthenticityStatus(
    error: String?,
    successText: String? = null,
    modifier: Modifier = Modifier
) {
    if (error != null) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.padding(top = 2.dp, start = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = TimeboundRed,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundRed)
            )
        }
    } else if (successText != null) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.padding(top = 2.dp, start = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = TimeboundGreen,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = successText,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TimeboundGreen,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }
}

@Composable
fun GstVerificationBadge(
    result: GstVerificationResult,
    modifier: Modifier = Modifier
) {
    if (result.normalized.isEmpty()) return
    if (result.isValid) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFECFDF5),
            modifier = modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = TimeboundGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Format & checksum valid • ${result.stateName} • ${result.entityType}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color(0xFF065F46),
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }
    } else if (result.normalized.length >= 2) {
        FieldAuthenticityStatus(
            error = if (result.normalized.length < 15) {
                "${result.normalized.length}/15 characters entered"
            } else {
                result.error
            },
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PasswordStrengthMeter(
    result: PasswordStrengthResult,
    modifier: Modifier = Modifier
) {
    val barColor = when {
        result.isValid -> TimeboundGreen
        result.score >= 3 -> Color(0xFFD97706)
        else -> TimeboundRed
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LinearProgressIndicator(
                progress = { (result.score / 5f).coerceIn(0f, 1f) },
                color = barColor,
                trackColor = TimeboundBorder,
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
            if (result.label.isNotEmpty()) {
                Text(
                    text = result.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = barColor,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PasswordRuleChip("8+ chars", result.hasMinLength)
            PasswordRuleChip("A–Z", result.hasUpper)
            PasswordRuleChip("a–z", result.hasLower)
            PasswordRuleChip("0–9", result.hasDigit)
            PasswordRuleChip("Symbol", result.hasSpecial)
            if (!result.notCommonWeak) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = TimeboundAmberBg
                ) {
                    Text(
                        text = "Avoid common words",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFF92400E),
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PasswordRuleChip(label: String, satisfied: Boolean) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (satisfied) Color(0xFFECFDF5) else TimeboundCanvas
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (satisfied) TimeboundGreen else TimeboundTextSecondary.copy(alpha = 0.45f),
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (satisfied) Color(0xFF065F46) else TimeboundTextSecondary,
                    fontWeight = if (satisfied) FontWeight.SemiBold else FontWeight.Normal
                )
            )
        }
    }
}
