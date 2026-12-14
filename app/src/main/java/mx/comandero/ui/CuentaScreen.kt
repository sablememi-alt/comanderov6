package mx.comandero.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.comandero.MainViewModel
import mx.comandero.Personalizacion
import mx.comandero.UiState
import mx.comandero.data.Partida
import mx.comandero.data.Producto

@Composable
fun CuentaScreen(vm: MainViewModel, ui: UiState) {
    val c = ui.cuenta ?: return
    var editar by remember { mutableStateOf(false) }
    var pestana by remember { mutableStateOf(0) }
    val ancha = LocalConfiguration.current.screenWidthDp >= 760
    val totalPend = ui.pendientes.sumOf { it.cantidad * it.producto.precio }

    Column(Modifier.fillMaxSize()) {
        BarraSuperior(
            titulo = if (c.mesa.uppercase().startsWith("MESA")) c.mesa else "Mesa ${c.mesa}",
            subtitulo = "Folio ${c.folio} · ${c.comensales} pers. · ${c.mesero}",
            navegacion = { BotonIcono(Icons.AutoMirrored.Filled.ArrowBack, "Mesas", vm::volverAMesas) },
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text("Total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(dinero(c.importe + totalPend), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
            BotonIcono(Icons.Default.Print, "Reimprimir", vm::reimprimir)
            BotonIcono(Icons.Default.Edit, "Editar mesa", { editar = true })
            if (ancha) BotonIcono(Icons.Default.Refresh, "Actualizar", vm::refrescar)
        }
        if (ancha) {
            Row(Modifier.fillMaxSize()) {
                Catalogo(vm, ui, Modifier.weight(1.65f).fillMaxHeight())
                Ticket(vm, ui, Modifier.weight(1f).fillMaxHeight().padding(end = 12.dp, bottom = 12.dp))
            }
        } else {
            TabRow(selectedTabIndex = pestana, containerColor = MaterialTheme.colorScheme.background) {
                Tab(pestana == 0, { pestana = 0 }, text = { Text("Productos") }, icon = { Icon(Icons.Default.GridView, null) })
                Tab(pestana == 1, { pestana = 1 }, text = { Text("Cuenta (${ui.partidas.size + ui.pendientes.size})") },
                    icon = { Icon(Icons.Default.ShoppingBag, null) })
            }
            if (pestana == 0) Catalogo(vm, ui, Modifier.fillMaxSize()) else Ticket(vm, ui, Modifier.fillMaxSize().padding(12.dp))
        }
    }

    if (editar) DialogoCuenta("Editar mesa", c.mesa, c.comensales, c.observaciones, onCancelar = { editar = false }) { m, n, o ->
        vm.editarCuenta(m, n, o); editar = false
    }
}

// ---------------------------------------------------------------------------- catálogo
@Composable
private fun Catalogo(vm: MainViewModel, ui: UiState, modifier: Modifier) {
    val pers by vm.personalizacion.collectAsState()
    var busca by remember { mutableStateOf("") }
    var depto by remember { mutableStateOf<String?>(null) }
    var detalle by remember { mutableStateOf<Producto?>(null) }
    val cs = MaterialTheme.colorScheme

    val deptos = remember(ui.productos) { ui.productos.map { it.depto }.distinct().sorted() }
    val q = busca.trim().uppercase()
    val lista = remember(ui.productos, q, depto) {
        ui.productos.asSequence()
            .filter { depto == null || it.depto == depto }
            .filter { q.isEmpty() || it.nombre.uppercase().contains(q) || it.codigo == q || it.plu.trim().uppercase() == q || it.alterno.uppercase() == q }
            .take(400).toList()
    }
    val enCarrito = remember(ui.pendientes) { ui.pendientes.groupBy { it.producto.codigo }.mapValues { e -> e.value.sumOf { it.cantidad } } }

    Column(modifier) {
        OutlinedTextField(
            busca, { busca = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Buscar producto o escanear código") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = { if (busca.isNotEmpty()) IconButton(onClick = { busca = "" }) { Icon(Icons.Default.Close, "Limpiar") } },
            singleLine = true, shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = cs.surfaceContainer, unfocusedContainerColor = cs.surfaceContainer,
                unfocusedBorderColor = cs.outline, focusedBorderColor = cs.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                // Lector de código de barras (teclado): Enter agrega directo si coincide exacto
                if (lista.size == 1) { vm.agregar(lista.first()); busca = "" }
                else if (busca.isNotBlank()) { vm.buscarCodigo(busca); busca = "" }
            }),
        )
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Pastilla("Todos", depto == null, { depto = null }) }
            items(deptos) { d -> Pastilla(ui.deptos[d] ?: "Depto $d", depto == d, { depto = if (depto == d) null else d }) }
        }
        if (ui.productos.isEmpty()) Text("Cargando catálogo…", Modifier.padding(24.dp), color = cs.onSurfaceVariant)
        LazyVerticalGrid(
            GridCells.Adaptive(pers.botones.minAncho.dp), Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 10.dp, 16.dp, 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(lista, key = { it.codigo }) { p ->
                BotonProducto(vm, p, pers, enCarrito[p.codigo] ?: 0.0, onClick = { vm.agregar(p) }, onLargo = { detalle = p })
            }
        }
    }

    detalle?.let { p ->
        DialogoPartida(p.nombre, p.precio, 1.0, p.observar, onCancelar = { detalle = null }) { cant, com -> vm.agregar(p, cant, com); detalle = null }
    }
}

