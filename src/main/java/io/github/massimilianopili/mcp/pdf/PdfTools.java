package io.github.massimilianopili.mcp.pdf;

import io.github.massimilianopili.ai.reactive.annotation.ReactiveTool;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.ByteArrayOutputStream;
import java.util.*;

@Service
@ConditionalOnProperty(name = "mcp.pdf.enabled", havingValue = "true")
public class PdfTools {

    private final PdfSourceResolver resolver;

    public PdfTools(PdfSourceResolver resolver) {
        this.resolver = resolver;
    }

    @ReactiveTool(name = "pdf_extract_text",
          description = "Extracts text content from a PDF file. Source can be a file path, URL, or base64-encoded content.",
          timeoutMs = 120000)
    public Mono<Map<String, Object>> extractText(
            @ToolParam(description = "PDF source: file path, URL (http/https), or base64 string") String source,
            @ToolParam(description = "Start page number (1-based, default: 1)", required = false) Integer startPage,
            @ToolParam(description = "End page number (1-based, default: last page)", required = false) Integer endPage) {
        return resolver.resolve(source)
                .flatMap(data -> Mono.fromCallable(() -> {
                    try (PDDocument doc = Loader.loadPDF(data)) {
                        PDFTextStripper stripper = new PDFTextStripper();
                        int totalPages = doc.getNumberOfPages();
                        int start = (startPage != null && startPage > 0) ? startPage : 1;
                        int end = (endPage != null && endPage > 0) ? Math.min(endPage, totalPages) : totalPages;
                        stripper.setStartPage(start);
                        stripper.setEndPage(end);

                        String text = stripper.getText(doc);
                        Map<String, Object> result = new LinkedHashMap<>();
                        result.put("text", text);
                        result.put("totalPages", totalPages);
                        result.put("extractedPages", start + "-" + end);
                        result.put("charCount", text.length());
                        return result;
                    }
                }).subscribeOn(Schedulers.boundedElastic()))
                .onErrorResume(e -> Mono.just(Map.of("error", "Text extraction failed: " + e.getMessage())));
    }

    @ReactiveTool(name = "pdf_get_metadata",
          description = "Retrieves PDF metadata (title, author, subject, page count, creator, producer, dates)")
    public Mono<Map<String, Object>> getMetadata(
            @ToolParam(description = "PDF source: file path, URL, or base64 string") String source) {
        return resolver.resolve(source)
                .flatMap(data -> Mono.fromCallable(() -> {
                    try (PDDocument doc = Loader.loadPDF(data)) {
                        PDDocumentInformation info = doc.getDocumentInformation();
                        Map<String, Object> result = new LinkedHashMap<>();
                        result.put("pageCount", doc.getNumberOfPages());
                        result.put("title", info.getTitle());
                        result.put("author", info.getAuthor());
                        result.put("subject", info.getSubject());
                        result.put("keywords", info.getKeywords());
                        result.put("creator", info.getCreator());
                        result.put("producer", info.getProducer());
                        if (info.getCreationDate() != null) {
                            result.put("creationDate", info.getCreationDate().getTime().toString());
                        }
                        if (info.getModificationDate() != null) {
                            result.put("modificationDate", info.getModificationDate().getTime().toString());
                        }
                        result.put("fileSizeBytes", data.length);
                        return result;
                    }
                }).subscribeOn(Schedulers.boundedElastic()))
                .onErrorResume(e -> Mono.just(Map.of("error", "Metadata extraction failed: " + e.getMessage())));
    }

    @ReactiveTool(name = "pdf_list_pages",
          description = "Lists all pages with dimensions and rotation")
    public Mono<Map<String, Object>> listPages(
            @ToolParam(description = "PDF source: file path, URL, or base64 string") String source) {
        return resolver.resolve(source)
                .flatMap(data -> Mono.fromCallable(() -> {
                    try (PDDocument doc = Loader.loadPDF(data)) {
                        List<Map<String, Object>> pages = new ArrayList<>();
                        int i = 1;
                        for (PDPage page : doc.getPages()) {
                            PDRectangle box = page.getMediaBox();
                            Map<String, Object> p = new LinkedHashMap<>();
                            p.put("page", i++);
                            p.put("width", box.getWidth());
                            p.put("height", box.getHeight());
                            p.put("rotation", page.getRotation());
                            pages.add(p);
                        }
                        Map<String, Object> result = new LinkedHashMap<>();
                        result.put("totalPages", pages.size());
                        result.put("pages", pages);
                        return result;
                    }
                }).subscribeOn(Schedulers.boundedElastic()))
                .onErrorResume(e -> Mono.just(Map.of("error", "Page listing failed: " + e.getMessage())));
    }

