package com.llmops.knowledge.processor;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTextParagraph;
import org.apache.poi.xslf.usermodel.XSLFTextShape;
import org.apache.poi.xslf.usermodel.XSLFTable;
import org.apache.poi.xslf.usermodel.XSLFTableRow;
import org.apache.poi.xslf.usermodel.XSLFTableCell;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 增强版文档处理器
 * 支持更精确的文档解析，包括表格、结构化内容提取
 */
@Slf4j
@Component
public class EnhancedDocumentProcessor {

    private final DocumentProcessor basicProcessor;

    public EnhancedDocumentProcessor(DocumentProcessor basicProcessor) {
        this.basicProcessor = basicProcessor;
    }

    /**
     * 增强版文档内容提取
     * 根据文件类型选择最佳解析方式
     */
    public EnhancedDocumentContent extractContentEnhanced(MultipartFile file) throws Exception {
        String filename = file.getOriginalFilename();
        if (filename == null) {
            filename = "";
        }
        
        String extension = getFileExtension(filename).toLowerCase();
        EnhancedDocumentContent content = new EnhancedDocumentContent();
        content.setFilename(filename);
        content.setFileType(extension);
        content.setFileSize(file.getSize());

        try {
            switch (extension) {
                case "pdf":
                    content = extractPdfContent(file, content);
                    break;
                case "docx":
                case "doc":
                    content = extractWordContent(file, content);
                    break;
                case "xlsx":
                case "xls":
                    content = extractExcelContent(file, content);
                    break;
                case "pptx":
                case "ppt":
                    content = extractPptContent(file, content);
                    break;
                case "md":
                case "markdown":
                    content = extractMarkdownContent(file, content);
                    break;
                case "csv":
                    content = extractCsvContent(file, content);
                    break;
                case "txt":
                    content = extractTextContent(file, content);
                    break;
                case "html":
                case "htm":
                    content = extractHtmlContent(file, content);
                    break;
                default:
                    // 使用 Tika 通用解析
                    String text = basicProcessor.extractContent(file);
                    content.setText(text);
                    content.setStructuredSections(parseIntoSections(text));
            }
        } catch (Exception e) {
            log.error("文档解析失败: {}", filename, e);
            // 降级到基础解析
            String text = basicProcessor.extractContent(file);
            content.setText(text);
            content.setParseError(e.getMessage());
        }

        // 清理文本
        if (content.getText() != null) {
            content.setText(basicProcessor.cleanText(content.getText()));
        }

        return content;
    }

    /**
     * PDF 内容提取（增强版）
     */
    private EnhancedDocumentContent extractPdfContent(MultipartFile file, EnhancedDocumentContent content) throws Exception {
        byte[] fileBytes = file.getBytes();
        try (PDDocument document = PDDocument.load(fileBytes)) {
            
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            
            int pageCount = document.getNumberOfPages();
            content.setPageCount(pageCount);
            
            StringBuilder fullText = new StringBuilder();
            List<DocumentSection> sections = new ArrayList<>();
            
            // 按页提取
            for (int i = 1; i <= pageCount; i++) {
                stripper.setStartPage(i);
                stripper.setEndPage(i);
                String pageText = stripper.getText(document);
                
                DocumentSection section = new DocumentSection();
                section.setPageIndex(i - 1);
                section.setContent(pageText.trim());
                section.setSectionType("page");
                sections.add(section);
                
                fullText.append("--- 第 ").append(i).append(" 页 ---\n");
                fullText.append(pageText).append("\n\n");
            }
            
            content.setText(fullText.toString());
            content.setStructuredSections(sections);
            
            // 尝试检测标题层级
            detectHeaders(content);
        }
        
        return content;
    }

