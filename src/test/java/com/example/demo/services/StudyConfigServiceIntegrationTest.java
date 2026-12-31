package com.example.demo.services;

import com.example.demo.dto.request.SubjectPriorityItemDTO;
import com.example.demo.dto.response.StudyConfigResponseDTO;
import com.example.demo.dto.response.SubjectSummaryDTO;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ForbiddenException;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties")
@Transactional
class StudyConfigServiceIntegrationTest {

    @Autowired
    private StudyConfigService studyConfigService;

    @Autowired
    private SubjectRepository subjectRepository;

    @Autowired
    private UserRepository userRepository;

    private UserEntity user;

    @BeforeEach
    void setUp() {
        user = createUser("user-" + UUID.randomUUID() + "@test.com");
    }

    private UserEntity createUser(String email) {
        UserEntity u = new UserEntity();
        u.setName("Usuário Teste");
        u.setEmail(email);
        u.setPassword("hash");
        u.setActive(true);
        return userRepository.saveAndFlush(u);
    }

    private SubjectPriorityItemDTO priorityItem(UUID subjectId, Integer priority) {
        SubjectPriorityItemDTO item = new SubjectPriorityItemDTO();
        item.setId(subjectId);
        item.setPriority(priority);
        return item;
    }

    @Test
    void updateStudyConfigUpdatesSubjectPriorities() {
        SubjectEntity subject = subjectRepository.saveAndFlush(createSubject("Matemática", 2));

        StudyConfigResponseDTO response = studyConfigService.updateStudyConfig(
                user.getId(),
                2,
                null,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
                false,
                null,
                List.of(priorityItem(subject.getId(), 3)));

        SubjectEntity updated = subjectRepository.findById(subject.getId()).orElseThrow();
        assertEquals(3, updated.getPriority());
        assertEquals(2, response.getSubjectsPerDay());
        assertEquals(1, response.getSubjects().size());
        assertEquals(3, response.getSubjects().get(0).getPriority());
    }

    @Test
    void updateStudyConfigRejectsSubjectFromAnotherUser() {
        UserEntity otherUser = createUser("other-" + UUID.randomUUID() + "@test.com");
        SubjectEntity foreignSubject = subjectRepository.saveAndFlush(createSubject(otherUser, "Outra", 2));

        assertThrows(ForbiddenException.class, () -> studyConfigService.updateStudyConfig(
                user.getId(),
                2,
                null,
                Set.of(DayOfWeek.MONDAY),
                false,
                null,
                List.of(priorityItem(foreignSubject.getId(), 3))));

        assertEquals(2, subjectRepository.findById(foreignSubject.getId()).orElseThrow().getPriority());
    }

    @Test
    void updateStudyConfigRejectsPriorityOutOfRange() {
        SubjectEntity subject = subjectRepository.saveAndFlush(createSubject("Matemática", 2));

        assertThrows(BusinessException.class, () -> studyConfigService.updateStudyConfig(
                user.getId(),
                2,
                null,
                Set.of(DayOfWeek.MONDAY),
                false,
                null,
                List.of(priorityItem(subject.getId(), 4))));

        assertEquals(2, subjectRepository.findById(subject.getId()).orElseThrow().getPriority());
    }

    @Test
    void getStudyConfigIncludesActiveSubjectsWithNameAndPriority() {
        SubjectEntity active = subjectRepository.saveAndFlush(createSubject("Ativa", 3));
        SubjectEntity inactive = createSubject("Inativa", 1);
        inactive.setActive(false);
        subjectRepository.saveAndFlush(inactive);

        StudyConfigResponseDTO response = studyConfigService.getStudyConfig(user.getId());

        assertEquals(1, response.getSubjects().size());
        SubjectSummaryDTO summary = response.getSubjects().get(0);
        assertEquals(active.getId(), summary.getId());
        assertEquals("Ativa", summary.getName());
        assertEquals(3, summary.getPriority());
    }

    private SubjectEntity createSubject(String name, int priority) {
        return createSubject(user, name, priority);
    }

    private SubjectEntity createSubject(UserEntity owner, String name, int priority) {
        SubjectEntity subject = new SubjectEntity();
        subject.setUser(owner);
        subject.setName(name);
        subject.setPriority(priority);
        subject.setActive(true);
        return subject;
    }
}
