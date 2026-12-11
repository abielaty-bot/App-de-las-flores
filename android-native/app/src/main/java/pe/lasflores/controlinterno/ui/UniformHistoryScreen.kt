package pe.lasflores.controlinterno.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.LinearProgressIndicator
import pe.lasflores.controlinterno.domain.STAFF_ROLES
import pe.lasflores.controlinterno.domain.UniformRoleRules
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pe.lasflores.controlinterno.data.StaffEntity
import pe.lasflores.controlinterno.data.UniformInspectionEntity
import pe.lasflores.controlinterno.domain.UniformRules

/** Consulta del historial; el borrado explícito se reserva para revisiones creadas por error. */
@Composable
fun UniformHistoryAdmin(people: List<StaffEntity>, vm: UniformViewModel,
    staffId:String?=null,onClearStaff:()->Unit={},onBackToReview:()->Unit={}) {
    val history by vm.history.collectAsState()
    val audit by vm.auditHistory.collectAsState()
    val saved by vm.saveStatus.collectAsState()
    var deleting by remember{mutableStateOf<pe.lasflores.controlinterno.data.UniformInspectionEntity?>(null)}
    var nameFilter by rememberSaveable(staffId) { mutableStateOf("") }
    var dateFilter by rememberSaveable(staffId) { mutableStateOf("") }
    var roleFilter by rememberSaveable(staffId) { mutableStateOf("all") }
    var resultFilter by rememberSaveable(staffId) { mutableStateOf("all") }
    var showAudits by rememberSaveable { mutableStateOf(true) }
    val names = remember(people) { people.associate { it.id to it.fullName } }
    val base = history.filter {
        (staffId==null || it.staffId==staffId) &&
        (nameFilter.isBlank() ||
            (names[it.staffId] ?: it.staffId).contains(nameFilter, ignoreCase = true)) &&
        (dateFilter.isBlank() || it.dateIso.startsWith(dateFilter.trim()))
    }
    val scoped=base.filter{roleFilter=="all"||it.roleSnapshot==roleFilter}
    val visible=scoped.filter{matchesUniformHistoryResult(it,resultFilter)}
        .sortedWith(compareByDescending<UniformInspectionEntity>{it.dateIso}.thenByDescending{it.updatedAtMillis})
    // Los filtros de resultado no cambian el denominador de conformidad del período.
    val stats=UniformRoleRules.stats(scoped)
    val auditByInspection=remember(audit){audit.groupBy{it.inspectionId}}
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(if(staffId==null)"Historial de uniformidad" else "Historial individual",
                style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
            if(staffId!=null){
                Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=LasFloresPalette.Forest)){
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Text(names[staffId]?:staffId,style=MaterialTheme.typography.titleLarge,color=androidx.compose.ui.graphics.Color.White)
                        Text("Registros de este colaborador",color=LasFloresPalette.BrandSoftText)
                        TextButton(onClick=onClearStaff){Text("Ver todos los colaboradores",color=LasFloresPalette.NightChampagne)}
                    }
                }
                OutlinedButton(onClick=onBackToReview,modifier=Modifier.fillMaxWidth()){Text("Volver a revisión")}
            }
            Text("El resultado inicial y los eventos de corrección se conservan por separado.",
                style = MaterialTheme.typography.bodySmall)
            if(staffId==null)OutlinedTextField(value = nameFilter, onValueChange = { nameFilter = it.take(100) },
                label = { Text("Buscar trabajador") }, modifier = Modifier.fillMaxWidth(),singleLine=true)
            OutlinedTextField(value = dateFilter, onValueChange = { dateFilter = it.take(10) },
                label = { Text("Fecha o mes (AAAA-MM-DD)") }, modifier = Modifier.fillMaxWidth())
            LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                items(listOf("all" to "Todos")+STAFF_ROLES.map{it to UniformRoleRules.label(it)}){(code,label)->
                    FilterChip(selected=roleFilter==code,onClick={roleFilter=code},label={Text(label)})
                }
            }
            LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                items(listOf("all" to "Todos","ok" to "Conformes","observed" to "Observadas","draft" to "Borradores")){(code,label)->
                    FilterChip(selected=resultFilter==code,onClick={resultFilter=code},
                        label={Text(label+" · "+scoped.count{matchesUniformHistoryResult(it,code)})})
                }
            }
            if(nameFilter.isNotBlank()||dateFilter.isNotBlank()||roleFilter!="all"||resultFilter!="all")
                TextButton(onClick={nameFilter="";dateFilter="";roleFilter="all";resultFilter="all"}){Text("Limpiar filtros")}
            FilterChip(selected = showAudits, onClick = { showAudits = !showAudits },
                label = { Text("Mostrar eventos de auditoría") })
            Text(visible.size.toString() + " inspecciones encontradas")
        }
        if(stats.isNotEmpty())item{
            Card(Modifier.fillMaxWidth()){
                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                    Text("Conformidad inicial por puesto",fontWeight=FontWeight.Bold)
                    Text("Conformes ÷ (conformes + observadas). Borradores excluidos. Las correcciones no modifican el resultado inicial.",style=MaterialTheme.typography.bodySmall)
                    stats.forEach{s->
                        Text(UniformRoleRules.label(s.role)+" · "+(s.percent?.let{it.toString()+"%"}?:"Sin evaluación"),fontWeight=FontWeight.SemiBold)
                        LinearProgressIndicator(progress={(s.percent?:0)/100f},modifier=Modifier.fillMaxWidth())
                        Text(s.conforming.toString()+" conformes · "+s.observed+" observadas · "+s.drafts+" borradores",style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        items(visible, key = { it.id }) { record ->
            val events = auditByInspection[record.id].orEmpty().sortedBy{it.atMillis}
            Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        Column(Modifier.weight(1f)){
                            Text(record.dateIso,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(names[record.staffId] ?: record.staffId,style=MaterialTheme.typography.titleMedium)
                            Text(UniformRoleRules.label(record.roleSnapshot),style=MaterialTheme.typography.bodySmall)
                        }
                        val kind=when{
                            record.workflow!="FINALIZED"->"warning"
                            record.initialResult==UniformRules.CONFORME->"success"
                            record.initialResult==UniformRules.OBSERVADO->"danger"
                            else->"neutral"
                        }
                        Box(Modifier.background(semanticBackground(kind),RoundedCornerShape(8.dp)).padding(8.dp)){
                            Text(if(record.workflow!="FINALIZED")"Borrador" else
                                when(record.initialResult){UniformRules.CONFORME->"Conforme";UniformRules.OBSERVADO->"Observado";else->"Sin resultado"},
                                color=semanticForeground(kind),style=MaterialTheme.typography.labelMedium)
                        }
                    }
                    Text("Resultado inicial: " + (record.initialResult ?: "Sin resultado"),style=MaterialTheme.typography.bodySmall)
                    Text(if (record.workflow == "FINALIZED") "Finalizada" else "En revisión",
                        color = MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelMedium)
                    TextButton(enabled=saved!="Guardando…",onClick={deleting=record}){
                        Text("Eliminar revisión errónea",color=MaterialTheme.colorScheme.error)
                    }
                    if (showAudits) {
                        Text("Auditoría · "+events.size+" eventos",style=MaterialTheme.typography.labelLarge)
                        events.forEach { event ->
                            val action = when (event.action) {
                                "CORREGIR" -> "Corrección verificada"
                                "RECTIFICAR" -> "Error de marcación rectificado"
                                "FINALIZAR" -> "Revisión finalizada"
                                else -> event.action
                            }
                            Text("• " + action +
                                (if (event.actor.isNotBlank()) " · " + event.actor else "") +
                                (if (event.note.isNotBlank()) " · " + event.note else ""),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        if (visible.isEmpty()) item { Text("No hay inspecciones para esos filtros.") }
    }
    deleting?.let{record->UniformDeleteDialog(record,names[record.staffId]?:record.staffId,
        onDismiss={deleting=null},onConfirm={vm.deleteMistakenInspection(record);deleting=null})}
}

/** Filtros de lectura; no alteran los registros originales. */
internal fun matchesUniformHistoryResult(record:UniformInspectionEntity,filter:String):Boolean = when(filter){
    "ok"->record.workflow=="FINALIZED"&&record.initialResult==UniformRules.CONFORME
    "observed"->record.workflow=="FINALIZED"&&record.initialResult==UniformRules.OBSERVADO
    "draft"->record.workflow!="FINALIZED"
    else->true
}
