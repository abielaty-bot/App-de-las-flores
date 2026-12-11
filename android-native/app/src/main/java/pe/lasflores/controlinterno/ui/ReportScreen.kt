package pe.lasflores.controlinterno.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import android.app.DatePickerDialog
import android.content.Intent
import android.content.ClipData
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pe.lasflores.controlinterno.report.ExcelWriter
import pe.lasflores.controlinterno.report.ReportBuilder
import pe.lasflores.controlinterno.report.ReportCounts
import pe.lasflores.controlinterno.report.ReportPeriod
import pe.lasflores.controlinterno.report.ReportRepository
import pe.lasflores.controlinterno.report.ReportSelection
import pe.lasflores.controlinterno.report.ReportSnapshot
import pe.lasflores.controlinterno.report.UniformDashboard
import pe.lasflores.controlinterno.report.UniformReportPerson
import pe.lasflores.controlinterno.report.UniformReportCheck
import pe.lasflores.controlinterno.report.UniformReportRow
import pe.lasflores.controlinterno.domain.BriefingRules
import pe.lasflores.controlinterno.ui.ErrorReportText
import pe.lasflores.controlinterno.ui.LocalErrorReporter

/** Read-only presentation of the same report selection and existing domain calculations. */
internal data class PremiumReportPreview(
    val counts:ReportCounts,val briefing:BriefingRules.Stats,val ranking:List<UniformReportRow>
){
    val uniformRate:Double? get(){
        val total=ranking.sumOf{it.total}
        return if(total==0)null else ranking.sumOf{it.ok}.toDouble()/total
    }
    companion object{
        fun calculate(snapshot:ReportSnapshot,selection:ReportSelection):PremiumReportPreview{
            val checks=snapshot.inspections.filter{selection.includes(it.dateIso)&&selection.matches(it.staffId)}
            val staff=snapshot.staff.filter{selection.matches(it.id)&&(it.isActive||checks.any{c->c.staffId==it.id})}
            val known=staff.map{it.id}.toSet()
            val roster=staff.map{UniformReportPerson(it.id,it.fullName,it.role)}+
                checks.filter{it.staffId !in known}.groupBy{it.staffId}.map{(id,rows)->
                    UniformReportPerson(id,snapshot.staff.firstOrNull{it.id==id}?.fullName?:id,rows.maxBy{it.dateIso}.roleSnapshot)
                }
            val ranking=UniformDashboard.summarize(roster,checks.map{
                UniformReportCheck(it.staffId,it.dateIso,it.workflow,it.initialResult,it.roleSnapshot)
            })
            val b=BriefingRules.activeRecords(snapshot.briefingAttendance,snapshot.briefingSessions).filter{
                selection.includes(it.dateIso)&&selection.matches(it.staffId)
            }
            return PremiumReportPreview(ReportBuilder.counts(snapshot,selection),BriefingRules.stats(b),ranking)
        }
    }
}

/** Serializa solo los parámetros de consulta, nunca registros del personal. */
internal fun encodeReportSelection(selection:ReportSelection):String =
    listOf(selection.period.name,selection.anchor.toString(),selection.staffId.orEmpty()).joinToString("\n")
internal fun decodeReportSelection(encoded:String?):ReportSelection? = runCatching{
    val parts=encoded?.split('\n',limit=3)?:return null
    require(parts.size==3)
    ReportSelection(ReportPeriod.valueOf(parts[0]),LocalDate.parse(parts[1]),parts[2].ifEmpty{null})
}.getOrNull()

