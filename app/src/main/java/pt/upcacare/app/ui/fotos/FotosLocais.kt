package pt.upcacare.app.ui.fotos

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.AtomicFile
import java.io.FileNotFoundException
import java.io.IOException

internal class FotosLocais(private val context: Context) {
    private fun foto(uid: String, medicamentoId: String) =
        AtomicFile(ficheiroFoto(context.noBackupFilesDir, uid, medicamentoId))

    fun ler(uid: String, medicamentoId: String): Bitmap? = synchronized(acessoADisco) {
        try {
            foto(uid, medicamentoId).openRead().use { BitmapFactory.decodeStream(it) }
        } catch (_: FileNotFoundException) {
            null
        }
    }

    fun guardar(uid: String, medicamentoId: String, origem: Uri, validarSessao: () -> Unit) {
        val imagem = descodificar(context.contentResolver, origem)
        try {
            synchronized(acessoADisco) {
                validarSessao()
                val destino = foto(uid, medicamentoId)
                val fluxo = destino.startWrite()
                try {
                    if (!imagem.compress(Bitmap.CompressFormat.JPEG, 90, fluxo)) {
                        throw IOException("Não foi possível converter a imagem.")
                    }
                    validarSessao()
                    destino.finishWrite(fluxo)
                } catch (erro: Exception) {
                    destino.failWrite(fluxo)
                    throw erro
                }
            }
        } finally {
            imagem.recycle()
        }
    }

    fun remover(uid: String, medicamentoId: String) = synchronized(acessoADisco) {
        val destino = foto(uid, medicamentoId)
        destino.delete()
        if (destino.baseFile.exists()) throw IOException("Não foi possível remover a fotografia.")
    }

    private companion object {
        val acessoADisco = Any()
    }
}

private const val LIMITE_FOTO = 1536

private fun descodificar(resolver: ContentResolver, uri: Uri): Bitmap {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            val (largura, altura) = info.size.let { it.width to it.height }
            val maiorLado = maxOf(largura, altura)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            if (maiorLado > LIMITE_FOTO) {
                val escala = LIMITE_FOTO.toFloat() / maiorLado
                decoder.setTargetSize(
                    (largura * escala).toInt().coerceAtLeast(1),
                    (altura * escala).toInt().coerceAtLeast(1)
                )
            }
        }
    }

    val opcoes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opcoes) }
    if (opcoes.outWidth <= 0 || opcoes.outHeight <= 0) throw IOException("Imagem inválida.")

    val maiorLado = maxOf(opcoes.outWidth, opcoes.outHeight)
    var amostra = 1
    while (maiorLado / amostra > LIMITE_FOTO) amostra *= 2
    opcoes.inJustDecodeBounds = false
    opcoes.inSampleSize = amostra
    val original = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opcoes) }
        ?: throw IOException("Imagem inválida.")

    val orientacao = try {
        resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    } catch (_: IOException) {
        null
    }
    val matriz = Matrix()
    when (orientacao) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matriz.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matriz.setRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matriz.setScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matriz.setRotate(90f)
            matriz.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_90 -> matriz.setRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matriz.setRotate(-90f)
            matriz.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> matriz.setRotate(-90f)
    }
    if (matriz.isIdentity) return original
    return Bitmap.createBitmap(original, 0, 0, original.width, original.height, matriz, true)
        .also { if (it !== original) original.recycle() }
}
