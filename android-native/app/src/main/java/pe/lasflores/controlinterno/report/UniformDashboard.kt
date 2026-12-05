package pe.lasflores.controlinterno.report

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Datos de una inspección individual, nunca de un día supuesto. */
data class UniformReportCheck(val staffId:String,val date:String,val workflow:String,val result:String?,val role:String)
data class UniformReportPerson(val id:String,val name:String,val role:String)
data class UniformReportRow(val person:UniformReportPerson,val ok:Int,val bad:Int) {
    val total get()=ok+bad
    val rate:Double? get()=if(total==0)null else ok.toDouble()/total
}
object UniformDashboard {
    fun summarize(people:List<UniformReportPerson>,checks:List<UniformReportCheck>):List<UniformReportRow>{
        val valid=checks.filter{it.workflow=="FINALIZED" && it.result in setOf("CONFORME","OBSERVADO")}
        // La BD garantiza un trabajador por fecha. Si una importación inconsistente
        // contiene dos resultados contradictorios, no se inventa una calificación.
        val daily=valid.groupBy{it.staffId to it.date}.values.mapNotNull{group->
            group.firstOrNull()?.takeIf{group.map{it.result}.distinct().size==1}
        }.groupBy{it.staffId}
        return people.distinctBy{it.id}.map{p->
            val items=daily[p.id].orEmpty()
            UniformReportRow(p,items.count{it.result=="CONFORME"},items.count{it.result=="OBSERVADO"})
        }.sortedWith(compareByDescending<UniformReportRow>{it.rate?:-1.0}.thenBy{it.person.name.lowercase(java.util.Locale.ROOT)}.thenBy{it.person.id})
    }

