package com.andatunes.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.andatunes.app.account.AccountViewModel

@Composable
fun Avatar(photo: String?, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(Teal), Alignment.Center) {
        Icon(Icons.Rounded.Person, "Profile", Modifier.size(size * 0.6f), Color.White)
        AsyncImage(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
fun ProfileScreen(account: AccountViewModel) {
    var name by remember(account.name) { mutableStateOf(account.name) }
    var bio by remember(account.bio) { mutableStateOf(account.bio) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        it?.let(account::setPhoto)
    }
    val choose = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val field = RoundedCornerShape(16.dp)

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Avatar(account.photo, 120.dp, Modifier.clickable { choose() })
        TextButton(onClick = { choose() }) { Text("Change photo") }
        account.email?.let { Text(it, color = Muted) }
        OutlinedTextField(
            name, { name = it.take(40) }, Modifier.fillMaxWidth().padding(top = 16.dp),
            label = { Text("Name") }, singleLine = true, shape = field,
        )
        OutlinedTextField(
            bio, { bio = it.take(150) }, Modifier.fillMaxWidth().padding(top = 8.dp),
            label = { Text("About you") }, minLines = 3, shape = field,
        )
        Button(
            onClick = { account.saveProfile(name, bio) },
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp).height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color.White),
        ) { Text("Save", fontWeight = FontWeight.Bold) }
        if (account.signedIn) TextButton(onClick = account::signOut) { Text("Sign out") }
        else TextButton(onClick = account::showLogin) { Text("Sign in") }
    }
}
