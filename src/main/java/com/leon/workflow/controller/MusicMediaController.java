package com.leon.workflow.controller;

import com.leon.workflow.service.MusicMediaService;
import com.leon.workflow.service.MusicMediaService.Entry;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/music/tracks/{trackId}/media")
public class MusicMediaController {
    private final MusicMediaService media;

    public MusicMediaController(MusicMediaService media) { this.media = media; }

    @GetMapping
    public ResponseEntity<List<Entry>> list(@PathVariable UUID trackId) throws IOException {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(media.list(trackId));
    }

    @PutMapping(value = "/{kind}/{id}", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<Void> put(@PathVariable UUID trackId, @PathVariable String kind, @PathVariable String id,
                                    @RequestParam String name, @RequestHeader("X-Content-SHA256") String sha256,
                                    HttpServletRequest request) throws IOException {
        media.put(trackId, kind, id, name, sha256, request.getContentLengthLong(), request.getInputStream());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{kind}/{id}/{sha256}")
    public ResponseEntity<Resource> get(@PathVariable UUID trackId, @PathVariable String kind,
                                        @PathVariable String id, @PathVariable String sha256) throws IOException {
        var content = media.content(trackId, kind, id, sha256);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore()).body(new FileSystemResource(content.file()));
    }
}
