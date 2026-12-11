package pe.lasflores.controlinterno.ui

import org.junit.Assert.*
import org.junit.Test
import pe.lasflores.controlinterno.data.BriefingAttendanceEntity
import pe.lasflores.controlinterno.domain.BriefingRules

class PremiumBriefingPresentationTest {
    private fun record(id:String,presence:String,informed:Long?=null)=BriefingAttendanceEntity(
        id=id,dateIso="2026-12-11",staffId=id,staffNameSnapshot=id,categorySnapshot=1,
        groupHour=11,presence=presence,informedAtMillis=informed,informedBy=if(informed==null)null else "Maître",
        createdAtMillis=0,updatedAtMillis=0)

    @Test fun unmarkedIsNotAbsence(){
        assertTrue(matchesBriefingRoster("unmarked",null))
        assertFalse(matchesBriefingRoster("missed",null))
        assertFalse(matchesBriefingRoster("pending",null))
        assertTrue(matchesBriefingRoster("missed",record("a",BriefingRules.FALTA)))
    }

    @Test fun communicationAndAttendanceStaySeparate(){
        val item=record("a",BriefingRules.MESA)
        assertTrue(matchesBriefingRoster("pending",item))
        assertTrue(matchesBriefingRoster("table",item))
        assertFalse(matchesBriefingRoster("missed",item))
        assertFalse(matchesBriefingRoster("attended",item))
        assertFalse(matchesBriefingRoster("pending",record("a",BriefingRules.MESA,1L)))
    }

    @Test fun coverageCountsOnlyUniqueInvitedRegistrations(){
        val a=record("a",BriefingRules.ASISTIO)
        val b=record("b",BriefingRules.FALTA)
        val result=BriefingRegistrationCoverage.calculate(setOf("a","b","c"),listOf(a,a,b,record("other",BriefingRules.MESA)))
        assertEquals(3,result.invited)
        assertEquals(2,result.registered)
        assertEquals(1,result.unmarked)
        assertEquals(2f/3f,result.progress,0.0001f)
        assertEquals(0f,BriefingRegistrationCoverage.calculate(emptySet(),listOf(a)).progress,0f)
    }
}
