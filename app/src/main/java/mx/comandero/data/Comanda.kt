package mx.comandero.data

import mx.comandero.dbf.DOS850
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Tamaño de letra de los productos en el ticket. */
enum class LetraTicket(val etiqueta: String, val gs: Int) {
    NORMAL("Normal", 0x00),
    ALTA("Doble alto", 0x01),
    GRANDE("Doble alto y ancho", 0x11),
}

/** Todo lo personalizable del ticket de comanda. */
data class TicketOpciones(
    val titulo: String = "COMANDA",
    val encabezado: String = "",          // varias líneas (nombre del negocio, dirección…)
    val pie: String = "",                 // varias líneas al final
    val mostrarFolio: Boolean = true,
    val mostrarComensales: Boolean = true,
    val mostrarFecha: Boolean = true,
    val mostrarMesero: Boolean = true,
    val mostrarPrecios: Boolean = false,
    val letraProductos: LetraTicket = LetraTicket.ALTA,
    val mesaGrande: Boolean = true,
    val lineasAlFinal: Int = 3,
    val cortar: Boolean = true,
    /** Logo ya convertido a ESC/POS (GS v 0), o null. */
    val logo: ByteArray? = null,
)

/**
 * Genera el ticket de comanda en ESC/POS para impresoras térmicas de 80 mm (48 columnas)
 * o de 58 mm (32 columnas). Usa la página de códigos PC850, igual que los DBF de MRTienda,
 * así los acentos y la Ñ salen bien.
 */
object Comanda {

    data class Linea(val cantidad: Double, val texto: String, val comentario: String, val precio: Double = 0.0)

    fun desdePendientes(items: List<NuevaPartida>) = items.map {
        Linea(it.cantidad, it.producto.cantar.ifBlank { it.producto.nombre }, it.comentario, it.producto.precio)
    }

    fun desdePartidas(items: List<Partida>) = items.map { Linea(it.cantidad, it.descripcion, it.comentario, it.precio) }

    fun generar(
        cuenta: Cuenta,
        mesero: String,
        lineas: List<Linea>,
        columnas: Int = 48,
        op: TicketOpciones = TicketOpciones(),
        ahora: LocalDateTime = LocalDateTime.now(),
    ): ByteArray {
        val out = ByteArrayOutputStream()
        fun cmd(vararg b: Int) = b.forEach { out.write(it) }
        fun txt(s: String) = out.write(s.toByteArray(DOS850))
        fun ln(s: String = "") = txt(s + "\n")

        cmd(0x1B, 0x40)                 // ESC @  inicializar
        cmd(0x1B, 0x74, 2)              // ESC t 2  página de códigos PC850
        op.logo?.let { out.write(it); ln() } // ya viene centrado con margen (alineación izquierda)
        cmd(0x1B, 0x61, 1)              // centrado
        if (op.encabezado.isNotBlank()) {
            cmd(0x1B, 0x45, 1)
            op.encabezado.lines().filter { it.isNotBlank() }.forEach { l -> envolver(l.trim(), columnas).forEach { ln(it) } }
            cmd(0x1B, 0x45, 0)
            ln()
        }
        cmd(0x1D, 0x21, 0x11)           // doble alto y ancho
        if (op.titulo.isNotBlank()) ln(op.titulo.take(columnas / 2))
        if (!op.mesaGrande) cmd(0x1D, 0x21, 0x00)
        ln(textoMesa(cuenta.mesa))
        cmd(0x1D, 0x21, 0x00)
        val datos1 = listOfNotNull(
            if (op.mostrarFolio) "Folio ${cuenta.folio}" else null,
            if (op.mostrarComensales) "${cuenta.comensales} pers." else null,
        ).joinToString("  -  ")
        if (datos1.isNotBlank()) ln(datos1)
        val datos2 = listOfNotNull(
            if (op.mostrarFecha) ahora.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) else null,
            if (op.mostrarMesero && mesero.isNotBlank()) mesero else null,
        ).joinToString("  ")
        if (datos2.isNotBlank()) ln(datos2)
        cmd(0x1B, 0x61, 0)              // izquierda
        ln("-".repeat(columnas))

