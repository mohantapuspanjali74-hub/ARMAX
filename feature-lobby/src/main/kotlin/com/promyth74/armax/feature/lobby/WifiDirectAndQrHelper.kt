package com.promyth74.armax.feature.lobby

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.promyth74.armax.core.camera.ArmaxPermissionHelper
import com.promyth74.armax.core.camera.CameraStreamConfig
import com.promyth74.armax.core.camera.CameraXArmaxController
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.network.LanRoomQrPayload
import com.promyth74.armax.core.network.QrPairingCodec
import com.promyth74.armax.core.theme.ArmaxColors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Best-effort Android Wi-Fi Direct controller for peer-to-peer offline LAN sessions.
 * Gracefully reports unsupported hardware or missing permissions without crashing.
 */
class WifiDirectController(context: Context) {
    private val manager: WifiP2pManager? =
        runCatching { context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager }.getOrNull()
    private val channel: WifiP2pManager.Channel? =
        runCatching { manager?.initialize(context, context.mainLooper, null) }.getOrNull()

    val isSupported: Boolean get() = manager != null && channel != null

    @SuppressLint("MissingPermission")
    fun createGroup(onResult: (String) -> Unit) {
        val m = manager ?: return onResult("Wi-Fi Direct unavailable — use Mobile Hotspot")
        val ch = channel ?: return onResult("Wi-Fi Direct channel unavailable")
        runCatching {
            m.createGroup(
                ch,
                object : WifiP2pManager.ActionListener {
                    override fun onSuccess() = onResult("Wi-Fi Direct Group created (GO IP ~192.168.49.1)")
                    override fun onFailure(reason: Int) = onResult("Wi-Fi Direct group failed (code $reason) — use Hotspot")
                },
            )
        }.onFailure { onResult("Wi-Fi Direct permission required or unsupported") }
    }

    @SuppressLint("MissingPermission")
    fun discoverPeers(onStatus: (String) -> Unit, onPeers: (List<WifiP2pDevice>) -> Unit) {
        val m = manager ?: return onStatus("Wi-Fi Direct unavailable")
        val ch = channel ?: return onStatus("Wi-Fi Direct channel unavailable")
        runCatching {
            m.discoverPeers(
                ch,
                object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        onStatus("Scanning Wi-Fi Direct peers...")
                        m.requestPeers(ch) { list -> onPeers(list.deviceList.toList()) }
                    }
                    override fun onFailure(reason: Int) = onStatus("Peer scan failed (code $reason)")
                },
            )
        }.onFailure { onStatus("Nearby Wi-Fi permission required") }
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(deviceAddress: String, onStatus: (String) -> Unit) {
        val m = manager ?: return onStatus("Wi-Fi Direct unavailable")
        val ch = channel ?: return onStatus("Wi-Fi Direct channel unavailable")
        val cfg = WifiP2pConfig().apply { this.deviceAddress = deviceAddress }
        runCatching {
            m.connect(
                ch,
                cfg,
                object : WifiP2pManager.ActionListener {
                    override fun onSuccess() = onStatus("Wi-Fi Direct connecting to $deviceAddress...")
                    override fun onFailure(reason: Int) = onStatus("Connect failed (code $reason)")
                },
            )
        }.onFailure { onStatus("Wi-Fi Direct connect denied") }
    }

    fun release() {
        val m = manager ?: return
        val ch = channel ?: return
        runCatching { m.removeGroup(ch, null) }
    }
}

/**
 * Pure offline Compose Canvas QR renderer backed by ZXing QRCodeWriter (no cloud APIs).
 */
