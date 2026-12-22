package com.htp.gamebooster.adb

import android.content.Context
import android.os.Build
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import android.sun.security.x509.AlgorithmId
import android.sun.security.x509.CertificateAlgorithmId
import android.sun.security.x509.CertificateExtensions
import android.sun.security.x509.CertificateIssuerName
import android.sun.security.x509.CertificateSerialNumber
import android.sun.security.x509.CertificateSubjectName
import android.sun.security.x509.CertificateValidity
import android.sun.security.x509.CertificateVersion
import android.sun.security.x509.CertificateX509Key
import android.sun.security.x509.KeyIdentifier
import android.sun.security.x509.PrivateKeyUsageExtension
import android.sun.security.x509.SubjectKeyIdentifierExtension
import android.sun.security.x509.X500Name
import android.sun.security.x509.X509CertImpl
import android.sun.security.x509.X509CertInfo
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import java.util.Random

class HtpAdbManager private constructor(context: Context) : AbsAdbConnectionManager() {

    private val appContext = context.applicationContext
    private var mPrivateKey: PrivateKey
    private var mCertificate: Certificate

    private val shellMutex = Mutex()
    private var shellStream: AdbStream? = null
    private var shellWriter: BufferedWriter? = null
    private var shellReader: BufferedReader? = null

    private val _connectionState = MutableStateFlow(AdbState.DISCONNECTED)
    val connectionState: StateFlow<AdbState> = _connectionState.asStateFlow()

    private val _adbLogs = MutableStateFlow<List<String>>(emptyList())
    val adbLogs: StateFlow<List<String>> = _adbLogs.asStateFlow()

    enum class AdbState {
        DISCONNECTED,
        PAIRING,
        CONNECTING,
        CONNECTED
    }

    init {
        api = Build.VERSION.SDK_INT
        val keyFile = File(appContext.filesDir, "htp_adb_key.pk8")
        val certFile = File(appContext.filesDir, "htp_adb_cert.der")

        if (keyFile.exists() && certFile.exists()) {
            val loaded = runCatching {
                val keyBytes = keyFile.readBytes()
                val kf = KeyFactory.getInstance("RSA")
                val priv = kf.generatePrivate(PKCS8EncodedKeySpec(keyBytes))
                val cf = CertificateFactory.getInstance("X.509")
                val cert = certFile.inputStream().use { cf.generateCertificate(it) }
                priv to cert
            }.getOrNull()

            if (loaded != null) {
                mPrivateKey = loaded.first
                mCertificate = loaded.second
            } else {
                val generated = generateAndSaveKeyPair(keyFile, certFile)
                mPrivateKey = generated.first
                mCertificate = generated.second
            }
        } else {
            val generated = generateAndSaveKeyPair(keyFile, certFile)
            mPrivateKey = generated.first
            mCertificate = generated.second
        }
    }

    private fun generateAndSaveKeyPair(
        keyFile: File,
        certFile: File
    ): Pair<PrivateKey, Certificate> {
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048, SecureRandom())
        val kp = kpg.generateKeyPair()
        val priv = kp.private
        val pub = kp.public

        val subject = "CN=HTP Game Booster"
        val algo = "SHA512withRSA"
        val notBefore = Date()
        val notAfter = Date(System.currentTimeMillis() + 3650L * 86400_000L) // 10 years

        val extensions = CertificateExtensions()
        extensions.set(
            "SubjectKeyIdentifier",
            SubjectKeyIdentifierExtension(KeyIdentifier(pub).identifier)
        )
        val x500Name = X500Name(subject)
        extensions.set("PrivateKeyUsage", PrivateKeyUsageExtension(notBefore, notAfter))

        val certInfo = X509CertInfo()
        certInfo.set("version", CertificateVersion(2))
        certInfo.set("serialNumber", CertificateSerialNumber(Random().nextInt() and Int.MAX_VALUE))
        certInfo.set("algorithmID", CertificateAlgorithmId(AlgorithmId.get(algo)))
        certInfo.set("subject", CertificateSubjectName(x500Name))
        certInfo.set("key", CertificateX509Key(pub))
        certInfo.set("validity", CertificateValidity(notBefore, notAfter))
        certInfo.set("issuer", CertificateIssuerName(x500Name))
        certInfo.set("extensions", extensions)

