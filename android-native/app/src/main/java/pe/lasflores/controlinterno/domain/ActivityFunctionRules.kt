package pe.lasflores.controlinterno.domain

import pe.lasflores.controlinterno.data.FunctionTaskEntity
import pe.lasflores.controlinterno.data.FunctionCheckEntity
import pe.lasflores.controlinterno.data.FunctionEvidenceEntity

/** Catálogo documental F001–F065. No contiene información de trabajadores.
 * Las actividades condicionales se instalan desactivadas hasta validación local.
 */
object ActivityFunctionRules {
    const val PREFIX = "phase07-"
    fun isActivity(id: String) = id.startsWith(PREFIX)
    private data class Group(val area: String, val zone: String, val labels: List<String>)
    private val groups = listOf(
        Group("Oficina I","Estrado",listOf("Lavar todas las bandejas con escobilla y Ayudín líquido.","Guardar quesos en refrigerador.","Lavar potes de ají y trasladarlos a Azafate.","Apoyar a Ventana si no tiene personal.")),
        Group("Oficina I","Entrada",listOf("Limpiar refrigeradoras y pizarra.","Limpiar y ordenar estación.","Colocar vasos pulidos y tapados.","Lavar táperes de cancha y queso.","Apoyar a zona por confirmar si no tiene personal.")),
        Group("Oficina I","Ventana",listOf("Limpiar y ordenar cartas.","Limpiar camacheros y cuentas bancarias.","Limpiar y ordenar estación.","Realizar funciones de C y levantar zona C (alcance por validar).")),
        Group("Oficina I","C",listOf("Limpiar estantes bajo lavadero y empotrado.","Limpiar y desabastecer estación previa coordinación.","Limpiar sillas de bebé.")),
        Group("Oficina I","Lavavasos",listOf("Limpiar lavadero.","Limpiar, secar y ordenar espacio inferior.","Trapear sin mezclar productos químicos.","Lavar, escurrir y guardar trapeador.","Secar canchicheros y vaciar lavadero.")),
        Group("Oficina II","Entrada",listOf("Lavar bandejas con escobilla y Ayudín líquido.","Lavar potes de ají y llevarlos a Azafate.","Lavar táperes de queso y cancha.","Dejar estación limpia y ordenada.","Dejar vasos pulidos y tapados.")),
        Group("Oficina II","Terraza",listOf("Limpiar pizarra.","Lavar olla de cancha.","Lavar táper de queso.","Dejar estación limpia y desabastecida.","Limpiar pantalla y muebles; tapar pantalla.")),
        Group("Oficina II","O1",listOf("Limpiar cartas, camacheros y cuentas bancarias.","Guardar limones en refrigeradora.","Desechar cancha y limpiar envase.","Llevar queso sobrante a Azafate.")),
        Group("Oficina II","O2",listOf("Limpiar refrigeradoras y congeladora por dentro y fuera.","Trapear y lavar trapeador según protocolo.","Limpiar y ordenar estantes.","Limpiar lavadero y ordenar parte inferior.","No dejar objetos en lavadero.")),
        Group("Funciones generales","Heladería",listOf("Dejar lavadero limpio, seco y ordenado.","Ordenar manteles.","Limpiar olla eléctrica.","Limpiar esquinas del techo con hisopo.","Trapear con implemento limpio.")),
        Group("Funciones generales","Desperdicios",listOf("Retirar residuos de heladería, terraza, pozo, OF1 y OF2.","Clasificar plásticos, vinos y cervezas artesanales en garaje.","Separar rotos de forma segura.","Separar cartón.","Cambiar bolsas cuando sea necesario.")),
        Group("Funciones generales","Manteles",listOf("Sacudir manteles.","Remojar con detergente en polvo y cambiar agua.","Barrer patio antes de tender.","Doblar y ordenar manteles en estaciones.","Registrar tandas (original: mínimo 4; validar excepciones).","Limpiar zona de lavadoras.")),
        Group("Funciones generales","Jabas y utensilios",listOf("Llevar jabas ordenadas a puerta de almacén.","Vaciar botellas y dejar balde limpio.","Excluir botellas de vino y cervezas artesanales de jabas.","Lavar escobas y recogedores OF1/OF2; retirar pelos.","Lavar tachos si se requiere.")),
        Group("Funciones generales","Exhibidor de vinos",listOf("Limpiar exhibidor con método y producto por validar.","Limpiar botellas; procedimiento de corchos por validar.")),
        Group("Funciones generales","Volanteo",listOf("Cumplir recorrido y horarios asignados; registrar salida y retorno.","Enviar evidencia y comunicar resultado al regresar."))
    )
    private val needsValidation = setOf(4,9,13,15,21,30,31,36,41,42,43,44,45,50,51,52,53,54,55,56,61,62,63,64,65)
    fun tasks(): List<FunctionTaskEntity> {
        var n = 0
        return groups.flatMap { g -> g.labels.map { label ->
            n++
            FunctionTaskEntity(
                id=PREFIX+"F"+n.toString().padStart(3,'0'),area=g.area,
                label=g.zone+" · "+label,periodicity="DIARIA",
                isActive=n !in needsValidation,sortOrder=1000+n,updatedAtMillis=0
            )
        } }
    }
    data class Kpis(val assigned:Int,val evaluated:Int,val ok:Int,val bad:Int,
        val corrected:Int,val pending:Int,val declaredSent:Int,val withPhotos:Int,
        val repeated:Int) {
        val compliance: Int? get() = percent(ok,evaluated)
        val coverage: Int? get() = percent(evaluated,assigned)
        val correctionRate: Int? get() = percent(corrected,bad)
    }
    fun percent(n:Int,d:Int):Int? = if(d==0)null else (100.0*n/d).toInt()
    /** Reincidencia: una falta con otra falta de la misma actividad y persona en fecha anterior. */
    fun summarize(period:Collection<FunctionCheckEntity>, history:Collection<FunctionCheckEntity>,
        evidence:Collection<FunctionEvidenceEntity> = emptyList()):Kpis {
        val rows=period.filter { isActivity(it.taskId) && it.voidedAtMillis==null }
        val allBad=history.filter { isActivity(it.taskId) && it.voidedAtMillis==null && it.result==FunctionRules.BAD }
            .groupBy { it.staffId to it.taskId }
        val ok=rows.count { it.result==FunctionRules.OK }
        val bad=rows.filter { it.result==FunctionRules.BAD }
        val photos=evidence.groupBy { it.checkId }
        return Kpis(rows.size,ok+bad.size,ok,bad.size,bad.count { it.correctedAtMillis!=null },
            rows.size-ok-bad.size,rows.count { photos[it.id]?.any { e->e.groupSentAtMillis!=null }==true },
            rows.count { !photos[it.id].isNullOrEmpty() },
            bad.count { r->allBad[r.staffId to r.taskId]?.any { it.dateIso<r.dateIso }==true })
    }
}
