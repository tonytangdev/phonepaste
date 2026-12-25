package io.github.tonytangdev.phonepaste.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import io.github.tonytangdev.phonepaste.PairedComputer
import io.github.tonytangdev.phonepaste.R

/** Under the computer that is sent to: one tap makes another take its place. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OtherComputers(others: List<PairedComputer>, isSending: Boolean, onChoose: (PairedComputer) -> Unit) {
    // Keeps its place while sending, out of the way of the paper, which passes here.
    val presence by animateFloatAsState(
        if (isSending) 0f else 1f,
        if (isSending) snap() else tween(200, delayMillis = 250),
        label = "others",
    )
    FlowRow(
        Modifier.padding(top = 10.dp).alpha(presence),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        others.forEach { computer -> Other(computer.name, isEnabled = !isSending) { onChoose(computer) } }
    }
}

@Composable
private fun Other(name: String, isEnabled: Boolean, onClick: () -> Unit) {
    val ink = LocalInk.current
    val spoken = stringResource(R.string.send_there_instead, name)
    Row(
        Modifier
            .clip(CircleShape)
            // Of the ink, since the block is only an outline while its computer is out of reach.
            .background(ink.copy(alpha = 0.14f))
            .clickable(enabled = isEnabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painterResource(R.drawable.ic_switch),
            contentDescription = null,
            modifier = Modifier.size(18.dp * LocalRoom.current.scale),
            colorFilter = ColorFilter.tint(ink),
        )
        Words(name, Modifier.clearAndSetSemantics { contentDescription = spoken }, Size.LINK)
    }
}

/**
 * The computers to pick from in the share sheet. Once one is [picked] they stay as
 * they were, unseen: the paper comes out of the button, and the card does not jump.
 */
@Composable
internal fun PickComputer(
    computers: List<PairedComputer>,
    picked: PairedComputer?,
    onPick: (PairedComputer) -> Unit,
    onCancel: () -> Unit,
) = Column(
    if (picked == null) Modifier else Modifier.alpha(0f).clearAndSetSemantics {},
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    computers.forEach { computer ->
        BlockButton(
            computer.name,
            if (computer == picked) Modifier.parcelStartsHere() else Modifier,
            spoken = stringResource(R.string.send_to, computer.name),
            isEnabled = picked == null,
        ) { onPick(computer) }
    }
    QuietButtons { QuietButton(stringResource(R.string.pair_cancel), onCancel) }
}

/** Asks first: undoing it means pairing again. */
@Composable
internal fun RemovingScreen(computer: String, onRemove: () -> Unit, onKeep: () -> Unit) = Plug(
    fit = Fit.APART,
    computer = { Words(computer, size = Size.NAME) },
    device = {
        Words(stringResource(R.string.remove_question, computer), size = Size.TITLE)
        Words(stringResource(R.string.remove_meaning, computer))
        Spacer(Modifier.weight(1f))
        BlockButton(stringResource(R.string.remove), onClick = onRemove)
        BlockButton(stringResource(R.string.keep), onClick = onKeep)
    },
)
