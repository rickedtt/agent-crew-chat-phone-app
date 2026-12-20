package com.usstaylor.bridge

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.usstaylor.bridge.ui.BridgeApp

class MainActivity : ComponentActivity() {
    private val vm: BridgeVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var canInstall by remember { mutableStateOf(packageManager.canRequestPackageInstalls()) }
            var recording by remember { mutableStateOf(false) }
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                canInstall = packageManager.canRequestPackageInstalls()
                vm.refresh()
            }
            val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
                uri?.let(vm::sendAttachment)
            }
            val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
                recording = false
                res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { vm.draft = (vm.draft.trimEnd() + " " + it).trim() }
            }
            BackHandler(enabled = vm.screen != Screen.BRIDGE || vm.direct != null || vm.showUpdate) {
                when {
                    vm.showUpdate -> vm.showUpdate = false
                    vm.screen != Screen.BRIDGE -> vm.screen = Screen.BRIDGE
                    else -> vm.openDirect(null)
                }
            }
            BridgeApp(
                vm = vm,
                canInstall = canInstall,
                onAllowInstalls = {
                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                },
                onAttach = { pick.launch("*/*") },
                onVoice = {
                    try {
                        recording = true
                        voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Message the Bridge"))
                    } catch (e: ActivityNotFoundException) {
                        recording = false
                    }
                },
                recording = recording,
            )
        }
    }
}
