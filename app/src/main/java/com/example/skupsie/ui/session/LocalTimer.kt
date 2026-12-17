package com.example.skupsie.ui.session

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.skupsie.data.monitoringLabel
import com.example.skupsie.session.SessionController
import com.example.skupsie.ui.components.*
import com.example.skupsie.ui.quote.*
import kotlinx.coroutines.launch

@Composable
fun LocalTimer(controller: SessionController, uid: String, taskId: String?, minutes: Int,
    strict: Boolean, sound: Boolean, requestKey: String,
    quote: QuoteUiState, refresh: () -> Unit, retry: () -> Unit, done: (String) -> Unit) {
    val state by controller.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var permissionHandled by rememberSaveable(requestKey) { mutableStateOf(false) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        denied = !it; permissionHandled = true
    }
    val needsPermission = Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    LaunchedEffect(requestKey) {
        if (!needsPermission || state.row?.let { it.userId == uid && !state.finished } == true) permissionHandled = true
    }
    LaunchedEffect(requestKey, permissionHandled) {
        if (permissionHandled) controller.requestStart(uid, taskId, minutes, strict, sound, requestKey)
    }
    LaunchedEffect(state.finished, state.row?.id) {
        if (state.finished && state.row?.userId == uid && state.requestKey == requestKey) done(state.row!!.id)
    }
    val own = state.row?.userId == uid && state.requestKey == requestKey
    val remaining = if (own) (state.remainingMs + 999) / 1000 else minutes * 60L
    UiPage("Sesja skupienia") {
        if (!permissionHandled) {
            Text("Powiadomienie pozwala wrócić do sesji i ją przerwać przy zablokowanym ekranie.")
            Button(onClick = {
                val activity = context as? Activity
                val preferences = context.getSharedPreferences("notification_permission", android.content.Context.MODE_PRIVATE)
                val rationale = activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                    activity, Manifest.permission.POST_NOTIFICATIONS)
                if (preferences.getBoolean("requested", false) && !rationale) {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + context.packageName)))
                } else {
                    preferences.edit().putBoolean("requested", true).apply()
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }) { Text("Włącz powiadomienia") }
            TextButton(onClick = { denied = true; permissionHandled = true }) { Text("Kontynuuj bez powiadomień") }
        }
        if (denied || (permissionHandled && needsPermission)) {
            Text("Powiadomienia są wyłączone. Sesję możesz przerwać w aplikacji.")
            TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + context.packageName))) }) { Text("Ustawienia powiadomień") }
        }
        StaticTimer("%02d:%02d".format(remaining / 60, remaining % 60),
            remainingFraction = if (own) state.remainingMs.toFloat() / (state.row!!.plannedMinutes * 60000L) else 1f)
        Text(if (own && state.warning) "Prawdopodobne podniesienie — odłóż telefon w poprzedniej pozycji."
            else if (own) monitoringLabel(state.monitoring) else "Odłóż telefon")
        if (own && state.count >= 0) Text("Rozproszenia: ${state.count}")
        if (own && state.monitoring == "UNAVAILABLE" && strict) Text("Tryb rygorystyczny wymaga sensora; działa sam timer.")
        QuoteCard(quote, refresh, retry)
        state.error?.let {
            Text(it)
            TextButton(onClick = { controller.requestStart(uid, taskId, minutes, strict, sound, requestKey) }) { Text("Spróbuj ponownie") }
        }
        Button(onClick = { scope.launch { controller.stop() } },
            enabled = own && !state.finished && !state.saving) { Text("Przerwij sesję") }
    }
}
