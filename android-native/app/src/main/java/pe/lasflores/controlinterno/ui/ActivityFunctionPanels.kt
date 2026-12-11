package pe.lasflores.controlinterno.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pe.lasflores.controlinterno.data.FunctionTaskEntity
import pe.lasflores.controlinterno.data.FunctionCheckEntity
import pe.lasflores.controlinterno.data.FunctionEvidenceEntity
import pe.lasflores.controlinterno.data.StaffEntity
import pe.lasflores.controlinterno.domain.ActivityFunctionRules
import java.time.YearMonth

@Composable
internal fun ActivityBatchDialog(
    tasks:List<FunctionTaskEntity>, people:List<StaffEntity>,
    existing:List<FunctionCheckEntity>, onDismiss:()->Unit,
    onSave:(Set<String>,String)->Unit
) {
    var personId by remember { mutableStateOf("") }
    var selected by remember(personId) { mutableStateOf(setOf<String>()) }
    val available=tasks.filter { t -> existing.none { it.staffId==personId && it.taskId==t.id } }
    val valid=available.map { it.id }.toSet()
    AlertDialog(onDismissRequest=onDismiss,
        title={Text("Asignar checklist")},
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                Text("1. Selecciona un responsable programado.",style=MaterialTheme.typography.bodyMedium)
                if(people.isEmpty()) Text("Sin personal programado.")
                LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    items(people,key={it.id}) { p ->
                        FilterChip(selected=personId==p.id,onClick={personId=p.id},label={Text(p.fullName)})
                    }
                }
                if(personId.isNotBlank()){
                    Text("2. Selecciona solo las actividades que realmente le corresponden.")
                    TextButton(onClick={selected=if(selected==valid)emptySet() else valid}) {
                        Text(if(selected==valid) "Quitar selección" else "Seleccionar todas las disponibles")
                    }
                    if(available.isEmpty()) Text("Todas las actividades activas ya están asignadas.")
                    available.forEach { task ->
                        Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()){
                            Checkbox(checked=task.id in selected,onCheckedChange={checked->
                                selected=if(checked) selected+task.id else selected-task.id
                            })
                            Text(task.label.substringAfter(" · "),modifier=Modifier.weight(1f))
                        }
                    }
                }
                Text("Las asignaciones empiezan pendientes de revisión; no son incumplimientos.",style=MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton={Button(enabled=people.any { it.id==personId } && selected.intersect(valid).isNotEmpty(),
            onClick={onSave(selected.intersect(valid),personId)}) {Text("Asignar "+selected.intersect(valid).size)}},
        dismissButton={TextButton(onClick=onDismiss){Text("Cancelar")}}
    )
}

@Composable
internal fun ActivityKpiPanel(
    checks:List<FunctionCheckEntity>, evidence:List<FunctionEvidenceEntity>, staff:List<StaffEntity>
) {
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var person by rememberSaveable { mutableStateOf("") }
    val all=checks.filter { ActivityFunctionRules.isActivity(it.taskId) && it.voidedAtMillis==null }
    val monthly=all.filter { it.dateIso.startsWith(month) }
    val rows=monthly.filter { person.isBlank() || it.staffId==person }
    val summary=ActivityFunctionRules.summarize(rows,all,evidence)
    val people=monthly.groupBy { it.staffId }.entries.sortedBy { it.value.first().staffNameSnapshot }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(14.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item {
            Text("Indicadores de actividades",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
            Text("Solo actividades F001–F065; no se mezclan las antiguas evaluaciones por zona.",style=MaterialTheme.typography.bodySmall)
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                OutlinedButton(onClick={month=YearMonth.parse(month).minusMonths(1).toString()}){Text("‹")}
                Text(month,fontWeight=FontWeight.Bold)
                OutlinedButton(onClick={month=YearMonth.parse(month).plusMonths(1).toString()}){Text("›")}
                TextButton(onClick={month=YearMonth.now().toString()}){Text("Actual")}
            }
            LazyRow(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                item {FilterChip(selected=person.isBlank(),onClick={person=""},label={Text("Todos")})}
                items(people,key={it.key}) { entry->
                    val name=staff.firstOrNull { it.id==entry.key }?.fullName ?: entry.value.first().staffNameSnapshot
                    FilterChip(selected=person==entry.key,onClick={person=entry.key},label={Text(name)})
                }
            }
        }
        item {
            Card {
                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                    KpiLine("Cumplimiento",summary.compliance,""+summary.ok+" / "+summary.evaluated+" evaluadas")
                    KpiLine("Cobertura",summary.coverage,""+summary.evaluated+" / "+summary.assigned+" asignadas")
                    KpiLine("Correcciones verificadas",summary.correctionRate,""+summary.corrected+" / "+summary.bad+" faltas")
                    KpiLine("Envío declarado",ActivityFunctionRules.percent(summary.declaredSent,summary.assigned),
                        ""+summary.declaredSent+" / "+summary.assigned+" asignadas; no confirma WhatsApp")
                    Text("Pendientes: "+summary.pending+" · Faltas: "+summary.bad+" · Reincidencias: "+summary.repeated)
                    Text("Con fotografías adjuntas: "+summary.withPhotos,style=MaterialTheme.typography.bodySmall)
                    Text("Sin datos = sin denominador. Las faltas corregidas siguen siendo faltas.",style=MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {Text("Comparación por trabajador",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)}
        items(people.filter { person.isBlank() || it.key==person },key={it.key}) { entry->
            val k=ActivityFunctionRules.summarize(entry.value,all,evidence)
            val name=staff.firstOrNull{it.id==entry.key}?.fullName ?: entry.value.first().staffNameSnapshot
            Card {
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                    Text(name,fontWeight=FontWeight.Bold)
                    KpiLine("Cumplimiento",k.compliance,""+k.ok+" / "+k.evaluated)
                    KpiLine("Cobertura",k.coverage,""+k.evaluated+" / "+k.assigned)
                    Text("Faltas: "+k.bad+" · Corregidas: "+k.corrected+" · Reincidencias: "+k.repeated,style=MaterialTheme.typography.bodySmall)
                }
            }
        }
        if(people.isEmpty()) item {Text("Sin asignaciones de actividades en este mes.")}
        item {
            Text("Pendiente de ampliar: autonomía, plazo de ejecución, suficiencia de evidencias y cierre oportuno de acciones. No se estiman datos que todavía no se registran.",style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun KpiLine(title:String,value:Int?,detail:String){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
        Text(title,modifier=Modifier.weight(1f),fontWeight=FontWeight.Medium)
        Text(value?.let { it.toString()+"%" } ?: "Sin datos",fontWeight=FontWeight.Bold)
    }
    if(value!=null) LinearProgressIndicator(progress={value.coerceIn(0,100)/100f},modifier=Modifier.fillMaxWidth())
    Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
}
