package com.example.demo.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "topics", indexes = {
        @Index(columnList = "subject_id")
})
@Getter
@Setter
public class TopicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_id", nullable = false)
    private SubjectEntity subject;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "sort_order")
    private Integer order;

    @Column(name = "priority")
    private Integer priority;

    @Column(name = "active", nullable = false)
    private Boolean active = true;

    @Column(name = "studied", nullable = false)
    private boolean studied = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public boolean isMainTopic() {
        return true;
    }

    public boolean isSubtopic() {
        return false;
    }

    public boolean isStudied() {
        return studied;
    }

    public boolean isStudiedByUser(UUID userId) {
        // In a real implementation, this would check if there's a session for this user and topic
        // For simplicity, we'll assume the 'studied' field is set directly by the service
        return studied;
    }
}