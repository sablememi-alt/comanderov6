package mx.comandero

import mx.comandero.licencia.*
import mx.comandero.licencia.ReglasLicencia.DIA

fun main() {
    val ahora = 1_800_000_000_000L
    var fallas = 0
    fun check(nombre: String, e: EstadoLicencia, esperado: Class<*>, opera: Boolean) {
        val ok = esperado.isInstance(e) && e.permiteOperar == opera
        if (!ok) fallas++
        println("${if (ok) "OK " else "MAL"} $nombre -> ${e::class.simpleName} opera=${e.permiteOperar} | ${e.titulo}: ${e.detalle}")
    }
    val base = Licencia("CMR-AAAA-BBBB-CCCC", "Taquería", "MENSUAL", ahora + 20 * DIA, true, 2, 3, 7)
    val srv = ahora - DIA
    check("activa 20 días", ReglasLicencia.evaluar(Cache(licencia = base, ultimaHoraServidorMs = srv), ahora), EstadoLicencia.Activa::class.java, true)
    check("por vencer 5", ReglasLicencia.evaluar(Cache(licencia = base.copy(venceMs = ahora + 5 * DIA - 1000), ultimaHoraServidorMs = srv), ahora), EstadoLicencia.PorVencer::class.java, true)
    check("gracia día 1", ReglasLicencia.evaluar(Cache(licencia = base.copy(venceMs = ahora - DIA), ultimaHoraServidorMs = srv), ahora), EstadoLicencia.EnGracia::class.java, true)
    check("vencida", ReglasLicencia.evaluar(Cache(licencia = base.copy(venceMs = ahora - 4 * DIA), ultimaHoraServidorMs = srv), ahora), EstadoLicencia.Vencida::class.java, false)
    check("suspendida", ReglasLicencia.evaluar(Cache(licencia = base.copy(activa = false, mensaje = "Falta de pago"), ultimaHoraServidorMs = srv), ahora), EstadoLicencia.Suspendida::class.java, false)
    check("tableta bloqueada", ReglasLicencia.evaluar(Cache(licencia = base, bloqueado = true, ultimaHoraServidorMs = srv), ahora), EstadoLicencia.DispositivoBloqueado::class.java, false)
    check("sin conexión 9 días", ReglasLicencia.evaluar(Cache(licencia = base, ultimaHoraServidorMs = ahora - 9 * DIA), ahora), EstadoLicencia.SinConexion::class.java, false)
    check("permanente", ReglasLicencia.evaluar(Cache(licencia = base.copy(plan = "PERMANENTE", venceMs = 0), ultimaHoraServidorMs = srv), ahora), EstadoLicencia.Activa::class.java, true)
    check("prueba 10 días", ReglasLicencia.evaluar(Cache(pruebaVenceMs = ahora + 10 * DIA, ultimaHoraServidorMs = srv), ahora), EstadoLicencia.Prueba::class.java, true)
    check("prueba terminada", ReglasLicencia.evaluar(Cache(pruebaVenceMs = ahora - 1, ultimaHoraServidorMs = srv), ahora), EstadoLicencia.PruebaTerminada::class.java, false)
    check("sin licencia", ReglasLicencia.evaluar(Cache(), ahora), EstadoLicencia.SinLicencia::class.java, false)
    val codigos = (1..2000).map { ReglasLicencia.nuevoCodigo() }.toSet()
    println("códigos únicos: ${codigos.size}/2000 ejemplo=${codigos.first()} normalizar='${ReglasLicencia.normalizarCodigo("cmr abcd efgh jkmn")}'")
    println(if (fallas == 0) "TODAS LAS PRUEBAS PASARON" else "$fallas FALLAS")
}