    private const val ns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val rel="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val pkg="http://schemas.openxmlformats.org/package/2006/relationships"
    private const val mime="application/vnd.openxmlformats-officedocument.spreadsheetml"
    private fun esc(s:String)=buildString{ s.forEach{c->when(c){
        '&'->append("&amp;"); '<'->append("&lt;"); '>'->append("&gt;"); '"'->append("&quot;"); '\''->append("&apos;")
        else->if(c=='\t'||c=='\n'||c=='\r'||c>=' ')append(c)
    }}}
    private fun col(n:Int):String { var i=n;var out="";while(i>0){i--;out=('A'.code+i%26).toChar()+out;i/=26};return out }
    private fun cell(ref:String,value:Any?,style:Int=0):String=when(value){
        is Number->"""<c r="$ref" s="$style"><v>$value</v></c>"""
        else->"""<c r="$ref" s="$style" t="inlineStr"><is><t xml:space="preserve">${esc(value?.toString().orEmpty())}</t></is></c>"""
    }
    private fun formula(ref:String,f:String,cached:Any?,style:Int=0):String{
        val type=if(cached is Number)"n" else "str"
        return """<c r="$ref" s="$style" t="$type"><f>${esc(f)}</f><v>${esc(cached?.toString().orEmpty())}</v></c>"""
    }
    private fun row(i:Int,cells:String,height:Int=20)="""<row r="$i" ht="$height" customHeight="1">$cells</row>"""
    private fun merge(refs:List<String>)="""<mergeCells count="${refs.size}">"""+refs.joinToString(""){"""<mergeCell ref="$it"/>"""}+"</mergeCells>"
    private fun widths(values:List<Double>)="<cols>"+values.mapIndexed{i,v->"""<col min="${i+1}" max="${i+1}" width="$v" customWidth="1"/>"""}.joinToString("")+"</cols>"
    private fun sheetStart(cols:List<Double>,freeze:Int=0)="""<worksheet xmlns="$ns"><sheetViews><sheetView showGridLines="0" workbookViewId="0">"""+(if(freeze>0)"""<pane ySplit="$freeze" topLeftCell="A${freeze+1}" activePane="bottomLeft" state="frozen"/>""" else "")+"</sheetView></sheetViews>"+widths(cols)+"<sheetData>"
    private fun klass(rate:Double?)=when{rate==null->"Sin evaluación";rate>=.8->"Bueno";rate>=.5->"Regular";else->"Deficiente"}
    private fun cf(range:String,expressions:List<Pair<String,Int>>,start:Int=1)="""<conditionalFormatting sqref="$range">"""+expressions.mapIndexed{i,(expr,dxf)->"""<cfRule type="expression" dxfId="$dxf" priority="${start+i}"><formula>${esc(expr)}</formula></cfRule>"""}.joinToString("")+"</conditionalFormatting>"
    private fun styles():String{
        val fills=listOf("075638","F0F3F1","DDF4E5","FFF0CF","FCE2E3","E5E9E7","FFFFFF","E2F1E7")
        fun fill(c:String)="""<fill><patternFill patternType="solid"><fgColor rgb="FF$c"/><bgColor indexed="64"/></patternFill></fill>"""
        fun font(size:Int,bold:Boolean,color:String)="""<font>${if(bold)"<b/>" else ""}<sz val="$size"/><color rgb="FF$color"/><name val="Calibri"/></font>"""
        fun xf(font:Int=0,fill:Int=0,num:Int=0)="""<xf numFmtId="$num" fontId="$font" fillId="$fill" borderId="0" xfId="0" applyNumberFormat="1" applyFill="1" applyFont="1" applyAlignment="1"><alignment vertical="center" horizontal="${if(font==2||font in 5..12||num!=0)"center" else "left"}" wrapText="1"/></xf>"""
        val xfs=listOf(xf(),xf(1,2),xf(2,2),xf(3,3),xf(3,4),xf(3,5),xf(3,6),xf(0,3),xf(0,0,10),xf(4,0,10),xf(4),xf(0,7),xf(1,2,0),xf(3),xf(0,3,10),xf(5,9),xf(5,3),xf(6,4),xf(7,5),xf(8,6),xf(9,3),xf(10,4),xf(11,5),xf(12,6))
        val dxfs=listOf("209653","E5A518","D84B4B","D8F2E0","FFF0CF","FADDE0").joinToString(""){"<dxf>"+fill(it)+"</dxf>"}
        return """<styleSheet xmlns="$ns"><fonts count="13">${font(11,false,"172C25")}${font(11,true,"FFFFFF")}${font(23,true,"FFFFFF")}${font(16,true,"075638")}${font(11,false,"165DB5")}${font(11,true,"172C25")}${font(11,true,"08743D")}${font(11,true,"A66C00")}${font(11,true,"B62732")}${font(30,true,"172C25")}${font(30,true,"08743D")}${font(30,true,"A66C00")}${font(30,true,"B62732")}</fonts><fills count="10"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>${fills.joinToString(""){fill(it)}}</fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="${xfs.size}">${xfs.joinToString("")}</cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles><dxfs count="6">$dxfs</dxfs></styleSheet>"""
    }
    fun write(rows:List<UniformReportRow>,period:String,output:OutputStream){
        require(rows.size<=10000)
        val last=maxOf(6,5+rows.size)
        val dLast=maxOf(10,9+rows.size)
        val dataRange="Evaluaciones!\$J\$6:\$J\$$last"
        fun ref(c:String)="Evaluaciones!\$$c\$6:\$$c\$$last"
        val eval=buildString{
            append(sheetStart(listOf(24.0,15.0,12.0,13.0,13.0,18.0,14.0,18.0,20.0,10.0,48.0,25.0),5))
            append(row(1,cell("A1","LAS FLORES | EVALUACIONES DE UNIFORMIDAD",2),32))
            append(row(3,cell("A3",period+" · Ajuste manual en G y motivo obligatorio en K.")+cell("K3","Umbral de revisiones")+cell("L3",5,10),26))
            append(row(5,listOf("Trabajador","Puesto","Cumplió","Incumplió","Revisiones","Resultado original","Ajuste (pp)","Resultado final","Clasificación","Orden","Observaciones (motivo)","Cobertura").mapIndexed{i,h->cell(col(i+1)+"5",h,1)}.joinToString(""),32))
            rows.forEachIndexed{i,r->
                val n=i+6; val rate=r.rate
                append(row(n,buildString{
                    append(cell("A$n",r.person.name));append(cell("B$n",r.person.role))
                    append(cell("C$n",r.ok,10));append(cell("D$n",r.bad,10))
                    append(formula("E$n","C$n+D$n",r.total))
                    append(formula("F$n","IF(E$n=0,\"\",C$n/E$n)",rate,8))
                    append(cell("G$n",0,9))
                    append(formula("H$n","IF(E$n=0,\"\",MAX(0,MIN(1,F$n+IF(LEN(TRIM(K$n))>0,G$n,0))))",rate,8))
                    append(formula("I$n","IF(E$n=0,\"Sin evaluación\",IF(H$n>=80%,\"Bueno\",IF(H$n>=50%,\"Regular\",\"Deficiente\")))",klass(rate)))
                    append(formula("J$n","IF(E$n=0,\"\",COUNTIFS(\$E\$6:\$E\$$last,\">0\",\$H\$6:\$H\$$last,\">\"&H$n)+COUNTIFS(\$E\$6:E$n,\">0\",\$H\$6:H$n,H$n))",if(rate==null)null else i+1))
                    append(cell("K$n","",10))
                    append(formula("L$n","IF(E$n=0,\"Sin revisiones\",IF(E$n<\$L\$3,\"Pocas revisiones\",\"\"))",if(r.total==0)"Sin revisiones" else if(r.total<5)"Pocas revisiones" else ""))
                },24))
            }
            append(row(last+2,cell("A${last+2}","Solo resultados iniciales de inspecciones finalizadas; días sin revisión no cuentan."),24))
            append(row(last+3,cell("A${last+3}","Los ajustes son específicos del archivo y requieren motivo. No cambian la base de datos."),24))
            append("</sheetData>")
            if(rows.isNotEmpty())append("""<autoFilter ref="A5:L$last"/>""")
            append(merge(listOf("A1:L2","A3:J3","A${last+2}:L${last+2}","A${last+3}:L${last+3}")))
            append(cf("I6:I$last",listOf("I6=\"Bueno\"" to 3,"I6=\"Regular\"" to 4,"I6=\"Deficiente\"" to 5)))
            append("""<dataValidations count="2"><dataValidation type="decimal" operator="between" allowBlank="0" showErrorMessage="1" sqref="G6:G$last"><formula1>-1</formula1><formula2>1</formula2></dataValidation><dataValidation type="whole" operator="between" showErrorMessage="1" sqref="L3"><formula1>1</formula1><formula2>10000</formula2></dataValidation></dataValidations></worksheet>""")
        }
        val dashboard=buildString{
            append(sheetStart(listOf(5.5,24.0)+List(30){1.75}+listOf(10.0,2.0,24.0,12.0,12.0,13.0,13.0,20.0),9))
            append(row(1,cell("A1","LAS FLORES | UNIFORMIDAD – "+period,2),32))
            append(row(4,cell("A4","Trabajadores evaluados",16)+cell("Q4","Buen cumplimiento (80–100 %)",17)+cell("AI4","Cumplimiento regular (50–79 %)",18)+cell("AL4","Cumplimiento deficiente (0–49 %)",19),32))
            append(row(5,formula("A5","COUNT($dataRange)",rows.count{it.total>0},20)+formula("Q5","COUNTIF(${ref("I")},\"Bueno\")",rows.count{klass(it.rate)=="Bueno"},21)+formula("AI5","COUNTIF(${ref("I")},\"Regular\")",rows.count{klass(it.rate)=="Regular"},22)+formula("AL5","COUNTIF(${ref("I")},\"Deficiente\")",rows.count{klass(it.rate)=="Deficiente"},23),32))
            append(row(8,cell("A8","Ranking de uniformidad",1)+cell("AI8","Detalle de evaluación",1),26))
            append(row(9,cell("A9","N°",15)+cell("B9","Trabajador",15)+cell("C9","Cumplimiento final",15)+cell("AG9","%",15)+listOf("Trabajador","Revisiones","Cumplió","Incumplió","Resultado","Clasificación").mapIndexed{i,h->cell(col(35+i)+"9",h,15)}.joinToString(""),28))
            rows.forEachIndexed{i,r->
                val n=i+10; val e=i+6
                fun lookup(c:String)="IFERROR(INDEX(${ref(c)},MATCH(${i+1},$dataRange,0)),\"\")"
                val ranked=r.rate!=null
                append(row(n,buildString{
                    append(formula("A$n","IF(${i+1}<=COUNT($dataRange),${i+1},\"\")",if(ranked)i+1 else null,7))
                    append(formula("B$n",lookup("A"),if(ranked)r.person.name else null,7))
                    for(j in 3..32)append(cell(col(j)+n,"",11))
                    append(formula("AG$n",lookup("H"),r.rate,14))
                    // El detalle sigue el ranking; los no evaluados quedan al final.
                    fun detailRef(c:String)="IF(ISNUMBER(A$n),${lookup(c)},IF(Evaluaciones!E$e=0,Evaluaciones!$c$e,\"\"))"
                    append(formula("AI$n",detailRef("A"),r.person.name))
                    append(formula("AJ$n",detailRef("E"),r.total))
                    append(formula("AK$n",detailRef("C"),r.ok))
                    append(formula("AL$n",detailRef("D"),r.bad))
                    append(formula("AM$n",lookup("H"),r.rate,8))
                    append(formula("AN$n",detailRef("I"),klass(r.rate)))
                },24))
            }
            append(row(dLast+2,cell("A${dLast+2}","Verde ≥80 % · Amarillo 50–79 % · Rojo <50 % · Sin evaluación: fuera del ranking.",7),28))
            append(row(dLast+3,cell("A${dLast+3}","Las ausencias, descansos, días no revisados y borradores no reducen la calificación.",7),28))
            append("</sheetData>")
            append(merge(listOf("A1:AN2","A4:P4","A5:P6","Q4:AG4","Q5:AG6","AI4:AK4","AI5:AK6","AL4:AN4","AL5:AN6","A8:AG8","AI8:AN8","C9:AF9","A${dLast+2}:AN${dLast+2}","A${dLast+3}:AN${dLast+3}")))
            append(cf("C10:AF$dLast",listOf(
                "AND(ISNUMBER(\$AG10),\$AG10>=80%,(COLUMN()-COLUMN(\$C\$10)+0.5)/30<=\$AG10)" to 0,
                "AND(ISNUMBER(\$AG10),\$AG10>=50%,\$AG10<80%,(COLUMN()-COLUMN(\$C\$10)+0.5)/30<=\$AG10)" to 1,
                "AND(ISNUMBER(\$AG10),\$AG10<50%,(COLUMN()-COLUMN(\$C\$10)+0.5)/30<=\$AG10)" to 2)))
            append(cf("AN10:AN$dLast",listOf("AN10=\"Bueno\"" to 3,"AN10=\"Regular\"" to 4,"AN10=\"Deficiente\"" to 5),4))
            append("</worksheet>")
        }
        ZipOutputStream(output).use{z->
            fun put(path:String,xml:String){z.putNextEntry(ZipEntry(path));z.write(("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"+xml).toByteArray(Charsets.UTF_8));z.closeEntry()}
            put("[Content_Types].xml","""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="$mime.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="$mime.styles+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="$mime.worksheet+xml"/><Override PartName="/xl/worksheets/sheet2.xml" ContentType="$mime.worksheet+xml"/></Types>""")
            put("_rels/.rels","""<Relationships xmlns="$pkg"><Relationship Id="rId1" Type="$rel/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml","""<workbook xmlns="$ns" xmlns:r="$rel"><bookViews><workbookView/></bookViews><sheets><sheet name="Dashboard" sheetId="1" r:id="rId1"/><sheet name="Evaluaciones" sheetId="2" r:id="rId2"/></sheets><calcPr calcId="191029" fullCalcOnLoad="1"/></workbook>""")
            put("xl/_rels/workbook.xml.rels","""<Relationships xmlns="$pkg"><Relationship Id="rId1" Type="$rel/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="$rel/worksheet" Target="worksheets/sheet2.xml"/><Relationship Id="rId3" Type="$rel/styles" Target="styles.xml"/></Relationships>""")
            put("xl/styles.xml",styles())
            put("xl/worksheets/sheet1.xml",dashboard)
            put("xl/worksheets/sheet2.xml",eval)
        }
    }
}
