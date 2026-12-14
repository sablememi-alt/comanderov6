package mx.comandero.licencia

/**
 * Modelo y reglas de la licencia (sin dependencias de Android ni Firebase: se prueba aparte).
 *
 * Firestore:
 *   licencias/{codigo}                    ← la edita solo el administrador
 *     cliente, telefono, plan (MENSUAL|ANUAL|PRUEBA|PERMANENTE), venceMs, activa,
 *     maxDispositivos, diasGracia, diasSinConexion, mensaje
 *   licencias/{codigo}/dispositivos/{id}  ← cada tableta se registra; el admin puede bloquearla
 *   pruebas/{id}                          ← prueba gratuita por tableta (una sola vez)
 *   config/general                        ← diasPrueba, contacto
 */
data class Licencia(
    val codigo: String,
    val cliente: String = "",
    val plan: String = "MENSUAL",
    val venceMs: Long = 0,
    val activa: Boolean = true,
    val maxDispositivos: Int = 1,
    val diasGracia: Int = 3,
    val diasSinConexion: Int = 7,
    val mensaje: String = "",
)

data class Dispositivo(val id: String, val bloqueado: Boolean = false)

/** Último estado conocido (se guarda en la tableta para trabajar sin internet unos días). */
data class Cache(
    val codigo: String = "",
    val licencia: Licencia? = null,
    val pruebaVenceMs: Long = 0,
    val bloqueado: Boolean = false,
    val ultimaHoraServidorMs: Long = 0,   // última vez que se habló con Firebase (hora del servidor)
)

sealed class EstadoLicencia(val permiteOperar: Boolean) {
    data object Verificando : EstadoLicencia(true)
    data object SinLicencia : EstadoLicencia(false)
    data class Activa(val diasRestantes: Long, val plan: String, val cliente: String) : EstadoLicencia(true)
    data class PorVencer(val diasRestantes: Long, val plan: String, val cliente: String) : EstadoLicencia(true)
    data class Prueba(val diasRestantes: Long) : EstadoLicencia(true)
    data class EnGracia(val diasParaBloqueo: Long) : EstadoLicencia(true)
    data class Vencida(val cliente: String) : EstadoLicencia(false)
    data object PruebaTerminada : EstadoLicencia(false)
    data class Suspendida(val mensaje: String) : EstadoLicencia(false)
    data object DispositivoBloqueado : EstadoLicencia(false)
    data class LimiteDispositivos(val max: Int) : EstadoLicencia(false)
    data class SinConexion(val dias: Long) : EstadoLicencia(false)
    data class Error(val mensaje: String) : EstadoLicencia(false)

    val titulo: String get() = when (this) {
        Verificando -> "Verificando licencia…"
        SinLicencia -> "Activa tu licencia"
        is Activa -> "Licencia activa"
        is PorVencer -> "Tu suscripción vence pronto"
        is Prueba -> "Periodo de prueba"
        is EnGracia -> "Suscripción vencida"
        is Vencida -> "Suscripción vencida"
        PruebaTerminada -> "Terminó el periodo de prueba"
        is Suspendida -> "Licencia suspendida"
        DispositivoBloqueado -> "Tableta bloqueada"
        is LimiteDispositivos -> "Límite de tabletas alcanzado"
        is SinConexion -> "Se requiere conexión a internet"
        is Error -> "No se pudo verificar la licencia"
    }

