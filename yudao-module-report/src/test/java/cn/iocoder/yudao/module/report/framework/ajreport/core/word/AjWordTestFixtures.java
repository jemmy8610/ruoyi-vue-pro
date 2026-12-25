package cn.iocoder.yudao.module.report.framework.ajreport.core.word;

import cn.hutool.core.io.resource.ResourceUtil;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfFont;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfFontLoader;
import cn.iocoder.yudao.module.report.framework.ajreport.core.excel.AjPdfSystemFontFinder;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.poi.common.usermodel.PictureType;
import org.apache.poi.util.Units;
import org.apache.poi.wp.usermodel.HeaderFooterType;
import org.apache.poi.xwpf.usermodel.*;
import org.junit.jupiter.api.Assumptions;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Word 報表單測的夾具
 *
 * 1. 範本 ajreport/word/sales-template.json：由 yudao-univer 的 buildStructuredDocData 生成的標準文件快照
 *    （生成指令碼 output/word-batch2/node/make-fixture.cjs），含標題、多個佔位符、繫結 summary.total 的 SDT、
 *    帶明細行迴圈（sales，跨頁重複表頭，沒有資料時顯示「暫無明細資料」）的表格、頁首，以及未登記資料集的佔位符
 * 2. docx：用 POI 現場生成，覆蓋匯入支援的元素（標題、文字格式、超連結、列表、跨行跨列合併、重複表頭、底紋、圖片、頁首頁尾、橫向紙張）
 *    以及進清單的元素（巢狀表格、頁碼域），每次執行重新生成
 * 3. ajreport/word/univer-reference.docx：yudao-univer exportDocxBytes 實際匯出的檔案（沒有 settings.xml），含標題樣式、
 *    內容控制元件、帶重複表頭與跨列的表格、分頁符、圖片、頁首頁尾
 * 4. {@link #edgeDocx()}：手寫 OOXML 的邊界檔案（兩節、分欄符、不安全的超連結、軟分頁、空內容控制元件、塊級內容控制元件、
 *    包在 w:sdt 裡且含巢狀表格的行），同樣沒有 settings.xml
 *
 * 列印（PDF）的用例要系統裡有中文字型：{@link #requireSystemFont()} 找不到時用 Assumptions 跳過（同 Excel 匯出 PDF 的單測）
 *
 * 指定系統屬性 ajword.sample.dir 時，{@link #writeSample(String, byte[])} 把生成的檔案存到該目錄，供人工檢視和 yudao-univer 對照
 *
 * @author 芋道原始碼
 */
// TODO @AI：不用考慮這個把，不符合專案的單測風格呀；
// 現狀（待確認）：core/word 下 5 個測試類，加 AjPdfWriterTest、AjDocumentWordTest、AjDocumentPdfTest，共 8 個測試類共用本夾具
// （範本快照、現場生成的 docx、邊界 OOXML、字型跳過）。拆回各測試類會複製大段生成程式碼，需單獨一輪重構，本輪未動
public final class AjWordTestFixtures {

    private AjWordTestFixtures() {
    }

    /**
     * 範本快照（每次返回新物件）
     */
    public static JSONObject template() {
        return JSON.parseObject(templateJson());
    }

    /**
     * 驗收範本（ajreport/word/sales-template.json）的 JSON 原文
     */
    public static String templateJson() {
        return ResourceUtil.readUtf8Str("ajreport/word/sales-template.json");
    }

    /**
     * yudao-univer 實際匯出的 docx
     */
    public static byte[] univerReferenceDocx() {
        return ResourceUtil.readBytes("ajreport/word/univer-reference.docx");
    }

    /**
     * 手寫 OOXML 的邊界 docx：第一節 A4 縱向、頁邊距 36 磅、頁首「第一節頁首」；第二節（最後一節）橫向、頁邊距 72 磅、頁首「第二節頁首」
     */
    public static byte[] edgeDocx() throws IOException {
        String w = "xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" "
                + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"";
        String document = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><w:document " + w + "><w:body>"
                + "<w:p><w:pPr><w:sectPr><w:headerReference w:type=\"default\" r:id=\"rIdH1\"/><w:pgSz w:w=\"11906\" w:h=\"16838\"/>"
                + "<w:pgMar w:top=\"720\" w:right=\"720\" w:bottom=\"720\" w:left=\"720\" w:header=\"360\" w:footer=\"360\"/></w:sectPr></w:pPr>"
                + "<w:r><w:t>第一節</w:t></w:r><w:r><w:br w:type=\"column\"/></w:r>"
                + "<w:hyperlink r:id=\"rIdJs\"><w:r><w:t>危險連結</w:t></w:r></w:hyperlink>"
                + "<w:r><w:lastRenderedPageBreak/><w:t>軟分頁後</w:t></w:r>"
                + "<w:sdt><w:sdtPr><w:alias w:val=\"空控制元件\"/><w:tag w:val=\"empty\"/></w:sdtPr><w:sdtContent/></w:sdt></w:p>"
                + "<w:sdt><w:sdtPr><w:alias w:val=\"塊級\"/></w:sdtPr><w:sdtContent><w:p><w:r><w:t>塊級內容</w:t></w:r></w:p></w:sdtContent></w:sdt>"
                + "<w:tbl><w:tblGrid><w:gridCol w:w=\"2000\"/><w:gridCol w:w=\"2000\"/></w:tblGrid>"
                + "<w:sdt><w:sdtContent><w:tr><w:tc><w:p><w:r><w:t>甲</w:t></w:r></w:p></w:tc><w:tc>"
                + "<w:tbl><w:tblGrid><w:gridCol w:w=\"1000\"/></w:tblGrid><w:tr><w:tc><w:p><w:r><w:t>內層</w:t></w:r></w:p></w:tc></w:tr></w:tbl>"
                + "<w:p/></w:tc></w:tr></w:sdtContent></w:sdt></w:tbl>"
                + "<w:p><w:r><w:t>第二節</w:t></w:r></w:p>"
                + "<w:sectPr><w:headerReference w:type=\"default\" r:id=\"rIdH2\"/><w:pgSz w:w=\"16838\" w:h=\"11906\" w:orient=\"landscape\"/>"
                + "<w:pgMar w:top=\"1440\" w:right=\"1440\" w:bottom=\"1440\" w:left=\"1440\" w:header=\"720\" w:footer=\"720\"/>"
                + "<w:cols w:equalWidth=\"0\"><w:col w:w=\"6000\" w:space=\"720\"/><w:col w:w=\"7000\"/></w:cols></w:sectPr>"
                + "</w:body></w:document>";
        String hdr = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/header";
        Map<String, String> parts = new LinkedHashMap<>();
        parts.put("[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>"
                + "<Override PartName=\"/word/header1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml\"/>"
                + "<Override PartName=\"/word/header2.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml\"/>"
                + "</Types>");
        parts.put("_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>"
                + "</Relationships>");
        parts.put("word/_rels/document.xml.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rIdH1\" Type=\"" + hdr + "\" Target=\"header1.xml\"/>"
                + "<Relationship Id=\"rIdH2\" Type=\"" + hdr + "\" Target=\"header2.xml\"/>"
                + "<Relationship Id=\"rIdJs\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink\" "
                + "Target=\"javascript:alert(1)\" TargetMode=\"External\"/>"
                + "</Relationships>");
        parts.put("word/document.xml", document);
        parts.put("word/header1.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><w:hdr " + w + "><w:p><w:r><w:t>第一節頁首</w:t></w:r></w:p></w:hdr>");
        parts.put("word/header2.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><w:hdr " + w + "><w:p><w:r><w:t>第二節頁首</w:t></w:r></w:p></w:hdr>");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Map.Entry<String, String> part : parts.entrySet()) {
                zip.putNextEntry(new ZipEntry(part.getKey()));
                zip.write(part.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }

    /**
     * 彙總資料集 summary 的資料行
     */
    public static List<JSONObject> summaryRows() {
        return Collections.singletonList(new JSONObject().fluentPut("year", "2024").fluentPut("owner", "王經理")
                .fluentPut("region", "華東").fluentPut("total", 600));
    }

    /**
     * 明細資料集 sales 的資料行：3 行
     */
    public static List<JSONObject> salesRows() {
        return Arrays.asList(new JSONObject().fluentPut("name", "張三").fluentPut("amount", 300),
                new JSONObject().fluentPut("name", "李四").fluentPut("amount", 200),
                new JSONObject().fluentPut("name", "王五").fluentPut("amount", 100));
    }

    /**
     * 填數的資料：summary 為彙總行，sales 為傳入的明細行；key 為資料集編碼
     */
    public static Map<String, List<JSONObject>> data(List<JSONObject> salesRows) {
        Map<String, List<JSONObject>> data = new HashMap<>();
        data.put("summary", summaryRows());
        data.put("sales", salesRows);
        return data;
    }

    /**
     * 表格開始 + 各行 + 表格結束；每行為各單元格的文字
     */
    public static String table(String[]... rows) {
        StringBuilder sb = new StringBuilder("\u001A");
        for (String[] row : rows) {
            sb.append('\u001B');
            for (String cell : row) {
                sb.append('\u001C').append(cell).append("\r\n\u001D");
            }
            sb.append('\u000E');
        }
        return sb.append('\u000F').toString();
    }

    /**
     * 填好資料後正文的 dataStream，同 yudao-univer fillDatasetIntoDocSnapshot 對同一範本、同一資料的結果
     * （output/word-batch2/node/ts-filled-many.json、ts-filled-empty.json）
     *
     * @param detailRows 明細行，每行為序號、姓名、金額
     */
    public static String filledStream(String[]... detailRows) {
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"序號", "姓名", "金額"});
        rows.addAll(Arrays.asList(detailRows));
        rows.add(new String[]{"合計", "", "600"});
        return "銷售報告 2024\r負責人：王經理，地區：華東\r銷售總額：600 元\r" + table(rows.toArray(new String[0][]))
                + "未登記的資料集保持原樣：#{other.name}\r\n";
    }

    /**
     * 系統探測到的、真正能載入的中文字型；找不到時跳過測試，同 AjXlsPdfWriterTest#requireSystemFont
     */
    public static AjPdfSystemFontFinder requireSystemFont() {
        List<File> candidates = AjPdfSystemFontFinder.defaultFinder().find();
        for (File candidate : candidates) {
            try (PDDocument document = new PDDocument();
                 AjPdfFont ignored = AjPdfFontLoader.load(document, candidate.getPath(), Collections::emptyList)) {
                return () -> Collections.singletonList(candidate);
            } catch (ServiceException | IOException ex) {
                // 不可用，試下一個
            }
        }
        Assumptions.assumeTrue(false, "本機找不到可用的中文字型，跳過 PDF 內容測試");
        return null;
    }

    /**
     * 把結果寫到系統屬性 ajword.sample.dir 指定的目錄，方便人工開啟檢查；沒有配置時不寫
     */
    public static void writeSample(String fileName, byte[] content) throws IOException {
        String dir = System.getProperty("ajword.sample.dir");
        if (dir == null || dir.isEmpty()) {
            return;
        }
        Path path = Paths.get(dir);
        Files.createDirectories(path);
        Files.write(path.resolve(fileName), content);
    }

    public static void writeSample(String fileName, String content) throws IOException {
        writeSample(fileName, content.getBytes(StandardCharsets.UTF_8));
    }

    // ========== docx ==========

    /**
     * 用 POI 生成匯入用的 docx
     */
    public static byte[] buildDocx() throws IOException {
        try (XWPFDocument document = new XWPFDocument()) {
            // 1. 樣式：標題 1（黑體 16 磅加粗）
            XWPFStyles styles = document.createStyles();
            CTStyle heading = CTStyle.Factory.newInstance();
            heading.setType(STStyleType.PARAGRAPH);
            heading.setStyleId("Heading1");
            heading.addNewName().setVal("heading 1");
            CTRPr headingRPr = heading.addNewRPr();
            headingRPr.addNewB();
            headingRPr.addNewSz().setVal(BigInteger.valueOf(32));
            styles.addStyle(new XWPFStyle(heading, styles));

            // 2. 標題、帶格式的文字、超連結、製表符、軟換行
            XWPFParagraph title = document.createParagraph();
            title.setStyle("Heading1");
            title.setAlignment(ParagraphAlignment.CENTER);
            title.createRun().setText("年度銷售報告");
            XWPFParagraph text = document.createParagraph();
            text.setSpacingAfter(240);
            text.setIndentationFirstLine(420);
            XWPFRun boldRed = text.createRun();
            boldRed.setText("粗體紅字");
            boldRed.setBold(true);
            boldRed.setColor("C00000");
            boldRed.setFontFamily("宋體", XWPFRun.FontCharRange.eastAsia);
            boldRed.setFontSize(14);
            XWPFRun italic = text.createRun();
            italic.setText("斜體下劃線");
            italic.setItalic(true);
            italic.setUnderline(UnderlinePatterns.SINGLE);
            italic.addTab();
            text.createHyperlinkRun("https://www.iocoder.cn").setText("芋道連結");
            XWPFRun softBreak = text.createRun();
            softBreak.addBreak();
            softBreak.setText("換行後的文字");

            // 3. 列表：專案符號兩項
            BigInteger numId = addBulletNumbering(document);
            for (String item : new String[]{"第一項", "第二項"}) {
                XWPFParagraph paragraph = document.createParagraph();
                paragraph.setNumID(numId);
                paragraph.createRun().setText(item);
            }

            // 4. 表格：3 行 3 列；首行跨列（前兩列）、重複表頭、底紋；第 3 列第 2、3 行跨行；第 2 行第 1 格巢狀表格
            XWPFTable table = document.createTable(3, 3);
            setTableGrid(table, 2000, 3000, 2500);
            XWPFTableRow header = table.getRow(0);
            header.setRepeatHeader(true);
            header.getCell(0).setText("表頭（跨兩列）");
            header.getCell(0).setColor("D9E1F2");
            tcPr(header.getCell(0)).addNewGridSpan().setVal(BigInteger.valueOf(2));
            header.removeCell(1);
            header.getCell(1).setText("金額");
            table.getRow(1).getCell(0).setText("張三");
            table.getRow(1).getCell(1).setText("華東");
            table.getRow(1).getCell(2).setText("合併 300");
            tcPr(table.getRow(1).getCell(2)).addNewVMerge().setVal(STMerge.RESTART);
            table.getRow(2).getCell(0).setText("李四");
            table.getRow(2).getCell(1).setText("華南");
            tcPr(table.getRow(2).getCell(2)).addNewVMerge().setVal(STMerge.CONTINUE);
            XWPFTableCell nestedHost = table.getRow(1).getCell(1);
            XWPFTable nested = new XWPFTable(nestedHost.getCTTc().addNewTbl(), nestedHost, 1, 1);
            nested.getRow(0).getCell(0).setText("巢狀內容");
            nestedHost.insertTable(0, nested);
            nestedHost.addParagraph();

            // 5. 圖片：2×2 的 PNG，顯示為 40×30 磅
            XWPFParagraph imageParagraph = document.createParagraph();
            try {
                imageParagraph.createRun().addPicture(new java.io.ByteArrayInputStream(png()), PictureType.PNG, "dot.png",
                        Units.toEMU(40), Units.toEMU(30));
            } catch (org.apache.poi.openxml4j.exceptions.InvalidFormatException ex) {
                throw new IOException(ex);
            }

            // 6. 頁首、頁尾（頁尾含頁碼域）
            document.createHeader(HeaderFooterType.DEFAULT).createParagraph().createRun().setText("頁首文字");
            XWPFParagraph footer = document.createFooter(HeaderFooterType.DEFAULT).createParagraph();
            footer.createRun().setText("第 ");
            CTSimpleField page = footer.getCTP().addNewFldSimple();
            page.setInstr("PAGE");
            page.addNewR().addNewT().setStringValue("1");
            footer.createRun().setText(" 頁");

            // 7. 頁面：A4 橫向，頁邊距 1 英寸
            CTSectPr sectPr = document.getDocument().getBody().isSetSectPr()
                    ? document.getDocument().getBody().getSectPr() : document.getDocument().getBody().addNewSectPr();
            CTPageSz pageSize = sectPr.isSetPgSz() ? sectPr.getPgSz() : sectPr.addNewPgSz();
            pageSize.setW(BigInteger.valueOf(16838));
            pageSize.setH(BigInteger.valueOf(11906));
            pageSize.setOrient(STPageOrientation.LANDSCAPE);
            CTPageMar margin = sectPr.isSetPgMar() ? sectPr.getPgMar() : sectPr.addNewPgMar();
            margin.setTop(BigInteger.valueOf(1440));
            margin.setBottom(BigInteger.valueOf(1440));
            margin.setLeft(BigInteger.valueOf(1440));
            margin.setRight(BigInteger.valueOf(1440));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.write(out);
            return out.toByteArray();
        }
    }

    /**
     * 2x2 畫素的 PNG，用來驗證圖片的匯入、寫出
     */
    public static byte[] png() throws IOException {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0xC00000);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static BigInteger addBulletNumbering(XWPFDocument document) {
        CTAbstractNum abstractNum = CTAbstractNum.Factory.newInstance();
        abstractNum.setAbstractNumId(BigInteger.ONE);
        CTLvl lvl = abstractNum.addNewLvl();
        lvl.setIlvl(BigInteger.ZERO);
        lvl.addNewNumFmt().setVal(STNumberFormat.BULLET);
        lvl.addNewLvlText().setVal("●");
        XWPFNumbering numbering = document.createNumbering();
        BigInteger abstractNumId = numbering.addAbstractNum(new XWPFAbstractNum(abstractNum, numbering));
        return numbering.addNum(abstractNumId);
    }

    private static void setTableGrid(XWPFTable table, int... widths) {
        CTTblGrid grid = table.getCTTbl().getTblGrid() != null ? table.getCTTbl().getTblGrid() : table.getCTTbl().addNewTblGrid();
        while (grid.sizeOfGridColArray() > 0) {
            grid.removeGridCol(0);
        }
        for (int width : widths) {
            grid.addNewGridCol().setW(BigInteger.valueOf(width));
        }
    }

    /**
     * 單元格的 w:tcPr：已有（例如 setColor 建的）就複用，一個單元格只能有一個
     */
    private static CTTcPr tcPr(XWPFTableCell cell) {
        return cell.getCTTc().isSetTcPr() ? cell.getCTTc().getTcPr() : cell.getCTTc().addNewTcPr();
    }

}
