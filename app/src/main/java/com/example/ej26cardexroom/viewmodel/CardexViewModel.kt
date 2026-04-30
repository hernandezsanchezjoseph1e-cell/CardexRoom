package com.example.ej26cardexroom.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ej26cardexroom.data.local.CardexRepository
import com.example.ej26cardexroom.data.local.CardexDetalle
import com.example.ej26cardexroom.data.local.CardexEntity
import com.example.ej26cardexroom.data.local.MateriaEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ModoFiltro {
    TODOS,
    POR_SEMESTRE,
    FALTANTES
}

class CardexViewModel(
    private val repository: CardexRepository
) : ViewModel() {

    var materiaSeleccionada by mutableStateOf<MateriaEntity?>(null)
        private set

    var semestreCursado by mutableStateOf("")
    var anio by mutableStateOf("")
    var periodo by mutableStateOf("Enero-Junio")
    var calificacion by mutableStateOf("")
    var editandoId by mutableStateOf<Int?>(null)
        private set

    // FIX 1: Renombrar a privado con prefijo _ y exponer como StateFlow público
    private val _modoFiltro = MutableStateFlow(ModoFiltro.TODOS)
    val modoFiltro: StateFlow<ModoFiltro> = _modoFiltro.asStateFlow()

    private val _semestreFiltro = MutableStateFlow<Int?>(null)

    val materias: StateFlow<List<MateriaEntity>> = repository.materias.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val materiasFaltantes: StateFlow<List<MateriaEntity>> = repository.materiasFaltantes.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    // FIX 4: Usar combine para que registros reaccione TANTO a modoFiltro como a semestreFiltro
    val registros: StateFlow<List<CardexDetalle>> =
        combine(_modoFiltro, _semestreFiltro) { modo, semestre ->
            Pair(modo, semestre)
        }.flatMapLatest { (modo, semestre) ->
            if (modo == ModoFiltro.POR_SEMESTRE && semestre != null) {
                repository.getRegistrosBySemestre(semestre)
            } else {
                repository.getRegistros()
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val creditosAprobados: StateFlow<Int> = repository.creditosAprobados.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    // FIX 2: Agregar creditosFiltrados que la UI usa en ResumenCard
    val creditosFiltrados: StateFlow<Int> =
        combine(_modoFiltro, materiasFaltantes, registros) { modo, faltantes, regs ->
            when (modo) {
                ModoFiltro.FALTANTES -> faltantes.sumOf { it.creditos }
                ModoFiltro.POR_SEMESTRE -> regs.sumOf { it.creditos }
                ModoFiltro.TODOS -> 0
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            0
        )

    val promedio: StateFlow<Double> = repository.promedio.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0.0
    )

    init {
        viewModelScope.launch {
            repository.seedMateriasSiNecesario()
        }
    }

    fun seleccionarMateria(materia: MateriaEntity) {
        materiaSeleccionada = materia
    }

    // FIX 1 (continuación): actualizar el campo privado
    fun setModoFiltro(modo: ModoFiltro) {
        _modoFiltro.value = modo
    }

    fun setSemestreFiltro(valor: String) {
        _semestreFiltro.value = valor.toIntOrNull()
    }

    fun limpiarFormulario() {
        materiaSeleccionada = null
        semestreCursado = ""
        anio = ""
        periodo = "Enero-Junio"
        calificacion = ""
        editandoId = null
    }

    fun cargarParaEditar(detalle: CardexDetalle) {
        materiaSeleccionada = materias.value.firstOrNull { it.clave == detalle.materiaClave }
        semestreCursado = detalle.semestreCursado.toString()
        anio = detalle.anio.toString()
        periodo = detalle.periodo
        calificacion = detalle.calificacion.toString()
        editandoId = detalle.id
    }

    suspend fun guardar(): String {
        val materia = materiaSeleccionada ?: return "Selecciona una materia."
        val semestre = semestreCursado.toIntOrNull() ?: return "Semestre inválido."
        val anioInt = anio.toIntOrNull() ?: return "Año inválido."
        val calif = calificacion.toIntOrNull() ?: return "Calificación inválida."

        if (calif !in 0..100) return "La calificación debe estar entre 0 y 100."

        val registro = CardexEntity(
            id = editandoId ?: 0,
            materiaClave = materia.clave,
            semestreCursado = semestre,
            anio = anioInt,
            periodo = periodo,
            calificacion = calif
        )

        return try {
            if (editandoId == null) {
                repository.insertRegistro(registro)
                limpiarFormulario()
                "Registro guardado correctamente."
            } else {
                repository.updateRegistro(registro)
                limpiarFormulario()
                "Registro actualizado correctamente."
            }
        } catch (e: Exception) {
            "No se pudo guardar. Es posible que esa materia ya exista en el cárdex."
        }
    }

    fun eliminar(detalle: CardexDetalle) {
        viewModelScope.launch {
            repository.deleteRegistro(
                CardexEntity(
                    id = detalle.id,
                    materiaClave = detalle.materiaClave,
                    semestreCursado = detalle.semestreCursado,
                    anio = detalle.anio,
                    periodo = detalle.periodo,
                    calificacion = detalle.calificacion
                )
            )
        }
    }

    class Factory(
        private val repository: CardexRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CardexViewModel(repository) as T
        }
    }
}