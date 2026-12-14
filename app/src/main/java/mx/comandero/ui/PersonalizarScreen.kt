package mx.comandero.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.comandero.ACENTOS
import mx.comandero.Kiosco
import mx.comandero.MainActivity
import mx.comandero.MainViewModel
import mx.comandero.ModoTema
import mx.comandero.TamanoBotones
import mx.comandero.data.Comanda
import mx.comandero.data.LetraTicket

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalizarScreen(vm: MainViewModel, activity: MainActivity) {
    val p by vm.personalizacion.collectAsState()
    val logoCliente by vm.logoCliente.collectAsState()
    val logoApp by vm.logoApp.collectAsState()
    val config by vm.config.collectAsState()
    var seccion by remember { mutableStateOf(0) }
    val ancha = LocalConfiguration.current.screenWidthDp >= 900
    fun set(n: mx.comandero.Personalizacion) = vm.actualizarPersonalizacion(n)

    val elegirCliente = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u -> u?.let { vm.elegirLogo(it, true) } }
    val elegirApp = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u -> u?.let { vm.elegirLogo(it, false) } }

    Column(Modifier.fillMaxSize()) {
        BarraSuperior("Personalizar", "Los cambios se ven al instante; pulsa Guardar para conservarlos") {
            BotonPremium("Cancelar", vm::cancelarPersonalizacion, estilo = EstiloBoton.SECUNDARIO, alto = 46.dp)
            BotonPremium("Guardar", vm::guardarPersonalizacion, icono = Icons.Default.Check, alto = 46.dp)
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                Triple("Marca", Icons.Default.Storefront, 0), Triple("Apariencia", Icons.Default.Brush, 1),
                Triple("Ticket", Icons.Default.Receipt, 2), Triple("Kiosco", Icons.Default.Lock, 3),
            ).forEach { (t, i, n) -> Pastilla(t, seccion == n, { seccion = n }, icono = i) }
        }

        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (seccion) {
                    // ------------------------------------------------------------ MARCA
                    0 -> {
                        TarjetaPremium(Modifier.fillMaxWidth()) {
                            TituloSeccion("Tu negocio", Icons.Default.Storefront)
                            Spacer(Modifier.height(12.dp))
                            CampoPremium(p.nombreNegocio, { set(p.copy(nombreNegocio = it.take(40))) }, "Nombre del negocio", Modifier.fillMaxWidth())
                            Spacer(Modifier.height(10.dp))
                            CampoPremium(p.lema, { set(p.copy(lema = it.take(60))) }, "Lema o subtítulo", Modifier.fillMaxWidth())
                            Spacer(Modifier.height(10.dp))
                            CampoPremium(p.nombreApp, { set(p.copy(nombreApp = it.take(30))) }, "Nombre de la aplicación", Modifier.fillMaxWidth())
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            SelectorLogo("Logo del negocio", "Se muestra al iniciar sesión y puede imprimirse en el ticket",
                                logoCliente, { elegirCliente.launch("image/*") }, { vm.quitarLogo(true) })
                            SelectorLogo("Logo de la aplicación", "Se usa si no hay logo del negocio",
                                logoApp, { elegirApp.launch("image/*") }, { vm.quitarLogo(false) })
                        }
                    }
                    // ------------------------------------------------------------ APARIENCIA
                    1 -> {
                        TarjetaPremium(Modifier.fillMaxWidth()) {
                            TituloSeccion("Color principal", Icons.Default.Brush)
                            Spacer(Modifier.height(12.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ACENTOS.forEach { (nombre, c) ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        MuestraColor(Color(c), p.acento == c) { set(p.copy(acento = c)) }
                                        Text(nombre, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        TarjetaPremium(Modifier.fillMaxWidth()) {
                            Text("Tema", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ModoTema.entries.forEach { m -> Pastilla(m.etiqueta, p.tema == m, { set(p.copy(tema = m)) }) }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text("Tamaño de los botones de productos", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TamanoBotones.entries.forEach { t -> Pastilla(t.etiqueta, p.botones == t, { set(p.copy(botones = t)) }) }
                            }
                            Spacer(Modifier.height(12.dp))
                            FilaSwitch("Mostrar imágenes de productos", p.mostrarImagenes, { set(p.copy(mostrarImagenes = it)) },
                                "Requiere la carpeta de imágenes en Configuración")
                            FilaSwitch("Mostrar precios en los botones", p.mostrarPrecios, { set(p.copy(mostrarPrecios = it)) })
                            FilaSwitch("Sonido al enviar comanda", p.sonidoAlEnviar, { set(p.copy(sonidoAlEnviar = it)) })
                        }
                        TarjetaPremium(Modifier.fillMaxWidth()) {
                            Text("Vista previa", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                BotonPremium("Principal", {}, icono = Icons.Default.Check)
                                BotonPremium("Secundario", {}, estilo = EstiloBoton.SECUNDARIO)
                                Pastilla("Pastilla", true, {})
                            }
                        }
                    }
                    // ------------------------------------------------------------ TICKET
                    2 -> {
                        TarjetaPremium(Modifier.fillMaxWidth()) {
                            TituloSeccion("Textos del ticket", Icons.Default.Receipt)
                            Spacer(Modifier.height(12.dp))
                            CampoPremium(p.ticketTitulo, { set(p.copy(ticketTitulo = it.take(24))) }, "Título (ej. COMANDA, COCINA, BARRA)", Modifier.fillMaxWidth())
                            Spacer(Modifier.height(10.dp))
                            CampoPremium(p.ticketEncabezado, { set(p.copy(ticketEncabezado = it.take(300))) }, "Encabezado (nombre, dirección…, una línea por renglón)",
                                Modifier.fillMaxWidth(), singleLine = false, minLines = 2)
                            Spacer(Modifier.height(10.dp))
                            CampoPremium(p.ticketPie, { set(p.copy(ticketPie = it.take(300))) }, "Pie del ticket", Modifier.fillMaxWidth(), singleLine = false, minLines = 2)
                        }
                        TarjetaPremium(Modifier.fillMaxWidth()) {
                            Text("Contenido", style = MaterialTheme.typography.titleMedium)
                            FilaSwitch("Imprimir logo del negocio", p.ticketLogo && p.tieneLogoCliente,
                                { if (p.tieneLogoCliente) set(p.copy(ticketLogo = it)) },
                                if (p.tieneLogoCliente) "Se convierte a blanco y negro para la térmica" else "Primero elige el logo en «Marca»")
                            FilaSwitch("Folio de la cuenta", p.ticketFolio, { set(p.copy(ticketFolio = it)) })
                            FilaSwitch("Número de comensales", p.ticketComensales, { set(p.copy(ticketComensales = it)) })
                            FilaSwitch("Fecha y hora", p.ticketFecha, { set(p.copy(ticketFecha = it)) })
                            FilaSwitch("Nombre del mesero", p.ticketMesero, { set(p.copy(ticketMesero = it)) })
                            FilaSwitch("Precios y total", p.ticketPrecios, { set(p.copy(ticketPrecios = it)) }, "Útil si el ticket también es para el cliente")
                            FilaSwitch("Número de mesa en letra grande", p.ticketMesaGrande, { set(p.copy(ticketMesaGrande = it)) })
                            Spacer(Modifier.height(8.dp))
                            Text("Letra de los productos", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LetraTicket.entries.forEach { l -> Pastilla(l.etiqueta, p.ticketLetra == l, { set(p.copy(ticketLetra = l)) }) }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("Espacio antes del corte: ${p.ticketLineasFinal} renglones", style = MaterialTheme.typography.bodyMedium)
                            Slider(p.ticketLineasFinal.toFloat(), { set(p.copy(ticketLineasFinal = it.toInt())) }, valueRange = 0f..8f, steps = 7)
                        }
                        BotonPremium("Imprimir ticket de prueba", vm::probarImpresora, Modifier.fillMaxWidth(), icono = Icons.Default.Print,
                            enabled = config.puedeImprimir)
                        if (!ancha) VistaTicket(vm.vistaPreviaTicket(), config.columnas, logoCliente)
                    }
                    // ------------------------------------------------------------ KIOSCO
                    else -> SeccionKiosco(vm, activity, p.kiosco, p.pinSalida, { set(p.copy(kiosco = it)) }, { set(p.copy(pinSalida = it)) })
                }
            }
            if (ancha && seccion == 2) {
                Column(Modifier.widthIn(max = 460.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Text("Vista previa del ticket", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    VistaTicket(vm.vistaPreviaTicket(), config.columnas, logoCliente)
                }
            }
        }
    }
}

@Composable
private fun SelectorLogo(titulo: String, detalle: String, img: ImageBitmap?, onElegir: () -> Unit, onQuitar: () -> Unit) {
    TarjetaPremium(Modifier.width(300.dp)) {
        Text(titulo, style = MaterialTheme.typography.titleMedium)
        Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        MarcoImagen(img, Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))) {
            Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotonPremium(if (img == null) "Elegir imagen" else "Cambiar", onElegir, Modifier.weight(1f), icono = Icons.Default.AddPhotoAlternate, alto = 46.dp)
            if (img != null) BotonIcono(Icons.Default.Delete, "Quitar", onQuitar)
        }
    }
}

/** Simulación del papel térmico con el ticket tal como saldrá. */
@Composable
fun VistaTicket(renglones: List<Comanda.Renglon>, columnas: Int, logo: ImageBitmap?) {
    val papel = Color(0xFFFDFCF8)
    val tinta = Color(0xFF1A1A1A)
    val base = if (columnas <= 32) 15f else 11f
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(papel).padding(PaddingValues(18.dp))) {
        Column(Modifier.fillMaxWidth()) {
            renglones.forEach { r ->
                if (r.logo) {
                    if (logo != null) Image(logo, null, Modifier.fillMaxWidth(0.6f).heightIn(max = 110.dp).align(Alignment.CenterHorizontally),
                        contentScale = ContentScale.Fit, colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                            androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) }))
                    Spacer(Modifier.height(6.dp))
                } else Text(
                    r.texto.ifEmpty { " " },
                    Modifier.fillMaxWidth(),
                    style = TextStyle(fontFamily = FontFamily.Monospace, color = tinta,
                        fontSize = (if (r.grande) base * 1.6f else base).sp, lineHeight = (if (r.grande) base * 2f else base * 1.35f).sp,
                        fontWeight = if (r.negritas || r.grande) FontWeight.Bold else FontWeight.Normal),
                    textAlign = if (r.centrado) TextAlign.Center else TextAlign.Start,
                    softWrap = false,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text("✂ - - - - - - - - - - - - - - - - - -", color = tinta.copy(alpha = 0.4f), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        }
    }
}

@Composable
private fun SeccionKiosco(vm: MainViewModel, activity: MainActivity, activo: Boolean, pin: String,
                          onActivo: (Boolean) -> Unit, onPin: (String) -> Unit) {
    val propietario = remember { Kiosco.esPropietario(activity) }
    val cs = MaterialTheme.colorScheme
    TarjetaPremium(Modifier.fillMaxWidth(), seleccionada = activo) {
        TituloSeccion("Modo kiosco", Icons.Default.Lock)
        Spacer(Modifier.height(8.dp))
        Text("La tableta solo podrá usar esta aplicación. Para salir habrá que escribir la contraseña de salida " +
            "desde la pantalla de usuarios (botón del candado).", color = cs.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        FilaSwitch("Activar modo kiosco", activo, onActivo, "Se aplica al pulsar Guardar")
        Spacer(Modifier.height(8.dp))
        CampoPremium(pin, { onPin(it.filter(Char::isDigit).take(12)) }, "Contraseña de salida (números; vacío = PIN de configuración)",
            Modifier.fillMaxWidth(), teclado = KeyboardType.NumberPassword, password = true)
    }
    TarjetaPremium(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(50)).background(if (propietario) Premium.exito else Premium.aviso))
            Spacer(Modifier.width(10.dp))
            Text(if (propietario) "Kiosco total disponible" else "Kiosco básico (fijar aplicación)", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        if (propietario) {
            Text("La app es administradora del dispositivo: al activar el kiosco no aparece la barra de notificaciones, " +
                "ni el botón de inicio, ni el de aplicaciones recientes, y al reiniciar la tableta se abre esta app.", color = cs.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            BotonPremium("Liberar tableta (para desinstalar)", { Kiosco.liberarDispositivo(activity); onActivo(false); vm.guardarPersonalizacion() },
                estilo = EstiloBoton.PELIGRO, alto = 46.dp)
        } else {
            Text("Sin configuración extra, Android «fija» la app: la primera vez pregunta si deseas fijarla. Para que no se pueda " +
                "desfijar sin permiso, en la tableta ve a Ajustes → Seguridad → Fijar aplicaciones, actívalo y marca " +
                "«Pedir PIN para dejar de fijar».", color = cs.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Text("Para el bloqueo TOTAL (recomendado), una sola vez desde una PC con la tableta conectada por USB " +
                "(sin cuentas de Google en la tableta):", color = cs.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text("adb shell dpm set-device-owner mx.comandero.mrtienda/mx.comandero.KioscoAdmin",
                fontFamily = FontFamily.Monospace, fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(cs.surfaceContainerHighest).padding(12.dp))
        }
    }
}
