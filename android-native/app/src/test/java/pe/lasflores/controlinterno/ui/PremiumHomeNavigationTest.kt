package pe.lasflores.controlinterno.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pe.lasflores.controlinterno.data.StaffEntity
import pe.lasflores.controlinterno.data.StaffDayOverrideEntity
import pe.lasflores.controlinterno.data.UniformInspectionEntity

class PremiumHomeNavigationTest {
    private val day = "2026-12-11"
    private fun staff(id: String) = StaffEntity(id=id,fullName=id,role="MOZO",
        isActive=true,createdAtMillis=0,updatedAtMillis=0)
    private fun check(id: String, result: String?, workflow: String="FINALIZED", date: String=day) =
        UniformInspectionEntity(id=id,dateIso=date,staffId=id,roleSnapshot="MOZO",workflow=workflow,
            initialResult=result,createdAtMillis=0,updatedAtMillis=0)

    @Test fun coverageDoesNotCountAbsencesRestDraftsOrOtherDates() {
        val people = listOf("a","b","c","d","e","f","g").map(::staff)
        val overrides = listOf(StaffDayOverrideEntity(day,"e","absent",0),
            StaffDayOverrideEntity(day,"f","rest",0))
        val result = UniformTodayCoverage.calculate(day,people,emptyList(),overrides,listOf(
            check("a","CONFORME"), check("b","OBSERVADO"),check("c",null,"DRAFT"),
            check("d","CONFORME",date="2026-12-10"),check("e","OBSERVADO"),check("f","CONFORME")
        ))
        assertEquals(5,result.scheduled)
        assertEquals(2,result.reviewed)
        assertEquals(1,result.conforming)
        assertEquals(1,result.observed)
        assertEquals(3,result.pending)
        assertEquals(40,result.percent)
    }

    @Test fun noScheduledWorkersHasNoPercentage() {
        val result = UniformTodayCoverage.calculate(day,emptyList(),emptyList(),emptyList(),emptyList())
        assertNull(result.percent)
        assertEquals(0,result.pending)
    }

    @Test fun primaryRoutesAndGroupedModulesRemainReachable() {
        assertEquals(listOf("inicio","uniformes","briefings","reportes"),primaryNavigationIds)
        assertEquals("uniformes",primaryNavigationSelection("uniformes"))
        assertEquals("inicio",appBackDestination("uniformes"))
        assertEquals("more",primaryNavigationSelection("celulares"))
        assertEquals("equipo",appBackDestination("celulares"))
        val all = destinations.map { it.id }.toSet()
        assertEquals(all,workspaces.flatMap { it.modules }.toSet())
    }
}
