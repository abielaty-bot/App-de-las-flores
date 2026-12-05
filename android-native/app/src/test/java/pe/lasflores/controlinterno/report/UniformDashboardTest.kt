package pe.lasflores.controlinterno.report

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class UniformDashboardTest {
    private val people=listOf(UniformReportPerson("a","Ana","Mozo"),UniformReportPerson("b","Bray","Caja"),UniformReportPerson("c","Celia","Apoyo"))
    private fun check(id:String,date:String,result:String?,workflow:String="FINALIZED")=UniformReportCheck(id,date,workflow,result,"Mozo")
    @Test fun excludesUnreviewedAndDrafts(){
        val rows=UniformDashboard.summarize(people,listOf(check("a","2026-11-01","CONFORME"),check("a","2026-11-03","OBSERVADO"),check("a","2026-11-04","OBSERVADO","DRAFT"),check("a","2026-11-01","CONFORME"),check("b","2026-11-02","OBSERVADO"),check("c","2026-11-02",null,"DRAFT")))
        assertEquals(listOf("a","b","c"),rows.map{it.person.id})
        assertEquals(2,rows[0].total)
        assertEquals(0.5,rows[0].rate!!,0.00001)
        assertEquals(0.0,rows[1].rate!!,0.00001)
        assertNull(rows[2].rate)
    }
    @Test fun conflictingDuplicatesAreNotScored(){
        val rows=UniformDashboard.summarize(people,listOf(check("a","2026-11-01","CONFORME"),check("a","2026-11-01","OBSERVADO")))
        assertTrue(rows.all{it.total==0&&it.rate==null})
    }
    @Test fun workbookHasTwoSheetsAndValidXml(){
        val out=ByteArrayOutputStream()
        UniformDashboard.write(UniformDashboard.summarize(people,listOf(check("a","2026-11-01","CONFORME"),check("b","2026-11-01","OBSERVADO"))),"Noviembre 2026",out)
        val files=mutableMapOf<String,String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use{z->while(true){val e=z.nextEntry?:break;files[e.name]=z.readBytes().toString(Charsets.UTF_8)}}
        assertEquals(7,files.size)
        files.values.forEach{DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(it.toByteArray()))}
        assertTrue(files.getValue("xl/workbook.xml").contains("Dashboard"))
        assertTrue(files.getValue("xl/workbook.xml").contains("Evaluaciones"))
        assertTrue(files.getValue("xl/worksheets/sheet1.xml").contains("conditionalFormatting"))
        assertTrue(files.getValue("xl/worksheets/sheet2.xml").contains("Sin evaluación"))
        assertTrue(files.getValue("xl/worksheets/sheet2.xml").contains("COUNTIFS"))
    }
}