        // En doble ancho caben la mitad de columnas
        val colProd = if (op.letraProductos == LetraTicket.GRANDE) columnas / 2 else columnas
        var total = 0.0
        for (l in lineas) {
            val cant = cantidad(l.cantidad)
            cmd(0x1B, 0x45, 1)          // negritas
            cmd(0x1D, 0x21, op.letraProductos.gs)
            envolver("$cant  ${l.texto}", colProd, sangria = cant.length + 2).forEach { ln(it) }
            cmd(0x1D, 0x21, 0x00)
            cmd(0x1B, 0x45, 0)
            if (l.comentario.isNotBlank())
                envolver(">> ${l.comentario}", columnas - 3, sangria = 3).forEach { ln("   $it") }
            if (op.mostrarPrecios) {
                val imp = l.cantidad * l.precio
                total += imp
                ln(dinero(imp).padStart(columnas))
            }
        }
        ln("-".repeat(columnas))
        if (op.mostrarPrecios) {
            cmd(0x1B, 0x45, 1); ln(("TOTAL " + dinero(total)).padStart(columnas)); cmd(0x1B, 0x45, 0)
        }
        if (cuenta.observaciones.isNotBlank()) envolver("Obs: ${cuenta.observaciones}", columnas, 5).forEach { ln(it) }
        if (op.pie.isNotBlank()) {
            cmd(0x1B, 0x61, 1)
            ln()
            op.pie.lines().filter { it.isNotBlank() }.forEach { l -> envolver(l.trim(), columnas).forEach { ln(it) } }
            cmd(0x1B, 0x61, 0)
        }
        repeat(op.lineasAlFinal.coerceIn(0, 10)) { ln() }
        if (op.cortar) cmd(0x1D, 0x56, 0x42, 0x00) // GS V B 0: avanzar y corte parcial
        return out.toByteArray()
    }

    /**
     * Vista previa en texto plano (para mostrar en pantalla). Cada renglón lleva una marca:
     * 'G' = letra grande, 'B' = negritas, 'C' = centrado, 'L' = logo.
     */
    data class Renglon(val texto: String, val grande: Boolean = false, val negritas: Boolean = false, val centrado: Boolean = false, val logo: Boolean = false)

    fun vistaPrevia(cuenta: Cuenta, mesero: String, lineas: List<Linea>, columnas: Int, op: TicketOpciones, tieneLogo: Boolean,
                    ahora: LocalDateTime = LocalDateTime.now()): List<Renglon> {
        val r = mutableListOf<Renglon>()
        if (tieneLogo) r += Renglon("", logo = true, centrado = true)
        op.encabezado.lines().filter { it.isNotBlank() }.forEach { l -> envolver(l.trim(), columnas).forEach { r += Renglon(it, negritas = true, centrado = true) } }
        if (op.encabezado.isNotBlank()) r += Renglon("")
        if (op.titulo.isNotBlank()) r += Renglon(op.titulo.take(columnas / 2), grande = true, centrado = true)
        r += Renglon(textoMesa(cuenta.mesa), grande = op.mesaGrande, centrado = true)
        val d1 = listOfNotNull(if (op.mostrarFolio) "Folio ${cuenta.folio}" else null, if (op.mostrarComensales) "${cuenta.comensales} pers." else null).joinToString("  -  ")
        if (d1.isNotBlank()) r += Renglon(d1, centrado = true)
        val d2 = listOfNotNull(if (op.mostrarFecha) ahora.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) else null,
            if (op.mostrarMesero) mesero else null).joinToString("  ")
        if (d2.isNotBlank()) r += Renglon(d2, centrado = true)
        r += Renglon("-".repeat(columnas))
        val colProd = if (op.letraProductos == LetraTicket.GRANDE) columnas / 2 else columnas
        var total = 0.0
        for (l in lineas) {
            val cant = cantidad(l.cantidad)
            envolver("$cant  ${l.texto}", colProd, cant.length + 2).forEach { r += Renglon(it, grande = op.letraProductos != LetraTicket.NORMAL, negritas = true) }
            if (l.comentario.isNotBlank()) envolver(">> ${l.comentario}", columnas - 3, 3).forEach { r += Renglon("   $it") }
            if (op.mostrarPrecios) { total += l.cantidad * l.precio; r += Renglon(dinero(l.cantidad * l.precio).padStart(columnas)) }
        }
        r += Renglon("-".repeat(columnas))
        if (op.mostrarPrecios) r += Renglon(("TOTAL " + dinero(total)).padStart(columnas), negritas = true)
        if (cuenta.observaciones.isNotBlank()) envolver("Obs: ${cuenta.observaciones}", columnas, 5).forEach { r += Renglon(it) }
        op.pie.lines().filter { it.isNotBlank() }.forEach { l -> envolver(l.trim(), columnas).forEach { r += Renglon(it, centrado = true) } }
        return r
    }

    private fun textoMesa(mesa: String) = if (mesa.uppercase().startsWith("MESA")) mesa else "MESA $mesa"
    private fun cantidad(d: Double) = if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()
    private fun dinero(d: Double) = "$" + String.format(java.util.Locale.US, "%,.2f", d)

    /** Parte un texto en renglones de [ancho] columnas; los renglones siguientes llevan [sangria]. */
    fun envolver(texto: String, ancho: Int, sangria: Int = 0): List<String> {
        val res = mutableListOf<String>()
        var resto = texto.trim()
        var primera = true
        while (resto.isNotEmpty()) {
            val pref = if (primera) "" else " ".repeat(sangria)
            val disp = (ancho - pref.length).coerceAtLeast(1)
            if (resto.length <= disp) { res += pref + resto; break }
            var corte = resto.lastIndexOf(' ', disp)
            if (corte <= 0) corte = disp
            res += pref + resto.substring(0, corte).trimEnd()
            resto = resto.substring(corte).trimStart()
            primera = false
        }
        return res
    }
}

