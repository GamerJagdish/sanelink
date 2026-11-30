package com.sanelink.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.em
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.sanelink.app.R
import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.CustomRule
import com.sanelink.app.ui.theme.DisplayFont
import com.sanelink.app.ui.theme.GoogleSansCode
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.util.formatProviderName
import com.sanelink.app.util.providerMonogramKey
import kotlin.math.min

/** The ClearURLs catch-all provider: shown as "Every site", never under a letter. */
const val GLOBAL_RULES_ID = "globalRules"

enum class PatchState { NONE, BUNDLED, USER }

/** One built-in rule as the Rules tab shows it, worked out once per change of the rules. */
@Immutable
class CatalogEntry(
    val id: String,
    val title: String,
    val titleWrapped: String,
    val monogramKey: String,
    val letter: Char,
    val trackers: Int,
    val redirects: Boolean,
    val cleansPath: Boolean,
    val swapTo: String?,
    val patch: PatchState,
    /** Lower-case id, name and URL pattern, for name search. */
    val search: String
)

fun buildEntries(data: ClearUrlsData, bundled: Set<String>, user: Set<String>): List<CatalogEntry> =
    data.providers.map { (id, rule) ->
        val title = if (id == GLOBAL_RULES_ID) "Every site" else formatProviderName(id)
        val first = title.firstOrNull()?.uppercaseChar() ?: '#'
        CatalogEntry(
            id = id,
            title = title,
            titleWrapped = title.replace(".", ".​"),
            monogramKey = providerMonogramKey(id),
            letter = if (first.isLetter()) first else '#',
            trackers = rule.rules.size + rule.referralMarketing.size,
            redirects = rule.redirections.isNotEmpty(),
            cleansPath = rule.rawRules.isNotEmpty(),
            swapTo = rule.frontendSwaps.firstOrNull()?.to,
            patch = when (id) {
                in user -> PatchState.USER
                in bundled -> PatchState.BUNDLED
                else -> PatchState.NONE
            },
            search = "$id ${title} ${rule.urlPattern}".lowercase()
        )
    }.sortedBy { it.title.lowercase() }

internal val RuleOuterCorner = 28.dp
internal val RuleInnerCorner = 6.dp
internal val RuleSqueezeCorner = 14.dp

/**
 * The shell every Rules row shares with the Recent rows: a segmented group of rows on
 * surfaceBright (28dp ends, 6dp seams that round off a little while pressed), a slight press
 * squash, and an off state that sinks toward the sheet. All of it is read while drawing.
 */
@Composable
internal fun RuleRowShell(
    index: Int,
    count: Int,
    off: State<Float>,
    interaction: MutableInteractionSource,
    action: Modifier,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val motion = LocalMotionScheme.current
    val scheme = MaterialTheme.colorScheme
    val pressed by interaction.collectIsPressedAsState()
    val first = index == 0
    val last = index == count - 1
    val top = animateDpAsState(if (first) RuleOuterCorner else if (pressed) RuleSqueezeCorner else RuleInnerCorner, motion.fastSpatialSpec(), label = "rowTop")
    val bottom = animateDpAsState(if (last) RuleOuterCorner else if (pressed) RuleSqueezeCorner else RuleInnerCorner, motion.fastSpatialSpec(), label = "rowBottom")
    val scale = animateFloatAsState(if (pressed) 0.98f else 1f, motion.fastSpatial, label = "rowScale")
    val rowColor = scheme.surfaceBright
    val sheetColor = scheme.surfaceContainerHigh
    Row(
        verticalAlignment = Alignment.CenterVertically,
        content = content,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                shape = RoundedCornerShape(top.value, top.value, bottom.value, bottom.value)
                clip = true
            }
            .drawBehind { drawRect(lerp(rowColor, sheetColor, 0.5f * off.value)) }
            .heightIn(min = 72.dp)
            .then(action)
    )
}

/** A monogram that turns a notch forward or back each time [nudge] runs (pops when it can't turn). */
internal class NotchTurn(val turn: Animatable<Float, *>, val pop: Animatable<Float, *>) {
    var target = 0f
}

@Composable
internal fun rememberNotchTurn(): NotchTurn = remember { NotchTurn(Animatable(0f), Animatable(1f)) }

/** Turns [key]'s monogram a notch forward (or back) whenever [value] changes after the first time. */
@Composable
internal fun NotchOn(value: Boolean, key: String, forward: (Boolean) -> Boolean, notch: NotchTurn) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(value) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        if (reducedMotion) return@LaunchedEffect
        val step = monogramNotch(key)
        if (step == 0f) {
            notch.pop.animateTo(if (forward(value)) 1.06f else 0.94f, motion.fastSpatial)
            notch.pop.animateTo(1f, motion.fastSpatial)
        } else {
            notch.target += if (forward(value)) step else -step
            notch.turn.animateTo(notch.target, motion.defaultSpatial)
        }
    }
}

