package com.example.demo.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "study_configs")
@Getter
@Setter
public class StudyConfigEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserEntity user;

    @Column(name = "subjects_per_day", nullable = false)
    private Integer subjectsPerDay = 3;

    @jakarta.validation.constraints.Min(1)
    @jakarta.validation.constraints.Max(5)
    @Column(name = "reviews_per_day", nullable = false)
    private Integer reviewsPerDay = 3;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "study_config_weekdays", joinColumns = @JoinColumn(name = "study_config_id"))
    @Column(name = "day_of_week")
    @Enumerated(EnumType.STRING)
    private Set<DayOfWeek> availableWeekDays = new HashSet<>();

    @Column(name = "weekly_mock_enabled")
    private Boolean weeklyMockEnabled = true;

    @Column(name = "weekly_simulation_day")
    @Enumerated(EnumType.STRING)
    private DayOfWeek weeklySimulationDay;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