    val detalle: String get() = when (this) {
        Verificando -> ""
        SinLicencia -> "Escribe el código de licencia o inicia la prueba gratuita."
        is Activa -> if (plan.uppercase() == "PERMANENTE") "Licencia permanente" else "Plan ${plan.lowercase()} · ${diasRestantes} días restantes"
        is PorVencer -> "Vence en $diasRestantes ${if (diasRestantes == 1L) "día" else "días"}. Renueva para no interrumpir el servicio."
        is Prueba -> "Te ${if (diasRestantes == 1L) "queda 1 día" else "quedan $diasRestantes días"} de prueba."
        is EnGracia -> "Renueva hoy: la captura de comandas se bloqueará en $diasParaBloqueo ${if (diasParaBloqueo == 1L) "día" else "días"}."
        is Vencida -> "Renueva la suscripción para seguir capturando comandas."
        PruebaTerminada -> "Contrata un plan mensual o anual para continuar."
        is Suspendida -> mensaje.ifBlank { "Comunícate con tu proveedor." }
        DispositivoBloqueado -> "Esta tableta fue desactivada por el administrador."
        is LimiteDispositivos -> "La licencia permite $max ${if (max == 1) "tableta" else "tabletas"}. Libera una o amplía tu plan."
        is SinConexion -> "La tableta lleva $dias días sin verificar la licencia. Conéctala a internet."
        is Error -> mensaje
    }

    /** Mostrar aviso (banner) aunque se permita operar. */
    val avisar: Boolean get() = this is PorVencer || this is EnGracia || (this is Prueba && diasRestantes <= 5)
}

object ReglasLicencia {
    const val DIA = 86_400_000L
    const val DIAS_AVISO = 7L

    private fun diasHasta(finMs: Long, ahoraMs: Long): Long =
        if (finMs <= ahoraMs) 0 else (finMs - ahoraMs + DIA - 1) / DIA   // redondeo hacia arriba

    /**
     * Decide el estado a partir del último dato conocido y de una hora confiable [ahoraMs]
     * (hora del servidor o estimada a partir de ella, nunca solo el reloj de la tableta).
     */
    fun evaluar(c: Cache, ahoraMs: Long): EstadoLicencia {
        val lic = c.licencia
        // Sin conexión demasiado tiempo
        if (c.ultimaHoraServidorMs > 0) {
            val limite = (lic?.diasSinConexion ?: 7).coerceAtLeast(1)
            val sin = (ahoraMs - c.ultimaHoraServidorMs) / DIA
            if (sin > limite) return EstadoLicencia.SinConexion(sin)
        }
        if (lic == null) {
            if (c.pruebaVenceMs > 0) {
                return if (ahoraMs < c.pruebaVenceMs) EstadoLicencia.Prueba(diasHasta(c.pruebaVenceMs, ahoraMs))
                else EstadoLicencia.PruebaTerminada
            }
            return EstadoLicencia.SinLicencia
        }
        if (!lic.activa) return EstadoLicencia.Suspendida(lic.mensaje)
        if (c.bloqueado) return EstadoLicencia.DispositivoBloqueado
        if (lic.plan.uppercase() == "PERMANENTE") return EstadoLicencia.Activa(9999, lic.plan, lic.cliente)
        if (ahoraMs < lic.venceMs) {
            val d = diasHasta(lic.venceMs, ahoraMs)
            return if (d <= DIAS_AVISO) EstadoLicencia.PorVencer(d, lic.plan, lic.cliente) else EstadoLicencia.Activa(d, lic.plan, lic.cliente)
        }
        val finGracia = lic.venceMs + lic.diasGracia.coerceAtLeast(0) * DIA
        if (ahoraMs < finGracia) return EstadoLicencia.EnGracia(diasHasta(finGracia, ahoraMs))
        return EstadoLicencia.Vencida(lic.cliente)
    }

    /** Código de licencia legible y difícil de adivinar: CMR-XXXX-XXXX-XXXX (sin 0/O/1/I). */
    fun nuevoCodigo(azar: java.util.Random = java.security.SecureRandom()): String {
        val abc = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return "CMR-" + (1..3).joinToString("-") { (1..4).map { abc[azar.nextInt(abc.length)] }.joinToString("") }
    }

    fun normalizarCodigo(t: String): String {
        val limpio = t.uppercase().filter { it.isLetterOrDigit() }
        val cuerpo = limpio.removePrefix("CMR")
        return if (cuerpo.length == 12) "CMR-" + cuerpo.chunked(4).joinToString("-") else t.trim().uppercase()
    }
}
