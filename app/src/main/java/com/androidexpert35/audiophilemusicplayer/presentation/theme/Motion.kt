package com.androidexpert35.audiophilemusicplayer.presentation.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens.EasingEmphasized
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens.EasingEmphasizedAccelerate
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens.EasingEmphasizedDecelerate
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens.EasingStandard
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens.PlayerSlideDamping
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens.PlayerSlideStiffness

/**
 * Shared motion tokens for expressive transitions across the app.
 *
 * Keeping timing centralised prevents each screen from drifting into a
 * different feel and helps the navigation shell and player animate cohesively.
 *
 * Easing curves follow the Material Design 3 motion specification:
 * - [EasingStandard]             — on-screen moves between two defined positions.
 * - [EasingEmphasizedDecelerate] — elements entering the screen (slide in from edge).
 * - [EasingEmphasizedAccelerate] — elements leaving the screen (slide out to edge).
 *
 * The player overlay uses a physics-based spring (see [PlayerSlideStiffness] and
 * [PlayerSlideDamping]) rather than a timed curve, which eliminates the slow-start
 * artefact of a symmetric ease and makes the sheet feel immediately responsive.
 */
object MotionTokens {
    /** Quick feedback for icon swaps and small state changes. */
    const val DurationShort = 180

    /** Standard transition for panel updates and content swaps. */
    const val DurationMedium = 300

    /** Emphasised transition for hero content and shell motion (used with tween). */
    const val DurationLong = 420

    /**
     * Symmetric Material 3 standard easing — best for elements already on-screen
     * moving to a new position (e.g. tab switches, card expansions).
     *
     * Corresponds to `CubicBezier(0.4, 0, 0.2, 1)` in the M3 spec.
     */
    val EasingStandard: Easing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)

    /**
     * Fast-start decelerate easing for **entering** elements sliding onto the screen
     * (e.g. hero content fading/sliding in inside a surface already on-screen).
     *
     * Corresponds to `CubicBezier(0.05, 0.7, 0.1, 1)` in the M3 Emphasized spec.
     */
    val EasingEmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

    /**
     * Fast-exit accelerate easing for **leaving** elements sliding off the screen.
     *
     * Corresponds to `CubicBezier(0.3, 0, 0.8, 0.15)` in the M3 Emphasized spec.
     */
    val EasingEmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    /**
     * Legacy alias kept so existing call-sites using [EasingEmphasized] keep compiling.
     * Prefer [EasingEmphasizedDecelerate] for new code.
     */
    val EasingEmphasized: Easing = EasingEmphasizedDecelerate

    // ── Player overlay spring parameters ─────────────────────────────────────

    /**
     * Spring stiffness for the full-screen player overlay slide-in/out (also carries a
     * swipe-dismissed sheet off-screen).
     *
     * [Spring.StiffnessMediumLow] (400 N/m) with critical damping settles in about 330 ms
     * (the previous Medium, 1500 N/m, took ~170 ms): a calm, iOS-like glide instead of a
     * snap, still without the symmetric slow-start/slow-end of a tween.
     */
    const val PlayerSlideStiffness = Spring.StiffnessMediumLow

    /**
     * Damping ratio for the player overlay spring — critically damped so the
     * sheet settles smoothly without any overshoot or bounce.
     */
    const val PlayerSlideDamping = Spring.DampingRatioNoBouncy

    /**
     * Spring stiffness for the player sheet returning to the top after a drag that did not
     * dismiss it: between Low (200) and MediumLow (400), ~380 ms, a soft settle (tuned on
     * device).
     */
    const val PlayerSnapBackStiffness = 300f

    // ── Page transitions ─────────────────────────────────────────────────────

    /** Slide between a page and the one above it, also the clock of a travelling album cover. */
    const val PageSlideDuration = 350

    /** Share of the width the lower page moves while the upper one slides over it. */
    const val PageParallax = 0.25f

    /** Opacity of a page fully covered by another; over the black window it reads as a dim. */
    const val PageCoveredAlpha = 0.55f

    /** First half of a tab change: the old page fades out alone. */
    const val PageFadeOutDuration = 80

    /** Second half of a tab change: the new page fades in. */
    const val PageFadeInDuration = 140

    /** Share of its travel a layer moves while a Back gesture previews its exit. */
    const val BackPreviewFraction = 0.35f

    /** Darkening of whatever lies under a fully open player or equalizer layer. */
    const val OverlayScrimAlpha = 0.5f

    // ── Swipe-to-dismiss (player overlay and modal sheets) ───────────────────

    /**
     * Downward release speed (per second) that counts as a deliberate dismiss flick for the
     * player overlay (modal sheets cannot use it yet: Material3 1.5.0 ignores it). High
     * enough that a slow, hesitant release snaps back instead of closing.
     */
    val SwipeDismissVelocityThreshold = 600.dp

    /** Fraction of the window height a slow drag must pass to dismiss. */
    const val SwipeDismissDistanceFraction = 0.25f

    /**
     * Slow-drag dismiss distance for a modal sheet that wraps short content (the queue with
     * a few tracks), where a quarter of the window could exceed the sheet's own height.
     * Matches Material's default sheet threshold.
     */
    val SwipeDismissShortSheetDistance = 56.dp
}

