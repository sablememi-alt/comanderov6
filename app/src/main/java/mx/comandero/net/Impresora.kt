package mx.comandero.net

import java.net.InetSocketAddress
import java.net.Socket

/**
 * Destino de impresión de comandas:
 *  - "TERMICA"            → impresora compartida en la PC de MRTienda (SMB)
 *  - "192.168.1.50:9100"  → impresora de red (Ethernet / Wi-Fi) por puerto RAW 9100
 */
object Impresora {
    private val IP = Regex("""^(?:tcp://)?(\d{1,3}(?:\.\d{1,3}){3})(?::(\d+))?$""")

    fun esRed(destino: String) = IP.matches(destino.trim())

    /**
     * [carpeta] != null → modo «por carpeta»: se deja un archivo .prn en esa carpeta del recurso
     * compartido y el ayudante ImprimirComandas.ps1 de la PC lo manda a la impresora.
     */
    fun imprimir(destino: String, datos: ByteArray, smb: SmbFileStore?, copias: Int = 1, carpeta: String? = null) {
        if (carpeta != null) {
            val s = smb ?: error("Sin conexión con la PC")
            repeat(copias.coerceIn(1, 5)) { s.dejarArchivoComanda(carpeta, datos) }
            return
        }
        require(destino.isNotBlank()) { "No hay impresora configurada" }
        repeat(copias.coerceIn(1, 5)) {
            val m = IP.matchEntire(destino.trim())
            if (m != null) {
                val host = m.groupValues[1]
                val puerto = m.groupValues[2].toIntOrNull() ?: 9100
                Socket().use { s ->
                    s.connect(InetSocketAddress(host, puerto), 4000)
                    s.soTimeout = 8000
                    s.getOutputStream().apply { write(datos); flush() }
                }
            } else {
                (smb ?: error("Sin conexión con la PC")).imprimir(destino, datos)
            }
        }
    }
}
