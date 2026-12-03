package vn.toan6.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import vn.toan6.app.Toan6App
import vn.toan6.app.ui.theme.*

private data class Tab(val label: String, val icon: ImageVector, val tag: String)
private val tabs = listOf(
    Tab("Học", Icons.Filled.School, "tab:hoc"), Tab("Tiến độ", Icons.Filled.Insights, "tab:tiendo"),
    Tab("Phụ huynh", Icons.Filled.FamilyRestroom, "tab:phuhuynh"), Tab("Cài đặt", Icons.Filled.Settings, "tab:caidat"),
)

/** Trang chính có thanh 4 mục dưới đáy: Học, Tiến độ, Phụ huynh (cần PIN), Cài đặt. */
@Composable
fun MainTabs(app: Toan6App, onLesson: (String) -> Unit, onParent: () -> Unit, onExercise: (String) -> Unit,
             onResult: (Long) -> Unit, onReview: (Long) -> Unit, onProfile: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = tab != 0) { tab = 0 }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = Paper,
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label, style = MaterialTheme.typography.labelMedium, maxLines = 1) }, modifier = Modifier.testTag(t.tag),
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, indicatorColor = Teal, selectedTextColor = TealDeep,
                            unselectedIconColor = InkSoft, unselectedTextColor = InkSoft))
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).consumeWindowInsets(pad).consumeWindowInsets(WindowInsets.navigationBars)) {
            when (tab) {
                0 -> HomeScreen(app, onLesson = onLesson, onParent = { tab = 2 }, onExercise = onExercise)
                1 -> ProgressScreen(app, onLesson = onLesson, onResult = onResult)
                2 -> ParentGuard(app, onBack = { tab = 0 }) {
                    ParentHomeScreen(app, onBack = { tab = 0 }, onReview = onReview, onProfile = onProfile)
                }
                else -> SettingsScreen(app, onProfile = onProfile)
            }
        }
    }
}
