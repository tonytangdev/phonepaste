package io.github.tonytangdev.phonepaste.screens

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.tonytangdev.phonepaste.R

/** Google Play wants the privacy policy within reach inside the app too. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AboutLinks() = FlowRow(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
) {
    val privacy = stringResource(R.string.privacy_address)
    AboutLink(stringResource(R.string.privacy), link = privacy, address = privacy)
    val feedback = stringResource(R.string.feedback_address)
    val subject = Uri.encode(stringResource(R.string.feedback_subject))
    AboutLink(stringResource(R.string.feedback), link = "mailto:$feedback?subject=$subject", address = feedback)
}

/** Opens [link], or makes way for [address] on a phone that has no app for it. */
@Composable
private fun AboutLink(label: String, link: String, address: String) {
    val apps = LocalUriHandler.current
    var isOpenable by remember { mutableStateOf(true) }
    val place = Modifier.heightIn(min = 48.dp)
    if (isOpenable) {
        val open = {
            isOpenable = try {
                apps.openUri(link)
                true
            } catch (_: IllegalArgumentException) {
                false
            }
        }
        Box(
            place.clip(CircleShape).clickable(role = Role.Button, onClick = open).padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) { Words(label, size = Size.NOTE) }
    } else {
        Box(place, contentAlignment = Alignment.Center) {
            SelectionContainer { Words(address, size = Size.NOTE) }
        }
    }
}
