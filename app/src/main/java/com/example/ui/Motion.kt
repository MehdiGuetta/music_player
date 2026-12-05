package com.example.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute

/**
 * One place for the app's motion, based on Material 3 "emphasized" easing: screens start fast
 * and settle gently, and nothing is shown half-transparent on top of another screen.
 */
object Motion {
    /** Fast start, soft landing: for things coming in. */
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Slow start, quick finish: for things leaving. */
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** Smooth both ways: for movement between two screens. */
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    private fun <T> enter(ms: Int, delay: Int = 0): FiniteAnimationSpec<T> =
        tween(durationMillis = ms, delayMillis = delay, easing = EmphasizedDecelerate)

    private fun <T> exit(ms: Int): FiniteAnimationSpec<T> =
        tween(durationMillis = ms, easing = EmphasizedAccelerate)

    // ---------- Full-screen sheets (Now Playing, lyrics) ----------

    /** Slides up as one solid sheet (no fade, so the screen below never shows through). */
    val sheetEnter: EnterTransition = slideInVertically(
        animationSpec = tween(durationMillis = 420, easing = EmphasizedDecelerate),
        initialOffsetY = { it },
    )

    val sheetExit: ExitTransition = slideOutVertically(
        animationSpec = tween(durationMillis = 260, easing = EmphasizedAccelerate),
        targetOffsetY = { it },
    )

    // ---------- Side panels (equalizer) ----------

    val panelEnter: EnterTransition = slideInHorizontally(
        animationSpec = tween(durationMillis = 380, easing = EmphasizedDecelerate),
        initialOffsetX = { it },
    )

    val panelExit: ExitTransition = slideOutHorizontally(
        animationSpec = tween(durationMillis = 240, easing = EmphasizedAccelerate),
        targetOffsetX = { it },
    )

    // ---------- Mini player ----------

    val barEnter: EnterTransition = slideInVertically(enter(320)) { it } + fadeIn(enter(200))
    val barExit: ExitTransition = slideOutVertically(exit(200)) { it } + fadeOut(exit(150))

    // ---------- Between tabs: "fade through" ----------
    // The old tab disappears quickly, then the new one fades in with a slight zoom.
    // The two never sit on top of each other half-visible (which looked messy before).

    val tabEnter: EnterTransition =
        fadeIn(enter(210, delay = 90)) + scaleIn(enter(210, delay = 90), initialScale = 0.96f)
    val tabExit: ExitTransition = fadeOut(tween(90, easing = EmphasizedAccelerate))

    // ---------- Into a detail page (album, artist, playlist, search): shared axis ----------

    private val slideSpec = tween<IntOffset>(durationMillis = 340, easing = Standard)
    private fun slideDistance(fullWidth: Int) = (fullWidth * 0.18f).toInt()

    val forwardEnter: EnterTransition =
        slideInHorizontally(slideSpec) { slideDistance(it) } + fadeIn(enter(220, delay = 60))
    val forwardExit: ExitTransition =
        slideOutHorizontally(slideSpec) { -slideDistance(it) } + fadeOut(tween(90, easing = EmphasizedAccelerate))
    val backEnter: EnterTransition =
        slideInHorizontally(slideSpec) { -slideDistance(it) } + fadeIn(enter(220, delay = 60))
    val backExit: ExitTransition =
        slideOutHorizontally(slideSpec) { slideDistance(it) } + fadeOut(tween(90, easing = EmphasizedAccelerate))
}

/** True for the five bottom-bar destinations. */
internal fun NavBackStackEntry.isTabRoute(): Boolean {
    val d = destination
    return d.hasRoute<HomeRoute>() || d.hasRoute<SongsRoute>() || d.hasRoute<AlbumsRoute>() ||
        d.hasRoute<ArtistsRoute>() || d.hasRoute<PlaylistsRoute>()
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs(): Boolean =
    initialState.isTabRoute() && targetState.isTabRoute()

internal val navEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    if (betweenTabs()) Motion.tabEnter else Motion.forwardEnter
}
internal val navExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    if (betweenTabs()) Motion.tabExit else Motion.forwardExit
}
internal val navPopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    if (betweenTabs()) Motion.tabEnter else Motion.backEnter
}
internal val navPopExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    if (betweenTabs()) Motion.tabExit else Motion.backExit
}
