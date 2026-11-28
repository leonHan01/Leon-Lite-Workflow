package com.leon.workflow.controller;

import com.leon.workflow.service.MusicCommentService;
import com.leon.workflow.service.MusicCommentService.Change;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/music/tracks/{trackId}/comments")
public class MusicCommentController {
    private final MusicCommentService comments;

    public MusicCommentController(MusicCommentService comments) {
        this.comments = comments;
    }

    @GetMapping
    public ResponseEntity<List<Change>> list(@PathVariable UUID trackId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(comments.list(trackId));
    }

    @PostMapping
    public ResponseEntity<List<Change>> synchronize(@PathVariable UUID trackId, @RequestBody List<Change> changes) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(comments.synchronize(trackId, changes));
    }
}
