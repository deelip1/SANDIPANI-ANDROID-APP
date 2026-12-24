package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import com.example.util.StudentWhatsAppHelper

private val WhatsAppActiveGreen = Color(0xFF16A34A)
private val WhatsAppActiveContainer = Color(0xFFDCFCE7)
private val WhatsAppActiveBorder = Color(0xFF86EFAC)

/**
 * Mobile-friendly green WhatsApp quick-contact icon button with guaranteed 48.dp touch target.
 * - Hidden completely when [visible] is false (strict RBAC + teacher class/section scoping).
 * - When visible and phone is missing/invalid, renders dimmed and displays "नंबर दर्ज नहीं" on tap.
 * - When valid phone is found, opens `https://wa.me/91XXXXXXXXXX?text=...` with a generic school greeting only.
 */
@Composable
fun StudentWhatsAppIconButton(
    student: Student,
    visible: Boolean,
    schoolNameHi: String = SCHOOL_FULL_NAME_HI,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    testTagOverride: String? = null
) {
    if (!visible) return

    val context = LocalContext.current
    val normalizedPhone = remember(
        student.id,
        student.mobileNumber,
        student.alternateMobile,
        student.extraPhoneCandidates
    ) {
        StudentWhatsAppHelper.resolveNormalizedStudentWhatsAppPhone(student)
    }
    val hasValidPhone = normalizedPhone != null
    val circleSize = if (compact) 32.dp else 36.dp
    val iconSize = if (compact) 17.dp else 19.dp

    IconButton(
        onClick = {
            StudentWhatsAppHelper.launchStudentWhatsApp(
                context = context,
                student = student,
                schoolNameHi = schoolNameHi,
                onMissingPhone = onShowMessage,
                onError = onShowMessage
            )
        },
        modifier = modifier.testTag(testTagOverride ?: "student_whatsapp_btn_${student.id}")
    ) {
        Surface(
            shape = CircleShape,
            color = if (hasValidPhone) {
                WhatsAppActiveContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (hasValidPhone) {
                    WhatsAppActiveBorder
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                }
            ),
            modifier = Modifier.size(circleSize)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = if (hasValidPhone) {
                        "${student.name} को WhatsApp संदेश भेजें"
                    } else {
                        "${student.name}: नंबर दर्ज नहीं"
                    },
                    tint = if (hasValidPhone) {
                        WhatsAppActiveGreen
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}
