package com.kingfisheruav.uavbase.navigations

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kingfisheruav.uavbase.MainVmLocal
import com.kingfisheruav.uavbase.page.FlyPageV2
import com.kingfisheruav.uavbase.page.appUpdatePage
import com.kingfisheruav.uavbase.page.mainPage


val NavControllerAmbient = compositionLocalOf<NavController> { error("No NavController found!") }


@Composable
fun AppNavigation(setNavController:(navController: NavController) -> Unit) {
    val navController = rememberNavController()

    val mainVm = MainVmLocal.current

    var listener: NavController.OnDestinationChangedListener? = null
    DisposableEffect(Unit) {
        listener = NavController.OnDestinationChangedListener{_,distinition,_ ->
            mainVm.navDestination.postValue(distinition.route ?: "")
        }
        navController.addOnDestinationChangedListener(listener!!)
        onDispose {
            if (listener != null) {
                navController.removeOnDestinationChangedListener(listener!!)
            }
        }
    }
    setNavController(navController)
    CompositionLocalProvider(NavControllerAmbient provides navController) {
        NavHost(
            navController = navController,
            startDestination = "mainPage",
            enterTransition = { fadeIn() + slideInHorizontally(initialOffsetX = { 0 })  },
            exitTransition = { fadeOut() + slideOutHorizontally(targetOffsetX = { -0 }) }

        ) {
            composable(route ="mainPage",
               ) {
                mainPage()
            }

            composable("flyPage",
               ) {
                FlyPageV2()
            }

            composable("appUpdatePage") {
                appUpdatePage()
            }
            composable("appUpdatePage/{paramKey}",
                arguments = listOf(navArgument("paramKey") { type = NavType.StringType })
            ) {
                    backStackEntry ->
                val paramKey = backStackEntry.arguments?.getString("paramKey")
                appUpdatePage(paramKey)
            }
        }
    }

}
