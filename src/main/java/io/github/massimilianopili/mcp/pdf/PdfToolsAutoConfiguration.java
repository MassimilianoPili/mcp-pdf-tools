package io.github.massimilianopili.mcp.pdf;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

@AutoConfiguration
@ConditionalOnProperty(name = "mcp.pdf.enabled", havingValue = "true")
@EnableConfigurationProperties(PdfProperties.class)
@Import({PdfSourceResolver.class, PdfTools.class})
public class PdfToolsAutoConfiguration {
}
