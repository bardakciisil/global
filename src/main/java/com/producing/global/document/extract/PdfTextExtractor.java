package com.producing.global.document.extract;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import com.producing.global.config.OcrProperties;
import com.producing.global.document.IngestionException;

import lombok.RequiredArgsConstructor;

/** Reads the text of every page. Pages that are only a scanned image go through OCR. */
@Component
@RequiredArgsConstructor
public class PdfTextExtractor {

    static final int OCR_DPI = 300;

    // Scanners often add a short stamp or page number as real text.
    private static final int SCANNED_PAGE_MAX_CHARS = 30;
    private static final int MAX_IMAGE_SIDE = 5000;

    private final OcrService ocrService;
    private final OcrProperties ocrProperties;

    public ExtractionResult extract(InputStream inputStream) throws IOException {
        try (PDDocument document = Loader.loadPDF(inputStream.readAllBytes())) {
            if (document.isEncrypted()) {
                throw new IOException("PDF is encrypted");
            }

            int pageCount = document.getNumberOfPages();
            PDFTextStripper stripper = new PDFTextStripper();
            List<String> pages = new ArrayList<>(pageCount);
            List<Integer> scanned = new ArrayList<>();

            for (int page = 0; page < pageCount; page++) {
                stripper.setStartPage(page + 1);
                stripper.setEndPage(page + 1);
                String text = clean(stripper.getText(document));
                pages.add(text);
                if (text.strip().length() <= SCANNED_PAGE_MAX_CHARS && hasImage(document.getPage(page))) {
                    scanned.add(page);
                }
            }

            readScannedPages(document, pages, scanned);

            return ExtractionResult.of(String.join("\f", pages), pageCount);
        } catch (InvalidPasswordException e) {
            throw new IOException("PDF is password protected", e);
        }
    }

    private void readScannedPages(PDDocument document, List<String> pages, List<Integer> scanned)
            throws IOException {
        if (scanned.isEmpty() || !ocrService.isAvailable()) {
            return;
        }
        if (scanned.size() > ocrProperties.maxPages()) {
            throw new IngestionException("TOO_MANY_SCANNED_PAGES",
                    "This PDF has " + scanned.size() + " scanned pages. At most "
                            + ocrProperties.maxPages() + " can be read, please split it.");
        }

        PDFRenderer renderer = new PDFRenderer(document);
        renderer.setSubsamplingAllowed(true);
        for (int page : scanned) {
            BufferedImage image = renderer.renderImageWithDPI(page, dpi(document.getPage(page)), ImageType.GRAY);
            String text = clean(ocrService.read(image));
            if (text.strip().length() > pages.get(page).strip().length()) {
                pages.set(page, text);
            }
        }
    }

    /** Lowers the resolution of huge pages, which would otherwise use up the memory. */
    private float dpi(PDPage page) {
        PDRectangle box = page.getCropBox();
        float longestInches = Math.max(box.getWidth(), box.getHeight()) * page.getUserUnit() / 72f;
        return Math.min(OCR_DPI, MAX_IMAGE_SIDE / Math.max(longestInches, 1f));
    }

    private boolean hasImage(PDPage page) {
        PDResources resources = page.getResources();
        if (resources == null) {
            return false;
        }
        // Images may be nested in forms, so any drawable object counts.
        for (COSName ignored : resources.getXObjectNames()) {
            return true;
        }
        return false;
    }

    private String clean(String text) {
        // PostgreSQL cannot store NUL, and form feed marks our page breaks.
        return text.replace('\u0000', ' ').replace('\f', '\n');
    }

}
