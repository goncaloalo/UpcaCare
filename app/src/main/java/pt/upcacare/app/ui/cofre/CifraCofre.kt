package pt.upcacare.app.ui.cofre

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.Key
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

internal const val LIMITE_DOCUMENTO = 20 * 1024 * 1024
internal const val SOBRECARGA_CIFRA = 12 + 16

internal class LimiteCofreException : IOException()

internal fun InputStream.lerAte(limite: Int): ByteArray {
    val resultado = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val n = read(buffer)
        if (n == -1) return resultado.toByteArray()
        if (n > limite - resultado.size()) throw LimiteCofreException()
        resultado.write(buffer, 0, n)
    }
}

internal fun cifrarCofre(chave: Key, dados: ByteArray, contexto: String): ByteArray {
    val cifra = Cipher.getInstance("AES/GCM/NoPadding")
    cifra.init(Cipher.ENCRYPT_MODE, chave)
    cifra.updateAAD(contexto.toByteArray(Charsets.UTF_8))
    check(cifra.iv.size == 12)
    return cifra.iv + cifra.doFinal(dados)
}

internal fun decifrarCofre(chave: Key, dados: ByteArray, contexto: String): ByteArray {
    require(dados.size >= SOBRECARGA_CIFRA)
    val cifra = Cipher.getInstance("AES/GCM/NoPadding")
    cifra.init(Cipher.DECRYPT_MODE, chave, GCMParameterSpec(128, dados, 0, 12))
    cifra.updateAAD(contexto.toByteArray(Charsets.UTF_8))
    return cifra.doFinal(dados, 12, dados.size - 12)
}
