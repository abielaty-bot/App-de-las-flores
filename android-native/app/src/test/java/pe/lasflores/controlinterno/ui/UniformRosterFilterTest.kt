package pe.lasflores.controlinterno.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UniformRosterFilterTest {
    @Test fun pendingDoesNotIncludeAbsenceRestOrClosedDay(){
        assertTrue(matchesUniformRosterFilter("pending",true,null,null,false))
        assertTrue(matchesUniformRosterFilter("pending",true,"DRAFT",null,false))
        assertFalse(matchesUniformRosterFilter("pending",false,null,null,false))
        assertFalse(matchesUniformRosterFilter("pending",true,null,null,true))
        assertFalse(matchesUniformRosterFilter("pending",true,"FINALIZED","CONFORME",false))
    }

    @Test fun finalResultsDoNotTreatDraftAsFailureOrCompliance(){
        assertFalse(matchesUniformRosterFilter("observed",true,"DRAFT","OBSERVADO",false))
        assertFalse(matchesUniformRosterFilter("ok",true,"DRAFT","CONFORME",false))
        assertTrue(matchesUniformRosterFilter("observed",true,"FINALIZED","OBSERVADO",false))
        assertTrue(matchesUniformRosterFilter("ok",true,"FINALIZED","CONFORME",false))
    }

    @Test fun recordsOutsideScheduleRemainVisibleButNotPending(){
        assertTrue(matchesUniformRosterFilter("all",false,"FINALIZED","OBSERVADO",false))
        assertTrue(matchesUniformRosterFilter("observed",false,"FINALIZED","OBSERVADO",false))
        assertTrue(matchesUniformRosterFilter("not_scheduled",false,null,null,false))
        assertFalse(matchesUniformRosterFilter("not_scheduled",true,null,null,false))
        assertFalse(matchesUniformRosterFilter("pending",false,"DRAFT",null,false))
    }
}
