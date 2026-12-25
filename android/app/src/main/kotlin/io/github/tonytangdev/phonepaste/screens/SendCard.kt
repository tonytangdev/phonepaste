package io.github.tonytangdev.phonepaste.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.tonytangdev.phonepaste.Delivery
import io.github.tonytangdev.phonepaste.PairedComputer
import io.github.tonytangdev.phonepaste.R

/**
 * The same picture, small, over the app that something is sent from. It asks which
 * of the [computers] to send to for as long as there is no [target].
 */
@Composable
internal fun SendCard(
    computers: List<PairedComputer>,
    target: PairedComputer?,
    delivery: Delivery?,
    onPick: (PairedComputer) -> Unit,
    onPair: () -> Unit,
    onDone: () -> Unit,
) {
    val isSeveral = computers.size > 1
    val isAsking = isSeveral && target == null
    // Whether it asked at all: a computer picked in the share sheet itself is known from the start.
    val hasAsked = remember { isAsking }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(onClickLabel = stringResource(R.string.done), onClick = onDone)
            .statusBarsPadding(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Always as on a phone: the card is no wider than one.
        val room = Room(DpSize(minOf(maxWidth, CardWidth), maxHeight), LocalDensity.current.fontScale)
        Box(
            Modifier
                .widthIn(max = CardWidth)
                .clip(RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp))
                .background(palette.ground)
                // Taps on the card itself are not meant for what is behind it.
                .pointerInput(Unit) { detectTapGestures {} }
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp),
        ) {
            Blocks(
                room = room,
                fit = if (isAsking) Fit.HALFWAY else fitAfter(delivery),
                look = lookAfter(delivery),
                parcel = parcelNow(isSending = !isAsking && delivery == null, delivery),
                computer = {
                    if (isAsking) {
                        Words(stringResource(R.string.which_computer), size = Size.NAME)
                    } else {
                        ComputerAfter(target?.name ?: stringResource(R.string.your_computer), delivery, isSeveral)
                    }
                },
                device = {
                    // What went wrong belongs right under the paper, without the room the choices took.
                    if (hasAsked && delivery !is Delivery.Failed) {
                        Box(Modifier.fillMaxWidth()) {
                            PickComputer(computers, target, onPick, onCancel = onDone)
                            when {
                                delivery != null -> Outcome(
                                    delivery,
                                    onPair,
                                    onDone,
                                    Modifier.align(Alignment.BottomStart),
                                )

                                target != null -> Sending()
                            }
                        }
                    } else if (delivery == null) {
                        Sending()
                    } else {
                        Outcome(delivery, onPair, onDone)
                    }
                },
            )
        }
    }
}

/** As high as the button that takes its place, so that the card does not jump. */
@Composable
private fun Sending() = Box(Modifier.heightIn(min = 56.dp), contentAlignment = Alignment.CenterStart) {
    Words(stringResource(R.string.sending), size = Size.TITLE)
}

@Composable
private fun Outcome(delivery: Delivery, onPair: () -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) =
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp * LocalRoom.current.scale)) {
        ProblemWith(delivery)
        if (delivery is Delivery.Failed && delivery.problem.needsPairing) {
            BlockButton(stringResource(R.string.pair_again), onClick = onPair)
        } else {
            BlockButton(stringResource(R.string.done), onClick = onDone)
        }
    }

private val CardWidth = 520.dp
