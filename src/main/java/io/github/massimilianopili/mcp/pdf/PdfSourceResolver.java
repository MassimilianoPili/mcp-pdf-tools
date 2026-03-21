package io.github.massimilianopili.mcp.pdf;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

@Component
@ConditionalOnProperty(name = "mcp.pdf.enabled", havingValue = "true")
public class PdfSourceResolver {

    private static final Logger log = LoggerFactory.getLogger(PdfSourceResolver.class);

    private final PdfProperties props;
    private final WebClient webClient;

    public PdfSourceResolver(PdfProperties props) {
        this.props = props;
        this.webClient = WebClient.builder()
                .codecs(c -> c.defaultCodecs().maxInMemorySize((int) props.getMaxFileSize()))
                .build();
    }

    public Mono<byte[]> resolve(String source) {
        if (source == null || source.isBlank()) {
            return Mono.error(new IllegalArgumentException("Source is required"));
        }

        // URL
        if (source.startsWith("http://") || source.startsWith("https://")) {
            return webClient.get()
                    .uri(source)
                    .retrieve()
                    .bodyToMono(byte[].class)
                    .flatMap(this::checkSize);
        }

        // Base64
        if (source.startsWith("data:") || isBase64(source)) {
            return Mono.fromCallable(() -> {
                String b64 = source.startsWith("data:") ?
                        source.substring(source.indexOf(",") + 1) : source;
                return Base64.getDecoder().decode(b64);
            }).subscribeOn(Schedulers.boundedElastic()).flatMap(this::checkSize);
        }

        // Filesystem path
        return Mono.fromCallable(() -> {
            Path path = Path.of(source);
            if (!path.isAbsolute() && props.getBasePath() != null) {
                path = Path.of(props.getBasePath()).resolve(path);
            }
            if (!Files.exists(path)) {
                throw new IllegalArgumentException("File not found: " + path);
            }
            return Files.readAllBytes(path);
        }).subscribeOn(Schedulers.boundedElastic()).flatMap(this::checkSize);
    }

    public InputStream toInputStream(byte[] data) {
        return new ByteArrayInputStream(data);
    }

    private Mono<byte[]> checkSize(byte[] data) {
        if (data.length > props.getMaxFileSize()) {
            return Mono.error(new IllegalArgumentException(
                    "File too large: " + data.length + " bytes (max: " + props.getMaxFileSize() + ")"));
        }
        return Mono.just(data);
    }

    private boolean isBase64(String s) {
        if (s.length() < 100) return false;
        return s.matches("^[A-Za-z0-9+/=\\s]+$");
    }
}
