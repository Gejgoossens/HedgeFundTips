package app.hedgefundtips.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.hedgefundtips.R
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import app.hedgefundtips.ui.theme.HftColors
import app.hedgefundtips.ui.theme.HftOutline

/** The round orange add button next to the navigation pill. 56dp, so well above the 48dp touch target. */
@Composable
fun AddButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.add_position)
    Box(
        modifier
            .size(56.dp)
            .background(HftColors.Orange, CircleShape)
            .border(HftOutline.Width, HftColors.Ink, CircleShape)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "+",
            style = MaterialTheme.typography.displaySmall,
            color = HftColors.Ink,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AddButtonPreview() {
    HedgeFundTipsTheme { AddButton(onClick = {}) }
}
