package pt.upcacare.app.ui.medicamentos

import java.util.Calendar
import java.util.TimeZone

internal fun inicioDoDiaLocal(millis: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

internal fun adicionarDias(baseMillis: Long, dias: Int): Long =
    Calendar.getInstance().apply {
        timeInMillis = inicioDoDiaLocal(baseMillis)
        add(Calendar.DAY_OF_MONTH, dias)
    }.timeInMillis

internal fun localParaUtcMillis(localMillis: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = localMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

internal fun combinarDataUtcComHora(utcDateMillis: Long, hora: Int, minuto: Int): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcDateMillis }
    return Calendar.getInstance().apply {
        clear()
        set(
            utc.get(Calendar.YEAR),
            utc.get(Calendar.MONTH),
            utc.get(Calendar.DAY_OF_MONTH),
            hora,
            minuto,
            0
        )
    }.timeInMillis
}

internal fun utcParaLocalMillis(utcMillis: Long): Long =
    combinarDataUtcComHora(utcMillis, 0, 0)
