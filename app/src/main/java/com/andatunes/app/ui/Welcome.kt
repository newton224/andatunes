package com.andatunes.app.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.andatunes.app.data.Prefs
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.andatunes.app.PlayerViewModel
import com.andatunes.app.account.AccountViewModel
import kotlinx.coroutines.launch

/** Intro on first launch, then sign-in, then the app. */
@Composable
fun Root(vm: PlayerViewModel, account: AccountViewModel) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(account.message) {
        account.message?.let {
            snackbar.showSnackbar(it)
            account.message = null
        }
    }
    // Status bar icons follow the theme.
    val view = LocalView.current
    val dark = Prefs.dark
    SideEffect {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    // Surface gives all text and icons the right colour in light and dark.
    Surface(Modifier.fillMaxSize(), color = Cream, contentColor = Ink) {
    Box(Modifier.fillMaxSize()) {
        when {
            !account.introDone -> Intro(account::finishIntro)
            !account.loginDone -> Login(account)
            else -> App(vm, account)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
    }
}

private data class Slide(val icon: ImageVector, val title: String, val text: String)

private val slides = listOf(
    Slide(Icons.Rounded.Headphones, "Welcome to Andatunes", "Your music, from your phone and from Audius."),
    Slide(Icons.Rounded.Lyrics, "Sing along", "Lyrics that follow the song, line by line."),
    Slide(Icons.Rounded.DownloadDone, "Take it offline", "Download songs where the artist allows it."),
)

@Composable
private fun Intro(onDone: () -> Unit) {
    val pager = rememberPagerState { slides.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == slides.lastIndex

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), Arrangement.End) {
            TextButton(onClick = onDone) { Text("Skip") }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            val slide = slides[page]
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                Box(Modifier.size(180.dp).clip(CircleShape).background(DarkTeal), Alignment.Center) {
                    Icon(slide.icon, null, Modifier.size(88.dp), Coral)
                }
                Text(
                    slide.title, Modifier.padding(top = 40.dp), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                )
                Text(slide.text, Modifier.padding(top = 12.dp), color = Muted, textAlign = TextAlign.Center)
            }
        }
        Row(Modifier.padding(bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(slides.size) {
                val active = it == pager.currentPage
                Box(
                    Modifier.size(if (active) 20.dp else 8.dp, 8.dp).clip(CircleShape)
                        .background(if (active) Coral else Muted.copy(alpha = 0.4f)),
                )
            }
        }
        PrimaryButton(if (last) "Get started" else "Next") {
            if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
        }
    }
}

@Composable
private fun PrimaryButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color.White),
    ) { Text(label, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Login(account: AccountViewModel) {
    val activity = LocalContext.current as Activity
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var create by rememberSaveable { mutableStateOf(false) }
    val field = RoundedCornerShape(16.dp)

    Column(
        Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.End) {
            TextButton(onClick = account::finishLogin) { Text("Skip") }
        }
        Text(
            if (create) "Create account" else "Welcome back",
            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
        )
        Text("Sign in to Andatunes", Modifier.padding(top = 4.dp, bottom = 24.dp), color = Muted)

        OutlinedTextField(
            email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Email") }, singleLine = true, shape = field,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
        OutlinedTextField(
            password, { password = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp),
            label = { Text("Password") }, singleLine = true, shape = field,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        if (!create) TextButton(onClick = { account.resetPassword(email) }, Modifier.align(Alignment.End)) {
            Text("Forgot password?")
        }
        PrimaryButton(if (create) "Sign up" else "Log in", !account.busy) {
            account.emailSignIn(email, password, create)
        }
        TextButton(onClick = { create = !create }) {
            Text(if (create) "I already have an account" else "New here? Create an account")
        }

        Text("or continue with", Modifier.padding(vertical = 12.dp), color = Muted)
        Provider("G", "Google", !account.busy) { account.google(activity) }
        Provider("GH", "GitHub", !account.busy) { account.web(activity, "github.com") }
        Provider("f", "Facebook", !account.busy) { account.facebook(activity) }
        Provider("X", "X", !account.busy) { account.web(activity, "twitter.com") }
        TextButton(onClick = account::finishLogin, Modifier.padding(top = 8.dp)) { Text("Skip for now") }
        if (account.busy) CircularProgressIndicator(color = Teal)
    }
}

@Composable
private fun Provider(mark: String, name: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).height(50.dp)) {
        Text(mark, Modifier.width(32.dp), fontWeight = FontWeight.Black)
        Text("Continue with $name")
    }
}