/**
 * Convierte una imagen (pixeles ARGB) a la orden ESC/POS «GS v 0» de imagen rasterizada,
 * en blanco y negro con tramado Floyd–Steinberg para que los logos con degradados se vean bien.
 */
object EscPosImagen {
    /** Puntos por renglón: 576 para 80 mm, 384 para 58 mm. */
    fun anchoMaximo(columnas: Int) = if (columnas <= 32) 384 else 576

    fun raster(ancho: Int, alto: Int, argb: IntArray, umbral: Int = 128): ByteArray {
        require(argb.size >= ancho * alto)
        // Luminancia (transparente = blanco)
        val lum = FloatArray(ancho * alto) { i ->
            val p = argb[i]
            val a = (p ushr 24) and 0xFF
            val r = (p shr 16) and 0xFF; val g = (p shr 8) and 0xFF; val b = p and 0xFF
            val l = 0.299f * r + 0.587f * g + 0.114f * b
            255f - (255f - l) * a / 255f
        }
        val bytesFila = (ancho + 7) / 8
        val datos = ByteArray(bytesFila * alto)
        for (y in 0 until alto) for (x in 0 until ancho) {
            val i = y * ancho + x
            val viejo = lum[i]
            val negro = viejo < umbral
            val err = viejo - if (negro) 0f else 255f
            if (negro) datos[y * bytesFila + x / 8] = (datos[y * bytesFila + x / 8].toInt() or (0x80 ushr (x % 8))).toByte()
            if (x + 1 < ancho) lum[i + 1] += err * 7 / 16
            if (y + 1 < alto) {
                if (x > 0) lum[i + ancho - 1] += err * 3 / 16
                lum[i + ancho] += err * 5 / 16
                if (x + 1 < ancho) lum[i + ancho + 1] += err * 1 / 16
            }
        }
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1D, 0x76, 0x30, 0x00,
            (bytesFila and 0xFF).toByte(), (bytesFila shr 8).toByte(),
            (alto and 0xFF).toByte(), (alto shr 8).toByte()))
        out.write(datos)
        return out.toByteArray()
    }
}
