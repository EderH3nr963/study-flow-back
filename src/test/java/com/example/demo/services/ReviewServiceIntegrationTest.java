package com.example.demo.services;

import com.example.demo.dto.request.ReviewCompletionRequestDTO;
import com.example.demo.dto.request.StudySessionRequestDTO;
import com.example.demo.entities.ReviewEntity;
import com.example.demo.entities.StudySessionEntity;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.TopicEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ForbiddenException;
import com.example.demo.repositories.ReviewRepository;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.TopicRepository;
import com.example.demo.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties")
@Transactional
class ReviewServiceIntegrationTest {

    @Autowired
    private StudySessionService studySessionService;

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SubjectRepository subjectRepository;

    @Autowired
    private TopicRepository topicRepository;

    private UserEntity user;
    private SubjectEntity subject;
    private TopicEntity topic;

    @BeforeEach
    void setUp() {
        user = createUser("review-" + UUID.randomUUID() + "@test.com");

        subject = new SubjectEntity();
        subject.setUser(user);
        subject.setName("Matemática");
        subject.setActive(true);
        subject.setPriority(2);
        subject = subjectRepository.saveAndFlush(subject);

        topic = new TopicEntity();
        topic.setSubject(subject);
        topic.setName("Álgebra");
        topic.setOrder(1);
        topic.setActive(true);
        topic = topicRepository.saveAndFlush(topic);
    }

    private UserEntity createUser(String email) {
        UserEntity u = new UserEntity();
        u.setName("Usuário Revisão");
        u.setEmail(email);
        u.setPassword("hash");
        u.setActive(true);
        return userRepository.saveAndFlush(u);
    }

    private StudySessionRequestDTO baseRequest() {
        StudySessionRequestDTO request = new StudySessionRequestDTO();
        request.setSubjectId(subject.getId());
        request.setTopicId(topic.getId());
        return request;
    }

