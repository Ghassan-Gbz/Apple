package com.gbz.os.launcher

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gbz.os.R
import com.gbz.os.core.datastore.K
import com.gbz.os.core.designsystem.*
import com.gbz.os.developer.isDefaultHome

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val p = LocalGbz.current
    val container = LocalContainer.current
    val context = LocalContext.current
    val motion = LocalMotion.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    val tick = rememberResumeTick()
    val isDefault = remember(tick) { isDefaultHome(context) }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun chooseDefault() {
        var launched = false
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                runCatching { roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME)); launched = true }
            }
        }
        if (!launched && !isDefault) container.system.openHomeSettings()
    }

    GbzBackdrop {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(GbzSpacing.xl)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                repeat(4) { i ->
                    Box(Modifier.padding(4.dp).size(if (i == step) 22.dp else 8.dp, 8.dp).clip(CircleShape).background(if (i <= step) p.highlight else p.glass))
                }
            }
            AnimatedContent(
                targetState = step, modifier = Modifier.weight(1f).fillMaxWidth(), label = "onboarding",
                transitionSpec = {
                    if (motion.enabled) (slideInHorizontally(androidx.compose.animation.core.tween(motion.duration(GbzMotion.NORMAL))) { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut())
                    else fadeIn(androidx.compose.animation.core.snap()) togetherWith fadeOut(androidx.compose.animation.core.snap())
                },
            ) { s ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    when (s) {
                        0 -> {
                            GbzLogo(132.dp)
                            Spacer(Modifier.height(GbzSpacing.xl))
                            Text(stringResource(R.string.onboarding_welcome_title), style = MaterialTheme.typography.headlineLarge, color = p.textPrimary, textAlign = TextAlign.Center)
                            Text(stringResource(R.string.tagline), style = MaterialTheme.typography.titleMedium, color = p.highlight)
                            Spacer(Modifier.height(GbzSpacing.md))
                            Text(stringResource(R.string.onboarding_welcome_body), style = MaterialTheme.typography.bodyLarge, color = p.textSecondary, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(GbzSpacing.lg))
                            Text(stringResource(R.string.developed_by), style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                        }
                        1 -> {
                            Text(stringResource(R.string.onboarding_personalize_title), style = MaterialTheme.typography.headlineMedium, color = p.textPrimary)
                            Text(stringResource(R.string.onboarding_personalize_body), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(GbzSpacing.lg))
                            GbzTextField(name, { name = it.take(24) }, "Your name (optional)", imeAction = androidx.compose.ui.text.input.ImeAction.Done)
                            Spacer(Modifier.height(GbzSpacing.lg))
                            Row(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.sm), modifier = Modifier.fillMaxWidth()) {
                                GbzThemes.all.take(5).forEach { t ->
                                    val sel = t.id == LocalSettings.current.themeId
                                    Box(
                                        Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(GbzRadius.md))
                                            .background(Brush.linearGradient(listOf(t.backgroundAlt, t.accent)))
                                            .border(if (sel) 3.dp else 1.dp, if (sel) p.textPrimary else p.border, RoundedCornerShape(GbzRadius.md))
                                            .bounceClick({ container.settings.put(K.themeId, t.id) }),
                                    )
                                }
                            }
                            Spacer(Modifier.height(GbzSpacing.sm))
                            Row(horizontalArrangement = Arrangement.spacedBy(GbzSpacing.sm), modifier = Modifier.fillMaxWidth()) {
                                GbzThemes.all.drop(5).forEach { t ->
                                    val sel = t.id == LocalSettings.current.themeId
                                    Box(
                                        Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(GbzRadius.md))
                                            .background(Brush.linearGradient(listOf(t.backgroundAlt, t.accent)))
                                            .border(if (sel) 3.dp else 1.dp, if (sel) p.textPrimary else p.border, RoundedCornerShape(GbzRadius.md))
                                            .bounceClick({ container.settings.put(K.themeId, t.id) }),
                                    )
                                }
                            }
                        }
                        2 -> {
                            Icon(if (isDefault) Icons.Rounded.CheckCircle else Icons.Rounded.Home, null, tint = if (isDefault) p.success else p.highlight, modifier = Modifier.size(64.dp))
                            Spacer(Modifier.height(GbzSpacing.md))
                            Text(stringResource(R.string.onboarding_default_title), style = MaterialTheme.typography.headlineMedium, color = p.textPrimary, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(GbzSpacing.sm))
                            Text(if (isDefault) "GBZ OS is your default home app." else stringResource(R.string.onboarding_default_body), style = MaterialTheme.typography.bodyLarge, color = p.textSecondary, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(GbzSpacing.xl))
                            if (!isDefault) PrimaryButton(stringResource(R.string.onboarding_default_button), ::chooseDefault)
                            Spacer(Modifier.height(GbzSpacing.sm))
                            Text("You can skip this and set it later from Android Settings → Apps → Default apps → Home app.", style = MaterialTheme.typography.bodySmall, color = p.textSecondary, textAlign = TextAlign.Center)
                        }
                        else -> {
                            Text(stringResource(R.string.onboarding_permissions_title), style = MaterialTheme.typography.headlineMedium, color = p.textPrimary)
                            Spacer(Modifier.height(GbzSpacing.sm))
                            Text(stringResource(R.string.onboarding_permissions_body), style = MaterialTheme.typography.bodyLarge, color = p.textSecondary, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(GbzSpacing.xl))
                            if (Build.VERSION.SDK_INT >= 33) GhostButton("Allow notifications (optional)", { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) })
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (step > 0) GhostButton(stringResource(R.string.action_back), { step-- }) else Spacer(Modifier.width(1.dp))
                if (step < 3) PrimaryButton(if (step == 2 && !isDefault) stringResource(R.string.action_skip) else stringResource(R.string.action_continue), {
                    if (step == 1) container.settings.put(K.userName, name.trim())
                    step++
                }) else PrimaryButton(stringResource(R.string.onboarding_finish), {
                    container.settings.put(K.onboardingDone, true)
                    onFinished()
                })
            }
        }
    }
}
