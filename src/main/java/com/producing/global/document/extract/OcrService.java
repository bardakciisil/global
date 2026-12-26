package com.producing.global.document.extract;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.producing.global.config.OcrProperties;

/** Reads text from page images with the Tesseract command line program. */
@Component
public class OcrService {

    private static final Logger log = LoggerFactory.getLogger(OcrService.class);
    private static final long PAGE_TIMEOUT_SECONDS = 90;

    private final OcrProperties properties;
    private final boolean available;

    public OcrService(OcrProperties properties) {
        this.properties = properties;
        this.available = isInstalled();
        if (!available) {
            log.warn("Tesseract was not found: scanned PDFs cannot be read on this machine");
        }
    }

    public boolean isAvailable() {
        return available;
    }

    public String read(BufferedImage page) throws IOException {
        Path image = Files.createTempFile("ocr", ".png");
        Path text = Files.createTempFile("ocr", ".txt");
        try {
            ImageIO.write(page, "png", image.toFile());

            ProcessBuilder builder = new ProcessBuilder(properties.command(), image.toString(), "stdout",
                    "-l", properties.languages(), "--dpi", String.valueOf(PdfTextExtractor.OCR_DPI))
                    .redirectOutput(text.toFile())
                    .redirectError(ProcessBuilder.Redirect.DISCARD);
            // Documents are already processed in parallel; more threads would only compete.
            builder.environment().put("OMP_THREAD_LIMIT", "1");

            Process process = builder.start();
            try {
                if (!process.waitFor(PAGE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    throw new IOException("Text recognition took too long");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Text recognition was interrupted", e);
            } finally {
                process.destroyForcibly();
            }
            if (process.exitValue() != 0) {
                throw new IOException("Tesseract failed with exit code " + process.exitValue());
            }
            return Files.readString(text, StandardCharsets.UTF_8);
        } finally {
            Files.deleteIfExists(image);
            Files.deleteIfExists(text);
        }
    }

    private boolean isInstalled() {
        try {
            File nowhere = new File(System.getProperty("os.name").startsWith("Windows") ? "NUL" : "/dev/null");
            Process process = new ProcessBuilder(properties.command(), "--version")
                    .redirectErrorStream(true).redirectOutput(nowhere).start();
            return process.waitFor(10, TimeUnit.SECONDS) && process.exitValue() == 0;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

}
