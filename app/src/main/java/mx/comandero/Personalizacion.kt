package mx.comandero

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import mx.comandero.data.EscPosImagen
import mx.comandero.data.LetraTicket
import mx.comandero.data.TicketOpciones
import java.io.File

enum class ModoTema(val etiqueta: String) { OSCURO("Oscuro"), CLARO("Claro"), SISTEMA("Según el sistema") }

enum class TamanoBotones(val etiqueta: String, val minAncho: Int, val escalaTexto: Float) {
    COMPACTO("Compacto", 130, 0.92f),
    NORMAL("Normal", 160, 1f),
    GRANDE("Grande", 200, 1.12f),
}

/** Colores de acento disponibles (ARGB). */
val ACENTOS: List<Pair<String, Long>> = listOf(
    "Ámbar" to 0xFFF59E0B, "Naranja" to 0xFFF97316, "Rojo" to 0xFFEF4444, "Rosa" to 0xFFEC4899,
    "Violeta" to 0xFF8B5CF6, "Índigo" to 0xFF6366F1, "Azul" to 0xFF3B82F6, "Turquesa" to 0xFF14B8A6,
    "Esmeralda" to 0xFF10B981, "Oro" to 0xFFD4AF37,
)

/** Todo lo que el negocio puede personalizar. Se guarda en la tableta. */
data class Personalizacion(
    // Marca
    val nombreNegocio: String = "Mi Restaurante",
    val nombreApp: String = "Comandero MR",
    val lema: String = "Servicio a la mesa",
    val tieneLogoCliente: Boolean = false,
    val tieneLogoApp: Boolean = false,
    // Apariencia
    val acento: Long = 0xFFF59E0B,
    val tema: ModoTema = ModoTema.OSCURO,
    val botones: TamanoBotones = TamanoBotones.NORMAL,
    val mostrarImagenes: Boolean = true,
    val mostrarPrecios: Boolean = true,
    val sonidoAlEnviar: Boolean = true,
    // Ticket
    val ticketTitulo: String = "COMANDA",
    val ticketEncabezado: String = "",
    val ticketPie: String = "",
    val ticketLogo: Boolean = false,
    val ticketFolio: Boolean = true,
    val ticketComensales: Boolean = true,
    val ticketFecha: Boolean = true,
    val ticketMesero: Boolean = true,
    val ticketPrecios: Boolean = false,
    val ticketLetra: LetraTicket = LetraTicket.ALTA,
    val ticketMesaGrande: Boolean = true,
    val ticketLineasFinal: Int = 3,
    // Kiosco
    val kiosco: Boolean = false,
    val pinSalida: String = "",           // vacío = se usa el PIN de configuración
) {
    fun opcionesTicket(cortar: Boolean, logo: ByteArray?) = TicketOpciones(
        titulo = ticketTitulo, encabezado = ticketEncabezado, pie = ticketPie,
        mostrarFolio = ticketFolio, mostrarComensales = ticketComensales, mostrarFecha = ticketFecha,
        mostrarMesero = ticketMesero, mostrarPrecios = ticketPrecios, letraProductos = ticketLetra,
        mesaGrande = ticketMesaGrande, lineasAlFinal = ticketLineasFinal, cortar = cortar,
        logo = if (ticketLogo) logo else null,
    )

    fun guardar(ctx: Context) {
        val e = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        e.putString("nombreNegocio", nombreNegocio).putString("nombreApp", nombreApp).putString("lema", lema)
            .putBoolean("tieneLogoCliente", tieneLogoCliente).putBoolean("tieneLogoApp", tieneLogoApp)
            .putLong("acento", acento).putString("tema", tema.name).putString("botones", botones.name)
            .putBoolean("mostrarImagenes", mostrarImagenes).putBoolean("mostrarPrecios", mostrarPrecios)
            .putBoolean("sonidoAlEnviar", sonidoAlEnviar)
            .putString("ticketTitulo", ticketTitulo).putString("ticketEncabezado", ticketEncabezado)
            .putString("ticketPie", ticketPie).putBoolean("ticketLogo", ticketLogo)
            .putBoolean("ticketFolio", ticketFolio).putBoolean("ticketComensales", ticketComensales)
            .putBoolean("ticketFecha", ticketFecha).putBoolean("ticketMesero", ticketMesero)
            .putBoolean("ticketPrecios", ticketPrecios).putString("ticketLetra", ticketLetra.name)
            .putBoolean("ticketMesaGrande", ticketMesaGrande).putInt("ticketLineasFinal", ticketLineasFinal)
            .putBoolean("kiosco", kiosco).putString("pinSalida", pinSalida)
            .apply()
    }

    companion object {
        private const val PREFS = "personalizacion"
        const val LOGO_CLIENTE = "logo_cliente.png"
        const val LOGO_APP = "logo_app.png"

        fun cargar(ctx: Context): Personalizacion {
            val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val d = Personalizacion()
            fun s(k: String, v: String) = p.getString(k, v) ?: v
            return Personalizacion(
                nombreNegocio = s("nombreNegocio", d.nombreNegocio), nombreApp = s("nombreApp", d.nombreApp),
                lema = s("lema", d.lema),
                tieneLogoCliente = p.getBoolean("tieneLogoCliente", false) && File(ctx.filesDir, LOGO_CLIENTE).exists(),
                tieneLogoApp = p.getBoolean("tieneLogoApp", false) && File(ctx.filesDir, LOGO_APP).exists(),
                acento = p.getLong("acento", d.acento),
                tema = runCatching { ModoTema.valueOf(s("tema", d.tema.name)) }.getOrDefault(d.tema),
                botones = runCatching { TamanoBotones.valueOf(s("botones", d.botones.name)) }.getOrDefault(d.botones),
                mostrarImagenes = p.getBoolean("mostrarImagenes", d.mostrarImagenes),
                mostrarPrecios = p.getBoolean("mostrarPrecios", d.mostrarPrecios),
                sonidoAlEnviar = p.getBoolean("sonidoAlEnviar", d.sonidoAlEnviar),
                ticketTitulo = s("ticketTitulo", d.ticketTitulo), ticketEncabezado = s("ticketEncabezado", d.ticketEncabezado),
                ticketPie = s("ticketPie", d.ticketPie), ticketLogo = p.getBoolean("ticketLogo", d.ticketLogo),
                ticketFolio = p.getBoolean("ticketFolio", d.ticketFolio),
                ticketComensales = p.getBoolean("ticketComensales", d.ticketComensales),
                ticketFecha = p.getBoolean("ticketFecha", d.ticketFecha), ticketMesero = p.getBoolean("ticketMesero", d.ticketMesero),
                ticketPrecios = p.getBoolean("ticketPrecios", d.ticketPrecios),
                ticketLetra = runCatching { LetraTicket.valueOf(s("ticketLetra", d.ticketLetra.name)) }.getOrDefault(d.ticketLetra),
                ticketMesaGrande = p.getBoolean("ticketMesaGrande", d.ticketMesaGrande),
                ticketLineasFinal = p.getInt("ticketLineasFinal", d.ticketLineasFinal),
                kiosco = p.getBoolean("kiosco", d.kiosco), pinSalida = s("pinSalida", d.pinSalida),
            )
        }

        /** Copia la imagen elegida a la memoria de la app, reducida a [maxLado] px. */
        fun guardarImagen(ctx: Context, uri: Uri, nombre: String, maxLado: Int = 1024): Boolean = runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            var muestra = 1
            while (maxOf(opts.outWidth, opts.outHeight) / muestra > maxLado * 2) muestra *= 2
            val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra })
            } ?: return false
            val esc = minOf(1f, maxLado.toFloat() / maxOf(bmp.width, bmp.height))
            val final = if (esc < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * esc).toInt(), (bmp.height * esc).toInt(), true) else bmp
            File(ctx.filesDir, nombre).outputStream().use { final.compress(Bitmap.CompressFormat.PNG, 100, it) }
            true
        }.getOrDefault(false)

        fun borrarImagen(ctx: Context, nombre: String) { File(ctx.filesDir, nombre).delete() }

        fun cargarImagen(ctx: Context, nombre: String): Bitmap? =
            File(ctx.filesDir, nombre).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }

        /**
         * Logo para el ticket en ESC/POS: se ajusta a [anchoPct] % del ancho del papel,
         * sobre fondo blanco, tramado en blanco y negro.
         */
        fun logoEscPos(ctx: Context, columnas: Int, anchoPct: Int = 60): ByteArray? {
            val bmp = cargarImagen(ctx, LOGO_CLIENTE) ?: return null
            val maxPuntos = EscPosImagen.anchoMaximo(columnas) * anchoPct / 100
            val ancho = minOf(maxPuntos, bmp.width).coerceAtLeast(8)
            val alto = (bmp.height * ancho.toFloat() / bmp.width).toInt().coerceIn(8, 400)
            val esc = Bitmap.createScaledBitmap(bmp, ancho, alto, true)
            val px = IntArray(ancho * alto)
            esc.getPixels(px, 0, ancho, 0, 0, ancho, alto)
            // Centrar: margen blanco a la izquierda dentro del ancho total del papel
            val total = EscPosImagen.anchoMaximo(columnas)
            val margen = ((total - ancho) / 2).coerceAtLeast(0)
            val anchoFinal = ancho + margen
            val lienzo = IntArray(anchoFinal * alto) { Color.WHITE }
            for (y in 0 until alto) System.arraycopy(px, y * ancho, lienzo, y * anchoFinal + margen, ancho)
            return EscPosImagen.raster(anchoFinal, alto, lienzo)
        }
    }
}
