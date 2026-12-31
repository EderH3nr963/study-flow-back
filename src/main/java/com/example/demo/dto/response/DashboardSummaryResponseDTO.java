package com.example.demo.dto.response;

import com.example.demo.dto.response.SubjectResponseDTO;
import com.example.demo.dto.response.StudySessionResponseDTO;
import com.example.demo.dto.response.CalendarProjectionResponseDTO;
import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Resposta consolidada para o dashboard, contendo todos os dados necessários em uma única chamada.
 * Este DTO é projetado para substituir múltiplas chamadas separadas atualmente feitas pelo frontend.
 */
@Getter
@Builder
public class DashboardSummaryResponseDTO {
    
    /**
     * Lista de matérias (subjects)
     */
    private List<SubjectResponseDTO> subjects;
    
    /**
     * Lista de sessões de estudo
     */
    private List<StudySessionResponseDTO> sessions;
    
    /**
     * Projeção do calendário com eventos de estudo
     */
    private CalendarProjectionResponseDTO calendarProjection;
    
    /**
     * Dados de progresso por tópico por matéria
     */
    private Map<UUID, TopicProgressDTO> topicProgressBySubject;
    
    /**
     * Dados de desempenho por matéria
     */
    private Map<UUID, PerformanceDataDTO> performanceDataBySubject;
    
    /**
     * Dados de tempo de estudo por matéria
     */
    private Map<UUID, StudyTimeDTO> studyTimeBySubject;
    
    /**
     * Dados diários de estudo para gráficos
     */
    private List<StudyTimePointDTO> dailyStudyData;
    
    /**
     * Sessões recentes
     */
    private List<RecentSessionDTO> recentSessions;
    
    @Getter
    public static class TopicProgressDTO {
        private UUID subjectId;
        private String subjectName;
        private String color;
        private int totalTopics;
        private int completedTopics;
    }
    
    @Getter
    public static class PerformanceDataDTO {
        private UUID subjectId;
        private String subjectName;
        private String color;
        private int totalQuestions;
        private int accuracyPercentage;
    }
    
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
    
    @Getter
    public static class RecentSessionDTO {
        private UUID id;
        private String subjectName;
        private String status;
        private String startedAt;
        private String finishedAt;
        private int actualDuration;
    }
}