@Composable
fun QrCodeCanvas(
    payload: LanRoomQrPayload,
    size: Dp = 148.dp,
    modifier: Modifier = Modifier,
) {
    val matrix = remember(payload) {
        runCatching { QrPairingCodec.generateQrMatrix(payload, sizePx = 41) }.getOrNull()
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.White)
            .border(2.dp, ArmaxColors.Amber, RoundedCornerShape(4.dp))
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (matrix != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cellW = this.size.width / matrix.width.toFloat()
                val cellH = this.size.height / matrix.height.toFloat()
                for (y in 0 until matrix.height) {
                    for (x in 0 until matrix.width) {
                        if (matrix.isDark(x, y)) {
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset(x * cellW, y * cellH),
                                size = Size(cellW + 0.4f, cellH + 0.4f),
                            )
                        }
                    }
                }
            }
        } else {
            Text("QR ERR", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Black)
        }
    }
}

/**
 * 100% offline CameraX Y-plane QR Scanner dialog powered by ZXing MultiFormatReader.
 */
@Composable
fun OfflineQrScannerDialog(
    onDecoded: (LanRoomQrPayload) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hasCam = ArmaxPermissionHelper.hasCameraPermission(context)
    var status by remember { mutableStateOf(if (hasCam) "Point camera at host ARMAX QR code..." else "Camera permission required to scan QR.") }
    val reader = remember { MultiFormatReader() }
    val decodedOnce = remember { AtomicBoolean(false) }
    val cameraController = remember { CameraXArmaxController(context) }

    DisposableEffect(Unit) {
        onDispose { cameraController.release() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(ArmaxColors.Carbon)
                .border(1.dp, ArmaxColors.Amber, RoundedCornerShape(6.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("OFFLINE QR SCANNER", color = ArmaxColors.Amber, fontSize = 13.sp, fontWeight = FontWeight.Black)
                Text(status, color = ArmaxColors.Cyan, fontSize = 9.sp)
            }
            if (hasCam) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black)
                        .border(1.dp, ArmaxColors.Cyan.copy(alpha = 0.6f), RoundedCornerShape(4.dp)),
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            android.view.SurfaceView(ctx).also { sv ->
                                sv.holder.addCallback(object : android.view.SurfaceHolder.Callback {
                                    override fun surfaceCreated(holder: android.view.SurfaceHolder) {
                                        cameraController.configure(CameraStreamConfig.fromQuality(QualityProfile.LOW))
                                        val st = android.graphics.SurfaceTexture(0)
                                        // Decode Y-plane via CameraX analysis; preview stays lightweight
                                        cameraController.bindToSurfaceTexture(lifecycleOwner, st) { proxy, _ ->
                                            if (decodedOnce.get()) return@bindToSurfaceTexture
                                            val plane = proxy.planes.getOrNull(0) ?: return@bindToSurfaceTexture
                                            val buf = plane.buffer.duplicate()
                                            val bytes = ByteArray(buf.remaining())
                                            buf.get(bytes)
                                            val src = PlanarYUVLuminanceSource(
                                                bytes, plane.rowStride, proxy.height,
                                                0, 0, proxy.width.coerceAtMost(plane.rowStride), proxy.height, false,
                                            )
                                            val bitmap = BinaryBitmap(HybridBinarizer(src))
                                            val text = runCatching { reader.decodeWithState(bitmap).text }.getOrNull()
                                            reader.reset()
                                            if (text != null) {
                                                val parsed = QrPairingCodec.decode(text)
                                                if (parsed != null && decodedOnce.compareAndSet(false, true)) {
                                                    status = "Paired: ${parsed.roomCode}"
                                                    onDecoded(parsed)
                                                } else if (parsed == null) {
                                                    status = "QR detected, but not a valid ARMAX1 room"
                                                }
                                            }
                                        }
                                    }
                                    override fun surfaceChanged(holder: android.view.SurfaceHolder, format: Int, width: Int, height: Int) = Unit
                                    override fun surfaceDestroyed(holder: android.view.SurfaceHolder) = Unit
                                })
                            }
                        },
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.SurfaceElevated, contentColor = ArmaxColors.TextPrimary),
                    shape = RoundedCornerShape(4.dp),
                ) {
                    Text("CLOSE", fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
