package io.github.tonytangdev.phonepaste.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.tonytangdev.phonepaste.R

/** What is seldom needed, together and out of the way of the main thing to do. */
@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(OnBlock), content = content)

/** Between two rows of a panel. */
@Composable
internal fun PanelLine() =
    Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.16f)))

/** Something that stays on or off, and what that means now. The whole row can be tapped. */
@Composable
internal fun PanelSwitch(label: String, meaning: String, isOn: Boolean, onSwitch: (Boolean) -> Unit) =
    PanelRow(Modifier.toggleable(isOn, role = Role.Switch, onValueChange = onSwitch)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Words(label, size = Size.BUTTON)
            Words(meaning, size = Size.NOTE)
        }
        Switch(isOn)
    }

/** Something to do; [leadsOn] when it opens another screen. */
@Composable
internal fun PanelButton(label: String, leadsOn: Boolean = false, onClick: () -> Unit) =
    PanelRow(Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Words(label, Modifier.weight(1f), Size.BUTTON)
        if (leadsOn) {
            Image(
                painterResource(R.drawable.ic_leads_on),
                contentDescription = null,
                modifier = Modifier.size(20.dp * LocalRoom.current.scale),
            )
        }
    }

@Composable
private fun PanelRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) = Row(
    modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 18.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
    content = content,
)

@Composable
private fun Switch(isOn: Boolean) {
    val scale = LocalRoom.current.scale
    val track = Modifier.size(50.dp * scale, 30.dp * scale).clip(CircleShape)
    Box(
        // Filled or only outlined, so that it does not take telling two blues apart.
        (if (isOn) track.background(Color.White) else track.border(2.dp * scale, Color.White, CircleShape))
            .padding(5.dp * scale),
        contentAlignment = if (isOn) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(20.dp * scale).background(if (isOn) DeviceBlock else Color.White, CircleShape))
    }
}