    private ReviewEntity findReview(int level) {
        return reviewRepository.findByUserId(user.getId()).stream()
                .filter(r -> r.getReviewLevel() == level)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void createStudySessionGeneratesLevel1ReviewScheduledNextDay() {
        var session = studySessionService.create(user.getId(), baseRequest());
        LocalDate expectedScheduledDate = session.getCreatedAt().toLocalDate().plusDays(1);

        List<ReviewEntity> reviews = reviewRepository.findByUserId(user.getId());
        assertEquals(1, reviews.size());

        ReviewEntity review = reviews.get(0);
        assertEquals(1, review.getReviewLevel());
        assertEquals(ReviewEntity.ReviewStatus.PENDING, review.getStatus());
        assertEquals(expectedScheduledDate, review.getScheduledDate());
        assertEquals(topic.getId(), review.getTopic().getId());
        assertEquals(subject.getId(), review.getTopic().getSubject().getId());
    }

    @Test
    void completingLevel1SchedulesLevel2WithSevenDays() {
        studySessionService.create(user.getId(), baseRequest());
        ReviewEntity level1 = findReview(1);

        reviewService.processReviewPerformance(user.getId(), level1.getId(), ReviewEntity.Performance.EASY);

        assertEquals(ReviewEntity.ReviewStatus.COMPLETED, level1.getStatus());
        assertNotNull(level1.getCompletedAt());

        ReviewEntity level2 = findReview(2);
        assertEquals(ReviewEntity.ReviewStatus.PENDING, level2.getStatus());
        assertEquals(LocalDate.now().plusDays(7), level2.getScheduledDate());
    }

    @Test
    void completingLevelsFollowsScheduleOfFifteenAndThirtyDays() {
        studySessionService.create(user.getId(), baseRequest());

        ReviewEntity level1 = findReview(1);
        reviewService.processReviewPerformance(user.getId(), level1.getId(), ReviewEntity.Performance.EASY);
        ReviewEntity level2 = findReview(2);
        reviewService.processReviewPerformance(user.getId(), level2.getId(), ReviewEntity.Performance.EASY);
        ReviewEntity level3 = findReview(3);
        reviewService.processReviewPerformance(user.getId(), level3.getId(), ReviewEntity.Performance.EASY);
        ReviewEntity level4 = findReview(4);
        reviewService.processReviewPerformance(user.getId(), level4.getId(), ReviewEntity.Performance.EASY);

        assertEquals(LocalDate.now().plusDays(15), level3.getScheduledDate());
        assertEquals(LocalDate.now().plusDays(30), level4.getScheduledDate());

        // Nível 4 concluído não gera próximo nível
        assertEquals(4, reviewRepository.findByUserId(user.getId()).size());
        assertNull(reviewRepository.findByUserId(user.getId()).stream()
                .filter(r -> r.getReviewLevel() == 5)
                .findFirst().orElse(null));
    }

    @Test
    void forgotResetsCycleToLevel1() {
        studySessionService.create(user.getId(), baseRequest());
        ReviewEntity level1 = findReview(1);

        reviewService.processReviewPerformance(user.getId(), level1.getId(), ReviewEntity.Performance.FORGOT);

        List<ReviewEntity> reviews = reviewRepository.findByUserId(user.getId());
        assertEquals(2, reviews.size());

        ReviewEntity reset = reviews.stream()
                .filter(r -> r.getStatus() == ReviewEntity.ReviewStatus.PENDING)
                .findFirst()
                .orElseThrow();
        assertEquals(1, reset.getReviewLevel());
        assertEquals(LocalDate.now().plusDays(1), reset.getScheduledDate());
    }

    @Test
    void anotherUserCannotCompleteReview() {
        studySessionService.create(user.getId(), baseRequest());
        ReviewEntity level1 = findReview(1);
        UserEntity other = createUser("other-" + UUID.randomUUID() + "@test.com");

        assertThrows(ForbiddenException.class,
                () -> reviewService.processReviewPerformance(other.getId(), level1.getId(),
                        ReviewEntity.Performance.EASY));
    }

    @Test
    void completingReviewTwiceThrowsBusinessException() {
        studySessionService.create(user.getId(), baseRequest());
        ReviewEntity level1 = findReview(1);

        reviewService.processReviewPerformance(user.getId(), level1.getId(), ReviewEntity.Performance.EASY);

        assertThrows(BusinessException.class,
                () -> reviewService.processReviewPerformance(user.getId(), level1.getId(),
                        ReviewEntity.Performance.EASY));
    }

    @Test
    void completingReviewCreatesLinkedStudySessionWithMetrics() {
        studySessionService.create(user.getId(), baseRequest());
        ReviewEntity level1 = findReview(1);

        ReviewCompletionRequestDTO request = new ReviewCompletionRequestDTO();
        request.setPerformance(ReviewEntity.Performance.EASY);
        request.setTotalQuestions(10);
        request.setCorrectQuestions(7);
        request.setIncorrectQuestions(3);
        request.setActualDuration(50);
        request.setPlannedDuration(60);
        request.setStartedAt(LocalDateTime.now().minusMinutes(50));
        request.setFinishedAt(LocalDateTime.now());
        request.setNotes("Revisão feita");

        reviewService.processReviewPerformance(user.getId(), level1.getId(), request);

        ReviewEntity completed = reviewRepository.findById(level1.getId()).orElseThrow();
        assertNotNull(completed.getStudySession());
        StudySessionEntity session = completed.getStudySession();
        assertEquals(StudySessionEntity.SessionType.REVIEW, session.getSessionType());
        assertEquals(10, session.getTotalQuestions());
        assertEquals(7, session.getCorrectQuestions());
        assertEquals(3, session.getIncorrectQuestions());
        assertEquals(50, session.getActualDuration());
        assertEquals(60, session.getPlannedDuration());
        assertEquals("Revisão feita", session.getNotes());
        assertEquals(user.getId(), session.getUser().getId());
        assertEquals(topic.getId(), session.getTopic().getId());
    }

    @Test
    void detachFromSessionRevertsCompletedReviewToPending() {
        studySessionService.create(user.getId(), baseRequest());
        ReviewEntity level1 = findReview(1);
        reviewService.processReviewPerformance(user.getId(), level1.getId(), ReviewEntity.Performance.EASY);

        ReviewEntity completed = reviewRepository.findById(level1.getId()).orElseThrow();
        UUID reviewSessionId = completed.getStudySession().getId();

        reviewService.detachFromSession(reviewSessionId);

        ReviewEntity reverted = reviewRepository.findById(level1.getId()).orElseThrow();
        assertNull(reverted.getStudySession());
        assertEquals(ReviewEntity.ReviewStatus.PENDING, reverted.getStatus());
        assertNull(reverted.getCompletedAt());
        assertNull(reverted.getPerformance());
    }
}
