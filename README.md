# MCP PDF Tools

Spring Boot starter providing 6 MCP tools for PDF processing via Apache PDFBox.

Supports multiple input sources: file path, URL, or base64-encoded content.

## Installation

```xml
<dependency>
    <groupId>io.github.massimilianopili</groupId>
    <artifactId>mcp-pdf-tools</artifactId>
    <version>0.1.0</version>
</dependency>
```

## Tools (6)

| Tool | Description |
|------|-------------|
| `pdf_extract_text` | Extracts text content (full or page range) |
| `pdf_get_metadata` | Retrieves metadata (title, author, pages, dates, size) |
| `pdf_list_pages` | Lists all pages with dimensions and rotation |
| `pdf_extract_links` | Extracts all hyperlinks with page numbers |
| `pdf_split` | Extracts page range as base64-encoded PDF |
| `pdf_search_text` | Searches text in PDF, returns matching pages with occurrence count |

## Configuration

| Environment Variable | Property | Default | Description |
|---------------------|----------|---------|-------------|
| `MCP_PDF_ENABLED` | `mcp.pdf.enabled` | `false` | Enable PDF tools |
| `MCP_PDF_MAX_FILE_SIZE` | `mcp.pdf.max-file-size` | `52428800` | Max file size in bytes (50 MB) |
| `MCP_PDF_BASE_PATH` | `mcp.pdf.base-path` | — | Base directory for relative file paths |

### Example

```properties
MCP_PDF_ENABLED=true
MCP_PDF_BASE_PATH=/data/documents
```

## Input Sources

Each tool accepts a `source` parameter that can be:
- **File path**: `/data/papers/document.pdf` (absolute or relative to `basePath`)
- **URL**: `https://example.com/document.pdf`
- **Base64**: Raw base64 string or data URI (`data:application/pdf;base64,...`)

## How It Works

- Uses Apache PDFBox 3.0 for PDF parsing (pure Java, no native dependencies)
- All PDFBox operations are blocking → wrapped in `Mono.fromCallable()` on `boundedElastic` scheduler
- File size validated before processing
- URL downloads use WebClient with configurable max size

## Requirements

- Java 21+
- Spring Boot 3.4+
- Spring AI 1.0+
- [spring-ai-reactive-tools](https://github.com/massimilianopili/spring-ai-reactive-tools) 0.3.0+

## License

Apache License 2.0
