package com.shiguang.app.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing


@Composable
fun ArtHeader(
    art: PageArt,
    title: String,
    description: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: (@Composable () -> Unit)? = null,
) {
    val backLabel = stringResource(R.string.action_back)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .offset(x = (-12).dp) // 让箭头与正文左缘对齐，触控区仍为 48dp
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onBack)
                    .semantics { contentDescription = backLabel },
                contentAlignment = Alignment.Center,
            ) {
                Chevron(ChevronDirection.Left, size = 18.dp)
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, color = ShiguangColors.Charcoal,
                modifier = Modifier.weight(1f).semantics { heading() })
            actions?.invoke()
        }
        if (description.isNotBlank()) Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Text(description, style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.TextMuted, modifier = Modifier.weight(1f))
            val illustration = when (title) {
                stringResource(R.string.dest_essay) -> R.drawable.plan_dog_tea
                stringResource(R.string.dest_spark) -> R.drawable.spark_laptop
                stringResource(R.string.dest_today) -> R.drawable.mood_happy
                stringResource(R.string.dest_trash) -> R.drawable.empty_dog
                else -> null
            }
            if (illustration != null) androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(illustration), null, Modifier.size(80.dp, 58.dp)
            ) else PageArtIcon(art, size = 38.dp)
        }
    }
}
