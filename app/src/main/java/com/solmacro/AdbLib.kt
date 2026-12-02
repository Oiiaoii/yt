package com.solmacro

import android.content.Context
import android.os.Build
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

// Wireless Debugging part (libadb-android by MuntashirAkon).
object AdbLib {
    private var mgr: Mgr? = null

    private fun m(c: Context): Mgr {
        var x = mgr
        if (x == null) {
            x = Mgr(c.applicationContext)
            mgr = x
        }
        return x
    }

    fun pair(c: Context, host: String, port: Int, code: String): Boolean = m(c).pair(host, port, code)

    fun connect(c: Context, host: String, port: Int): Boolean = m(c).connect(host, port)

    fun isUp(): Boolean = try { mgr?.isConnected() == true } catch (e: Throwable) { false }

    fun down() {
        try { mgr?.disconnect() } catch (e: Throwable) { }
    }

    // runs one shell command and returns what it printed
    fun run(c: Context, cmd: String): String {
        val st = m(c).openStream("shell:$cmd")
        try {
            return st.openInputStream().bufferedReader().readText()
        } finally {
            try { st.close() } catch (e: Throwable) { }
        }
    }

    // the key and the certificate are made once and kept, so the pairing survives app restarts
    private class Mgr(c: Context) : AbsAdbConnectionManager() {
        private val k: PrivateKey
        private val cert: Certificate

        init {
            val kf = File(c.filesDir, "adb_key.pk8")
            val cf = File(c.filesDir, "adb_cert.der")
            if (!kf.exists() || !cf.exists()) {
                val g = KeyPairGenerator.getInstance("RSA")
                g.initialize(2048)
                val kp = g.generateKeyPair()
                kf.writeBytes(kp.private.encoded)
                cf.writeBytes(makeCert(kp.public.encoded, kp.private))
            }
            k = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(kf.readBytes()))
            cert = CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(cf.readBytes()))
            setApi(Build.VERSION.SDK_INT)
        }

        override fun getPrivateKey(): PrivateKey = k
        override fun getCertificate(): Certificate = cert
        override fun getDeviceName(): String = "Brry"
    }

    // ---- a small self-signed X.509 certificate (SHA256 with RSA), written by hand so no extra library is needed ----
    private fun der(tag: Int, body: ByteArray): ByteArray {
        val o = ByteArrayOutputStream()
        o.write(tag)
        val n = body.size
        if (n < 128) o.write(n)
        else if (n < 256) { o.write(0x81); o.write(n) }
        else { o.write(0x82); o.write(n shr 8); o.write(n and 255) }
        o.write(body)
        return o.toByteArray()
    }

    private fun cat(vararg p: ByteArray): ByteArray {
        val o = ByteArrayOutputStream()
        for (x in p) o.write(x)
        return o.toByteArray()
    }

    private fun makeCert(spki: ByteArray, priv: PrivateKey): ByteArray {
        val alg = der(0x30, cat(der(0x06, byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0x86.toByte(), 0xF7.toByte(), 0x0D, 0x01, 0x01, 0x0B)), byteArrayOf(5, 0)))
        val name = der(0x30, der(0x31, der(0x30, cat(der(0x06, byteArrayOf(0x55, 0x04, 0x03)), der(0x0C, "Brry".toByteArray())))))
        val f = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US)
        f.timeZone = TimeZone.getTimeZone("UTC")
        val now = System.currentTimeMillis()
        val validity = der(0x30, cat(
            der(0x17, f.format(java.util.Date(now - 86400000L)).toByteArray()),
            der(0x17, f.format(java.util.Date(now + 86400000L * 3650L)).toByteArray())))
        val serial = byteArrayOf(0x01, 0x23, 0x45, 0x67, 0x59, 0x2B, 0x4D, 0x6F)
        val tbs = der(0x30, cat(der(0xA0, der(0x02, byteArrayOf(2))), der(0x02, serial), alg, name, validity, name, spki))
        val sg = Signature.getInstance("SHA256withRSA")
        sg.initSign(priv)
        sg.update(tbs)
        val sig = sg.sign()
        return der(0x30, cat(tbs, alg, der(0x03, cat(byteArrayOf(0), sig))))
    }
}
