package pe.lasflores.controlinterno.ui

import org.junit.Assert.*
import org.junit.Test
import pe.lasflores.controlinterno.data.*
import pe.lasflores.controlinterno.report.*
import java.time.LocalDate

class PremiumReportPreviewTest {
    private val day="2026-12-11"
    private fun person(id:String)=StaffEntity(id=id,fullName=id,role="MOZO",isActive=true,createdAtMillis=0,updatedAtMillis=0)
    private fun inspection(id:String,staff:String,result:String?,workflow:String="FINALIZED",date:String=day)=
        UniformInspectionEntity(id,date,staff,"MOZO",workflow,result,0,0)
    private fun snapshot()=ReportSnapshot(
        staff=listOf(person("a"),person("b"),person("c")),
        inspections=listOf(inspection("i1","a","CONFORME"),inspection("i2","b","OBSERVADO"),
            inspection("i3","c",null,"DRAFT"),inspection("i4","a","OBSERVADO",date="2026-12-10")),
        uniformAnswers=emptyList(),uniformEvents=emptyList(),activityDays=emptyList(),
        briefingAttendance=emptyList(),briefingSessions=emptyList(),functions=emptyList(),
        evidence=emptyList(),incidents=emptyList(),incidentActions=emptyList()
    )
    @Test fun previewMatchesExistingCountsAndExcludesDrafts(){
        val selection=ReportSelection(ReportPeriod.DAY,LocalDate.parse(day))
        val result=PremiumReportPreview.calculate(snapshot(),selection)
        assertEquals(ReportBuilder.counts(snapshot(),selection),result.counts)
        assertEquals(0.5,result.uniformRate!!,0.0001)
        assertNull(result.ranking.first{it.person.id=="c"}.rate)
    }
    @Test fun individualAndEmptyScopesAreNotZeroScores(){
        val selection=ReportSelection(ReportPeriod.DAY,LocalDate.parse(day),"c")
        val result=PremiumReportPreview.calculate(snapshot(),selection)
        assertNull(result.uniformRate)
        assertEquals(1,result.ranking.size)
        assertEquals("c",result.ranking.single().person.id)
        assertNull(result.counts.dutiesPercent)
        assertEquals(0,result.briefing.registered)
    }
}
