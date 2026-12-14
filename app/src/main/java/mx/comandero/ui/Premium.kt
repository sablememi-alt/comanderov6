package mx.comandero.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.comandero.ModoTema
import mx.comandero.Personalizacion

// ============================================================================ tema

/** Colores extra que Material no trae. */
object Premium {
    val exito = Color(0xFF22C55E)
    val peligro = Color(0xFFEF4444)
    val aviso = Color(0xFFF59E0B)
}

private fun contraste(c: Color) = if (c.luminance() > 0.45f) Color(0xFF111111) else Color.White

fun esquemaPremium(acento: Color, oscuro: Boolean): ColorScheme = if (oscuro) darkColorScheme(
    primary = acento, onPrimary = contraste(acento),
    primaryContainer = lerp(Color(0xFF12151C), acento, 0.22f), onPrimaryContainer = Color.White,
    secondary = lerp(acento, Color.White, 0.35f), onSecondary = Color(0xFF111111),
    background = Color(0xFF0B0D12), onBackground = Color(0xFFF2F4F8),
    surface = Color(0xFF12151C), onSurface = Color(0xFFF2F4F8),
    surfaceVariant = Color(0xFF1B1F29), onSurfaceVariant = Color(0xFF9AA3B5),
    surfaceContainerLowest = Color(0xFF0E1016), surfaceContainerLow = Color(0xFF141821),
    surfaceContainer = Color(0xFF181C25), surfaceContainerHigh = Color(0xFF1F2430),
    surfaceContainerHighest = Color(0xFF262C3A),
    outline = Color(0xFF2E3546), outlineVariant = Color(0xFF232836),
    error = Premium.peligro,
) else lightColorScheme(
    primary = acento, onPrimary = contraste(acento),
    primaryContainer = lerp(Color.White, acento, 0.16f), onPrimaryContainer = Color(0xFF121620),
    secondary = lerp(acento, Color.Black, 0.25f), onSecondary = Color.White,
    background = Color(0xFFF5F6FA), onBackground = Color(0xFF121620),
    surface = Color.White, onSurface = Color(0xFF121620),
    surfaceVariant = Color(0xFFEFF1F6), onSurfaceVariant = Color(0xFF5B6475),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF8F9FC),
    surfaceContainer = Color(0xFFF1F3F8), surfaceContainerHigh = Color(0xFFE9ECF3),
    surfaceContainerHighest = Color(0xFFE1E5EE),
    outline = Color(0xFFDCE0E8), outlineVariant = Color(0xFFE8EBF1),
    error = Premium.peligro,
)

private val tipografia = Typography().let { t ->
    t.copy(
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
    )
}

@Composable
fun TemaPremium(p: Personalizacion, content: @Composable () -> Unit) {
    val oscuro = when (p.tema) { ModoTema.OSCURO -> true; ModoTema.CLARO -> false; ModoTema.SISTEMA -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = esquemaPremium(Color(p.acento), oscuro), typography = tipografia, content = content)
}

// ============================================================================ componentes

enum class EstiloBoton { PRIMARIO, SECUNDARIO, PELIGRO, EXITO }

