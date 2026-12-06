package com.example.mobilereader.ui.hints

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val PREFS_NAME = "mobilereader_prefs"
private const val KEY_ONBOARDING_SHOWN = "onboarding_shown"

/**
 * Показывает онбординг при первом запуске.
 * Вызвать ОДИН раз — в MainActivity внутри setContent { ... }.
 */
@Composable
fun OnboardingHost() {
    val context = LocalContext.current
    var show by remember {
        mutableStateOf(
            !context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_ONBOARDING_SHOWN, false)
        )
    }
    if (show) {
        OnboardingDialog(
            onDismiss = {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().putBoolean(KEY_ONBOARDING_SHOWN, true).apply()
                show = false
            }
        )
    }
}

@Composable
fun OnboardingDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Как пользоваться MobileReader",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OnboardingStep(
                    number = "1",
                    title = "Откройте книгу",
                    description = "Нажмите «Open EPUB» на главном экране и выберите файл книги.",
                )
                OnboardingStep(
                    number = "2",
                    title = "Выделите фразу",
                    description = "Удерживайте палец на тексте и растяните выделение за круглые маркеры.",
                )
                OnboardingStep(
                    number = "3",
                    title = "Нажмите «Перевести»",
                    description = "Над выделением появится панель Quote / Перевести / Copy. «Перевести» - главная функция приложения.",
                )
                OnboardingStep(
                    number = "4",
                    title = "Читайте разбор ИИ",
                    description = "Нейросеть покажет перевод, скрытый смысл и оттенки фразы с учётом контекста книги.",
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Простое касание страницы открывает панель чтения: глава, прогресс, настройки.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Понятно, читать") }
        },
    )
}

@Composable
private fun OnboardingStep(
    number: String,
    title: String,
    description: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(28.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}