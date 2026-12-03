package vn.toan6.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.toan6.app.ui.theme.Paper
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.createGraph
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import vn.toan6.app.ui.ExerciseViewModel
import vn.toan6.app.ui.screens.*
import vn.toan6.app.ui.theme.Toan6Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as Toan6App
        setContent {
            // Cỡ chữ chọn trong Cài đặt: nhân thêm vào cỡ chữ hệ thống của máy
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, d.fontScale * app.fontScale)) {
                Toan6Theme { AppNav(app) }
            }
        }
    }
}

@Composable
fun AppNav(app: Toan6App) {
    var start by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { start = if (withContext(Dispatchers.IO) { app.db.dao().profile() } == null) "setup" else "home" }
    val first = start ?: run { Box(Modifier.fillMaxSize().background(Paper)); return }
    val nav = rememberNavController()
    val prefs = app.getSharedPreferences("toan6", android.content.Context.MODE_PRIVATE)
    val afterWelcome = if (first == "setup") "setup" else "home"
    // Tạo sơ đồ màn hình một lần: nếu tạo lại mỗi lần vẽ lại (ví dụ đổi cỡ chữ), app sẽ quay về màn đầu tiên.
    val graph = remember(nav) { nav.createGraph(startDestination = if (prefs.getBoolean("welcomed", false)) first else "welcome") {
        composable("welcome") {
            WelcomeScreen(onStart = {
                prefs.edit().putBoolean("welcomed", true).apply()
                nav.navigate(afterWelcome) { popUpTo("welcome") { inclusive = true } }
            })
        }
        composable("setup") { ProfileScreen(app, edit = false, onDone = { nav.navigate("home") { popUpTo("setup") { inclusive = true } } }) }
        composable("home") {
            MainTabs(app, onLesson = { nav.navigate("lesson/$it") }, onParent = { nav.navigate("parent") }, onExercise = { nav.navigate("exercise/$it") },
                onResult = { nav.navigate("result/$it") }, onReview = { nav.navigate("review/$it") }, onProfile = { nav.navigate("profile") })
        }
        composable("lesson/{id}") { b ->
            LessonScreen(app, b.arguments!!.getString("id")!!, onBack = { nav.popBackStack() },
                onExercise = { nav.navigate("exercise/$it") }, onResult = { nav.navigate("result/$it") },
                onKnowledge = { nav.navigate("knowledge/${b.arguments!!.getString("id")!!}") })
        }
        composable("knowledge/{id}") { b -> KnowledgeScreen(app, b.arguments!!.getString("id")!!, onBack = { nav.popBackStack() }) }
        composable("exercise/{id}") { b ->
            val id = b.arguments!!.getString("id")!!
            val vm: ExerciseViewModel = viewModel(key = id, factory = viewModelFactory { initializer { ExerciseViewModel(app, id) } })
            ExerciseScreen(vm, onBack = { nav.popBackStack() }, onSubmitted = { sid -> nav.navigate("result/$sid") { popUpTo("exercise/{id}") { inclusive = true } } },
                onModel = { nav.navigate("model/$it") },
                onKnowledge = app.content.lessonOf(id)?.id?.takeIf { app.content.knowledgeOf(it) != null }?.let { lid -> { nav.navigate("knowledge/$lid") } })
        }
        composable("result/{sid}", arguments = listOf(navArgument("sid") { type = NavType.LongType })) { b ->
            ResultScreen(app, b.arguments!!.getLong("sid"), onBack = { nav.popBackStack() }, onSolution = { nav.navigate("solution/$it") },
                onRetry = { nav.navigate("exercise/$it") { popUpTo("result/{sid}") { inclusive = true } } },
                onNext = { nav.navigate("exercise/$it") { popUpTo("result/{sid}") { inclusive = true } } })
        }
        composable("solution/{sid}", arguments = listOf(navArgument("sid") { type = NavType.LongType })) { b ->
            SolutionScreen(app, b.arguments!!.getLong("sid"), onBack = { nav.popBackStack() })
        }
        composable("model/{id}") { b -> ModelSolutionScreen(app, b.arguments!!.getString("id")!!, onBack = { nav.popBackStack() }) }
        composable("parent") {
            ParentGuard(app, onBack = { nav.popBackStack() }) {
                ParentHomeScreen(app, onBack = { nav.popBackStack() }, onReview = { nav.navigate("review/$it") }, onProfile = { nav.navigate("profile") })
            }
        }
        composable("review/{sid}", arguments = listOf(navArgument("sid") { type = NavType.LongType })) { b ->
            ParentGuard(app, onBack = { nav.popBackStack() }) { ParentReviewScreen(app, b.arguments!!.getLong("sid"), onBack = { nav.popBackStack() }) }
        }
        composable("profile") {
            ParentGuard(app, onBack = { nav.popBackStack() }) { ProfileScreen(app, edit = true, onDone = { nav.popBackStack() }, onBack = { nav.popBackStack() }) }
        }
    } }
    NavHost(nav, graph)
}
