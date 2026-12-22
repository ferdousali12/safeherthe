package com.example.safeher.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.safeher.presentation.contacts.ContactsViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.safeher.ui.screens.auth.LoginScreen
import com.example.safeher.ui.screens.auth.RegistrationScreen
import com.example.safeher.ui.screens.contacts.AddContactScreen
import com.example.safeher.ui.screens.contacts.TrustedContactsScreen
import com.example.safeher.ui.screens.emergency.EmergencyScreen
import com.example.safeher.ui.screens.home.HomeScreen
import com.example.safeher.ui.screens.journey.SafeJourneyScreen
import com.example.safeher.ui.screens.onboarding.OnboardingScreen
import com.example.safeher.ui.screens.profile.ProfileScreen
import com.example.safeher.ui.screens.settings.SettingsScreen
import com.example.safeher.ui.screens.splash.SplashScreen

@Composable
fun SafeHerNavGraph(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(
                onNavigateToOnboarding = { navController.navigate(Screen.Onboarding.route) { popUpTo(Screen.Splash.route) { inclusive = true } } },
                onNavigateToHome = { navController.navigate(Screen.Home.route) { popUpTo(Screen.Splash.route) { inclusive = true } } }
            )
        }
        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                onGetStarted = { navController.navigate(Screen.Login.route) { popUpTo(Screen.Onboarding.route) { inclusive = true } } }
            )
        }
        composable(Screen.Login.route) {
            LoginScreen(
                onLoginSuccess = { navController.navigate(Screen.Home.route) { popUpTo(Screen.Login.route) { inclusive = true } } },
                onNavigateToRegister = { navController.navigate(Screen.Register.route) }
            )
        }
        composable(Screen.Register.route) {
            RegistrationScreen(
                onRegisterSuccess = { navController.navigate(Screen.Home.route) { popUpTo(Screen.Login.route) { inclusive = true } } },
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Home.route) {
            HomeScreen(
                onNavigateToSOS = { navController.navigate(Screen.Emergency.route) },
                onNavigateToJourney = { navController.navigate(Screen.SafeJourney.route) },
                onNavigateToContacts = { navController.navigate(Screen.Contacts.route) },
                onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                onNavigateToSettings = { navController.navigate(Screen.Settings.route) }
            )
        }
        composable(Screen.Contacts.route) {
            TrustedContactsScreen(
                onBack = { navController.popBackStack() },
                onNavigateToAddContact = { navController.navigate(Screen.AddContact.route) },
                onNavigateToEditContact = { contactId ->
                    navController.navigate("${Screen.AddContact.route}?contactId=${Uri.encode(contactId)}")
                },
                onNavigateToHome = { navController.navigate(Screen.Home.route) { popUpTo(Screen.Home.route) { inclusive = true } } },
                onNavigateToJourney = { navController.navigate(Screen.SafeJourney.route) },
                onNavigateToProfile = {
                    navController.navigate(Screen.Profile.route) { launchSingleTop = true }
                }
            )
        }
        composable(
            route = "${Screen.AddContact.route}?contactId={contactId}",
            arguments = listOf(navArgument("contactId") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            })
        ) { entry ->
            val contactsEntry = remember(entry) { navController.getBackStackEntry(Screen.Contacts.route) }
            val contactsViewModel: ContactsViewModel = viewModel(contactsEntry)
            AddContactScreen(
                onBack = { navController.popBackStack() },
                contactId = entry.arguments?.getString("contactId"),
                viewModel = contactsViewModel
            )
        }
        composable(Screen.SafeJourney.route) {
            SafeJourneyScreen(onBack = { navController.popBackStack() })
        }
        composable(Screen.Emergency.route) {
            EmergencyScreen(
                onBack = { navController.popBackStack() },
                onManageContacts = { navController.navigate(Screen.Contacts.route) }
            )
        }
        composable(Screen.Profile.route) {
            ProfileScreen(
                onTrustedContacts = { navController.navigate(Screen.Contacts.route) },
                onBack = { navController.popBackStack() },
                onLogout = { navController.navigate(Screen.Login.route) { popUpTo(Screen.Home.route) { inclusive = true } } }
            )
        }
        composable(Screen.Settings.route) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
