package com.leon.workflow.dao.repository;

import com.leon.workflow.dao.entity.MusicTrackComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MusicTrackCommentRepository extends JpaRepository<MusicTrackComment, String> {
    List<MusicTrackComment> findByTrack_Id(String trackId);
}
