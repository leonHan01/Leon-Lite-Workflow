package com.leon.workflow.dao.repository;

import com.leon.workflow.dao.entity.MusicTrackComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface MusicTrackCommentRepository extends JpaRepository<MusicTrackComment, String> {
    List<MusicTrackComment> findByTrack_Id(String trackId);

    interface TrackCount {
        String getTrackId();
        long getCommentCount();
    }

    @Query("select c.track.id as trackId, count(c) as commentCount from MusicTrackComment c where c.text is not null group by c.track.id")
    List<TrackCount> countActiveByTrack();
}
