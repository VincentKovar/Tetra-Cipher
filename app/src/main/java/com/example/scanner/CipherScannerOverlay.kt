package com.example.scanner

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

private val ObsidianBg = Color(0xFF11100E)
private val CardSurface = Color(0xFF1C1915)
private val BrushedGold = Color(0xFFD6B26A)
private val MutedGold = Color(0xFFA69C8B)
private val IvoryInk = Color(0xFFF4EFE6)

private enum class ScannerStep {
  CAPTURE,
  PROCESSING,
  REVIEW,
}

@Composable
fun CipherScannerOverlay(
  mode: String, // "hub" | "cipher"
  targetCipherId: String?,
  targetCipherName: String?,
  onDismiss: () -> Unit,
  onApplyScan: (
    cipherId: String?,
    text: String,
    suggestedShift: Int?,
    suggestedVariant: String?,
    isMixedCaseBacon: Boolean,
  ) -> Unit,
) {
  val context = LocalContext.current
  var step by remember { mutableStateOf(ScannerStep.CAPTURE) }
  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var cameraPermissionDenied by remember { mutableStateOf(false) }
  var scannedText by remember { mutableStateOf("") }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var torchEnabled by remember { mutableStateOf(false) }
  var hasFlash by remember { mutableStateOf(false) }

  var boundCamera by remember { mutableStateOf<Camera?>(null) }
  var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

  val recognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
  DisposableEffect(Unit) { onDispose { recognizer.close() } }

  fun processInputImage(image: InputImage) {
    step = ScannerStep.PROCESSING
    errorMessage = null
    recognizer
      .process(image)
      .addOnSuccessListener { visionText ->
        scannedText = visionText.text.trim()
        step = ScannerStep.REVIEW
      }
      .addOnFailureListener { exc ->
        Log.e("CipherScanner", "ML Kit OCR failed", exc)
        errorMessage = exc.localizedMessage ?: "Could not extract text from image."
        scannedText = ""
        step = ScannerStep.REVIEW
      }
  }

  fun processUri(uri: Uri) {
    try {
      val image = InputImage.fromFilePath(context, uri)
      processInputImage(image)
    } catch (e: Exception) {
      Log.e("CipherScanner", "Failed to read selected photo", e)
      errorMessage = "Unable to open selected image."
      step = ScannerStep.REVIEW
    }
  }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
      cameraPermissionDenied = !granted
    }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) processUri(uri)
    }

  BackHandler(enabled = true) {
    if (step == ScannerStep.REVIEW) {
      step = ScannerStep.CAPTURE
      errorMessage = null
    } else {
      onDismiss()
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(ObsidianBg.copy(alpha = 0.98f))
        .windowInsetsPadding(WindowInsets.safeDrawing)
  ) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
      // Top Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text =
              if (mode == "cipher" && !targetCipherName.isNullOrBlank())
                "SCAN INTO ${targetCipherName.uppercase()}"
              else "CIPHER OCR SCANNER",
            color = BrushedGold,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
          )
          Text(
            text =
              if (mode == "hub") "On-device text OCR + local cipher heuristics"
              else "Capture text directly into active input",
            color = MutedGold,
            fontSize = 12.sp,
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.size(48.dp).testTag("scanner_close_btn"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "Close scanner",
            tint = IvoryInk,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      when (step) {
        ScannerStep.CAPTURE -> {
          Box(
            modifier =
              Modifier.weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(CardSurface)
                .border(1.5.dp, BrushedGold.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
          ) {
            if (hasCameraPermission) {
              CameraPreviewPane(
                context = context,
                onCaptureReady = { capture, camera ->
                  imageCapture = capture
                  boundCamera = camera
                  hasFlash = camera.cameraInfo.hasFlashUnit()
                },
              )

              // Brushed-gold framing reticle
              Box(
                modifier =
                  Modifier.fillMaxWidth(0.84f)
                    .height(180.dp)
                    .border(
                      width = 2.dp,
                      color = BrushedGold.copy(alpha = 0.8f),
                      shape = RoundedCornerShape(12.dp),
                    )
              )

              Text(
                text = "Align cipher text inside frame",
                color = IvoryInk,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                modifier =
                  Modifier.align(Alignment.TopCenter)
                    .padding(top = 14.dp)
                    .background(ObsidianBg.copy(alpha = 0.72f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
              )
            } else {
              Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.CameraAlt,
                  contentDescription = null,
                  tint = BrushedGold,
                  modifier = Modifier.size(44.dp),
                )
                Text(
                  text =
                    if (cameraPermissionDenied)
                      "Camera access was declined. You can still import any clue from your Photo Library."
                    else "Enable the live camera to scan printed or written clues, or choose an existing photo.",
                  color = IvoryInk,
                  fontSize = 14.sp,
                )
                Button(
                  onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = BrushedGold,
                      contentColor = ObsidianBg,
                    ),
                  modifier = Modifier.height(48.dp).testTag("scanner_enable_camera_btn"),
                ) {
                  Icon(Icons.Filled.CameraAlt, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("Enable Live Camera", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                  onClick = {
                    photoPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  },
                  border = BorderStroke(1.dp, BrushedGold.copy(alpha = 0.5f)),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = BrushedGold),
                  modifier = Modifier.height(48.dp).testTag("scanner_gallery_fallback_btn"),
                ) {
                  Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("Choose Photo")
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(16.dp))

          // Bottom capture controls
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedButton(
              onClick = {
                photoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              },
              border = BorderStroke(1.dp, BrushedGold.copy(alpha = 0.45f)),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = IvoryInk),
              modifier = Modifier.height(48.dp).testTag("scanner_gallery_btn"),
            ) {
              Icon(Icons.Filled.PhotoLibrary, contentDescription = "Pick from photos", tint = BrushedGold)
              Spacer(Modifier.width(8.dp))
              Text("Photos", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }

            if (hasCameraPermission) {
              Button(
                onClick = {
                  val cap = imageCapture ?: return@Button
                  step = ScannerStep.PROCESSING
                  cap.takePicture(
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageCapturedCallback() {
                      override fun onCaptureSuccess(image: ImageProxy) {
                        try {
                          val bitmap = image.toBitmap()
                          val inputImg =
                            InputImage.fromBitmap(bitmap, image.imageInfo.rotationDegrees)
                          processInputImage(inputImg)
                        } catch (e: Exception) {
                          Log.e("CipherScanner", "Image conversion failed", e)
                          errorMessage = "Failed to process captured frame."
                          step = ScannerStep.REVIEW
                        } finally {
                          image.close()
                        }
                      }

                      override fun onError(exception: ImageCaptureException) {
                        Log.e("CipherScanner", "Capture failed", exception)
                        errorMessage = exception.localizedMessage ?: "Camera capture failed."
                        step = ScannerStep.REVIEW
                      }
                    },
                  )
                },
                shape = CircleShape,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = BrushedGold,
                    contentColor = ObsidianBg,
                  ),
                modifier = Modifier.size(68.dp).testTag("scanner_shutter_btn"),
              ) {
                Icon(
                  imageVector = Icons.Filled.CameraAlt,
                  contentDescription = "Capture photo",
                  modifier = Modifier.size(30.dp),
                )
              }

              IconButton(
                onClick = {
                  val cam = boundCamera ?: return@IconButton
                  if (hasFlash) {
                    torchEnabled = !torchEnabled
                    cam.cameraControl.enableTorch(torchEnabled)
                  }
                },
                enabled = hasFlash,
                modifier = Modifier.size(48.dp).testTag("scanner_torch_btn"),
              ) {
                Icon(
                  imageVector = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                  contentDescription = "Toggle flash",
                  tint = if (hasFlash) BrushedGold else MutedGold.copy(alpha = 0.35f),
                )
              }
            }
          }
        }

        ScannerStep.PROCESSING -> {
          Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              CircularProgressIndicator(color = BrushedGold)
              Text(
                text = "Extracting text on-device...",
                color = IvoryInk,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
              )
            }
          }
        }

        ScannerStep.REVIEW -> {
          val candidates = remember(scannedText) { CipherClassifier.classify(scannedText) }

          Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (!errorMessage.isNullOrBlank()) {
              Surface(
                color = Color(0xFF4A1B1B),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFB84A4A)),
              ) {
                Text(
                  text = errorMessage ?: "",
                  color = IvoryInk,
                  fontSize = 13.sp,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }

            if (scannedText.isBlank() && errorMessage.isNullOrBlank()) {
              Surface(
                color = CardSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BrushedGold.copy(alpha = 0.4f)),
              ) {
                Column(
                  modifier = Modifier.padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = "No readable characters detected",
                    color = BrushedGold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                  )
                  Text(
                    text =
                      "Text OCR works best on letters, A/B groups, and coordinate numbers. If you are looking at drawn Pigpen geometric symbols, transcribe them with the Pigpen keypad instead.",
                    color = MutedGold,
                    fontSize = 12.sp,
                  )
                  if (mode == "hub") {
                    OutlinedButton(
                      onClick = { onApplyScan("pigpen", "", null, null, false) },
                      border = BorderStroke(1.dp, BrushedGold),
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = BrushedGold),
                      modifier = Modifier.height(44.dp),
                    ) {
                      Text("Open Pigpen Symbol Keypad")
                    }
                  }
                }
              }
            }

            Text(
              text = "EXTRACTED TEXT (TAP TO EDIT TYPOS)",
              color = BrushedGold,
              fontSize = 11.sp,
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
              value = scannedText,
              onValueChange = { scannedText = it },
              placeholder = { Text("Type or refine scanned cipher text...", color = MutedGold) },
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedTextColor = IvoryInk,
                  unfocusedTextColor = IvoryInk,
                  focusedBorderColor = BrushedGold,
                  unfocusedBorderColor = BrushedGold.copy(alpha = 0.35f),
                  focusedContainerColor = CardSurface,
                  unfocusedContainerColor = CardSurface,
                ),
              modifier = Modifier.fillMaxWidth().testTag("scanner_ocr_input"),
              minLines = 3,
              maxLines = 6,
            )

            if (mode == "cipher" && !targetCipherId.isNullOrBlank()) {
              Button(
                onClick = {
                  val isMixed =
                    targetCipherId == "baconian" &&
                      CipherClassifier.classify(scannedText).any { it.isMixedCaseBacon }
                  onApplyScan(targetCipherId, scannedText, null, null, isMixed)
                },
                enabled = scannedText.isNotBlank(),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = BrushedGold,
                    contentColor = ObsidianBg,
                  ),
                modifier =
                  Modifier.fillMaxWidth().height(50.dp).testTag("scanner_use_text_btn"),
              ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "Use Text in ${targetCipherName ?: "Workspace"}",
                  fontWeight = FontWeight.Bold,
                )
              }
            } else if (candidates.isNotEmpty()) {
              Text(
                text = "DETECTED CIPHER CANDIDATES",
                color = BrushedGold,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
              )

              candidates.forEach { cand ->
                Surface(
                  color = CardSurface,
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, BrushedGold.copy(alpha = 0.38f)),
                  modifier =
                    Modifier.fillMaxWidth()
                      .clickable {
                        onApplyScan(
                          cand.cipherId,
                          scannedText,
                          cand.suggestedShift,
                          cand.suggestedVariant,
                          cand.isMixedCaseBacon,
                        )
                      }
                      .testTag("scanner_candidate_${cand.cipherId}"),
                ) {
                  Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Box(
                      modifier =
                        Modifier.clip(RoundedCornerShape(8.dp))
                          .background(BrushedGold.copy(alpha = 0.16f))
                          .border(1.dp, BrushedGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                          .padding(horizontal = 10.dp, vertical = 8.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = "${cand.confidencePct}%",
                        color = BrushedGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                      )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = cand.cipherName,
                        color = IvoryInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                      )
                      Text(
                        text = cand.groupLabel,
                        color = BrushedGold.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                      )
                      Text(
                        text = cand.reason,
                        color = MutedGold,
                        fontSize = 12.sp,
                      )
                    }

                    Text(
                      text = "→",
                      color = BrushedGold,
                      fontSize = 18.sp,
                      fontFamily = FontFamily.Monospace,
                    )
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = {
                  step = ScannerStep.CAPTURE
                  errorMessage = null
                },
                border = BorderStroke(1.dp, BrushedGold.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = IvoryInk),
                modifier = Modifier.weight(1f).height(48.dp).testTag("scanner_retake_btn"),
              ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, tint = BrushedGold)
                Spacer(Modifier.width(6.dp))
                Text("Retake")
              }

              OutlinedButton(
                onClick = {
                  photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                border = BorderStroke(1.dp, BrushedGold.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = IvoryInk),
                modifier = Modifier.weight(1f).height(48.dp),
              ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = BrushedGold)
                Spacer(Modifier.width(6.dp))
                Text("Photos")
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CameraPreviewPane(
  context: Context,
  onCaptureReady: (ImageCapture, Camera) -> Unit,
) {
  val lifecycleOwner = LocalLifecycleOwner.current
  val previewView = remember {
    PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
  }

  DisposableEffect(lifecycleOwner) {
    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
    val executor = ContextCompat.getMainExecutor(context)
    var cameraProvider: ProcessCameraProvider? = null

    cameraProviderFuture.addListener(
      {
        try {
          val provider = cameraProviderFuture.get()
          cameraProvider = provider
          val preview =
            Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
          val capture =
            ImageCapture.Builder()
              .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
              .build()
          provider.unbindAll()
          val camera =
            provider.bindToLifecycle(
              lifecycleOwner,
              CameraSelector.DEFAULT_BACK_CAMERA,
              preview,
              capture,
            )
          onCaptureReady(capture, camera)
        } catch (e: Exception) {
          Log.e("CipherScanner", "Failed to bind CameraX preview", e)
        }
      },
      executor,
    )

    onDispose { cameraProvider?.unbindAll() }
  }

  AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
}