/** Botón con degradado, sombra de color y animación al presionar. */
@Composable
fun BotonPremium(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    estilo: EstiloBoton = EstiloBoton.PRIMARIO,
    enabled: Boolean = true,
    alto: Dp = 54.dp,
) {
    val cs = MaterialTheme.colorScheme
    val base = when (estilo) {
        EstiloBoton.PRIMARIO -> cs.primary; EstiloBoton.PELIGRO -> Premium.peligro
        EstiloBoton.EXITO -> Premium.exito; EstiloBoton.SECUNDARIO -> cs.surfaceContainerHighest
    }
    val texto1 = if (estilo == EstiloBoton.SECUNDARIO) cs.onSurface else contraste(base)
    val fuente = remember { MutableInteractionSource() }
    val presionado by fuente.collectIsPressedAsState()
    val escala by animateFloatAsState(if (presionado) 0.96f else 1f, spring(stiffness = 600f), label = "escala")
    val forma = RoundedCornerShape(16.dp)
    val brillo = if (estilo == EstiloBoton.SECUNDARIO) base else lerp(base, Color.White, 0.18f)
    val sombra = if (estilo == EstiloBoton.SECUNDARIO) Color.Black.copy(alpha = 0.25f) else base.copy(alpha = 0.55f)
    Box(
        modifier
            .scale(escala)
            .heightIn(min = alto)
            .shadow(if (enabled) 10.dp else 0.dp, forma, ambientColor = sombra, spotColor = sombra)
            .clip(forma)
            .background(
                if (enabled) Brush.verticalGradient(listOf(brillo, base))
                else Brush.verticalGradient(listOf(cs.surfaceContainerHigh, cs.surfaceContainerHigh))
            )
            .border(1.dp, if (enabled) Color.White.copy(alpha = 0.14f) else cs.outline, forma)
            .clickable(interactionSource = fuente, indication = androidx.compose.material3.ripple(), enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            val color = if (enabled) texto1 else cs.onSurfaceVariant
            if (icono != null) { Icon(icono, null, tint = color, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(10.dp)) }
            Text(texto, color = color, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
    }
}

/** Botón redondo de ícono, estilo «cristal». */
@Composable
fun BotonIcono(icono: ImageVector, descripcion: String, onClick: () -> Unit, modifier: Modifier = Modifier,
               resaltado: Boolean = false, tamano: Dp = 48.dp) {
    val cs = MaterialTheme.colorScheme
    val fuente = remember { MutableInteractionSource() }
    val presionado by fuente.collectIsPressedAsState()
    val escala by animateFloatAsState(if (presionado) 0.9f else 1f, label = "esc")
    Box(
        modifier.scale(escala).size(tamano).clip(CircleShape)
            .background(if (resaltado) cs.primary else cs.surfaceContainerHigh)
            .border(1.dp, if (resaltado) Color.White.copy(alpha = 0.2f) else cs.outline, CircleShape)
            .clickable(interactionSource = fuente, indication = androidx.compose.material3.ripple(), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icono, descripcion, tint = if (resaltado) cs.onPrimary else cs.onSurface, modifier = Modifier.size(tamano * 0.46f)) }
}

/** Tarjeta con borde fino, degradado sutil y realce cuando está seleccionada. */
@Composable
fun TarjetaPremium(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    seleccionada: Boolean = false,
    acentoFondo: Boolean = false,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val forma = RoundedCornerShape(20.dp)
    val fuente = remember { MutableInteractionSource() }
    val presionado by fuente.collectIsPressedAsState()
    val escala by animateFloatAsState(if (presionado && onClick != null) 0.97f else 1f, label = "esc")
    val fondo = if (acentoFondo) Brush.linearGradient(listOf(lerp(cs.surfaceContainerHigh, cs.primary, 0.28f), cs.surfaceContainerHigh))
                else Brush.verticalGradient(listOf(cs.surfaceContainerHigh, cs.surfaceContainer))
    var m = modifier.scale(escala)
        .shadow(if (seleccionada) 12.dp else 4.dp, forma, ambientColor = Color.Black.copy(0.3f), spotColor = if (seleccionada) cs.primary else Color.Black.copy(0.3f))
        .clip(forma).background(fondo)
        .border(if (seleccionada) 2.dp else 1.dp, if (seleccionada) cs.primary else cs.outline, forma)
    if (onClick != null) m = m.clickable(interactionSource = fuente, indication = androidx.compose.material3.ripple(), onClick = onClick)
    Column(m.padding(padding), content = content)
}

/** Pastilla seleccionable (categorías, filtros, opciones). */
@Composable
fun Pastilla(texto: String, seleccionada: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icono: ImageVector? = null) {
    val cs = MaterialTheme.colorScheme
    val forma = RoundedCornerShape(50)
    Row(
        modifier.clip(forma)
            .background(if (seleccionada) Brush.verticalGradient(listOf(lerp(cs.primary, Color.White, 0.15f), cs.primary))
                        else Brush.verticalGradient(listOf(cs.surfaceContainerHigh, cs.surfaceContainerHigh)))
            .border(1.dp, if (seleccionada) Color.White.copy(0.15f) else cs.outline, forma)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = if (seleccionada) cs.onPrimary else cs.onSurface
        if (icono != null) { Icon(icono, null, tint = c, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(texto, color = c, style = MaterialTheme.typography.labelLarge)
    }
}

/** Círculo con iniciales y degradado del color de acento. */
@Composable
fun Avatar(nombre: String, tamano: Dp = 56.dp, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val ini = nombre.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "?" }
    Box(
        modifier.size(tamano).clip(CircleShape)
            .background(Brush.linearGradient(listOf(lerp(cs.primary, Color.White, 0.25f), lerp(cs.primary, Color.Black, 0.25f))))
            .border(2.dp, Color.White.copy(0.18f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text(ini, color = contraste(cs.primary), fontWeight = FontWeight.Bold, fontSize = (tamano.value * 0.36f).sp) }
}

/** Logo (imagen del negocio) o, si no hay, un monograma. */
@Composable
fun Logo(imagen: ImageBitmap?, nombre: String, tamano: Dp, modifier: Modifier = Modifier) {
    if (imagen != null) Image(imagen, null, modifier.size(tamano).clip(RoundedCornerShape(tamano * 0.22f)), contentScale = ContentScale.Fit)
    else Avatar(nombre, tamano, modifier)
}

/** Barra superior premium. */
@Composable
fun BarraSuperior(
    titulo: String,
    subtitulo: String? = null,
    navegacion: (@Composable () -> Unit)? = null,
    acciones: @Composable RowScope.() -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(cs.surfaceContainer, cs.background)))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (navegacion != null) { navegacion(); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.headlineSmall, color = cs.onBackground)
            if (subtitulo != null) Text(subtitulo, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, content = acciones)
    }
}

@Composable
fun CampoPremium(
    valor: String, onChange: (String) -> Unit, etiqueta: String, modifier: Modifier = Modifier,
    singleLine: Boolean = true, teclado: KeyboardType = KeyboardType.Text, password: Boolean = false,
    leading: (@Composable () -> Unit)? = null, minLines: Int = 1,
) {
    var ver by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    OutlinedTextField(
        valor, onChange, modifier, label = { Text(etiqueta) }, singleLine = singleLine, minLines = minLines,
        shape = RoundedCornerShape(14.dp), leadingIcon = leading,
        keyboardOptions = KeyboardOptions(keyboardType = teclado),
        visualTransformation = if (password && !ver) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (password) ({
            IconButton(onClick = { ver = !ver }) { Icon(if (ver) Icons.Default.VisibilityOff else Icons.Default.Visibility, "Ver") }
        }) else null,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = cs.surfaceContainer, unfocusedContainerColor = cs.surfaceContainer,
            unfocusedBorderColor = cs.outline, focusedBorderColor = cs.primary,
        ),
    )
}

/** Encabezado de sección dentro de pantallas largas. */
@Composable
fun TituloSeccion(texto: String, icono: ImageVector? = null) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        if (icono != null) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(cs.primary.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(icono, null, tint = cs.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
        }
        Text(texto, style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
    }
}

/** Fila de interruptor con descripción. */
@Composable
fun FilaSwitch(titulo: String, valor: Boolean, onChange: (Boolean) -> Unit, detalle: String? = null) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onChange(!valor) }.padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            if (detalle != null) Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        androidx.compose.material3.Switch(valor, onChange)
    }
}

