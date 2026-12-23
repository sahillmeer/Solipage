package org.solipage.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.solipage.app.data.prefs.UserPreferences
import org.solipage.app.domain.AccentColor
import org.solipage.app.domain.AnimationPreference
import org.solipage.app.domain.InterfaceDensity
import org.solipage.app.domain.InterfaceFont
import org.solipage.app.domain.ThemeMode
import org.solipage.app.ui.theme.SolipageTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolipageSettingsSheet(
    preferences: UserPreferences,
    systemReducedMotion: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccentColor: (AccentColor) -> Unit = {},
    onSelectInterfaceFont: (InterfaceFont) -> Unit = {},
    onSelectAnimationPreference: (AnimationPreference) -> Unit = {},
    onToggleHaptics: (Boolean) -> Unit = {},
    onSelectInterfaceDensity: (InterfaceDensity) -> Unit = {},
    onToggleForceReducedMotion: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = SolipageTheme.colors
    var showPrinciples by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = ext.inkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SolipageLogoMark(size = 26.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ext.inkPrimary
                    )
                    Text(
                        text = "Personalise Solipage locally on your device",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkSecondary
                    )
                }
            }

            // Theme: System, Light, Dark, AMOLED
            SettingsSectionLabel("THEME")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    SegmentedChip(
                        label = mode.label,
                        selected = preferences.themeMode == mode,
                        onClick = { onSelectThemeMode(mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Accent colour: 8 predefined palettes
            SettingsSectionLabel("ACCENT COLOUR")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AccentColor.entries.forEach { accent ->
                    val swatch = Color(if (ext.isDark) accent.darkPrimaryHex else accent.lightPrimaryHex)
                    val selected = preferences.accentColor == accent
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) ext.inkPrimary else ext.hairline,
                                shape = CircleShape
                            )
                            .clickable { onSelectAccentColor(accent) }
                            .semantics {
                                contentDescription = "${accent.label}${if (selected) ", selected" else ""}"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = if (ext.isDark) Color(0xFF0E1412) else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Interface font
            SettingsSectionLabel("INTERFACE FONT")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InterfaceFont.entries.forEach { font ->
                    SegmentedChip(
                        label = font.label,
                        selected = preferences.interfaceFont == font,
                        onClick = { onSelectInterfaceFont(font) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Interface density
            SettingsSectionLabel("DENSITY")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InterfaceDensity.entries.forEach { density ->
                    SegmentedChip(
                        label = density.label,
                        selected = preferences.interfaceDensity == density,
                        onClick = { onSelectInterfaceDensity(density) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = ext.hairlineSubtle)

            // Motion & haptics
            SettingsSectionLabel("MOTION & FEEDBACK")
            val activeAnim = if (systemReducedMotion) AnimationPreference.OFF else preferences.animationPreference
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimationPreference.entries.forEach { pref ->
                    SegmentedChip(
                        label = pref.label,
                        selected = activeAnim == pref,
                        enabled = !systemReducedMotion,
                        onClick = {
                            onSelectAnimationPreference(pref)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Text(
                text = if (systemReducedMotion) {
                    "Android reduced-motion is active and overrides app animations to Off."
                } else {
                    activeAnim.description
                },
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        text = "Haptic feedback",
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.inkPrimary
                    )
                    Text(
                        text = "Subtle tactile confirmation on dock and reader actions",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkSecondary
                    )
                }
                Switch(
                    checked = preferences.hapticsEnabled,
                    onCheckedChange = onToggleHaptics,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            HorizontalDivider(color = ext.hairlineSubtle)

            // Progressive disclosure for principles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showPrinciples = !showPrinciples }
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsSectionLabel("PRINCIPLES & ABOUT")
                Icon(
                    imageVector = if (showPrinciples) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (showPrinciples) "Collapse principles" else "Expand principles",
                    tint = ext.inkTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = showPrinciples) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrincipleRow(
                        icon = Icons.Outlined.Lock,
                        title = "Offline-first & minimal permissions",
                        body = "No internet permission, no broad storage access, and no account required."
                    )
                    PrincipleRow(
                        icon = Icons.Outlined.VisibilityOff,
                        title = "Quiet by design",
                        body = "No advertisements, no analytics, no AI features, and no streaks or goals."
                    )
                    Text(
                        text = "Solipage 0.1.0",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkTertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = SolipageTheme.colors.inkTertiary
    )
}

@Composable
private fun SegmentedChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val ext = SolipageTheme.colors
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.6f else 0.3f),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else ext.hairlineSubtle
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = when {
                !enabled -> ext.inkTertiary
                selected -> MaterialTheme.colorScheme.primary
                else -> ext.inkSecondary
            },
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun PrincipleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
    val ext = SolipageTheme.colors
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 2.dp).size(18.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = ext.inkPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary
            )
        }
    }
}
