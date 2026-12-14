package mx.comandero

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import mx.comandero.ui.ConfigScreen
import mx.comandero.ui.CuentaScreen
import mx.comandero.ui.AvisoLicencia
import mx.comandero.ui.LicenciaScreen
import mx.comandero.ui.LoginScreen
import mx.comandero.ui.MesasScreen
import mx.comandero.ui.PersonalizarScreen
import mx.comandero.ui.TemaPremium

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val p by vm.personalizacion.collectAsState()
            TemaPremium(p) { App(vm, this) }
        }
        // Aplica / quita el kiosco cuando cambia la configuración guardada
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                vm.kioscoActivo.collect { aplicarKiosco(it) }
            }
        }
    }

    fun aplicarKiosco(activo: Boolean = vm.kioscoActivo.value) {
        if (activo && !vm.kioscoSuspendido) Kiosco.activar(this)
        else if (!activo) Kiosco.desactivar(this)
    }

    /** Salida autorizada con contraseña: libera la tableta hasta que se vuelva a abrir la app. */
    fun salirDelKiosco() {
        vm.kioscoSuspendido = true
        Kiosco.desactivar(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Android vuelve a mostrar las barras tras diálogos o teclado: se ocultan otra vez
        if (hasFocus && vm.kioscoActivo.value && !vm.kioscoSuspendido) Kiosco.ocultarBarras(this, true)
    }

    override fun onStop() {
        super.onStop()
        // Si salieron con contraseña y dejaron la app, al volver a abrirla se bloquea de nuevo
        if (vm.kioscoSuspendido && !isChangingConfigurations) vm.kioscoSuspendido = false
    }
}

@Composable
fun App(vm: MainViewModel, activity: MainActivity) {
    val ui by vm.ui.collectAsState()
    val kiosco by vm.kioscoActivo.collectAsState()
    val licencia by vm.licencia.estado.collectAsState()
    // Licencia no válida: se bloquea todo salvo Configuración / Personalizar
    val bloqueada = !licencia.permiteOperar && ui.pantalla != Pantalla.CONFIG && ui.pantalla != Pantalla.PERSONALIZAR
    val snack = remember { SnackbarHostState() }

    LaunchedEffect(ui.mensaje) {
        ui.mensaje?.let { snack.showSnackbar(it); vm.limpiarMensaje() }
    }
    BackHandler(enabled = ui.pantalla == Pantalla.CUENTA) { vm.volverAMesas() }
    BackHandler(enabled = ui.pantalla == Pantalla.PERSONALIZAR) { vm.cancelarPersonalizacion() }
    BackHandler(enabled = ui.pantalla == Pantalla.LICENCIA && !bloqueada) { vm.cerrarLicencia() }
    // En kiosco, «atrás» en las pantallas principales no hace nada
    BackHandler(enabled = kiosco && (ui.pantalla == Pantalla.LOGIN || ui.pantalla == Pantalla.MESAS)) { }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(Modifier.fillMaxSize()) {
                if (!bloqueada) AvisoLicencia(vm)
                AnimatedContent(if (bloqueada) Pantalla.LICENCIA else ui.pantalla,
                    transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "pantalla") { p ->
                    when (p) {
                        Pantalla.CONFIG -> ConfigScreen(vm)
                        Pantalla.LOGIN -> LoginScreen(vm, ui, onSalirKiosco = { activity.salirDelKiosco() })
                        Pantalla.MESAS -> MesasScreen(vm, ui)
                        Pantalla.CUENTA -> CuentaScreen(vm, ui)
                        Pantalla.PERSONALIZAR -> PersonalizarScreen(vm, activity)
                        Pantalla.LICENCIA -> LicenciaScreen(vm, bloqueada)
                    }
                }
            }
            if (ui.cargando) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
            SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(16.dp)) { d ->
                Snackbar(d, shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
