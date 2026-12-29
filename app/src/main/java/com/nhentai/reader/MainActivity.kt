package com.nhentai.reader

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nhentai.reader.api.Tag
import com.nhentai.reader.ui.DetailScreen
import com.nhentai.reader.ui.FavoritesScreen
import com.nhentai.reader.ui.NReaderTheme
import com.nhentai.reader.ui.ReaderScreen
import com.nhentai.reader.ui.SearchScreen
import com.nhentai.reader.ui.SearchViewModel
import com.nhentai.reader.ui.tagTypeLabel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NReaderTheme {
                val prefs = remember { getSharedPreferences("nreader", Context.MODE_PRIVATE) }
                var confirmed by remember { mutableStateOf(prefs.getBoolean("age_confirmed", false)) }
                if (!confirmed) {
                    AgeGate(onConfirm = {
                        prefs.edit().putBoolean("age_confirmed", true).apply()
                        confirmed = true
                    })
                } else {
                    AppNav()
                }
            }
        }
    }
}

@Composable
private fun AppNav() {
    val nav = rememberNavController()
    val backStackEntry by nav.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val showBottomBar = route == "search" || route == "favorites"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = route == "search",
                        onClick = {
                            nav.navigate("search") {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Search, contentDescription = "搜索") },
                        label = { Text("搜索") }
                    )
                    NavigationBarItem(
                        selected = route == "favorites",
                        onClick = {
                            nav.navigate("favorites") {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Favorite, contentDescription = "收藏") },
                        label = { Text("收藏") }
                    )
                }
            }
        }
    ) { inner ->
        NavHost(
            navController = nav,
            startDestination = "search",
            modifier = Modifier.padding(inner)
        ) {
            composable("search") {
                // 每个返回栈条目拥有独立的 ViewModel：进入详情、作者页再返回时，
                // 原来的关键词、正/负面标签、已加载分页和网格滚动位置都会保留。
                SearchScreen(onOpenGallery = { id -> nav.navigate("detail/$id") })
            }
            composable(
                route = "tag-results?id={id}&type={type}&slug={slug}&name={name}",
                arguments = listOf(
                    navArgument("id") { type = NavType.IntType },
                    navArgument("type") { type = NavType.StringType },
                    navArgument("slug") { type = NavType.StringType },
                    navArgument("name") { type = NavType.StringType }
                )
            ) { entry ->
                val tag = Tag(
                    id = entry.arguments?.getInt("id") ?: 0,
                    type = entry.arguments?.getString("type").orEmpty(),
                    name = entry.arguments?.getString("name").orEmpty(),
                    slug = entry.arguments?.getString("slug").orEmpty(),
                    count = 0
                )
                val tagVm: SearchViewModel = viewModel(
                    key = "tag-results-${tag.type}-${tag.slug}",
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            SearchViewModel(tag) as T
                    }
                )
                SearchScreen(
                    onOpenGallery = { gid -> nav.navigate("detail/$gid") },
                    vm = tagVm,
                    onBack = { nav.popBackStack() },
                    pageTitle = "${tagTypeLabel(tag.type)} · ${tag.name}"
                )
            }
            composable("favorites") {
                FavoritesScreen(onOpenGallery = { id -> nav.navigate("detail/$id") })
            }
            composable(
                "detail/{id}",
                arguments = listOf(navArgument("id") { type = NavType.IntType })
            ) { entry ->
                val id = entry.arguments?.getInt("id") ?: 0
                DetailScreen(
                    galleryId = id,
                    onBack = { nav.popBackStack() },
                    onRead = { nav.navigate("reader/$id") },
                    onOpenGallery = { gid -> nav.navigate("detail/$gid") },
                    onTagClick = { tag ->
                        // 点击作者/标签时用独立结果页替换当前详情页；原搜索结果页仍留在
                        // 它自己的返回栈条目中。直接返回即可回到原来的筛选、分页和滚动位置。
                        // 若从另一个标签结果页进入详情，只替换详情，标签历史逐级保留。
                        val currentId = nav.currentDestination?.id
                        nav.navigate(tagResultsRoute(tag)) {
                            if (currentId != null) popUpTo(currentId) { inclusive = true }
                        }
                    }
                )
            }
            composable(
                "reader/{id}",
                arguments = listOf(navArgument("id") { type = NavType.IntType })
            ) { entry ->
                val id = entry.arguments?.getInt("id") ?: 0
                ReaderScreen(galleryId = id, onBack = { nav.popBackStack() })
            }
        }
    }
}

private fun tagResultsRoute(tag: Tag): String =
    "tag-results?id=${tag.id}&type=${Uri.encode(tag.type)}&slug=${Uri.encode(tag.slug)}&name=${Uri.encode(tag.name)}"

@Composable
private fun AgeGate(onConfirm: () -> Unit) {
    val ctx = LocalContext.current
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "NH Reader",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "本应用仅面向 18 岁及以上的成年人，用于个人浏览第三方公开内容。",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "进入前请确认：你已年满 18 周岁，且你所在地区允许访问此类内容。",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(28.dp))
            Button(
                onClick = onConfirm,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("我已满 18 岁，进入")
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { (ctx as? Activity)?.finish() }) {
                Text("未满 18 岁，退出")
            }
        }
    }
}