/** The tone of an off row: 0 on, 1 off, eased with the effects spring. */
@Composable
internal fun rememberOff(on: Boolean): State<Float> {
    val motion = LocalMotionScheme.current
    return animateFloatAsState(if (on) 0f else 1f, motion.defaultEffects, label = "ruleOff")
}

/** The plain words of a subline, joined for TalkBack. */
internal fun AnnotatedString.Builder.token(text: String, style: SpanStyle, plain: MutableList<String>) {
    if (plain.isNotEmpty()) append(" · ")
    withStyle(style) { append(text) }
    plain += text
}

/**
 * One calm line under a rule's name: what it does, in the app's colors (trackers tertiary,
 * links and other sites secondary, your own edit primary). Returns the line and its plain words.
 */
@Composable
private fun rememberRuleSubline(entry: CatalogEntry, hit: String?, hitMore: Int, links: Int?): Pair<AnnotatedString, String> {
    val scheme = MaterialTheme.colorScheme
    return remember(entry, hit, hitMore, links, scheme) {
        val plain = mutableListOf<String>()
        val semi = FontWeight.SemiBold
        val text = buildAnnotatedString {
            if (links != null && links > 0) {
                token(if (links == 1) "1 link" else "$links links", SpanStyle(color = scheme.secondary, fontWeight = semi), plain)
            }
            if (hit != null) {
                if (plain.isNotEmpty()) append(" · ")
                append("Strips ")
                val shown = if (hit.length > 18) hit.take(17) + "…" else hit
                withStyle(
                    SpanStyle(
                        fontFamily = GoogleSansCode, color = scheme.tertiary, fontWeight = semi,
                        textDecoration = TextDecoration.LineThrough
                    )
                ) { append(shown) }
                if (hitMore > 0) append(" +$hitMore")
                plain += "Strips $hit" + if (hitMore > 0) " and $hitMore more" else ""
            }
            when (entry.patch) {
                PatchState.USER -> token("Edited", SpanStyle(color = scheme.primary, fontWeight = semi), plain)
                PatchState.BUNDLED -> token("Patched", SpanStyle(color = scheme.onSurface, fontWeight = semi), plain)
                PatchState.NONE -> Unit
            }
            if (entry.trackers > 0) {
                token(
                    if (entry.trackers == 1) "1 tracker" else "${entry.trackers} trackers",
                    SpanStyle(color = scheme.tertiary, fontWeight = semi),
                    plain
                )
            }
            if (entry.redirects) token("unwraps links", SpanStyle(color = scheme.onSurfaceVariant), plain)
            if (entry.cleansPath) token("cleans paths", SpanStyle(color = scheme.onSurfaceVariant), plain)
            entry.swapTo?.let { token("opens on $it", SpanStyle(color = scheme.secondary, fontWeight = semi), plain) }
            if (plain.isEmpty()) token("No trackers listed", SpanStyle(color = scheme.onSurfaceVariant), plain)
        }
        // The line reads as a sentence: its first letter capitalised
        val capped = AnnotatedString(text.text.replaceFirstChar { it.uppercaseChar() }, text.spanStyles, text.paragraphStyles)
        capped to plain.joinToString(", ").replaceFirstChar { it.uppercaseChar() }
    }
}

/** The leading badge of the "Every site" rule: a flower with an asterisk, not a site's letter. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EverySiteBadge(size: Dp, notch: NotchTurn, off: State<Float>) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialShapes.Flower.toShape()
    val container = scheme.secondaryContainer
    val content = scheme.onSecondaryContainer
    val muted = scheme.surfaceContainerHighest
    val mutedContent = scheme.onSurfaceVariant
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(size)
                .graphicsLayer {
                    rotationZ = notch.turn.value
                    scaleX = notch.pop.value
                    scaleY = notch.pop.value
                    this.shape = shape
                    clip = true
                }
                .drawBehind { drawRect(lerp(container, muted, off.value)) }
        )
        Icon(
            painter = painterResource(R.drawable.ic_auto_fix_high),
            contentDescription = null,
            tint = lerp(content, mutedContent, off.value),
            modifier = Modifier.size(size * 0.45f)
        )
    }
}

/**
 * A built-in rule: the site's monogram, its name and one line of what it does, and a switch.
 * Tap opens the rule's page, which grows out of the row. Off, the row sinks toward the sheet,
 * the monogram greys and turns back a notch; on, it turns forward again. It also turns a notch
 * while its page is open.
 */
