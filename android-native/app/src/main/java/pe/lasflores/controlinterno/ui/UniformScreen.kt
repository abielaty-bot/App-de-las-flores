package pe.lasflores.controlinterno.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import pe.lasflores.controlinterno.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pe.lasflores.controlinterno.data.StaffEntity
import pe.lasflores.controlinterno.data.UniformAnswerEntity
import pe.lasflores.controlinterno.data.UniformInspectionEntity
import pe.lasflores.controlinterno.domain.UniformDaySnapshot
import pe.lasflores.controlinterno.domain.StaffScheduleRules
import pe.lasflores.controlinterno.domain.UniformRequirement
import pe.lasflores.controlinterno.domain.UniformRules
import pe.lasflores.controlinterno.domain.UniformRoleRules
import pe.lasflores.controlinterno.domain.STAFF_ROLES

/** Filtros de presentación: no modifican el resultado ni el estado del trabajador. */
internal fun matchesUniformRosterFilter(
    filter: String, scheduled: Boolean, workflow: String?, initialResult: String?, noReview: Boolean
): Boolean = when (filter) {
    "pending" -> scheduled && !noReview && workflow != "FINALIZED"
    "observed" -> workflow == "FINALIZED" && initialResult == UniformRules.OBSERVADO
    "ok" -> workflow == "FINALIZED" && initialResult == UniformRules.CONFORME
    "not_scheduled" -> !scheduled
    else -> true
}

/** Recorre los pendientes visibles incluso cuando la lista se reordena tras finalizar. */
internal data class UniformNavigationCandidate(val id:String,val canOpen:Boolean,val pending:Boolean)
internal fun nextUniformWorker(currentId:String, candidates:List<UniformNavigationCandidate>):String? {
    val index=candidates.indexOfFirst{it.id==currentId}
    val ordered=if(index<0)candidates else candidates.drop(index+1)+candidates.take(index)
    return ordered.firstOrNull{it.id!=currentId && it.canOpen && it.pending}?.id
        ?: candidates.drop(if(index<0)0 else index+1).firstOrNull{it.id!=currentId && it.canOpen}?.id
}
/** Mantiene abierta una revisión recién cerrada aunque deje de coincidir con Pendientes. */
internal fun keepFinalizedReviewOpen(filter:String,expandedId:String,id:String,scheduled:Boolean,workflow:String?,noReview:Boolean):Boolean =
    filter=="pending" && expandedId==id && scheduled && workflow=="FINALIZED" && !noReview

private data class WorkerInspection(val staff:StaffEntity,val inspection:UniformInspectionEntity?,
    val requirements:List<UniformRequirement>,val answers:Map<String,UniformAnswerEntity>,
    val status:String,val scheduled:Boolean,val scheduleStatus:String) {
    val canOpen get()=scheduled || inspection!=null
    val applicableCount get()=requirements.count{it.applicable && answers[it.id]?.status!=UniformRules.NA}
    fun validAnswer(req:UniformRequirement):Boolean { val a=answers[req.id]; return UniformRules.evaluated(a?.status) && (a?.status!=UniformRules.OK || req.minQty==0 || (a.quantity?:0)>=req.minQty) }
    val reviewed get()=requirements.count{it.applicable && validAnswer(it)}
    val exempt get()=requirements.count{!it.applicable || answers[it.id]?.status==UniformRules.NA}
    val quickCount get()=UniformRules.quickConformingIds(requirements,answers.keys).size
    val ok get()=requirements.count{it.applicable && answers[it.id]?.status==UniformRules.OK && validAnswer(it)}
    val bad get()=requirements.count{it.applicable && answers[it.id]?.status==UniformRules.BAD}
    val profile get()=inspection?.uniformProfileSnapshot?:staff.uniformProfile
    val complete get()=reviewed==applicableCount && applicableCount>0
    val pending get()=inspection?.workflow!="FINALIZED"
}

