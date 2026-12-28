package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppRoutes
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens

/** How one page of the app replaces another. */
enum class PageMotion {
    /** Sibling places (bottom tabs, onboarding): a short fade, with no direction. */
    Fade,

    /** Going deeper or back: the upper page slides over the lower one. */
    Slide,

    /** The player hides the change: the page is simply there when the player leaves. */
    None;

    companion object {
        private val siblingRoutes = setOf(
            AppRoutes.Onboarding.route,
            AppRoutes.Library.route,
            AppRoutes.Search.route,
            AppRoutes.SettingsHub.route,
        )

        /**
         * Picks the motion between two pages.
         *
         * @param from Route pattern of the page being left.
         * @param to Route pattern of the page being shown.
         * @param isBack Whether the user is going back.
         * @param isCovered Whether the player covers the pages.
         * @return The motion both pages must follow.
         */
        fun between(from: String?, to: String?, isBack: Boolean, isCovered: Boolean): PageMotion {
            // The page on top decides: a tab fades in over anything and fades out the same way.
            val upperPage = if (isBack) from else to
            return when {
                isCovered -> None
                upperPage in siblingRoutes -> Fade
                else -> Slide
            }
        }
    }
}

/**
 * Entrance of the page being shown.
 *
 * @param isBack Whether the user is going back.
 * @return The Compose transition for this motion.
 */
internal fun PageMotion.enter(isBack: Boolean): EnterTransition = when (this) {
    PageMotion.None -> EnterTransition.None
    PageMotion.Fade -> fadeIn(
        tween(MotionTokens.PageFadeInDuration, delayMillis = MotionTokens.PageFadeOutDuration)
    )
    PageMotion.Slide -> if (isBack) {
        slideInHorizontally(tween(MotionTokens.PageSlideDuration, easing = MotionTokens.EasingStandard)) { width ->
            -(width * MotionTokens.PageParallax).toInt()
        } + fadeIn(
            tween(MotionTokens.PageSlideDuration, easing = MotionTokens.EasingStandard),
            initialAlpha = MotionTokens.PageCoveredAlpha,
        )
    } else {
        slideInHorizontally(tween(MotionTokens.PageSlideDuration, easing = MotionTokens.EasingStandard)) { it }
    }
}

/**
 * Exit of the page being left.
 *
 * @param isBack Whether the user is going back.
 * @return The Compose transition for this motion.
 */
internal fun PageMotion.exit(isBack: Boolean): ExitTransition = when (this) {
    PageMotion.None -> ExitTransition.None
    PageMotion.Fade -> fadeOut(tween(MotionTokens.PageFadeOutDuration))
    PageMotion.Slide -> if (isBack) {
        slideOutHorizontally(tween(MotionTokens.PageSlideDuration, easing = MotionTokens.EasingStandard)) { it }
    } else {
        slideOutHorizontally(tween(MotionTokens.PageSlideDuration, easing = MotionTokens.EasingStandard)) { width ->
            -(width * MotionTokens.PageParallax).toInt()
        } + fadeOut(
            tween(MotionTokens.PageSlideDuration, easing = MotionTokens.EasingStandard),
            targetAlpha = MotionTokens.PageCoveredAlpha,
        )
    }
}
