package com.example.ej26cardexroom

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ej26cardexroom.data.local.AppDatabase
import com.example.ej26cardexroom.data.local.CardexDetalle
import com.example.ej26cardexroom.data.local.CardexRepository
import com.example.ej26cardexroom.data.local.MateriaEntity
import com.example.ej26cardexroom.viewmodel.CardexViewModel
import com.example.ej26cardexroom.viewmodel.ModoFiltro
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: CardexViewModel by viewModels {
        val db = AppDatabase.getDatabase(this)
        val repository = CardexRepository(
            materiaDao = db.materiaDao(),
            cardexDao = db.cardexDao()
        )
        CardexViewModel.Factory(repository)
    }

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
fun CardexScreen(viewModel: CardexViewModel) {
    val materias by viewModel.materias.collectAsStateWithLifecycle()
    val registros by viewModel.registros.collectAsStateWithLifecycle()
    val faltantes by viewModel.materiasFaltantes.collectAsStateWithLifecycle()
    val creditosTotales by viewModel.creditosAprobados.collectAsStateWithLifecycle()
    val creditosFiltrados by viewModel.creditosFiltrados.collectAsStateWithLifecycle()
    val promedio by viewModel.promedio.collectAsStateWithLifecycle()
    val modoFiltro by viewModel.modoFiltro.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    var semestreFiltroTexto by remember { mutableStateOf("") }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Cárdex con Room") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            val context = LocalContext.current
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

            Spacer(modifier = Modifier.height(16.dp))
            ResumenCard(
                creditosTotales = creditosTotales,
                creditosFiltrados = creditosFiltrados,
                promedio = promedio,
                modoFiltro = modoFiltro
            )
            Spacer(modifier = Modifier.height(16.dp))

            FiltrosCard(
                modoFiltro = modoFiltro,
                semestreFiltroTexto = semestreFiltroTexto,
                onModoSeleccionado = { viewModel.setModoFiltro(it) },
                onSemestreFiltroChange = {
                    semestreFiltroTexto = it
                    viewModel.setSemestreFiltro(it)
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            when (modoFiltro) {
                ModoFiltro.FALTANTES -> {
                    Text("Materias faltantes", style = MaterialTheme.typography.titleMedium)
                    ListaFaltantes(faltantes)
                }
                else -> {
                    val titulo = if (modoFiltro == ModoFiltro.POR_SEMESTRE)
                        "Registros del semestre $semestreFiltroTexto"
                    else "Registros del cárdex"

                    Text(titulo, style = MaterialTheme.typography.titleMedium)
                    ListaRegistros(
                        registros = registros,
                        onEditar = { viewModel.cargarParaEditar(it) },
                        onEliminar = { viewModel.eliminar(it) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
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
                    label = { Text("Seleccionar Materia") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = false,
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledTextColor = MaterialTheme.colorScheme.onSurface,
                        disabledLabelColor = MaterialTheme.colorScheme.onSurface,
                        disabledBorderColor = MaterialTheme.colorScheme.outline,
                    )
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable { expanded = true }
                )

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.fillMaxWidth(0.9f)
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

            OutlinedTextField(value = semestreCursado, onValueChange = onSemestreChange, label = { Text("Semestre") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = anio, onValueChange = onAnioChange, label = { Text("Año") }, modifier = Modifier.fillMaxWidth())

            Text("Período", modifier = Modifier.padding(top = 8.dp))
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

            OutlinedTextField(value = calificacion, onValueChange = onCalificacionChange, label = { Text("Calificación") }, modifier = Modifier.fillMaxWidth())

            Row(modifier = Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onGuardar) { Text(if (editando) "Actualizar" else "Guardar") }
                TextButton(onClick = onLimpiar) { Text("Limpiar") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FiltrosCard(
    modoFiltro: ModoFiltro,
    semestreFiltroTexto: String,
    onModoSeleccionado: (ModoFiltro) -> Unit,
    onSemestreFiltroChange: (String) -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Filtros", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = modoFiltro == ModoFiltro.TODOS,
                    onClick = { onModoSeleccionado(ModoFiltro.TODOS) },
                    label = { Text("Todos") }
                )
                FilterChip(
                    selected = modoFiltro == ModoFiltro.POR_SEMESTRE,
                    onClick = { onModoSeleccionado(ModoFiltro.POR_SEMESTRE) },
                    label = { Text("Por Semestre") }
                )
                FilterChip(
                    selected = modoFiltro == ModoFiltro.FALTANTES,
                    onClick = { onModoSeleccionado(ModoFiltro.FALTANTES) },
                    label = { Text("Faltantes") }
                )
            }

            if (modoFiltro == ModoFiltro.POR_SEMESTRE) {
                OutlinedTextField(
                    value = semestreFiltroTexto,
                    onValueChange = onSemestreFiltroChange,
                    label = { Text("Número de semestre") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun ResumenCard(
    creditosTotales: Int,
    creditosFiltrados: Int,
    promedio: Double,
    modoFiltro: ModoFiltro
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Resumen académico", style = MaterialTheme.typography.titleMedium)
            Text("Créditos totales aprobados: $creditosTotales")

            if (modoFiltro != ModoFiltro.TODOS) {
                val label = if (modoFiltro == ModoFiltro.FALTANTES) "Créditos por cursar" else "Créditos en filtro"
                Text("$label: $creditosFiltrados", color = MaterialTheme.colorScheme.primary)
            }

            Text("Promedio general: ${"%.2f".format(promedio)}")
        }
    }
}

@Composable
fun ListaRegistros(registros: List<CardexDetalle>, onEditar: (CardexDetalle) -> Unit, onEliminar: (CardexDetalle) -> Unit) {
    if (registros.isEmpty()) {
        Text("No hay registros.", modifier = Modifier.padding(8.dp))
    } else {
        registros.forEach { item ->
            Card(modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${item.materiaClave} - ${item.nombre}", style = MaterialTheme.typography.titleSmall)
                    Text("Calificación: ${item.calificacion} | Créditos: ${item.creditos}")
                    Text("Semestre: ${item.semestreCursado} | Periodo: ${item.periodo} ${item.anio}")
                    Row {
                        TextButton(onClick = { onEditar(item) }) { Text("Editar") }
                        TextButton(onClick = { onEliminar(item) }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
}

@Composable
fun ListaFaltantes(faltantes: List<MateriaEntity>) {
    if (faltantes.isEmpty()) {
        Text("No hay materias faltantes.", modifier = Modifier.padding(8.dp))
    } else {
        faltantes.forEach { materia ->
            Card(modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${materia.clave} - ${materia.nombre}", style = MaterialTheme.typography.titleSmall)
                    Text("Créditos: ${materia.creditos} | Semestre sugerido: ${materia.semestrePlan}")
                }
            }
        }
    }
}
