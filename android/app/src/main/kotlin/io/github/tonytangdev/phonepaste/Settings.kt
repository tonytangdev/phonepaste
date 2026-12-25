package io.github.tonytangdev.phonepaste

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.content.edit
import java.net.InetAddress
import java.net.InetSocketAddress
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import javax.security.auth.x500.X500Principal

/** What the phone remembers: who it is, and which computers it is paired with. */
class Settings(private val context: Context) {
    private val preferences = context.getSharedPreferences("phonepaste", Context.MODE_PRIVATE)

    init {
        preferences.keepTheOnlyComputer()
    }

    var computers: PairedComputers
        get() = PairedComputers(
            preferences.getString(COMPUTERS, null).orEmpty().split('\n').mapNotNull(::computerIn),
            preferences.getString(USUAL, null)?.let(::Fingerprint),
        )
        set(value) {
            val gone = computers.all.map { it.fingerprint } - value.all.map { it.fingerprint }.toSet()
            preferences.edit {
                putString(COMPUTERS, value.all.joinToString("\n", transform = ::lineFor))
                putString(USUAL, value.usual?.fingerprint?.hex)
            }
            gone.forEach { whereaboutsOf(it).forget() }
            offerInShareSheet(context, value)
        }

    /** Makes a computer the usual one, if it is still paired. */
    fun choose(fingerprint: String?) {
        computers = computers.choosing(computers.with(fingerprint?.let(::Fingerprint)) ?: return)
    }

    /** Where a computer was last seen; nowhere, and nothing is kept, without one. */
    fun whereaboutsOf(computer: Fingerprint?) = Whereabout(preferences, computer)

    /** Whether the person lets the phone listen for its computers, which it does until told otherwise. */
    var isListening: Boolean
        get() = preferences.getBoolean(LISTENING, true)
        set(value) = preferences.edit { putBoolean(LISTENING, value) }

    val encryption: Encryption
        get() = synchronized(KEY) {
            val keys = KeyStore.getInstance(KEYSTORE).apply { load(null) }
            if (!keys.containsAlias(KEY)) makeKey()
            Encryption(keys.getKey(KEY, null) as PrivateKey, keys.getCertificate(KEY) as X509Certificate)
        }

    /** This phone, as a computer gets to know it. */
    fun me(encryption: Encryption, tailnet: Tailnet) = Me(
        android.provider.Settings.Global.getString(context.contentResolver, "device_name") ?: Build.MODEL,
        encryption.fingerprint.hex.take(IDENTIFIER_LENGTH),
        tailnet.ownAddress,
        isListening,
    )

    /** In hardware where the phone has it; the key cannot be copied out. */
    private fun makeKey() {
        val purpose = KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_SIGN)
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            // TLS hashes some of what it signs itself, and hands that over as it is.
            .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_NONE)
            .setCertificateSubject(X500Principal("CN=phonepaste"))
            .build()
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, KEYSTORE).run {
            initialize(purpose)
            generateKeyPair()
        }
    }

    /** Where one computer was last on the Wi-Fi, and where it is when away. */
    class Whereabout(private val preferences: SharedPreferences, private val computer: Fingerprint?) {
        var lastAddress: InetSocketAddress?
            get() = address("last")
            set(value) = keep("last", value)

        var tailscaleAddress: InetSocketAddress?
            get() = address("tailscale")
            set(value) = keep("tailscale", value)

        fun forget() {
            lastAddress = null
            tailscaleAddress = null
        }

        private fun address(kind: String): InetSocketAddress? {
            val hex = computer?.hex ?: return null
            val host = preferences.getString("${kind}_host_$hex", null) ?: return null
            return InetSocketAddress(
                InetAddress.getByName(host),
                preferences.getInt("${kind}_port_$hex", DEVICE_PORT),
            )
        }

        private fun keep(kind: String, address: InetSocketAddress?) {
            val hex = computer?.hex ?: return
            preferences.edit {
                if (address == null) {
                    remove("${kind}_host_$hex")
                    remove("${kind}_port_$hex")
                } else {
                    putString("${kind}_host_$hex", address.address.hostAddress)
                    putInt("${kind}_port_$hex", address.port)
                }
            }
        }
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY = "phonepaste"
        const val IDENTIFIER_LENGTH = 16
        const val COMPUTERS = "computers"
        const val USUAL = "usual_computer"
        const val LISTENING = "listening"
        const val PARTS = 3

        // The name comes last: it is the only part that may hold a space, and it never holds a line break.
        fun lineFor(computer: PairedComputer) = "${computer.fingerprint.hex} ${computer.identifier} ${computer.name}"

        fun computerIn(line: String): PairedComputer? = line.split(' ', limit = PARTS)
            .takeIf { it.size == PARTS }
            ?.let { (fingerprint, identifier, name) -> PairedComputer(Fingerprint(fingerprint), name, identifier) }

        /** Up to 0.11 a phone had one computer, kept under names of its own. It stays paired. */
        fun SharedPreferences.keepTheOnlyComputer() {
            val hex = getString("computer_fingerprint", null) ?: return
            val only = PairedComputer(
                Fingerprint(hex),
                getString("computer_name", null).orEmpty(),
                getString("computer_identifier", null).orEmpty(),
            )
            edit {
                putString(COMPUTERS, lineFor(only))
                for (kind in listOf("last", "tailscale")) {
                    getString("computer_${kind}_host", null)?.let { putString("${kind}_host_$hex", it) }
                    putInt("${kind}_port_$hex", getInt("computer_${kind}_port", DEVICE_PORT))
                    remove("computer_${kind}_host")
                    remove("computer_${kind}_port")
                }
                listOf("fingerprint", "name", "identifier").forEach { remove("computer_$it") }
            }
        }
    }
}