    /**
     * Word 文档内容提取（增强版）
     */
    private EnhancedDocumentContent extractWordContent(MultipartFile file, EnhancedDocumentContent content) throws Exception {
        try (InputStream is = file.getInputStream();
             XWPFDocument document = new XWPFDocument(is)) {
            
            StringBuilder fullText = new StringBuilder();
            List<DocumentSection> sections = new ArrayList<>();
            List<TableContent> tables = new ArrayList<>();
            
            // 提取段落
            List<XWPFParagraph> paragraphs = document.getParagraphs();
            int sectionIndex = 0;
            
            for (XWPFParagraph para : paragraphs) {
                String text = para.getText().trim();
                if (text.isEmpty()) continue;
                
                DocumentSection section = new DocumentSection();
                section.setContent(text);
                section.setSectionIndex(sectionIndex++);
                
                // 检测标题样式
                String style = para.getStyle();
                if (style != null && style.contains("Heading")) {
                    section.setSectionType("heading");
                    section.setLevel(extractHeadingLevel(style));
                } else {
                    section.setSectionType("paragraph");
                }
                
                sections.add(section);
                fullText.append(text).append("\n");
            }
            
            // 提取表格
            List<XWPFTable> wordTables = document.getTables();
            int tableIndex = 0;
            for (XWPFTable table : wordTables) {
                TableContent tableContent = extractWordTable(table, tableIndex++);
                tables.add(tableContent);
                
                // 将表格内容添加到文本中
                fullText.append("\n[表格 ").append(tableIndex).append("]\n");
                fullText.append(tableContent.toMarkdown()).append("\n");
            }
            
            content.setText(fullText.toString());
            content.setStructuredSections(sections);
            content.setTables(tables);
        }
        
        return content;
    }

    /**
     * 提取 Word 表格
     */
    private TableContent extractWordTable(XWPFTable table, int index) {
        TableContent tableContent = new TableContent();
        tableContent.setTableIndex(index);
        
        List<String[]> rows = new ArrayList<>();
        for (XWPFTableRow row : table.getRows()) {
            List<String> cells = new ArrayList<>();
            for (XWPFTableCell cell : row.getTableCells()) {
                cells.add(cell.getText().trim());
            }
            rows.add(cells.toArray(new String[0]));
        }
        
        tableContent.setRows(rows);
        if (!rows.isEmpty()) {
            tableContent.setHeaderRow(rows.get(0));
            tableContent.setColumnCount(rows.get(0).length);
        }
        
        return tableContent;
    }

    /**
     * Excel 内容提取（增强版）
     */
    private EnhancedDocumentContent extractExcelContent(MultipartFile file, EnhancedDocumentContent content) throws Exception {
        try (InputStream is = file.getInputStream();
             Workbook workbook = new XSSFWorkbook(is)) {
            
            StringBuilder fullText = new StringBuilder();
            List<TableContent> tables = new ArrayList<>();
            
            int sheetCount = workbook.getNumberOfSheets();
            
            for (int sheetIndex = 0; sheetIndex < sheetCount; sheetIndex++) {
                Sheet sheet = workbook.getSheetAt(sheetIndex);
                String sheetName = sheet.getSheetName();
                
                fullText.append("## 工作表: ").append(sheetName).append("\n\n");
                
                TableContent tableContent = new TableContent();
                tableContent.setTableName(sheetName);
                tableContent.setTableIndex(sheetIndex);
                
                List<String[]> rows = new ArrayList<>();
                int maxCols = 0;
                
                for (Row row : sheet) {
                    List<String> cells = new ArrayList<>();
                    int lastCol = row.getLastCellNum();
                    maxCols = Math.max(maxCols, lastCol);
                    
                    for (int colIndex = 0; colIndex < lastCol; colIndex++) {
                        Cell cell = row.getCell(colIndex);
                        String cellValue = getCellValueAsString(cell);
                        cells.add(cellValue);
                    }
                    rows.add(cells.toArray(new String[0]));
                }
                
                tableContent.setRows(rows);
                tableContent.setColumnCount(maxCols);
                if (!rows.isEmpty()) {
                    tableContent.setHeaderRow(rows.get(0));
                }
                tables.add(tableContent);
                
                // 转换为 Markdown 格式
                fullText.append(tableContent.toMarkdown()).append("\n\n");
            }
            
            content.setText(fullText.toString());
            content.setTables(tables);
            content.setSheetCount(sheetCount);
        }
        
        return content;
    }

