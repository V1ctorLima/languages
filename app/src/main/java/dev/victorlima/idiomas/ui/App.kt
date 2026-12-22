package dev.victorlima.idiomas.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.victorlima.idiomas.AppViewModel
import dev.victorlima.idiomas.data.BlockRef
import dev.victorlima.idiomas.data.Lang
import dev.victorlima.idiomas.ui.components.AppIcons
import dev.victorlima.idiomas.ui.components.LocalNavAnimScope
import dev.victorlima.idiomas.ui.components.LocalOpenReview
import dev.victorlima.idiomas.ui.review.ReviewSession
import dev.victorlima.idiomas.ui.review.BrowseScreen
import dev.victorlima.idiomas.ui.shadow.ShadowingScreen
import dev.victorlima.idiomas.ui.tests.TestsScreen
import dev.victorlima.idiomas.ui.components.LocalOpenShadow
import dev.victorlima.idiomas.ui.review.ReviewTab
import dev.victorlima.idiomas.ui.components.LocalSharedScope
import dev.victorlima.idiomas.ui.lesson.LessonScreen
import dev.victorlima.idiomas.ui.path.PathScreen
import dev.victorlima.idiomas.ui.progress.ProgressScreen
import dev.victorlima.idiomas.ui.theme.Palette
import dev.victorlima.idiomas.ui.today.TodayScreen
import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

@Serializable
data class ReviewRoute(val lang: String, val block: String = "", val deck: String = "")

@Serializable
data class BrowseRoute(val lang: String)

@Serializable
data class ShadowRoute(val id: String)

@Serializable
data class LessonRoute(val lang: String, val date: String, val block: String, val origin: String)

@Composable
fun IdiomasApp(vm: AppViewModel = viewModel()) {
    val nav = rememberNavController()
    val openReview: (Lang, String?) -> Unit = { l, b -> nav.navigate(ReviewRoute(l.code, b ?: "")) { launchSingleTop = true } }
    val openShadow: (String) -> Unit = { id -> nav.navigate(ShadowRoute(id)) { launchSingleTop = true } }
    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedScope provides this, LocalOpenReview provides openReview, LocalOpenShadow provides openShadow) {
            NavHost(
                navController = nav,
                startDestination = HomeRoute,
                enterTransition = { fadeIn(tween(300)) },
                exitTransition = { fadeOut(tween(300)) },
                popEnterTransition = { fadeIn(tween(300)) },
                popExitTransition = { fadeOut(tween(300)) },
            ) {
                composable<HomeRoute> {
                    CompositionLocalProvider(LocalNavAnimScope provides this) {
                        HomeScreen(
                            vm,
                            onOpen = { ref, origin -> nav.navigate(LessonRoute(ref.lang.code, ref.date, ref.blockId, origin)) { launchSingleTop = true } },
                            onStudyDeck = { l, d -> nav.navigate(ReviewRoute(l.code, "", d ?: "")) { launchSingleTop = true } },
                            onBrowse = { l -> nav.navigate(BrowseRoute(l.code)) { launchSingleTop = true } },
                        )
                    }
                }
                composable<ReviewRoute>(
                    enterTransition = { slideInVertically(tween(380)) { it / 3 } + fadeIn(tween(300)) },
                    popExitTransition = { slideOutVertically(tween(300)) { it / 3 } + fadeOut(tween(250)) },
                ) { entry ->
                    val r = entry.toRoute<ReviewRoute>()
                    ReviewSession(vm, Lang.of(r.lang), r.block.ifBlank { null }, r.deck.ifBlank { null }) { nav.popBackStack() }
                }
                composable<BrowseRoute> { entry ->
                    BrowseScreen(vm, Lang.of(entry.toRoute<BrowseRoute>().lang)) { nav.popBackStack() }
                }
                composable<ShadowRoute>(
                    enterTransition = { slideInVertically(tween(380)) { it / 3 } + fadeIn(tween(300)) },
                    popExitTransition = { slideOutVertically(tween(300)) { it / 3 } + fadeOut(tween(250)) },
                ) { entry ->
                    ShadowingScreen(vm, entry.toRoute<ShadowRoute>().id) { nav.popBackStack() }
                }
                composable<LessonRoute> { entry ->
                    val r = entry.toRoute<LessonRoute>()
                    CompositionLocalProvider(LocalNavAnimScope provides this) {
                        LessonScreen(
                            vm = vm,
                            ref = BlockRef(Lang.of(r.lang), r.date, r.block),
                            origin = r.origin,
                            onClose = { nav.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    TODAY("Hoje", AppIcons.Today),
    REVIEW("Praticar", AppIcons.Card),
    TESTS("Testes", AppIcons.Timer),
    PATH("Trilha", AppIcons.Path),
    PROGRESS("Progresso", AppIcons.Chart),
}

@Composable
private fun HomeScreen(
    vm: AppViewModel,
    onOpen: (BlockRef, String) -> Unit,
    onStudyDeck: (Lang, String?) -> Unit,
    onBrowse: (Lang) -> Unit,
) {
    val openShadow = LocalOpenShadow.current
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var date by rememberSaveable { mutableStateOf(vm.library.focusDate()) }
    val haptics = LocalHapticFeedback.current
    val progress by vm.progress.collectAsState()

    Scaffold(
        containerColor = Palette.Cream,
        bottomBar = {
            NavigationBar(containerColor = androidx.compose.ui.graphics.Color.White, tonalElevation = 0.dp) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = {
                            if (tab != t) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            tab = t
                        },
                        icon = {
                            val due = if (t == Tab.REVIEW) Lang.entries.sumOf { vm.deck.counts(it, progress).let { c -> c.due + c.newAvailable } } else 0
                            BadgedBox(badge = { if (due > 0) Badge(containerColor = Palette.Clay) { Text("$due") } }) {
                                Icon(t.icon, contentDescription = null)
                            }
                        },
                        label = { Text(t.label, maxLines = 1, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Palette.Ink,
                            selectedTextColor = Palette.Ink,
                            indicatorColor = Palette.Sand,
                            unselectedIconColor = Palette.Muted,
                            unselectedTextColor = Palette.Muted,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    (fadeIn(tween(220, delayMillis = 60)) + scaleIn(initialScale = 0.98f, animationSpec = tween(260)) +
                        slideInVertically(tween(260)) { it / 40 }) togetherWith
                        (fadeOut(tween(120)) + scaleOut(targetScale = 0.99f, animationSpec = tween(120)))
                },
                label = "tabs",
            ) { current ->
                when (current) {
                    Tab.TODAY -> TodayScreen(
                        vm = vm,
                        progress = progress,
                        date = date,
                        onDateChange = { date = it },
                        onOpen = onOpen,
                    )
                    Tab.REVIEW -> ReviewTab(vm, progress, onStudy = onStudyDeck, onBrowse = onBrowse, onShadow = openShadow)
                    Tab.TESTS -> TestsScreen(vm, progress) { ref -> onOpen(ref, "test") }
                    Tab.PATH -> PathScreen(
                        vm = vm,
                        progress = progress,
                        onOpenDay = { d -> date = d; tab = Tab.TODAY },
                    )
                    Tab.PROGRESS -> ProgressScreen(vm = vm, progress = progress)
                }
            }
        }
    }
}

