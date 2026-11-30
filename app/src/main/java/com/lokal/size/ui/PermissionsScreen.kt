package com.lokal.size.ui

import com.lokal.size.i18n.t
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokal.size.data.Perms

/**
 * First start (task, part 6), laid out as Video Player's onboarding (ui/Onboarding.kt): the steps as chips on top,
 * one card at a time. A step given earlier is skipped; MainActivity.onResume checks them again.
 */
@Composable
fun PermissionsScreen() {
    val context = LocalContext.current
    val legacy = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { Perms.refresh(context) }
    val step = if (!Perms.files) 0 else 1
    Column(Modifier.fillMaxSize()) {
        TopBar("Size Analyzer", left = null)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Steps(step)
            key(step) {
                if (step == 0) {
                    StepCard(Lucide.HardDrive, t("Access to all files")) {
                        Body(t("To find all the files, count the categories and delete the files you pick, the app needs access to all files."))
                        Note(t("A system screen opens: turn on the switch next to Size Analyzer and come back."))
                        PillButton(t("Allow"), filled = true) {
                            if (Build.VERSION.SDK_INT >= 30) Perms.openFilesSettings(context) else legacy.launch(Perms.legacyPermissions)
                        }
                    }
                } else {
                    StepCard(Lucide.ChartPie, t("Usage data access")) {
                        Body(t("To know the size and cache of apps and when they were last opened."))
                        Note(t("A system list opens: find Size Analyzer, allow access and come back."))
                        PillButton(t("Allow"), filled = true) { Perms.openUsageSettings(context) }
                    }
                }
            }
        }
    }
}

/** The first-start steps: English phrases, shown through t(). */
val PERMISSION_STEPS = listOf("Files", "Usage")

@Composable
private fun Steps(current: Int) {
    val accent = Lk.accent
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        PERMISSION_STEPS.forEachIndexed { i, label ->
            val done = i < current
            val active = i == current
            val color = if (active || done) accent else Lk.muted
            Row(
                Modifier
                    .clip(CircleShape)
                    .then(if (active) Modifier.background(accent.copy(alpha = 0.15f)) else Modifier)
                    .border(1.dp, if (active) accent.copy(alpha = 0.5f) else if (done) accent.copy(alpha = 0.3f) else Lk.border, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (done) Icon(Lucide.Check, null, Modifier.size(12.dp), tint = color)
                else Text("${i + 1}", style = Lk.monoStyle(11.sp, color))
                Spacer(Modifier.width(5.dp))
                Text(t(label).uppercase(), style = Lk.label(color = color))
            }
        }
    }
}

/** A step's card: the icon in an accent square, the title, then the step's own content (Video Player StepCard). */
@Composable
private fun StepCard(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    val accent = Lk.accent
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Lk.elevated)
            .border(1.dp, Lk.border, RoundedCornerShape(12.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, Modifier.size(20.dp), tint = accent) }
            Spacer(Modifier.width(12.dp))
            Text(title, style = Lk.sansStyle(17.sp, FontWeight.SemiBold, Lk.white))
        }
        content()
    }
}

@Composable
private fun Body(text: String) = Text(text, style = Lk.sansStyle(14.sp, color = Lk.text))

@Composable
private fun Note(text: String) = Text(text, style = Lk.sansStyle(12.sp, color = Lk.muted))
