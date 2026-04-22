package com.example.ej26cardexroom

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ej26cardexroom.data.local.CardexRepository
import com.example.ej26cardexroom.data.local.AppDatabase
import com.example.ej26cardexroom.data.local.CardexDetalle
import com.example.ej26cardexroom.data.local.MateriaEntity
import com.example.ej26cardexroom.viewmodel.CardexViewModel
import com.example.ej26cardexroom.viewmodel.ModoFiltro
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType

class MainActivity : ComponentActivity() {

    private val viewModel: CardexViewModel by viewModels {
        val db = AppDatabase.getDatabase(this)
        val repository = CardexRepository(
            materiaDao = db.materiaDao(),
            cardexDao = db.cardexDao()
        )
        CardexViewModel.Factory(repository)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CardexScreen(viewModel = viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardexScreen(
    viewModel: CardexViewModel = viewModel()
) {
    val materias by viewModel.materias.collectAsStateWithLifecycle()
    val registros by viewModel.registros.collectAsStateWithLifecycle()
    val faltantes by viewModel.materiasFaltantes.collectAsStateWithLifecycle()
    val creditos by viewModel.creditosAprobados.collectAsStateWithLifecycle()
    val promedio by viewModel.promedio.collectAsStateWithLifecycle()
    val creditosFiltrados by viewModel.creditosFiltrados.collectAsStateWithLifecycle() // <--- Observar créditos dinámicos
    val modoActual by viewModel.modoFiltro.collectAsStateWithLifecycle() // <--- Nueva observación reactiva

    val scope = rememberCoroutineScope()
    // Estado local para el texto del filtro de semestre para que la escritura sea fluida
    var semestreFiltroTexto by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cárdex con Room") }
            )
        }
    ) { padding ->
        val context = LocalContext.current

        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sección del Formulario
            item {
                FormularioCardex(
                    materias = materias,
                    materiaSeleccionada = viewModel.materiaSeleccionada,
                    semestreCursado = viewModel.semestreCursado,
                    anio = viewModel.anio,
                    periodo = viewModel.periodo,
                    calificacion = viewModel.calificacion,
                    editando = viewModel.editandoId != null,
                    onMateriaSeleccionada = { viewModel.seleccionarMateria(it) },
                    onSemestreChange = { viewModel.semestreCursado = it },
                    onAnioChange = { viewModel.anio = it },
                    onPeriodoChange = { viewModel.periodo = it },
                    onCalificacionChange = { viewModel.calificacion = it },
                    onGuardar = {
                        scope.launch {
                            val mensaje = viewModel.guardar()
                            Toast.makeText(context, mensaje, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onLimpiar = { viewModel.limpiarFormulario() }
                )
            }

            // Sección de Resumen
            item {
                ResumenCard(
                    creditos = creditos,
                    promedio = promedio,
                    creditosFiltrados = creditosFiltrados,
                    modo = modoActual
                )
            }

            // Sección de Filtros
            item {
                FiltrosCard(
                    modoFiltro = modoActual, // <--- USA EL ESTADO REACTIVO
                    semestreFiltroTexto = semestreFiltroTexto,
                    onModoSeleccionado = { 
                        viewModel.setModoFiltro(it)
                    },
                    onSemestreFiltroChange = {
                        semestreFiltroTexto = it
                        viewModel.setSemestreFiltro(it)
                    }
                )
            }

            // Listado Dinámico
            if (modoActual == ModoFiltro.FALTANTES) {
                item {
                    Text(
                        text = "Materias faltantes (${faltantes.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(
                    items = faltantes,
                    key = { it.clave }
                ) { materia ->
                    MateriaFaltanteItem(materia)
                }
            } else {
                item {
                    val titulo = if (modoActual == ModoFiltro.POR_SEMESTRE) "Resultados Semestre $semestreFiltroTexto" else "Registros del cárdex"
                    Text(
                        text = "$titulo (${registros.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(
                    items = registros,
                    key = { it.id }
                ) { registro ->
                    RegistroCardexItem(
                        item = registro,
                        onEditar = { viewModel.cargarParaEditar(registro) },
                        onEliminar = { viewModel.eliminar(registro) }
                    )
                }
            }
        }
    }
}

@Composable
fun RegistroCardexItem(
    item: CardexDetalle,
    onEditar: () -> Unit,
    onEliminar: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("${item.materiaClave} - ${item.nombre}", style = MaterialTheme.typography.titleSmall)
            Text("Créditos: ${item.creditos} | Semestre cursado: ${item.semestreCursado}")
            Text("Año: ${item.anio} | Período: ${item.periodo}")
            Text("Calificación: ${item.calificacion}", color = MaterialTheme.colorScheme.primary)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onEditar) { Text("Editar") }
                TextButton(onClick = onEliminar) { Text("Eliminar") }
            }
        }
    }
}