    @ReactiveTool(name = "pdf_extract_links",
          description = "Extracts all hyperlinks (URLs) from a PDF")
    public Mono<Map<String, Object>> extractLinks(
            @ToolParam(description = "PDF source: file path, URL, or base64 string") String source) {
        return resolver.resolve(source)
                .flatMap(data -> Mono.fromCallable(() -> {
                    try (PDDocument doc = Loader.loadPDF(data)) {
                        List<Map<String, Object>> links = new ArrayList<>();
                        int pageNum = 1;
                        for (PDPage page : doc.getPages()) {
                            for (PDAnnotation ann : page.getAnnotations()) {
                                if (ann instanceof PDAnnotationLink link) {
                                    if (link.getAction() instanceof PDActionURI uriAction) {
                                        Map<String, Object> l = new LinkedHashMap<>();
                                        l.put("page", pageNum);
                                        l.put("url", uriAction.getURI());
                                        links.add(l);
                                    }
                                }
                            }
                            pageNum++;
                        }
                        Map<String, Object> result = new LinkedHashMap<>();
                        result.put("linkCount", links.size());
                        result.put("links", links);
                        return result;
                    }
                }).subscribeOn(Schedulers.boundedElastic()))
                .onErrorResume(e -> Mono.just(Map.of("error", "Link extraction failed: " + e.getMessage())));
    }

    @ReactiveTool(name = "pdf_split",
          description = "Extracts a page range from a PDF and returns it as base64-encoded PDF",
          timeoutMs = 120000)
    public Mono<Map<String, Object>> split(
            @ToolParam(description = "PDF source: file path, URL, or base64 string") String source,
            @ToolParam(description = "Start page (1-based)") Integer startPage,
            @ToolParam(description = "End page (1-based)") Integer endPage) {
        return resolver.resolve(source)
                .flatMap(data -> Mono.fromCallable(() -> {
                    try (PDDocument srcDoc = Loader.loadPDF(data);
                         PDDocument newDoc = new PDDocument()) {
                        int total = srcDoc.getNumberOfPages();
                        int start = Math.max(1, startPage) - 1;
                        int end = Math.min(endPage, total);

                        for (int i = start; i < end; i++) {
                            newDoc.addPage(srcDoc.getPage(i));
                        }

                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        newDoc.save(baos);
                        byte[] output = baos.toByteArray();

                        Map<String, Object> result = new LinkedHashMap<>();
                        result.put("pages", (start + 1) + "-" + end);
                        result.put("pageCount", end - start);
                        result.put("sizeBytes", output.length);
                        result.put("content", Base64.getEncoder().encodeToString(output));
                        result.put("encoding", "base64");
                        return result;
                    }
                }).subscribeOn(Schedulers.boundedElastic()))
                .onErrorResume(e -> Mono.just(Map.of("error", "PDF split failed: " + e.getMessage())));
    }

    @ReactiveTool(name = "pdf_search_text",
          description = "Searches for a text string in a PDF and returns page numbers where it appears")
    public Mono<Map<String, Object>> searchText(
            @ToolParam(description = "PDF source: file path, URL, or base64 string") String source,
            @ToolParam(description = "Text to search for (case-insensitive)") String query) {
        return resolver.resolve(source)
                .flatMap(data -> Mono.fromCallable(() -> {
                    try (PDDocument doc = Loader.loadPDF(data)) {
                        PDFTextStripper stripper = new PDFTextStripper();
                        String lowerQuery = query.toLowerCase();
                        List<Map<String, Object>> matches = new ArrayList<>();
                        int totalPages = doc.getNumberOfPages();

                        for (int i = 1; i <= totalPages; i++) {
                            stripper.setStartPage(i);
                            stripper.setEndPage(i);
                            String pageText = stripper.getText(doc);
                            String lowerText = pageText.toLowerCase();

                            int count = 0;
                            int idx = 0;
                            while ((idx = lowerText.indexOf(lowerQuery, idx)) != -1) {
                                count++;
                                idx += lowerQuery.length();
                            }

                            if (count > 0) {
                                Map<String, Object> m = new LinkedHashMap<>();
                                m.put("page", i);
                                m.put("occurrences", count);
                                matches.add(m);
                            }
                        }

                        Map<String, Object> result = new LinkedHashMap<>();
                        result.put("query", query);
                        result.put("totalPages", totalPages);
                        result.put("matchingPages", matches.size());
                        result.put("matches", matches);
                        return result;
                    }
                }).subscribeOn(Schedulers.boundedElastic()))
                .onErrorResume(e -> Mono.just(Map.of("error", "PDF search failed: " + e.getMessage())));
    }
}
