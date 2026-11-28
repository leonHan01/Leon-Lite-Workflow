package com.leon.workflow.dao.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Getter
@Setter
@Table(name = "music_track_comment", indexes = @Index(columnList = "track_id"))
public class MusicTrackComment {
    @Id @Column(length = 73) private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "track_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private MusicTrack track;

    @Column(nullable = false, length = 36) private String commentId;
    @Column(nullable = false, length = 36) private String mutationId;
    private int version;
    private double createdAt;
    @Lob private String text;
}
