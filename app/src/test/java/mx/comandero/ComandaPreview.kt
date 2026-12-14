package mx.comandero

import mx.comandero.data.*
import java.io.File

/** Genera comandas de ejemplo en ESC/POS: args[0]=80mm, args[1]=58mm, args[2]=logo raster. */
fun main(args: Array<String>) {
    val c = Cuenta(0, "PD000001", "00000995", "7", "", null, "14:19", 4, 3, 0.0, "", "", "", "Junto a la ventana", false)
    val l = listOf(
        Comanda.Linea(2.0, "TACOS DE ARRACHERA", "sin cebolla, salsa aparte", 95.0),
        Comanda.Linea(1.0, "HAMBURGUESA DOBLE CON TOCINO Y QUESO MANCHEGO GRATINADO", "término medio", 189.0),
        Comanda.Linea(1.5, "CAMARÓN AL AJILLO (KG)", "ÑOÑO", 420.0),
    )
    // Logo sintético: círculo con degradado de 300x120
    val w = 300; val h = 120
    val px = IntArray(w * h) { i ->
        val x = i % w; val y = i / w
        val d = Math.hypot((x - 60).toDouble(), (y - 60).toDouble())
        if (d < 55) { val g = (x * 255 / w); (0xFF shl 24) or (g shl 16) or (g shl 8) or g }
        else if (x in 130..290 && y in 40..80) 0xFF000000.toInt() else 0x00000000
    }
    val logo = EscPosImagen.raster(w, h, px)
    File(args[2]).writeBytes(logo)
    val op = TicketOpciones(encabezado = "TAQUERÍA EL GÜERO\nAv. Juárez 123", pie = "¡Gracias!", mostrarPrecios = true,
        letraProductos = LetraTicket.GRANDE, logo = logo)
    File(args[0]).writeBytes(Comanda.generar(c, "ADMINISTRADOR", l, 48, op))
    File(args[1]).writeBytes(Comanda.generar(c, "ADMINISTRADOR", l, 32, op.copy(logo = null, letraProductos = LetraTicket.ALTA)))
    Comanda.vistaPrevia(c, "ADMIN", l, 48, op, true).forEach { println((if (it.grande) "G" else " ") + (if (it.negritas) "B" else " ") + (if (it.centrado) "C" else " ") + "|" + it.texto) }
}
