package com.example.mobilereader.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.example.mobilereader.R
import com.example.mobilereader.data.model.Book
import java.util.Locale

internal enum class AppLanguage(val languageTag: String?) {
    SYSTEM(null),
    RUSSIAN("ru"),
    ENGLISH("en"),
}

internal fun appLanguageFromTags(languageTags: String): AppLanguage {
    val primary = languageTags
        .split(',')
        .firstOrNull { it.isNotBlank() }
        ?.trim()
        ?.lowercase(Locale.ROOT)
        ?.substringBefore('-')
        ?.substringBefore('_')
    return when (primary) {
        "ru" -> AppLanguage.RUSSIAN
        "en" -> AppLanguage.ENGLISH
        else -> AppLanguage.SYSTEM
    }
}

internal fun localeListFor(language: AppLanguage): LocaleListCompat =
    when (val tag = language.languageTag) {
        null -> LocaleListCompat.getEmptyLocaleList()
        else -> LocaleListCompat.forLanguageTags(tag)
    }

internal fun currentAppLanguage(): AppLanguage =
    appLanguageFromTags(AppCompatDelegate.getApplicationLocales().toLanguageTags())

internal fun applyAppLanguage(language: AppLanguage) {
    val target = localeListFor(language)
    if (AppCompatDelegate.getApplicationLocales() != target) {
        AppCompatDelegate.setApplicationLocales(target)
    }
}

@Composable
internal fun rememberCurrentAppLanguage(): AppLanguage {
    val configuration = LocalConfiguration.current
    return remember(configuration) { currentAppLanguage() }
}

@Composable
internal fun AppLanguage.displayLabel(): String = when (this) {
    AppLanguage.SYSTEM -> stringResource(R.string.language_system_default)
    AppLanguage.RUSSIAN -> stringResource(R.string.language_russian)
    AppLanguage.ENGLISH -> stringResource(R.string.language_english)
}

@Composable
internal fun Book.displayTitle(): String =
    title.takeIf { it.isNotBlank() } ?: stringResource(R.string.library_untitled_epub)

@Composable
internal fun AppLanguageDialog(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.language_dialog_title)) },
        text = {
            Column(modifier = Modifier.selectableGroup()) {
                for (option in AppLanguage.entries) {
                    val isSelected = option == selected
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                onClick = { onSelect(option) },
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = null,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = option.displayLabel(),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_close))
            }
        },
    )
}
