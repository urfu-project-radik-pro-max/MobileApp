package com.example.mobilereader.ui.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.mobilereader.R

@Composable
internal fun BookFinishedDialog(
    bookTitle: String,
    onContinueReading: () -> Unit,
    onDeleteBook: () -> Unit,
    onLeaveBook: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onContinueReading,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Celebration,
                contentDescription = null,
            )
        },
        title = { Text(stringResource(R.string.book_finished_title)) },
        text = { Text(stringResource(R.string.book_finished_message, bookTitle)) },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
            ) {
                TextButton(onClick = onContinueReading) {
                    Text(stringResource(R.string.book_finished_continue))
                }
                TextButton(onClick = onLeaveBook) {
                    Text(stringResource(R.string.book_finished_leave))
                }
                TextButton(
                    onClick = onDeleteBook,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.book_finished_delete))
                }
            }
        },
    )
}
