package vn.toan6.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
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
        setContent { Toan6Theme { AppNav(app) } }
    }
}

@Composable
fun AppNav(app: Toan6App) {
    val nav = rememberNavController()
    val prefs = app.getSharedPreferences("toan6", android.content.Context.MODE_PRIVATE)
    val start = remember { if (prefs.getBoolean("welcomed", false)) "home" else "welcome" }
    NavHost(nav, startDestination = start) {
        composable("welcome") {
            WelcomeScreen(onStart = {
                prefs.edit().putBoolean("welcomed", true).apply()
                nav.navigate("home") { popUpTo("welcome") { inclusive = true } }
            })
        }
        composable("home") { HomeScreen(app) { nav.navigate("lesson/$it") } }
        composable("lesson/{id}") { b ->
            LessonScreen(app, b.arguments!!.getString("id")!!, onBack = { nav.popBackStack() },
                onExercise = { nav.navigate("exercise/$it") }, onResult = { nav.navigate("result/$it") })
        }
        composable("exercise/{id}") { b ->
            val id = b.arguments!!.getString("id")!!
            val vm: ExerciseViewModel = viewModel(key = id, factory = viewModelFactory { initializer { ExerciseViewModel(app, id) } })
            ExerciseScreen(vm, onBack = { nav.popBackStack() }, onSubmitted = { sid -> nav.navigate("result/$sid") { popUpTo("exercise/{id}") { inclusive = true } } })
        }
        composable("result/{sid}", arguments = listOf(navArgument("sid") { type = NavType.LongType })) { b ->
            ResultScreen(app, b.arguments!!.getLong("sid"), onBack = { nav.popBackStack() }, onSolution = { nav.navigate("solution/$it") },
                onRetry = { nav.navigate("exercise/$it") { popUpTo("result/{sid}") { inclusive = true } } })
        }
        composable("solution/{sid}", arguments = listOf(navArgument("sid") { type = NavType.LongType })) { b ->
            SolutionScreen(app, b.arguments!!.getLong("sid"), onBack = { nav.popBackStack() })
        }
    }
}
