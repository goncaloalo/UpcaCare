package pt.upcacare.app.ui.cofre

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlinx.coroutines.CancellationException

internal data class DocumentoCofre(val id: String, val nome: String, val tipo: String)
internal data class ListaCofre(val documentos: List<DocumentoCofre>, val temErros: Boolean)

internal class CofreLocal(context: Context, uid: String) {
    private val conta = MessageDigest.getInstance("SHA-256")
        .digest(uid.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
    private val pasta = File(context.noBackupFilesDir, "cofre/$conta")
    private val resolver = context.contentResolver
    private val alias = "upcacare.cofre.v1.$conta"

    fun listar(): ListaCofre {
        if (!pasta.exists()) return ListaCofre(emptyList(), false)
        val ficheiros = pasta.listFiles { ficheiro -> ficheiro.name.matches(nomeRegisto) }
            ?: throw IOException("Não foi possível ler o cofre.")
        val documentos = mutableListOf<DocumentoCofre>()
        var temErros = false
        for (ficheiro in ficheiros.sortedByDescending { it.lastModified() }) {
            try {
                documentos += DataInputStream(ficheiro.inputStream().buffered()).use {
                    lerMetadados(it, ficheiro.nameWithoutExtension)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                temErros = true
            }
        }
        return ListaCofre(documentos, temErros)
    }

    fun importar(uri: Uri) {
        val tipo = resolver.getType(uri)?.lowercase()
            ?: throw IOException("Não foi possível identificar o tipo de ficheiro.")
        if (tipo != "application/pdf" && !tipo.startsWith("image/")) {
            throw IOException("Escolha um PDF ou uma imagem.")
        }
        val nome = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            ?.substringAfterLast('/')?.substringAfterLast('\\')?.trim()?.take(240)
            ?.takeIf { it.isNotBlank() } ?: if (tipo == "application/pdf") "Documento.pdf" else "Imagem"
        val dados = resolver.openInputStream(uri)?.use { it.lerAte(LIMITE_DOCUMENTO) }
            ?: throw IOException("Não foi possível abrir o ficheiro.")
        if (dados.isEmpty()) throw IOException("O ficheiro está vazio.")

        if (!pasta.mkdirs() && !pasta.isDirectory) throw IOException("Não foi possível criar o cofre.")
        val id = UUID.randomUUID().toString()
        val chave = obterChave(criar = true)
        val metadados = ByteArrayOutputStream().also { bytes ->
            DataOutputStream(bytes).use {
                it.writeUTF(nome)
                it.writeUTF(tipo)
            }
        }.toByteArray()
        val cabecalho = cifrarCofre(chave, metadados, contexto(id, "metadados"))
        val corpo = cifrarCofre(chave, dados, contexto(id, "conteudo"))
        val temporario = File.createTempFile("cofre-", ".tmp", pasta)
        try {
            temporario.outputStream().use { ficheiro ->
                val saida = DataOutputStream(ficheiro)
                saida.writeInt(cabecalho.size)
                saida.write(cabecalho)
                saida.write(corpo)
                ficheiro.fd.sync()
            }
            if (!temporario.renameTo(registo(id))) throw IOException("Não foi possível guardar o documento.")
        } finally {
            temporario.delete()
        }
    }

    fun exportar(id: String, destino: Uri, sessaoValida: () -> Boolean) {
        val dados = DataInputStream(registo(id).inputStream().buffered()).use { entrada ->
            lerMetadados(entrada, id)
            decifrarCofre(
                obterChave(),
                entrada.lerAte(LIMITE_DOCUMENTO + SOBRECARGA_CIFRA),
                contexto(id, "conteudo")
            )
        }
        if (!sessaoValida()) throw CancellationException()
        val saida = resolver.openOutputStream(destino, "wt")
            ?: throw IOException("Não foi possível abrir o destino.")
        saida.use { it.write(dados) }
    }

    fun apagar(id: String) {
        if (!registo(id).delete()) throw IOException("Não foi possível apagar o documento.")
    }

    private fun lerMetadados(entrada: DataInputStream, id: String): DocumentoCofre {
        val tamanho = entrada.readInt()
        if (tamanho !in SOBRECARGA_CIFRA..4096) throw IOException("Documento inválido.")
        val cifra = ByteArray(tamanho).also(entrada::readFully)
        val dados = decifrarCofre(obterChave(), cifra, contexto(id, "metadados"))
        return DataInputStream(ByteArrayInputStream(dados)).use {
            DocumentoCofre(id, it.readUTF(), it.readUTF())
        }
    }

    private fun contexto(id: String, parte: String) = "upcacare.cofre.v1/$conta/$id/$parte"

    private fun registo(id: String): File {
        val nome = "$id.cofre"
        require(nome.matches(nomeRegisto))
        return File(pasta, nome)
    }

    private fun obterChave(criar: Boolean = false): SecretKey = synchronized(bloqueioChaves) {
        val cofre = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existente = cofre.getKey(alias, null) as? SecretKey
        if (existente != null) return@synchronized existente
        if (!criar) throw IOException("A chave do cofre está indisponível.")
        val gerador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gerador.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        gerador.generateKey()
    }

    private companion object {
        val bloqueioChaves = Any()
        val nomeRegisto = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.cofre")
    }
}