/** Botón de producto: el nombre se muestra COMPLETO (la tarjeta crece en vez de cortar el texto). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BotonProducto(vm: MainViewModel, p: Producto, pers: Personalizacion, cantidad: Double, onClick: () -> Unit, onLargo: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val forma = RoundedCornerShape(20.dp)
    val fuente = remember { MutableInteractionSource() }
    val presionado by fuente.collectIsPressedAsState()
    val escala by animateFloatAsState(if (presionado) 0.95f else 1f, label = "esc")
    val activo = cantidad > 0
    Box {
        Column(
            Modifier.fillMaxWidth().scale(escala)
                .shadow(if (activo) 12.dp else 5.dp, forma, ambientColor = Color.Black.copy(0.35f), spotColor = if (activo) cs.primary else Color.Black.copy(0.35f))
                .clip(forma)
                .background(if (activo) Brush.linearGradient(listOf(lerp(cs.surfaceContainerHigh, cs.primary, 0.30f), cs.surfaceContainerHigh))
                            else Brush.verticalGradient(listOf(cs.surfaceContainerHigh, cs.surfaceContainer)))
                .border(if (activo) 2.dp else 1.dp, if (activo) cs.primary else cs.outline, forma)
                .combinedClickable(interactionSource = fuente, indication = androidx.compose.material3.ripple(), onClick = onClick, onLongClick = onLargo)
                .heightIn(min = (96 * pers.botones.escalaTexto).dp),
        ) {
            if (pers.mostrarImagenes) ImagenProducto(vm, p.imagen)
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    p.touch.firstOrNull()?.takeIf { it.length >= p.nombre.length / 2 } ?: p.nombre,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = (15 * pers.botones.escalaTexto).sp, lineHeight = (19 * pers.botones.escalaTexto).sp),
                    fontWeight = FontWeight.SemiBold, color = cs.onSurface,
                )
                if (pers.mostrarPrecios) Box(Modifier.clip(RoundedCornerShape(50)).background(cs.primary.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text(dinero(p.precio), color = cs.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
        AnimatedVisibility(activo, Modifier.align(Alignment.TopEnd).padding(8.dp), enter = scaleIn(), exit = scaleOut()) {
            Box(Modifier.size(30.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(cs.primary), contentAlignment = Alignment.Center) {
                Text(cant(cantidad), color = cs.onPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ImagenProducto(vm: MainViewModel, nombre: String) {
    if (nombre.isBlank()) return
    var img by remember(nombre) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(nombre) { img = vm.imagen(nombre) }
    img?.let { Image(it, null, Modifier.fillMaxWidth().aspectRatio(1.7f), contentScale = ContentScale.Crop) }
}

// ---------------------------------------------------------------------------- ticket
@Composable
private fun Ticket(vm: MainViewModel, ui: UiState, modifier: Modifier) {
    var cancelar by remember { mutableStateOf<Partida?>(null) }
    var editarPend by remember { mutableStateOf<Int?>(null) }
    val totalPend = ui.pendientes.sumOf { it.cantidad * it.producto.precio }
    val cs = MaterialTheme.colorScheme

    TarjetaPremium(modifier, padding = PaddingValues(0.dp)) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
            if (ui.pendientes.isNotEmpty()) {
                item { Etiqueta("Por enviar · ${ui.pendientes.size}", cs.primary) }
                itemsIndexed(ui.pendientes) { i, n ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(14.dp))
                        .background(cs.primary.copy(alpha = 0.08f)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        BotonIcono(Icons.Default.Remove, "Menos", { vm.cambiarPendiente(i, n.cantidad - 1, n.comentario) }, tamano = 36.dp)
                        Text(cant(n.cantidad), Modifier.width(40.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                        BotonIcono(Icons.Default.Add, "Más", { vm.cambiarPendiente(i, n.cantidad + 1, n.comentario) }, tamano = 36.dp)
                        Column(Modifier.weight(1f).padding(start = 10.dp).clip(RoundedCornerShape(8.dp))
                            .clickable { editarPend = i }) {
                            Text(n.producto.nombre, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(if (n.comentario.isNotBlank()) "» ${n.comentario}" else "Toca para agregar comentario",
                                style = MaterialTheme.typography.labelMedium, color = if (n.comentario.isNotBlank()) cs.primary else cs.onSurfaceVariant)
                        }
                        Text(dinero(n.cantidad * n.producto.precio), style = MaterialTheme.typography.titleSmall)
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
            item { Etiqueta("En la cuenta", cs.onSurfaceVariant) }
            if (ui.partidas.isEmpty()) item {
                Text("Aún no hay productos. Elige del catálogo y pulsa «Enviar comanda».", color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp))
            }
            items(ui.partidas, key = { it.index }) { p ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { cancelar = p }
                    .padding(vertical = 10.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(cant(p.cantidad), Modifier.width(36.dp), style = MaterialTheme.typography.titleMedium)
                    Column(Modifier.weight(1f)) {
                        Text(p.descripcion, style = MaterialTheme.typography.bodyLarge)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (p.impreso) { Icon(Icons.Default.CheckCircle, "En cocina", Modifier.size(14.dp), tint = Premium.exito); Spacer(Modifier.width(4.dp)) }
                            Text(listOf(p.hora, p.comentario).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        }
                    }
                    Text(dinero(p.importe), style = MaterialTheme.typography.titleSmall)
                }
                HorizontalDivider(color = cs.outlineVariant)
            }
        }
        Column(Modifier.fillMaxWidth().background(cs.surfaceContainerHighest.copy(alpha = 0.5f)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Total de la cuenta", Modifier.weight(1f), color = cs.onSurfaceVariant)
                Text(dinero(ui.cuenta?.importe ?: 0.0), style = MaterialTheme.typography.titleLarge)
            }
            if (ui.pendientes.isNotEmpty()) Row {
                Text("Por enviar", Modifier.weight(1f), color = cs.primary)
                Text("+ " + dinero(totalPend), color = cs.primary, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (ui.pendientes.isNotEmpty()) BotonPremium("Descartar", vm::descartarPendientes, estilo = EstiloBoton.SECUNDARIO)
                BotonPremium(
                    if (ui.pendientes.isEmpty()) "Enviar comanda" else "Enviar comanda (${ui.pendientes.sumOf { it.cantidad }.let { cant(it) }})",
                    vm::enviar, Modifier.weight(1f), icono = Icons.AutoMirrored.Filled.Send, estilo = EstiloBoton.EXITO,
                    enabled = ui.pendientes.isNotEmpty() && !ui.cargando, alto = 58.dp,
                )
            }
        }
    }

    cancelar?.let { p ->
        AlertDialog(
            onDismissRequest = { cancelar = null }, containerColor = cs.surfaceContainer, shape = RoundedCornerShape(28.dp),
            title = { Text("¿Cancelar este producto?") },
            text = { Text("${cant(p.cantidad)} × ${p.descripcion}" + if (p.impreso) "\n\nYa se envió a cocina: solo un capitán o administrador puede cancelarlo." else "") },
            confirmButton = { BotonPremium("Cancelar producto", { vm.cancelarPartida(p); cancelar = null }, Modifier.fillMaxWidth(), estilo = EstiloBoton.PELIGRO) },
            dismissButton = { BotonPremium("No", { cancelar = null }, Modifier.fillMaxWidth(), estilo = EstiloBoton.SECUNDARIO) },
        )
    }
    editarPend?.let { i ->
        ui.pendientes.getOrNull(i)?.let { n ->
            DialogoPartida(n.producto.nombre, n.producto.precio, n.cantidad, n.comentario, onCancelar = { editarPend = null }) { c, com ->
                vm.cambiarPendiente(i, c, com); editarPend = null
            }
        }
    }
}

@Composable
private fun Etiqueta(t: String, color: Color) =
    Text(t.uppercase(), Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.labelLarge, color = color, letterSpacing = 1.2.sp)

@Composable
private fun DialogoPartida(titulo: String, precio: Double, cantIni: Double, comIni: String, onCancelar: () -> Unit, onAceptar: (Double, String) -> Unit) {
    var cantidad by remember { mutableStateOf(cantIni) }
    var comentario by remember { mutableStateOf(comIni) }
    val rapidos = listOf("Sin cebolla", "Sin chile", "Bien cocido", "Término medio", "Para llevar", "Sin hielo", "Extra queso", "Salsa aparte")
    val cs = MaterialTheme.colorScheme
    fun menos() {
        if (cantidad > 1) cantidad -= 1
        else if (cantidad > 0.25) cantidad -= 0.25
    }
    AlertDialog(
        onDismissRequest = onCancelar, containerColor = cs.surfaceContainer, shape = RoundedCornerShape(28.dp),
        title = { Text(titulo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BotonIcono(Icons.Default.Remove, "Menos", { menos() })
                    Text(cant(cantidad), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.width(72.dp), textAlign = TextAlign.Center)
                    BotonIcono(Icons.Default.Add, "Más", { cantidad += 1 })
                    Spacer(Modifier.weight(1f))
                    Text(dinero(cantidad * precio), style = MaterialTheme.typography.titleLarge, color = cs.primary)
                }
                CampoPremium(comentario, { comentario = it.take(300) }, "Comentario para cocina", Modifier.fillMaxWidth(), singleLine = false, minLines = 2)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(rapidos) { r ->
                        Pastilla(r, comentario.contains(r), {
                            comentario = if (comentario.contains(r)) comentario.replace(r, "").replace(", ,", ",").trim(' ', ',')
                                         else listOf(comentario, r).filter { it.isNotBlank() }.joinToString(", ")
                        })
                    }
                }
            }
        },
        confirmButton = { BotonPremium("Aceptar", { onAceptar(cantidad, comentario.trim()) }, Modifier.fillMaxWidth()) },
        dismissButton = { BotonPremium("Cancelar", onCancelar, Modifier.fillMaxWidth(), estilo = EstiloBoton.SECUNDARIO) },
    )
}

private fun cant(d: Double) = if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()
