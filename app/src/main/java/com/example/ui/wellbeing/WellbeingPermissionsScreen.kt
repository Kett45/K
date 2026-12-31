package com.example.ui.wellbeing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAdatyColors

@Composable
fun WellbeingPermissionsScreen(
    hasUsageAccess: Boolean,
    hasStepSensor: Boolean,
    hasActivityPermission: Boolean,
    onBack: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onRequestActivityPermission: () -> Unit,
    onContinueWithoutPermission: () -> Unit
) {
    BackHandler { onBack() }

    val ext = LocalAdatyColors.current

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("permissions_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "رجوع"
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "الأذونات والخصوصية",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Privacy commitment banner
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "بياناتك على جهازك فقط",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "تُحفظ ملخصات الاستخدام والحركة محلياً داخل هاتفك لمدة 365 يوماً ولا تُرفع إلى السحابة. لا نستخدم AccessibilityService ولا نحلّل محتوى أي تطبيق ولا نطلب الموقع الجغرافي.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Usage Access permission card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "الوصول إلى بيانات الاستخدام",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "المرحلة الأولى: وقت الشاشة، التطبيقات، الفتح",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(
                                label = if (hasUsageAccess) "مفعّل" else "غير مفعّل",
                                active = hasUsageAccess
                            )
                        }

                        PermissionDetailGroup(
                            title = "ما يقرأه التطبيق:",
                            items = listOf(
                                "المدة اليومية لاستخدام تطبيقات المستخدم المثبتة.",
                                "عدد مرات فتح كل تطبيق وآخر وقت استخدام.",
                                "أوقات فتح الشاشة ومدة الجلسات لبناء الخريطة الحرارية."
                            ),
                            positive = true
                        )

                        PermissionDetailGroup(
                            title = "ما لا يقرأه أبداً:",
                            items = listOf(
                                "الرسائل أو الصور أو كلمات المرور أو أي محتوى داخل التطبيقات.",
                                "لا يستخدم خدمة إمكانية الوصول (AccessibilityService).",
                                "لا يشارك أو يرفع هذه الإحصائيات إلى أي خادم خارجي."
                            ),
                            positive = false
                        )

                        Button(
                            onClick = onOpenUsageAccessSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("open_usage_access_settings_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = if (hasUsageAccess) "إدارة إذن الاستخدام" else "تفعيل إذن الاستخدام الآن",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Phase 2 Movement permission card (Live & Interactive)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ext.emeraldSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                                    contentDescription = null,
                                    tint = ext.emeraldAccent
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "إذن النشاط البدني والحركة",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "المرحلة الثانية: الخطوات، المسافة، الهاتف أثناء المشي",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(
                                label = when {
                                    !hasStepSensor -> "غير مدعوم"
                                    hasActivityPermission -> "مفعّل"
                                    else -> "غير مفعّل"
                                },
                                active = hasStepSensor && hasActivityPermission
                            )
                        }

                        PermissionDetailGroup(
                            title = "ما يقرأه التطبيق:",
                            items = listOf(
                                "عدد الخطوات التراكمي من مستشعر الجهاز (Step Counter).",
                                "فرق الخطوات بين فتح الشاشة وإغلاقها لقياس استخدام الهاتف أثناء المشي."
                            ),
                            positive = true
                        )

                        PermissionDetailGroup(
                            title = "ما لا يقرأه أبداً:",
                            items = listOf(
                                "الموقع الجغرافي (GPS) أو خط سيرك.",
                                "لا يشغّل خدمة تتبع مستمرة تستنزف البطارية."
                            ),
                            positive = false
                        )

                        if (hasStepSensor && !hasActivityPermission) {
                            Button(
                                onClick = onRequestActivityPermission,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("request_activity_permission_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = "تفعيل إذن الحركة الآن",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else if (!hasStepSensor) {
                            Text(
                                text = "هذا الجهاز لا يحتوي على مستشعر عدّاد خطوات مدمج.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (!hasUsageAccess || (hasStepSensor && !hasActivityPermission)) {
                    OutlinedButton(
                        onClick = onContinueWithoutPermission,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("continue_without_permission_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(text = "المتابعة إلى العادات بدون الأذونات")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun StatusBadge(label: String, active: Boolean) {
    val ext = LocalAdatyColors.current
    val bg = if (active) ext.goodDayBg else ext.mixedDayBg
    val fg = if (active) ext.goodDayFg else ext.mixedDayFg
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (active) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fg
            )
        }
    }
}

@Composable
private fun PermissionDetailGroup(
    title: String,
    items: List<String>,
    positive: Boolean
) {
    val ext = LocalAdatyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (positive) ext.emeraldAccent else MaterialTheme.colorScheme.onSurface
        )
        items.forEach { item ->
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (positive) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (positive) ext.emeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(16.dp)
                )
                Text(
                    text = item,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
