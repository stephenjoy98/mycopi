package io.github.stephenjoy98.mycopi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

// MaterialIcon, TipIconButton, BackButton, PageScaffold, WideAlertDialog, SectionHeader and EmptyState live in
// app-common's ui/Basics.kt (io.github.stephenjoy98.common.ui) since 1.9.2; only what is Mycopi's own stays here.

/** The letter avatar shown for a contact without a picture. */
@Composable
fun LetterAvatar(name: String, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().take(1).uppercase(),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            fontSize = (size.value * 0.42f).sp,
        )
    }
}
