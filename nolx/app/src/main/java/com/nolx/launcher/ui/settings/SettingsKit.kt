package com.nolx.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nolx.launcher.ui.components.glowShadow
import com.nolx.launcher.ui.theme.LocalNolxTheme

@Composable
fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
    floating: @Composable (() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val t = LocalNolxTheme.current
    Box(Modifier.fillMaxSize().background(t.background)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = t.text)
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    if (t.uppercaseLabels) title.uppercase() else title,
                    color = t.text, fontFamily = t.displayFont, fontSize = 21.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f), style = TextStyle(shadow = t.glowShadow(blur = 18f)),
                )
                actions()
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
                content = content,
            )
        }
        if (floating != null) {
            Box(Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.navigationBars).padding(20.dp)) { floating() }
        }
    }
}

fun LazyListScope.section(title: String) {
    item(key = "section_$title") {
        val t = LocalNolxTheme.current
        Text(
            if (t.uppercaseLabels) title.uppercase() else title,
            color = t.accent, fontFamily = t.bodyFont, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            letterSpacing = if (t.uppercaseLabels) 1.6.sp else 0.4.sp,
            modifier = Modifier.padding(start = 8.dp, top = 22.dp, bottom = 6.dp),
        )
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val t = LocalNolxTheme.current
    Box(
        modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(minOf(t.corner.value, 22f).dp + 4.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) { content() }
}

@Composable
fun NavRow(icon: ImageVector?, title: String, subtitle: String? = null, tint: Color? = null, onClick: () -> Unit) {
    val t = LocalNolxTheme.current
    Card {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Box(Modifier.size(38.dp).clip(CircleShape).background((tint ?: t.accent).copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = tint ?: t.accent, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = t.text, fontFamily = t.bodyFont, fontSize = 16.sp)
                if (subtitle != null) Text(subtitle, color = t.textDim, fontFamily = t.bodyFont, fontSize = 13.sp)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = t.textDim)
        }
    }
}

@Composable
fun SwitchRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    val t = LocalNolxTheme.current
    Card {
        Row(
            Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = t.text, fontFamily = t.bodyFont, fontSize = 16.sp)
                if (subtitle != null) Text(subtitle, color = t.textDim, fontFamily = t.bodyFont, fontSize = 13.sp)
            }
            Spacer(Modifier.width(10.dp))
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}

@Composable
fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    label: (Float) -> String,
    onChange: (Float) -> Unit,
) {
    val t = LocalNolxTheme.current
    var local by remember(value) { mutableFloatStateOf(value) }
    Card {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(title, color = t.text, fontFamily = t.bodyFont, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text(label(local), color = t.accent, fontFamily = t.bodyFont, fontSize = 15.sp)
            }
            Slider(
                value = local,
                onValueChange = { local = it },
                onValueChangeFinished = { onChange(local) },
                valueRange = range,
                steps = steps,
            )
        }
    }
}

@Composable
fun ChoiceRow(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    subtitle: String? = null,
    fontFor: ((String) -> FontFamily?)? = null,
    onSelect: (String) -> Unit,
) {
    val t = LocalNolxTheme.current
    var open by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.first == selected }?.second ?: selected
    Card {
        Row(
            Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = t.text, fontFamily = t.bodyFont, fontSize = 16.sp)
                if (subtitle != null) Text(subtitle, color = t.textDim, fontFamily = t.bodyFont, fontSize = 13.sp)
            }
            Text(current, color = t.accent, fontFamily = fontFor?.invoke(selected) ?: t.bodyFont, fontSize = 15.sp)
        }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                LazyColumn(Modifier.heightIn(max = 460.dp)) {
                    items(options) { (id, label) ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onSelect(id); open = false }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = id == selected, onClick = null)
                            Spacer(Modifier.width(10.dp))
                            Text(label, fontFamily = fontFor?.invoke(id), fontSize = 16.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton({ open = false }) { Text("Close") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipsRow(title: String?, options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val t = LocalNolxTheme.current
    Card {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            if (title != null) Text(title, color = t.text, fontFamily = t.bodyFont, fontSize = 16.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((id, label) in options) {
                    FilterChip(
                        selected = id == selected,
                        onClick = { onSelect(id) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = t.accent,
                            selectedLabelColor = if (t.accent.red * 0.3f + t.accent.green * 0.59f + t.accent.blue * 0.11f > 0.55f) Color.Black else Color.White,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun InfoText(text: String) {
    val t = LocalNolxTheme.current
    Text(text, color = t.textDim, fontFamily = t.bodyFont, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
}