        val certImpl = X509CertImpl(certInfo)
        certImpl.sign(priv, algo)

        keyFile.writeBytes(priv.encoded)
        certFile.writeBytes(certImpl.encoded)
        return priv to certImpl
    }

    override fun getPrivateKey(): PrivateKey = mPrivateKey

    override fun getCertificate(): Certificate = mCertificate

    override fun getDeviceName(): String = "HTP-GameBooster"

    fun appendLog(msg: String) {
        _adbLogs.value = (_adbLogs.value + msg).takeLast(30)
    }

    suspend fun pairDevice(host: String, port: Int, code: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            _connectionState.value = AdbState.PAIRING
            val cleanCode = code.trim()
            val targetHost = if (host.isBlank() || host.contains(":")) "127.0.0.1" else host.trim()
            appendLog("> Đang ghép đôi $targetHost:$port...")
            runCatching {
                var ok = runCatching { pair(targetHost, port, cleanCode) }.getOrDefault(false)
                if (!ok && targetHost != "127.0.0.1") {
                    appendLog("> Thử lại qua 127.0.0.1:$port...")
                    ok = pair("127.0.0.1", port, cleanCode)
                }
                if (ok) {
                    appendLog("✓ Ghép đôi thành công!")
                } else {
                    appendLog("✗ Ghép đôi thất bại. Hãy kiểm tra lại cổng & mã 6 số.")
                }
                _connectionState.value =
                    if (isConnected) AdbState.CONNECTED else AdbState.DISCONNECTED
                ok
            }.onFailure { e ->
                appendLog("✗ Lỗi ghép đôi: ${e.message}")
                _connectionState.value = AdbState.DISCONNECTED
            }
        }

    suspend fun connectToDevice(host: String, port: Int): Result<Boolean> =
        withContext(Dispatchers.IO) {
            _connectionState.value = AdbState.CONNECTING
            val targetHost = if (host.isBlank() || host.contains(":")) "127.0.0.1" else host.trim()
            appendLog("> Đang kết nối ADB tới $targetHost:$port...")
            runCatching {
                var ok = runCatching { connect(targetHost, port) }.getOrDefault(false)
                if (!ok && targetHost != "127.0.0.1") {
                    appendLog("> Thử lại qua 127.0.0.1:$port...")
                    ok = connect("127.0.0.1", port)
                }
                if (ok) {
                    _connectionState.value = AdbState.CONNECTED
                    appendLog("✓ Đã kết nối ADB thành công!")
                } else {
                    _connectionState.value = AdbState.DISCONNECTED
                    appendLog("✗ Không thể kết nối. Hãy kiểm tra Gỡ lỗi không dây đang BẬT.")
                }
                ok
            }.onFailure { e ->
                _connectionState.value = AdbState.DISCONNECTED
                appendLog("✗ Lỗi kết nối: ${e.message}")
            }
        }

    suspend fun autoConnectTls(timeoutMs: Long = 5000L): Result<Boolean> =
        withContext(Dispatchers.IO) {
            _connectionState.value = AdbState.CONNECTING
            appendLog("> Tự động tìm cổng Gỡ lỗi không dây...")
            runCatching {
                val ok = autoConnect(appContext, timeoutMs)
                if (ok) {
                    _connectionState.value = AdbState.CONNECTED
                    appendLog("✓ Kết nối ADB tự động thành công!")
                } else {
                    _connectionState.value = AdbState.DISCONNECTED
                    appendLog("✗ Chưa tự tìm thấy cổng. Hãy nhập cổng 5 số ở màn hình Gỡ lỗi không dây.")
                }
                ok
            }.onFailure { e ->
                _connectionState.value = AdbState.DISCONNECTED
                appendLog("✗ Lỗi tự động kết nối: ${e.message}")
            }
        }

    private fun closeShellQuietly() {
        runCatching { shellWriter?.close() }
        runCatching { shellReader?.close() }
        runCatching { shellStream?.close() }
        shellWriter = null
        shellReader = null
        shellStream = null
    }

    suspend fun disconnectAdb() = withContext(Dispatchers.IO) {
        closeShellQuietly()
        runCatching { disconnect() }
        _connectionState.value = AdbState.DISCONNECTED
        appendLog("> Đã ngắt kết nối ADB.")
    }

    suspend fun execShell(command: String): Result<String> = withContext(Dispatchers.IO) {
        shellMutex.withLock {
            if (!isConnected) {
                closeShellQuietly()
                _connectionState.value = AdbState.DISCONNECTED
                appendLog("✗ Chưa kết nối ADB!")
                return@withLock Result.failure(IllegalStateException("Chưa kết nối ADB"))
            }

            runCatching {
                appendLog("$ $command")
                if (shellStream == null || shellStream!!.isClosed || shellWriter == null || shellReader == null) {
                    closeShellQuietly()
                    val s = openStream("shell:")
                    shellStream = s
                    shellWriter = BufferedWriter(OutputStreamWriter(s.openOutputStream(), StandardCharsets.UTF_8))
                    shellReader = BufferedReader(InputStreamReader(s.openInputStream(), StandardCharsets.UTF_8))
                    // Disable PTY echo if present
                    shellWriter!!.write("stty -echo 2>/dev/null\n")
                    shellWriter!!.flush()
                }

                val marker = "__HTP_END_${System.nanoTime()}__"
                val fullCmd = "$command 2>&1; echo ${marker}:$?\n"
                shellWriter!!.write(fullCmd)
                shellWriter!!.flush()

                val output = StringBuilder()
                var exitCode = 0
                withTimeout(8000L) {
                    while (true) {
                        val line = shellReader!!.readLine() ?: break
                        val idx = line.indexOf(marker)
                        if (idx >= 0) {
                            val before = line.substring(0, idx).trim()
                            if (before.isNotEmpty()) {
                                if (output.isNotEmpty()) output.append('\n')
                                output.append(before)
                            }
                            val after = line.substring(idx + marker.length).removePrefix(":").trim()
                            exitCode = after.toIntOrNull() ?: 0
                            break
                        }
                        // Skip echoed command line if device PTY echoed it
                        if (line.contains(marker)) continue
                        if (line.trim() == "$command 2>&1; echo ${marker}:\$?".trim()) continue
                        if (output.isNotEmpty()) output.append('\n')
                        output.append(line)
                    }
                }

                val resultStr = output.toString().trim()
                if (resultStr.contains("SecurityException", ignoreCase = true) ||
                    resultStr.contains("Permission denial", ignoreCase = true)
                ) {
                    appendLog("⚠ Thiếu quyền bảo mật: Bật thêm 'Gỡ lỗi USB (Cài đặt bảo mật)' trong Nhà phát triển.")
                } else if (exitCode != 0 && resultStr.isEmpty()) {
                    appendLog("⚠ Lệnh trả về mã $exitCode")
                } else if (resultStr.isNotEmpty()) {
                    appendLog(resultStr)
                } else {
                    appendLog("✓ Thành công")
                }
                resultStr
            }.onFailure { e ->
                closeShellQuietly()
                appendLog("✗ Lỗi lệnh: ${e.message}")
                if (!isConnected) {
                    _connectionState.value = AdbState.DISCONNECTED
                }
            }
        }
    }

    fun refreshConnectionFlag() {
        _connectionState.value = if (isConnected) AdbState.CONNECTED else AdbState.DISCONNECTED
    }

    companion object {
        @Volatile
        private var instance: HtpAdbManager? = null

        fun getInstance(context: Context): HtpAdbManager {
            return instance ?: synchronized(this) {
                instance ?: HtpAdbManager(context).also { instance = it }
            }
        }
    }
}
