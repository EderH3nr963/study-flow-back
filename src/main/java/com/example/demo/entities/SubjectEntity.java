package com.example.demo.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "subjects", indexes = @Index(columnList = "user_id"))
@Getter
@Setter
public class SubjectEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "priority", nullable = false)
    @jakarta.validation.constraints.Min(1)
    @jakarta.validation.constraints.Max(3)
    private Integer priority = 3;

    @Column(name = "active", nullable = false)
    private Boolean active = true;

    @Column(name = "estimated_duration")
    private Integer estimatedDuration;

    @Column(name = "sort_order")
    private Integer order;

    @Column(name = "color", nullable = false, length = 7)
    @Pattern(regexp = "^#([A-Fa-f0-9]{6})$", message = "Cor deve ser um código hexadecimal válido (ex: #FF5733)")
    private String color = "#000000";

    @OneToMany(mappedBy = "subject", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Set<TopicEntity> topics = new HashSet<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum PriorityLevel {
        LOW(1), MEDIUM(2), HIGH(3);
        private final int value;
        PriorityLevel(int value) { this.value = value; }
        public int getValue() { return value; }
    }
}
