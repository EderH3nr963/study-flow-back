package com.example.demo.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Getter
@Builder
public class DashboardResponseDTO {

    private List<SubjectResponseDTO> subjects;

    private List<StudySessionResponseDTO> sessions;

    private CalendarProjectionResponseDTO calendarProjection;

    private Map<UUID, StudyTimeDTO> studyTimeBySubject;

    private List<StudyTimePointDTO> dailyStudyData;

    @Getter
    public static class StudyTimeDTO {
        private UUID subjectId;
        private String subjectName;
        private String color;
        private int totalMinutes;
        private int hours;
        private int minutes;
    }

    @Getter
    public static class StudyTimePointDTO {
        private String day;
        private int minutes;
    }
}