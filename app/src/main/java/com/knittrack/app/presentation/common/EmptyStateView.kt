package com.knittrack.app.presentation.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Кнопка действия пустого состояния.
 *
 * @property text Подпись кнопки.
 * @property onClick Действие по нажатию.
 */
data class EmptyStateAction(val text: String, val onClick: () -> Unit)

/**
 * Переиспользуемый компонент для отображения пустых состояний (Empty States).
 *
 * Соответствует гайдлайнам Material 3:
 * - иконка в цвете onSurfaceVariant,
 * - заголовок в стиле titleMedium,
 * - описание в стиле bodyMedium / onSurfaceVariant,
 * - опциональная кнопка действия.
 *
 * Компонент НЕ применяет fillMaxSize к себе — размер задаётся снаружи
 * через [modifier], чтобы родитель мог контролировать расположение.
 *
 * @param icon Иконка состояния.
 * @param title Заголовок (короткий, до 5 слов).
 * @param description Пояснение, что делать пользователю.
 * @param modifier Модификатор от родителя.
 * @param action Кнопка действия; null — без кнопки.
 */
@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    action: EmptyStateAction? = null
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (action != null) {
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = action.onClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(action.text)
            }
        }
    }
}
