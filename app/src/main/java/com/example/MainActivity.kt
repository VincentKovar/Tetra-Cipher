package com.example

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import com.example.scanner.CipherScannerOverlay
import com.example.ui.theme.MyApplicationTheme
import org.json.JSONObject

@Immutable
private data class ScannerRequest(
  val mode: String,
  val cipherId: String?,
  val cipherName: String?,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      MyApplicationTheme(darkTheme = true, dynamicColor = false) {
        TetraCipherScreen(onExitApp = { finish() })
      }
    }
  }
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun TetraCipherScreen(onExitApp: () -> Unit) {
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var scannerRequest by remember { mutableStateOf<ScannerRequest?>(null) }

  BackHandler(enabled = scannerRequest == null) {
    val wv = webViewRef
    if (wv == null) {
      onExitApp()
    } else {
      wv.evaluateJavascript("(window.tetraHandleBack ? window.tetraHandleBack() : 'exit')") { res ->
        val cleaned = res?.trim('"', ' ')
        if (cleaned == "exit") {
          onExitApp()
        }
      }
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color(0xFF11100E))
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .imePadding()
  ) {
    AndroidView(
      modifier = Modifier.fillMaxSize().testTag("tetra_cipher_webview"),
      factory = { context ->
        WebView(context).apply {
          setBackgroundColor(android.graphics.Color.parseColor("#11100E"))
          setLayerType(View.LAYER_TYPE_HARDWARE, null)
          settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            allowFileAccess = true
            builtInZoomControls = false
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
          }
          addJavascriptInterface(
            object {
              @JavascriptInterface
              fun openScanner(mode: String?, cipherId: String?, cipherName: String?) {
                val cleanMode = if (mode == "cipher") "cipher" else "hub"
                val cleanId = cipherId?.takeIf { it.isNotBlank() }
                val cleanName = cipherName?.takeIf { it.isNotBlank() }
                post {
                  scannerRequest =
                    ScannerRequest(mode = cleanMode, cipherId = cleanId, cipherName = cleanName)
                }
              }
            },
            "TetraAndroidBridge",
          )
          webChromeClient = WebChromeClient()
          webViewClient = WebViewClient()
          loadUrl("file:///android_asset/tetra_cipher.html")
          webViewRef = this
        }
      },
      update = { webViewRef = it },
    )

    val activeScan = scannerRequest
    if (activeScan != null) {
      CipherScannerOverlay(
        mode = activeScan.mode,
        targetCipherId = activeScan.cipherId,
        targetCipherName = activeScan.cipherName,
        onDismiss = { scannerRequest = null },
        onApplyScan = { cipherId, text, suggestedShift, suggestedVariant, isMixedCaseBacon ->
          val reqMode = activeScan.mode
          scannerRequest = null
          val payload =
            JSONObject().apply {
              put("mode", reqMode)
              put("cipherId", cipherId ?: JSONObject.NULL)
              put("text", text)
              put("suggestedShift", suggestedShift ?: JSONObject.NULL)
              put("suggestedVariant", suggestedVariant ?: JSONObject.NULL)
              put("isMixedCaseBacon", isMixedCaseBacon)
            }
          webViewRef?.evaluateJavascript(
            "window.tetraReceiveScan && window.tetraReceiveScan($payload);",
            null,
          )
        },
      )
    }
  }
}