@Composable
fun MateriaFaltanteItem(materia: MateriaEntity) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("${materia.clave} - ${materia.nombre}")
            Text("Créditos: ${materia.creditos} | Semestre plan: ${materia.semestrePlan}")
        }
    }
}


@Composable
fun FormularioCardex(
    materias: List<MateriaEntity>,
    materiaSeleccionada: MateriaEntity?,
    semestreCursado: String,
    anio: String,
    periodo: String,
    calificacion: String,
    editando: Boolean,
    onMateriaSeleccionada: (MateriaEntity) -> Unit,
    onSemestreChange: (String) -> Unit,
    onAnioChange: (String) -> Unit,
    onPeriodoChange: (String) -> Unit,
    onCalificacionChange: (String) -> Unit,
    onGuardar: () -> Unit,
    onLimpiar: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = if (editando) "Editar registro" else "Nuevo registro",
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(modifier = Modifier.height(8.dp))

            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = materiaSeleccionada?.let { "${it.clave} - ${it.nombre}" } ?: "",
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text("Materia") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = true },
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledTextColor = MaterialTheme.colorScheme.onSurface,
                        disabledBorderColor = MaterialTheme.colorScheme.outline,
                        disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    materias.forEach { materia ->
                        DropdownMenuItem(
                            text = { Text("${materia.clave} - ${materia.nombre}") },
                            onClick = {
                                onMateriaSeleccionada(materia)
                                expanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = semestreCursado,
                onValueChange = onSemestreChange,
                label = { Text("Semestre en que se cursó") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = anio,
                onValueChange = onAnioChange,
                label = { Text("Año en que se cursó") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text("Período")
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = periodo == "Enero-Junio",
                    onClick = { onPeriodoChange("Enero-Junio") },
                    label = { Text("Enero-Junio") }
                )
                FilterChip(
                    selected = periodo == "Agosto-Diciembre",
                    onClick = { onPeriodoChange("Agosto-Diciembre") },
                    label = { Text("Agosto-Diciembre") }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = calificacion,
                onValueChange = onCalificacionChange,
                label = { Text("Calificación") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onGuardar) {
                    Text(if (editando) "Actualizar" else "Guardar")
                }
                TextButton(onClick = onLimpiar) {
                    Text("Limpiar")
                }
            }
        }
    }
}

@Composable
fun ResumenCard(
    creditos: Int,
    promedio: Double,
    creditosFiltrados: Int,
    modo: ModoFiltro
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Resumen académico", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Total créditos aprobados: $creditos")
            Text("Promedio general: ${"%.2f".format(promedio)}")
            
            // Mostrar los créditos dinámicos si hay un filtro aplicado
            if (modo != ModoFiltro.TODOS) {
                val etiqueta = if (modo == ModoFiltro.FALTANTES) 
                    "Créditos por cursar (faltantes)" 
                else 
                    "Créditos mostrados en filtro"
                
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$etiqueta: $creditosFiltrados",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun FiltrosCard(
    modoFiltro: ModoFiltro,
    semestreFiltroTexto: String,
    onModoSeleccionado: (ModoFiltro) -> Unit,
    onSemestreFiltroChange: (String) -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Filtros", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = modoFiltro == ModoFiltro.TODOS,
                    onClick = { onModoSeleccionado(ModoFiltro.TODOS) },
                    label = { Text("Todos") }
                )
                FilterChip(
                    selected = modoFiltro == ModoFiltro.POR_SEMESTRE,
                    onClick = { onModoSeleccionado(ModoFiltro.POR_SEMESTRE) },
                    label = { Text("Semestre") }
                )
                FilterChip(
                    selected = modoFiltro == ModoFiltro.FALTANTES,
                    onClick = { onModoSeleccionado(ModoFiltro.FALTANTES) },
                    label = { Text("Faltantes") }
                )
            }

            if (modoFiltro == ModoFiltro.POR_SEMESTRE) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = semestreFiltroTexto,
                    onValueChange = onSemestreFiltroChange,
                    label = { Text("Escribe el semestre") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            keyboardController?.hide() // <--- OCULTA EL TECLADO AL DARLE "LISTO"
                        }
                    )
                )
            }
        }
    }
}
