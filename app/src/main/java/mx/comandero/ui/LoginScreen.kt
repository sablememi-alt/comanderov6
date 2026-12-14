package mx.comandero.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import mx.comandero.MainViewModel
import mx.comandero.UiState
import mx.comandero.data.Empleado
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun LoginScreen(vm: MainViewModel, ui: UiState, onSalirKiosco: () -> Unit) {
    val pers by vm.personalizacion.collectAsState()
    val logo by vm.logoCliente.collectAsState()
    val logoApp by vm.logoApp.collectAsState()
    val kiosco by vm.kioscoActivo.collectAsState()
    val config by vm.config.collectAsState()
    var elegido by remember { mutableStateOf<Empleado?>(null) }
    var pinPara by remember { mutableStateOf<String?>(null) } // "config" | "personalizar" | "kiosco"
    val ancha = LocalConfiguration.current.screenWidthDp >= 760

    val marca: @Composable (Modifier) -> Unit = { m -> PanelMarca(m, pers.nombreNegocio, pers.lema, pers.nombreApp, logo ?: logoApp, ui.conectado, config.host, ancha) }
    val acciones: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BotonIcono(Icons.Default.Refresh, "Reconectar", vm::conectar)
            if (vm.licencia.activo) BotonIcono(Icons.Default.VerifiedUser, "Licencia", vm::verLicencia)
            BotonIcono(Icons.Default.Palette, "Personalizar", { pinPara = "personalizar" })
            BotonIcono(Icons.Default.Settings, "Configuración", { pinPara = "config" })
            if (kiosco) BotonIcono(Icons.Default.LockOpen, "Salir del modo kiosco", { pinPara = "kiosco" }, resaltado = true)
        }
    }

    if (ancha) {
        Row(Modifier.fillMaxSize()) {
            marca(Modifier.weight(0.85f).fillMaxHeight())
            Column(Modifier.weight(1.4f).fillMaxHeight().padding(28.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("¿Quién atiende?", style = MaterialTheme.typography.headlineMedium)
                        Text("Toca tu nombre para iniciar sesión", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    acciones()
                }
                Spacer(Modifier.height(20.dp))
                Usuarios(ui, Modifier.weight(1f)) { elegido = it }
            }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            marca(Modifier.fillMaxWidth())
            Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("¿Quién atiende?", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                acciones()
            }
            Usuarios(ui, Modifier.weight(1f).padding(horizontal = 16.dp)) { elegido = it }
        }
    }

    elegido?.let { e -> DialogoPassword(e, onCancelar = { elegido = null }) { pwd -> vm.login(e, pwd); elegido = null } }

    pinPara?.let { destino ->
        val (titulo, sub) = when (destino) {
            "kiosco" -> "Salir del modo kiosco" to "Escribe la contraseña de salida"
            "personalizar" -> "Personalizar" to "PIN de configuración"
            else -> "Configuración" to "PIN de configuración"
        }
        DialogoPin(titulo, sub, onCancelar = { pinPara = null }) { pin ->
            val ok = when (destino) {
                "kiosco" -> vm.pinSalidaValido(pin).also { if (it) onSalirKiosco() }
                "personalizar" -> vm.irAPersonalizar(pin)
                else -> vm.irAConfig(pin)
            }
            if (ok) pinPara = null
        }
    }
}

@Composable
private fun PanelMarca(modifier: Modifier, negocio: String, lema: String, app: String, logo: androidx.compose.ui.graphics.ImageBitmap?,
                       conectado: Boolean, host: String, ancha: Boolean) {
    val cs = MaterialTheme.colorScheme
    var ahora by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { ahora = LocalDateTime.now(); delay(15_000) } }
    val fondo = Brush.linearGradient(listOf(lerp(cs.background, cs.primary, 0.35f), cs.background, lerp(cs.background, cs.primary, 0.12f)))
    Box(modifier.background(fondo).padding(if (ancha) 36.dp else 20.dp)) {
        if (ancha) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Logo(logo, negocio, 120.dp)
                    Spacer(Modifier.height(24.dp))
                    Text(negocio, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 38.sp, lineHeight = 42.sp))
                    if (lema.isNotBlank()) Text(lema, style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant)
                }
                Column {
                    Text(ahora.format(DateTimeFormatter.ofPattern("HH:mm")), style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Light))
                    Text(ahora.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale("es", "MX"))).replaceFirstChar { it.uppercase() },
                        color = cs.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    Estado(conectado, host)
                    Spacer(Modifier.height(8.dp))
                    Text(app, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant.copy(alpha = 0.7f))
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Logo(logo, negocio, 64.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(negocio, style = MaterialTheme.typography.titleLarge)
                    Estado(conectado, host)
                }
                Text(ahora.format(DateTimeFormatter.ofPattern("HH:mm")), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Light))
            }
        }
    }
}

@Composable
private fun Estado(conectado: Boolean, host: String) {
    val color = if (conectado) Premium.exito else Premium.peligro
    Row(verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 6.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(if (conectado) "Conectado a $host" else "Sin conexión con la PC", color = color, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Usuarios(ui: UiState, modifier: Modifier, onElegir: (Empleado) -> Unit) {
    if (!ui.conectado && ui.empleados.isEmpty()) {
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(Icons.Default.WifiOff, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Text("No hay conexión con la computadora", style = MaterialTheme.typography.titleMedium)
            Text("Verifica que esté encendida y en la misma red Wi-Fi.", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        return
    }
    LazyVerticalGrid(GridCells.Adaptive(180.dp), modifier, contentPadding = PaddingValues(bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items(ui.empleados, key = { it.codigo }) { e ->
            TarjetaPremium(onClick = { onElegir(e) }, padding = PaddingValues(18.dp)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(e.nombre, 64.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(e.nombre, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    Text(rol(e), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun DialogoPassword(e: Empleado, onCancelar: () -> Unit, onEntrar: (String) -> Unit) {
    var pwd by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancelar,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(28.dp),
        icon = { Avatar(e.nombre, 72.dp) },
        title = { Text(e.nombre, textAlign = TextAlign.Center) },
        text = { CampoPremium(pwd, { pwd = it }, "Contraseña", Modifier.fillMaxWidth(), teclado = KeyboardType.Password, password = true) },
        confirmButton = { BotonPremium("Entrar", { onEntrar(pwd) }, Modifier.fillMaxWidth(), icono = Icons.AutoMirrored.Filled.Login) },
        dismissButton = { BotonPremium("Cancelar", onCancelar, Modifier.fillMaxWidth(), estilo = EstiloBoton.SECUNDARIO) },
    )
}

private fun rol(e: Empleado) = buildList {
    if (e.admin) add("Admin"); if (e.capitan) add("Capitán"); if (e.comandero) add("Comandero")
    if (e.vendedor) add("Mesero"); if (e.cajero) add("Cajero")
}.joinToString(" · ")
