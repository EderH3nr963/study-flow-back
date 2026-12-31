package com.example.demo.services;

import com.example.demo.dto.request.StudySessionRequestDTO;
import com.example.demo.dto.response.StudySessionResponseDTO;
import com.example.demo.entities.StudySessionEntity;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.TopicEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ForbiddenException;
import com.example.demo.repositories.StudySessionRepository;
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

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties")
@Transactional
class StudySessionServiceIntegrationTest {

    @Autowired
    private StudySessionService studySessionService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SubjectRepository subjectRepository;

    @Autowired
    private TopicRepository topicRepository;

    @Autowired
    private StudySessionRepository studySessionRepository;

    private UserEntity user;
    private SubjectEntity subject;
    private TopicEntity topic;

    @BeforeEach
    void setUp() {
        user = createUser("session-" + UUID.randomUUID() + "@test.com");

        subject = new SubjectEntity();
        subject.setUser(user);
        subject.setName("Matemática");
        subject.setActive(true);
        subject.setPriority(2);
        subject = subjectRepository.saveAndFlush(subject);

        topic = createTopic(subject, "Álgebra", 0);
    }

    private UserEntity createUser(String email) {
        UserEntity u = new UserEntity();
        u.setName("Usuário Sessão");
        u.setEmail(email);
        u.setPassword("hash");
        u.setActive(true);
        return userRepository.saveAndFlush(u);
    }

    private TopicEntity createTopic(SubjectEntity subject, String name, int order) {
        TopicEntity topic = new TopicEntity();
        topic.setSubject(subject);
        topic.setName(name);
        topic.setOrder(order);
        topic.setActive(true);
        return topicRepository.saveAndFlush(topic);
    }

    private StudySessionRequestDTO baseRequest(UUID subjectId, UUID topicId) {
        StudySessionRequestDTO request = new StudySessionRequestDTO();
        request.setSubjectId(subjectId);
        request.setTopicId(topicId);
        return request;
    }

    @Test
    void createWithValidTopicSucceeds() {
        StudySessionRequestDTO request = baseRequest(subject.getId(), topic.getId());

        StudySessionResponseDTO response = studySessionService.create(user.getId(), request);

        assertEquals(subject.getId(), response.getSubjectId());
        assertEquals(topic.getId(), response.getTopicId());
    }

    @Test
    void createWithQuestionCountsSucceeds() {
        StudySessionRequestDTO request = baseRequest(subject.getId(), topic.getId());
        request.setTotalQuestions(10);
        request.setCorrectQuestions(7);
        request.setIncorrectQuestions(3);

        StudySessionResponseDTO response = studySessionService.create(user.getId(), request);

        assertEquals(10, response.getTotalQuestions());
        assertEquals(7, response.getCorrectQuestions());
        assertEquals(3, response.getIncorrectQuestions());
    }

    @Test
    void createRejectsSubjectThatDoesNotMatchTopic() {
        SubjectEntity otherSubject = new SubjectEntity();
        otherSubject.setUser(user);
        otherSubject.setName("Física");
        otherSubject.setActive(true);
        otherSubject = subjectRepository.saveAndFlush(otherSubject);

        StudySessionRequestDTO request = baseRequest(otherSubject.getId(), topic.getId());

        assertThrows(BusinessException.class,
                () -> studySessionService.create(user.getId(), request));
    }

    @Test
    void updateCorrectQuestionsPersistsChanges() {
        StudySessionRequestDTO createRequest = baseRequest(subject.getId(), topic.getId());
        createRequest.setTotalQuestions(10);
        StudySessionResponseDTO created = studySessionService.create(user.getId(), createRequest);

        StudySessionRequestDTO updateRequest = new StudySessionRequestDTO();
        updateRequest.setCorrectQuestions(8);
        updateRequest.setNotes("Revisão concluída");

        StudySessionResponseDTO updated = studySessionService.update(user.getId(), created.getId(), updateRequest);

        assertEquals(10, updated.getTotalQuestions());
        assertEquals(8, updated.getCorrectQuestions());
        assertEquals("Revisão concluída", updated.getNotes());

        StudySessionEntity persisted = studySessionRepository.findById(created.getId()).orElseThrow();
        assertEquals(8, persisted.getCorrectQuestions());
        assertEquals("Revisão concluída", persisted.getNotes());
    }

    @Test
    void rejectsAccessFromAnotherUser() {
        StudySessionRequestDTO request = baseRequest(subject.getId(), topic.getId());
        StudySessionResponseDTO created = studySessionService.create(user.getId(), request);

        UserEntity other = createUser("other-" + UUID.randomUUID() + "@test.com");

        assertThrows(ForbiddenException.class,
                () -> studySessionService.getById(other.getId(), created.getId()));
    }

    @Test
    void listAndDeleteSessions() {
        StudySessionResponseDTO created = studySessionService.create(
                user.getId(), baseRequest(subject.getId(), topic.getId()));

        List<StudySessionResponseDTO> sessions = studySessionService.list(user.getId());
        assertEquals(1, sessions.size());
        assertEquals(created.getId(), sessions.get(0).getId());

        studySessionService.delete(user.getId(), created.getId());

        assertTrue(studySessionService.list(user.getId()).isEmpty());
        assertTrue(studySessionRepository.findById(created.getId()).isEmpty());
    }
}