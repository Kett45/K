package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FollowUpHelper
import com.example.data.FollowUpLaunchResult
import com.example.data.FollowUpSpec
import com.example.data.FollowUpType

@Composable
fun FollowUpAttachmentSection(
    spec: FollowUpSpec,
    onSpecChange: (FollowUpSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var errorText by remember { mutableStateOf<String?>(null) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            FollowUpHelper.takePersistableReadPermission(context, uri)
            val name = FollowUpHelper.queryDisplayName(context, uri) ?: "فيديو مرفق"
            errorText = null
            onSpecChange(
                FollowUpSpec(
                    type = FollowUpType.LOCAL_VIDEO,
                    uri = uri.toString(),
                    label = name
                )
            )
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            FollowUpHelper.takePersistableReadPermission(context, uri)
            val name = FollowUpHelper.queryDisplayName(context, uri) ?: "ملف صوتي مرفق"
            errorText = null
            onSpecChange(
                FollowUpSpec(
                    type = FollowUpType.LOCAL_AUDIO,
                    uri = uri.toString(),
                    label = name
                )
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("follow_up_section")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "فتح تلقائي بعد إغلاق المنبه (اختياري)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "اربط رابط ويب، فيديو، أو بودكاست صوتي ليفتح مباشرة فور الضغط على «إغلاق».",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = spec.type == FollowUpType.NONE,
                    onClick = {
                        errorText = null
                        onSpecChange(FollowUpSpec())
                    },
                    label = { Text("لا شيء") },
                    modifier = Modifier.testTag("followup_type_none")
                )
                FilterChip(
                    selected = spec.type == FollowUpType.URL,
                    onClick = {
                        errorText = null
                        onSpecChange(
                            FollowUpSpec(
                                type = FollowUpType.URL,
                                uri = if (spec.type == FollowUpType.URL) spec.uri else "",
                                label = if (spec.type == FollowUpType.URL) spec.label else ""
                            )
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("رابط ويب") },
                    modifier = Modifier.testTag("followup_type_url")
                )
                FilterChip(
                    selected = spec.type == FollowUpType.LOCAL_VIDEO,
                    onClick = {
                        errorText = null
                        videoPicker.launch(arrayOf("video/*"))
                    },
                    leadingIcon = { Icon(Icons.Filled.VideoFile, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("فيديو") },
                    modifier = Modifier.testTag("followup_type_video")
                )
                FilterChip(
                    selected = spec.type == FollowUpType.LOCAL_AUDIO,
                    onClick = {
                        errorText = null
                        audioPicker.launch(arrayOf("audio/*"))
                    },
                    leadingIcon = { Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("صوت / بودكاست") },
                    modifier = Modifier.testTag("followup_type_audio")
                )
            }

            when (spec.type) {
                FollowUpType.NONE -> Unit
                FollowUpType.URL -> {
                    OutlinedTextField(
                        value = spec.uri.orEmpty(),
                        onValueChange = { raw ->
                            errorText = null
                            onSpecChange(spec.copy(uri = raw))
                        },
                        label = { Text("الرابط (مثال: https://youtube.com/...)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("followup_url_input")
                    )
                    OutlinedTextField(
                        value = spec.label.orEmpty(),
                        onValueChange = { onSpecChange(spec.copy(label = it)) },
                        label = { Text("عنوان اختياري يظهر على المنبه") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("followup_label_input")
                    )
                }
                FollowUpType.LOCAL_VIDEO, FollowUpType.LOCAL_AUDIO -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (spec.type == FollowUpType.LOCAL_VIDEO) Icons.Filled.VideoFile else Icons.Filled.AudioFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = spec.displayTitle(isArabic = true),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    errorText = null
                                    onSpecChange(FollowUpSpec())
                                },
                                modifier = Modifier.testTag("followup_clear_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "إزالة المرفق"
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = spec.label.orEmpty(),
                        onValueChange = { onSpecChange(spec.copy(label = it)) },
                        label = { Text("اسم العرض على المنبه (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (spec.isActive) {
                TextButton(
                    onClick = {
                        val res = FollowUpHelper.launch(context, spec)
                        errorText = if (res is FollowUpLaunchResult.Failed) res.messageAr else null
                    },
                    modifier = Modifier.testTag("followup_preview_btn")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تجربة الفتح الآن")
                }
            }

            errorText?.let { msg ->
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
