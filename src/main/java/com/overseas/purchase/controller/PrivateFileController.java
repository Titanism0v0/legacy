package com.overseas.purchase.controller;

import com.overseas.purchase.entity.UploadAsset;
import com.overseas.purchase.service.PrivateUploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.nio.file.Files;
import java.nio.file.Path;

@RestController
@RequestMapping("/private-file")
@RequiredArgsConstructor
public class PrivateFileController {

    private final PrivateUploadService privateUploadService;

    @GetMapping("/{assetId}")
    public ResponseEntity<Resource> readPrivateFile(@PathVariable Long assetId,
                                                    @RequestParam(required = false) Long orderId,
                                                    HttpServletRequest request) {
        UploadAsset asset = privateUploadService.findActive(assetId);
        if (asset == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        Long userId = (Long) request.getAttribute("userId");
        String role = (String) request.getAttribute("role");
        if (!privateUploadService.canRead(asset, userId, role, orderId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        Path path = privateUploadService.resolveFile(asset);
        if (!Files.isRegularFile(path)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        MediaType mediaType = MediaTypeFactory.getMediaType(path.getFileName().toString())
                .orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .contentType(mediaType)
                .body(new FileSystemResource(path));
    }
}
