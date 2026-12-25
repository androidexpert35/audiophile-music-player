package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingScreenKind
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.screenKind
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialTokens as T

/**
 * Places decorative art and scrollable copy above pinned actions.
 *
 * The 420 dp art area gives way first on shorter screens, preserving reachable actions. After a
 * failed scan it also shrinks to make room for the saved folders.
 */
@Composable
internal fun OnboardingArtScreen(
    model: OnboardingUiModel,
    kind: OnboardingScreenKind,
    onEvent: (OnboardingUiEvent) -> Unit,
) {
    val density = LocalDensity.current
    val bottom = maxOf(T.BottomInset, with(density) { WindowInsets.navigationBars.getBottom(this).toDp() } + T.NavigationGap)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val withFolders = model.showsScanFolders()
        val compact by animateFloatAsState(
            targetValue = if (withFolders) 1f else 0f,
            animationSpec = tween(MotionTokens.DurationMedium, easing = MotionTokens.EasingStandard),
            label = "Onboarding art size",
        )
        val fullArtArea = lerp(T.ArtArea, T.ScanFoldersArtArea, compact)
        val artArea = (fullArtArea - (T.ReferenceHeight - maxHeight).coerceAtLeast(0.dp)
            - fullArtArea * (density.fontScale - 1f).coerceAtLeast(0f))
            .coerceIn(lerp(T.MinimumArtArea, T.ScanFoldersMinimumArtArea, compact), fullArtArea)
        val artScale = artArea / fullArtArea
        val scrollState = rememberScrollState()
        OnboardingAmbient(kind == OnboardingScreenKind.Welcome || kind == OnboardingScreenKind.Ready)
        Column(Modifier.fillMaxSize().padding(horizontal = T.PageInset).padding(bottom = bottom)) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(scrollState),
            ) {
                Box(Modifier.fillMaxWidth().height(artArea), contentAlignment = Alignment.TopCenter) {
                    AnimatedContent(
                        targetState = model,
                        contentKey = {
                            it.screenKind() == OnboardingScreenKind.Welcome ||
                                it.screenKind() == OnboardingScreenKind.FolderFailed
                        },
                        modifier = Modifier.offset(y = lerp(T.ArtTop, T.ScanFoldersArtTop, compact) * artScale),
                        contentAlignment = Alignment.TopCenter,
                        transitionSpec = {
                            fadeIn(tween(MotionTokens.DurationMedium)) togetherWith fadeOut(tween(MotionTokens.DurationShort))
                        },
                        label = "Onboarding artwork",
                    ) { snapshot ->
                        val artKind = snapshot.screenKind()
                        if (artKind == OnboardingScreenKind.Welcome || artKind == OnboardingScreenKind.FolderFailed) {
                            OnboardingLogo(
                                failed = artKind == OnboardingScreenKind.FolderFailed,
                                modifier = Modifier.size(T.LogoWidth * artScale, T.LogoHeight * artScale),
                            )
                        } else {
                            OnboardingWaveform(
                                kind = artKind,
                                progress = (snapshot.state as? OnboardingState.Scanning)?.progress ?: 0f,
                                modifier = Modifier.size(
                                    T.WaveWidth * artScale,
                                    lerp(T.ArtHeight, T.ScanFoldersArtHeight, compact) * artScale,
                                ),
                            )
                        }
                    }
                }
                AnimatedContent(
                    targetState = model,
                    contentKey = { it.screenKind() },
                    transitionSpec = {
                        fadeIn(tween(MotionTokens.DurationMedium)) togetherWith fadeOut(tween(MotionTokens.DurationShort))
                    },
                    label = "Onboarding copy",
                ) { snapshot ->
                    Column {
                        OnboardingArtCopy(snapshot)
                        if (snapshot.showsScanFolders()) {
                            OnboardingScanFolders(snapshot, onEvent, Modifier.padding(top = T.ScanFoldersCardGap))
                        }
                    }
                }
            }
            if (withFolders && scrollState.canScrollForward) {
                HorizontalDivider(color = LibraryEditorialTokens.Hairline, thickness = LibraryEditorialTokens.StrokeWidth)
            }
            AnimatedContent(
                targetState = model,
                contentKey = { it.screenKind() },
                transitionSpec = {
                    fadeIn(tween(MotionTokens.DurationMedium)) togetherWith fadeOut(tween(MotionTokens.DurationShort))
                },
                label = "Onboarding actions",
            ) { snapshot ->
                Column(Modifier.fillMaxWidth().testTag("onboarding_actions"), verticalArrangement = Arrangement.spacedBy(T.ActionGap)) {
                    OnboardingArtActions(snapshot, onEvent)
                }
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun ArtScreenPreview() {
    OnboardingArtScreen(OnboardingUiModel(OnboardingState.Completed), OnboardingScreenKind.Ready) {}
}
