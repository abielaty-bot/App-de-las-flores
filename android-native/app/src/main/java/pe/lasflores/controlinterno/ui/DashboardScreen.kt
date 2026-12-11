package pe.lasflores.controlinterno.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import pe.lasflores.controlinterno.R
import pe.lasflores.controlinterno.data.BriefingAttendanceEntity
import pe.lasflores.controlinterno.data.FunctionCheckEntity
import pe.lasflores.controlinterno.data.IncidentEntity
import pe.lasflores.controlinterno.data.StaffDayOverrideEntity
import pe.lasflores.controlinterno.data.StaffEntity
import pe.lasflores.controlinterno.data.StaffVacationEntity
import pe.lasflores.controlinterno.data.UniformInspectionEntity
import pe.lasflores.controlinterno.domain.StaffScheduleRules
import pe.lasflores.controlinterno.domain.UniformRules
import pe.lasflores.controlinterno.journey.JourneyEngine
import pe.lasflores.controlinterno.journey.JourneyNavigation

/** Los indicadores nunca deducen faltas a partir de registros ausentes. */
internal data class DashboardStats(
    val scheduled:Int,
    val totalActive:Int,
    val uniformObserved:Int,
    val uniformReviewed:Int,
    val briefingRecorded:Int?,
    val briefingPending:Int?,
    val functionPending:Int,
    val functionBad:Int,
    val functionReviewed:Int,
    val incidentOpen:Int
) {
    companion object {
        fun calculate(
            today:String,
            people:List<StaffEntity>,
            vacations:List<StaffVacationEntity>,
            overrides:List<StaffDayOverrideEntity>,
            inspections:List<UniformInspectionEntity>,
            briefingDay:String,
            briefings:List<BriefingAttendanceEntity>,
            functions:List<FunctionCheckEntity>,
            incidents:List<IncidentEntity>
        ):DashboardStats {
            val selectedInspections=inspections.filter {
                it.dateIso==today && it.workflow=="FINALIZED"
            }
            val b=if(briefingDay==today)briefings.filter { it.dateIso==today } else null
            val f=functions.filter { it.dateIso==today && it.voidedAtMillis==null }
            return DashboardStats(
                scheduled=people.count {
                    StaffScheduleRules.isScheduled(
                        StaffScheduleRules.status(it,today,vacations,overrides)
                    )
                },
                totalActive=people.count{it.isActive},
                uniformObserved=selectedInspections.count{it.initialResult=="OBSERVADO"},
                uniformReviewed=selectedInspections.size,
                briefingRecorded=b?.size,
                briefingPending=b?.count{it.presence=="MESA" && it.informedAtMillis==null},
                functionPending=f.count{it.result=="PENDING"},
                functionBad=f.count{it.result=="BAD"},
                functionReviewed=f.count{it.result=="OK"||it.result=="BAD"},
                incidentOpen=incidents.count{
                    it.status!="cerrado" && it.status!="anulado"
                }
            )
        }
    }
}

/** Cobertura del turno programado, no una calificación de cumplimiento.
 * Los registros históricos fuera del turno siguen visibles en los otros informes.
 */
internal data class UniformTodayCoverage(
    val scheduled: Int, val reviewed: Int, val conforming: Int, val observed: Int
) {
    val pending: Int get() = scheduled - reviewed
    val progress: Float get() = if (scheduled == 0) 0f else reviewed.toFloat() / scheduled
    val percent: Int? get() = if (scheduled == 0) null else (100L * reviewed / scheduled).toInt()

    companion object {
        fun calculate(today: String, people: List<StaffEntity>, vacations: List<StaffVacationEntity>,
            overrides: List<StaffDayOverrideEntity>, inspections: List<UniformInspectionEntity>): UniformTodayCoverage {
            val scheduledIds = people.filter {
                StaffScheduleRules.isScheduled(StaffScheduleRules.status(it,today,vacations,overrides))
            }.map { it.id }.toSet()
            val completed = inspections.filter {
                it.dateIso == today && it.staffId in scheduledIds && it.workflow == "FINALIZED" &&
                    it.initialResult in setOf(UniformRules.CONFORME, UniformRules.OBSERVADO)
            }.groupBy { it.staffId }.values.map { records -> records.maxByOrNull { it.updatedAtMillis }!! }
            return UniformTodayCoverage(scheduledIds.size, completed.size,
                completed.count { it.initialResult == UniformRules.CONFORME },
                completed.count { it.initialResult == UniformRules.OBSERVADO })
        }
    }
}

