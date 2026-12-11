package pe.lasflores.controlinterno.ui

import org.junit.Assert.*
import org.junit.Test
import pe.lasflores.controlinterno.data.UniformInspectionEntity

class UniformQuickNavigationHistoryTest {
    @Test fun nextPendingWrapsAfterFinalizedRowReorders(){
        val candidates=listOf(UniformNavigationCandidate("b",true,true),
            UniformNavigationCandidate("a",true,false),UniformNavigationCandidate("rest",false,false))
        assertEquals("b",nextUniformWorker("a",candidates))
    }
    @Test fun nextSkipsUnavailableAndDoesNotRepeatCurrent(){
        assertNull(nextUniformWorker("a",listOf(UniformNavigationCandidate("a",true,true),
            UniformNavigationCandidate("rest",false,false))))
        assertEquals("b",nextUniformWorker("missing",listOf(UniformNavigationCandidate("b",true,true))))
    }
    @Test fun historyFiltersOnlyFinalResults(){
        val item=UniformInspectionEntity("i","2026-12-11","a","MOZO","DRAFT","OBSERVADO",0,0)
        assertTrue(matchesUniformHistoryResult(item,"draft"))
        assertFalse(matchesUniformHistoryResult(item,"observed"))
        assertTrue(matchesUniformHistoryResult(item.copy(workflow="FINALIZED"),"observed"))
        assertFalse(matchesUniformHistoryResult(item.copy(workflow="FINALIZED"),"draft"))
        assertTrue(matchesUniformHistoryResult(item.copy(workflow="FINALIZED",initialResult="CONFORME"),"ok"))
    }
}
