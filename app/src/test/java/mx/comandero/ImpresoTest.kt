package mx.comandero

import mx.comandero.data.*
import java.io.File

fun main(args: Array<String>) {
    val repo = MrTiendaRepository(LocalFileStore(File(args[0])), RepoSettings(dataDir = "MRTIENDA", comunesDir = "MRTIENDA\\COMUNES"))
    val emp = repo.empleados().first(); val ps = repo.productos().filter { it.precio > 0 }.take(3)
    val c = repo.abrirCuenta("MESA 9", 2, emp)
    val (c2, idx) = repo.enviarPartidas(c, ps.map { NuevaPartida(it, 1.0, "") }, emp)
    println("indices=$idx impresos antes=${repo.partidas(c2).map { it.impreso }}")
    repo.marcarImpresas(c2, idx)
    println("impresos después=${repo.partidas(c2).map { it.impreso }} total=${repo.cuenta(c2.archivo)?.importe}")
    val vendedor = repo.empleados().first { it.codigo == "000003" }
    println("mesero cancela impresa: " + runCatching { repo.cancelarPartida(c2, repo.partidas(c2)[0], vendedor) }.exceptionOrNull()?.message)
}