@Composable
fun ProviderRow(
    entry: CatalogEntry,
    index: Int,
    count: Int,
    on: Boolean,
    opened: Boolean,
    hit: String?,
    hitMore: Int,
    links: Int?,
    compact: Boolean,
    onToggle: (String, Boolean) -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    val off = rememberOff(on)
    val notch = rememberNotchTurn()
    NotchOn(on, entry.monogramKey, { it }, notch)
    NotchOn(opened, entry.monogramKey, { it }, notch)
    val (subline, plain) = rememberRuleSubline(entry, hit, hitMore, links)
    val interaction = remember { MutableInteractionSource() }
    val first = index == 0
    val last = index == count - 1
    val spoken = "${entry.title}, $plain" + if (on) "" else ", off"
    val badge = if (compact) 40.dp else 48.dp
    RuleRowShell(
        index = index,
        count = count,
        off = off,
        interaction = interaction,
        action = Modifier
            .clickable(interaction, ripple(), role = Role.Button, onClickLabel = "Open rule") { onOpen(entry.id) }
            .semantics {
                contentDescription = spoken
                customActions = listOf(
                    CustomAccessibilityAction(if (on) "Turn off" else "Turn on") { onToggle(entry.id, !on); true }
                )
            }
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 12.dp else 14.dp),
        // Its page grows out of the row (container transform)
        modifier = modifier.pageOrigin(
            PageOriginKeys.builtInRule(entry.id),
            cornerRadius = if (first || last) RuleOuterCorner else RuleInnerCorner,
            color = scheme.surfaceBright
        )
    ) {
        if (entry.id == GLOBAL_RULES_ID) {
            EverySiteBadge(badge, notch, off)
        } else {
            DomainMonogram(
                domain = entry.monogramKey,
                modifier = Modifier.clearAndSetSemantics { },
                size = badge,
                turn = { notch.turn.value },
                pop = { notch.pop.value },
                muted = { off.value }
            )
        }
        Spacer(Modifier.width(if (compact) 12.dp else 14.dp))
        Column(
            Modifier
                .weight(1f)
                .graphicsLayer { alpha = 1f - 0.4f * off.value }
                .clearAndSetSemantics { }
        ) {
            Text(
                text = entry.titleWrapped,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = if (!compact) 1 else if (fontScale >= 1.6f) 3 else 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subline,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = if (compact) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        ExpressiveSwitch(
            checked = on,
            onCheckedChange = { onToggle(entry.id, it) },
            modifier = Modifier.semantics { contentDescription = entry.title }
        )
    }
}

/**
 * The first row of the Built-in sheet: every built-in rule at once. Its shape follows the
 * hero's (all on, some off, all off in neutral grey), and its switch shows a dash while only
 * some rules are on. The whole row is the switch.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MasterRuleRow(
    index: Int,
    count: Int,
    allOn: Boolean,
    anyOn: Boolean,
    offCount: Int,
    compact: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val off = rememberOff(anyOn)
    val interaction = remember { MutableInteractionSource() }
    val partial = anyOn && !allOn
    val motion = LocalMotionScheme.current
    val shapeColor by animateColorAsState(
        if (anyOn) scheme.primaryContainer else scheme.surfaceContainerHighest, motion.defaultColorEffects, label = "masterShape"
    )
    val iconColor by animateColorAsState(
        if (anyOn) scheme.onPrimaryContainer else scheme.onSurfaceVariant, motion.defaultColorEffects, label = "masterIcon"
    )
    val state = when {
        allOn -> "On"
        partial -> "Partly on, $offCount off"
        else -> "Off"
    }
    RuleRowShell(
        index = index,
        count = count,
        off = remember { mutableFloatStateOf(0f) },
        interaction = interaction,
        action = Modifier
            .toggleable(value = anyOn, interactionSource = interaction, indication = ripple(), role = Role.Switch) { onToggle() }
            .semantics {
                contentDescription = "All built-in rules"
                stateDescription = state
            }
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 12.dp else 14.dp),
        modifier = modifier
    ) {
        MorphingShape(
            shape = when {
                allOn -> MaterialShapes.Cookie12Sided
                partial -> MaterialShapes.Cookie9Sided
                else -> MaterialShapes.Boom
            },
            color = shapeColor,
            modifier = Modifier.size(if (compact) 40.dp else 48.dp),
            turnDegrees = 60f
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_shield),
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(if (compact) 12.dp else 14.dp))
        Text(
            text = "All built-in rules",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .graphicsLayer { alpha = 1f - 0.4f * off.value }
                .clearAndSetSemantics { }
        )
        Spacer(Modifier.width(12.dp))
        ExpressiveSwitch(
            checked = anyOn,
            onCheckedChange = null,
            thumbIcon = if (partial) R.drawable.ic_remove else null,
            modifier = Modifier.clearAndSetSemantics { }
        )
    }
}

/**
 * A custom rule: its site's monogram, name, what it matches (in the code face) and what it
 * does, a switch and a quiet delete button. Tap opens the editor, which grows out of the row.
 */
@Composable
fun CustomRuleRow(
    rule: CustomRule,
    index: Int,
    count: Int,
    on: Boolean,
    opened: Boolean,
    compact: Boolean,
    onToggle: (String, Boolean) -> Unit,
    onEdit: (CustomRule) -> Unit,
    onAskDelete: (CustomRule) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val off = rememberOff(on)
    val notch = rememberNotchTurn()
    val key = remember(rule.matchDomain, rule.name) { providerMonogramKey(rule.matchDomain ?: rule.name) }
    NotchOn(on, key, { it }, notch)
    NotchOn(opened, key, { it }, notch)
    val interaction = remember { MutableInteractionSource() }
    val first = index == 0
    val last = index == count - 1
    val (third, thirdPlain) = remember(rule, scheme) {
        val plain = mutableListOf<String>()
        val semi = FontWeight.SemiBold
        val text = buildAnnotatedString {
            val n = rule.stripParameters.size
            if (n > 0) token(if (n == 1) "1 tracker" else "$n trackers", SpanStyle(color = scheme.tertiary, fontWeight = semi), plain)
            when {
                !rule.swapToDomain.isNullOrBlank() ->
                    token("opens on ${rule.swapToDomain}", SpanStyle(color = scheme.secondary, fontWeight = semi), plain)
                !rule.rewritePattern.isNullOrBlank() && !rule.rewriteReplacement.isNullOrBlank() ->
                    token("rewrites links", SpanStyle(color = scheme.secondary), plain)
            }
            if (!rule.keepBuiltInCleaning) token("replaces built-in", SpanStyle(color = scheme.onSurfaceVariant), plain)
        }
        val capped = AnnotatedString(text.text.replaceFirstChar { it.uppercaseChar() }, text.spanStyles, text.paragraphStyles)
        capped to plain.joinToString(", ")
    }
    val target = rule.matchDomain ?: rule.urlPattern
    val spoken = listOf(rule.name, target, thirdPlain).filter { it.isNotBlank() }.joinToString(", ") + if (on) "" else ", off"
    RuleRowShell(
        index = index,
        count = count,
        off = off,
        interaction = interaction,
        action = Modifier
            .clickable(interaction, ripple(), role = Role.Button, onClickLabel = "Edit rule") { onEdit(rule) }
            .semantics {
                contentDescription = spoken
                customActions = listOf(
                    CustomAccessibilityAction(if (on) "Turn off" else "Turn on") { onToggle(rule.id, !on); true },
                    CustomAccessibilityAction("Delete rule") { onAskDelete(rule); true }
                )
            }
            .padding(start = if (compact) 12.dp else 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        modifier = modifier.pageOrigin(
            PageOriginKeys.customRule(rule.id),
            cornerRadius = if (first || last) RuleOuterCorner else RuleInnerCorner,
            color = scheme.surfaceBright
        )
    ) {
        DomainMonogram(
            domain = key,
            modifier = Modifier.clearAndSetSemantics { },
            size = if (compact) 40.dp else 48.dp,
            turn = { notch.turn.value },
            pop = { notch.pop.value },
            muted = { off.value }
        )
        Spacer(Modifier.width(if (compact) 12.dp else 14.dp))
        Column(
            Modifier
                .weight(1f)
                .graphicsLayer { alpha = 1f - 0.4f * off.value }
                .clearAndSetSemantics { }
        ) {
            Text(
                text = rule.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = target,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = GoogleSansCode),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis
            )
            if (third.text.isNotEmpty()) {
                Text(
                    text = third,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSwitch(
                checked = on,
                onCheckedChange = { onToggle(rule.id, it) },
                modifier = Modifier.semantics { contentDescription = rule.name }
            )
            // Quiet on purpose: deleting asks first, and only that dialog uses the error color
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                PressableSurface(
                    onClick = { onAskDelete(rule) },
                    color = scheme.surfaceContainerHighest,
                    contentColor = scheme.onSurfaceVariant,
                    restingCorner = 20,
                    modifier = Modifier
                        .size(40.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Delete ${rule.name}"
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_delete), contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

/** The Custom page's first item: adding a rule, in the list rather than floating over it. */
@Composable
fun AddRulePill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    PressableSurface(
        onClick = onClick,
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
        restingCorner = 24,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            // The editor grows out of the pill (container transform)
            .pageOrigin(PageOriginKeys.ADD_CUSTOM_RULE, cornerRadius = 24.dp, color = scheme.primaryContainer)
            .semantics {
                role = Role.Button
                contentDescription = "Add custom rule"
            }
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add custom rule", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

/** A big letter heading the rules under it; tapping it opens the letter picker. */
@Composable
fun RuleLetterHead(letter: Char, count: Int, first: Boolean, gutter: Dp, onJump: () -> Unit, modifier: Modifier = Modifier) {
    val fontScale = LocalDensity.current.fontScale
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Jump to letter", onClick = onJump)
            .clearAndSetSemantics {
                heading()
                contentDescription = if (count == 1) "$letter, 1 rule" else "$letter, $count rules"
                onClick("Jump to letter") { onJump(); true }
            }
            .heightIn(min = 48.dp)
            .padding(start = gutter + 8.dp, end = gutter, top = if (first) 4.dp else 24.dp, bottom = 10.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Text(
            text = letter.toString(),
            style = TextStyle(
                fontFamily = DisplayFont,
                fontWeight = FontWeight(900),
                fontSize = (26f * min(fontScale, 1.3f) / fontScale).sp,
                lineHeight = 1.15.em,
                letterSpacing = (-0.5).sp
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Picks a letter to jump to: every letter that heads rules, the current one filled. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JumpToDialog(letters: List<Pair<Char, Int>>, current: Char?, onPick: (Char) -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    BasicAlertDialog(onDismissRequest = onDismiss, properties = DialogProperties()) {
        Surface(shape = RoundedCornerShape(40.dp), color = scheme.surfaceContainerHigh) {
            Column(Modifier.padding(24.dp)) {
                Text(
                    "Jump to",
                    style = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight(900), fontSize = 24.sp),
                    color = scheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(16.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    letters.forEach { (letter, n) ->
                        val picked = letter == current
                        PressableSurface(
                            onClick = { onPick(letter) },
                            color = if (picked) scheme.secondary else scheme.surfaceContainerHighest,
                            contentColor = if (picked) scheme.onSecondary else scheme.onSurface,
                            restingCorner = 24,
                            modifier = Modifier
                                .size(48.dp)
                                .semantics {
                                    contentDescription = if (n == 1) "$letter, 1 rule" else "$letter, $n rules"
                                    selected = picked
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(letter.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Nothing matches: a ghost, what wasn't found, and one way forward (the other page's matches,
 * all rules, or an example of what to search).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RulesNoMatches(title: String, body: String?, action: String?, onAction: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val ghost = MaterialShapes.Ghostish.toShape()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 40.dp, end = 40.dp, top = 32.dp, bottom = 24.dp)
    ) {
        Box(
            Modifier
                .size(88.dp)
                .graphicsLayer {
                    shape = ghost
                    clip = true
                }
                .drawBehind { drawRect(scheme.surfaceContainerHighest) },
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight(900), fontSize = 24.sp, lineHeight = 28.sp),
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 24.sp)
        )
        if (body != null) {
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            PressableSurface(
                onClick = onAction,
                color = scheme.secondary,
                contentColor = scheme.onSecondary,
                restingCorner = 20,
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .semantics { role = Role.Button }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)) {
                    Text(action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(4.dp))
                    Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** No custom rules yet: a flower that lands once, and what a custom rule is for. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CustomEmpty(minHeight: Dp, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val land = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) { land.animateTo(1f, motion.slowSpatial) }
    val shape = MaterialShapes.Flower.toShape()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .padding(horizontal = 40.dp, vertical = 24.dp)
    ) {
        if (minHeight >= 300.dp) {
            Box(
                Modifier
                    .size(120.dp)
                    .graphicsLayer {
                        val t = land.value
                        scaleX = 0.8f + 0.2f * t
                        scaleY = 0.8f + 0.2f * t
                        rotationZ = 45f * t
                        this.shape = shape
                        clip = true
                    }
                    .drawBehind { drawRect(scheme.secondaryContainer) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.ic_auto_fix_high),
                    contentDescription = null,
                    tint = scheme.onSecondaryContainer,
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer { rotationZ = -45f * land.value }
                )
            }
            Spacer(Modifier.height(20.dp))
        }
        Text(
            text = "No custom rules yet",
            style = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight(900), fontSize = 28.sp, lineHeight = 32.sp),
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 28.sp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Add your own rule to strip trackers or open links on another site.",
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
