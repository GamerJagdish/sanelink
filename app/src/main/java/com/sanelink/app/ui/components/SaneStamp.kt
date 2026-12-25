package com.sanelink.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.sanelink.app.R
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.rememberReducedMotion

/** The hero's "sane" cookie with a tick, spinning into place. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SaneStamp(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val spin = remember { Animatable(if (reducedMotion) 0f else -45f) }
    LaunchedEffect(Unit) { spin.animateTo(0f, motion.fastSpatial) }
    Box(
        modifier = modifier
            .size(32.dp)
            .graphicsLayer { rotationZ = spin.value }
            .clip(MaterialShapes.Cookie12Sided.toShape())
            .background(scheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = null,
            tint = scheme.onPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}
