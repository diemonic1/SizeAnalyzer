package com.lokal.discat.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lokal.discat.DiscatApp
import com.lokal.discat.i18n.t

// Basic pieces copied from Video Player ui/Components.kt and ui/VideoDialogs.kt.

@Composable
fun IconBtn(icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Lk.text, size: Dp = 22.dp, enabled: Boolean = true) {
    Box(
        modifier.size(44.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size), tint = if (enabled) tint else Lk.subtle)
    }
}

@Composable
fun PillButton(text: String, filled: Boolean = false, enabled: Boolean = true, color: Color = Lk.accent, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(CircleShape)
            .then(if (filled) Modifier.background(if (enabled) color else Lk.card) else Modifier.border(1.dp, Lk.border2, CircleShape))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(text, style = Lk.sansStyle(14.sp, FontWeight.Medium, if (filled) Lk.onAccent else Lk.text))
    }
}

/** A text button of the top bar ("Выбрать все" / "Отменить все"). */
@Composable
fun TextBtn(text: String, onClick: () -> Unit) {
    Box(Modifier.clip(CircleShape).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(text, style = Lk.sansStyle(14.sp, FontWeight.Medium, Lk.accent))
    }
}

/** Back and home, as on Video Player's top bar (ui/App.kt TopBar). */
@Composable
fun BackHome() {
    IconBtn(Lucide.ArrowLeft, { Nav.back() })
    IconBtn(Lucide.House, { Nav.home() }, size = 20.dp)
}

/**
 * The top bar of every page (Video Player ui/App.kt): [left] (back and home by default), the title with an optional
 * subtitle, [actions] on the right, a 1dp line under it.
 */
@Composable
fun TopBar(title: String, subtitle: String? = null, left: (@Composable () -> Unit)? = { BackHome() }, actions: @Composable () -> Unit = {}) {
    Column(Modifier.background(Lk.surface).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (left != null) left() else Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(title, style = Lk.sansStyle(17.sp, FontWeight.SemiBold, Lk.white), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, style = Lk.monoStyle(11.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            actions()
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Lk.border))
    }
}

/**
 * A tile of the main page, drawn as Video Player's onboarding card (ui/Onboarding.kt StepCard): elevated, 12dp
 * corners, the icon in an accent square, the title; a tap anywhere opens [onClick].
 */
@Composable
fun Tile(title: String, icon: ImageVector, onClick: (() -> Unit)?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val accent = Lk.accent
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Lk.elevated)
            .border(1.dp, Lk.border, RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, Modifier.size(18.dp), tint = accent) }
            Spacer(Modifier.width(12.dp))
            Text(title, style = Lk.sansStyle(16.sp, FontWeight.SemiBold, Lk.white), modifier = Modifier.weight(1f))
            if (onClick != null) Icon(Lucide.ChevronRight, null, Modifier.size(18.dp), tint = Lk.muted)
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

/** A colour mark of a section (Video Player DataSettings: a 10dp square with 2dp corners). */
@Composable
fun ColorMark(color: Color) {
    Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(color))
}

/** A line "name ……… size" (Video Player DataSettings rows: the name in DM Sans, the size in DM Mono). */
@Composable
fun TileRow(name: String, value: String, modifier: Modifier = Modifier, dot: Color? = null, icon: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick) else Modifier).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            ColorMark(dot)
            Spacer(Modifier.width(8.dp))
        }
        if (icon != null) {
            icon()
            Spacer(Modifier.width(10.dp))
        }
        Text(name, style = Lk.sansStyle(14.sp, color = Lk.text), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, style = Lk.monoStyle(13.sp, Lk.text))
    }
}

