package com.example.demo.services;

import com.example.demo.dto.request.ReviewCompletionRequestDTO;
import com.example.demo.entities.ReviewEntity;
import com.example.demo.entities.StudySessionEntity;
import com.example.demo.entities.TopicEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ForbiddenException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.repositories.ReviewRepository;
import com.example.demo.repositories.StudySessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final StudySessionRepository studySessionRepository;

    private static final int FIRST_REVIEW_INTERVAL_DAYS = 1;
    private static final int RESET_REVIEW_INTERVAL_DAYS = 1;
    private static final int MAX_REVIEW_LEVEL = 4;

    // Dias até o próximo nível: nível 2 = +7, nível 3 = +15, nível 4 = +30
    private static final Map<Integer, Integer> NEXT_LEVEL_INTERVAL_DAYS = Map.of(
            2, 7,
            3, 15,
            4, 30
    );

    @Transactional
    public void generateInitialReview(UserEntity user, TopicEntity topic, StudySessionEntity session) {
        LocalDate sessionDate = session != null && session.getCreatedAt() != null
                ? session.getCreatedAt().toLocalDate()
                : LocalDate.now();

        createReview(user, topic, session, sessionDate.plusDays(FIRST_REVIEW_INTERVAL_DAYS), 1);
    }

    @Transactional
    public void processReviewPerformance(UUID userId, UUID reviewId, ReviewCompletionRequestDTO request) {
        ReviewEntity review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Revisão não encontrada"));

        if (review.getUser() == null || !review.getUser().getId().equals(userId)) {
            throw new ForbiddenException("Acesso negado à revisão");
        }
        if (review.getStatus() != ReviewEntity.ReviewStatus.PENDING) {
            throw new BusinessException("A revisão já foi concluída ou cancelada");
        }

        LocalDateTime completedAt = LocalDateTime.now();
        review.setPerformance(request.getPerformance());
        review.setStatus(ReviewEntity.ReviewStatus.COMPLETED);
        review.setCompletedAt(completedAt);

        // Cria a sessão de estudos associada (tipo REVIEW) para registrar as métricas
        StudySessionEntity reviewSession = createReviewSession(review, request);
        review.setStudySession(reviewSession);
        reviewRepository.save(review);

        LocalDate completionDate = completedAt.toLocalDate();

        if (request.getPerformance() == ReviewEntity.Performance.FORGOT) {
            // Reinicia o ciclo de revisão do nível 1
            createReview(review.getUser(), review.getTopic(), review.getOriginalStudySession(),
                    completionDate.plusDays(RESET_REVIEW_INTERVAL_DAYS), 1);
            return;
        }

        int currentLevel = review.getReviewLevel() == null ? 1 : review.getReviewLevel();
        int nextLevel = currentLevel + 1;
        Integer intervalDays = NEXT_LEVEL_INTERVAL_DAYS.get(nextLevel);
        if (currentLevel >= MAX_REVIEW_LEVEL || intervalDays == null) {
            return;
        }

        createReview(review.getUser(), review.getTopic(), review.getOriginalStudySession(),
                completionDate.plusDays(intervalDays), nextLevel);
    }

    @Transactional
    public void processReviewPerformance(UUID userId, UUID reviewId, ReviewEntity.Performance performance) {
        processReviewPerformance(userId, reviewId, toCompletionRequest(performance));
    }

    private ReviewCompletionRequestDTO toCompletionRequest(ReviewEntity.Performance performance) {
        ReviewCompletionRequestDTO request = new ReviewCompletionRequestDTO();
        request.setPerformance(performance);
        return request;
    }

    private StudySessionEntity createReviewSession(ReviewEntity review, ReviewCompletionRequestDTO request) {
        StudySessionEntity session = new StudySessionEntity();
        session.setUser(review.getUser());
        session.setSubject(review.getTopic().getSubject());
        session.setTopic(review.getTopic());
        session.setSessionType(StudySessionEntity.SessionType.REVIEW);
        session.setStartedAt(request.getStartedAt());
        session.setFinishedAt(request.getFinishedAt());
        session.setActualDuration(request.getActualDuration());
        session.setPlannedDuration(request.getPlannedDuration());
        session.setTotalQuestions(request.getTotalQuestions());
        session.setCorrectQuestions(request.getCorrectQuestions());
        session.setIncorrectQuestions(request.getIncorrectQuestions());
        session.setNotes(request.getNotes());
        return studySessionRepository.save(session);
    }

    @Transactional
    public void detachFromSession(UUID sessionId) {
        for (ReviewEntity review : reviewRepository.findByOriginalStudySessionId(sessionId)) {
            review.setOriginalStudySession(null);
            reviewRepository.save(review);
        }

        for (ReviewEntity review : reviewRepository.findByStudySessionId(sessionId)) {
            review.setStudySession(null);
            review.setStatus(ReviewEntity.ReviewStatus.PENDING);
            review.setCompletedAt(null);
            review.setPerformance(null);
            reviewRepository.save(review);
        }
    }

    private ReviewEntity createReview(UserEntity user, TopicEntity topic, StudySessionEntity originalSession,
                                      LocalDate scheduledDate, int level) {
        ReviewEntity review = new ReviewEntity();
        review.setUser(user);
        review.setTopic(topic);
        review.setOriginalStudySession(originalSession);
        review.setScheduledDate(scheduledDate);
        review.setReviewLevel(level);
        review.setStatus(ReviewEntity.ReviewStatus.PENDING);
        return reviewRepository.save(review);
    }
}
