package com.example.mobilereader.ui.settings

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mobilereader.R
import com.example.mobilereader.data.AI_CONTEXT_PARAGRAPH_OPTIONS
import com.example.mobilereader.data.AiSettings
import com.example.mobilereader.data.AppTheme
import com.example.mobilereader.data.ExplanationLanguage
import com.example.mobilereader.ui.AppLanguageDialog
import com.example.mobilereader.ui.applyAppLanguage
import com.example.mobilereader.ui.displayLabel
import com.example.mobilereader.ui.rememberCurrentAppLanguage
import com.example.mobilereader.ui.theme.MobileReaderTheme
import com.example.mobilereader.ui.theme.isDark

@Composable
internal fun SettingsScreen(
    theme: AppTheme,
    aiSettings: AiSettings,
    showAppLanguageRow: Boolean,
    onToggleTheme: (AppTheme) -> Unit,
    onExplanationLanguageChange: (ExplanationLanguage) -> Unit,
    onParagraphsSentToAiChange: (Int) -> Unit,
    onSignOut: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var languageDialogOpen by rememberSaveable { mutableStateOf(false) }
    val currentAppLanguage = rememberCurrentAppLanguage()

    if (showAppLanguageRow && languageDialogOpen) {
        AppLanguageDialog(
            selected = currentAppLanguage,
            onSelect = { selected ->
                languageDialogOpen = false
                applyAppLanguage(selected)
            },
            onDismiss = { languageDialogOpen = false },
        )
    }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsHeader(
                theme = theme,
                onToggleTheme = onToggleTheme,
            )
            AccountCard(onSignOut = onSignOut)
            TranslationCard(
                selectedLanguage = aiSettings.explanationLanguage,
                onLanguageSelected = onExplanationLanguageChange,
            )
            ParagraphsSentCard(
                selectedCount = aiSettings.paragraphsSentToAi,
                onCountSelected = onParagraphsSentToAiChange,
            )
            if (showAppLanguageRow) {
                AppLanguageCard(
                    currentLanguageLabel = currentAppLanguage.displayLabel(),
                    onClick = { languageDialogOpen = true },
                )
            }
        }
    }
}

@Composable
private fun SettingsHeader(
    theme: AppTheme,
    onToggleTheme: (AppTheme) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isDark = theme.isDark()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            color = colors.onBackground,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(
                    if (isDark) R.string.settings_theme_dark else R.string.settings_theme_light,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            ThemePillSwitch(
                isDark = isDark,
                onCheckedChange = { checked ->
                    onToggleTheme(if (checked) AppTheme.OLED else AppTheme.WHITE)
                },
            )
        }
    }
}

@Composable
private fun ThemePillSwitch(
    isDark: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val toggleDescription = stringResource(R.string.settings_theme_toggle_cd)
    val thumbOffset by animateDpAsState(
        targetValue = if (isDark) 22.dp else 0.dp,
        label = "themeSwitchThumb",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .semantics { contentDescription = toggleDescription }
            .toggleable(
                value = isDark,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 30.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainerHigh)
                .border(1.dp, colors.outline, CircleShape)
                .padding(3.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isDark) Icons.Rounded.DarkMode else Icons.Rounded.WbSunny,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content,
        )
    }
}

@Composable
private fun AccountCard(
    onSignOut: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    SettingsCard {
        Text(
            text = stringResource(R.string.settings_account_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "U",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onPrimary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = DEMO_USER_EMAIL,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.settings_account_plan_free),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            TextButton(onClick = onSignOut) {
                Text(
                    text = stringResource(R.string.settings_account_sign_out),
                    fontWeight = FontWeight.Medium,
                    color = colors.primary,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        AccountUsageRow(
            label = stringResource(R.string.settings_account_explanations_today),
            used = 37,
            limit = 50,
            progress = 0.74f,
        )
        Spacer(Modifier.height(12.dp))
        AccountUsageRow(
            label = stringResource(R.string.settings_account_chat_questions),
            used = 12,
            limit = 30,
            progress = 0.40f,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.settings_account_limits_reset),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun AccountUsageRow(
    label: String,
    used: Int,
    limit: Int,
    progress: Float,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.settings_account_usage_of, used, limit),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainerHighest),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(colors.primary),
            )
        }
    }
}

