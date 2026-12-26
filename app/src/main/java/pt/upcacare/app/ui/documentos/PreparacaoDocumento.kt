package pt.upcacare.app.ui.documentos

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.webkit.MimeTypeMap
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Locale

internal data class DocumentoPreparado(
    val dadosBase64: String,
    val mimeType: String
)

internal class PreparacaoDocumentoException(message: String) : IOException(message)

internal object PreparacaoDocumento {

    fun preparar(context: Context, uri: Uri): DocumentoPreparado {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: inferirMimePorExtensao(uri)
        val tipo = classificarMimeDocumento(mime)
            ?: throw PreparacaoDocumentoException("Formato não suportado. Escolha uma fotografia ou um ficheiro PDF.")

        return when (tipo) {
            TipoMediaDocumento.PDF -> prepararPdf(resolver, uri)
            TipoMediaDocumento.IMAGEM -> prepararImagem(resolver, uri)
        }
    }

    private fun inferirMimePorExtensao(uri: Uri): String? {
        val extensao = MimeTypeMap.getFileExtensionFromUrl(uri.toString())
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotBlank() }
            ?: return null
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extensao)
    }

    private fun prepararPdf(resolver: ContentResolver, uri: Uri): DocumentoPreparado {
        val bytes = try {
            val stream = resolver.openInputStream(uri)
                ?: throw PreparacaoDocumentoException("Não foi possível abrir o ficheiro PDF.")
            stream.use { lerBytesComLimite(it, LIMITE_BYTES_IA) }
        } catch (_: DocumentoDemasiadoGrandeException) {
            throw PreparacaoDocumentoException("O PDF excede o limite de 6 MB para análise.")
        }
        if (bytes.isEmpty()) {
            throw PreparacaoDocumentoException("O ficheiro PDF está vazio.")
        }
        return DocumentoPreparado(
            dadosBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
            mimeType = MIME_PDF_IA
        )
    }

    private fun prepararImagem(resolver: ContentResolver, uri: Uri): DocumentoPreparado {
        val bitmap = descodificarImagemComExif(resolver, uri)
        try {
            val saida = ByteArrayOutputStream()
            val qualidades = intArrayOf(85, 70, 55)
            var comprimido: ByteArray? = null
            for (qualidade in qualidades) {
                saida.reset()
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, qualidade, saida)) {
                    throw PreparacaoDocumentoException("Não foi possível preparar a imagem para análise.")
                }
                if (saida.size() in 1..LIMITE_BYTES_IA) {
                    comprimido = saida.toByteArray()
                    break
                }
            }
            val bytesFinais = comprimido
                ?: throw PreparacaoDocumentoException("A imagem excede o limite de 6 MB mesmo após compressão.")

            return DocumentoPreparado(
                dadosBase64 = Base64.encodeToString(bytesFinais, Base64.NO_WRAP),
                mimeType = MIME_JPEG_IA
            )
        } finally {
            bitmap.recycle()
        }
    }

    private fun descodificarImagemComExif(resolver: ContentResolver, uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return try {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val (alvoLargura, alvoAltura) = calcularDimensoesEscala(
                        info.size.width,
                        info.size.height,
                        LADO_MAXIMO_IMAGEM_IA
                    )
                    if (alvoLargura != info.size.width || alvoAltura != info.size.height) {
                        decoder.setTargetSize(alvoLargura, alvoAltura)
                    }
                }
            } catch (e: IOException) {
                throw PreparacaoDocumentoException("Não foi possível abrir a imagem selecionada.")
            }
        }

        val opcoes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opcoes) }
            ?: throw PreparacaoDocumentoException("Não foi possível abrir a imagem selecionada.")
        if (opcoes.outWidth <= 0 || opcoes.outHeight <= 0) {
            throw PreparacaoDocumentoException("A imagem selecionada é inválida.")
        }

        val maiorLado = maxOf(opcoes.outWidth, opcoes.outHeight)
        var amostra = 1
        while (maiorLado / (amostra * 2) >= LADO_MAXIMO_IMAGEM_IA) {
            amostra *= 2
        }
        opcoes.inJustDecodeBounds = false
        opcoes.inSampleSize = amostra
        val descodificado = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opcoes) }
            ?: throw PreparacaoDocumentoException("Não foi possível abrir a imagem selecionada.")

        val orientado = aplicarExifSeNecessario(resolver, uri, descodificado)
        val (alvoLargura, alvoAltura) = calcularDimensoesEscala(
            orientado.width,
            orientado.height,
            LADO_MAXIMO_IMAGEM_IA
        )
        if (alvoLargura == orientado.width && alvoAltura == orientado.height) {
            return orientado
        }
        val escalado = Bitmap.createScaledBitmap(orientado, alvoLargura, alvoAltura, true)
        if (escalado !== orientado) {
            orientado.recycle()
        }
        return escalado
    }

    private fun aplicarExifSeNecessario(
        resolver: ContentResolver,
        uri: Uri,
        original: Bitmap
    ): Bitmap {
        val orientacao = try {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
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
}