@Composable
fun UniformInspectionScreen(people: List<StaffEntity>, vm: UniformViewModel, staffVm: StaffViewModel,
    onOpenHistory:(String)->Unit = {}) {
    val dateIso by vm.dateIso.collectAsState()
    val snapshot by vm.day.collectAsState()
    val saved by vm.saveStatus.collectAsState()
    val validSnapshot = if (snapshot.dateIso == dateIso) snapshot else UniformDaySnapshot(dateIso)
    val catalog by vm.catalog.collectAsState()
    val isNoReview = validSnapshot.activity?.status == "NO_REALIZADA"
    var expandedId by rememberSaveable(dateIso) { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("all") }
    var roleFilter by rememberSaveable { mutableStateOf("all") }
    var hideExempt by rememberSaveable { mutableStateOf(false) }
    var roleMenu by remember { mutableStateOf(false) }
    var advancedMenu by remember { mutableStateOf(false) }
    var deletingInspection by remember(dateIso) { mutableStateOf<UniformInspectionEntity?>(null) }
    var dialog by remember(dateIso) { mutableStateOf("") }
    var dialogStaff by remember(dateIso) { mutableStateOf("") }
    var dialogRequirement by remember(dateIso) { mutableStateOf("") }
    var verifier by rememberSaveable { mutableStateOf("") }
    var requiredQty by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    var supplementValue by rememberSaveable { mutableStateOf(UniformRules.OK) }
    val vacations by staffVm.vacations.collectAsState()
    val overrides by staffVm.overrides.collectAsState()
    val busy=saved=="Guardando…" || snapshot.dateIso!=dateIso
    val rows=remember(people,dateIso,vacations,overrides,validSnapshot,catalog,isNoReview){people.mapNotNull{staff->
        val inspection=validSnapshot.inspectionFor(staff.id)
        val scheduleStatus=StaffScheduleRules.status(staff,dateIso,vacations,overrides)
        val scheduled=StaffScheduleRules.isScheduled(scheduleStatus)
        if(!staff.isActive && inspection==null)return@mapNotNull null
        val requirements=if(inspection!=null)validSnapshot.requirementsFor(inspection.id)
            else if(!scheduled) emptyList()
            else catalog.filter{it.appliesTo(staff.role)}.map{
                UniformRequirement(it.id,it.label,it.category,it.minQty,it.appliesToProfile(staff.uniformProfile))
            }
        val answers=if(inspection==null)emptyMap() else validSnapshot.answers.filter{it.inspectionId==inspection.id}.associateBy{it.requirementId}
        val status=inspection?.let(validSnapshot::statusFor) ?: when {
            !scheduled -> StaffScheduleRules.label(scheduleStatus)
            isNoReview -> "Jornada sin revisión"
            else -> "Sin revisar"
        }
        WorkerInspection(staff,inspection,requirements,answers,status,scheduled,scheduleStatus)
    }}
    val coverage=remember(dateIso,people,vacations,overrides,validSnapshot.inspections) {
        UniformTodayCoverage.calculate(dateIso,people,vacations,overrides,validSnapshot.inspections)
    }
    val searched=rows.filter{row->
        (roleFilter=="all"||(row.inspection?.roleSnapshot?:row.staff.role)==roleFilter) &&
            row.staff.fullName.contains(query.trim(),true)
    }
    fun matches(row:WorkerInspection,code:String)=matchesUniformRosterFilter(
        code,row.scheduled,row.inspection?.workflow,row.inspection?.initialResult,isNoReview)
    val visible=searched.filter{matches(it,filter)}.sortedBy{row->
        when {
            row.scheduled && row.pending -> 0
            row.scheduled -> 1
            row.inspection!=null -> 2
            else -> 3
        }
    }
    val kept=searched.firstOrNull{row->
        keepFinalizedReviewOpen(filter,expandedId,row.staff.id,row.scheduled,row.inspection?.workflow,isNoReview)
    }
    val displayRows=if(kept!=null&&visible.none{it.staff.id==kept.staff.id})visible+kept else visible
    val listState=rememberLazyListState()
    val scope=rememberCoroutineScope()
    fun selectNext(row:WorkerInspection){
        val nextId=nextUniformWorker(row.staff.id,visible.map{
            UniformNavigationCandidate(it.staff.id,it.canOpen,it.scheduled&&it.pending)
        })
        expandedId=nextId.orEmpty()
        val index=visible.indexOfFirst{it.staff.id==nextId}
        if(index>=0)scope.launch{listState.animateScrollToItem(index+1)}
    }
    val showChecklist:@Composable (WorkerInspection)->Unit = { row ->
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        UniformChecklist(row,hideExempt,busy||isNoReview,
            onAnswer={req,value->
                dialogStaff=row.staff.id;dialogRequirement=req.id
                when {
                    value==UniformRules.NA && row.answers[req.id]?.status!=UniformRules.NA -> {reason="";dialog="NA"}
                    value==UniformRules.OK && req.minQty>0 -> {requiredQty=row.answers[req.id]?.quantity?.toString().orEmpty();dialog="QUANTITY"}
                    else -> vm.choose(row.staff.id,req.id,value,
                        if(value==UniformRules.OK && req.minQty>0)row.answers[req.id]?.quantity else null)
                }
            },
            onCorrect={req->dialogStaff=row.staff.id;dialogRequirement=req.id;verifier="";reason="";dialog="CORRECT"},
            onRectify={req->dialogStaff=row.staff.id;dialogRequirement=req.id;verifier="";reason="";dialog="RECTIFY"},
            onMarkRemaining={dialogStaff=row.staff.id;dialog="QUICK"},
            onFinalize={dialogStaff=row.staff.id;dialog="FINALIZE"},
            onNext={selectNext(row)},onClose={expandedId=""},onDelete={deletingInspection=row.inspection},
            onHistory={onOpenHistory(row.staff.id)})
        if(row.inspection?.workflow=="FINALIZED" && dateIso==java.time.LocalDate.now().toString()){
            val original=row.requirements.filter{it.applicable}.map{it.id}.toSet()
            val additional=catalog.filter{it.appliesTo(row.staff.role)&&it.appliesToProfile(row.staff.uniformProfile)&&it.id !in original}
            if(additional.isNotEmpty()) Card(Modifier.fillMaxWidth()){
                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("Revisión complementaria",fontWeight=FontWeight.Bold)
                    Text("Nuevos requisitos del catálogo. No modifican el resultado inicial.",style=MaterialTheme.typography.bodySmall)
                    additional.forEach{item->
                        val last=validSnapshot.events.filter{it.inspectionId==row.inspection.id&&it.requirementId==item.id&&it.action=="REVISION_COMPLEMENTARIA"}.maxByOrNull{it.atMillis}
                        Text(item.label,fontWeight=FontWeight.SemiBold)
                        Text(when(last?.toStatus){UniformRules.OK->"Cumple";UniformRules.BAD->"No cumple";UniformRules.NA->"No aplica";else->"Pendiente"},style=MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            listOf(UniformRules.OK to "Sí",UniformRules.BAD to "No",UniformRules.NA to "No aplica").forEach{(value,label)->
                                FilterChip(selected=last?.toStatus==value,enabled=!busy,onClick={
                                    dialogStaff=row.staff.id;dialogRequirement=item.id;supplementValue=value;requiredQty="";reason="";dialog="SUPPLEMENT"
                                },label={Text(label)})
                            }
                        }
                    }
                }
            }
        }
        }
    }
    val controls:@Composable ()->Unit = {
        Column(verticalArrangement=Arrangement.spacedBy(9.dp)){
            Text("Revisión diaria",style=MaterialTheme.typography.titleLarge)
            DayControls(dateIso,{vm.changeDay(-1)},{vm.changeDay(1)},vm::today,vm::setDate)
            UniformDayOverview(coverage,isNoReview,snapshot.dateIso!=dateIso)
            if(isNoReview){
                Text("Jornada sin revisión · "+validSnapshot.activity?.reason.orEmpty(),
                    style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick=vm::reopenDay,enabled=!busy){Text("Reabrir jornada")}
            }
            if(saved=="Guardando…" || ErrorReportText.isError(saved)){
                Text(if(ErrorReportText.isError(saved))ErrorReportText.compact(saved) else saved,
                    color=if(ErrorReportText.isError(saved))MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    style=MaterialTheme.typography.labelSmall)
            }
            OutlinedTextField(value=query,onValueChange={query=it.take(100)},singleLine=true,
                label={Text("Buscar colaborador")},modifier=Modifier.fillMaxWidth())
            LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                items(listOf("all" to "Todos","pending" to "Pendientes","observed" to "Observados",
                    "ok" to "Conformes","not_scheduled" to "No programados")){(code,label)->
                    FilterChip(selected=filter==code,onClick={if(filter!=code)expandedId="";filter=code},
                        label={Text("$label · ${searched.count{matches(it,code)}}")})
                }
            }
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(6.dp)){
                Box(Modifier.weight(1f)){
                    OutlinedButton(onClick={roleMenu=true},modifier=Modifier.fillMaxWidth()){
                        Text(if(roleFilter=="all")"Todos los puestos" else UniformRoleRules.label(roleFilter),
                            maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded=roleMenu,onDismissRequest={roleMenu=false}){
                        (listOf("all" to "Todos los puestos")+STAFF_ROLES.map{it to UniformRoleRules.label(it)}).forEach{(code,label)->
                            DropdownMenuItem(text={Text(label)},onClick={
                                roleFilter=code;expandedId="";roleMenu=false
                            })
                        }
                    }
                }
                Box {
                    OutlinedButton(onClick={advancedMenu=true}){Text("Opciones")}
                    DropdownMenu(expanded=advancedMenu,onDismissRequest={advancedMenu=false}){
                        DropdownMenuItem(text={Text(if(hideExempt)"Mostrar No aplica" else "Ocultar No aplica")},
                            onClick={hideExempt=!hideExempt;advancedMenu=false})
                        if(!isNoReview && validSnapshot.inspections.isEmpty()){
                            DropdownMenuItem(text={Text("No se realizó revisión")},enabled=!busy,
                                onClick={advancedMenu=false;reason="";dialog="NO_REVIEW"})
                        }
                    }
                }
            }
            if(kept!=null)Text("Revisión finalizada abierta · No cuenta como pendiente.",style=MaterialTheme.typography.labelSmall)
            if(hideExempt)Text("Requisitos No aplica ocultos",style=MaterialTheme.typography.labelSmall)
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("Colaboradores · ${visible.size}",modifier=Modifier.weight(1f),
                    style=MaterialTheme.typography.titleMedium)
                if(query.isNotBlank()||roleFilter!="all"||filter!="all"){
                    TextButton(onClick={query="";roleFilter="all";filter="all";expandedId=""}){Text("Limpiar filtros")}
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()){
        val split=maxWidth>=820.dp && maxWidth>maxHeight
        if(split){
            Row(Modifier.fillMaxSize().padding(12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                LazyColumn(Modifier.width(310.dp),state=listState,verticalArrangement=Arrangement.spacedBy(8.dp)){
                    item{controls()}
                    items(displayRows,key={it.staff.id}){row->
                        WorkerSummary(row,expandedId==row.staff.id,!isNoReview&&row.canOpen){expandedId=if(expandedId==row.staff.id)"" else row.staff.id}
                    }
                    if(displayRows.isEmpty())item{Text("No hay colaboradores con estos filtros.",color=MaterialTheme.colorScheme.onSurfaceVariant)}
                }
                val selected=displayRows.firstOrNull{it.staff.id==expandedId}
                LazyColumn(Modifier.weight(1f).fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    if(selected!=null && selected.canOpen && !isNoReview)item{showChecklist(selected)}
                    else item{Text("Selecciona un trabajador.")}
                }
            }
        }else{
            LazyColumn(Modifier.fillMaxSize(),state=listState,contentPadding=PaddingValues(12.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp)){
                item{controls()}
                items(displayRows,key={it.staff.id}){row->
                    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                        WorkerSummary(row,expandedId==row.staff.id,!isNoReview&&row.canOpen){
                            expandedId=if(expandedId==row.staff.id)"" else row.staff.id
                        }
                        if(expandedId==row.staff.id && row.canOpen && !isNoReview)showChecklist(row)
                    }
                }
                if(displayRows.isEmpty())item{Text("No hay colaboradores con estos filtros.",color=MaterialTheme.colorScheme.onSurfaceVariant)}
            }
        }
    }
    deletingInspection?.let{record->
        UniformDeleteDialog(record,people.firstOrNull{it.id==record.staffId}?.fullName?:record.staffId,
            onDismiss={deletingInspection=null},
            onConfirm={vm.deleteMistakenInspection(record);deletingInspection=null;expandedId=""})
    }
    if (dialog.isNotEmpty()) {
        val action = dialog
        AlertDialog(onDismissRequest = { dialog = "" },
            title = { Text(when(action) {
                "SUPPLEMENT" -> "Revisión complementaria"
                "NO_REVIEW" -> "No se realizó revisión"
                "QUANTITY" -> "¿Cuántos implementos tiene?" 
                "QUICK" -> "Confirmar inspección rápida" 
                "FINALIZE" -> "Finalizar inspección"
                "CORRECT" -> "Verificar corrección"
                "NA" -> "Justificar No aplica"
                else -> "Rectificar error de marcación"
            }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when(action) {
                        "SUPPLEMENT" -> Text("Se registra por separado; no cambia la inspección original.")
                        "NO_REVIEW" -> Text("No podrás declararlo si ya existen inspecciones iniciadas.")
                        "QUANTITY" -> Text("Selecciona la cantidad que acabas de comprobar. Si tiene 0, se registrará No cumple; no se asumirá el mínimo.") 
                        "QUICK" -> Text("Marcará como conformes únicamente los requisitos pendientes sin cantidad mínima del trabajador seleccionado. No modifica faltas, excepciones ni cantidades ya registradas y no finaliza la inspección.")
                        "FINALIZE" -> Text("Se guardará el resultado inicial. Después no podrás desmarcar las faltas sin dejar constancia.")
                        "CORRECT" -> Text("El trabajador solucionó una falta real. El resultado inicial continuará siendo Observado.")
                        "RECTIFY" -> Text("El requisito estaba mal marcado. Esta rectificación conservará un evento de auditoría.")
                        "NA" -> Text("Este requisito normalmente corresponde. Indica por qué no aplica en esta inspección. Quedará en auditoría y no contará como cumplimiento.")
                    }
                    if (action == "QUANTITY" || (action=="SUPPLEMENT" && supplementValue==UniformRules.OK && (catalog.firstOrNull{it.id==dialogRequirement}?.minQty?:0)>0)) {
                        val requirement=rows.firstOrNull{it.staff.id==dialogStaff}
                            ?.requirements?.firstOrNull{it.id==dialogRequirement}
                        val minimum=requirement?.minQty?:catalog.firstOrNull{it.id==dialogRequirement}?.minQty?:0
                        val selected=requiredQty.toIntOrNull()
                        Text("Mínimo requerido: "+minimum,style=MaterialTheme.typography.bodyMedium)
                        FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),
                            verticalArrangement=Arrangement.spacedBy(4.dp)){
                            val options=(0..5).toList()+listOf(minimum).filter{it>5}
                            options.distinct().forEach{n->
                                FilterChip(selected=selected==n,onClick={requiredQty=n.toString()},
                                    label={Text(if(n==0)"0 · Ninguno" else n.toString())})
                            }
                        }
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(12.dp)){
                            OutlinedButton(enabled=selected!=null&&selected>0,
                                onClick={requiredQty=((selected?:1)-1).toString()}){Text("−")}
                            Text(if(selected==null)"Sin seleccionar" else "${selected} unidad(es)",
                                modifier=Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                            OutlinedButton(enabled=(selected?:0)<100,
                                onClick={requiredQty=((selected?:0)+1).toString()}){Text("+")}
                        }
                        if(selected!=null){
                            val complies=selected>=minimum
                            Text(if(complies)"Cumple la cantidad mínima." else "No cumple la cantidad mínima.",
                                color=semanticForeground(if(complies)"success" else "danger"),
                                style=MaterialTheme.typography.bodySmall)
                        }
                        Text("Sin teclado: toca un número o ajusta con − / +.",
                            style=MaterialTheme.typography.labelSmall)
                    }
                    if (action == "CORRECT" || action == "RECTIFY") {
                        OutlinedTextField(value = verifier, onValueChange = { verifier = it.take(90) },
                            label = { Text("Verificado por") }, singleLine = true)
                    }
                    if (action == "NO_REVIEW" || action == "RECTIFY" || action=="NA" || (action=="SUPPLEMENT" && supplementValue==UniformRules.NA)) {
                        OutlinedTextField(value = reason, onValueChange = { reason = it.take(250) },
                            label = { Text("Motivo") }, minLines = 2)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    when(action) {
                        "SUPPLEMENT" -> vm.supplement(dialogStaff,dialogRequirement,supplementValue,requiredQty.toIntOrNull(),reason)
                        "NO_REVIEW" -> vm.markNotPerformed(reason)
                        "QUANTITY" -> {
                            val quantity=requiredQty.toInt()
                            val min=rows.first{it.staff.id==dialogStaff}
                                .requirements.first{it.id==dialogRequirement}.minQty
                            vm.choose(dialogStaff,dialogRequirement,
                                UniformRules.quantityStatus(quantity,min),quantity,force=true)
                        }
                        "QUICK" -> vm.markPendingConforming(dialogStaff)
                        "FINALIZE" -> vm.finalize(dialogStaff)
                        "CORRECT" -> vm.correct(dialogStaff, dialogRequirement, verifier)
                        "RECTIFY" -> vm.rectify(dialogStaff, dialogRequirement, verifier, reason)
                        "NA" -> vm.choose(dialogStaff,dialogRequirement,UniformRules.NA,exemptionReason=reason)
                    }
                    dialog = ""
                }, enabled = when(action) {
                    "SUPPLEMENT" -> when(supplementValue){UniformRules.NA->reason.trim().length>=5;UniformRules.OK->(catalog.firstOrNull{it.id==dialogRequirement}?.minQty?:0).let{it==0||(requiredQty.toIntOrNull()?:0) in it..100};else->true}
                    "NO_REVIEW" -> reason.trim().length >= 3
                    "QUANTITY" -> (requiredQty.toIntOrNull() ?: -1) in 0..100
                    "QUICK" -> rows.firstOrNull{it.staff.id==dialogStaff}?.let{
                        it.scheduled&&it.pending&&it.quickCount>0
                    }==true
                    "CORRECT" -> verifier.trim().length >= 2
                    "RECTIFY" -> verifier.trim().length >= 2 && reason.trim().length >= 5
                    "NA" -> reason.trim().length >= 5
                    else -> true
                }) { Text("Confirmar") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancelar") } }
        )
    }
}


