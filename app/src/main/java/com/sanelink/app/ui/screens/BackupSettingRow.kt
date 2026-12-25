package com.sanelink.app.ui.screens

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sanelink.app.R
import com.sanelink.app.ui.components.dock.DockMessage
import com.sanelink.app.ui.components.dock.LocalDock
import com.sanelink.app.SaneLinkApp
import com.sanelink.app.core.backup.BackupCodec
import com.sanelink.app.core.backup.BackupParseResult
import com.sanelink.app.core.backup.SaneLinkBackup
import com.sanelink.app.service.ClipboardCleaner
import com.sanelink.app.ui.components.NotOff
import com.sanelink.app.ui.components.PressableSurface
import com.sanelink.app.ui.components.RuleRowShell
import com.sanelink.app.ui.components.ShapeBadge
import com.sanelink.app.ui.components.SheetDialog
import com.sanelink.app.ui.components.SheetOptionRow
import com.sanelink.app.ui.components.token
import com.sanelink.app.ui.theme.GoogleSansCode
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.util.clipboardText
import com.sanelink.app.util.performConfirmHapticIfEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Backup" on the Settings sheet: what a backup would hold, counted live, over a joined
 * Export | Import pair. A backup goes out as text (copied to the clipboard) or a .json file,
 * and comes back the same two ways; the badge pops on every success. [savedLinks] is how many
 * recent links this phone has, for what "Replace all" would delete.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BackupSettingRow(index: Int, count: Int, savedLinks: Int, modifier: Modifier = Modifier, compact: Boolean = false) {
    val context = LocalContext.current
    val dock = LocalDock.current

    /** Says how it went in the dock above the bar (a toast if there is none). */
    fun say(text: String, icon: Int) {
        dock?.show(DockMessage.Note(text, icon)) ?: Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }
    val app = SaneLinkApp.instance
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val fontScale = LocalDensity.current.fontScale

    // Saved, so a theme change or rotation keeps the open dialog
    var showExport by rememberSaveable { mutableStateOf(false) }
    var showImport by rememberSaveable { mutableStateOf(false) }
    var showPaste by rememberSaveable { mutableStateOf(false) }
    var pending by rememberSaveable(stateSaver = PendingBackupSaver) { mutableStateOf(null) }

    // Null until all three have loaded, so the line never flashes "Settings only"
    val inventoryFlow = remember(app) {
        combine(app.preferences.customRules, app.preferences.userPatches, app.preferences.disabledProviderIds) { rules, patches, off ->
            Triple(rules.size, patches.size, off.size)
        }
    }
    val inventory by inventoryFlow.collectAsState(initial = null)

    val pop = remember { Animatable(1f) }
    fun succeeded() {
        if (!reducedMotion) {
            scope.launch {
                pop.animateTo(1.08f, motion.fastSpatial)
                pop.animateTo(1f, motion.fastSpatial)
            }
        }
        scope.launch { context.performConfirmHapticIfEnabled() }
    }

    fun handleParsed(result: BackupParseResult) {
        when (result) {
            is BackupParseResult.Success -> pending = result.backup
            is BackupParseResult.Error -> say(result.message, R.drawable.ic_info)
        }
    }

    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = writeBackupTo(context, uri, BackupCodec.encode(app.preferences.exportBackup()))
            if (ok) say("Backup saved", R.drawable.ic_download) else say("Couldn't save the file", R.drawable.ic_info)
            if (ok) succeeded()
        }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = readBackupFrom(context, uri)
            if (text == null) {
                say("Couldn't read that file", R.drawable.ic_info)
            } else {
                handleParsed(BackupCodec.decode(text))
            }
        }
    }

    val (line, linePlain) = remember(inventory, scheme) {
        val counts = inventory ?: return@remember AnnotatedString("") to ""
        val (rules, edited, off) = counts
        val plain = mutableListOf<String>()
        val strong = SpanStyle(color = scheme.primary, fontWeight = FontWeight.SemiBold)
        val quiet = SpanStyle(color = scheme.onSurfaceVariant)
        val text = buildAnnotatedString {
            if (rules > 0) token(if (rules == 1) "1 custom rule" else "$rules custom rules", strong, plain)
            if (edited > 0) token(if (edited == 1) "1 edited rule" else "$edited edited rules", strong, plain)
            if (off > 0) token(if (off == 1) "1 rule off" else "$off rules off", quiet, plain)
            token(if (plain.isEmpty()) "settings only" else "settings", quiet, plain)
        }
        // The line reads as a sentence: its first letter capitalised
        AnnotatedString(text.text.replaceFirstChar { it.uppercaseChar() }, text.spanStyles, text.paragraphStyles) to
            plain.joinToString(", ").replaceFirstChar { it.uppercaseChar() }
    }

    val interaction = remember { MutableInteractionSource() }
    RuleRowShell(
        index = index,
        count = count,
        off = NotOff,
        interaction = interaction,
        action = Modifier,
        modifier = modifier
    ) {
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 12.dp else 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = if (linePlain.isEmpty()) "Backup" else "Backup, $linePlain"
                }
            ) {
                ShapeBadge(
                    polygon = MaterialShapes.ClamShell,
                    container = scheme.primaryContainer,
                    content = scheme.onPrimaryContainer,
                    icon = R.drawable.ic_backup,
                    size = if (compact) 40.dp else 48.dp,
                    pop = { pop.value }
                )
                Spacer(Modifier.width(if (compact) 12.dp else 14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Backup",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface
                    )
                    if (line.text.isNotEmpty()) {
                        Text(text = line, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val half = (maxWidth - 6.dp) / 2
                val stacked = half < 96.dp || fontScale >= 1.6f
                val showIcons = (if (stacked) maxWidth else half) >= 120.dp
                val export: @Composable (Modifier) -> Unit = { m ->
                    JoinedAction(
                        text = "Export",
                        icon = R.drawable.ic_upload,
                        showIcon = showIcons,
                        atStart = true,
                        stacked = stacked,
                        color = scheme.primary,
                        contentColor = scheme.onPrimary,
                        onClick = { showExport = true },
                        modifier = m
                    )
                }
                val importAction: @Composable (Modifier) -> Unit = { m ->
                    JoinedAction(
                        text = "Import",
                        icon = R.drawable.ic_download,
                        showIcon = showIcons,
                        atStart = false,
                        stacked = stacked,
                        color = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer,
                        onClick = { showImport = true },
                        modifier = m
                    )
                }
                if (stacked) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        export(Modifier.fillMaxWidth())
                        importAction(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        export(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        importAction(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }

    if (showExport) {
        SheetDialog(
            title = "Export backup",
            onDismiss = { showExport = false },
            body = "Recent links aren't included.",
            footer = { TextButton(onClick = { showExport = false }) { Text("Cancel") } }
        ) {
            SheetOptionRow(
                index = 0,
                count = 2,
                polygon = MaterialShapes.Square,
                badge = scheme.primaryContainer,
                onBadge = scheme.onPrimaryContainer,
                icon = R.drawable.ic_content_copy,
                title = "Copy as text",
                line = null,
                onClick = {
                    showExport = false
                    scope.launch {
                        // Written as SaneLink's own clipboard content, so auto-clean won't touch it
                        val ok = ClipboardCleaner.writeOwnClip(context, BackupCodec.encode(app.preferences.exportBackup()))
                        // The clipboard only takes so much text; a file has no such limit
                        if (ok) say("Backup copied", R.drawable.ic_content_copy) else say("Too big to copy, save to file", R.drawable.ic_info)
                        if (ok) succeeded()
                    }
                }
            )
            SheetOptionRow(
                index = 1,
                count = 2,
                polygon = MaterialShapes.Slanted,
                badge = scheme.primaryContainer,
                onBadge = scheme.onPrimaryContainer,
                icon = R.drawable.ic_download,
                title = "Save to file",
                line = null,
                onClick = {
                    showExport = false
                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    saveFile.launch("sanelink-backup-$date.json")
                }
            )
        }
    }

    if (showImport) {
        SheetDialog(
            title = "Import backup",
            onDismiss = { showImport = false },
            footer = { TextButton(onClick = { showImport = false }) { Text("Cancel") } }
        ) {
            SheetOptionRow(
                index = 0,
                count = 2,
                polygon = MaterialShapes.Square,
                badge = scheme.primaryContainer,
                onBadge = scheme.onPrimaryContainer,
                icon = R.drawable.ic_text_fields,
                title = "Paste text",
                line = null,
                onClick = {
                    showImport = false
                    showPaste = true
                }
            )
            SheetOptionRow(
                index = 1,
                count = 2,
                polygon = MaterialShapes.Slanted,
                badge = scheme.primaryContainer,
                onBadge = scheme.onPrimaryContainer,
                icon = R.drawable.ic_upload,
                title = "Choose file",
                line = null,
                onClick = {
                    showImport = false
                    openFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }
            )
        }
    }

    if (showPaste) {
        PasteBackupDialog(
            onImport = { text ->
                showPaste = false
                handleParsed(BackupCodec.decode(text))
            },
            onDismiss = { showPaste = false }
        )
    }

    pending?.let { backup ->
        SheetDialog(
            title = "Import this backup?",
            onDismiss = { pending = null },
            body = "It has ${BackupCodec.summary(backup)}.",
            footer = { TextButton(onClick = { pending = null }) { Text("Cancel") } }
        ) {
            SheetOptionRow(
                index = 0,
                count = 2,
                polygon = MaterialShapes.Square,
                badge = scheme.primaryContainer,
                onBadge = scheme.onPrimaryContainer,
                icon = R.drawable.ic_add,
                title = "Add to mine",
                line = "Keeps your rules, adds or updates the backup's",
                onClick = {
                    pending = null
                    scope.launch {
                        app.preferences.importBackup(backup, replace = false)
                        say("Backup added", R.drawable.ic_upload)
                        succeeded()
                    }
                }
            )
            // The one destructive choice here, so the only one in the error color
            SheetOptionRow(
                index = 1,
                count = 2,
                polygon = MaterialShapes.Slanted,
                badge = scheme.errorContainer,
                onBadge = scheme.onErrorContainer,
                icon = R.drawable.ic_refresh,
                title = "Replace all",
                line = replaceLine(linksLost(backup.settings.historyLimit, savedLinks), savedLinks),
                titleColor = scheme.error,
                onClick = {
                    pending = null
                    scope.launch {
                        app.preferences.importBackup(backup, replace = true)
                        say("Setup replaced from backup", R.drawable.ic_upload)
                        succeeded()
                    }
                }
            )
        }
    }
}

/**
 * What "Replace all" does. The backup's "Keep" setting comes along, so with a lower one it also
 * deletes [lost] of the phone's [saved] recent links.
 */
internal fun replaceLine(lost: Int, saved: Int): String {
    val setup = "The backup becomes your whole setup, settings included"
    return when {
        lost <= 0 -> setup
        saved == 1 -> "$setup. 1 recent link will be deleted."
        lost == saved -> "$setup. All $saved recent links will be deleted."
        lost == 1 -> "$setup. 1 older recent link will be deleted."
        else -> "$setup. $lost older recent links will be deleted."
    }
}

/**
 * One half of the joined Export | Import pair: the outer corners round, the seam corners
 * nearly square (rounding off a little while pressed). Labels wrap rather than cut off.
 */
@Composable
private fun JoinedAction(
    text: String,
    @DrawableRes icon: Int,
    showIcon: Boolean,
    atStart: Boolean,
    stacked: Boolean,
    color: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val inner = animateDpAsState(if (pressed) 14.dp else 8.dp, motion.fastSpatialSpec(), label = "joinedInner")
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, motion.fastSpatial, label = "joinedScale")
    val outer = 20.dp
    // Built while drawing from the animated seam corner, so a press doesn't recompose the
    // button every frame
    fun shapeNow(): RoundedCornerShape {
        val seam = inner.value
        return when {
            stacked && atStart -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomEnd = seam, bottomStart = seam)
            stacked -> RoundedCornerShape(topStart = seam, topEnd = seam, bottomEnd = outer, bottomStart = outer)
            atStart -> RoundedCornerShape(topStart = outer, topEnd = seam, bottomEnd = seam, bottomStart = outer)
            else -> RoundedCornerShape(topStart = seam, topEnd = outer, bottomEnd = outer, bottomStart = seam)
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shape = shapeNow()
                clip = true
            }
            .drawBehind { drawRect(color) }
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button, onClick = onClick)
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (showIcon) {
                    Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun PasteBackupDialog(onImport: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var text by rememberSaveable(stateSaver = BackupTextSaver) { mutableStateOf("") }
    SheetDialog(
        title = "Paste backup",
        onDismiss = onDismiss,
        contentSpacing = 12.dp,
        footer = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            TextButton(onClick = { onImport(text) }, enabled = text.isNotBlank()) {
                Text("Import", fontWeight = FontWeight.Bold)
            }
        }
    ) {
        val textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = GoogleSansCode)
        TextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Backup text") },
            placeholder = { Text("{ \"format\": \"sanelink-backup\", … }", style = textStyle) },
            textStyle = textStyle,
            shape = TextFieldDefaults.roundedShape,
            colors = TextFieldDefaults.tonalColors(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 240.dp)
        )
        PressableSurface(
            onClick = {
                text = context.clipboardText()
            },
            color = scheme.surfaceContainerHighest,
            contentColor = scheme.onSurface,
            restingCorner = 20,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { role = Role.Button }
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Paste from clipboard", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
    }
}

/**
 * The longest text kept while Android recreates the screen. Everything an app saves goes through
 * one 1 MB transaction, at two bytes a letter, and more than that crashes it.
 */
internal const val MAX_SAVED_BACKUP_TEXT = 100_000

/** Keeps pasted backup text through a theme change or rotation; a very long one has to be pasted again. */
internal val BackupTextSaver: Saver<String, String> = Saver(
    save = { text -> text.takeIf { it.length <= MAX_SAVED_BACKUP_TEXT } },
    restore = { it }
)

/** Keeps the backup waiting for "Import this backup?" as its text; a very big one closes the question. */
internal val PendingBackupSaver: Saver<SaneLinkBackup?, String> = Saver(
    save = { backup -> backup?.let(BackupCodec::encode)?.takeIf { it.length <= MAX_SAVED_BACKUP_TEXT } },
    restore = { text -> (BackupCodec.decode(text) as? BackupParseResult.Success)?.backup }
)

private suspend fun writeBackupTo(context: Context, uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null
    }.getOrDefault(false)
}

private suspend fun readBackupFrom(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
    }.getOrNull()
}
