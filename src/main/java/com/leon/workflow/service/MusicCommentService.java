package com.leon.workflow.service;

import com.leon.workflow.dao.entity.MusicTrack;
import com.leon.workflow.dao.entity.MusicTrackComment;
import com.leon.workflow.dao.repository.MusicTrackCommentRepository;
import com.leon.workflow.dao.repository.MusicTrackRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class MusicCommentService {
    private final MusicTrackRepository tracks;
    private final MusicTrackCommentRepository comments;

    public MusicCommentService(MusicTrackRepository tracks, MusicTrackCommentRepository comments) {
        this.tracks = tracks;
        this.comments = comments;
    }

    public record Change(UUID id, String text, double createdAt, int version, UUID mutationId) {}

    @Transactional(readOnly = true)
    public Map<String, Long> countsByTrack() {
        return comments.countActiveByTrack().stream().collect(Collectors.toMap(
                MusicTrackCommentRepository.TrackCount::getTrackId,
                MusicTrackCommentRepository.TrackCount::getCommentCount));
    }

    @Transactional(readOnly = true)
    public List<Change> list(UUID trackId) {
        List<MusicTrackComment> values = comments.findByTrack_Id(trackId.toString());
        if (values.isEmpty() && !tracks.existsById(trackId.toString())) throw missingTrack();
        return response(values);
    }

    @Transactional
    public List<Change> synchronize(UUID trackId, List<Change> changes) {
        if (changes == null || changes.isEmpty() || changes.size() > 100)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expected 1–100 comment changes");
        for (Change change : changes) {
            if (change == null || change.id() == null || change.mutationId() == null || change.version() < 1
                    || !Double.isFinite(change.createdAt()) || (change.text() != null && change.text().isBlank()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid comment change");
        }
        MusicTrack track = tracks.lockById(trackId.toString()).orElseThrow(MusicCommentService::missingTrack);
        Map<String, MusicTrackComment> values = new HashMap<>();
        for (MusicTrackComment value : comments.findByTrack_Id(track.getId())) values.put(value.getCommentId(), value);

        for (Change change : changes) {
            String id = change.id().toString();
            MusicTrackComment current = values.get(id);
            if (current != null && !supersedes(change, current)) continue;
            if (current == null) {
                current = new MusicTrackComment();
                current.setId(track.getId() + ":" + id);
                current.setTrack(track);
                current.setCommentId(id);
                current.setCreatedAt(change.createdAt());
            }
            current.setText(change.text());
            current.setVersion(change.version());
            current.setMutationId(change.mutationId().toString());
            values.put(id, comments.save(current));
        }
        return response(values.values());
    }

    // A deletion is permanent for that ID. Replayed requests cannot undo a newer change.
    private boolean supersedes(Change change, MusicTrackComment current) {
        if ((change.text() == null) != (current.getText() == null)) return change.text() == null;
        if (change.version() != current.getVersion()) return change.version() > current.getVersion();
        return change.mutationId().toString().compareTo(current.getMutationId()) > 0;
    }

    private List<Change> response(Iterable<MusicTrackComment> values) {
        var result = new java.util.ArrayList<Change>();
        for (MusicTrackComment value : values) {
            result.add(new Change(UUID.fromString(value.getCommentId()), value.getText(), value.getCreatedAt(),
                    value.getVersion(), UUID.fromString(value.getMutationId())));
        }
        result.sort(Comparator.comparingDouble(Change::createdAt).thenComparing(Change::id));
        return result;
    }

    private static ResponseStatusException missingTrack() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Song does not exist");
    }
}
