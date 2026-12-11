package pe.lasflores.controlinterno.ui

import org.junit.Assert.*
import org.junit.Test
import pe.lasflores.controlinterno.report.ReportPeriod
import pe.lasflores.controlinterno.report.ReportSelection
import java.time.LocalDate

class PremiumRegressionTest {
    @Test fun reportSelectionSurvivesDocumentPickerStateRestoration(){
        for(period in ReportPeriod.entries){
            for(worker in listOf(null,"id-a","id-b")){
                val original=ReportSelection(period,LocalDate.of(2026,12,11),worker)
                assertEquals(original,decodeReportSelection(encodeReportSelection(original)))
            }
        }
        assertNull(decodeReportSelection(null))
        assertNull(decodeReportSelection("invalid"))
        assertNull(decodeReportSelection("WEEK\nnot-a-date\nid"))
    }
    @Test fun finalizedReviewRemainsOpenOnlyForSelectedPendingRow(){
        assertTrue(keepFinalizedReviewOpen("pending","a","a",true,"FINALIZED",false))
        assertFalse(keepFinalizedReviewOpen("pending","a","b",true,"FINALIZED",false))
        assertFalse(keepFinalizedReviewOpen("pending","a","a",true,"DRAFT",false))
        assertFalse(keepFinalizedReviewOpen("pending","a","a",false,"FINALIZED",false))
        assertFalse(keepFinalizedReviewOpen("pending","a","a",true,"FINALIZED",true))
        assertFalse(keepFinalizedReviewOpen("all","a","a",true,"FINALIZED",false))
        assertFalse(matchesUniformRosterFilter("pending",true,"FINALIZED","CONFORME",false))
    }
}