/** Diálogo con teclado numérico grande para PIN / contraseñas numéricas. */
@Composable
fun DialogoPin(titulo: String, subtitulo: String? = null, onCancelar: () -> Unit, onAceptar: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    val cs = MaterialTheme.colorScheme
    fun tecla(t: String) {
        if (t == "C") pin = ""
        else if (t == "⌫") pin = pin.dropLast(1)
        else if (pin.length < 12) pin += t
    }
    AlertDialog(
        onDismissRequest = onCancelar,
        containerColor = cs.surfaceContainer,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(titulo, style = MaterialTheme.typography.headlineSmall)
                if (subtitulo != null) Text(subtitulo, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(24.dp)) {
                    repeat(maxOf(4, pin.length)) { i ->
                        Box(Modifier.size(16.dp).clip(CircleShape).background(if (i < pin.length) cs.primary else cs.surfaceContainerHighest))
                    }
                }
                val teclas = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "⌫")
                teclas.chunked(3).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        fila.forEach { t ->
                            Surface(
                                onClick = { tecla(t) },
                                shape = CircleShape, color = cs.surfaceContainerHigh,
                                border = BorderStroke(1.dp, cs.outline),
                                modifier = Modifier.size(68.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (t == "⌫") Icon(Icons.AutoMirrored.Filled.Backspace, "Borrar")
                                    else Text(t, style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { BotonPremium("Aceptar", { onAceptar(pin) }, Modifier.fillMaxWidth(), enabled = pin.isNotEmpty()) },
        dismissButton = { BotonPremium("Cancelar", onCancelar, Modifier.fillMaxWidth(), estilo = EstiloBoton.SECUNDARIO) },
    )
}

/** Muestra de color circular para elegir acento. */
@Composable
fun MuestraColor(color: Color, seleccionada: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(46.dp).clip(CircleShape)
            .background(Brush.linearGradient(listOf(lerp(color, Color.White, 0.25f), color)))
            .border(if (seleccionada) 3.dp else 1.dp, if (seleccionada) MaterialTheme.colorScheme.onSurface else Color.White.copy(0.2f), CircleShape)
            .clickable(onClick = onClick),
    )
}

/** Cuadro para imágenes con proporción fija. */
@Composable
fun MarcoImagen(imagen: ImageBitmap?, modifier: Modifier = Modifier, placeholder: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(modifier.aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainerHighest)
        .border(1.dp, cs.outline, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
        if (imagen != null) Image(imagen, null, Modifier.fillMaxWidth().padding(10.dp), contentScale = ContentScale.Fit) else placeholder()
    }
}