    /**
     * 获取单元格值
     */
    private String getCellValueAsString(Cell cell) {
        if (cell == null) return "";
        
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue().trim();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getDateCellValue().toString();
                }
                double num = cell.getNumericCellValue();
                if (num == Math.floor(num)) {
                    return String.valueOf((long) num);
                }
                return String.valueOf(num);
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                try {
                    return cell.getStringCellValue();
                } catch (Exception e) {
                    return String.valueOf(cell.getNumericCellValue());
                }
            default:
                return "";
        }
    }

    /**
     * PPT 内容提取（增强版）
     */
    private EnhancedDocumentContent extractPptContent(MultipartFile file, EnhancedDocumentContent content) throws Exception {
        try (InputStream is = file.getInputStream();
             XMLSlideShow ppt = new XMLSlideShow(is)) {
            
            StringBuilder fullText = new StringBuilder();
            List<DocumentSection> sections = new ArrayList<>();
            List<TableContent> tables = new ArrayList<>();
            
            List<XSLFSlide> slides = ppt.getSlides();
            int slideCount = slides.size();
            content.setPageCount(slideCount);
            
            int sectionIndex = 0;
            int tableIndex = 0;
            
            for (int i = 0; i < slideCount; i++) {
                XSLFSlide slide = slides.get(i);
                String slideTitle = getSlideTitle(slide);
                
                fullText.append("## 幻灯片 ").append(i + 1);
                if (slideTitle != null && !slideTitle.isEmpty()) {
                    fullText.append(": ").append(slideTitle);
                }
                fullText.append("\n\n");
                
                DocumentSection slideSection = new DocumentSection();
                slideSection.setSectionIndex(sectionIndex++);
                slideSection.setPageIndex(i);
                slideSection.setSectionType("slide");
                slideSection.setContent(slideTitle != null ? slideTitle : "幻灯片 " + (i + 1));
                sections.add(slideSection);
                
                // 遍历所有形状
                for (org.apache.poi.xslf.usermodel.XSLFShape shape : slide.getShapes()) {
                    // 处理文本形状
                    if (shape instanceof XSLFTextShape) {
                        XSLFTextShape textShape = (XSLFTextShape) shape;
                        StringBuilder shapeText = new StringBuilder();
                        for (XSLFTextParagraph para : textShape.getTextParagraphs()) {
                            String text = para.getText().trim();
                            if (!text.isEmpty()) {
                                shapeText.append(text).append("\n");
                            }
                        }
                        
                        if (shapeText.length() > 0) {
                            String text = shapeText.toString().trim();
                            fullText.append(text).append("\n\n");
                            
                            DocumentSection section = new DocumentSection();
                            section.setSectionIndex(sectionIndex++);
                            section.setPageIndex(i);
                            section.setSectionType("paragraph");
                            section.setContent(text);
                            sections.add(section);
                        }
                    }
                    // 处理表格
                    else if (shape instanceof XSLFTable) {
                        XSLFTable pptTable = (XSLFTable) shape;
                        TableContent tableContent = extractPptTable(pptTable, tableIndex++, i + 1);
                        tables.add(tableContent);
                        
                        fullText.append("[表格]\n");
                        fullText.append(tableContent.toMarkdown()).append("\n\n");
                    }
                }
            }
            
            content.setText(fullText.toString());
            content.setStructuredSections(sections);
            content.setTables(tables);
        }
        
        return content;
    }
    
    /**
     * 获取幻灯片标题
     */
    private String getSlideTitle(XSLFSlide slide) {
        // 尝试从标题占位符获取
        for (org.apache.poi.xslf.usermodel.XSLFShape shape : slide.getShapes()) {
            if (shape instanceof XSLFTextShape) {
                XSLFTextShape textShape = (XSLFTextShape) shape;
                String text = textShape.getText().trim();
                // 标题通常在顶部且文本较短
                if (!text.isEmpty() && text.length() < 100) {
                    return text;
                }
            }
        }
        return null;
    }
    
    /**
     * 提取 PPT 表格
     */
    private TableContent extractPptTable(XSLFTable table, int tableIndex, int slideIndex) {
        TableContent tableContent = new TableContent();
        tableContent.setTableIndex(tableIndex);
        tableContent.setTableName("幻灯片" + slideIndex + "_表格" + (tableIndex + 1));
        
        List<String[]> rows = new ArrayList<>();
        int maxCols = 0;
        
        for (XSLFTableRow row : table.getRows()) {
            List<String> cells = new ArrayList<>();
            int colCount = row.getCells().size();
            maxCols = Math.max(maxCols, colCount);
            
            for (XSLFTableCell cell : row.getCells()) {
                cells.add(cell.getText().trim());
            }
            rows.add(cells.toArray(new String[0]));
        }
        
        tableContent.setRows(rows);
        tableContent.setColumnCount(maxCols);
        if (!rows.isEmpty()) {
            tableContent.setHeaderRow(rows.get(0));
        }
        
        return tableContent;
    }

    /**
     * Markdown 内容提取（增强版）
     */
    private EnhancedDocumentContent extractMarkdownContent(MultipartFile file, EnhancedDocumentContent content) throws Exception {
        try (InputStream is = file.getInputStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            
            StringBuilder fullText = new StringBuilder();
            List<DocumentSection> sections = new ArrayList<>();
            
            String line;
            int sectionIndex = 0;
            Pattern headingPattern = Pattern.compile("^(#{1,6})\\s+(.+)$");
            Pattern codeBlockPattern = Pattern.compile("^```(\\w*)$");
            boolean inCodeBlock = false;
            StringBuilder codeBlock = new StringBuilder();
            String codeLanguage = "";
            
            while ((line = reader.readLine()) != null) {
                Matcher headingMatcher = headingPattern.matcher(line);
                
                if (codeBlockPattern.matcher(line).matches()) {
                    if (inCodeBlock) {
                        // 结束代码块
                        DocumentSection section = new DocumentSection();
                        section.setContent(codeBlock.toString());
                        section.setSectionType("code");
                        section.setLanguage(codeLanguage);
                        section.setSectionIndex(sectionIndex++);
                        sections.add(section);
                        fullText.append("```\n").append(codeBlock).append("```\n\n");
                        codeBlock = new StringBuilder();
                        inCodeBlock = false;
                    } else {
                        // 开始代码块
                        inCodeBlock = true;
                        codeLanguage = codeBlockPattern.matcher(line).matches() ? line.substring(3) : "";
                    }
                    continue;
                }
                
                if (inCodeBlock) {
                    codeBlock.append(line).append("\n");
                    continue;
                }
                
                if (headingMatcher.matches()) {
                    DocumentSection section = new DocumentSection();
                    int level = headingMatcher.group(1).length();
                    section.setLevel(level);
                    section.setContent(headingMatcher.group(2));
                    section.setSectionType("heading");
                    section.setSectionIndex(sectionIndex++);
                    sections.add(section);
                    
                    fullText.append(line).append("\n\n");
                } else {
                    fullText.append(line).append("\n");
                }
            }
            
            content.setText(fullText.toString());
            content.setStructuredSections(sections);
        }
        
        return content;
    }

    /**
     * CSV 内容提取
     */
    private EnhancedDocumentContent extractCsvContent(MultipartFile file, EnhancedDocumentContent content) throws Exception {
        try (InputStream is = file.getInputStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            
            TableContent tableContent = new TableContent();
            List<String[]> rows = new ArrayList<>();
            
            String line;
            while ((line = reader.readLine()) != null) {
                String[] cells = parseCsvLine(line);
                rows.add(cells);
            }
            
            tableContent.setRows(rows);
            if (!rows.isEmpty()) {
                tableContent.setHeaderRow(rows.get(0));
                tableContent.setColumnCount(rows.get(0).length);
            }
            
            content.setText(tableContent.toMarkdown());
            content.setTables(List.of(tableContent));
        }
        
        return content;
    }

    /**
     * 解析 CSV 行
     */
    private String[] parseCsvLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                cells.add(current.toString().trim());
                current = new StringBuilder();
            } else {
                current.append(c);
            }
        }
        cells.add(current.toString().trim());
        
        return cells.toArray(new String[0]);
    }

    /**
     * 纯文本内容提取
     */
    private EnhancedDocumentContent extractTextContent(MultipartFile file, EnhancedDocumentContent content) throws Exception {
        try (InputStream is = file.getInputStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            
            StringBuilder fullText = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                fullText.append(line).append("\n");
            }
            
            content.setText(fullText.toString());
            content.setStructuredSections(parseIntoSections(fullText.toString()));
        }
        
        return content;
    }

    /**
     * HTML 内容提取
     */
    private EnhancedDocumentContent extractHtmlContent(MultipartFile file, EnhancedDocumentContent content) throws Exception {
        // 使用 Tika 处理 HTML
        String text = basicProcessor.extractContent(file);
        content.setText(text);
        content.setStructuredSections(parseIntoSections(text));
        return content;
    }

    /**
     * 将文本解析为段落
     */
    private List<DocumentSection> parseIntoSections(String text) {
        List<DocumentSection> sections = new ArrayList<>();
        String[] paragraphs = text.split("\\n\\s*\\n");
        
        int index = 0;
        for (String para : paragraphs) {
            para = para.trim();
            if (!para.isEmpty()) {
                DocumentSection section = new DocumentSection();
                section.setContent(para);
                section.setSectionType("paragraph");
                section.setSectionIndex(index++);
                sections.add(section);
            }
        }
        
        return sections;
    }

    /**
     * 检测标题层级
     */
    private void detectHeaders(EnhancedDocumentContent content) {
        List<DocumentSection> sections = content.getStructuredSections();
        if (sections == null || sections.isEmpty()) return;
        
        // 简单的标题检测：短文本、数字开头、特定关键词
        Pattern headerPattern = Pattern.compile("^[一二三四五六七八九十]+[、.\\s]|^[0-9]+[.．\\s]|第[一二三四五六七八九十0-9]+[章节]");
        
        for (DocumentSection section : sections) {
            String text = section.getContent();
            if (text == null) continue;
            
            // 获取第一行
            String firstLine = text.split("\\n")[0];
            
            if (firstLine.length() < 50 && headerPattern.matcher(firstLine).find()) {
                section.setSectionType("heading");
                section.setLevel(1);
            }
        }
    }

    /**
     * 提取标题级别
     */
    private int extractHeadingLevel(String style) {
        if (style == null) return 0;
        
        try {
            // 提取数字，如 "Heading1" -> 1
            Pattern pattern = Pattern.compile("\\d+");
            Matcher matcher = pattern.matcher(style);
            if (matcher.find()) {
                return Integer.parseInt(matcher.group());
            }
        } catch (Exception e) {
            // ignore
        }
        
        return 1;
    }

    /**
     * 获取文件扩展名
     */
    private String getFileExtension(String filename) {
        if (filename == null) return "";
        int lastDot = filename.lastIndexOf('.');
        if (lastDot > 0) {
            return filename.substring(lastDot + 1);
        }
        return "";
    }

    // ============ 内部类 ============

    /**
     * 增强版文档内容
     */
    @lombok.Data
    public static class EnhancedDocumentContent {
        private String filename;
        private String fileType;
        private long fileSize;
        private String text;
        private Integer pageCount;
        private Integer sheetCount;
        private List<DocumentSection> structuredSections;
        private List<TableContent> tables;
        private Map<String, Object> metadata;
        private String parseError;
    }

    /**
     * 文档段落
     */
    @lombok.Data
    public static class DocumentSection {
        private int sectionIndex;
        private Integer pageIndex;
        private String sectionType; // heading, paragraph, code, page, table
        private Integer level;      // 标题级别 1-6
        private String content;
        private String language;    // 代码块语言
    }

    /**
     * 表格内容
     */
    @lombok.Data
    public static class TableContent {
        private int tableIndex;
        private String tableName;
        private int columnCount;
        private String[] headerRow;
        private List<String[]> rows;

        /**
         * 转换为 Markdown 表格格式
         */
        public String toMarkdown() {
            if (rows == null || rows.isEmpty()) return "";
            
            StringBuilder sb = new StringBuilder();
            
            // 表头
            if (headerRow != null && headerRow.length > 0) {
                sb.append("| ");
                for (String cell : headerRow) {
                    sb.append(escapeMarkdown(cell)).append(" | ");
                }
                sb.append("\n");
                
                // 分隔符
                sb.append("|");
                for (int i = 0; i < headerRow.length; i++) {
                    sb.append(" --- |");
                }
                sb.append("\n");
                
                // 数据行（跳过表头）
                for (int i = 1; i < rows.size(); i++) {
                    String[] row = rows.get(i);
                    sb.append("| ");
                    for (int j = 0; j < headerRow.length; j++) {
                        String cell = j < row.length ? row[j] : "";
                        sb.append(escapeMarkdown(cell)).append(" | ");
                    }
                    sb.append("\n");
                }
            } else {
                // 没有表头，所有行作为数据
                for (String[] row : rows) {
                    sb.append("| ");
                    for (String cell : row) {
                        sb.append(escapeMarkdown(cell)).append(" | ");
                    }
                    sb.append("\n");
                }
            }
            
            return sb.toString();
        }

        private String escapeMarkdown(String text) {
            if (text == null) return "";
            return text.replace("|", "\\|").replace("\n", " ").replace("\r", "");
        }
    }
}
