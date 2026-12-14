package mx.comandero.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TableRestaurant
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import mx.comandero.MainViewModel
import mx.comandero.UiState
import mx.comandero.data.Cuenta
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun MesasScreen(vm: MainViewModel, ui: UiState) {
    val pers by vm.personalizacion.collectAsState()
    var nueva by remember { mutableStateOf(false) }
    var filtro by remember { mutableStateOf(0) } // 0 todas, 1 mías
    val yo = ui.usuario?.codigo
    val lista = if (filtro == 1) ui.cuentas.filter { it.codMesero == yo } else ui.cuentas
    var ahora by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); ahora = LocalDateTime.now() } }

    Column(Modifier.fillMaxSize()) {
        BarraSuperior(
            titulo = "Mesas",
            subtitulo = "${ui.cuentas.size} abiertas · ${dinero(ui.cuentas.sumOf { it.importe })} en servicio",
            navegacion = { Avatar(ui.usuario?.nombre ?: "", 46.dp) },
        ) {
            BotonIcono(Icons.Default.Refresh, "Actualizar", vm::refrescar)
            BotonIcono(Icons.AutoMirrored.Filled.Logout, "Cerrar sesión", vm::cerrarSesion)
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Pastilla("Todas (${ui.cuentas.size})", filtro == 0, { filtro = 0 }, icono = Icons.Default.TableRestaurant)
            Pastilla("Mis mesas (${ui.cuentas.count { it.codMesero == yo }})", filtro == 1, { filtro = 1 }, icono = Icons.Default.Person)
            Spacer(Modifier.weight(1f))
            BotonPremium("Nueva mesa", { nueva = true }, icono = Icons.Default.Add, alto = 48.dp)
        }

        if (lista.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(96.dp).clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.TableRestaurant, null, Modifier.size(52.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(16.dp))
                Text("No hay mesas abiertas", style = MaterialTheme.typography.headlineSmall)
                Text("Abre una con «Nueva mesa»", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else LazyVerticalGrid(
            GridCells.Adaptive((pers.botones.minAncho + 20).dp), Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(lista, key = { it.archivo }) { c -> TarjetaMesa(c, c.codMesero == yo, ahora) { vm.abrirCuenta(c) } }
        }
    }

    if (nueva) DialogoCuenta("Nueva mesa", "", 2, "", onCancelar = { nueva = false }) { mesa, com, obs ->
        vm.nuevaCuenta(mesa, com, obs); nueva = false
    }
}

@Composable
private fun TarjetaMesa(c: Cuenta, mia: Boolean, ahora: LocalDateTime, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val minutos = runCatching {
        val abierta = LocalDateTime.of(c.fecha ?: LocalDate.now(), LocalTime.parse(c.hora))
        ChronoUnit.MINUTES.between(abierta, ahora)
    }.getOrNull()
    val colorTiempo = when {
        minutos == null -> cs.onSurfaceVariant
        minutos >= 90 -> Premium.peligro
        minutos >= 45 -> Premium.aviso
        else -> Premium.exito
    }
    TarjetaPremium(onClick = onClick, seleccionada = mia, acentoFondo = mia) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("MESA", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                Text(c.mesa.removePrefix("MESA ").removePrefix("Mesa ").ifBlank { c.folio },
                    style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
            }
            Row(verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(colorTiempo.copy(alpha = 0.15f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Icon(Icons.Default.Schedule, null, Modifier.size(14.dp), tint = colorTiempo)
                Spacer(Modifier.width(4.dp))
                Text(minutos?.let { tiempo(it) } ?: c.hora, color = colorTiempo, style = MaterialTheme.typography.labelMedium)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(dinero(c.importe), style = MaterialTheme.typography.titleLarge, color = cs.primary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Group, null, Modifier.size(16.dp), tint = cs.onSurfaceVariant)
            Spacer(Modifier.width(4.dp)); Text("${c.comensales}", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Icon(Icons.Default.Person, null, Modifier.size(16.dp), tint = cs.onSurfaceVariant)
            Spacer(Modifier.width(4.dp))
            Text(c.mesero, style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, maxLines = 1)
        }
    }
}

private fun tiempo(min: Long) = if (min < 60) "$min min" else "${min / 60} h ${min % 60} min"

@Composable
fun DialogoCuenta(
    titulo: String, mesaIni: String, comensalesIni: Int, obsIni: String,
    onCancelar: () -> Unit, onAceptar: (String, Int, String) -> Unit,
) {
    var mesa by remember { mutableStateOf(mesaIni) }
    var com by remember { mutableStateOf(comensalesIni.coerceAtLeast(1)) }
    var obs by remember { mutableStateOf(obsIni) }
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onCancelar,
        containerColor = cs.surfaceContainer,
        shape = RoundedCornerShape(28.dp),
        title = { Text(titulo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                CampoPremium(mesa, { mesa = it.take(10) }, "Mesa o referencia", Modifier.fillMaxWidth())
                Text("Comensales", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BotonIcono(Icons.Default.Remove, "Menos", { if (com > 1) com-- })
                    Text("$com", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.width(56.dp), textAlign = TextAlign.Center)
                    BotonIcono(Icons.Default.Add, "Más", { if (com < 99) com++ })
                }
                CampoPremium(obs, { obs = it.take(300) }, "Observaciones (opcional)", Modifier.fillMaxWidth(), singleLine = false, minLines = 2)
            }
        },
        confirmButton = { BotonPremium("Aceptar", { onAceptar(mesa, com, obs) }, Modifier.fillMaxWidth(), enabled = mesa.isNotBlank()) },
        dismissButton = { BotonPremium("Cancelar", onCancelar, Modifier.fillMaxWidth(), estilo = EstiloBoton.SECUNDARIO) },
    )
}

fun dinero(v: Double): String = "$" + String.format(Locale.US, "%,.2f", v)
