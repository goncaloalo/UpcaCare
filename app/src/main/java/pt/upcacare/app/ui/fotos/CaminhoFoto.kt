package pt.upcacare.app.ui.fotos

import java.io.File
import java.security.MessageDigest

internal fun ficheiroFoto(base: File, uid: String, medicamentoId: String): File =
    base.resolve("fotos_medicamentos").resolve(chaveLocal(uid)).resolve("${chaveLocal(medicamentoId)}.jpg")

private fun chaveLocal(id: String): String = MessageDigest.getInstance("SHA-256")
    .digest(id.toByteArray(Charsets.UTF_8))
    .joinToString("") { "%02x".format(it) }
