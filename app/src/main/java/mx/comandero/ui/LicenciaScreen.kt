package mx.comandero.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import mx.comandero.MainViewModel
import mx.comandero.licencia.EstadoLicencia
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun colorEstado(e: EstadoLicencia): Color = when {
    e is EstadoLicencia.Activa || e is EstadoLicencia.Verificando -> Premium.exito
    e is EstadoLicencia.Prueba && e.diasRestantes > 5 -> Premium.exito
    e.permiteOperar -> Premium.aviso
    else -> Premium.peligro
}

@Composable
fun LicenciaScreen(vm: MainViewModel, bloqueada: Boolean) {
    val est by vm.licencia.estado.collectAsState()
    val info by vm.licencia.info.collectAsState()
    val pers by vm.personalizacion.collectAsState()
    val logo by vm.logoCliente.collectAsState()
    var codigo by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val color = colorEstado(est)
    val icono = when (est) {
        is EstadoLicencia.Activa -> Icons.Default.VerifiedUser
        is EstadoLicencia.Prueba, is EstadoLicencia.PorVencer, is EstadoLicencia.EnGracia -> Icons.Default.HourglassTop
        is EstadoLicencia.SinConexion -> Icons.Default.CloudOff
        is EstadoLicencia.Suspendida, EstadoLicencia.DispositivoBloqueado -> Icons.Default.Block
        EstadoLicencia.SinLicencia -> Icons.Default.Key
        else -> Icons.Default.WarningAmber
    }
    val sinLicencia = info.codigo.isBlank()

    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(lerp(cs.background, cs.primary, 0.22f), cs.background))),
        contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (!bloqueada) BotonIcono(Icons.AutoMirrored.Filled.ArrowBack, "Regresar", vm::cerrarLicencia)
                Spacer(Modifier.weight(1f))
                BotonIcono(Icons.Default.Refresh, "Reintentar", { vm.licencia.reintentar() })
                Spacer(Modifier.width(10.dp))
                BotonIcono(Icons.Default.Settings, "Configuración", { pin = true })
            }
            Logo(logo, pers.nombreNegocio, 88.dp)
            Text(pers.nombreApp, style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant)

            TarjetaPremium(Modifier.fillMaxWidth(), seleccionada = !est.permiteOperar) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(icono, null, tint = color, modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(est.titulo, style = MaterialTheme.typography.titleLarge)
                        if (est.detalle.isNotBlank()) Text(est.detalle, color = cs.onSurfaceVariant)
                    }
                }
                if (!sinLicencia) {
                    Spacer(Modifier.height(16.dp))
                    Dato("Cliente", info.cliente.ifBlank { "—" })
                    Dato("Plan", info.plan.lowercase().replaceFirstChar { it.uppercase() })
                    if (info.venceMs > 0 && info.plan.uppercase() != "PERMANENTE")
                        Dato("Vence", SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale("es", "MX")).format(Date(info.venceMs)))
                    Dato("Código", info.codigo, mono = true)
                }
                Dato("ID de esta tableta", info.idDispositivo, mono = true)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(if (info.enLinea) Premium.exito else cs.onSurfaceVariant))
                    Spacer(Modifier.width(8.dp))
                    Text(if (info.enLinea) "Conectado al servidor de licencias" else "Sin conexión al servidor (se usa el último estado)",
                        style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
            }

            TarjetaPremium(Modifier.fillMaxWidth()) {
                Text(if (sinLicencia) "Activar licencia" else "Cambiar de licencia", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                CampoPremium(codigo, { codigo = it.uppercase().take(24) }, "Código (CMR-XXXX-XXXX-XXXX)", Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                BotonPremium("Activar", { vm.activarLicencia(codigo) }, Modifier.fillMaxWidth(), icono = Icons.Default.Key,
                    enabled = codigo.filter { it.isLetterOrDigit() }.length >= 12)
                if (sinLicencia && info.pruebaDisponible && est !is EstadoLicencia.Prueba) {
                    Spacer(Modifier.height(10.dp))
                    BotonPremium("Probar gratis ${info.diasPrueba} días", vm::iniciarPrueba, Modifier.fillMaxWidth(),
                        estilo = EstiloBoton.SECUNDARIO, icono = Icons.Default.HourglassTop)
                }
            }
            if (info.contacto.isNotBlank()) Text(info.contacto, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }

    if (pin) DialogoPin("Configuración", "PIN de configuración", onCancelar = { pin = false }) { p ->
        if (vm.irAConfig(p)) pin = false
    }
}

@Composable
private fun Dato(etiqueta: String, valor: String, mono: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(etiqueta, Modifier.width(150.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valor, Modifier.weight(1f), fontFamily = if (mono) FontFamily.Monospace else null)
    }
}

/** Aviso delgado en la parte superior cuando la licencia está por vencer o en gracia. */
@Composable
fun AvisoLicencia(vm: MainViewModel, modifier: Modifier = Modifier) {
    val est by vm.licencia.estado.collectAsState()
    if (!est.avisar) return
    val c = colorEstado(est)
    Row(modifier.fillMaxWidth().background(c.copy(alpha = 0.18f)).clickable { vm.verLicencia() }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.WarningAmber, null, tint = c, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("${est.titulo}: ${est.detalle}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f))
        Text("Ver", color = c, style = MaterialTheme.typography.labelLarge)
    }
}
