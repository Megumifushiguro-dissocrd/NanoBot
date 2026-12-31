package com.nanobot.ui.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nanobot.ui.theme.NanoBackground
import com.nanobot.ui.theme.NanoBorder
import com.nanobot.ui.theme.NanoPrimaryGlow
import com.nanobot.ui.theme.NanoText
import com.nanobot.ui.theme.NanoTextDim

/**
 * Renders bot replies with lightweight markdown (code blocks, bold, lists)
 * matching the dark blue theme.
 */
@Composable
fun NanoMarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = NanoText
) {
    val blocks = remember(text) { MarkdownParser.parse(text) }
    if (blocks.isEmpty()) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = modifier)
        return
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.CodeBlock -> CodeBlockView(block)
                is MdBlock.Heading -> Text(
                    text = annotated(block.spans, color),
                    style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.bodyLarge
                    },
                    fontWeight = FontWeight.Bold,
                    color = color
                )
                is MdBlock.Bullet -> Row {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NanoPrimaryGlow
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = annotated(block.spans, color),
                        style = MaterialTheme.typography.bodyMedium,
                        color = color
                    )
                }
                is MdBlock.Numbered -> Row {
                    Text(
                        text = "${block.marker}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NanoPrimaryGlow
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = annotated(block.spans, color),
                        style = MaterialTheme.typography.bodyMedium,
                        color = color
                    )
                }
                is MdBlock.Paragraph -> Text(
                    text = annotated(block.spans, color),
                    style = MaterialTheme.typography.bodyMedium,
                    color = color
                )
            }
        }
    }
}

@Composable
private fun CodeBlockView(block: MdBlock.CodeBlock) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(NanoBackground)
            .border(1.dp, NanoBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (block.language.isNotBlank()) {
            Text(
                text = block.language.lowercase(),
                color = NanoTextDim,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
        Text(
            text = block.code,
            color = NanoPrimaryGlow,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

private fun annotated(spans: List<MdSpan>, baseColor: Color): AnnotatedString =
    buildAnnotatedString {
        spans.forEach { span ->
            val style = SpanStyle(
                color = if (span.code) NanoPrimaryGlow else baseColor,
                fontWeight = if (span.bold) FontWeight.Bold else null,
                fontStyle = if (span.italic) FontStyle.Italic else null,
                fontFamily = if (span.code) FontFamily.Monospace else null,
                background = if (span.code) NanoBackground else Color.Unspecified
            )
            withStyle(style) { append(span.text) }
        }
    }