@Composable
private fun TranslationCard(
    selectedLanguage: ExplanationLanguage,
    onLanguageSelected: (ExplanationLanguage) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var dropdownExpanded by remember { mutableStateOf(false) }

    SettingsCard {
        Text(
            text = stringResource(R.string.settings_translation_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.settings_explanation_language_label),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                color = colors.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.DropdownList) { dropdownExpanded = true },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedLanguage.displayLabel(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurface,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
            DropdownMenu(
                expanded = dropdownExpanded,
                onDismissRequest = { dropdownExpanded = false },
            ) {
                for (option in ExplanationLanguage.entries) {
                    DropdownMenuItem(
                        text = { Text(option.displayLabel()) },
                        onClick = {
                            dropdownExpanded = false
                            onLanguageSelected(option)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ParagraphsSentCard(
    selectedCount: Int,
    onCountSelected: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    SettingsCard {
        Text(
            text = stringResource(R.string.settings_paragraphs_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(CircleShape)
                .border(1.dp, colors.outline, CircleShape)
                .selectableGroup(),
        ) {
            for (count in AI_CONTEXT_PARAGRAPH_OPTIONS) {
                val isSelected = count == selectedCount
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(
                            if (isSelected) colors.secondaryContainer else colors.surfaceContainer.copy(alpha = 0f),
                        )
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onCountSelected(count) },
                        ),
                ) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) colors.onSecondaryContainer else colors.onSurface,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.settings_paragraphs_hint),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun AppLanguageCard(
    currentLanguageLabel: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_app_language_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = currentLanguageLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExplanationLanguage.displayLabel(): String = when (this) {
    ExplanationLanguage.ENGLISH -> stringResource(R.string.settings_explanation_language_english)
    ExplanationLanguage.RUSSIAN -> stringResource(R.string.settings_explanation_language_russian)
}

private const val DEMO_USER_EMAIL = "user@mail.com"

@Preview(name = "Settings · Light (Library)", showBackground = true, widthDp = 412, heightDp = 916)
@Composable
private fun SettingsLibraryLightPreview() {
    MobileReaderTheme(AppTheme.WHITE) {
        SettingsScreen(
            theme = AppTheme.WHITE,
            aiSettings = AiSettings(),
            showAppLanguageRow = true,
            onToggleTheme = {},
            onExplanationLanguageChange = {},
            onParagraphsSentToAiChange = {},
            onSignOut = {},
        )
    }
}

@Preview(name = "Settings · OLED (Library)", showBackground = true, widthDp = 412, heightDp = 916)
@Composable
private fun SettingsLibraryOledPreview() {
    MobileReaderTheme(AppTheme.OLED) {
        SettingsScreen(
            theme = AppTheme.OLED,
            aiSettings = AiSettings(),
            showAppLanguageRow = true,
            onToggleTheme = {},
            onExplanationLanguageChange = {},
            onParagraphsSentToAiChange = {},
            onSignOut = {},
        )
    }
}

@Preview(name = "Settings · Light (Reader)", showBackground = true, widthDp = 412, heightDp = 916)
@Composable
private fun SettingsReaderLightPreview() {
    MobileReaderTheme(AppTheme.WHITE) {
        SettingsScreen(
            theme = AppTheme.WHITE,
            aiSettings = AiSettings(),
            showAppLanguageRow = false,
            onToggleTheme = {},
            onExplanationLanguageChange = {},
            onParagraphsSentToAiChange = {},
            onSignOut = {},
        )
    }
}
