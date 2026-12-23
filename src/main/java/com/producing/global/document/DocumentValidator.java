package com.producing.global.document;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.tika.Tika;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class DocumentValidator {
    private final LimitProperties limitProperties;
    private final Tika tika = new Tika();

    public record ValidatedUpload(
            SourceType sourceType,
            String mimeType,
            Long sizeBytes,
            String checksumSha256) {

    }

    public ValidatedUpload validate(MultipartFile file) {
        if (file.isEmpty()) {
            throw invalid("The uploaded file is empty");

        }

        if (file.getSize() > limitProperties.maxFileBytes()) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "The uploaded file is too large");

        }
        if (!"pdf".equals(extensionOf(file.getOriginalFilename()))) {
            throw invalid("The uploaded file is not a PDF file");

        }

        String detectedMime = detectMime(file);
        if (!"application/pdf".equals(detectedMime)) {
            throw invalid("the file`s content doesn`t match its extension");
        }

        assertReadablePdf(file);

        String checksum = sha256(file);

        ValidatedUpload validatedUpload = new ValidatedUpload(
                SourceType.PDF, detectedMime, file.getSize(), checksum);
       
        return validatedUpload;
    }

    private String detectMime(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            return tika.detect(in, file.getOriginalFilename());

        } catch (IOException ioe) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "could not read uploaded file", ioe);
        }
    }

    private String extensionOf(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf(".") + 1).toLowerCase(Locale.ROOT);

    }

    private void assertReadablePdf(MultipartFile file) {
        try (PDDocument document = Loader.loadPDF(file.getBytes())) {
            if (document.isEncrypted()) {
                throw invalid("this pdf is password protected");
            }
            if (document.getNumberOfPages() > limitProperties.maxPdfPages()) {
                throw invalid("this pdf has more than " + limitProperties.maxPdfPages() + " pages");
            }
        } catch (InvalidPasswordException e) {
            throw invalid("this pdf is password protected");
        } catch (IOException e) {
            throw invalid("this pdf is corrupted or unreadable");
        }
    }

    private String sha256(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {

            MessageDigest digest = MessageDigest.getInstance(
                    "SHA-256");
            try (DigestInputStream digestInputStream = new DigestInputStream(in, digest)) {
                digestInputStream.transferTo(
                        OutputStream.nullOutputStream());

            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "could not read uploaded file", e);
        }
    }

    private ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, message);
    }

}
