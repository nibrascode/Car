package com.nibrascode.araba.core.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class ObdDeviceInfo(
  val name: String,
  val address: String,
  val isBonded: Boolean,
  val isBle: Boolean,
)

enum class ObdConnectionState {
  DISCONNECTED,
  CONNECTING,
  CONNECTED,
  ERROR,
}

data class ObdLiveTelemetry(
  val supportedPidsHex: String? = null,
  val rpm: Int? = null,
  val speedKmh: Int? = null,
  val coolantTempC: Int? = null,
  val intakeTempC: Int? = null,
  val throttlePercent: Int? = null,
  val batteryVoltageV: Double? = null,
  val engineLoadPercent: Int? = null,
  val stftPercent: Double? = null,
  val ltftPercent: Double? = null,
  val dtcCodes: List<String> = emptyList(),
  val lastUpdatedMillis: Long = System.currentTimeMillis(),
)

sealed interface ObdOperationResult {
  data object Success : ObdOperationResult
  data class Failure(val reasonKey: String, val detail: String? = null) : ObdOperationResult
}

@Singleton
class ObdBluetoothManager @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

  private val bluetoothAdapter: BluetoothAdapter?
    get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

  private val _connectionState = MutableStateFlow(ObdConnectionState.DISCONNECTED)
  val connectionState: StateFlow<ObdConnectionState> = _connectionState.asStateFlow()

  private val _connectedDevice = MutableStateFlow<ObdDeviceInfo?>(null)
  val connectedDevice: StateFlow<ObdDeviceInfo?> = _connectedDevice.asStateFlow()

  private val _discoveredDevices = MutableStateFlow<List<ObdDeviceInfo>>(emptyList())
  val discoveredDevices: StateFlow<List<ObdDeviceInfo>> = _discoveredDevices.asStateFlow()

  private val _telemetry = MutableStateFlow<ObdLiveTelemetry?>(null)
  val telemetry: StateFlow<ObdLiveTelemetry?> = _telemetry.asStateFlow()

  private var activeSocket: BluetoothSocket? = null
  private var bleScanCallback: ScanCallback? = null

  fun isBluetoothSupported(): Boolean = bluetoothAdapter != null

  fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

  @SuppressLint("MissingPermission")
  fun refreshBondedDevices(): List<ObdDeviceInfo> {
    val adapter = bluetoothAdapter ?: return emptyList()
    val bonded = runCatching {
      adapter.bondedDevices?.map { dev ->
        ObdDeviceInfo(
          name = dev.name ?: "OBD Adapter",
          address = dev.address,
          isBonded = true,
          isBle = dev.type == BluetoothDevice.DEVICE_TYPE_LE,
        )
      }.orEmpty()
    }.getOrDefault(emptyList())
    _discoveredDevices.value = bonded
    return bonded
  }

  @SuppressLint("MissingPermission")
  fun startBleScan() {
    val scanner = bluetoothAdapter?.bluetoothLeScanner ?: return
    stopBleScan()
    val cb = object : ScanCallback() {
      override fun onScanResult(callbackType: Int, result: ScanResult) {
        val dev = result.device ?: return
        val name = dev.name ?: result.scanRecord?.deviceName ?: return
        val item = ObdDeviceInfo(
          name = name,
          address = dev.address,
          isBonded = dev.bondState == BluetoothDevice.BOND_BONDED,
          isBle = true,
        )
        val current = _discoveredDevices.value
        if (current.none { it.address == item.address }) {
          _discoveredDevices.value = current + item
        }
      }
    }
    bleScanCallback = cb
    runCatching { scanner.startScan(cb) }
  }

  @SuppressLint("MissingPermission")
  fun stopBleScan() {
    val scanner = bluetoothAdapter?.bluetoothLeScanner ?: return
    bleScanCallback?.let { cb ->
      runCatching { scanner.stopScan(cb) }
    }
    bleScanCallback = null
  }

  @SuppressLint("MissingPermission")
  suspend fun connect(deviceInfo: ObdDeviceInfo): ObdOperationResult = withContext(Dispatchers.IO) {
    disconnect()
    val adapter = bluetoothAdapter
      ?: return@withContext ObdOperationResult.Failure("bt_unsupported")
    if (!adapter.isEnabled) {
      return@withContext ObdOperationResult.Failure("bt_disabled")
    }

    _connectionState.value = ObdConnectionState.CONNECTING
    return@withContext runCatching {
      stopBleScan()
      val device = adapter.getRemoteDevice(deviceInfo.address)
      runCatching { adapter.cancelDiscovery() }
      val socket = openSppSocketWithFallback(device)
      activeSocket = socket

      // Reset ELM327 and allow slow v1.5/v2.1 clones time to stabilize UART
      sendAtCommand(socket.inputStream, socket.outputStream, "ATZ")
      delay(350)
      sendAtCommand(socket.inputStream, socket.outputStream, "ATE0")
      sendAtCommand(socket.inputStream, socket.outputStream, "ATL0")
      sendAtCommand(socket.inputStream, socket.outputStream, "ATS0")
      sendAtCommand(socket.inputStream, socket.outputStream, "ATH0")
      sendAtCommand(socket.inputStream, socket.outputStream, "ATAT1")
      sendAtCommand(socket.inputStream, socket.outputStream, "ATST64")
      sendAtCommand(socket.inputStream, socket.outputStream, "ATSP0")

      _connectedDevice.value = deviceInfo
      _connectionState.value = ObdConnectionState.CONNECTED
      ObdOperationResult.Success
    }.getOrElse { err ->
      _connectionState.value = ObdConnectionState.ERROR
      ObdOperationResult.Failure("connect_failed", err.localizedMessage)
    }
  }

  @SuppressLint("MissingPermission")
  private fun openSppSocketWithFallback(device: BluetoothDevice): BluetoothSocket {
    val secure = runCatching {
      device.createRfcommSocketToServiceRecord(sppUuid).also { it.connect() }
    }
    if (secure.isSuccess) return secure.getOrThrow()

    val insecure = runCatching {
      device.createInsecureRfcommSocketToServiceRecord(sppUuid).also { it.connect() }
    }
    if (insecure.isSuccess) return insecure.getOrThrow()

    // Fallback for cheap ELM327 clones that fail SDP UUID lookup
    val channelOneMethod = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
    val fallbackSocket = channelOneMethod.invoke(device, 1) as BluetoothSocket
    return try {
      fallbackSocket.connect()
      fallbackSocket
    } catch (e: Exception) {
      runCatching { fallbackSocket.close() }
      throw e
    }
  }

  suspend fun readSupportedPidsAndTelemetry(): ObdOperationResult = withContext(Dispatchers.IO) {
    val socket = activeSocket ?: return@withContext ObdOperationResult.Failure("not_connected")
    if (!socket.isConnected) {
      _connectionState.value = ObdConnectionState.DISCONNECTED
      return@withContext ObdOperationResult.Failure("not_connected")
    }
    return@withContext runCatching {
      val input = socket.inputStream
      val output = socket.outputStream

      val pid0100 = sendAtCommand(input, output, "0100")
      val rpmRaw = sendAtCommand(input, output, "010C")
      val speedRaw = sendAtCommand(input, output, "010D")
      val coolantRaw = sendAtCommand(input, output, "0105")
      val intakeRaw = sendAtCommand(input, output, "010F")
      val throttleRaw = sendAtCommand(input, output, "0111")
      val batteryRaw = sendAtCommand(input, output, "ATRV")
      val loadRaw = sendAtCommand(input, output, "0104")
      val stftRaw = sendAtCommand(input, output, "0106")
      val ltftRaw = sendAtCommand(input, output, "0107")
      val dtcRaw = sendAtCommand(input, output, "03")
      val pendingDtcRaw = sendAtCommand(input, output, "07")
      val combinedDtcs = (parseDtcCodes(dtcRaw) + parsePendingDtcCodes(pendingDtcRaw)).distinct()

      _telemetry.value = ObdLiveTelemetry(
        supportedPidsHex = parseSupportedPidsHex(pid0100),
        rpm = parseRpm(rpmRaw),
        speedKmh = parseSingleBytePid(speedRaw, "410D"),
        coolantTempC = parseSingleBytePid(coolantRaw, "4105")?.let { it - 40 },
        intakeTempC = parseSingleBytePid(intakeRaw, "410F")?.let { it - 40 },
        throttlePercent = parseSingleBytePid(throttleRaw, "4111")?.let { (it * 100) / 255 },
        batteryVoltageV = parseBatteryVoltage(batteryRaw),
        engineLoadPercent = parseSingleBytePid(loadRaw, "4104")?.let { (it * 100) / 255 },
        stftPercent = parseFuelTrimPercent(stftRaw, "4106"),
        ltftPercent = parseFuelTrimPercent(ltftRaw, "4107"),
        dtcCodes = combinedDtcs,
        lastUpdatedMillis = System.currentTimeMillis(),
      )
      ObdOperationResult.Success
    }.getOrElse { err ->
      ObdOperationResult.Failure("read_failed", err.localizedMessage)
    }
  }

  suspend fun clearTroubleCodes(): ObdOperationResult = withContext(Dispatchers.IO) {
    val socket = activeSocket ?: return@withContext ObdOperationResult.Failure("not_connected")
    if (!socket.isConnected) {
      _connectionState.value = ObdConnectionState.DISCONNECTED
      return@withContext ObdOperationResult.Failure("not_connected")
    }
    return@withContext runCatching {
      val resp = sendAtCommand(socket.inputStream, socket.outputStream, "04")
      val clean = normalizeHexResponse(resp)
      if (!isErrorResponse(resp) && ("44" in clean || "OK" in clean)) {
        _telemetry.value = _telemetry.value?.copy(
          dtcCodes = emptyList(),
          lastUpdatedMillis = System.currentTimeMillis(),
        )
        ObdOperationResult.Success
      } else {
        ObdOperationResult.Failure("clear_failed", resp.ifBlank { null })
      }
    }.getOrElse { err ->
      ObdOperationResult.Failure("clear_failed", err.localizedMessage)
    }
  }

  fun disconnect() {
    stopBleScan()
    runCatching { activeSocket?.close() }
    activeSocket = null
    _connectedDevice.value = null
    _connectionState.value = ObdConnectionState.DISCONNECTED
  }

  private suspend fun sendAtCommand(input: InputStream, output: OutputStream, cmd: String): String {
    while (input.available() > 0) {
      input.read()
    }
    output.write("$cmd\r".toByteArray(Charsets.US_ASCII))
    output.flush()
    val sb = StringBuilder()
    val deadline = System.currentTimeMillis() + 2_500L
    while (System.currentTimeMillis() < deadline) {
      if (input.available() > 0) {
        val ch = input.read()
        if (ch == -1) break
        val c = ch.toChar()
        if (c == '>') break
        sb.append(c)
      } else {
        delay(25)
      }
    }
    return sb.toString().trim()
  }

  companion object {
    private val ERROR_TOKENS = listOf(
      "NODATA",
      "UNABLETOCONNECT",
      "CANERROR",
      "BUSERROR",
      "FBERROR",
      "BUFFERFULL",
      "ACTALERT",
      "LVRESET",
      "DATAERROR",
    )

    internal fun isErrorResponse(raw: String): Boolean {
      val stripped = raw.uppercase().replace(" ", "")
      if (stripped == "?" || stripped.endsWith("?")) return true
      return ERROR_TOKENS.any { token -> token in stripped }
    }

    internal fun normalizeHexResponse(raw: String, echoedCommand: String? = null): String {
      var text = raw.uppercase()
        .replace("\r", "\n")
        .replace("SEARCHING...", " ")
        .replace("BUS INIT...", " ")
        .replace("BUS INIT: ...OK", " ")
        .replace("STOPPED", " ")
      if (!echoedCommand.isNullOrBlank()) {
        text = text.replace(Regex("(?m)^\\s*${Regex.escape(echoedCommand.uppercase())}\\s*"), " ")
      }
      // Strip multi-frame ISO-TP CAN ECU headers + PCI sequence bytes if ATH1 leaked through
      text = text
        .replace(Regex("(?m)^\\s*7E[0-9A-F]\\s+1[0-9A-F]\\s+[0-9A-F]{2}\\s+"), "")
        .replace(Regex("(?m)^\\s*7E[0-9A-F]\\s+2[0-9A-F]\\s+"), "")
        .replace(Regex("(?m)^\\s*7E[0-9A-F]\\s+0[0-9A-F]\\s+"), "")
        .replace(Regex("(?m)^\\s*[0-9A-F]{3}\\s*$"), "")
        .replace(Regex("(?:^|\\s)[0-9A-F]:"), " ")
      return text.replace(Regex("\\s+"), "")
    }

    fun parseSupportedPidsHex(raw: String): String? {
      if (isErrorResponse(raw)) return null
      val clean = normalizeHexResponse(raw, "0100")
      val idx = clean.indexOf("4100")
      if (idx == -1 || clean.length < idx + 12) return null
      return clean.substring(idx + 4, idx + 12)
    }

    fun parseRpm(raw: String): Int? {
      if (isErrorResponse(raw)) return null
      val clean = normalizeHexResponse(raw, "010C")
      val idx = clean.indexOf("410C")
      if (idx == -1 || clean.length < idx + 8) return null
      val a = clean.substring(idx + 4, idx + 6).toIntOrNull(16) ?: return null
      val b = clean.substring(idx + 6, idx + 8).toIntOrNull(16) ?: return null
      return ((a * 256) + b) / 4
    }

    fun parseSingleBytePid(raw: String, header: String): Int? {
      if (isErrorResponse(raw)) return null
      val reqEcho = if (header.startsWith("41") && header.length == 4) "01${header.substring(2)}" else null
      val clean = normalizeHexResponse(raw, reqEcho)
      val idx = clean.indexOf(header)
      if (idx == -1 || clean.length < idx + 6) return null
      return clean.substring(idx + 4, idx + 6).toIntOrNull(16)
    }

    fun parseBatteryVoltage(raw: String): Double? {
      if (isErrorResponse(raw)) return null
      val cleaned = raw.uppercase().replace("ATRV", " ").trim()
      val match = Regex("(\\d+(?:\\.\\d+)?)\\s*V").find(cleaned)
        ?: Regex("(\\d+\\.\\d+)").find(cleaned)
        ?: return null
      val value = match.groupValues[1].toDoubleOrNull() ?: return null
      return value.takeIf { it in 5.0..32.0 }
    }

    fun parseFuelTrimPercent(raw: String, header: String): Double? {
      val byteA = parseSingleBytePid(raw, header) ?: return null
      return ((byteA - 128) * 100.0) / 128.0
    }

    fun parseDtcCodes(raw: String): List<String> =
      parseDtcCodesWithHeader(raw, requestCmd = "03", responseHeader = "43")

    fun parsePendingDtcCodes(raw: String): List<String> =
      parseDtcCodesWithHeader(raw, requestCmd = "07", responseHeader = "47")

    private fun parseDtcCodesWithHeader(
      raw: String,
      requestCmd: String,
      responseHeader: String,
    ): List<String> {
      if (raw.isBlank() || isErrorResponse(raw)) return emptyList()
      val clean = normalizeHexResponse(raw, requestCmd)
      val idx = clean.indexOf(responseHeader)
      if (idx == -1) return emptyList()
      val rawPayload = clean.substring(idx + 2).filter { it in '0'..'9' || it in 'A'..'F' }
      if (rawPayload.length < 2) return emptyList()

      // ISO 15765-4 CAN replies 43/47 <count_byte> <DTC1> <DTC2>... => payload hex length % 4 == 2
      val dtcHexStream = if (rawPayload.length % 4 == 2) {
        val count = rawPayload.substring(0, 2).toIntOrNull(16) ?: 0
        if (count == 0) return emptyList()
        rawPayload.substring(2).take(count * 4)
      } else {
        rawPayload
      }

      val codes = mutableListOf<String>()
      var i = 0
      while (i + 3 < dtcHexStream.length) {
        val chunk = dtcHexStream.substring(i, i + 4)
        i += 4
        if (chunk == "0000") continue
        val firstNibble = chunk[0].digitToIntOrNull(16) ?: continue
        val prefix = when (firstNibble ushr 2) {
          0 -> 'P'
          1 -> 'C'
          2 -> 'B'
          else -> 'U'
        }
        val secondChar = (firstNibble and 0x03).toString(16).uppercase()
        codes += "$prefix$secondChar${chunk.substring(1)}"
      }
      return codes.distinct()
    }
  }
}