@Composable
fun ReportScreen(repository:ReportRepository,staffVm:StaffViewModel,openDate:String?=null,onDateOpened:()->Unit={},uniformVm:UniformViewModel?=null) {
    val people by staffVm.staff.collectAsState()
    var ranking by rememberSaveable{mutableStateOf(false)}
    val state=rememberSaveableStateHolder()
    LaunchedEffect(openDate){if(openDate!=null)ranking=false}
    BackHandler(enabled=ranking){ranking=false}
    if(ranking&&uniformVm!=null){
        state.SaveableStateProvider("ranking"){
            UniformIntelligenceScreen(people,uniformVm,staffVm,onBack={ranking=false},reportOnly=true)
        }
    }else{
        state.SaveableStateProvider("general"){
            GeneralReportContent(repository,staffVm,openDate,onDateOpened,
                onRanking=if(uniformVm!=null)({ranking=true}) else null)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeneralReportContent(repository:ReportRepository,staffVm:StaffViewModel,openDate:String?,
    onDateOpened:()->Unit,onRanking:(()->Unit)?){
    val people by staffVm.staff.collectAsState()
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    var periodName by rememberSaveable {mutableStateOf(ReportPeriod.WEEK.name)}
    var dateText by rememberSaveable {mutableStateOf(LocalDate.now().toString())}
    LaunchedEffect(openDate){if(openDate!=null){dateText=openDate;onDateOpened()}}
    var workerId by rememberSaveable {mutableStateOf<String?>(null)}
    var preview by remember {mutableStateOf<Pair<ReportSelection,PremiumReportPreview>?>(null)}
    var workerMenu by remember{mutableStateOf(false)}
    var workerQuery by rememberSaveable{mutableStateOf("")}
    var rankingExpanded by rememberSaveable{mutableStateOf(false)}
    var refresh by remember{mutableStateOf(0)}
    var savedUriText by rememberSaveable{mutableStateOf<String?>(null)}
    var savedLabel by rememberSaveable{mutableStateOf("")}
    var message by remember {mutableStateOf("Selecciona período y trabajador para preparar el reporte.")}
    val reportError = LocalErrorReporter.current
    LaunchedEffect(message) {
        if (ErrorReportText.isError(message)) reportError("Reportes", message)
    }
    var previewWorking by remember {mutableStateOf(false)}
    var exporting by remember {mutableStateOf(false)}
    var pendingExport by rememberSaveable {mutableStateOf<String?>(null)}
    val period=ReportPeriod.valueOf(periodName)
    val anchor=runCatching {LocalDate.parse(dateText)}.getOrNull()
    val selection=anchor?.let {ReportSelection(period,it,workerId)}
    val currentPreview=preview?.takeIf{it.first==selection}?.second
    val picker=rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        val selected=decodeReportSelection(pendingExport)
        pendingExport=null
        if(uri!=null&&selected!=null) scope.launch {
            exporting=true
            try {
                val total=withContext(Dispatchers.IO) {
                    val snapshot=repository.snapshot()
                    val workbook=ReportBuilder.build(snapshot,selected)
                    val output=context.contentResolver.openOutputStream(uri)
                        ?: error("Android no pudo crear el archivo Excel.")
                    output.use { ExcelWriter().write(workbook,it) }
                    workbook.sumOf {it.rows.size}
                }
                // Algunos proveedores no conceden permisos persistentes; el botón
                // de compartir conserva su manejo explícito de errores.
                runCatching{context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)}
                savedUriText=uri.toString()
                savedLabel=selected.subtitle+" · "+(selected.staffId?.let{id->people.firstOrNull{it.id==id}?.fullName?:id}?:"Todo el equipo")
                message="Excel guardado correctamente ("+total+" filas de datos). Ya puedes compartirlo con administración."
            } catch(e:CancellationException){throw e} catch(e:Exception) {
                message="Error al exportar: "+ErrorReportText.compact(e.message?:"comprueba el almacenamiento")
            } finally {exporting=false}
        }
    }
    LaunchedEffect(selection,refresh) {
        preview=null
        previewWorking=false
        if(selection!=null) {
            previewWorking=true
            try {
                preview=withContext(Dispatchers.IO) {
                    selection to PremiumReportPreview.calculate(repository.snapshot(),selection)
                }
            } catch(e:CancellationException){throw e} catch(e:Exception) {
                message="No se pudo leer el reporte: "+(e.message?:"error de base de datos")
            } finally {previewWorking=false}
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding=PaddingValues(16.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=LasFloresPalette.Forest)){
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Text("LAS FLORES · INTELIGENCIA OPERATIVA",color=LasFloresPalette.NightChampagne,
                        style=MaterialTheme.typography.labelMedium)
                    Text("Indicadores y reportes",style=MaterialTheme.typography.headlineSmall,color=Color.White)
                    Text("Consulta resultados y prepara informes para administración sin internet.",
                        color=LasFloresPalette.BrandSoftText,style=MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            Card {
                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    Text("1. Selecciona el período",fontWeight=FontWeight.Bold)
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        ReportPeriod.entries.forEach{p->
                            FilterChip(selected=period==p,onClick={periodName=p.name},
                                label={Text(p.label)})
                        }
                    }
                    OutlinedTextField(value=dateText,onValueChange={dateText=it.take(10)},
                        label={Text("Fecha de referencia (AAAA-MM-DD)")},
                        modifier=Modifier.fillMaxWidth(),singleLine=true)
                    OutlinedButton(onClick={
                        val d=anchor?:LocalDate.now()
                        DatePickerDialog(context,{_,year,month,day->dateText=LocalDate.of(year,month+1,day).toString()},
                            d.year,d.monthValue-1,d.dayOfMonth).show()
                    },modifier=Modifier.fillMaxWidth()){Text("Elegir fecha en calendario")}
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick={
                            if(anchor!=null)dateText=ReportSelection(period,anchor)
                                .shift(-1).anchor.toString()
                        },enabled=anchor!=null){Text("‹ Anterior")}
                        OutlinedButton(onClick={
                            if(anchor!=null)dateText=ReportSelection(period,anchor)
                                .shift(1).anchor.toString()
                        },enabled=anchor!=null){Text("Siguiente ›")}
                        TextButton(onClick={dateText=LocalDate.now().toString()}){Text("Hoy")}
                    }
                    if(selection==null)
                        Text("Introduce una fecha válida.",color=MaterialTheme.colorScheme.error)
                    else {
                        Text("Desde "+selection.start+" hasta "+selection.end,
                            color=MaterialTheme.colorScheme.primary,
                            fontWeight=FontWeight.Bold)
                        Text(if(period==ReportPeriod.WEEK)
                            "Semana de lunes a domingo." else "Período completo seleccionado.",
                            style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Card {
                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text("2. Filtra por trabajador",fontWeight=FontWeight.Bold)
                    Text("Todo el equipo muestra los resultados generales. " +
                        "Al elegir un trabajador, los incidentes se filtran por responsable asignado.",
                        style=MaterialTheme.typography.bodySmall)
                    OutlinedTextField(workerQuery,{workerQuery=it.take(100)},singleLine=true,
                        label={Text("Buscar trabajador")},modifier=Modifier.fillMaxWidth())
                    Box{
                        OutlinedButton(onClick={workerMenu=true},modifier=Modifier.fillMaxWidth()){
                            Text(workerId?.let{id->people.firstOrNull{it.id==id}?.fullName?:id}?:"Todo el equipo")
                        }
                        DropdownMenu(expanded=workerMenu,onDismissRequest={workerMenu=false}){
                            DropdownMenuItem(text={Text("Todo el equipo")},onClick={workerId=null;workerMenu=false})
                            people.filter{it.fullName.contains(workerQuery.trim(),true)}.sortedBy{it.fullName.lowercase()}.forEach{p->
                                DropdownMenuItem(text={Text(p.fullName)},onClick={workerId=p.id;workerMenu=false})
                            }
                        }
                    }
                    if(workerId!=null||workerQuery.isNotBlank())TextButton(onClick={workerId=null;workerQuery=""}){Text("Limpiar filtro")}
                }
            }
        }
        item {
            Card {
                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text("3. Indicadores del período",modifier=Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                        TextButton(enabled=selection!=null&&!previewWorking,onClick={refresh++}){Text("Actualizar")}
                    }
                    val data=currentPreview
                    if(previewWorking) Text("Calculando indicadores…")
                    else if(data==null) Text("Sin vista previa disponible.")
                    else {
                        val counts=data.counts
                        ReportRate("Uniformidad · conformidad inicial",data.uniformRate,
                            "${data.ranking.sumOf{it.ok}} conformes de ${data.ranking.sumOf{it.total}} resultados válidos")
                        Text("Inspecciones finalizadas: ${counts.uniformsFinalized} · Observadas inicialmente: ${counts.uniformsObserved}",
                            style=MaterialTheme.typography.bodySmall)
                        ReportRate("Briefings · comunicación",
                            if(data.briefing.registered==0)null else data.briefing.communicated.toDouble()/data.briefing.registered,
                            "${data.briefing.communicated} de ${data.briefing.registered} registros · ${counts.briefingPendingInformation} por informar")
                        ReportRate("Briefings · asistencia presencial",
                            if(data.briefing.registered==0)null else data.briefing.attended.toDouble()/data.briefing.registered,
                            "${data.briefing.attended} asistencias · ${data.briefing.missed} faltas confirmadas")
                        ReportRate("Funciones · cumplimiento",counts.dutiesPercent?.let{it/100.0},
                            "${counts.dutiesOk} cumplen · ${counts.dutiesBad} no cumplen · ${counts.dutiesPending} pendientes")
                        Text("Funciones asignadas: ${counts.dutiesAssigned} · Evaluadas: ${counts.dutiesEvaluated}",
                            style=MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            BriefingMetricTile(counts.incidentsRegistered,"Incidentes","neutral",Modifier.weight(1f))
                            BriefingMetricTile(counts.incidentsOpen,"Abiertos","warning",Modifier.weight(1f))
                        }
                        Text("Entregas: ${counts.deliveriesRegistered} · Unidades no anuladas: ${counts.deliveryUnits}",
                            style=MaterialTheme.typography.bodySmall)
                    }
                    Text("Los pendientes no se contabilizan como incumplimientos. " +
                        "Las fotos no se incrustan en el Excel; sus detalles sí aparecen y " +
                        "las imágenes permanecen en la aplicación y el respaldo JSON.",
                        style=MaterialTheme.typography.bodySmall)
                }
            }
        }
        if(currentPreview!=null && !previewWorking)item{
            Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                    Text("Comparativo de uniformidad",style=MaterialTheme.typography.titleLarge)
                    Text("Resultado inicial de inspecciones finalizadas. Sin evaluación no es 0%; revisa el número de inspecciones.",
                        style=MaterialTheme.typography.bodySmall)
                    val rows=currentPreview.ranking
                    if(rows.isEmpty())Text("Sin colaboradores en la selección.")
                    (if(rankingExpanded)rows else rows.take(8)).forEach{r->
                        ReportRate(r.person.name,r.rate,"${r.ok} conformes · ${r.bad} observadas · ${r.total} revisiones"+
                            if(r.total in 1..4)" · Pocas revisiones" else "")
                    }
                    if(rows.size>8)TextButton(onClick={rankingExpanded=!rankingExpanded}){
                        Text(if(rankingExpanded)"Mostrar menos" else "Ver todos (${rows.size})")
                    }
                }
            }
        }
        item {
            Text("4. Exportar informes",style=MaterialTheme.typography.titleLarge)
            Text(selection?.subtitle?:"Selecciona un período válido",style=MaterialTheme.typography.bodySmall)
            Text("El Excel se genera con los registros guardados al momento de exportar.",style=MaterialTheme.typography.bodySmall)
            Button(onClick={
                if(selection!=null) {
                    pendingExport=encodeReportSelection(selection)
                    picker.launch(selection.fileName())
                }
            },enabled=selection!=null&&!previewWorking&&!exporting&&pendingExport==null,
                modifier=Modifier.fillMaxWidth()) {
                Text(if(exporting)"Creando Excel…" else "Guardar reporte general (.xlsx)")
            }
            if(onRanking!=null)OutlinedButton(onClick=onRanking,enabled=!exporting&&pendingExport==null,modifier=Modifier.fillMaxWidth()){
                Text("Generar ranking de uniformidad (Excel)")
            }
            Text("El ranking especializado tiene sus propios filtros. El Excel general utiliza el período y trabajador elegidos aquí.",
                style=MaterialTheme.typography.bodySmall)
            savedUriText?.let{value->
                val uri=Uri.parse(value)
                OutlinedButton(onClick={
                    try{
                        val intent=Intent(Intent.ACTION_SEND).apply{
                            type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                            putExtra(Intent.EXTRA_STREAM,uri)
                            clipData=ClipData.newUri(context.contentResolver,"Reporte Las Flores",uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent,"Compartir reporte"))
                    }catch(e:Exception){message="Error al compartir: "+ErrorReportText.compact(e.message.orEmpty())}
                },modifier=Modifier.fillMaxWidth()){Text("Compartir último Excel")}
                Text("Archivo guardado: "+savedLabel,style=MaterialTheme.typography.bodySmall)
            }
            Text(if (ErrorReportText.isError(message)) ErrorReportText.compact(message) else message,modifier=Modifier.padding(top=8.dp),
                color=if(message.startsWith("Error")||message.startsWith("No se"))
                    MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ReportRate(label:String,rate:Double?,detail:String){
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Text(label,modifier=Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
            Text(rate?.let{String.format(java.util.Locale.US,"%.1f%%",it*100)}?:"Sin datos",
                style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
        }
        if(rate!=null)LinearProgressIndicator(progress={rate.toFloat().coerceIn(0f,1f)},
            modifier=Modifier.fillMaxWidth().height(7.dp))
        Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
