package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidence
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialMenuIcons
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialMenuTextStyle

/**
 * The "Perché" disclosure: a hairline, a 48 dp button that opens the evidence behind the
 * verdict, and one line per finding. Each line begins with its word ("Sì:", "Sospetto:",
 * "Neutro:") and a glyph, so the tone never depends on colour alone. Closed by default.
 *
 * @param evidence Findings of the report, in the order the classifier produced them.
 * @param value Optional value appended to the title (a percent once calibrated), empty for none.
 * @param expanded Whether the list is open.
 * @param onToggle Opens or closes the list.
 */
@Composable
internal fun QualityWhySection(
    evidence: List<QualityEvidence>,
    value: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = QualityCheckTokens
    val title = stringResource(R.string.quality_why).let { if (value.isEmpty()) it else "$it $value" }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "why-chevron")
    Column(modifier.fillMaxWidth().animateContentSize()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(t.Hairline))
        Row(
            Modifier.fillMaxWidth().heightIn(min = t.WhyButtonHeight)
                .clickable(role = Role.Button, onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title, Modifier.weight(1f), color = t.Text,
                style = editorialMenuTextStyle(t.WhyTitleText, t.WhyTitleLine, FontWeight.SemiBold)
            )
            Icon(
                EditorialMenuIcons.Down, null, Modifier.size(t.WhyChevron).rotate(rotation), tint = t.Muted
            )
        }
        if (expanded) {
            Column(
                Modifier.fillMaxWidth().padding(top = t.WhyListTop),
                verticalArrangement = Arrangement.spacedBy(t.WhyItemGap)
            ) {
                evidence.forEach { WhyItem(it) }
            }
        }
    }
}

@Composable
private fun WhyItem(evidence: QualityEvidence) {
    val t = QualityCheckTokens
    val colour = QualityTextResolver.toneColor(evidence.tone)
    val word = QualityTextResolver.evidenceWord(evidence.tone)
    val text = QualityTextResolver.evidenceText(evidence)
    val spoken = "$word $text"
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(t.WhyDotGap)
    ) {
        Box(Modifier.size(t.WhyDot).background(colour, CircleShape), contentAlignment = Alignment.Center) {
            Text(
                QualityTextResolver.toneGlyph(evidence.tone), color = t.Ground,
                style = editorialMenuTextStyle(t.WhyDotGlyph, t.WhyDotGlyph, FontWeight.ExtraBold)
            )
        }
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = colour, fontWeight = FontWeight.Bold)) { append(word) }
                append(" ")
                append(text)
            },
            Modifier.weight(1f).clearAndSetSemantics {},
            color = t.Text,
            style = editorialMenuTextStyle(t.WhyText, t.WhyLine)
        )
    }
}