@Composable
internal fun DashboardScreen(
    people:List<StaffEntity>,
    staffVm:StaffViewModel,
    uniformVm:UniformViewModel,
    briefingVm:BriefingViewModel,
    functionVm:FunctionViewModel,
    incidentVm:IncidentViewModel,
    journey:JourneyEngine,
    onJourneyOpen:(JourneyNavigation)->Unit,
    onOpen:(String)->Unit
) {
    val vacations by staffVm.vacations.collectAsState()
    val overrides by staffVm.overrides.collectAsState()
    val inspections by uniformVm.history.collectAsState()
    val attendance by briefingVm.history.collectAsState()
    val briefingSessions by briefingVm.sessions.collectAsState()
    val checks by functionVm.checks.collectAsState()
    val incidents by incidentVm.incidents.collectAsState()
    val today=LocalDate.now().toString()
    val stats=remember(today,people,vacations,overrides,inspections,attendance,briefingSessions,checks,incidents) {
        DashboardStats.calculate(today,people,vacations,overrides,inspections,
            today,pe.lasflores.controlinterno.domain.BriefingRules.activeRecords(attendance,briefingSessions),checks,incidents)
    }
    val coverage = remember(today,people,vacations,overrides,inspections) {
        UniformTodayCoverage.calculate(today,people,vacations,overrides,inspections)
    }
    val label=LocalDate.parse(today).format(
        DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM",Locale("es","PE"))
    ).replaceFirstChar{it.uppercaseChar()}

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding=PaddingValues(horizontal=14.dp,vertical=14.dp),
        verticalArrangement=Arrangement.spacedBy(13.dp)
    ) {
        item {
            Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(label,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.tertiary)
                Text("Panel de supervisión",style=MaterialTheme.typography.headlineMedium)
                Text("Gestión operativa del personal",style=MaterialTheme.typography.bodyMedium,
                    color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { UniformPriorityCard(coverage) { onOpen("uniformes") } }
        item {
            Text("Accesos rápidos",style=MaterialTheme.typography.titleLarge)
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                DashboardAction("Pasar lista","briefings",onOpen,Modifier.weight(1f))
                DashboardAction("Generar Excel","reportes",onOpen,Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                DashboardAction("Ver personal","personal",onOpen,Modifier.weight(1f))
                DashboardAction("Revisar funciones","funciones",onOpen,Modifier.weight(1f))
            }
        }
        item { JourneyDashboardCard(journey,onJourneyOpen,{onOpen("notifications")}) }
        item {
            Text("Resumen operativo",
                style=MaterialTheme.typography.titleLarge)
            Text("Información registrada en esta tablet; no incluye datos de ejemplo.",
                style=MaterialTheme.typography.bodySmall,
                color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                DashboardMetric("Personal","Programados hoy",
                    stats.scheduled.toString(),"Activos: "+stats.totalActive,
                    "personal",onOpen,Modifier.weight(1f))
                DashboardMetric("Briefings","Por informar",
                    stats.briefingPending?.toString()?:"—",
                    if(stats.briefingRecorded==null)"Consulta la fecha en Briefings"
                    else "Registros: "+stats.briefingRecorded,
                    "briefings",onOpen,Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                DashboardMetric("Uniformes","Observados hoy",
                    stats.uniformObserved.toString(),
                    "Revisiones finalizadas: "+stats.uniformReviewed,
                    "uniformes",onOpen,Modifier.weight(1f))
                DashboardMetric("Incidentes","Casos abiertos",
                    stats.incidentOpen.toString(),
                    "Incluye pendientes anteriores",
                    "incidentes",onOpen,Modifier.weight(1f))
            }
        }
        item {
            Card(
                modifier=Modifier.fillMaxWidth(),
                colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),
                onClick={onOpen("funciones")}
            ) {
                Column(Modifier.padding(16.dp),
                    verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text("Funciones · Hoy",
                        style=MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement=Arrangement.spacedBy(18.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        MetricNumber(stats.functionReviewed,"Evaluadas")
                        MetricNumber(stats.functionPending,"Pendientes")
                        MetricNumber(stats.functionBad,"No cumplió")
                    }
                    Text("Solo se cuentan las funciones asignadas y no anuladas.",
                        style=MaterialTheme.typography.bodySmall,
                        color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Text("El resultado inicial de una inspección no desaparece al corregirse. "+
                "Los trabajadores sin revisión no cuentan automáticamente como incumplimiento.",
                style=MaterialTheme.typography.bodySmall,
                color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun UniformPriorityCard(coverage: UniformTodayCoverage, onOpen: () -> Unit) {
    Card(modifier=Modifier.fillMaxWidth(),
        colors=CardDefaults.cardColors(containerColor=LasFloresPalette.Forest)) {
        Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Icon(painterResource(R.drawable.ic_lf_uniformes),contentDescription=null,
                    tint=LasFloresPalette.NightChampagne,modifier=Modifier.size(30.dp))
                Column(Modifier.weight(1f)) {
                    Text("Uniformidad de hoy",style=MaterialTheme.typography.titleLarge,color=Color.White)
                    Text("Avance de revisión del personal programado",style=MaterialTheme.typography.bodySmall,
                        color=LasFloresPalette.BrandSoftText)
                }
            }
            Text(coverage.percent?.let { "$it% revisado" } ?: "Sin personal programado",
                style=MaterialTheme.typography.headlineLarge,color=LasFloresPalette.NightChampagne)
            if(coverage.scheduled > 0) {
                LinearProgressIndicator(progress={coverage.progress},
                    modifier=Modifier.fillMaxWidth().height(8.dp),
                    color=LasFloresPalette.Champagne,trackColor=LasFloresPalette.DrawerSelectedDark)
            }
            Text("${coverage.reviewed} de ${coverage.scheduled} revisiones finalizadas",
                style=MaterialTheme.typography.bodyMedium,color=Color.White)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                UniformPriorityMetric(coverage.conforming,"Conformes",Modifier.weight(1f))
                UniformPriorityMetric(coverage.observed,"Observados",Modifier.weight(1f))
                UniformPriorityMetric(coverage.pending,"Sin finalizar",Modifier.weight(1f))
            }
            Text("Pendientes no equivalen a incumplimientos.",
                style=MaterialTheme.typography.bodySmall,color=LasFloresPalette.BrandSoftText)
            Button(onClick=onOpen,modifier=Modifier.fillMaxWidth(),
                colors=ButtonDefaults.buttonColors(containerColor=LasFloresPalette.Champagne,
                    contentColor=LasFloresPalette.DeepForest)) {
                Text("Ir a revisión de hoy",style=MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun UniformPriorityMetric(value: Int, label: String, modifier: Modifier) {
    Column(modifier,verticalArrangement=Arrangement.spacedBy(2.dp)) {
        Text(value.toString(),style=MaterialTheme.typography.headlineSmall,color=Color.White)
        Text(label,style=MaterialTheme.typography.bodySmall,color=LasFloresPalette.BrandSoftText)
    }
}

@Composable
private fun DashboardMetric(
    section:String,title:String,value:String,detail:String,
    target:String,onOpen:(String)->Unit,modifier:Modifier=Modifier
) {
    Card(
        modifier=modifier,
        colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),
        onClick={onOpen(target)}
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp),
            verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Text(section.uppercase(),style=MaterialTheme.typography.labelSmall,
                color=MaterialTheme.colorScheme.tertiary)
            Text(value,style=MaterialTheme.typography.headlineLarge,
                fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurface)
            Text(title,style=MaterialTheme.typography.labelLarge)
            Text(detail,style=MaterialTheme.typography.bodySmall,
                color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DashboardAction(label:String,target:String,onOpen:(String)->Unit,modifier:Modifier=Modifier) {
    Card(
        modifier=modifier,
        colors=CardDefaults.cardColors(
            containerColor=MaterialTheme.colorScheme.secondaryContainer
        ),
        onClick={onOpen(target)}
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal=13.dp,vertical=18.dp),
            contentAlignment=Alignment.Center) {
            Text(label,style=MaterialTheme.typography.labelLarge,
                color=MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable
private fun MetricNumber(value:Int,label:String) {
    Column {
        Text(value.toString(),style=MaterialTheme.typography.headlineSmall,
            fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
        Text(label,style=MaterialTheme.typography.bodySmall,
            color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
