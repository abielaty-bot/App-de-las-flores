package pe.lasflores.controlinterno.domain

import org.junit.Assert.*
import org.junit.Test
import pe.lasflores.controlinterno.data.FunctionCheckEntity

class ActivityFunctionRulesTest {
    @Test fun catalogHas65StableIdsAndDistinctAjiResponsibilities() {
        val tasks=ActivityFunctionRules.tasks()
        assertEquals(65,tasks.size)
        assertEquals(65,tasks.map { it.id }.toSet().size)
        assertEquals("Oficina I",tasks.single { it.id=="phase07-F003" }.area)
        assertTrue(tasks.single { it.id=="phase07-F003" }.label.startsWith("Estrado"))
        assertEquals("Oficina II",tasks.single { it.id=="phase07-F023" }.area)
        assertTrue(tasks.single { it.id=="phase07-F023" }.label.startsWith("Entrada"))
        assertFalse(tasks.single { it.id=="phase07-F009" }.isActive)
        assertFalse(tasks.single { it.id=="phase07-F041" }.isActive)
        assertTrue(tasks.all { it.label.length<=100 })
    }
    private fun record(id:String,date:String,task:String,result:String,corrected:Long?=null,
                       voided:Long?=null,staff:String="p")=FunctionCheckEntity(
        id=id,dateIso=date,staffId=staff,staffNameSnapshot="Prueba",
        taskId=task,taskLabelSnapshot="Prueba",areaSnapshot="Oficina II",
        periodicitySnapshot="DIARIA",result=result,note="",
        correctedAtMillis=corrected,correctionNote="",voidedAtMillis=voided,
        createdAtMillis=0,updatedAtMillis=0)
    @Test fun pendingAndLegacyDoNotPenalizeAndCorrectionPreservesFailure(){
        val list=listOf(
            record("a","2026-12-01","phase07-F023",FunctionRules.OK),
            record("b","2026-12-02","phase07-F023",FunctionRules.BAD,1),
            record("c","2026-12-03","phase07-F023",FunctionRules.PENDING),
            record("d","2026-12-04","phase07-F023",FunctionRules.BAD,voided=1),
            record("e","2026-12-04","base-zona",FunctionRules.BAD)
        )
        val k=ActivityFunctionRules.summarize(list,list)
        assertEquals(3,k.assigned)
        assertEquals(2,k.evaluated)
        assertEquals(1,k.bad)
        assertEquals(1,k.corrected)
        assertEquals(50,k.compliance)
        assertEquals(66,k.coverage)
        assertEquals(100,k.correctionRate)
        assertEquals(0,k.repeated)
    }
    @Test fun recurrenceUsesEarlierDatesAcrossPeriods(){
        val old=record("a","2026-11-30","phase07-F023",FunctionRules.BAD)
        val now=record("b","2026-12-01","phase07-F023",FunctionRules.BAD)
        val other=record("c","2026-12-02","phase07-F022",FunctionRules.BAD)
        val k=ActivityFunctionRules.summarize(listOf(now,other),listOf(old,now,other))
        assertEquals(1,k.repeated)
    }
    @Test fun noDataDoesNotBecomeZeroPercent(){
        val k=ActivityFunctionRules.summarize(emptyList(),emptyList())
        assertNull(k.compliance)
        assertNull(k.coverage)
        assertNull(k.correctionRate)
    }
}
