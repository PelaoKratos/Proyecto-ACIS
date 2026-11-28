package com.example.proyecto_acis.data.local.cuenta

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.gson.Gson
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Guarda y recupera la sesión remota cifrada con AES-GCM y una clave de Android Keystore. */
class SesionCifrada(context: Context) : AlmacenSesion {
    private val preferencias = context.getSharedPreferences("cuenta_cifrada", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val alias = "acis_sesion_v1"

    /** Reutiliza la clave protegida por el dispositivo o la crea para cifrar la sesión. */
    private fun clave(): SecretKey {
        val almacen = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (almacen.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }

    /** Descifra la sesión guardada; si el contenido no es válido, la descarta como ausente. */
    override fun leer(): SesionGuardada? {
        val texto = preferencias.getString("sesion", null) ?: return null
        return try {
            val partes = texto.split(":")
            require(partes.size == 2)
            val cifrado = Cipher.getInstance("AES/GCM/NoPadding")
            cifrado.init(Cipher.DECRYPT_MODE, clave(), GCMParameterSpec(128, Base64.decode(partes[0], Base64.NO_WRAP)))
            gson.fromJson(String(cifrado.doFinal(Base64.decode(partes[1], Base64.NO_WRAP)), Charsets.UTF_8), SesionGuardada::class.java)
        } catch (_: Exception) {
            borrar()
            null
        }
    }

    override fun guardar(sesion: SesionGuardada) {
        val cifrado = Cipher.getInstance("AES/GCM/NoPadding")
        cifrado.init(Cipher.ENCRYPT_MODE, clave())
        val contenido = cifrado.doFinal(gson.toJson(sesion).toByteArray(Charsets.UTF_8))
        val texto = Base64.encodeToString(cifrado.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(contenido, Base64.NO_WRAP)
        check(preferencias.edit().putString("sesion", texto).commit()) { "No se pudo guardar la sesión." }
    }

    override fun borrar() {
        check(preferencias.edit().remove("sesion").commit()) { "No se pudo cerrar la sesión local." }
    }
}