@Composable
private fun statusColor(status:String?):Color = semanticForeground(when(status){
    "Conforme","Cumple"->"success"
    "Observado","No cumple"->"danger"
    "Corregido","Rectificado"->"corrected"
    "Corrección parcial"->"warning"
    else->"neutral"
})

@Composable
private fun UniformDayOverview(coverage:UniformTodayCoverage,noReview:Boolean,loading:Boolean){
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=LasFloresPalette.Forest)){
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Avance del personal programado",color=LasFloresPalette.BrandSoftText,
                style=MaterialTheme.typography.labelLarge)
            Text(when{
                loading -> "Cargando fecha…"
                noReview -> "Jornada sin revisión"
                coverage.percent==null -> "Sin personal programado"
                else -> "${coverage.percent}% revisado"
            },color=LasFloresPalette.NightChampagne,style=MaterialTheme.typography.headlineMedium)
            if(!loading&&!noReview&&coverage.scheduled>0){
                LinearProgressIndicator(progress={coverage.progress},modifier=Modifier.fillMaxWidth().height(6.dp),
                    color=LasFloresPalette.Champagne,trackColor=LasFloresPalette.DrawerSelectedDark)
                Text("${coverage.reviewed} de ${coverage.scheduled} finalizadas",
                    color=Color.White,style=MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    listOf(coverage.conforming to "Conformes",coverage.observed to "Observados",
                        coverage.pending to "Pendientes").forEach{(value,label)->
                        Column(Modifier.weight(1f)){
                            Text(value.toString(),color=Color.White,style=MaterialTheme.typography.titleLarge)
                            Text(label,color=LasFloresPalette.BrandSoftText,style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            Text(if(noReview)"No genera incumplimientos." else "Pendiente no significa incumplimiento.",
                color=LasFloresPalette.BrandSoftText,style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun WorkerSummary(row:WorkerInspection,selected:Boolean,enabled:Boolean,onSelect:()->Unit){
    val shape=RoundedCornerShape(14.dp)
    val kind=when(row.status){
        "Conforme"->"success"
        "Observado"->"danger"
        "Corregido","Rectificado"->"corrected"
        "Corrección parcial","Sin revisar","En revisión"->"warning"
        else->"neutral"
    }
    val initials=row.staff.fullName.trim().split(Regex("\\s+")).filter{it.isNotEmpty()}
        .take(2).map{it.first().uppercaseChar()}.joinToString("")
    Card(onClick=onSelect,enabled=enabled,
        modifier=Modifier.fillMaxWidth().then(if(selected)Modifier.border(1.5.dp,MaterialTheme.colorScheme.primary,shape)else Modifier),
        shape=shape,colors=CardDefaults.cardColors(
            containerColor=if(selected)MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
            disabledContainerColor=MaterialTheme.colorScheme.surface,
            disabledContentColor=MaterialTheme.colorScheme.onSurface)){
        Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(9.dp)){
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer,RoundedCornerShape(20.dp)),
                contentAlignment=Alignment.Center){
                Text(initials,style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text(row.staff.fullName,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                Text(UniformRoleRules.label(row.inspection?.roleSnapshot?:row.staff.role)+
                    (if(row.staff.category>0)" · Cat. "+row.staff.category else ""),
                    style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(row.canOpen){
                    Text("${row.reviewed}/${row.applicableCount} requisitos revisados"+
                        (if(row.exempt>0)" · ${row.exempt} no aplica" else ""),style=MaterialTheme.typography.labelSmall)
                }
                if(!row.scheduled && row.inspection!=null)Text("Registro existente · "+StaffScheduleRules.label(row.scheduleStatus),
                    style=MaterialTheme.typography.labelSmall)
                Box(Modifier.background(semanticBackground(kind),RoundedCornerShape(8.dp)).padding(horizontal=7.dp,vertical=3.dp)){
                    Text(row.status,color=semanticForeground(kind),style=MaterialTheme.typography.labelMedium)
                }
            }
            if(enabled)Text(if(selected)"−" else "›",style=MaterialTheme.typography.headlineSmall,
                color=MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UniformChecklist(row:WorkerInspection,hideExempt:Boolean,busy:Boolean,
    onAnswer:(UniformRequirement,String)->Unit,onCorrect:(UniformRequirement)->Unit,
    onRectify:(UniformRequirement)->Unit,onMarkRemaining:()->Unit,
    onFinalize:()->Unit,onNext:()->Unit,onClose:()->Unit,onDelete:()->Unit,onHistory:()->Unit){
    val finalized=row.inspection?.workflow=="FINALIZED"
    val remaining=(row.applicableCount-row.reviewed).coerceAtLeast(0)
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text(row.staff.fullName,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                    Text((row.inspection?.roleSnapshot?:row.staff.role)+" · "+row.status,style=MaterialTheme.typography.bodySmall)
                    Text("Perfil: "+StaffScheduleRules.profileLabel(row.profile),style=MaterialTheme.typography.labelMedium,
                        color=MaterialTheme.colorScheme.tertiary)
                }
                TextButton(onClick=onClose){Text("Cerrar")}
            }
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer,RoundedCornerShape(14.dp)).padding(12.dp)){
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(if(finalized)"Inspección finalizada" else "Avance de evaluación",
                        style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("${row.reviewed} de ${row.applicableCount} requisitos evaluados",
                        style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.onPrimaryContainer)
                    if(row.applicableCount>0) LinearProgressIndicator(
                        progress={ (row.reviewed.toFloat()/row.applicableCount).coerceIn(0f,1f) },
                        modifier=Modifier.fillMaxWidth().height(6.dp))
                    Text(if(row.applicableCount==0)"Sin requisitos evaluables" else if(finalized)
                        "Resultado inicial: "+(row.inspection?.initialResult?:"Sin resultado")
                        else if(row.complete)"Lista para finalizar" else "$remaining requisitos pendientes",
                        style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                listOf(Triple(row.ok,"Cumplen","success"),Triple(row.bad,"No cumplen","danger"),
                    Triple(row.exempt,"No aplica","neutral")).forEach{(count,label,kind)->
                    Column(Modifier.weight(1f).background(semanticBackground(kind),RoundedCornerShape(10.dp)).padding(8.dp)){
                        Text(count.toString(),style=MaterialTheme.typography.titleLarge,color=semanticForeground(kind))
                        Text(label,style=MaterialTheme.typography.labelSmall,color=semanticForeground(kind))
                    }
                }
            }
            Text(if(row.reviewed>0)"Cumplimiento evaluado: "+(100*row.ok/row.reviewed)+"%" else "Sin evaluaciones",
                style=MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick=onHistory,enabled=!busy,modifier=Modifier.fillMaxWidth()){
                Text("Ver historial del colaborador")
            }
            if(row.profile=="SIN_DEFINIR")Text("Selecciona el perfil en Personal. Las revisiones finalizadas conservan su configuración original.",
                style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.tertiary)
            HorizontalDivider()
            if(!finalized && row.scheduled && row.quickCount>0){
                OutlinedButton(onClick=onMarkRemaining,enabled=!busy,
                    modifier=Modifier.fillMaxWidth()){
                    Text("Marcar "+row.quickCount+" pendientes como conformes")
                }
                Text("Solo requisitos revisados sin cantidad mínima. Se conservan los No y No aplica; los implementos con cantidad se cuentan aparte.",
                    style=MaterialTheme.typography.bodySmall)
            }
            row.requirements.filter{!hideExempt || (it.applicable && row.answers[it.id]?.status!=UniformRules.NA)}
                .groupBy{it.group}.forEach{(group,requirements)->
                    Row(Modifier.fillMaxWidth().padding(top=8.dp),verticalAlignment=Alignment.CenterVertically){
                        Text(group.ifBlank{"Otros requisitos"},modifier=Modifier.weight(1f),
                            style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
                        Text(requirements.size.toString(),style=MaterialTheme.typography.labelMedium,
                            color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    requirements.forEach{req->
                        RequirementBox(req,row.answers[req.id],finalized,busy||(!row.scheduled&&!finalized),
                            onAnswer={onAnswer(req,it)},onCorrect={onCorrect(req)},onRectify={onRectify(req)})
                    }
                }
            if(row.requirements.isEmpty())Text("No hay requisitos configurados para este puesto.")
            if(hideExempt && row.exempt>0)Text(row.exempt.toString()+" requisitos No aplica ocultos.",style=MaterialTheme.typography.bodySmall)
            if(row.inspection?.workflow=="DRAFT"){
                Button(onClick=onFinalize,enabled=row.complete&&!busy&&row.scheduled,modifier=Modifier.fillMaxWidth()){
                    Text(if(row.complete)"Finalizar revisión" else if(row.applicableCount==0)"Sin requisitos evaluables" else "Faltan "+(row.applicableCount-row.reviewed)+" requisitos")
                }
            }
            Text("No aplica no es cumplimiento ni incumplimiento. Los requisitos automáticos y las excepciones quedan separados del resultado.",style=MaterialTheme.typography.bodySmall)
            if(finalized)Text("Resultado inicial cerrado; se conserva al corregir o rectificar.",style=MaterialTheme.typography.bodySmall)
            else Text("Toca otra vez para desmarcar. En requisitos con cantidad usa Contar, sin teclado. Guardado automático.",
                style=MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick=onNext,enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Siguiente trabajador")}
            if(row.inspection!=null)TextButton(onClick=onDelete,enabled=!busy,modifier=Modifier.fillMaxWidth()){
                Text("Eliminar revisión errónea",color=MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RequirementBox(requirement:UniformRequirement,answer:UniformAnswerEntity?,
    finalized:Boolean,busy:Boolean,onAnswer:(String)->Unit,onCorrect:()->Unit,onRectify:()->Unit){
    val auto=!requirement.applicable
    val status=when{
        auto || answer?.status==UniformRules.NA -> "No aplica"
        answer==null -> "Sin revisar"
        answer.status==UniformRules.OK && !finalized && requirement.minQty>0 && (answer.quantity?:0)<requirement.minQty -> "Cantidad pendiente · desmarca y vuelve a evaluar"
        answer.status==UniformRules.OK -> "Cumple"
        answer.correctedAtMillis!=null -> "Corregido"
        else -> "No cumple"
    }
    val category=when(status){"Cumple"->"success";"No cumple"->"danger";"Corregido"->"corrected";"No aplica"->"neutral";else->"warning"}
    Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(10.dp),
        colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)){
        Column(Modifier.padding(horizontal=12.dp,vertical=9.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
            val details:@Composable ()->Unit={
                Text(requirement.label,style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.SemiBold)
                Text((if(requirement.minQty>0)"Mínimo: "+requirement.minQty+
                    (answer?.quantity?.let{" · Encontrados: "+it}?: "")+" · " else "")+
                    (if(auto)"No aplica al perfil · revisa la configuración del requisito" else status),
                    style=MaterialTheme.typography.bodySmall,color=semanticForeground(category))
            }
            val buttons:@Composable ()->Unit={
                if(auto){
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        FilterChip(selected=false,onClick={},enabled=false,label={Text("Sí")})
                        FilterChip(selected=false,onClick={},enabled=false,label={Text("No")})
                        FilterChip(selected=true,onClick={},enabled=false,label={Text("✓ No aplica")})
                    }
                }else if(requirement.minQty>0 && !finalized){
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        FilterChip(selected=answer?.quantity!=null,onClick={onAnswer(UniformRules.OK)},
                            enabled=!busy,label={Text(answer?.quantity?.let{"Contar: "+it} ?: "Contar cantidad")})
                        if(answer?.status in setOf(UniformRules.OK,UniformRules.BAD)){
                            TextButton(enabled=!busy,onClick={onAnswer(answer!!.status)}){Text("Limpiar")}
                        }
                        FilterChip(selected=answer?.status==UniformRules.NA,onClick={onAnswer(UniformRules.NA)},
                            enabled=!busy,label={Text("No aplica")})
                    }
                }else{
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        listOf(UniformRules.OK to "Cumple",UniformRules.BAD to "No cumple",UniformRules.NA to "No aplica").forEach{(code,label)->
                            val semantic=when(code){UniformRules.OK->"success";UniformRules.BAD->"danger";else->"neutral"}
                            FilterChip(selected=answer?.status==code,onClick={onAnswer(code)},enabled=!finalized&&!busy,
                                modifier=Modifier.heightIn(min=48.dp),label={Text(label)},colors=FilterChipDefaults.filterChipColors(
                                    selectedContainerColor=semanticBackground(semantic),selectedLabelColor=semanticForeground(semantic)))
                        }
                    }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()){
                if(maxWidth>=600.dp)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    Column(Modifier.weight(1f)){details()}
                    buttons()
                }else Column(verticalArrangement=Arrangement.spacedBy(3.dp)){details();buttons()}
            }
            if(finalized && answer?.status==UniformRules.BAD && answer.correctedAtMillis==null){
                FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    OutlinedButton(onClick=onCorrect,enabled=!busy){Text("Verificar corrección")}
                    TextButton(onClick=onRectify,enabled=!busy){Text("Rectificar error")}
                }
            }else if(answer?.correctedBy!=null)Text("Verificado por "+answer.correctedBy,style=MaterialTheme.typography.labelSmall,color=semanticForeground("success"))
        }
    }
}