/** A circle to tick (Video Player Watch later cards): white ring, accent fill with a check when ticked. */
@Composable
fun SelectCircle(selected: Boolean) {
    Box(
        Modifier.size(24.dp).clip(CircleShape)
            .background(if (selected) Lk.accent else Color.Transparent)
            .border(2.dp, if (selected) Lk.accent else Lk.muted, CircleShape),
        contentAlignment = Alignment.Center,
    ) { if (selected) Icon(Lucide.Check, null, Modifier.size(15.dp), tint = Lk.onAccent) }
}

/** An empty page's notice (Video Player LibraryScreen Notice): a bordered box with an icon, a title and a line. */
@Composable
fun Notice(icon: ImageVector, title: String, text: String? = null) {
    Column(
        Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(12.dp))
            .border(1.dp, Lk.border, RoundedCornerShape(12.dp)).padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(28.dp), tint = Lk.subtle)
        Text(title, style = Lk.sansStyle(14.sp, color = Lk.white), modifier = Modifier.padding(top = 12.dp))
        if (text != null) Text(text, style = Lk.sansStyle(12.sp, color = Lk.muted), modifier = Modifier.padding(top = 6.dp))
    }
}

/** A red box with what went wrong (Video Player Onboarding ErrorBox). */
@Composable
fun ErrorBox(text: String) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Lk.red.copy(alpha = 0.1f))
            .border(1.dp, Lk.red.copy(alpha = 0.3f), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(text, style = Lk.sansStyle(13.sp, color = Lk.red))
    }
}

/** A centred card over a dimmed screen; a tap outside closes it (Video Player VideoDialogs ConfirmDialog). */
@Composable
fun ConfirmDialog(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Lk.card)
                .border(1.dp, Lk.border, RoundedCornerShape(16.dp)).padding(18.dp),
        ) {
            Text(title, style = Lk.sansStyle(17.sp, FontWeight.SemiBold, Lk.white))
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

/** The buttons row at the bottom of a dialog: Cancel, then the action (filled). */
@Composable
fun DialogButtons(action: String, onCancel: () -> Unit, enabled: Boolean = true, onAction: () -> Unit) {
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        PillButton(t("Cancel"), onClick = onCancel)
        PillButton(action, filled = true, enabled = enabled, onClick = onAction)
    }
}

/** An outlined pill with a plus (Video Player Settings "Add a library"). */
@Composable
fun AddButton(text: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(CircleShape).border(1.dp, Lk.border2, CircleShape).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Lucide.Plus, null, Modifier.size(16.dp), tint = Lk.text)
        Spacer(Modifier.width(8.dp))
        Text(text, style = Lk.sansStyle(14.sp, FontWeight.Medium, Lk.text))
    }
}

/** A small label ("Уже установлено", "> 14 дней"). */
@Composable
fun Badge(text: String, color: Color) {
    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.15f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Text(text, style = Lk.sansStyle(11.sp, FontWeight.Medium, color))
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = Lk.label(), modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp))
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, style = Lk.sansStyle(13.sp, color = Lk.muted), modifier = modifier.padding(horizontal = 16.dp, vertical = 6.dp))
}

@Composable
fun EmptyText(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = Lk.sansStyle(14.sp, color = Lk.muted))
    }
}

/** A single-line text field in Lokal's style; [prefix] is drawn before the text (the dot of an extension). */
@Composable
fun LkTextField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String = "", prefix: String? = null) {
    BasicTextField(
        value, onChange, modifier,
        singleLine = true,
        textStyle = Lk.sansStyle(15.sp, color = Lk.white),
        cursorBrush = SolidColor(Lk.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(),
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Lk.bg)
                    .border(1.dp, Lk.border2, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (prefix != null) Text(prefix, style = Lk.sansStyle(15.sp, FontWeight.SemiBold, Lk.accent), modifier = Modifier.padding(end = 2.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, style = Lk.sansStyle(15.sp, color = Lk.subtle))
                    inner()
                }
            }
        },
    )
}

fun toast(text: String) = Toast.makeText(DiscatApp.instance, text, Toast.LENGTH_SHORT).show()
